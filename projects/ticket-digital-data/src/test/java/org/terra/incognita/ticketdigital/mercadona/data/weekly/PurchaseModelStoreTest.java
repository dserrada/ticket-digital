package org.terra.incognita.ticketdigital.mercadona.data.weekly;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.*;

class PurchaseModelStoreTest {

    @TempDir
    Path tempDir;

    @Test
    void loQueSeGuardaSeVuelveALeerIgualInclusoConSeparadoresEnElNombre() throws IOException {
        AnnualCurve curve = new AnnualCurve(0.4, List.of(new AnnualCurve.Harmonic(1, 0.1, -0.2),
                new AnnualCurve.Harmonic(3, 0.05, 0.0)));
        PurchaseModel model = new PurchaseModel("abc123", LocalDate.of(2026, 10, 25), LocalDate.of(2026, 10, 24), 15,
                List.of(
                        new ProductModel("PAN; BARRA=1", ModelType.ESPECTRAL, 30, LocalDate.of(2026, 10, 24), 0.4,
                                new TreeMap<>(Map.of(1, 20, 3, 9)), curve),
                        new ProductModel("SAL", ModelType.INTERVALO, 3, LocalDate.of(2026, 5, 1), 0.05,
                                new TreeMap<>(Map.of(10, 2)), null),
                        new ProductModel("RARO", ModelType.SIN_DATOS_SUFICIENTES, 1, LocalDate.of(2025, 1, 1), 0.01,
                                new TreeMap<>(), null)));
        Path file = tempDir.resolve("sub/model.txt");

        PurchaseModelStore.save(model, file);

        assertEquals(model, PurchaseModelStore.load(file).orElseThrow());
    }

    @Test
    void unFicheroInexistenteOCorruptoSeIgnoraParaRecalcular() throws IOException {
        Path file = tempDir.resolve("model.txt");
        assertTrue(PurchaseModelStore.load(file).isEmpty());

        Files.writeString(file, "version=1\nhuella=x\nESPECTRAL;no-es-un-numero");
        assertTrue(PurchaseModelStore.load(file).isEmpty());
    }
}
