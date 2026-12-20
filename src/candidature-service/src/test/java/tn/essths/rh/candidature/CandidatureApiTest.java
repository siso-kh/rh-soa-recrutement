package tn.essths.rh.candidature;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import tn.essths.rh.candidature.ApiClient.Resp;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Drives the real HTTP API against an in-memory H2 database. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CandidatureApiTest {

    private App app;
    private ApiClient api;
    private final AtomicInteger counter = new AtomicInteger();

    @BeforeAll
    void start() throws Exception {
        app = App.start(0, "jdbc:h2:mem:cand-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", false);
        api = new ApiClient(app.port());
    }

    @AfterAll
    void stop() {
        app.stop();
    }

    // ---------- helpers ----------

    private long newOffre(String statut) {
        Resp r = api.post("/offres", """
                {"titre":"Développeur Java","description":"Backend","departement":"IT","statut":"%s"}""".formatted(statut));
        assertEquals(201, r.status());
        return r.id();
    }

    private String candidatureBody(long offreId, String email) {
        return """
                {"offreId":%d,"nom":"Ben Salah","prenom":"Ahmed","email":"%s","telephone":"+216 20 111 222"}"""
                .formatted(offreId, email);
    }

    private String uniqueEmail() {
        return "candidat" + counter.incrementAndGet() + "@example.com";
    }

    private long newCandidature(long offreId) {
        Resp r = api.post("/candidatures", candidatureBody(offreId, uniqueEmail()));
        assertEquals(201, r.status());
        return r.id();
    }

    private Resp statut(long id, String statut) {
        return api.put("/candidatures/" + id + "/statut", "{\"statut\":\"" + statut + "\"}");
    }

    // ---------- generic ----------

    @Test
    void healthIsUp() {
        Resp r = api.get("/health");
        assertEquals(200, r.status());
        assertEquals("UP", r.text("status"));
    }

    @Test
    void unknownRouteIs404Json() {
        Resp r = api.get("/nimporte-quoi");
        assertEquals(404, r.status());
        assertEquals("ROUTE_INTROUVABLE", r.text("code"));
        assertEquals("/nimporte-quoi", r.text("path"));
    }

    @Test
    void wrongMethodIs405WithAllowHeader() {
        Resp r = api.call("PATCH", "/offres", "{}");
        assertEquals(405, r.status());
        assertNotNull(r.allow());
        assertTrue(r.allow().contains("GET") && r.allow().contains("POST"));
    }

    @Test
    void malformedJsonIs400NotA500() {
        Resp r = api.post("/offres", "{pas du json");
        assertEquals(400, r.status());
        assertEquals("JSON_INVALIDE", r.text("code"));
        assertEquals(400, api.post("/offres", null).status());
    }

    // ---------- offres ----------

    @Test
    void offreCrudCycle() {
        Resp created = api.post("/offres", """
                {"titre":"Chargé de recrutement","description":"Sourcing","departement":"RH"}""");
        assertEquals(201, created.status());
        assertEquals("OUVERTE", created.text("statut"));
        assertEquals("/offres/" + created.id(), created.location());
        assertNotNull(created.text("datePublication"));

        assertEquals(200, api.get("/offres/" + created.id()).status());

        Resp updated = api.put("/offres/" + created.id(), """
                {"titre":"Chargé de recrutement senior","departement":"RH","statut":"FERMEE"}""");
        assertEquals(200, updated.status());
        assertEquals("Chargé de recrutement senior", updated.text("titre"));
        assertEquals("FERMEE", updated.text("statut"));

        assertEquals(204, api.delete("/offres/" + created.id()).status());
        assertEquals(404, api.get("/offres/" + created.id()).status());
    }

    @Test
    void offreValidationReturnsAllFieldErrors() {
        Resp r = api.post("/offres", "{\"titre\":\"  \"}");
        assertEquals(400, r.status());
        assertEquals("VALIDATION_ECHOUEE", r.text("code"));
        assertEquals(1, r.json().get("details").size());
    }

    @Test
    void offreNotFoundAndBadId() {
        Resp missing = api.get("/offres/999999");
        assertEquals(404, missing.status());
        assertEquals("OFFRE_INTROUVABLE", missing.text("code"));
        assertEquals(400, api.get("/offres/abc").status());
        assertEquals(404, api.put("/offres/999999", "{\"titre\":\"X\"}").status());
        assertEquals(404, api.delete("/offres/999999").status());
    }

    @Test
    void offreListFilters() {
        long ouverte = newOffre("OUVERTE");
        long fermee = newOffre("FERMEE");
        Resp fermees = api.get("/offres?statut=FERMEE");
        assertEquals(200, fermees.status());
        boolean found = false;
        for (var o : fermees.json()) {
            assertEquals("FERMEE", o.get("statut").asText());
            found |= o.get("id").asLong() == fermee;
            assertTrue(o.get("id").asLong() != ouverte);
        }
        assertTrue(found);
        assertEquals(400, api.get("/offres?statut=BIZARRE").status());
    }

    @Test
    void offreWithCandidaturesCannotBeDeleted() {
        long offre = newOffre("OUVERTE");
        newCandidature(offre);
        Resp r = api.delete("/offres/" + offre);
        assertEquals(409, r.status());
        assertEquals("OFFRE_UTILISEE", r.text("code"));
    }

    // ---------- candidatures ----------

    @Test
    void createCandidatureStartsEnAttente() {
        long offre = newOffre("OUVERTE");
        Resp r = api.post("/candidatures", candidatureBody(offre, "Nouveau.Candidat@Example.com"));
        assertEquals(201, r.status());
        assertEquals("EN_ATTENTE", r.text("statut"));
        assertEquals("nouveau.candidat@example.com", r.text("email"));
        assertEquals(offre, r.json().get("offreId").asLong());
        assertEquals("/candidatures/" + r.id(), r.location());
        assertEquals(200, api.get("/candidatures/" + r.id()).status());
    }

    @Test
    void createCandidatureRejectsBadInput() {
        long offre = newOffre("OUVERTE");
        Resp bad = api.post("/candidatures", "{\"offreId\":" + offre + ",\"nom\":\"\",\"email\":\"pas-un-mail\"}");
        assertEquals(400, bad.status());
        assertEquals(3, bad.json().get("details").size()); // nom, prenom, email

        Resp noOffre = api.post("/candidatures", "{\"nom\":\"A\",\"prenom\":\"B\",\"email\":\"a@b.tn\"}");
        assertEquals(400, noOffre.status());
    }

    @Test
    void createCandidatureOnMissingOrClosedOffre() {
        Resp missing = api.post("/candidatures", candidatureBody(999999, uniqueEmail()));
        assertEquals(404, missing.status());
        assertEquals("OFFRE_INTROUVABLE", missing.text("code"));

        long closed = newOffre("FERMEE");
        Resp r = api.post("/candidatures", candidatureBody(closed, uniqueEmail()));
        assertEquals(409, r.status());
        assertEquals("OFFRE_FERMEE", r.text("code"));
    }

    @Test
    void samePersonCannotApplyTwiceToSameOffre() {
        long offre = newOffre("OUVERTE");
        String email = uniqueEmail();
        assertEquals(201, api.post("/candidatures", candidatureBody(offre, email)).status());
        Resp again = api.post("/candidatures", candidatureBody(offre, email.toUpperCase()));
        assertEquals(409, again.status());
        assertEquals("CANDIDATURE_EXISTANTE", again.text("code"));
        // another offre is fine
        assertEquals(201, api.post("/candidatures", candidatureBody(newOffre("OUVERTE"), email)).status());
    }

    @Test
    void candidatureNotFound() {
        Resp r = api.get("/candidatures/999999");
        assertEquals(404, r.status());
        assertEquals("CANDIDATURE_INTROUVABLE", r.text("code"));
        assertEquals(404, statut(999999, "REFUSEE").status());
        assertEquals(404, api.delete("/candidatures/999999").status());
    }

    @Test
    void listCandidaturesFilters() {
        long offre = newOffre("OUVERTE");
        long a = newCandidature(offre);
        long b = newCandidature(offre);
        assertEquals(200, statut(b, "REFUSEE").status());

        Resp all = api.get("/candidatures?offreId=" + offre);
        assertEquals(200, all.status());
        assertEquals(2, all.json().size());

        Resp refused = api.get("/candidatures?offreId=" + offre + "&statut=REFUSEE");
        assertEquals(1, refused.json().size());
        assertEquals(b, refused.json().get(0).get("id").asLong());

        Resp waiting = api.get("/candidatures?offreId=" + offre + "&statut=en_attente");
        assertEquals(a, waiting.json().get(0).get("id").asLong());

        assertEquals(400, api.get("/candidatures?statut=BIZARRE").status());
        assertEquals(400, api.get("/candidatures?offreId=abc").status());
    }

    @Test
    void updateIsAllowedOnlyWhileEnAttente() {
        long offre = newOffre("OUVERTE");
        long id = newCandidature(offre);

        Resp ok = api.put("/candidatures/" + id, """
                {"nom":"Trabelsi","prenom":"Sarra","email":"sarra@example.com","telephone":"+216 22 333 444"}""");
        assertEquals(200, ok.status());
        assertEquals("Trabelsi", ok.text("nom"));
        assertEquals(offre, ok.json().get("offreId").asLong());

        Resp otherOffre = api.put("/candidatures/" + id, """
                {"offreId":%d,"nom":"T","prenom":"S","email":"sarra@example.com"}""".formatted(offre + 1000));
        assertEquals(400, otherOffre.status());

        assertEquals(200, statut(id, "ENTRETIEN_PLANIFIE").status());
        Resp locked = api.put("/candidatures/" + id, """
                {"nom":"X","prenom":"Y","email":"x@example.com"}""");
        assertEquals(409, locked.status());
        assertEquals("CANDIDATURE_VERROUILLEE", locked.text("code"));
    }

    @Test
    void fullHiringLifecycleAndCompensation() {
        long offre = newOffre("OUVERTE");

        long happy = newCandidature(offre);
        assertEquals("ENTRETIEN_PLANIFIE", statut(happy, "ENTRETIEN_PLANIFIE").text("statut"));
        assertEquals("EMBAUCHE_EN_COURS", statut(happy, "EMBAUCHE_EN_COURS").text("statut"));
        assertEquals("CONFIRMEE", statut(happy, "CONFIRMEE").text("statut"));

        long rolledBack = newCandidature(offre);
        statut(rolledBack, "ENTRETIEN_PLANIFIE");
        statut(rolledBack, "EMBAUCHE_EN_COURS");
        Resp annulee = api.put("/candidatures/" + rolledBack + "/statut",
                "{\"statut\":\"ANNULEE\",\"commentaire\":\"Matériel indisponible\"}");
        assertEquals(200, annulee.status());
        assertEquals("ANNULEE", annulee.text("statut"));
        assertEquals("Matériel indisponible", annulee.text("commentaire"));
    }

    @Test
    void invalidTransitionsAreRejected() {
        long offre = newOffre("OUVERTE");
        long id = newCandidature(offre);

        Resp skip = statut(id, "CONFIRMEE");
        assertEquals(409, skip.status());
        assertEquals("TRANSITION_INVALIDE", skip.text("code"));

        statut(id, "REFUSEE");
        assertEquals(409, statut(id, "EN_ATTENTE").status()); // REFUSEE is final

        assertEquals(400, api.put("/candidatures/" + id + "/statut", "{\"statut\":\"BIZARRE\"}").status());
        assertEquals(400, api.put("/candidatures/" + id + "/statut", "{}").status());
    }

    @Test
    void sameStatusTwiceIsIdempotent() {
        long id = newCandidature(newOffre("OUVERTE"));
        assertEquals(200, statut(id, "ENTRETIEN_PLANIFIE").status());
        Resp again = statut(id, "ENTRETIEN_PLANIFIE");
        assertEquals(200, again.status());
        assertEquals("ENTRETIEN_PLANIFIE", again.text("statut"));
    }

    @Test
    void deleteRules() {
        long offre = newOffre("OUVERTE");
        long free = newCandidature(offre);
        assertEquals(204, api.delete("/candidatures/" + free).status());
        assertEquals(404, api.get("/candidatures/" + free).status());

        long hired = newCandidature(offre);
        statut(hired, "ENTRETIEN_PLANIFIE");
        statut(hired, "EMBAUCHE_EN_COURS");
        Resp r = api.delete("/candidatures/" + hired);
        assertEquals(409, r.status());
        assertEquals("CANDIDATURE_NON_SUPPRIMABLE", r.text("code"));
        assertNull(api.get("/candidatures/" + hired).json().get("details"));
    }

    @Test
    void unexpectedFailureIs500WithoutLeakingDetails() throws Exception {
        System.setProperty("DEBUG_ENDPOINTS", "true");
        App debug = App.start(0, "jdbc:h2:mem:dbg-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", false);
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
