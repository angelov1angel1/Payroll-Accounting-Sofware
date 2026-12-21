package ch.angelov.payroll.dto;

import ch.angelov.payroll.model.User;

// A user as the frontend sees it: everything except the password hash.
public record UserProfile(Integer id, String username, String name, String vorname,
    String personalnummer, String wohnort, String arbeit, String arbeitsplatz) {
    public static UserProfile from(User user) {
        return new UserProfile(user.id(), user.username(), user.name(), user.vorname(),
            user.personalnummer(), user.wohnort(), user.arbeit(), user.arbeitsplatz());
    }
}
