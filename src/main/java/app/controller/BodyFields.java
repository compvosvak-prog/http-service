package app.controller;

import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

final class BodyFields {

    private final Map<String, Object> fields;

    BodyFields(Map<String, Object> fields) {
        if (fields == null) {
            throw ApiException.badRequest("Ожидается JSON-объект");
        }
        this.fields = fields;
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
