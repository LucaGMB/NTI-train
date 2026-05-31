package nti.train;

import nti.train.comunicacion.*;
import nti.train.config.*;
import nti.train.entrenamiento.*;
import nti.train.modelos.*;
import nti.train.pipeline.*;
import nti.train.utilidades.*;

import java.util.*;
import nti.train.modelos.ConfiguracionModelo;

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

    private static final long POLLING_INTERVAL_MS = 30000; // 30 segundos

    private static String hostname;
    private static String deviceId;
    private static String osType;
    private static ConfiguracionModelo modeloEnCurso = null;

    public static void main(String[] args) {
        try {
            // Inicializar configuración
            GestorConfiguracion gestorConfig = new GestorConfiguracion();
            hostname = gestorConfig.getHostname();
            deviceId = gestorConfig.getDeviceId();
            osType = gestorConfig.getOsType();
            
            ConfiguracionAplicacion config = gestorConfig.cargarConfiguracion();

            UtilidadesSistema.log("===============================================");
            UtilidadesSistema.log("NTI-TRAIN: SISTEMA DE ENTRENAMIENTO DISTRIBUIDO");
            UtilidadesSistema.log("===============================================");
            UtilidadesSistema.log("Dispositivo: " + hostname);
            UtilidadesSistema.log("Device ID: " + deviceId);
            UtilidadesSistema.log("Sistema Operativo: " + osType);
            UtilidadesSistema.log("Servidor: " + config.serverUrl);
            UtilidadesSistema.log("Polling cada: " + (POLLING_INTERVAL_MS/1000) + " segundos");
            UtilidadesSistema.log("");

            // Test de conexión con servidor
            ClienteServidor clienteServidor = new ClienteServidor(config.serverUrl);
            if (!clienteServidor.testConexionServidor()) {
                UtilidadesSistema.log("ERROR: No se pudo conectar con el servidor");
                UtilidadesSistema.log("Verifica que el servidor esté corriendo en: " + config.serverUrl);
                return;
            }

            UtilidadesSistema.log("Conexión con servidor establecida correctamente");
            UtilidadesSistema.log("Esperando trabajos...");
            UtilidadesSistema.log("");

            // Loop principal
            while (true) {
                try {
                    procesarSiguienteModelo(clienteServidor, gestorConfig.getOsType());
                    Thread.sleep(POLLING_INTERVAL_MS);
                } catch (InterruptedException e) {
                    UtilidadesSistema.log("Sistema detenido por el usuario");
                    break;
                } catch (Exception e) {
                    UtilidadesSistema.log("ERROR en ciclo principal: " + e.getMessage());
                    e.printStackTrace();
                    Thread.sleep(POLLING_INTERVAL_MS * 2);
                }
            }

        } catch (Exception e) {
            UtilidadesSistema.log("ERROR FATAL: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Solicita un trabajo al servidor y lo procesa
     */
    private static void procesarSiguienteModelo(ClienteServidor clienteServidor, String osType) throws Exception {
        UtilidadesSistema.log("Consultando al servidor por trabajos disponibles...");

        // Solicitar trabajo al servidor
        SolicitudTrabajo solicitud = new SolicitudTrabajo(deviceId);
        RespuestaTrabajo respuesta = clienteServidor.solicitarTrabajo(solicitud);
        
        if (!respuesta.isAvailable()) {
            UtilidadesSistema.log("No hay trabajos disponibles");
            return;
        }

        String qapid = respuesta.getQapid();
        UtilidadesSistema.log("Trabajo asignado: " + qapid);
        
        try {
            procesarModelo(qapid, respuesta.getJobData(), clienteServidor, osType);
        } catch (Exception e) {
            UtilidadesSistema.log("ERROR procesando modelo: " + e.getMessage());
            e.printStackTrace();
            // En caso de error, el servidor recuperará el trabajo por timeout
        } finally {
            modeloEnCurso = null;
        }
    }

    /**
     * Procesa un modelo de entrenamiento
     */
    private static void procesarModelo(String qapid, org.json.simple.JSONObject jobData, ClienteServidor clienteServidor, String osType) throws Exception {
        // Parsear configuración
        ConfiguracionModelo config = parsearConfiguracion(jobData);
        modeloEnCurso = config;

        // Iniciar thread de heartbeat
        HeartbeatThread heartbeat = new HeartbeatThread(qapid, deviceId, clienteServidor);
        heartbeat.start();
        UtilidadesSistema.log("Heartbeat iniciado");

        try {
            // Ejecutar pipeline de datos
            GestorPipelineDatos gestorPipeline = new GestorPipelineDatos(osType);
            DatosPipeline pipelineData = gestorPipeline.ejecutarPipelineData(config);

            // Verificar que el heartbeat sigue activo
            if (!heartbeat.isRunning()) {
                throw new Exception("Trabajo reasignado durante pipeline de datos");
            }

            // Entrenar modelo
            EntrenadorModelo entrenador = new EntrenadorModelo(deviceId);
            ResultadoEntrenamiento resultado = entrenador.entrenarModelo(config, pipelineData);

            // Verificar que el heartbeat sigue activo
            if (!heartbeat.isRunning()) {
                throw new Exception("Trabajo reasignado durante entrenamiento");
            }

            // Enviar resultados al servidor
            clienteServidor.enviarResultadoAlServidor(qapid, deviceId, resultado, pipelineData);

            UtilidadesSistema.log("Modelo completado exitosamente");
        } finally {
            // Detener heartbeat
            heartbeat.detener();
            UtilidadesSistema.log("Heartbeat detenido");
        }
    }

    /**
     * Parsea la configuración del modelo desde el JSON del servidor
     */
    private static ConfiguracionModelo parsearConfiguracion(org.json.simple.JSONObject job) {
        ConfiguracionModelo config = new ConfiguracionModelo();
        
        // Los campos vienen con nombres en mayúsculas del servidor modular
        Object idObj = job.get("id");
        if (idObj == null) idObj = job.get("ID");
        config.id = parseIntSafe(idObj, 0);
        
        config.ticker = getStringField(job, "ticker", "TICKER");
        config.fechaInicio = getStringField(job, "fechainicio", "FechaInicio");
        config.fechaFin = getStringField(job, "fechafin", "FechaFin");
        config.arquitectura = getStringField(job, "arquitectura", "Arquitectura");
        config.funciones = getStringField(job, "funciones", "Funciones");
        config.features = getStringField(job, "features", "Features");
        
        Object lrObj = job.get("learningrate");
        if (lrObj == null) lrObj = job.get("LearningRate");
        config.learningRate = parseDoubleSafe(lrObj, 0.01);
        
        Object meObj = job.get("maxerror");
        if (meObj == null) meObj = job.get("MaxError");
        config.maxError = parseDoubleSafe(meObj, 0.01);
        
        Object miObj = job.get("maxiter");
        if (miObj == null) miObj = job.get("MaxIter");
        config.maxIterations = parseIntSafe(miObj, 10000);

        return config;
    }
    
    /**
     * Obtiene un campo String del JSON, probando múltiples nombres posibles
     */
    private static String getStringField(org.json.simple.JSONObject job, String... fieldNames) {
        for (String fieldName : fieldNames) {
            Object value = job.get(fieldName);
            if (value != null) {
                return (String) value;
            }
        }
        return "";
    }
    
    /**
     * Parsea un valor a int de forma segura, soportando String y Number
     */
    private static int parseIntSafe(Object value, int defaultValue) {
        if (value == null) return defaultValue;
        
        if (value instanceof Number) {
            return ((Number) value).intValue();
        } else if (value instanceof String) {
            try {
                return Integer.parseInt((String) value);
            } catch (NumberFormatException e) {
                return defaultValue;
            }
        }
        return defaultValue;
    }
    
    /**
     * Parsea un valor a double de forma segura, soportando String y Number
     */
    private static double parseDoubleSafe(Object value, double defaultValue) {
        if (value == null) return defaultValue;
        
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        } else if (value instanceof String) {
            try {
                return Double.parseDouble((String) value);
            } catch (NumberFormatException e) {
                return defaultValue;
            }
        }
        return defaultValue;
    }
}