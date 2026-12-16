package com.agricare.util;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Manages JDBC connections for AgriCare using system properties, Render/cloud
 * environment variables (AGRICARE_DB_URL, AGRICARE_DB_USER, AGRICARE_DB_PASSWORD),
 * or an external config/db.properties file. Never hardcodes credentials.
 */
public final class DBConnection {

    private static final String DEFAULT_LOCAL_URL =
            "jdbc:mysql://localhost:3306/agricare?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";

    private static volatile String cachedBaseDir;

    private DBConnection() {
    }

    public static void setBaseDir(String baseDir) {
        cachedBaseDir = baseDir;
    }

    public static Connection getConnection() throws SQLException {
        DbConfig config = resolveConfig();
        validateConfig(config);

        try {
            if (config.url.startsWith("jdbc:h2:")) {
                Class.forName("org.h2.Driver");
            } else {
                Class.forName("com.mysql.cj.jdbc.Driver");
            }
        } catch (ClassNotFoundException e) {
            throw new SQLException("JDBC driver not found on classpath.", e);
        }

        DriverManager.setLoginTimeout(8);
        try {
            return DriverManager.getConnection(config.url, config.user, config.password);
        } catch (SQLException e) {
            System.err.println("[AgriCare] MySQL connection failed: " + sanitizeMessage(e.getMessage()));
            throw e;
        }
    }

    public static boolean isDatabaseAvailable() {
        try (Connection conn = getConnection()) {
            return conn != null && conn.isValid(3);
        } catch (SQLException e) {
            return false;
        }
    }

    public static String getDiagnosticStatus() {
        try (Connection conn = getConnection()) {
            if (conn != null && conn.isValid(3)) {
                return "Connected (" + conn.getMetaData().getDatabaseProductName() + " "
                        + conn.getMetaData().getDatabaseProductVersion() + ")";
            }
            return "Disconnected: Database connection check returned invalid.";
        } catch (SQLException e) {
            return "Disconnected: " + sanitizeMessage(e.getMessage());
        }
    }

    static DbConfig resolveConfig() {
        Properties fileProps = loadExternalProperties();

        String explicitUrl = firstNonBlank(
                System.getProperty("agricare.db.url"),
                System.getenv("AGRICARE_DB_URL")
        );
        String explicitUser = firstNonBlank(
                System.getProperty("agricare.db.user"),
                System.getenv("AGRICARE_DB_USER")
        );
        String explicitPass = firstNonNull(
                System.getProperty("agricare.db.password"),
                System.getenv("AGRICARE_DB_PASSWORD")
        );

        String uriUser = null;
        String uriPass = null;
        String resolvedUrl = explicitUrl;
        if (resolvedUrl != null && resolvedUrl.startsWith("mysql://")) {
            ParsedMysqlUri parsed = parseMysqlUri(resolvedUrl);
            resolvedUrl = parsed.jdbcUrl;
            uriUser = parsed.user;
            uriPass = parsed.password;
        }

        String rawUrl = resolvedUrl != null ? resolvedUrl : firstNonBlank(fileProps.getProperty("db.url"));
        String rawUser = explicitUser != null ? explicitUser
                : (uriUser != null ? uriUser : firstNonBlank(fileProps.getProperty("db.user")));
        String rawPassword = explicitPass != null && !explicitPass.isEmpty() ? explicitPass
                : (uriPass != null ? uriPass : firstValidPassword(explicitPass, fileProps.getProperty("db.password")));

        // Fall back to local defaults only when not running in a cloud container and no URL was supplied
        boolean cloudRuntime = isCloudRuntime();
        if (rawUrl == null && !cloudRuntime) {
            rawUrl = DEFAULT_LOCAL_URL;
        }
        if (rawUser == null && !cloudRuntime) {
            rawUser = "agricare_app";
        }

        if (rawUrl != null && rawUrl.startsWith("jdbc:mysql:")) {
            rawUrl = rawUrl.replace("ssl-mode=", "sslMode=");
            if (cloudRuntime && !rawUrl.contains("sslMode=") && !rawUrl.contains("useSSL=")) {
                rawUrl += (rawUrl.contains("?") ? "&" : "?") + "sslMode=REQUIRED";
            }
            if (!rawUrl.contains("serverTimezone=")) {
                rawUrl += (rawUrl.contains("?") ? "&" : "?") + "serverTimezone=UTC";
            }
            if (!rawUrl.contains("connectTimeout=")) {
                rawUrl += (rawUrl.contains("?") ? "&" : "?") + "connectTimeout=8000";
            }
            if (!rawUrl.contains("socketTimeout=")) {
                rawUrl += (rawUrl.contains("?") ? "&" : "?") + "socketTimeout=15000";
            }
        }

        return new DbConfig(rawUrl, rawUser, rawPassword != null ? rawPassword : "");
    }

