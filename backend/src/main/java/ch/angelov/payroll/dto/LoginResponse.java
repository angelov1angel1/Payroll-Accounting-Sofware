package ch.angelov.payroll.dto;

// What a login answers: the token for the Authorization header, and who you are.
public record LoginResponse(String token, Integer id, String username) {}
