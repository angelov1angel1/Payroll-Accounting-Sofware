package ch.angelov.payroll.repository;
import ch.angelov.payroll.model.User;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class UserRepository {
    private final JdbcClient jdbc;

    UserRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public int update(User user) {
        return jdbc
            .sql(("UPDATE users SET username = :username, password_hash = :passwordHash, name = "
                  + ":name, vorname = :vorname, personalnummer = :personalnummer, wohnort = "
                  + ":wohnort, arbeit = :arbeit, arbeitsplatz = :arbeitsplatz  WHERE id = :id"))
            .paramSource(user)
            .update();
    }

    public int save(User user) {
        return jdbc
            .sql("INSERT INTO users (username, password_hash, name, vorname, personalnummer, "
                 + "wohnort, arbeit, arbeitsplatz ) VALUES (:username, :passwordHash, :name, "
                 + ":vorname, :personalnummer, :wohnort, :arbeit, :arbeitsplatz) RETURNING id")
            .paramSource(user)
            .query(Integer.class)
            .single();
    }

    public Optional<User> findByUsername(String username) {
        return jdbc.sql("Select * From users Where username = :username")
            .param("username", username)
            .query(User.class)
            .optional();
    }

    public Optional<User> findById(int id) {
        return jdbc.sql("Select * From users Where id = :id")
            .param("id", id)
            .query(User.class)
            .optional();
    }

    public int deleteById(int id) {
        return jdbc.sql("DELETE FROM users WHERE id = :id").param("id", id).update();
    }
}