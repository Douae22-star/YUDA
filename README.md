<<<<<<< HEAD
# Messagerie instantanée — Mini-projet POO Java (ENSI Tanger)

Application de messagerie client–serveur avec appels audio et vidéo (simulation de WhatsApp).

## Prérequis

- JDK 17
- Maven 3.9
- MySQL 8.4 (ou MariaDB 10.4 et plus)

## Structure

| Module | Rôle |
| --- | --- |
| `common` | Classes partagées : modèle, `Packet`, `PacketType`, `MediaFrame` |
| `server` | Serveur multithread (ports 5000 TCP, 5001 TCP, 5002 UDP) et accès MySQL |
| `client` | Interface JavaFX, capture audio et vidéo |
| `database` | Scripts SQL : `messagerie_v1.sql`, `migration_v1_vers_v2.sql` |

## Installation

1. Créer la base (efface une base `messagerie` existante) :

   ```
   mysql -u root -p < database/messagerie_v1.sql
   ```

2. Copier `server/src/main/resources/database.properties.exemple` en `database.properties`
   dans le même dossier, et y mettre le mot de passe du compte `messagerie_app`.

3. Compiler tout le projet :

   ```
   mvn install
   ```

## Lancement

- Serveur : classe `ma.ensi.messagerie.server.ServerMain`, ou `java -jar server/target/server.jar`
- Client : classe `ma.ensi.messagerie.client.Launcher`, ou `mvn -pl client javafx:run`,
  ou `java -jar client/target/client.jar`

Comptes de test : `amine`, `sara`, `youssef` — mot de passe `1234`.
=======
# YUDA
>>>>>>> ef09af80659eb4f7cdd21c4924e1a0f825211dfa
