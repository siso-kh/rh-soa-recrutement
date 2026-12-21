# Recrutement et intégration RH (SOA et services web)

École Supérieure des Sciences et de la Technologie de Hammam Sousse, 3ème année LI, 2026-2027.

A hiring flow built as small services: an application, an interview, a hiring decision, then access and equipment created by a legacy SOAP service. REST services and the SOAP service live side by side, and a saga in the orchestrator undoes partial work when provisioning fails.

## Services

| Service | Type | Port | Owner | What it does |
|---|---|---|---|---|
| `candidature-service` | REST | 8081 | Person A | Job postings, applications, application status |
| `entretien-service` | REST | 8082 | Person A | Interviewers, interview scheduling, feedback, final decision |
| `acces-materiel-service` | SOAP (WSDL) | 8083 (proposed) | Person B | Legacy IT/HR provisioning: `creerAcces`, `attribuerMateriel`, `revoquerAcces` |
| `onboarding-orchestrator` | REST + saga | 8084 (proposed) | Person B | Runs the hiring flow, calls the SOAP service, compensates on failure |
| `notification-service` | Event consumer | 8085 (proposed) | Person B | Reads hiring events, simulates e-mails |

The exact REST contract (endpoints, JSON, status codes, error format, status lifecycle) is in [`docs/api-contract.md`](docs/api-contract.md). The sequence diagram of the critical flow, with its failure paths, is in [`docs/diagrams/sequence-onboarding.mmd`](docs/diagrams/sequence-onboarding.mmd).

## Repository layout

```
pom.xml                       parent: lists the modules, pins dependency versions
.gitignore  .gitattributes    repository rules
README.md
docs/                         api-contract.md, diagrams/
postman/                      Postman collection
src/
  candidature-service/        Person A    (Java 17 Maven module)
  entretien-service/          Person A    (Java 17 Maven module)
acces-materiel-service/       Person B    (standalone Java 8 Maven project)
onboarding-orchestrator/      Person B    (standalone Java 8 Maven project)
notification-service/         Person B    (standalone Java 8 Maven project)
```

Inside each service, the layers are the ones the assignment asks for:

```
tn.essths.rh.<service>
  model/       JPA entities, enums, dto/ (request and response records)
  service/     business rules and transactions
  resource/    HTTP: RestRouter and one *Resource class per URL family
  client/      calls to another service (entretien-service only)
  util/        Json, Config
  App, Main    start-up
src/main/resources/META-INF/persistence.xml
```

## Requirements

- JDK 17 or newer for the REST services; JDK 8 for the standalone SOAP/onboarding services
- Maven 3.9 or newer
- Postman (to run the collection)

## Build

From the repository root:

```bash
mvn clean package
```

This builds and tests the two Java 17 REST modules declared in the root Maven reactor: `candidature-service` and `entretien-service`.

The SOAP, notification, and onboarding projects are standalone Java 8 Maven projects. Build and test them in dependency order (the orchestrator uses the access and notification artifacts):

```bash
(cd acces-materiel-service && mvn clean install)
(cd notification-service && mvn clean install)
(cd onboarding-orchestrator && mvn clean verify)
```

GitHub Actions runs both build groups on pushes to `main` and pull requests targeting `main`.

## Run

Open one terminal per service, at the repository root.

Ubuntu or macOS:

```bash
java -jar src/candidature-service/target/candidature-service.jar
java -jar src/entretien-service/target/entretien-service.jar
```

Windows (PowerShell):

```powershell
java -jar src\candidature-service\target\candidature-service.jar
java -jar src\entretien-service\target\entretien-service.jar
```

Start `candidature-service` first: `entretien-service` calls it when an interview is scheduled.

Settings are read from `-Dkey=value` first, then from environment variables:

| Setting | Default | Meaning |
|---|---|---|
| `PORT` | 8081 / 8082 | HTTP port |
| `DB_URL` | `jdbc:h2:file:./data/<service>-db` | JDBC URL of the service's own database |
| `SEED` | `true` | Insert demo data when the database is empty |
| `CANDIDATURE_SERVICE_URL` | `http://localhost:8081` | entretien-service only |
| `DEBUG_ENDPOINTS` | `false` | `true` adds `GET /debug/erreur`, which always answers 500 (for the demo and Postman) |

Bash example: `DEBUG_ENDPOINTS=true java -jar ...`. PowerShell example: `$env:DEBUG_ENDPOINTS="true"; java -jar ...`.

### From Eclipse (Ubuntu)

File, Import, Maven, Existing Maven Projects, choose the repository root. Open `Main.java` of a service, Run As, Java Application. Set environment variables in Run Configurations, Environment tab.

### From VS Code (Windows)

Open the repository root with the Extension Pack for Java. Open `Main.java` of a service and use Run above `main`.

## Demo data

With `SEED=true` on an empty database:

- candidature-service: 3 job postings (the third is closed) and 3 applications, ids 1 to 3
- entretien-service: 2 interviewers, ids 1 and 2

## Database per service

