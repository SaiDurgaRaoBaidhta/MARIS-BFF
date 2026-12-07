package com.bart.maris.middleware.domain.incidents;

import com.bart.maris.middleware.domain.common.ScreenData;
import com.bart.maris.middleware.legacy.layout.FieldLayout;
import java.util.List;

/**
 * What the incident screens share: field lengths of their working records (messages are built by moving texts into
 * fixed-length parts), the access check part names, and the way they join error texts. The values taken from the old
 * screens are Java constants ({@link IncidentsScreenData}, generated from them and checked by IncidentsScreenDataTest).
 */
public final class IncidentScreens {
    public IncidentScreens() {
    }

    /** @deprecated the screen values are Java constants now; the argument (formerly the old screen bundle) is ignored */
    @Deprecated
    public IncidentScreens(Object ignoredBundle) {
        this();
    }

    /** a field of a working record, found at any depth */
    public FieldLayout field(String record, String pkg, String name) {
        return ScreenData.field(ScreenData.get(IncidentsScreenData.DATA, "IncidentScreens.field", record, pkg, name));
    }

    /**
     * a group field filled part by part, as the screens do (SUCCESS-MESSAGE-1 = "Incd No "; SUCCESS-MESSAGE-2 = no ...):
     * every part padded or cut to its own length, the whole cut to the group's length
     */
    public String parts(String record, String pkg, String group, String... values) {
        FieldLayout g = field(record, pkg, group);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < g.children().size(); i++) b.append(fit(i < values.length ? values[i] : "", g.children().get(i).length()));
        return fit(b.toString(), g.length()).stripTrailing();
    }

    /**
     * *-MOVE-MSG: the error texts joined, each read character by character through a window of {@code window}
     * characters up to its first "."; the "." becomes ", ", and the last character written is blanked. A text with
     * no "." inside the window is copied whole (blanks too) and runs into the next one, as on the old screens.
     */
    public static String join(List<String> texts, int window, int length) {
        if (texts.isEmpty()) return "";
        char[] out = new char[length + 2];
        java.util.Arrays.fill(out, ' ');
        int n = 0;
        for (String t : texts) {
            if (t.isBlank()) break;
            String w = fit(t, window);
            for (int i = 0; i < window; i++) {
                char c = w.charAt(i);
                if (c != '.') { if (n < out.length) out[n] = c; n++; }
                else { if (n < out.length) out[n] = ','; n++; if (n < out.length) out[n] = ' '; n++; break; }
            }
        }
        if (n >= 2 && n - 2 < out.length) out[n - 2] = ' ';           // FINAL-INDEX - 1, 1-based: the last "," goes
        return new String(out, 0, Math.min(length, out.length)).strip();     // the screens show it in a text field, which trims
    }

    /** the text an "in" test looks for in an array, e.g. "pbtTrainIncident" in VH01A02_DATA.PART-NAME */
    public String inText(String function, String pkg) {
        return ScreenData.text(IncidentsScreenData.DATA, "IncidentScreens.inText", function, pkg);
    }

    /** the number a statement group compares a field with, e.g. SYS-MINUTES < 180 */
    public int comparedNumber(String function, String pkg, String field) {
        return ScreenData.number(IncidentsScreenData.DATA, "IncidentScreens.comparedNumber", function, pkg, field);
    }

    /** a field of a program's answer as text; a group field (e.g. INCD-NO = prefix, number, suffix) put back together by its layout */
    public String text(java.util.Map<String, Object> rec, String record, String pkg, String name) {
        FieldLayout f = field(record, pkg, name);
        Object v = rec == null ? null : rec.get(f.json());
        if (!(v instanceof java.util.Map<?, ?>)) return v == null ? "" : v.toString().strip();
        return flatten(f, v).strip();
    }

    private static String flatten(FieldLayout f, Object v) {
        if (v instanceof java.util.Map<?, ?> parts && f.isGroup()) {
            StringBuilder b = new StringBuilder();
            for (FieldLayout c : f.children()) b.append(flatten(c, parts.get(c.json())));
            return b.toString();
        }
        if (v instanceof Number n) return String.format("%0" + f.length() + "d", n.longValue());
        return fit(v == null ? "" : v.toString(), f.length());
    }

    /** the first character of a car type answered as CAR-TYPE with CAR-TYPE-OCCR[4] under it (VHINC6A_DATA) */
    public static String firstCarType(java.util.Map<String, Object> rec) {
        Object v = rec == null ? null : rec.get("carType");
        if (v instanceof java.util.Map<?, ?> g && g.get("carTypeOccr") instanceof List<?> l && !l.isEmpty()) return fit(String.valueOf(l.get(0)), 1);
        return fit(v == null ? "" : v.toString(), 1).substring(0, 1);
    }

    public static String fit(String s, int n) {
        String v = s == null ? "" : s;
        return v.length() >= n ? v.substring(0, n) : v + " ".repeat(n - v.length());
    }
}
