package tn.essths.rh.entretien.client;

import tn.essths.rh.entretien.service.ApiException;
import tn.essths.rh.entretien.util.Json;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;

/** Calls candidature-service over REST. This is the only place that knows its URLs. */
public final class CandidatureClient {

    public static final String EN_ATTENTE = "EN_ATTENTE";
    public static final String ENTRETIEN_PLANIFIE = "ENTRETIEN_PLANIFIE";
    public static final String REFUSEE = "REFUSEE";

    /** The only fields we read; everything else in the answer is ignored. */
    public record CandidatureView(Long id, String statut) {
    }

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private final String baseUrl;

    public CandidatureClient(String baseUrl) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    /** Empty when candidature-service answers 404. */
    public Optional<CandidatureView> find(long id) {
        HttpResponse<String> response = send(HttpRequest.newBuilder(URI.create(baseUrl + "/candidatures/" + id)).GET());
        if (response.statusCode() == 404) {
            return Optional.empty();
        }
        if (response.statusCode() != 200) {
            throw unexpected(response);
        }
        try {
            return Optional.of(Json.MAPPER.readValue(response.body(), CandidatureView.class));
        } catch (IOException e) {
            throw new ApiException(502, "SERVICE_CANDIDATURE_REPONSE_INVALIDE",
                    "Réponse illisible de candidature-service");
        }
    }

    public void changeStatut(long id, String statut, String commentaire) {
        byte[] body = Json.write(Map.of("statut", statut, "commentaire", commentaire == null ? "" : commentaire));
        HttpResponse<String> response = send(HttpRequest.newBuilder(URI.create(baseUrl + "/candidatures/" + id + "/statut"))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofByteArray(body)));
        if (response.statusCode() != 200) {
            throw unexpected(response);
        }
    }

    private HttpResponse<String> send(HttpRequest.Builder request) {
        try {
            return http.send(request.timeout(Duration.ofSeconds(3)).build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw unavailable();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw unavailable();
        }
    }

    private ApiException unavailable() {
        return new ApiException(503, "SERVICE_CANDIDATURE_INDISPONIBLE",
                "candidature-service est injoignable (" + baseUrl + ")");
    }

    private static ApiException unexpected(HttpResponse<String> response) {
        return new ApiException(502, "SERVICE_CANDIDATURE_ERREUR",
                "candidature-service a répondu " + response.statusCode());
    }
}
