package tn.essths.rh.notificationservice;

public class OnboardingEvent {
    private final String eventType;
    private final String candidatureId;
    private final String recipientEmail;
    private final String details;

    public OnboardingEvent(String eventType, String candidatureId, String recipientEmail, String details) {
        this.eventType = eventType;
        this.candidatureId = candidatureId;
        this.recipientEmail = recipientEmail;
        this.details = details;
    }

    public String getEventType() { return eventType; }
    public String getCandidatureId() { return candidatureId; }
    public String getRecipientEmail() { return recipientEmail; }
    public String getDetails() { return details; }
}