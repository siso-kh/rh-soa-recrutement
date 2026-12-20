package tn.essths.rh.accesmaterielservice;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.jws.WebService;

@WebService(
    serviceName = "AccesMaterielService",
    portName = "AccesMaterielPort",
    targetNamespace = "http://rh.essths.tn/soap/acces-materiel",
    endpointInterface = "tn.essths.rh.accesmaterielservice.AccesMaterielService"
)
public class AccesMaterielServiceImpl implements AccesMaterielService {

    private final Map<String, String> accesActifs = new ConcurrentHashMap<String, String>();
    private final Map<String, String> materielAttribue = new ConcurrentHashMap<String, String>();

    @Override
    public String creerAcces(String candidatureId, String emailPro, String role) {
        String accesId = "ACC-" + UUID.randomUUID().toString().substring(0, 8);
        accesActifs.put(candidatureId, accesId + ":" + emailPro + ":" + role);
        return accesId;
    }

    @Override
    public String attribuerMateriel(String candidatureId, String typeMateriel)
            throws MaterielIndisponibleFault {
        if (typeMateriel == null || typeMateriel.trim().isEmpty()
                || "RUPTURE".equalsIgnoreCase(typeMateriel.trim())) {
            throw new MaterielIndisponibleFault(
                "Materiel indisponible pour candidatureId=" + candidatureId
            );
        }
        String matId = "MAT-" + UUID.randomUUID().toString().substring(0, 8);
        materielAttribue.put(candidatureId, matId + ":" + typeMateriel);
        return matId;
    }

    @Override
    public String revoquerAcces(String accesId, String motif) {
        accesActifs.values().removeIf(v -> v.startsWith(accesId + ":"));
        return "REVOQUE:" + accesId + ":" + motif;
    }
}