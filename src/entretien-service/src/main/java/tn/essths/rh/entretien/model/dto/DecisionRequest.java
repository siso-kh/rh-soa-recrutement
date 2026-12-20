package tn.essths.rh.entretien.model.dto;

import tn.essths.rh.entretien.model.DecisionFinale;

/** Body of POST /entretiens/{id}/decision. decision is EMBAUCHER or REFUSER. */
public record DecisionRequest(DecisionFinale decision, String commentaire) {
}
