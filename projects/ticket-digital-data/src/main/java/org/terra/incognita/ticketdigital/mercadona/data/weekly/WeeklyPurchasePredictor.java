package org.terra.incognita.ticketdigital.mercadona.data.weekly;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Fase online (fase 3 de {@code docs/prediccion_semanal_compras.md}): probabilidad de que
 * cada producto se compre en la semana, como el riesgo empírico de su intervalo entre
 * compras ({@link ProductModel#hazard}) para las semanas transcurridas desde la última
 * compra. Los productos con curva anual que están fuera de temporada quedan a 0.
 */
public final class WeeklyPurchasePredictor {

    // Los productos sin probabilidad (sin datos suficientes) van al final.
    private static final Comparator<ProductPrediction> BY_PROBABILITY_DESCENDING = Comparator
            .comparing(ProductPrediction::probability, Comparator.nullsFirst(Comparator.<Double>naturalOrder()))
            .reversed()
            .thenComparing(ProductPrediction::id);

    private WeeklyPurchasePredictor() {
    }

    /** Primer día de la semana de la lista: el próximo {@code generationDay}, o hoy si ya lo es. */
    public static LocalDate weekStart(LocalDate referenceDate, PredictionParameters parameters) {
        return referenceDate.with(TemporalAdjusters.nextOrSame(parameters.generationDay()));
    }

    public static WeeklyShoppingList predict(PurchaseModel model, LocalDate weekStart, PredictionParameters parameters) {
        LocalDate weekEnd = weekStart.plusDays(6);
        // Si la semana de la lista no empieza en lunes cae a caballo de dos semanas ISO: se
        // toma la de su día central.
        LocalDate midWeek = weekStart.plusDays(3);
        List<ProductPrediction> predictions = new ArrayList<>();
        for (ProductModel product : model.products()) {
            predictions.add(predict(product, weekStart, midWeek, parameters));
        }
        predictions.sort(BY_PROBABILITY_DESCENDING);
        return new WeeklyShoppingList(weekStart, weekEnd, parameters.alertThreshold(), model.historyEnd(), predictions);
    }

    static ProductPrediction predict(ProductModel product, LocalDate weekStart, LocalDate midWeek,
                                     PredictionParameters parameters) {
        long daysSincePurchase = ChronoUnit.DAYS.between(product.lastPurchase(), weekStart);
        if (product.type() == ModelType.SIN_DATOS_SUFICIENTES) {
            return new ProductPrediction(product.id(), PredictionStatus.SIN_DATOS_SUFICIENTES, product.type(),
                    null, null, product.lastPurchase(), daysSincePurchase);
        }
        double rate = product.rateAt(IsoWeeks.week(midWeek), IsoWeeks.weeksInYear(midWeek));
        // El umbral de temporada solo tiene sentido con curva anual: un producto sin ella no
        // tiene temporada, solo un intervalo largo entre compras.
        if (product.type() == ModelType.ESPECTRAL && rate < parameters.outOfSeasonRate()) {
            return new ProductPrediction(product.id(), PredictionStatus.FUERA_DE_TEMPORADA, product.type(),
                    rate, 0.0, product.lastPurchase(), daysSincePurchase);
        }
        double probability = product.hazard(IsoWeeks.weeksBetween(product.lastPurchase(), midWeek));
        PredictionStatus status = probability >= parameters.alertThreshold()
                ? PredictionStatus.EN_LISTA
                : PredictionStatus.BAJO_UMBRAL;
        return new ProductPrediction(product.id(), status, product.type(), rate, probability,
                product.lastPurchase(), daysSincePurchase);
    }
}
