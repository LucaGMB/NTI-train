package nti.train.config;

/**
 * Representa la configuración específica para el entrenamiento de modelos M2.
 */
public class ConfiguracionM2 {
    private double mapeQualityTarget; // MAPE máximo para considerar un modelo M1 como "bueno"
    private int topModelsPoolSize; // Cantidad de mejores modelos M1 a considerar si no hay suficientes por MAPE
    private int minModelsForM2; // Mínimo de modelos M1 requeridos para entrenar M2
    private int retrainingPeriodDays; // Días de historia para construir dataset M2
    private int rebuildFrequencyDays; // Frecuencia de reentrenamiento en días
    private int maxFundamentalStalenessDays; // Máximo de días permitidos para fundamentales usados en producción
    private String architecture; // Arquitectura por defecto para M2 (ej. "64,32")

    public ConfiguracionM2() {
        // Valores por defecto
        this.mapeQualityTarget = 0.025;
        this.topModelsPoolSize = 10;
        this.minModelsForM2 = 5;
        this.retrainingPeriodDays = 730; // Aproximadamente 2 años
        this.rebuildFrequencyDays = 30;
        this.maxFundamentalStalenessDays = 180; // 6 meses
        this.architecture = "64,32";
    }

    // Getters
    public double getMapeQualityTarget() {
        return mapeQualityTarget;
    }

    public int getTopModelsPoolSize() {
        return topModelsPoolSize;
    }

    public int getMinModelsForM2() {
        return minModelsForM2;
    }

    public int getRetrainingPeriodDays() {
        return retrainingPeriodDays;
    }

    public int getRebuildFrequencyDays() {
        return rebuildFrequencyDays;
    }

    public int getMaxFundamentalStalenessDays() {
        return maxFundamentalStalenessDays;
    }

    public String getArchitecture() {
        return architecture;
    }

    // Setters
    public void setMapeQualityTarget(double mapeQualityTarget) {
        this.mapeQualityTarget = mapeQualityTarget;
    }

    public void setTopModelsPoolSize(int topModelsPoolSize) {
        this.topModelsPoolSize = topModelsPoolSize;
    }

    public void setMinModelsForM2(int minModelsForM2) {
        this.minModelsForM2 = minModelsForM2;
    }

    public void setRetrainingPeriodDays(int retrainingPeriodDays) {
        this.retrainingPeriodDays = retrainingPeriodDays;
    }

    public void setRebuildFrequencyDays(int rebuildFrequencyDays) {
        this.rebuildFrequencyDays = rebuildFrequencyDays;
    }

    public void setMaxFundamentalStalenessDays(int maxFundamentalStalenessDays) {
        this.maxFundamentalStalenessDays = maxFundamentalStalenessDays;
    }

    public void setArchitecture(String architecture) {
        this.architecture = architecture;
    }
}