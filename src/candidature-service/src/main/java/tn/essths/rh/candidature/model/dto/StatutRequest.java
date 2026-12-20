package tn.essths.rh.candidature.model.dto;

import tn.essths.rh.candidature.model.StatutCandidature;

/** Body of PUT /candidatures/{id}/statut. */
public record StatutRequest(StatutCandidature statut, String commentaire) {
}
