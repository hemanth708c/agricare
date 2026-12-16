package com.agricare;

import com.agricare.dao.ContactDAO;
import com.agricare.dao.DiseaseDAO;
import com.agricare.dao.ScanHistoryDAO;
import com.agricare.dao.UserDAO;
import com.agricare.model.ContactMessage;
import com.agricare.model.Disease;
import com.agricare.model.ScanHistory;
import com.agricare.model.User;
import com.agricare.util.DBConnection;
import com.agricare.util.PasswordUtil;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseDaoIntegrationTest {

    @BeforeAll
    static void setupH2MySqlDatabase() throws Exception {
        System.setProperty("agricare.db.url",
                "jdbc:h2:mem:agricare_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        System.setProperty("agricare.db.user", "sa");
        System.setProperty("agricare.db.password", "");

        String rawSql = Files.readString(Paths.get("database/agricare.sql"));
        // Strip SQL line comments and MySQL-specific clauses for H2 in-memory verification
        String h2Sql = rawSql
                .replaceAll("(?m)^--.*$", "")
                .replaceAll("(?i)CREATE DATABASE[^;]*;", "")
                .replaceAll("(?i)USE\\s+agricare\\s*;", "")
                .replaceAll("(?i)ENGINE=InnoDB[^;]*;", ";")
                .replaceAll("(?i)ON UPDATE CURRENT_TIMESTAMP", "");

        try (Connection conn = DBConnection.getConnection();
             Statement stmt = conn.createStatement()) {
            for (String statement : h2Sql.split(";\\s*(?:\\r?\\n|$)")) {
                String trimmed = statement.trim();
                if (!trimmed.isEmpty()) {
                    stmt.execute(trimmed);
                }
            }
        }
    }

    @Test
    void diseasesCatalogContainsAll38ClassesAndFiltersProperly() throws Exception {
        DiseaseDAO dao = new DiseaseDAO();
        assertEquals(38, dao.countAll());

        List<Disease> tomatoDiseases = dao.findAll("Tomato", null, "DISEASED");
        assertEquals(9, tomatoDiseases.size());

        List<Disease> blightResults = dao.findAll("ALL", "Late Blight", "ALL");
        assertEquals(2, blightResults.size());

        Optional<Disease> healthyApple = dao.findByModelLabel("Healthy Apple");
        assertTrue(healthyApple.isPresent());
        assertTrue(healthyApple.get().isHealthy());
    }

    @Test
    void scanHistoryCrudAndOwnershipEnforcementWork() throws Exception {
        ScanHistoryDAO dao = new ScanHistoryDAO();
        ScanHistory scan = new ScanHistory();
        scan.setSessionToken("sess_abc123");
        scan.setSelectedCrop("Tomato");
        scan.setPredictedCrop("Tomato");
        scan.setPredictedDisease("Early Blight");
        scan.setModelLabel("Tomato with Early Blight");
        scan.setConfidence(91.45);
        scan.setHealthStatus("DISEASED");
        scan.setLowConfidence(false);
        scan.setDemoMode(false);
        scan.setImageFilename("uuid-test.jpg");
        scan.setOriginalFilename("leaf.jpg");
        scan.setImageMimeType("image/jpeg");

        long id = dao.insert(scan);
        assertTrue(id > 0);

        assertTrue(dao.findByIdForOwner(id, "sess_abc123", null).isPresent());
        assertTrue(dao.findByIdForOwner(id, "wrong_session", null).isEmpty());

        assertFalse(dao.deleteForOwner(id, "wrong_session", null));
        assertTrue(dao.deleteForOwner(id, "sess_abc123", null));
        assertTrue(dao.findByIdForOwner(id, "sess_abc123", null).isEmpty());
    }

    @Test
    void contactMessageAndUserAuthPersistSafely() throws Exception {
        ContactDAO contactDAO = new ContactDAO();
        ContactMessage msg = new ContactMessage();
        msg.setName("Aarav Farmer");
        msg.setEmail("aarav@example.com");
        msg.setSubject("Tomato leaf spots");
        msg.setMessage("Testing AgriCare contact submission persistence.");
        long msgId = contactDAO.insert(msg);
        assertTrue(msgId > 0);

        UserDAO userDAO = new UserDAO();
        User u = new User();
        u.setFullName("Kavya Student");
        u.setEmail("kavya@example.com");
        u.setPasswordHash(PasswordUtil.hashPassword("securePass123"));
        u.setRole("STUDENT");
        long uid = userDAO.createUser(u);
        assertTrue(uid > 0);

        Optional<User> loaded = userDAO.findByEmail("kavya@example.com");
        assertTrue(loaded.isPresent());
        assertTrue(PasswordUtil.verifyPassword("securePass123", loaded.get().getPasswordHash()));
        assertFalse(PasswordUtil.verifyPassword("wrongPass", loaded.get().getPasswordHash()));

        // Google Sign-In user creation & lookup
        User googleUser = userDAO.upsertGoogleUser("Ravi Grower", "ravi.grower@gmail.com", "google-sub-12345");
        assertTrue(googleUser.getId() > 0);
        assertEquals("GOOGLE", googleUser.getAuthProvider());
        assertNull(googleUser.getPasswordHash());
        assertTrue(userDAO.findByGoogleSub("google-sub-12345").isPresent());
    }
}
