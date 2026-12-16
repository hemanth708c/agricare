package com.agricare.service;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.math.BigInteger;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.RSAPublicKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Verifies Google Identity Services ID Tokens (RS256 JWTs) directly in pure Java
 * against Google's official JWKS public keys without external runtime dependencies.
 */
public class GoogleTokenVerifier {

    private static final String GOOGLE_JWKS_URL = "https://www.googleapis.com/oauth2/v3/certs";
    private static final long CACHE_TTL_SECONDS = 3600;
    private static final long CLOCK_SKEW_SECONDS = 60;

    @FunctionalInterface
    public interface JwksProvider {
        String fetchJwksJson() throws IOException;
    }

    public static final class GoogleUser {
        private final String subject;
        private final String email;
        private final String fullName;
        private final boolean emailVerified;

        public GoogleUser(String subject, String email, String fullName, boolean emailVerified) {
            this.subject = subject;
            this.email = email;
            this.fullName = fullName;
            this.emailVerified = emailVerified;
        }

        public String getSubject() {
            return subject;
        }

        public String getEmail() {
            return email;
        }

        public String getFullName() {
            return fullName;
        }

        public boolean isEmailVerified() {
            return emailVerified;
        }
    }

    private final JwksProvider jwksProvider;
    private final Map<String, PublicKey> keyCache = new ConcurrentHashMap<>();
    private volatile long cacheExpiresAtEpoch = 0L;

    public GoogleTokenVerifier() {
        this(new DefaultHttpJwksProvider());
    }

    public GoogleTokenVerifier(JwksProvider jwksProvider) {
        this.jwksProvider = jwksProvider;
    }

    public GoogleUser verify(String idToken, String expectedClientId) throws IOException {
        if (expectedClientId == null || expectedClientId.isBlank()) {
            throw new IllegalStateException("Google Sign-In is not configured on the server.");
        }
        if (idToken == null || idToken.isBlank()) {
            throw new IllegalArgumentException("Missing Google credential token.");
        }

        String[] parts = idToken.trim().split("\\.");
        if (parts.length != 3) {
            throw new IllegalArgumentException("Malformed Google ID token.");
        }

        JsonObject header = parseJsonPart(parts[0]);
        JsonObject payload = parseJsonPart(parts[1]);
        byte[] signatureBytes = Base64.getUrlDecoder().decode(parts[2]);

        String alg = str(header, "alg");
        String kid = str(header, "kid");
        if (!"RS256".equals(alg) || kid.isEmpty()) {
            throw new SecurityException("Unsupported Google token signature algorithm.");
        }

        PublicKey key = resolvePublicKey(kid);
        if (key == null) {
            throw new SecurityException("Unable to find matching Google public signing key.");
        }

        byte[] signedInput = (parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII);
        if (!verifyRsaSha256(signedInput, signatureBytes, key)) {
            throw new SecurityException("Invalid Google ID token signature.");
        }

        String iss = str(payload, "iss");
        if (!"https://accounts.google.com".equals(iss) && !"accounts.google.com".equals(iss)) {
            throw new SecurityException("Untrusted Google token issuer.");
        }

        String aud = str(payload, "aud");
        if (!expectedClientId.equals(aud)) {
            throw new SecurityException("Google token audience mismatch.");
        }

        long exp = payload.has("exp") && !payload.get("exp").isJsonNull() ? payload.get("exp").getAsLong() : 0L;
        long now = Instant.now().getEpochSecond();
        if (exp + CLOCK_SKEW_SECONDS < now) {
            throw new SecurityException("Google ID token has expired.");
        }

        boolean emailVerified = payload.has("email_verified")
                && !payload.get("email_verified").isJsonNull()
                && payload.get("email_verified").getAsBoolean();
        String email = str(payload, "email").toLowerCase();
        String sub = str(payload, "sub");
        String name = str(payload, "name");
        if (name.isEmpty()) {
            name = email.contains("@") ? email.substring(0, email.indexOf('@')) : "Google User";
        }

        if (!emailVerified || email.isEmpty() || sub.isEmpty()) {
            throw new SecurityException("Google account email is not verified.");
        }

        return new GoogleUser(sub, email, name, true);
    }

    private synchronized PublicKey resolvePublicKey(String kid) throws IOException {
        long now = Instant.now().getEpochSecond();
        if (now >= cacheExpiresAtEpoch || !keyCache.containsKey(kid)) {
            refreshKeys();
        }
        return keyCache.get(kid);
    }

    private void refreshKeys() throws IOException {
        String rawJson = jwksProvider.fetchJwksJson();
        JsonObject root = JsonParser.parseString(rawJson).getAsJsonObject();
        JsonArray keys = root.getAsJsonArray("keys");
        if (keys == null) {
            throw new IOException("Invalid Google JWKS response.");
        }

        Map<String, PublicKey> fresh = new ConcurrentHashMap<>();
        for (JsonElement elem : keys) {
            JsonObject jwk = elem.getAsJsonObject();
            if ("RSA".equals(str(jwk, "kty"))) {
                String kid = str(jwk, "kid");
                String n = str(jwk, "n");
                String e = str(jwk, "e");
                if (!kid.isEmpty() && !n.isEmpty() && !e.isEmpty()) {
                    fresh.put(kid, buildRsaPublicKey(n, e));
                }
            }
        }
        keyCache.clear();
        keyCache.putAll(fresh);
        cacheExpiresAtEpoch = Instant.now().getEpochSecond() + CACHE_TTL_SECONDS;
    }

    private static PublicKey buildRsaPublicKey(String modulusB64, String exponentB64) throws IOException {
        try {
            BigInteger n = new BigInteger(1, Base64.getUrlDecoder().decode(modulusB64));
            BigInteger e = new BigInteger(1, Base64.getUrlDecoder().decode(exponentB64));
            KeyFactory kf = KeyFactory.getInstance("RSA");
            return kf.generatePublic(new RSAPublicKeySpec(n, e));
        } catch (Exception ex) {
            throw new IOException("Failed to construct RSA public key from JWK: " + ex.getMessage(), ex);
        }
    }

    private static boolean verifyRsaSha256(byte[] data, byte[] signature, PublicKey key) throws IOException {
        try {
            Signature sig = Signature.getInstance("SHA256withRSA");
            sig.initVerify(key);
            sig.update(data);
            return sig.verify(signature);
        } catch (Exception ex) {
            throw new IOException("RSA signature verification error: " + ex.getMessage(), ex);
        }
    }

    private static JsonObject parseJsonPart(String b64Url) {
        try {
            byte[] decoded = Base64.getUrlDecoder().decode(b64Url);
            return JsonParser.parseString(new String(decoded, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException("Malformed Google ID token payload.");
        }
    }

    private static String str(JsonObject obj, String key) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) {
            return "";
        }
        return obj.get(key).getAsString().trim();
    }

    private static final class DefaultHttpJwksProvider implements JwksProvider {
        private final HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(6))
                .build();

        @Override
        public String fetchJwksJson() throws IOException {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(GOOGLE_JWKS_URL))
                    .timeout(Duration.ofSeconds(8))
                    .GET()
                    .build();
            try {
                HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() != 200) {
                    throw new IOException("Failed to fetch Google JWKS (HTTP " + resp.statusCode() + ")");
                }
                return resp.body();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Interrupted while fetching Google JWKS", e);
            }
        }
    }
}
