package org.terra.incognita.ticketdigital.mercadona.data.items;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.*;

class XlsxDatosWriterTest {

    // Domingo: la semana de la hoja "QuéComprar" es la que empieza el lunes 05/10/2026.
    private static final LocalDate REFERENCE_DATE = LocalDate.of(2026, 10, 4);
    private static final String COMPRAR_SHEET = "xl/worksheets/sheet16.xml";

    @Test
    void writeXlsxLeavesInflacionUntouchedWhenThereIsNotEnoughHistory() throws IOException {
        byte[] template = readTemplate();

        // Un único mes de compras: no hay ningún año "completo" (10 de 12 meses), así que
        // InflationAnalyzer no puede fijar año base y la hoja "MiInflación" se deja tal cual.
        List<PurchasedItemRecord> records = List.of(
                new PurchasedItemRecord("BARRA DE PAN", LocalDateTime.of(2026, 9, 1, 10, 0), 1,
                        new BigDecimal("1.10"), null, null, new BigDecimal("1.10"), "2145-013-000001"),
                new PurchasedItemRecord("TOMATE PERA & CO", LocalDateTime.of(2026, 9, 2, 11, 30), 1,
                        null, new BigDecimal("0.750"), new BigDecimal("2.00"), new BigDecimal("1.50"), null)
        );

        File outputFile = Files.createTempFile("Mercadona-test", ".xlsx").toFile();
        outputFile.deleteOnExit();
        XlsxDatosWriter.writeXlsx(template, records, outputFile, REFERENCE_DATE);

        Map<String, byte[]> originalEntries = readZipEntries(template);
        Map<String, byte[]> outputEntries = readZipEntries(Files.readAllBytes(outputFile.toPath()));

        // El conjunto de partes del paquete no cambia: no se añaden ni eliminan entradas.
        assertEquals(originalEntries.keySet(), outputEntries.keySet());

        assertEquals(List.of("xl/worksheets/sheet1.xml", "xl/worksheets/sheet13.xml", COMPRAR_SHEET),
                changedEntries(originalEntries, outputEntries),
                "Solo deben cambiar 'Datos' (sheet1.xml), 'Facturas' (sheet13.xml) y 'QuéComprar' (sheet16.xml) en esta plantilla");
        String changedEntry = "xl/worksheets/sheet1.xml";

        String newSheetXml = new String(outputEntries.get(changedEntry), StandardCharsets.UTF_8);
        assertTrue(newSheetXml.contains("BARRA DE PAN"));
        assertTrue(newSheetXml.contains("TOMATE PERA &amp; CO"), "El id con '&' debe ir escapado en el XML");
        assertTrue(newSheetXml.contains("ref=\"A1:H3\""), "dimension/autoFilter deben cubrir cabecera + 2 filas");
        // 02/09/2026 11:30 -> 46267 días desde la época de Excel + 690/1440 del día, con el estilo
        // fecha+hora (cellXfs 18) de la plantilla.
        assertTrue(newSheetXml.contains("<c r=\"B3\" s=\"18\"><v>46267.4791666667</v></c>"),
                "La fecha debe incluir la hora como fracción del día: " + newSheetXml);
        assertTrue(newSheetXml.contains("<c r=\"B2\" s=\"18\"><v>46266.4166666667</v></c>"),
                "La fecha debe incluir la hora como fracción del día: " + newSheetXml);
        assertTrue(newSheetXml.contains("<c r=\"H2\" t=\"inlineStr\"><is><t>2145-013-000001</t></is></c>"),
                "La columna H debe llevar el número de factura: " + newSheetXml);
        assertFalse(newSheetXml.contains("r=\"H3\""), "Sin número de factura no se escribe la celda");
        assertFalse(newSheetXml.contains("COCKTAIL RODEO"), "Los datos de ejemplo deben desaparecer");
    }

