-- V41 – Comptes rendus de séance rédigés par le bureau, avec historique des versions.
-- Un compte rendu par tontine et par date de séance. Chaque enregistrement
-- (création ou modification) ajoute une ligne dans comptes_rendus_seance_versions.

CREATE TABLE comptes_rendus_seance (
    id               UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    tontine_id       UUID         NOT NULL REFERENCES tontines(id) ON DELETE CASCADE,
    date_seance      DATE         NOT NULL,
    lieu             VARCHAR(200),
    nombre_presents  INTEGER      CHECK (nombre_presents IS NULL OR nombre_presents >= 0),
    deroulement      TEXT,
    decisions        TEXT,
    divers           TEXT,
    version          INTEGER      NOT NULL DEFAULT 1,
    modifie_par_id   UUID         REFERENCES users(id) ON DELETE SET NULL,
    modifie_par_nom  VARCHAR(255),
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_compte_rendu_seance UNIQUE (tontine_id, date_seance)
);

CREATE TABLE comptes_rendus_seance_versions (
    id               UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    compte_rendu_id  UUID         NOT NULL REFERENCES comptes_rendus_seance(id) ON DELETE CASCADE,
    version          INTEGER      NOT NULL,
    date_seance      DATE         NOT NULL,
    lieu             VARCHAR(200),
    nombre_presents  INTEGER,
    deroulement      TEXT,
    decisions        TEXT,
    divers           TEXT,
    modifie_par_id   UUID         REFERENCES users(id) ON DELETE SET NULL,
    modifie_par_nom  VARCHAR(255),
    modifie_le       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_compte_rendu_version UNIQUE (compte_rendu_id, version)
);

CREATE INDEX idx_comptes_rendus_tontine_date ON comptes_rendus_seance(tontine_id, date_seance DESC);
