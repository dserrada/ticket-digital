package org.terra.incognita.ticketdigital.mercadona.data.weekly;

import java.time.LocalDate;
import java.util.Collections;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * Resultado de la fase offline para un producto: lo necesario para calcular su
 * probabilidad de compra en cualquier semana sin volver a mirar el histórico.
 *
 * @param id             nombre normalizado del producto
 * @param type           cómo se ha modelado su patrón de compra
 * @param purchaseWeeks  nº de semanas distintas con alguna compra del producto
 * @param lastPurchase   fecha de la última compra
 * @param baseRate       fracción de semanas con compra desde la primera compra hasta el final
 *                       del histórico (compras por semana)
 * @param intervalCounts nº de veces que se ha observado cada intervalo entre dos semanas
 *                       consecutivas con compra, en semanas
 * @param curve          curva anual de tasa de compra (solo {@link ModelType#ESPECTRAL})
 */
public record ProductModel(String id, ModelType type, int purchaseWeeks, LocalDate lastPurchase, double baseRate,
                           SortedMap<Integer, Integer> intervalCounts, AnnualCurve curve) {

    public ProductModel {
        intervalCounts = Collections.unmodifiableSortedMap(new TreeMap<>(intervalCounts));
    }

    /** Tasa de compra λ(w) en la semana ISO indicada: la de la curva anual si la hay, si no la tasa base. */
    public double rateAt(int isoWeek, int weeksInYear) {
        return curve != null ? curve.rateAt(isoWeek, weeksInYear) : baseRate;
    }

    /**
     * Probabilidad de que el producto se compre en la semana {@code gapWeeks} después de la
     * semana de su última compra, sabiendo que no se ha comprado en las anteriores: de las
     * veces que pasaron al menos {@code gapWeeks} semanas entre dos compras, en qué proporción
     * fueron exactamente {@code gapWeeks}. Se suaviza con una observación ficticia de valor
     * {@link #baseRate()} para que un intervalo nunca visto (o visto una sola vez) no dé 0 o 1
     * de forma tajante; más allá del intervalo más largo observado tiende a la tasa base, así
     * que un producto que se dejó de comprar no sale con probabilidad alta.
     */
    public double hazard(long gapWeeks) {
        if (gapWeeks <= 0) {
            return 0;
        }
        int exactly = 0;
        int atLeast = 0;
        for (var entry : intervalCounts.entrySet()) {
            if (entry.getKey() == gapWeeks) {
                exactly += entry.getValue();
            }
            if (entry.getKey() >= gapWeeks) {
                atLeast += entry.getValue();
            }
        }
        return (exactly + baseRate) / (atLeast + 1);
    }
}
