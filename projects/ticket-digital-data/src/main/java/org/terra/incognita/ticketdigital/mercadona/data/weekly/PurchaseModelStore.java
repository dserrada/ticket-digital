package org.terra.incognita.ticketdigital.mercadona.data.weekly;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * Persistencia del {@link PurchaseModel} en un fichero de texto, para no repetir la fase
 * offline en cada ejecución. Formato: cabecera {@code clave=valor} y una línea por producto
 * <pre>
 *   modelo;semanasConCompra;ultimaCompra;tasaBase;intervalos;curva;producto
 * </pre>
 * donde los intervalos son {@code semanas:veces,semanas:veces...} y la curva
 * {@code media|k:a:b|k:a:b...}. El nombre del producto va al final para
 * que un {@code ;} en el nombre no desplace las columnas.
 */
public final class PurchaseModelStore {

    private static final Logger logger = LoggerFactory.getLogger(PurchaseModelStore.class);

    private static final String HEADER_COMMENT =
            "# Modelo de predicción semanal de compras de ticket-digital. No editar a mano: se recalcula solo.";

    private PurchaseModelStore() {
    }

    public static void save(PurchaseModel model, Path file) throws IOException {
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        try (BufferedWriter out = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            out.write(HEADER_COMMENT);
            out.newLine();
            writeEntry(out, "version", String.valueOf(PurchaseModelCalculator.MODEL_VERSION));
            writeEntry(out, "huella", model.fingerprint());
            writeEntry(out, "calculado", model.computedOn().toString());
            writeEntry(out, "finHistorico", model.historyEnd().toString());
            writeEntry(out, "minComprasEspectral", String.valueOf(model.minSpectralPurchases()));
            for (ProductModel product : model.products()) {
                out.write(String.join(";",
                        product.type().name(),
                        String.valueOf(product.purchaseWeeks()),
                        product.lastPurchase().toString(),
                        Double.toString(product.baseRate()),
                        formatIntervals(product.intervalCounts()),
                        product.curve() == null ? "" : formatCurve(product.curve()),
                        product.id()));
                out.newLine();
            }
        }
    }

    /**
     * @return el modelo guardado, o vacío si no existe o no se puede leer (en cuyo caso
     * simplemente se recalcula: el fichero es una caché, no un dato que se pueda perder).
     */
    public static Optional<PurchaseModel> load(Path file) {
        if (!Files.exists(file)) {
            return Optional.empty();
        }
        try {
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            String version = null;
            String fingerprint = null;
            LocalDate computedOn = null;
            LocalDate historyEnd = null;
            Integer minSpectral = null;
            List<ProductModel> products = new ArrayList<>();
            for (String line : lines) {
                if (line.isBlank() || line.startsWith("#")) {
                    continue;
                }
                int eq = line.indexOf('=');
                int semicolon = line.indexOf(';');
                if (eq >= 0 && (semicolon < 0 || eq < semicolon)) {
                    String key = line.substring(0, eq);
                    String value = line.substring(eq + 1);
                    switch (key) {
                        case "version" -> version = value;
                        case "huella" -> fingerprint = value;
                        case "calculado" -> computedOn = LocalDate.parse(value);
                        case "finHistorico" -> historyEnd = LocalDate.parse(value);
                        case "minComprasEspectral" -> minSpectral = Integer.parseInt(value);
                        default -> throw new IllegalArgumentException("Clave desconocida: " + key);
                    }
                } else {
                    products.add(parseProduct(line));
                }
            }
            if (!String.valueOf(PurchaseModelCalculator.MODEL_VERSION).equals(version)) {
                logger.debug("Modelo en {} de otra versión ({}): se recalcula.", file, version);
                return Optional.empty();
            }
            if (fingerprint == null || computedOn == null || historyEnd == null || minSpectral == null) {
                throw new IllegalArgumentException("Faltan claves en la cabecera");
            }
            return Optional.of(new PurchaseModel(fingerprint, computedOn, historyEnd, minSpectral, products));
        } catch (IOException | RuntimeException e) {
            logger.warn("No se puede leer el modelo guardado en {} ({}): se recalcula.", file, e.getMessage());
            return Optional.empty();
        }
    }

    private static void writeEntry(BufferedWriter out, String key, String value) throws IOException {
        out.write(key + "=" + value);
        out.newLine();
    }

    private static ProductModel parseProduct(String line) {
        String[] fields = line.split(";", 7);
        if (fields.length != 7) {
            throw new IllegalArgumentException("Línea de producto mal formada: " + line);
        }
        return new ProductModel(
                fields[6],
                ModelType.valueOf(fields[0]),
                Integer.parseInt(fields[1]),
                LocalDate.parse(fields[2]),
                Double.parseDouble(fields[3]),
                parseIntervals(fields[4]),
                fields[5].isEmpty() ? null : parseCurve(fields[5]));
    }

    private static String formatIntervals(SortedMap<Integer, Integer> intervalCounts) {
        StringBuilder sb = new StringBuilder();
        intervalCounts.forEach((weeks, count) -> {
            if (!sb.isEmpty()) {
                sb.append(',');
            }
            sb.append(weeks).append(':').append(count);
        });
        return sb.toString();
    }

    private static SortedMap<Integer, Integer> parseIntervals(String value) {
        SortedMap<Integer, Integer> result = new TreeMap<>();
        if (!value.isEmpty()) {
            for (String entry : value.split(",")) {
                String[] parts = entry.split(":");
                result.put(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
            }
        }
        return result;
    }

    private static String formatCurve(AnnualCurve curve) {
        StringBuilder sb = new StringBuilder(Double.toString(curve.mean()));
        for (AnnualCurve.Harmonic h : curve.harmonics()) {
            sb.append('|').append(h.k()).append(':').append(h.cosCoefficient()).append(':').append(h.sinCoefficient());
        }
        return sb.toString();
    }

    private static AnnualCurve parseCurve(String value) {
        String[] parts = value.split("\\|");
        List<AnnualCurve.Harmonic> harmonics = new ArrayList<>();
        for (int i = 1; i < parts.length; i++) {
            String[] h = parts[i].split(":");
            harmonics.add(new AnnualCurve.Harmonic(Integer.parseInt(h[0]), Double.parseDouble(h[1]), Double.parseDouble(h[2])));
        }
        return new AnnualCurve(Double.parseDouble(parts[0]), harmonics);
    }
}
