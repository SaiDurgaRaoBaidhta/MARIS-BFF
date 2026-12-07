package com.bart.maris.middleware.domain.configqueries;

import com.bart.maris.middleware.domain.common.ScreenData;
import java.util.List;

/**
 * The old configuration query screens' texts and list items, as Java constants ({@link ConfigQueriesScreenData},
 * generated from the old screen bundle and checked against it by ConfigQueriesScreenDataTest).
 */
public final class ConfigQueriesEgl {
    private ConfigQueriesEgl() {}

    /** every text a statement group assigns to a field, in code order (then before else) */
    public static List<String> assignedTexts(String function, String pkg, String field) {
        return ScreenData.texts(ConfigQueriesScreenData.DATA, "ConfigQueriesEgl.assignedTexts", function, pkg, field);
    }

    /** the fixed items of an old screen's list widget (its layout's "items"), blanks left out */
    public static List<String> listItems(String screen, String widget) {
        return ScreenData.texts(ConfigQueriesScreenData.DATA, "ConfigQueriesEgl.listItems", screen, widget);
    }
}
