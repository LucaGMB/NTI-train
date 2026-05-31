package nti.train.servicios.m2;

import nti.train.config.ConfiguracionM2;
import nti.train.modelos.ConfiguracionModelo;
import nti.train.modelos.m2.DatosPipelineM2;
import nti.train.modelos.m2.ConfiguracionModeloM2;

import java.io.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Gestor de pipeline de datos especializado para modelos M2.
 */
public class GestorPipelineDatosM2 {
    private static final String MODELS_DIR = "models/";
    private String osType;
    private ConfiguracionM2 configuracionM2; // Configuración específica para M2

    public GestorPipelineDatosM2(String osType) {
        this.osType = osType;
        this.configuracionM2 = new ConfiguracionM2(); // Usar configuración por defecto
        // Crear directorio de modelos
        new File(MODELS_DIR).mkdirs();
    }

    /**
     * Ejecuta el pipeline de datos específico para M2
     */
    public DatosPipelineM2 ejecutarPipelineData(ConfiguracionModelo config) throws Exception {
        System.out.println("");
        System.out.println("==========================================");
        System.out.println("EJECUTANDO PIPELINE DE DATOS M2");
        System.out.println("==========================================");

        DatosPipelineM2 pipeline = new DatosPipelineM2();
        String ticker = config.ticker;

        // Paso 1: Obtener datos fundamentales y predicciones M1
        System.out.println("Paso 1: Generando datos fundamentales para " + ticker);
        String fundamentalesRaw = MODELS_DIR + "fundamentales_raw_" + config.id + ".csv";
        ejecutarScriptFundamentalesPython(ticker, fundamentalesRaw);
        pipeline.fundamentalesPath = fundamentalesRaw;

        // Paso 2: Generar dataset M2 combinando predicciones M1, fundamentales y valores reales
        System.out.println("Paso 2: Generando dataset M2 para " + ticker);
        String allDataRaw = MODELS_DIR + "all_data_m2_raw_" + config.id + ".csv";
        String prediccionesM1Path = MODELS_DIR + "predicciones_m1_" + config.id + ".csv"; // Este path se usaría si se tienen predicciones M1
        pipeline.prediccionesM1Path = prediccionesM1Path;
        
        // Usamos un script especializado para generar el dataset M2
        ejecutarScriptDatasetM2Python(ticker, fundamentalesRaw, prediccionesM1Path, allDataRaw, 
                                     config.fechaInicio, config.fechaFin);
        
        pipeline.rawDataPath = allDataRaw;

        // Paso 3: Normalizar set de entrenamiento para M2
        System.out.println("Paso 3: Normalizando set de entrenamiento para M2");
        String trainNorm = MODELS_DIR + "train_norm_m2_" + config.id + ".csv";
        String normParams = MODELS_DIR + "norm_params_m2_" + config.id + ".json";
        ejecutarScriptNormalizacionM2Python(allDataRaw, trainNorm, normParams, 
                                          config.fechaInicio, config.fechaFin);
        pipeline.trainNormPath = trainNorm;
        pipeline.normParamsPath = normParams;

        // pipeline.normParams = cargarParametrosNormalizacion(normParams); // A implementar si es necesario

        System.out.println("Pipeline de datos M2 completado");
        return pipeline;
    }

    /**
     * Ejecuta el script Python para obtener datos fundamentales
     */
    private void ejecutarScriptFundamentalesPython(String ticker, String outputPath) throws Exception {
        List<String> cmd = new ArrayList<>();
        
        // Determinar el binario a ejecutar según el OS
        if ("windows".equals(osType)) {
            cmd.add("generate_fundamentals_dataset.exe");
        } else if ("linux".equals(osType)) {
            cmd.add("./generate_fundamentals_dataset");
        } else {
            throw new Exception("Sistema operativo no soportado: " + osType);
        }
        
        // Agregar argumentos
        cmd.add(ticker);
        cmd.add(outputPath);
        cmd.add("--max_staleness_days");
        cmd.add(String.valueOf(configuracionM2.getMaxFundamentalStalenessDays()));

        System.out.println("Ejecutando: " + String.join(" ", cmd));

        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.directory(new File("."));
        pb.redirectErrorStream(true);

        Process process = pb.start();

        // Leer output
        BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
        String line;
        while ((line = reader.readLine()) != null) {
            System.out.println("  [Fundamentals] " + line);
        }

        int exitCode = process.waitFor();
        if (exitCode != 0) {
            throw new Exception("Error ejecutando script fundamentales: (exit code: " + exitCode + ")");
        }
    }

    /**
     * Ejecuta el script Python para generar el dataset M2
     */
    private void ejecutarScriptDatasetM2Python(String ticker, String fundamentalesPath, String prediccionesM1Path, 
                                             String outputPath, String fechaInicio, String fechaFin) throws Exception {
        List<String> cmd = new ArrayList<>();
        
        // Determinar el binario a ejecutar según el OS
        if ("windows".equals(osType)) {
            cmd.add("generate_dataset_m2.exe");
        } else if ("linux".equals(osType)) {
            cmd.add("./generate_dataset_m2");
        } else {
            throw new Exception("Sistema operativo no soportado: " + osType);
        }
        
        // Agregar argumentos
        cmd.add(ticker);
        cmd.add(fundamentalesPath);
        cmd.add(prediccionesM1Path);
        cmd.add(outputPath);
        cmd.add("--start_date");
        cmd.add(fechaInicio);
        cmd.add("--end_date");
        cmd.add(fechaFin);
        cmd.add("--retraining_period_days");
        cmd.add(String.valueOf(configuracionM2.getRetrainingPeriodDays()));

        System.out.println("Ejecutando: " + String.join(" ", cmd));

        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.directory(new File("."));
        pb.redirectErrorStream(true);

        Process process = pb.start();

        // Leer output
        BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
        String line;
        while ((line = reader.readLine()) != null) {
            System.out.println("  [DatasetM2] " + line);
        }

        int exitCode = process.waitFor();
        if (exitCode != 0) {
            throw new Exception("Error ejecutando script dataset M2: (exit code: " + exitCode + ")");
        }
    }

    /**
     * Ejecuta el script Python para normalizar datos de M2
     */
    private void ejecutarScriptNormalizacionM2Python(String inputPath, String outputPath, String paramsOutputPath,
                                                   String fechaInicio, String fechaFin) throws Exception {
        List<String> cmd = new ArrayList<>();
        
        // Determinar el binario a ejecutar según el OS
        if ("windows".equals(osType)) {
            cmd.add("normalize_dataset_m2.exe");
        } else if ("linux".equals(osType)) {
            cmd.add("./normalize_dataset_m2");
        } else {
            throw new Exception("Sistema operativo no soportado: " + osType);
        }
        
        // Agregar argumentos
        cmd.add(inputPath);
        cmd.add(outputPath);
        cmd.add("--save_params");
        cmd.add(paramsOutputPath);
        cmd.add("--start_date");
        cmd.add(fechaInicio);
        cmd.add("--end_date");
        cmd.add(fechaFin);

        System.out.println("Ejecutando: " + String.join(" ", cmd));

        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.directory(new File("."));
        pb.redirectErrorStream(true);

        Process process = pb.start();

        // Leer output
        BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
        String line;
        while ((line = reader.readLine()) != null) {
            System.out.println("  [NormalizacionM2] " + line);
        }

        int exitCode = process.waitFor();
        if (exitCode != 0) {
            throw new Exception("Error ejecutando script normalizacion M2: (exit code: " + exitCode + ")");
        }
    }
}