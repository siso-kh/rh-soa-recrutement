package tn.essths.rh.entretien.model.dto;

import tn.essths.rh.entretien.model.DecisionFinale;
import tn.essths.rh.entretien.model.Entretien;
import tn.essths.rh.entretien.model.StatutEntretien;

import java.time.LocalDateTime;

public record EntretienResponse(Long id, Long candidatureId, Long intervieweurId, String intervieweurNom,
                                LocalDateTime dateHeure, int dureeMinutes, String lieu, StatutEntretien statut,
                                Integer note, String feedback, DecisionFinale decision,
                                String commentaireDecision, LocalDateTime dateDecision) {

    public static EntretienResponse from(Entretien e) {
        return new EntretienResponse(e.getId(), e.getCandidatureId(), e.getIntervieweur().getId(),
                e.getIntervieweur().getPrenom() + " " + e.getIntervieweur().getNom(), e.getDateHeure(),
                e.getDureeMinutes(), e.getLieu(), e.getStatut(), e.getNote(), e.getFeedback(), e.getDecision(),
                e.getCommentaireDecision(), e.getDateDecision());
    }
}
