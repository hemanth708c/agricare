package com.agricare.util;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Safely and idempotently initializes missing AgriCare tables and seed data
 * using database/agricare.sql as the single source of truth, without deleting
 * or overwriting any existing production records.
 */
public final class DatabaseInitializer {

    private static volatile boolean schemaVerified = false;

    private DatabaseInitializer() {
    }

    public static boolean isSchemaVerified() {
        return schemaVerified;
    }

    public static boolean ensureSchemaInitialized() {
        if (schemaVerified) {
            return true;
        }
        try (Connection conn = DBConnection.getConnection()) {
            if (conn == null || !conn.isValid(3)) {
                System.err.println("[AgriCare] Database schema check skipped: connection invalid.");
                return false;
            }
            ensureSchemaInitialized(conn);
            System.out.println("[AgriCare] Database schema verified/initialized.");
            return true;
        } catch (Exception e) {
            System.err.println("[AgriCare] Database schema check deferred: " + e.getMessage());
            return false;
        }
    }

    public static synchronized void ensureSchemaInitialized(Connection conn) throws SQLException, IOException {
        boolean hasUsers = tableExists(conn, "users");
        boolean hasDiseases = tableExists(conn, "diseases");
        boolean hasScans = tableExists(conn, "scan_history");
        boolean hasContacts = tableExists(conn, "contact_messages");

        if (!hasUsers || !hasDiseases || !hasScans || !hasContacts) {
            String sql = loadSchemaSql();
            int executed = 0;
            if (sql != null && !sql.isBlank()) {
                executed = executeIdempotentSchema(conn, sql);
            }
            System.out.println("[AgriCare] Schema init ran: catalog=" + conn.getCatalog()
                    + " before=[u=" + hasUsers + ",d=" + hasDiseases + ",s=" + hasScans + ",c=" + hasContacts + "]"
                    + " sqlLen=" + (sql != null ? sql.length() : -1) + " executed=" + executed);
        } else {
            ensureGoogleColumns(conn);
        }
        schemaVerified = tableExists(conn, "diseases") && tableExists(conn, "users")
                && tableExists(conn, "scan_history") && tableExists(conn, "contact_messages");
    }

    private static int executeIdempotentSchema(Connection conn, String rawSql) throws SQLException {
        String cleaned = rawSql
                .replaceAll("(?m)^--.*$", "")
                .replaceAll("(?i)CREATE\\s+DATABASE[^;]*;", "")
                .replaceAll("(?i)USE\\s+agricare\\s*;", "")
                .replaceAll("(?i)INSERT\\s+INTO\\s+diseases", "INSERT IGNORE INTO diseases");

        if (isH2(conn)) {
            cleaned = cleaned
                    .replaceAll("(?i)ENGINE=InnoDB[^;]*;", ";")
                    .replaceAll("(?i)ON UPDATE CURRENT_TIMESTAMP", "")
                    .replaceAll("(?i)INSERT IGNORE INTO diseases", "INSERT INTO diseases");
        }

        int executed = 0;
        try (Statement stmt = conn.createStatement()) {
            for (String statement : cleaned.split(";\\s*(?:\\r?\\n|$)")) {
                String trimmed = statement.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                try {
                    stmt.execute(trimmed);
                    executed++;
                } catch (SQLException ex) {
                    // Ignore duplicate index / duplicate key on repeatable runs
                    int code = ex.getErrorCode();
                    String state = ex.getSQLState();
                    boolean ignorable = code == 1061 || code == 1062 || code == 1050
                            || "42S01".equals(state) || "42S11".equals(state) || "23000".equals(state);
                    if (!ignorable) {
                        throw ex;
                    }
                }
            }
        }
        return executed;
    }

    private static void ensureGoogleColumns(Connection conn) throws SQLException {
        if (isH2(conn)) {
            return;
        }
        Set<String> cols = getColumnNames(conn, "users");
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("ALTER TABLE users MODIFY COLUMN password_hash VARCHAR(255) NULL");
            if (!cols.contains("auth_provider")) {
                stmt.execute("ALTER TABLE users ADD COLUMN auth_provider VARCHAR(32) NOT NULL DEFAULT 'LOCAL' AFTER password_hash");
            }
            if (!cols.contains("google_sub")) {
                stmt.execute("ALTER TABLE users ADD COLUMN google_sub VARCHAR(128) NULL AFTER auth_provider, ADD CONSTRAINT uq_users_google_sub UNIQUE (google_sub)");
            }
        } catch (SQLException ignored) {
            // Safe repeatable guard if columns/constraints already exist
        }
    }

    private static boolean tableExists(Connection conn, String tableName) {
        try (Statement stmt = conn.createStatement()) {
            stmt.executeQuery("SELECT 1 FROM " + tableName + " LIMIT 1").close();
            return true;
        } catch (SQLException e) {
            return false;
        }
    }

    private static Set<String> getColumnNames(Connection conn, String tableName) throws SQLException {
        Set<String> cols = new HashSet<>();
        DatabaseMetaData meta = conn.getMetaData();
        try (ResultSet rs = meta.getColumns(conn.getCatalog(), null, tableName, null)) {
            while (rs.next()) {
                cols.add(rs.getString("COLUMN_NAME").toLowerCase());
            }
        }
        return cols;
    }

    private static boolean isH2(Connection conn) throws SQLException {
        return conn.getMetaData().getDatabaseProductName().toLowerCase().contains("h2");
    }

    private static String loadSchemaSql() throws IOException {
        try (InputStream in = DatabaseInitializer.class.getClassLoader().getResourceAsStream("database/agricare.sql")) {
            if (in != null) {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                    return reader.lines().collect(Collectors.joining("\n"));
                }
            }
        }
        Path[] candidates = new Path[]{
                Paths.get("database", "agricare.sql"),
                Paths.get("..", "..", "database", "agricare.sql").normalize()
        };
        for (Path p : candidates) {
            if (Files.isRegularFile(p)) {
                return Files.readString(p, StandardCharsets.UTF_8);
            }
        }
        return null;
    }
}
