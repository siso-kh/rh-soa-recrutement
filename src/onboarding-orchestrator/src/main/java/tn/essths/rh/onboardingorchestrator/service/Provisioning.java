package tn.essths.rh.onboardingorchestrator.service;

/**
 * What the saga needs from the legacy IT/HR system.
 * SoapProvisioningClient is the real implementation (SOAP); tests plug in a fake one.
 */
public interface Provisioning {

    String creerAcces(String candidatureId, String emailPro, String role);

    String attribuerMateriel(String candidatureId, String typeMateriel) throws Exception;

    String revoquerAcces(String accesId, String motif);
}
