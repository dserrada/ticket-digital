package org.terra.incognita.ticketdigital.mercadona.data.weekly;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.terra.incognita.ticketdigital.mercadona.data.items.PurchasedItemRecord;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.SortedSet;

/**
 * Fachada de la predicción semanal: reutiliza el modelo persistido si sigue siendo válido
 * (misma huella: no hay compras nuevas ni ha cambiado el umbral espectral) o lo recalcula
 * y lo guarda, y después calcula la lista de la semana.
 */
public final class WeeklyShoppingListService {

    private static final Logger logger = LoggerFactory.getLogger(WeeklyShoppingListService.class);

    private WeeklyShoppingListService() {
    }

    /**
     * @param referenceDate fecha en la que se genera la lista; solo se usan las compras hasta
     *                      ese día (incluido), lo que permite también evaluarla sobre el pasado
     * @param modelFile     fichero donde se persiste el modelo de la fase offline
     */
    public static WeeklyShoppingList generate(List<PurchasedItemRecord> records, LocalDate referenceDate,
                                              PredictionParameters parameters, Path modelFile) throws IOException {
        SortedMap<String, SortedSet<LocalDate>> purchaseDates =
                PurchaseModelCalculator.purchaseDates(records, referenceDate);
        PurchaseModel model = loadOrCalculate(purchaseDates, parameters.minSpectralPurchases(), modelFile);
        LocalDate weekStart = WeeklyPurchasePredictor.weekStart(referenceDate, parameters);
        return WeeklyPurchasePredictor.predict(model, weekStart, parameters);
    }

    /**
     * Igual que {@link #generate(List, LocalDate, PredictionParameters, Path)} pero sin
     * persistir el modelo: para quien solo necesita la lista una vez (p.ej. al generar el xlsx).
     */
    public static WeeklyShoppingList generate(List<PurchasedItemRecord> records, LocalDate referenceDate,
                                              PredictionParameters parameters) {
        SortedMap<String, SortedSet<LocalDate>> purchaseDates =
                PurchaseModelCalculator.purchaseDates(records, referenceDate);
        PurchaseModel model = PurchaseModelCalculator.calculate(purchaseDates, parameters.minSpectralPurchases(),
                LocalDate.now());
        LocalDate weekStart = WeeklyPurchasePredictor.weekStart(referenceDate, parameters);
        return WeeklyPurchasePredictor.predict(model, weekStart, parameters);
    }

    static PurchaseModel loadOrCalculate(SortedMap<String, ? extends Set<LocalDate>> purchaseDates,
                                         int minSpectralPurchases, Path modelFile) throws IOException {
        String fingerprint = PurchaseModelCalculator.fingerprint(purchaseDates, minSpectralPurchases);
        Optional<PurchaseModel> stored = PurchaseModelStore.load(modelFile);
        if (stored.isPresent() && stored.get().fingerprint().equals(fingerprint)) {
            logger.debug("Reutilizando el modelo calculado el {} ({}).", stored.get().computedOn(), modelFile);
            return stored.get();
        }
        logger.info("Calculando el modelo de predicción ({} productos)...", purchaseDates.size());
        PurchaseModel model = PurchaseModelCalculator.calculate(purchaseDates, minSpectralPurchases, LocalDate.now());
        PurchaseModelStore.save(model, modelFile);
        logger.debug("Modelo guardado en {}.", modelFile);
        return model;
    }
}
