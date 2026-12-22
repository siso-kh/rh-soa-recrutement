# Integration notes against the live `main`

The live `main` branch was inspected before preparing this working tree. It is not identical to the uploaded Claude branch-tree snapshot.

Known reconciliation points:

1. `main` currently aggregates only `src/candidature-service` and `src/entretien-service`; the integration tree adds SOAP, notification, orchestrator and JSP modules.
2. `main`'s CI builds the two Java 17 REST modules and the standalone Person B modules separately. The integration tree replaces that split workflow with a complete Maven reactor build.
3. `main`'s onboarding module is Java 8 + Hibernate 5 + `javax.persistence`; the integration tree migrates it to Java 17 + Hibernate 7 + `jakarta.persistence`. This is intentional but must be validated as a migration, not treated as a no-op merge.
4. The old SOAP documentation describes structured response objects and `AccesExistantFault`, while the WSDL/Java contract returns strings and declares only `MaterielIndisponibleFault`. The corrected document follows the actual WSDL/Java implementation.
5. The feature branch must be created from the current `main`, and its POM, CI, README and module files reviewed together. Do not apply the Claude patch blindly or overwrite unrelated updates.

The GitHub integration returned HTTP 403 (`Resource not accessible by integration`) when attempting to create the requested feature branch. No branch, commit or pull request was created, and `main` was not modified. This folder is the prepared integration working tree for a maintainer with repository write access to push on a new branch and open the draft PR.
