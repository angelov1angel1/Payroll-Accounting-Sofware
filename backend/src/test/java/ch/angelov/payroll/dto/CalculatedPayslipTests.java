package ch.angelov.payroll.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ch.angelov.payroll.model.Payslip;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

// Plain unit tests for the salary calculation: no Spring, no database, no Docker,
// so they also run inside "docker build".
class CalculatedPayslipTests {
    @Test
    void employeeExample() {
        // 6000 CHF, 30 years old (PK 7%), 2 children, 2.5% voluntary PK
        CalculatedPayslip result = calculate("arbeitnehmer", "6000.00", 30, 2, "2.50");

        assertEquals(500.0, result.kinderzulagen());
        assertEquals(6500.0, result.bruttolohn());
        assertEquals(318.0, result.ahv());
        assertEquals(66.0, result.alv());
        assertEquals(420.0, result.pk());
        assertEquals(150.0, result.freiwilligePkBetrag());
        assertEquals(0.0, result.bu());
        assertEquals(30.0, result.nbu());
        assertEquals(984.0, result.abzuege());
        assertEquals(5516.0, result.nettolohn());
    }

    @Test
    void netSalaryDeductsInsurances() {
        CalculatedPayslip result = calculate("arbeitnehmer", "6000.00", 24, 0, null);

        assertEquals(414.0, result.abzuege());
        assertEquals(5586.0, result.nettolohn());
    }

    @Test
    void employerPaysBuInsteadOfNbu() {
        CalculatedPayslip result = calculate("arbeitgeber", "6000.00", 30, 0, null);

        assertEquals(30.0, result.bu());
        assertEquals(0.0, result.nbu());
    }

    @Test
    void pensionDependsOnTheAge() {
        assertEquals(0, CalculatedPayslip.pkProzent(24));
        assertEquals(7, CalculatedPayslip.pkProzent(25));
        assertEquals(10, CalculatedPayslip.pkProzent(44));
        assertEquals(15, CalculatedPayslip.pkProzent(45));
        assertEquals(18, CalculatedPayslip.pkProzent(65));
        assertEquals(0, CalculatedPayslip.pkProzent(66));
    }

    @Test
    void noVoluntaryPkCountsAsZero() {
        CalculatedPayslip result = calculate("arbeitnehmer", "6000.00", 30, 0, null);

        assertEquals(0.0, result.freiwilligePk());
        assertEquals(0.0, result.freiwilligePkBetrag());
    }

    @Test
    void amountsAreRoundedToRappen() {
        // 5.3% of 1234.56 = 65.43168
        assertEquals(65.43, calculate("arbeitnehmer", "1234.56", 20, 0, null).ahv());
    }

    // 5.3% of 4885.00 = 258.905, so 258.91. With double,
    // Math.round(4885.0 * 5.3 / 100 * 100) / 100.0 gives 258.9: the reason for the Rappen math.
    @Test
    void halfARappenIsRoundedUp() {
        assertEquals(258.91, calculate("arbeitnehmer", "4885.00", 20, 0, null).ahv());
    }

    private static CalculatedPayslip calculate(
        String rolle, String monatslohn, int alter, int kinder, String freiwilligePk) {
        return CalculatedPayslip.from(
            new Payslip(1, rolle, LocalDate.of(2026, 12, 25), new BigDecimal(monatslohn), alter,
                kinder, freiwilligePk == null ? null : new BigDecimal(freiwilligePk), 1));
    }
}
