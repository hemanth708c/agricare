package com.agricare.service;

import com.agricare.dao.DiseaseDAO;
import com.agricare.model.Disease;

import java.sql.SQLException;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Provides disease knowledge lookup and filtering backed by MySQL via DiseaseDAO.
 */
public class DiseaseInformationService {

    private final DiseaseDAO diseaseDAO;

    public DiseaseInformationService() {
        this.diseaseDAO = new DiseaseDAO();
    }

    public List<Disease> searchDiseases(String cropFilter, String query, String healthFilter) throws SQLException {
        return diseaseDAO.findAll(cropFilter, query, healthFilter);
    }

    public Optional<Disease> getById(int id) throws SQLException {
        return diseaseDAO.findById(id);
    }

    public Optional<Disease> getBySlug(String slug) throws SQLException {
        return diseaseDAO.findBySlug(slug);
    }

    public Optional<Disease> findByModelLabelSafe(String modelLabel) {
        if (modelLabel == null || modelLabel.isBlank()) {
            return Optional.empty();
        }
        try {
            return diseaseDAO.findByModelLabel(modelLabel);
        } catch (SQLException e) {
            return Optional.empty();
        }
    }

    public List<Disease> searchDiseasesSafe(String cropFilter, String query, String healthFilter) {
        try {
            return diseaseDAO.findAll(cropFilter, query, healthFilter);
        } catch (SQLException e) {
            return Collections.emptyList();
        }
    }

    /**
     * Parses a human-readable (crop, disease) pair from a PlantVillage model label
     * when a database lookup is unavailable.
     */
    public static String[] parseLabelParts(String modelLabel) {
        if (modelLabel == null || modelLabel.isBlank()) {
            return new String[]{"Unknown", "Uncertain"};
        }
        String label = modelLabel.trim();

        if (label.startsWith("Healthy ")) {
            String crop = label.replace("Healthy ", "").replace(" Plant", "")
                    .replace("Bell Pepper", "Pepper").replace("Corn (Maize)", "Corn").trim();
            return new String[]{crop, "Healthy Leaf"};
        }

        if (label.contains(" with ")) {
            String[] parts = label.split(" with ", 2);
            String crop = normalizeCropName(parts[0]);
            String disease = parts[1].trim();
            if ("Cercospora and Gray Leaf Spot".equalsIgnoreCase(disease)) {
                disease = "Gray Leaf Spot";
            } else if ("Isariopsis Leaf Spot".equalsIgnoreCase(disease)) {
                disease = "Leaf Blight (Isariopsis Leaf Spot)";
            }
            return new String[]{crop, disease};
        }

        if (label.startsWith("Tomato ")) {
            return new String[]{"Tomato", label.substring("Tomato ".length()).trim()};
        }
        if (label.startsWith("Apple ")) {
            return new String[]{"Apple", label};
        }
        if (label.startsWith("Cedar Apple ")) {
            return new String[]{"Apple", label};
        }

        return new String[]{"Unknown", label};
    }

    public static String normalizeCropName(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Other / Unknown";
        }
        String lower = raw.trim().toLowerCase();
        if (lower.contains("tomato")) return "Tomato";
        if (lower.contains("potato")) return "Potato";
        if (lower.contains("apple")) return "Apple";
        if (lower.contains("grape")) return "Grape";
        if (lower.contains("corn") || lower.contains("maize")) return "Corn";
        if (lower.contains("pepper")) return "Pepper";
        if (lower.contains("blueberry")) return "Blueberry";
        if (lower.contains("cherry")) return "Cherry";
        if (lower.contains("orange")) return "Orange";
        if (lower.contains("peach")) return "Peach";
        if (lower.contains("raspberry")) return "Raspberry";
        if (lower.contains("soybean")) return "Soybean";
        if (lower.contains("squash")) return "Squash";
        if (lower.contains("strawberry")) return "Strawberry";
        return raw.trim();
    }
}
