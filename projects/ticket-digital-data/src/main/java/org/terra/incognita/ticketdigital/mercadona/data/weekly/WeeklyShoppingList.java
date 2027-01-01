package org.terra.incognita.ticketdigital.mercadona.data.weekly;

import java.time.LocalDate;
import java.util.List;

/**
 * Resultado de la predicción para una semana: todos los productos (ordenados por
 * probabilidad descendente), no solo los que entran en la lista, para poder informar de
 * cuántos se han descartado y por qué.
 */
public record WeeklyShoppingList(LocalDate weekStart, LocalDate weekEnd, double alertThreshold,
                                 LocalDate historyEnd, List<ProductPrediction> predictions) {

    public WeeklyShoppingList {
        predictions = List.copyOf(predictions);
    }

    public List<ProductPrediction> inList() {
        return predictions.stream().filter(p -> p.status() == PredictionStatus.EN_LISTA).toList();
    }

    public long count(PredictionStatus status) {
        return predictions.stream().filter(p -> p.status() == status).count();
    }
}
