import os
import socket
import subprocess
import sys
import time
from datetime import datetime, timezone

ESCLAVOS = [("PC2", "192.168.56.11"), ("PC3", "192.168.56.12"),]
PUERTO = 5001

SIMULAR = "--simular" in sys.argv
if not SIMULAR and os.geteuid() != 0:
    print("ERROR: para ajustar el reloj del sistema ejecuta el script con sudo:")
    print("  sudo python3 coordinador_berkeley.py")
    print("Para probar sin cambiar el reloj usa:")
    print("  python3 coordinador_berkeley.py --simular")
    raise SystemExit(1)

# Abrir una conexion TCP con cada esclavo y guardarla para toda la ronda.
conexiones = []
for nombre, ip in ESCLAVOS:
    try:
        # Conectar con el esclavo y limitar la espera a 5 segundos.
        sock = socket.create_connection((ip, PUERTO), timeout=5)
    except OSError as error:
        # Si un esclavo no responde, abortar sin ajustar ningun reloj.
        print(f"ERROR: no se pudo conectar con {nombre} ({ip}:{PUERTO}): {error}")
        raise SystemExit(1)
    # Mantener el limite de 5 segundos para las lecturas de la conexion.
    sock.settimeout(5)
    # Crear un lector de lineas terminadas en "\n" sobre la conexion.
    lector = sock.makefile("r", encoding="utf-8", newline="\n")
    # Guardar los datos y objetos necesarios para usar la conexion mas adelante.
    conexiones.append((nombre, ip, sock, lector))

print("=== Algoritmo de Berkeley (3 PCs) ===")
print("MODO SIMULACION: no se modificara ningun reloj." if SIMULAR else "MODO REAL: se ajustaran los relojes del sistema.")

# Pedir la hora a todos los esclavos antes de esperar respuestas.
for nombre, ip, sock, lector in conexiones:
    # Enviar la orden "HORA" terminada en salto de linea.
    sock.sendall(b"HORA\n")

# Tomar la hora local de PC1 justo despues de enviar las solicitudes.
hora_pc1 = time.time()

# Leer la hora que responde cada esclavo.
lecturas = {}
for nombre, ip, sock, lector in conexiones:
    try:
        # Leer una linea completa de la respuesta.
        linea = lector.readline()
    except socket.timeout:
        # Si el esclavo tarda demasiado, abortar la ronda.
        print(f"ERROR: tiempo de espera agotado al leer la hora de {nombre}.")
        raise SystemExit(1)
    # Si la linea esta vacia, el esclavo cerro la conexion inesperadamente.
    if not linea:
        print(f"ERROR: {nombre} cerro la conexion sin responder.")
        raise SystemExit(1)
    # Separar la etiqueta "HORA" y el timestamp recibido.
    partes = linea.strip().split(maxsplit=1)
    # Validar que la respuesta tenga el formato esperado.
    if len(partes) != 2 or partes[0] != "HORA":
        print(f"ERROR: respuesta inesperada de {nombre}: {linea.strip()}")
        raise SystemExit(1)
    # Convertir el timestamp del esclavo a segundos (epoch) para poder promediar.
    lecturas[nombre] = datetime.fromisoformat(partes[1]).timestamp()

# Calcular el promedio de los 3 relojes: PC1, PC2 y PC3.
promedio = (hora_pc1 + sum(lecturas.values())) / (1 + len(lecturas))

# Calcular cuanto debe sumarse al reloj de PC1 para llegar al promedio.
offset_pc1 = promedio - hora_pc1

# Calcular cuanto debe sumarse al reloj de cada esclavo para llegar al promedio.
offsets = {}
for nombre, ip in ESCLAVOS:
    offsets[nombre] = promedio - lecturas[nombre]

# Mostrar las lecturas iniciales de los tres relojes.
print("\nLecturas iniciales:")
print(f"PC1 (coordinador): {datetime.fromtimestamp(hora_pc1).astimezone().isoformat(timespec='microseconds')}")
for nombre, ip in ESCLAVOS:
    hora = datetime.fromtimestamp(lecturas[nombre]).astimezone().isoformat(timespec="microseconds")
    print(f"{nombre} ({ip}): {hora}")

# Mostrar el promedio calculado en hora local y en UTC.
print(f"\nPromedio inicial:      {datetime.fromtimestamp(promedio).astimezone().isoformat(timespec='microseconds')}")
print(f"Promedio inicial UTC:  {datetime.fromtimestamp(promedio, timezone.utc).isoformat(timespec='microseconds')}")

