package tn.essths.rh.candidature.resource;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import tn.essths.rh.candidature.service.ApiException;
import tn.essths.rh.candidature.util.Json;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Minimal REST router on top of the JDK HttpServer.
 * Matches method + path pattern ("/candidatures/{id}"), turns every failure into a JSON error body.
 */
public final class RestRouter implements HttpHandler {

    private static final Logger LOG = Logger.getLogger(RestRouter.class.getName());

    @FunctionalInterface
    public interface Handler {
        Response handle(Request request) throws Exception;
    }

    public record Response(int status, Object body, Map<String, String> headers) {

        public static Response ok(Object body) {
            return new Response(200, body, Map.of());
        }

        public static Response created(Object body, String location) {
            return new Response(201, body, Map.of("Location", location));
        }

        public static Response noContent() {
            return new Response(204, null, Map.of());
        }
    }

    public record Request(String method, String path, Map<String, String> pathParams,
                          Map<String, String> query, byte[] body) {

        public <T> T json(Class<T> type) {
            return Json.read(body, type);
        }

        public long id(String name) {
            try {
                return Long.parseLong(pathParams.get(name));
            } catch (NumberFormatException e) {
                throw ApiException.badRequest("IDENTIFIANT_INVALIDE",
                        "L'identifiant '" + pathParams.get(name) + "' n'est pas un nombre");
            }
        }

        public String query(String key) {
            String value = query.get(key);
            return (value == null || value.isBlank()) ? null : value.trim();
        }

        public Long queryLong(String key) {
            String value = query(key);
            if (value == null) {
                return null;
            }
            try {
                return Long.parseLong(value);
            } catch (NumberFormatException e) {
                throw ApiException.badRequest("PARAMETRE_INVALIDE",
                        "Le paramètre '" + key + "' doit être un nombre");
            }
        }

        public <E extends Enum<E>> E queryEnum(String key, Class<E> type) {
            String value = query(key);
            if (value == null) {
                return null;
            }
            try {
                return Enum.valueOf(type, value.toUpperCase());
            } catch (IllegalArgumentException e) {
                throw ApiException.badRequest("PARAMETRE_INVALIDE", "Le paramètre '" + key
                        + "' doit valoir l'une des valeurs : " + Arrays.toString(type.getEnumConstants()));
            }
        }
    }

    private record Route(String method, String[] segments, Handler handler) {
    }

    private record ErrorBody(String timestamp, int status, String error, String code, String message,
                             @com.fasterxml.jackson.annotation.JsonInclude(
                                     com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
                             List<String> details, String path) {
    }

    private final List<Route> routes = new ArrayList<>();

    public RestRouter get(String pattern, Handler handler) {
        return add("GET", pattern, handler);
    }

    public RestRouter post(String pattern, Handler handler) {
        return add("POST", pattern, handler);
    }

    public RestRouter put(String pattern, Handler handler) {
        return add("PUT", pattern, handler);
    }

    public RestRouter delete(String pattern, Handler handler) {
        return add("DELETE", pattern, handler);
    }

    private RestRouter add(String method, String pattern, Handler handler) {
        routes.add(new Route(method, split(pattern), handler));
        return this;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();
        try (exchange) {
            Response response;
            try {
                response = dispatch(exchange, method, path);
            } catch (ApiException e) {
                response = error(e.getStatus(), e.getCode(), e.getMessage(), e.getDetails(), path);
            } catch (Exception e) {
                LOG.log(Level.SEVERE, method + " " + path + " a échoué", e);
                response = error(500, "ERREUR_INTERNE", "Erreur interne du serveur", List.of(), path);
            }
            write(exchange, response);
        }
    }

    private Response dispatch(HttpExchange exchange, String method, String path) throws Exception {
        String[] actual = split(path);
        Set<String> allowed = new LinkedHashSet<>();
        for (Route route : routes) {
            Map<String, String> params = match(route.segments(), actual);
            if (params == null) {
                continue;
            }
            if (route.method().equals(method)) {
                byte[] body = exchange.getRequestBody().readAllBytes();
                Request request = new Request(method, path, params, parseQuery(exchange.getRequestURI().getRawQuery()), body);
                return route.handler().handle(request);
            }
            allowed.add(route.method());
        }
        if (!allowed.isEmpty()) {
            Response response = error(405, "METHODE_NON_AUTORISEE",
                    "Méthode " + method + " non autorisée sur " + path, List.of(), path);
            return new Response(405, response.body(), Map.of("Allow", String.join(", ", allowed)));
        }
        throw ApiException.notFound("ROUTE_INTROUVABLE", "Aucune ressource à l'adresse " + path);
    }

    private static Response error(int status, String code, String message, List<String> details, String path) {
        ErrorBody body = new ErrorBody(OffsetDateTime.now().toString(), status, reason(status), code, message,
                details, path);
        return new Response(status, body, Map.of());
    }

    private static String reason(int status) {
        return switch (status) {
            case 400 -> "Bad Request";
            case 404 -> "Not Found";
            case 405 -> "Method Not Allowed";
            case 409 -> "Conflict";
            case 500 -> "Internal Server Error";
            case 502 -> "Bad Gateway";
            case 503 -> "Service Unavailable";
            default -> "Error";
        };
    }

    private static void write(HttpExchange exchange, Response response) throws IOException {
        response.headers().forEach((k, v) -> exchange.getResponseHeaders().set(k, v));
        if (response.body() == null) {
            exchange.sendResponseHeaders(response.status(), -1);
            return;
        }
        byte[] bytes = Json.write(response.body());
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(response.status(), bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private static String[] split(String path) {
        return Arrays.stream(path.split("/")).filter(s -> !s.isEmpty()).toArray(String[]::new);
    }

    private static Map<String, String> match(String[] pattern, String[] actual) {
        if (pattern.length != actual.length) {
            return null;
        }
        Map<String, String> params = new LinkedHashMap<>();
        for (int i = 0; i < pattern.length; i++) {
            if (pattern[i].startsWith("{") && pattern[i].endsWith("}")) {
                params.put(pattern[i].substring(1, pattern[i].length() - 1),
                        URLDecoder.decode(actual[i], StandardCharsets.UTF_8));
            } else if (!pattern[i].equals(actual[i])) {
                return null;
            }
        }
        return params;
    }

    private static Map<String, String> parseQuery(String rawQuery) {
        Map<String, String> query = new LinkedHashMap<>();
        if (rawQuery == null || rawQuery.isEmpty()) {
            return query;
        }
        for (String pair : rawQuery.split("&")) {
            int eq = pair.indexOf('=');
            String key = eq < 0 ? pair : pair.substring(0, eq);
            String value = eq < 0 ? "" : pair.substring(eq + 1);
            query.put(URLDecoder.decode(key, StandardCharsets.UTF_8), URLDecoder.decode(value, StandardCharsets.UTF_8));
        }
        return query;
    }
}
