package com.agricare.dao;

import com.agricare.model.ScanHistory;
import com.agricare.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC Data Access Object for persisting and querying scan_history records.
 */
public class ScanHistoryDAO {

    public long insert(ScanHistory scan) throws SQLException {
        String sql = """
                INSERT INTO scan_history (
                    session_token, user_id, disease_id, selected_crop, predicted_crop,
                    predicted_disease, model_label, confidence, health_status, low_confidence,
                    demo_mode, top_predictions_json, image_filename, original_filename,
                    image_mime_type, scan_notes
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, scan.getSessionToken());
            if (scan.getUserId() != null) {
                ps.setLong(2, scan.getUserId());
            } else {
                ps.setNull(2, Types.BIGINT);
            }
            if (scan.getDiseaseId() != null) {
                ps.setInt(3, scan.getDiseaseId());
            } else {
                ps.setNull(3, Types.INTEGER);
            }
            ps.setString(4, scan.getSelectedCrop());
            ps.setString(5, scan.getPredictedCrop());
            ps.setString(6, scan.getPredictedDisease());
            ps.setString(7, scan.getModelLabel());
            ps.setDouble(8, scan.getConfidence());
            ps.setString(9, scan.getHealthStatus());
            ps.setInt(10, scan.isLowConfidence() ? 1 : 0);
            ps.setInt(11, scan.isDemoMode() ? 1 : 0);
            ps.setString(12, scan.getTopPredictionsJson());
            ps.setString(13, scan.getImageFilename());
            ps.setString(14, scan.getOriginalFilename());
            ps.setString(15, scan.getImageMimeType());
            ps.setString(16, scan.getScanNotes());

            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    long generatedId = keys.getLong(1);
                    scan.setId(generatedId);
                    return generatedId;
                }
            }
        }
        return -1L;
    }

    public List<ScanHistory> findForOwner(
            String sessionToken, Long userId, String cropFilter, String query, String sortOrder) throws SQLException {

        StringBuilder sql = new StringBuilder("""
                SELECT id, session_token, user_id, disease_id, selected_crop, predicted_crop,
                       predicted_disease, model_label, confidence, health_status, low_confidence,
                       demo_mode, top_predictions_json, image_filename, original_filename,
                       image_mime_type, scan_notes, created_at
                FROM scan_history
                WHERE (
                """);

        List<Object> params = new ArrayList<>();
        if (userId != null) {
            sql.append(" user_id = ? OR (user_id IS NULL AND session_token = ?) ");
            params.add(userId);
            params.add(sessionToken);
        } else {
            sql.append(" user_id IS NULL AND session_token = ? ");
            params.add(sessionToken);
        }
        sql.append(") ");

        if (cropFilter != null && !cropFilter.isBlank() && !"ALL".equalsIgnoreCase(cropFilter.trim())) {
            sql.append(" AND LOWER(predicted_crop) = LOWER(?) ");
            params.add(cropFilter.trim());
        }

        if (query != null && !query.isBlank()) {
            String like = "%" + query.trim().toLowerCase() + "%";
            sql.append(" AND (LOWER(predicted_disease) LIKE ? OR LOWER(predicted_crop) LIKE ?) ");
            params.add(like);
            params.add(like);
        }

        // Strict whitelist for ORDER BY
        String orderClause = " ORDER BY created_at DESC, id DESC ";
        if ("oldest".equalsIgnoreCase(sortOrder)) {
            orderClause = " ORDER BY created_at ASC, id ASC ";
        } else if ("confidence_desc".equalsIgnoreCase(sortOrder)) {
            orderClause = " ORDER BY confidence DESC, created_at DESC ";
        } else if ("confidence_asc".equalsIgnoreCase(sortOrder)) {
            orderClause = " ORDER BY confidence ASC, created_at DESC ";
        }
        sql.append(orderClause);

        List<ScanHistory> items = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(mapRow(rs));
                }
            }
        }
        return items;
    }

    public Optional<ScanHistory> findByIdForOwner(long id, String sessionToken, Long userId) throws SQLException {
        StringBuilder sql = new StringBuilder("""
                SELECT id, session_token, user_id, disease_id, selected_crop, predicted_crop,
                       predicted_disease, model_label, confidence, health_status, low_confidence,
                       demo_mode, top_predictions_json, image_filename, original_filename,
                       image_mime_type, scan_notes, created_at
                FROM scan_history
                WHERE id = ? AND (
                """);
        if (userId != null) {
            sql.append(" user_id = ? OR (user_id IS NULL AND session_token = ?) ) ");
        } else {
            sql.append(" user_id IS NULL AND session_token = ? ) ");
        }

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            ps.setLong(1, id);
            if (userId != null) {
                ps.setLong(2, userId);
                ps.setString(3, sessionToken);
            } else {
                ps.setString(2, sessionToken);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        }
        return Optional.empty();
    }

    public Optional<ScanHistory> findByImageFilenameForOwner(String filename, String sessionToken, Long userId) throws SQLException {
        StringBuilder sql = new StringBuilder("""
                SELECT id, session_token, user_id, disease_id, selected_crop, predicted_crop,
                       predicted_disease, model_label, confidence, health_status, low_confidence,
                       demo_mode, top_predictions_json, image_filename, original_filename,
                       image_mime_type, scan_notes, created_at
                FROM scan_history
                WHERE image_filename = ? AND (
                """);
        if (userId != null) {
            sql.append(" user_id = ? OR (user_id IS NULL AND session_token = ?) ) ");
        } else {
            sql.append(" user_id IS NULL AND session_token = ? ) ");
        }

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            ps.setString(1, filename);
            if (userId != null) {
                ps.setLong(2, userId);
                ps.setString(3, sessionToken);
            } else {
                ps.setString(2, sessionToken);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        }
        return Optional.empty();
    }

    public boolean deleteForOwner(long id, String sessionToken, Long userId) throws SQLException {
        StringBuilder sql = new StringBuilder("DELETE FROM scan_history WHERE id = ? AND (");
        if (userId != null) {
            sql.append(" user_id = ? OR (user_id IS NULL AND session_token = ?) ) ");
        } else {
            sql.append(" user_id IS NULL AND session_token = ? ) ");
        }

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            ps.setLong(1, id);
            if (userId != null) {
                ps.setLong(2, userId);
                ps.setString(3, sessionToken);
            } else {
                ps.setString(2, sessionToken);
            }
            return ps.executeUpdate() > 0;
        }
    }

    public void attachSessionScansToUser(String sessionToken, long userId) throws SQLException {
        if (sessionToken == null || sessionToken.isBlank()) {
            return;
        }
        String sql = "UPDATE scan_history SET user_id = ? WHERE session_token = ? AND user_id IS NULL";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setString(2, sessionToken);
            ps.executeUpdate();
        }
    }

    public int countAllScans() throws SQLException {
        String sql = "SELECT COUNT(*) FROM scan_history";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private ScanHistory mapRow(ResultSet rs) throws SQLException {
        ScanHistory s = new ScanHistory();
        s.setId(rs.getLong("id"));
        s.setSessionToken(rs.getString("session_token"));
        long uid = rs.getLong("user_id");
        s.setUserId(rs.wasNull() ? null : uid);
        int did = rs.getInt("disease_id");
        s.setDiseaseId(rs.wasNull() ? null : did);
        s.setSelectedCrop(rs.getString("selected_crop"));
        s.setPredictedCrop(rs.getString("predicted_crop"));
        s.setPredictedDisease(rs.getString("predicted_disease"));
        s.setModelLabel(rs.getString("model_label"));
        s.setConfidence(rs.getDouble("confidence"));
        s.setHealthStatus(rs.getString("health_status"));
        s.setLowConfidence(rs.getInt("low_confidence") == 1);
        s.setDemoMode(rs.getInt("demo_mode") == 1);
        s.setTopPredictionsJson(rs.getString("top_predictions_json"));
        s.setImageFilename(rs.getString("image_filename"));
        s.setOriginalFilename(rs.getString("original_filename"));
        s.setImageMimeType(rs.getString("image_mime_type"));
        s.setScanNotes(rs.getString("scan_notes"));
        s.setCreatedAt(rs.getTimestamp("created_at"));
        s.setImageUrl("api/uploads/" + s.getImageFilename());
        return s;
    }
}
