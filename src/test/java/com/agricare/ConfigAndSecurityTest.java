package com.agricare;

import com.agricare.controller.HealthServlet;
import com.agricare.dao.DiseaseDAO;
import com.agricare.dao.ScanHistoryDAO;
import com.agricare.dao.UserDAO;
import com.agricare.model.ScanHistory;
import com.agricare.model.User;
import com.agricare.util.DBConnection;
import com.agricare.util.DatabaseInitializer;
import com.agricare.util.PasswordUtil;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ConfigAndSecurityTest {

    @AfterEach
    void clearDbProps() {
        System.clearProperty("agricare.db.url");
        System.clearProperty("agricare.db.user");
        System.clearProperty("agricare.db.password");
    }

    @Test
    void rejectsPlaceholderCredentialsWithoutLeakingSecrets() {
        System.setProperty("agricare.db.url", "jdbc:mysql://cloud.example.com:3306/agricare");
        System.setProperty("agricare.db.user", "avnadmin");
        System.setProperty("agricare.db.password", "pending");

        SQLException ex = assertThrows(SQLException.class, DBConnection::getConnection);
        assertTrue(ex.getMessage().contains("AGRICARE_DB_PASSWORD"));
        assertFalse(ex.getMessage().contains("pending"));
    }

    @Test
    void normalizesCloudMysqlUriToJdbcWithSsl() throws Exception {
        System.setProperty("agricare.db.url", "mysql://avnadmin:topsecret@db.aivencloud.com:21895/defaultdb?ssl-mode=REQUIRED");
        System.clearProperty("agricare.db.user");
        System.clearProperty("agricare.db.password");

        var method = DBConnection.class.getDeclaredMethod("resolveConfig");
        method.setAccessible(true);
        Object cfg = method.invoke(null);

        var urlField = cfg.getClass().getDeclaredField("url");
        var userField = cfg.getClass().getDeclaredField("user");
        var passField = cfg.getClass().getDeclaredField("password");
        urlField.setAccessible(true);
        userField.setAccessible(true);
        passField.setAccessible(true);

        String url = (String) urlField.get(cfg);
        assertTrue(url.startsWith("jdbc:mysql://db.aivencloud.com:21895/defaultdb"));
        assertTrue(url.contains("sslMode=REQUIRED"));
        assertTrue(url.contains("serverTimezone=UTC"));
        assertTrue(url.contains("connectTimeout=3000"));
        assertEquals("avnadmin", userField.get(cfg));
        assertEquals("topsecret", passField.get(cfg));

        System.setProperty("agricare.db.url", "jdbc:mysql://db.aivencloud.com:21895/defaultdb?ssl-mode=REQUIRED");
        var cfg2 = method.invoke(null);
        String url2 = (String) urlField.get(cfg2);
        assertTrue(url2.contains("sslMode=REQUIRED"));
        assertTrue(url2.contains("connectTimeout=3000"));
        assertTrue(url2.contains("serverTimezone=UTC"));
    }

    @Test
    void schemaInitializerIsIdempotentAndEnforcesUserScanIsolation() throws Exception {
        String h2Url = "jdbc:h2:mem:agricare_init_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
        System.setProperty("agricare.db.url", h2Url);
        System.setProperty("agricare.db.user", "sa");
        System.setProperty("agricare.db.password", "");

        try (Connection conn = DriverManager.getConnection(h2Url, "sa", "")) {
            DatabaseInitializer.ensureSchemaInitialized(conn);
            DatabaseInitializer.ensureSchemaInitialized(conn);
        }

        DiseaseDAO diseaseDAO = new DiseaseDAO();
        assertEquals(38, diseaseDAO.countAll());

        UserDAO userDAO = new UserDAO();
        User u1 = new User();
        u1.setFullName("Farmer One");
        u1.setEmail("farmer1@example.com");
        u1.setPasswordHash(PasswordUtil.hashPassword("secret123"));
        u1.setRole("FARMER");
        long uid1 = userDAO.createUser(u1);

        User u2 = new User();
        u2.setFullName("Farmer Two");
        u2.setEmail("farmer2@example.com");
        u2.setPasswordHash(PasswordUtil.hashPassword("secret123"));
        u2.setRole("FARMER");
        long uid2 = userDAO.createUser(u2);

        ScanHistoryDAO scanDAO = new ScanHistoryDAO();
        ScanHistory user1Scan = new ScanHistory();
        user1Scan.setSessionToken("shared_browser_session");
        user1Scan.setUserId(uid1);
        user1Scan.setSelectedCrop("Tomato");
        user1Scan.setPredictedCrop("Tomato");
        user1Scan.setPredictedDisease("Early Blight");
        user1Scan.setModelLabel("Tomato with Early Blight");
        user1Scan.setConfidence(89.5);
        user1Scan.setHealthStatus("DISEASED");
        user1Scan.setImageFilename("user1-leaf.png");
        user1Scan.setOriginalFilename("leaf.png");
        user1Scan.setImageMimeType("image/png");
        long scanId = scanDAO.insert(user1Scan);

        // User 2 on the exact same browser session token cannot see, fetch, or delete User 1's scan
        List<ScanHistory> user2Scans = scanDAO.findForOwner("shared_browser_session", uid2, "ALL", null, "newest");
        assertTrue(user2Scans.isEmpty());
        assertTrue(scanDAO.findByIdForOwner(scanId, "shared_browser_session", uid2).isEmpty());
        assertFalse(scanDAO.deleteForOwner(scanId, "shared_browser_session", uid2));

        // User 1 can access and delete their own scan
        assertTrue(scanDAO.findByIdForOwner(scanId, "shared_browser_session", uid1).isPresent());
        assertTrue(scanDAO.deleteForOwner(scanId, "shared_browser_session", uid1));
    }

    @Test
    void healthServletReportsDegraded503WhenDbMissingAndUp200WhenHealthy() throws Exception {
        HealthServlet servlet = new HealthServlet();

        // Case 1: DB unconfigured -> 503 + status="DEGRADED" + healthy=false
        System.setProperty("agricare.db.url", "jdbc:mysql://cloud.example.com:3306/agricare");
        System.setProperty("agricare.db.user", "avnadmin");
        System.setProperty("agricare.db.password", "pending");

        AtomicInteger code1 = new AtomicInteger();
        String body1 = invokeHealthGet(servlet, "/api/health", code1);
        assertEquals(503, code1.get());
        JsonObject json1 = JsonParser.parseString(body1).getAsJsonObject();
        assertFalse(json1.get("success").getAsBoolean());
        JsonObject data1 = json1.getAsJsonObject("data");
        assertEquals("DEGRADED", data1.get("status").getAsString());
        assertFalse(data1.get("healthy").getAsBoolean());
        assertFalse(data1.get("databaseConnected").getAsBoolean());
        assertTrue(data1.get("modelLoaded").getAsBoolean());
        assertEquals(38, data1.get("modelClasses").getAsInt());

        // Case 2: DB connected + ONNX loaded -> 200 + status="UP" + healthy=true
        String h2Url = "jdbc:h2:mem:agricare_health_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
        System.setProperty("agricare.db.url", h2Url);
        System.setProperty("agricare.db.user", "sa");
        System.setProperty("agricare.db.password", "");
        try (Connection conn = DriverManager.getConnection(h2Url, "sa", "")) {
            DatabaseInitializer.ensureSchemaInitialized(conn);
        }

        AtomicInteger code2 = new AtomicInteger();
        String body2 = invokeHealthGet(servlet, "/api/health", code2);
        assertEquals(200, code2.get());
        JsonObject json2 = JsonParser.parseString(body2).getAsJsonObject();
        assertTrue(json2.get("success").getAsBoolean());
        JsonObject data2 = json2.getAsJsonObject("data");
        assertEquals("UP", data2.get("status").getAsString());
        assertTrue(data2.get("healthy").getAsBoolean());
        assertTrue(data2.get("databaseConnected").getAsBoolean());
        assertEquals(38, data2.get("totalDiseases").getAsInt());
    }

    private String invokeHealthGet(HealthServlet servlet, String servletPath, AtomicInteger statusOut) throws Exception {
        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw);

        HttpServletRequest req = (HttpServletRequest) Proxy.newProxyInstance(
                HttpServletRequest.class.getClassLoader(),
                new Class[]{HttpServletRequest.class},
                (proxy, method, args) -> "getServletPath".equals(method.getName()) ? servletPath : null
        );
        HttpServletResponse resp = (HttpServletResponse) Proxy.newProxyInstance(
                HttpServletResponse.class.getClassLoader(),
                new Class[]{HttpServletResponse.class},
                (proxy, method, args) -> {
                    if ("setStatus".equals(method.getName())) {
                        statusOut.set((Integer) args[0]);
                    } else if ("getWriter".equals(method.getName())) {
                        return pw;
                    }
                    return null;
                }
        );

        var doGet = HealthServlet.class.getDeclaredMethod("doGet", HttpServletRequest.class, HttpServletResponse.class);
        doGet.setAccessible(true);
        doGet.invoke(servlet, req, resp);
        pw.flush();
        return sw.toString();
    }
}
