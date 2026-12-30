# Práctica 11 - Consenso Bizantino (BFT)

Simulación de consenso bizantino con **4 réplicas** de `votacion-service`, elección de coordinador mediante el algoritmo **Bully**, rondas de consenso **"Aprobar Transacción"** con matriz de votos origen → destino, panel web en React y generación de gráficas con **JFreeChart**.

## Ejecución

### Con Docker (recomendado, requiere Docker)

```bash
cd APE11
./run.sh
```

El script:

- crea la red `votacion-network` si todavía no existe;
- crea `.env` a partir de `.env.example` si no existe;
- construye las imágenes y levanta todos los servicios;
- espera a que los servicios estén saludables;
- crea el perfil del administrador de forma idempotente.

La primera ejecución tarda varios minutos porque se compilan los servicios Maven y el frontend.

Cuando el sistema esté listo, abre:

```text
http://localhost:3000/login
```

Credenciales:

```text
usuario: admin
clave:   admin123
```

Luego abre el panel BFT:

```text
http://localhost:3000/admin/bft
```

El frontend React se ejecuta dentro del contenedor `votacion-frontend` (Nginx en el puerto `3000`) y reenvía `/api/**` y `/bft/**` al `api-gateway`.

Comandos útiles:

```bash
docker compose ps          # estado de los contenedores
docker compose logs -f     # ver logs
docker compose down        # detener y eliminar contenedores (conserva volúmenes)
```

#### Alternativa manual

Si prefieres ejecutar los pasos sin `run.sh`:

```bash
cd APE11
cp .env.example .env
docker network create votacion-network   # solo la primera vez
docker compose up -d --build --wait
```

Después crea el perfil del administrador:

```bash
docker compose exec -T postgres-usuario \
  psql -U admin -d db_usuarios <<'SQL'
INSERT INTO usuario (id_cuenta, cedula, correo, nickname, nombre, apellido, rol)
VALUES (1, '0987654321', 'admin@unl.edu.ec', 'admin', 'Admin', 'Sistema', 'ADMIN')
ON CONFLICT DO NOTHING;
SQL
```

Verificar que el gateway responda:

```bash
curl -s http://localhost:8080/bft/estado | python3 -m json.tool
```

Deben aparecer 4 nodos vivos y el coordinador activo (normalmente `N4`).

### Sin Docker (opcional, requiere Java 21, Maven y Node.js 20+)

El sistema completo (microservicios, bases de datos y frontend) está pensado para ejecutarse con Docker. Sin Docker se pueden ejecutar las pruebas y las utilidades de gráficas; los escenarios BFT requieren el clúster levantado.

```bash
cd APE11

# Pruebas del servicio de votación
cd services/votacion-service
mvn -q test
cd ../..

# Gráficas a partir de las métricas de ejemplo (sin servicios levantados)
cd scripts/bft/graficas
mvn -q -DskipTests package
cd ../../..
java -jar scripts/bft/graficas/target/graficas-bft-1.0.0.jar \
  --input=scripts/bft/graficas/ejemplo-metricas.json \
  --salida=/tmp/graficas-bft
```

Los escenarios y las gráficas con datos reales del clúster se explican más abajo.

## Estructura

```text
APE11/
├── compose.full.yml
├── docker-compose.yml
├── .env.example
├── run.sh
├── contracts/
│   └── voto-emitido-v1.json
├── frontend/
│   └── src/features/bft/
│       ├── BftPage.jsx        # Panel React de consenso BFT
│       ├── bftApi.js          # Cliente de /bft/**
│       └── BftPage.css
├── scripts/
│   ├── bft/
│   │   ├── demo.mjs               # Escenarios 0, 1 y 2 bizantinos
│   │   └── graficas/              # Generador JFreeChart
│   │       ├── pom.xml
│   │       └── src/main/java/ec/unl/bft/graficas/GraficasBft.java
│   └── resultados/
│       ├── publicar-fixtures.mjs  # Publica eventos VotoEmitidoEvent v1
│       └── smoke-gateway.mjs      # Prueba REST y WebSocket de resultados
└── services/
    ├── api-gateway/               # Ruta /bft/** hacia votacion-nodo-1
    ├── autenticacion-service/     # Login y JWT
    ├── usuario-service/           # Perfiles de usuario
    ├── resultados-service/        # Resultados y WebSocket
    └── votacion-service/
        ├── docker-compose.yml     # 4 réplicas BFT
        └── src/main/java/ec/unl/votacion/votacion_service/bft/
            ├── controller/        # BftController y BftInternoController
            ├── service/           # Bully, rondas, métricas y estado local
            ├── client/            # Comunicación HTTP directa entre réplicas
            ├── domain/            # ValorVotoBft y EstadoRondaBft
            ├── entity/            # Rondas, votos e inconsistencias
            └── dto/               # Respuestas para el frontend
```

