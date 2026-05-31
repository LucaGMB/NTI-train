package nti.train.pipeline;

import nti.train.modelos.ConfiguracionModelo;
import nti.train.modelos.DatosPipeline;
import nti.train.modelos.ParametrosNormalizacion;
import nti.train.utilidades.UtilidadesNormalizacion;
import nti.train.utilidades.UtilidadesSistema;
import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;

import java.io.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Gestor del pipeline de datos para NTI-train.
 */
public class GestorPipelineDatos {
    private static final String MODELS_DIR = "models/";
    private String osType;

    public GestorPipelineDatos(String osType) {
        this.osType = osType;
        // Crear directorio de modelos
        new File(MODELS_DIR).mkdirs();
    }

    /**
     * Ejecuta el pipeline de datos usando binarios Python
     */
    public DatosPipeline ejecutarPipelineData(ConfiguracionModelo config) throws Exception {
        System.out.println("");
        System.out.println("==========================================");
        System.out.println("EJECUTANDO PIPELINE DE DATOS");
        System.out.println("==========================================");

        DatosPipeline pipeline = new DatosPipeline();
        String ticker = config.ticker;
        String features = config.features != null && !config.features.isEmpty() ? config.features : "cierre,SMA,RSI,ATR";

        System.out.println("Paso 1: Generando datos crudos para " + ticker);
        System.out.println("Features a utilizar: " + features);
        String allDataRaw = MODELS_DIR + "all_data_raw_" + config.id + ".csv";
        ejecutarBinarioPython("generate_dataset", ticker, allDataRaw, features);
        pipeline.rawDataPath = allDataRaw;

        System.out.println("Paso 2: Normalizando set de entrenamiento");
        String trainNorm = MODELS_DIR + "train_norm_" + config.id + ".csv";
        String normParams = MODELS_DIR + "norm_params_" + config.id + ".json";
        ejecutarBinarioPython("normalize_dataset", allDataRaw, trainNorm,
            "--save_params", normParams,
            "--start_date", config.fechaInicio,
            "--end_date", config.fechaFin);
        pipeline.trainNormPath = trainNorm;
        pipeline.normParamsPath = normParams;

        pipeline.normParams = cargarParametrosNormalizacion(normParams);

        System.out.println("Pipeline de datos completado");
        return pipeline;
    }

    /**
     * Ejecuta un script Python
     */
    private void ejecutarBinarioPython(String scriptName, String... args) throws Exception {
        List<String> cmd = new ArrayList<>();
        
        // Usar python directamente con el archivo .py
        cmd.add("python");
        cmd.add(scriptName + ".py");
        
        // Agregar argumentos
        for (String arg : args) {
            cmd.add(arg);
        }

        System.out.println("Ejecutando: " + String.join(" ", cmd));

        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.directory(new File("."));
        pb.redirectErrorStream(true);

        Process process = pb.start();

        // Leer output
        BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
        String line;
        while ((line = reader.readLine()) != null) {
            System.out.println("  [Pipeline] " + line);
        }

        int exitCode = process.waitFor();
        if (exitCode != 0) {
            throw new Exception("Error ejecutando script Python: " + scriptName + " (exit code: " + exitCode + ")");
        }
    }

    /**
     * Carga los parámetros de normalización desde el archivo JSON
     */
    private ParametrosNormalizacion cargarParametrosNormalizacion(String filePath) throws Exception {
        return UtilidadesNormalizacion.cargarParametrosNormalizacion(filePath);
    }
}