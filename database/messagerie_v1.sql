-- =====================================================================
--  Base de données : messagerie — VERSION 1
--  (utilisateurs, messages privés, fichiers, appels audio/vidéo à deux)
--  SGBD cible : MySQL 8.0.16+ (CHECK appliqués). Compatible MariaDB 10.4+.
--  Exécution : mysql -u root -p < messagerie_v1.sql
--  La V2 ajoutera les tables groupe et membre_groupe, et une colonne
--  groupe_id dans message et appel (voir messagerie.sql).
-- =====================================================================

SET NAMES utf8mb4;   -- le script contient des accents

DROP DATABASE IF EXISTS messagerie;
CREATE DATABASE messagerie CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE messagerie;

CREATE TABLE utilisateur (
    id                 INT AUTO_INCREMENT PRIMARY KEY,
    username           VARCHAR(50)  NOT NULL,
    mot_de_passe       CHAR(60)     NOT NULL,              -- hash BCrypt ($2a$...), jamais le mot de passe en clair
    nom_affiche        VARCHAR(100) NOT NULL,
    photo              VARCHAR(255) NULL,                  -- chemin de la photo de profil sur le serveur
    statut             ENUM('EN_LIGNE', 'HORS_LIGNE') NOT NULL DEFAULT 'HORS_LIGNE',
    derniere_connexion DATETIME     NULL,
    date_creation      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_utilisateur_username UNIQUE (username)
) ENGINE = InnoDB;

CREATE TABLE fichier (
    id           INT AUTO_INCREMENT PRIMARY KEY,
    nom_original VARCHAR(255) NOT NULL,
    chemin       VARCHAR(255) NOT NULL,                    -- ex. uploads/2026/12/<uuid>.jpg
    type_mime    VARCHAR(100) NOT NULL,
    taille       BIGINT       NOT NULL,                    -- en octets
    date_upload  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_fichier_taille CHECK (taille >= 0 AND taille <= 10485760)  -- 10 Mo max
) ENGINE = InnoDB;

CREATE TABLE message (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    expediteur_id   INT  NOT NULL,
    destinataire_id INT  NOT NULL,
    type            ENUM('TEXTE', 'IMAGE', 'FICHIER') NOT NULL DEFAULT 'TEXTE',
    contenu         TEXT NULL,                             -- texte, ou légende d'un fichier
    fichier_id      INT  NULL,
    date_envoi      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    statut          ENUM('ENVOYE', 'DISTRIBUE', 'LU') NOT NULL DEFAULT 'ENVOYE',
    supprime_pour_tous    BOOLEAN NOT NULL DEFAULT FALSE,    -- « supprimer pour tout le monde »
    supprime_expediteur   BOOLEAN NOT NULL DEFAULT FALSE,    -- « supprimer pour moi », côté expéditeur
    supprime_destinataire BOOLEAN NOT NULL DEFAULT FALSE,    -- « supprimer pour moi », côté destinataire
    CONSTRAINT fk_message_expediteur   FOREIGN KEY (expediteur_id)   REFERENCES utilisateur (id),
    CONSTRAINT fk_message_destinataire FOREIGN KEY (destinataire_id) REFERENCES utilisateur (id),
    CONSTRAINT fk_message_fichier      FOREIGN KEY (fichier_id)      REFERENCES fichier (id),
    CONSTRAINT chk_message_contenu CHECK (contenu IS NOT NULL OR fichier_id IS NOT NULL),
    CONSTRAINT chk_message_type    CHECK ((type = 'TEXTE') = (fichier_id IS NULL)),
    INDEX idx_message_prive   (expediteur_id, destinataire_id, id),  -- historique d'une conversation
    INDEX idx_message_attente (destinataire_id, statut)               -- messages reçus hors ligne
) ENGINE = InnoDB;

CREATE TABLE appel (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    initiateur_id INT NOT NULL,
    type          ENUM('AUDIO', 'VIDEO') NOT NULL,
    statut        ENUM('EN_ATTENTE', 'EN_COURS', 'TERMINE', 'REFUSE', 'MANQUE') NOT NULL DEFAULT 'EN_ATTENTE',
    date_debut    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_fin      DATETIME NULL,
    CONSTRAINT fk_appel_initiateur FOREIGN KEY (initiateur_id) REFERENCES utilisateur (id),
    CONSTRAINT chk_appel_dates CHECK (date_fin IS NULL OR date_fin >= date_debut)
) ENGINE = InnoDB;

