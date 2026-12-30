# Práctica 10 - Algoritmo Bully (Elección de Coordinador)

Simulación en Java del algoritmo Bully para elegir un nuevo coordinador cuando el coordinador actual falla. El programa muestra el intercambio de mensajes entre procesos, el nuevo líder, el total de mensajes y el tiempo de convergencia para distintos números de nodos.

## Ejecución

### Con Docker (recomendado, requiere Docker)

```bash
cd Practica10
./run.sh
```

Construye la imagen y ejecuta la simulación completa en la terminal. No requiere entrada del usuario y el contenedor se elimina al finalizar.

También puedes ejecutarlo manualmente:

```bash
cd Practica10
docker compose build
docker compose run --rm app
```

### Sin Docker (requiere JDK 17 o superior)

```bash
cd Practica10
mkdir -p out
javac -d out Practica_Bully/SimulacionBully.java
java -cp out SimulacionBully
```

## Estructura

```text
Practica10/
├── Practica_Bully/
│   └── SimulacionBully.java   # Simulación del algoritmo Bully
├── Dockerfile
├── docker-compose.yml
└── run.sh
```

## Funcionamiento

El programa simula procesos con identificadores `P1`, `P2`, ..., `PN`. Cada proceso puede estar activo o inactivo y el proceso con el identificador más alto es el coordinador inicial.

### Fases de la simulación

- **Estado inicial:** se crean los procesos y se asigna como coordinador a `PN`.
- **Falla del coordinador:** el coordinador se marca como inactivo y `P2` detecta la falla.
- **Elección:** `P2` envía mensajes `ELECTION` a todos los procesos con identificador mayor.
- **Respuesta:** los procesos activos con identificador mayor responden con `OK`.
- **Nuevo coordinador:** si ningún proceso mayor responde, el proceso se proclama coordinador y envía `COORDINATOR` al resto de procesos activos. Si algún proceso mayor responde, ese proceso inicia una nueva ronda de elección.

### Resultados

Al finalizar se muestra:

- el registro completo de mensajes intercambiados;
- el nuevo coordinador elegido;
- el número total de mensajes generados;
- el tiempo de convergencia de la elección.

Además, se ejecuta una comparación con `N = 5`, `10`, `20` y `50` procesos, mostrando para cada caso el nuevo líder, la cantidad de mensajes y el tiempo obtenido.
