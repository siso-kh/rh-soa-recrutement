package tn.essths.rh.candidature.model.dto;

import tn.essths.rh.candidature.model.OffreEmploi;
import tn.essths.rh.candidature.model.StatutOffre;

import java.time.LocalDateTime;

public record OffreResponse(Long id, String titre, String description, String departement,
                            StatutOffre statut, LocalDateTime datePublication) {

    public static OffreResponse from(OffreEmploi o) {
        return new OffreResponse(o.getId(), o.getTitre(), o.getDescription(), o.getDepartement(),
                o.getStatut(), o.getDatePublication());
    }
}
