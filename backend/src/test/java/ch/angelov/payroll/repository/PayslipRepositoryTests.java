package ch.angelov.payroll.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ch.angelov.payroll.model.Payslip;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;


@Testcontainers(disabledWithoutDocker = true)
class PayslipRepositoryTests {
    @Container
    static final PostgreSQLContainer postgres =
        new PostgreSQLContainer("postgres:18-trixie")
            .withCopyFileToContainer(MountableFile.forHostPath("../database/shema.sql"),
                "/docker-entrypoint-initdb.d/shema.sql");

    JdbcClient jdbc;
    PayslipRepository payslips;

    @BeforeEach
    void setUp() {
        jdbc = JdbcClient.create(new DriverManagerDataSource(
            postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword()));
        payslips = new PayslipRepository(jdbc);
        jdbc.sql("DELETE FROM payslips").update();
        jdbc.sql("DELETE FROM users").update();
    }

    @Test
    void savedPayslipCanBeLoadedAgain() {
        Payslip payslip = newPayslip(createUser("user1"));
        int id = payslips.save(payslip);

        assertEquals(Optional.of(withId(payslip, id)), payslips.findById(id));
    }

    @Test
    void payslipsAreFoundByTheirUser() {
        int first = createUser("user1");
        int second = createUser("user2");
        payslips.save(newPayslip(first));
        payslips.save(newPayslip(first));
        payslips.save(newPayslip(second));

        assertEquals(2, payslips.findByUserId(first).size());
        assertEquals(1, payslips.findByUserId(second).size());
    }

    @Test
    void updatedPayslipHasTheNewValues() {
        int userId = createUser("user1");
        int id = payslips.save(newPayslip(userId));
        Payslip changed = new Payslip(id, "Lernender", LocalDate.of(2027, 1, 25),
            new BigDecimal("1200.00"), 17, 0, null, userId);

        assertEquals(1, payslips.update(changed));
        assertEquals(Optional.of(changed), payslips.findById(id));
    }

    @Test
    void updatingAMissingPayslipChangesNothing() {
        int userId = createUser("user1");

        assertEquals(0, payslips.update(withId(newPayslip(userId), 999)));
    }

    @Test
    void deletedPayslipIsGone() {
        int id = payslips.save(newPayslip(createUser("user1")));

        assertEquals(1, payslips.deleteById(id));
        assertTrue(payslips.findById(id).isEmpty());
        assertEquals(0, payslips.deleteById(id));
    }

    @Test
    void unknownPayslipIdGivesAnEmptyResult() {
        assertTrue(payslips.findById(999).isEmpty());
    }

    @Test
    void payslipNeedsAnExistingUser() {
        assertThrows(DataIntegrityViolationException.class, () -> payslips.save(newPayslip(999)));
    }

    // ---------- test data ----------

    // Creates the user with plain SQL, so this test doesn't depend on any other repository.
    private int createUser(String username) {
        return jdbc
            .sql("INSERT INTO users (username, password_hash) VALUES (:username, 'hash') "
                + "RETURNING id")
            .param("username", username)
            .query(Integer.class)
            .single();
    }

    // BigDecimals with 2 decimals, because NUMERIC(10,2) always comes back with 2 decimals.
    private static Payslip newPayslip(int userId) {
        return new Payslip(null, "Angestellter", LocalDate.of(2026, 12, 25),
            new BigDecimal("6000.00"), 30, 2, new BigDecimal("2.50"), userId);
    }

    private static Payslip withId(Payslip p, int id) {
        return new Payslip(id, p.rolle(), p.laDatum(), p.monatslohn(), p.alter(), p.anzKinder(),
            p.freiwilligePk(), p.userId());
    }
}
