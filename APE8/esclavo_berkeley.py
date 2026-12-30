import os
import socket
import subprocess
import sys
import time
from datetime import datetime, timezone

HOST = "0.0.0.0"
PUERTO = 5001

SIMULAR = "--simular" in sys.argv
if not SIMULAR and os.geteuid() != 0:
    print("ERROR: para ajustar el reloj del sistema ejecuta el script con sudo:")
    print("  sudo python3 esclavo_berkeley.py")
    print("Para probar sin cambiar el reloj usa:")
    print("  python3 esclavo_berkeley.py --simular")
    raise SystemExit(1)

# Crear el socket TCP/IPv4 donde escuchara el esclavo.
with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as servidor:
    # Permitir reutilizar el puerto aunque queden conexiones anteriores en TIME_WAIT.
    servidor.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    # Escuchar en todas las interfaces de red en el puerto 5001.
    servidor.bind((HOST, PUERTO))
    # Aceptar hasta 5 conexiones pendientes en la cola.
    servidor.listen(5)
    print(f"Esclavo Berkeley escuchando en {HOST}:{PUERTO} (Ctrl+C para salir)", flush=True)

    # Atender conexiones del coordinador una por una.
    while True:
        # Esperar a que el coordinador se conecte.
        conexion, direccion = servidor.accept()
        # Cerrar la conexion automaticamente al terminar este bloque.
        with conexion:
            print(f"Coordinador conectado desde {direccion[0]}:{direccion[1]}", flush=True)
            # Crear un lector para recibir lineas completas terminadas en "\n".
            lector = conexion.makefile("r", encoding="utf-8", newline="\n")

            # Leer ordenes del coordinador hasta que cierre la conexion.
            while True:
                # Leer una linea; devuelve "" cuando el coordinador cierra la conexion.
                linea = lector.readline()
                # Si no hay mas lineas, salir del bucle y esperar otra conexion.
                if not linea:
                    break
                # Separar la orden y su posible argumento.
                partes = linea.strip().split(maxsplit=1)
                # Ignorar lineas vacias.
                if not partes:
                    continue

                # Si el coordinador pide la hora, responder con la hora local actual.
                if partes[0] == "HORA":
                    # Tomar la hora local con zona horaria y microsegundos.
                    hora = datetime.now().astimezone().isoformat(timespec="microseconds")
                    # Enviar la respuesta con el formato "HORA <timestamp>".
                    conexion.sendall(f"HORA {hora}\n".encode("utf-8"))
                    # Mostrar en consola la hora enviada.
                    print(f"Hora enviada: {hora}", flush=True)

                # Si el coordinador envia un ajuste, aplicar el offset recibido.
                elif partes[0] == "AJUSTA" and len(partes) == 2:
                    # Convertir el offset de segundos a numero decimal.
                    offset = float(partes[1])

                    # En modo simulacion, calcular la hora resultante sin cambiar el reloj.
                    if SIMULAR:
                        hora_final = time.time() + offset
                        print(f"Simulacion: se aplicaria un offset de {offset:+.6f} s", flush=True)
                    else:
                        # Calcular la hora actual mas el offset para obtener el nuevo instante.
                        objetivo = time.time() + offset
                        # Convertir el instante a texto UTC con microsegundos para el comando date.
                        objetivo_utc = datetime.fromtimestamp(objetivo, timezone.utc).strftime(
                            "%Y-%m-%d %H:%M:%S.%f"
                        )
                        # Cambiar el reloj real del sistema usando la hora UTC calculada.
                        subprocess.run(["date", "-u", "-s", objetivo_utc], check=True)
                        # Leer la hora del sistema despues del ajuste.
                        hora_final = time.time()
                        # Mostrar en consola que el reloj fue ajustado.
                        print(f"Reloj ajustado con offset {offset:+.6f} s", flush=True)

                    # Convertir la hora final a texto local legible para confirmarsela a PC1.
                    texto_final = datetime.fromtimestamp(hora_final).astimezone().isoformat(
                        timespec="microseconds"
                    )
                    # Enviar la confirmacion con el formato "OK <timestamp>".
                    conexion.sendall(f"OK {texto_final}\n".encode("utf-8"))
                    # Mostrar en consola la hora final enviada.
                    print(f"Hora final enviada: {texto_final}", flush=True)

                # Responder ERROR si la orden recibida no es reconocida.
                else:
                    conexion.sendall(b"ERROR\n")

            # Cerrar el lector al terminar la conexion.
            lector.close()
