package org.terra.incognita.ticketdigital.mercadona.data.weekly;

import java.util.List;

/**
 * Curva anual de tasa de compra: fracción esperada de semanas con compra (compras por
 * semana) en cada semana ISO del año, como serie de Fourier truncada sobre la fase anual:
 * <pre>
 *   λ(w) = mean + Σ_k [ a_k·cos(2πk·φ) + b_k·sin(2πk·φ) ],   φ = (w-1)/semanasDelAño
 * </pre>
 * acotada a [0, 1]. Sin armónicos es una curva plana (producto sin estacionalidad).
 */
public record AnnualCurve(double mean, List<Harmonic> harmonics) {

    /** Un término de la serie: {@code k} ciclos por año. */
    public record Harmonic(int k, double cosCoefficient, double sinCoefficient) {
    }

    public AnnualCurve {
        harmonics = List.copyOf(harmonics);
    }

    public static AnnualCurve flat(double mean) {
        return new AnnualCurve(mean, List.of());
    }

    public boolean seasonal() {
        return !harmonics.isEmpty();
    }

    /**
     * @param isoWeek     semana ISO 8601 (1-53)
     * @param weeksInYear semanas ISO que tiene ese año (52 o 53)
     */
    public double rateAt(int isoWeek, int weeksInYear) {
        return rateAtPhase((isoWeek - 1) / (double) weeksInYear);
    }

    /** @param phase posición dentro del año, en [0, 1). */
    public double rateAtPhase(double phase) {
        double value = mean;
        for (Harmonic h : harmonics) {
            double angle = 2 * Math.PI * h.k() * phase;
            value += h.cosCoefficient() * Math.cos(angle) + h.sinCoefficient() * Math.sin(angle);
        }
        return Math.clamp(value, 0.0, 1.0);
    }
}
