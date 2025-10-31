package nti.train;

import org.neuroph.nnet.MultiLayerPerceptron;
import org.neuroph.nnet.learning.BackPropagation;
import org.neuroph.core.data.DataSet;
import org.neuroph.core.data.DataSetRow;
import org.neuroph.util.TransferFunctionType;
import org.neuroph.core.Layer;
import org.neuroph.core.Neuron;
import org.neuroph.core.transfer.*;
import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * NTI-Train: Cliente distribuido para entrenamiento de modelos
 * 
 * Funcionalidades:
 * - Solicita trabajos al servidor NTI-Server
 * - Ejecuta pipeline de datos (binarios Python)
 * - Entrena modelos con Neuroph
 * - Envía resultados al servidor
 */
public class NTITrain {

    private static String SERVER_URL;
    private static final String CONFIG_FILE = "config.properties";
    private static final String MODELS_DIR = "models/";
    private static final long POLLING_INTERVAL_MS = 30000; // 30 segundos

    private static String HOSTNAME;
    private static String DEVICE_ID;
    private static String OS_TYPE;
    private static ConfiguracionModelo modeloEnCurso = null;
    private static int iteracionActual = 0;

    public static void main(String[] args) {
        try {
            inicializar();

            log("===============================================");
            log("NTI-TRAIN: SISTEMA DE ENTRENAMIENTO DISTRIBUIDO");
            log("===============================================");
            log("Dispositivo: " + HOSTNAME);
            log("Device ID: " + DEVICE_ID);
            log("Sistema Operativo: " + OS_TYPE);
            log("Servidor: " + SERVER_URL);
            log("Polling cada: " + (POLLING_INTERVAL_MS/1000) + " segundos");
            log("");

            // Test de conexión con servidor
            if (!testConexionServidor()) {
                log("ERROR: No se pudo conectar con el servidor");
                log("Verifica que el servidor esté corriendo en: " + SERVER_URL);
                return;
            }

            log("Conexión con servidor establecida correctamente");
            log("Esperando trabajos...");
            log("");

            // Loop principal
            while (true) {
                try {
                    procesarSiguienteModelo();
                    Thread.sleep(POLLING_INTERVAL_MS);
                } catch (InterruptedException e) {
                    log("Sistema detenido por el usuario");
                    break;
                } catch (Exception e) {
                    log("ERROR en ciclo principal: " + e.getMessage());
                    e.printStackTrace();
                    Thread.sleep(POLLING_INTERVAL_MS * 2);
                }
            }

        } catch (Exception e) {
            log("ERROR FATAL: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Inicializa configuración, detecta OS y crea directorios
     */
    private static void inicializar() throws Exception {
        // Detectar hostname y crear device ID
        HOSTNAME = InetAddress.getLocalHost().getHostName();
        DEVICE_ID = HOSTNAME + "-" + System.currentTimeMillis();

        // Detectar sistema operativo
        String osName = System.getProperty("os.name").toLowerCase();
        if (osName.contains("win")) {
            OS_TYPE = "windows";
        } else if (osName.contains("nix") || osName.contains("nux") || osName.contains("mac")) {
            OS_TYPE = "linux";
        } else {
            OS_TYPE = "unknown";
            log("ADVERTENCIA: Sistema operativo no reconocido: " + osName);
        }

        // Crear directorio de modelos
        new File(MODELS_DIR).mkdirs();

        // Cargar configuración
        cargarConfiguracion();

        log("Inicialización completada");
    }

    /**
     * Carga la configuración desde config.properties
     */
    private static void cargarConfiguracion() throws IOException {
        Properties props = new Properties();
        File configFile = new File(CONFIG_FILE);
        
        if (!configFile.exists()) {
            // Crear archivo de configuración por defecto
            log("Archivo config.properties no encontrado, creando con valores por defecto...");
            props.setProperty("server.url", "https://nti-api.aguilucho.ar");
            
            try (FileOutputStream out = new FileOutputStream(configFile)) {
                props.store(out, "NTI-Train Configuration");
            }
            
            log("Archivo config.properties creado. Por favor, configura la URL del servidor.");
        }
        
        try (FileInputStream in = new FileInputStream(configFile)) {
            props.load(in);
        }
        
        SERVER_URL = props.getProperty("server.url", "https://nti-api.aguilucho.ar");
        
        // Eliminar trailing slash si existe
        if (SERVER_URL.endsWith("/")) {
            SERVER_URL = SERVER_URL.substring(0, SERVER_URL.length() - 1);
        }
    }

    /**
     * Test de conexión con el servidor
     */
    private static boolean testConexionServidor() {
        try {
            URL url = new URL(SERVER_URL + "/api/health");
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            
            int responseCode = conn.getResponseCode();
            conn.disconnect();
            
            return responseCode == 200;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Solicita un trabajo al servidor y lo procesa
     */
    private static void procesarSiguienteModelo() throws Exception {
        log("Consultando al servidor por trabajos disponibles...");

        // Solicitar trabajo al servidor
        JSONObject job = solicitarTrabajo();
        
        if (job == null) {
            log("No hay trabajos disponibles");
            return;
        }

        log("Trabajo asignado: Modelo #" + job.get("id"));
        
        try {
            // Parsear configuración
            ConfiguracionModelo config = parsearConfiguracion(job);
            modeloEnCurso = config;

            // Ejecutar pipeline de datos
            PipelineData pipelineData = ejecutarPipelineData(config);

            // Entrenar modelo
            ResultadoModelo resultado = entrenarModelo(config, pipelineData);

            // Enviar resultados al servidor
            enviarResultadoAlServidor(resultado, pipelineData);

            log("Modelo completado exitosamente");

        } catch (Exception e) {
            log("ERROR procesando modelo: " + e.getMessage());
            e.printStackTrace();
            // En caso de error, el servidor recuperará el trabajo por timeout
        } finally {
            modeloEnCurso = null;
        }
    }

    /**
     * Solicita un trabajo al servidor
     */
    private static JSONObject solicitarTrabajo() throws Exception {
        String urlStr = SERVER_URL + "/api/train/request-job?deviceId=" + 
                       URLEncoder.encode(DEVICE_ID, "UTF-8");
        
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(10000);

        int responseCode = conn.getResponseCode();
        
        if (responseCode != 200) {
            throw new Exception("Error del servidor: " + responseCode);
        }

        // Leer respuesta
        BufferedReader in = new BufferedReader(new InputStreamReader(conn.getInputStream()));
        StringBuilder response = new StringBuilder();
        String line;
        while ((line = in.readLine()) != null) {
            response.append(line);
        }
        in.close();
        conn.disconnect();

        // Parsear JSON
        JSONParser parser = new JSONParser();
        JSONObject jsonResponse = (JSONObject) parser.parse(response.toString());

        boolean available = (Boolean) jsonResponse.get("available");
        
        if (!available) {
            return null;
        }

        return jsonResponse;
    }

    /**
     * Parsea la configuración del modelo desde el JSON del servidor
     */
    private static ConfiguracionModelo parsearConfiguracion(JSONObject job) {
        ConfiguracionModelo config = new ConfiguracionModelo();
        config.id = ((Long) job.get("id")).intValue();
        config.ticker = (String) job.get("ticker");
        config.fechaInicio = (String) job.get("fechainicio");
        config.fechaFin = (String) job.get("fechafin");
        config.arquitectura = (String) job.get("arquitectura");
        config.funciones = (String) job.get("funciones");
        config.learningRate = ((Number) job.get("learningrate")).doubleValue();
        config.maxError = ((Number) job.get("maxerror")).doubleValue();
        config.maxIterations = ((Long) job.get("maxiter")).intValue();

        return config;
    }

    /**
     * Ejecuta el pipeline de datos usando binarios Python
     */
    private static PipelineData ejecutarPipelineData(ConfiguracionModelo config) throws Exception {
        log("");
        log("==========================================");
        log("EJECUTANDO PIPELINE DE DATOS");
        log("==========================================");

        PipelineData pipeline = new PipelineData();
        String ticker = config.ticker;

        log("Paso 1: Generando datos crudos para " + ticker);
        String allDataRaw = MODELS_DIR + "all_data_raw_" + config.id + ".csv";
        ejecutarBinarioPython("generate_dataset", ticker, allDataRaw);
        pipeline.rawDataPath = allDataRaw;

        log("Paso 2: Normalizando set de entrenamiento");
        String trainNorm = MODELS_DIR + "train_norm_" + config.id + ".csv";
        String normParams = MODELS_DIR + "norm_params_" + config.id + ".json";
        ejecutarBinarioPython("normalize_dataset", allDataRaw, trainNorm,
            "--save_params", normParams,
            "--start_date", config.fechaInicio,
            "--end_date", config.fechaFin);
        pipeline.trainNormPath = trainNorm;
        pipeline.normParamsPath = normParams;

        pipeline.normParams = cargarParametrosNormalizacion(normParams);

        log("Pipeline de datos completado");
        return pipeline;
    }

    /**
     * Ejecuta un binario Python dependiendo del sistema operativo
     */
    private static void ejecutarBinarioPython(String scriptName, String... args) throws Exception {
        List<String> cmd = new ArrayList<>();
        
        // Determinar el binario a ejecutar según el OS
        if ("windows".equals(OS_TYPE)) {
            cmd.add(scriptName + ".exe");
        } else if ("linux".equals(OS_TYPE)) {
            cmd.add("./" + scriptName);
        } else {
            throw new Exception("Sistema operativo no soportado: " + OS_TYPE);
        }
        
        // Agregar argumentos
        for (String arg : args) {
            cmd.add(arg);
        }

        log("Ejecutando: " + String.join(" ", cmd));

        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.directory(new File("."));
        pb.redirectErrorStream(true);

        Process process = pb.start();

        // Leer output
        BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
        String line;
        while ((line = reader.readLine()) != null) {
            log("  [Pipeline] " + line);
        }

        int exitCode = process.waitFor();
        if (exitCode != 0) {
            throw new Exception("Error ejecutando binario: " + scriptName + " (exit code: " + exitCode + ")");
        }
    }

    /**
     * Carga los parámetros de normalización desde el archivo JSON
     */
    private static ParametrosNormalizacion cargarParametrosNormalizacion(String filePath) throws Exception {
        ParametrosNormalizacion params = new ParametrosNormalizacion();

        JSONParser parser = new JSONParser();
        try (FileReader reader = new FileReader(filePath)) {
            JSONObject jsonObject = (JSONObject) parser.parse(reader);

            JSONObject minmaxObj = (JSONObject) jsonObject.get("minmax");
            if (minmaxObj != null && minmaxObj.containsKey("open_hoy")) {
                JSONObject openHoyObj = (JSONObject) minmaxObj.get("open_hoy");
                params.openHoyMin = ((Number) openHoyObj.get("min")).doubleValue();
                params.openHoyMax = ((Number) openHoyObj.get("max")).doubleValue();
                log("Parámetros de normalización cargados: open_hoy min=" + params.openHoyMin +
                    ", max=" + params.openHoyMax);
            } else {
                throw new Exception("No se encontraron los parámetros de normalización para open_hoy.");
            }
        }

        return params;
    }

    /**
     * Entrena el modelo con Neuroph
     */
    private static ResultadoModelo entrenarModelo(ConfiguracionModelo config, PipelineData pipeline) throws Exception {
        log("");
        log("==========================================");
        log("INICIANDO ENTRENAMIENTO - MODELO #" + config.id);
        log("==========================================");
        log("Ticker: " + config.ticker);
        log("Arquitectura: " + config.arquitectura);
        log("Funciones: " + config.funciones);
        log("Learning Rate: " + config.learningRate);
        log("Max Error: " + config.maxError);
        log("Max Iterations: " + config.maxIterations);
        log("");

        ResultadoModelo resultado = new ResultadoModelo();
        resultado.modeloId = config.id;
        resultado.dispositivo = DEVICE_ID;

        log("Cargando dataset de entrenamiento...");
        DataSet fullDataset = DataSet.createFromFile(pipeline.trainNormPath, 19, 1, ",");
        DataSet[] split = fullDataset.split(0.7, 0.3);
        DataSet trainingSet = split[0];
        DataSet testSet = split[1];
        log("Dataset cargado: " + trainingSet.size() + " train, " + testSet.size() + " test");

        // Parsear arquitectura
        String[] capasStr = config.arquitectura.replace(" ", "").split("[,-]");
        int[] capas = new int[capasStr.length + 2];
        capas[0] = 19; // Entradas
        for (int i = 0; i < capasStr.length; i++) {
            try {
                capas[i + 1] = Integer.parseInt(capasStr[i].trim());
            } catch (NumberFormatException e) {
                log("ERROR: No se puede parsear arquitectura: " + capasStr[i]);
                throw new Exception("Arquitectura inválida: " + config.arquitectura);
            }
        }
        capas[capas.length - 1] = 1; // Salida

        log("Capas de la red: " + Arrays.toString(capas));

        // Crear red neuronal
        MultiLayerPerceptron neuralNet = new MultiLayerPerceptron(TransferFunctionType.SIGMOID, capas);

        // Asignar funciones de activación
        String[] funcionesArray = config.funciones.split(",");

        for (int i = 1; i < neuralNet.getLayersCount() - 1; i++) {
            Layer capa = neuralNet.getLayerAt(i);
            String funcion = i - 1 < funcionesArray.length ? 
                            funcionesArray[i - 1].trim().toUpperCase() : "SIGMOID";

            log("Asignando función " + funcion + " a capa oculta " + i);

            for (Neuron neuron : capa.getNeurons()) {
                setTransferFunction(neuron, funcion);
            }
        }

        // Configurar capa de salida (lineal para regresión)
        Layer outputLayer = neuralNet.getLayerAt(neuralNet.getLayersCount() - 1);
        for (Neuron neuron : outputLayer.getNeurons()) {
            neuron.setTransferFunction(new Linear());
        }

        // Configurar regla de aprendizaje
        BackPropagation learningRule = new BackPropagation();
        learningRule.setLearningRate(config.learningRate);
        learningRule.setMaxError(config.maxError);
        learningRule.setMaxIterations(config.maxIterations);
        learningRule.setBatchMode(true);

        neuralNet.setLearningRule(learningRule);

        log("Iniciando entrenamiento...");
        long startTime = System.currentTimeMillis();

        // Listener para monitorear progreso
        final int[] iteracionesSinMejora = {0};
        final double[] errorAnterior = {Double.MAX_VALUE};

        learningRule.addListener(event -> {
            BackPropagation bp = (BackPropagation) event.getSource();
            iteracionActual = bp.getCurrentIteration();

            if (iteracionActual % 50 == 0) {
                double errorActual = bp.getTotalNetworkError();
                log("Iteración: " + iteracionActual + 
                    " | Error: " + String.format("%.6f", errorActual) +
                    " | Mejora: " + String.format("%.2f%%", 
                    ((errorAnterior[0] - errorActual) / errorAnterior[0]) * 100));

                // Detección de convergencia
                if (Math.abs(errorAnterior[0] - errorActual) < 0.00001) {
                    iteracionesSinMejora[0]++;
                    if (iteracionesSinMejora[0] > 20) {
                        log("Convergencia alcanzada: sin mejora significativa en 20 iteraciones");
                        bp.pause();
                    }
                } else {
                    iteracionesSinMejora[0] = 0;
                }

                errorAnterior[0] = errorActual;
            }
        });

        try {
            neuralNet.learn(trainingSet);
        } catch (Exception e) {
            log("Entrenamiento completado: " + e.getMessage());
        }

        long endTime = System.currentTimeMillis();

        resultado.tiempoSegundos = (endTime - startTime) / 1000.0;
        resultado.iteracionesRealizadas = learningRule.getCurrentIteration();
        resultado.errorFinal = learningRule.getTotalNetworkError();

        log("Entrenamiento completado en " + resultado.tiempoSegundos + " segundos");
        log("Iteraciones realizadas: " + resultado.iteracionesRealizadas);

        // Evaluar modelo
        log("Evaluando modelo...");
        evaluarModelo(neuralNet, testSet, resultado, pipeline.normParams);

        // Guardar modelo localmente
        SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMdd_HHmmss");
        String timestamp = sdf.format(new Date());
        resultado.nombreArchivo = "model_" + config.id + "_" + timestamp + ".nnet";
        resultado.rutaCompleta = new File(MODELS_DIR + resultado.nombreArchivo).getAbsolutePath();
        neuralNet.save(resultado.rutaCompleta);
        log("Modelo guardado localmente: " + resultado.rutaCompleta);

        return resultado;
    }

    /**
     * Asigna función de transferencia a una neurona
     */
    private static void setTransferFunction(Neuron neuron, String funcion) {
        switch (funcion) {
            case "RAMP":
                neuron.setTransferFunction(new Ramp());
                break;
            case "TANH":
                neuron.setTransferFunction(new Tanh());
                break;
            case "SIGMOID":
                neuron.setTransferFunction(new Sigmoid());
                break;
            case "LINEAR":
                neuron.setTransferFunction(new Linear());
                break;
            case "STEP":
                neuron.setTransferFunction(new Step());
                break;
            default:
                neuron.setTransferFunction(new Tanh());
        }
    }

    /**
     * Evalúa el modelo y calcula métricas
     */
    private static void evaluarModelo(MultiLayerPerceptron neuralNet, DataSet testSet, 
                                      ResultadoModelo resultado, ParametrosNormalizacion normParams) {
        double sumSquaredError = 0;
        double sumAbsoluteError = 0;
        double sumActual = 0;
        double sumPercentageError = 0;
        double maxError = 0;
        double minError = Double.MAX_VALUE;
        List<Double> errors = new ArrayList<>();

        int n = testSet.size();

        for (DataSetRow row : testSet.getRows()) {
            neuralNet.setInput(row.getInput());
            neuralNet.calculate();

            double actualNorm = row.getDesiredOutput()[0];
            double predictedNorm = neuralNet.getOutput()[0];
            
            // Desnormalizar para cálculos de error reales
            double actual = desnormalizar(actualNorm, normParams.openHoyMin, normParams.openHoyMax);
            double predicted = desnormalizar(predictedNorm, normParams.openHoyMin, normParams.openHoyMax);
            
            double error = actual - predicted;
            double absError = Math.abs(error);

            sumSquaredError += error * error;
            sumAbsoluteError += absError;
            sumActual += actual;
            sumPercentageError += Math.abs(actual) > 0 ? (absError / Math.abs(actual)) * 100 : 0;
            errors.add(absError);

            if (absError > maxError) maxError = absError;
            if (absError < minError) minError = absError;
        }

        resultado.mse = sumSquaredError / n;
        resultado.rmse = Math.sqrt(resultado.mse);
        resultado.mae = sumAbsoluteError / n;
        resultado.mape = sumPercentageError / n;
        resultado.maxError = maxError;
        resultado.minError = minError;

        double meanActual = sumActual / n;
        double totalSumSquares = 0;

        for (DataSetRow row : testSet.getRows()) {
            double actualNorm = row.getDesiredOutput()[0];
            double actual = desnormalizar(actualNorm, normParams.openHoyMin, normParams.openHoyMax);
            totalSumSquares += Math.pow(actual - meanActual, 2);
        }

        resultado.r2 = totalSumSquares > 0 ? 1.0 - (sumSquaredError / totalSumSquares) : 0;

        Collections.sort(errors);
        int p90Index = (int) (n * 0.90);
        resultado.percentil90 = p90Index < errors.size() ? errors.get(p90Index) : 0;

        resultado.precision = (100.0 - resultado.mape) / 100.0;

        log("Métricas del modelo:");
        log("  MSE: " + String.format("%.6f", resultado.mse));
        log("  RMSE: " + String.format("%.6f", resultado.rmse));
        log("  MAE: " + String.format("%.6f", resultado.mae));
        log("  R²: " + String.format("%.4f", resultado.r2));
        log("  MAPE: " + String.format("%.2f%%", resultado.mape));
        log("  Precisión: " + String.format("%.4f", resultado.precision));
    }

    /**
     * Desnormaliza un valor
     */
    private static double desnormalizar(double valorNormalizado, double minOriginal, double maxOriginal) {
        return valorNormalizado * (maxOriginal - minOriginal) + minOriginal;
    }

    /**
     * Envía el resultado al servidor mediante POST multipart
     */
    private static void enviarResultadoAlServidor(ResultadoModelo resultado, PipelineData pipeline) throws Exception {
        log("");
        log("Enviando resultado al servidor...");

        String boundary = "----Boundary" + System.currentTimeMillis();
        String urlStr = SERVER_URL + "/api/train/submit-result";

        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setDoOutput(true);
        conn.setRequestMethod("POST");
        conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);

        try (OutputStream out = conn.getOutputStream();
             PrintWriter writer = new PrintWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8), true)) {

            // Campo 1: metrics (JSON)
            JSONObject metrics = new JSONObject();
            metrics.put("modeloId", resultado.modeloId);
            metrics.put("mse", resultado.mse);
            metrics.put("rmse", resultado.rmse);
            metrics.put("mae", resultado.mae);
            metrics.put("r2", resultado.r2);
            metrics.put("mape", resultado.mape);
            metrics.put("maxError", resultado.maxError);
            metrics.put("minError", resultado.minError);
            metrics.put("percentil90", resultado.percentil90);
            metrics.put("tiempoSegundos", resultado.tiempoSegundos);
            metrics.put("iteracionesRealizadas", resultado.iteracionesRealizadas);
            metrics.put("errorFinal", resultado.errorFinal);
            metrics.put("dispositivo", resultado.dispositivo);
            metrics.put("precision", resultado.precision);

            writer.append("--").append(boundary).append("\r\n");
            writer.append("Content-Disposition: form-data; name=\"metrics\"\r\n\r\n");
            writer.append(metrics.toJSONString()).append("\r\n");
            writer.flush();

            // Campo 2: model (.nnet)
            writer.append("--").append(boundary).append("\r\n");
            writer.append("Content-Disposition: form-data; name=\"model\"; filename=\"").append(resultado.nombreArchivo).append("\"\r\n");
            writer.append("Content-Type: application/octet-stream\r\n\r\n");
            writer.flush();
            
            Files.copy(new File(resultado.rutaCompleta).toPath(), out);
            out.flush();
            writer.append("\r\n");
            writer.flush();

            // Campo 3: params (.json)
            writer.append("--").append(boundary).append("\r\n");
            writer.append("Content-Disposition: form-data; name=\"params\"; filename=\"params.json\"\r\n");
            writer.append("Content-Type: application/json\r\n\r\n");
            writer.flush();
            
            Files.copy(new File(pipeline.normParamsPath).toPath(), out);
            out.flush();
            writer.append("\r\n");
            writer.flush();

            // Fin del multipart
            writer.append("--").append(boundary).append("--\r\n");
            writer.flush();
        }

        // Leer respuesta
        int responseCode = conn.getResponseCode();
        
        if (responseCode == 200) {
            BufferedReader in = new BufferedReader(new InputStreamReader(conn.getInputStream()));
            StringBuilder response = new StringBuilder();
            String line;
            while ((line = in.readLine()) != null) {
                response.append(line);
            }
            in.close();
            
            log("Resultado enviado exitosamente al servidor");
            log("Respuesta: " + response.toString());
        } else {
            throw new Exception("Error al enviar resultado: HTTP " + responseCode);
        }

        conn.disconnect();
    }

    /**
     * Log con timestamp
     */
    private static void log(String mensaje) {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        String timestamp = sdf.format(new Date());
        System.out.println("[" + timestamp + "] " + mensaje);
    }
}

// ========== Clases de datos ==========

class ConfiguracionModelo {
    int id;
    String ticker;
    String fechaInicio;
    String fechaFin;
    String arquitectura;
    String funciones;
    double learningRate;
    double maxError;
    int maxIterations;
}

class PipelineData {
    String rawDataPath;
    String trainNormPath;
    String normParamsPath;
    ParametrosNormalizacion normParams;
}

class ParametrosNormalizacion {
    double openHoyMin;
    double openHoyMax;
}

class ResultadoModelo {
    int modeloId;
    double mse;
    double rmse;
    double mae;
    double r2;
    double mape;
    double maxError;
    double minError;
    double percentil90;
    double tiempoSegundos;
    int iteracionesRealizadas;
    double errorFinal;
    String dispositivo;
    String nombreArchivo;
    String rutaCompleta;
    double precision;
}