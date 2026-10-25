package org.terra.incognita.ticketdigital.mercadona.data.weekly;

import java.time.DayOfWeek;

/**
 * Parámetros configurables de la predicción (ver {@code docs/prediccion_semanal_compras.md}).
 *
 * @param alertThreshold       probabilidad mínima para incluir un producto en la lista
 * @param minSpectralPurchases semanas con compra mínimas para estimar la curva con Lomb-Scargle
 * @param generationDay        día de la semana en que empieza la semana de la lista
 * @param outOfSeasonRate      tasa λ(w) por debajo de la cual un producto con curva anual se
 *                             considera fuera de temporada
 */
public record PredictionParameters(double alertThreshold, int minSpectralPurchases, DayOfWeek generationDay,
                                   double outOfSeasonRate) {

    public static final double DEFAULT_ALERT_THRESHOLD = 0.6;
    public static final int DEFAULT_MIN_SPECTRAL_PURCHASES = 15;
    public static final DayOfWeek DEFAULT_GENERATION_DAY = DayOfWeek.MONDAY;
    public static final double DEFAULT_OUT_OF_SEASON_RATE = 0.05;

    public static final PredictionParameters DEFAULTS = new PredictionParameters(
            DEFAULT_ALERT_THRESHOLD, DEFAULT_MIN_SPECTRAL_PURCHASES, DEFAULT_GENERATION_DAY, DEFAULT_OUT_OF_SEASON_RATE);

    public PredictionParameters {
        if (alertThreshold < 0 || alertThreshold > 1) {
            throw new IllegalArgumentException("El umbral de alerta debe estar entre 0 y 1: " + alertThreshold);
        }
        if (minSpectralPurchases < 2) {
            throw new IllegalArgumentException("El mínimo de compras para el análisis espectral debe ser al menos 2: "
                    + minSpectralPurchases);
        }
        if (outOfSeasonRate < 0 || outOfSeasonRate > 1) {
            throw new IllegalArgumentException("La tasa de fuera de temporada debe estar entre 0 y 1: " + outOfSeasonRate);
        }
    }
}
