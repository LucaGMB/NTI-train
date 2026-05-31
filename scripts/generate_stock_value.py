import yfinance as yf
import pandas as pd
import sys
import logging
from datetime import datetime

logger = logging.getLogger(__name__)

def get_current_stock_value(ticker):
    """
    Obtiene el valor actual de la acción usando yfinance
    
    Args:
        ticker: Símbolo de la acción (ej: 'KO', 'NVDA')
    
    Returns:
        dict: Información del valor actual de la acción
    """
    try:
        logger.info(f"[GENERATE_STOCK_VALUE] Obteniendo valor actual para {ticker}")
        
        stock = yf.Ticker(ticker)
        
        # Obtener información histórica del día actual para obtener el precio de cierre actual
        hist = stock.history(period="1d")
        
        if hist.empty:
            # Si no hay datos del día, obtener los datos info
            info = stock.info
            if info and 'currentPrice' in info:
                current_price = info.get('currentPrice')
            elif info and 'previousClose' in info:
                current_price = info.get('previousClose')
            else:
                logger.error(f"[ERROR] No se encontraron datos para {ticker}")
                return None
        else:
            # Usar el precio de cierre del último día disponible
            current_price = hist['Close'].iloc[-1]
        
        # Obtener otros datos relevantes
        info = stock.info
        
        stock_value_data = {
            'Simbolo': ticker,
            'ValorActual': current_price,
            'FechaConsulta': datetime.now().strftime('%Y-%m-%d'),
            'HoraConsulta': datetime.now().strftime('%H:%M:%S'),
            'Apertura': hist['Open'].iloc[-1] if not hist.empty else info.get('open', 'N/A'),
            'Maximo': hist['High'].iloc[-1] if not hist.empty else info.get('dayHigh', 'N/A'),
            'Minimo': hist['Low'].iloc[-1] if not hist.empty else info.get('dayLow', 'N/A'),
            'Volumen': hist['Volume'].iloc[-1] if not hist.empty and 'Volume' in hist.columns else info.get('volume', 'N/A'),
            'PrecioAnterior': hist['Close'].iloc[-2] if len(hist) > 1 else info.get('previousClose', 'N/A'),
            'Fuente': 'yfinance',
            'NombreEmpresa': info.get('longName', 'N/A'),
            'DividendYield': info.get('dividendYield', 'N/A'),
            'Beta': info.get('beta', 'N/A'),
            'PEGRatio': info.get('pegRatio', 'N/A'),
            'MarketCap': info.get('marketCap', 'N/A')
        }
        
        logger.info(f"[GENERATE_STOCK_VALUE] Valor actual obtenido para {ticker}: {current_price}")
        return stock_value_data
        
    except Exception as e:
        logger.error(f"[ERROR] {str(e)}")
        return None

def save_stock_value_to_csv(stock_value_data, output_file):
    """Guarda los datos del valor de la acción en un archivo CSV"""
    try:
        df = pd.DataFrame([stock_value_data])
        df.to_csv(output_file, index=False)
        logger.info(f"[GENERATE_STOCK_VALUE] Valor de la acción guardado en: {output_file}")
        print("[SUCCESS]")
        
    except Exception as e:
        logger.error(f"[ERROR] Error al guardar archivo CSV: {str(e)}")
        sys.exit(1)

def main():
    if len(sys.argv) != 3:
        logger.error("Uso: python generate_stock_value.py <ticker> <output_file>")
        logger.error("Ejemplo: python generate_stock_value.py KO current_value.csv")
        sys.exit(1)

    ticker = sys.argv[1]
    output_file = sys.argv[2]
    
    # Obtener valor actual de la acción
    stock_value_data = get_current_stock_value(ticker)
    
    if stock_value_data is None:
        sys.exit(1)
    
    # Guardar en archivo CSV
    save_stock_value_to_csv(stock_value_data, output_file)

if __name__ == "__main__":
    # Configurar el sistema de logging
    logging.basicConfig(
        level=logging.INFO,
        format='[%(asctime)s] %(levelname)s: %(message)s'
    )
    main()