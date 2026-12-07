package com.bart.maris.rules.config;

import com.bart.maris.rules.config.CarLayout.Field;
import com.bart.maris.rules.config.CarLayout.Path;
import com.bart.maris.rules.config.CarLayout.Type;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One of the car configuration screen's (VHCF01I) record variables as its bytes (a copy of the queries rules' Mem, with
 * a write listener: the old screen's field events fire on the fields written, see {@link CarScreen}). Every read and
 * write follows the old runtime's value rules:
 *
 * <ul>
 *   <li>text is ISO-8859-1, blank padded and cut to the field; a group or a text field reads as its raw characters;</li>
 *   <li>NUM fields are zoned digits; each byte counts as its code mod 16 when read, and a NUM moved into text keeps its
 *       digits ("07");</li>
 *   <li>numbers stored lose excess decimals and high-order digits (NUM unsigned, SMALLINT / INT wrapped);</li>
 *   <li>a subscript outside an array reads as blank / 0 and its write is skipped; a missing subscript is row 1; a write to
 *       an array field with no subscript writes every row;</li>
 *   <li>"set empty" writes each field's empty value (blanks, NUM zeros, binary zeros).</li>
 * </ul>
 *
 * A record goes to a backend program as the values the program's parameter takes ({@link #values}) and comes back the
 * same way ({@link #load}).
 */
public final class CarMem {
    /** told of every write: the field written (null: the whole record) */
    interface Listener {
        void written(CarMem rec, Path path);
    }

    public final String name;
    public final CarLayout layout;
    private byte[] data;
    private Listener listener = (r, p) -> {};

    public CarMem(String name, CarLayout layout) {
        this.name = name;
        this.layout = layout;
        this.data = blank(layout);
    }

    void listen(Listener l) {
        this.listener = l;
    }

    /** the record was written as a whole (e.g. handed to a program and back) */
    void touched() {
        listener.written(this, null);
    }

    /** the record's characters (a record read as text) */
    public String chars() {
        return chars(data, 0, data.length);
    }

    /** a record assigned whole from another record: its bytes (cut or padded with blanks) */
    public void set(CarMem source) {
        byte[] b = source.data;
        int n = Math.min(b.length, data.length);
        System.arraycopy(b, 0, data, 0, n);
        Arrays.fill(data, n, data.length, (byte) ' ');
        listener.written(this, null);
    }

    // ---- references ---------------------------------------------------------------------------------------------

    /** a field (by its EGL name) with its subscripts, 1-based */
    public Ref at(String field, int... idx) {
        return new Ref(this, layout.path(field), idx);
    }

    public String text(String field, int... idx) {
        return at(field, idx).text();
    }

    public BigDecimal num(String field, int... idx) {
        return at(field, idx).num();
    }

    public long n(String field, int... idx) {
        return at(field, idx).num().longValue();
    }

    /**
     * an assignment: a value (text, number), or another field ({@link Ref}: a group or a NUM moved into text keeps its
     * characters), or a whole record (its characters)
     */
    public void set(String field, Object value, int... idx) {
        if (value instanceof Ref r) at(field, idx).set(r);
        else if (value instanceof CarMem m) at(field, idx).set(m.chars());
        else at(field, idx).set(value);
    }

    /** EGL {@code set X empty} on the whole record */
    public void clear() {
        data = blank(layout);
        listener.written(this, null);
    }

    /** one field of a record, as an EGL name with subscripts refers to it */
    public static final class Ref {
        final CarMem mem;
        final Path path;
        final int[] idx;

        Ref(CarMem mem, Path path, int[] idx) {
            this.mem = mem;
            this.path = path;
            this.idx = idx;
        }

        public Field field() {
            return path.field();
        }

        boolean wholeArray() {
            return idx.length < path.dims().size();
        }

        /** the element's byte offset, or -1 when a subscript is outside its array */
        int offset() {
            int off = 0, d = 0;
            for (Field f : path.chain()) {
                off += f.offset();
                if (f.occurs() > 1) {
                    int i = d < idx.length ? idx[d] : 1;
                    d++;
                    if (i < 1 || i > f.occurs()) return -1;
                    off += (i - 1) * f.bytes();
                }
            }
            return off;
        }

        /** whether every subscript is inside its array */
        public boolean inRange() {
            return offset() >= 0;
        }

        /** the value as the old runtime read it: String for text and groups, BigDecimal for numbers */
        public Object read() {
            int off = offset();
            if (off < 0) return isText(field()) ? "" : BigDecimal.ZERO;
            return readAt(field(), mem.data, off);
        }

        /** the value as text, blanks at the end removed */
        public String text() {
            return rtrim(string(read()));
        }

        /** the element's characters, untrimmed ("" outside the array) */
        public String raw() {
            int off = offset();
            return off < 0 ? "" : chars(mem.data, off, field().bytes());
        }

        public BigDecimal num() {
            return number(read());
        }

        /** an assignment of a value (text or number) */
        public void set(Object value) {
            if (wholeArray()) {
                for (int[] e : elements()) new Ref(mem, path, e).set(value);
                return;
            }
            int off = offset();
            if (off < 0) return;
            write(field(), value, mem.data, off);
            mem.listener.written(mem, path);
        }

        /** an assignment from another field: a group or a NUM moved into text keeps its characters */
        public void set(Ref source) {
            Object v = source.value(isText(field()));
            if (v instanceof byte[] b) {
                if (wholeArray()) {
                    for (int[] e : elements()) new Ref(mem, path, e).set(source);
                    return;
                }
                int off = offset();
                if (off < 0) return;
                int n = Math.min(b.length, field().bytes());
                System.arraycopy(b, 0, mem.data, off, n);
                Arrays.fill(mem.data, off + n, off + field().bytes(), (byte) ' ');
                mem.listener.written(mem, path);
            } else {
                set(v);
            }
        }

        /** what this field hands an assignment (EGL valueFor): bytes for a group into text, digits for a NUM into text */
        Object value(boolean toText) {
            Field f = field();
            if (toText && (f.group() || f.type().zoned())) {
                int off = offset();
                if (off < 0) return read();
                byte[] b = Arrays.copyOfRange(mem.data, off, off + f.bytes());
                if (f.type().zoned() && !f.group()) return chars(b, 0, b.length).replaceAll("[\\x70-\\x79]$", "");
                return b;
            }
            return read();
        }

        /** EGL {@code set X empty} on one field (every row when it is an array); one write event either way */
        public void clear() {
            blankNoEvent();
            mem.listener.written(mem, path);
        }

        private void blankNoEvent() {
            if (wholeArray()) {
                for (int[] e : elements()) new Ref(mem, path, e).blankNoEvent();
                return;
            }
            int off = offset();
            if (off < 0) return;
            blankElement(field(), mem.data, off);
        }

        private List<int[]> elements() {
            List<Field> dims = path.dims();
            List<int[]> out = new ArrayList<>();
            int[] cur = Arrays.copyOf(idx, dims.size());
            fill(dims, cur, idx.length, out);
            return out;
        }

        private static void fill(List<Field> dims, int[] cur, int d, List<int[]> out) {
            if (d == dims.size()) { out.add(cur.clone()); return; }
            for (int i = 1; i <= dims.get(d).occurs(); i++) { cur[d] = i; fill(dims, cur, d + 1, out); }
        }
    }

    /**
     * the rows of the record's first array field as the old tables listed them: each row's fields by their old names
     * (VAGen_ left off, upper case), text trimmed, numbers as numbers; the rows after the last one with a description
     * (DESC), or after the last one with anything in it, left out
     */
    public List<Map<String, Object>> tableRows() {
        for (Field f : layout.fields) {
            if (!f.array()) continue;
            List<Map<String, Object>> out = new ArrayList<>();
            for (int i = 0; i < f.occurs(); i++) {
                int pos = f.offset() + i * f.bytes();
                Map<String, Object> row = new LinkedHashMap<>();
                for (Field c : f.children()) {
                    Object v = c.filler() ? null : readElement(c, data, pos + c.offset());
                    String name = c.name().startsWith("VAGen_") ? c.name().substring(6) : c.name();
                    row.put(name.toUpperCase(java.util.Locale.ROOT), v instanceof String str ? str.strip() : v);
                }
                out.add(row);
            }
            while (!out.isEmpty() && (out.get(out.size() - 1).containsKey("DESC") ? emptyCell(out.get(out.size() - 1).get("DESC"))
                    : out.get(out.size() - 1).values().stream().allMatch(CarMem::emptyCell))) out.remove(out.size() - 1);
            return out;
        }
        return List.of();
    }

    private static boolean emptyCell(Object v) {
        return v == null || v instanceof String s && s.isBlank() || v instanceof Number n && n.doubleValue() == 0;
    }

    /** the record as a program parameter's values, without leaving out blank rows (as a screen's record reads whole) */
    public Map<String, Object> allValues() {
        Map<String, Object> out = new LinkedHashMap<>();
        for (Field f : layout.fields) {
            if (f.filler()) continue;
            if (f.array()) {
                List<Object> items = new ArrayList<>(f.occurs());
                for (int i = 0; i < f.occurs(); i++) items.add(readElement(f, data, f.offset() + i * f.bytes()));
                out.put(f.json(), items);
            } else {
                out.put(f.json(), readElement(f, data, f.offset()));
            }
        }
        return out;
    }

    // ---- to and from a backend program -----------------------------------------------------------------------------

    /** the record as a program parameter's values (blank rows at the end of a table left out) */
    public Map<String, Object> values() {
        return readFields(layout.fields, data, 0);
    }

    /** the record as a program handed it back (fields it did not send are empty) */
    public void load(Map<String, ?> values) {
        byte[] buf = blank(layout);
        if (values != null) writeFields(layout.fields, values, buf, 0);
        data = buf;
    }

    private static Map<String, Object> readFields(List<Field> fields, byte[] buf, int base) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (Field f : fields) {
            if (f.filler()) continue;
            if (f.array()) {
                List<Object> items = new ArrayList<>(f.occurs());
                for (int i = 0; i < f.occurs(); i++) items.add(readElement(f, buf, base + f.offset() + i * f.bytes()));
                while (!items.isEmpty() && isEmpty(items.get(items.size() - 1))) items.remove(items.size() - 1);
                out.put(f.json(), items);
            } else {
                out.put(f.json(), readElement(f, buf, base + f.offset()));
            }
        }
        return out;
    }

    private static Object readElement(Field f, byte[] buf, int pos) {
        if (f.group()) return readFields(f.children(), buf, pos);
        Type t = f.type();
        if (t.text()) {
            int end = pos + f.bytes();
            while (end > pos && buf[end - 1] == ' ') end--;
            return new String(buf, pos, end - pos, StandardCharsets.ISO_8859_1);
        }
        if (t == Type.HEX) return java.util.HexFormat.of().withUpperCase().formatHex(buf, pos, pos + f.bytes());
        BigInteger v = t.zoned() ? readZoned(buf, pos, f.bytes()) : t.packed() ? readPacked(buf, pos, f.bytes())
                : new BigInteger(Arrays.copyOfRange(buf, pos, pos + f.bytes()));
        if (f.decimals() > 0) return new BigDecimal(v, f.decimals());
        return v.bitLength() < 64 ? (Object) v.longValueExact() : v;
    }

    private static boolean isEmpty(Object v) {
        if (v == null) return true;
        if (v instanceof String s) return s.isBlank();
        if (v instanceof Long l) return l == 0L;
        if (v instanceof BigInteger b) return b.signum() == 0;
        if (v instanceof BigDecimal d) return d.signum() == 0;
        if (v instanceof Map<?, ?> m) return m.values().stream().allMatch(CarMem::isEmpty);
        if (v instanceof List<?> l) return l.stream().allMatch(CarMem::isEmpty);
        return false;
    }

    @SuppressWarnings("unchecked")
    private static void writeFields(List<Field> fields, Map<String, ?> values, byte[] buf, int base) {
        for (Field f : fields) {
            if (f.filler()) continue;
            Object v = values.containsKey(f.json()) ? values.get(f.json()) : values.get(f.name());
            if (v == null) continue;
            if (f.array()) {
                if (!(v instanceof List<?> list)) continue;
                for (int i = 0; i < Math.min(list.size(), f.occurs()); i++) {
                    Object e = list.get(i);
                    if (e != null) writeElement(f, e, buf, base + f.offset() + i * f.bytes());
                }
            } else {
                writeElement(f, v, buf, base + f.offset());
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static void writeElement(Field f, Object v, byte[] buf, int pos) {
        if (f.group() && v instanceof Map<?, ?> m) writeFields(f.children(), (Map<String, ?>) m, buf, pos);
        else if (!(v instanceof Map<?, ?>) && !(v instanceof List<?>)) write(f, v, buf, pos);
    }

    // ---- the old runtime's value rules -----------------------------------------------------------------------------

    static boolean isText(Field f) {
        return f.type().text() || f.type() == Type.HEX;
    }

    /** a group of text type, or a text field: read as characters */
    private static boolean readsAsText(Field f) {
        return f.type().text() || f.group() && !f.type().packed() && !f.type().zoned() && !f.type().binary();
    }

    static Object readAt(Field f, byte[] buf, int pos) {
        if (readsAsText(f)) return chars(buf, pos, f.bytes());
        if (f.type() == Type.HEX) return java.util.HexFormat.of().withUpperCase().formatHex(buf, pos, pos + f.bytes());
        try {
            BigInteger v = f.type().zoned() ? readZoned(buf, pos, f.bytes()) : f.type().packed() ? readPacked(buf, pos, f.bytes())
                    : new BigInteger(Arrays.copyOfRange(buf, pos, pos + f.bytes()));
            return new BigDecimal(v, f.decimals());
        } catch (RuntimeException e) {
            return BigDecimal.ZERO;
        }
    }

    static void write(Field f, Object value, byte[] buf, int pos) {
        if (value instanceof Boolean b) value = b ? BigDecimal.ONE : BigDecimal.ZERO;
        Type t = f.type();
        if (t.text()) {
            writeText(value instanceof BigDecimal bd ? plain(bd) : value instanceof Number n ? plain(new BigDecimal(n.toString())) : String.valueOf(value),
                    buf, pos, f.bytes());
            return;
        }
        if (t == Type.HEX) {
            try {
                String s = String.valueOf(value).strip();
                byte[] b = java.util.HexFormat.of().parseHex(s.length() % 2 == 0 ? s : s + "0");
                if (b.length > f.bytes()) throw new IllegalArgumentException();
                System.arraycopy(b, 0, buf, pos, b.length);
                Arrays.fill(buf, pos + b.length, pos + f.bytes(), (byte) 0);
            } catch (IllegalArgumentException e) {
                Arrays.fill(buf, pos, pos + f.bytes(), (byte) 0);
            }
            return;
        }
        BigDecimal n = number(value).setScale(f.decimals(), RoundingMode.DOWN);
        int digits = switch (t) {
            case SMALLINT -> 5;
            case INT -> 10;
            case BIGINT -> 19;
            case BIN -> f.length() <= 4 ? 5 : f.length() <= 9 ? 10 : 19;
            default -> f.length();
        };
        BigInteger unscaled = n.unscaledValue();
        BigInteger kept = unscaled.abs().mod(BigInteger.TEN.pow(digits));
        if (unscaled.signum() < 0 && !t.zoned()) kept = kept.negate();
        if (t.binary()) {
            long max = switch (f.bytes()) { case 2 -> Short.MAX_VALUE; case 4 -> Integer.MAX_VALUE; default -> Long.MAX_VALUE; };
            long v = kept.longValue();
            if (v > max || v < -max - 1) kept = BigInteger.valueOf(f.bytes() == 2 ? (short) v : f.bytes() == 4 ? (int) v : v);
            byte[] two = kept.toByteArray();
            byte fill = (byte) (kept.signum() < 0 ? 0xFF : 0x00);
            for (int i = 0; i < f.bytes(); i++) {
                int src = two.length - f.bytes() + i;
                buf[pos + i] = src >= 0 ? two[src] : fill;
            }
        } else if (t.packed()) {
            int nibbles = f.bytes() * 2;
            String ds = kept.abs().toString();
            int[] nib = new int[nibbles];
            for (int i = 0; i < ds.length() && nibbles - 1 - ds.length() + i >= 0; i++) nib[nibbles - 1 - ds.length() + i] = ds.charAt(i) - '0';
            nib[nibbles - 1] = kept.signum() < 0 ? 0x0D : t == Type.PACF ? 0x0F : 0x0C;
            for (int i = 0; i < f.bytes(); i++) buf[pos + i] = (byte) ((nib[2 * i] << 4) | nib[2 * i + 1]);
        } else {
            String ds = kept.abs().toString();
            int len = f.bytes();
            for (int i = 0; i < len; i++) {
                int src = ds.length() - len + i;
                buf[pos + i] = (byte) (src >= 0 ? ds.charAt(src) : '0');
            }
        }
    }

    static void writeText(String s, byte[] buf, int pos, int len) {
        int n = Math.min(len, buf.length - pos);
        for (int i = 0; i < n; i++) {
            char c = i < s.length() ? s.charAt(i) : ' ';
            buf[pos + i] = (byte) (c <= 0xFF ? c : '?');
        }
    }

    static String chars(byte[] buf, int pos, int len) {
        return new String(buf, pos, Math.max(0, Math.min(len, buf.length - pos)), StandardCharsets.ISO_8859_1);
    }

    static BigInteger readZoned(byte[] buf, int pos, int len) {
        BigInteger v = BigInteger.ZERO;
        for (int i = 0; i < len; i++) v = v.multiply(BigInteger.TEN).add(BigInteger.valueOf((buf[pos + i] & 0xFF) % 16));
        int last = buf[pos + len - 1] & 0xFF;
        return last < 48 || last > 63 ? v.negate() : v;
    }

    static BigInteger readPacked(byte[] buf, int pos, int len) {
        BigInteger v = BigInteger.ZERO;
        for (int i = 0; i < len; i++) {
            int b = buf[pos + i] & 0xFF;
            v = v.multiply(BigInteger.TEN).add(BigInteger.valueOf(b >> 4));
            if (i < len - 1) v = v.multiply(BigInteger.TEN).add(BigInteger.valueOf(b & 0x0F));
        }
        int sign = buf[pos + len - 1] & 0x0F;
        return sign == 0x0D || sign == 0x0B ? v.negate() : v;
    }

    static byte[] blank(CarLayout layout) {
        byte[] buf = new byte[layout.length];
        Arrays.fill(buf, (byte) ' ');
        blankChildren(layout.fields, buf, 0);
        return buf;
    }

    private static void blankElement(Field f, byte[] buf, int pos) {
        writeDefault(f, buf, pos);
        blankChildren(f.children(), buf, pos);
    }

    private static void blankChildren(List<Field> fields, byte[] buf, int base) {
        for (Field f : fields) {
            for (int i = 0; i < f.occurs(); i++) blankElement(f, buf, base + f.offset() + i * f.bytes());
        }
    }

    private static void writeDefault(Field f, byte[] buf, int pos) {
        switch (f.type()) {
            case NUM, NUMC -> Arrays.fill(buf, pos, pos + f.bytes(), (byte) '0');
            case DECIMAL -> { Arrays.fill(buf, pos, pos + f.bytes(), (byte) 0); buf[pos + f.bytes() - 1] = 0x0C; }
            case PACF -> { Arrays.fill(buf, pos, pos + f.bytes(), (byte) 0); buf[pos + f.bytes() - 1] = 0x0F; }
            case SMALLINT, INT, BIGINT, BIN -> Arrays.fill(buf, pos, pos + f.bytes(), (byte) 0);
            default -> Arrays.fill(buf, pos, pos + f.bytes(), (byte) ' ');
        }
    }

    // ---- values ------------------------------------------------------------------------------------------------------

    /** a value as a number; text that is not a number counts as 0 */
    public static BigDecimal number(Object v) {
        if (v == null) return BigDecimal.ZERO;
        if (v instanceof BigDecimal bd) return bd;
        if (v instanceof Number n) return new BigDecimal(n.toString());
        if (v instanceof Boolean b) return b ? BigDecimal.ONE : BigDecimal.ZERO;
        String s = v.toString().strip();
        if (s.isEmpty()) return BigDecimal.ZERO;
        try {
            return new BigDecimal(s.startsWith("+") ? s.substring(1) : s);
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    public static String string(Object v) {
        if (v == null) return "";
        if (v instanceof BigDecimal bd) return plain(bd);
        return v.toString();
    }

    public static String plain(BigDecimal bd) {
        return bd.signum() == 0 && bd.scale() <= 0 ? "0" : bd.toPlainString();
    }

    public static String rtrim(String s) {
        int e = s.length();
        while (e > 0 && (s.charAt(e - 1) == ' ' || s.charAt(e - 1) == '\0')) e--;
        return s.substring(0, e);
    }

    /** EGL comparison: numbers numerically, text blank padded, text against a number numerically when it is one */
    public static int compare(Object a, Object b) {
        if (a instanceof Ref r) a = r.read();
        if (b instanceof Ref r) b = r.read();
        if (a instanceof Number && !(a instanceof BigDecimal)) a = number(a);
        if (b instanceof Number && !(b instanceof BigDecimal)) b = number(b);
        if (a instanceof BigDecimal x && b instanceof BigDecimal y) return x.compareTo(y);
        if (a instanceof BigDecimal x) {
            String s = string(b);
            return isNumberText(s) ? x.compareTo(number(s)) : plain(x).compareTo(rtrim(s));
        }
        if (b instanceof BigDecimal y) {
            String s = string(a);
            return isNumberText(s) ? number(s).compareTo(y) : rtrim(s).compareTo(plain(y));
        }
        return rtrim(string(a)).compareTo(rtrim(string(b)));
    }

    public static boolean eq(Object a, Object b) {
        return compare(a, b) == 0;
    }

    private static boolean isNumberText(String s) {
        String t = s.strip();
        if (t.isEmpty()) return false;
        try { new BigDecimal(t); return true; } catch (NumberFormatException e) { return false; }
    }

    /** EGL division: zero when dividing by zero, otherwise 16 significant digits */
    public static BigDecimal div(BigDecimal a, BigDecimal b) {
        return b.signum() == 0 ? BigDecimal.ZERO : a.divide(b, MathContext.DECIMAL64);
    }
}
