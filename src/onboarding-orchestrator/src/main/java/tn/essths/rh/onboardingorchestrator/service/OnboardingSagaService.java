package tn.essths.rh.onboardingorchestrator.service;

import java.util.HashMap;
import java.util.Map;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import tn.essths.rh.notificationservice.NotificationConsumer;
import tn.essths.rh.notificationservice.OnboardingEvent;
import tn.essths.rh.onboardingorchestrator.model.OnboardingSaga;
import tn.essths.rh.onboardingorchestrator.model.SagaStatus;

public class OnboardingSagaService {

    private final EntityManagerFactory emf;
    private final Provisioning soapClient;
    private final NotificationConsumer notificationConsumer;

    public OnboardingSagaService(String wsdlUrl) throws Exception {
        this(new SoapProvisioningClient(wsdlUrl), new NotificationConsumer(), databaseSettingsFromEnvironment());
    }

    /** Used by the tests: any Provisioning, any NotificationConsumer, any JPA settings (for example an in-memory database). */
    public OnboardingSagaService(Provisioning provisioning, NotificationConsumer notifier, Map<String, Object> jpaSettings) {
        this.emf = Persistence.createEntityManagerFactory("onboardingPU", jpaSettings);
        this.soapClient = provisioning;
        this.notificationConsumer = notifier;
    }

    private static Map<String, Object> databaseSettingsFromEnvironment() {
        Map<String, Object> overrides = new HashMap<String, Object>();
        String dbUrl = System.getenv("ONBOARDING_DB_URL");
        String dbUser = System.getenv("ONBOARDING_DB_USER");
        String dbPass = System.getenv("ONBOARDING_DB_PASS");
        if (dbUrl != null && !dbUrl.isEmpty()) {
            overrides.put("jakarta.persistence.jdbc.url", dbUrl);
        }
        if (dbUser != null && !dbUser.isEmpty()) {
            overrides.put("jakarta.persistence.jdbc.user", dbUser);
        }
        if (dbPass != null) {
            overrides.put("jakarta.persistence.jdbc.password", dbPass);
        }
        return overrides;
    }

    /** Reads a saga back from the database (used to check what was really saved). */
    public OnboardingSaga find(long id) {
        EntityManager em = emf.createEntityManager();
        try {
            return em.find(OnboardingSaga.class, id);
        } finally {
            em.close();
        }
    }

    public OnboardingSaga executeOnboarding(String candidatureId, String emailPro, String role, String typeMateriel) {
        EntityManager em = emf.createEntityManager();
        OnboardingSaga saga = new OnboardingSaga();
        saga.setCandidatureId(candidatureId);
        saga.setEmailPro(emailPro);
        saga.setRole(role);
        saga.setTypeMateriel(typeMateriel);
        saga.setStatus(SagaStatus.PENDING);

        em.getTransaction().begin();
        em.persist(saga);
        em.getTransaction().commit();

        try {
            updateStatus(em, saga, SagaStatus.PROVISIONING, null);
            String accesId = soapClient.creerAcces(candidatureId, emailPro, role);
            // Persist the external side-effect checkpoint before starting the next remote call.
            // If the process crashes after this commit, recovery can still identify the account to revoke.
            saga.setAccesId(accesId);
            persistCheckpoint(em, saga);

            String materielId = soapClient.attribuerMateriel(candidatureId, typeMateriel);
            saga.setMaterielId(materielId);

            updateStatus(em, saga, SagaStatus.COMPLETED, null);
            notificationConsumer.onEvent(new OnboardingEvent(
                "OnboardingConfirme",
                candidatureId,
                emailPro,
                "accesId=" + accesId + ", matId=" + materielId
            ));
        } catch (Exception ex) {
            saga.setLastError(ex.getMessage());
            if (saga.getAccesId() != null) {
                try {
                    soapClient.revoquerAcces(saga.getAccesId(), "Compensation: " + ex.getMessage());
                    updateStatus(em, saga, SagaStatus.COMPENSATED, ex.getMessage());
                    notificationConsumer.onEvent(new OnboardingEvent(
                        "OnboardingAnnule", candidatureId, emailPro,
                        "Compensated after " + ex.getMessage()
                    ));
                } catch (Exception compensationError) {
                    String detail = "Provisioning failed: " + ex.getMessage()
                        + "; compensation failed: " + compensationError.getMessage();
                    updateStatus(em, saga, SagaStatus.COMPENSATION_FAILED, detail);
                }
            } else {
                updateStatus(em, saga, SagaStatus.FAILED, ex.getMessage());
            }
        } finally {
            em.close();
        }
        return saga;
    }

    private void persistCheckpoint(EntityManager em, OnboardingSaga saga) {
        em.getTransaction().begin();
        em.merge(saga);
        em.getTransaction().commit();
    }

    private void updateStatus(EntityManager em, OnboardingSaga saga, SagaStatus status, String error) {
        em.getTransaction().begin();
        saga.setStatus(status);
        if (error != null) {
            saga.setLastError(error);
        }
        em.merge(saga);
        em.getTransaction().commit();
    }

    public void close() {
        if (emf.isOpen()) {
            emf.close();
        }
    }
}