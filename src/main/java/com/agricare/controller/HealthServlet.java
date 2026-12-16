package com.agricare.controller;

import com.agricare.dao.DiseaseDAO;
import com.agricare.dao.ScanHistoryDAO;
import com.agricare.service.DiseaseDetectionService;
import com.agricare.util.DBConnection;
import com.agricare.util.JsonUtil;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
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

    private final DiseaseDAO diseaseDAO = new DiseaseDAO();
    private final ScanHistoryDAO historyDAO = new ScanHistoryDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        DiseaseDetectionService ml = DiseaseDetectionService.getInstance();
        boolean isHealthEndpoint = "/api/health".equals(req.getServletPath());

        boolean dbAvailable = DBConnection.isDatabaseAvailable();
        int totalDiseases = 0;
        int supportedCrops = 0;
        int totalScans = 0;

        if (dbAvailable) {
            try {
                totalDiseases = diseaseDAO.countAll();
                supportedCrops = diseaseDAO.countDistinctCrops();
                totalScans = historyDAO.countAllScans();
            } catch (SQLException ignored) {
                dbAvailable = false;
            }
        }

        boolean allHealthy = dbAvailable && ml.isModelLoaded();
        String appStatus = allHealthy ? "UP" : "DEGRADED";

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", appStatus);
        data.put("healthy", allHealthy);
        data.put("modelLoaded", ml.isModelLoaded());
        data.put("modelStatus", ml.getModelStatusMessage());
        data.put("modelClasses", ml.getClassCount());
        data.put("modelSource", "onnx-community/mobilenet_v2_1.0_224-plant-disease-identification-ONNX");
        data.put("databaseConnected", dbAvailable);
        data.put("databaseStatus", DBConnection.getDiagnosticStatus());
        data.put("totalDiseases", totalDiseases);
        data.put("supportedCrops", supportedCrops);
        data.put("totalScans", totalScans);
        data.put("primaryCropsCount", 6);

        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("success", isHealthEndpoint ? allHealthy : true);
        envelope.put("data", data);

        int statusCode = (isHealthEndpoint && !allHealthy)
                ? HttpServletResponse.SC_SERVICE_UNAVAILABLE
                : HttpServletResponse.SC_OK;
        JsonUtil.writeJson(resp, statusCode, envelope);
    }
}
