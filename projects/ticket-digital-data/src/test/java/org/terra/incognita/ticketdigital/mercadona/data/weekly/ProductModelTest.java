package org.terra.incognita.ticketdigital.mercadona.data.weekly;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.*;

class ProductModelTest {

    private static ProductModel withIntervals(double baseRate, int... weeksAndCounts) {
        TreeMap<Integer, Integer> counts = new TreeMap<>();
        for (int i = 0; i < weeksAndCounts.length; i += 2) {
            counts.put(weeksAndCounts[i], weeksAndCounts[i + 1]);
        }
        return new ProductModel("X", ModelType.INTERVALO, 10, LocalDate.of(2026, 1, 1), baseRate, counts, null);
    }

    @Test
    void elRiesgoEsLaProporcionDeIntervalosQueAcabanEnEsaSemanaSuavizada() {
        // Intervalos: 4 de 1 semana, 3 de 2 semanas, 1 de 4 semanas; tasa base 0,5
        ProductModel model = withIntervals(0.5, 1, 4, 2, 3, 4, 1);

        assertEquals((4 + 0.5) / (8 + 1), model.hazard(1), 1e-12);
        assertEquals((3 + 0.5) / (4 + 1), model.hazard(2), 1e-12);
        assertEquals((0 + 0.5) / (1 + 1), model.hazard(3), 1e-12);
    }

    @Test
    void masAllaDelIntervaloMasLargoObservadoElRiesgoEsLaTasaBase() {
        ProductModel model = withIntervals(0.05, 1, 3);

        assertEquals(0.05, model.hazard(40), 1e-12);
    }

    @Test
    void siYaSeHaCompradoEsaSemanaElRiesgoEsCero() {
        assertEquals(0, withIntervals(0.5, 1, 4).hazard(0));
    }
}
