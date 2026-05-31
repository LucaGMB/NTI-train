<p align="center">
<img src="https://raw.githubusercontent.com/FrefLabs/NTI-client/master/src/img/IconoAplicativo.png" width="120" alt="N.T.I. Icono">
</p>

<h2 align="center">NTI-train</h2>
<p align="center">Cliente de entrenamiento distribuido - NeuroFref Trading Intelligence</p>

<p align="center">
<img src="https://img.shields.io/badge/Java-8-orange?style=flat-square&logo=java">
<img src="https://img.shields.io/badge/Neuroph-2.98-8A2BE2?style=flat-square">
<img src="https://img.shields.io/badge/Estado-Finalizado-2e7d32?style=flat-square">
</p>

---

## El sistema

N.T.I. (NeuroFref Trading Intelligence) es una plataforma que entrena redes neuronales para predecir el precio de cierre de acciones del mercado bursátil. El sistema completo tiene cinco componentes:

- **NTI-client** - interfaz de escritorio para el usuario
- **NTI-server** - servidor REST central que coordina todo
- **NTI-gateway** - gateway Python que ejecuta los scripts de datos financieros
- **NTI-train** (este repo) - proceso de entrenamiento distribuido que corre en dispositivos disponibles
- **NTI-node** - nodo de red que participa en la infraestructura del sistema

