# Changelog

Registro de cambios del proyecto. Formato basado en
[Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/); versionado según
[SemVer](https://semver.org/lang/es/).

De momento solo se registran aquí los cambios que llevan asociado un cambio de versión
(es decir, cada release), no cada commit individual.

## [0.0.6] - 2027-01-01

Lee los tickets nuevos sin teléfono y corrige nombres recortados y tickets sin descargar.

### Corregido

- Se vuelven a leer los tickets más recientes: Mercadona ha dejado de imprimir el teléfono de la
  tienda (visto desde el 23/12/2026) y, al no encontrarlo, el ticket entero se omitía.
- Los nombres de producto con caracteres como `&`, `ª`, `º` o paréntesis ya no se recortan
  (`SALSA C&B` se quedaba en `B`); si aparece un carácter no previsto, el ticket falla de
  forma visible en lugar de guardar un nombre incompleto.
- `download-tickets` ya no se salta tickets antiguos si una descarga de varias páginas falla a
  medias: la fecha del último mensaje se guarda solo al terminar todas las páginas.

### Seguridad

- Actualiza Guava a 33.7.2 (la usa la descarga desde Gmail), que corrige una vulnerabilidad
  alta. El build fuerza además versiones corregidas de HttpClient 5, jsoup y org.json, que solo
  se usan al compilar (no en lo que se distribuye).

## [0.0.5] - 2026-10-25

La descarga de tickets ya no necesita una etiqueta en Gmail.

### Cambiado

- `download-tickets` busca por defecto los correos solo por remitente
  (`from:ticket_digital@mail.mercadona.com`), sin `label:mercadona`: comprobado que da
  exactamente los mismos tickets, así que ya no hace falta crear ni mantener la etiqueta.

## [0.0.4] - 2026-10-03

Cierra las alertas de Dependabot sobre Jackson.

### Seguridad

- El build fuerza Jackson 2.22.3, que corrige 7 vulnerabilidades de la versión 2.22.1 que
  traía el plugin OWASP Dependency-Check (solo en el build, no en lo que se distribuye).

## [0.0.3] - 2026-10-03

Corrige tickets duplicados en los informes.

### Corregido

- El downloader de Gmail ya no guarda una segunda copia de un ticket ya descargado
  (`...-<idMensaje>.pdf`) al volver a pasar por él en el solape de la descarga incremental.
- La lectura de tickets descarta los que tienen el mismo nº de factura y fecha, para que
  sus compras no salgan duplicadas en el CSV, el XLSX ni los índices de inflación.

## [0.0.2] - 2026-10-02

Nuevas vistas de análisis en la plantilla XLSX que genera `write-items-xlsx`.

### Añadido

- Hoja `Pareto`: análisis ABC de qué productos concentran el gasto.
- Hoja `Interanual`: gasto de cada mes comparado con el mismo mes de otros años.
- Hoja `MapaCalor`: gasto mensual de los 50 productos principales, con escala de color.
- Hoja `Facturas`, con una fila por ticket, y hoja `FacturasUnid`, que reparte los tickets
  por número de unidades compradas.
- Columna `factura` en el CSV y en la hoja `Datos`, para distinguir compras del mismo día.

### Cambiado

- La columna `fecha` del CSV y de la hoja `Datos` incluye la hora de la compra.

### Seguridad

- Los PDF de test están anonimizados (tarjeta, tienda, fecha, factura y código de barras).

## [0.0.1] - 2026-09-12

Primera release del proyecto. Estado inicial pero funcional: el parser ha procesado
correctamente más de 500 tickets reales.

### Añadido

- Descarga de los PDF de tickets digitales de Mercadona desde Gmail
  (`ticket-digital-tickets-downloader`).
- Parseo de esos PDF a un objeto Java estructurado: productos (incluidos frescos),
  total, desglose de IVA y datos de pago con tarjeta (`ticket-digital-parser`).
- Generación de CSV y XLSX con el detalle de todas las líneas de producto compradas,
  y cálculo de índice de inflación de la cesta habitual (Laspeyres y Paasche) y de su
  composición (`ticket-digital-data`).
- CLI unificada (`ticket-digital-launcher`) con los subcomandos `download-tickets`,
  `write-items-csv`, `write-items-xlsx`, `inflation-index` y `basket-composition`.
- Análisis de calidad y seguridad en el build: OWASP Dependency-Check, PMD y SpotBugs.

[0.0.6]: https://github.com/dserrada/ticket-digital/releases/tag/v0.0.6
[0.0.5]: https://github.com/dserrada/ticket-digital/releases/tag/v0.0.5
[0.0.4]: https://github.com/dserrada/ticket-digital/releases/tag/v0.0.4
[0.0.3]: https://github.com/dserrada/ticket-digital/releases/tag/v0.0.3
[0.0.2]: https://github.com/dserrada/ticket-digital/releases/tag/v0.0.2
[0.0.1]: https://github.com/dserrada/ticket-digital/releases/tag/v0.0.1
