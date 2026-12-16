package com.agricare.controller;

import com.agricare.service.DiseaseDetectionService;
import com.agricare.util.DBConnection;
import com.agricare.util.DatabaseInitializer;
import com.agricare.util.JsonUtil;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Exposes component health (/api/health) and frontend telemetry (/api/stats).
 * /api/health returns HTTP 503 with status="DEGRADED" when the database or ONNX
 * model is unavailable so missing dependencies are never reported as healthy.
 */
@WebServlet(name = "HealthServlet", urlPatterns = {"/api/health", "/api/stats"})
public class HealthServlet extends HttpServlet {

    private static final long STATS_CACHE_TTL_MS = 15_000L;
    private volatile CachedDbStats cachedStats;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        DiseaseDetectionService ml = DiseaseDetectionService.getInstance();
        boolean isHealthEndpoint = "/api/health".equals(req.getServletPath());

        DbSnapshot db = isHealthEndpoint ? queryDbFresh() : getCachedOrQueryDb();

        boolean allHealthy = db.connected && ml.isModelLoaded();
        String appStatus = allHealthy ? "UP" : "DEGRADED";

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", appStatus);
        data.put("healthy", allHealthy);
        data.put("modelLoaded", ml.isModelLoaded());
        data.put("modelStatus", ml.getModelStatusMessage());
        data.put("modelClasses", ml.getClassCount());
        data.put("modelSource", "onnx-community/mobilenet_v2_1.0_224-plant-disease-identification-ONNX");
        data.put("databaseConnected", db.connected);
        data.put("databaseStatus", db.statusMessage);
        data.put("totalDiseases", db.totalDiseases);
        data.put("supportedCrops", db.supportedCrops);
        data.put("totalScans", db.totalScans);
        data.put("primaryCropsCount", 6);

        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("success", isHealthEndpoint ? allHealthy : true);
        envelope.put("data", data);

        int statusCode = (isHealthEndpoint && !allHealthy)
                ? HttpServletResponse.SC_SERVICE_UNAVAILABLE
                : HttpServletResponse.SC_OK;
        JsonUtil.writeJson(resp, statusCode, envelope);
    }

    private DbSnapshot getCachedOrQueryDb() {
        CachedDbStats current = this.cachedStats;
        long now = System.currentTimeMillis();
        if (current != null && (now - current.timestampMs) < STATS_CACHE_TTL_MS) {
            return current.snapshot;
        }
        DbSnapshot fresh = queryDbFresh();
        this.cachedStats = new CachedDbStats(now, fresh);
        return fresh;
    }

    private DbSnapshot queryDbFresh() {
        try (Connection conn = DBConnection.getConnection()) {
            if (conn == null || !conn.isValid(2)) {
                return new DbSnapshot(false, "Disconnected: Database connection check returned invalid.", 0, 0, 0);
            }
            if (!DatabaseInitializer.isSchemaVerified()) {
                try {
                    DatabaseInitializer.ensureSchemaInitialized(conn);
                } catch (IOException ignored) {
                }
            }
            String status = "Connected (" + conn.getMetaData().getDatabaseProductName() + " "
                    + conn.getMetaData().getDatabaseProductVersion() + ")";
            int totalDiseases = queryScalarInt(conn, "SELECT COUNT(*) FROM diseases");
            int supportedCrops = queryScalarInt(conn, "SELECT COUNT(DISTINCT crop_name) FROM diseases");
            int totalScans = queryScalarInt(conn, "SELECT COUNT(*) FROM scan_history");
            return new DbSnapshot(true, status, totalDiseases, supportedCrops, totalScans);
        } catch (SQLException e) {
            String msg = e.getMessage();
            if (msg == null || msg.isBlank()) {
                msg = "Database connection failed.";
            } else {
                int nl = msg.indexOf('\n');
                msg = nl > 0 ? msg.substring(0, nl).trim() : msg.trim();
            }
            return new DbSnapshot(false, "Disconnected: " + msg, 0, 0, 0);
        }
    }

    private int queryScalarInt(Connection conn, String sql) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private static final class DbSnapshot {
        final boolean connected;
        final String statusMessage;
        final int totalDiseases;
        final int supportedCrops;
        final int totalScans;

        DbSnapshot(boolean connected, String statusMessage, int totalDiseases, int supportedCrops, int totalScans) {
            this.connected = connected;
            this.statusMessage = statusMessage;
            this.totalDiseases = totalDiseases;
            this.supportedCrops = supportedCrops;
            this.totalScans = totalScans;
        }
    }

    private static final class CachedDbStats {
        final long timestampMs;
        final DbSnapshot snapshot;

        CachedDbStats(long timestampMs, DbSnapshot snapshot) {
            this.timestampMs = timestampMs;
            this.snapshot = snapshot;
        }
    }
}
