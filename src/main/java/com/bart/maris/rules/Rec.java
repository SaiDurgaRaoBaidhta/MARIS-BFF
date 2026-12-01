package com.bart.maris.rules;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One record a rule keeps between program calls, like the old screen's record variable of the same name: its values by
 * JSON field name, reached with a path such as {@code dataRow[3].yard.yrd} (indexes are 1-based, as in EGL).
 * {@link Programs#call} sends it and replaces its values with what the program hands back.
 */
public final class Rec {
    public final String name;
    private Map<String, Object> values = new LinkedHashMap<>();

    public Rec(String name) {
        this.name = name;
    }

    /** EGL "set ... empty": every field back to blank / zero */
    public Rec clear() {
        values = new LinkedHashMap<>();
        return this;
    }

    public Map<String, Object> values() {
        return values;
    }

    void replace(Map<String, Object> v) {
        values = v == null ? new LinkedHashMap<>() : deepCopy(v);
    }

    /** a field's text, right-trimmed ("" when unset) */
    public String text(String path) {
        Object v = get(path);
        if (v == null) return "";
        if (v instanceof Number n) return Egl.plain(n);
        return Egl.rtrim(v.toString());
    }

    /** a numeric field's value (0 when unset or not a number) */
    public long num(String path) {
        return Egl.number(get(path));
    }

    /** a field's value as stored (String, Number, Map for a group, List for an array), or null when unset */
    @SuppressWarnings("unchecked")
    public Object get(String path) {
        Object cur = values;
        for (String seg : path.split("\\.")) {
            int b = seg.indexOf('[');
            String key = b < 0 ? seg : seg.substring(0, b);
            if (!(cur instanceof Map<?, ?> m)) return null;
            cur = ((Map<String, Object>) m).get(key);
            if (b >= 0) {
                int i = Integer.parseInt(seg.substring(b + 1, seg.length() - 1));
                if (!(cur instanceof List<?> l) || i < 1 || i > l.size()) return null;
                cur = l.get(i - 1);
            }
        }
        return cur;
    }

    /** sets a field (creating the groups and rows on the way) */
    @SuppressWarnings("unchecked")
    public Rec set(String path, Object value) {
        String[] segs = path.split("\\.");
        Map<String, Object> cur = values;
        for (int s = 0; s < segs.length; s++) {
            String seg = segs[s];
            int b = seg.indexOf('[');
            String key = b < 0 ? seg : seg.substring(0, b);
            boolean last = s == segs.length - 1;
            if (b < 0) {
                if (last) { cur.put(key, value); return this; }
                Object next = cur.get(key);
                if (!(next instanceof Map)) { next = new LinkedHashMap<String, Object>(); cur.put(key, next); }
                cur = (Map<String, Object>) next;
            } else {
                int i = Integer.parseInt(seg.substring(b + 1, seg.length() - 1));
                Object l = cur.get(key);
                if (!(l instanceof List)) { l = new ArrayList<>(); cur.put(key, l); }
                List<Object> list = (List<Object>) l;
                while (list.size() < i) list.add(null);
                if (last) { list.set(i - 1, value); return this; }
                Object next = list.get(i - 1);
                if (!(next instanceof Map)) { next = new LinkedHashMap<String, Object>(); list.set(i - 1, next); }
                cur = (Map<String, Object>) next;
            }
        }
        return this;
    }

    /** the rows of an array field as stored (each a Map for a group row) */
    @SuppressWarnings("unchecked")
    public List<Object> rows(String path) {
        Object v = get(path);
        return v instanceof List<?> l ? (List<Object>) l : List.of();
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> deepCopy(Map<String, Object> m) {
        Map<String, Object> out = new LinkedHashMap<>();
        m.forEach((k, v) -> out.put(k, copy(v)));
        return out;
    }

    @SuppressWarnings("unchecked")
    private static Object copy(Object v) {
        if (v instanceof Map<?, ?> m) return deepCopy((Map<String, Object>) m);
        if (v instanceof List<?> l) { List<Object> c = new ArrayList<>(); for (Object o : l) c.add(copy(o)); return c; }
        return v;
    }

    @Override
    public String toString() {
        return name + values;
    }
}
