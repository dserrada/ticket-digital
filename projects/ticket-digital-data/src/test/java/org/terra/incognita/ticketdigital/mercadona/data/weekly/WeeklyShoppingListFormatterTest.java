package org.terra.incognita.ticketdigital.mercadona.data.weekly;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WeeklyShoppingListFormatterTest {

    @Test
    void muestraLaSemanaLosProductosDeLaListaYElResumen() {
        WeeklyShoppingList list = new WeeklyShoppingList(LocalDate.of(2026, 10, 26), LocalDate.of(2026, 11, 1), 0.6,
                LocalDate.of(2026, 10, 24), List.of(
                new ProductPrediction("LECHE ENTERA P6", PredictionStatus.EN_LISTA, ModelType.ESPECTRAL, 0.9, 0.976,
                        LocalDate.of(2026, 10, 18), 8),
                new ProductPrediction("SAL", PredictionStatus.BAJO_UMBRAL, ModelType.INTERVALO, 0.05, 0.1,
                        LocalDate.of(2026, 5, 1), 178),
                new ProductPrediction("TURRÓN", PredictionStatus.SIN_DATOS_SUFICIENTES, ModelType.SIN_DATOS_SUFICIENTES,
                        null, null, LocalDate.of(2025, 12, 20), 310)));

        String text = WeeklyShoppingListFormatter.format(list, false);

        assertTrue(text.startsWith("Semana del 26/10/2026 al 01/11/2026"), text);
        assertTrue(text.contains("LECHE ENTERA P6"), text);
        assertTrue(text.contains("98%"), text);
        assertTrue(text.contains("18/10/2026"), text);
        assertFalse(text.contains("SAL "), text);
        assertFalse(text.contains("TURRÓN"), text);
        assertTrue(text.contains("1 producto(s) con probabilidad ≥ 60% de 3 analizados (1 por debajo del umbral, "
                + "0 fuera de temporada, 1 sin datos suficientes)"), text);
    }

    @Test
    void enModoDetalladoMuestraElModeloYLaTasa() {
        WeeklyShoppingList list = new WeeklyShoppingList(LocalDate.of(2026, 10, 26), LocalDate.of(2026, 11, 1), 0.6,
                LocalDate.of(2026, 10, 24), List.of(
                new ProductPrediction("PAN", PredictionStatus.EN_LISTA, ModelType.ESPECTRAL, 0.875, 0.9,
                        LocalDate.of(2026, 10, 24), 2)));

        String text = WeeklyShoppingListFormatter.format(list, true);

        assertTrue(text.contains("ESPECTRAL"), text);
        assertTrue(text.contains("0,875"), text);
    }
}
