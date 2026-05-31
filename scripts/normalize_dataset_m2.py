import pandas as pd
import numpy as np
import json
import sys
import os
from datetime import datetime
from sklearn.preprocessing import MinMaxScaler

def normalizar_dataset_m2(input_path, output_path, save_params_path=None, load_params_path=None, 
                         start_date=None, end_date=None):
    """
    Normaliza un dataset M2 para entrenamiento de modelos de refinamiento
    """
    print(f"Normalizando dataset M2 desde {input_path}")
    
    try:
        # Cargar dataset
        df = pd.read_csv(input_path)
        print(f"Dataset cargado con {len(df)} filas y {len(df.columns)} columnas")
        
        # Filtrar por fechas si se especifican
        if start_date and end_date:
            df['Date'] = pd.to_datetime(df['Date']) if 'Date' in df.columns else None
            if 'Date' in df.columns:
                start_date = pd.to_datetime(start_date)
                end_date = pd.to_datetime(end_date)
                df = df[(df['Date'] >= start_date) & (df['Date'] <= end_date)]
                print(f"Dataset filtrado por fechas: {len(df)} filas")
        
        # Identificar columnas de entrada (features) y salida (target)
        # Para M2, las entradas son predicciones técnicas y datos fundamentales
        # La salida es el error relativo que queremos predecir
        
        # Asumimos que las últimas dos columnas son: error_relativo y pred_cambio_porc (targets)
        # Y las primeras son las features de entrada
        if len(df.columns) >= 2:
            feature_columns = df.columns[:-2]  # Todas menos las últimas 2
            target_columns = df.columns[-2:]   # Las últimas 2
            
            print(f"Features: {list(feature_columns)}")
            print(f"Targets: {list(target_columns)}")
            
            # Separar features y targets
            X = df[feature_columns].values
            y = df[target_columns].values
            
            # Validar que no haya valores NaN o infinitos
            X = np.nan_to_num(X, nan=0.0, posinf=0.0, neginf=0.0)
            y = np.nan_to_num(y, nan=0.0, posinf=0.0, neginf=0.0)
            
            # Normalizar features
            if load_params_path and os.path.exists(load_params_path):
                # Cargar parámetros de normalización existentes
                print(f"Cargando parámetros de normalización desde {load_params_path}")
                with open(load_params_path, 'r') as f:
                    norm_params = json.load(f)
                
                # Aplicar normalización usando parámetros cargados
                X_min = np.array(norm_params['minmax']['X']['min'])
                X_max = np.array(norm_params['minmax']['X']['max'])
                
                # Asegurar que las dimensiones coincidan
                if len(X_min) == X.shape[1]:
                    X_normalized = (X - X_min) / (X_max - X_min + 1e-8)
                    X_normalized = np.clip(X_normalized, 0, 1)  # Clip para mantener en rango [0,1]
                else:
                    print("Dimensiones no coinciden, usando normalización nueva")
                    scaler_X = MinMaxScaler()
                    X_normalized = scaler_X.fit_transform(X)
                    norm_params = {
                        'minmax': {
                            'X': {
                                'min': scaler_X.data_min_.tolist(),
                                'max': scaler_X.data_max_.tolist()
                            }
                        }
                    }
            else:
                # Normalizar usando MinMaxScaler
                scaler_X = MinMaxScaler()
                X_normalized = scaler_X.fit_transform(X)
                
                # Crear parámetros de normalización para guardar
                norm_params = {
                    'minmax': {
                        'X': {
                            'min': scaler_X.data_min_.tolist(),
                            'max': scaler_X.data_max_.tolist()
                        }
                    }
                }
            
            # Para los targets, normalizar también si es necesario
            # En este caso, los targets ya pueden estar en rangos razonables
            y_normalized = y  # Mantener targets sin normalizar por ahora
            
            # Reconstruir DataFrame normalizado
            normalized_data = np.column_stack([X_normalized, y_normalized])
            normalized_columns = list(feature_columns) + list(target_columns)
            df_normalized = pd.DataFrame(normalized_data, columns=normalized_columns)
            
            # Validar que no haya valores NaN o infinitos después de normalizar
            df_normalized = df_normalized.replace([np.inf, -np.inf], np.nan)
            df_normalized = df_normalized.fillna(0.0)
            
            # Guardar dataset normalizado
            df_normalized.to_csv(output_path, index=False)
            print(f"Dataset normalizado guardado en {output_path}")
            print(f"Dataset con {len(df_normalized)} filas y {len(df_normalized.columns)} columnas")
            
            # Guardar parámetros de normalización si se especifica
            if save_params_path:
                with open(save_params_path, 'w') as f:
                    json.dump(norm_params, f, indent=2)
                print(f"Parámetros de normalización guardados en {save_params_path}")
            
            return df_normalized, norm_params
        else:
            print("Dataset con estructura incorrecta")
            return None, None
    
    except Exception as e:
        print(f"Error al normalizar dataset M2: {str(e)}")
        raise

if __name__ == "__main__":
    if len(sys.argv) < 3:
        print("Uso: python normalize_dataset_m2.py <input_path> <output_path> [--save_params <params_path>] [--load_params <params_path>] [--start_date <fecha>] [--end_date <fecha>]")
        sys.exit(1)
    
    input_path = sys.argv[1]
    output_path = sys.argv[2]
    save_params_path = None
    load_params_path = None
    start_date = None
    end_date = None
    
    # Parsear argumentos opcionales
    i = 3
    while i < len(sys.argv):
        if sys.argv[i] == "--save_params" and i + 1 < len(sys.argv):
            save_params_path = sys.argv[i + 1]
            i += 2
        elif sys.argv[i] == "--load_params" and i + 1 < len(sys.argv):
            load_params_path = sys.argv[i + 1]
            i += 2
        elif sys.argv[i] == "--start_date" and i + 1 < len(sys.argv):
            start_date = sys.argv[i + 1]
            i += 2
        elif sys.argv[i] == "--end_date" and i + 1 < len(sys.argv):
            end_date = sys.argv[i + 1]
            i += 2
        else:
            i += 1
    
    normalizar_dataset_m2(input_path, output_path, save_params_path, load_params_path, start_date, end_date)