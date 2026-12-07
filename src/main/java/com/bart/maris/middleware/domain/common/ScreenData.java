package com.bart.maris.middleware.domain.common;

import com.bart.maris.middleware.legacy.layout.FieldLayout;
import com.bart.maris.middleware.legacy.layout.FieldType;
import com.bart.maris.middleware.legacy.layout.RecordLayout;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fixed values once read from the old screen bundle (message texts, captions, choices, record field widths, screen
 * wiring), now kept as Java constants: each module's generated {@code *ScreenData} class holds a table of
 * "lookup key" -> value (JSON text). Nothing here reads the bundle; the tables are generated from it by
 * Docs/work/partb-tools/GenScreenData.java and every value is checked against the bundle by the module's
 * {@code *ScreenDataTest}, so a wrong copy fails the build.
 */
public final class ScreenData {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Map<String, JsonNode> PARSED = new ConcurrentHashMap<>();
    /** the text a null argument has in a key */
    public static final String NULL = "<null>";

    private ScreenData() {}

    /** a table from its key/value pairs (as the generated classes list them) */
    public static Map<String, String> table(String... pairs) {
        if (pairs.length % 2 != 0) throw new IllegalArgumentException("odd number of key/value texts");
        Map<String, String> out = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            String old = out.put(pairs[i], pairs[i + 1]);
            if (old != null && !old.equals(pairs[i + 1])) throw new IllegalStateException("two values for " + pairs[i]);
        }
        return Collections.unmodifiableMap(out);
    }

    /** several tables as one (the same key must have the same value) */
    @SafeVarargs
    public static Map<String, String> union(Map<String, String>... tables) {
        Map<String, String> out = new LinkedHashMap<>();
        for (Map<String, String> t : tables) {
            for (Map.Entry<String, String> e : t.entrySet()) {
                String old = out.put(e.getKey(), e.getValue());
                if (old != null && !old.equals(e.getValue())) throw new IllegalStateException("two values for " + e.getKey());
            }
        }
        return Collections.unmodifiableMap(out);
    }

    /** a long value split into pieces (a Java text constant holds at most 64 KB) */
    public static String join(String... pieces) {
        return String.join("", pieces);
    }

    /** the lookup key: the lookup's name and its arguments, joined by "|" (null as {@link #NULL}) */
    public static String key(String kind, Object... args) {
        StringBuilder b = new StringBuilder(kind);
        for (Object a : args) b.append('|').append(a == null ? NULL : a.toString());
        return b.toString();
    }

    /** a value of a table; a missing one stops the caller like the old bundle lookup did */
    public static JsonNode get(Map<String, String> data, String kind, Object... args) {
        String key = key(kind, args);
        String v = data.get(key);
        if (v == null) throw new IllegalStateException("no screen data for " + key + " (regenerate with Docs/work/partb-tools/GenScreenData.java)");
        return PARSED.computeIfAbsent(v, ScreenData::parse);
    }

    private static JsonNode parse(String v) {
        try {
            return JSON.readTree(v);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("bad screen data value " + v, e);
        }
    }

    public static String text(Map<String, String> data, String kind, Object... args) {
        return get(data, kind, args).asText();
    }

    public static int number(Map<String, String> data, String kind, Object... args) {
        return get(data, kind, args).asInt();
    }

    public static List<String> texts(Map<String, String> data, String kind, Object... args) {
        return texts(get(data, kind, args));
    }

    public static List<String> texts(JsonNode n) {
        List<String> out = new ArrayList<>();
        n.forEach(x -> out.add(x.asText()));
        return List.copyOf(out);
    }

    /** text -> text pairs kept in their order (a JSON object) */
    public static Map<String, String> pairs(JsonNode n) {
        Map<String, String> out = new LinkedHashMap<>();
        n.fields().forEachRemaining(e -> out.put(e.getKey(), e.getValue().asText()));
        return out;
    }

    /**
     * a record field from its compact form [name, json, type, length, decimals, bytes, occurs, offset, filler,
     * [children...]]
     */
    public static FieldLayout field(JsonNode n) {
        List<FieldLayout> children = new ArrayList<>();
        n.path(9).forEach(c -> children.add(field(c)));
        return new FieldLayout(n.path(0).asText(), n.path(1).asText(), FieldType.valueOf(n.path(2).asText()), n.path(3).asInt(), n.path(4).asInt(),
                n.path(5).asInt(), n.path(6).asInt(), n.path(7).asInt(), n.path(8).asBoolean(), children);
    }

    /** a record layout from its compact form [name, pkg, length, [fields...]] */
    public static RecordLayout record(JsonNode n) {
        List<FieldLayout> fields = new ArrayList<>();
        n.path(3).forEach(c -> fields.add(field(c)));
        return new RecordLayout(n.path(0).asText(), n.path(1).asText(), n.path(2).asInt(), fields);
    }
}
