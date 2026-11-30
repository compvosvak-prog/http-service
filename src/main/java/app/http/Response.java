package app.http;

import java.util.LinkedHashMap;
import java.util.Map;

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

    public static Response error(int status, String code, String message) {
        return error(status, code, message, Map.of());
    }

    public static Response error(int status, String code, String message, Map<String, String> headers) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", code);
        body.put("message", message);
        return new Response(status, body, headers);
    }
}
