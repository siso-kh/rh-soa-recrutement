package tn.essths.rh.entretien.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import tn.essths.rh.entretien.client.CandidatureClient;
import tn.essths.rh.entretien.client.CandidatureClient.CandidatureView;
import tn.essths.rh.entretien.model.DecisionFinale;
import tn.essths.rh.entretien.model.Entretien;
import tn.essths.rh.entretien.model.Intervieweur;
import tn.essths.rh.entretien.model.StatutEntretien;
import tn.essths.rh.entretien.model.dto.DecisionRequest;
import tn.essths.rh.entretien.model.dto.EntretienRequest;
import tn.essths.rh.entretien.model.dto.EntretienResponse;
import tn.essths.rh.entretien.model.dto.FeedbackRequest;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Interview scheduling, feedback and final decision.
 * Candidature statuses are owned by candidature-service: we read them with a GET before acting and
 * push the matching change afterwards, outside our own transaction, so a slow or dead
 * candidature-service never holds a database lock here.
 */
public final class EntretienService {

    private static final Logger LOG = Logger.getLogger(EntretienService.class.getName());
    private static final int DUREE_PAR_DEFAUT = 45;
    private static final Set<String> CANDIDATURES_ELIGIBLES =
            Set.of(CandidatureClient.EN_ATTENTE, CandidatureClient.ENTRETIEN_PLANIFIE);

    private final Db db;
    private final CandidatureClient candidatures;

    public EntretienService(Db db, CandidatureClient candidatures) {
        this.db = db;
        this.candidatures = candidatures;
    }

    public List<EntretienResponse> list(Long candidatureId, Long intervieweurId, StatutEntretien statut,
                                        DecisionFinale decision) {
        return db.read(em -> {
            StringBuilder jpql = new StringBuilder("select e from Entretien e where 1 = 1");
            if (candidatureId != null) {
                jpql.append(" and e.candidatureId = :candidatureId");
            }
            if (intervieweurId != null) {
                jpql.append(" and e.intervieweur.id = :intervieweurId");
            }
            if (statut != null) {
                jpql.append(" and e.statut = :statut");
            }
            if (decision != null) {
                jpql.append(" and e.decision = :decision");
            }
            jpql.append(" order by e.id");
            TypedQuery<Entretien> query = em.createQuery(jpql.toString(), Entretien.class);
            if (candidatureId != null) {
                query.setParameter("candidatureId", candidatureId);
            }
            if (intervieweurId != null) {
                query.setParameter("intervieweurId", intervieweurId);
            }
            if (statut != null) {
                query.setParameter("statut", statut);
            }
            if (decision != null) {
                query.setParameter("decision", decision);
            }
            return query.getResultList().stream().map(EntretienResponse::from).toList();
        });
    }

    public EntretienResponse get(long id) {
        return db.read(em -> EntretienResponse.from(find(em, id)));
    }

    public EntretienResponse planifier(EntretienRequest request) {
        Check check = Check.start();
        check.that(request.candidatureId() != null, "candidatureId est obligatoire");
        check.that(request.intervieweurId() != null, "intervieweurId est obligatoire");
        Planning planning = Planning.read(check, request);
        check.done();

        CandidatureView candidature = candidatures.find(request.candidatureId()).orElseThrow(() ->
                ApiException.notFound("CANDIDATURE_INTROUVABLE", "Candidature " + request.candidatureId() + " introuvable"));
        if (!CANDIDATURES_ELIGIBLES.contains(candidature.statut())) {
            throw ApiException.conflict("CANDIDATURE_NON_ELIGIBLE",
                    "La candidature " + candidature.id() + " est " + candidature.statut() + " : pas d'entretien possible");
        }

        EntretienResponse created = db.tx(em -> {
            Intervieweur intervieweur = activeIntervieweur(em, request.intervieweurId());
            List<Entretien> active = planned(em, "e.candidatureId = :id", request.candidatureId());
            if (!active.isEmpty()) {
                throw ApiException.conflict("ENTRETIEN_DEJA_PLANIFIE",
                        "La candidature " + request.candidatureId() + " a déjà l'entretien " + active.get(0).getId() + " planifié");
            }
            ensureAvailable(em, intervieweur.getId(), planning, null);

            Entretien e = new Entretien();
            e.setCandidatureId(request.candidatureId());
            e.setIntervieweur(intervieweur);
            planning.copyTo(e);
            em.persist(e);
            return EntretienResponse.from(e);
        });

        if (CandidatureClient.EN_ATTENTE.equals(candidature.statut())) {
            syncStatut(created.candidatureId(), CandidatureClient.ENTRETIEN_PLANIFIE,
                    "Entretien " + created.id() + " planifié le " + created.dateHeure());
        }
        return created;
    }

