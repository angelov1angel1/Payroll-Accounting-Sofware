package ch.angelov.payroll;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

public class PayrollApplicationTests {

    @Test
    void netSalaryDeductsInsurances() {
        // 6000 - 6.9% (414) = 5586
        assertEquals(5586.0, PayrollApplication.netSalary(6000), 0.01);
    }
}