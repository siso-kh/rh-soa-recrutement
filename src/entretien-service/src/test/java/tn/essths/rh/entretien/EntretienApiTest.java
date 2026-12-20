package tn.essths.rh.entretien;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import tn.essths.rh.entretien.ApiClient.Resp;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Drives the real HTTP API against an in-memory H2 database and a stub candidature-service. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EntretienApiTest {

    private StubCandidatureService stub;
    private App app;
    private ApiClient api;
    private final AtomicInteger counter = new AtomicInteger();
    private final AtomicLong nextCandidature = new AtomicLong(100);

    @BeforeAll
    void start() throws Exception {
        stub = new StubCandidatureService();
        app = App.start(0, "jdbc:h2:mem:entr-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", false, stub.url());
        api = new ApiClient(app.port());
    }

    @AfterAll
    void stop() {
        app.stop();
        stub.stop();
    }

    // ---------- helpers ----------

    private long newIntervieweur() {
        Resp r = api.post("/intervieweurs", """
                {"nom":"Haddad","prenom":"Rim","email":"rim%d@entreprise.tn","poste":"Responsable RH"}"""
                .formatted(counter.incrementAndGet()));
        assertEquals(201, r.status());
        return r.id();
    }

    private long newCandidature(String statut) {
        long id = nextCandidature.incrementAndGet();
        stub.statuts.put(id, statut);
        return id;
    }

    /** A date tomorrow at the given hour, as ISO text. */
    private static String demain(int heure) {
        return LocalDateTime.now().plusDays(1).withHour(heure).withMinute(0).withSecond(0).withNano(0)
                .format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
    }

    private String entretienBody(long candidature, long intervieweur, String dateHeure) {
        return """
                {"candidatureId":%d,"intervieweurId":%d,"dateHeure":"%s","dureeMinutes":60,"lieu":"Salle B2"}"""
                .formatted(candidature, intervieweur, dateHeure);
    }

    private Resp planifier(long candidature, long intervieweur, String dateHeure) {
        return api.post("/entretiens", entretienBody(candidature, intervieweur, dateHeure));
    }

    private long newEntretien() {
        Resp r = planifier(newCandidature("EN_ATTENTE"), newIntervieweur(), demain(10));
        assertEquals(201, r.status());
        return r.id();
    }

    private Resp feedback(long id, int note) {
        return api.post("/entretiens/" + id + "/feedback", "{\"note\":" + note + ",\"feedback\":\"Très bon profil\"}");
    }

    private Resp decision(long id, String decision) {
        return api.post("/entretiens/" + id + "/decision", "{\"decision\":\"" + decision + "\",\"commentaire\":\"RAS\"}");
    }

    // ---------- generic ----------

    @Test
    void healthIsUp() {
        assertEquals("UP", api.get("/health").text("status"));
    }

    @Test
    void unknownRouteAndWrongMethod() {
        assertEquals(404, api.get("/nimporte-quoi").status());
        Resp r = api.call("PATCH", "/entretiens/1", "{}");
        assertEquals(405, r.status());
        assertTrue(r.allow().contains("PUT"));
    }

    // ---------- intervieweurs ----------

    @Test
    void intervieweurCrudCycle() {
        Resp created = api.post("/intervieweurs", """
                {"nom":"Mansour","prenom":"Karim","email":"karim.crud@entreprise.tn","poste":"Directeur technique"}""");
        assertEquals(201, created.status());
        assertEquals("/intervieweurs/" + created.id(), created.location());
        assertTrue(created.json().get("actif").asBoolean());

        Resp updated = api.put("/intervieweurs/" + created.id(), """
                {"nom":"Mansour","prenom":"Karim","email":"karim.crud@entreprise.tn","actif":false}""");
        assertEquals(200, updated.status());
        assertEquals(false, updated.json().get("actif").asBoolean());

        assertTrue(api.get("/intervieweurs?actif=false").json().size() >= 1);
        assertEquals(400, api.get("/intervieweurs?actif=peutetre").status());

        assertEquals(204, api.delete("/intervieweurs/" + created.id()).status());
        assertEquals(404, api.get("/intervieweurs/" + created.id()).status());
    }

    @Test
    void intervieweurValidationDuplicateAndNotFound() {
        Resp bad = api.post("/intervieweurs", "{\"nom\":\"\",\"email\":\"nope\"}");
        assertEquals(400, bad.status());
        assertEquals(3, bad.json().get("details").size());

        api.post("/intervieweurs", "{\"nom\":\"A\",\"prenom\":\"B\",\"email\":\"dup@entreprise.tn\"}");
        Resp dup = api.post("/intervieweurs", "{\"nom\":\"A\",\"prenom\":\"B\",\"email\":\"DUP@entreprise.tn\"}");
        assertEquals(409, dup.status());
        assertEquals("INTERVIEWEUR_EXISTANT", dup.text("code"));

        assertEquals(404, api.get("/intervieweurs/999999").status());
        assertEquals(400, api.get("/intervieweurs/abc").status());
    }

    @Test
    void intervieweurWithInterviewsCannotBeDeleted() {
        long entretien = newEntretien();
        long intervieweur = api.get("/entretiens/" + entretien).json().get("intervieweurId").asLong();
        Resp r = api.delete("/intervieweurs/" + intervieweur);
        assertEquals(409, r.status());
        assertEquals("INTERVIEWEUR_UTILISE", r.text("code"));
    }

    // ---------- scheduling ----------

    @Test
    void scheduleInterviewMovesCandidatureToEntretienPlanifie() {
        long candidature = newCandidature("EN_ATTENTE");
        long intervieweur = newIntervieweur();

        Resp r = planifier(candidature, intervieweur, demain(10));
        assertEquals(201, r.status());
        assertEquals("PLANIFIE", r.text("statut"));
        assertEquals("EN_ATTENTE", r.text("decision"));
        assertEquals(candidature, r.json().get("candidatureId").asLong());
        assertEquals(60, r.json().get("dureeMinutes").asInt());
        assertEquals("/entretiens/" + r.id(), r.location());
        assertEquals("ENTRETIEN_PLANIFIE", stub.statuts.get(candidature));
        assertEquals(200, api.get("/entretiens/" + r.id()).status());
    }

    @Test
    void scheduleRejectsMissingOrBadFields() {
        Resp r = api.post("/entretiens", "{\"dureeMinutes\":5}");
        assertEquals(400, r.status());
        assertEquals("VALIDATION_ECHOUEE", r.text("code"));
        assertEquals(4, r.json().get("details").size()); // candidatureId, intervieweurId, dateHeure, dureeMinutes

        long candidature = newCandidature("EN_ATTENTE");
        long intervieweur = newIntervieweur();
        Resp past = planifier(candidature, intervieweur, "2020-01-01T10:00:00");
        assertEquals(400, past.status());
        assertTrue(past.json().get("details").get(0).asText().contains("futur"));

        assertEquals(400, planifier(candidature, intervieweur, "demain matin").status());
    }

    @Test
    void scheduleChecksCandidatureWithTheOtherService() {
        long intervieweur = newIntervieweur();

        Resp missing = planifier(987654, intervieweur, demain(10));
        assertEquals(404, missing.status());
        assertEquals("CANDIDATURE_INTROUVABLE", missing.text("code"));

        Resp refused = planifier(newCandidature("REFUSEE"), intervieweur, demain(11));
        assertEquals(409, refused.status());
        assertEquals("CANDIDATURE_NON_ELIGIBLE", refused.text("code"));
    }

    @Test
    void scheduleChecksIntervieweur() {
        long candidature = newCandidature("EN_ATTENTE");
        assertEquals(404, planifier(candidature, 999999, demain(10)).status());

        long inactive = newIntervieweur();
        api.put("/intervieweurs/" + inactive, """
                {"nom":"Haddad","prenom":"Rim","email":"inactive@entreprise.tn","actif":false}""");
        Resp r = planifier(candidature, inactive, demain(10));
        assertEquals(409, r.status());
        assertEquals("INTERVIEWEUR_INACTIF", r.text("code"));
    }

    @Test
    void intervieweurCannotBeDoubleBooked() {
        long intervieweur = newIntervieweur();
        assertEquals(201, planifier(newCandidature("EN_ATTENTE"), intervieweur, demain(10)).status());

        Resp overlap = planifier(newCandidature("EN_ATTENTE"), intervieweur, demain(10));
        assertEquals(409, overlap.status());
        assertEquals("INTERVIEWEUR_OCCUPE", overlap.text("code"));

        // 10:00 + 60 min ends at 11:00, so 11:00 is free
        assertEquals(201, planifier(newCandidature("EN_ATTENTE"), intervieweur, demain(11)).status());
    }

    @Test
    void candidatureHasAtMostOnePlannedInterview() {
        long candidature = newCandidature("EN_ATTENTE");
        assertEquals(201, planifier(candidature, newIntervieweur(), demain(10)).status());
        Resp again = planifier(candidature, newIntervieweur(), demain(14));
        assertEquals(409, again.status());
        assertEquals("ENTRETIEN_DEJA_PLANIFIE", again.text("code"));
    }

    @Test
    void whenCandidatureServiceIsDownTheAnswerIs503() throws Exception {
        App orphan = App.start(0, "jdbc:h2:mem:orphan-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", false, "http://127.0.0.1:1");
        try {
            ApiClient client = new ApiClient(orphan.port());
            Resp r = client.post("/entretiens", entretienBody(1, 1, demain(10)));
            assertEquals(503, r.status());
            assertEquals("SERVICE_CANDIDATURE_INDISPONIBLE", r.text("code"));
        } finally {
            orphan.stop();
        }
    }

    @Test
    void listFiltersAreWhatTheOrchestratorUses() {
        long candidature = newCandidature("EN_ATTENTE");
        Resp planned = planifier(candidature, newIntervieweur(), demain(10));
        long id = planned.id();
        feedback(id, 5);
        decision(id, "EMBAUCHER");

        Resp hired = api.get("/entretiens?candidatureId=" + candidature + "&decision=EMBAUCHER");
        assertEquals(200, hired.status());
        assertEquals(1, hired.json().size());
        assertEquals(id, hired.json().get(0).get("id").asLong());

        assertEquals(0, api.get("/entretiens?candidatureId=" + candidature + "&decision=REFUSER").json().size());
        assertEquals(1, api.get("/entretiens?candidatureId=" + candidature + "&statut=realise").json().size());
        assertEquals(400, api.get("/entretiens?decision=PEUTETRE").status());
        assertEquals(400, api.get("/entretiens?candidatureId=abc").status());
    }

    // ---------- reschedule, cancel, delete ----------

    @Test
    void rescheduleKeepsOneInterviewAndChecksOverlap() {
        long intervieweur = newIntervieweur();
        long candidature = newCandidature("EN_ATTENTE");
        long id = planifier(candidature, intervieweur, demain(10)).id();
        long other = planifier(newCandidature("EN_ATTENTE"), intervieweur, demain(14)).id();

        // moving onto itself is fine
        Resp same = api.put("/entretiens/" + id, "{\"dateHeure\":\"" + demain(10) + "\",\"dureeMinutes\":30}");
        assertEquals(200, same.status());
        assertEquals(30, same.json().get("dureeMinutes").asInt());

        Resp moved = api.put("/entretiens/" + id, "{\"dateHeure\":\"" + demain(16) + "\",\"lieu\":\"Visio\"}");
        assertEquals(200, moved.status());
        assertEquals("Visio", moved.text("lieu"));

        Resp clash = api.put("/entretiens/" + id, "{\"dateHeure\":\"" + demain(14) + "\"}");
        assertEquals(409, clash.status());
        assertEquals("INTERVIEWEUR_OCCUPE", clash.text("code"));

        Resp otherCandidature = api.put("/entretiens/" + id,
                "{\"candidatureId\":" + (candidature + 5000) + ",\"dateHeure\":\"" + demain(16) + "\"}");
        assertEquals(400, otherCandidature.status());
        assertEquals(404, api.put("/entretiens/999999", "{\"dateHeure\":\"" + demain(16) + "\"}").status());
        assertNotNull(other);
    }

    @Test
    void cancelFreesTheCandidatureAndCannotRepeat() {
        long candidature = newCandidature("EN_ATTENTE");
        long id = planifier(candidature, newIntervieweur(), demain(10)).id();
        assertEquals("ENTRETIEN_PLANIFIE", stub.statuts.get(candidature));

        Resp cancelled = api.post("/entretiens/" + id + "/annuler", null);
        assertEquals(200, cancelled.status());
        assertEquals("ANNULE", cancelled.text("statut"));
        assertEquals("EN_ATTENTE", stub.statuts.get(candidature));

        Resp again = api.post("/entretiens/" + id + "/annuler", null);
        assertEquals(409, again.status());
        assertEquals("ENTRETIEN_NON_ANNULABLE", again.text("code"));

        assertEquals(409, api.put("/entretiens/" + id, "{\"dateHeure\":\"" + demain(12) + "\"}").status());
        assertEquals(409, feedback(id, 4).status());
        assertEquals(404, api.post("/entretiens/999999/annuler", null).status());
    }

    @Test
    void deleteRules() {
        long candidature = newCandidature("EN_ATTENTE");
        long planned = planifier(candidature, newIntervieweur(), demain(10)).id();
        assertEquals(204, api.delete("/entretiens/" + planned).status());
        assertEquals(404, api.get("/entretiens/" + planned).status());
        assertEquals("EN_ATTENTE", stub.statuts.get(candidature));

        long done = newEntretien();
        feedback(done, 4);
        Resp r = api.delete("/entretiens/" + done);
        assertEquals(409, r.status());
        assertEquals("ENTRETIEN_NON_SUPPRIMABLE", r.text("code"));
        assertEquals(404, api.delete("/entretiens/999999").status());
    }

    // ---------- feedback and decision ----------

    @Test
    void feedbackMakesTheInterviewRealise() {
        long id = newEntretien();
        assertEquals(400, feedback(id, 0).status());
        assertEquals(400, feedback(id, 6).status());
        assertEquals(400, api.post("/entretiens/" + id + "/feedback", "{\"note\":4}").status());

        Resp ok = feedback(id, 4);
        assertEquals(200, ok.status());
        assertEquals("REALISE", ok.text("statut"));
        assertEquals(4, ok.json().get("note").asInt());
        assertEquals("Très bon profil", ok.text("feedback"));
        assertEquals(200, feedback(id, 5).status()); // can still be corrected until a decision is taken
        assertEquals(404, feedback(999999, 3).status());
    }

    @Test
    void decisionNeedsFeedbackAndIsFinal() {
        long id = newEntretien();
        Resp early = decision(id, "EMBAUCHER");
        assertEquals(409, early.status());
        assertEquals("FEEDBACK_REQUIS", early.text("code"));

        feedback(id, 5);
        assertEquals(400, decision(id, "EN_ATTENTE").status());
        assertEquals(400, decision(id, "PEUTETRE").status());

        Resp ok = decision(id, "EMBAUCHER");
        assertEquals(200, ok.status());
        assertEquals("EMBAUCHER", ok.text("decision"));
        assertNotNull(ok.text("dateDecision"));

        Resp second = decision(id, "REFUSER");
        assertEquals(409, second.status());
        assertEquals("DECISION_DEJA_PRISE", second.text("code"));
        assertEquals(409, feedback(id, 1).status());
        assertEquals(404, decision(999999, "EMBAUCHER").status());
    }

    @Test
    void hireDecisionLeavesTheCandidatureAloneButRefusalClosesIt() {
        long hiredCandidature = newCandidature("EN_ATTENTE");
        long hired = planifier(hiredCandidature, newIntervieweur(), demain(10)).id();
        feedback(hired, 5);
        decision(hired, "EMBAUCHER");
        assertEquals("ENTRETIEN_PLANIFIE", stub.statuts.get(hiredCandidature)); // the orchestrator moves it on

        long refusedCandidature = newCandidature("EN_ATTENTE");
        long refused = planifier(refusedCandidature, newIntervieweur(), demain(10)).id();
        feedback(refused, 2);
        Resp r = decision(refused, "REFUSER");
        assertEquals(200, r.status());
        assertEquals("REFUSEE", stub.statuts.get(refusedCandidature));
        assertNull(api.get("/entretiens/" + refused).json().get("details"));
    }

    @Test
    void unexpectedFailureIs500WithoutLeakingDetails() throws Exception {
        System.setProperty("DEBUG_ENDPOINTS", "true");
        App debug = App.start(0, "jdbc:h2:mem:dbg-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", false, stub.url());
        try {
            Resp r = new ApiClient(debug.port()).get("/debug/erreur");
            assertEquals(500, r.status());
            assertEquals("ERREUR_INTERNE", r.text("code"));
            assertEquals("Erreur interne du serveur", r.text("message"));
            assertTrue(!r.json().toString().contains("simulée"), "the internal message must not reach the client");
        } finally {
            System.clearProperty("DEBUG_ENDPOINTS");
            debug.stop();
        }
        assertEquals(404, api.get("/debug/erreur").status()); // off by default
    }
}
