package tn.essths.rh.entretien.model.dto;

/** Body of POST /entretiens/{id}/feedback. note is 1 to 5. */
public record FeedbackRequest(Integer note, String feedback) {
}