    /** Reschedules a planned interview. */
    public EntretienResponse modifier(long id, EntretienRequest request) {
        Check check = Check.start();
        Planning planning = Planning.read(check, request);
        check.done();

        return db.tx(em -> {
            Entretien e = find(em, id);
            if (request.candidatureId() != null && !request.candidatureId().equals(e.getCandidatureId())) {
                throw ApiException.badRequest("CANDIDATURE_NON_MODIFIABLE", "On ne peut pas changer la candidature d'un entretien");
            }
            if (e.getStatut() != StatutEntretien.PLANIFIE) {
                throw ApiException.conflict("ENTRETIEN_NON_MODIFIABLE", "L'entretien est " + e.getStatut() + " : il n'est plus modifiable");
            }
            Intervieweur intervieweur = request.intervieweurId() == null
                    ? e.getIntervieweur() : activeIntervieweur(em, request.intervieweurId());
            ensureAvailable(em, intervieweur.getId(), planning, id);
            e.setIntervieweur(intervieweur);
            planning.copyTo(e);
            return EntretienResponse.from(e);
        });
    }

    public EntretienResponse annuler(long id) {
        EntretienResponse cancelled = db.tx(em -> {
            Entretien e = find(em, id);
            if (e.getStatut() != StatutEntretien.PLANIFIE) {
                throw ApiException.conflict("ENTRETIEN_NON_ANNULABLE", "Seul un entretien PLANIFIE peut être annulé (actuel : " + e.getStatut() + ")");
            }
            e.setStatut(StatutEntretien.ANNULE);
            return EntretienResponse.from(e);
        });
        syncStatut(cancelled.candidatureId(), CandidatureClient.EN_ATTENTE, "Entretien " + id + " annulé");
        return cancelled;
    }

    /** Records the interviewer's score and notes. The interview becomes REALISE. */
    public EntretienResponse feedback(long id, FeedbackRequest request) {
        Check check = Check.start();
        check.that(request.note() != null && request.note() >= 1 && request.note() <= 5, "note doit être comprise entre 1 et 5");
        String feedback = check.text("feedback", request.feedback(), true, 2000);
        check.done();

        return db.tx(em -> {
            Entretien e = find(em, id);
            if (e.getStatut() == StatutEntretien.ANNULE) {
                throw ApiException.conflict("ENTRETIEN_ANNULE", "L'entretien " + id + " est annulé");
            }
            if (e.getDecision() != DecisionFinale.EN_ATTENTE) {
                throw ApiException.conflict("DECISION_DEJA_PRISE", "La décision est déjà prise : le feedback est figé");
            }
            e.setNote(request.note());
            e.setFeedback(feedback);
            e.setStatut(StatutEntretien.REALISE);
            return EntretienResponse.from(e);
        });
    }

    /**
     * Final hiring decision, taken once, after the feedback.
     * EMBAUCHER changes nothing in candidature-service: the orchestrator reads the decision and starts onboarding.
     * REFUSER closes the application (REFUSEE) right away.
     */
    public EntretienResponse decider(long id, DecisionRequest request) {
        Check check = Check.start();
        check.that(request.decision() == DecisionFinale.EMBAUCHER || request.decision() == DecisionFinale.REFUSER,
                "decision doit valoir EMBAUCHER ou REFUSER");
        String commentaire = check.text("commentaire", request.commentaire(), false, 1000);
        check.done();

        EntretienResponse decided = db.tx(em -> {
            Entretien e = find(em, id);
            if (e.getStatut() != StatutEntretien.REALISE) {
                throw ApiException.conflict("FEEDBACK_REQUIS", "Le feedback doit être enregistré avant la décision (statut actuel : " + e.getStatut() + ")");
            }
            if (e.getDecision() != DecisionFinale.EN_ATTENTE) {
                throw ApiException.conflict("DECISION_DEJA_PRISE", "La décision est déjà : " + e.getDecision());
            }
            e.setDecision(request.decision());
            e.setCommentaireDecision(commentaire);
            e.setDateDecision(now());
            return EntretienResponse.from(e);
        });
        if (decided.decision() == DecisionFinale.REFUSER) {
            syncStatut(decided.candidatureId(), CandidatureClient.REFUSEE, commentaire);
        }
        return decided;
    }

