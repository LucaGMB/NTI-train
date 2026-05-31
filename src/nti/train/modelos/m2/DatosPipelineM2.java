package nti.train.modelos.m2;

import nti.train.modelos.ParametrosNormalizacion;

/**
 * Representa los datos generados por el pipeline de datos para M2.
 */
public class DatosPipelineM2 {
    public String rawDataPath;
    public String trainNormPath;
    public String normParamsPath;
    public ParametrosNormalizacion normParams;
    // Datos adicionales específicos para M2
    public String prediccionesM1Path; // Path al archivo con predicciones M1
    public String fundamentalesPath;  // Path al archivo con datos fundamentales
}