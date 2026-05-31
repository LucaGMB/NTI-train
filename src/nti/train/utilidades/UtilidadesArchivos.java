package nti.train.utilidades;

import java.io.File;
import java.util.Arrays;

/**
 * Utilidades para operaciones de archivos.
 */
public class UtilidadesArchivos {

    /**
     * Busca el archivo de datos M2 para el modelo especificado
     */
    public static String encontrarArchivoDatosM2(int modeloId) {
        try {
            File directorioModelos = new File("models/");
            File[] archivos = directorioModelos.listFiles((dir, name) ->
                name.startsWith("datos_M2_modelo_" + modeloId) && name.endsWith(".csv"));

            if (archivos != null && archivos.length > 0) {
                // Tomar el archivo más reciente
                File archivoMasReciente = Arrays.stream(archivos)
                    .max(java.util.Comparator.comparingLong(File::lastModified))
                    .orElse(null);

                if (archivoMasReciente != null) {
                    return archivoMasReciente.getAbsolutePath();
                }
            }
        } catch (Exception e) {
            System.out.println("Error buscando archivo de datos M2: " + e.getMessage());
        }

        return null;
    }
}