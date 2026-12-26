package tn.essths.rh.notificationservice;

import java.time.Instant;

public class NotificationConsumer {

    public void onEvent(OnboardingEvent event) {
        String timestamp = Instant.now().toString();
        if ("OnboardingConfirme".equals(event.getEventType())) {
            System.out.printf("[%s] EMAIL SENT -> to=%s | cand=%s | %s%n",
                timestamp, event.getRecipientEmail(), event.getCandidatureId(), event.getDetails());
        } else if ("OnboardingAnnule".equals(event.getEventType())) {
            System.out.printf("[%s] ROLLBACK ALERT -> to=%s | cand=%s | %s%n",
                timestamp, event.getRecipientEmail(), event.getCandidatureId(), event.getDetails());
        } else {
            System.out.printf("[%s] IGNORED EVENT -> type=%s | cand=%s%n",
                timestamp, event.getEventType(), event.getCandidatureId());
        }
    }
}