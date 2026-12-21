package tn.essths.rh.accesmaterielservice;

import javax.xml.ws.Endpoint;

public class AccesMaterielMain {
    public static void main(String[] args) {
        String url = "http://localhost:8083/ws/acces-materiel";
        Endpoint.publish(url, new AccesMaterielServiceImpl());
        System.out.println("SOAP service published at " + url + "?wsdl");
    }
}