    private static void validateConfig(DbConfig config) throws SQLException {
        if (config.url != null && config.url.startsWith("jdbc:h2:")) {
            return;
        }

        List<String> missing = new ArrayList<>();
        if (config.url == null || isPlaceholder(config.url)) {
            missing.add("AGRICARE_DB_URL");
        } else if (!config.url.startsWith("jdbc:mysql://")) {
            throw new SQLException("Invalid AGRICARE_DB_URL format. Expected jdbc:mysql://HOST:PORT/DATABASE.");
        } else if (isCloudRuntime() && isLocalhostUrl(config.url)) {
            throw new SQLException(
                    "Invalid AGRICARE_DB_URL for cloud deployment: localhost cannot be used on Render. "
                            + "Configure a cloud MySQL host.");
        }

        if (config.user == null || isPlaceholder(config.user)) {
            missing.add("AGRICARE_DB_USER");
        }
        if (config.password == null || config.password.trim().isEmpty() || isPlaceholder(config.password)) {
            missing.add("AGRICARE_DB_PASSWORD");
        }

        if (!missing.isEmpty()) {
            throw new SQLException("MySQL credentials are not configured. Set "
                    + String.join(", ", missing)
                    + (isCloudRuntime() ? " in Render Environment Variables." : " or create config/db.properties."));
        }
    }

    private static boolean isCloudRuntime() {
        String render = System.getenv("RENDER");
        String port = System.getenv("PORT");
        return (render != null && !render.isBlank()) || (port != null && !port.isBlank());
    }

    private static boolean isLocalhostUrl(String url) {
        String lower = url.toLowerCase();
        return lower.contains("://localhost") || lower.contains("://127.0.0.1");
    }

    private static boolean isPlaceholder(String value) {
        if (value == null) {
            return true;
        }
        String lower = value.trim().toLowerCase();
        return lower.isEmpty()
                || "pending".equals(lower)
                || lower.contains("change_me")
                || lower.contains("<host>")
                || lower.contains("<cloud_host>")
                || lower.contains("your_password");
    }

    private static ParsedMysqlUri parseMysqlUri(String uriStr) {
        try {
            URI uri = URI.create(uriStr);
            String host = uri.getHost();
            int port = uri.getPort() > 0 ? uri.getPort() : 3306;
            String path = uri.getPath() != null && !uri.getPath().isEmpty() ? uri.getPath() : "/agricare";
            String query = uri.getRawQuery();
            StringBuilder jdbc = new StringBuilder("jdbc:mysql://").append(host).append(":").append(port).append(path);
            if (query != null && !query.isBlank()) {
                String normalizedQuery = query.replace("ssl-mode=", "sslMode=");
                jdbc.append("?").append(normalizedQuery);
            } else {
                jdbc.append("?sslMode=REQUIRED&serverTimezone=UTC");
            }
            String u = null;
            String p = null;
            if (uri.getRawUserInfo() != null && uri.getRawUserInfo().contains(":")) {
                String[] parts = uri.getRawUserInfo().split(":", 2);
                u = URLDecoder.decode(parts[0], StandardCharsets.UTF_8);
                p = URLDecoder.decode(parts[1], StandardCharsets.UTF_8);
            }
            return new ParsedMysqlUri(jdbc.toString(), u, p);
        } catch (Exception e) {
            return new ParsedMysqlUri(uriStr, null, null);
        }
    }

    private static Properties loadExternalProperties() {
        Properties props = new Properties();
        Path configPath = findConfigFile();
        if (configPath != null && Files.isRegularFile(configPath)) {
            try (InputStream in = Files.newInputStream(configPath)) {
                props.load(in);
            } catch (IOException ignored) {
            }
        }
        return props;
    }

    private static Path findConfigFile() {
        String explicit = firstValidValue(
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

    private static String firstNonNull(String... values) {
        for (String v : values) {
            if (v != null) {
                return v;
            }
        }
        return null;
    }

    private static String firstValidValue(String... values) {
        for (String v : values) {
            if (v != null && !v.trim().isEmpty() && !isPlaceholder(v)) {
                return v.trim();
            }
        }
        return null;
    }

    private static String firstValidPassword(String... values) {
        for (String v : values) {
            if (v != null) {
                // Allow explicit empty password only when H2 test URL is active
                String urlProp = System.getProperty("agricare.db.url");
                if (urlProp != null && urlProp.startsWith("jdbc:h2:")) {
                    return v;
                }
                if (!v.trim().isEmpty() && !isPlaceholder(v)) {
                    return v;
                }
            }
        }
        return null;
    }

    private static String sanitizeMessage(String msg) {
        if (msg == null || msg.isBlank()) {
            return "Database connection failed.";
        }
        int newline = msg.indexOf('\n');
        return newline > 0 ? msg.substring(0, newline).trim() : msg.trim();
    }

    static final class DbConfig {
        final String url;
        final String user;
        final String password;

        DbConfig(String url, String user, String password) {
            this.url = url;
            this.user = user;
            this.password = password;
        }
    }

    private static final class ParsedMysqlUri {
        final String jdbcUrl;
        final String user;
        final String password;

        ParsedMysqlUri(String jdbcUrl, String user, String password) {
            this.jdbcUrl = jdbcUrl;
            this.user = user;
            this.password = password;
        }
    }
}
