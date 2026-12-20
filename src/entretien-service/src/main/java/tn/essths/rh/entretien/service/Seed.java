package tn.essths.rh.entretien.service;

import tn.essths.rh.entretien.model.Intervieweur;

/** Demo data, inserted only when the database is empty. Disable with SEED=false. */
public final class Seed {

    private Seed() {
    }

    public static void run(Db db) {
        db.tx(em -> {
            long existing = em.createQuery("select count(i) from Intervieweur i", Long.class).getSingleResult();
            if (existing == 0) {
                em.persist(intervieweur("Haddad", "Rim", "rim.haddad@entreprise.tn", "Responsable RH"));
                em.persist(intervieweur("Mansour", "Karim", "karim.mansour@entreprise.tn", "Directeur technique"));
            }
            return null;
        });
    }

    private static Intervieweur intervieweur(String nom, String prenom, String email, String poste) {
        Intervieweur i = new Intervieweur();
        i.setNom(nom);
        i.setPrenom(prenom);
        i.setEmail(email);
        i.setPoste(poste);
        i.setActif(true);
        return i;
    }
}
