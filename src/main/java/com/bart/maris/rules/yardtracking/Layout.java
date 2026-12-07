package com.bart.maris.rules.yardtracking;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The fixed layout of one old working record (a screen's record variable): its fields with their types, lengths, byte
 * offsets, arrays and the substructures that overlay them. Read from a compact text (see {@link TrackLayouts}), one
 * field per entry: {@code depth|NAME|json|TYPE|length|decimals|bytes|offset|occurs|filler}.
 */
public final class Layout {
    public enum Type {
        CHAR, MBCHAR, HEX, NUM, NUMC, DECIMAL, PACF, SMALLINT, INT, BIGINT, BIN;

        boolean zoned() { return this == NUM || this == NUMC; }

        boolean packed() { return this == DECIMAL || this == PACF; }

        boolean binary() { return this == SMALLINT || this == INT || this == BIGINT || this == BIN; }

        boolean text() { return this == CHAR || this == MBCHAR; }
    }

    /** one field; {@code offset} is relative to its parent element, {@code bytes} is one element's size */
    public record Field(String name, String json, Type type, int length, int decimals, int bytes, int offset, int occurs, boolean filler,
                        List<Field> children) {
        public boolean group() { return !children.isEmpty(); }

        public boolean array() { return occurs > 1; }
    }

    /** a field and the fields around it, outermost first */
    public record Path(List<Field> chain) {
        public Field field() { return chain.get(chain.size() - 1); }

        /** the array fields on the way (one subscript each) */
        public List<Field> dims() {
            List<Field> d = new ArrayList<>();
            for (Field f : chain) if (f.occurs() > 1) d.add(f);
            return d;
        }
    }

    public final String name;
    public final int length;
    public final List<Field> fields;
    private final Map<String, Path> byName = new HashMap<>();

    Layout(String name, String spec) {
        this.name = name;
        String[] parts = spec.split(";");
        this.length = Integer.parseInt(parts[0]);
        List<Object[]> flat = new ArrayList<>();
        for (int i = 1; i < parts.length; i++) {
            String[] p = parts[i].split("\\|", -1);
            flat.add(new Object[]{Integer.parseInt(p[0]), p});
        }
        int[] pos = {0};
        this.fields = build(flat, pos, 0);
        index(fields, new ArrayList<>());
    }

    private static List<Field> build(List<Object[]> flat, int[] pos, int depth) {
        List<Field> out = new ArrayList<>();
        while (pos[0] < flat.size() && (int) flat.get(pos[0])[0] == depth) {
            String[] p = (String[]) flat.get(pos[0])[1];
            pos[0]++;
            List<Field> children = build(flat, pos, depth + 1);
            out.add(new Field(p[1], p[2], Type.valueOf(p[3]), Integer.parseInt(p[4]), Integer.parseInt(p[5]), Integer.parseInt(p[6]),
                    Integer.parseInt(p[7]), Math.max(1, Integer.parseInt(p[8])), p[9].equals("1"), List.copyOf(children)));
        }
        return out;
    }

    /** EGL's lookup of a field by its name anywhere in the record: the first one, depth first */
    private void index(List<Field> fs, List<Field> chain) {
        for (Field f : fs) {
            chain.add(f);
            if (!f.filler()) byName.putIfAbsent(f.name().toUpperCase(Locale.ROOT), new Path(List.copyOf(chain)));
            index(f.children(), chain);
            chain.remove(chain.size() - 1);
        }
    }

    /** a field by its EGL name (the first one, as an unqualified name in the old code found it) */
    public Path path(String field) {
        Path p = byName.get(field.toUpperCase(Locale.ROOT));
        if (p == null) throw new IllegalArgumentException("no field " + field + " in " + name);
        return p;
    }

    public boolean has(String field) {
        return byName.containsKey(field.toUpperCase(Locale.ROOT));
    }
}
