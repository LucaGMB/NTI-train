package nti.train.comunicacion;

import nti.train.utilidades.UtilidadesSistema;

/**
 * Thread que envía heartbeats periódicos al servidor durante el entrenamiento.
 */
public class HeartbeatThread extends Thread {
    private String qapid;
    private String deviceId;
    private ClienteServidor cliente;
    private volatile boolean running = true;
    private static final long HEARTBEAT_INTERVAL = 60000; // 60 segundos

    public HeartbeatThread(String qapid, String deviceId, ClienteServidor cliente) {
        this.qapid = qapid;
        this.deviceId = deviceId;
        this.cliente = cliente;
        this.setDaemon(true); // Thread daemon para que no impida el cierre del programa
    }

    @Override
    public void run() {
        while (running) {
            try {
                Thread.sleep(HEARTBEAT_INTERVAL);
                
                if (!running) break;
                
                boolean success = cliente.enviarHeartbeat(qapid, deviceId);
                
                if (!success) {
                    UtilidadesSistema.log("ADVERTENCIA: Heartbeat rechazado - el trabajo puede haber sido reasignado");
                    // El trabajo fue reasignado, detener el entrenamiento
                    running = false;
                }
            } catch (InterruptedException e) {
                // Thread interrumpido, salir
                break;
            } catch (Exception e) {
                UtilidadesSistema.log("Error enviando heartbeat: " + e.getMessage());
                // Continuar intentando
            }
        }
    }

    public void detener() {
        running = false;
        this.interrupt();
    }

    public boolean isRunning() {
        return running;
    }
}
