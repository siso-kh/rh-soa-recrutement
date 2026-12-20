package tn.essths.rh.entretien.model.dto;

import tn.essths.rh.entretien.model.Intervieweur;

public record IntervieweurResponse(Long id, String nom, String prenom, String email, String poste, boolean actif) {

    public static IntervieweurResponse from(Intervieweur i) {
        return new IntervieweurResponse(i.getId(), i.getNom(), i.getPrenom(), i.getEmail(), i.getPoste(), i.isActif());
    }
}
