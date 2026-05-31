package nti.train.entrenamiento;

import nti.train.modelos.ParametrosNormalizacion;
import nti.train.modelos.ResultadoEntrenamiento;
import nti.train.utilidades.UtilidadesArchivos;
import nti.train.utilidades.UtilidadesNormalizacion;
import org.neuroph.core.data.DataSet;
import org.neuroph.core.data.DataSetRow;
import org.neuroph.nnet.MultiLayerPerceptron;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.*;

/**
 * Clase encargada de evaluar los modelos entrenados.
 */
public class EvaluadorModelo {

    private static final String MODELS_DIR = "models/";

    /**
     * Evalúa el modelo y calcula métricas
     */
    public void evaluarModelo(MultiLayerPerceptron neuralNet, DataSet testSet,
                              ResultadoEntrenamiento resultado, ParametrosNormalizacion normParams) {
        double sumSquaredError = 0;
        double sumAbsoluteError = 0;
        double sumActual = 0;
        double sumPercentageError = 0;
        double maxError = 0;
        double minError = Double.MAX_VALUE;
        List<Double> errors = new ArrayList<>();

        int n = testSet.size();

        for (DataSetRow row : testSet.getRows()) {
            neuralNet.setInput(row.getInput());
            neuralNet.calculate();

            double actualNorm = row.getDesiredOutput()[0];
            double predictedNorm = neuralNet.getOutput()[0];

            // Desnormalizar para cálculos de error reales
            // Nota: Usamos openHoyMin/Max como referencia general de escala de precios
            double actual = UtilidadesNormalizacion.desnormalizar(actualNorm, normParams.openHoyMin, normParams.openHoyMax);
            double predicted = UtilidadesNormalizacion.desnormalizar(predictedNorm, normParams.openHoyMin, normParams.openHoyMax);

            double error = actual - predicted;
            double absError = Math.abs(error);

            sumSquaredError += error * error;
            sumAbsoluteError += absError;
            sumActual += actual;
            sumPercentageError += Math.abs(actual) > 0 ? (absError / Math.abs(actual)) * 100 : 0;
            errors.add(absError);

            if (absError > maxError) maxError = absError;
            if (absError < minError) minError = absError;
        }

        resultado.mse = sumSquaredError / n;
        resultado.rmse = Math.sqrt(resultado.mse);
        resultado.mae = sumAbsoluteError / n;
        resultado.mape = sumPercentageError / n;
        resultado.maxError = maxError;
        resultado.minError = minError;

        double meanActual = sumActual / n;
        double totalSumSquares = 0;

        for (DataSetRow row : testSet.getRows()) {
            double actualNorm = row.getDesiredOutput()[0];
            double actual = UtilidadesNormalizacion.desnormalizar(actualNorm, normParams.openHoyMin, normParams.openHoyMax);
            totalSumSquares += Math.pow(actual - meanActual, 2);
        }

        resultado.r2 = totalSumSquares > 0 ? 1.0 - (sumSquaredError / totalSumSquares) : 0;

        Collections.sort(errors);
        int p90Index = (int) (n * 0.90);
        resultado.percentil90 = p90Index < errors.size() ? errors.get(p90Index) : 0;

        resultado.precision = (100.0 - resultado.mape) / 100.0;

        System.out.println("Métricas del modelo:");
        System.out.println("  MSE: " + String.format("%.6f", resultado.mse));
        System.out.println("  RMSE: " + String.format("%.6f", resultado.rmse));
        System.out.println("  MAE: " + String.format("%.6f", resultado.mae));
        System.out.println("  R²: " + String.format("%.4f", resultado.r2));
        System.out.println("  MAPE: " + String.format("%.2f%%", resultado.mape));
        System.out.println("  Precisión: " + String.format("%.4f", resultado.precision));
    }
}