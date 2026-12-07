package com.bart.maris.middleware.domain.yardtracking;

import com.bart.maris.middleware.domain.yardreports.YardReportsLayout;
import com.bart.maris.middleware.engine.ScreenBundle;
import com.bart.maris.middleware.engine.egl.Ast;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The values the yard tracking data classes hold (YardTrackingHaywardData, YardTrackingHaywardMapData, YardTrackingMapsData,
 * YardTrackingShopMapsData, YardTrackingShopAdminData, YardTrackingPseudoData, YardTrackingTrackData), read from the old screen bundle exactly as the
 * services read them before they were turned into constants. Used by the generator (partb2-gen.sh) and by
 * {@link YardTrackingDataTest}.
 */
public final class YardTrackingEglValues {
    private static final String PKG = "MRSYardTracking";

    private YardTrackingEglValues() {}

    /** data class (simple name) -> constant name -> value */
    public static Map<String, Map<String, Object>> values(ScreenBundle screens) {
        Map<String, Map<String, Object>> out = new LinkedHashMap<>();
        out.put("YardTrackingHaywardData", hayward(screens));
        out.put("YardTrackingHaywardMapData", haywardMap(screens));
        out.put("YardTrackingMapsData", maps(screens));
        out.put("YardTrackingShopMapsData", shopMaps(screens));
        out.put("YardTrackingShopAdminData", shopAdmin(screens));
        out.put("YardTrackingPseudoData", pseudo(screens));
        out.put("YardTrackingTrackData", track(screens));
        return out;
    }

    // ---- VHYT05I, the Hayward update map (YardTrackingHaywardService) ------------------------------------------

    static Map<String, Object> hayward(ScreenBundle screens) {
        Map<String, Object> v = new LinkedHashMap<>();
        String yard = screens.assignedText("VHYT05IS-REPORT", PKG, "YRD-TRKG-YRD");
        String guiName = screens.assignedText("VHYT05IS-MAINT", PKG, "GUI-NAME");
        v.put("YARD", yard);
        v.put("GUI_NAME", guiName);
        v.put("PSEUDO_TRACK", screens.assignedText("VHYT05IS-PSEUDO", PKG, "FROM-YRD-TRKG-YRD"));
        v.put("MAINT_PART", firstText(screens, "VHYTIS-ACCES-MAINT"));
        v.put("TRACKS", YardTrackingMapsLayout.of(screens, "VHYT05IS-LOAD-X", PKG));
        String l = null;
        Map<String, String> placers = placers(screens.function("VHYT05IS-LOAD-X", PKG).body(), new LinkedHashMap<>());
        if (!placers.isEmpty()) l = indexOfText(screens.function(placers.values().iterator().next(), PKG).body());
        if (l == null) throw new IllegalStateException("VHYT05I's track groups test no left orientations");
        v.put("LEFT", l);
        Map<String, String> spotCodes = new LinkedHashMap<>();
        List<YardTrackingHaywardService.TrackButton> trackButtons = new ArrayList<>();
        wiring(screens, screens.screen("VHYT05I"), placers, spotCodes, trackButtons);
        if (yard == null || guiName == null || spotCodes.isEmpty()) throw new IllegalStateException("VHYT05I's map rules not found");
        v.put("SPOT_CODES", spotCodes);
        v.put("TRACK_BUTTONS", trackButtons);
        return v;
    }

    /** LOAD's {@code if (DATA.YRD-SUB-LOC[COUNTER] == "T-10") VHYT05IS-T10();}: track -> the group placing its cars */
    private static Map<String, String> placers(List<Ast.Stmt> body, Map<String, String> out) {
        for (Ast.Stmt s : body) {
            switch (s) {
                case Ast.If i -> {
                    if (i.cond() instanceof Ast.Binary b && b.op().equals("==") && b.right() instanceof Ast.Str v && !i.then().isEmpty()
                            && i.then().get(0) instanceof Ast.ExprStmt es && es.expr() instanceof Ast.Call c) out.put(v.value(), c.name());
                    placers(i.then(), out);
                    placers(i.otherwise(), out);
                }
                case Ast.While w -> placers(w.body(), out);
                default -> {}
            }
        }
        return out;
    }

