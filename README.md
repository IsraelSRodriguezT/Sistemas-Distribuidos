# Sistemas Distribuidos - Prácticas (APE 1 a APE 11)

Repositorio con las prácticas de laboratorio de Sistemas Distribuidos. Cada práctica incluye su propio `README.md` con los requisitos y comandos de ejecución.

## Estructura del repositorio

```text
.
├── APE1/     # Solo investigación (sin código)
├── APE2/     # Cliente-servidor con archivos compartidos
├── APE3/     # Simulador de concurrencia con microservicios
├── APE4/     # Asignación de pedidos con IA
├── APE5/     # Mensajería MQTT y RabbitMQ
├── APE6/     # Monitoreo de flota con MQTT, RabbitMQ y Spring Boot
├── APE7/     # Solo investigación (sin código)
├── APE8/     # Sincronización de relojes y tiempo lógico
├── APE9/     # Exclusión mutua distribuida
├── APE10/    # Algoritmo Bully
└── APE11/    # Consenso bizantino (BFT)
```

> Las prácticas **APE1** y **APE7** son excepciones: corresponden a semanas de investigación y no contienen implementación de código.

## Descripción de las prácticas

| Práctica | Contenido |
|---|---|
| **APE1** | Investigación (sin código). |
| **APE2** | Servidor y cliente que se comunican mediante archivos de texto compartidos. |
| **APE3** | Simulador de concurrencia con microservicios Spring Boot y frontend web: semáforos, exclusión mutua, productor-consumidor, puente y flujo por etapas. |
| **APE4** | Sistema de asignación de pedidos tipo delivery con IPC, sockets TCP y agente de IA (`ia`, `rr` y `carga`). |
| **APE5** | Telemetría de una flota con MQTT (Mosquitto) y RabbitMQ, almacenamiento en SQLite y colas durables. |
| **APE6** | Monitoreo de flota con MQTT, RabbitMQ y Spring Boot; almacenamiento en H2 y API REST. Incluye ejecución local y en dos máquinas. |
| **APE7** | Investigación (sin código)
| **APE8** | Sincronización de relojes y tiempo lógico en Python: Cristian, Berkeley, relojes de Lamport y vectores de tiempo sobre tres PCs/VMs. |
| **APE9** | Algoritmos de exclusión mutua distribuida: servidor centralizado, Ricart y Agrawala y anillo de token. |
| **APE10** | Simulación del algoritmo Bully en Java para la elección de coordinador y comparación con distintos números de procesos. |
| **APE11** | Consenso bizantino (BFT) con 4 réplicas de votación, elección Bully, rondas de consenso, panel web en React y gráficas con JFreeChart. |

## Ejecución

Cada práctica tiene su propio `README.md` con los comandos y requisitos específicos. La mayoría usa Docker (`./run.sh`); otras se ejecutan directamente con Python o Java según se indique en su documentación.
