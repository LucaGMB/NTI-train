package nti.train.utilidades;

import nti.train.modelos.ParametrosNormalizacion;
import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;

import java.io.FileReader;

/**
 * Utilidades para operaciones de normalización y desnormalización.
 */
public class UtilidadesNormalizacion {

    /**
     * Desnormaliza un valor
     */
    public static double desnormalizar(double valorNormalizado, double minOriginal, double maxOriginal) {
        return valorNormalizado * (maxOriginal - minOriginal) + minOriginal;
    }

    /**
     * Carga los parámetros de normalización desde el archivo JSON
     */
    public static ParametrosNormalizacion cargarParametrosNormalizacion(String filePath) throws Exception {
        ParametrosNormalizacion params = new ParametrosNormalizacion();

        JSONParser parser = new JSONParser();
        try (FileReader reader = new FileReader(filePath)) {
            JSONObject jsonObject = (JSONObject) parser.parse(reader);

            JSONObject minmaxObj = (JSONObject) jsonObject.get("minmax");
            if (minmaxObj != null && minmaxObj.containsKey("open_hoy")) {
                JSONObject openHoyObj = (JSONObject) minmaxObj.get("open_hoy");
                params.openHoyMin = ((Number) openHoyObj.get("min")).doubleValue();
                params.openHoyMax = ((Number) openHoyObj.get("max")).doubleValue();
                System.out.println("Parámetros de normalización cargados: open_hoy min=" + params.openHoyMin +
                    ", max=" + params.openHoyMax);
            } else {
                throw new Exception("No se encontraron los parámetros de normalización para open_hoy.");
            }
        }

        return params;
    }
}