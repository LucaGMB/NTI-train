package nti.train.utilidades;

import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * Utilidades para operaciones del sistema.
 */
public class UtilidadesSistema {

    /**
     * Log con timestamp
     */
    public static void log(String mensaje) {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        String timestamp = sdf.format(new Date());
        System.out.println("[" + timestamp + "] " + mensaje);
    }
}