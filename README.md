# Recrutement et intégration RH — SOA & Services Web

Projet pédagogique de 3ème année LI, ESSTHS Hammam Sousse — année universitaire 2026–2027. Le système modélise un processus RH distribué : publication d’offres, dépôt de candidatures, planification et décision d’entretien, puis création des accès et attribution de matériel lors de l’embauche.

Le projet illustre la coexistence de microservices REST et d’un service SOAP « legacy » simulé. L’orchestration d’intégration utilise une saga avec compensation en cas d’échec du provisioning.

## 1. Architecture et services

| Module | Type | Port | Responsabilité | Persistance |
|---|---|---:|---|---|
| `candidature-service` | REST / JSON | 8081 | Offres d’emploi, candidatures et cycle de statut | H2, base `candidature-db` |
| `entretien-service` | REST / JSON | 8082 | Intervieweurs, planification, feedback et décision | H2, base `entretien-db` |
| `acces-materiel-service` | SOAP 1.1 / WSDL | 8083 | Création/révocation d’accès et attribution de matériel simulés | Mémoire du processus (simulation) |
| `onboarding-orchestrator` | REST + Saga + client SOAP | 8084 | Vérifie la décision d’embauche, coordonne le provisioning et la compensation | H2, base `onboarding-db` |
| `notification-service` | Consommateur d’événements simulé (bibliothèque) | — | Traite `OnboardingConfirme` et `OnboardingAnnule` (journalisation) | Aucune |
| `frontend-jsp` | Interface JSP | Tomcat 10.1 | Portail RH pour les opérations principales | Aucune |

Chaque service REST possède ses couches `model / service / resource` (avec `RestRouter`) et son propre `persistence.xml`. Les bases ne sont pas partagées : les services communiquent par HTTP/JSON ou SOAP. Le consommateur de notifications est appelé en mémoire dans cette version ; ce n’est pas encore un broker de messages.

**Diagrammes :** [architecture](docs/diagrams/architecture.mmd) · [séquence onboarding et chemins d’échec](docs/diagrams/sequence-onboarding.mmd). GitHub affiche les fichiers Mermaid. Ils peuvent être importés/recréés dans Excalidraw pour la présentation, mais les sources Mermaid restent la référence versionnée.

## 2. Prérequis

- JDK 17 ou supérieur
- Apache Maven 3.9+
- Apache Tomcat 10.1+ pour le portail JSP
- Postman (ou Newman) pour la collection de tests

## 3. Compilation et tests

Depuis la racine du dépôt :

```bash
mvn --batch-mode clean verify
```

Le `pom.xml` racine agrège les modules REST, SOAP, notification, orchestrateur et frontend. Le build complet vérifie les tests unitaires/API de chaque module et produit le WAR du portail.

Pour le seul portail :

```bash
mvn -pl frontend-jsp -am package
```

Le fichier généré est `frontend-jsp/target/rh-portal.war`.

## 4. Démarrage des services

Lancer chaque commande dans un terminal séparé, depuis la racine du dépôt. Après compilation :

```bash
java -jar src/candidature-service/target/candidature-service.jar
java -jar src/entretien-service/target/entretien-service.jar
java -jar src/acces-materiel-service/target/acces-materiel-service.jar
java -jar src/onboarding-orchestrator/target/onboarding-orchestrator.jar
```

Ou lancer tout en une commande (build si nécessaire, services + portail Tomcat) :

```bash
./run-all.sh
```

`PORT_BASE=18081 ./run-all.sh` permet d'éviter un port 8081 occupé; `DEBUG_ENDPOINTS=true ./run-all.sh` active les routes `/debug/erreur`.

Ordre recommandé : candidature, entretien, SOAP, puis orchestrateur. `notification-service` est une bibliothèque de consommation d’événements appelée par l’orchestrateur (pas un serveur autonome à maintenir en écoute). Les valeurs par défaut sont les ports 8081 à 8084. Le service SOAP publie son WSDL sur `http://localhost:8083/ws/acces-materiel?wsdl`; l’orchestrateur expose `GET http://localhost:8084/health` et `POST http://localhost:8084/onboard`.

### Configuration

Les paramètres JVM `-DKEY=value` sont lus avant les variables d’environnement.

| Variable | Valeur par défaut | Module |
|---|---|---|
| `PORT` | 8081 / 8082 / 8083 / 8084 selon le service | Services |
| `DB_URL` | H2 fichier local | REST services |
| `SEED` | `true` | REST services |
| `CANDIDATURE_SERVICE_URL` | `http://localhost:8081` | entretien / orchestrateur / JSP proxy |
| `ENTRETIEN_SERVICE_URL` | `http://localhost:8082` | orchestrateur |
| `ACCES_MATERIEL_WSDL` | `http://localhost:8083/ws/acces-materiel?wsdl` | orchestrateur |
| `ONBOARDING_DB_URL` | valeur définie dans `persistence.xml` | orchestrateur |
| `ONBOARDING_SERVICE_URL` | `http://localhost:8084` | JSP proxy |

## 5. Déployer le frontend JSP

