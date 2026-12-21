package ch.angelov.payroll.repository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import ch.angelov.payroll.model.Payslip;
import java.util.Optional;
import java.util.List;



@Repository
public class PayslipRepository {
    private final JdbcClient jdbc;

    public PayslipRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Payslip> findByUserId(int userId) {
        return jdbc.sql("SELECT * FROM payslips WHERE user_id = :userId").param("userId", userId).query(Payslip.class).list(); 
    }

    public Optional<Payslip> findById(int id) {
        return jdbc.sql("Select * From payslips Where id = :id").param("id", id).query(Payslip.class).optional();
    }

    public int deleteById(int id) {
        return jdbc.sql("DELETE FROM payslips WHERE id = :id").param("id", id).update();
    }
}