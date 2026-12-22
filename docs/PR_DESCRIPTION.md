# Draft PR: Integrate RH recruitment SOA, onboarding saga and JSP portal

## Summary

Integrates the Person B services into the root Maven reactor and completes the RH workflow with a JSP portal and an HTTP entry point for the onboarding saga.

## Changes

- Aggregate the two existing REST modules, SOAP access/equipment service, notification consumer, onboarding orchestrator and JSP WAR under the root Maven project.
- Standardize the build on Java 17+ and Jakarta Persistence for the orchestrator; retain the legacy SOAP `javax.jws` API through the JAX-WS 2.3 runtime.
- Correct the SOAP Markdown contract so it matches the WSDL/XSD: operation returns are `xsd:string`; only `MaterielIndisponibleFault` is declared.
- Persist the generated `accesId` immediately after the external `creerAcces` side effect; make SOAP create/assign retries idempotent for the same candidature and payload during the SOAP process lifetime.
- Record failed compensation as `COMPENSATION_FAILED`, preserve the access ID and expose `manualInterventionRequired=true` rather than leaving the saga in `PROVISIONING`.
- Add an orchestrator REST API: `GET /health`, `POST /onboard`. It verifies an `EMBAUCHER` decision, advances the candidature lifecycle and coordinates the SOAP saga.
- Add a JSP RH portal for offers, candidatures, interviews, feedback/decision and onboarding; the JSP proxy is restricted to configured service targets.
- Complete README, REST/SOAP contract notes, Postman onboarding examples and Mermaid architecture/sequence diagrams.

## Validation performed

- All Maven POM and XML configuration files parse successfully.
- WSDL/XSD parse successfully as XML.
- Postman collection parses successfully as JSON.
- GitHub Actions workflow parses as YAML.
- Maven compilation, unit tests, Tomcat JSP compilation and live end-to-end tests have **not** been run in this environment because Maven is unavailable. CI must pass before merging.

## Review checklist

- [ ] `mvn --batch-mode clean verify` passes on JDK 17 and 21.
- [ ] Deploy `rh-portal.war` to Tomcat 10.1 and verify the JSP proxy against all three API targets.
- [ ] Run the complete Postman collection against started services.
- [ ] Demonstrate success, equipment failure with successful compensation, and failed compensation/manual intervention.
- [ ] Confirm the team member names and actual work distribution in README/report.
- [ ] Review the Java 8 → Java 17 and Hibernate 5/`javax.persistence` → Hibernate 7/`jakarta.persistence` migration before merging.

## Risk notes

This is a feature integration, not a production deployment. The SOAP provider is an in-memory simulation, notifications are an in-process consumer, and the JSP portal has no authentication/authorization or CSRF protection. Do not expose it publicly without security work.
