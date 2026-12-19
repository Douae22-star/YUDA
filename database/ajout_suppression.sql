-- Ajoute « supprimer pour moi » et « supprimer pour tout le monde » à une base messagerie existante.
-- À exécuter une seule fois dans MySQL Workbench (les messages déjà envoyés sont gardés).
USE messagerie;

ALTER TABLE message
    ADD COLUMN supprime_pour_tous    BOOLEAN NOT NULL DEFAULT FALSE,   -- « supprimer pour tout le monde »
    ADD COLUMN supprime_expediteur   BOOLEAN NOT NULL DEFAULT FALSE,   -- « supprimer pour moi », côté expéditeur
    ADD COLUMN supprime_destinataire BOOLEAN NOT NULL DEFAULT FALSE;   -- « supprimer pour moi », côté destinataire
