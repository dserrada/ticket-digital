package org.terra.incognita.ticketdigital.mercadona.data.weekly;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.*;

class WeeklyPurchasePredictorTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 10, 26);

    private static ProductModel interval(String id, LocalDate lastPurchase, Map<Integer, Integer> intervals) {
        return new ProductModel(id, ModelType.INTERVALO, 10, lastPurchase, 0.3, new TreeMap<>(intervals), null);
    }

    private static PurchaseModel model(ProductModel... products) {
        return new PurchaseModel("h", MONDAY, MONDAY.minusDays(2), 15, List.of(products));
    }

    @Test
    void laListaSoloIncluyeLosProductosPorEncimaDelUmbralOrdenadosDeMayorAMenor() {
        PurchaseModel model = model(
                interval("SEMANAL", MONDAY.minusDays(2), Map.of(1, 20)),              // ~0,96
                interval("QUINCENAL", MONDAY.minusDays(9), Map.of(2, 10)),            // ~0,94 a la 2ª semana
                interval("QUINCENAL RECIEN", MONDAY.minusDays(2), Map.of(2, 10)),     // ~0,03 a la 1ª semana
                interval("CASI SEMANAL", MONDAY.minusDays(2), Map.of(1, 7, 2, 3)));   // ~0,66

        WeeklyShoppingList list = WeeklyPurchasePredictor.predict(model, MONDAY, PredictionParameters.DEFAULTS);

        assertEquals(List.of("SEMANAL", "QUINCENAL", "CASI SEMANAL"),
                list.inList().stream().map(ProductPrediction::id).toList());
        assertEquals(PredictionStatus.BAJO_UMBRAL, list.predictions().getLast().status());
    }

    @Test
    void unProductoFueraDeTemporadaNoApareceAunqueLleveMesesSinComprarse() {
        AnnualCurve summerOnly = new AnnualCurve(0.2, List.of(new AnnualCurve.Harmonic(1, -0.4, 0)));
        ProductModel gazpacho = new ProductModel("GAZPACHO", ModelType.ESPECTRAL, 40, LocalDate.of(2026, 8, 29), 0.2,
                new TreeMap<>(Map.of(1, 30, 9, 1)), summerOnly);
        PurchaseModel model = model(gazpacho);

        // Semana 2 (enero): cos(2π·1/52) ≈ 1 → λ ≈ 0,2 - 0,4 < 0, acotado a 0
        WeeklyShoppingList list = WeeklyPurchasePredictor.predict(model, LocalDate.of(2027, 1, 11),
                PredictionParameters.DEFAULTS);

        ProductPrediction prediction = list.predictions().getFirst();
        assertEquals(PredictionStatus.FUERA_DE_TEMPORADA, prediction.status());
        assertEquals(0.0, prediction.probability());
        assertTrue(list.inList().isEmpty());
    }

    @Test
    void losProductosConUnaSolaCompraQuedanMarcadosYExcluidos() {
        ProductModel once = new ProductModel("RARO", ModelType.SIN_DATOS_SUFICIENTES, 1, MONDAY.minusDays(30), 0.1,
                new TreeMap<>(), null);

        WeeklyShoppingList list = WeeklyPurchasePredictor.predict(model(once), MONDAY,
                new PredictionParameters(0, 15, DayOfWeek.MONDAY, 0.05));

        assertEquals(PredictionStatus.SIN_DATOS_SUFICIENTES, list.predictions().getFirst().status());
        assertNull(list.predictions().getFirst().probability());
        assertTrue(list.inList().isEmpty());
    }

    @Test
    void laSemanaEmpiezaElProximoDiaDeGeneracionOHoySiYaLoEs() {
        PredictionParameters monday = PredictionParameters.DEFAULTS;
        PredictionParameters friday = new PredictionParameters(0.6, 15, DayOfWeek.FRIDAY, 0.05);

        assertEquals(MONDAY, WeeklyPurchasePredictor.weekStart(LocalDate.of(2026, 10, 25), monday));
        assertEquals(MONDAY, WeeklyPurchasePredictor.weekStart(MONDAY, monday));
        assertEquals(LocalDate.of(2026, 10, 30), WeeklyPurchasePredictor.weekStart(MONDAY, friday));
    }

    @Test
    void losDiasSinComprarSeCuentanHastaElPrimerDiaDeLaSemana() {
        WeeklyShoppingList list = WeeklyPurchasePredictor.predict(
                model(interval("PAN", LocalDate.of(2026, 10, 18), Map.of(1, 5))), MONDAY, PredictionParameters.DEFAULTS);

        assertEquals(8, list.predictions().getFirst().daysSincePurchase());
    }
}
