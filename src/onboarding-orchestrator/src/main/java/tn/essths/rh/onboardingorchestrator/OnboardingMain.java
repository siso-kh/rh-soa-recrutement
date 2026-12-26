package tn.essths.rh.onboardingorchestrator;

import tn.essths.rh.onboardingorchestrator.service.OnboardingSagaService;

public class OnboardingMain {
    public static void main(String[] args) throws Exception {
        String wsdl = setting("ACCES_MATERIEL_WSDL", "http://localhost:8083/ws/acces-materiel?wsdl");
        int port = Integer.parseInt(setting("PORT", "8084"));
        String candidature = setting("CANDIDATURE_SERVICE_URL", "http://localhost:8081");
        String entretien = setting("ENTRETIEN_SERVICE_URL", "http://localhost:8082");

        OnboardingSagaService sagaService = new OnboardingSagaService(wsdl);
        OnboardingHttpServer server = new OnboardingHttpServer(sagaService, port, candidature, entretien);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.stop(1);
            sagaService.close();
        }));
        server.start();
        System.out.println("Onboarding API listening on http://localhost:" + port);
        System.out.println("Health: http://localhost:" + port + "/health");
    }

    private static String setting(String key, String fallback) {
        String value = System.getProperty(key);
        if (value == null || value.trim().isEmpty()) value = System.getenv(key);
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }
}
