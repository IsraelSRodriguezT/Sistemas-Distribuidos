import socket
import sys

HOST = "0.0.0.0"
PUERTO = 5003

DIRECCIONES = {"PC1": "192.168.56.10", "PC2": "192.168.56.11", "PC3": "192.168.56.12",}

# Posicion que ocupa cada PC dentro del vector [PC1, PC2, PC3].
INDICES = {"PC1": 0, "PC2": 1, "PC3": 2}

# Comprobar que se haya indicado un nombre de PC valido.
if len(sys.argv) != 2 or sys.argv[1] not in INDICES:
    print("Uso: python3 vectores_tiempo.py PC1|PC2|PC3")
    raise SystemExit(1)

# Guardar el nombre y el indice de esta PC dentro del vector.
MI_NOMBRE = sys.argv[1]
MI_INDICE = INDICES[MI_NOMBRE]

# Vector de 3 componentes, una por cada PC; todas empiezan en cero.
vector = [0, 0, 0]

# PC3 actua como receptor de los mensajes de PC1 y PC2.
if MI_NOMBRE == "PC3":
    # Crear el socket TCP/IPv4 que escuchara los mensajes entrantes.
    servidor = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
    # Permitir reutilizar el puerto aunque queden conexiones anteriores en TIME_WAIT.
    servidor.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    # Escuchar en todas las interfaces de red en el puerto 5003.
    servidor.bind((HOST, PUERTO))
    # Aceptar hasta 5 conexiones pendientes en la cola.
    servidor.listen(5)

    print(f"[PC3] Vector inicial: {vector}", flush=True)
    print(f"[PC3] Escuchando en {HOST}:{PUERTO}", flush=True)
    print("[PC3] Cuando PC1 y PC2 ya hayan enviado, presiona Enter para procesar los mensajes...", flush=True)
    # Esperar a que el usuario confirme que ambos emisores ya enviaron.
    input()

    # Guardar los vectores que enviaron PC1 y PC2 para compararlos al final.
    vectores_envio = {}
    # Recibir y procesar los dos mensajes pendientes.
    for numero in range(1, 3):
        # Aceptar una conexion entrante; las demas esperan en la cola.
        conexion, direccion = servidor.accept()
        # Cerrar la conexion automaticamente al terminar de leer el mensaje.
        with conexion:
            # Crear un lector de lineas para leer el mensaje completo.
            lector = conexion.makefile("r", encoding="utf-8", newline="\n")
            # Leer la linea enviada por el emisor.
            linea = lector.readline()
            # Cerrar el lector.
            lector.close()
        # Verificar que la conexion haya traido un mensaje.
        if not linea:
            print(f"[ERROR] La conexion {numero} no envio datos.")
            raise SystemExit(1)
        # Separar el mensaje con formato MSG|origen|[vector]|texto.
        partes = linea.strip().split("|", 3)
        # Verificar que el mensaje tenga el formato esperado.
        if len(partes) != 4 or partes[0] != "MSG":
            print(f"[ERROR] Mensaje con formato invalido: {linea.strip()}")
            raise SystemExit(1)
        # Extraer el origen, el vector recibido y el texto del mensaje.
        origen = partes[1]
        vector_recibido = [int(valor) for valor in partes[2].strip("[]").split(",")]
        texto = partes[3]
        # Verificar que el vector recibido tenga una componente por cada PC.
        if len(vector_recibido) != 3:
            print(f"[ERROR] El vector recibido no tiene 3 componentes: {vector_recibido}")
            raise SystemExit(1)
        # Mostrar la recepcion y el vector que tenia PC3 antes de actualizarlo.
        print(f"\n[RECIBO {numero}] PC3 <- {origen} | V={vector_recibido} | texto={texto}", flush=True)
        print(f"  Vector de PC3 antes de recibir: {vector}")
        # Guardar una copia del vector de envio para la comparacion final.
        vectores_envio[origen] = vector_recibido[:]
        # Regla de recepcion: W[i] = max(W[i], V[i]) para cada componente.
        for i in range(3):
            vector[i] = max(vector[i], vector_recibido[i])
        # Mostrar el vector resultante despues de aplicar el maximo componente a componente.
        print(f"  Despues de max(W, V):           {vector}")
        # Incrementar la posicion propia de PC3 despues de recibir.
        vector[MI_INDICE] += 1
        # Mostrar el vector final despues de incrementar la componente de PC3.
        print(f"  Despues de incrementar PC3:     {vector}", flush=True)
    # Cerrar el socket de escucha cuando ya se recibieron los dos mensajes.
    servidor.close()

    # Mostrar el vector final de PC3.
    print(f"\n[FIN] PC3 | vector final: {vector}", flush=True)
    # Recuperar los vectores de envio de PC1 y PC2.
    vector_pc1 = vectores_envio["PC1"]
    vector_pc2 = vectores_envio["PC2"]
    # Mostrar los vectores de envio que se van a comparar.
    print(f"\n[COMPARACION] Vector de envio de PC1: {vector_pc1}")
    print(f"[COMPARACION] Vector de envio de PC2: {vector_pc2}")

    # Comprobar si PC1 es estrictamente anterior a PC2:
    # todas sus componentes son menores o iguales y al menos una es menor.
    pc1_antes_de_pc2 = (
        all(vector_pc1[i] <= vector_pc2[i] for i in range(3)) and vector_pc1 != vector_pc2
    )
    # Comprobar si PC2 es estrictamente anterior a PC1.
    pc2_antes_de_pc1 = (
        all(vector_pc2[i] <= vector_pc1[i] for i in range(3)) and vector_pc1 != vector_pc2
    )
    # Si ninguno es anterior al otro, los dos envios son concurrentes.
    if pc1_antes_de_pc2:
        print("=> PC1 es anterior a PC2.")
    elif pc2_antes_de_pc1:
        print("=> PC2 es anterior a PC1.")
    else:
        print("=> Ninguno es anterior al otro: los envios de PC1 y PC2 son CONCURRENTES.")

    # Comprobar que el vector final de PC3 sea mayor que ambos vectores de envio.
    pc3_mayor_que_pc1 = (
        all(vector[i] >= vector_pc1[i] for i in range(3)) and vector != vector_pc1
    )
    pc3_mayor_que_pc2 = (
        all(vector[i] >= vector_pc2[i] for i in range(3)) and vector != vector_pc2
    )
    # Mostrar el resultado de la comparacion causal con PC3.
    print(f"=> PC3={vector} es mayor que PC1={vector_pc1}: {pc3_mayor_que_pc1}")
    print(f"=> PC3={vector} es mayor que PC2={vector_pc2}: {pc3_mayor_que_pc2}")

