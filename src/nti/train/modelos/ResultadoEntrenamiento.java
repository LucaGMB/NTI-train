package nti.train.modelos;

/**
 * Representa el resultado de un entrenamiento de modelo.
 */
public class ResultadoEntrenamiento {
    public int modeloId;
    public String ticker;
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
    public String fechaInicio;
    public String fechaFin;
    public String arquitectura;
    public String funciones;
    public double learningRate;
    public int maxIterations;
    public String features;
}