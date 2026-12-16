package com.agricare.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Loads Google Sign-In OAuth Client ID from system properties, environment variables,
 * or external config/oauth.properties without hardcoding credentials in source code.
 */
public final class OAuthConfig {

    private static volatile String cachedBaseDir;

    private OAuthConfig() {
    }

    public static void setBaseDir(String baseDir) {
        cachedBaseDir = baseDir;
    }

    public static String getGoogleClientId() {
        Properties props = loadProperties();
        String clientId = firstNonBlank(
                System.getProperty("agricare.google.clientId"),
                System.getenv("AGRICARE_GOOGLE_CLIENT_ID"),
                props.getProperty("google.clientId")
        );
        if (clientId == null || clientId.contains("YOUR_GOOGLE_CLIENT_ID") || clientId.contains("CHANGE_ME")) {
            return null;
        }
        return clientId;
    }

    public static boolean isGoogleConfigured() {
        return getGoogleClientId() != null;
    }

    private static Properties loadProperties() {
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
        String explicit = firstNonBlank(
                System.getProperty("agricare.oauth.config"),
                System.getenv("AGRICARE_OAUTH_CONFIG")
        );
        if (explicit != null) {
            Path p = Paths.get(explicit);
            if (Files.isRegularFile(p)) {
                return p;
            }
        }

        Path[] candidates = new Path[]{
                cachedBaseDir != null ? Paths.get(cachedBaseDir, "config", "oauth.properties") : null,
                Paths.get("config", "oauth.properties"),
                System.getProperty("catalina.base") != null
                        ? Paths.get(System.getProperty("catalina.base"), "conf", "agricare-oauth.properties") : null,
                System.getProperty("catalina.base") != null
                        ? Paths.get(System.getProperty("catalina.base"), "..", "..", "config", "oauth.properties").normalize() : null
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
}
