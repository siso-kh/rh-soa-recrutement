package tn.essths.rh.entretien.model.dto;

/** actif defaults to true when omitted. */
public record IntervieweurRequest(String nom, String prenom, String email, String poste, Boolean actif) {
}