    public void delete(long id) {
        StatutEntretien[] before = new StatutEntretien[1];
        Long[] candidature = new Long[1];
        db.tx(em -> {
            Entretien e = find(em, id);
            if (e.getStatut() == StatutEntretien.REALISE || e.getDecision() != DecisionFinale.EN_ATTENTE) {
                throw ApiException.conflict("ENTRETIEN_NON_SUPPRIMABLE", "Un entretien réalisé ne peut pas être supprimé");
            }
            before[0] = e.getStatut();
            candidature[0] = e.getCandidatureId();
            em.remove(e);
            return null;
        });
        if (before[0] == StatutEntretien.PLANIFIE) {
            syncStatut(candidature[0], CandidatureClient.EN_ATTENTE, "Entretien " + id + " supprimé");
        }
    }

    /** Best effort: the interview is already saved, so a failure here is logged, not returned to the caller. */
    private void syncStatut(long candidatureId, String statut, String commentaire) {
        try {
            candidatures.changeStatut(candidatureId, statut, commentaire);
        } catch (ApiException e) {
            LOG.warning("Candidature " + candidatureId + " : passage à " + statut + " impossible (" + e.getMessage() + ")");
        }
    }

    private static Entretien find(EntityManager em, long id) {
        Entretien e = em.find(Entretien.class, id);
        if (e == null) {
            throw ApiException.notFound("ENTRETIEN_INTROUVABLE", "Entretien " + id + " introuvable");
        }
        return e;
    }

    private static Intervieweur activeIntervieweur(EntityManager em, long id) {
        Intervieweur i = IntervieweurService.find(em, id);
        if (!i.isActif()) {
            throw ApiException.conflict("INTERVIEWEUR_INACTIF", "L'intervieweur " + id + " est inactif");
        }
        return i;
    }

    private static List<Entretien> planned(EntityManager em, String condition, Object value) {
        return em.createQuery("select e from Entretien e where " + condition + " and e.statut = :statut", Entretien.class)
                .setParameter("id", value).setParameter("statut", StatutEntretien.PLANIFIE).getResultList();
    }

    private static void ensureAvailable(EntityManager em, long intervieweurId, Planning planning, Long exceptId) {
        LocalDateTime end = planning.dateHeure.plusMinutes(planning.dureeMinutes);
        for (Entretien other : planned(em, "e.intervieweur.id = :id", intervieweurId)) {
            if (other.getId().equals(exceptId)) {
                continue;
            }
            LocalDateTime otherEnd = other.getDateHeure().plusMinutes(other.getDureeMinutes());
            if (planning.dateHeure.isBefore(otherEnd) && other.getDateHeure().isBefore(end)) {
                throw ApiException.conflict("INTERVIEWEUR_OCCUPE",
                        "L'intervieweur a déjà l'entretien " + other.getId() + " à " + other.getDateHeure());
            }
        }
    }

    private static LocalDateTime now() {
        return LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
    }

    /** The validated "when and where" part of a request. */
    private record Planning(LocalDateTime dateHeure, int dureeMinutes, String lieu) {

        static Planning read(Check check, EntretienRequest r) {
            check.that(r.dateHeure() != null, "dateHeure est obligatoire");
            check.that(r.dateHeure() == null || r.dateHeure().isAfter(LocalDateTime.now()), "dateHeure doit être dans le futur");
            int duree = r.dureeMinutes() == null ? DUREE_PAR_DEFAUT : r.dureeMinutes();
            check.that(duree >= 15 && duree <= 240, "dureeMinutes doit être comprise entre 15 et 240");
            String lieu = check.text("lieu", r.lieu(), false, 200);
            return new Planning(r.dateHeure(), duree, lieu);
        }

        void copyTo(Entretien e) {
            e.setDateHeure(dateHeure);
            e.setDureeMinutes(dureeMinutes);
            e.setLieu(lieu);
        }
    }
}
