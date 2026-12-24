package com.fertimata.backend.common.util;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Pembungkus {@link ObjectMapper} untuk kolom JSON; error Jackson tidak bocor ke pemanggil. */
@Component
public class JsonSupport {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};
    private static final TypeReference<List<Object>> LIST_TYPE = new TypeReference<>() {};

    private final ObjectMapper objectMapper;

    public JsonSupport(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /** Null bila nilainya null. */
    public String toJson(Object value) {
        return value == null ? null : objectMapper.writeValueAsString(value);
    }

    /** Map kosong bila teks null/kosong. */
    public Map<String, Object> toMap(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        Map<String, Object> parsed = objectMapper.readValue(json, MAP_TYPE);
        return parsed == null ? Map.of() : Collections.unmodifiableMap(parsed);
    }

    /** List kosong bila teks null/kosong. */
    public List<Object> toList(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        List<Object> parsed = objectMapper.readValue(json, LIST_TYPE);
        return parsed == null ? List.of() : Collections.unmodifiableList(parsed);
    }

    public JsonNode readTree(String json) {
        return objectMapper.readTree(json);
    }

    public <T> T fromJson(String json, Class<T> type) {
        return objectMapper.readValue(json, type);
    }
}
