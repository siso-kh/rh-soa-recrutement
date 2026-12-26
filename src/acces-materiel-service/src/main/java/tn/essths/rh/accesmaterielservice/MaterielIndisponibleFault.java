package tn.essths.rh.accesmaterielservice;

import javax.xml.ws.WebFault;

@WebFault(name = "MaterielIndisponibleFault")
public class MaterielIndisponibleFault extends Exception {
    private static final long serialVersionUID = 1L;

    public MaterielIndisponibleFault(String message) {
        super(message);
    }
}