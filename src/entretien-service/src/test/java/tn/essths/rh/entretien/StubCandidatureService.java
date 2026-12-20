package tn.essths.rh.entretien;

import com.fasterxml.jackson.databind.JsonNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import tn.essths.rh.entretien.util.Json;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** Pretends to be candidature-service: knows a few candidatures and records the status changes it receives. */
final class StubCandidatureService {

    final Map<Long, String> statuts = new ConcurrentHashMap<>();
    final List<String> changes = new CopyOnWriteArrayList<>(); // "id:STATUT"
    private final HttpServer server;

    StubCandidatureService() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/candidatures/", this::handle);
        server.start();
    }

    String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    void stop() {
        server.stop(0);
    }

    private void handle(HttpExchange ex) throws IOException {
        try (ex) {
            String[] parts = ex.getRequestURI().getPath().split("/"); // "", candidatures, id[, statut]
            long id = Long.parseLong(parts[2]);
            String current = statuts.get(id);
            if (current == null) {
                reply(ex, 404, "{\"code\":\"CANDIDATURE_INTROUVABLE\"}");
            } else if (ex.getRequestMethod().equals("GET")) {
                reply(ex, 200, "{\"id\":" + id + ",\"statut\":\"" + current + "\",\"nom\":\"Ben Salah\"}");
            } else {
                JsonNode body = Json.MAPPER.readTree(ex.getRequestBody());
                String statut = body.get("statut").asText();
                statuts.put(id, statut);
                changes.add(id + ":" + statut);
                reply(ex, 200, "{\"id\":" + id + ",\"statut\":\"" + statut + "\"}");
            }
        }
    }

    private static void reply(HttpExchange ex, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json");
        ex.sendResponseHeaders(status, bytes.length);
        ex.getResponseBody().write(bytes);
    }
}
