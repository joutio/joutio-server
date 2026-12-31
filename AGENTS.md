# AGENTS.md — joutio-server

Le serveur de Joutio : une application Spring Boot en treize modules. Paquet `com.joutio`, base `joutio`, port local 8092.

Lire avant de modifier : [architecture](../../docs/serveur/architecture.md), [conventions](../../docs/serveur/conventions.md), et [temps réel](../../docs/serveur/temps-reel.md) si un joueur connecté doit voir le changement. Le contrat des clients est dans [`docs/api`](../../docs/api/README.md).

## Commandes

```bash
mvn verify                            # toute la suite, un PostgreSQL, un RabbitMQ et un MinIO en conteneurs
mvn test -Dtest=BlockServiceTests     # une classe
make server-up                        # depuis la racine du workspace : Postgres, RabbitMQ et MinIO, puis l'application
```

## Où trouver quoi

- **Une règle du jeu** : la javadoc de son agrégat, dans `<module>/aggregate/`. `mvn verify` la reprend dans la fiche du module, avec les événements publiés et écoutés : `target/spring-modulith-docs/module-<module>.adoc`.
- **Ce que lisent les clients** : `target/openapi.json`, produit par la même commande.
- **Le schéma des modules** : `target/spring-modulith-docs/components.puml`.

## Pièges

- La production a **deux instances** : rien d'important ne vit en mémoire, une tâche périodique sans agrégat porte `@SchedulerLock`, un message vers un joueur part par `PlayerQueueService` ([deux instances](../../docs/serveur/architecture.md#deux-instances)). `TwoServersTests` en démarre deux.

- L'envoi d'images a besoin de MinIO, que `make server-up` démarre ; sans lui, `503 storageUnavailable`.
- La liste des modules est écrite dans `target/` à la compilation : après l'ajout d'un module, `mvn clean verify`, sinon sa migration n'est pas jouée (`missing table`).
- IntelliJ compile sans le plugin jMolecules, et l'application ne démarre alors pas. À régler une fois : Settings › Build Tools › Maven › Runner › « Delegate IDE build/run actions to Maven ».
- Une migration publiée ne se modifie plus : ajouter `V2`, `V3`… Avant sa publication, une migration modifiée ne se rejoue pas : recréer la base locale : `docker compose exec postgres dropdb -U postgres joutio`, puis `make server-up`.
- `ddl-auto=validate` : si l'application ne démarre plus, lire le nom de colonne dans le message, puis corriger la migration, jamais l'annotation.
