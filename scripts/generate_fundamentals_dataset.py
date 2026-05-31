import yfinance as yf
import pandas as pd
import sys
import os
from datetime import datetime, timedelta

def obtener_datos_fundamentales(ticker, output_path, max_staleness_days=180):
    """
    Obtiene datos fundamentales para un ticker usando yfinance
    """
    print(f"Obteniendo datos fundamentales para {ticker}")
    
    try:
        # Crear objeto Ticker
        stock = yf.Ticker(ticker)
        
        # Obtener información financiera
        print("Obteniendo información financiera...")
        info = stock.info
        
        # Obtener balance sheet trimestral
        print("Obteniendo balance sheet trimestral...")
        quarterly_balance = stock.quarterly_balance_sheet
        
        # Obtener estado de resultados trimestral
        print("Obteniendo estado de resultados trimestral...")
        quarterly_income = stock.quarterly_income_stmt
        
        # Obtener flujo de caja trimestral
        print("Obteniendo flujo de caja trimestral...")
        quarterly_cashflow = stock.quarterly_cashflow
        
        # Crear dataset con ratios fundamentales clave
        print("Procesando ratios fundamentales...")
        
        # Usar información disponible para calcular ratios
        ratios_fundamentales = {}
        
        # Ratios de rentabilidad
        if 'returnOnAssets' in info:
            ratios_fundamentales['ROA'] = info['returnOnAssets']
        if 'returnOnEquity' in info:
            ratios_fundamentales['ROE'] = info['returnOnEquity']
        if 'grossMargins' in info:
            ratios_fundamentales['Margen_Bruto'] = info['grossMargins']
        if 'operatingMargins' in info:
            ratios_fundamentales['Margen_Operativo'] = info['operatingMargins']
        if 'profitMargins' in info:
            ratios_fundamentales['Margen_Neto'] = info['profitMargins']
            
        # Ratios de valoración
        if 'trailingPE' in info:
            ratios_fundamentales['P/E'] = info['trailingPE']
        if 'forwardPE' in info:
            ratios_fundamentales['P/E_Forward'] = info['forwardPE']
        if 'priceToBook' in info:
            ratios_fundamentales['P/B'] = info['priceToBook']
        if 'pegRatio' in info:
            ratios_fundamentales['PEG'] = info['pegRatio']
            
        # Ratios de solvencia
        if 'debtToEquity' in info:
            ratios_fundamentales['Deuda/Capital'] = info['debtToEquity']
        if 'currentRatio' in info:
            ratios_fundamentales['Ratio_Corriente'] = info['currentRatio']
        if 'quickRatio' in info:
            ratios_fundamentales['Ratio_Rapido'] = info['quickRatio']
            
        # Crecimiento
        if 'earningsGrowth' in info:
            ratios_fundamentales['Crecimiento_Utilidades'] = info['earningsGrowth']
        if 'revenueGrowth' in info:
            ratios_fundamentales['Crecimiento_Ventas'] = info['revenueGrowth']
            
        # Eficiencia
        if 'earningsQuarterlyGrowth' in info:
            ratios_fundamentales['Crecimiento_Trimestral'] = info['earningsQuarterlyGrowth']
            
        # Crear DataFrame con los ratios
        if ratios_fundamentales:
            # Crear una serie de fechas para los últimos 2 años
            end_date = datetime.now()
            start_date = end_date - timedelta(days=max_staleness_days)
            fechas = pd.date_range(start=start_date, end=end_date, freq='D')
            
            # Repetir los ratios para cada fecha (forward-fill)
            datos = []
            for fecha in fechas:
                fila = {'Date': fecha}
                for ratio, valor in ratios_fundamentales.items():
                    fila[ratio] = valor if valor is not None else 0.0
                datos.append(fila)
            
            df = pd.DataFrame(datos)
            
            # Validar que no haya valores NaN o infinitos
            df = df.replace([float('inf'), float('-inf')], 0.0)
            df = df.fillna(0.0)
            
            # Guardar dataset
            df.to_csv(output_path, index=False)
            print(f"Datos fundamentales guardados en {output_path}")
            print(f"Dataset con {len(df)} filas y {len(df.columns)} columnas")
            
            return df
        else:
            print("No se encontraron ratios fundamentales")
            # Crear dataset vacío con estructura básica
            columnas = ['Date', 'ROA', 'ROE', 'Margen_Bruto', 'Margen_Operativo', 'Margen_Neto',
                       'P/E', 'P/E_Forward', 'P/B', 'PEG', 'Deuda/Capital', 'Ratio_Corriente',
                       'Ratio_Rapido', 'Crecimiento_Utilidades', 'Crecimiento_Ventas',
                       'Crecimiento_Trimestral']
            df = pd.DataFrame(columns=columnas)
            df.to_csv(output_path, index=False)
            return df
    
    except Exception as e:
        print(f"Error al obtener datos fundamentales: {str(e)}")
        # Crear dataset vacío en caso de error
        columnas = ['Date', 'ROA', 'ROE', 'Margen_Bruto', 'Margen_Operativo', 'Margen_Neto',
                   'P/E', 'P/E_Forward', 'P/B', 'PEG', 'Deuda/Capital', 'Ratio_Corriente',
                   'Ratio_Rapido', 'Crecimiento_Utilidades', 'Crecimiento_Ventas',
                   'Crecimiento_Trimestral']
        df = pd.DataFrame(columns=columnas)
        df.to_csv(output_path, index=False)
        return df

if __name__ == "__main__":
    if len(sys.argv) < 3:
        print("Uso: python generate_fundamentals_dataset.py <ticker> <output_path> [--max_staleness_days <dias>]")
        sys.exit(1)
    
    ticker = sys.argv[1]
    output_path = sys.argv[2]
    max_staleness_days = 180
    
    if len(sys.argv) > 4 and sys.argv[3] == "--max_staleness_days":
        max_staleness_days = int(sys.argv[4])
    
    obtener_datos_fundamentales(ticker, output_path, max_staleness_days)