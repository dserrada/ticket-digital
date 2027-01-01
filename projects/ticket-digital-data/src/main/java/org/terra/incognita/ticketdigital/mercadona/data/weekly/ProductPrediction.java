package org.terra.incognita.ticketdigital.mercadona.data.weekly;

import java.time.LocalDate;

/**
 * Predicción de un producto para la semana de la lista.
 *
 * @param id                 nombre normalizado del producto
 * @param status             si entra en la lista y, si no, por qué
 * @param modelType          cómo se estimó su tasa de compra
 * @param rate               tasa de compra λ(w) en la semana (compras/semana); {@code null} sin datos suficientes
 * @param probability        probabilidad de compra en la semana, en [0, 1]; {@code null} sin datos suficientes
 * @param lastPurchase       fecha de la última compra
 * @param daysSincePurchase  días desde la última compra hasta el primer día de la semana
 */
public record ProductPrediction(String id, PredictionStatus status, ModelType modelType, Double rate,
                                Double probability, LocalDate lastPurchase, long daysSincePurchase) {
}
