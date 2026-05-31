#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
Script para generar el historial de predicciones de un modelo entrenado.
Uso: python generate_history_table.py <modelo_id> <ticker> <ruta_modelo> <ruta_params> <fecha_inicio> <fecha_fin> <output_path>
"""
import sys
import os
import json
import pandas as pd
import subprocess
from datetime import datetime, timedelta

def generar_historial_predicciones(modelo_id, ticker, ruta_modelo, ruta_params, fecha_inicio, fecha_fin, output_path):
    """
    Genera un archivo CSV con el historial de predicciones de un modelo entrenado.
    
    Args:
        modelo_id (int): ID del modelo
        ticker (str): Ticker de la acción
        ruta_modelo (str): Ruta al archivo del modelo entrenado
        ruta_params (str): Ruta al archivo de parámetros de normalización
        fecha_inicio (str): Fecha de inicio en formato YYYY-MM-DD
        fecha_fin (str): Fecha de fin en formato YYYY-MM-DD
        output_path (str): Ruta donde guardar el archivo de historial
    """
    try:
        # Cargar parámetros de normalización
        with open(ruta_params, 'r') as f:
            params = json.load(f)
        
        # Parsear fechas
        start_date = datetime.strptime(fecha_inicio, "%Y-%m-%d")
        end_date = datetime.strptime(fecha_fin, "%Y-%m-%d")
        
        # Lista para almacenar el historial
        historial = []
        
        # Para cada día en el rango de fechas
        current_date = start_date
        while current_date <= end_date:
            fecha_str = current_date.strftime("%Y-%m-%d")
            
            try:
                # Generar dataset para la fecha específica
                raw_input_path = f"temp_raw_{modelo_id}_{fecha_str.replace('-', '')}.csv"
                
                # Usar subprocess para llamar a Java y generar el dataset
                result = subprocess.run([
                    'java', '-cp', './lib/*', 'nti.train.DatasetGenerator',
                    ticker, fecha_str, fecha_str, raw_input_path
                ], capture_output=True, text=True)
                
                if result.returncode == 0 and os.path.exists(raw_input_path):
                    # Normalizar los datos usando el script normalize_dataset.py
                    normalized_input_path = f"temp_norm_{modelo_id}_{fecha_str.replace('-', '')}.csv"
                    
                    result_norm = subprocess.run([
                        'python', 'normalize_dataset.py',
                        raw_input_path, normalized_input_path, '--load_params', ruta_params
                    ], capture_output=True, text=True)
                    
                    if result_norm.returncode == 0:
                        # Aquí necesitaríamos un programa Java que cargue el modelo y haga la predicción
                        # Por ahora, simularemos el proceso creando un archivo de historial
                        # basado en el dataset generado
                        
                        # Para simplificar, vamos a crear un programa Java que haga la predicción
                        # y llamarlo aquí
                        result_pred = subprocess.run([
                            'java', '-cp', './lib/*', 'nti.train.PredictionGenerator',
                            ruta_modelo, normalized_input_path, str(modelo_id)
                        ], capture_output=True, text=True)
                        
                        if result_pred.returncode == 0:
                            # Procesar la salida de la predicción
                            pred_output = result_pred.stdout.strip()
                            if pred_output:
                                prediccion_norm = float(pred_output)
                                
                                # Desnormalizar la predicción
                                if 'open_hoy' in params.get('minmax', {}):
                                    open_hoy_min = params['minmax']['open_hoy']['min']
                                    open_hoy_max = params['minmax']['open_hoy']['max']
                                    prediccion_desnormalizada = prediccion_norm * (open_hoy_max - open_hoy_min) + open_hoy_min
                                    
                                    # Agregar al historial
                                    historial.append({
                                        'H_Fecha': fecha_str,
                                        'Prediccion': prediccion_desnormalizada
                                    })
                    
                    # Limpiar archivos temporales
                    if os.path.exists(raw_input_path):
                        os.remove(raw_input_path)
                    if os.path.exists(normalized_input_path):
                        os.remove(normalized_input_path)
            
            except Exception as e:
                print(f"Error procesando fecha {fecha_str}: {e}")
                continue
            
            current_date += timedelta(days=1)
        
        # Crear DataFrame y guardar como CSV
        df_historial = pd.DataFrame(historial, columns=['H_Fecha', 'Prediccion'])
        
        # Asegurar que el directorio existe
        output_dir = os.path.dirname(output_path)
        if output_dir and not os.path.exists(output_dir):
            os.makedirs(output_dir)
        
        df_historial.to_csv(output_path, index=False)
        print(f"Historial generado exitosamente: {output_path}")
        print(f"Total de predicciones generadas: {len(historial)}")
        
        return True
        
    except Exception as e:
        print(f"Error al generar historial de predicciones: {e}")
        import traceback
        traceback.print_exc()
        return False

def main():
    if len(sys.argv) != 8:
        print("Uso: python generate_history_table.py <modelo_id> <ticker> <ruta_modelo> <ruta_params> <fecha_inicio> <fecha_fin> <output_path>")
        print("Ejemplo: python generate_history_table.py 123 KO ./modelos/modelo_123.nnet ./modelos/params_123.json 2023-01-01 2023-12-31 ./historial/historial_123.csv")
        sys.exit(1)
    
    modelo_id = int(sys.argv[1])
    ticker = sys.argv[2]
    ruta_modelo = sys.argv[3]
    ruta_params = sys.argv[4]
    fecha_inicio = sys.argv[5]
    fecha_fin = sys.argv[6]
    output_path = sys.argv[7]
    
    print(f"Generando historial para modelo {modelo_id} ({ticker})")
    print(f"Rango de fechas: {fecha_inicio} a {fecha_fin}")
    
    success = generar_historial_predicciones(modelo_id, ticker, ruta_modelo, ruta_params, fecha_inicio, fecha_fin, output_path)
    
    if success:
        print("Proceso completado exitosamente")
        sys.exit(0)
    else:
        print("Error durante la generación del historial")
        sys.exit(1)

if __name__ == "__main__":
    main()