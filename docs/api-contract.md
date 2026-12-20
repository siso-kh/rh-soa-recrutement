# REST contract: candidature-service and entretien-service

Owner: Person A. Person B reads this to call the two services from `onboarding-orchestrator`.
If something here has to change, change it here first and tell the other person.

## Conventions

| Topic | Rule |
|---|---|
| Format | JSON, UTF-8, `Content-Type: application/json` |
| Dates | ISO local date-time without zone: `2026-12-21T10:00:00` |
| Ids | numbers (`Long`) |
| Enum values | upper case with underscores. Requests also accept lower case. |
| Messages | `message` fields are in French |
| Base URLs | candidature-service `http://localhost:8081`, entretien-service `http://localhost:8082` |
| Proposed ports for B | acces-materiel-service 8083, onboarding-orchestrator 8084, notification-service 8085 |

### Status codes

| Code | Used for |
|---|---|
| 200 | Read or update succeeded |
| 201 | Created. A `Location` header holds the new resource path. |
| 204 | Deleted. No body. |
| 400 | Bad input: invalid JSON, failed validation, bad id or query value |
| 404 | The resource, or a resource it references, does not exist |
| 405 | Right path, wrong method. An `Allow` header lists the right ones. |
| 409 | Valid request, but the current state forbids it (invalid status change, duplicate, closed job posting) |
| 500 | Unexpected bug. The body never contains a stack trace. |
| 502, 503 | entretien-service only: candidature-service answered badly (502) or did not answer (503) |

### Error body

Every error, from every route, has this shape:

```json
{
  "timestamp": "2026-12-20T04:41:30.066420984Z",
  "status": 409,
  "error": "Conflict",
  "code": "TRANSITION_INVALIDE",
  "message": "Passage de ANNULEE à CONFIRMEE interdit",
  "details": ["optional, only on 400 VALIDATION_ECHOUEE: one line per bad field"],
  "path": "/candidatures/4/statut"
}
```

Branch on `code`, not on `message`.

## Candidature status lifecycle (shared by the whole team)

```
EN_ATTENTE ──► ENTRETIEN_PLANIFIE ──► EMBAUCHE_EN_COURS ──► CONFIRMEE
    │                │  ▲                    │
    │                │  └── EN_ATTENTE       └──► ANNULEE   (compensation)
    ├──► REFUSEE     ├──► REFUSEE
    └──► ANNULEE     └──► ANNULEE
```

| From | Allowed next |
|---|---|
| `EN_ATTENTE` | `ENTRETIEN_PLANIFIE`, `REFUSEE`, `ANNULEE` |
| `ENTRETIEN_PLANIFIE` | `EN_ATTENTE`, `EMBAUCHE_EN_COURS`, `REFUSEE`, `ANNULEE` |
| `EMBAUCHE_EN_COURS` | `CONFIRMEE`, `ANNULEE` |
| `CONFIRMEE`, `ANNULEE`, `REFUSEE` | none (final) |

Asking for the status a candidature already has returns 200 and changes nothing. A retry after a timeout is therefore safe.

`REFUSEE` is an addition to the list in the project plan: it is the outcome of a "refuse" decision.

## candidature-service (port 8081)

### Job postings: `/offres`

| Method | Path | Success | Errors |
|---|---|---|---|
| GET | `/offres?statut=&departement=` | 200 list | 400 bad `statut` |
| POST | `/offres` | 201 | 400 |
| GET | `/offres/{id}` | 200 | 400, 404 |
| PUT | `/offres/{id}` | 200 | 400, 404 |
| DELETE | `/offres/{id}` | 204 | 404, 409 `OFFRE_UTILISEE` (it has candidatures) |

Request: `{"titre":"Développeur Java","description":"...","departement":"IT","statut":"OUVERTE"}`. `titre` is required. `statut` is `OUVERTE` (default) or `FERMEE`.

Response: `{"id":1,"titre":"...","description":"...","departement":"IT","statut":"OUVERTE","datePublication":"2026-12-20T04:41:30"}`

### Applications: `/candidatures`

| Method | Path | Success | Errors |
|---|---|---|---|
| GET | `/candidatures?statut=&offreId=&email=` | 200 list | 400 |
| POST | `/candidatures` | 201 | 400, 404 `OFFRE_INTROUVABLE`, 409 `OFFRE_FERMEE`, 409 `CANDIDATURE_EXISTANTE` |
| GET | `/candidatures/{id}` | 200 | 400, 404 |
| PUT | `/candidatures/{id}` | 200 | 400, 404, 409 `CANDIDATURE_VERROUILLEE` (only while `EN_ATTENTE`) |
| PUT | `/candidatures/{id}/statut` | 200 | 400, 404, 409 `TRANSITION_INVALIDE` |
| DELETE | `/candidatures/{id}` | 204 | 404, 409 `CANDIDATURE_NON_SUPPRIMABLE` (`EMBAUCHE_EN_COURS`, `CONFIRMEE`) |

Create request: `{"offreId":1,"nom":"Ben Salah","prenom":"Ahmed","email":"ahmed@example.com","telephone":"+216 20 111 222","cvUrl":"https://...","message":"..."}`. `offreId`, `nom`, `prenom`, `email` are required. One person (same e-mail) can apply to a posting once.

Status change request: `{"statut":"EMBAUCHE_EN_COURS","commentaire":"optional note, kept on the candidature"}`

Response:

