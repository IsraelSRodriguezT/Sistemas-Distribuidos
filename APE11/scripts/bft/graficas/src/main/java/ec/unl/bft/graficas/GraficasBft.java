package ec.unl.bft.graficas;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartUtils;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.CategoryAxis;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.labels.StandardCategoryItemLabelGenerator;
import org.jfree.chart.renderer.category.BarRenderer;
import org.jfree.chart.renderer.category.StandardBarPainter;
import org.jfree.chart.title.TextTitle;
import org.jfree.data.category.DefaultCategoryDataset;

import java.awt.Color;
import java.awt.Font;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Genera las graficas PNG del consenso BFT a partir de las metricas expuestas
 * por {@code votacion-service}.
 *
 * <p>Uso:
 * <pre>
 *   java -jar graficas-bft-1.0.0.jar \
 *     --url=http://localhost:8091/bft/metricas \
 *     --salida=graficas
 *
 *   java -jar graficas-bft-1.0.0.jar --input=metricas.json --salida=graficas
 * </pre>
 *
 * <p>Si el historial de {@code /bft/metricas} no incluye
 * {@code bizantinosDeclarados}, el programa consulta {@code /bft/rondas} como
 * respaldo y, en ultimo caso, deduce el escenario a partir de {@code f}.
 */
public final class GraficasBft {

    private static final String URL_POR_DEFECTO = "http://localhost:8091/bft/metricas";
    private static final String SALIDA_POR_DEFECTO = "graficas";
    private static final String ARCHIVO_CONSENSO = "bft_consenso_por_escenario.png";
    private static final String ARCHIVO_INCONSISTENCIAS = "bft_inconsistencias_por_escenario.png";
    private static final String ARCHIVO_RESUMEN = "bft_resumen.csv";

    private static final Color VERDE = new Color(0x2E7D32);
    private static final Color ROJO = new Color(0xC62828);
    private static final Color NARANJA = new Color(0xEF6C00);

    private GraficasBft() {
    }

    public static void main(String[] args) {
        System.setProperty("java.awt.headless", "true");
        Locale.setDefault(Locale.forLanguageTag("es-EC"));

        try {
            Map<String, String> opciones = parsearArgumentos(args);
            if (opciones.containsKey("help")) {
                imprimirAyuda();
                return;
            }

            String url = opciones.getOrDefault("url", URL_POR_DEFECTO);
            String salida = opciones.getOrDefault("salida", SALIDA_POR_DEFECTO);
            Path entrada = opciones.containsKey("input") ? Path.of(opciones.get("input")) : null;

            ObjectMapper mapper = new ObjectMapper();
            JsonNode raiz = entrada != null
                    ? mapper.readTree(Files.readString(entrada, StandardCharsets.UTF_8))
                    : consultar(url);

            List<JsonNode> rondas = extraerRondas(raiz);
            rondas = completarEscenarios(rondas, entrada, url);

            if (rondas.isEmpty()) {
                throw new IllegalStateException(
                        "No hay rondas BFT para graficar. Ejecute al menos una ronda "
                                + "o pase un --input con datos.");
            }

            TreeMap<Integer, Escenario> escenarios = agrupar(rondas);
            imprimirResumen(escenarios);

            Path directorio = Path.of(salida);
            Files.createDirectories(directorio);

            generarGraficaConsenso(escenarios, directorio.resolve(ARCHIVO_CONSENSO));
            generarGraficaInconsistencias(escenarios, directorio.resolve(ARCHIVO_INCONSISTENCIAS));
            escribirResumenCsv(escenarios, directorio.resolve(ARCHIVO_RESUMEN));

            System.out.println("\nArchivos generados en " + directorio.toAbsolutePath() + ":");
            System.out.println("  - " + ARCHIVO_CONSENSO);
            System.out.println("  - " + ARCHIVO_INCONSISTENCIAS);
            System.out.println("  - " + ARCHIVO_RESUMEN);
        } catch (Exception error) {
            System.err.println("Error: " + error.getMessage());
            System.exit(1);
        }
    }

