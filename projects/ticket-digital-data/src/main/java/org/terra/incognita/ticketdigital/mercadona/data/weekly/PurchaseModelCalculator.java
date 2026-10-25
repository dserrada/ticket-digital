package org.terra.incognita.ticketdigital.mercadona.data.weekly;

import org.terra.incognita.ticketdigital.mercadona.data.items.PurchasedItemRecord;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Agrupa las compras por producto y calcula el {@link PurchaseModel}, junto con la huella
 * que permite saber si un modelo ya persistido sigue siendo válido.
 * <p>
 * Los productos se identifican solo por su nombre normalizado: para saber si toca
 * comprarlo da igual que unas veces se haya comprado por unidades y otras por peso (a
 * diferencia del índice de inflación, donde sí importa porque los precios no son comparables).
 */
public final class PurchaseModelCalculator {

    /** Se incrementa cuando cambia el algoritmo, para invalidar los modelos persistidos. */
    static final int MODEL_VERSION = 1;

    private PurchaseModelCalculator() {
    }

    /** Fechas de compra de cada producto, solo de las compras hechas hasta {@code cutoff} (incluido). */
    public static SortedMap<String, SortedSet<LocalDate>> purchaseDates(List<PurchasedItemRecord> records, LocalDate cutoff) {
        SortedMap<String, SortedSet<LocalDate>> result = new TreeMap<>();
        for (PurchasedItemRecord record : records) {
            LocalDate date = record.date().toLocalDate();
            if (!date.isAfter(cutoff)) {
                result.computeIfAbsent(record.id(), id -> new TreeSet<>()).add(date);
            }
        }
        return result;
    }

    /**
     * Huella SHA-256 de los pares (producto, fecha) y de los parámetros que afectan a la fase
     * offline: cambia en cuanto se importa un ticket nuevo con algún producto.
     */
    public static String fingerprint(Map<String, ? extends Set<LocalDate>> purchaseDates, int minSpectralPurchases) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(("v" + MODEL_VERSION + ";min=" + minSpectralPurchases + "\n").getBytes(StandardCharsets.UTF_8));
            new TreeMap<>(purchaseDates).forEach((id, dates) -> {
                for (LocalDate date : new TreeSet<>(dates)) {
                    digest.update((id + "\t" + date + "\n").getBytes(StandardCharsets.UTF_8));
                }
            });
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }

    public static PurchaseModel calculate(Map<String, ? extends Set<LocalDate>> purchaseDates, int minSpectralPurchases,
                                          LocalDate computedOn) {
        LocalDate historyEnd = purchaseDates.values().stream()
                .flatMap(Set::stream)
                .max(LocalDate::compareTo)
                .orElseThrow(() -> new IllegalStateException(
                        "No hay compras en el histórico: no se puede calcular la predicción semanal."));
        List<ProductModel> products = ProductModelBuilder.build(purchaseDates, historyEnd, minSpectralPurchases);
        return new PurchaseModel(fingerprint(purchaseDates, minSpectralPurchases), computedOn, historyEnd,
                minSpectralPurchases, products);
    }
}
