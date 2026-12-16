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
 * Exposes live system health, ONNX model readiness, database status, and genuine application statistics.
 */
@WebServlet(name = "HealthServlet", urlPatterns = {"/api/health", "/api/stats"})
public class HealthServlet extends HttpServlet {

    private final DiseaseDAO diseaseDAO = new DiseaseDAO();
    private final ScanHistoryDAO historyDAO = new ScanHistoryDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        DiseaseDetectionService ml = DiseaseDetectionService.getInstance();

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

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", "UP");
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

        JsonUtil.writeSuccess(resp, data);
    }
}
