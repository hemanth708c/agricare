package com.agricare.model;

import java.sql.Timestamp;

/**
 * Represents a plant disease or healthy foliage reference record.
 */
public class Disease {
    private int id;
    private String slug;
    private String modelLabel;
    private String diseaseName;
    private String cropName;
    private boolean healthy;
    private String severityLevel;
    private String shortDescription;
    private String fullDescription;
    private String symptoms;
    private String causes;
    private String treatmentPractices;
    private String preventionTechniques;
    private String expertConsultationGuide;
    private String imagePath;
    private Timestamp createdAt;

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getSlug() {
        return slug;
    }

    public void setSlug(String slug) {
        this.slug = slug;
    }

    public String getModelLabel() {
        return modelLabel;
    }

    public void setModelLabel(String modelLabel) {
        this.modelLabel = modelLabel;
    }

    public String getDiseaseName() {
        return diseaseName;
    }

    public void setDiseaseName(String diseaseName) {
        this.diseaseName = diseaseName;
    }

    public String getCropName() {
        return cropName;
    }

    public void setCropName(String cropName) {
        this.cropName = cropName;
    }

    public boolean isHealthy() {
        return healthy;
    }

    public void setHealthy(boolean healthy) {
        this.healthy = healthy;
    }

    public String getSeverityLevel() {
        return severityLevel;
    }

    public void setSeverityLevel(String severityLevel) {
        this.severityLevel = severityLevel;
    }

    public String getShortDescription() {
        return shortDescription;
    }

    public void setShortDescription(String shortDescription) {
        this.shortDescription = shortDescription;
    }

    public String getFullDescription() {
        return fullDescription;
    }

    public void setFullDescription(String fullDescription) {
        this.fullDescription = fullDescription;
    }

    public String getSymptoms() {
        return symptoms;
    }

    public void setSymptoms(String symptoms) {
        this.symptoms = symptoms;
    }

    public String getCauses() {
        return causes;
    }

    public void setCauses(String causes) {
        this.causes = causes;
    }

    public String getTreatmentPractices() {
        return treatmentPractices;
    }

    public void setTreatmentPractices(String treatmentPractices) {
        this.treatmentPractices = treatmentPractices;
    }

    public String getPreventionTechniques() {
        return preventionTechniques;
    }

    public void setPreventionTechniques(String preventionTechniques) {
        this.preventionTechniques = preventionTechniques;
    }

    public String getExpertConsultationGuide() {
        return expertConsultationGuide;
    }

    public void setExpertConsultationGuide(String expertConsultationGuide) {
        this.expertConsultationGuide = expertConsultationGuide;
    }

    public String getImagePath() {
        return imagePath;
    }

    public void setImagePath(String imagePath) {
        this.imagePath = imagePath;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }
}