    // ------------------------------------------------------------------
    // Entrada de datos
    // ------------------------------------------------------------------

    private static Map<String, String> parsearArgumentos(String[] args) {
        Map<String, String> opciones = new TreeMap<>();
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if (!arg.startsWith("--")) {
                continue;
            }
            String limpio = arg.substring(2);
            int igual = limpio.indexOf('=');
            if (igual >= 0) {
                opciones.put(limpio.substring(0, igual), limpio.substring(igual + 1));
            } else if (i + 1 < args.length && !args[i + 1].startsWith("--")) {
                opciones.put(limpio, args[++i]);
            } else {
                opciones.put(limpio, "true");
            }
        }
        return opciones;
    }

    private static void imprimirAyuda() {
        System.out.println("""
                Generador de graficas BFT (JFreeChart)

                Opciones:
                  --url=<url>       Endpoint de metricas. Por defecto:
                                    http://localhost:8091/bft/metricas
                  --input=<archivo> JSON local de metricas o de rondas (opcional).
                                    Si se indica, no consulta la red.
                  --salida=<dir>    Directorio de salida. Por defecto: graficas
                  --help            Muestra esta ayuda.

                Ejemplos:
                  java -jar graficas-bft-1.0.0.jar \\
                    --url=http://localhost:8091/bft/metricas --salida=graficas

                  java -jar graficas-bft-1.0.0.jar \\
                    --input=scripts/bft/graficas/ejemplo-metricas.json --salida=graficas
                """);
    }

    private static JsonNode consultar(String url) throws IOException, InterruptedException {
        HttpClient cliente = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
        HttpRequest solicitud = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .header("Accept", "application/json")
                .GET()
                .build();

        System.out.println("Consultando " + url + " ...");
        HttpResponse<String> respuesta = cliente.send(
                solicitud, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        if (respuesta.statusCode() != 200) {
            throw new IOException("HTTP " + respuesta.statusCode() + " al consultar " + url
                    + ". Verifique que las replicas BFT esten levantadas.");
        }
        ObjectMapper mapper = new ObjectMapper();
        return mapper.readTree(respuesta.body());
    }

    private static List<JsonNode> extraerRondas(JsonNode raiz) {
        if (raiz == null || raiz.isNull()) {
            return List.of();
        }
        if (raiz.isArray()) {
            return aLista(raiz);
        }
        for (String campo : List.of("historial", "rondas", "data")) {
            JsonNode nodo = raiz.get(campo);
            if (nodo != null && nodo.isArray()) {
                return aLista(nodo);
            }
        }
        throw new IllegalArgumentException(
                "El JSON no contiene un arreglo de rondas (se esperaba 'historial' o 'rondas').");
    }

    private static List<JsonNode> aLista(JsonNode arreglo) {
        List<JsonNode> lista = new ArrayList<>();
        arreglo.forEach(lista::add);
        return lista;
    }

    /**
     * Asegura que cada ronda tenga {@code bizantinosDeclarados}. Si el endpoint
     * de metricas no lo expone, intenta {@code /bft/rondas}; si tampoco esta
     * disponible, deduce el escenario desde {@code f} o desde los votos.
     */
    private static List<JsonNode> completarEscenarios(
            List<JsonNode> rondas,
            Path entrada,
            String url) {
        boolean faltan = rondas.stream().anyMatch(r -> !r.hasNonNull("bizantinosDeclarados"));
        if (!faltan) {
            return rondas;
        }

        if (entrada == null) {
            try {
                String urlRondas = url.contains("/metricas")
                        ? url.replace("/metricas", "/rondas")
                        : url;
                JsonNode respaldo = consultar(urlRondas);
                List<JsonNode> lista = extraerRondas(respaldo);
                if (!lista.isEmpty()
                        && lista.stream().allMatch(r -> r.hasNonNull("bizantinosDeclarados"))) {
                    System.out.println("Escenarios obtenidos desde " + urlRondas);
                    return lista;
                }
            } catch (Exception error) {
                System.out.println("Aviso: no se pudo consultar /bft/rondas ("
                        + error.getMessage() + "). Se deducira el escenario desde 'f'.");
            }
        }

        for (JsonNode ronda : rondas) {
            if (!ronda.hasNonNull("bizantinosDeclarados")) {
                ((com.fasterxml.jackson.databind.node.ObjectNode) ronda)
                        .put("bizantinosDeclarados", deducirBizantinos(ronda));
            }
        }
        return rondas;
    }

    private static int deducirBizantinos(JsonNode ronda) {
        Set<Integer> bizantinos = new LinkedHashSet<>();
        JsonNode votos = ronda.get("votos");
        if (votos != null && votos.isArray()) {
            for (JsonNode voto : votos) {
                if (voto.path("bizantino").asBoolean(false)) {
                    bizantinos.add(voto.path("origen").asInt(-1));
                }
            }
        }
        if (!bizantinos.isEmpty()) {
            return bizantinos.size();
        }
        return ronda.path("f").asInt(0);
    }

    // ------------------------------------------------------------------
    // Agregacion y graficas
    // ------------------------------------------------------------------

    private static TreeMap<Integer, Escenario> agrupar(List<JsonNode> rondas) {
        TreeMap<Integer, Escenario> escenarios = new TreeMap<>();
        for (JsonNode ronda : rondas) {
            int bizantinos = Math.max(0, ronda.path("bizantinosDeclarados").asInt(0));
            String estado = ronda.path("estado").asText("").toUpperCase(Locale.ROOT);
            int inconsistencias = Math.max(0, ronda.path("inconsistencias").asInt(0));

            Escenario escenario = escenarios.computeIfAbsent(
                    bizantinos, Escenario::new);
            if ("APROBADA".equals(estado) || "RECHAZADA".equals(estado)) {
                escenario.consenso++;
            } else if ("SIN_CONSENSO".equals(estado)) {
                escenario.sinConsenso++;
            }
            escenario.inconsistencias += inconsistencias;
        }
        return escenarios;
    }

    private static void generarGraficaConsenso(
            TreeMap<Integer, Escenario> escenarios,
            Path destino) throws IOException {
        DefaultCategoryDataset datos = new DefaultCategoryDataset();
        for (Escenario escenario : escenarios.values()) {
            datos.addValue(escenario.consenso, "Consenso alcanzado",
                    escenario.etiqueta());
            datos.addValue(escenario.sinConsenso, "Sin consenso",
                    escenario.etiqueta());
        }

        JFreeChart grafica = ChartFactory.createBarChart(
                "Consenso BFT por escenario",
                "Nodos bizantinos declarados",
                "Rondas ejecutadas",
                datos,
                PlotOrientation.VERTICAL,
                true, true, false);

        estilizar(grafica, "Aprobada + rechazada = consenso alcanzado; N = 4, seguridad N >= 3f + 1");
        CategoryPlot plot = grafica.getCategoryPlot();
        BarRenderer renderer = (BarRenderer) plot.getRenderer();
        renderer.setSeriesPaint(0, VERDE);
        renderer.setSeriesPaint(1, ROJO);
        renderer.setMaximumBarWidth(0.18);
        renderer.setDefaultItemLabelGenerator(new StandardCategoryItemLabelGenerator());
        renderer.setDefaultItemLabelsVisible(true);
        renderer.setDefaultItemLabelFont(new Font("SansSerif", Font.BOLD, 12));
        renderer.setDefaultItemLabelPaint(Color.DARK_GRAY);

        ChartUtils.saveChartAsPNG(destino.toFile(), grafica, 960, 560);
    }

    private static void generarGraficaInconsistencias(
            TreeMap<Integer, Escenario> escenarios,
            Path destino) throws IOException {
        DefaultCategoryDataset datos = new DefaultCategoryDataset();
        for (Escenario escenario : escenarios.values()) {
            datos.addValue(escenario.inconsistencias, "Inconsistencias detectadas",
                    escenario.etiqueta());
        }

        JFreeChart grafica = ChartFactory.createBarChart(
                "Inconsistencias BFT por escenario",
                "Nodos bizantinos declarados",
                "Total de inconsistencias",
                datos,
                PlotOrientation.VERTICAL,
                false, true, false);

        estilizar(grafica, "Votos divergentes detectados al comparar la matriz origen -> destino");
        CategoryPlot plot = grafica.getCategoryPlot();
        BarRenderer renderer = (BarRenderer) plot.getRenderer();
        renderer.setSeriesPaint(0, NARANJA);
        renderer.setMaximumBarWidth(0.18);
        renderer.setDefaultItemLabelGenerator(new StandardCategoryItemLabelGenerator());
        renderer.setDefaultItemLabelsVisible(true);
        renderer.setDefaultItemLabelFont(new Font("SansSerif", Font.BOLD, 12));
        renderer.setDefaultItemLabelPaint(Color.DARK_GRAY);

        ChartUtils.saveChartAsPNG(destino.toFile(), grafica, 960, 560);
    }

    private static void estilizar(JFreeChart grafica, String subtitulo) {
        grafica.setBackgroundPaint(Color.WHITE);
        grafica.setTitle(new TextTitle(
                grafica.getTitle().getText(),
                new Font("SansSerif", Font.BOLD, 20)));
        grafica.addSubtitle(new TextTitle(
                subtitulo, new Font("SansSerif", Font.PLAIN, 12)));

        CategoryPlot plot = grafica.getCategoryPlot();
        plot.setBackgroundPaint(new Color(0xF5, 0xF7, 0xFA));
        plot.setRangeGridlinePaint(new Color(0xCF, 0xD8, 0xDC));
        plot.setOutlinePaint(new Color(0xB0, 0xBE, 0xC5));

        CategoryAxis ejeX = plot.getDomainAxis();
        ejeX.setTickLabelFont(new Font("SansSerif", Font.PLAIN, 12));
        ejeX.setLabelFont(new Font("SansSerif", Font.BOLD, 13));

        NumberAxis ejeY = (NumberAxis) plot.getRangeAxis();
        ejeY.setTickLabelFont(new Font("SansSerif", Font.PLAIN, 12));
        ejeY.setLabelFont(new Font("SansSerif", Font.BOLD, 13));
        ejeY.setStandardTickUnits(NumberAxis.createIntegerTickUnits());

        BarRenderer renderer = (BarRenderer) plot.getRenderer();
        renderer.setBarPainter(new StandardBarPainter());
        renderer.setShadowVisible(false);
        renderer.setDrawBarOutline(false);
    }

    private static void escribirResumenCsv(
            TreeMap<Integer, Escenario> escenarios,
            Path destino) throws IOException {
        StringBuilder csv = new StringBuilder();
        csv.append("bizantinos,consenso,sin_consenso,total_inconsistencias\n");
        for (Escenario escenario : escenarios.values()) {
            csv.append(escenario.bizantinos).append(',')
                    .append(escenario.consenso).append(',')
                    .append(escenario.sinConsenso).append(',')
                    .append(escenario.inconsistencias).append('\n');
        }
        Files.writeString(destino, csv.toString(), StandardCharsets.UTF_8);
    }

    private static void imprimirResumen(TreeMap<Integer, Escenario> escenarios) {
        System.out.printf("%n%-14s %10s %14s %22s%n",
                "Bizantinos", "Consenso", "Sin consenso", "Total inconsistencias");
        System.out.println("-".repeat(64));
        for (Escenario escenario : escenarios.values()) {
            System.out.printf("%-14d %10d %14d %22d%n",
                    escenario.bizantinos,
                    escenario.consenso,
                    escenario.sinConsenso,
                    escenario.inconsistencias);
        }
    }

    private static final class Escenario {
        private final int bizantinos;
        private long consenso;
        private long sinConsenso;
        private long inconsistencias;

        private Escenario(int bizantinos) {
            this.bizantinos = bizantinos;
        }

        private String etiqueta() {
            return bizantinos + (bizantinos == 1 ? " bizantino" : " bizantinos");
        }
    }
}
