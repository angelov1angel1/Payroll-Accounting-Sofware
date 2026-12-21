package ch.angelov.payroll.auth;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

@Service
public class TokenService {
    static final Duration VALID_FOR = Duration.ofHours(1);
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String HEADER = base64("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes());

    // the payload: the user id (as text, like JWT wants it) and when the token expires
    record Claims(String sub, long exp) {}

    private final byte[] secret = new byte[32];

    public TokenService() {
        new SecureRandom().nextBytes(secret);
    }

    public String create(int userId) {
        return create(userId, Instant.now().plus(VALID_FOR));
    }

    String create(int userId, Instant expiresAt) {
        Claims claims = new Claims(String.valueOf(userId), expiresAt.getEpochSecond());
        String unsigned = HEADER + "." + base64(JSON.writeValueAsBytes(claims));
        return unsigned + "." + sign(unsigned);
    }

    // The user id in the token, or null if the token is broken, changed or expired.
    public Integer userIdOf(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3
                || !MessageDigest.isEqual(
                    sign(parts[0] + "." + parts[1]).getBytes(), parts[2].getBytes())) {
                return null;
            }
            Claims claims = JSON.readValue(Base64.getUrlDecoder().decode(parts[1]), Claims.class);
            if (Instant.now().getEpochSecond() >= claims.exp()) {
                return null;
            }
            return Integer.valueOf(claims.sub());
        } catch (RuntimeException e) {
            return null; // not Base64, not our JSON or no number: not one of our tokens
        }
    }

    private String sign(String text) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return base64(mac.doFinal(text.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e); // every Java has HmacSHA256
        }
    }

    private static String base64(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
