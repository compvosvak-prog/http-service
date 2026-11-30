package app.http;

import app.domain.CustomerInfo;
import app.domain.ReturnReceipt;
import app.domain.VehicleInfo;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class Views {
    private Views() {
    }

    static Map<String, Object> vehicle(VehicleInfo v) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", v.id());
        m.put("type", v.type().name());
        m.put("model", v.model());
        m.put("status", v.status().name());
        m.put("renterId", v.renterId());
        m.put("rentedAt", v.rentedAt() == null ? null : v.rentedAt().toString());
        m.put("minAge", v.minAge());
        m.put("requiresLicense", v.requiresLicense());
        return m;
    }

    static List<Map<String, Object>> vehicles(List<VehicleInfo> list) {
        return list.stream().map(Views::vehicle).toList();
    }

    static Map<String, Object> customer(CustomerInfo c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.id());
        m.put("name", c.name());
        m.put("age", c.age());
        m.put("hasDriverLicense", c.hasDriverLicense());
        m.put("totalSpent", c.totalSpent());
        return m;
    }

    static List<Map<String, Object>> customers(List<CustomerInfo> list) {
        return list.stream().map(Views::customer).toList();
    }

    static Map<String, Object> receipt(ReturnReceipt r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("vehicle", vehicle(r.vehicle()));
        m.put("customer", customer(r.customer()));
        m.put("minutes", r.minutes());
        m.put("cost", r.cost());
        return m;
    }
}
