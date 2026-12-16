package com.agricare.controller;

import com.agricare.dao.ScanHistoryDAO;
import com.agricare.model.Disease;
import com.agricare.model.PredictionResult;
import com.agricare.model.ScanHistory;
import com.agricare.service.DiseaseDetectionService;
import com.agricare.service.DiseaseInformationService;
import com.agricare.util.ImageValidator;
import com.agricare.util.JsonUtil;
import com.agricare.util.SessionUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Handles leaf disease prediction uploads (/api/detect) and disease reference queries (/api/diseases).
 */
@WebServlet(name = "DiseaseServlet", urlPatterns = {"/api/detect", "/api/diseases", "/api/diseases/*"})
@MultipartConfig(
        fileSizeThreshold = 1024 * 1024,      // 1 MB
        maxFileSize = 10 * 1024 * 1024,       // 10 MB
        maxRequestSize = 12 * 1024 * 1024     // 12 MB
)
public class DiseaseServlet extends HttpServlet {

    private final DiseaseInformationService infoService = new DiseaseInformationService();
    private final ScanHistoryDAO historyDAO = new ScanHistoryDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String servletPath = req.getServletPath();
        if ("/api/detect".equals(servletPath)) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_METHOD_NOT_ALLOWED, "Use POST multipart/form-data to analyze a leaf image.");
            return;
        }

        try {
            String pathInfo = req.getPathInfo();
            if (pathInfo != null && pathInfo.length() > 1) {
                String slugOrId = pathInfo.substring(1).trim();
                Optional<Disease> found = slugOrId.matches("\\d+")
                        ? infoService.getById(Integer.parseInt(slugOrId))
                        : infoService.getBySlug(slugOrId);
                if (found.isPresent()) {
                    JsonUtil.writeSuccess(resp, found.get());
                } else {
                    JsonUtil.writeError(resp, HttpServletResponse.SC_NOT_FOUND, "Disease record not found.");
                }
                return;
            }

            String idParam = req.getParameter("id");
            if (idParam != null && idParam.matches("\\d+")) {
                Optional<Disease> found = infoService.getById(Integer.parseInt(idParam));
                if (found.isPresent()) {
                    JsonUtil.writeSuccess(resp, found.get());
                } else {
                    JsonUtil.writeError(resp, HttpServletResponse.SC_NOT_FOUND, "Disease record not found.");
                }
                return;
            }

            String crop = req.getParameter("crop");
            String query = req.getParameter("q");
            String health = req.getParameter("health");
            List<Disease> list = infoService.searchDiseases(crop, query, health);
            JsonUtil.writeSuccess(resp, list);
        } catch (SQLException e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "Database unavailable while loading diseases: " + e.getMessage());
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!"/api/detect".equals(req.getServletPath())) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_NOT_FOUND, "Unsupported endpoint.");
            return;
        }

        String sessionToken = SessionUtil.getOrCreateSessionToken(req, resp);
        Long userId = SessionUtil.getAuthenticatedUserId(req);

        Part imagePart;
        try {
            imagePart = req.getPart("image");
        } catch (IllegalStateException e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE,
                    "Uploaded image exceeds the maximum allowed size of 10 MB.");
            return;
        }

        if (imagePart == null || imagePart.getSize() == 0) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_BAD_REQUEST, "Please upload a leaf image file.");
            return;
        }

        byte[] imageBytes;
        try (InputStream in = imagePart.getInputStream()) {
            imageBytes = in.readAllBytes();
        }

        ImageValidator.ValidatedImage validated;
        try {
            validated = ImageValidator.validate(
                    imageBytes,
                    imagePart.getSubmittedFileName(),
                    imagePart.getContentType()
            );
        } catch (IllegalArgumentException e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
            return;
        }

        String selectedCrop = trimOrDefault(req.getParameter("crop"), "Other / Unknown", 80);
        String scanNotes = trimOrDefault(req.getParameter("notes"), null, 450);

        Path uploadRoot = ImageValidator.ensureUploadDirectory(null);
        Path targetPath = ImageValidator.resolveSafeUploadPath(uploadRoot, validated.getSafeFilename());

        PredictionResult prediction;
        try {
            prediction = DiseaseDetectionService.getInstance().analyzeLeaf(imageBytes, selectedCrop);
        } catch (IllegalArgumentException e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
            return;
        } catch (Exception e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Leaf analysis failed: " + e.getMessage());
            return;
        }

        // Persist image safely outside public webapp directory
        Files.write(targetPath, imageBytes);
        prediction.setImageUrl("api/uploads/" + validated.getSafeFilename());

        // Persist scan in MySQL scan_history
        ScanHistory record = new ScanHistory();
        record.setSessionToken(sessionToken);
        record.setUserId(userId);
        record.setDiseaseId(prediction.getDiseaseInfo() != null ? prediction.getDiseaseInfo().getId() : null);
        record.setSelectedCrop(prediction.getSelectedCrop());
        record.setPredictedCrop(prediction.getPredictedCrop());
        record.setPredictedDisease(prediction.getPredictedDisease());
        record.setModelLabel(prediction.getModelLabel());
        record.setConfidence(prediction.getConfidence());
        record.setHealthStatus(prediction.getHealthStatus());
        record.setLowConfidence(prediction.isLowConfidence());
        record.setDemoMode(prediction.isDemoMode());
        record.setTopPredictionsJson(JsonUtil.gson().toJson(prediction.getTopPredictions()));
        record.setImageFilename(validated.getSafeFilename());
        record.setOriginalFilename(validated.getOriginalFilename());
        record.setImageMimeType(validated.getCanonicalMimeType());
        record.setScanNotes(scanNotes);

        try {
            long scanId = historyDAO.insert(record);
            prediction.setScanId(scanId);
            prediction.setSavedToDatabase(scanId > 0);
        } catch (SQLException e) {
            prediction.setSavedToDatabase(false);
        }

        JsonUtil.writeSuccess(resp, prediction);
    }

    private String trimOrDefault(String value, String fallback, int maxLen) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        String trimmed = value.trim();
        return trimmed.length() > maxLen ? trimmed.substring(0, maxLen) : trimmed;
    }
}
