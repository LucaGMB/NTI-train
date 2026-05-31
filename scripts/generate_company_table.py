import yfinance as yf
import pandas as pd
import numpy as np
import sys
import logging
import json
from datetime import datetime

logger = logging.getLogger(__name__)

def get_company_info(ticker):
    """
    Obtiene información fundamental de la empresa usando yfinance

    Args:
        ticker: Símbolo de la acción (ej: 'KO', 'NVDA')

    Returns:
        dict: Información de la empresa
    """
    try:
        logger.info(f"[GENERATE_COMPANY_TABLE] Obteniendo información de la empresa para {ticker}")

        stock = yf.Ticker(ticker)

        # Obtener información básica de la empresa
        info = stock.info

        if not info:
            logger.error(f"[ERROR] No se encontró información para {ticker}")
            return None

        # Extraer campos relevantes
        company_data = {
            'Simbolo': ticker,
            'NombreEmpresa': info.get('longName', info.get('shortName', 'N/A')),
            'DescripcionEmpresa': info.get('longBusinessSummary', 'N/A'),
            'Sector': info.get('sector', 'N/A'),
            'Industria': info.get('industry', 'N/A'),
            'Pais': info.get('country', 'N/A'),
            'Ciudad': info.get('city', 'N/A'),
            'Estado': info.get('state', 'N/A'),
            'Direccion': info.get('address1', 'N/A'),
            'CodigoPostal': info.get('zip', 'N/A'),
            'Telefono': info.get('phone', 'N/A'),
            'Website': info.get('website', 'N/A'),
            'Empleados': info.get('fullTimeEmployees', 'N/A'),
            'Capitalizacion': info.get('marketCap', 'N/A'),
            'PERatio': info.get('trailingPE', 'N/A'),
            'PBRatio': info.get('priceToBook', 'N/A'),
            'DividendYield': info.get('dividendYield', 'N/A'),
            'Beta': info.get('beta', 'N/A'),
            'MargenesBeneficio': info.get('profitMargins', 'N/A'),
            'FlujoCajaOperativo': info.get('operatingCashflow', 'N/A'),
            'CrecimientoIngresos': info.get('revenueGrowth', 'N/A'),
            'MargenesBrutos': info.get('grossMargins', 'N/A'),
            'MargenesEBITDA': info.get('ebitdaMargins', 'N/A'),
            'DeudaSobrePatrimonio': info.get('debtToEquity', 'N/A'),
            'ROE': info.get('returnOnEquity', 'N/A'),
            'ROA': info.get('returnOnAssets', 'N/A'),
            'FechaConsulta': datetime.now().strftime('%Y-%m-%d'),
            'HoraConsulta': datetime.now().strftime('%H:%M:%S')
        }

        logger.info(f"[GENERATE_COMPANY_TABLE] Información obtenida para {ticker}")
        return company_data

    except Exception as e:
        logger.error(f"[ERROR] {str(e)}")
        return None

def save_company_data_to_csv(company_data, output_file):
    """Guarda los datos de la empresa en un archivo CSV"""
    try:
        df = pd.DataFrame([company_data])
        df.to_csv(output_file, index=False)
        logger.info(f"[GENERATE_COMPANY_TABLE] Datos de la empresa guardados en: {output_file}")
        print("[SUCCESS]")

    except Exception as e:
        logger.error(f"[ERROR] Error al guardar archivo CSV: {str(e)}")
        sys.exit(1)

def main():
    if len(sys.argv) != 3:
        logger.error("Uso: python generate_company_table.py <ticker> <output_file>")
        logger.error("Ejemplo: python generate_company_table.py KO company_data.csv")
        sys.exit(1)

    ticker = sys.argv[1]
    output_file = sys.argv[2]

    # Obtener información de la empresa
    company_data = get_company_info(ticker)

    if company_data is None:
        sys.exit(1)

    # Guardar en archivo CSV
    save_company_data_to_csv(company_data, output_file)

if __name__ == "__main__":
    # Configurar el sistema de logging
    logging.basicConfig(
        level=logging.INFO,
        format='[%(asctime)s] %(levelname)s: %(message)s'
    )
    main()