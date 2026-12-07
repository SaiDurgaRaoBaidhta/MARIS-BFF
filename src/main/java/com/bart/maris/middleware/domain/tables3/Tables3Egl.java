package com.bart.maris.middleware.domain.tables3;

import com.bart.maris.middleware.domain.common.ScreenData;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The old table maintenance 3 screens' texts and rules, as Java constants ({@link Tables3ScreenData}, generated from the
 * old screens and checked against them by Tables3ScreenDataTest). Module-local (docs/API_WORK_SPLIT.md: helpers start
 * in the module).
 */
public final class Tables3Egl {
    static final String PKG = "MRSTableMaintenanceApp3";

    private Tables3Egl() {}

    /** every text a statement group assigns to a field, in code order (then before else), blanks included */
    public static List<String> assigned(String function, String field) {
        return ScreenData.texts(Tables3ScreenData.DATA, "Tables3Egl.assigned", function, field);
    }

    /** the same, blank texts left out, each stripped */
    public static List<String> messages(String function, String field) {
        List<String> out = assigned(function, field).stream().filter(s -> !s.isBlank()).map(String::strip).toList();
        if (out.isEmpty()) throw new IllegalStateException(function + " assigns only blanks to " + field);
        return out;
    }

    /** the texts a statement group compares a field with ("if (X.F == 'ALL' || ...)"), in code order */
    public static List<String> compared(String function, String field) {
        return ScreenData.texts(Tables3ScreenData.DATA, "Tables3Egl.compared", function, field);
    }

    /**
     * One check per top-level if of a statement group like VHCF50IS_DT_CHK: "if (REC.FIELD == blank) else { ... MSG =
     * 'text' }" gives (FIELD, text).
     */
    public static List<Map.Entry<String, String>> fieldChecks(String function, String messageField) {
        List<Map.Entry<String, String>> out = new ArrayList<>();
        for (JsonNode c : ScreenData.get(Tables3ScreenData.DATA, "Tables3Egl.fieldChecks", function, messageField)) {
            out.add(Map.entry(c.path(0).asText(), c.path(1).asText()));
        }
        return out;
    }
}
