package tn.essths.rh.candidature.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import tn.essths.rh.candidature.model.Candidature;
import tn.essths.rh.candidature.model.OffreEmploi;
import tn.essths.rh.candidature.model.StatutCandidature;
import tn.essths.rh.candidature.model.StatutOffre;
import tn.essths.rh.candidature.model.dto.CandidatureRequest;
import tn.essths.rh.candidature.model.dto.CandidatureResponse;
import tn.essths.rh.candidature.model.dto.StatutRequest;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;

public final class CandidatureService {

    private final Db db;

    public CandidatureService(Db db) {
        this.db = db;
    }

    public List<CandidatureResponse> list(StatutCandidature statut, Long offreId, String email) {
        return db.read(em -> {
            StringBuilder jpql = new StringBuilder("select c from Candidature c where 1 = 1");
            if (statut != null) {
                jpql.append(" and c.statut = :statut");
            }
            if (offreId != null) {
                jpql.append(" and c.offre.id = :offreId");
            }
            if (email != null) {
                jpql.append(" and c.email = :email");
            }
            jpql.append(" order by c.id");
            TypedQuery<Candidature> query = em.createQuery(jpql.toString(), Candidature.class);
            if (statut != null) {
                query.setParameter("statut", statut);
            }
            if (offreId != null) {
                query.setParameter("offreId", offreId);
            }
            if (email != null) {
                query.setParameter("email", email.toLowerCase());
            }
            return query.getResultList().stream().map(CandidatureResponse::from).toList();
        });
    }

    public CandidatureResponse get(long id) {
        return db.read(em -> CandidatureResponse.from(find(em, id)));
    }

    public CandidatureResponse create(CandidatureRequest request) {
        Check check = Check.start();
        check.that(request.offreId() != null, "offreId est obligatoire");
        Fields fields = Fields.read(check, request);
        check.done();

        return db.tx(em -> {
            OffreEmploi offre = OffreService.find(em, request.offreId());
            if (offre.getStatut() != StatutOffre.OUVERTE) {
                throw ApiException.conflict("OFFRE_FERMEE", "L'offre " + offre.getId() + " n'accepte plus de candidatures");
            }
            ensureEmailFree(em, offre.getId(), fields.email, null);

            Candidature c = new Candidature();
            c.setOffre(offre);
            fields.copyTo(c);
            c.setStatut(StatutCandidature.EN_ATTENTE);
            LocalDateTime now = now();
            c.setDateCandidature(now);
            c.setDateMiseAJour(now);
            em.persist(c);
            return CandidatureResponse.from(c);
        });
    }

    /** Edits the applicant's own details. Only allowed while the application is still EN_ATTENTE. */
    public CandidatureResponse update(long id, CandidatureRequest request) {
        Check check = Check.start();
        Fields fields = Fields.read(check, request);
        check.done();

        return db.tx(em -> {
            Candidature c = find(em, id);
            if (request.offreId() != null && !request.offreId().equals(c.getOffre().getId())) {
                throw ApiException.badRequest("OFFRE_NON_MODIFIABLE", "On ne peut pas changer l'offre d'une candidature");
            }
            if (c.getStatut() != StatutCandidature.EN_ATTENTE) {
                throw ApiException.conflict("CANDIDATURE_VERROUILLEE",
                        "La candidature est " + c.getStatut() + " : elle n'est plus modifiable");
            }
            ensureEmailFree(em, c.getOffre().getId(), fields.email, id);
            fields.copyTo(c);
            c.setDateMiseAJour(now());
            return CandidatureResponse.from(c);
        });
    }

    /**
     * Moves the application along its lifecycle. Asking for the status it already has is a no-op,
     * so a caller that retries after a timeout (the orchestrator) gets the same answer.
     */
    public CandidatureResponse changeStatut(long id, StatutRequest request) {
        Check check = Check.start();
        check.that(request.statut() != null, "statut est obligatoire");
        String commentaire = check.text("commentaire", request.commentaire(), false, 1000);
        check.done();

        return db.tx(em -> {
            Candidature c = find(em, id);
            StatutCandidature cible = request.statut();
            if (c.getStatut() == cible) {
                return CandidatureResponse.from(c);
            }
            if (!c.getStatut().peutPasserA(cible)) {
                throw ApiException.conflict("TRANSITION_INVALIDE",
                        "Passage de " + c.getStatut() + " à " + cible + " interdit");
            }
            c.setStatut(cible);
            c.setCommentaire(commentaire);
            c.setDateMiseAJour(now());
            return CandidatureResponse.from(c);
        });
    }

    public void delete(long id) {
        db.tx(em -> {
            Candidature c = find(em, id);
            if (EnumSet.of(StatutCandidature.EMBAUCHE_EN_COURS, StatutCandidature.CONFIRMEE).contains(c.getStatut())) {
                throw ApiException.conflict("CANDIDATURE_NON_SUPPRIMABLE",
                        "Une candidature " + c.getStatut() + " ne peut pas être supprimée");
            }
            em.remove(c);
            return null;
        });
    }

    private static Candidature find(EntityManager em, long id) {
        Candidature c = em.find(Candidature.class, id);
        if (c == null) {
            throw ApiException.notFound("CANDIDATURE_INTROUVABLE", "Candidature " + id + " introuvable");
        }
        return c;
    }

    private static void ensureEmailFree(EntityManager em, long offreId, String email, Long exceptId) {
        List<Long> same = em.createQuery(
                        "select c.id from Candidature c where c.offre.id = :offre and c.email = :email", Long.class)
                .setParameter("offre", offreId).setParameter("email", email).getResultList();
        if (same.stream().anyMatch(other -> !other.equals(exceptId))) {
            throw ApiException.conflict("CANDIDATURE_EXISTANTE",
                    "Une candidature avec l'e-mail " + email + " existe déjà pour l'offre " + offreId);
        }
    }

    private static LocalDateTime now() {
        return LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
    }

    /** The validated, cleaned editable fields of a candidature. */
    private record Fields(String nom, String prenom, String email, String telephone, String cvUrl, String message) {

        static Fields read(Check check, CandidatureRequest r) {
            return new Fields(
                    check.text("nom", r.nom(), true, 100),
                    check.text("prenom", r.prenom(), true, 100),
                    check.email("email", r.email()),
                    check.text("telephone", r.telephone(), false, 30),
                    check.text("cvUrl", r.cvUrl(), false, 500),
                    check.text("message", r.message(), false, 2000));
        }

        void copyTo(Candidature c) {
            c.setNom(nom);
            c.setPrenom(prenom);
            c.setEmail(email);
            c.setTelephone(telephone);
            c.setCvUrl(cvUrl);
            c.setMessage(message);
        }
    }
}
