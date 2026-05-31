package nti.train.modelos;

import nti.train.modelos.ParametrosNormalizacion;

/**
 * Representa los datos generados por el pipeline de datos.
 */
public class DatosPipeline {
    public String rawDataPath;
    public String trainNormPath;
    public String normParamsPath;
    public ParametrosNormalizacion normParams;
}