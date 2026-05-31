import yfinance as yf
import pandas as pd
import numpy as np
import sys
import logging
from datetime import datetime, timedelta

logger = logging.getLogger(__name__)

def get_stock_data(ticker, period="max", interval="1d"):
    """
    Obtiene datos históricos de la acción usando yfinance
    
    Args:
        ticker: Símbolo de la acción (ej: 'KO', 'NVDA')
        period: Periodo de datos ('max', '1y', '2y', etc.)
        interval: Intervalo de datos ('1d', '1wk', '1mo', etc.)
    
    Returns:
        pandas.DataFrame: Datos históricos de la acción
    """
    try:
        logger.info(f"[GENERATE_STOCK_TABLE] Obteniendo datos históricos para {ticker}")
        
        stock = yf.Ticker(ticker)
        
        # Obtener datos históricos
        historical_data = stock.history(period=period, interval=interval)
        
        if historical_data.empty:
            logger.error(f"[ERROR] No se encontraron datos para {ticker}")
            return None
        
        # Resetear índice para que la fecha sea una columna
        historical_data = historical_data.reset_index()
        
        # Renombrar columnas para consistencia
        historical_data.rename(columns={
            'Date': 'Fecha',
            'Open': 'PrecioApertura',
            'High': 'PrecioAlto',
            'Low': 'PrecioBajo',
            'Close': 'PrecioCierre',
            'Volume': 'Volumen',
            'Dividends': 'Dividendos',
            'Stock Splits': 'Splits'
        }, inplace=True)
        
        # Formatear fecha
        historical_data['Fecha'] = pd.to_datetime(historical_data['Fecha']).dt.strftime('%Y-%m-%d')
        
        logger.info(f"[GENERATE_STOCK_TABLE] {len(historical_data)} días de datos obtenidos para {ticker}")
        
        # Agregar el símbolo como columna
        historical_data['Simbolo'] = ticker
        
        return historical_data
        
    except Exception as e:
        logger.error(f"[ERROR] {str(e)}")
        return None

def calculate_technical_indicators(df):
    """
    Calcula indicadores técnicos adicionales para el conjunto de datos
    
    Args:
        df: DataFrame con datos históricos de la acción
    
    Returns:
        pandas.DataFrame: DataFrame con indicadores técnicos adicionales
    """
    # Calcular medias móviles
    df['SMA_20'] = df['PrecioCierre'].rolling(window=20).mean()
    df['SMA_50'] = df['PrecioCierre'].rolling(window=50).mean()
    df['SMA_200'] = df['PrecioCierre'].rolling(window=200).mean()
    
    # Calcular EMA
    df['EMA_12'] = df['PrecioCierre'].ewm(span=12, adjust=False).mean()
    df['EMA_26'] = df['PrecioCierre'].ewm(span=26, adjust=False).mean()
    
    # Calcular MACD
    df['MACD'] = df['EMA_12'] - df['EMA_26']
    df['Signal_Line'] = df['MACD'].ewm(span=9, adjust=False).mean()
    
    # Calcular RSI
    delta = df['PrecioCierre'].diff()
    gain = (delta.where(delta > 0, 0)).rolling(window=14).mean()
    loss = (-delta.where(delta < 0, 0)).rolling(window=14).mean()
    rs = gain / loss
    df['RSI'] = 100 - (100 / (1 + rs))
    
    # Calcular Bandas de Bollinger
    rolling_mean = df['PrecioCierre'].rolling(window=20).mean()
    rolling_std = df['PrecioCierre'].rolling(window=20).std()
    df['BB_Upper'] = rolling_mean + (rolling_std * 2)
    df['BB_Lower'] = rolling_mean - (rolling_std * 2)
    
    # Calcular Volatilidad
    df['Volatility'] = df['PrecioCierre'].rolling(window=14).std()
    
    # Calcular precio ajustado
    df['PrecioAjustado'] = df['Close']  # Este valor puede venir directamente del historial de yfinance
    
    return df

def save_stock_data_to_csv(stock_data, output_file):
    """Guarda los datos de la acción en un archivo CSV"""
    try:
        stock_data.to_csv(output_file, index=False)
        logger.info(f"[GENERATE_STOCK_TABLE] Datos de la acción guardados en: {output_file}")
        print("[SUCCESS]")
        
    except Exception as e:
        logger.error(f"[ERROR] Error al guardar archivo CSV: {str(e)}")
        sys.exit(1)

def main():
    if len(sys.argv) != 3:
        logger.error("Uso: python generate_stock_table.py <ticker> <output_file>")
        logger.error("Ejemplo: python generate_stock_table.py KO stock_data.csv")
        sys.exit(1)

    ticker = sys.argv[1]
    output_file = sys.argv[2]
    
    # Obtener datos históricos de la acción
    stock_data = get_stock_data(ticker)
    
    if stock_data is None:
        sys.exit(1)
    
    # Calcular indicadores técnicos
    stock_data = calculate_technical_indicators(stock_data)
    
    # Eliminar filas con NaN que puedan haberse generado al calcular indicadores
    stock_data = stock_data.dropna(subset=['SMA_20', 'RSI', 'MACD'])  # Solo eliminar si hay valores importantes que no se han calculado
    
    # Guardar en archivo CSV
    save_stock_data_to_csv(stock_data, output_file)

if __name__ == "__main__":
    # Configurar el sistema de logging
    logging.basicConfig(
        level=logging.INFO,
        format='[%(asctime)s] %(levelname)s: %(message)s'
    )
    main()