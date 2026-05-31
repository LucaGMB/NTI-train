import yfinance as yf
import pandas as pd
import numpy as np
import sys
import logging
from datetime import datetime, timedelta

logger = logging.getLogger(__name__)

def get_stock_data_for_period(ticker, start_date, end_date):
    """
    Obtiene datos de una acción para un periodo específico
    
    Args:
        ticker: Símbolo de la acción (ej: 'KO', 'NVDA')
        start_date: Fecha de inicio en formato 'YYYY-MM-DD'
        end_date: Fecha de fin en formato 'YYYY-MM-DD'
    
    Returns:
        pandas.DataFrame: Datos históricos para el período especificado
    """
    try:
        logger.info(f"[GENERATE_STOCK_DATA_TABLE] Obteniendo datos para {ticker} desde {start_date} hasta {end_date}")
        
        stock = yf.Ticker(ticker)
        
        # Obtener datos históricos para el periodo especificado
        historical_data = stock.history(start=start_date, end=end_date)
        
        if historical_data.empty:
            logger.error(f"[ERROR] No se encontraron datos para {ticker} en el periodo {start_date} - {end_date}")
            return None
        
        # Resetear índice para que la fecha sea una columna
        historical_data = historical_data.reset_index()
        
        # Renombrar columnas para consistencia
        historical_data.rename(columns={
            'Date': 'Fecha',
            'Open': 'ValorAbierto',
            'High': 'ValorAlto',
            'Low': 'ValorBajo',
            'Close': 'ValorCerrado',
            'Volume': 'Volumen',
            'Dividends': 'Dividendos',
            'Stock Splits': 'Splits'
        }, inplace=True)
        
        # Formatear fecha
        historical_data['Fecha'] = pd.to_datetime(historical_data['Fecha']).dt.strftime('%Y-%m-%d')
        
        logger.info(f"[GENERATE_STOCK_DATA_TABLE] {len(historical_data)} días de datos obtenidos para {ticker} entre {start_date} y {end_date}")
        
        return historical_data
        
    except Exception as e:
        logger.error(f"[ERROR] {str(e)}")
        return None

def calculate_additional_features(df):
    """
    Calcula características adicionales para el dataset

    Args:
        df: DataFrame con datos históricos de la acción

    Returns:
        pandas.DataFrame: DataFrame con características adicionales
    """
    # Calcular cambios porcentuales
    df['Cambio_Porc'] = ((df['ValorCerrado'] - df['ValorAbierto']) / df['ValorAbierto']) * 100
    df['Rango_Porc'] = ((df['ValorAlto'] - df['ValorBajo']) / df['ValorAbierto']) * 100
    df['Cierre_vs_Alto'] = ((df['ValorCerrado'] - df['ValorBajo']) / df['ValorBajo']) * 100
    df['Cierre_vs_Bajo'] = ((df['ValorCerrado'] - df['ValorAlto']) / df['ValorAlto']) * 100

    # Calcular volatilidad histórica (20 días)
    df['Volatilidad_20d'] = df['ValorCerrado'].rolling(window=20).std() * np.sqrt(252)  # Anualizado

    # Calcular media móvil 5 días
    df['MediaMovil_5d'] = df['ValorCerrado'].rolling(window=5).mean()

    # Calcular máximo y mínimo de 5 días
    df['Max_5d'] = df['ValorAlto'].rolling(window=5).max()
    df['Min_5d'] = df['ValorBajo'].rolling(window=5).min()

    # Calcular volumen promedio
    df['Volumen_Promedio_5d'] = df['Volumen'].rolling(window=5).mean()

    return df

def save_stock_data_to_csv(stock_data, output_file):
    """Guarda los datos de la acción en un archivo CSV"""
    try:
        stock_data.to_csv(output_file, index=False)
        logger.info(f"[GENERATE_STOCK_DATA_TABLE] Datos de la acción guardados en: {output_file}")
        print("[SUCCESS]")

    except Exception as e:
        logger.error(f"[ERROR] Error al guardar archivo CSV: {str(e)}")
        sys.exit(1)

def main():
    if len(sys.argv) != 4:
        logger.error("Uso: python generate_stock_data_table.py <ticker> <start_date> <end_date>")
        logger.error("Ejemplo: python generate_stock_data_table.py KO 2023-01-01 2023-12-31")
        sys.exit(1)

    ticker = sys.argv[1]
    start_date = sys.argv[2]
    end_date = sys.argv[3]
    output_file = f"stock_data_table_{ticker}_{start_date}_to_{end_date}.csv"

    # Obtener datos históricos de la acción para el periodo
    stock_data = get_stock_data_for_period(ticker, start_date, end_date)

    if stock_data is None:
        sys.exit(1)

    # Calcular características adicionales
    stock_data = calculate_additional_features(stock_data)

    # Eliminar filas con valores NaN generados por los cálculos
    stock_data = stock_data.dropna()

    # Guardar en archivo CSV
    save_stock_data_to_csv(stock_data, output_file)

if __name__ == "__main__":
    # Configurar el sistema de logging
    logging.basicConfig(
        level=logging.INFO,
        format='[%(asctime)s] %(levelname)s: %(message)s'
    )
    main()