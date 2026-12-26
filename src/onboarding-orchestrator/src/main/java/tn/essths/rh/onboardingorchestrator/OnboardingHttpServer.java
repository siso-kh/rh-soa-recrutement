package tn.essths.rh.onboardingorchestrator;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import tn.essths.rh.onboardingorchestrator.model.OnboardingSaga;
import tn.essths.rh.onboardingorchestrator.model.SagaStatus;
import tn.essths.rh.onboardingorchestrator.service.OnboardingSagaService;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/** HTTP facade for the onboarding saga. The two REST services remain system-of-record owners. */
public final class OnboardingHttpServer {
    private final HttpServer server;
    private final OnboardingSagaService sagaService;
    private final ObjectMapper json = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final String candidatureBase;
    private final String entretienBase;

    public OnboardingHttpServer(OnboardingSagaService sagaService, int port,
                                String candidatureBase, String entretienBase) throws IOException {
        this.sagaService = sagaService;
        this.candidatureBase = candidatureBase;
        this.entretienBase = entretienBase;
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        this.server.createContext("/health", this::health);
        this.server.createContext("/onboard", this::onboard);
    }

    public void start() { server.start(); }
    public void stop(int delaySeconds) { server.stop(delaySeconds); }

    private void health(HttpExchange exchange) throws IOException {
        if (!"GET".equals(exchange.getRequestMethod())) {
            send(exchange, 405, Map.of("error", "Method Not Allowed"));
            return;
        }
        send(exchange, 200, Map.of("status", "UP", "service", "onboarding-orchestrator"));
    }

    private void onboard(HttpExchange exchange) throws IOException {
        if (!"POST".equals(exchange.getRequestMethod())) {
            send(exchange, 405, Map.of("error", "Method Not Allowed", "allowed", "POST"));
            return;
        }
        JsonNode body;
        try {
            body = json.readTree(exchange.getRequestBody());
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            send(exchange, 400, Map.of("code", "JSON_INVALIDE",
                "message", "JSON invalide : " + ex.getOriginalMessage()));
            return;
        } catch (java.io.IOException ex) {
            send(exchange, 400, Map.of("code", "JSON_INVALIDE",
                "message", "Corps de requête illisible"));
            return;
        }
        try {
            String candidatureId = required(body, "candidatureId");
            String emailPro = required(body, "emailPro");
            String role = required(body, "role");
            String typeMateriel = required(body, "typeMateriel");

            String encodedId = URLEncoder.encode(candidatureId, StandardCharsets.UTF_8);
            HttpResponse<String> decision = call("GET", entretienBase + "/entretiens?candidatureId="
                + encodedId + "&decision=EMBAUCHER", null);
            if (decision.statusCode() != 200) {
                throw new IllegalStateException("entretien-service returned HTTP " + decision.statusCode());
            }
            if (!hasArrayItems(decision.body())) {
                send(exchange, 409, Map.of("code", "EMBAUCHE_NON_VALIDEE",
                    "message", "Aucune décision EMBAUCHER validée pour cette candidature."));
                return;
            }

            updateCandidatureStatus(candidatureId, "EMBAUCHE_EN_COURS", null);
            OnboardingSaga saga = sagaService.executeOnboarding(candidatureId, emailPro, role, typeMateriel);
            if (saga.getStatus() == SagaStatus.COMPLETED) {
                updateCandidatureStatus(candidatureId, "CONFIRMEE", null);
            } else if (saga.getStatus() == SagaStatus.COMPENSATED || saga.getStatus() == SagaStatus.FAILED) {
                updateCandidatureStatus(candidatureId, "ANNULEE", saga.getLastError());
            }

            Map<String, Object> response = new LinkedHashMap<>();
            response.put("sagaId", saga.getId());
            response.put("candidatureId", candidatureId);
            response.put("status", saga.getStatus().name());
            response.put("accesId", saga.getAccesId());
            response.put("materielId", saga.getMaterielId());
            response.put("lastError", saga.getLastError());
            response.put("manualInterventionRequired", saga.getStatus() == SagaStatus.COMPENSATION_FAILED);
            send(exchange, saga.getStatus() == SagaStatus.COMPLETED ? 201 : 200, response);
        } catch (IllegalArgumentException ex) {
            send(exchange, 400, Map.of("code", "REQUETE_INVALIDE", "message", ex.getMessage()));
        } catch (Exception ex) {
            send(exchange, 502, Map.of("code", "SERVICE_AMONT_INDISPONIBLE",
                "message", safeMessage(ex)));
        }
    }

    private void updateCandidatureStatus(String id, String status, String comment) throws Exception {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("statut", status);
        if (comment != null) payload.put("commentaire", comment);
        HttpResponse<String> response = call("PUT", candidatureBase + "/candidatures/"
            + URLEncoder.encode(id, StandardCharsets.UTF_8) + "/statut", json.writeValueAsString(payload));
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("candidature-service returned HTTP " + response.statusCode());
        }
    }

    private HttpResponse<String> call(String method, String url, String body) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8));
        if (body == null) builder.method(method, HttpRequest.BodyPublishers.noBody());
        else builder.header("Content-Type", "application/json; charset=utf-8")
            .method(method, HttpRequest.BodyPublishers.ofString(body));
        return http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private boolean hasArrayItems(String value) throws IOException {
        JsonNode node = json.readTree(value);
        return node != null && node.isArray() && !node.isEmpty();
    }

    private static String required(JsonNode body, String field) {
        JsonNode value = body == null ? null : body.get(field);
        if (value == null || value.isNull() || value.asText().trim().isEmpty())
            throw new IllegalArgumentException("Champ obligatoire: " + field);
        return value.asText().trim();
    }

    private void send(HttpExchange exchange, int status, Object value) throws IOException {
        byte[] bytes = json.writeValueAsBytes(value);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, bytes.length);
        try (var output = exchange.getResponseBody()) { output.write(bytes); }
    }

    private static String safeMessage(Exception ex) {
        String message = ex.getMessage();
        return message == null ? ex.getClass().getSimpleName() : message;
    }
}
