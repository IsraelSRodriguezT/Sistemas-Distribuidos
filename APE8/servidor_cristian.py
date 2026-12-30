import socket                           # Para crear el socket TCP y aceptar conexiones.
import threading                        # Para atender cada conexion en un hilo independiente.
from datetime import datetime, timezone  # Para obtener la hora actual en UTC.

HOST = "0.0.0.0"
PUERTO = 5000


# Funcion que atiende a un cliente; se ejecuta en su propio hilo.
def atender_cliente(conexion, direccion):
    # Asegurar que la conexion se cierre al terminar de atender al cliente.
    with conexion:
        # Leer la peticion del cliente (por ejemplo, "HORA\n").
        peticion = conexion.recv(1024)
        # Tomar la hora actual del servidor (t2) en UTC justo antes de responder.
        t2 = datetime.now(timezone.utc)
        # Formatear t2 como texto legible con microsegundos y zona UTC (+00:00).
        respuesta = t2.isoformat(timespec="microseconds") + "\n"
        # Enviar la respuesta completa en una sola operacion.
        conexion.sendall(respuesta.encode("utf-8"))
        # Mostrar en consola que cliente pregunto y que hora se le respondio.
        print(f"Cliente {direccion[0]}:{direccion[1]} -> t2 enviado: {respuesta.strip()}", flush=True)

# Crear un socket TCP/IPv4.
with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as servidor:
    # Permitir reutilizar el puerto aunque queden conexiones en estado TIME_WAIT.
    servidor.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    # Asociar el socket a todas las interfaces y al puerto 5000.
    servidor.bind((HOST, PUERTO))
    # Poner el socket en modo escucha, con hasta 10 conexiones pendientes en cola.
    servidor.listen(10)
    # Mostrar un mensaje indicando que el servidor esta listo.
    print(f"Servidor de tiempo UTC escuchando en {HOST}:{PUERTO} (Ctrl+C para salir)", flush=True)
    # Atender conexiones indefinidamente.
    while True:
        # Esperar y aceptar una nueva conexion de un cliente.
        conexion, direccion = servidor.accept()
        # Crear un hilo independiente para atender a este cliente.
        hilo = threading.Thread(target=atender_cliente, args=(conexion, direccion), daemon=True)
        # Iniciar el hilo; el bucle principal queda libre para aceptar mas clientes.
        hilo.start()
