# Práctica 9 - Exclusión Mutua Distribuida

Simulación de tres algoritmos clásicos de exclusión mutua distribuida mediante procesos independientes de Python: servidor centralizado, Ricart y Agrawala y anillo de token.

## Ejecución

### Con Docker (recomendado, requiere Docker)

```bash
cd Practica9
./run.sh
```

El script construye la imagen y ejecuta el programa en modo interactivo. Cuando aparezca el menú, selecciona el algoritmo con `1`, `2` o `3`. Al finalizar, el contenedor se elimina automáticamente.

También puedes ejecutarlo manualmente:

```bash
cd Practica9
docker compose build
docker compose run --rm app
```

### Sin Docker (requiere Python 3)

El programa solo usa la biblioteca estándar de Python, por lo que no es necesario instalar dependencias:

```bash
cd Practica9
python3 lab_mutual_exclusion/algoritmos_exclusion.py
```

Selecciona el algoritmo en el menú (`1`, `2` o `3`). Los tiempos de espera y las decisiones aleatorias hacen que cada ejecución varíe. Puedes interrumpirla con `Ctrl+C`.

## Estructura

```text
Practica9/
├── lab_mutual_exclusion/
│   └── algoritmos_exclusion.py   # Simulación de los tres algoritmos
├── Dockerfile
├── docker-compose.yml
├── run.sh
├── .dockerignore
└── README.md
```

## Funcionamiento

El programa crea varios procesos con `multiprocessing` y simula una sección crítica que tarda entre 0,5 y 1,5 segundos. Los mensajes entre nodos se envían mediante colas (`Queue`).

### 1. Servidor Centralizado
- Un proceso servidor administra el acceso a la sección crítica.
- Tres nodos solicitan permiso mediante una cola de peticiones.
- El servidor otorga el acceso con un mensaje `GRANT` cuando la sección crítica está libre.
- Cada nodo entra dos veces y libera el acceso al terminar.

### 2. Ricart y Agrawala
- Tres nodos se comunican mediante mensajes `REQUEST` y `REPLY`.
- Cada solicitud lleva un reloj lógico de Lamport.
- Un nodo responde de inmediato si la solicitud entrante tiene prioridad; si no, la difiere hasta salir de la sección crítica.
- Los empates se resuelven por el identificador del nodo.

### 3. Anillo de Token
- Tres nodos forman un anillo lógico.
- El nodo 0 inicia con el token.
- Solo el nodo que posee el token puede entrar a la sección crítica.
- Después de usarlo, el token se pasa al siguiente nodo del anillo.
