package app.http;

import tools.jackson.databind.json.JsonMapper;

import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

final class JsonObject {

    private final Map<String, Object> fields;

    private JsonObject(Map<String, Object> fields) {
        this.fields = fields;
    }

    @SuppressWarnings("unchecked")
    static JsonObject parse(byte[] body, JsonMapper mapper) {
        if (body.length == 0) {
            throw ApiException.badRequest("Тело запроса пустое, ожидается JSON-объект");
        }
        Object value;
        try {
            value = mapper.readValue(body, Object.class);
        } catch (Exception | StackOverflowError e) { 
            throw ApiException.badRequest("Тело запроса не является корректным JSON");
        }
        if (!(value instanceof Map<?, ?> map)) {
            throw ApiException.badRequest("Ожидается JSON-объект, а пришло что-то другое");
        }
        return new JsonObject((Map<String, Object>) map);
    }

    void allowOnly(String... names) {
        Set<String> allowed = Set.copyOf(Arrays.asList(names));
        Set<String> unknown = new TreeSet<>(fields.keySet());
        unknown.removeAll(allowed);
        if (!unknown.isEmpty()) {
            throw ApiException.badRequest("Неизвестные поля: " + unknown + ", допустимы: " + new TreeSet<>(allowed));
        }
    }

    String string(String name) {
        Object v = require(name);
        if (!(v instanceof String s)) {
            throw ApiException.badRequest("Поле '" + name + "' должно быть строкой");
        }
        return s;
    }

    int integer(String name) {
        Object v = require(name);
        if (!(v instanceof Integer i)) {
            throw ApiException.badRequest("Поле '" + name + "' должно быть целым числом");
        }
        return i;
    }

    long longValue(String name) {
        Object v = require(name);
        if (v instanceof Integer i) {
            return i;
        }
        if (v instanceof Long l) {
            return l;
        }
        throw ApiException.badRequest("Поле '" + name + "' должно быть целым числом");
    }

    boolean bool(String name, boolean defaultValue) {
        if (!fields.containsKey(name)) {
            return defaultValue;
        }
        if (!(fields.get(name) instanceof Boolean b)) {
            throw ApiException.badRequest("Поле '" + name + "' должно быть true или false");
        }
        return b;
    }

    private Object require(String name) {
        Object v = fields.get(name);
        if (v == null) {
            throw ApiException.badRequest("Не указано обязательное поле '" + name + "'");
        }
        return v;
    }
}
