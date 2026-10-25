package org.terra.incognita.ticketdigital.mercadona.data.weekly;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.terra.incognita.ticketdigital.mercadona.data.items.PurchasedItemRecord;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WeeklyShoppingListServiceTest {

    @TempDir
    Path tempDir;

    private static PurchasedItemRecord record(String id, LocalDate date) {
        return new PurchasedItemRecord(id, date.atTime(18, 0), 1, BigDecimal.ONE, null, null, BigDecimal.ONE, null);
    }

    private static List<PurchasedItemRecord> weeklyPurchases(LocalDate from, int weeks) {
        List<PurchasedItemRecord> records = new ArrayList<>();
        for (int i = 0; i < weeks; i++) {
            records.add(record("PAN", from.plusWeeks(i)));
        }
        return records;
    }

    private static void markComputedOn(Path modelFile, LocalDate date) throws IOException {
        String content = Files.readString(modelFile).replaceFirst("calculado=\\S+", "calculado=" + date);
        Files.writeString(modelFile, content);
    }

    @Test
    void reutilizaElModeloGuardadoSiNoHayComprasNuevasYLoRecalculaSiLasHay() throws IOException {
        Path modelFile = tempDir.resolve("model.txt");
        LocalDate marker = LocalDate.of(2000, 1, 1);
        List<PurchasedItemRecord> records = new ArrayList<>(weeklyPurchases(LocalDate.of(2026, 6, 6), 10));
        LocalDate reference = LocalDate.of(2026, 8, 20);

        WeeklyShoppingListService.generate(records, reference, PredictionParameters.DEFAULTS, modelFile);
        markComputedOn(modelFile, marker);

        var sameData = WeeklyShoppingListService.loadOrCalculate(
                PurchaseModelCalculator.purchaseDates(records, reference), 15, modelFile);
        assertEquals(marker, sameData.computedOn(), "sin compras nuevas debe reutilizar el modelo guardado");

        records.add(record("PAN", LocalDate.of(2026, 8, 15)));
        var newData = WeeklyShoppingListService.loadOrCalculate(
                PurchaseModelCalculator.purchaseDates(records, reference), 15, modelFile);
        assertNotEquals(marker, newData.computedOn(), "una compra nueva debe forzar el recálculo");
    }

    @Test
    void soloSeUsanLasComprasHastaLaFechaDeReferencia() throws IOException {
        List<PurchasedItemRecord> records = new ArrayList<>(weeklyPurchases(LocalDate.of(2026, 6, 6), 10));
        records.add(record("PAN", LocalDate.of(2026, 10, 24)));

        WeeklyShoppingList list = WeeklyShoppingListService.generate(records, LocalDate.of(2026, 8, 9),
                PredictionParameters.DEFAULTS, tempDir.resolve("model.txt"));

        assertEquals(LocalDate.of(2026, 8, 8), list.historyEnd());
        assertEquals(LocalDate.of(2026, 8, 10), list.weekStart());
        assertEquals(List.of("PAN"), list.inList().stream().map(ProductPrediction::id).toList());
    }

    @Test
    void sinComprasLanzaUnErrorClaro() {
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> WeeklyShoppingListService.generate(
                List.of(), LocalDate.of(2026, 8, 9), PredictionParameters.DEFAULTS, tempDir.resolve("model.txt")));
        assertTrue(e.getMessage().contains("No hay compras"), e.getMessage());
    }
}
