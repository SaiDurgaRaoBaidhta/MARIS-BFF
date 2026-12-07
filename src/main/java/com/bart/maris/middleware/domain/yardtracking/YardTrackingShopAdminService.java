package com.bart.maris.middleware.domain.yardtracking;

import static com.bart.maris.middleware.domain.common.Programs.number;
import static com.bart.maris.middleware.domain.common.Programs.rows;
import static com.bart.maris.middleware.domain.common.Programs.text;

import com.bart.maris.middleware.domain.InvalidRequestException;
import com.bart.maris.middleware.domain.common.LegacyBackend;
import com.bart.maris.middleware.domain.common.Programs;
import com.bart.maris.middleware.domain.yardreports.YardReportsData;
import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.middleware.legacy.ProgramResult;
import com.bart.maris.middleware.legacy.control.MessageResolver;
import com.bart.maris.rules.Backend;
import com.bart.maris.rules.yardtracking.ShopAdminRules;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The shop administration maps (MARIS_RUI/EGLSource/MRSYardTracking): old VHYT10I (Hayward shop, programs VHYT08C and
 * VHYT04A) and VHYT95I (Richmond shop, VHYT95A). Each shows the shop's cars on the tracks and spots of its LOAD (the
 * label its LOAD builds: "$" when SOFTVER is longer than one character, the orientation first when it is the row's own
 * left end; the colour dy100Color gives the home yard), and its spot buttons' two-click move: the first click picks the
 * car, the second the place it goes to, and then the map opens the shop car move VHYT03I. The clicks run on
 * {@link ShopAdminRules} (the old INIT, LOAD and spot click groups translated to Java), so the pass values are the old
 * ones. The tracks, spots, colours and texts are Java constants (YardTrackingShopAdminData, generated from the old LOAD's layout
 * and checked against it by YardTrackingDataTest).
 */
public final class YardTrackingShopAdminService {
    static final String PKG = YardTrackingMapsService.PKG;
    /** the window the second click opens */
    public static final String MOVE_SCREEN = "VHYT03I";

    /** one map: screen, its INIT, the program reading its cars (and the one VHYT10I reads its car types with), its LOAD */
    private record Spec(String screen, String init, String carTypes, String program, String crit, String data, String load) {}

    private static final Map<String, Spec> SPECS = new LinkedHashMap<>();

    static {
        SPECS.put("hayward", new Spec("VHYT10I", "VHYT10IS-INIT", "VHYT08C", "VHYT04A", "VHYT04A-CRIT", "VHYT04A-DATA", "VHYT10IS-LOAD"));
        SPECS.put("richmond", new Spec("VHYT95I", "VHYT95IS-INIT-S", null, "VHYT95A", "VHYT95A-CRIT", "VHYT95A-DATA", "VHYT95IS-LOAD"));
    }

    private record Def(Spec spec, String yard, Map<String, Set<Integer>> tracks, Set<String> clickable, Report report) {}

    private final Programs programs;
    private final Backend backend;
    private final Map<String, Def> maps = new LinkedHashMap<>();
    private final Map<String, List<String>> colours;

    public YardTrackingShopAdminService(LegacyProgramService legacy, MessageResolver messages) {
        this.programs = new Programs(legacy, messages);
        this.backend = new LegacyBackend(legacy);
        // both LOADs colour a car with dy100Color (the shared colour function of the home yard)
        this.colours = YardTrackingShopAdminData.COLOURS;
        SPECS.forEach((name, s) -> {
            Set<String> clicks = ShopAdminRules.spots(s.screen());
            Map<String, Set<Integer>> tracks = YardTrackingShopAdminData.TRACKS.get(name);
            Report report = YardTrackingShopAdminData.REPORTS.get(name);
            maps.put(name, new Def(s, YardTrackingShopAdminData.YARDS.get(name), tracks, clicks, report));
            if (clicks.isEmpty() || tracks == null || tracks.isEmpty()) throw new IllegalStateException(s.screen() + "'s spots not found");
        });
    }

    /** a car on a spot: what the old button shows (label, colour) */
    public record Car(String track, int position, String car, String consist, String orientation, String label, String status,
                      String moveReason, String homeYard, String colour) {}

    /** a spot of the map; clickable when the old screen has a CLICK group for it */
    public record Spot(String track, int position, boolean clickable) {}

    /** what the old Print passes to the report screen (VHYT27I) */
    public record Report(String whichReport, String yard) {}

