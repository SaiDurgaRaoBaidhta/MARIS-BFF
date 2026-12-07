package com.bart.maris.middleware.domain.incidentevents;

import com.bart.maris.middleware.domain.common.ScreenData;

/**
 * Texts of the incident event screens that {@code EglTexts} does not reach: the text an {@code "x" in ARRAY} test looks
 * for. Java constants ({@link IncidentEventsScreenData}, generated from the old screens, checked by IncidentEventsScreenDataTest).
 */
final class IncidentEventsEgl {
    private IncidentEventsEgl() {}

    /** e.g. VHIE03I-CHK_ACCESS: if ("pbtEventLogCreateIncident" in VH01A02_DATA.PART-NAME) -> pbtEventLogCreateIncident */
    static String inText(String function, String pkg, String arrayField) {
        return ScreenData.text(IncidentEventsScreenData.DATA, "IncidentEventsEgl.inText", function, pkg, arrayField);
    }
}
