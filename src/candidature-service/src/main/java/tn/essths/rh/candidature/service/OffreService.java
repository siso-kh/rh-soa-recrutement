package tn.essths.rh.candidature.service;

import jakarta.persistence.TypedQuery;
import tn.essths.rh.candidature.model.OffreEmploi;
import tn.essths.rh.candidature.model.StatutOffre;
import tn.essths.rh.candidature.model.dto.OffreRequest;
import tn.essths.rh.candidature.model.dto.OffreResponse;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

public final class OffreService {

    private final Db db;

    public OffreService(Db db) {
        this.db = db;
    }

    public List<OffreResponse> list(StatutOffre statut, String departement) {
        return db.read(em -> {
            StringBuilder jpql = new StringBuilder("select o from OffreEmploi o where 1 = 1");
            if (statut != null) {
                jpql.append(" and o.statut = :statut");
            }
            if (departement != null) {
                jpql.append(" and lower(o.departement) = :departement");
            }
            jpql.append(" order by o.id");
            TypedQuery<OffreEmploi> query = em.createQuery(jpql.toString(), OffreEmploi.class);
            if (statut != null) {
                query.setParameter("statut", statut);
            }
            if (departement != null) {
                query.setParameter("departement", departement.toLowerCase());
            }
            return query.getResultList().stream().map(OffreResponse::from).toList();
        });
    }

    public OffreResponse get(long id) {
        return db.read(em -> OffreResponse.from(find(em, id)));
    }

    public OffreResponse create(OffreRequest request) {
        OffreEmploi offre = new OffreEmploi();
        apply(offre, request);
        offre.setDatePublication(LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS));
        return db.tx(em -> {
            em.persist(offre);
            return OffreResponse.from(offre);
        });
    }

    public OffreResponse update(long id, OffreRequest request) {
        return db.tx(em -> {
            OffreEmploi offre = find(em, id);
            apply(offre, request);
            return OffreResponse.from(offre);
        });
    }

    public void delete(long id) {
        db.tx(em -> {
            OffreEmploi offre = find(em, id);
            long candidatures = em.createQuery("select count(c) from Candidature c where c.offre.id = :id", Long.class)
                    .setParameter("id", id).getSingleResult();
            if (candidatures > 0) {
                throw ApiException.conflict("OFFRE_UTILISEE",
                        "L'offre " + id + " a " + candidatures + " candidature(s) : fermez-la au lieu de la supprimer");
            }
            em.remove(offre);
            return null;
        });
    }

    static OffreEmploi find(jakarta.persistence.EntityManager em, long id) {
        OffreEmploi offre = em.find(OffreEmploi.class, id);
        if (offre == null) {
            throw ApiException.notFound("OFFRE_INTROUVABLE", "Offre " + id + " introuvable");
        }
        return offre;
    }

    private static void apply(OffreEmploi offre, OffreRequest request) {
        Check check = Check.start();
        String titre = check.text("titre", request.titre(), true, 150);
        String description = check.text("description", request.description(), false, 4000);
        String departement = check.text("departement", request.departement(), false, 100);
        check.done();
        offre.setTitre(titre);
        offre.setDescription(description);
        offre.setDepartement(departement);
        offre.setStatut(request.statut() == null ? StatutOffre.OUVERTE : request.statut());
    }
}
