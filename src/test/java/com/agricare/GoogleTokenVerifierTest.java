package com.agricare;

import com.agricare.service.GoogleTokenVerifier;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class GoogleTokenVerifierTest {

    private static final String CLIENT_ID = "1234567890-testclient.apps.googleusercontent.com";
    private static final String KID = "test-key-1";

    private static RSAPrivateKey privateKey;
    private static String jwksJson;

    @BeforeAll
    static void generateTestKeys() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(2048);
        KeyPair kp = kpg.generateKeyPair();
        privateKey = (RSAPrivateKey) kp.getPrivate();
        RSAPublicKey publicKey = (RSAPublicKey) kp.getPublic();

        JsonObject jwk = new JsonObject();
        jwk.addProperty("kty", "RSA");
        jwk.addProperty("kid", KID);
        jwk.addProperty("n", unsignedBigIntB64(publicKey.getModulus()));
        jwk.addProperty("e", unsignedBigIntB64(publicKey.getPublicExponent()));

        JsonArray keys = new JsonArray();
        keys.add(jwk);
        JsonObject root = new JsonObject();
        root.add("keys", keys);
        jwksJson = root.toString();
    }

    @Test
    void verifiesValidGoogleIdToken() throws Exception {
        String token = signJwt(
                "https://accounts.google.com",
                CLIENT_ID,
                Instant.now().getEpochSecond() + 3600,
                "google-sub-999",
                "Farmer.User@gmail.com",
                "Farmer User",
                true
        );

        GoogleTokenVerifier verifier = new GoogleTokenVerifier(() -> jwksJson);
        GoogleTokenVerifier.GoogleUser user = verifier.verify(token, CLIENT_ID);
        assertEquals("google-sub-999", user.getSubject());
        assertEquals("farmer.user@gmail.com", user.getEmail());
        assertEquals("Farmer User", user.getFullName());
        assertTrue(user.isEmailVerified());
    }

    @Test
    void rejectsExpiredToken() throws Exception {
        String token = signJwt(
                "https://accounts.google.com",
                CLIENT_ID,
                Instant.now().getEpochSecond() - 600,
                "google-sub-999",
                "farmer@gmail.com",
                "Farmer",
                true
        );
        GoogleTokenVerifier verifier = new GoogleTokenVerifier(() -> jwksJson);
        assertThrows(SecurityException.class, () -> verifier.verify(token, CLIENT_ID));
    }

    @Test
    void rejectsAudienceMismatch() throws Exception {
        String token = signJwt(
                "https://accounts.google.com",
                "other-client.apps.googleusercontent.com",
                Instant.now().getEpochSecond() + 3600,
                "google-sub-999",
                "farmer@gmail.com",
                "Farmer",
                true
        );
        GoogleTokenVerifier verifier = new GoogleTokenVerifier(() -> jwksJson);
        assertThrows(SecurityException.class, () -> verifier.verify(token, CLIENT_ID));
    }

    @Test
    void rejectsTamperedPayloadSignature() throws Exception {
        String token = signJwt(
                "https://accounts.google.com",
                CLIENT_ID,
                Instant.now().getEpochSecond() + 3600,
                "google-sub-999",
                "farmer@gmail.com",
                "Farmer",
                true
        );
        String[] parts = token.split("\\.");
        JsonObject forged = new JsonObject();
        forged.addProperty("iss", "https://accounts.google.com");
        forged.addProperty("aud", CLIENT_ID);
        forged.addProperty("exp", Instant.now().getEpochSecond() + 3600);
        forged.addProperty("sub", "attacker-sub");
        forged.addProperty("email", "admin@gmail.com");
        forged.addProperty("email_verified", true);
        String forgedPayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(forged.toString().getBytes(StandardCharsets.UTF_8));
        String tampered = parts[0] + "." + forgedPayload + "." + parts[2];

        GoogleTokenVerifier verifier = new GoogleTokenVerifier(() -> jwksJson);
        assertThrows(SecurityException.class, () -> verifier.verify(tampered, CLIENT_ID));
    }

    private static String signJwt(String iss, String aud, long exp, String sub,
                                  String email, String name, boolean emailVerified) throws Exception {
        JsonObject header = new JsonObject();
        header.addProperty("alg", "RS256");
        header.addProperty("kid", KID);
        header.addProperty("typ", "JWT");

        JsonObject payload = new JsonObject();
        payload.addProperty("iss", iss);
        payload.addProperty("aud", aud);
        payload.addProperty("exp", exp);
        payload.addProperty("sub", sub);
        payload.addProperty("email", email);
        payload.addProperty("name", name);
        payload.addProperty("email_verified", emailVerified);

        Base64.Encoder enc = Base64.getUrlEncoder().withoutPadding();
        String signingInput = enc.encodeToString(header.toString().getBytes(StandardCharsets.UTF_8))
                + "."
                + enc.encodeToString(payload.toString().getBytes(StandardCharsets.UTF_8));

        Signature sig = Signature.getInstance("SHA256withRSA");
        sig.initSign(privateKey);
        sig.update(signingInput.getBytes(StandardCharsets.US_ASCII));
        return signingInput + "." + enc.encodeToString(sig.sign());
    }

    @Test
    void rejectsMalformedJwtPayloadCleanly() {
        GoogleTokenVerifier verifier = new GoogleTokenVerifier(() -> jwksJson);
        assertThrows(IllegalArgumentException.class,
                () -> verifier.verify("invalid.jwt.token", CLIENT_ID));
    }

    private static String unsignedBigIntB64(BigInteger val) {
        byte[] bytes = val.toByteArray();
        if (bytes.length > 1 && bytes[0] == 0) {
            byte[] stripped = new byte[bytes.length - 1];
            System.arraycopy(bytes, 1, stripped, 0, stripped.length);
            bytes = stripped;
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
