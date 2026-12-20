package tn.essths.rh.onboardingorchestrator.service;

import java.util.HashMap;
import java.util.Map;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.Persistence;
import tn.essths.rh.notificationservice.NotificationConsumer;
import tn.essths.rh.notificationservice.OnboardingEvent;
import tn.essths.rh.onboardingorchestrator.model.OnboardingSaga;
import tn.essths.rh.onboardingorchestrator.model.SagaStatus;

public class OnboardingSagaService {

    private final EntityManagerFactory emf;
    private final SoapProvisioningClient soapClient;
    private final NotificationConsumer notificationConsumer;

    public OnboardingSagaService(String wsdlUrl) throws Exception {
        Map<String, Object> overrides = new HashMap<String, Object>();
        String dbUrl = System.getenv("ONBOARDING_DB_URL");
        String dbUser = System.getenv("ONBOARDING_DB_USER");
        String dbPass = System.getenv("ONBOARDING_DB_PASS");
        if (dbUrl != null && !dbUrl.isEmpty()) {
            overrides.put("javax.persistence.jdbc.url", dbUrl);
        }
        if (dbUser != null && !dbUser.isEmpty()) {
            overrides.put("javax.persistence.jdbc.user", dbUser);
        }
        if (dbPass != null) {
            overrides.put("javax.persistence.jdbc.password", dbPass);
        }
        this.emf = Persistence.createEntityManagerFactory("onboardingPU", overrides);
        this.soapClient = new SoapProvisioningClient(wsdlUrl);
        this.notificationConsumer = new NotificationConsumer();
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
            saga.setAccesId(accesId);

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
                soapClient.revoquerAcces(saga.getAccesId(), "Compensation: " + ex.getMessage());
                updateStatus(em, saga, SagaStatus.COMPENSATED, ex.getMessage());
                notificationConsumer.onEvent(new OnboardingEvent(
                    "OnboardingAnnule",
                    candidatureId,
                    emailPro,
                    "Compensated after " + ex.getMessage()
                ));
            } else {
                updateStatus(em, saga, SagaStatus.FAILED, ex.getMessage());
            }
        } finally {
            em.close();
        }
        return saga;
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