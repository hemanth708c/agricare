package com.agricare.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Encapsulates an inference prediction from DiseaseDetectionService along with
 * confidence thresholds, top-K probabilities, and matched disease metadata.
 */
public class PredictionResult {
    private long scanId;
    private String selectedCrop;
    private String predictedCrop;
    private String predictedDisease;
    private String modelLabel;
    private double confidence;
    private String healthStatus; // HEALTHY, DISEASED, UNCERTAIN
    private boolean lowConfidence;
    private boolean demoMode;
    private String message;
    private String disclaimer;
    private String imageUrl;
    private boolean savedToDatabase;
    private Disease diseaseInfo;
    private List<PredictionCandidate> topPredictions = new ArrayList<>();

    public static class PredictionCandidate {
        private String modelLabel;
        private String cropName;
        private String diseaseName;
        private double confidence;

        public PredictionCandidate() {
        }

        public PredictionCandidate(String modelLabel, String cropName, String diseaseName, double confidence) {
            this.modelLabel = modelLabel;
            this.cropName = cropName;
            this.diseaseName = diseaseName;
            this.confidence = confidence;
        }

        public String getModelLabel() {
            return modelLabel;
        }

        public void setModelLabel(String modelLabel) {
            this.modelLabel = modelLabel;
        }

        public String getCropName() {
            return cropName;
        }

        public void setCropName(String cropName) {
            this.cropName = cropName;
        }

        public String getDiseaseName() {
            return diseaseName;
        }

        public void setDiseaseName(String diseaseName) {
            this.diseaseName = diseaseName;
        }

        public double getConfidence() {
            return confidence;
        }

        public void setConfidence(double confidence) {
            this.confidence = confidence;
        }
    }

    public long getScanId() {
        return scanId;
    }

    public void setScanId(long scanId) {
        this.scanId = scanId;
    }

    public String getSelectedCrop() {
        return selectedCrop;
    }

    public void setSelectedCrop(String selectedCrop) {
        this.selectedCrop = selectedCrop;
    }

    public String getPredictedCrop() {
        return predictedCrop;
    }

    public void setPredictedCrop(String predictedCrop) {
        this.predictedCrop = predictedCrop;
    }

    public String getPredictedDisease() {
        return predictedDisease;
    }

    public void setPredictedDisease(String predictedDisease) {
        this.predictedDisease = predictedDisease;
    }

    public String getModelLabel() {
        return modelLabel;
    }

    public void setModelLabel(String modelLabel) {
        this.modelLabel = modelLabel;
    }

    public double getConfidence() {
        return confidence;
    }

    public void setConfidence(double confidence) {
        this.confidence = confidence;
    }

    public String getHealthStatus() {
        return healthStatus;
    }

    public void setHealthStatus(String healthStatus) {
        this.healthStatus = healthStatus;
    }

    public boolean isLowConfidence() {
        return lowConfidence;
    }

    public void setLowConfidence(boolean lowConfidence) {
        this.lowConfidence = lowConfidence;
    }

    public boolean isDemoMode() {
        return demoMode;
    }

    public void setDemoMode(boolean demoMode) {
        this.demoMode = demoMode;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getDisclaimer() {
        return disclaimer;
    }

    public void setDisclaimer(String disclaimer) {
        this.disclaimer = disclaimer;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public boolean isSavedToDatabase() {
        return savedToDatabase;
    }

    public void setSavedToDatabase(boolean savedToDatabase) {
        this.savedToDatabase = savedToDatabase;
    }

    public Disease getDiseaseInfo() {
        return diseaseInfo;
    }

    public void setDiseaseInfo(Disease diseaseInfo) {
        this.diseaseInfo = diseaseInfo;
    }

    public List<PredictionCandidate> getTopPredictions() {
        return topPredictions;
    }

    public void setTopPredictions(List<PredictionCandidate> topPredictions) {
        this.topPredictions = topPredictions;
    }
}
