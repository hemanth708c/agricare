package com.agricare.controller;

import com.agricare.dao.ScanHistoryDAO;
import com.agricare.model.ScanHistory;
import com.agricare.service.DiseaseInformationService;
import com.agricare.util.ImageValidator;
import com.agricare.util.JsonUtil;
import com.agricare.util.SessionUtil;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Manages scan history listing, detail lookup, filtering, sorting, and deletion.
 */
@WebServlet(name = "HistoryServlet", urlPatterns = {"/api/history", "/api/history/*"})
public class HistoryServlet extends HttpServlet {

    private final ScanHistoryDAO historyDAO = new ScanHistoryDAO();
    private final DiseaseInformationService infoService = new DiseaseInformationService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String sessionToken = SessionUtil.getOrCreateSessionToken(req, resp);
        Long userId = SessionUtil.getAuthenticatedUserId(req);

        try {
            Long requestedId = extractId(req);
            if (requestedId != null) {
                Optional<ScanHistory> scanOpt = historyDAO.findByIdForOwner(requestedId, sessionToken, userId);
                if (scanOpt.isEmpty()) {
                    JsonUtil.writeError(resp, HttpServletResponse.SC_NOT_FOUND, "Scan record not found.");
                    return;
                }
                ScanHistory scan = scanOpt.get();
                if (scan.getDiseaseId() != null) {
                    infoService.getById(scan.getDiseaseId()).ifPresent(scan::setDiseaseInfo);
                } else if (!scan.isLowConfidence()) {
                    infoService.findByModelLabelSafe(scan.getModelLabel()).ifPresent(scan::setDiseaseInfo);
                }
                JsonUtil.writeSuccess(resp, scan);
                return;
            }

            String crop = req.getParameter("crop");
            String query = req.getParameter("q");
            String sort = req.getParameter("sort");

            List<ScanHistory> list = historyDAO.findForOwner(sessionToken, userId, crop, query, sort);
            JsonUtil.writeSuccess(resp, list);
        } catch (SQLException e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "Unable to query scan history: " + e.getMessage());
        }
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String sessionToken = SessionUtil.getOrCreateSessionToken(req, resp);
        Long userId = SessionUtil.getAuthenticatedUserId(req);

        Long id = extractId(req);
        if (id == null) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_BAD_REQUEST, "Scan ID is required.");
            return;
        }

        try {
            Optional<ScanHistory> existing = historyDAO.findByIdForOwner(id, sessionToken, userId);
            if (existing.isEmpty()) {
                JsonUtil.writeError(resp, HttpServletResponse.SC_NOT_FOUND, "Scan record not found or unauthorized.");
                return;
            }

            boolean deleted = historyDAO.deleteForOwner(id, sessionToken, userId);
            if (deleted) {
                try {
                    Path uploadRoot = ImageValidator.ensureUploadDirectory(null);
                    Path imgPath = ImageValidator.resolveSafeUploadPath(uploadRoot, existing.get().getImageFilename());
                    Files.deleteIfExists(imgPath);
                } catch (Exception ignored) {
                    // Record is already removed from DB
                }
                JsonUtil.writeSuccess(resp, Map.of("deleted", true, "id", id));
            } else {
                JsonUtil.writeError(resp, HttpServletResponse.SC_NOT_FOUND, "Scan record could not be deleted.");
            }
        } catch (SQLException e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "Unable to delete scan record: " + e.getMessage());
        }
    }

    private Long extractId(HttpServletRequest req) {
        String pathInfo = req.getPathInfo();
        if (pathInfo != null && pathInfo.length() > 1) {
            String segment = pathInfo.substring(1).trim();
            if (segment.matches("\\d+")) {
                return Long.parseLong(segment);
            }
        }
        String idParam = req.getParameter("id");
        if (idParam != null && idParam.trim().matches("\\d+")) {
            return Long.parseLong(idParam.trim());
        }
        return null;
    }
}
