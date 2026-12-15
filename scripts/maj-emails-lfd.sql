-- =====================================================================
-- Correction de l'adresse email de NTONDA Augustin (tontine LFD).
--
-- Usage (sur le serveur, dans /opt/tontinepro) :
--   docker exec -i tontinepro-postgres sh -c \
--     'psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB"' \
--     < scripts/maj-emails-lfd.sql
--
-- Par sécurité le script se termine par ROLLBACK : il affiche l'avant /
-- après sans rien modifier. Une fois vérifié, remplacer le ROLLBACK
-- final par COMMIT et relancer.
--
-- L'email sert d'identifiant de connexion : le membre devra
-- se reconnecter avec sa nouvelle adresse (même mot de passe).
-- =====================================================================

BEGIN;

CREATE TEMP TABLE corrections (ancien VARCHAR, nouveau VARCHAR) ON COMMIT DROP;
INSERT INTO corrections VALUES
  ('bybbomaster82@yahoo.com', 'bobbymaster82@yahoo.com');   -- NTONDA Augustin

-- ── Avant ────────────────────────────────────────────────────────────
\echo '--- Comptes concernés (avant) ---'
SELECT u.email, m.nom, m.prenom, m.matricule, t.nom AS tontine
FROM users u
JOIN corrections c ON lower(u.email) = lower(c.ancien)
LEFT JOIN membres  m ON m.user_id = u.id
LEFT JOIN tontines t ON t.id = m.tontine_id;

\echo '--- Nouvelle adresse déjà utilisée par un autre compte ? (doit être vide) ---'
SELECT u.email, u.id
FROM users u
JOIN corrections c ON lower(u.email) = lower(c.nouveau);

-- ── Mise à jour ──────────────────────────────────────────────────────
UPDATE users u
SET email = c.nouveau, updated_at = NOW()
FROM corrections c
WHERE lower(u.email) = lower(c.ancien);

-- Garde-fou : exactement 1 compte doit avoir été modifié
DO $$
BEGIN
  IF (SELECT count(*) FROM users
      WHERE email = 'bobbymaster82@yahoo.com') <> 1 THEN
    RAISE EXCEPTION 'Nombre de comptes mis à jour inattendu, annulation.';
  END IF;
END $$;

-- ── Après ────────────────────────────────────────────────────────────
\echo '--- Comptes concernés (après) ---'
SELECT u.email, m.nom, m.prenom, m.matricule, u.updated_at
FROM users u
LEFT JOIN membres m ON m.user_id = u.id
WHERE u.email = 'bobbymaster82@yahoo.com';

ROLLBACK;   -- ← remplacer par COMMIT une fois l'affichage vérifié
