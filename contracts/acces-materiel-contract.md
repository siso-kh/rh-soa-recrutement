# Contrat SOAP — `acces-materiel-service` (service hérité simulé)

Ce contrat est la référence d’intégration SOAP. Le WSDL/XSD versionné dans ce dossier prévaut sur toute description narrative.

- Namespace : `http://rh.essths.tn/soap/acces-materiel`
- Endpoint local : `http://localhost:8083/ws/acces-materiel`
- WSDL : `http://localhost:8083/ws/acces-materiel?wsdl`
- Binding : SOAP 1.1, document/literal.

## Opérations

| Opération | Paramètres | Réponse WSDL | Effet métier |
|---|---|---|---|
| `creerAcces` | `candidatureId`, `emailPro`, `role` | `return: xsd:string` | Crée un compte et retourne son identifiant (`ACC-…`). |
| `attribuerMateriel` | `candidatureId`, `typeMateriel` | `return: xsd:string` | Attribue un matériel et retourne son identifiant (`MAT-…`). |
| `revoquerAcces` | `accesId`, `motif` | `return: xsd:string` | Révoque le compte et retourne une chaîne de confirmation (`REVOQUE:…`). |

Les réponses sont des chaînes simples, pas des objets XML structurés. Le client doit donc traiter `return` comme un identifiant ou un message opaque.

## Faute métier déclarée

`attribuerMateriel` peut lever `MaterielIndisponibleFault` lorsque le type demandé est vide ou que le stock simulé est indisponible (valeur de démonstration `RUPTURE`). Cette faute est déclarée dans l’interface Java et le WSDL/XSD.

Aucune faute `AccesExistantFault` n’est actuellement déclarée ou implémentée : elle ne fait donc pas partie du contrat V1. Dans la simulation, répéter `creerAcces` ou `attribuerMateriel` avec la même candidature et les mêmes paramètres retourne le même identifiant pendant la durée de vie du processus SOAP. Une répétition avec des paramètres différents produit une faute SOAP générique. Cette idempotence reste volatile : elle n’est pas conservée après le redémarrage du service.

## Limites de la simulation

Les données du service SOAP sont conservées en mémoire dans cette version de démonstration. Un redémarrage efface les comptes et attributions simulés. Ce service reproduit un système hérité pour le projet pédagogique ; il ne constitue pas un système IAM ou de gestion de parc réel.
