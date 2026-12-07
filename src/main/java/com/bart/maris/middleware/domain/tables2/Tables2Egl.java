package com.bart.maris.middleware.domain.tables2;

import com.bart.maris.middleware.domain.common.ScreenData;
import java.util.ArrayList;
import java.util.List;

/**
 * The table maintenance 2 screens' texts, as Java constants ({@link Tables2ScreenData}, generated from the old screens
 * and checked against them by Tables2ScreenDataTest). Module-local (docs/API_WORK_SPLIT.md: helpers start in the module).
 */
public final class Tables2Egl {
    static final String PKG = "MRSTableMaintenanceApp2";

    private Tables2Egl() {}

    /** every text a statement group assigns to a field ({@code X.field = "..."}), in code order, as written (blanks kept) */
    public static List<String> assigned(String function, String field) {
        return ScreenData.texts(Tables2ScreenData.DATA, "Tables2Egl.assigned", function, field);
    }

    /** the distinct texts that are not blank, trimmed, in code order (the messages a statement group can show) */
    public static List<String> messages(String function, String field, int expected) {
        List<String> out = new ArrayList<>();
        for (String t : assigned(function, field)) if (!t.isBlank() && !out.contains(t.strip())) out.add(t.strip());
        if (out.size() != expected) throw new IllegalStateException(function + " has " + out.size() + " " + field + " texts, expected " + expected + ": " + out);
        return out;
    }

    /** the first text a statement group assigns to a field */
    public static String first(String function, String field) {
        return assigned(function, field).get(0);
    }
}
