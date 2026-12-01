package com.bart.maris.rules;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * The old EGL value rules the translated statement groups depend on: fixed-length text, blank-padded comparison and
 * numbers that keep their low-order digits.
 */
public final class Egl {
    private Egl() {}

    /** text stored in a CHAR(len) field: cut to len, then (as read back) right-trimmed */
    public static String fit(String s, int len) {
        String v = s == null ? "" : s;
        return rtrim(v.length() > len ? v.substring(0, len) : v);
    }

    /** text padded with blanks to len (a group's sub-field as part of the group's text) */
    public static String pad(String s, int len) {
        String v = s == null ? "" : s;
        if (v.length() >= len) return v.substring(0, len);
        return v + " ".repeat(len - v.length());
    }

    /** characters from..to (1-based, inclusive) of a CHAR(len) field's text, as EGL's s[from:to] */
    public static String sub(String s, int len, int from, int to) {
        String all = pad(s, len);
        int a = Math.max(1, from), b = Math.min(all.length(), to);
        return a > b ? "" : all.substring(a - 1, b);
    }

    public static String rtrim(String s) {
        int e = s.length();
        while (e > 0 && (s.charAt(e - 1) == ' ' || s.charAt(e - 1) == '\0')) e--;
        return s.substring(0, e);
    }

    /** EGL text comparison: blanks at the end do not count */
    public static boolean eq(String a, String b) {
        return rtrim(a == null ? "" : a).equals(rtrim(b == null ? "" : b));
    }

    /** EGL text ordering ({@code <}, {@code >}): blanks at the end do not count, then character by character */
    public static int compare(String a, String b) {
        return rtrim(a == null ? "" : a).compareTo(rtrim(b == null ? "" : b));
    }

    /** a NUM(len) field's characters (zoned decimal: its digits with leading zeros), as a group or a text move sees them */
    public static String zoned(long v, int len) {
        String d = Long.toString(Math.abs(v));
        StringBuilder out = new StringBuilder(len);
        for (int i = 0; i < len; i++) {
            int src = d.length() - len + i;
            out.append(src >= 0 ? d.charAt(src) : '0');
        }
        if (v < 0) out.setCharAt(len - 1, (char) (0x70 + (out.charAt(len - 1) - '0')));
        return out.toString();
    }

    /**
     * a NUM field read from characters that may not be digits (a text overlaid on a group): each character counts as its
     * code mod 16, and the number is negative when the last character is not 0-9 or :;<=>? (as the old runtime read it)
     */
    public static long readZoned(String chars) {
        long v = 0;
        for (int i = 0; i < chars.length(); i++) v = v * 10 + ((chars.charAt(i) & 0xFF) % 16);
        int last = chars.isEmpty() ? '0' : chars.charAt(chars.length() - 1) & 0xFF;
        return last < 48 || last > 63 ? -v : v;
    }

    public static boolean blank(String s) {
        return s == null || rtrim(s).isEmpty();
    }

    /** a value as a whole number: text that is not a number counts as 0 */
    public static long number(Object v) {
        if (v == null) return 0;
        if (v instanceof Number n) return n.longValue();
        String s = v.toString().strip();
        if (s.isEmpty()) return 0;
        try {
            return new BigDecimal(s.startsWith("+") ? s.substring(1) : s).longValue();
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** a number stored in a SMALLINT field (5 digits kept, then 16-bit) */
    public static long smallint(long v) {
        return (short) keep(v, 5);
    }

    /** a number stored in an INT field (10 digits kept, then 32-bit) */
    public static long integer(long v) {
        return (int) keep(v, 10);
    }

    /** a number stored in an unsigned NUM(len) field */
    public static long num(long v, int len) {
        return Math.abs(keep(v, len));
    }

    private static long keep(long v, int digits) {
        BigInteger mod = BigInteger.TEN.pow(digits);
        BigInteger k = BigInteger.valueOf(v).abs().mod(mod);
        return v < 0 ? -k.longValue() : k.longValue();
    }

    public static String plain(Number n) {
        BigDecimal bd = n instanceof BigDecimal b ? b : new BigDecimal(n.toString());
        return bd.signum() == 0 && bd.scale() <= 0 ? "0" : bd.toPlainString();
    }

    /** a decimal stored with {@code decimals} places (excess places dropped, not rounded) */
    public static BigDecimal decimal(BigDecimal v, int decimals) {
        return v.setScale(decimals, RoundingMode.DOWN);
    }

    /** VGVar.currentFormattedGregorianDate: MM-DD-YYYY */
    public static String formattedDate(LocalDateTime now) {
        return now.format(DateTimeFormatter.ofPattern("MM-dd-yyyy"));
    }

    /** VGVar.currentFormattedTime: HH:MM:SS */
    public static String formattedTime(LocalDateTime now) {
        return now.format(DateTimeFormatter.ofPattern("HH:mm:ss"));
    }
}
