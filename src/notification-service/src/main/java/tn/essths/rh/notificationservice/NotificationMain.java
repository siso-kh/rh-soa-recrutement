package tn.essths.rh.notificationservice;

public class NotificationMain {
    public static void main(String[] args) {
        NotificationConsumer consumer = new NotificationConsumer();
        consumer.onEvent(new OnboardingEvent(
            "OnboardingConfirme", "CAND-1", "amina@rh.tn", "accesId=ACC-271ebba8, matId=MAT-42a1ffbe"
        ));
        consumer.onEvent(new OnboardingEvent(
            "OnboardingAnnule", "CAND-2", "karim@rh.tn", "Compensated after MaterielIndisponibleFault"
        ));
    }
}