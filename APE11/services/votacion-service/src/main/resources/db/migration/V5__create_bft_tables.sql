-- Tablas de la simulación de consenso bizantino (BFT).
-- Cada ronda representa una propuesta "Aprobar Transacción" y guarda la matriz
-- de votos origen -> destino, las inconsistencias y el resultado.

CREATE TABLE bft_rondas (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    numero BIGINT NOT NULL UNIQUE,
    transaccion_id VARCHAR(120),
    descripcion VARCHAR(300),
    eleccion_id UUID,
    candidato_id UUID,
    id_usuario UUID,
    coordinador_id INTEGER NOT NULL,
    total_nodos INTEGER NOT NULL,
    bizantinos_declarados INTEGER NOT NULL,
    inconsistencias INTEGER NOT NULL,
    ausentes INTEGER NOT NULL,
    f INTEGER NOT NULL,
    quorum_requerido INTEGER NOT NULL,
    seguridad_valida BOOLEAN NOT NULL,
    estado VARCHAR(30) NOT NULL,
    aprobaciones INTEGER NOT NULL,
    rechazos INTEGER NOT NULL,
    valor_canonico VARCHAR(20),
    motivo_validacion VARCHAR(400),
    iniciada_en TIMESTAMPTZ NOT NULL,
    finalizada_en TIMESTAMPTZ NOT NULL,
    duracion_ms BIGINT NOT NULL
);

CREATE TABLE bft_votos (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    ronda_id UUID NOT NULL REFERENCES bft_rondas (id) ON DELETE CASCADE,
    nodo_origen INTEGER NOT NULL,
    nodo_destino INTEGER NOT NULL,
    valor VARCHAR(20) NOT NULL,
    bizantino BOOLEAN NOT NULL,
    ausente BOOLEAN NOT NULL
);

CREATE TABLE bft_inconsistencias (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    ronda_id UUID NOT NULL REFERENCES bft_rondas (id) ON DELETE CASCADE,
    nodo_origen INTEGER NOT NULL,
    detalle VARCHAR(300) NOT NULL,
    detectada_en TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_bft_rondas_numero ON bft_rondas (numero);
CREATE INDEX idx_bft_votos_ronda ON bft_votos (ronda_id);
CREATE INDEX idx_bft_votos_origen ON bft_votos (nodo_origen);
CREATE INDEX idx_bft_inconsistencias_ronda ON bft_inconsistencias (ronda_id);
CREATE INDEX idx_bft_inconsistencias_origen ON bft_inconsistencias (nodo_origen);
