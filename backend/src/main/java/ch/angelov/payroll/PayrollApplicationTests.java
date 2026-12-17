package ch.angelov.payroll;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class PayrollApplication {

    public static void main(String[] args) {
        SpringApplication.run(PayrollApplication.class, args);
    }

    public static double netSalary(double salary) {
        return salary - salary * (0.053 + 0.011 + 0.005);
    }
}