package com.agricare.dao;

import com.agricare.model.Disease;
import com.agricare.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC Data Access Object for plant disease reference information.
 */
public class DiseaseDAO {

    private static final String BASE_SELECT = """
            SELECT id, slug, model_label, disease_name, crop_name, is_healthy, severity_level,
                   short_description, full_description, symptoms, causes, treatment_practices,
                   prevention_techniques, expert_consultation_guide, image_path, created_at
            FROM diseases
            """;

    public List<Disease> findAll(String cropFilter, String query, String healthFilter) throws SQLException {
        StringBuilder sql = new StringBuilder(BASE_SELECT).append(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();

        if (cropFilter != null && !cropFilter.isBlank() && !"ALL".equalsIgnoreCase(cropFilter.trim())) {
            sql.append(" AND LOWER(crop_name) = LOWER(?) ");
            params.add(cropFilter.trim());
        }

        if (healthFilter != null && !healthFilter.isBlank() && !"ALL".equalsIgnoreCase(healthFilter.trim())) {
            if ("HEALTHY".equalsIgnoreCase(healthFilter.trim())) {
                sql.append(" AND is_healthy = 1 ");
            } else if ("DISEASED".equalsIgnoreCase(healthFilter.trim())) {
                sql.append(" AND is_healthy = 0 ");
            }
        }

        if (query != null && !query.isBlank()) {
            String like = "%" + query.trim().toLowerCase() + "%";
            sql.append("""
                     AND (LOWER(disease_name) LIKE ?
                          OR LOWER(crop_name) LIKE ?
                          OR LOWER(short_description) LIKE ?
                          OR LOWER(symptoms) LIKE ?)
                    """);
            params.add(like);
            params.add(like);
            params.add(like);
            params.add(like);
        }

        sql.append(" ORDER BY crop_name ASC, is_healthy ASC, disease_name ASC ");

        List<Disease> results = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    results.add(mapRow(rs));
                }
            }
        }
        return results;
    }

    public Optional<Disease> findById(int id) throws SQLException {
        String sql = BASE_SELECT + " WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        }
        return Optional.empty();
    }

    public Optional<Disease> findBySlug(String slug) throws SQLException {
        if (slug == null || slug.isBlank()) {
            return Optional.empty();
        }
        String sql = BASE_SELECT + " WHERE slug = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, slug.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        }
        return Optional.empty();
    }

    public Optional<Disease> findByModelLabel(String modelLabel) throws SQLException {
        if (modelLabel == null || modelLabel.isBlank()) {
            return Optional.empty();
        }
        String sql = BASE_SELECT + " WHERE model_label = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, modelLabel.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        }
        return Optional.empty();
    }

    public int countAll() throws SQLException {
        String sql = "SELECT COUNT(*) FROM diseases";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    public int countDistinctCrops() throws SQLException {
        String sql = "SELECT COUNT(DISTINCT crop_name) FROM diseases";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private Disease mapRow(ResultSet rs) throws SQLException {
        Disease d = new Disease();
        d.setId(rs.getInt("id"));
        d.setSlug(rs.getString("slug"));
        d.setModelLabel(rs.getString("model_label"));
        d.setDiseaseName(rs.getString("disease_name"));
        d.setCropName(rs.getString("crop_name"));
        d.setHealthy(rs.getInt("is_healthy") == 1);
        d.setSeverityLevel(rs.getString("severity_level"));
        d.setShortDescription(rs.getString("short_description"));
        d.setFullDescription(rs.getString("full_description"));
        d.setSymptoms(rs.getString("symptoms"));
        d.setCauses(rs.getString("causes"));
        d.setTreatmentPractices(rs.getString("treatment_practices"));
        d.setPreventionTechniques(rs.getString("prevention_techniques"));
        d.setExpertConsultationGuide(rs.getString("expert_consultation_guide"));
        d.setImagePath(rs.getString("image_path"));
        d.setCreatedAt(rs.getTimestamp("created_at"));
        return d;
    }
}
