package ch.angelov.payroll.repository;
import ch.angelov.payroll.model.Payslip;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class PayslipRepository {
    private final JdbcClient jdbc;

    public PayslipRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public int update(Payslip payslip) {
        return jdbc
            .sql(("UPDATE payslips SET rolle = :rolle , la_datum = :laDatum, monatslohn = "
                + ":monatslohn, alter = :alter, anz_kinder = :anzKinder, freiwillige_pk = "
                + ":freiwilligePk, user_id = :userId WHERE id = :id"))
            .paramSource(payslip)
            .update();
    }

    public int save(Payslip payslip) {
        return jdbc
            .sql("INSERT INTO payslips (rolle, la_datum, monatslohn, alter, anz_kinder, "
                + "freiwillige_pk, user_id) VALUES (:rolle, :laDatum, :monatslohn, :alter, "
                + ":anzKinder, :freiwilligePk, :userId) RETURNING id")
            .paramSource(payslip)
            .query(Integer.class)
            .single();
    }

    public List<Payslip> findByUserId(int userId) {
        return jdbc.sql("SELECT * FROM payslips WHERE user_id = :userId ORDER BY id")
            .param("userId", userId)
            .query(Payslip.class)
            .list();
    }

    public Optional<Payslip> findById(int id) {
        return jdbc.sql("Select * From payslips Where id = :id")
            .param("id", id)
            .query(Payslip.class)
            .optional();
    }

    public int deleteById(int id) {
        return jdbc.sql("DELETE FROM payslips WHERE id = :id").param("id", id).update();
    }

    public int deleteByUserId(int userId) {
        return jdbc.sql("DELETE FROM payslips WHERE user_id = :userId")
            .param("userId", userId)
            .update();
    }
}