    @Test
    void writeXlsxAlsoFillsInflacionSheetWhenThereIsEnoughHistory() throws IOException {
        byte[] template = readTemplate();

        List<PurchasedItemRecord> records = new ArrayList<>();
        // 2024: PAN comprado en 10 de 12 meses a 1,00€ -> año base, Laspeyres/Paasche = 100 (0,00%)
        for (int month = 1; month <= 10; month++) {
            records.add(new PurchasedItemRecord("PAN", LocalDateTime.of(2024, month, 1, 10, 0), 1,
                    BigDecimal.ONE, null, null, BigDecimal.ONE, null));
        }
        // 2025: PAN sube a 1,10€ -> +10,00% (año incompleto, pero se muestra igualmente)
        records.add(new PurchasedItemRecord("PAN", LocalDateTime.of(2025, 1, 1, 10, 0), 1,
                new BigDecimal("1.10"), null, null, new BigDecimal("1.10"), null));
        records.add(new PurchasedItemRecord("PAN", LocalDateTime.of(2025, 2, 1, 10, 0), 1,
                new BigDecimal("1.10"), null, null, new BigDecimal("1.10"), null));

        File outputFile = Files.createTempFile("Mercadona-test", ".xlsx").toFile();
        outputFile.deleteOnExit();
        XlsxDatosWriter.writeXlsx(template, records, outputFile, REFERENCE_DATE);

        Map<String, byte[]> originalEntries = readZipEntries(template);
        Map<String, byte[]> outputEntries = readZipEntries(Files.readAllBytes(outputFile.toPath()));

        assertEquals(originalEntries.keySet(), outputEntries.keySet());

        List<String> changedEntries = changedEntries(originalEntries, outputEntries);
        assertEquals(4, changedEntries.size(), "Deben cambiar 'Datos', 'Facturas', 'MiInflación' y 'QuéComprar': " + changedEntries);
        assertTrue(changedEntries.contains("xl/worksheets/sheet13.xml"), "La hoja 'Facturas' es sheet13.xml");
        assertTrue(changedEntries.contains("xl/worksheets/sheet1.xml"), "La hoja 'Datos' es sheet1.xml");
        assertTrue(changedEntries.contains("xl/worksheets/sheet3.xml"), "La hoja 'MiInflación' es sheet3.xml en esta plantilla");

        String inflacionSheetXml = new String(outputEntries.get("xl/worksheets/sheet3.xml"), StandardCharsets.UTF_8);
        assertTrue(inflacionSheetXml.contains("r=\"A7\""), "La primera fila de datos debe empezar justo tras la cabecera (fila 6)");
        assertTrue(inflacionSheetXml.contains("<v>2024</v>"));
        assertTrue(inflacionSheetXml.contains("<v>2025</v>"));
        assertTrue(inflacionSheetXml.contains("ref=\"A1:F8\""), "dimension/autoFilter deben cubrir hasta la fila 8 (cabecera fila 6 + 2 años)");

        // Laspeyres/Paasche de 2025 (PAN sube de 1,00€ a 1,10€ -> +10,00%): celda de tipo
        // porcentaje de Excel (estilo 8, formato "0.00%"), guardando la fracción 0,10.
        assertTrue(inflacionSheetXml.contains("<c r=\"D8\" s=\"8\"><v>0.10</v></c>"),
                "D8 (Laspeyres 2025) debe ser una celda porcentaje con la fracción 0,10: " + inflacionSheetXml);
        assertTrue(inflacionSheetXml.contains("<c r=\"E8\" s=\"8\"><v>0.10</v></c>"),
                "E8 (Paasche 2025) debe ser una celda porcentaje con la fracción 0,10: " + inflacionSheetXml);
        // Año base (2024): 0,00% también con formato porcentaje, no como número plano.
        assertTrue(inflacionSheetXml.contains("<c r=\"D7\" s=\"8\"><v>0.00</v></c>"),
                "D7 (Laspeyres año base) debe ser 0,00% con formato porcentaje: " + inflacionSheetXml);
    }

    @Test
    void writeXlsxFillsFacturasSheetWithOneRowPerInvoice() throws IOException {
        byte[] template = readTemplate();

        List<PurchasedItemRecord> records = List.of(
                new PurchasedItemRecord("LECHE", LocalDateTime.of(2026, 9, 2, 11, 30), 6,
                        new BigDecimal("0.95"), null, null, new BigDecimal("5.70"), "2145-013-000002"),
                // A peso: cuenta como 1 unidad (así lo guarda PurchasedItemRecord).
                new PurchasedItemRecord("TOMATE", LocalDateTime.of(2026, 9, 2, 11, 30), 1,
                        null, new BigDecimal("0.750"), new BigDecimal("2.00"), new BigDecimal("1.50"), "2145-013-000002"),
                new PurchasedItemRecord("BARRA DE PAN", LocalDateTime.of(2026, 9, 1, 10, 0), 1,
                        new BigDecimal("1.10"), null, null, new BigDecimal("1.10"), "2145-013-000001"),
                // Sin número de factura: no se puede atribuir a ningún ticket y se omite.
                new PurchasedItemRecord("HUEVOS", LocalDateTime.of(2026, 8, 1, 10, 0), 1,
                        new BigDecimal("2.00"), null, null, new BigDecimal("2.00"), null)
        );

        File outputFile = Files.createTempFile("Mercadona-test", ".xlsx").toFile();
        outputFile.deleteOnExit();
        XlsxDatosWriter.writeXlsx(template, records, outputFile, REFERENCE_DATE);

        String facturasSheetXml = new String(readZipEntries(Files.readAllBytes(outputFile.toPath()))
                .get("xl/worksheets/sheet13.xml"), StandardCharsets.UTF_8);
        assertTrue(facturasSheetXml.contains("<row r=\"2\"><c r=\"A2\" t=\"inlineStr\"><is><t>2145-013-000002</t></is></c>"
                        + "<c r=\"B2\" s=\"18\"><v>46267.4791666667</v></c><c r=\"C2\"><v>2026</v></c>"
                        + "<c r=\"D2\"><v>2</v></c><c r=\"E2\"><v>7</v></c><c r=\"F2\" s=\"6\"><v>7.20</v></c></row>"),
                "Fila 2: primera factura en aparecer, con 2 líneas, 7 unidades y 7,20 € de importe: " + facturasSheetXml);
        assertTrue(facturasSheetXml.contains("<c r=\"A3\" t=\"inlineStr\"><is><t>2145-013-000001</t></is></c>"));
        assertFalse(facturasSheetXml.contains("r=\"A4\""), "El registro sin factura no genera fila");
        assertTrue(facturasSheetXml.contains("ref=\"A1:F3\""), "dimension/autoFilter deben cubrir cabecera + 2 facturas");
        assertFalse(facturasSheetXml.contains("0000-000-000001"), "Los datos de ejemplo deben desaparecer");
    }

