# ticket-digital-data

Genera un CSV o un XLSX con el detalle de todo lo comprado, a partir de los PDF de
tickets de Mercadona que ya tengas en un directorio local. Es parte del proyecto
[`ticket-digital`](../../README.md).

Este módulo **no descarga nada de Gmail**: solo lee PDF de un directorio. Ese
directorio puede haberse llenado de dos formas:

- con [`ticket-digital-tickets-downloader`](../ticket-digital-tickets-downloader/README.md)
  (o el CLI "todo en uno" [`ticket-digital-launcher`](../ticket-digital-launcher/README.md)),
  o
- copiando los PDF a mano (por ejemplo, desde la herramienta anterior
  `GmailAttachmentsExtractor.jar`, o cualquier otro origen) — a este módulo le da igual
  de dónde vengan.

Es un módulo standalone: se puede compilar y ejecutar sin depender de
`ticket-digital-tickets-downloader` (ni cargar las librerías de Google, que este módulo
no necesita para nada).

## Construcción y uso en línea de comandos

Gradle se usa aquí solo para construir el artefacto, no para ejecutarlo:

```bash
./gradlew :ticket-digital-data:installDist
```

Esto genera en `projects/ticket-digital-data/build/install/ticket-digital-data/bin/` un
script ejecutable (`ticket-digital-data` / `ticket-digital-data.bat`) con todas las
dependencias incluidas, que no necesita Gradle para funcionar. A partir de aquí, sin
Gradle:

```bash
DATA=./projects/ticket-digital-data/build/install/ticket-digital-data/bin/ticket-digital-data

# Ver los subcomandos disponibles
$DATA --help

# Generar el CSV
$DATA write-items-csv --data-dir ~/.ticket-digital/data --csv-file ~/tickets.csv

# Generar el XLSX (a partir de la plantilla Mercadona-base.xlsx)
$DATA write-items-xlsx --data-dir ~/.ticket-digital/data --output-dir ~/

# Calcular el índice de inflación de la cesta de la compra (Laspeyres y Paasche)
$DATA inflation-index --data-dir ~/.ticket-digital/data

# Ver la cesta de la compra calculada, con el peso relativo de cada producto
$DATA basket-composition --data-dir ~/.ticket-digital/data

# Productos que probablemente toque comprar esta semana
$DATA weekly-shopping-list --data-dir ~/.ticket-digital/data
```

Añadir el directorio `bin/` de la distribución al `PATH` permite invocar directamente
`ticket-digital-data` sin la ruta completa.

### Opciones de `write-items-csv`

| Opción | Descripción |
|---|---|
| `--data-dir` | Directorio donde están los PDF de tickets a analizar (por defecto: `~/.ticket-digital/data`). |
| `--csv-file` | Fichero donde se escribe el CSV generado. |
| `-v`, `--verbose` | Activa logs de nivel DEBUG. |

### Opciones de `write-items-xlsx`

| Opción | Descripción |
|---|---|
| `--data-dir` | Directorio donde están los PDF de tickets a analizar (por defecto: `~/.ticket-digital/data`). |
| `--output-dir` | Directorio donde se escribe el XLSX generado (`Mercadona-yyyyMMdd.xlsx`). |
| `-v`, `--verbose` | Activa logs de nivel DEBUG. |

Además de la hoja "Datos", si hay histórico suficiente para fijar un año base (ver
[`docs/inflation-index.md`](../../docs/inflation-index.md)) también se rellena la hoja
"MiInflación" con el mismo índice de inflación (Laspeyres/Paasche por año) que muestra por
consola `inflation-index`. Si no hay histórico suficiente, esa hoja se deja tal cual está en la
plantilla.

La hoja "QuéComprar" recoge la lista de la compra de la semana que empieza el lunes
siguiente a la generación del fichero (o ese mismo día si es lunes): lo mismo que
`weekly-shopping-list --threshold 0.4`, con un umbral más bajo que el de la consola para
una lista más completa.

### Opciones de `inflation-index`

| Opción | Descripción |
|---|---|
| `--data-dir` | Directorio donde están los PDF de tickets a analizar (por defecto: `~/.ticket-digital/data`). |
| `-v`, `--verbose` | Activa logs de nivel DEBUG y lista los productos de la cesta calculada. |

El programa calcula automáticamente el año base y la cesta de la compra a partir del
propio histórico (no se pueden indicar a mano) y muestra por pantalla una tabla con el
índice de Laspeyres y el de Paasche de cada año (como % de variación frente al año
base), marcando el año base y los años con cobertura incompleta (menos de 10 meses con
compras). De momento el resultado solo se imprime por consola, no genera ningún fichero.

Los criterios usados (qué año se elige como base, qué productos entran en la cesta,
cómo se tratan los precios que faltan un año concreto, etc.) están documentados con su
razonamiento en [`docs/inflation-index.md`](../../docs/inflation-index.md).

### Opciones de `basket-composition`

| Opción | Descripción |
|---|---|
| `--data-dir` | Directorio donde están los PDF de tickets a analizar (por defecto: `~/.ticket-digital/data`). |
| `-v`, `--verbose` | Activa logs de nivel DEBUG. |

Muestra la misma cesta que calcula `inflation-index`, con el gasto en el año base y el
peso relativo (%) de cada producto sobre el gasto total de la cesta, ordenados de mayor
a menor peso. Útil para ver qué productos "pesan" más en el índice de inflación.

### Opciones de `weekly-shopping-list`

| Opción | Descripción |
|---|---|
| `--data-dir` | Directorio donde están los PDF de tickets a analizar (por defecto: `~/.ticket-digital/data`). |
| `--model-file` | Fichero donde se guarda el modelo calculado; se recalcula solo cuando hay compras nuevas (por defecto: `~/.ticket-digital/state/weekly-purchase-model.txt`). |
| `--threshold` | Probabilidad mínima (0-1) para que un producto entre en la lista (por defecto: `0.6`). |
| `--min-spectral-purchases` | Semanas con compra mínimas para estimar la estacionalidad del producto con Lomb-Scargle (por defecto: `15`). |
| `--generation-day` | Día en que empieza la semana de la lista (por defecto: `MONDAY`). |
| `--out-of-season-rate` | Tasa de compra semanal por debajo de la cual un producto estacional se considera fuera de temporada (por defecto: `0.05`). |
| `--date` | Fecha (`aaaa-mm-dd`) en que se genera la lista (por defecto: hoy); solo se usan las compras hasta ese día, así que sirve para comprobar la predicción sobre semanas pasadas. |
| `-v`, `--verbose` | Activa logs de nivel DEBUG y añade el modelo y la tasa de compra de cada producto. |

Muestra, para la semana que empieza el próximo `--generation-day` (o hoy si ya lo es),
los productos cuya probabilidad de compra supera el umbral, de mayor a menor, con la
fecha de su última compra y los días que lleva sin comprarse. La probabilidad es, de las
veces que pasó ese mismo número de semanas sin comprar el producto, en qué proporción se
compró justo a la semana siguiente; los productos de temporada (detectada con
Lomb-Scargle) no salen fuera de ella. Diseño y validación en
[`docs/prediccion_semanal_compras.md`](../../docs/prediccion_semanal_compras.md).

`~` al principio de una ruta se expande al directorio del usuario aunque tu shell no lo
haga por ti (ver detalle en el README de `ticket-digital-tickets-downloader`).

Si quieres descargar y generar el CSV/XLSX con un único comando, usa
[`ticket-digital-launcher`](../ticket-digital-launcher/README.md).
