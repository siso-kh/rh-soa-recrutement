package tn.essths.rh.entretien.model.dto;

import java.time.LocalDateTime;

/**
 * Body of POST /entretiens and PUT /entretiens/{id}.
 * On PUT, candidatureId and intervieweurId are optional: omitted means unchanged.
 * dureeMinutes defaults to 45.
 */
public record EntretienRequest(Long candidatureId, Long intervieweurId, LocalDateTime dateHeure,
                               Integer dureeMinutes, String lieu) {
}
