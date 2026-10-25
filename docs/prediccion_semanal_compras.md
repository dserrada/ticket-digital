# Funcionalidad: Predicción Semanal de Compras

> **Estado**: implementado como subcomando `weekly-shopping-list` de `ticket-digital-data`
> (paquete `data.weekly`). La **fase 3 no usa la fórmula propuesta originalmente**: se
> sustituyó tras validarla contra el histórico real; ver
> [Decisiones de implementación](#decisiones-de-implementación) y
> [Validación](#validación-backtest) al final del documento.

## Contexto y objetivo

El sistema gestiona la lista de la compra semanal a partir de un histórico de compras registrado en CSV. El objetivo de esta funcionalidad es calcular, para cada producto normalizado, la probabilidad de que deba comprarse en la semana actual, usando exclusivamente el historial de fechas y cantidades de compra pasadas.

No existe registro de consumo ni de stock. La única señal disponible es cuándo y cuánto se compró en el pasado. Las compras se realizan semanalmente, por lo que el sistema debe responder cada vez que se genera la lista a la pregunta: **¿qué probabilidad hay de que el producto X deba comprarse esta semana?**

---

## Descripción del problema

El patrón de compra de cada producto combina dos efectos:

- **Periodicidad de consumo**: cada producto tiene un ritmo propio (diario, semanal, quincenal…).
- **Estacionalidad anual**: algunos productos solo se compran en determinadas épocas del año (gazpacho en verano, turrón en Navidad).

El sistema debe detectar automáticamente que un producto fuera de temporada tiene probabilidad nula de compra aunque lleve semanas sin reponerse. No es viable clasificar los productos manualmente en categorías; el patrón de cada uno debe inferirse de forma automática a partir del historial.

---

## Datos de entrada

El sistema parte del CSV de compras ya existente, con la tabla de normalización de nombres aplicada previamente.

### Formato del CSV

```
id;fecha;unidades;precioPorUnidad;pesoKg;precioKg;precio
LECHE ENTERA P6;25/08/2026;1;1,20;;;1,20
```

| Campo | Tipo | Descripción |
|---|---|---|
| `id` | String | Nombre del producto normalizado |
| `fecha` | `dd/MM/yyyy` | Fecha de compra |
| `unidades` | Integer | Número de unidades compradas |
| `precioPorUnidad` | Decimal | Precio unitario en euros |
| `pesoKg` | Decimal (nullable) | Peso en kg (solo productos a granel) |
| `precioKg` | Decimal (nullable) | Precio por kg (solo productos a granel) |
| `precio` | Decimal | Importe total de la línea |

### Volumen actual

- ~6.000 registros totales
- ~500 tickets de compra
- Histórico desde septiembre de 2023 (~3 años)
- ~200-300 productos distintos tras normalización

### Tabla de normalización

Fichero CSV separado (`normalizacion.csv`) con formato:

```
nombre_original;nombre_normalizado
FRANKFURT VIEA QUES;FRANKFURT VIENA QUES
MEDALLON MER A;MEDALLONES MER
...
```

La normalización se aplica como paso previo a cualquier análisis. Nombres no presentes en la tabla se mantienen tal cual.

---

## Arquitectura del algoritmo

El algoritmo se divide en fases **offline** (se ejecutan al cargar o actualizar el CSV) y una fase **online** (se ejecuta al generar la lista semanal).

### Fase 1 — Construcción de la señal temporal por producto (offline)

Para cada producto distinto se construye una serie temporal: por cada semana del año (1-52) y para cada año del histórico, se registra si hubo al menos una compra esa semana (valor 1) o no (valor 0).

Con 3 años de histórico, cada producto tiene una serie de ~156 puntos semanales.

### Fase 2 — Análisis espectral (offline)

Se aplica el **periodograma de Lomb-Scargle** a la serie de eventos de compra de cada producto. Este método está diseñado para series de eventos no uniformes en el tiempo y detecta las frecuencias dominantes sin clasificación previa.

A partir de las frecuencias detectadas se reconstruye una **curva de probabilidad de compra anual**: una función continua sobre las 52 semanas del año que refleja tanto la periodicidad de consumo como la estacionalidad.

- Un producto de consumo regular mostrará una curva casi plana.
- Un producto estacional mostrará energía concentrada en las semanas de su temporada y prácticamente cero fuera de ella.

**Umbral de aplicación**: Lomb-Scargle se aplica solo a productos con **15 o más compras** en el histórico. Para el resto se usa la media simple del intervalo entre compras, sin componente espectral.

### Fase 3 — Cálculo de probabilidad semanal (online)

> ⚠️ **Propuesta original, descartada.** Se conserva para entender el porqué del cambio;
> lo implementado es el [riesgo empírico por intervalo](#fase-3-implementada-riesgo-empírico-por-intervalo).

Cada vez que se genera la lista, para cada producto se calcula la probabilidad de compra para la semana en curso combinando dos factores:

1. **Tasa esperada** `λ(w)`: valor de la curva anual para la semana actual `w` (1-52).
2. **Tiempo transcurrido** `Δt`: semanas desde la última compra registrada del producto.

La probabilidad sigue un modelo de proceso de renovación ponderado por la tasa estacional:

```
P = 1 - exp(-λ(w) · Δt)
```

**Caso especial**: si `λ(w) ≈ 0` (producto fuera de temporada), `P ≈ 0` independientemente de `Δt`. Esto evita falsos positivos para productos estacionales que llevan meses sin comprarse.

---

## Output esperado

El sistema produce una lista ordenada por probabilidad descendente de los productos que superan el umbral configurado.

### Formato de salida sugerido

```
Semana del 27/10/2026 al 02/11/2026

Producto                    Prob.   Última compra   Días sin comprar
--------------------------  ------  --------------  ----------------
LECHE ENTERA P6             98%     18/10/2026      9
TORTILLA PAT C/CEB          91%     13/10/2026      14
PAN BLANCO FAMILIAR         87%     20/10/2026      7
YOGUR NATURAL X6            75%     06/10/2026      21
FRANKFURT VIENA QUES        63%     29/09/2026      28
...
```

### Campos del output

| Campo | Descripción |
|---|---|
| Producto | Nombre normalizado |
| Probabilidad | P calculada en la Fase 3, expresada en % |
| Última compra | Fecha del último registro en el CSV |
| Días sin comprar | Días transcurridos desde la última compra |

---

## Parámetros configurables

Todos se pasan como opciones de línea de comandos, sin recompilar:

| Parámetro | Opción CLI | Descripción | Valor por defecto |
|---|---|---|---|
| `umbralAlerta` | `--threshold` | Probabilidad mínima para incluir un producto en la lista | `0.6` |
| `minComprasEspectral` | `--min-spectral-purchases` | Mínimo de semanas con compra para aplicar Lomb-Scargle | `15` |
| `diaGeneracion` | `--generation-day` | Día de la semana en que empieza la semana de la lista | `MONDAY` |
| `horasUmbralFueraTemoporada` | `--out-of-season-rate` | Tasa mínima de λ(w) para considerar producto en temporada | `0.05` |

Además, `--date` fija la fecha de generación (por defecto hoy; solo se usan las compras
hasta ese día, lo que permite reproducir la lista de una semana pasada) y `--model-file`
el fichero del modelo persistido.

---

## Consideraciones de implementación

### Stack y módulo

El programa principal está en **Java**. Toda la funcionalidad — carga del CSV, análisis espectral, persistencia de curvas y generación de la lista — se implementa en el **módulo `data`** existente del proyecto.

Lomb-Scargle se implementa **directamente en Java**, sin dependencias externas ni scripts Python. La referencia de implementación es Press et al., *Numerical Recipes* (capítulo de análisis espectral).

### Persistencia de las curvas

Las curvas anuales calculadas en la Fase 2 (offline) deben persistirse para no recalcularse en cada generación de lista. Formato sugerido: un fichero JSON por producto, o una tabla en la base de datos existente, con los coeficientes de la curva y la fecha de último cálculo.

Las curvas deben recalcularse cuando se añadan nuevos registros al CSV (nuevo ticket importado).

### Gestión de productos nuevos

Un producto que aparece por primera vez en el CSV no tiene curva calculada. En ese caso se usa directamente el intervalo entre sus primeras compras sin análisis espectral, hasta que alcance el umbral de `minComprasEspectral`.

### Productos con una sola compra histórica

Si un producto tiene una única compra registrada, no es posible estimar ningún intervalo. El sistema debe marcarlo como `SIN_DATOS_SUFICIENTES` y excluirlo de la lista generada hasta que tenga al menos 2 compras.

### Semana del año

Usar **ISO 8601** para el cálculo de semanas (`IsoFields.WEEK_OF_WEEK_BASED_YEAR` en Java). Esto evita ambigüedades en los cambios de año (semana 52/53 → semana 1).

---

## Criterios de aceptación

- [x] Para cada producto con ≥ 15 compras, el sistema calcula y persiste una curva anual usando Lomb-Scargle.
- [x] Para productos con < 15 compras, el sistema usa ~~la media de~~ los intervalos entre compras como aproximación (ver fase 3 implementada).
- [x] La lista generada incluye solo productos con probabilidad ≥ `umbralAlerta`.
- [x] Productos fuera de temporada (λ(w) < `horasUmbralFueraTemoporada`) no aparecen en la lista aunque lleven semanas sin comprarse.
- [x] La lista se ordena por probabilidad descendente.
- [x] Las curvas se recalculan automáticamente cuando se importan nuevos registros ~~CSV~~ (tickets).
- [x] Productos con una única compra histórica quedan marcados como `SIN_DATOS_SUFICIENTES` y se excluyen.
- [x] El parámetro `umbralAlerta` es configurable sin recompilar.

---

## Limitaciones conocidas

- Con ~3 años de histórico, la estimación espectral es justa para detectar patrones anuales. La precisión mejora significativamente a partir de 5-6 años de datos.
- Cambios de hábito bruscos (ej. dejar de consumir un producto que se compraba regularmente) tardarán en reflejarse en la curva hasta el próximo recálculo con datos suficientes.
- El modelo no distingue entre "no se compró porque no hacía falta" y "no se compró porque se olvidó". Ambos casos se tratan igual.

---

## Decisiones de implementación

### Datos de entrada

No se lee el CSV generado, sino directamente los tickets con `TicketRecordsReader`, igual
que `inflation-index`: son exactamente los mismos registros que acaban en el CSV, con la
normalización de nombres (`nombres-normalizacion.csv`) ya aplicada, y así no hace falta
generar el CSV antes. Un producto se identifica solo por su nombre normalizado: para
saber si toca comprarlo da igual que unas veces se compre por unidades y otras por peso.

Una "compra" es una **semana ISO con al menos una compra** del producto (dos compras en
la misma semana cuentan como una), coherente con la serie semanal binaria de la fase 1.
Por eso `SIN_DATOS_SUFICIENTES` es "una única semana con compra".

### Fases 1 y 2 (offline)

- La serie de cada producto va desde **su** primera compra (no desde el inicio del
  histórico, para no diluir un producto que se empezó a comprar más tarde) hasta la última
  compra registrada de cualquier producto.
- Lomb-Scargle (Press et al., §13.8, sin dependencias) se evalúa en los **armónicos
  anuales 1-4** (periodos de 12, 6, 4 y 3 meses), con el tiempo medido en años ISO. Un
  armónico entra en la curva si su probabilidad de falsa alarma es < 1%. Las
  periodicidades de consumo que no encajan en el año (cada 2 semanas...) no tienen sentido
  en una curva anual de 52 semanas; las recogen los intervalos de la fase 3.
- Con los armónicos significativos se ajusta la curva por mínimos cuadrados
  (`media + Σ aₖ·cos + bₖ·sin`), acotada a [0, 1]. Sin ninguno, o con menos de un año de
  serie, la curva es plana.
- Con los datos reales (octubre 2026), 124 productos tienen curva y 18 de ellos con
  estacionalidad; p. ej. `MANDARINA 2 KG` baja a 0 entre julio y septiembre, y la mayoría
  de productos habituales tienen un valle en las semanas de vacaciones de verano.

### Persistencia

El modelo se guarda en un fichero de texto (`~/.ticket-digital/state/weekly-purchase-model.txt`,
opción `--model-file`) en lugar de JSON, para no añadir una dependencia: cabecera con la
versión del modelo, la **huella** SHA-256 de todos los pares (producto, fecha) y del
umbral espectral, la fecha de cálculo y la de la última compra; y una línea por producto.
En cada ejecución se recalcula la huella: si coincide se reutiliza el modelo y si no (hay
un ticket nuevo, ha cambiado `--min-spectral-purchases` o el fichero no se puede leer) se
recalcula y se sobrescribe. Es una caché: borrarlo no pierde nada.

### Fase 3 implementada: riesgo empírico por intervalo

La fórmula propuesta, `P = 1 - exp(-λ(w)·Δt)`, crece sin límite con Δt. El resultado
es que la lista queda encabezada, con un 100%, por productos que se dejaron de comprar
hace meses o años (comprados 2-3 veces en 2023 y nunca más): cuanto más tiempo lleva un
producto sin comprarse, más alta su probabilidad, cuando en la práctica es al revés. Ni
siquiera un filtro de "abandono" (descartar productos con muchas compras esperadas desde
la última sin que haya habido ninguna) lo arregla: ver la validación.

Se sustituye por el **riesgo empírico** (*hazard*) de los intervalos del propio producto.
Siendo `g` las semanas transcurridas desde la semana de la última compra hasta la de la
lista, e `I` los intervalos observados entre semanas consecutivas con compra:

```
P(g) = ( #{I = g} + r ) / ( #{I ≥ g} + 1 )
```

Es decir, de las veces que pasaron al menos `g` semanas entre dos compras, en qué
proporción fueron exactamente `g`: la probabilidad de comprarlo esta semana sabiendo que
no se ha comprado en las anteriores. `r` (fracción de semanas con compra desde la primera
compra) actúa como una observación ficticia que suaviza los intervalos poco vistos; más
allá del intervalo más largo observado, P tiende a `r`, así que un producto abandonado
cae solo de la lista sin necesidad de ningún parámetro extra.

La curva de Lomb-Scargle se usa para el criterio de temporada: un producto con curva y
`λ(w) < --out-of-season-rate` queda `FUERA_DE_TEMPORADA` con probabilidad 0. Probado
también multiplicar P por el factor estacional `λ(w)/media` y empeoraba ligeramente el
acierto (el propio riesgo empírico ya recoge buena parte de la estacionalidad, porque
los intervalos largos de fuera de temporada están entre los observados), así que no se
aplica.

"Días sin comprar" del listado se cuenta hasta el primer día de la semana de la lista.

---

## Validación (backtest)

Para cada lunes de las 52 semanas anteriores al 19/10/2026 se generó la lista usando
solo las compras anteriores a ese lunes y se comparó con los productos realmente
comprados esa semana (unos 39 productos distintos por semana de media). 545 tickets,
desde septiembre de 2023.

| Método | Acierto del top-15 |
|---|---|
| Fórmula original `1 - exp(-λ·Δt)` | 0,4% |
| Fórmula original + filtro de abandono (α = 0,001) | 1,7% |
| Fórmula original + filtro de abandono (α = 0,05) | 7,4% |
| Referencia: productos más frecuentes en las últimas 13 semanas | 58,8% |
| **Riesgo empírico + fuera de temporada (implementado)** | **59,2%** |
| Riesgo empírico × factor estacional + fuera de temporada | 56,8% |

Con la fórmula original, además, subir el umbral **empeoraba** el acierto (60% → 8,7%;
80% → 4,9%), señal de que la probabilidad estaba invertida respecto a la realidad.

Con el método implementado, según el umbral:

| Umbral | Productos en la lista (media) | Acierto | Cobertura de lo comprado |
|---|---|---|---|
| 0,3 | 42,1 | 39,7% | 42,3% |
| 0,4 | 27,5 | 48,5% | 33,8% |
| 0,5 | 18,8 | 54,4% | 25,9% |
| **0,6** (por defecto) | **11,9** | **63,5%** | **19,2%** |

La hoja "QuéComprar" del XLSX (`write-items-xlsx`) usa el umbral 0,4, para tener allí
una lista más completa. El umbral por defecto (0,6) da una lista corta y fiable: unos 12 productos, de los que se
acaban comprando casi dos de cada tres. Bajarlo (p. ej. `--threshold 0.4`) da una lista
más completa a costa de más falsos positivos.
