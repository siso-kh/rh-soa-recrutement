package tn.essths.rh.accesmaterielservice;

import javax.xml.ws.Endpoint;

/**
 * Publishes the legacy SOAP service.
 * The port comes from -DPORT=... or the PORT environment variable and defaults to 8083
 * (8081 is candidature-service, 8082 is entretien-service).
 */
public class AccesMaterielMain {

    public static void main(String[] args) {
        String port = System.getProperty("PORT");
        if (port == null || port.trim().isEmpty()) {
            port = System.getenv("PORT");
        }
        if (port == null || port.trim().isEmpty()) {
            port = "8083";
        }
        String url = "http://localhost:" + port.trim() + "/ws/acces-materiel";
        Endpoint.publish(url, new AccesMaterielServiceImpl());
        System.out.println("SOAP service published at " + url + "?wsdl");
    }
}
