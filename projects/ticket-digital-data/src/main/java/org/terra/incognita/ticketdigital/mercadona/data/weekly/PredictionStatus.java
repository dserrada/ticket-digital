package org.terra.incognita.ticketdigital.mercadona.data.weekly;

/** Resultado de la predicción de un producto para la semana. */
public enum PredictionStatus {
    /** Probabilidad igual o superior al umbral de alerta: aparece en la lista. */
    EN_LISTA,
    /** Probabilidad por debajo del umbral de alerta. */
    BAJO_UMBRAL,
    /** Producto estacional fuera de su temporada: probabilidad 0 aunque lleve tiempo sin comprarse. */
    FUERA_DE_TEMPORADA,
    /** Una única semana con compra: no se puede estimar. */
    SIN_DATOS_SUFICIENTES
}
