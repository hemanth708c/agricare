package com.agricare.controller;

import com.agricare.dao.ScanHistoryDAO;
import com.agricare.dao.UserDAO;
import com.agricare.model.User;
import com.agricare.service.GoogleTokenVerifier;
import com.agricare.util.JsonUtil;
import com.agricare.util.OAuthConfig;
import com.agricare.util.PasswordUtil;
import com.agricare.util.SessionUtil;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Authentication module supporting local registration/sign-in, Sign in with Google
 * (Google Identity Services ID Token verification), sign-out, and session scan linking.
 */
@WebServlet(name = "AuthServlet", urlPatterns = {"/api/auth/*"})
public class AuthServlet extends HttpServlet {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private final UserDAO userDAO = new UserDAO();
    private final ScanHistoryDAO historyDAO = new ScanHistoryDAO();
    private final GoogleTokenVerifier googleTokenVerifier = new GoogleTokenVerifier();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String action = req.getPathInfo() == null ? "/me" : req.getPathInfo();

        if ("/google-config".equals(action)) {
            String clientId = OAuthConfig.getGoogleClientId();
            Map<String, Object> cfg = new LinkedHashMap<>();
            cfg.put("googleEnabled", clientId != null);
            cfg.put("clientId", clientId);
            JsonUtil.writeSuccess(resp, cfg);
            return;
        }

