# Contrat SOAP - acces-materiel-service (Legacy)

- Namespace cible: `http://rh.essths.tn/soap/acces-materiel`
- Port / Endpoint local prévu: `http://localhost:8083/ws/acces-materiel?wsdl`

## Opérations
1. `creerAcces(candidatureId, emailPro, role)` -> `{ accesId, statut }`
2. `attribuerMateriel(candidatureId, typeMateriel)` -> `{ materielId, modele, statut }`
3. `revoquerAcces(accesId, motif)` -> `{ accesId, statut: "REVOQUE" }`

## Fautes métier (SOAP Faults)
- `AccesExistantFault` : compte déjà actif pour ce candidat
- `MaterielIndisponibleFault` : stock matériel épuisé ou type invalide (déclenche compensation / rollback)