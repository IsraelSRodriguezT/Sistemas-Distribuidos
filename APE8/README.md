# Práctica 8 - Sincronización de Relojes y Tiempo Lógico

Implementación en Python de algoritmos de sincronización de relojes (Cristian y Berkeley) y ordenamiento causal (relojes de Lamport y vectores de tiempo) sobre tres PCs o máquinas virtuales.

## Ejecución

> Esta práctica no utiliza Docker. Los scripts se ejecutan directamente con Python 3 en tres PCs/VMs y usan direcciones IP fijas para comunicarse.

### Sin Docker (requiere Python 3 y tres PCs/VMs)

Topología por defecto:

| Nodo | IP |
|---|---|
| PC1 | `192.168.56.10` |
| PC2 | `192.168.56.11` |
| PC3 | `192.168.56.12` |

En cada PC abre una terminal y sitúate en la carpeta de la práctica:

```bash
cd APE8
```

Los puertos TCP utilizados son `5000` (Cristian), `5001` (Berkeley), `5002` (Lamport) y `5003` (vectores de tiempo). Deben estar permitidos entre las tres PCs.

### Preparación inicial: desactivar NTP

Antes de iniciar las pruebas, desactivar la sincronización automática con NTP en las tres PCs y revisar el estado del reloj:

```bash
# En PC1, PC2 y PC3
sudo timedatectl set-ntp false
timedatectl status
```

`timedatectl status` permite ver la hora local, la hora UTC, el estado del servicio NTP y si el reloj está sincronizado.

### 1. Algoritmo de Cristian

**Preparación de relojes (Fase 2: Cristian).** PC1 conserva la hora correcta, PC2 queda atrasada 5 minutos y PC3 adelantada 10 minutos:

```bash
# PC1: verificar el estado del reloj
timedatectl status

# PC2: atrasar 5 minutos
sudo date -s "5 minutes ago" && date
timedatectl status

# PC3: adelantar 10 minutos
sudo date -s "10 minutes" && date
timedatectl status
```

PC1 (servidor de hora UTC):

```bash
python3 servidor_cristian.py
```

PC2 o PC3 (cliente):

```bash
# Simulación: muestra el ajuste sin modificar el reloj
python3 cliente_cristian.py --simular

# Ajuste real del reloj del sistema (requiere permisos de root)
sudo python3 cliente_cristian.py
```

### 2. Algoritmo de Berkeley

**Preparación de relojes (Fase 3: Berkeley).** Desincronizar las tres PCs, incluida PC1: PC1 queda adelantada 5 minutos, PC2 atrasada 20 minutos y PC3 adelantada 2 minutos:

```bash
# PC1: adelantar 5 minutos
sudo date -s "5 minutes" && date
timedatectl status

# PC2: atrasar 20 minutos
sudo date -s "20 minutes ago" && date
timedatectl status

# PC3: adelantar 2 minutos
sudo date -s "2 minutes" && date
timedatectl status
```

Primero iniciar los esclavos en PC2 y PC3:

```bash
# Simulación
python3 esclavo_berkeley.py --simular

# Ajuste real (requiere sudo)
sudo python3 esclavo_berkeley.py
```

Después iniciar el coordinador en PC1, cuando ambos esclavos estén escuchando:

```bash
# Simulación
python3 coordinador_berkeley.py --simular

# Ajuste real (requiere sudo)
sudo python3 coordinador_berkeley.py
```

### 3. Relojes de Lamport

Ejecutar el mismo script en cada PC con su nombre correspondiente:

```bash
# En PC1
python3 chat_lamport.py PC1

# En PC2
python3 chat_lamport.py PC2

# En PC3
python3 chat_lamport.py PC3
```

Cuando las tres PCs estén escuchando, presionar Enter en cada terminal para enviar los tres mensajes.

### 4. Vectores de tiempo

Iniciar primero el receptor en PC3:

```bash
# PC3
python3 vectores_tiempo.py PC3
```

Luego ejecutar los emisores en PC1 y PC2:

```bash
# PC2
python3 vectores_tiempo.py PC2

# PC1
python3 vectores_tiempo.py PC1
```

En PC1 y PC2 presionar Enter para enviar. Cuando ambos hayan enviado, presionar Enter en PC3 para procesar los mensajes y mostrar la comparación causal.

