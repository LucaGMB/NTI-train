import yfinance as yf
import pandas as pd
import numpy as np
from datetime import datetime
import sys

def calculate_atr(df, period=14):
    """Calcula Average True Range"""
    high_low = df['High'] - df['Low']
    high_close = np.abs(df['High'] - df['Close'].shift())
    low_close = np.abs(df['Low'] - df['Close'].shift())
    ranges = pd.concat([high_low, high_close, low_close], axis=1)
    true_range = np.max(ranges, axis=1)
    atr = true_range.rolling(period).mean()
    return atr

def calculate_rsi(df, period=14):
    """Calcula Relative Strength Index"""
    delta = df['Close'].diff()
    gain = (delta.where(delta > 0, 0)).rolling(window=period).mean()
    loss = (-delta.where(delta < 0, 0)).rolling(window=period).mean()
    rs = gain / loss
    rsi = 100 - (100 / (1 + rs))
    return rsi

def create_prediction_dataset(ticker, output_file, features_str="cierre,SMA,RSI,ATR"):
    """
    Crea dataset completo para predicción de cierre intradía,
    desde el inicio de los datos hasta la fecha actual.
    
    Args:
        ticker: Símbolo de la acción (ej: 'KO', 'NVDA')
        output_file: Ruta del archivo CSV de salida
        features_str: String con features separadas por coma (ej: "cierre,SMA,RSI,ATR")
    """
    
    # Parsear features
    features = [f.strip().lower() for f in features_str.split(',')]
    print(f"[GENERATE_DATASET] Features solicitadas: {features}")
    
    print(f"[GENERATE_DATASET] Descargando datos de {ticker} desde el inicio hasta hoy...")

    try:
        # Descargar datos históricos completos
        stock = yf.Ticker(ticker)
        df = stock.history(period="max", interval="1d")
        
        if df.empty:
            print(f"[ERROR] No se encontraron datos para {ticker}")
            sys.exit(1)
        
        print(f"[GENERATE_DATASET] {len(df)} días de trading descargados")
        
        df = df.reset_index()
        df['Date'] = pd.to_datetime(df['Date'])
        
        # Calcular todos los indicadores técnicos disponibles
        print("[GENERATE_DATASET] Calculando indicadores técnicos...")
        df['ATR_14'] = calculate_atr(df, 14)
        df['RSI_14'] = calculate_rsi(df, 14)
        df['SMA_5'] = df['Close'].rolling(window=5).mean()
        df['SMA_20'] = df['Close'].rolling(window=20).mean()
        df['SMA_50'] = df['Close'].rolling(window=50).mean()
        df['EMA_12'] = df['Close'].ewm(span=12, adjust=False).mean()
        df['EMA_26'] = df['Close'].ewm(span=26, adjust=False).mean()
        df['SMA_Volume_20'] = df['Volume'].rolling(window=20).mean()
        print("[GENERATE_DATASET] Indicadores calculados")
        
        dataset = []
        for i in range(51, len(df)):
            high_ayer = df.loc[i-1, 'High']
            low_ayer = df.loc[i-1, 'Low']
            close_ayer = df.loc[i-1, 'Close']
            volume_ayer = df.loc[i-1, 'Volume']
            fecha_hoy = df.loc[i, 'Date']
            open_hoy = df.loc[i, 'Open']
            close_hoy = df.loc[i, 'Close']
            atr_14 = df.loc[i-1, 'ATR_14']
            rsi_14 = df.loc[i-1, 'RSI_14']
            sma_5 = df.loc[i-1, 'SMA_5']
            sma_20 = df.loc[i-1, 'SMA_20']
            sma_50 = df.loc[i-1, 'SMA_50']
            ema_12 = df.loc[i-1, 'EMA_12']
            ema_26 = df.loc[i-1, 'EMA_26']
            sma_volume_20 = df.loc[i-1, 'SMA_Volume_20']
            
            gap_apertura = (open_hoy - close_ayer) / close_ayer if close_ayer != 0 else 0
            rango_ayer = (high_ayer - low_ayer) / close_ayer if close_ayer != 0 else 0
            close_position_ayer = (close_ayer - low_ayer) / (high_ayer - low_ayer) if (high_ayer - low_ayer) != 0 else 0.5
            volumen_ratio = volume_ayer / sma_volume_20 if sma_volume_20 != 0 else 1
            dia_semana = fecha_hoy.weekday()
            
            if pd.isna([atr_14, rsi_14, sma_5, sma_20, sma_50, ema_12, ema_26]).any():
                continue
            
            # Construir fila con solo las features solicitadas
            row = {
                'fecha': fecha_hoy,
                'open_hoy': open_hoy
            }
            
            # Mapeo de features a columnas
            feature_map = {
                'cierre': 'close_ayer',
                'high': 'high_ayer',
                'low': 'low_ayer',
                'volume': 'volume_ayer',
                'gap': 'gap_apertura',
                'rango': 'rango_ayer',
                'close_position': 'close_position_ayer',
                'volumen_ratio': 'volumen_ratio',
                'atr': 'ATR_14',
                'rsi': 'RSI_14',
                'sma': 'SMA_20',  # SMA por defecto es SMA_20
                'sma_5': 'SMA_5',
                'sma_20': 'SMA_20',
                'sma_50': 'SMA_50',
                'ema': 'EMA_12',  # EMA por defecto es EMA_12
                'ema_12': 'EMA_12',
                'ema_26': 'EMA_26',
                'dia_semana': 'dia_semana'
            }
            
            # Valores disponibles
            values = {
                'close_ayer': close_ayer,
                'high_ayer': high_ayer,
                'low_ayer': low_ayer,
                'volume_ayer': volume_ayer,
                'gap_apertura': gap_apertura,
                'rango_ayer': rango_ayer,
                'close_position_ayer': close_position_ayer,
                'volumen_ratio': volumen_ratio,
                'ATR_14': atr_14,
                'RSI_14': rsi_14,
                'SMA_5': sma_5,
                'SMA_20': sma_20,
                'SMA_50': sma_50,
                'EMA_12': ema_12,
                'EMA_26': ema_26,
                'dia_semana': dia_semana
            }
            
            # Agregar solo las features solicitadas
            for feature in features:
                if feature in feature_map:
                    col_name = feature_map[feature]
                    if col_name in values:
                        row[col_name] = values[col_name]
            
            # Siempre incluir el target
            row['close_hoy'] = close_hoy
            
            dataset.append(row)
        
        df_final = pd.DataFrame(dataset)
        print(f"[GENERATE_DATASET] Dataset creado: {len(df_final)} muestras")
        print(f"[GENERATE_DATASET] Columnas: {list(df_final.columns)}")
        print(f"[GENERATE_DATASET] Desde {df_final['fecha'].min().date()} hasta {df_final['fecha'].max().date()}")
        
        df_final.to_csv(output_file, index=False)
        print(f"[GENERATE_DATASET] Dataset guardado en: {output_file}")
        print("[SUCCESS]")
        
    except Exception as e:
        print(f"[ERROR] {str(e)}")
        sys.exit(1)

if __name__ == "__main__":
    if len(sys.argv) < 3 or len(sys.argv) > 4:
        print("Uso: python generate_dataset.py <ticker> <output_file> [features]")
        print("Ejemplo: python generate_dataset.py KO dataset.csv cierre,SMA,RSI,ATR")
        sys.exit(1)
    
    ticker = sys.argv[1]
    output_file = sys.argv[2]
    features = sys.argv[3] if len(sys.argv) == 4 else "cierre,SMA,RSI,ATR"
    create_prediction_dataset(ticker, output_file, features)
