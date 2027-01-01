package org.terra.incognita.ticketdigital.mercadona.gmail;

import com.google.api.client.http.LowLevelHttpRequest;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.client.testing.http.MockHttpTransport;
import com.google.api.client.testing.http.MockLowLevelHttpRequest;
import com.google.api.client.testing.http.MockLowLevelHttpResponse;
import com.google.api.services.gmail.Gmail;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Comprueba cuándo se persiste {@link DownloadState} en {@link GmailTicketDownloader#downloadMessages}:
 * con una API de Gmail simulada que devuelve dos páginas de resultados, la primera con el mensaje
 * más reciente (Gmail ordena del más nuevo al más antiguo).
 */
class GmailTicketDownloaderStateTest {

    private static final Instant NEWEST = Instant.parse("2026-11-10T10:00:00Z");
    private static final Instant OLDEST = Instant.parse("2026-10-01T10:00:00Z");

    @Test
    void siFallaUnaPaginaPosteriorNoSeAvanzaElEstado(@TempDir Path dir) {
        Gmail service = gmail(true);
        DownloadRequest request = request(dir);

        assertThrows(IOException.class, () -> newDownloader().downloadMessages(service, request));

        // Si se hubiese guardado la fecha del mensaje de la primera página, la siguiente
        // ejecución pediría solo mensajes posteriores y el de la segunda página no se
        // descargaría nunca.
        assertFalse(Files.exists(request.stateFile()));
    }

    @Test
    void alTerminarTodasLasPaginasSeGuardaLaFechaDelMensajeMasReciente(@TempDir Path dir) throws IOException {
        DownloadRequest request = request(dir);

        newDownloader().downloadMessages(gmail(false), request);

        assertEquals(NEWEST, DownloadState.load(request.stateFile()).lastMessageDate());
    }

    private static GmailTicketDownloader newDownloader() {
        return new GmailTicketDownloader(accessToken -> "https://www.googleapis.com/auth/gmail.readonly");
    }

    private static DownloadRequest request(Path dir) {
        return new DownloadRequest(dir.resolve("data"), dir.resolve("credentials.json"), dir.resolve("tokens"),
                dir.resolve("state.properties"), "from:ticket_digital@mail.mercadona.com", ".*\\.pdf");
    }

    // Simula la API de Gmail: list sin pageToken -> página 1 (mensaje "nuevo"); list con
    // pageToken -> página 2 (mensaje "viejo"), o un error 503 si failSecondPage; get -> el
    // mensaje pedido, sin adjuntos.
    private static Gmail gmail(boolean failSecondPage) {
        MockHttpTransport transport = new MockHttpTransport() {
            @Override
            public LowLevelHttpRequest buildRequest(String method, String url) {
                return new MockLowLevelHttpRequest(url) {
                    @Override
                    public MockLowLevelHttpResponse execute() {
                        String path = url.replaceFirst("\\?.*", "");
                        if (path.endsWith("/messages")) {
                            if (!url.contains("pageToken=")) {
                                return json("{\"messages\":[{\"id\":\"nuevo\"}],\"nextPageToken\":\"p2\"}");
                            }
                            if (failSecondPage) {
                                return new MockLowLevelHttpResponse().setStatusCode(503)
                                        .setContentType("application/json")
                                        .setContent("{\"error\":{\"code\":503,\"message\":\"Backend Error\"}}");
                            }
                            return json("{\"messages\":[{\"id\":\"viejo\"}]}");
                        }
                        if (path.endsWith("/messages/nuevo")) {
                            return message("nuevo", NEWEST);
                        }
                        if (path.endsWith("/messages/viejo")) {
                            return message("viejo", OLDEST);
                        }
                        return new MockLowLevelHttpResponse().setStatusCode(404);
                    }
                };
            }
        };
        return new Gmail.Builder(transport, GsonFactory.getDefaultInstance(), null)
                .setApplicationName("test")
                .build();
    }

    private static MockLowLevelHttpResponse message(String id, Instant internalDate) {
        return json("{\"id\":\"" + id + "\",\"internalDate\":\"" + internalDate.toEpochMilli()
                + "\",\"payload\":{\"filename\":\"\",\"parts\":[]}}");
    }

    private static MockLowLevelHttpResponse json(String content) {
        return new MockLowLevelHttpResponse().setContentType("application/json").setContent(content);
    }
}
