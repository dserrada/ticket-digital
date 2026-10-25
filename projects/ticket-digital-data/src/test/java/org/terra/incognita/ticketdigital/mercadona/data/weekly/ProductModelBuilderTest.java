package org.terra.incognita.ticketdigital.mercadona.data.weekly;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ProductModelBuilderTest {

    private static final LocalDate HISTORY_END = LocalDate.of(2026, 10, 24);

    private static LocalDate isoWeek(int year, int week) {
        return LocalDate.of(year, 6, 1)
                .with(IsoFields.WEEK_OF_WEEK_BASED_YEAR, week)
                .with(java.time.DayOfWeek.SATURDAY);
    }

    @Test
    void unaUnicaSemanaConCompraNoTieneDatosSuficientesAunqueHayaVariasCompras() {
        ProductModel model = ProductModelBuilder.build("TURRÓN",
                List.of(LocalDate.of(2025, 12, 15), LocalDate.of(2025, 12, 17)), HISTORY_END, 15);

        assertEquals(ModelType.SIN_DATOS_SUFICIENTES, model.type());
        assertEquals(1, model.purchaseWeeks());
        assertEquals(LocalDate.of(2025, 12, 17), model.lastPurchase());
    }

    @Test
    void conPocasComprasSoloSeGuardanLosIntervalos() {
        LocalDate start = LocalDate.of(2026, 9, 5);
        ProductModel model = ProductModelBuilder.build("SAL",
                List.of(start, start.plusWeeks(2), start.plusWeeks(4), start.plusWeeks(7)), HISTORY_END, 15);

        assertEquals(ModelType.INTERVALO, model.type());
        assertNull(model.curve());
        assertEquals(Map.of(2, 2, 3, 1), model.intervalCounts());
    }

    @Test
    void unProductoSemanalTieneUnaCurvaPlanaCercanaAUno() {
        List<LocalDate> dates = new ArrayList<>();
        for (LocalDate d = LocalDate.of(2023, 9, 2); !d.isAfter(HISTORY_END); d = d.plusWeeks(1)) {
            dates.add(d);
        }

        ProductModel model = ProductModelBuilder.build("PAN", dates, HISTORY_END, 15);

        assertEquals(ModelType.ESPECTRAL, model.type());
        assertFalse(model.curve().seasonal());
        assertEquals(1.0, model.curve().rateAt(10, 52), 1e-9);
    }

    @Test
    void unProductoDeVeranoTieneTasaAltaEnVeranoYNulaEnInvierno() {
        List<LocalDate> dates = new ArrayList<>();
        for (int year = 2023; year <= 2026; year++) {
            for (int week = 24; week <= 35; week++) {
                dates.add(isoWeek(year, week));
            }
        }

        ProductModel model = ProductModelBuilder.build("GAZPACHO", dates, HISTORY_END, 15);

        assertEquals(ModelType.ESPECTRAL, model.type());
        assertTrue(model.curve().seasonal());
        assertTrue(model.rateAt(30, 52) > 0.6, "julio: " + model.rateAt(30, 52));
        assertTrue(model.rateAt(2, 52) < 0.05, "enero: " + model.rateAt(2, 52));
    }
}
