package org.terra.incognita.ticketdigital.mercadona.data.weekly;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.IsoFields;
import java.time.temporal.TemporalAdjusters;

/**
 * Utilidades de semanas ISO 8601 ({@link IsoFields#WEEK_OF_WEEK_BASED_YEAR}), que evitan
 * ambigüedades en el cambio de año (semana 52/53 → semana 1).
 */
final class IsoWeeks {

    private IsoWeeks() {
    }

    static LocalDate mondayOf(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    static int week(LocalDate date) {
        return date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
    }

    static int weekBasedYear(LocalDate date) {
        return date.get(IsoFields.WEEK_BASED_YEAR);
    }

    static int weeksInYear(LocalDate date) {
        return (int) date.range(IsoFields.WEEK_OF_WEEK_BASED_YEAR).getMaximum();
    }

    /** Posición de la semana de {@code date} dentro de su año ISO, en [0, 1). */
    static double phase(LocalDate date) {
        return (week(date) - 1) / (double) weeksInYear(date);
    }

    /** Nº de semanas entre los lunes de las semanas de {@code from} y {@code to}. */
    static long weeksBetween(LocalDate from, LocalDate to) {
        return ChronoUnit.WEEKS.between(mondayOf(from), mondayOf(to));
    }
}
