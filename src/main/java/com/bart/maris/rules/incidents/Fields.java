package com.bart.maris.rules.incidents;

import com.bart.maris.rules.Egl;
import com.bart.maris.rules.Rec;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

/**
 * The old runtime's value rules as VHCI02I's statement groups use them. Text fields are kept as exactly as many
 * characters as the field holds (blank padded), so a group is the concatenation of its parts and a part is a substring,
 * as in the old record's bytes.
 */
final class Fields {
    private Fields() {}

    /**
     * a value stored in a CHAR(len) field: its text (a number as plain digits, null as "null"), characters past ISO-8859-1
     * as '?', cut or blank padded to len
     */
    static String chars(Object value, int len) {
        String s = value instanceof BigDecimal bd ? Egl.plain(bd) : String.valueOf(value);
        StringBuilder b = new StringBuilder(len);
        for (int i = 0; i < len; i++) {
            char c = i < s.length() ? s.charAt(i) : ' ';
            b.append(c <= 0xFF ? c : '?');
        }
        return b.toString();
    }

    /** a field of a program record as the old record held it: its text blank padded to len (a number as its digits) */
    static String raw(Rec r, String path, int len) {
        Object v = r.get(path);
        if (v == null) return chars("", len);
        if (v instanceof Number n) return chars(Egl.plain(n), len);
        if (v instanceof Map<?, ?> || v instanceof List<?>) return chars("", len);
        return chars(v.toString(), len);
    }

    /** text as EGL reads it back: trailing blanks (and NULs) left off */
    static String rtrim(String s) {
        return Egl.rtrim(s);
    }

    /** {@code a == b} on text */
    static boolean eq(String a, String b) {
        return Egl.eq(a, b);
    }

    /** a value moved into a number field, before the field keeps its digits: text that is not a number counts as 0 */
    static long number(Object v) {
        BigDecimal n;
        if (v == null) n = BigDecimal.ZERO;
        else if (v instanceof BigDecimal bd) n = bd;
        else if (v instanceof Number x) n = new BigDecimal(x.toString());
        else {
            String s = v.toString().strip();
            try {
                n = s.isEmpty() ? BigDecimal.ZERO : new BigDecimal(s.startsWith("+") ? s.substring(1) : s);
            } catch (NumberFormatException e) {
                n = BigDecimal.ZERO;
            }
        }
        return n.setScale(0, RoundingMode.DOWN).remainder(BigDecimal.TEN.pow(18)).longValueExact();
    }

    /** a number stored in an unsigned NUM(len) field (high-order digits dropped, the sign too) */
    static long num(long v, int len) {
        return Egl.num(v, len);
    }

    /** a number stored in a SMALLINT field */
    static long smallint(long v) {
        return Egl.smallint(v);
    }

    /** NUM(len) digits as the field's characters ("07") */
    static String zoned(long v, int len) {
        return Egl.zoned(v, len);
    }

    /** a NUM field read from characters (each one's code mod 16; negative when the last is not a digit) */
    static long readZoned(String chars) {
        return Egl.readZoned(chars);
    }

    /** {@code X is numeric} on a text field: not blank and only digits once trailing blanks are left off */
    static boolean numeric(String s) {
        String t = Egl.rtrim(s);
        if (t.isEmpty()) return false;
        for (int i = 0; i < t.length(); i++) if (t.charAt(i) < '0' || t.charAt(i) > '9') return false;
        return true;
    }

    /** {@code text == n} for a text field and a number: numerically when the text is a number, else as text */
    static boolean eqNumber(String text, long n) {
        String t = text.strip();
        if (!t.isEmpty()) {
            try {
                return new BigDecimal(t).compareTo(BigDecimal.valueOf(n)) == 0;
            } catch (NumberFormatException e) {
                // not a number: compared as text
            }
        }
        return Egl.rtrim(text).equals(Long.toString(n));
    }

    /** a group's part replaced: {@code whole} with {@code len} characters at {@code at} (0-based) set to the value */
    static String part(String whole, int at, int len, Object value) {
        return whole.substring(0, at) + chars(value, len) + whole.substring(at + len);
    }
}
