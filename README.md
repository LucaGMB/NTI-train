<p align="center">
  <img src="https://raw.githubusercontent.com/FrefLabs/NTI-client/master/src/img/NTI-LOGO-FINAL.svg" width="280" alt="N.T.I. Logo">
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

N.T.I. (NeuroFref Trading Intelligence) es una plataforma que entrena redes neuronales para predecir el precio de cierre de acciones del mercado bursátil. El sistema completo tiene cuatro componentes:

- **NTI-client** - interfaz de escritorio para el usuario
- **NTI-server** - servidor REST central que coordina todo
- **NTI-gateway** - gateway Python que ejecuta los scripts de datos financieros
- **NTI-train** (este repo) - proceso de entrenamiento distribuido que corre en dispositivos disponibles

> [!IMPORTANT]
> Para una explicación completa de la arquitectura distribuida, el flujo de entrenamiento y la red neuronal, ver el [README de la organización](https://github.com/FrefLabs).

---

## NTI-train

Es un proceso que corre en segundo plano en cualquier PC disponible. Se conecta al servidor, solicita trabajo cada 30 segundos, entrena la red neuronal con los parámetros recibidos y devuelve los resultados. Múltiples instancias pueden correr en paralelo en diferentes máquinas; el servidor garantiza que cada modelo sea procesado por una sola.

---

## Ciclo de trabajo

```
Iniciar → Detectar hostname y OS → Conectar con NTI-server
    └── loop cada 30s:
          ├── GET /api/train/request-job?deviceId=...
          │     ├── Sin trabajo → esperar
          │     └── Con trabajo →
          │           ├── 1. Pipeline de datos (scripts Python)
          │           ├── 2. Construir MLP con Neuroph
          │           ├── 3. Entrenar con Backpropagation
          │           ├── 4. Evaluar con test set
          │           └── 5. POST /api/train/submit-result
          └── repetir
```

---

## Pipeline de datos

Antes de construir la red, se ejecutan dos scripts Python compilados a binario que deben estar en el directorio de trabajo:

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

## Red neuronal

**Tipo:** Perceptrón Multicapa (MLP) - biblioteca Neuroph 2.98  
**Entradas:** 19 neuronas (una por feature)  
**Salida:** 1 neurona con activación **lineal** (regresión de valor continuo)  
**Algoritmo:** Backpropagation en modo batch

### Arquitectura configurable

La arquitectura de capas ocultas se define desde el servidor como una cadena de enteros:

```
"32,16"  →  [19] → [32] → [16] → [1]
"12,8,5" →  [19] → [12] → [8]  → [5] → [1]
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
[2025-11-09 21:15:00] Iteración: 50  | Error: 0.045123 | Mejora: 15.32%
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

**Requisitos:** JDK 8, Apache Ant, binarios `generate_dataset` y `normalize_dataset` en el directorio de trabajo, NTI-server corriendo y accesible.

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
│   └── NTITrain.java           # Lógica completa de entrenamiento
├── lib/
│   ├── neuroph-core-2.98.jar   # MLP + Backpropagation
│   ├── visrec-api-1.0.0.jar
│   ├── commons-lang3-3.19.0.jar
│   ├── json-simple-1.1.1.jar
│   ├── opencsv-5.9.jar
│   └── slf4j-api-1.7.5.jar
├── generate_dataset.py         # Fuente del binario de generación de datos
├── normalize_dataset.py        # Fuente del binario de normalización
├── config.properties           # Generado al primer arranque
├── models/                     # Modelos .nnet guardados localmente
└── build.xml
```

---

## Equipo - Fref Labs

Desarrollado por Federico Battistello, Luca Guarna, Nicolás Pereira, Franco Perfetti y Juan Sirota  