# PC1 y PC2 actuan como emisores hacia PC3.
else:
    # Mostrar el vector inicial de esta PC.
    print(f"[{MI_NOMBRE}] Vector inicial: {vector}", flush=True)
    print(f"[{MI_NOMBRE}] Presiona Enter para incrementar tu reloj y enviar a PC3...", flush=True)
    # Esperar la confirmacion del usuario antes de realizar el envio.
    input()
    # Regla de envio: incrementar primero la posicion propia en el vector.
    vector[MI_INDICE] += 1
    # Crear el texto que se enviara a PC3.
    texto = f"Hola desde {MI_NOMBRE} para PC3"
    # Convertir el vector a texto compacto, por ejemplo [0,1,0].
    vector_texto = ",".join(str(valor) for valor in vector)
    vector_texto = f"[{vector_texto}]"
    # Construir el mensaje con el vector completo y el texto.
    mensaje = f"MSG|{MI_NOMBRE}|{vector_texto}|{texto}\n"
    try:
        # Conectar con PC3 por TCP en el puerto 5003.
        with socket.create_connection((DIRECCIONES["PC3"], PUERTO), timeout=5) as enlace:
            # Enviar el mensaje completo.
            enlace.sendall(mensaje.encode("utf-8"))
    except OSError as error:
        # Informar si no se pudo entregar el mensaje a PC3.
        print(f"[ERROR] No se pudo enviar a PC3 ({DIRECCIONES['PC3']}): {error}", flush=True)
        raise SystemExit(1)
    # Mostrar el envio y el vector que viajo en el mensaje.
    print(f"[ENVIO] {MI_NOMBRE} -> PC3 | vector={vector} | texto={texto}", flush=True)
    print(f"[FIN] {MI_NOMBRE} | vector final: {vector}", flush=True)
