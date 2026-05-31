package nti.train.modelos;

/**
 * Representa la configuración de un modelo de entrenamiento.
 */
public class ConfiguracionModelo {
    public int id;
    public String ticker;
    public String fechaInicio;
    public String fechaFin;
    public String arquitectura;
    public String funciones;
    public double learningRate;
    public double maxError;
    public int maxIterations;
    public String features;
}