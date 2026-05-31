package nti.train.entrenamiento;

import nti.train.modelos.ConfiguracionModelo;
import nti.train.modelos.DatosPipeline;
import nti.train.modelos.ResultadoEntrenamiento;
import nti.train.utilidades.UtilidadesNormalizacion;
import org.neuroph.core.data.DataSet;
import org.neuroph.core.data.DataSetRow;
import org.neuroph.core.Layer;
import org.neuroph.core.Neuron;
import org.neuroph.nnet.MultiLayerPerceptron;
import org.neuroph.nnet.learning.BackPropagation;
import org.neuroph.core.transfer.*;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * Clase encargada de entrenar los modelos de NTI.
 */
public class EntrenadorModelo {
    private static final String MODELS_DIR = "models/";
    private String deviceId;

    public EntrenadorModelo(String deviceId) {
        this.deviceId = deviceId;
    }

    /**
     * Entrena el modelo con Neuroph
     */
    public ResultadoEntrenamiento entrenarModelo(ConfiguracionModelo config, DatosPipeline pipeline) throws Exception {
        System.out.println("");
        System.out.println("==========================================");
        System.out.println("INICIANDO ENTRENAMIENTO - MODELO #" + config.id);
        System.out.println("==========================================");
        System.out.println("Ticker: " + config.ticker);
        System.out.println("Arquitectura: " + config.arquitectura);
        System.out.println("Funciones: " + config.funciones);
        System.out.println("Learning Rate: " + config.learningRate);
        System.out.println("Max Error: " + config.maxError);
        System.out.println("Max Iterations: " + config.maxIterations);
        System.out.println("");

        ResultadoEntrenamiento resultado = new ResultadoEntrenamiento();
        resultado.modeloId = config.id;
        resultado.ticker = config.ticker;
        resultado.dispositivo = deviceId;
        resultado.fechaInicio = config.fechaInicio;
        resultado.fechaFin = config.fechaFin;
        resultado.arquitectura = config.arquitectura;
        resultado.funciones = config.funciones;
        resultado.learningRate = config.learningRate;
        resultado.maxIterations = config.maxIterations;
        resultado.features = config.features != null ? config.features : "";

        System.out.println("Cargando dataset de entrenamiento...");
        
        // Calcular número de inputs leyendo el archivo
        int inputsCount = calcularInputs(pipeline.trainNormPath);
        System.out.println("Inputs detectados en dataset: " + inputsCount);
        
        DataSet fullDataset = DataSet.createFromFile(pipeline.trainNormPath, inputsCount, 1, ",");
        DataSet[] split = fullDataset.split(0.7, 0.3);
        DataSet trainingSet = split[0];
        DataSet testSet = split[1];
        System.out.println("Dataset cargado: " + trainingSet.size() + " train, " + testSet.size() + " test");

        // Parsear arquitectura
        String[] capasStr = config.arquitectura.replace(" ", "").split("[,-]");
        int[] capas = new int[capasStr.length + 2];
        capas[0] = inputsCount; // Entradas dinámicas dinámicas
        for (int i = 0; i < capasStr.length; i++) {
            try {
                capas[i + 1] = Integer.parseInt(capasStr[i].trim());
            } catch (NumberFormatException e) {
                System.out.println("ERROR: No se puede parsear arquitectura: " + capasStr[i]);
                throw new Exception("Arquitectura inválida: " + config.arquitectura);
            }
        }
        capas[capas.length - 1] = 1; // Salida

        System.out.println("Capas de la red: " + Arrays.toString(capas));

        // Crear red neuronal
        MultiLayerPerceptron neuralNet = new MultiLayerPerceptron(org.neuroph.util.TransferFunctionType.SIGMOID, capas);

        // Asignar funciones de activación
        String[] funcionesArray = config.funciones.split(",");

        for (int i = 1; i < neuralNet.getLayersCount() - 1; i++) {
            Layer capa = neuralNet.getLayerAt(i);
            String funcion = i - 1 < funcionesArray.length ? 
                            funcionesArray[i - 1].trim().toUpperCase() : "SIGMOID";

            System.out.println("Asignando función " + funcion + " a capa oculta " + i);

            for (Neuron neuron : capa.getNeurons()) {
                setTransferFunction(neuron, funcion);
            }
        }

        // Configurar capa de salida (lineal para regresión)
        Layer outputLayer = neuralNet.getLayerAt(neuralNet.getLayersCount() - 1);
        for (Neuron neuron : outputLayer.getNeurons()) {
            neuron.setTransferFunction(new Linear());
        }

        // Configurar regla de aprendizaje
        BackPropagation learningRule = new BackPropagation();
        learningRule.setLearningRate(config.learningRate);
        learningRule.setMaxError(config.maxError);
        learningRule.setMaxIterations(config.maxIterations);
        learningRule.setBatchMode(true);

        neuralNet.setLearningRule(learningRule);

        System.out.println("Iniciando entrenamiento...");
        long startTime = System.currentTimeMillis();

        // Listener para monitorear progreso
        final int[] iteracionesSinMejora = {0};
        final double[] errorAnterior = {Double.MAX_VALUE};

        learningRule.addListener(event -> {
            BackPropagation bp = (BackPropagation) event.getSource();
            int iteracionActual = bp.getCurrentIteration();

            if (iteracionActual % 50 == 0) {
                double errorActual = bp.getTotalNetworkError();
                System.out.println("Iteración: " + iteracionActual + 
                    " | Error: " + String.format("%.6f", errorActual) +
                    " | Mejora: " + String.format("%.2f%%", 
                    ((errorAnterior[0] - errorActual) / errorAnterior[0]) * 100));

                // Detección de convergencia
                if (Math.abs(errorAnterior[0] - errorActual) < 0.00001) {
                    iteracionesSinMejora[0]++;
                    if (iteracionesSinMejora[0] > 20) {
                        System.out.println("Convergencia alcanzada: sin mejora significativa en 20 iteraciones");
                        bp.pause();
                    }
                } else {
                    iteracionesSinMejora[0] = 0;
                }

                errorAnterior[0] = errorActual;
            }
        });

        try {
            neuralNet.learn(trainingSet);
        } catch (Exception e) {
            System.out.println("Entrenamiento completado: " + e.getMessage());
        }

        long endTime = System.currentTimeMillis();

        resultado.tiempoSegundos = (endTime - startTime) / 1000.0;
        resultado.iteracionesRealizadas = learningRule.getCurrentIteration();
        resultado.errorFinal = learningRule.getTotalNetworkError();

        System.out.println("Entrenamiento completado en " + resultado.tiempoSegundos + " segundos");
        System.out.println("Iteraciones realizadas: " + resultado.iteracionesRealizadas);

        // Evaluar modelo
        System.out.println("Evaluando modelo...");
        EvaluadorModelo evaluador = new EvaluadorModelo();
        evaluador.evaluarModelo(neuralNet, testSet, resultado, pipeline.normParams);

        // Guardar modelo localmente
        SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMdd_HHmmss");
        String timestamp = sdf.format(new Date());
        resultado.nombreArchivo = "model_" + config.id + "_" + timestamp + ".nnet";
        resultado.rutaCompleta = new File(MODELS_DIR + resultado.nombreArchivo).getAbsolutePath();
        neuralNet.save(resultado.rutaCompleta);
        System.out.println("Modelo guardado localmente: " + resultado.rutaCompleta);

        return resultado;
    }

    /**
     * Asigna función de transferencia a una neurona
     */
    private void setTransferFunction(Neuron neuron, String funcion) {
        switch (funcion) {
            case "RAMP":
                neuron.setTransferFunction(new Ramp());
                break;
            case "TANH":
                neuron.setTransferFunction(new Tanh());
                break;
            case "SIGMOID":
                neuron.setTransferFunction(new Sigmoid());
                break;
            case "LINEAR":
                neuron.setTransferFunction(new Linear());
                break;
            case "STEP":
                neuron.setTransferFunction(new Step());
                break;
            default:
                neuron.setTransferFunction(new Tanh());
        }
    }

    /**
     * Calcula el número de inputs basándose en las columnas del CSV
     * (Total columnas - 1 salida)
     */
    private int calcularInputs(String filePath) throws Exception {
        try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.FileReader(filePath))) {
            String line = br.readLine();
            if (line != null) {
                // Contar separadores (comas) + 1 para tener total columnas
                // Restar 1 porque la última es la salida
                return line.split(",").length - 1;
            }
        }
        return 19; // Fallback por defecto
    }
}