> [!IMPORTANT]
> Para una explicación completa de la arquitectura distribuida, el flujo de entrenamiento y la red neuronal, ver el [README de la organización](https://github.com/FrefLabs).

---

## NTI-train

Es un proceso que corre en segundo plano en cualquier PC disponible. Se conecta al servidor, solicita trabajo cada 30 segundos, entrena la red neuronal con los parámetros recibidos y devuelve los resultados. Soporta dos modelos: **M1** (MLP con indicadores técnicos) y **M2** (red de refinamiento que combina predicciones M1 con datos fundamentales). Múltiples instancias pueden correr en paralelo en diferentes máquinas; el servidor garantiza que cada modelo sea procesado por una sola.

---

## Ciclo de trabajo

```
Iniciar → Detectar hostname y OS → Conectar con NTI-server
└── loop cada 30s:
    ├── GET /api/train/request-job?deviceId=...
    │   ├── Sin trabajo → esperar
    │   └── Con trabajo →
    │       ├── ¿M1 o M2?
    │       │   ├── M1 → Pipeline M1 → Entrenar MLP → Evaluar → Enviar resultado
    │       │   └── M2 → Pipeline M2 → Entrenar refinamiento → Evaluar → Enviar resultado
    │       └── POST /api/train/submit-result
    └── repetir
```

---

## Pipeline de datos M1

Antes de construir la red M1, se ejecutan dos scripts Python compilados a binario que deben estar en el directorio de trabajo:

**Paso 1 - `generate_dataset`**
Descarga datos históricos del ticker desde Yahoo Finance y genera un CSV con 19 features técnicos por fila:

```
FECHA, OPEN_HOY, HIGH_AYER, LOW_AYER, CLOSE_AYER, VOLUME_AYER,
GAP_APERTURA, RANGO_AYER, CLOSE_POSITION_AYER, VOLUMEN_RATIO,
ATR_14, RSI_14, SMA_5, SMA_20, SMA_50, EMA_12, EMA_26,
DIA_SEMANA, CLOSE_HOY
```

**Paso 2 - `normalize_dataset`**
Aplica normalización min-max a todas las columnas dentro del rango de fechas configurado. Guarda los parámetros en un `.json` (mínimo y máximo de `open_hoy`) necesarios para desnormalizar las predicciones al evaluar.

El dataset resultante se divide en **70% entrenamiento / 30% test**.

Los binarios se llaman según el sistema operativo detectado en el arranque:
- Windows: `generate_dataset.exe`, `normalize_dataset.exe`
- Linux/macOS: `./generate_dataset`, `./normalize_dataset`

---

## Pipeline de datos M2

El modelo M2 es una **red de refinamiento** que combina las predicciones del modelo M1 con datos fundamentales financieros. Su pipeline consta de tres pasos ejecutados por `GestorPipelineDatosM2`:

**Paso 1 - `generate_fundamentals_dataset`**
Obtiene datos fundamentales del ticker (PER, EV/EBITDA, etc.) y genera un CSV con los ratios financieros.

**Paso 2 - `generate_dataset_m2`**
Combina las predicciones del modelo M1 con los datos fundamentales del paso anterior, generando un dataset que incluye tanto las señales técnicas como los fundamentos.

**Paso 3 - `normalize_dataset_m2`**
Aplica normalización min-max al dataset M2 combinado y guarda los parámetros de normalización para la desnormalización posterior.

Flujo completo:

```
generate_fundamentals_dataset.py → generate_dataset_m2.py → normalize_dataset_m2.py → entrenar → evaluar
```

---

## Red neuronal

### M1 - Perceptrón Multicapa

**Tipo:** Perceptrón Multicapa (MLP) - biblioteca Neuroph 2.98
**Entradas:** 19 neuronas (una por feature técnico)
**Salida:** 1 neurona con activación **lineal** (regresión de valor continuo)
**Algoritmo:** Backpropagation en modo batch

### M2 - Red de refinamiento

**Tipo:** Perceptrón Multicapa (MLP) - biblioteca Neuroph 2.98
**Entradas:** predicciones M1 + datos fundamentales
**Salida:** 1 neurona con activación **lineal** (precio refinado)
**Algoritmo:** Backpropagation en modo batch

El modelo M2 recibe como entrada las predicciones generadas por M1 junto con los datos fundamentales financieros, y aprende a corregir y refinar la predicción original, mejorando la precisión final.

### Arquitectura configurable

La arquitectura de capas ocultas se define desde el servidor como una cadena de enteros (aplica a ambos modelos):

```
"32,16" → [inputs] → [32] → [16] → [1]
"12,8,5" → [inputs] → [12] → [8] → [5] → [1]
```

### Funciones de activación disponibles

| Función | Descripción |
|---|---|
| `SIGMOID` | Salida entre 0 y 1 |
| `TANH` | Salida entre -1 y 1 |
| `LINEAR` | Sin no-linealidad |
| `RAMP` | Lineal con saturación |
| `STEP` | Escalón binario |

La capa de salida siempre usa `LINEAR`, independientemente de lo configurado.

### Detención del entrenamiento

El entrenamiento se detiene cuando se cumple cualquiera de estas condiciones:
1. El error total de la red cae por debajo de `maxError`
2. Se alcanza el límite de `maxIterations`
3. El error no mejora más de `0.00001` durante 20 iteraciones consecutivas (convergencia)

El progreso se muestra por consola cada 50 iteraciones:
```
[2025-11-09 21:15:00] Iteración: 50 | Error: 0.045123 | Mejora: 15.32%
[2025-11-09 21:15:03] Iteración: 100 | Error: 0.038456 | Mejora: 14.78%
```

---

## Métricas calculadas

Una vez entrenado, el modelo se evalúa contra el test set con los valores desnormalizados a dólares reales:

| Métrica | Descripción |
|---|---|
| MSE | Error cuadrático medio |
| RMSE | Raíz del MSE |
| MAE | Error absoluto medio (en dólares) |
| MAPE | Error porcentual medio absoluto |
| R² | Coeficiente de determinación |
| Precisión | `(100 - MAPE) / 100` |
| Max/Min Error | Peor y mejor predicción individual del test set |
| Percentil 90 | Error por debajo del cual cae el 90% de las predicciones |

---

## Configuración

Al ejecutar por primera vez se crea `config.properties` con valores por defecto:

```properties
server.url=https://nti-api.aguilucho.ar
```

Editar este archivo para apuntar a la instancia de NTI-server correspondiente.

---

## Compilar y ejecutar

**Requisitos:** JDK 8, Apache Ant, scripts Python compilados en el directorio de trabajo, NTI-server corriendo y accesible.

```bash
ant compile
ant run
```

```
[2025-11-09 21:13:00] NTI-TRAIN: SISTEMA DE ENTRENAMIENTO DISTRIBUIDO
[2025-11-09 21:13:00] Dispositivo: DESKTOP-ABC
[2025-11-09 21:13:00] Servidor: https://nti-api.aguilucho.ar
[2025-11-09 21:13:00] Polling cada: 30 segundos
[2025-11-09 21:13:02] Conexión con servidor establecida correctamente
[2025-11-09 21:13:02] Esperando trabajos...
```

---

## Estructura del proyecto

```
NTI-train/
├── src/nti/train/
│   ├── NTITrain.java                  # Punto de entrada principal
│   ├── comunicacion/
│   │   ├── ClienteServidor.java       # Comunicación HTTP con el servidor
│   │   ├── HeartbeatThread.java       # Thread de heartbeat
│   │   ├── RespuestaTrabajo.java      # Respuesta de trabajo del servidor
│   │   └── SolicitudTrabajo.java      # Solicitud de trabajo al servidor
│   ├── config/
│   │   ├── GestorConfiguracion.java   # Gestor de configuración
│   │   ├── ConfiguracionAplicacion.java
│   │   └── ConfiguracionM2.java       # Configuración del modelo M2
│   ├── entrenamiento/
│   │   ├── EntrenadorModelo.java      # Entrenamiento del modelo M1 (MLP)
│   │   ├── EvaluadorModelo.java       # Evaluación y métricas M1
│   │   └── ConfiguracionEntrenamiento.java
│   ├── modelos/
│   │   ├── ConfiguracionModelo.java
│   │   ├── DatosPipeline.java
│   │   ├── ParametrosNormalizacion.java
│   │   ├── ResultadoEntrenamiento.java
│   │   └── m2/
│   │       ├── ConfiguracionModeloM2.java
│   │       ├── DatosPipelineM2.java
│   │       └── ResultadoEntrenamientoM2.java
│   ├── pipeline/
│   │   └── GestorPipelineDatos.java   # Ejecuta scripts Python para M1
│   ├── servicios/m2/
│   │   ├── EntrenadorModeloM2.java    # Entrenamiento de la red de refinamiento M2
│   │   ├── EvaluadorModeloM2.java     # Evaluación y métricas M2
│   │   └── GestorPipelineDatosM2.java # Pipeline de scripts Python para M2
│   └── utilidades/
│       ├── UtilidadesArchivos.java
│       ├── UtilidadesNormalizacion.java
│       └── UtilidadesSistema.java
├── scripts/
│   ├── generate_company_data_table.py
│   ├── generate_company_table.py
│   ├── generate_history_table.py
│   ├── generate_stock_data_table.py
│   ├── generate_stock_table.py
│   ├── generate_stock_value.py
│   ├── generate_fundamentals_dataset.py  # Datos fundamentales para M2
│   ├── generate_dataset_m2.py            # Combina predicciones M1 + fundamentos
│   └── normalize_dataset_m2.py           # Normalización del dataset M2
├── generate_dataset.py                # Fuente del binario de generación de datos M1
├── normalize_dataset.py               # Fuente del binario de normalización M1
├── lib/                               # Dependencias (Neuroph, OpenCSV, etc.)
└── build.xml
```

---

## Equipo - Fref Labs

Desarrollado por Federico Battistello, Luca Guarna, Nicolás Pereira, Franco Perfetti y Juan Sirota
