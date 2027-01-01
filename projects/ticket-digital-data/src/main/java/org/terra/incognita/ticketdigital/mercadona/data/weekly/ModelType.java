package org.terra.incognita.ticketdigital.mercadona.data.weekly;

/** Cómo se ha modelado el patrón de compra de un producto. */
public enum ModelType {
    /** Con curva anual obtenida con Lomb-Scargle (productos con historial suficiente). */
    ESPECTRAL,
    /** Solo con los intervalos entre compras, sin componente estacional (pocas compras). */
    INTERVALO,
    /** Una única semana con compra: no hay ningún intervalo del que aprender. */
    SIN_DATOS_SUFICIENTES
}
