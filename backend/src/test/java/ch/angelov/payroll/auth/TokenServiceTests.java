package ch.angelov.payroll.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.Instant;
import java.util.Base64;
import org.junit.jupiter.api.Test;

// Plain unit tests for the token: no Spring, no database, no Docker.
class TokenServiceTests {
    private final TokenService tokens = new TokenService();

    @Test
    void tokenGivesBackItsUserId() {
        assertEquals(42, tokens.userIdOf(tokens.create(42)));
    }

    @Test
    void changedTokenIsRejected() {
        String[] parts = tokens.create(42).split("\\.");
        String otherUser = Base64.getUrlEncoder().withoutPadding().encodeToString(
            "{\"sub\":\"1\",\"exp\":9999999999}".getBytes());

        assertNull(tokens.userIdOf(parts[0] + "." + otherUser + "." + parts[2]));
    }

    @Test
    void expiredTokenIsRejected() {
        assertNull(tokens.userIdOf(tokens.create(42, Instant.now().minusSeconds(1))));
    }

    // another secret, like after a restart of the backend
    @Test
    void tokenFromAnotherSecretIsRejected() {
        assertNull(new TokenService().userIdOf(tokens.create(42)));
    }

    @Test
    void garbageIsRejected() {
        assertNull(tokens.userIdOf("not-a-token"));
        assertNull(tokens.userIdOf("a.b.c"));
        assertNull(tokens.userIdOf(""));
    }
}
