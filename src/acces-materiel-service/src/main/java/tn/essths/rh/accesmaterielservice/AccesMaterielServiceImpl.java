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
        String proposed = "ACC-" + UUID.randomUUID().toString().substring(0, 8)
            + ":" + emailPro + ":" + role;
        String existing = accesActifs.putIfAbsent(candidatureId, proposed);
        String record = existing == null ? proposed : existing;
        String[] fields = record.split(":", 3);
        if (!fields[1].equals(emailPro) || !fields[2].equals(role)) {
            throw new IllegalStateException("Un accès existe déjà avec des paramètres différents pour cette candidature");
        }
        return fields[0];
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
        String proposed = "MAT-" + UUID.randomUUID().toString().substring(0, 8) + ":" + typeMateriel;
        String existing = materielAttribue.putIfAbsent(candidatureId, proposed);
        String record = existing == null ? proposed : existing;
        String[] fields = record.split(":", 2);
        if (!fields[1].equals(typeMateriel)) {
            throw new IllegalStateException("Un matériel différent est déjà attribué pour cette candidature");
        }
        return fields[0];
    }

    @Override
    public String revoquerAcces(String accesId, String motif) {
        accesActifs.values().removeIf(v -> v.startsWith(accesId + ":"));
        return "REVOQUE:" + accesId + ":" + motif;
    }
}