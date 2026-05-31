import yfinance as yf
import pandas as pd
import sys
import logging
from datetime import datetime


def setup_logging():
    """Configura el sistema de logging"""
    logging.basicConfig(
        level=logging.INFO,
        format='[%(asctime)s] %(levelname)s: %(message)s'
    )
    return logging.getLogger(__name__)


def get_financial_data_from_api(ticker):
    """
    Obtiene datos financieros de la empresa desde una API (yfinance)

    Args:
        ticker: Símbolo de la acción (ej: 'KO', 'NVDA')

    Returns:
        dict: Datos financieros de la empresa
    """
    logger = setup_logging()

    try:
        logger.info(f"[GENERATE_COMPANY_DATA_TABLE] Obteniendo datos financieros de la empresa para {ticker}")

        stock = yf.Ticker(ticker)

        # Obtener información del balance, income statement, etc.
        info = stock.info

        # Extraer los datos financieros relevantes
        financial_data = {
            'DE_Fecha': datetime.now().strftime('%Y-%m-%d'),
            'TotalAssets': info.get('totalAssets', 0),
            'EBITDA': info.get('ebitda', 0),
            'EBIT': info.get('ebitda', 0) * 0.8 if info.get('ebitda') else 0,  # Simplified calculation
            'TotalRevenue': info.get('totalRevenue', 0),
            'FreeCashFlow': info.get('freeCashflow', 0),
            'ROE': info.get('returnOnEquity', 0.0),  # Ratio
            'ROA': info.get('returnOnAssets', 0.0),  # Ratio
            'TotalDebt': info.get('totalDebt', 0),
            'GrossProfit': info.get('grossProfits', 0) if 'grossProfits' in info else (info.get('totalRevenue', 0) * 0.4),  # Simplified estimate
            'NetIncome': info.get('netIncome', 0),
            'ProfitMargin': info.get('profitMargins', 0.0),  # Ratio
            'LongTermDP': info.get('longTermDebt', 0) if 'longTermDebt' in info else info.get('totalDebt', 0) * 0.7,  # Estimate
            'Ticker': ticker,
            'FechaGeneracion': datetime.now().strftime('%Y-%m-%d'),
            'HoraGeneracion': datetime.now().strftime('%H:%M:%S'),
        }

        logger.info(f"[GENERATE_COMPANY_DATA_TABLE] Datos financieros de empresa obtenidos para {ticker}")
        return financial_data

    except Exception as e:
        logger.error(f"[ERROR] {str(e)}")
        return None


def save_financial_data_to_csv(financial_data, output_file):
    """Guarda los datos financieros en un archivo CSV"""
    logger = setup_logging()

    try:
        df = pd.DataFrame([financial_data])
        df.to_csv(output_file, index=False)
        logger.info(f"[GENERATE_COMPANY_DATA_TABLE] Datos financieros guardados en: {output_file}")
        print("[SUCCESS]")

    except Exception as e:
        logger.error(f"[ERROR] Error al guardar archivo CSV: {str(e)}")
        sys.exit(1)


def main():
    logger = setup_logging()

    if len(sys.argv) != 3:
        logger.error("Uso: python generate_company_data_table.py <ticker> <output_file>")
        logger.error("Ejemplo: python generate_company_data_table.py KO company_financial_data.csv")
        sys.exit(1)

    ticker = sys.argv[1]
    output_file = sys.argv[2]

    # Obtener información financiera de la API
    financial_data = get_financial_data_from_api(ticker)

    if financial_data is None:
        sys.exit(1)

    # Guardar en archivo CSV
    save_financial_data_to_csv(financial_data, output_file)


if __name__ == "__main__":
    main()