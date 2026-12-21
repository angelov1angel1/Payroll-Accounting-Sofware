package ch.angelov.payroll.dto;

import ch.angelov.payroll.model.Payslip;
import java.math.BigDecimal;
import java.time.LocalDate;

// A payslip plus everything the pages show, calculated here in Java.
// The database only stores the inputs, so this is calculated fresh every time.
// Sent as CHF and %, but the math runs in whole Rappen (long): double rounds money wrong
// now and then (see halfARappenIsRoundedUp in the tests).
public record CalculatedPayslip(Integer id, String rolle, LocalDate laDatum, double monatslohn,
    int alter, int anzKinder, double freiwilligePk, int pkProzent, double kinderzulagen,
    double bruttolohn, double ahv, double alv, double pk, double freiwilligePkBetrag, double bu,
    double nbu, double abzuege, double nettolohn) {
    public static CalculatedPayslip from(Payslip p) {
        long lohn = times100(p.monatslohn()); // in Rappen
        long freiwilligePk = p.freiwilligePk() == null ? 0 : times100(p.freiwilligePk());
        int pkProzent = pkProzent(p.alter());

        long kinderzulagen = 25000L * p.anzKinder(); // 250 CHF per child
        long bruttolohn = lohn + kinderzulagen;
        long ahv = percent(lohn, 530); // 5.3%
        long alv = percent(lohn, 110); // 1.1%
        long pk = percent(lohn, pkProzent * 100L);
        long freiwilligePkBetrag = percent(lohn, freiwilligePk);
        // Berufsunfall (BU) for the employer, Nichtberufsunfall (NBU) for the employee
        long unfall = percent(lohn, 50); // 0.5%
        long bu = "arbeitgeber".equals(p.rolle()) ? unfall : 0;
        long nbu = "arbeitnehmer".equals(p.rolle()) ? unfall : 0;
        long abzuege = ahv + alv + pk + freiwilligePkBetrag + bu + nbu;
        long nettolohn = bruttolohn - abzuege;

        return new CalculatedPayslip(p.id(), p.rolle(), p.laDatum(), div100(lohn), p.alter(),
            p.anzKinder(), div100(freiwilligePk), pkProzent, div100(kinderzulagen),
            div100(bruttolohn), div100(ahv), div100(alv), div100(pk), div100(freiwilligePkBetrag),
            div100(bu), div100(nbu), div100(abzuege), div100(nettolohn));
    }

    // Pensionskasse in % by age
    static int pkProzent(int alter) {
        if (alter >= 25 && alter <= 34) {
            return 7;
        }
        if (alter >= 35 && alter <= 44) {
            return 10;
        }
        if (alter >= 45 && alter <= 54) {
            return 15;
        }
        if (alter >= 55 && alter <= 65) {
            return 18;
        }
        return 0;
    }

    // The percentage is times 100 as well: percent(600000, 530) = 31800 (5.3% of 6000 CHF).
    private static long percent(long rappen, long percentTimes100) {
        return (rappen * percentTimes100 + 5000) / 10000;
    }

    // 6000.00 -> 600000, 2.50 -> 250. The only BigDecimal: the database sends NUMERIC as one.
    private static long times100(BigDecimal value) {
        return value.movePointRight(2).longValueExact();
    }

    // back to CHF or % for sending: 31800 -> 318.0
    private static double div100(long value) {
        return value / 100.0;
    }
}
