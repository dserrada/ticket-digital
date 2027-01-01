package org.terra.incognita.ticketdigital.mercadona.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.text.ParseException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for the OneItemByUnit class, focusing on the parser method.
 */
class OneItemByUnitTest {

    @Test
    @DisplayName("Debería parsear correctamente una línea válida con una unidad")
    void testParseValidSingleItem() throws ParseException {
        String line = "1 PRODUCTO 1,50";
        ParserStatusInfo status = new ParserStatusInfo(line);
        OneItemByUnit item = OneItemByUnit.parse(status);

        assertNotNull(item, "El item no debería ser null");
        assertEquals("PRODUCTO", item.id());
        assertEquals(1, item.quantity());
        assertNull(item.unitPrice());
        assertEquals(new BigDecimal("1.50"), item.price());
        assertEquals(new BigDecimal("1.50"), item.calculatedPrice());
    }

    @Test
    @DisplayName("Debería parsear correctamente una línea con muchos espacios entre descripción e importe")
    void testParseValidItemWithManySpaces() throws ParseException {
        // Ejemplo real del archivo de ticket
        String line = "1   BARRA DE PAN                                    0,48";
        ParserStatusInfo status = new ParserStatusInfo(line);
        OneItemByUnit item = OneItemByUnit.parse(status);

        assertNotNull(item);
        assertEquals("BARRA DE PAN", item.id());
        assertEquals(new BigDecimal("0.48"), item.price());
    }

    @Test
    @DisplayName("Debería parsear correctamente una línea con caracteres especiales en el ID")
    void testParseValidItemWithSpecialChars() throws ParseException {
        String line = "1 CHORIZO 4PACK/EXTRA 1,97";
        ParserStatusInfo status = new ParserStatusInfo(line);
        OneItemByUnit item = OneItemByUnit.parse(status);

        assertNotNull(item);
        assertEquals("CHORIZO 4PACK/EXTRA", item.id());
        assertEquals(new BigDecimal("1.97"), item.price());

        line = "1 QUESO 50% DTO. 2,00";
        status = new ParserStatusInfo(line);
        item = OneItemByUnit.parse(status);
        assertNotNull(item);
        assertEquals("QUESO 50% DTO.", item.id());
    }

    @Test
    @DisplayName("Debería conservar el nombre completo con &, ª, º, Ü, Ç y paréntesis")
    void testParseKeepsFullIdWithExtendedChars() throws ParseException {
        String[][] cases = {
                {"1 SALSA C&B 1,00", "SALSA C&B"},
                {"1 PIÑA 2ªCAT 1,00", "PIÑA 2ªCAT"},
                {"1 VINO Nº5 3,20", "VINO Nº5"},
                {"1 PATÉ MÜNSTER 2,10", "PATÉ MÜNSTER"},
                {"1 COCA DE LLANDÇA 1,80", "COCA DE LLANDÇA"},
                {"1 HUEVOS (12 UDS) 2,40", "HUEVOS (12 UDS)"},
        };
        for (String[] c : cases) {
            OneItemByUnit item = OneItemByUnit.parse(new ParserStatusInfo(c[0]));
            assertNotNull(item, c[0]);
            assertEquals(c[1], item.id(), c[0]);
        }
    }

    @Test
    @DisplayName("Un carácter no previsto en el nombre hace que la línea no coincida, en vez de truncar el nombre")
    void testParseRejectsInsteadOfTruncating() throws ParseException {
        for (String line : new String[]{"1 SALSA C#B 1,00", "1 YOGUR Natural 1,00", "1 CAFÉ @HOME 3,00"}) {
            ParserStatusInfo status = new ParserStatusInfo(line);
            assertNull(OneItemByUnit.parse(status), line);
            assertEquals(0, status.nextIndex(), "Debe hacer rollback: " + line);
        }
    }

    @Test
    @DisplayName("Una línea sin nombre (solo espacios entre cantidad y precio) no coincide en vez de lanzar excepción")
    void testParseBlankIdReturnsNull() throws ParseException {
        assertNull(OneItemByUnit.parse(new ParserStatusInfo("1      1,50")));
    }

    @Test
    @DisplayName("Debería parsear correctamente una línea con espacios al principio y al final")
    void testParseValidItemWithLeadingTrailingSpaces() throws ParseException {
        String line = "  1 PAN BLANCO 0,50  ";
        ParserStatusInfo status = new ParserStatusInfo(line);
        OneItemByUnit item = OneItemByUnit.parse(status);

        assertNotNull(item);
        assertEquals("PAN BLANCO", item.id());
        assertEquals(new BigDecimal("0.50"), item.price());
    }

    @Test
    @DisplayName("Debería devolver null para líneas que no coinciden con el patrón")
    void testParseReturnsNullForInvalidPatterns() throws ParseException {
        String[] invalidLines = {
                "2 PRODUCTO 1,00 2,00", // Empieza por 2
                "PRODUCTO 1,50",        // No empieza por 1
                "1 PRODUCTO",           // Falta el precio
                "1 PRODUCTO 1.50",      // Precio con punto en vez de coma
                "1 PRODUCTO 1,5",       // Precio con un solo decimal
                "1 PRODUCTO 1,500",     // Precio con tres decimales (REGEX_PRICE solo permite 2)
                "1 producto 1,50",      // ID en minúsculas (REGEX_ID solo permite A-Z mayúsculas y otros)
                "",                     // Línea vacía
                "1  1,50"               // Falta la descripción
        };

        for (String line : invalidLines) {
            ParserStatusInfo status = new ParserStatusInfo(line + "\n");
            OneItemByUnit item = OneItemByUnit.parse(status);
            assertNull(item, "Debería devolver null para la línea: [" + line + "]");
            // Verificar que el iterador volvió atrás
            assertTrue(status.hasNext());
            assertEquals(0, status.nextIndex());
            assertEquals(line, status.next());
        }
    }

    @Test
    @DisplayName("Debería lanzar IllegalArgumentException si el ID es nulo o vacío en el constructor")
    void testConstructorConstraints() {
        assertThrows(NullPointerException.class, () -> new OneItemByUnit(null, 1, null, new BigDecimal("1.00")));
        assertThrows(IllegalArgumentException.class, () -> new OneItemByUnit("", 1, null, new BigDecimal("1.00")));
        assertThrows(IllegalArgumentException.class, () -> new OneItemByUnit("  ", 1, null, new BigDecimal("1.00")));
        assertThrows(IllegalArgumentException.class, () -> new OneItemByUnit("PROD", 0, null, new BigDecimal("1.00")));
    }
}