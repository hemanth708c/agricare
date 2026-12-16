package com.agricare.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Manages JDBC connections for AgriCare using environment variables,
 * system properties, or an external config/db.properties file.
 */
public final class DBConnection {

    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/agricare?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";

    private static volatile String cachedBaseDir;

    private DBConnection() {
    }

    public static void setBaseDir(String baseDir) {
        cachedBaseDir = baseDir;
    }

    public static Connection getConnection() throws SQLException {
        DbConfig config = resolveConfig();
        try {
            if (config.url.startsWith("jdbc:h2:")) {
                Class.forName("org.h2.Driver");
            } else {
                Class.forName("com.mysql.cj.jdbc.Driver");
            }
        } catch (ClassNotFoundException e) {
            throw new SQLException("JDBC driver not found on classpath: " + e.getMessage(), e);
        }

        if ((config.password == null || config.password.isEmpty()) && config.url.startsWith("jdbc:mysql:")) {
            throw new SQLException(
                    "MySQL credentials are not configured. Set AGRICARE_DB_PASSWORD or create config/db.properties.");
        }

        return DriverManager.getConnection(config.url, config.user, config.password);
    }

    public static boolean isDatabaseAvailable() {
        try (Connection conn = getConnection()) {
            return conn != null && conn.isValid(2);
        } catch (SQLException e) {
            return false;
        }
    }

    public static String getDiagnosticStatus() {
        try (Connection conn = getConnection()) {
            if (conn != null && conn.isValid(2)) {
                return "Connected (" + conn.getMetaData().getDatabaseProductName() + " "
                        + conn.getMetaData().getDatabaseProductVersion() + ")";
            }
            return "Unavailable";
        } catch (SQLException e) {
            return "Disconnected: " + e.getMessage();
        }
    }

    private static DbConfig resolveConfig() {
        Properties fileProps = loadExternalProperties();

        String url = firstNonBlank(
                System.getProperty("agricare.db.url"),
                System.getenv("AGRICARE_DB_URL"),
                fileProps.getProperty("db.url"),
                DEFAULT_URL
        );

        String user = firstNonBlank(
                System.getProperty("agricare.db.user"),
                System.getenv("AGRICARE_DB_USER"),
                fileProps.getProperty("db.user"),
                "agricare_app"
        );

        String password = firstNonEmpty(
                System.getProperty("agricare.db.password"),
                System.getenv("AGRICARE_DB_PASSWORD"),
                fileProps.getProperty("db.password")
        );

        return new DbConfig(url, user, password);
    }

    private static Properties loadExternalProperties() {
        Properties props = new Properties();
        Path configPath = findConfigFile();
        if (configPath != null && Files.isRegularFile(configPath)) {
            try (InputStream in = Files.newInputStream(configPath)) {
                props.load(in);
            } catch (IOException ignored) {
                // Fall back to environment variables or system properties
            }
        }
        return props;
    }

    private static Path findConfigFile() {
        String explicit = firstNonBlank(
                System.getProperty("agricare.db.config"),
                System.getenv("AGRICARE_DB_CONFIG")
        );
        if (explicit != null) {
            Path p = Paths.get(explicit);
            if (Files.isRegularFile(p)) {
                return p;
            }
        }

        Path[] candidates = new Path[]{
                cachedBaseDir != null ? Paths.get(cachedBaseDir, "config", "db.properties") : null,
                Paths.get("config", "db.properties"),
                System.getProperty("catalina.base") != null
                        ? Paths.get(System.getProperty("catalina.base"), "conf", "agricare-db.properties") : null,
                System.getProperty("catalina.base") != null
                        ? Paths.get(System.getProperty("catalina.base"), "..", "..", "config", "db.properties").normalize() : null
        };

        for (Path candidate : candidates) {
            if (candidate != null && Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.trim().isEmpty()) {
                return v.trim();
            }
        }
        return null;
    }

    private static String firstNonEmpty(String... values) {
        for (String v : values) {
            if (v != null) {
                return v;
            }
        }
        return "";
    }

    private static final class DbConfig {
        final String url;
        final String user;
        final String password;

        DbConfig(String url, String user, String password) {
            this.url = url;
            this.user = user;
            this.password = password;
        }
    }
}
