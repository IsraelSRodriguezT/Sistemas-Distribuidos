import os                       # Para comprobar si el script se ejecuta como administrador.
import socket                   # Para crear el socket TCP y comunicarse con el servidor.
import subprocess               # Para ejecutar el comando del sistema que cambia la hora.
import sys                      # Para leer el argumento opcional --simular.
import time                     # Para medir t1 y t3 con precision de subsegundos.
from datetime import datetime, timezone  # Para mostrar y convertir los timestamps.

SERVIDOR_IP = "192.168.56.10"
PUERTO = 5000

# Si se escribe --simular, solo se muestra el ajuste sin cambiar el reloj ni pedir root.
SIMULAR = "--simular" in sys.argv

# Comprobar permisos antes de continuar: cambiar la hora requiere ser root.
if not SIMULAR and os.geteuid() != 0:
    # Explicar como ejecutar correctamente el script.
    print("ERROR: para ajustar el reloj del sistema ejecuta el script con sudo:")
    print("  sudo python3 cliente_cristian.py")
    print("Para probar sin cambiar el reloj usa:")
    print("  python3 cliente_cristian.py --simular")
    # Terminar el programa sin hacer ninguna conexion.
    raise SystemExit(1)

# Crear un socket TCP/IPv4.
with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as cliente:
    # Limitar la espera a 5 segundos para no quedarse bloqueado si el servidor falla.
    cliente.settimeout(5)
    # Conectar con el servidor antes de tomar t1 para que el RTT no incluya el saludo TCP.
    cliente.connect((SERVIDOR_IP, PUERTO))
    # Guardar t1: hora local justo antes de enviar la solicitud.
    t1 = time.time()
    # Enviar la solicitud al servidor.
    cliente.sendall(b"HORA\n")
    # Acumular los bytes recibidos hasta tener la respuesta completa (termina en "\n").
    datos = b""
    while not datos.endswith(b"\n"):
        # Recibir un fragmento de la respuesta.
        parte = cliente.recv(1024)
        # Si recv devuelve vacio, el servidor cerro la conexion antes de responder.
        if not parte:
            raise ConnectionError("El servidor cerro la conexion sin enviar la hora.")
        # Agregar el fragmento a los datos ya recibidos.
        datos += parte
    # Guardar t3: hora local justo despues de recibir la respuesta completa.
    t3 = time.time()
# Convertir la respuesta recibida a texto sin espacios ni saltos de linea.
texto_t2 = datos.decode("utf-8").strip()
# Convertir el timestamp UTC del servidor a segundos (float) para poder operar con el.
t2 = datetime.fromisoformat(texto_t2).timestamp()
# Calcular el tiempo de ida y vuelta (RTT) y la mitad de ese tiempo (Delay).
rtt = t3 - t1
delay = rtt / 2
# Calcular la hora estimada del servidor en el instante en que se recibio la respuesta.
nuevo_tiempo = t2 + delay
# Calcular la diferencia entre la hora ajustada y el reloj local en el instante t3.
diferencia = nuevo_tiempo - t3
# Mostrar los resultados de forma clara.
print("=== Algoritmo de Cristian ===")
print(f"t1 (envio local):        {datetime.fromtimestamp(t1).isoformat(timespec='microseconds')}")
print(f"t2 (servidor UTC):       {texto_t2}")
print(f"t3 (recepcion local):    {datetime.fromtimestamp(t3).isoformat(timespec='microseconds')}")
print(f"RTT (t3 - t1):           {rtt:.6f} s  ({rtt * 1000:.3f} ms)")
print(f"Delay (RTT / 2):         {delay:.6f} s  ({delay * 1000:.3f} ms)")
print(f"Nuevo tiempo ajustado:   {datetime.fromtimestamp(nuevo_tiempo).isoformat(timespec='microseconds')}")
print(f"Nuevo tiempo en UTC:     {datetime.fromtimestamp(nuevo_tiempo, timezone.utc).isoformat(timespec='microseconds')}")
print(f"Diferencia (Nuevo - t3): {diferencia:+.6f} s  ({diferencia * 1000:+.3f} ms)")
# Interpretar el signo de la diferencia respecto al reloj local.
if diferencia > 0:
    print("=> El reloj local esta atrasado respecto al servidor.")
elif diferencia < 0:
    print("=> El reloj local esta adelantado respecto al servidor.")
else:
    print("=> El reloj local coincide con el servidor.")

# Calcular el instante que debe tener el reloj cuando se aplique el cambio,
# compensando el tiempo transcurrido desde t3 hasta este momento.
objetivo = nuevo_tiempo + (time.time() - t3)
# Convertir ese instante a texto UTC con microsegundos para el comando date.
objetivo_utc = datetime.fromtimestamp(objetivo, timezone.utc).strftime("%Y-%m-%d %H:%M:%S.%f")
# Si se pidio simulacion, solo mostrar el comando sin modificar el reloj.
if SIMULAR:
    print("Modo simulacion: no se modificara el reloj del sistema.")
    print(f"Comando que se ejecutaria: date -u -s \"{objetivo_utc}\"")
else:
    # Cambiar el reloj real del sistema usando la hora UTC calculada.
    subprocess.run(["date", "-u", "-s", objetivo_utc], check=True)
    # Leer la hora del sistema despues del ajuste para mostrarla.
    hora_ajustada = datetime.now().astimezone()
    # Confirmar el ajuste mostrando la nueva hora local y su equivalente UTC.
    print("Reloj del sistema ajustado correctamente.")
    print(f"Hora local despues del ajuste: {hora_ajustada.isoformat(timespec='microseconds')}")
    print(f"Hora UTC despues del ajuste:   {hora_ajustada.astimezone(timezone.utc).isoformat(timespec='microseconds')}")
