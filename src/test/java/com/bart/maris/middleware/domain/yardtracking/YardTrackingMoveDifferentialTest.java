package com.bart.maris.middleware.domain.yardtracking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bart.maris.middleware.support.Differential;
import com.bart.maris.middleware.support.Parity;
import com.bart.maris.rules.Backend;
import com.bart.maris.rules.yardtracking.MoveRules;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The Java rules of VHYT11I (car move) against the engine-run original, on randomized backends: the window and its pages,
 * the position buttons, Move (with the pseudo train question), Pseudo MT, Reverse, Fix Order, Orientation, Mve Yrd, Print.
 *
 * <p>VHYT11A_CRIT.TRACK-COUNTER is kept under 100 in every run: from 100 on the old -TRACK loop never ends (the engine
 * gives up after 20 million statements, the rules throw; {@link #aHundredTracksNeverEnd}).
 */
class YardTrackingMoveDifferentialTest {
    static final int SEEDS = 40;
    static final List<String> POOL = Differential.literals("MRSYardTracking.RUIFunctions.egl", "VHYT11", "T-95", "T-12", "T-13", "T-14", "HY", "NOT",
            "pbtMoveYard", "pbtMoveCar", "pbtFixOrder", "A2", "C1", "L", "R", "GO", "USABLE", "Y", "N");

    static Map<String, Object> m(Object... kv) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) out.put((String) kv[i], kv[i + 1]);
        return out;
    }

    static Map<String, Object> xd(int urc, int rows) {
        return m("urc", urc, "urowcnt", rows);
    }

    /** random answers, except VHYT11A's track count (under 100) */
    static Map<String, Map<String, Map<String, Object>>> random(int tracks) {
        Map<String, Map<String, Map<String, Object>>> f = new HashMap<>();
        f.put("VHYT11A", Map.of("VHYT11A_CRIT", m("trackCounter", tracks)));
        return f;
    }

    /**
     * a scripted track: {@code cars} cars (some positions empty), variant 0..3 changes the car types, the track's maximum,
     * the "Move to" list, the button access, which pseudo trains a move splits (VHYT11C) and what VHYT11B answers;
     * {@code control} false leaves every XDCONTROL random; rowCount (not 0) what VHYT08A counts
     */
    static Map<String, Map<String, Map<String, Object>>> yard(String track, int cars, int variant, boolean control, int rowCount) {
        Map<String, Map<String, Map<String, Object>>> f = new HashMap<>();
        put(f, control, "VHYT08B", xd(variant == 2 ? 4 : 0, 1), m("VHYT08B_DATA", m("yrdDesc", "HAYWARD", "yrdSubLocDesc", "TRACK " + track,
                "cntCarsMax", new int[] {30, 20, 8, 0}[variant])));
        put(f, control, "VHYT08F", xd(0, 1), m("VHYT08F_DATA", m("dataRow", List.of(m("yrdSubLoc", "SHOP1")))));
        put(f, control, "VHYT08H", xd(0, 1), m("VHYT08H_DATA", m("dataRow", List.of(m("yrdSubLoc", track)))));
        List<Object> types = new ArrayList<>();
        String[][] t = {{"A2", "L", "R"}, {"C1", "<", ">"}, {"B2", "l", "r"}, {"D1", "{", "}"}, {"E1", "[", "]"}, {"L1", "(", ")"}, {"M1", "/", "\\"}, {"K2", "+", "-"}};
        for (int i = 0; i < t.length - variant; i++) types.add(m("carType", t[i][0], "lftOrientationCd", t[i][1], "rgtOrientationCd", t[i][2]));
        put(f, control, "VHYT08C", xd(0, types.size()), m("VHYT08C_DATA", m("dataRow", types)));
        List<Object> rows = new ArrayList<>();
        String[] stat = {"GO", "USABLE", "NOGO", "GO", "HOLD"}, marks = {"L", ">", "r", "}", "]", " ", "{", "(", "\\", "+"};
        for (int i = 1; i <= cars; i++) {
            if (i % 9 == 5) continue;
            rows.add(m("carNo", String.valueOf(1000 + i), "conNo", i % 4 == 3 ? "" : "2" + (i / 4), "vagenOrientation", marks[(i + variant) % marks.length],
                    "posnNo", i, "vehStat", stat[i % stat.length], "vehStatPrev", i % 4 == 1 ? "USABLE" : "GO", "homeYrd", i % 2 == 0 ? "HY" : "RY",
                    "trainIncdInd", i % 5 == 2 ? "Y" : "N", "vehConNo", i % 3 != 2 ? "30" + (i % 10) : "", "vehDashNo", i % 6));
        }
        put(f, control || rowCount != 0, "VHYT08A", xd(0, rowCount != 0 ? rowCount : rows.size()), m("VHYT08A_DATA", m("dataRow", rows)));
        List<Object> to = List.of(m("yrdSubLoc", "T-13", "yrdSubLocDesc", "THIRTEEN"), m("yrdSubLoc", "T-14", "yrdSubLocDesc", "FOURTEEN"),
                m("yrdSubLoc", track, "yrdSubLocDesc", "HERE"));
        put(f, true, "VHYT11A", xd(control ? 0 : variant == 1 ? 8 : 0, 3), m("VHYT11A_CRIT", m("trackCounter", variant == 3 ? 2 : 3,
                "transferTrkInd", variant == 1 ? "Y" : "N"), "VHYT11A_DATA", m("dataRow", to)));
        String allow = variant == 2 ? "N" : "Y";
        put(f, control, "VH01A02", xd(0, 3), m("VH01A02_DATA", m("userGroupAccess", List.of(m("partName", "pbtMoveYard", "accessAllow", allow),
                m("partName", "pbtMoveCar", "accessAllow", "Y"), m("partName", "pbtFixOrder", "accessAllow", allow)))));
        List<Object> split = variant % 2 == 0 ? List.of(m("conNo", "201", "splitNot", "NOT"), m("conNo", "202", "splitNot", "SPLIT"), m("conNo", "203", "splitNot", "SPLIT"))
                : List.of(m("conNo", "201", "splitNot", "NOT"));
        put(f, control, "VHYT11C", xd(variant == 3 ? 100 : 0, split.size()), m("VHYT11C_DATA", m("dataRow", split)));
        put(f, control, "VHYT11B", xd(0, 0), m("VHYT11B_CRIT", m("reValidSw", variant == 1 ? "Y" : "", "positionFull", variant == 2 ? "Y" : "", "maxRows", 123)));
        put(f, control, "VHYT11F", xd(variant == 3 ? 8 : 0, 0), m("VHYT11F_DATA", m("dataRow", List.of())));
        return f;
    }

    @SuppressWarnings("unchecked")
    static void put(Map<String, Map<String, Map<String, Object>>> f, boolean control, String program, Map<String, Object> xd, Map<String, Object> recs) {
        Map<String, Map<String, Object>> p = new HashMap<>();
        recs.forEach((k, v) -> p.put(k, (Map<String, Object>) v));
        if (control) p.put("XDCONTROL", xd);
        f.put(program, p);
    }

    static EngineYardTrackingMoveService oldApi(Differential d) {
        return new EngineYardTrackingMoveService(d.legacy(), d.messages(), Parity.bundle(), d.clock, "T1");
    }

    static YardTrackingMoveService newApi(Differential d) {
        return new YardTrackingMoveService(d.legacy(), d.messages(), "T1");
    }

    static void same(int seeds, Map<String, Map<String, Map<String, Object>>> fixed, Function<Differential, Object> o, Function<Differential, Object> n) {
        assertThat(Differential.compare(seeds, POOL, fixed, o, n)).isEmpty();
    }

    static List<Integer> slots(String s) {
        List<Integer> out = new ArrayList<>();
        if (s != null && !s.isBlank()) for (String x : s.strip().split(" ")) out.add(Integer.valueOf(x));
        return out;
    }

    static Boolean confirm(String c) {
        return c == null || c.isBlank() ? null : Boolean.valueOf(c);
    }

    @ParameterizedTest
    @CsvSource(value = {"HY|T-12|T-13|1|3", "HY|T-95|T-14|1|0", "HY|T-95||2|5", "|T-12|T-13|1|3", "HY|||1|3"}, delimiter = '|')
    void window(String yard, String track, String to, int page, int tracks) {
        same(SEEDS * 2, random(tracks), d -> oldApi(d).track(yard, track, to, page, "G1"), d -> newApi(d).track(yard, track, to, page, "G1"));
    }

    @ParameterizedTest
    @CsvSource(value = {"T-12|12|1|0", "T-95|12|1|0", "T-12|47|1|0", "T-12|47|2|0", "T-95|47|2|0", "T-95|75|3|0", "T-95|40|2|1012", "T-95|40|1|1012", "T-12|47|1|1012", "T-95|60|2|1045", "T-12|30|1|0",
            "T-95|31|2|0"}, delimiter = '|')
    void scriptedWindow(String track, int cars, int page, int rowCount) {
        for (int v = 0; v < 4; v++) {
            for (boolean control : new boolean[] {true, false}) {
                same(3, yard(track, cars, v, control, rowCount), d -> oldApi(d).track("HY", track, "T-13", page, "G1"),
                        d -> newApi(d).track("HY", track, "T-13", page, "G1"));
            }
        }
    }

    @ParameterizedTest
    @CsvSource(value = {
            "T-12|12|1|2 4|move|T-13|", "T-12|12|1|2 4|move|T-13|true", "T-12|12|1|2 4|move|T-13|false", "T-12|12|1|3|move|T-14|true",
            "T-12|12|1||move|T-13|", "T-12|12|1|2 4|move||", "T-12|12|1|2 4 6|move|T-13|true", "T-12|30|1|9 12|move|T-13|true",
            "T-12|30|1|19 22|move|T-13|true", "T-12|30|1|14 14|move|T-13|", "T-12|30|1|13 14 14|move|T-13|true", "T-12|12|1|5 2|move|T-13|true",
            "T-12|30|1|26 29|move|T-13|true", "T-95|47|2|3 6|move|T-13|true", "T-12|12|1|2 4|move|BOGUS|",
            "T-12|12|1|2 6|pseudo-train||", "T-12|30|1|2 20|pseudo-train||", "T-12|12|1|4|pseudo-train||", "T-12|12|1|6 2|pseudo-train||",
            "T-12|12|1|2 4|reverse||", "T-12|12|1|2|reverse||", "T-12|12|1||reverse||", "T-12|30|1|1 2 3|reverse||",
            "T-12|12|1|4|fix-order||", "T-12|12|1|2 4|fix-order||", "T-95|47|2|1|fix-order||",
            "T-12|12|1|3|orientation||", "T-95|47|2|2|orientation||",
            "T-95|12|1|2 4|move-yard||", "T-95|30|1|14|move-yard||", "T-12|12|1|2 4|move-yard||", "T-95|12|1||move-yard||",
            "T-12|12|1|2|print||", "T-12|12|1|3|bogus||", "T-12|30|1|25|move||", "T-12|12|1|31|move||"}, delimiter = '|')
    void act(String track, int cars, int page, String clicked, String action, String to, String confirm) {
        List<Integer> s = slots(clicked);
        Function<Differential, Object> o = d -> oldApi(d).act(new YardTrackingMove.Action("HY", track, to, page, s, action, confirm(confirm)), "G1");
        Function<Differential, Object> n = d -> newApi(d).act(new YardTrackingMove.Action("HY", track, to, page, s, action, confirm(confirm)), "G1");
        same(SEEDS / 4, random(3), o, n);
        for (int v = 0; v < 4; v++) {
            same(3, yard(track, cars, v, true, 0), o, n);
            same(2, yard(track, cars, v, false, 0), o, n);
        }
    }

    /** random clicks and buttons on random tracks */
    @Test
    void randomActions() {
        String[] actions = {"move", "pseudo-train", "reverse", "fix-order", "orientation", "move-yard", "print"};
        for (int k = 0; k < 40; k++) {
            Random r = new Random(k);
            String track = r.nextBoolean() ? "T-95" : "T-12";
            int cars = 5 + r.nextInt(50), page = 1 + r.nextInt(2);
            List<Integer> s = new ArrayList<>();
            for (int i = r.nextInt(4); i > 0; i--) s.add(1 + r.nextInt(20));
            String action = actions[r.nextInt(actions.length)], to = r.nextBoolean() ? "T-13" : r.nextBoolean() ? "T-14" : "";
            Boolean confirm = r.nextInt(3) == 0 ? null : r.nextBoolean();
            int v = r.nextInt(4);
            Function<Differential, Object> o = d -> oldApi(d).act(new YardTrackingMove.Action("HY", track, to, page, s, action, confirm), "G1");
            Function<Differential, Object> n = d -> newApi(d).act(new YardTrackingMove.Action("HY", track, to, page, s, action, confirm), "G1");
            same(2, yard(track, cars, v, r.nextBoolean(), 0), o, n);
            same(2, random(1 + r.nextInt(5)), o, n);
        }
    }

    /** VHYT11IS-TRACK counts tracks in a NUM(2): 100 tracks never end (the old screen hangs) */
    @Test
    void aHundredTracksNeverEnd() {
        Backend backend = (program, records) -> {
            Map<String, Map<String, Object>> out = new HashMap<>(records);
            out.put("XDCONTROL", xd(0, 1));
            if (program.equals("VHYT11A")) out.put("VHYT11A_CRIT", m("trackCounter", 100));
            return out;
        };
        MoveRules rules = new MoveRules(backend);
        assertThatThrownBy(rules::open).isInstanceOf(IllegalStateException.class).hasMessageContaining("VHYT11IS-TRACK");
    }
}
