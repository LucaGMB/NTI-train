package nti.train.comunicacion;

import org.json.simple.JSONObject;

/**
 * Representa una respuesta de trabajo del servidor.
 */
public class RespuestaTrabajo {
    private boolean available;
    private JSONObject jobData;
    private String qapid;

    public RespuestaTrabajo(boolean available, JSONObject jobData, String qapid) {
        this.available = available;
        this.jobData = jobData;
        this.qapid = qapid;
    }

    public boolean isAvailable() {
        return available;
    }

    public JSONObject getJobData() {
        return jobData;
    }

    public String getQapid() {
        return qapid;
    }
}