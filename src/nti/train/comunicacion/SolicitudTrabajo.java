package nti.train.comunicacion;

/**
 * Representa una solicitud de trabajo al servidor.
 */
public class SolicitudTrabajo {
    private String deviceId;

    public SolicitudTrabajo(String deviceId) {
        this.deviceId = deviceId;
    }

    public String getDeviceId() {
        return deviceId;
    }
}