Cada microservicio y el frontend tienen su propio `Dockerfile` multi-etapa.

## Funcionamiento

### Réplicas y comunicación

- `votacion-service` se despliega como 4 réplicas: `votacion-nodo-1` a `votacion-nodo-4`.
- Puertos host: `8091` a `8094`; puerto interno Docker: `8082`.
- Las réplicas se comunican por **HTTP directo** para heartbeats, elección Bully, configuración y votos de la ronda.
- El nodo 1 recibe las peticiones del gateway y las delega al coordinador activo.

### Elección Bully

- El coordinador es la réplica viva con el **mayor identificador**.
- Cada 3 segundos cada nodo consulta el estado de los demás y recalcula el coordinador.
- `POST /bft/eleccion` fuerza una nueva elección.

### Nodo bizantino

Desde el panel o por API se puede marcar un nodo como bizantino o caído:

```bash
curl -s -X POST http://localhost:8080/bft/nodos/2/config \
  -H 'Content-Type: application/json' \
  -d '{"bizantino": true}'
```

Un nodo bizantino:

- Envía el voto honesto al coordinador.
- Envía el voto opuesto al resto de destinos.
- `APROBAR` = sí; `RECHAZAR` = no.

Al comparar los votos de un mismo origen hacia distintos destinos se detectan **inconsistencias**.

### Fórmulas

```text
f = máx(bizantinos declarados, inconsistencias detectadas, nodos ausentes)

seguridad: N >= 3f + 1

quórum = máx(2f + 1, N/2 + 1)
```

El resultado de una ronda es:

- `APROBADA` si hay seguridad y las aprobaciones alcanzan el quórum.
- `RECHAZADA` si el valor canónico es rechazar y los rechazos alcanzan el quórum.
- `SIN_CONSENSO` si se viola la seguridad o no se alcanza el quórum.

### Endpoints principales

| Método | Ruta | Descripción |
|---|---|---|
| `GET` | `/bft/estado` | Coordinador, nodos vivos, bizantinos, `f`, quórum y seguridad |
| `POST` | `/bft/eleccion` | Fuerza elección Bully |
| `POST` | `/bft/nodos/{id}/config` | Marca nodo bizantino o caído |
| `POST` | `/bft/rondas` | Ejecuta ronda "Aprobar Transacción" |
| `GET` | `/bft/rondas` | Historial de rondas y matriz de votos |
| `GET` | `/bft/metricas` | Resumen agregado e historial para gráficas |

## Escenarios BFT

Requiere el sistema levantado y Node.js 20+. El script ejecuta los tres escenarios, uno por cada cantidad de nodos bizantinos:

```bash
# Limpiar el historial para que las gráficas tengan datos exactos
docker exec votacion-postgres-votacion psql -U admin -d votaciondb \
  -c "TRUNCATE bft_votos, bft_inconsistencias, bft_rondas RESTART IDENTITY CASCADE;"

BFT_BASE_URL=http://localhost:8080 node scripts/bft/demo.mjs
```

| Bizantinos | `f` | Seguridad `N >= 3f + 1` | Resultado |
|---|---|---|---|
| 0 | 0 | `4 >= 1` | `APROBADA` |
| 1 | 1 | `4 >= 4` | `APROBADA` con 1 inconsistencia |
| 2 | 2 | `4 >= 7` (falso) | `SIN_CONSENSO` |

## Gráficas con JFreeChart

Requiere Java 21 y Maven. Compilar el generador:

```bash
cd scripts/bft/graficas
mvn -q -DskipTests package
cd ../../..
```

Generar las gráficas con las métricas del clúster:

```bash
java -jar scripts/bft/graficas/target/graficas-bft-1.0.0.jar \
  --url=http://localhost:8080/bft/metricas \
  --salida=scripts/bft/graficas/graficas
```

Archivos generados:

```text
scripts/bft/graficas/graficas/
├── bft_consenso_por_escenario.png
├── bft_inconsistencias_por_escenario.png
└── bft_resumen.csv
```

También se puede ejecutar sin servicios levantados:

```bash
java -jar scripts/bft/graficas/target/graficas-bft-1.0.0.jar \
  --input=scripts/bft/graficas/ejemplo-metricas.json \
  --salida=/tmp/graficas-bft
```

## Pruebas

```bash
cd services/votacion-service
mvn -q test
cd ../..
```

## Detener y volver a levantar

```bash
docker compose stop       # detener conservando los datos
docker compose start      # volver a levantar
```

Para eliminar los contenedores conservando los volúmenes:

```bash
docker compose down
```

> No uses `docker compose down -v`: borra las bases de datos y el perfil del administrador.
