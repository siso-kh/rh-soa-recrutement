package tn.essths.rh.candidature.model.dto;

import tn.essths.rh.candidature.model.Candidature;
import tn.essths.rh.candidature.model.StatutCandidature;

import java.time.LocalDateTime;

public record CandidatureResponse(Long id, Long offreId, String offreTitre, String nom, String prenom,
                                  String email, String telephone, String cvUrl, String message,
                                  StatutCandidature statut, String commentaire,
                                  LocalDateTime dateCandidature, LocalDateTime dateMiseAJour) {

    public static CandidatureResponse from(Candidature c) {
        return new CandidatureResponse(c.getId(), c.getOffre().getId(), c.getOffre().getTitre(), c.getNom(),
                c.getPrenom(), c.getEmail(), c.getTelephone(), c.getCvUrl(), c.getMessage(), c.getStatut(),
                c.getCommentaire(), c.getDateCandidature(), c.getDateMiseAJour());
    }
}
