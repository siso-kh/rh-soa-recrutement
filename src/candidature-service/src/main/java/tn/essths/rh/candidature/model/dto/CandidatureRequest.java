package tn.essths.rh.candidature.model.dto;

/** Body of POST /candidatures and PUT /candidatures/{id}. On PUT, offreId is optional and cannot change. */
public record CandidatureRequest(Long offreId, String nom, String prenom, String email,
                                 String telephone, String cvUrl, String message) {
}
