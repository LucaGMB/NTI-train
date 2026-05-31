package nti.train.comunicacion;

import nti.train.comunicacion.SolicitudTrabajo;
import nti.train.comunicacion.RespuestaTrabajo;
import nti.train.modelos.ResultadoEntrenamiento;
import nti.train.modelos.DatosPipeline;
import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * Cliente para la comunicación con el servidor NTI modular.
 */
public class ClienteServidor {
    private String serverUrl;

    public ClienteServidor(String serverUrl) {
        this.serverUrl = serverUrl;
    }

    /**
     * Test de conexión con el servidor
     */
    public boolean testConexionServidor() {
        try {
            URL url = new URL(serverUrl + "/api/train/request-job?deviceId=test");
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
     * Solicita un trabajo al servidor
     */
    public RespuestaTrabajo solicitarTrabajo(SolicitudTrabajo solicitud) throws Exception {
        String urlStr = serverUrl + "/api/train/request-job?deviceId=" + 
                       URLEncoder.encode(solicitud.getDeviceId(), "UTF-8");
        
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

        // Parsear JSON - El servidor modular devuelve RespuestaAPI con estructura:
        // { "exito": true, "mensaje": "...", "datos": { "available": true, ... } }
        JSONParser parser = new JSONParser();
        JSONObject jsonResponse = (JSONObject) parser.parse(response.toString());

        // Extraer el objeto "datos" de la respuesta
        JSONObject datos = (JSONObject) jsonResponse.get("datos");
        
        if (datos == null) {
            throw new Exception("Respuesta del servidor no contiene el campo 'datos'");
        }

        Boolean available = (Boolean) datos.get("available");
        
        if (available == null || !available) {
            return new RespuestaTrabajo(false, null, null);
        }

        // Extraer QAPID para el sistema de heartbeat
        String qapid = (String) datos.get("QAPID");

        return new RespuestaTrabajo(true, datos, qapid);
    }

    /**
     * Envía heartbeat al servidor
     */
    public boolean enviarHeartbeat(String qapid, String deviceId) throws Exception {
        String urlStr = serverUrl + "/api/train/heartbeat";
        
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setDoOutput(true);
        conn.setRequestMethod("POST");
        conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");

        // Crear JSON del heartbeat
        JSONObject heartbeatData = new JSONObject();
        heartbeatData.put("qapid", qapid);
        heartbeatData.put("deviceId", deviceId);

        // Enviar
        try (OutputStream os = conn.getOutputStream()) {
            byte[] input = heartbeatData.toJSONString().getBytes("UTF-8");
            os.write(input, 0, input.length);
        }

        int responseCode = conn.getResponseCode();
        conn.disconnect();

        // Si retorna 404, significa que el trabajo fue reasignado
        return responseCode == 200;
    }

    /**
     * Envía el resultado al servidor mediante POST multipart
     */
    public void enviarResultadoAlServidor(String qapid, String deviceId, ResultadoEntrenamiento resultado, DatosPipeline pipeline) throws Exception {
        System.out.println("");
        System.out.println("Enviando resultado al servidor...");

        String boundary = "----Boundary" + System.currentTimeMillis();
        String urlStr = serverUrl + "/api/train/result";

        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setDoOutput(true);
        conn.setRequestMethod("POST");
        conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);

        try (OutputStream out = conn.getOutputStream();
             PrintWriter writer = new PrintWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8), true)) {

            // Campo 1: qapid (texto)
            writer.append("--").append(boundary).append("\r\n");
            writer.append("Content-Disposition: form-data; name=\"qapid\"\r\n\r\n");
            writer.append(qapid).append("\r\n");
            writer.flush();

            // Campo 2: deviceId (texto)
            writer.append("--").append(boundary).append("\r\n");
            writer.append("Content-Disposition: form-data; name=\"deviceId\"\r\n\r\n");
            writer.append(deviceId).append("\r\n");
            writer.flush();

            // Campo 3: metrics (JSON)
            JSONObject metrics = new JSONObject();
            metrics.put("Ticker", resultado.ticker);
            metrics.put("MSE", resultado.mse);
            metrics.put("RMSE", resultado.rmse);
            metrics.put("MAE", resultado.mae);
            metrics.put("R2", resultado.r2);
            metrics.put("MAPE", resultado.mape);
            metrics.put("MaxError", resultado.maxError);
            metrics.put("MinError", resultado.minError);
            metrics.put("Percentil90", resultado.percentil90);
            metrics.put("TiempoSegundos", resultado.tiempoSegundos);
            metrics.put("Iteraciones", resultado.iteracionesRealizadas);
            metrics.put("ErrorFinal", resultado.errorFinal);
            metrics.put("Dispositivo", resultado.dispositivo);
            metrics.put("Precision", resultado.precision);
            metrics.put("FechaInicio", resultado.fechaInicio);
            metrics.put("FechaFin", resultado.fechaFin);
            metrics.put("Arquitectura", resultado.arquitectura);
            metrics.put("Funciones", resultado.funciones);
            metrics.put("LearningRate", resultado.learningRate);
            metrics.put("MaxIter", resultado.maxIterations);
            metrics.put("Features", resultado.features);

            writer.append("--").append(boundary).append("\r\n");
            writer.append("Content-Disposition: form-data; name=\"metrics\"\r\n");
            writer.append("Content-Type: application/json; charset=UTF-8\r\n\r\n");
            writer.append(metrics.toJSONString()).append("\r\n");
            writer.flush();

            // Campo 4: model (.nnet)
            writer.append("--").append(boundary).append("\r\n");
            writer.append("Content-Disposition: form-data; name=\"model\"; filename=\"").append(resultado.nombreArchivo).append("\"\r\n");
            writer.append("Content-Type: application/octet-stream\r\n\r\n");
            writer.flush();
            
            Files.copy(new File(resultado.rutaCompleta).toPath(), out);
            out.flush();
            writer.append("\r\n");
            writer.flush();

            // Campo 5: params (.json)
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

            System.out.println("Resultado enviado exitosamente al servidor");
            System.out.println("Respuesta: " + response.toString());
        } else {
            // Leer error
            BufferedReader errorReader = new BufferedReader(new InputStreamReader(conn.getErrorStream()));
            StringBuilder errorResponse = new StringBuilder();
            String errorLine;
            while ((errorLine = errorReader.readLine()) != null) {
                errorResponse.append(errorLine);
            }
            errorReader.close();
            throw new Exception("Error al enviar resultado: HTTP " + responseCode + " - " + errorResponse.toString());
        }

        conn.disconnect();
    }
}