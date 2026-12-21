package ch.angelov.payroll.auth;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

// Plain unit tests for the password hashing (#26): no Spring, no database, no Docker.
// Cost 14 makes every hash take about a second, so the hash is made only once.
class PasswordHasherTests {
    private static final String HASH = PasswordHasher.hashPassword("secret1");

    @Test
    void hashIsBcryptAndNotThePassword() {
        assertTrue(HASH.startsWith("$2a$14$"), HASH);
        assertFalse(HASH.contains("secret1"));
    }

    @Test
    void samePasswordGetsADifferentHash() {
        assertNotEquals(HASH, PasswordHasher.hashPassword("secret1")); // new salt every time
    }

    @Test
    void rightPasswordMatches() {
        assertTrue(PasswordHasher.matches("secret1", HASH));
    }

    @Test
    void wrongOrMissingPasswordDoesNotMatch() {
        assertFalse(PasswordHasher.matches("secret2", HASH));
        assertFalse(PasswordHasher.matches(null, HASH));
    }

    // a row saved before #26 has the password itself in password_hash
    @Test
    void oldPlainTextPasswordDoesNotMatch() {
        assertFalse(PasswordHasher.matches("secret1", "secret1"));
    }
}