Each service owns one H2 database in `./data/`, described by its own `persistence.xml` (persistence unit `candidaturePU` or `entretienPU`, Hibernate, `hbm2ddl.auto=update`). No service reads another's tables: they talk through REST.

| Service | Database file | Tables |
|---|---|---|
| candidature-service | `data/candidature-db` | `offre_emploi`, `candidature` |
| entretien-service | `data/entretien-db` | `intervieweur`, `entretien` |

Reset a service's data: stop it and delete its `data/<service>-db.mv.db` file. To use MySQL or PostgreSQL instead, change the four `jakarta.persistence.jdbc.*` properties in `persistence.xml` and replace the `h2` dependency in the service's `pom.xml`.

## Try it

Ids below assume the demo data on a fresh database.

Schedule an interview for application 1. The date must be in the future, so change it if `2027-01-12` has already passed:

```bash
curl -i -X POST http://localhost:8082/entretiens \
  -H "Content-Type: application/json" \
  -d '{"candidatureId":1,"intervieweurId":1,"dateHeure":"2027-01-12T10:00:00","dureeMinutes":45,"lieu":"Salle B2"}'
```

```
HTTP/1.1 201 Created
Location: /entretiens/1

{"id":1,"candidatureId":1,"intervieweurId":1,"intervieweurNom":"Rim Haddad",
 "dateHeure":"2027-01-12T10:00:00","dureeMinutes":45,"lieu":"Salle B2","statut":"PLANIFIE",
 "note":null,"feedback":null,"decision":"EN_ATTENTE","commentaireDecision":null,"dateDecision":null}
```

entretien-service has also moved application 1 to `ENTRETIEN_PLANIFIE`:

```bash
curl http://localhost:8081/candidatures/1
```

Record the feedback, then decide:

```bash
curl -X POST http://localhost:8082/entretiens/1/feedback -H "Content-Type: application/json" \
  -d '{"note":5,"feedback":"Excellent niveau technique"}'
curl -X POST http://localhost:8082/entretiens/1/decision -H "Content-Type: application/json" \
  -d '{"decision":"EMBAUCHER","commentaire":"Embauche validée"}'
```

Ask what the orchestrator asks, "is this hire approved?":

```bash
curl "http://localhost:8082/entretiens?candidatureId=1&decision=EMBAUCHER"
```

Move an application along its lifecycle, as the orchestrator does:

```bash
curl -X PUT http://localhost:8081/candidatures/1/statut -H "Content-Type: application/json" \
  -d '{"statut":"EMBAUCHE_EN_COURS"}'
```

### Errors

Every error has the same JSON shape. Example, an illegal status change on an application that is still `EN_ATTENTE`:

```bash
curl -i -X PUT http://localhost:8081/candidatures/2/statut -H "Content-Type: application/json" -d '{"statut":"CONFIRMEE"}'
```

```
HTTP/1.1 409 Conflict

{"timestamp":"2026-12-20T04:41:30.066420984Z","status":409,"error":"Conflict","code":"TRANSITION_INVALIDE",
 "message":"Passage de EN_ATTENTE à CONFIRMEE interdit","path":"/candidatures/2/statut"}
```

| Code | Meaning in these services |
|---|---|
| 200, 201, 204 | Success, created (with `Location`), deleted |
| 400 | Invalid JSON, failed validation (`details` lists each field), bad id or query value |
| 404 | Resource or referenced resource not found |
| 405 | Wrong method (`Allow` header lists the right ones) |
| 409 | State conflict: invalid status change, duplicate, closed posting, interviewer already booked |
| 500 | Unexpected bug, generic message, details only in the server log |
| 502, 503 | entretien-service could not use candidature-service |

## Tests

Automated, in each service's `src/test`: they start the real service on a random port with an in-memory database and call it over HTTP.

```bash
mvn test
```

Postman: import `postman/rh-soa-recrutement.postman_collection.json`, start both services (with `DEBUG_ENDPOINTS=true` for the two 500 requests), then run the whole collection with the Collection Runner, in order. It covers 200, 201, 204, 400, 404, 405, 409 and 500. The SOAP folder is filled in by Person B once the WSDL is fixed.

To run it from a terminal: `npx newman run postman/rh-soa-recrutement.postman_collection.json`.

## Failure demo

1. Stop `candidature-service`.
2. `POST /entretiens` on entretien-service answers `503 SERVICE_CANDIDATURE_INDISPONIBLE`, with nothing saved.
3. Start it again and repeat: `201`.

The provisioning failure (SOAP fault, then compensation) is demonstrated through `onboarding-orchestrator`.

## Working together

- Make changes on a branch and open a pull request to `main`; coordinate edits to shared configuration and documentation.
- The root `pom.xml` aggregates only the two Java 17 REST services. The SOAP, notification, and onboarding projects are built separately as described above.
- Before merging, require both GitHub Actions checks (REST and standalone services) to pass. Configure them as required status checks in the repository's branch protection settings to enforce this.
- Test on both Ubuntu (Eclipse) and Windows (VS Code) now and then. `.gitattributes` keeps line endings consistent.

<!-- Person B: add your services' build, run, URLs and sample requests below this line. -->
