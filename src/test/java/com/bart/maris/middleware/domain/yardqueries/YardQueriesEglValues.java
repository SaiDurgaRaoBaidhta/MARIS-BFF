package com.bart.maris.middleware.domain.yardqueries;

import com.bart.maris.middleware.engine.ScreenBundle;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The values {@link YardQueriesData} holds, read from the old screen bundle exactly as the services read them before they
 * were turned into constants. Used by the generator (partb2-gen.sh) and by {@link YardQueriesDataTest}.
 */
public final class YardQueriesEglValues {
    private static final String PKG = "MrsYardTrackingQueries";

    private YardQueriesEglValues() {}

    /** data class (simple name) -> constant name -> value */
    public static Map<String, Map<String, Object>> values(ScreenBundle screens) {
        Map<String, Object> v = new LinkedHashMap<>();
        // YardQueriesShopStatusService
        v.put("SHOPS", YardQueriesEgl.pairs(screens, "VHYT25IS-INITIAL", PKG, "YRD-TRKG-YRD", "SHOP"));
        v.put("DEFAULT_SHOP", screens.assignedText("VHYT25IS-INITIAL", PKG, "SHOP"));
        v.put("TRANSFER_TRACK", screens.assignedText("VHYT25IS-REFORMAT", PKG, "TRANSFER-TRACK"));
        // YardQueriesReportsService / YardQueriesHistoryService
        v.put("REPORTS", YardQueriesEgl.compared(screens, "VHYT27IS-BEGIN", PKG, "WHICH-REPORT"));
        v.put("BAD_RANGE", screens.promptText("VHYT27I", "Message_Prompter1"));
        v.put("SUBMITTED", screens.promptText("VHYT27I", "Message_Prompter2"));
        Map<String, Map<String, Object>> out = new LinkedHashMap<>();
        out.put("YardQueriesData", v);
        return out;
    }
}