# Mostrar los offsets calculados; un offset positivo significa adelantar el reloj.
print("\nOffsets calculados:")
print(f"PC1: {offset_pc1:+.6f} s")
for nombre, ip in ESCLAVOS:
    print(f"{nombre}: {offsets[nombre]:+.6f} s")

# Enviar la orden de ajuste a cada esclavo.
for nombre, ip, sock, lector in conexiones:
    # Enviar "AJUSTA <offset>" terminado en salto de linea.
    sock.sendall(f"AJUSTA {offsets[nombre]:+.6f}\n".encode("utf-8"))

# Calcular el instante en que debe quedar el reloj de PC1 al aplicar su offset.
objetivo_pc1 = time.time() + offset_pc1

if SIMULAR:
    # En simulacion, usar la hora calculada como hora final sin tocar el reloj.
    hora_final_pc1 = objetivo_pc1
else:
    # Convertir el instante a texto UTC con microsegundos para el comando date.
    objetivo_utc = datetime.fromtimestamp(objetivo_pc1, timezone.utc).strftime("%Y-%m-%d %H:%M:%S.%f")
    # Ajustar el reloj real de PC1 con su offset.
    subprocess.run(["date", "-u", "-s", objetivo_utc], check=True)
    # Leer la hora real de PC1 despues del ajuste.
    hora_final_pc1 = time.time()

# Leer las confirmaciones "OK" enviadas por los esclavos despues de ajustarse.
finales = {}
for nombre, ip, sock, lector in conexiones:
    try:
        # Leer la linea de confirmacion del esclavo.
        linea = lector.readline()
    except socket.timeout:
        # Si el esclavo tarda demasiado, abortar la comprobacion.
        print(f"ERROR: tiempo de espera agotado al leer la confirmacion de {nombre}.")
        raise SystemExit(1)
    # Si la linea esta vacia, el esclavo cerro la conexion inesperadamente.
    if not linea:
        print(f"ERROR: {nombre} cerro la conexion sin confirmar el ajuste.")
        raise SystemExit(1)
    # Separar la etiqueta "OK" y el timestamp final.
    partes = linea.strip().split(maxsplit=1)
    # Validar que la confirmacion tenga el formato esperado.
    if len(partes) != 2 or partes[0] != "OK":
        print(f"ERROR: confirmacion inesperada de {nombre}: {linea.strip()}")
        raise SystemExit(1)
    # Convertir la hora final del esclavo a segundos (epoch).
    finales[nombre] = datetime.fromisoformat(partes[1]).timestamp()

# Cerrar los lectores y las conexiones TCP con los esclavos.
for nombre, ip, sock, lector in conexiones:
    lector.close()
    sock.close()

# Calcular el promedio de las lecturas finales para comprobar la sincronizacion.
promedio_final = (hora_final_pc1 + sum(finales.values())) / (1 + len(finales))

# Calcular el desfase de cada reloj respecto al promedio final, en milisegundos.
desfase_pc1 = (hora_final_pc1 - promedio_final) * 1000
desfases = [desfase_pc1]
for nombre, ip in ESCLAVOS:
    desfases.append((finales[nombre] - promedio_final) * 1000)

# Mostrar el estado final de los tres relojes.
print("\n=== Estado final ===")
print(f"PC1: {datetime.fromtimestamp(hora_final_pc1).astimezone().isoformat(timespec='microseconds')} | desfase vs promedio final: {desfase_pc1:+.3f} ms")
for nombre, ip in ESCLAVOS:
    hora = datetime.fromtimestamp(finales[nombre]).astimezone().isoformat(timespec="microseconds")
    desfase = (finales[nombre] - promedio_final) * 1000
    print(f"{nombre}: {hora} | desfase vs promedio final: {desfase:+.3f} ms")

# Mostrar el promedio final, la hora UTC y el mayor desfase absoluto.
print(f"\nPromedio final:      {datetime.fromtimestamp(promedio_final).astimezone().isoformat(timespec='microseconds')}")
print(f"Promedio final UTC:  {datetime.fromtimestamp(promedio_final, timezone.utc).isoformat(timespec='microseconds')}")
print(f"Desfase maximo absoluto: {max(abs(valor) for valor in desfases):.3f} ms")