```json
{
  "id": 1, "offreId": 1, "offreTitre": "Développeur Java Backend",
  "nom": "Ben Salah", "prenom": "Ahmed", "email": "ahmed@example.com",
  "telephone": "+216 20 111 222", "cvUrl": null, "message": null,
  "statut": "EN_ATTENTE", "commentaire": null,
  "dateCandidature": "2026-12-20T04:41:30", "dateMiseAJour": "2026-12-20T04:41:30"
}
```

## entretien-service (port 8082)

### Interviewers: `/intervieweurs`

| Method | Path | Success | Errors |
|---|---|---|---|
| GET | `/intervieweurs?actif=true` | 200 list | 400 |
| POST | `/intervieweurs` | 201 | 400, 409 `INTERVIEWEUR_EXISTANT` (same e-mail) |
| GET | `/intervieweurs/{id}` | 200 | 400, 404 |
| PUT | `/intervieweurs/{id}` | 200 | 400, 404, 409 |
| DELETE | `/intervieweurs/{id}` | 204 | 404, 409 `INTERVIEWEUR_UTILISE` (deactivate instead) |

Request: `{"nom":"Haddad","prenom":"Rim","email":"rim@entreprise.tn","poste":"Responsable RH","actif":true}`. `actif` defaults to `true`.

### Interviews: `/entretiens`

| Method | Path | Success | Errors |
|---|---|---|---|
| GET | `/entretiens?candidatureId=&intervieweurId=&statut=&decision=` | 200 list | 400 |
| POST | `/entretiens` | 201 | 400, 404 `CANDIDATURE_INTROUVABLE` or `INTERVIEWEUR_INTROUVABLE`, 409, 502, 503 |
| GET | `/entretiens/{id}` | 200 | 400, 404 |
| PUT | `/entretiens/{id}` | 200 | 400, 404, 409 |
| DELETE | `/entretiens/{id}` | 204 | 404, 409 `ENTRETIEN_NON_SUPPRIMABLE` (already held) |
| POST | `/entretiens/{id}/annuler` | 200 | 404, 409 `ENTRETIEN_NON_ANNULABLE` |
| POST | `/entretiens/{id}/feedback` | 200 | 400, 404, 409 |
| POST | `/entretiens/{id}/decision` | 200 | 400, 404, 409 `FEEDBACK_REQUIS`, `DECISION_DEJA_PRISE` |

Schedule request: `{"candidatureId":1,"intervieweurId":1,"dateHeure":"2026-12-21T10:00:00","dureeMinutes":45,"lieu":"Salle B2"}`. `dureeMinutes` is 15 to 240 and defaults to 45. `dateHeure` must be in the future.

On `POST /entretiens`, entretien-service:
1. calls `GET /candidatures/{id}` on candidature-service (404 there gives 404 here, no answer gives 503);
2. requires the candidature to be `EN_ATTENTE` or `ENTRETIEN_PLANIFIE` (409 `CANDIDATURE_NON_ELIGIBLE` otherwise);
3. requires an active interviewer who is free for the slot (409 `INTERVIEWEUR_INACTIF`, `INTERVIEWEUR_OCCUPE`) and no other planned interview for this candidature (409 `ENTRETIEN_DEJA_PLANIFIE`);
4. saves, then moves the candidature to `ENTRETIEN_PLANIFIE`.

Step 4 is best effort: if candidature-service is down at that moment, the interview stays saved and a warning is logged.

Feedback request: `{"note":5,"feedback":"Excellent niveau technique"}` (`note` 1 to 5). The interview becomes `REALISE`.

Decision request: `{"decision":"EMBAUCHER","commentaire":"..."}` where `decision` is `EMBAUCHER` or `REFUSER`. It needs feedback first and can be taken once.
- `REFUSER` moves the candidature to `REFUSEE`.
- `EMBAUCHER` changes nothing in candidature-service. The orchestrator moves the candidature on.

Response:

```json
{
  "id": 1, "candidatureId": 1, "intervieweurId": 1, "intervieweurNom": "Rim Haddad",
  "dateHeure": "2026-12-21T10:00:00", "dureeMinutes": 45, "lieu": "Salle B2",
  "statut": "PLANIFIE", "note": null, "feedback": null,
  "decision": "EN_ATTENTE", "commentaireDecision": null, "dateDecision": null
}
```

Interview `statut`: `PLANIFIE`, `REALISE`, `ANNULE`. `decision`: `EN_ATTENTE`, `EMBAUCHER`, `REFUSER`.

## Cheat sheet for onboarding-orchestrator (Person B)

| Step | Call | Expect |
|---|---|---|
| Is the candidate approved? | `GET http://localhost:8082/entretiens?candidatureId={id}&decision=EMBAUCHER` | 200 and a non-empty list |
| Is the candidature in the right state? | `GET http://localhost:8081/candidatures/{id}` | `statut` is `ENTRETIEN_PLANIFIE` |
| Start onboarding | `PUT /candidatures/{id}/statut` `{"statut":"EMBAUCHE_EN_COURS"}` | 200 |
| SOAP provisioning succeeded | `PUT /candidatures/{id}/statut` `{"statut":"CONFIRMEE"}` | 200 |
| SOAP provisioning failed (compensation) | `PUT /candidatures/{id}/statut` `{"statut":"ANNULEE","commentaire":"<fault>"}` | 200 |

Retries are safe: the same status twice gives 200. A 409 `TRANSITION_INVALIDE` means someone else already moved the candidature, so stop and read it again.

## Needed from Person B

- The WSDL for `acces-materiel-service`, committed under `docs/contract/` so the Postman SOAP requests can be written.
- The event names and payloads that `notification-service` consumes.
