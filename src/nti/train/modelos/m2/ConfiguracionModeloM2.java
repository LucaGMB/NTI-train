package nti.train.modelos.m2;

/**
 * Representa la configuración específica para el entrenamiento de un modelo M2.
 */
public class ConfiguracionModeloM2 {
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