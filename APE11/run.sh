#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

if ! docker network inspect votacion-network >/dev/null 2>&1; then
    docker network create votacion-network
fi

if [ ! -f .env ]; then
    cp .env.example .env
    echo "Creado .env a partir de .env.example"
fi

set -a
# shellcheck disable=SC1091
source .env
set +a

docker compose up -d --build --wait

docker compose exec -T postgres-usuario psql -U "${POSTGRES_USER:-admin}" -d db_usuarios <<'SQL'
INSERT INTO usuario (id_cuenta, cedula, correo, nickname, nombre, apellido, rol)
VALUES (1, '0987654321', 'admin@unl.edu.ec', 'admin', 'Admin', 'Sistema', 'ADMIN')
ON CONFLICT DO NOTHING;
SQL

echo ""
echo "Sistema disponible en http://localhost:3000/login"
echo "Usuario: admin   Clave: admin123"
echo "Panel BFT: http://localhost:3000/admin/bft"
echo "Logs:      docker compose logs -f"
echo "Detener:   docker compose down"
