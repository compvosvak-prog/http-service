package app.http;

import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public final class Request {

    private final List<String> pathParams;
    private final Map<String, String> query;
    private final byte[] body;
    private final JsonMapper mapper;

    Request(List<String> pathParams, Map<String, String> query, byte[] body, JsonMapper mapper) {
        this.pathParams = pathParams;
        this.query = query;
        this.body = body;
        this.mapper = mapper;
    }

    public long id(int index) {
        String raw = pathParams.get(index);
        if (!raw.matches("[0-9]{1,18}")) {
            throw ApiException.badRequest("Некорректный идентификатор '" + raw + "', нужно целое неотрицательное число");
        }
        return Long.parseLong(raw);
    }

    JsonObject json() {
        return JsonObject.parse(body, mapper);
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
}