    @Test
    void writeXlsxFillsQueComprarSheetWithTheWeeklyShoppingList() throws IOException {
        byte[] template = readTemplate();

        List<PurchasedItemRecord> records = new ArrayList<>();
        // PAN: todas las semanas desde julio, la última el sábado 03/10 -> riesgo de la 1ª semana alto
        for (LocalDate d = LocalDate.of(2026, 7, 4); !d.isAfter(LocalDate.of(2026, 10, 3)); d = d.plusWeeks(1)) {
            records.add(new PurchasedItemRecord("PAN", d.atTime(10, 0), 1, BigDecimal.ONE, null, null, BigDecimal.ONE, "F" + d));
        }
        // SAL: una sola semana -> sin datos suficientes, no aparece
        records.add(new PurchasedItemRecord("SAL", LocalDateTime.of(2026, 9, 5, 10, 0), 1,
                BigDecimal.ONE, null, null, BigDecimal.ONE, "F-SAL"));
        // Compra posterior a la fecha de referencia: no se tiene en cuenta
        records.add(new PurchasedItemRecord("PAN", LocalDateTime.of(2026, 10, 10, 10, 0), 1,
                BigDecimal.ONE, null, null, BigDecimal.ONE, "F-FUTURA"));

        File outputFile = Files.createTempFile("Mercadona-test", ".xlsx").toFile();
        outputFile.deleteOnExit();
        XlsxDatosWriter.writeXlsx(template, records, outputFile, REFERENCE_DATE);

        String comprarSheetXml = new String(readZipEntries(Files.readAllBytes(outputFile.toPath()))
                .get(COMPRAR_SHEET), StandardCharsets.UTF_8);
        assertTrue(comprarSheetXml.contains("<c r=\"B5\" t=\"inlineStr\"><is><t>del 05/10/2026 al 11/10/2026</t></is></c>"),
                "B5 debe indicar la semana de la lista: " + comprarSheetXml);
        assertTrue(comprarSheetXml.contains("Qué comprar esta semana"), "Se conserva el texto de la plantilla");
        // PAN: 13 intervalos de 1 semana, tasa base 1 -> (13 + 1) / (13 + 1) = 100%. Última compra
        // 03/10/2026 = 46298 días desde la época de Excel (estilo fecha corta, cellXfs 1); 2 días
        // hasta el lunes.
        assertTrue(comprarSheetXml.contains("<row r=\"8\"><c r=\"A8\" t=\"inlineStr\"><is><t>PAN</t></is></c>"
                        + "<c r=\"B8\" s=\"19\"><v>1.0</v></c><c r=\"C8\" s=\"1\"><v>46298</v></c>"
                        + "<c r=\"D8\"><v>2</v></c></row>"),
                "Fila 8: PAN con probabilidad (estilo 0%), última compra y días sin comprar: " + comprarSheetXml);
        assertFalse(comprarSheetXml.contains("SAL"), "Los productos sin datos suficientes no aparecen");
        assertFalse(comprarSheetXml.contains("r=\"A9\""), "Solo hay un producto en la lista");
        assertTrue(comprarSheetXml.contains("ref=\"A1:D8\""), "dimension debe cubrir hasta la única fila de datos");
    }

    private static List<String> changedEntries(Map<String, byte[]> originalEntries, Map<String, byte[]> outputEntries) {
        List<String> changed = new ArrayList<>();
        for (Map.Entry<String, byte[]> entry : originalEntries.entrySet()) {
            if (!java.util.Arrays.equals(entry.getValue(), outputEntries.get(entry.getKey()))) {
                changed.add(entry.getKey());
            }
        }
        return changed;
    }

    private static byte[] readTemplate() throws IOException {
        try (InputStream in = XlsxDatosWriter.class.getResourceAsStream("/Mercadona-base.xlsx")) {
            assertNotNull(in, "No se encuentra Mercadona-base.xlsx en el classpath");
            return in.readAllBytes();
        }
    }

    private static Map<String, byte[]> readZipEntries(byte[] zipBytes) throws IOException {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        try (ZipInputStream zin = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry;
            while ((entry = zin.getNextEntry()) != null) {
                entries.put(entry.getName(), zin.readAllBytes());
            }
        }
        return entries;
    }
}
