package ch.angelov.payroll.controller;

import ch.angelov.payroll.auth.PasswordHasher;
import ch.angelov.payroll.auth.TokenService;
import ch.angelov.payroll.dto.CalculatedPayslip;
import ch.angelov.payroll.dto.Credentials;
import ch.angelov.payroll.dto.LoginResponse;
import ch.angelov.payroll.dto.PayslipInput;
import ch.angelov.payroll.dto.UserProfile;
import ch.angelov.payroll.model.Payslip;
import ch.angelov.payroll.model.User;
import ch.angelov.payroll.repository.PayslipRepository;
import ch.angelov.payroll.repository.UserRepository;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

// The whole REST API. nginx forwards /backend/... to here, so /auth/login is /backend/auth/login.
// Spring turns the records into JSON and back, and a thrown error(...) becomes its status code.
// Everything under /users/... needs the login token, see TokenInterceptor.
@RestController
public class ApiController {
    private final UserRepository users;
    private final PayslipRepository payslips;
    private final TokenService tokens;

    public ApiController(UserRepository users, PayslipRepository payslips, TokenService tokens) {
        this.users = users;
        this.payslips = payslips;
        this.tokens = tokens;
    }

    // ---------- login ----------

    // POST /auth/register -> 201 + user, 400 bad input, 409 username taken
    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserProfile register(@RequestBody Credentials credentials) {
        check(fits(credentials.username(), 5, 100) && passwordFits(credentials.password()));
        User user = new User(null, credentials.username(),
            PasswordHasher.hashPassword(credentials.password()), null, null, null, null, null,
            null);
        try {
            int id = users.save(user);
            return UserProfile.from(findUser(id));
        } catch (DuplicateKeyException e) {
            throw error(HttpStatus.CONFLICT); // the UNIQUE username in shema.sql said no
        }
    }

    // POST /auth/login -> 200 + token, id and username, 401 wrong username or password
    @PostMapping("/auth/login")
    public LoginResponse login(@RequestBody Credentials credentials) {
        User user = users.findByUsername(credentials.username()).orElse(null);
        if (user == null || !passwordFits(credentials.password())
            || !PasswordHasher.matches(credentials.password(), user.passwordHash())) {
            throw error(HttpStatus.UNAUTHORIZED);
        }
        return new LoginResponse(tokens.create(user.id()), user.id(), user.username());
    }

    // ---------- profile ----------

    // GET /users/{id} -> 200 + profile, 404 unknown user
    @GetMapping("/users/{id}")
    public UserProfile getProfile(@PathVariable("id") int id) {
        return UserProfile.from(findUser(id));
    }

    // PUT /users/{id} -> 200 + saved profile, 400 too long, 404 unknown user
    // Only the profile fields change, username and password stay as they are.
    @PutMapping("/users/{id}")
    public UserProfile updateProfile(@PathVariable("id") int id, @RequestBody UserProfile p) {
        check(fits(p.name(), 0, 20) && fits(p.vorname(), 0, 20) && fits(p.personalnummer(), 0, 50)
            && fits(p.wohnort(), 0, 50) && fits(p.arbeit(), 0, 50)
            && fits(p.arbeitsplatz(), 0, 50));
        User old = findUser(id);
        User updated = new User(id, old.username(), old.passwordHash(), p.name(), p.vorname(),
            p.personalnummer(), p.wohnort(), p.arbeit(), p.arbeitsplatz());
        users.update(updated);
        return UserProfile.from(updated);
    }

    // ---------- payslips ----------

    // GET /users/{userId}/payslips -> 200 + all payslips of the user (calculated), 404 unknown user
    @GetMapping("/users/{userId}/payslips")
    public List<CalculatedPayslip> getPayslips(@PathVariable("userId") int userId) {
        findUser(userId);
        return payslips.findByUserId(userId).stream().map(CalculatedPayslip::from).toList();
    }

    // POST /users/{userId}/payslips -> 201 + saved payslip (calculated), 400 bad input, 404 unknown
    // user. The body is a PayslipInput: id and userId come from the server.
    @PostMapping("/users/{userId}/payslips")
    @ResponseStatus(HttpStatus.CREATED)
    public CalculatedPayslip createPayslip(
        @PathVariable("userId") int userId, @RequestBody PayslipInput p) {
        findUser(userId);
        check(isValid(p));
        // BigDecimal only because the model (like NUMERIC in the database) has it
        BigDecimal freiwilligePk =
            p.freiwilligePk() == null ? null : BigDecimal.valueOf(p.freiwilligePk());
        int id = payslips.save(new Payslip(null, p.rolle(), p.laDatum(),
            BigDecimal.valueOf(p.monatslohn()), p.alter(), p.anzKinder(), freiwilligePk, userId));
        return CalculatedPayslip.from(payslips.findById(id).orElseThrow());
    }

    // DELETE /users/{userId}/payslips/{id} -> 204, 404 unknown payslip or not this user's
    @DeleteMapping("/users/{userId}/payslips/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePayslip(@PathVariable("userId") int userId, @PathVariable("id") int id) {
        boolean own = payslips.findById(id).filter(p -> p.userId() == userId).isPresent();
        if (!own || payslips.deleteById(id) == 0) {
            throw error(HttpStatus.NOT_FOUND);
        }
    }

    // DELETE /users/{userId}/payslips -> 204 (deletes all of them), 404 unknown user
    @DeleteMapping("/users/{userId}/payslips")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAllPayslips(@PathVariable("userId") int userId) {
        findUser(userId);
        payslips.deleteByUserId(userId);
    }

    // ---------- helpers ----------

    private User findUser(int id) {
        return users.findById(id).orElseThrow(() -> error(HttpStatus.NOT_FOUND));
    }

    private static ResponseStatusException error(HttpStatus status) {
        return new ResponseStatusException(status);
    }

    // 400 Bad Request when a check fails
    private static void check(boolean ok) {
        if (!ok) {
            throw error(HttpStatus.BAD_REQUEST);
        }
    }

    // true if the text is missing (only allowed when min is 0) or min to max characters long.
    // The max values are the column sizes in shema.sql.
    private static boolean fits(String text, int min, int max) {
        if (text == null) {
            return min == 0;
        }
        return text.length() >= min && text.length() <= max;
    }

    // the same rules as the checks in main.js
    // 99999999.99 is the biggest amount NUMERIC(10,2) in shema.sql can store.
    private static boolean isValid(PayslipInput p) {
        boolean pkOk =
            p.freiwilligePk() == null || (p.freiwilligePk() >= 0 && p.freiwilligePk() <= 15);
        return ("arbeitnehmer".equals(p.rolle()) || "arbeitgeber".equals(p.rolle()))
            && p.laDatum() != null && p.monatslohn() != null && p.monatslohn() > 0
            && p.monatslohn() <= 99999999.99 && p.alter() != null && p.alter() > 0
            && p.anzKinder() != null && p.anzKinder() >= 0 && pkOk;
    }

    // bcrypt takes at most 72 bytes, and an ä already counts as 2
    private static boolean passwordFits(String password) {
        return fits(password, 5, 72) && password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}
