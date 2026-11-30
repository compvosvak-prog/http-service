package app.http;

import app.domain.ConflictException;
import app.domain.DomainException;
import app.domain.NotFoundException;
import app.domain.RuleViolationException;
import app.domain.ValidationException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Router implements HttpHandler {

    @FunctionalInterface
    public interface Handler {
        Response handle(Request request);
    }

    private static final int MAX_BODY_BYTES = 64 * 1024;

    private record Route(String[] pattern, Map<String, Handler> handlers) {
    }

    private final List<Route> routes = new ArrayList<>();
    private final JsonMapper mapper;

    public Router(JsonMapper mapper) {
        this.mapper = mapper;
    }

    public void add(String method, String pattern, Handler handler) {
        String[] segments = split(pattern);
        for (Route route : routes) {
            if (Arrays.equals(route.pattern, segments)) {
                route.handlers.put(method, handler);
                return;
            }
        }
        Map<String, Handler> handlers = new LinkedHashMap<>();
        handlers.put(method, handler);
        routes.add(new Route(segments, handlers));
    }

    @Override
    public void handle(HttpExchange exchange) {
        try {
            Response response;
            try {
                response = dispatch(exchange);
            } catch (ApiException e) {
                response = Response.error(e.status(), e.code(), e.getMessage());
            } catch (DomainException e) {
                response = fromDomain(e);
            } catch (Throwable t) {
                t.printStackTrace();
                response = Response.error(500, "internal_error", "Внутренняя ошибка сервера");
            }
            send(exchange, response);
        } catch (Throwable t) {
            System.err.println("Не удалось отправить ответ: " + t);
        } finally {
            exchange.close();
        }
    }

    private Response dispatch(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        String[] segments = split(exchange.getRequestURI().getRawPath());

        Route route = null;
        List<String> params = new ArrayList<>();
        if (segments != null) {
            for (Route candidate : routes) {
                params.clear();
                if (matches(candidate.pattern, segments, params)) {
                    route = candidate;
                    break;
                }
            }
        }
        if (route == null) {
            return Response.error(404, "not_found", "Такого адреса нет");
        }

        Handler handler = route.handlers.get(method);
        if (handler == null) {
            String allow = String.join(", ", route.handlers.keySet());
            return Response.error(405, "method_not_allowed",
                    "Метод " + method + " не поддерживается, допустимы: " + allow, Map.of("Allow", allow));
        }

        Map<String, String> query = parseQuery(exchange.getRequestURI().getRawQuery());
        byte[] body = new byte[0];
        if (method.equals("POST") || method.equals("PUT")) {
            body = exchange.getRequestBody().readNBytes(MAX_BODY_BYTES + 1);
            if (body.length > MAX_BODY_BYTES) {
                return Response.error(413, "payload_too_large", "Тело запроса больше " + MAX_BODY_BYTES + " байт");
            }
        }
        return handler.handle(new Request(List.copyOf(params), query, body, mapper));
    }

    private void send(HttpExchange exchange, Response response) throws IOException {
        response.headers().forEach((k, v) -> exchange.getResponseHeaders().set(k, v));
        if (response.body() == null) {
            exchange.sendResponseHeaders(response.status(), -1);
            return;
        }
        byte[] bytes = mapper.writeValueAsBytes(response.body());
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(response.status(), bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private static Response fromDomain(DomainException e) {
        if (e instanceof ValidationException) {
            return Response.error(400, "validation_error", e.getMessage());
        }
        if (e instanceof NotFoundException) {
            return Response.error(404, "not_found", e.getMessage());
        }
        if (e instanceof ConflictException) {
            return Response.error(409, "conflict", e.getMessage());
        }
        if (e instanceof RuleViolationException) {
            return Response.error(422, "rule_violation", e.getMessage());
        }
        return Response.error(500, "internal_error", "Внутренняя ошибка сервера");
    }

    private static String[] split(String path) {
        if (path == null || !path.startsWith("/")) {
            return null;
        }
        String rest = path.substring(1);
        if (rest.endsWith("/")) {
            rest = rest.substring(0, rest.length() - 1);
        }
        if (rest.isEmpty()) {
            return new String[0];
        }
        String[] parts = rest.split("/", -1);
        for (String part : parts) {
            if (part.isEmpty()) {
                return null;
            }
        }
        return parts;
    }

    private static boolean matches(String[] pattern, String[] actual, List<String> params) {
        if (pattern.length != actual.length) {
            return false;
        }
        for (int i = 0; i < pattern.length; i++) {
            if (pattern[i].startsWith("{")) {
                params.add(actual[i]);
            } else if (!pattern[i].equals(actual[i])) {
                return false;
            }
        }
        return true;
    }

    private static Map<String, String> parseQuery(String rawQuery) {
        Map<String, String> result = new LinkedHashMap<>();
        if (rawQuery == null || rawQuery.isEmpty()) {
            return result;
        }
        for (String pair : rawQuery.split("&")) {
            if (pair.isEmpty()) {
                continue;
            }
            int eq = pair.indexOf('=');
            String rawKey = eq < 0 ? pair : pair.substring(0, eq);
            String rawValue = eq < 0 ? "" : pair.substring(eq + 1);
            String key;
            String value;
            try {
                key = URLDecoder.decode(rawKey, StandardCharsets.UTF_8);
                value = URLDecoder.decode(rawValue, StandardCharsets.UTF_8);
            } catch (IllegalArgumentException e) {
                throw ApiException.badRequest("Некорректное кодирование параметров запроса");
            }
            if (result.put(key, value) != null) {
                throw ApiException.badRequest("Параметр '" + key + "' указан больше одного раза");
            }
        }
        return result;
    }
}
