-- =====================================================================
--  Migration de la base messagerie : VERSION 1 -> VERSION 2
--  Ajoute les groupes et les réunions SANS effacer les données de la V1.
--  À exécuter une seule fois, sur une base créée par messagerie_v1.sql :
--      mysql -u root -p < migration_v1_vers_v2.sql
--  Sauvegarde conseillée avant : mysqldump -u root -p messagerie > sauvegarde_v1.sql
-- =====================================================================

SET NAMES utf8mb4;
USE messagerie;

CREATE TABLE groupe (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    nom           VARCHAR(100) NOT NULL,
    description   VARCHAR(255) NULL,
    createur_id   INT          NOT NULL,
    date_creation DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_groupe_createur FOREIGN KEY (createur_id) REFERENCES utilisateur (id)
) ENGINE = InnoDB;

CREATE TABLE membre_groupe (
    groupe_id      INT NOT NULL,
    utilisateur_id INT NOT NULL,
    role           ENUM('ADMIN', 'MEMBRE') NOT NULL DEFAULT 'MEMBRE',  -- le créateur est ADMIN
    date_ajout     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (groupe_id, utilisateur_id),
    CONSTRAINT fk_membre_groupe      FOREIGN KEY (groupe_id)      REFERENCES groupe (id)      ON DELETE CASCADE,
    CONSTRAINT fk_membre_utilisateur FOREIGN KEY (utilisateur_id) REFERENCES utilisateur (id) ON DELETE CASCADE,
    INDEX idx_membre_utilisateur (utilisateur_id)
) ENGINE = InnoDB;

-- Un message est désormais privé (destinataire_id) OU de groupe (groupe_id)
ALTER TABLE message
    MODIFY destinataire_id INT NULL,
    ADD COLUMN groupe_id INT NULL AFTER destinataire_id,
    ADD CONSTRAINT fk_message_groupe FOREIGN KEY (groupe_id) REFERENCES groupe (id),
    ADD CONSTRAINT chk_message_cible CHECK ((destinataire_id IS NULL) <> (groupe_id IS NULL)),
    ADD INDEX idx_message_groupe (groupe_id, id);

-- Un appel avec groupe_id est une réunion du groupe
ALTER TABLE appel
    ADD COLUMN groupe_id INT NULL AFTER initiateur_id,
    ADD CONSTRAINT fk_appel_groupe FOREIGN KEY (groupe_id) REFERENCES groupe (id);
