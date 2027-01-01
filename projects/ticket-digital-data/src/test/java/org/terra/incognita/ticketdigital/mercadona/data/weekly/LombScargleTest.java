package org.terra.incognita.ticketdigital.mercadona.data.weekly;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LombScargleTest {

    private static double[] weeklyTimesInYears(int n) {
        double[] t = new double[n];
        for (int i = 0; i < n; i++) {
            t[i] = i / 52.0;
        }
        return t;
    }

    @Test
    void detectaUnaPeriodicidadAnualComoMuySignificativa() {
        double[] t = weeklyTimesInYears(156);
        double[] y = new double[t.length];
        for (int i = 0; i < t.length; i++) {
            y[i] = Math.sin(2 * Math.PI * t[i]) > 0.3 ? 1 : 0;
        }

        double annual = LombScargle.power(t, y, 1);
        double other = LombScargle.power(t, y, 3.7);

        assertTrue(annual > 20, "potencia anual: " + annual);
        assertTrue(annual > 10 * other, "anual " + annual + " frente a " + other);
        assertTrue(LombScargle.falseAlarmProbability(annual, 4) < 1e-6);
    }

    @Test
    void unaSerieConstanteNoTienePotencia() {
        double[] t = weeklyTimesInYears(60);
        double[] y = new double[t.length];
        java.util.Arrays.fill(y, 1);

        assertEquals(0, LombScargle.power(t, y, 1));
    }

    @Test
    void laProbabilidadDeFalsaAlarmaDePotenciaNulaEsUno() {
        assertEquals(1, LombScargle.falseAlarmProbability(0, 4), 1e-12);
    }
}