-- Deux lignes par appel en V1 : l'initiateur et le destinataire
CREATE TABLE participant_appel (
    appel_id       INT NOT NULL,
    utilisateur_id INT NOT NULL,
    statut         ENUM('INVITE', 'REJOINT', 'REFUSE', 'PARTI') NOT NULL DEFAULT 'INVITE',
    date_entree    DATETIME NULL,
    date_sortie    DATETIME NULL,
    PRIMARY KEY (appel_id, utilisateur_id),
    CONSTRAINT fk_participant_appel       FOREIGN KEY (appel_id)       REFERENCES appel (id) ON DELETE CASCADE,
    CONSTRAINT fk_participant_utilisateur FOREIGN KEY (utilisateur_id) REFERENCES utilisateur (id),
    INDEX idx_participant_utilisateur (utilisateur_id)              -- journal d'appels
) ENGINE = InnoDB;

-- Compte utilisé par le serveur Java (droits limités aux données)
CREATE USER IF NOT EXISTS 'messagerie_app'@'localhost' IDENTIFIED BY 'changez-moi';
GRANT SELECT, INSERT, UPDATE, DELETE ON messagerie.* TO 'messagerie_app'@'localhost';

-- =====================================================================
--  Données de test — mot de passe de tous les comptes : 1234
-- =====================================================================
INSERT INTO utilisateur (id, username, mot_de_passe, nom_affiche) VALUES
    (1, 'amine',   '$2a$10$/5sTh.yu8VCA.IsaoBgV8.gjo8vrTw946tNIwJetYKZvuwhirfup2', 'Amine'),
    (2, 'sara',    '$2a$10$/5sTh.yu8VCA.IsaoBgV8.gjo8vrTw946tNIwJetYKZvuwhirfup2', 'Sara'),
    (3, 'youssef', '$2a$10$/5sTh.yu8VCA.IsaoBgV8.gjo8vrTw946tNIwJetYKZvuwhirfup2', 'Youssef');

INSERT INTO fichier (id, nom_original, chemin, type_mime, taille) VALUES
    (1, 'rapport_v1.pdf', 'uploads/2026/12/3f9c2a7e-rapport_v1.pdf', 'application/pdf', 245760);

INSERT INTO message (expediteur_id, destinataire_id, type, contenu, fichier_id, date_envoi, statut) VALUES
    (1, 2, 'TEXTE',   'Salut Sara, tu as fini le diagramme de classes ?', NULL, '2026-12-08 10:00:00', 'LU'),
    (2, 1, 'TEXTE',   'Oui, je l''envoie ce soir.',                       NULL, '2026-12-08 10:01:12', 'LU'),
    (1, 2, 'FICHIER', 'Version 1 du rapport',                             1,    '2026-12-08 21:30:00', 'DISTRIBUE'),
    (3, 1, 'TEXTE',   'Tu es dispo pour tester l''appel vidéo ?',         NULL, '2026-12-09 09:00:00', 'ENVOYE');

INSERT INTO appel (id, initiateur_id, type, statut, date_debut, date_fin) VALUES
    (1, 1, 'VIDEO', 'TERMINE', '2026-12-08 18:00:00', '2026-12-08 18:12:30'),
    (2, 3, 'AUDIO', 'MANQUE',  '2026-12-09 16:00:00', '2026-12-09 16:00:30');

INSERT INTO participant_appel (appel_id, utilisateur_id, statut, date_entree, date_sortie) VALUES
    (1, 1, 'PARTI',  '2026-12-08 18:00:00', '2026-12-08 18:12:30'),
    (1, 2, 'PARTI',  '2026-12-08 18:00:05', '2026-12-08 18:12:30'),
    (2, 3, 'PARTI',  '2026-12-09 16:00:00', '2026-12-09 16:00:30'),
    (2, 1, 'INVITE', NULL,                  NULL);
