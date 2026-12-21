package tn.essths.rh.onboardingorchestrator;

import tn.essths.rh.onboardingorchestrator.model.OnboardingSaga;
import tn.essths.rh.onboardingorchestrator.service.OnboardingSagaService;

public class OnboardingMain {
    public static void main(String[] args) throws Exception {
        String wsdl = "http://localhost:8083/ws/acces-materiel?wsdl";
        OnboardingSagaService service = new OnboardingSagaService(wsdl);

        OnboardingSaga ok = service.executeOnboarding("CAND-1", "amina@rh.tn", "DEV", "PC-PORTABLE");
        System.out.println("OK saga -> status=" + ok.getStatus() + ", accesId=" + ok.getAccesId() + ", matId=" + ok.getMaterielId());

        OnboardingSaga ko = service.executeOnboarding("CAND-2", "karim@rh.tn", "QA", "RUPTURE");
        System.out.println("KO saga -> status=" + ko.getStatus() + ", err=" + ko.getLastError());

        service.close();
    }
}