package nti.train.entrenamiento;

/**
 * Representa la configuración específica para el entrenamiento de un modelo.
 */
public class ConfiguracionEntrenamiento {
    public int id;
    public String ticker;
    public String fechaInicio;
    public String fechaFin;
    public String arquitectura;
    public String funciones;
    public double learningRate;
    public double maxError;
    public int maxIterations;
}