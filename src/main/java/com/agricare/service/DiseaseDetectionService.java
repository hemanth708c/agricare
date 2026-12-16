package com.agricare.service;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import com.agricare.model.Disease;
import com.agricare.model.PredictionResult;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.Reader;
import java.nio.FloatBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Dedicated ML inference service responsible for loading the pretrained PlantVillage
 * MobileNetV2 ONNX model, running ONNX Runtime Java inference, and applying confidence
 * and uncertainty safeguards. Never fabricates AI predictions when the model is absent.
 */
public class DiseaseDetectionService implements AutoCloseable {

    public static final double CONFIDENCE_THRESHOLD_PERCENT = 45.0;
    public static final double MIN_IMAGE_STD_DEV = 8.0;
    public static final double MIN_FOLIAGE_RATIO = 0.08;
    public static final String UNCERTAIN_MESSAGE =
            "We couldn't confidently identify this leaf. Please upload a clearer image.";
    public static final String ADVISORY_DISCLAIMER =
            "AI predictions are intended as decision-support for early screening and do not replace "
                    + "a laboratory assay or formal diagnosis by a qualified agricultural specialist.";

    private static volatile DiseaseDetectionService instance;
    private static volatile String configuredBaseDir;

    private final ImageProcessingService imageProcessingService;
    private final DiseaseInformationService diseaseInfoService;

    private OrtEnvironment ortEnv;
    private OrtSession ortSession;
    private String inputTensorName = "pixel_values";
    private final Map<Integer, String> id2Label = new LinkedHashMap<>();
    private boolean modelLoaded = false;
    private String modelStatusMessage = "Model not initialized";
    private Path resolvedModelPath;

    private DiseaseDetectionService() {
        this.imageProcessingService = new ImageProcessingService();
        this.diseaseInfoService = new DiseaseInformationService();
        initializeModel();
    }

    public static void configureBaseDir(String baseDir) {
        configuredBaseDir = baseDir;
    }

    public static DiseaseDetectionService getInstance() {
        if (instance == null) {
            synchronized (DiseaseDetectionService.class) {
                if (instance == null) {
                    instance = new DiseaseDetectionService();
                }
            }
        }
        return instance;
    }

