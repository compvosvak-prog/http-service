package app.controller;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

final class QueryParams {
    private final Map<String, String> query;

    QueryParams(String rawQuery) {
        this.query = parseQuery(rawQuery);
    }

    static long id(String raw) {
        if (!raw.matches("[0-9]{1,18}")) {
            throw ApiException.badRequest("Некорректный идентификатор '" + raw + "'");
        }
        return Long.parseLong(raw);
    }

    void allowQuery(String... names) {
        Set<String> allowed = Set.of(names);
        Set<String> unknown = new TreeSet<>(query.keySet());
        unknown.removeAll(allowed);
        if (!unknown.isEmpty()) {
            throw ApiException.badRequest("Неизвестные параметры фильтра: " + unknown
                    + ", допустимы: " + new TreeSet<>(allowed));
        }
    }

    String queryString(String name) {
        return query.get(name);
    }

    Boolean queryBoolean(String name) {
        String v = query.get(name);
        if (v == null) {
            return null;
        }
        if (v.equalsIgnoreCase("true")) {
            return true;
        }
        if (v.equalsIgnoreCase("false")) {
            return false;
        }
        throw ApiException.badRequest("Параметр '" + name + "' должен быть true или false");
    }

    Long queryLong(String name) {
        String v = query.get(name);
        if (v == null) {
            return null;
        }
        if (!v.matches("[0-9]{1,18}")) {
            throw ApiException.badRequest("Параметр '" + name + "' должен быть целым неотрицательным числом");
        }
        return Long.parseLong(v);
    }

    Integer queryInt(String name) {
        Long v = queryLong(name);
        if (v == null) {
            return null;
        }
        if (v > Integer.MAX_VALUE) {
            throw ApiException.badRequest("Параметр '" + name + "' слишком большой");
        }
        return v.intValue();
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
