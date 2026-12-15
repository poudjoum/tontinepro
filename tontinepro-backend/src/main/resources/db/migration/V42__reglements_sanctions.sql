-- =====================================================================
-- V42 - Règlements des sanctions
--   Une sanction se règle en une ou plusieurs fois. Chaque règlement est
--   daté : il entre dans la caisse de la séance où il a été encaissé
--   (rapport du tour, rapport de fin de session). sanctions.payee reste
--   le résumé « entièrement réglée ».
-- =====================================================================
CREATE TABLE reglements_sanctions (
    id                UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    sanction_id       UUID          NOT NULL REFERENCES sanctions(id) ON DELETE CASCADE,
    montant           NUMERIC(15,2) NOT NULL CHECK (montant > 0),
    date_reglement    DATE          NOT NULL,
    enregistre_par_id UUID          REFERENCES users(id) ON DELETE SET NULL,
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_reglements_sanctions_sanction ON reglements_sanctions(sanction_id);
CREATE INDEX idx_reglements_sanctions_date     ON reglements_sanctions(date_reglement);

-- Reprise : les sanctions déjà marquées payées n'avaient pas de date de
-- paiement. Une absence est réputée payée le jour de la réunion manquée ;
-- les autres sanctions, le jour de leur enregistrement.
INSERT INTO reglements_sanctions (sanction_id, montant, date_reglement, created_at)
SELECT s.id,
       s.montant,
       COALESCE(a.date_reunion, s.created_at::date),
       s.updated_at
FROM sanctions s
LEFT JOIN absences a
       ON s.type_sanction = 'ABSENCE_REUNION' AND a.id = s.reference_id
WHERE s.payee AND s.montant > 0;
