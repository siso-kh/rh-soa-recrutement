package tn.essths.rh.onboardingorchestrator.service;

import java.net.URL;
import javax.xml.namespace.QName;
import javax.xml.ws.Service;
import tn.essths.rh.accesmaterielservice.AccesMaterielService;

public class SoapProvisioningClient implements Provisioning {

    private final AccesMaterielService port;

    public SoapProvisioningClient(String wsdlUrl) throws Exception {
        URL url = new URL(wsdlUrl);
        QName qname = new QName("http://rh.essths.tn/soap/acces-materiel", "AccesMaterielService");
        Service service = Service.create(url, qname);
        this.port = service.getPort(AccesMaterielService.class);
    }

    @Override
    public String creerAcces(String candidatureId, String emailPro, String role) {
        return port.creerAcces(candidatureId, emailPro, role);
    }

    @Override
    public String attribuerMateriel(String candidatureId, String typeMateriel) throws Exception {
        return port.attribuerMateriel(candidatureId, typeMateriel);
    }

    @Override
    public String revoquerAcces(String accesId, String motif) {
        return port.revoquerAcces(accesId, motif);
    }
}