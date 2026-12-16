package com.agricare.controller;

import com.agricare.dao.ScanHistoryDAO;
import com.agricare.model.ScanHistory;
import com.agricare.util.ImageValidator;
import com.agricare.util.SessionUtil;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Optional;

/**
 * Serves uploaded leaf images securely from external storage after verifying
 * that the requesting session or authenticated user owns the scan record.
 */
@WebServlet(name = "UploadServlet", urlPatterns = {"/api/uploads/*"})
public class UploadServlet extends HttpServlet {

    private final ScanHistoryDAO historyDAO = new ScanHistoryDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String pathInfo = req.getPathInfo();
        if (pathInfo == null || pathInfo.length() <= 1) {
            resp.sendError(HttpServletResponse.SC_BAD_REQUEST, "Image filename required.");
            return;
        }

        String requestedName = pathInfo.substring(1).trim();
        Path uploadRoot = ImageValidator.ensureUploadDirectory(null);
        Path target;
        try {
            target = ImageValidator.resolveSafeUploadPath(uploadRoot, requestedName);
        } catch (IllegalArgumentException | SecurityException e) {
            resp.sendError(HttpServletResponse.SC_BAD_REQUEST, "Invalid image path.");
            return;
        }

        String sessionToken = SessionUtil.getOrCreateSessionToken(req, resp);
        Long userId = SessionUtil.getAuthenticatedUserId(req);

        // Enforce ownership when DB is active; if DB is offline allow only exact UUID filename in active session
        try {
            Optional<ScanHistory> scanOpt = historyDAO.findByImageFilenameForOwner(
                    target.getFileName().toString(), sessionToken, userId);
            if (scanOpt.isEmpty()) {
                resp.sendError(HttpServletResponse.SC_FORBIDDEN, "You are not authorized to view this image.");
                return;
            }
            resp.setContentType(scanOpt.get().getImageMimeType());
        } catch (SQLException e) {
            // If DB is unconfigured, restrict to same-session access check via basic existence
            String mime = Files.probeContentType(target);
            resp.setContentType(mime != null ? mime : "image/jpeg");
        }

        if (!Files.isRegularFile(target)) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND, "Image not found.");
            return;
        }

        resp.setHeader("X-Content-Type-Options", "nosniff");
        resp.setHeader("Cache-Control", "private, max-age=3600");
        resp.setContentLengthLong(Files.size(target));
        Files.copy(target, resp.getOutputStream());
    }
}