    /** the spot click codes and track buttons: group writes REC.BUTTON-n, a widget shows "REC BUTTON-n data", its click sends a constant */
    private static void wiring(ScreenBundle bundle, JsonNode screen, Map<String, String> placers, Map<String, String> spotCodes,
                               List<YardTrackingHaywardService.TrackButton> trackButtons) {
        Map<String, String> shownBy = new HashMap<>(), clickCode = new HashMap<>(), trackCode = new HashMap<>();
        for (JsonNode c : screen.path("connections")) {
            JsonNode a = c.path("a");
            String m = c.path("m").asText(), from = a.path(0).path("id").asText();
            if (m.equals("connectReadOnlyAttributeToAttribute") && a.path(1).asText().endsWith(" data") && a.path(2).path("id").asText().startsWith("screen.")
                    && a.path(3).asText().equals("object")) {
                shownBy.put((from + "|" + a.path(1).asText().replace(" data", "")).toUpperCase(), a.path(2).path("id").asText().substring(7));
            } else if (m.equals("connectEventToActionWithParameters") && from.startsWith("screen.") && a.path(1).asText().equals("clicked")) {
                String target = a.path(2).path("id").asText() + "|" + a.path(3).asText(), value = a.path(4).path(0).path("args").path(1).asText();
                if (target.equals("VHYT05IW-PARM|TRAK-POS data")) clickCode.put(from.substring(7), value);
                if (target.equals("VHYT05IW-TRACK|TRACK-NO data")) trackCode.put(from.substring(7), value);
            }
        }
        placers.forEach((track, fn) -> {
            Ast.Function f = bundle.function(fn, PKG);
            if (f == null) return;
            spotsOf(f.body(), track, shownBy, clickCode, spotCodes);
        });
        JsonNode widgets = screen.path("widgets");
        trackCode.forEach((w, code) -> trackButtons.add(new YardTrackingHaywardService.TrackButton(widgets.path(w).path("props").path("object").asText(code), code)));
    }

    private static void spotsOf(List<Ast.Stmt> body, String track, Map<String, String> shownBy, Map<String, String> clickCode,
                                Map<String, String> spotCodes) {
        for (Ast.Stmt s : body) {
            if (!(s instanceof Ast.If i)) continue;
            if (i.cond() instanceof Ast.Binary b && b.op().equals("==") && b.right() instanceof Ast.Num n && b.left() instanceof Ast.Name nm
                    && last(nm).equalsIgnoreCase("POSN-NO")) {
                for (Ast.Stmt t : i.then()) {
                    if (t instanceof Ast.Assign a && last(a.target()).toUpperCase().startsWith("BUTTON-")) {
                        List<Ast.Segment> seg = a.target().segments();
                        String key = (seg.get(0).name() + "|" + last(a.target())).toUpperCase();
                        String widget = shownBy.get(key), code = widget == null ? null : clickCode.get(widget);
                        if (code != null) spotCodes.put(track + "/" + n.value().intValue(), code);
                    }
                }
            }
            spotsOf(i.then(), track, shownBy, clickCode, spotCodes);
            spotsOf(i.otherwise(), track, shownBy, clickCode, spotCodes);
        }
    }

    /** the text of {@code strLib.indexOf("<O({vblm", ...)} in a track group */
    private static String indexOfText(List<Ast.Stmt> body) {
        for (Ast.Stmt s : body) {
            String t = switch (s) {
                case Ast.LocalDecl d -> d.init() == null ? null : indexOf(d.init());
                case Ast.Assign a -> indexOf(a.value());
                default -> null;
            };
            if (t != null) return t;
        }
        return null;
    }

    private static String indexOf(Ast.Expr e) {
        return switch (e) {
            case Ast.Call c when c.name().toLowerCase().endsWith("indexof") && !c.args().isEmpty() && c.args().get(0) instanceof Ast.Str s -> s.value();
            case Ast.Binary b -> { String l = indexOf(b.left()); yield l != null ? l : indexOf(b.right()); }
            default -> null;
        };
    }

    // ---- Vhyt07i, the Hayward yard map (YardTrackingHaywardMapService) ------------------------------------------

