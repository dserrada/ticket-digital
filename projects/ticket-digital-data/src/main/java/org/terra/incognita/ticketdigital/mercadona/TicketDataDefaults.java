package org.terra.incognita.ticketdigital.mercadona;

import java.nio.file.Path;

/**
 * Valores por defecto usados cuando no se especifica {@code --data-dir} (ni {@code --model-file}). Coincide con
 * {@code GmailDownloadDefaults.dataDir()} de ticket-digital-tickets-downloader: ese es el
 * directorio donde {@code download-tickets} guarda los PDF por defecto, así que es el
 * directorio natural para analizar si no se indica otro.
 */
final class TicketDataDefaults {

    private TicketDataDefaults() {
    }

    static Path dataDir() {
        return Path.of(System.getProperty("user.home"), ".ticket-digital", "data");
    }

    // Junto al estado de la descarga de Gmail: es una caché que se regenera sola, no un dato.
    static Path weeklyModelFile() {
        return Path.of(System.getProperty("user.home"), ".ticket-digital", "state", "weekly-purchase-model.txt");
    }
}
