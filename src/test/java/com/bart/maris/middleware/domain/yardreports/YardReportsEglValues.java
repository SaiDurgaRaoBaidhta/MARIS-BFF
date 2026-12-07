package com.bart.maris.middleware.domain.yardreports;

import com.bart.maris.middleware.engine.ScreenBundle;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The values {@link YardReportsData} holds, read from the old screen bundle exactly as the services read them before they
 * were turned into constants (YardReportsService's map specs, YardReportsMoveService, YardReportsPseudoService). Used by
 * the generator (partb2-gen.sh) and by {@link YardReportsDataTest}.
 */
public final class YardReportsEglValues {
    private static final String PKG = "MRSYardTrackingReport";

    private YardReportsEglValues() {}

    /** a map's INIT (null: none), LOAD and colour source: function, yard field, text field, background field, fixed background */
    private record Spec(String init, String load, String colours, String yardField, String textField, String background, String[] fixed) {
        Spec(String init, String load, String colours) { this(init, load, colours, "HOME-YRD", "CAR-COLOR", "CAR-COLOR-B", null); }
    }

    /** YardReportsService.SPECS, in its order */
    static Map<String, Spec> specs() {
        Map<String, Spec> s = new LinkedHashMap<>();
        s.put("berryessa", new Spec("VHIC01IS-INIT", "VHIC01IS-LOAD", "VHIC01IS-COLOR"));
        s.put("millbrae", new Spec("VHYT80IS-INIT", "VHYT80IS-LOAD", "VHYT80IS-COLOR"));
        s.put("daly-city-yard", new Spec("VHYT105IS-INIT", "VHYT105IS-LOAD", "VHYT105IS-COLOR"));
        s.put("concord-yard", new Spec("VHYT70IS-INIT", "VHYT70IS-LOAD", "VHYT70IS-COLOR"));
        s.put("daly-city-shop", new Spec(null, "VHYT100IS-LOAD", "dy100Color", "HOME_YARD", "theColor", null, new String[]{"VHYT100IS-ST-13", "CAR-COLOR-B-1"}));
        s.put("concord-shop", new Spec(null, "VHYT61IS-LOAD", "dy100Color", "HOME_YARD", "theColor", null, null));
        s.put("richmond-yard", new Spec("VHYT90IS-INIT", "VHYT90IS-LOAD", "VHYT90IS-COLOR"));
        return s;
    }

    /** data class (simple name) -> constant name -> value */
    public static Map<String, Map<String, Object>> values(ScreenBundle screens) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("OTHER_YARD", YardReportsLayout.OTHER_YARD);
        // YardReportsService
        Map<String, String> yards = new LinkedHashMap<>(), backgrounds = new LinkedHashMap<>();
        Map<String, Map<String, Set<Integer>>> tracks = new LinkedHashMap<>();
        Map<String, Map<String, List<String>>> colours = new LinkedHashMap<>();
        specs().forEach((name, s) -> {
            yards.put(name, s.init() == null ? null : screens.assignedText(s.init(), PKG, "YRD-TRKG-YRD"));
            tracks.put(name, YardReportsLayout.of(screens, s.load(), PKG));
            colours.put(name, YardReportsLayout.colours(screens, s.colours(), PKG, s.yardField(), s.textField(), s.background()));
            backgrounds.put(name, s.fixed() == null ? null : screens.assignedText(s.fixed()[0], PKG, s.fixed()[1]));
        });
        v.put("MAP_YARDS", yards);
        v.put("MAP_TRACKS", tracks);
        v.put("MAP_COLOURS", colours);
        v.put("MAP_BACKGROUNDS", backgrounds);
        v.put("SYSTEM_WIDE_YARD", screens.assignedText("VHSW01IS-INIT", PKG, "YRD-TRKG-YRD"));
        v.put("SYSTEM_WIDE_PLACES", List.copyOf(YardReportsLayout.of(screens, "VHSW01IS-LOAD", PKG).keySet()));
        // YardReportsMoveService
        List<String> move = YardReportsLayout.assignedTexts(screens, "VHIC03IS-MOVE", PKG, "MSG");
        if (move.size() != 2) throw new IllegalStateException("VHIC03IS-MOVE no longer has its two messages: " + move);
        v.put("MOVE_SAME_YARD", move.get(0).strip());
        v.put("MOVE_NO_YARD", move.get(1).strip());
        v.put("MOVE_NO_ROOM", YardReportsLayout.assignedTexts(screens, "VHIC03IS-MOVEX", PKG, "MSG").get(0).strip());
        v.put("MOVE_MOVED_FROM", YardReportsLayout.assignedTexts(screens, "VHIC03IS-MOVEX", PKG, "MSGY-1").get(0));
        v.put("MOVE_MOVED_TO", YardReportsLayout.assignedTexts(screens, "VHIC03IS-MOVEX", PKG, "MSGY-3").get(0));
        // YardReportsPseudoService
        v.put("PSEUDO_ALL", t(screens, "VHYT53IS-INIT2", "YRD-SUB-LOC", 0).strip());
        v.put("PSEUDO_DB_CHANGED", t(screens, "VHYT53IS-MOVE-DATA", "FINAL-MESSAGE", 0));
        v.put("PSEUDO_YARD_SELECTED", t(screens, "VHYT53IS-GET-DATA", "FINAL-MSG-2", 2));
        v.put("PSEUDO_NO_CONSIST", t(screens, "VHYT53IS-GET-DATA", "FINAL-MSG-2", 3));
        v.put("PSEUDO_NO_CON_NO", t(screens, "VHYT53IS-CREATE-C", "FINAL-MESSAGE", 0));
        v.put("PSEUDO_NO_CON_NO_PARTIAL", t(screens, "VHYT53IS-CREATE-P", "FINAL-MESSAGE", 0));
        v.put("PSEUDO_CREATED", t(screens, "VHYT53IS-CREATE-C", "FINAL-MSG-2", 0));
        v.put("PSEUDO_CREATED_PARTIAL", t(screens, "VHYT53IS-CREATE-P", "FINAL-MSG-2", 0));
        v.put("PSEUDO_LESS_THAN_TWO", t(screens, "VHYT53IS-VALID", "FINAL-MESSAGE", 1));
        v.put("PSEUDO_NO_CAR", t(screens, "VHYT53IS-VALID2", "FINAL-MESSAGE", 1));
        v.put("PSEUDO_OUT_OF_RANGE", t(screens, "VHYT53IS-VALID", "ER-DESC", 0));
        v.put("PSEUDO_NOT_NUMERIC", t(screens, "VHYT53IS-VALID", "ER-DESC", 1));
        v.put("PSEUDO_TRAIN_IS", t(screens, "VHYT53IS-VALID", "PROMPT-MSG-A-1", 0));
        v.put("PSEUDO_ALREADY_IN", t(screens, "VHYT53IS-VALID", "PROMPT-MSG-A-3", 0));
        v.put("PSEUDO_YARD_DOT", t(screens, "VHYT53IS-VALID", "PROMPT-MSG-A-5", 0));
        v.put("PSEUDO_ENTER_ANOTHER", t(screens, "VHYT53IS-VALID", "PROMPT-MSG-A-6", 0));
        v.put("PSEUDO_BAD_MID", t(screens, "VHYT53IS-VALID-MID", "ER-DESC", 0));
        v.put("PSEUDO_MID_INCIDENT", t(screens, "VHYT53IS-VALID-MID", "ER-DESC", 1));
        v.put("PSEUDO_MID_RED", t(screens, "VHYT53IS-VALID-MID", "ER-DESC", 2));
        v.put("PSEUDO_BAD_END", t(screens, "VHYT53IS-VALID-END", "ER-DESC", 0));
        v.put("PSEUDO_END_INCIDENT", t(screens, "VHYT53IS-VALID-END", "ER-DESC", 2));
        v.put("PSEUDO_END_RED", t(screens, "VHYT53IS-VALID-END", "ER-DESC", 3));
        v.put("PSEUDO_NO_ORIENTATION", t(screens, "VHYT53IS-VALID-END", "ER-DESC", 4));
        v.put("PSEUDO_MOVED_BACK", t(screens, "VHYT53IS-MOVE-CAR", "FINAL-MSG-2", 0));
        v.put("PSEUDO_MOVED", t(screens, "VHYT53IS-MOVE-CAR", "FINAL-MSG-2", 1));
        v.put("PSEUDO_NO_CAR_OR_TRACK", t(screens, "VHYT53IS-MOVE-CAR", "FINAL-MESSAGE", 1));
        v.put("PSEUDO_TRACK_FULL", t(screens, "VHYT53IS-MOVE-CAR", "TEMP-MSG-1", 0));
        v.put("PSEUDO_MID_TYPES", new java.util.LinkedHashSet<>(YardReportsLayout.comparedTexts(screens, "VHYT53IS-VALID-MID", PKG, "CAR-TYPE", "!=")));
        v.put("PSEUDO_END_TYPES", new java.util.LinkedHashSet<>(YardReportsLayout.comparedTexts(screens, "VHYT53IS-VALID-END", PKG, "CAR-TYPE", "!=")));
        v.put("PSEUDO_END_TYPES_NEEDING_ATO", new java.util.LinkedHashSet<>(YardReportsLayout.comparedTexts(screens, "VHYT53IS-VALID-END", PKG, "CAR-TYPE", "==")));
        Map<String, Map<String, Object>> out = new LinkedHashMap<>();
        out.put("YardReportsData", v);
        return out;
    }

    private static String t(ScreenBundle screens, String function, String field, int i) {
        return YardReportsLayout.assignedTexts(screens, function, PKG, field).get(i);
    }
}
