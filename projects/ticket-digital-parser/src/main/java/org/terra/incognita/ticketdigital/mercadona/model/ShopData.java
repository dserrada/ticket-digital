package org.terra.incognita.ticketdigital.mercadona.model;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.text.ParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Información de la tienda donde se ha generado el ticket digital.
 *
 * @param shopName   Nombre de la tienda, de momento "MERCADONA"
 * @param cif        CIF de la tienda (o de Mercadona?),
 * @param address    Nombre de la calle donde se encuentra la tienda
 * @param postalCode Código postal como cadena
 * @param state    Nombre de la provincia donde se encuentra la tienda
 * @param phoneNumber     Número de teléfono asociado a la tienda (como cadena), o {@code null} si el
 *                        ticket no lo trae: Mercadona dejó de imprimirlo a finales de diciembre de 2026
 */
public record ShopData(String shopName, String cif, String address, String postalCode, String state, String phoneNumber) {

    public static final int EXPECTED_LINES = 3;

    private static final Pattern PHONE_LINE_PATTERN = Pattern.compile("^\\s*TEL[ÉE]FONO\\b.*", Pattern.UNICODE_CHARACTER_CLASS);

    private static final Logger logger = LoggerFactory.getLogger(ShopData.class);

    /**
     * Parsea el trozo de información del ticket
     *
     * @param status    Estado del parseador con el iterador de líneas
     * @return          Un objeto que representa la información contenida en el chunk
     * @throws ParseException Si ocurre un error durante el análisis del chunk
     */
    public static ShopData parse(ParserStatusInfo status) throws ParseException, UnsupportedOperationException  {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < EXPECTED_LINES; i++) {
            if (status.hasNext()) {
                lines.add(status.next());
            } else {
                status.rollback(lines.size());
                throw new ParseException("Expected " + EXPECTED_LINES + " lines, got " + lines.size(), -1);
            }
        }

        logger.debug("Parsing lines {}", lines);

        // TODO: Mejor validarlas una a una para poder dar información de que linea falla
        boolean missingLine = lines.stream().anyMatch(line -> line == null || line.isBlank());
        if ( missingLine ) {
            throw new ParseException("Missing or blank lines in input", -1);
        }

        // Empieza el parseado real

        // Parse Empresa
        String line = lines.get(0);
        int indexCIF = line.indexOf("S.A.");
        if (indexCIF < 0) {
            throw new IllegalArgumentException("Expected 'S.A.' in empresa line: '" + line + "'");
        }
        String nombreEmpresa = line.substring(0, indexCIF + "S.A.".length()).trim();
        String cifEmpresa = line.substring(indexCIF + "S.A.".length()).trim();

        // Parse Direccion
        line = lines.get(1);
        String calleLinea = line.trim();

        line = lines.get(2);
        String codigoLocalidadLinea = line.trim();
        String[] parts = codigoLocalidadLinea.split("\\s+");
        if (parts.length < 2) {
            throw new ParseException("Expected at least postalCode and localidad in line: '" + codigoLocalidadLinea + "'",-1);
        }
        String codigoPostal = parts[0];
        // La localidad puede tener varias palabras (p.ej. "POZUELO DE ALARCON", "SANT BOI DE
        // LLOBREGAT"): nos quedamos con todo lo que sigue al código postal, no solo la primera palabra.
        String localidad = String.join(" ", java.util.Arrays.asList(parts).subList(1, parts.length));

        String telefono = parsePhoneNumber(status);
        return new ShopData(nombreEmpresa, cifEmpresa,  calleLinea, codigoPostal, localidad, telefono);
    }

    // La línea del teléfono es opcional: si la siguiente no lo es, se deja sin consumir para
    // que la lea TicketHeader (es la de la fecha de compra).
    private static String parsePhoneNumber(ParserStatusInfo status) throws ParseException {
        if (!status.hasNext()) {
            return null;
        }
        String line = status.next();
        if (!PHONE_LINE_PATTERN.matcher(line).matches()) {
            status.rollback(1);
            return null;
        }
        String[] telefonoParts = line.trim().split(":");
        if (telefonoParts.length < 2) {
            throw new ParseException("Expected ':' in phoneNumber line: '" + line + "'",-1);
        }
        return telefonoParts[1].trim();
    }
}
