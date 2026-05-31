import pandas as pd
import numpy as np
import json
from sklearn.preprocessing import MinMaxScaler, StandardScaler
import sys
from datetime import datetime

def normalize_dataset(input_file, output_file, save_params=None, load_params=None, start_date=None, end_date=None):
    """
    Normaliza el dataset generado por generate_dataset.py.
    
    Args:
        input_file: Ruta del CSV sin normalizar
        output_file: Ruta del CSV normalizado de salida
        save_params: Ruta para guardar parámetros de normalización (opcional)
        load_params: Ruta para cargar parámetros existentes (opcional)
        start_date: Fecha de inicio para filtrar datos (formato: AAAA-MM-DD)
        end_date: Fecha de fin para filtrar datos (formato: AAAA-MM-DD)
    
    Normalization Strategy:
        - Min-Max (0-1): Características de precio y técnicas
        - Z-Score: Características de volumen (pueden tener outliers extremos)
    """
    
    print(f"[NORMALIZE] Leyendo dataset desde: {input_file}")

    try:
        # Cargar dataset
        df = pd.read_csv(input_file)
        print(f"[NORMALIZE] Dataset cargado: {len(df)} filas")

        # Convertir columna de fecha y eliminar zona horaria
        df['fecha'] = pd.to_datetime(df['fecha'], utc=True).dt.tz_localize(None)

        # ====== FILTRADO OPCIONAL POR RANGO DE FECHAS ======
        if start_date and end_date:
            start = pd.to_datetime(start_date)
            end = pd.to_datetime(end_date)
            df = df[(df['fecha'] >= start) & (df['fecha'] <= end)]
            print(f"[NORMALIZE] Filtrado por fechas: {start.date()} a {end.date()} - {len(df)} filas")
        else:
            print("[NORMALIZE] Sin filtro de fechas (usando todo el dataset)")

        # ====== CREACIÓN DE CARACTERÍSTICAS TEMPORALES ======
        df['año'] = df['fecha'].dt.year
        df['dia_año'] = df['fecha'].dt.dayofyear  # 1-366

        # ====== DEFINICIÓN DE COLUMNAS A NORMALIZAR ======
        # Listas maestras de columnas posibles
        possible_minmax_columns = [
            'open_hoy', 'high_ayer', 'low_ayer', 'close_ayer', 'gap_apertura',
            'rango_ayer', 'close_position_ayer', 'ATR_14', 'RSI_14', 'SMA_5',
            'SMA_20', 'SMA_50', 'EMA_12', 'EMA_26', 'dia_semana'
        ]
        
        possible_zscore_columns = ['volume_ayer', 'volumen_ratio']
        
        # Filtrar solo las columnas que existen en el dataset
        minmax_columns = [col for col in possible_minmax_columns if col in df.columns]
        zscore_columns = [col for col in possible_zscore_columns if col in df.columns]
        
        print(f"[NORMALIZE] Columnas MinMax detectadas: {minmax_columns}")
        print(f"[NORMALIZE] Columnas ZScore detectadas: {zscore_columns}")
        
        normalization_info = {}

        # ====== MODO 1: CARGAR PARÁMETROS EXISTENTES ======
        if load_params:
            print(f"[NORMALIZE] Cargando parámetros desde: {load_params}")
            with open(load_params, 'r') as f:
                normalization_info = json.load(f)

            # Normalizar año con parámetros cargados
            año_min = normalization_info['año']['min']
            año_max = normalization_info['año']['max']
            df['año'] = (df['año'] - año_min) / (año_max - año_min) if año_max > año_min else 0
            
            # Normalizar día del año (siempre 1-366)
            df['dia_año'] = df['dia_año'] / 366.0

            # Aplicar Min-Max con parámetros cargados
            for col in minmax_columns:
                if col in normalization_info['minmax']:
                    col_min = normalization_info['minmax'][col]['min']
                    col_max = normalization_info['minmax'][col]['max']
                    df[col] = (df[col] - col_min) / (col_max - col_min) if col_max > col_min else 0
                else:
                    print(f"[WARNING] No hay parámetros guardados para {col}, se usará 0")
                    df[col] = 0

            # Aplicar Z-Score con parámetros cargados
            for col in zscore_columns:
                if col in normalization_info['zscore']:
                    mean = normalization_info['zscore'][col]['mean']
                    std = normalization_info['zscore'][col]['std']
                    df[col] = (df[col] - mean) / std if std > 0 else 0
                else:
                    print(f"[WARNING] No hay parámetros guardados para {col}, se usará 0")
                    df[col] = 0

        # ====== MODO 2: CALCULAR Y GUARDAR NUEVOS PARÁMETROS ======
        else:
            print("[NORMALIZE] Calculando nuevos parámetros de normalización...")
            
            # Normalizar año
            año_min = df['año'].min()
            año_max = df['año'].max()
            df['año'] = (df['año'] - año_min) / (año_max - año_min)
            normalization_info['año'] = {'min': float(año_min), 'max': float(año_max)}
            
            # Normalizar día del año
            df['dia_año'] = df['dia_año'] / 366.0

            # Min-Max Scaling para características de precio
            if minmax_columns:
                minmax_scaler = MinMaxScaler((0, 1))
                df[minmax_columns] = minmax_scaler.fit_transform(df[minmax_columns])
                normalization_info['minmax'] = {
                    col: {'min': float(minmax_scaler.data_min_[i]), 'max': float(minmax_scaler.data_max_[i])}
                    for i, col in enumerate(minmax_columns)
                }
            else:
                normalization_info['minmax'] = {}

            # Z-Score normalization para características de volumen
            if zscore_columns:
                zscore_scaler = StandardScaler()
                df[zscore_columns] = zscore_scaler.fit_transform(df[zscore_columns])
                normalization_info['zscore'] = {
                    col: {'mean': float(zscore_scaler.mean_[i]), 'std': float(zscore_scaler.scale_[i])}
                    for i, col in enumerate(zscore_columns)
                }
            else:
                normalization_info['zscore'] = {}

            # Guardar parámetros si se especificó
            if save_params:
                with open(save_params, 'w') as f:
                    json.dump(normalization_info, f, indent=4)
                print(f"[NORMALIZE] Parámetros guardados en: {save_params}")

        # ====== PREPARACIÓN FINAL DEL DATASET ======
        df = df.drop('fecha', axis=1)
        
        # Construir lista final de columnas dinámicamente
        # Orden: temporales + minmax + zscore + target
        columnas_finales = ['año', 'dia_año'] + minmax_columns + zscore_columns + ['close_hoy']
        
        # Verificar que todas existan
        columnas_finales = [c for c in columnas_finales if c in df.columns]
        
        df = df[columnas_finales]

        # Guardar CSV normalizado sin headers (formato esperado por el modelo)
        df.to_csv(output_file, index=False, header=False)
        print(f"[NORMALIZE] Dataset normalizado guardado en: {output_file}")
        print(f"[NORMALIZE] Filas: {len(df)}, Columnas: {len(df.columns)}")
        print("[SUCCESS]")

    except Exception as e:
        print(f"[ERROR] {str(e)}")
        import traceback
        traceback.print_exc()
        sys.exit(1)

