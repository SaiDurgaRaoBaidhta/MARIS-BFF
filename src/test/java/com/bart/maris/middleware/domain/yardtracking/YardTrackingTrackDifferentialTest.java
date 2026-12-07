package com.bart.maris.middleware.domain.yardtracking;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.support.Differential;
import com.bart.maris.middleware.support.Parity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The Java rules of VHYT08I (one track's cars) against the engine-run original, on randomized backends: the track and its
 * pages, the position buttons, Change Reason, Fix Order, Move Car and Move Yrd.
 */
class YardTrackingTrackDifferentialTest {
    static final int SEEDS = 60;
    static final List<String> POOL = Differential.literals("MRSYardTracking.RUIFunctions.egl", "VHYT08", "T-95", "T-12", "T-13", "SW", "HY", "ALL",
            "pbtMoveYard", "pbtMoveCar", "pbtFixOrder", "A2", "C1", "B2", "D1", "E1", "L1", "M1", "K1", "L", "R", "GO", "USABLE", "Y", "N");

    static Map<String, Object> m(Object... kv) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) out.put((String) kv[i], kv[i + 1]);
        return out;
    }

    static Map<String, Object> xd(int urc, int rows) {
        return m("urc", urc, "urowcnt", rows);
    }

    /**
     * a scripted yard: {@code cars} cars on the track (positions 1..cars, a few left out), variant 0..3 changes the
     * user's yard, the car types, which buttons the group may use and what VHYT08G answers; {@code control} false leaves
     * every XDCONTROL random (rc 0/4/100/8, failures)
     */
    static Map<String, Map<String, Map<String, Object>>> yard(String track, int cars, int variant, boolean control) {
        return yard(track, cars, variant, control, 0);
    }

    /** the same, VHYT08A counting {@code rowCount} rows when not 0 (1000 and more: FINAL-COUNT, NUM(3), keeps the last 3 digits) */
    static Map<String, Map<String, Map<String, Object>>> yard(String track, int cars, int variant, boolean control, int rowCount) {
        Map<String, Map<String, Map<String, Object>>> f = new HashMap<>();
        put(f, control, "VHYT08D", xd(0, 1), "VHYT08D_DATA", m("yrdTrkgYrd", new String[] {"SW", "ALL", "RY", "RY"}[variant], "pseudoYrdInd", variant == 3 ? "Y" : "N"));
        put(f, control, "VHYT08B", xd(variant == 2 ? 4 : 0, 1), "VHYT08B_DATA", m("yrdDesc", "SOUTH YARD", "yrdSubLocDesc", "TRACK " + track, "cntCarsMax", 20));
        put(f, control, "VHYT08F", xd(0, 2), "VHYT08F_DATA", m("dataRow", List.of(m("yrdSubLoc", "T-13", "yrdSubLocDesc", "THIRTEEN"), m("yrdSubLoc", "SHOP1", "yrdSubLocDesc", "SHOP"))));
        put(f, control, "VHYT08H", xd(0, 2), "VHYT08H_DATA", m("dataRow", List.of(m("yrdSubLoc", "T-01"), m("yrdSubLoc", variant == 1 ? "T-02" : track))));
        List<Object> types = new ArrayList<>();
        String[][] t = {{"A2", "L", "R"}, {"C1", "<", ">"}, {"B2", "l", "r"}, {"D1", "{", "}"}, {"E1", "[", "]"}, {"L1", "(", ")"}, {"M1", "/", "\\"}, {"K2", "+", "-"}};
        for (int i = 0; i < t.length - variant; i++) types.add(m("carType", t[i][0], "lftOrientationCd", t[i][1], "rgtOrientationCd", t[i][2]));
        put(f, control, "VHYT08C", xd(0, types.size()), "VHYT08C_DATA", m("dataRow", types));
        List<Object> rows = new ArrayList<>(), sv = new ArrayList<>();
        String[] stat = {"GO", "USABLE", "NOGO", "GO", "HOLD"}, marks = {"L", ">", "r", "{", "X", " ", "]", "(", "\\", "+"};
        for (int i = 1; i <= cars; i++) {
            if (i % 7 == 5) continue;                                          // an empty position now and then
            rows.add(m("carNo", String.valueOf(1000 + i), "conNo", i % 3 == 0 ? "" : "2" + (i % 10), "vagenOrientation", marks[(i + variant) % marks.length],
                    "posnNo", i, "vehStat", stat[i % stat.length], "vehStatPrev", i % 4 == 1 ? "USABLE" : "GO", "homeYrd", i % 2 == 0 ? "SW" : "HY",
                    "trainIncdInd", i % 5 == 2 ? "Y" : "N", "vehConNo", i % 3 == 1 ? "30" + (i % 10) : "", "vehDashNo", i % 6));
            sv.add(m("svCarNo", String.valueOf(1000 + i), "svPosnNo", i));
        }
        put(f, control || rowCount != 0, "VHYT08A", xd(0, rowCount != 0 ? rowCount : rows.size()), "VHYT08A_DATA", m("dataRow", rows, "svDataRow", sv));
        String allow = variant == 2 ? "N" : "Y";
        put(f, control, "VH01A02", xd(0, 3), "VH01A02_DATA", m("userGroupAccess", List.of(m("partName", "pbtMoveYard", "accessAllow", allow),
                m("partName", "pbtMoveCar", "accessAllow", variant == 3 ? "N" : "Y"), m("partName", "pbtFixOrder", "accessAllow", allow))));
        put(f, control, "VHYT08G", xd(0, 0), "VHYT08G_DATA", m("dbChange", variant == 1 ? "Y" : "", "trkIsFull", variant == 2 ? "Y" : "", "goCarFound", variant == 3 ? "Y" : ""));
        return f;
    }

    static void put(Map<String, Map<String, Map<String, Object>>> f, boolean control, String program, Map<String, Object> xd, String rec, Map<String, Object> values) {
        Map<String, Map<String, Object>> p = new HashMap<>();
        if (control) p.put("XDCONTROL", xd);
        p.put(rec, values);
        f.put(program, p);
    }

    static EngineYardTrackingTrackService oldApi(Differential d) {
        return new EngineYardTrackingTrackService(d.legacy(), d.messages(), Parity.bundle(), d.clock, "T1");
    }

    static YardTrackingTrackService newApi(Differential d) {
        return new YardTrackingTrackService(d.legacy(), d.messages(), "T1");
    }

    static void same(int seeds, Map<String, Map<String, Map<String, Object>>> fixed, Function<Differential, Object> o, Function<Differential, Object> n) {
        assertThat(Differential.compare(seeds, POOL, fixed, o, n)).isEmpty();
    }

    static List<Integer> slots(String s) {
        List<Integer> out = new ArrayList<>();
        if (s != null && !s.isBlank()) for (String x : s.strip().split(" ")) out.add(Integer.valueOf(x));
        return out;
    }

    @ParameterizedTest
    @CsvSource(value = {"SW|T-12|1", "SW|T-95|1", "SW|T-95|3", "HY|T-12|2", "|T-12|1", "SW||1"}, delimiter = '|')
    void track(String yard, String track, int page) {
        same(SEEDS * 2, Map.of(), d -> oldApi(d).track(yard, track, page, "G1"), d -> newApi(d).track(yard, track, page, "G1"));
    }

    /** scripted tracks: short and long (pages), T-95 and another, every variant, fixed and random return codes */
    @ParameterizedTest
    @CsvSource(value = {"T-12|12|1|0", "T-95|12|1|0", "T-12|47|1|0", "T-12|47|2|0", "T-95|47|1|0", "T-95|47|2|0", "T-95|75|3|0", "T-95|31|2|0",
            "T-12|30|1|0", "T-95|40|1|1012", "T-95|40|2|1012", "T-95|60|3|1020", "T-12|40|2|1012", "T-95|40|2|-3"}, delimiter = '|')
    void scriptedTrack(String track, int cars, int page, int rowCount) {
        for (int v = 0; v < 4; v++) {
            same(4, yard(track, cars, v, true, rowCount), d -> oldApi(d).track("SW", track, page, "G1"), d -> newApi(d).track("SW", track, page, "G1"));
            same(4, yard(track, cars, v, false, rowCount), d -> oldApi(d).track("SW", track, page, "G1"), d -> newApi(d).track("SW", track, page, "G1"));
        }
    }

    @ParameterizedTest
    @CsvSource(value = {
            "T-12|12|1|3|change-reason|", "T-12|12|1||change-reason|", "T-12|12|1|3 3|change-reason|", "T-12|12|1|2 4|change-reason|",
            "T-12|12|1|27|change-reason|", "T-95|30|1|27|change-reason|", "T-95|30|1|2 27|change-reason|", "T-12|12|1|1 2 3|change-reason|",
            "T-12|12|1|5|change-reason|", "T-12|47|2|1|change-reason|",
            "T-12|12|1|4|fix-order|", "T-12|12|1||fix-order|", "T-12|12|1|4 6|fix-order|", "T-95|47|2|3|fix-order|",
            "T-12|12|1|2 4|move-car|T-13", "T-12|12|1|2 4|move-car|", "T-12|12|1|4|move-car|SHOP1", "T-12|12|1||move-car|T-13",
            "T-12|30|1|2 12 24|move-car|T-13", "T-12|30|1|12 18|move-car|T-13", "T-12|30|1|22 29|move-car|T-13", "T-12|30|1|9 11|move-car|T-13",
            "T-12|30|1|19 21|move-car|T-13", "T-12|30|1|30|move-car|T-13", "T-12|30|1|10|move-car|T-13", "T-12|30|1|20 26|move-car|T-13",
            "T-95|30|1|2 4|move-car|T-13", "T-95|47|2|1 3|move-car|T-13",
            "T-95|12|1|2 4|move-yard|", "T-95|30|1|14|move-yard|", "T-95|30|1|21 25|move-yard|", "T-12|12|1|2 4|move-yard|", "T-95|12|1||move-yard|",
            "T-12|12|1|3|bogus|", "T-12|12|1|31|change-reason|"}, delimiter = '|')
    void act(String track, int cars, int page, String clicked, String action, String to) {
        List<Integer> s = slots(clicked);
        Function<Differential, Object> o = d -> oldApi(d).act(new YardTrackingTrack.Action("SW", track, page, s, action, to), "G1");
        Function<Differential, Object> n = d -> newApi(d).act(new YardTrackingTrack.Action("SW", track, page, s, action, to), "G1");
        same(SEEDS / 3, Map.of(), o, n);
        for (int v = 0; v < 4; v++) {
            same(3, yard(track, cars, v, true), o, n);
            same(2, yard(track, cars, v, false), o, n);
        }
    }

    /** buttons on page 2 of a track whose count wraps FINAL-COUNT (VHYT08IS-LOAD-T95X) */
    @ParameterizedTest
    @CsvSource(value = {"5 9|move-car|T-13", "6|change-reason|", "8|fix-order|", "4 7|move-yard|"}, delimiter = '|')
    void wrappedCount(String clicked, String action, String to) {
        List<Integer> s = slots(clicked);
        for (int v = 0; v < 4; v++) {
            same(3, yard("T-95", 40, v, true, 1012), d -> oldApi(d).act(new YardTrackingTrack.Action("SW", "T-95", 2, s, action, to), "G1"),
                    d -> newApi(d).act(new YardTrackingTrack.Action("SW", "T-95", 2, s, action, to), "G1"));
        }
    }

    /** random clicks and buttons on random tracks */
    @Test
    void randomActions() {
        String[] actions = {"change-reason", "fix-order", "move-car", "move-yard"};
        for (int k = 0; k < 40; k++) {
            java.util.Random r = new java.util.Random(k);
            String track = r.nextBoolean() ? "T-95" : "T-12";
            int cars = 5 + r.nextInt(50), page = 1 + r.nextInt(2);
            List<Integer> s = new ArrayList<>();
            for (int i = r.nextInt(5); i > 0; i--) s.add(1 + r.nextInt(30));
            String action = actions[r.nextInt(actions.length)], to = r.nextBoolean() ? "T-13" : "";
            int v = r.nextInt(4);
            Function<Differential, Object> o = d -> oldApi(d).act(new YardTrackingTrack.Action("SW", track, page, s, action, to), "G1");
            Function<Differential, Object> n = d -> newApi(d).act(new YardTrackingTrack.Action("SW", track, page, s, action, to), "G1");
            same(2, yard(track, cars, v, r.nextBoolean()), o, n);
            same(2, Map.of(), o, n);
        }
    }
}
