package ch.angelov.payroll.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record Payslip(Integer id, String rolle, LocalDate laDatum, BigDecimal monatslohn, int alter,
    int anzKinder, BigDecimal freiwilligePk, int userId) {}