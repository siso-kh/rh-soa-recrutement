package tn.essths.rh.accesmaterielservice;

import javax.jws.WebMethod;
import javax.jws.WebParam;
import javax.jws.WebService;

@WebService(
    name = "AccesMaterielPortType",
    targetNamespace = "http://rh.essths.tn/soap/acces-materiel"
)
public interface AccesMaterielService {

    @WebMethod
    String creerAcces(
        @WebParam(name = "candidatureId") String candidatureId,
        @WebParam(name = "emailPro") String emailPro,
        @WebParam(name = "role") String role
    );

    @WebMethod
    String attribuerMateriel(
        @WebParam(name = "candidatureId") String candidatureId,
        @WebParam(name = "typeMateriel") String typeMateriel
    ) throws MaterielIndisponibleFault;

    @WebMethod
    String revoquerAcces(
        @WebParam(name = "accesId") String accesId,
        @WebParam(name = "motif") String motif
    );
}