    public record ShopMap(String map, String screen, String yard, Report report, List<Spot> spots, List<Car> cars) {}

    /** a spot clicked on the map: "track/position", e.g. "TT/2" */
    public record Selection(String open, String message, Map<String, Object> params) {}

    public List<String> names() {
        return List.copyOf(maps.keySet());
    }

    /** &lt;screen&gt;S-INIT + -LOAD: the cars on the map's spots (a later row on a spot replaces an earlier one) */
    public ShopMap map(String name) {
        Def d = def(name);
        Spec s = d.spec();
        if (s.carTypes() != null) programs.run(s.carTypes(), Map.of());                 // VHYT10IS-INIT: the car types' orientations
        ProgramResult r = programs.run(s.program(), Map.of());
        Map<String, Car> spots = new LinkedHashMap<>();
        if (r.control().returnCode() != 100) {
            int count = r.control().rowCount();
            List<Map<String, Object>> list = rows(r, s.data(), "dataRow");
            for (int i = 0; i < Math.min(count, list.size()); i++) {
                Map<String, Object> row = list.get(i);
                String track = text(row, "yrdSubLoc");
                int position = (int) number(row, "posnNo");
                Set<Integer> known = d.tracks().get(track);
                if (known == null || (!known.isEmpty() && !known.contains(position))) continue;
                spots.put(known.isEmpty() ? track : track + "/" + position, car(row, track, position));
            }
        }
        List<Spot> all = new ArrayList<>();
        d.tracks().forEach((t, set) -> {
            if (set.isEmpty()) all.add(new Spot(t, 1, d.clickable().contains(t + "/1")));
            for (int p : set) all.add(new Spot(t, p, d.clickable().contains(t + "/" + p)));
        });
        return new ShopMap(name, s.screen(), d.yard(), d.report(), all, new ArrayList<>(spots.values()));
    }

    private Car car(Map<String, Object> row, String track, int position) {
        String car = text(row, "carNo"), orientation = text(row, "vagenOrientation");
        boolean left = !orientation.isEmpty() && orientation.equals(text(row, "lftOrientationCd"));
        String label = left ? orientation + car : car + orientation;
        // strLib.characterLen(SOFTVER) > 1 (trailing blanks left out)
        if (String.valueOf(row.getOrDefault("softver", "")).stripTrailing().length() > 1) label = "$" + label;
        List<String> colour = colours.getOrDefault(text(row, "homeYrd"), colours.get(YardReportsData.OTHER_YARD));
        return new Car(track, position, car, text(row, "conNo"), orientation, label, text(row, "vehStat"), text(row, "moveReasonCd"),
                text(row, "homeYrd"), colour == null ? null : colour.get(0));
    }

    /**
     * The old map's clicks: its INIT loads the spots, then each clicked spot's click group runs (first click: the car to
     * move; second: where it goes; a third resets with "TOO MANY CLICKS"). When the second click completes the move the
     * old map opens VHYT03I with these values.
     */
    public Selection select(String name, List<String> clicked) {
        Def d = def(name);
        if (clicked == null || clicked.isEmpty()) throw new InvalidRequestException("Choose a car on the map.");
        ShopAdminRules r = new ShopAdminRules(d.spec().screen(), backend);
        r.open();
        for (String spot : clicked) {
            String key = spot == null ? "" : spot.strip();
            if (!r.has(key)) throw new InvalidRequestException("There is no spot " + spot + " on the map.");
            if (r.click(key)) break;
        }
        String message = r.message();
        if (!r.opened()) return new Selection(null, message, Map.of());
        // VHYT03I's attributes are bound to VHYT10IW-PASSVALUE (both maps' wiring)
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("carNo", r.text("CAR-NO"));
        p.put("yrdTrkgYrd", r.text("YRD-TRKG-YRD"));
        p.put("yrdSubLoc", r.text("YRD-SUB-LOC"));
        p.put("newYrdLoc", r.text("NEW-YRD-LOC"));
        p.put("carNo2", r.text("CAR-NO-2"));
        p.put("posnNoFrom", r.number("POSN-NO-FROM"));
        p.put("posnNoTo", r.number("POSN-NO-TO"));
        p.put("whichGui", r.text("WHICH-GUI"));
        return new Selection(MOVE_SCREEN, message, p);
    }

    private Def def(String name) {
        Def d = maps.get(name == null ? "" : name);
        if (d == null) throw new InvalidRequestException("Unknown shop map: " + name + ". Known maps: " + String.join(", ", maps.keySet()));
        return d;
    }
}
