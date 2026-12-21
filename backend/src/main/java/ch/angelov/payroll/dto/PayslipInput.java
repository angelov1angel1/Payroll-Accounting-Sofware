package ch.angelov.payroll.dto;

import java.time.LocalDate;

public record PayslipInput(String rolle, LocalDate laDatum, Double monatslohn, Integer alter,
    Integer anzKinder, Double freiwilligePk) {}