    private synchronized void initializeModel() {
        Path modelDir = locateModelDirectory();
        if (modelDir == null) {
            this.modelLoaded = false;
            this.modelStatusMessage = "Model directory not found. Place plant_disease_mobilenetv2.onnx and config.json in models/.";
            return;
        }

        Path onnxFile = modelDir.resolve("plant_disease_mobilenetv2.onnx");
        Path configFile = modelDir.resolve("config.json");
        this.resolvedModelPath = onnxFile;

        if (!Files.isRegularFile(onnxFile)) {
            this.modelLoaded = false;
            this.modelStatusMessage = "ONNX model file missing at " + onnxFile + ". Demonstration fallback mode active.";
            return;
        }

        try {
            loadLabels(configFile);
            this.ortEnv = OrtEnvironment.getEnvironment();
            OrtSession.SessionOptions options = new OrtSession.SessionOptions();
            options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT);
            this.ortSession = ortEnv.createSession(onnxFile.toString(), options);

            if (!ortSession.getInputNames().isEmpty()) {
                this.inputTensorName = ortSession.getInputNames().iterator().next();
            }

            this.modelLoaded = true;
            this.modelStatusMessage = "Loaded MobileNetV2 PlantVillage ONNX (" + id2Label.size() + " classes)";
        } catch (Exception e) {
            this.modelLoaded = false;
            this.modelStatusMessage = "Failed to initialize ONNX Runtime model: " + e.getMessage();
        }
    }

    private void loadLabels(Path configFile) throws IOException {
        id2Label.clear();
        if (Files.isRegularFile(configFile)) {
            try (Reader reader = Files.newBufferedReader(configFile)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                JsonObject labelsObj = root.getAsJsonObject("id2label");
                if (labelsObj != null) {
                    for (Map.Entry<String, JsonElement> entry : labelsObj.entrySet()) {
                        id2Label.put(Integer.parseInt(entry.getKey()), entry.getValue().getAsString());
                    }
                }
            }
        }
        if (id2Label.isEmpty()) {
            throw new IOException("Missing or invalid id2label mapping in " + configFile);
        }
    }

    private Path locateModelDirectory() {
        List<Path> candidates = new ArrayList<>();
        String propDir = System.getProperty("agricare.model.dir");
        if (propDir != null && !propDir.isBlank()) {
            candidates.add(Paths.get(propDir));
        }
        String envDir = System.getenv("AGRICARE_MODEL_DIR");
        if (envDir != null && !envDir.isBlank()) {
            candidates.add(Paths.get(envDir));
        }
        if (configuredBaseDir != null && !configuredBaseDir.isBlank()) {
            candidates.add(Paths.get(configuredBaseDir, "models"));
            candidates.add(Paths.get(configuredBaseDir, "WEB-INF", "classes", "models"));
        }
        candidates.add(Paths.get("models"));
        String catalinaBase = System.getProperty("catalina.base");
        if (catalinaBase != null && !catalinaBase.isBlank()) {
            candidates.add(Paths.get(catalinaBase, "models"));
            candidates.add(Paths.get(catalinaBase, "..", "..", "models").normalize());
        }

        for (Path p : candidates) {
            Path norm = p.toAbsolutePath().normalize();
            if (Files.isDirectory(norm) && Files.isRegularFile(norm.resolve("config.json"))) {
                return norm;
            }
        }
        return null;
    }

    public PredictionResult analyzeLeaf(byte[] imageBytes, String selectedCrop) throws IOException {
        ImageProcessingService.ProcessedImage processed = imageProcessingService.preprocess(imageBytes);

        // Honest demonstration fallback mode ONLY when the ONNX model file cannot be loaded
        if (!modelLoaded || ortSession == null) {
            return buildDemoFallbackResult(selectedCrop);
        }

        // Check basic visual sanity (blank / uniform / non-leaf graphics)
        boolean nonLeafSuspected = processed.getColorStdDev() < MIN_IMAGE_STD_DEV
                || processed.getOrganicFoliageRatio() < MIN_FOLIAGE_RATIO;

        float[] logits;
        long[] shape = new long[]{1L, 3L, ImageProcessingService.CROP_SIZE, ImageProcessingService.CROP_SIZE};
        try (OnnxTensor inputTensor = OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(processed.getNchwTensor()), shape);
             OrtSession.Result result = ortSession.run(Collections.singletonMap(inputTensorName, inputTensor))) {
            float[][] rawOut = (float[][]) result.get(0).getValue();
            logits = rawOut[0];
        } catch (OrtException e) {
            throw new IOException("ONNX inference execution error: " + e.getMessage(), e);
        }

        double[] probs = softmax(logits);

        // Rank predictions
        List<IndexedProb> ranked = new ArrayList<>(probs.length);
        for (int i = 0; i < probs.length; i++) {
            ranked.add(new IndexedProb(i, probs[i]));
        }
        ranked.sort(Comparator.comparingDouble((IndexedProb p) -> p.probability).reversed());

        IndexedProb top = ranked.get(0);
        double topConfidencePct = roundTwoDecimals(top.probability * 100.0);
        String topLabel = id2Label.getOrDefault(top.index, "Class_" + top.index);

        PredictionResult pr = new PredictionResult();
        pr.setSelectedCrop(selectedCrop != null && !selectedCrop.isBlank() ? selectedCrop.trim() : "Other / Unknown");
        pr.setDemoMode(false);
        pr.setDisclaimer(ADVISORY_DISCLAIMER);

        // Populate Top-3 candidates for transparency
        int topK = Math.min(3, ranked.size());
        for (int i = 0; i < topK; i++) {
            IndexedProb item = ranked.get(i);
            String label = id2Label.getOrDefault(item.index, "Class_" + item.index);
            String[] parts = DiseaseInformationService.parseLabelParts(label);
            pr.getTopPredictions().add(new PredictionResult.PredictionCandidate(
                    label, parts[0], parts[1], roundTwoDecimals(item.probability * 100.0)));
        }

        boolean isUncertain = topConfidencePct < CONFIDENCE_THRESHOLD_PERCENT
                || (nonLeafSuspected && topConfidencePct < 75.0);

        if (isUncertain) {
            pr.setLowConfidence(true);
            pr.setHealthStatus("UNCERTAIN");
            pr.setModelLabel(topLabel);
            String[] parts = DiseaseInformationService.parseLabelParts(topLabel);
            pr.setPredictedCrop(parts[0]);
            pr.setPredictedDisease("Uncertain Identification");
            pr.setConfidence(topConfidencePct);
            pr.setMessage(UNCERTAIN_MESSAGE);
            return pr;
        }

        Optional<Disease> diseaseOpt = diseaseInfoService.findByModelLabelSafe(topLabel);
        String[] fallbackParts = DiseaseInformationService.parseLabelParts(topLabel);

        pr.setLowConfidence(false);
        pr.setModelLabel(topLabel);
        pr.setConfidence(topConfidencePct);

        if (diseaseOpt.isPresent()) {
            Disease d = diseaseOpt.get();
            pr.setDiseaseInfo(d);
            pr.setPredictedCrop(d.getCropName());
            pr.setPredictedDisease(d.getDiseaseName());
            pr.setHealthStatus(d.isHealthy() ? "HEALTHY" : "DISEASED");
            pr.setMessage(d.isHealthy()
                    ? "The leaf appears healthy based on visual patterns."
                    : "Potential foliar symptoms consistent with " + d.getCropName() + " " + d.getDiseaseName() + " detected.");
        } else {
            boolean healthy = topLabel.toLowerCase().contains("healthy");
            pr.setPredictedCrop(fallbackParts[0]);
            pr.setPredictedDisease(fallbackParts[1]);
            pr.setHealthStatus(healthy ? "HEALTHY" : "DISEASED");
            pr.setMessage(healthy
                    ? "The leaf appears healthy based on visual patterns."
                    : "Potential symptoms consistent with " + fallbackParts[1] + " detected.");
        }

        return pr;
    }

    private PredictionResult buildDemoFallbackResult(String selectedCrop) {
        PredictionResult pr = new PredictionResult();
        pr.setSelectedCrop(selectedCrop != null && !selectedCrop.isBlank() ? selectedCrop.trim() : "Other / Unknown");
        pr.setPredictedCrop(pr.getSelectedCrop());
        pr.setPredictedDisease("Model Setup Required (Fallback Mode)");
        pr.setModelLabel("UNCONFIGURED_MODEL");
        pr.setConfidence(0.0);
        pr.setHealthStatus("UNCERTAIN");
        pr.setLowConfidence(true);
        pr.setDemoMode(true);
        pr.setMessage("No ONNX model is currently loaded on the server. " + UNCERTAIN_MESSAGE
                + " Run scripts/download-model.ps1 to enable genuine MobileNetV2 ONNX classification.");
        pr.setDisclaimer(ADVISORY_DISCLAIMER);
        return pr;
    }

    private static double[] softmax(float[] logits) {
        double max = Double.NEGATIVE_INFINITY;
        for (float v : logits) {
            if (v > max) {
                max = v;
            }
        }
        double sum = 0.0;
        double[] exps = new double[logits.length];
        for (int i = 0; i < logits.length; i++) {
            exps[i] = Math.exp(logits[i] - max);
            sum += exps[i];
        }
        for (int i = 0; i < exps.length; i++) {
            exps[i] /= sum;
        }
        return exps;
    }

    private static double roundTwoDecimals(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    public boolean isModelLoaded() {
        return modelLoaded;
    }

    public String getModelStatusMessage() {
        return modelStatusMessage;
    }

    public int getClassCount() {
        return id2Label.size();
    }

    public String getResolvedModelPath() {
        return resolvedModelPath != null ? resolvedModelPath.toString() : "Not resolved";
    }

    @Override
    public synchronized void close() {
        if (ortSession != null) {
            try {
                ortSession.close();
            } catch (Exception ignored) {
            }
            ortSession = null;
        }
        if (ortEnv != null) {
            try {
                ortEnv.close();
            } catch (Exception ignored) {
            }
            ortEnv = null;
        }
    }

    private static final class IndexedProb {
        final int index;
        final double probability;

        IndexedProb(int index, double probability) {
            this.index = index;
            this.probability = probability;
        }
    }
}
