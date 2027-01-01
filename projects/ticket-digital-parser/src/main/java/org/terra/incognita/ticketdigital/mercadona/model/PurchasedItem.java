package org.terra.incognita.ticketdigital.mercadona.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Interfaz para los objetos que representan productos comprados en una tienda
 */
public sealed interface PurchasedItem permits OneItemByUnit, ItemByWeight, NItemsByUnit, FreshItemByWeight{

    public static String REGEX_QUANTITY = "\\s*(?<quantity>\\d+)";
    /**
     * Caracteres admitidos en el nombre de un producto (además del espacio entre palabras).
     */
    public static String ID_CHARS = "0-9A-ZÑÁÉÍÓÚÀÈÒÜÏÇ`´'’,%&ªº()*\\+\\/\\.\\-";
    /**
     * Nombre del producto: empieza por un carácter que no es espacio y ocupa todo el hueco entre
     * la cantidad y el precio. No hay ningún prefijo comodín antes del grupo {@code id}: con uno
     * (antes había un {@code (.*?)}), un nombre con un carácter no previsto se truncaba en
     * silencio (p.ej. "SALSA C&B" se quedaba en "B"). Ahora la línea simplemente no coincide y
     * el ticket falla de forma visible, para que se añada el carácter a {@link #ID_CHARS}.
     */
    public static String REGEX_ID = "(?<id>[" + ID_CHARS + "][" + ID_CHARS + "\\s]*)";
    public static String REGEX_UNIT_PRICE = "(?<unitPrice>\\d*,\\d{2})";
    public static String REGEX_PRICE = "(?<price>\\d*,\\d{2})";
    public static String REGEX_WEIGHT = "(?<weight>[0-9]+(?:[\\.,][0-9]{1,3})?)\\s+kg";
    public static String REGEX_PRICE_PER_KG = "(?<pricePerKg>[0-9]+(?:[\\.,][0-9]{1,2})?)\\s*€\\/kg";


    /**
     * Nombre o identificador del producto comparado
     *
     * Debe existir en todos las clases (records) que lo implementen un dato id que corresponda con este
     */
    String id();

    /**
     * El precio total del producto comprado. Este campo es extraido del ticket
     *
     * Debe existir en todos las clases (records) que lo implementen un dato price que corresponda con este
     */
    BigDecimal price();

    /**
     * Precio total del producto comparado, en euros y con precisión de centimos.
     * Se cálcula a partir del precio unitario o por kg y la cantidad de producto comprado.
     * Debe ser igual al precio que aparece en el ticket (campo price)
     */
    BigDecimal calculatedPrice();

    static BigDecimal parseUnitPrice(String price) {
        return new BigDecimal(price.replace(',', '.')).setScale(2, RoundingMode.UNNECESSARY);
    }

    static BigDecimal parseWeight(String weight) {
        return new BigDecimal(weight.replace(',', '.')).setScale(3, RoundingMode.UNNECESSARY);
    }

}
