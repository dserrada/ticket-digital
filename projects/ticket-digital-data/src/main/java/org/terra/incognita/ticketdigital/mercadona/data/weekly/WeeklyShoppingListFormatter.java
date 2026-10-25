package org.terra.incognita.ticketdigital.mercadona.data.weekly;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Da formato de tabla de texto, para consola, a la lista de la compra de la semana.
 */
public final class WeeklyShoppingListFormatter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String ROW_FORMAT = "%-30s %6s  %-14s %16s%n";
    private static final String VERBOSE_ROW_FORMAT = "%-30s %6s  %-14s %16s  %-10s %8s%n";

    private WeeklyShoppingListFormatter() {
    }

    public static String format(WeeklyShoppingList list, boolean verbose) {
        StringBuilder sb = new StringBuilder();
        sb.append("Semana del ").append(DATE.format(list.weekStart()))
                .append(" al ").append(DATE.format(list.weekEnd()))
                .append(System.lineSeparator())
                .append(System.lineSeparator());

        if (list.inList().isEmpty()) {
            sb.append("Ningún producto supera el umbral de ").append(percent(list.alertThreshold())).append('.')
                    .append(System.lineSeparator());
        } else {
            if (verbose) {
                sb.append(String.format(VERBOSE_ROW_FORMAT, "Producto", "Prob.", "Última compra", "Días sin comprar",
                        "Modelo", "λ(w)"));
            } else {
                sb.append(String.format(ROW_FORMAT, "Producto", "Prob.", "Última compra", "Días sin comprar"));
            }
            for (ProductPrediction p : list.inList()) {
                if (verbose) {
                    sb.append(String.format(VERBOSE_ROW_FORMAT, p.id(), percent(p.probability()),
                            DATE.format(p.lastPurchase()), p.daysSincePurchase(), p.modelType(),
                            String.format(Locale.of("es", "ES"), "%.3f", p.rate())));
                } else {
                    sb.append(String.format(ROW_FORMAT, p.id(), percent(p.probability()),
                            DATE.format(p.lastPurchase()), p.daysSincePurchase()));
                }
            }
        }

        sb.append(System.lineSeparator())
                .append(list.inList().size()).append(" producto(s) con probabilidad ≥ ")
                .append(percent(list.alertThreshold()))
                .append(" de ").append(list.predictions().size()).append(" analizados (")
                .append(list.count(PredictionStatus.BAJO_UMBRAL)).append(" por debajo del umbral, ")
                .append(list.count(PredictionStatus.FUERA_DE_TEMPORADA)).append(" fuera de temporada, ")
                .append(list.count(PredictionStatus.SIN_DATOS_SUFICIENTES)).append(" sin datos suficientes).")
                .append(System.lineSeparator())
                .append("Última compra registrada: ").append(DATE.format(list.historyEnd())).append('.')
                .append(System.lineSeparator());
        return sb.toString();
    }

    private static String percent(double value) {
        return Math.round(value * 100) + "%";
    }
}
