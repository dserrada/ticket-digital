package org.terra.incognita.ticketdigital.mercadona.data.weekly;

/**
 * Periodograma de Lomb-Scargle normalizado (Press et al., <i>Numerical Recipes</i>,
 * §13.8), para series muestreadas en instantes no necesariamente equiespaciados.
 * <p>
 * Se evalúa frecuencia a frecuencia (no con la versión rápida por FFT): con ~150 puntos
 * por producto y unas pocas frecuencias de interés, el coste es despreciable y el código
 * es una traducción directa de la fórmula.
 */
public final class LombScargle {

    private LombScargle() {
    }

    /**
     * @param t         instantes de muestreo
     * @param y         valores observados en cada instante
     * @param frequency frecuencia en ciclos por unidad de {@code t}
     * @return potencia normalizada por la varianza de {@code y}; bajo la hipótesis nula
     * (ruido sin periodicidad) sigue una distribución exponencial de media 1. Devuelve 0
     * si {@code y} es constante (no hay nada que explicar).
     */
    public static double power(double[] t, double[] y, double frequency) {
        if (t.length != y.length) {
            throw new IllegalArgumentException("t e y deben tener la misma longitud");
        }
        int n = y.length;
        if (n < 2) {
            return 0;
        }
        double mean = 0;
        for (double v : y) {
            mean += v;
        }
        mean /= n;
        double variance = 0;
        for (double v : y) {
            variance += (v - mean) * (v - mean);
        }
        variance /= n - 1;
        if (variance == 0) {
            return 0;
        }

        double omega = 2 * Math.PI * frequency;
        // tau hace la potencia invariante a desplazamientos del origen de tiempos.
        double sin2 = 0;
        double cos2 = 0;
        for (double ti : t) {
            sin2 += Math.sin(2 * omega * ti);
            cos2 += Math.cos(2 * omega * ti);
        }
        double tau = Math.atan2(sin2, cos2) / (2 * omega);

        double yc = 0;
        double ys = 0;
        double cc = 0;
        double ss = 0;
        for (int i = 0; i < n; i++) {
            double arg = omega * (t[i] - tau);
            double c = Math.cos(arg);
            double s = Math.sin(arg);
            double dy = y[i] - mean;
            yc += dy * c;
            ys += dy * s;
            cc += c * c;
            ss += s * s;
        }
        double cosTerm = cc == 0 ? 0 : yc * yc / cc;
        double sinTerm = ss == 0 ? 0 : ys * ys / ss;
        return (cosTerm + sinTerm) / (2 * variance);
    }

    /**
     * Probabilidad de falsa alarma: probabilidad de que, sin ninguna periodicidad real,
     * alguna de {@code independentFrequencies} frecuencias examinadas dé una potencia al
     * menos igual a {@code power} por puro azar.
     */
    public static double falseAlarmProbability(double power, int independentFrequencies) {
        return 1 - Math.pow(1 - Math.exp(-power), independentFrequencies);
    }
}
