package org.terra.incognita.ticketdigital.mercadona;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.terra.incognita.ticketdigital.mercadona.data.items.PurchasedItemRecord;
import org.terra.incognita.ticketdigital.mercadona.data.items.TicketRecordsReader;
import org.terra.incognita.ticketdigital.mercadona.data.weekly.PredictionParameters;
import org.terra.incognita.ticketdigital.mercadona.data.weekly.WeeklyShoppingList;
import org.terra.incognita.ticketdigital.mercadona.data.weekly.WeeklyShoppingListFormatter;
import org.terra.incognita.ticketdigital.mercadona.data.weekly.WeeklyShoppingListService;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

import java.io.IOException;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.Callable;

/**
 * Comando de clase (no de método): igual que {@link WriteItemsCsvCommand}, para poder
 * reutilizarse tal cual como subcomando de {@code ticket-digital-data} y de
 * {@code ticket-digital-launcher} sin duplicar lógica.
 */
@Command(name = "weekly-shopping-list",
         mixinStandardHelpOptions = true,
         description = "Muestra por pantalla los productos que probablemente haya que comprar esta semana, "
                 + "según la periodicidad y la estacionalidad de las compras pasadas.")
public class WeeklyShoppingListCommand implements Callable<Integer> {

    private static final Logger logger = LoggerFactory.getLogger(WeeklyShoppingListCommand.class);

    @Option(names = {"--data-dir"},
            description = "Directorio donde están los ficheros pdf con los tickets a analizar "
                    + "(por defecto: ~/.ticket-digital/data).",
            paramLabel = "<directorio-datos>")
    private String dataDir;

    @Option(names = {"--model-file"},
            description = "Fichero donde se guarda el modelo calculado, para no recalcularlo mientras no haya "
                    + "compras nuevas (por defecto: ~/.ticket-digital/state/weekly-purchase-model.txt).",
            paramLabel = "<fichero-modelo>")
    private String modelFile;

    @Option(names = {"--threshold"},
            description = "Probabilidad mínima (entre 0 y 1) para incluir un producto en la lista "
                    + "(por defecto: ${DEFAULT-VALUE}).",
            defaultValue = "" + PredictionParameters.DEFAULT_ALERT_THRESHOLD)
    private double threshold;

    @Option(names = {"--min-spectral-purchases"},
            description = "Semanas con compra mínimas para estimar la estacionalidad del producto con "
                    + "Lomb-Scargle; con menos solo se usan los intervalos entre compras (por defecto: ${DEFAULT-VALUE}).",
            defaultValue = "" + PredictionParameters.DEFAULT_MIN_SPECTRAL_PURCHASES)
    private int minSpectralPurchases;

    @Option(names = {"--generation-day"},
            description = "Día de la semana en que empieza la semana de la lista: ${COMPLETION-CANDIDATES} "
                    + "(por defecto: ${DEFAULT-VALUE}).",
            defaultValue = "MONDAY")
    private DayOfWeek generationDay;

    @Option(names = {"--out-of-season-rate"},
            description = "Tasa de compra semanal (entre 0 y 1) por debajo de la cual un producto estacional se "
                    + "considera fuera de temporada y no se incluye (por defecto: ${DEFAULT-VALUE}).",
            defaultValue = "" + PredictionParameters.DEFAULT_OUT_OF_SEASON_RATE)
    private double outOfSeasonRate;

    @Option(names = {"--date"},
            description = "Fecha (aaaa-mm-dd) en que se genera la lista (por defecto: hoy). Solo se tienen en "
                    + "cuenta las compras hasta ese día, lo que permite comprobar la predicción sobre semanas pasadas.",
            paramLabel = "<fecha>")
    private LocalDate date;

    @Option(names = {"-v", "--verbose"},
            description = "Activa logs de nivel DEBUG y muestra el modelo y la tasa de compra de cada producto.")
    private boolean verbose;

    @Override
    public Integer call() throws IOException {
        Verbosity.apply(verbose);
        logger.debug("Ejecutando operación weekly-shopping-list...");
        PredictionParameters parameters;
        try {
            parameters = new PredictionParameters(threshold, minSpectralPurchases, generationDay, outOfSeasonRate);
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            return 2;
        }
        Path resolvedDataDir = dataDir != null ? UserPaths.resolve(dataDir) : TicketDataDefaults.dataDir();
        Path resolvedModelFile = modelFile != null ? UserPaths.resolve(modelFile) : TicketDataDefaults.weeklyModelFile();
        List<PurchasedItemRecord> records = TicketRecordsReader.readAll(resolvedDataDir);
        if (records == null) return 1;

        try {
            LocalDate referenceDate = date != null ? date : LocalDate.now();
            WeeklyShoppingList list = WeeklyShoppingListService.generate(records, referenceDate, parameters, resolvedModelFile);
            System.out.print(WeeklyShoppingListFormatter.format(list, verbose));
            return 0;
        } catch (IllegalStateException e) {
            logger.error(e.getMessage());
            System.err.println(e.getMessage());
            return 1;
        }
    }
}
