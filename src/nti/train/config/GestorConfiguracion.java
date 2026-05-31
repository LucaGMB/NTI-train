package nti.train.config;

import java.io.*;
import java.net.InetAddress;
import java.util.Properties;

/**
 * Gestor de configuración para la aplicación NTI-train.
 */
public class GestorConfiguracion {
    private static final String CONFIG_FILE = "config.properties";
    private static final String DEFAULT_SERVER_URL = "https://nti-api.aguilucho.ar";

    private String hostname;
    private String deviceId;
    private String osType;
    private ConfiguracionM2 configuracionM2; // Configuración específica para M2

    public GestorConfiguracion() throws Exception {
        // Detectar hostname y crear device ID
        this.hostname = InetAddress.getLocalHost().getHostName();
        this.deviceId = this.hostname + "-" + System.currentTimeMillis();

        // Detectar sistema operativo
        String osName = System.getProperty("os.name").toLowerCase();
        if (osName.contains("win")) {
            this.osType = "windows";
        } else if (osName.contains("nix") || osName.contains("nux") || osName.contains("mac")) {
            this.osType = "linux";
        } else {
            this.osType = "unknown";
            System.out.println("[INFO] Sistema operativo no reconocido: " + osName);
        }
        
        // Inicializar configuración M2 con valores por defecto
        this.configuracionM2 = new ConfiguracionM2();
    }

    /**
     * Carga la configuración desde config.properties
     */
    public ConfiguracionAplicacion cargarConfiguracion() throws IOException {
        Properties props = new Properties();
        File configFile = new File(CONFIG_FILE);
        
        if (!configFile.exists()) {
            // Crear archivo de configuración por defecto
            System.out.println("Archivo config.properties no encontrado, creando con valores por defecto...");
            props.setProperty("server.url", DEFAULT_SERVER_URL);
            
            try (FileOutputStream out = new FileOutputStream(configFile)) {
                props.store(out, "NTI-Train Configuration");
            }
            
            System.out.println("Archivo config.properties creado. Por favor, configura la URL del servidor.");
        }
        
        try (FileInputStream in = new FileInputStream(configFile)) {
            props.load(in);
        }
        
        ConfiguracionAplicacion config = new ConfiguracionAplicacion();
        config.serverUrl = props.getProperty("server.url", DEFAULT_SERVER_URL);
        
        // Eliminar trailing slash si existe
        if (config.serverUrl.endsWith("/")) {
            config.serverUrl = config.serverUrl.substring(0, config.serverUrl.length() - 1);
        }
        
        return config;
    }

    public String getHostname() {
        return hostname;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public String getOsType() {
        return osType;
    }

    public ConfiguracionM2 getConfiguracionM2() {
        return configuracionM2;
    }
}