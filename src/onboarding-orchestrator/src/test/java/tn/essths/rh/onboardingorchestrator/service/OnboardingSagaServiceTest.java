package tn.essths.rh.onboardingorchestrator.service;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import tn.essths.rh.notificationservice.NotificationConsumer;
import tn.essths.rh.notificationservice.OnboardingEvent;
import tn.essths.rh.onboardingorchestrator.model.OnboardingSaga;
import tn.essths.rh.onboardingorchestrator.model.SagaStatus;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Saga logic against a real in-memory database, with a fake legacy SOAP system. */
public class OnboardingSagaServiceTest {

    /** Scripted stand-in for acces-materiel-service. */
    private static class FakeProvisioning implements Provisioning {
        final List<String> calls = new ArrayList<String>();
        boolean accesFails;
        boolean materielFails;
        boolean compensationFails;

        @Override
        public String creerAcces(String candidatureId, String emailPro, String role) {
            calls.add("creerAcces:" + candidatureId);
            if (accesFails) {
                throw new IllegalStateException("AccesInvalideFault");
            }
            return "ACC-1";
        }

        @Override
        public String attribuerMateriel(String candidatureId, String typeMateriel) throws Exception {
            calls.add("attribuerMateriel:" + candidatureId);
            if (materielFails) {
                throw new Exception("MaterielIndisponibleFault");
            }
            return "MAT-1";
        }

        @Override
        public String revoquerAcces(String accesId, String motif) {
            calls.add("revoquerAcces:" + accesId);
            if (compensationFails) throw new IllegalStateException("SOAP unavailable during compensation");
            return "REVOQUE:" + accesId;
        }
    }

    /** Remembers the event types instead of printing them. */
    private static class RecordingNotifier extends NotificationConsumer {
        final List<String> types = new ArrayList<String>();

        @Override
        public void onEvent(OnboardingEvent event) {
            types.add(event.getEventType());
        }
    }

    private FakeProvisioning provisioning;
    private RecordingNotifier notifier;
    private OnboardingSagaService service;

    @Before
    public void setUp() {
        provisioning = new FakeProvisioning();
        notifier = new RecordingNotifier();
        Map<String, Object> jpa = new HashMap<String, Object>();
        jpa.put("jakarta.persistence.jdbc.url", "jdbc:h2:mem:saga-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        service = new OnboardingSagaService(provisioning, notifier, jpa);
    }

    @After
    public void tearDown() {
        service.close();
    }

    @Test
    public void happyPathCompletesAndAnnouncesTheHire() {
        OnboardingSaga saga = service.executeOnboarding("CAND-1", "amina@rh.tn", "DEV", "PC-PORTABLE");

        assertEquals(SagaStatus.COMPLETED, saga.getStatus());
        assertEquals("ACC-1", saga.getAccesId());
        assertEquals("MAT-1", saga.getMaterielId());
        assertEquals(2, provisioning.calls.size());
        assertEquals(1, notifier.types.size());
        assertEquals("OnboardingConfirme", notifier.types.get(0));

        OnboardingSaga saved = service.find(saga.getId());
        assertEquals(SagaStatus.COMPLETED, saved.getStatus());
        assertEquals("ACC-1", saved.getAccesId());
        assertEquals("MAT-1", saved.getMaterielId());
        assertNull(saved.getLastError());
    }

    @Test
    public void equipmentFaultUndoesTheAccessAndIsRecorded() {
        provisioning.materielFails = true;

        OnboardingSaga saga = service.executeOnboarding("CAND-2", "karim@rh.tn", "QA", "RUPTURE");

        assertEquals(SagaStatus.COMPENSATED, saga.getStatus());
        assertTrue(provisioning.calls.contains("revoquerAcces:ACC-1"));
        assertEquals(1, notifier.types.size());
        assertEquals("OnboardingAnnule", notifier.types.get(0));

        OnboardingSaga saved = service.find(saga.getId());
        assertEquals(SagaStatus.COMPENSATED, saved.getStatus());
        assertEquals("ACC-1", saved.getAccesId());
        assertNull(saved.getMaterielId());
        assertNotNull(saved.getLastError());
        assertTrue(saved.getLastError().contains("MaterielIndisponibleFault"));
    }

    @Test
    public void failureBeforeAnyAccessExistsHasNothingToUndo() {
        provisioning.accesFails = true;

        OnboardingSaga saga = service.executeOnboarding("CAND-3", "sana@rh.tn", "DEV", "PC-PORTABLE");

        assertEquals(SagaStatus.FAILED, saga.getStatus());
        assertEquals(1, provisioning.calls.size());
        assertEquals("creerAcces:CAND-3", provisioning.calls.get(0));
        assertTrue(notifier.types.isEmpty());
        assertEquals(SagaStatus.FAILED, service.find(saga.getId()).getStatus());
    }

    @Test
    public void failedCompensationIsMarkedForManualIntervention() {
        provisioning.materielFails = true;
        provisioning.compensationFails = true;

        OnboardingSaga saga = service.executeOnboarding("CAND-6", "nour@rh.tn", "DEV", "RUPTURE");

        assertEquals(SagaStatus.COMPENSATION_FAILED, saga.getStatus());
        OnboardingSaga saved = service.find(saga.getId());
        assertEquals(SagaStatus.COMPENSATION_FAILED, saved.getStatus());
        assertEquals("ACC-1", saved.getAccesId());
        assertTrue(saved.getLastError().contains("compensation failed"));
    }

    @Test
    public void everyRunIsStoredAsItsOwnRow() {
        OnboardingSaga first = service.executeOnboarding("CAND-4", "a@rh.tn", "DEV", "PC-PORTABLE");
        OnboardingSaga second = service.executeOnboarding("CAND-5", "b@rh.tn", "DEV", "PC-PORTABLE");
        assertTrue(!first.getId().equals(second.getId()));
        assertEquals("CAND-4", service.find(first.getId()).getCandidatureId());
        assertEquals("CAND-5", service.find(second.getId()).getCandidatureId());
    }
}
