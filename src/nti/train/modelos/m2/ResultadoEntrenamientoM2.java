package nti.train.modelos.m2;

/**
 * Representa el resultado del entrenamiento de un modelo M2.
 */
public class ResultadoEntrenamientoM2 {
    public int modeloId;
    public double mse;
    public double rmse;
    public double mae;
    public double r2;
    public double mape;
    public double maxError;
    public double minError;
    public double percentil90;
    public double tiempoSegundos;
    public int iteracionesRealizadas;
    public double errorFinal;
    public String dispositivo;
    public String nombreArchivo;
    public String rutaCompleta;
    public double precision;
    // Campos adicionales específicos para M2
    public String tipo = "M2"; // Identificador del tipo de modelo
}