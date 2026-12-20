package tn.essths.rh.candidature.model.dto;

import tn.essths.rh.candidature.model.StatutOffre;

public record OffreRequest(String titre, String description, String departement, StatutOffre statut) {
}
