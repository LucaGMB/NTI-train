import yfinance as yf
import pandas as pd
import numpy as np
import sys
import os
from datetime import datetime, timedelta

def generar_dataset_m2(ticker, fundamentales_path, predicciones_m1_path, output_path, start_date, end_date):
    """
    Genera un dataset para entrenamiento de modelo M2 (red de refinamiento)
    Combinando predicciones M1, datos fundamentales y valores reales
    """
    print(f"Generando dataset M2 para {ticker} desde {start_date} hasta {end_date}")
    
    try:
        # Cargar datos fundamentales
        print(f"Cargando datos fundamentales desde {fundamentales_path}")
        fundamentales_df = pd.read_csv(fundamentales_path)
        
        # Cargar datos de predicciones M1 (simulado - en implementación real se usarían datos reales)
        print("Generando datos de predicciones M1 simuladas")
        stock = yf.Ticker(ticker)
        historical_data = stock.history(start=start_date, end=end_date)
        
        # Simular predicciones M1 (en implementación real, se usarían predicciones reales de modelos M1)
        # Usamos valores históricos con algo de ruido como simulación de predicciones
        historical_data['prediccion_m1'] = historical_data['Close'].shift(-1)  # Predicción simple
        historical_data = historical_data.dropna()  # Eliminar NaN resultantes
        
        # Asegurar que ambos datasets tengan las mismas fechas
        fechas_comunes = set(historical_data.index.date) & set(fundamentales_df['Date'].dt.date if 'Date' in fundamentales_df.columns else [])
        
        if len(fechas_comunes) == 0:
            print("No hay fechas comunes entre los datasets, usando solo datos históricos")
            # Usar datos históricos para crear el dataset M2
            dataset_m2 = []
            for i in range(len(historical_data)-1):  # -1 para tener valor real siguiente
                row = historical_data.iloc[i]
                siguiente_row = historical_data.iloc[i+1]
                
                # Features para M2
                prediccion_tecnica = row['prediccion_m1']
                open_hoy = row['Open']
                valor_real_cierre = siguiente_row['Close']  # Valor real del siguiente día
                
                # Calcular features para M2
                error_relativo = (valor_real_cierre - prediccion_tecnica) / prediccion_tecnica if prediccion_tecnica != 0 else 0
                pred_cambio_porc = (prediccion_tecnica - open_hoy) / open_hoy if open_hoy != 0 else 0
                
                # Datos fundamentales simulados (en implementación real se usarían datos reales)
                fundamentales = [0.1, 0.2, 0.15, 0.05, 0.3, 0.25, 0.18, 0.12, 0.22, 0.19, 0.14, 0.16, 0.21, 0.17, 0.23, 0.24, 0.13]  # 17 ratios
                
                fila = [prediccion_tecnica, valor_real_cierre, open_hoy] + fundamentales + [error_relativo, pred_cambio_porc]
                dataset_m2.append(fila)
        else:
            # Combinar datos si hay fechas comunes (implementación más realista)
            dataset_m2 = []
            for idx, row in historical_data.iterrows():
                fecha = idx.date()
                if fecha in fechas_comunes:
                    siguiente_idx = historical_data.index[historical_data.index.get_loc(idx) + 1] if historical_data.index.get_loc(idx) + 1 < len(historical_data) else None
                    if siguiente_idx is not None:
                        siguiente_row = historical_data.loc[siguiente_idx]
                        
                        prediccion_tecnica = row['prediccion_m1']
                        open_hoy = row['Open']
                        valor_real_cierre = siguiente_row['Close']
                        
                        # Calcular features
                        error_relativo = (valor_real_cierre - prediccion_tecnica) / prediccion_tecnica if prediccion_tecnica != 0 else 0
                        pred_cambio_porc = (prediccion_tecnica - open_hoy) / open_hoy if open_hoy != 0 else 0
                        
                        # Datos fundamentales (simulados para este ejemplo)
                        fundamentales = [0.1, 0.2, 0.15, 0.05, 0.3, 0.25, 0.18, 0.12, 0.22, 0.19, 0.14, 0.16, 0.21, 0.17, 0.23, 0.24, 0.13]
                        
                        fila = [prediccion_tecnica, valor_real_cierre, open_hoy] + fundamentales + [error_relativo, pred_cambio_porc]
                        dataset_m2.append(fila)
        
        # Crear DataFrame y guardar
        columnas = ['prediccion_tecnica', 'valor_real_cierre', 'open_hoy'] + \
                  [f'fundamental_{i+1}' for i in range(17)] + \
                  ['error_relativo', 'pred_cambio_porc']
        
        df_m2 = pd.DataFrame(dataset_m2, columns=columnas)
        
        # Validar que no haya valores NaN o infinitos
        df_m2 = df_m2.replace([np.inf, -np.inf], np.nan)
        df_m2 = df_m2.dropna()
        
        print(f"Dataset M2 generado con {len(df_m2)} filas")
        print(f"Estructura: {df_m2.shape[1]} columnas -> {[col for col in df_m2.columns]}")
        
        # Guardar dataset
        df_m2.to_csv(output_path, index=False)
        print(f"Dataset M2 guardado en {output_path}")
        
        return df_m2
    
    except Exception as e:
        print(f"Error al generar dataset M2: {str(e)}")
        raise

if __name__ == "__main__":
    if len(sys.argv) < 7:
        print("Uso: python generate_dataset_m2.py <ticker> <fundamentales_path> <predicciones_m1_path> <output_path> --start_date <fecha_inicio> --end_date <fecha_fin>")
        sys.exit(1)
    
    ticker = sys.argv[1]
    fundamentales_path = sys.argv[2]
    predicciones_m1_path = sys.argv[3]
    output_path = sys.argv[4]
    start_date = sys.argv[6]
    end_date = sys.argv[8]
    
    generar_dataset_m2(ticker, fundamentales_path, predicciones_m1_path, output_path, start_date, end_date)