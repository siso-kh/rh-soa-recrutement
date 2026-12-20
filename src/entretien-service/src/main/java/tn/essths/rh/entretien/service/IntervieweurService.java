package tn.essths.rh.entretien.service;

import jakarta.persistence.EntityManager;
import tn.essths.rh.entretien.model.Intervieweur;
import tn.essths.rh.entretien.model.dto.IntervieweurRequest;
import tn.essths.rh.entretien.model.dto.IntervieweurResponse;

import java.util.List;

public final class IntervieweurService {

    private final Db db;

    public IntervieweurService(Db db) {
        this.db = db;
    }

    public List<IntervieweurResponse> list(Boolean actif) {
        return db.read(em -> {
            List<Intervieweur> all = actif == null
                    ? em.createQuery("select i from Intervieweur i order by i.id", Intervieweur.class).getResultList()
                    : em.createQuery("select i from Intervieweur i where i.actif = :actif order by i.id", Intervieweur.class)
                            .setParameter("actif", actif).getResultList();
            return all.stream().map(IntervieweurResponse::from).toList();
        });
    }

    public IntervieweurResponse get(long id) {
        return db.read(em -> IntervieweurResponse.from(find(em, id)));
    }

    public IntervieweurResponse create(IntervieweurRequest request) {
        return db.tx(em -> {
            Intervieweur i = new Intervieweur();
            apply(em, i, request, null);
            em.persist(i);
            return IntervieweurResponse.from(i);
        });
    }

    public IntervieweurResponse update(long id, IntervieweurRequest request) {
        return db.tx(em -> {
            Intervieweur i = find(em, id);
            apply(em, i, request, id);
            return IntervieweurResponse.from(i);
        });
    }

    public void delete(long id) {
        db.tx(em -> {
            Intervieweur i = find(em, id);
            long used = em.createQuery("select count(e) from Entretien e where e.intervieweur.id = :id", Long.class)
                    .setParameter("id", id).getSingleResult();
            if (used > 0) {
                throw ApiException.conflict("INTERVIEWEUR_UTILISE",
                        "L'intervieweur " + id + " a " + used + " entretien(s) : désactivez-le au lieu de le supprimer");
            }
            em.remove(i);
            return null;
        });
    }

    static Intervieweur find(EntityManager em, long id) {
        Intervieweur i = em.find(Intervieweur.class, id);
        if (i == null) {
            throw ApiException.notFound("INTERVIEWEUR_INTROUVABLE", "Intervieweur " + id + " introuvable");
        }
        return i;
    }

    private static void apply(EntityManager em, Intervieweur i, IntervieweurRequest r, Long selfId) {
        Check check = Check.start();
        String nom = check.text("nom", r.nom(), true, 100);
        String prenom = check.text("prenom", r.prenom(), true, 100);
        String email = check.email("email", r.email());
        String poste = check.text("poste", r.poste(), false, 100);
        check.done();

        List<Long> same = em.createQuery("select i.id from Intervieweur i where i.email = :email", Long.class)
                .setParameter("email", email).getResultList();
        if (same.stream().anyMatch(other -> !other.equals(selfId))) {
            throw ApiException.conflict("INTERVIEWEUR_EXISTANT", "Un intervieweur avec l'e-mail " + email + " existe déjà");
        }
        i.setNom(nom);
        i.setPrenom(prenom);
        i.setEmail(email);
        i.setPoste(poste);
        i.setActif(r.actif() == null || r.actif());
    }
}
