# Práctica 4 - Asignación de Pedidos con IA

Sistema de asignación de pedidos tipo delivery que combina comunicación entre procesos (IPC), sockets TCP y un agente de IA para decidir a qué worker enviar cada pedido.

## Requisitos

- Python 3
- Librería `requests`:

```bash
pip install requests
```

- Acceso al servidor de modelos configurado en `config.py`.

## Configuración de la IA

La configuración está en `config.py`:

| Variable | Valor por defecto | Descripción |
|---|---|---|
| `IA_URL` | `http://10.20.202.199:3000` | URL del servidor de modelos |
| `OPENWEBUI_KEY` | vacío | Clave de acceso al servidor |
| `IA_MODELO` | `qwen3-coder:30b` | Modelo a consultar |
| `IA_TIMEOUT` | `60` | Tiempo máximo de espera en segundos |

Antes de ejecutar el sistema, exportar la clave:

```bash
export OPENWEBUI_KEY="sk-..."
```

Opcionalmente se pueden cambiar la URL o el modelo:

```bash
export IA_URL="http://10.20.202.199:3000"
export IA_MODELO="qwen3-coder:30b"
```

El agente envía el prompt a `/api/chat/completions` indicando la carga y la distancia de cada worker, y espera que el modelo responda únicamente con el puerto del worker elegido.

También se deben configurar los workers en `WORKERS` dentro de `config.py`:

```python
WORKERS = [
    {"nombre": "W1", "ip": "127.0.0.1", "puerto": 7001, "ubicacion": (2, 2)},
    {"nombre": "W2", "ip": "127.0.0.1", "puerto": 7002, "ubicacion": (8, 7)},
]
```

Si los workers se ejecutan en otras PCs, cambiar `ip` por la IP correspondiente y abrir los puertos `7001` y `7002`.

## Ejecución

Terminal 1, worker 1:

```bash
python3 worker.py 7001
```

Terminal 2, worker 2:

```bash
python3 worker.py 7002
```

Terminal 3, sistema principal:

```bash
python3 main.py --modo ia --pedidos 20 --hilos 5
```

Modos disponibles:

- `ia`: el agente consulta al modelo.
- `rr`: Round Robin.
- `carga`: el worker con menos pedidos activos.

Ejemplos:

```bash
python3 main.py --modo rr --pedidos 20 --hilos 5
python3 main.py --modo carga --pedidos 20 --hilos 5
```

Si la IA falla, el sistema hace `fallback` al modo `carga`.

Al finalizar se muestra la distribución de carga y se genera el archivo `resultados_<modo>.csv`.

## Estructura

```text
APE4/
├── config.py       # Configuración de IA y workers
├── agente_ia.py    # Decide el worker usando IA, Round Robin o carga
├── productor.py    # Genera pedidos con multiprocessing.Queue
├── procesador.py   # Valida pedidos y calcula distancias
├── gateway.py      # Cliente TCP hacia los workers
├── worker.py       # Servidor TCP que simula la entrega
└── main.py         # Orquestador principal
```

## Funcionamiento

```text
productor -> Queue -> procesador -> Queue -> despachadores
                                              ├─ agente_ia
                                              ├─ gateway
                                              └─ worker
```

- `productor.py` crea pedidos con ubicación, zona y prioridad.
- `procesador.py` valida cada pedido y calcula la distancia a cada worker.
- `main.py` lanza varios despachadores concurrentes.
- `agente_ia.py` decide el worker según el modo elegido.
- `gateway.py` envía el pedido por TCP al worker.
- `worker.py` simula el tiempo de entrega y responde.

## Solución de problemas

- Si aparece `ModuleNotFoundError: requests`, instalar con `pip install requests`.
- Si aparece `[IA] Error (...). Fallback: menor carga`, revisar `OPENWEBUI_KEY`, `IA_URL` y la conexión al servidor de modelos.
- Si un worker no responde, verificar que esté ejecutándose, que la IP y el puerto coincidan con `WORKERS` y que el puerto esté permitido.