if __name__ == "__main__":
    if len(sys.argv) < 3:
        print("Uso:")
        print("  python normalize_dataset.py <input_file> <output_file> [--save_params file.json | --load_params file.json] [--start_date AAAA-MM-DD --end_date AAAA-MM-DD]")
        print("\nEjemplos:")
        print("  # Normalizar y guardar parámetros (para train):")
        print("  python normalize_dataset.py dataset.csv train_normalized.csv --save_params norm_params.json --start_date 2020-01-01 --end_date 2023-12-31")
        print("\n  # Normalizar con parámetros existentes (para test):")
        print("  python normalize_dataset.py dataset.csv test_normalized.csv --load_params norm_params.json --start_date 2024-01-01 --end_date 2024-12-31")
        sys.exit(1)

    # Parsear argumentos
    input_file = sys.argv[1]
    output_file = sys.argv[2]
    save_params = None
    load_params = None
    start_date = None
    end_date = None

    if '--save_params' in sys.argv:
        save_params = sys.argv[sys.argv.index('--save_params') + 1]
    if '--load_params' in sys.argv:
        load_params = sys.argv[sys.argv.index('--load_params') + 1]
    if '--start_date' in sys.argv:
        start_date = sys.argv[sys.argv.index('--start_date') + 1]
    if '--end_date' in sys.argv:
        end_date = sys.argv[sys.argv.index('--end_date') + 1]

    # Ejecutar normalización
    normalize_dataset(input_file, output_file, save_params, load_params, start_date, end_date)
