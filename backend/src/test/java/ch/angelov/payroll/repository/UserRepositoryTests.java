package ch.angelov.payroll.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ch.angelov.payroll.model.User;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

@Testcontainers(disabledWithoutDocker = true)
class UserRepositoryTests {
    @Container
    static final PostgreSQLContainer postgres =
        new PostgreSQLContainer("postgres:18-trixie")
            .withCopyFileToContainer(MountableFile.forHostPath("../database/shema.sql"),
                "/docker-entrypoint-initdb.d/shema.sql");

    JdbcClient jdbc;
    UserRepository users;

    @BeforeEach
    void setUp() {
        jdbc = JdbcClient.create(new DriverManagerDataSource(
            postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword()));
        users = new UserRepository(jdbc);
        jdbc.sql("DELETE FROM payslips").update();
        jdbc.sql("DELETE FROM users").update();
    }

    @Test
    void savedUserCanBeLoadedAgain() {
        User user = newUser("user1");
        int id = users.save(user);

        assertEquals(Optional.of(withId(user, id)), users.findById(id));
    }

    @Test
    void userCanBeFoundByUsername() {
        User user = newUser("user1");
        int id = users.save(user);

        assertEquals(Optional.of(withId(user, id)), users.findByUsername("user1"));
        assertTrue(users.findByUsername("nobody").isEmpty());
    }

    @Test
    void optionalFieldsCanStayEmpty() {
        User user = new User(null, "user1", "hash", null, null, null, null, null, null);
        int id = users.save(user);

        assertEquals(Optional.of(withId(user, id)), users.findById(id));
    }

    @Test
    void updatedUserHasTheNewValues() {
        int id = users.save(newUser("user1"));
        User changed = new User(
            id, "user1", "new-hash", "Muster", "Max", "P-002", "Neustadt", "Neuer Beruf", null);

        assertEquals(1, users.update(changed));
        assertEquals(Optional.of(changed), users.findById(id));
    }

    @Test
    void updatingAMissingUserChangesNothing() {
        assertEquals(0, users.update(withId(newUser("ghost"), 999)));
    }

    @Test
    void deletedUserIsGone() {
        int id = users.save(newUser("user1"));

        assertEquals(1, users.deleteById(id));
        assertTrue(users.findById(id).isEmpty());
        assertEquals(0, users.deleteById(id));
    }

    // Needs the UNIQUE (username) from the new shema.sql.
    @Test
    void usernameMustBeUnique() {
        users.save(newUser("user1"));

        assertThrows(DuplicateKeyException.class, () -> users.save(newUser("user1")));
    }

    // Needs the NOT NULL on password_hash from the new shema.sql.
    @Test
    void passwordHashIsRequired() {
        User noHash = new User(null, "user1", null, null, null, null, null, null, null);

        assertThrows(DataIntegrityViolationException.class, () -> users.save(noHash));
    }

    @Test
    void userWithPayslipsCannotBeDeleted() {
        int id = users.save(newUser("user1"));
        jdbc.sql("INSERT INTO payslips (rolle, la_datum, monatslohn, alter, anz_kinder, user_id) "
                + "VALUES ('Angestellter', DATE '2026-12-25', 6000.00, 30, 0, :userId)")
            .param("userId", id)
            .update();

        assertThrows(DataIntegrityViolationException.class, () -> users.deleteById(id));
    }

    // ---------- test data ----------

    private static User newUser(String username) {
        return new User(null, username, "hash-" + username, "Muster", "Max", "P-001", "Musterstadt",
            "Beruf", "Firma");
    }

    private static User withId(User u, int id) {
        return new User(id, u.username(), u.passwordHash(), u.name(), u.vorname(),
            u.personalnummer(), u.wohnort(), u.arbeit(), u.arbeitsplatz());
    }
}