### Restaurar la sincronización NTP

Al terminar las pruebas de sincronización, volver a activar NTP en las tres PCs:

```bash
# En PC1, PC2 y PC3
sudo timedatectl set-ntp true
timedatectl status
```

Comprobar que aparezcan el servicio NTP activo y el reloj sincronizado:

```text
NTP service: active
System clock synchronized: yes
```

### Ajuste de IPs

Si la red no utiliza el rango `192.168.56.0/24`, actualizar las IPs en estos archivos:

| Archivo | Qué ajustar |
|---|---|
| `cliente_cristian.py` | `SERVIDOR_IP` |
| `coordinador_berkeley.py` | Lista `ESCLAVOS` |
| `chat_lamport.py` | Diccionario `DIRECCIONES` |
| `vectores_tiempo.py` | Diccionario `DIRECCIONES` |

`servidor_cristian.py` y `esclavo_berkeley.py` escuchan en `0.0.0.0`, por lo que no necesitan cambios de IP. Si se cambia un puerto, debe actualizarse tanto en el servidor/coordinador como en el cliente/esclavo correspondiente.

## Estructura

```text
APE8/
├── servidor_cristian.py      # Servidor de hora UTC para Cristian
├── cliente_cristian.py       # Cliente que calcula RTT y ajusta su reloj
├── coordinador_berkeley.py   # Coordinador que calcula el promedio y los offsets
├── esclavo_berkeley.py       # Esclavo que responde su hora y aplica el offset
├── chat_lamport.py           # Chat distribuido con relojes de Lamport
├── vectores_tiempo.py        # Ordenamiento causal mediante vectores de tiempo
└── Wireshark/
    ├── cristian.pcapng
    ├── berkeley.pcapng
    ├── lamport.pcapng
    └── vectores.pcapng
```

## Funcionamiento

Las pruebas de Cristian y Berkeley se realizan con NTP desactivado (`sudo timedatectl set-ntp false`) y los relojes desincronizados manualmente con `date`. Al finalizar se vuelve a activar NTP con `sudo timedatectl set-ntp true` y se verifica el estado con `timedatectl status`.

### 1. Cristian

- `servidor_cristian.py` escucha en el puerto `5000` y responde la hora actual del servidor en UTC (`t2`).
- El cliente toma `t1` antes de enviar la solicitud y `t3` al recibir la respuesta.
- Calcula `RTT = t3 - t1` y `Delay = RTT / 2`.
- Estima la hora del servidor como `t2 + Delay` y ajusta el reloj local con `date -u -s`.
- Con `--simular` solo muestra el resultado y el comando que se ejecutaría, sin cambiar el reloj.

### 2. Berkeley

- El coordinador PC1 consulta la hora de los esclavos PC2 y PC3 por el puerto `5001`.
- Calcula el promedio de los tres relojes y el offset de cada nodo respecto a ese promedio.
- Envía `AJUSTA <offset>` a cada esclavo y espera su confirmación `OK`.
- Con `--simular` calcula y muestra los offsets sin modificar los relojes.

### 3. Relojes de Lamport

- Cada PC envía tres mensajes a los otros nodos y mantiene un contador lógico inicializado en cero.
- Antes de enviar, incrementa su reloj en uno y adjunta ese valor al mensaje.
- Al recibir un mensaje, actualiza su reloj con `max(reloj_local, reloj_recibido) + 1`.
- El programa termina cuando cada PC recibió la cantidad de mensajes que le corresponde.

### 4. Vectores de tiempo

- Cada PC mantiene un vector de tres componentes `[PC1, PC2, PC3]`, inicialmente `[0, 0, 0]`.
- Antes de enviar, el emisor incrementa su propia componente.
- PC3 recibe los mensajes de PC1 y PC2; por cada recepción aplica `max(vector_local, vector_recibido)` componente a componente y luego incrementa su propia componente.
- Al final compara los vectores para indicar si un envío es anterior a otro o si son concurrentes.

## Evidencias Wireshark

La carpeta `Wireshark/` contiene las capturas de tráfico de cada ejercicio:

- `cristian.pcapng`
- `berkeley.pcapng`
- `lamport.pcapng`
- `vectores.pcapng`
