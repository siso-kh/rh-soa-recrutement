package tn.essths.rh.candidature.model;

import java.util.EnumSet;

/**
 * Shared lifecycle of an application (the whole team uses these exact names).
 * The allowed moves live here, in one place, so no service can invent its own.
 *
 * EN_ATTENTE -> ENTRETIEN_PLANIFIE -> EMBAUCHE_EN_COURS -> CONFIRMEE
 *      \              \                      \
 *       +--> REFUSEE   +--> REFUSEE           +--> ANNULEE (compensation if provisioning fails)
 */
public enum StatutCandidature {
    EN_ATTENTE,
    ENTRETIEN_PLANIFIE,
    EMBAUCHE_EN_COURS,
    CONFIRMEE,
    ANNULEE,
    REFUSEE;

    public boolean peutPasserA(StatutCandidature cible) {
        return switch (this) {
            case EN_ATTENTE -> EnumSet.of(ENTRETIEN_PLANIFIE, REFUSEE, ANNULEE).contains(cible);
            case ENTRETIEN_PLANIFIE -> EnumSet.of(EN_ATTENTE, EMBAUCHE_EN_COURS, REFUSEE, ANNULEE).contains(cible);
            case EMBAUCHE_EN_COURS -> EnumSet.of(CONFIRMEE, ANNULEE).contains(cible);
            case CONFIRMEE, ANNULEE, REFUSEE -> false;
        };
    }
}
