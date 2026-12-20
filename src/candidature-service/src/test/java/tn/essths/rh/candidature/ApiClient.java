package tn.essths.rh.candidature;

import com.fasterxml.jackson.databind.JsonNode;
import tn.essths.rh.candidature.util.Json;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

/** Minimal HTTP client for tests. */
final class ApiClient {

    record Resp(int status, JsonNode json, String location, String allow) {
        String text(String field) {
            JsonNode n = json.get(field);
            return n == null || n.isNull() ? null : n.asText();
        }

        long id() {
            return json.get("id").asLong();
        }
    }

    private final HttpClient http = HttpClient.newHttpClient();
    private final String base;

    ApiClient(int port) {
        this.base = "http://localhost:" + port;
    }

    Resp get(String path) {
        return call("GET", path, null);
    }

    Resp post(String path, String body) {
        return call("POST", path, body);
    }

    Resp put(String path, String body) {
        return call("PUT", path, body);
    }

    Resp delete(String path) {
        return call("DELETE", path, null);
    }

    Resp call(String method, String path, String body) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + path));
            if (body == null) {
                b.method(method, HttpRequest.BodyPublishers.noBody());
            } else {
                b.header("Content-Type", "application/json")
                        .method(method, HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
            }
            HttpResponse<String> r = http.send(b.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            JsonNode json = r.body().isBlank() ? null : Json.MAPPER.readTree(r.body());
            return new Resp(r.statusCode(), json,
                    r.headers().firstValue("Location").orElse(null),
                    r.headers().firstValue("Allow").orElse(null));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