        if (!"/me".equals(action)) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_NOT_FOUND, "Unknown auth endpoint.");
            return;
        }

        Long userId = SessionUtil.getAuthenticatedUserId(req);
        if (userId == null) {
            JsonUtil.writeSuccess(resp, Map.of("authenticated", false));
            return;
        }

        try {
            Optional<User> userOpt = userDAO.findById(userId);
            if (userOpt.isEmpty()) {
                JsonUtil.writeSuccess(resp, Map.of("authenticated", false));
                return;
            }
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("authenticated", true);
            body.put("user", sanitizeUser(userOpt.get()));
            JsonUtil.writeSuccess(resp, body);
        } catch (SQLException e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_SERVICE_UNAVAILABLE, "Database unavailable.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String action = req.getPathInfo() == null ? "" : req.getPathInfo();
        switch (action) {
            case "/register" -> handleRegister(req, resp);
            case "/login" -> handleLogin(req, resp);
            case "/google" -> handleGoogleSignIn(req, resp);
            case "/logout" -> handleLogout(req, resp);
            default -> JsonUtil.writeError(resp, HttpServletResponse.SC_NOT_FOUND, "Unknown auth action.");
        }
    }

    private void handleRegister(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        JsonObject payload = parseBody(req);
        if (payload == null) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_BAD_REQUEST, "Invalid JSON request body.");
            return;
        }

        String fullName = str(payload, "fullName");
        String email = str(payload, "email").toLowerCase();
        String password = str(payload, "password");
        String role = str(payload, "role").toUpperCase();
        if (!role.equals("FARMER") && !role.equals("STUDENT") && !role.equals("AGRONOMIST")) {
            role = "FARMER";
        }

        if (fullName.length() < 2 || fullName.length() > 120) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_BAD_REQUEST, "Full name must be 2-120 characters.");
            return;
        }
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_BAD_REQUEST, "Please enter a valid email address.");
            return;
        }
        if (password.length() < 6) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_BAD_REQUEST, "Password must be at least 6 characters.");
            return;
        }

        try {
            if (userDAO.findByEmail(email).isPresent()) {
                JsonUtil.writeError(resp, HttpServletResponse.SC_CONFLICT, "An account with this email already exists.");
                return;
            }

            User user = new User();
            user.setFullName(fullName);
            user.setEmail(email);
            user.setPasswordHash(PasswordUtil.hashPassword(password));
            user.setAuthProvider("LOCAL");
            user.setRole(role);

            long id = userDAO.createUser(user);
            signInUser(req, resp, id);

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("authenticated", true);
            body.put("user", sanitizeUser(user));
            JsonUtil.writeSuccess(resp, body);
        } catch (SQLException e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "Registration failed because the database is unavailable: " + e.getMessage());
        }
    }

    private void handleLogin(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        JsonObject payload = parseBody(req);
        if (payload == null) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_BAD_REQUEST, "Invalid JSON request body.");
            return;
        }

        String email = str(payload, "email").toLowerCase();
        String password = str(payload, "password");

        try {
            Optional<User> userOpt = userDAO.findByEmail(email);
            if (userOpt.isEmpty()) {
                JsonUtil.writeError(resp, HttpServletResponse.SC_UNAUTHORIZED, "Invalid email or password.");
                return;
            }

            User user = userOpt.get();
            if (user.getPasswordHash() == null || user.getPasswordHash().isBlank()) {
                JsonUtil.writeError(resp, HttpServletResponse.SC_UNAUTHORIZED,
                        "This account uses Sign in with Google. Please continue with Google.");
                return;
            }

            if (!PasswordUtil.verifyPassword(password, user.getPasswordHash())) {
                JsonUtil.writeError(resp, HttpServletResponse.SC_UNAUTHORIZED, "Invalid email or password.");
                return;
            }

            signInUser(req, resp, user.getId());

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("authenticated", true);
            body.put("user", sanitizeUser(user));
            JsonUtil.writeSuccess(resp, body);
        } catch (SQLException e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "Sign-in unavailable: " + e.getMessage());
        }
    }

    private void handleGoogleSignIn(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String clientId = OAuthConfig.getGoogleClientId();
        if (clientId == null) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "Google Sign-In is not configured on the server. Set AGRICARE_GOOGLE_CLIENT_ID or config/oauth.properties.");
            return;
        }

        JsonObject payload = parseBody(req);
        if (payload == null) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_BAD_REQUEST, "Invalid JSON request body.");
            return;
        }

        String credential = str(payload, "credential");
        GoogleTokenVerifier.GoogleUser googleUser;
        try {
            googleUser = googleTokenVerifier.verify(credential, clientId);
        } catch (IllegalArgumentException | SecurityException e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_UNAUTHORIZED, e.getMessage());
            return;
        } catch (IOException e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_BAD_GATEWAY,
                    "Unable to verify Google Sign-In token: " + e.getMessage());
            return;
        }

        try {
            User user = userDAO.upsertGoogleUser(
                    googleUser.getFullName(),
                    googleUser.getEmail(),
                    googleUser.getSubject()
            );
            signInUser(req, resp, user.getId());

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("authenticated", true);
            body.put("user", sanitizeUser(user));
            JsonUtil.writeSuccess(resp, body);
        } catch (SQLException e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "Google sign-in failed because the database is unavailable: " + e.getMessage());
        }
    }

    private void signInUser(HttpServletRequest req, HttpServletResponse resp, long userId) throws SQLException {
        String sessionToken = SessionUtil.getOrCreateSessionToken(req, resp);
        req.getSession(true).setAttribute(SessionUtil.SESSION_ATTR_USER_ID, userId);
        historyDAO.attachSessionScansToUser(sessionToken, userId);
    }

    private void handleLogout(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        HttpSession session = req.getSession(false);
        if (session != null) {
            session.removeAttribute(SessionUtil.SESSION_ATTR_USER_ID);
        }
        JsonUtil.writeSuccess(resp, Map.of("authenticated", false));
    }

    private JsonObject parseBody(HttpServletRequest req) throws IOException {
        String raw = req.getReader().lines().collect(Collectors.joining("\n"));
        try {
            return JsonParser.parseString(raw).getAsJsonObject();
        } catch (Exception e) {
            return null;
        }
    }

    private String str(JsonObject obj, String key) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) {
            return "";
        }
        return obj.get(key).getAsString().trim();
    }

    private Map<String, Object> sanitizeUser(User u) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", u.getId());
        map.put("fullName", u.getFullName());
        map.put("email", u.getEmail());
        map.put("role", u.getRole());
        map.put("authProvider", u.getAuthProvider() != null ? u.getAuthProvider() : "LOCAL");
        return map;
    }
}
