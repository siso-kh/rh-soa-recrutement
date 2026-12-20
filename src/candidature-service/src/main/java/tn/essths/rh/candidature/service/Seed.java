package tn.essths.rh.candidature.service;

import tn.essths.rh.candidature.model.Candidature;
import tn.essths.rh.candidature.model.OffreEmploi;
import tn.essths.rh.candidature.model.StatutCandidature;
import tn.essths.rh.candidature.model.StatutOffre;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/** Demo data, inserted only when the database is empty. Disable with SEED=false. */
public final class Seed {

    private Seed() {
    }

    public static void run(Db db) {
        db.tx(em -> {
            long existing = em.createQuery("select count(o) from OffreEmploi o", Long.class).getSingleResult();
            if (existing > 0) {
                return null;
            }
            LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
            OffreEmploi dev = offre("Développeur Java Backend", "Services REST et SOAP, JPA, Maven.", "IT", StatutOffre.OUVERTE, now);
            OffreEmploi rh = offre("Chargé de recrutement", "Sourcing, entretiens, intégration des nouvelles recrues.", "RH", StatutOffre.OUVERTE, now);
            OffreEmploi data = offre("Analyste Data", "Poste pourvu.", "IT", StatutOffre.FERMEE, now);
            em.persist(dev);
            em.persist(rh);
            em.persist(data);
            em.persist(candidature(dev, "Ben Salah", "Ahmed", "ahmed.bensalah@example.com", "+216 20 111 222", now));
            em.persist(candidature(dev, "Trabelsi", "Sarra", "sarra.trabelsi@example.com", "+216 22 333 444", now));
            em.persist(candidature(rh, "Gharbi", "Youssef", "youssef.gharbi@example.com", "+216 24 555 666", now));
            return null;
        });
    }

    private static OffreEmploi offre(String titre, String description, String departement, StatutOffre statut, LocalDateTime now) {
        OffreEmploi o = new OffreEmploi();
        o.setTitre(titre);
        o.setDescription(description);
        o.setDepartement(departement);
        o.setStatut(statut);
        o.setDatePublication(now);
        return o;
    }

    private static Candidature candidature(OffreEmploi offre, String nom, String prenom, String email,
                                           String telephone, LocalDateTime now) {
        Candidature c = new Candidature();
        c.setOffre(offre);
        c.setNom(nom);
        c.setPrenom(prenom);
        c.setEmail(email);
        c.setTelephone(telephone);
        c.setStatut(StatutCandidature.EN_ATTENTE);
        c.setDateCandidature(now);
        c.setDateMiseAJour(now);
        return c;
    }
}
