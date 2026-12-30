import random
import socket
import sys
import threading
import time

HOST = "0.0.0.0"
PUERTO = 5002

# Direcciones IP de las tres PCs.
DIRECCIONES = {"PC1": "192.168.56.10", "PC2": "192.168.56.11","PC3": "192.168.56.12",}

# Cada PC envia 3 mensajes usando ambos destinos disponibles.
DESTINOS = {
    "PC1": ["PC2", "PC3", "PC2"],
    "PC2": ["PC3", "PC1", "PC3"],
    "PC3": ["PC1", "PC2", "PC1"],
}

# Frases posibles para los mensajes de texto aleatorios.
FRASES = [
    "Hola desde el chat distribuido",
    "Como va la practica de Sistemas Distribuidos?",
    "El orden de llegada importa mas que la hora real",
    "Mensaje de prueba con reloj de Lamport",
    "Nos vemos en la siguiente practica",
    "Saludos desde esta PC",
]

# Comprobar que se haya indicado un nombre de PC valido como argumento.
if len(sys.argv) != 2 or sys.argv[1] not in DIRECCIONES:
    print("Uso: python3 chat_lamport.py PC1|PC2|PC3")
    raise SystemExit(1)

# Guardar el nombre de esta PC y la lista de destinos de sus 3 mensajes.
MI_NOMBRE = sys.argv[1]
MIS_DESTINOS = DESTINOS[MI_NOMBRE]

# Contar cuantos mensajes debe recibir esta PC segun el reparto definido arriba.
TOTAL_RECIBIDOS = sum(
    1 for destinos in DESTINOS.values() for destino in destinos if destino == MI_NOMBRE
)

# Estado compartido entre el hilo que envia y el hilo que escucha.
reloj = 0          # Contador logico de Lamport, inicializado en 0.
recibidos = 0      # Cantidad de mensajes recibidos hasta el momento.
lock = threading.Lock()  # Evita que ambos hilos modifiquen el reloj a la vez.

# Hilo que queda escuchando y procesa los mensajes que llegan de las otras PCs.
def atender_conexiones(servidor):
    # Indicar que se modifican variables globales compartidas.
    global reloj, recibidos

    # Aceptar conexiones indefinidamente; el hilo termina cuando termina el programa.
    while True:
        # Aceptar una conexion entrante de otra PC.
        conexion, direccion = servidor.accept()

        # Cerrar la conexion automaticamente al terminar de leer el mensaje.
        with conexion:
            # Crear un lector de lineas para leer el mensaje completo.
            lector = conexion.makefile("r", encoding="utf-8", newline="\n")
            # Leer la linea enviada por la otra PC.
            linea = lector.readline()
            # Cerrar el lector.
            lector.close()

        # Ignorar conexiones que no enviaron datos.
        if not linea:
            continue

        # Separar el mensaje con formato MSG|origen|reloj|texto.
        partes = linea.strip().split("|", 3)

        # Ignorar mensajes que no tengan el formato esperado.
        if len(partes) != 4 or partes[0] != "MSG":
            print(f"[AVISO] Mensaje invalido desde {direccion[0]}: {linea.strip()}", flush=True)
            continue

        # Extraer el origen, el reloj recibido y el texto del mensaje.
        origen = partes[1]
        reloj_recibido = int(partes[2])
        texto = partes[3]

        # Actualizar el reloj y el contador de recibidos de forma atomica.
        with lock:
            # Guardar el valor anterior para mostrarlo en el log.
            reloj_anterior = reloj
            # Regla de Lamport: max(reloj local, reloj recibido) + 1.
            reloj = max(reloj, reloj_recibido) + 1
            # Incrementar la cantidad de mensajes recibidos.
            recibidos += 1
            # Mostrar la recepcion y la actualizacion del reloj.
            print(
                f"[RECIBO] {MI_NOMBRE} <- {origen} | recibido={reloj_recibido} "
                f"| anterior={reloj_anterior} | nuevo={reloj} | texto={texto}",
                flush=True,
            )

# Crear el socket TCP/IPv4 que escuchara los mensajes entrantes.
servidor = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
# Permitir reutilizar el puerto aunque queden conexiones anteriores en TIME_WAIT.
servidor.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
# Escuchar en todas las interfaces de red en el puerto 5002.
servidor.bind((HOST, PUERTO))
# Aceptar hasta 10 conexiones pendientes en la cola.
servidor.listen(10)

# Iniciar el hilo que atendera los mensajes entrantes.
hilo = threading.Thread(target=atender_conexiones, args=(servidor,), daemon=True)
hilo.start()

# Mostrar el estado inicial y la indicacion para comenzar.
print(f"[INICIO] {MI_NOMBRE} | reloj=0 | escuchando en {HOST}:{PUERTO}", flush=True)
print("Cuando las 3 PCs esten escuchando, presiona Enter para enviar tus 3 mensajes...", flush=True)
input()

# Enviar los 3 mensajes de esta PC en el orden definido en MIS_DESTINOS.
for numero, destino in enumerate(MIS_DESTINOS, start=1):
    # Elegir una frase aleatoria y agregar el numero de mensaje.
    texto = f"{random.choice(FRASES)} (mensaje {numero})"

    try:
        # Conectar con la PC destino antes de tomar el reloj de envio.
        with socket.create_connection((DIRECCIONES[destino], PUERTO), timeout=5) as enlace:
            # Incrementar el reloj y enviar el mensaje de forma atomica.
            with lock:
                # Regla de Lamport: incrementar el contador en 1 antes de enviar.
                reloj += 1
                # Guardar el valor del reloj que viajara en el mensaje.
                reloj_envio = reloj
                # Mostrar el envio en la consola.
                print(
                    f"[ENVIO]  {MI_NOMBRE} -> {destino} | reloj={reloj_envio} | texto={texto}",
                    flush=True,
                )
                # Construir el mensaje con formato MSG|origen|reloj|texto.
                mensaje = f"MSG|{MI_NOMBRE}|{reloj_envio}|{texto}\n"
                # Enviar el mensaje completo por la conexion TCP.
                enlace.sendall(mensaje.encode("utf-8"))
    except OSError as error:
        # Informar si no se pudo entregar el mensaje al destino.
        print(f"[ERROR] No se pudo enviar a {destino} ({DIRECCIONES[destino]}): {error}", flush=True)

    # Esperar un segundo entre mensajes para que lleguen intercalados.
    if numero < len(MIS_DESTINOS):
        time.sleep(1)

# Esperar hasta haber recibido todos los mensajes que le corresponden a esta PC.
while True:
    # Leer la cantidad de recibidos de forma segura.
    with lock:
        if recibidos >= TOTAL_RECIBIDOS:
            break
    # Revisar nuevamente despues de un pequeno descanso.
    time.sleep(0.1)

# Mostrar el estado final de esta PC.
with lock:
    print(f"[FIN] {MI_NOMBRE} | recibidos={recibidos} | reloj final={reloj}", flush=True)
