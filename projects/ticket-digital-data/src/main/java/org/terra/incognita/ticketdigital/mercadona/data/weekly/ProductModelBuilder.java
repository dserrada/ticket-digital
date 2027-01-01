package org.terra.incognita.ticketdigital.mercadona.data.weekly;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.NavigableSet;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Fase offline (fases 1 y 2 de {@code docs/prediccion_semanal_compras.md}): construye,
 * para cada producto, la serie semanal de compra (1 si hubo alguna compra esa semana, 0
 * si no), los intervalos entre semanas consecutivas con compra y su tasa base, y además:
 * <ul>
 *   <li>con al menos {@code minSpectralPurchases} semanas con compra, una curva anual
 *       ({@link ModelType#ESPECTRAL}) con los armónicos anuales que Lomb-Scargle detecta
 *       como significativos;</li>
 *   <li>con menos, nada más ({@link ModelType#INTERVALO});</li>
 *   <li>con una única semana con compra no hay intervalos: {@link ModelType#SIN_DATOS_SUFICIENTES}.</li>
 * </ul>
 */
public final class ProductModelBuilder {

    /**
     * Armónicos anuales examinados: 1 a 4 ciclos por año (periodos de 12, 6, 4 y 3 meses),
     * suficientes para dibujar una temporada de unos pocos meses. Las periodicidades de
     * consumo que no encajan en el año (cada 2 semanas, cada 5...) no tienen sentido en una
     * curva anual: quedan recogidas en los intervalos entre compras (fase online).
     */
    static final int MAX_HARMONIC = 4;

    /** Probabilidad de falsa alarma máxima para aceptar un armónico como estacionalidad real. */
    static final double MAX_FALSE_ALARM_PROBABILITY = 0.01;

    /**
     * Semanas mínimas de serie para buscar estacionalidad: con menos de un año no se ha
     * visto ni un ciclo anual completo, así que cualquier "temporada" sería un artefacto.
     */
    static final int MIN_WEEKS_FOR_SEASONALITY = 52;

    private ProductModelBuilder() {
    }

    /**
     * @param purchaseDates fechas de compra por producto
     * @param historyEnd    fecha de la compra más reciente del histórico (de cualquier producto):
     *                      marca el final de la serie de cada producto, ya que hasta ese día se
     *                      sabe que el producto no se ha vuelto a comprar
     */
    public static List<ProductModel> build(Map<String, ? extends Collection<LocalDate>> purchaseDates,
                                           LocalDate historyEnd, int minSpectralPurchases) {
        List<ProductModel> models = new ArrayList<>();
        purchaseDates.forEach((id, dates) -> models.add(build(id, dates, historyEnd, minSpectralPurchases)));
        return models;
    }

    static ProductModel build(String id, Collection<LocalDate> dates, LocalDate historyEnd,
                              int minSpectralPurchases) {
        NavigableSet<LocalDate> purchaseMondays = new TreeSet<>();
        for (LocalDate date : dates) {
            purchaseMondays.add(IsoWeeks.mondayOf(date));
        }
        LocalDate lastPurchase = dates.stream().max(LocalDate::compareTo).orElseThrow();
        int purchaseWeeks = purchaseMondays.size();
        LocalDate lastMonday = IsoWeeks.mondayOf(historyEnd);
        double baseRate = purchaseWeeks / (double) (IsoWeeks.weeksBetween(purchaseMondays.first(), lastMonday) + 1);

        SortedMap<Integer, Integer> intervalCounts = new TreeMap<>();
        LocalDate previous = null;
        for (LocalDate monday : purchaseMondays) {
            if (previous != null) {
                intervalCounts.merge((int) IsoWeeks.weeksBetween(previous, monday), 1, Integer::sum);
            }
            previous = monday;
        }

        if (purchaseWeeks < 2) {
            return new ProductModel(id, ModelType.SIN_DATOS_SUFICIENTES, purchaseWeeks, lastPurchase, baseRate,
                    intervalCounts, null);
        }
        if (purchaseWeeks < minSpectralPurchases) {
            return new ProductModel(id, ModelType.INTERVALO, purchaseWeeks, lastPurchase, baseRate, intervalCounts, null);
        }
        AnnualCurve curve = fitCurve(purchaseMondays, lastMonday);
        return new ProductModel(id, ModelType.ESPECTRAL, purchaseWeeks, lastPurchase, baseRate, intervalCounts, curve);
    }

    // Serie semanal desde la primera compra del producto (no desde el inicio del histórico,
    // para no diluir la tasa de un producto que se empezó a comprar más tarde) hasta el final
    // del histórico. El tiempo se mide en años (año ISO + fase), de forma que el armónico k
    // tiene exactamente k ciclos por año.
    static AnnualCurve fitCurve(NavigableSet<LocalDate> purchaseMondays, LocalDate lastMonday) {
        LocalDate firstMonday = purchaseMondays.first();
        int n = (int) IsoWeeks.weeksBetween(firstMonday, lastMonday) + 1;
        double[] t = new double[n];
        double[] phase = new double[n];
        double[] y = new double[n];
        double mean = 0;
        for (int i = 0; i < n; i++) {
            LocalDate monday = firstMonday.plusWeeks(i);
            phase[i] = IsoWeeks.phase(monday);
            t[i] = IsoWeeks.weekBasedYear(monday) + phase[i];
            y[i] = purchaseMondays.contains(monday) ? 1 : 0;
            mean += y[i];
        }
        mean /= n;
        if (n < MIN_WEEKS_FOR_SEASONALITY) {
            return AnnualCurve.flat(mean);
        }

        List<Integer> significant = new ArrayList<>();
        for (int k = 1; k <= MAX_HARMONIC; k++) {
            double power = LombScargle.power(t, y, k);
            if (LombScargle.falseAlarmProbability(power, MAX_HARMONIC) < MAX_FALSE_ALARM_PROBABILITY) {
                significant.add(k);
            }
        }
        if (significant.isEmpty()) {
            return AnnualCurve.flat(mean);
        }
        return leastSquares(phase, y, significant, mean);
    }

    // Ajuste por mínimos cuadrados de y ≈ c0 + Σ a_k·cos(2πkφ) + b_k·sin(2πkφ) sobre los
    // armónicos significativos, resolviendo las ecuaciones normales (como mucho 9 incógnitas).
    private static AnnualCurve leastSquares(double[] phase, double[] y, List<Integer> harmonics, double fallbackMean) {
        int p = 1 + 2 * harmonics.size();
        double[][] ata = new double[p][p];
        double[] aty = new double[p];
        double[] row = new double[p];
        for (int i = 0; i < y.length; i++) {
            row[0] = 1;
            for (int j = 0; j < harmonics.size(); j++) {
                double angle = 2 * Math.PI * harmonics.get(j) * phase[i];
                row[1 + 2 * j] = Math.cos(angle);
                row[2 + 2 * j] = Math.sin(angle);
            }
            for (int a = 0; a < p; a++) {
                aty[a] += row[a] * y[i];
                for (int b = 0; b < p; b++) {
                    ata[a][b] += row[a] * row[b];
                }
            }
        }
        double[] solution = solve(ata, aty);
        if (solution == null) {
            return AnnualCurve.flat(fallbackMean);
        }
        List<AnnualCurve.Harmonic> fitted = new ArrayList<>();
        for (int j = 0; j < harmonics.size(); j++) {
            fitted.add(new AnnualCurve.Harmonic(harmonics.get(j), solution[1 + 2 * j], solution[2 + 2 * j]));
        }
        return new AnnualCurve(solution[0], fitted);
    }

    // Eliminación gaussiana con pivote parcial; null si el sistema es singular.
    private static double[] solve(double[][] a, double... b) {
        int n = b.length;
        double[][] m = new double[n][];
        for (int i = 0; i < n; i++) {
            m[i] = Arrays.copyOf(a[i], n + 1);
            m[i][n] = b[i];
        }
        for (int col = 0; col < n; col++) {
            int pivot = col;
            for (int r = col + 1; r < n; r++) {
                if (Math.abs(m[r][col]) > Math.abs(m[pivot][col])) {
                    pivot = r;
                }
            }
            if (Math.abs(m[pivot][col]) < 1e-9) {
                return null;
            }
            double[] tmp = m[col];
            m[col] = m[pivot];
            m[pivot] = tmp;
            for (int r = col + 1; r < n; r++) {
                double factor = m[r][col] / m[col][col];
                for (int c = col; c <= n; c++) {
                    m[r][c] -= factor * m[col][c];
                }
            }
        }
        double[] x = new double[n];
        for (int r = n - 1; r >= 0; r--) {
            double sum = m[r][n];
            for (int c = r + 1; c < n; c++) {
                sum -= m[r][c] * x[c];
            }
            x[r] = sum / m[r][r];
        }
        return x;
    }
}