1. Compiler le WAR avec `mvn -pl frontend-jsp -am package`.
2. Copier `frontend-jsp/target/rh-portal.war` dans le répertoire `webapps/` de Tomcat 10.1.
3. Démarrer Tomcat et ouvrir `http://localhost:8080/rh-portal/`.
4. Démarrer les services REST et SOAP avant d’utiliser le portail.

`api.jsp` sert de proxy same-origin vers les services REST. Il n’expose que trois destinations configurées (`candidature`, `entretien`, `onboarding`) et bloque les chemins relatifs suspects. Pour un déploiement non local, définir les variables d’environnement du processus Tomcat : `CANDIDATURE_SERVICE_URL`, `ENTRETIEN_SERVICE_URL`, `ONBOARDING_SERVICE_URL`.

## 6. Parcours fonctionnel

1. Créer une offre (`POST /offres`).
2. Déposer une candidature (`POST /candidatures`).
3. Planifier un entretien (`POST /entretiens`). L’entretien-service vérifie la candidature auprès de candidature-service.
4. Enregistrer le feedback (`POST /entretiens/{id}/feedback`), puis la décision (`POST /entretiens/{id}/decision`).
5. Si la décision est `EMBAUCHER`, lancer l’onboarding (`POST /onboard`). L’orchestrateur vérifie à nouveau la décision avant de démarrer la saga.
6. En cas de succès, le statut de candidature devient `CONFIRMEE`. Si l’attribution du matériel échoue et que la révocation du compte réussit, la saga devient `COMPENSATED` et la candidature `ANNULEE`.
7. Si la compensation échoue, la saga devient `COMPENSATION_FAILED`, le champ `manualInterventionRequired` vaut `true` et la candidature reste `EMBAUCHE_EN_COURS` pour traitement manuel.

### Exemple — lancer l’onboarding

```bash
curl -i -X POST http://localhost:8084/onboard \
  -H 'Content-Type: application/json' \
  -d '{"candidatureId":"1","emailPro":"prenom.nom@entreprise.tn","role":"DEVELOPPEUR","typeMateriel":"PC-PORTABLE"}'
```

Test de compensation (stock simulé indisponible) : utiliser `"typeMateriel":"RUPTURE"`. Le service SOAP lève `MaterielIndisponibleFault`; l’orchestrateur tente ensuite `revoquerAcces`.

## 7. Contrats, tests et documentation

- Contrat REST : [`docs/api-contract.md`](docs/api-contract.md)
- Contrat SOAP : [`contracts/acces-materiel-contract.md`](contracts/acces-materiel-contract.md)
- WSDL/XSD : [`contracts/acces-materiel.wsdl`](contracts/acces-materiel.wsdl), [`contracts/acces-materiel.xsd`](contracts/acces-materiel.xsd)
- Collection Postman : [`postman/rh-soa-recrutement.postman_collection.json`](postman/rh-soa-recrutement.postman_collection.json)

Importer la collection dans Postman après avoir démarré les services concernés. Si le port 8081 est déjà occupé sur votre machine (cas de ce poste), les services tournent sur 18081–18084 : importer aussi `postman/rh-soa-recrutement.local.postman_environment.json` et le sélectionner, ou mettre à jour les variables `candidatureUrl`, `entretienUrl`, `soapUrl`, `onboardingUrl` de la collection. Newman :

```bash
# ports standards (8081-8084)
npx newman run postman/rh-soa-recrutement.postman_collection.json
# ports de repli (8081 occupé)
npx newman run postman/rh-soa-recrutement.postman_collection.json -e postman/rh-soa-recrutement.local.postman_environment.json
```

Les endpoints REST retournent du JSON et utilisent notamment 200, 201, 204, 400, 404, 405, 409 et 5xx selon les cas. Le détail des routes et des transitions de statut est décrit dans le contrat REST.

## 8. Données et limites connues

- Les services REST et l’orchestrateur utilisent chacun leur propre base H2 locale. Arrêter le service avant de supprimer ses fichiers `*.mv.db` pour réinitialiser les données.
- Le service SOAP stocke les comptes et matériels simulés en mémoire : les répétitions de provisioning avec le même payload sont idempotentes pendant la vie du processus, mais un redémarrage efface ces données.
- Le consommateur de notifications est un adaptateur local, pas un broker Kafka/RabbitMQ.
- Le flux de saga est compensatoire, pas une transaction distribuée ACID. `COMPENSATION_FAILED` est un état d’alerte nécessitant une intervention manuelle.
- Le frontend est une interface de démonstration ; il ne fournit pas encore d’authentification/autorisation RH. Ne pas exposer ce portail sur Internet sans contrôle d’accès, CSRF et durcissement du proxy.

## 9. Répartition du travail

À compléter avec les noms réels de l’équipe avant la remise. Proposition basée sur la séparation actuelle des modules :

| Rôle | Périmètre |
|---|---|
| Personne A | `candidature-service`, `entretien-service`, leurs bases H2, API REST et tests |
| Personne B | `acces-materiel-service` SOAP, `onboarding-orchestrator`, `notification-service`, contrat WSDL/XSD et tests de saga |
| Intégration / équipe | Maven reactor, CI, Postman, frontend JSP, diagrammes, README et rapport final |

**Avant la remise :** remplacer Personne A/B par les noms des membres et décrire la contribution effective de chacun.
