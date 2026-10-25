package org.terra.incognita.ticketdigital.mercadona.data.weekly;

import java.time.LocalDate;
import java.util.List;

/**
 * Modelo completo de la fase offline, tal y como se persiste entre ejecuciones.
 *
 * @param fingerprint          huella de las compras y parámetros con los que se calculó (ver
 *                             {@link PurchaseModelCalculator#fingerprint}); si cambia, hay que recalcular
 * @param computedOn           fecha en que se calculó
 * @param historyEnd           fecha de la compra más reciente usada
 * @param minSpectralPurchases umbral de análisis espectral con el que se calculó
 * @param products             modelo de cada producto
 */
public record PurchaseModel(String fingerprint, LocalDate computedOn, LocalDate historyEnd,
                            int minSpectralPurchases, List<ProductModel> products) {

    public PurchaseModel {
        products = List.copyOf(products);
    }
}
