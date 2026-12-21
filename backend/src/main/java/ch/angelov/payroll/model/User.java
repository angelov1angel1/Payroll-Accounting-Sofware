package ch.angelov.payroll.model;

public record User(Integer id, String username, String passwordHash, String name, String vorname,
    String personalnummer, String wohnort, String arbeit, String arbeitsplatz) {}