    static Map<String, Object> haywardMap(ScreenBundle screens) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("YARD", screens.assignedText("VHYT07IS-INIT", PKG, "YRD-TRKG-YRD"));
        v.put("PSEUDO_YARD", screens.assignedText("VHYT08IS-PSEUDO", PKG, "YRD-TRKG-YRD"));
        v.put("PRINT_YARD", screens.assignedText("VHYT07-PRINT", PKG, "YRD-TRKG-YRD"));
        v.put("LAYOUT", YardTrackingMapsLayout.of(screens, "VHYT07IS-LOAD", PKG));
        v.put("COLOURS", YardReportsLayout.colours(screens, "VHYT07IS-COLOR", PKG, "HOME-YRD", "CAR-COLOR", "CAR-COLOR-B"));
        // the buttons whose click runs a group that sets YRD-SUB-LOC (and so opens the track detail), in screen order
        List<YardTrackingHaywardMapService.Spot> spots = new ArrayList<>();
        JsonNode def = screens.screen("Vhyt07i");
        for (JsonNode c : def.path("connections")) {
            JsonNode a = c.path("a");
            if (!c.path("m").asText().equals("connectEventToAction") || !a.path(1).asText().equals("clicked")) continue;
            String widget = a.path(0).path("id").asText().replaceFirst("^screen\\.", ""), to = a.path(2).path("id").asText();
            if (!to.endsWith("__reference")) continue;
            String fn = to.substring(0, to.length() - "__reference".length());
            String track;
            try { track = screens.assignedText(fn, PKG, "YRD-SUB-LOC"); } catch (IllegalStateException e) { continue; }
            JsonNode p = def.path("widgets").path(widget).path("props");
            String caption = p.path("object").asText(p.path("text").asText(widget)).strip();
            spots.add(new YardTrackingHaywardMapService.Spot(caption, track));
        }
        if (spots.isEmpty()) throw new IllegalStateException("Vhyt07i has no track buttons");
        v.put("SPOTS", spots);
        return v;
    }

    // ---- VHYT40I/41I/50I/51I/04I (YardTrackingMapsService) ------------------------------------------------------

    /** a map's screen, INIT (null: none), LOAD, colour source (null: by condition) and pseudo group (null: none) */
    private record MapSpec(String screen, String init, String load, String[] colours, String pseudo) {}

    static Map<String, Object> maps(ScreenBundle screens) {
        String[] yardColours = null;
        Map<String, MapSpec> specs = new LinkedHashMap<>();
        specs.put("dublin", new MapSpec("VHYT40I", "VHYT40IS-INIT", "VHYT40IS-LOAD", new String[]{"VHYT40IS-COLOR", "HOME-YRD", "CAR-COLOR", "CAR-COLOR-B"}, "VHYT40IS-PSEUDO"));
        specs.put("dublin-update", new MapSpec("VHYT41I", "VHYT41IS-INIT", "VHYT41IS-LOAD", yardColours, "VHYT41IS-PSEUDO"));
        specs.put("pittsburg", new MapSpec("VHYT50I", "VHYT50IS-INIT", "VHYT50IS-LOAD", new String[]{"VHYT50IS-COLOR", "HOME-YRD", "CAR-COLOR", "CAR-COLOR-B"}, "VHYT50IS-PSEUDO"));
        specs.put("pittsburg-update", new MapSpec("VHYT51I", "VHYT51IS-INIT", "VHYT51IS-LOAD", yardColours, "VHYT51IS-PSEUDO"));
        specs.put("hayward-shop", new MapSpec("VHYT04I", null, "VHYT04IS-LOAD", new String[]{"dy100Color", "HOME_YARD", "theColor", null}, null));
        Map<String, String> yards = new LinkedHashMap<>(), pseudo = new LinkedHashMap<>(), guiNames = new LinkedHashMap<>();
        Map<String, Map<String, Set<Integer>>> tracks = new LinkedHashMap<>();
        Map<String, Map<String, List<String>>> colours = new LinkedHashMap<>();
        specs.forEach((name, s) -> {
            String[] c = s.colours();
            yards.put(name, s.init() == null ? null : screens.assignedText(s.init(), PKG, "YRD-TRKG-YRD"));
            // the inquiry maps put it in YRD-SUB-LOC, the update maps in FROM-YRD-SUB-LOC (VHYT41IS-PSEUDO)
            pseudo.put(name, s.pseudo() == null ? null : screens.assignedText(s.pseudo(), PKG, c == null ? "FROM-YRD-SUB-LOC" : "YRD-SUB-LOC"));
            tracks.put(name, YardTrackingMapsLayout.of(screens, s.load(), PKG));
            colours.put(name, c == null ? null : YardReportsLayout.colours(screens, c[0], PKG, c[1], c[2], c[3]));
            // the GUI name the Maint button's own statement group asks for (VHYT51IS-MAINT asks for VHYT50, not VHYT51)
            if (c == null) guiNames.put(name, screens.assignedText(s.screen() + "S-MAINT", PKG, "GUI-NAME"));
        });
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("YARDS", yards);
        v.put("PSEUDO_TRACKS", pseudo);
        v.put("TRACKS", tracks);
        v.put("COLOURS", colours);
        v.put("GUI_NAMES", guiNames);
        v.put("MAINT_PART", firstText(screens, "VHYTIS-ACCES-MAINT"));
        v.put("SHOP_REPORT", new YardTrackingMap.ShopReport(screens.assignedText("VHYT10IS-SHOP", PKG, "WHICH-REPORT"),
                screens.assignedText("VHYT10IS-SHOP", PKG, "YRD-TRKG-YRD")));
        return v;
    }

    // ---- VHYT60I / VHYT96I (YardTrackingShopMapsService) ---------------------------------------------------------

    static Map<String, Object> shopMaps(ScreenBundle screens) {
        Map<String, String[]> specs = new LinkedHashMap<>();          // name -> load, print
        specs.put("concord-shop", new String[]{"VHYT60IS-LOAD2", "VHYT60IS-SHOP"});
        specs.put("richmond-shop", new String[]{"VHYT96IS-LOAD", "VHYT95IS-SHOP"});
        Map<String, Map<String, Set<Integer>>> tracks = new LinkedHashMap<>();
        Map<String, YardTrackingMap.ShopReport> reports = new LinkedHashMap<>();
        specs.forEach((name, s) -> {
            tracks.put(name, YardTrackingMapsLayout.of(screens, s[0], PKG));
            reports.put(name, new YardTrackingMap.ShopReport(screens.assignedText(s[1], PKG, "WHICH-REPORT"), screens.assignedText(s[1], PKG, "YRD-TRKG-YRD")));
        });
        Map<String, Object> v = new LinkedHashMap<>();
        // the shops' text colour: dy100Color(HOME_YARD) returns theColor
        v.put("COLOURS", YardReportsLayout.colours(screens, "dy100Color", PKG, "HOME_YARD", "theColor", null));
        v.put("TRACKS", tracks);
        v.put("REPORTS", reports);
        return v;
    }

    // ---- VHYT10I / VHYT95I (YardTrackingShopAdminService) -------------------------------------------------------

    static Map<String, Object> shopAdmin(ScreenBundle screens) {
        Map<String, String[]> specs = new LinkedHashMap<>();          // name -> screen, init, load
        specs.put("hayward", new String[]{"VHYT10I", "VHYT10IS-INIT", "VHYT10IS-LOAD"});
        specs.put("richmond", new String[]{"VHYT95I", "VHYT95IS-INIT-S", "VHYT95IS-LOAD"});
        Map<String, String> yards = new LinkedHashMap<>();
        Map<String, Map<String, Set<Integer>>> tracks = new LinkedHashMap<>();
        Map<String, YardTrackingShopAdminService.Report> reports = new LinkedHashMap<>();
        specs.forEach((name, s) -> {
            yards.put(name, screens.assignedText(s[1], PKG, "YRD-TRKG-YRD"));
            tracks.put(name, YardTrackingMapsLayout.of(screens, s[2], PKG));
            String shop = s[0] + "S-SHOP";
            reports.put(name, new YardTrackingShopAdminService.Report(screens.assignedText(shop, PKG, "WHICH-REPORT"),
                    screens.assignedText(shop, PKG, "YRD-TRKG-YRD")));
        });
        Map<String, Object> v = new LinkedHashMap<>();
        // both LOADs colour a car with dy100Color (the shared colour function of the home yard)
        v.put("COLOURS", YardReportsLayout.colours(screens, "dy100Color", PKG, "HOME_YARD", "theColor", null));
        v.put("YARDS", yards);
        v.put("TRACKS", tracks);
        v.put("REPORTS", reports);
        return v;
    }

    // ---- VHYT09I (YardTrackingPseudoTrainService) --------------------------------------------------------------

    static Map<String, Object> pseudo(ScreenBundle screens) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("ALL", YardTrackingPseudoEgl.first(screens, "VHYT09IS-INIT", PKG, "YRD"));
        // VHYT09IS-INIT first blanks FINAL-MESSAGE, then sets the prompt
        v.put("OPENING", YardTrackingPseudoEgl.assigned(screens, "VHYT09IS-INIT", PKG, "FINAL-MESSAGE").stream().filter(t -> !t.isBlank()).findFirst().orElseThrow());
        v.put("ALL_FROM", YardTrackingPseudoEgl.first(screens, "VHYT09IS-GET-DATA", PKG, "FR-YRD-TRKG-YRD"));
        v.put("ALL_TO", YardTrackingPseudoEgl.first(screens, "VHYT09IS-GET-DATA", PKG, "TO-YRD-TRKG-YRD"));
        List<String> tails = YardTrackingPseudoEgl.assigned(screens, "VHYT09IS-GET-DATA", PKG, "FINAL-MSG-2");
        v.put("SELECTED", tails.get(0));
        v.put("NO_CONSIST", tails.get(1));
        v.put("CHANGED", YardTrackingPseudoEgl.first(screens, "VHYT09IS-MOVE-DATA", PKG, "FINAL-MESSAGE"));
        List<String> colours = YardTrackingPseudoEgl.assigned(screens, "VHYT09IS-COLOR", PKG, "COLOR-1");
        v.put("RED", colours.get(0));
        v.put("BLACK", colours.get(1));
        v.put("SERVICEABLE", YardTrackingPseudoEgl.compared(screens, "VHYT09IS-COLOR", PKG).stream().map(String::strip).toList());
        v.put("PAGE_SIZE", YardTrackingPseudoEgl.divisor(screens, "VHYT09IS-PAGE-CNT", PKG));
        return v;
    }

    // ---- VHYT06I / VHYT02I (YardTrackingTrackReasonService, YardTrackingTrackReportService) ---------------------

    static Map<String, Object> track(ScreenBundle screens) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("REASON_NO_REASONS", YardTrackingTrackEgl.first(screens, "VHYT06IS-INIT", PKG, "FINAL-MESSAGE"));
        v.put("REASON_SELECT_NEW", YardTrackingTrackEgl.first(screens, "VHYT06IS-VALID", PKG, "FINAL-MESSAGE"));
        v.put("REASON_NOT_CHANGED", YardTrackingTrackEgl.first(screens, "VHYT06IS-CHANGE", PKG, "FINAL-MESSAGE"));
        v.put("REASON_DB_CHANGED", YardTrackingTrackEgl.assigned(screens, "VHYT06IS-CHANGE", PKG, "FINAL-MESSAGE").get(1));
        v.put("REASON_CHANGED", List.of(YardTrackingTrackEgl.first(screens, "VHYT06IS-CHANGE", PKG, "FINAL-MSG-1"),
                YardTrackingTrackEgl.first(screens, "VHYT06IS-CHANGE", PKG, "FINAL-MSG-3"), YardTrackingTrackEgl.first(screens, "VHYT06IS-CHANGE", PKG, "FINAL-MSG-5")));
        v.put("REPORT_NO_YARD", YardTrackingTrackEgl.first(screens, "VHYT02IS-SUBMIT", PKG, "MESSAGE"));
        v.put("REPORT_ALL", YardTrackingTrackEgl.first(screens, "VHYT02IS-INIT", PKG, "YRD-SUB-LOC"));
        return v;
    }

    // ---- shared readers ----------------------------------------------------------------------------------------

    /** the first text literal a function's statements test, e.g. "pbtMaint" in VHYTIS-ACCES-MAINT's {@code "pbtMaint" in VH01A02_DATA.PART-NAME} */
    private static String firstText(ScreenBundle screens, String function) {
        Ast.Function f = screens.function(function, PKG);
        if (f == null) throw new IllegalStateException("function " + function + " not found");
        for (Ast.Stmt st : f.body()) {
            if (st instanceof Ast.If i) {
                String t = literal(i.cond());
                if (t != null) return t;
            }
        }
        throw new IllegalStateException(function + " tests no text");
    }

    private static String literal(Ast.Expr e) {
        return switch (e) {
            case Ast.Str s -> s.value();
            case Ast.InTest in -> literal(in.value());
            case Ast.Binary b -> { String l = literal(b.left()); yield l != null ? l : literal(b.right()); }
            case Ast.Unary u -> literal(u.operand());
            default -> null;
        };
    }

    private static String last(Ast.Name n) {
        return n.segments().get(n.segments().size() - 1).name();
    }
}
