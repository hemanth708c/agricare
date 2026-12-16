package com.agricare.model;

import java.sql.Timestamp;

/**
 * Represents a persisted leaf analysis entry in scan_history.
 */
public class ScanHistory {
    private long id;
    private String sessionToken;
    private Long userId;
    private Integer diseaseId;
    private String selectedCrop;
    private String predictedCrop;
    private String predictedDisease;
    private String modelLabel;
    private double confidence;
    private String healthStatus;
    private boolean lowConfidence;
    private boolean demoMode;
    private String topPredictionsJson;
    private String imageFilename;
    private String originalFilename;
    private String imageMimeType;
    private String scanNotes;
    private Timestamp createdAt;
    private String imageUrl;
    private Disease diseaseInfo;

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getSessionToken() {
        return sessionToken;
    }

    public void setSessionToken(String sessionToken) {
        this.sessionToken = sessionToken;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Integer getDiseaseId() {
        return diseaseId;
    }

    public void setDiseaseId(Integer diseaseId) {
        this.diseaseId = diseaseId;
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

    public String getTopPredictionsJson() {
        return topPredictionsJson;
    }

    public void setTopPredictionsJson(String topPredictionsJson) {
        this.topPredictionsJson = topPredictionsJson;
    }

    public String getImageFilename() {
        return imageFilename;
    }

    public void setImageFilename(String imageFilename) {
        this.imageFilename = imageFilename;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public void setOriginalFilename(String originalFilename) {
        this.originalFilename = originalFilename;
    }

    public String getImageMimeType() {
        return imageMimeType;
    }

    public void setImageMimeType(String imageMimeType) {
        this.imageMimeType = imageMimeType;
    }

    public String getScanNotes() {
        return scanNotes;
    }

    public void setScanNotes(String scanNotes) {
        this.scanNotes = scanNotes;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public Disease getDiseaseInfo() {
        return diseaseInfo;
    }

    public void setDiseaseInfo(Disease diseaseInfo) {
        this.diseaseInfo = diseaseInfo;
    }
}
