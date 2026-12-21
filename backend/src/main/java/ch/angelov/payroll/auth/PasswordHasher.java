package ch.angelov.payroll.auth;

import at.favre.lib.crypto.bcrypt.BCrypt;

public class PasswordHasher {
    static public String hashPassword(String password) {
        return BCrypt.withDefaults().hashToString(14, password.toCharArray());
    }
    static public boolean matches(String password, String storedHash) {
        if (password == null) {
            return false;
        }
        return BCrypt.verifyer().verify(password.toCharArray(), storedHash).verified;
    }
}
