package com.bart.maris.middleware.domain.yardtracking;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.support.Differential;
import com.bart.maris.middleware.support.Parity;
import com.bart.maris.rules.yardtracking.ShopAdminRules;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The shop administration maps' clicks (old VHYT10I Hayward, VHYT95I Richmond) on {@code ShopAdminRules} against the
 * engine-run original (EngineYardTrackingShopAdminService), on the same randomized backends: every program call, every
 * record sent and the selection (or error) must match.
 */
class YardTrackingShopAdminDifferentialTest {
    static final int SEEDS = 20;
    static final List<String> POOL = pool();

    private static List<String> pool() {
        List<String> p = new ArrayList<>(Differential.literals("MRSYardTracking.RUIFunctions.egl", "VHYT10I", "1101", "1102", "1103", "A1", "C2", "K1"));
        for (String s : Differential.literals("MRSYardTracking.RUIFunctions.egl", "VHYT95I")) if (!p.contains(s)) p.add(s);
        return p;
    }

    static Map<String, Object> car(String car, String track, int posn) {
        Map<String, Object> m = new HashMap<>();
        m.put("carNo", car);
        m.put("conNo", "201");
        m.put("vagenOrientation", "<");
        m.put("yrdSubLoc", track);
        m.put("posnNo", posn);
        m.put("vehStat", "GO");
        m.put("lftOrientationCd", "<");
        m.put("rgtOrientationCd", ">");
        m.put("homeYrd", "HY");
        m.put("softver", "");
        return m;
    }

    /** Hayward: cars on most kinds of spot, including 1A at positions 1 then 2 (its placer blanks car 1 again) */
    static Map<String, Map<String, Map<String, Object>>> hayward(long urc) {
        List<Map<String, Object>> cars = List.of(car("1101", "TT", 2), car("1102", "TT-1", 3), car("1103", "1A", 1), car("1104", "1A", 2),
                car("1105", "B-PIT-01", 1), car("1106", "S-25", 10), car("1107", "T-23A", 3), car("1108", "T-24", 5), car("1109", "SI-1A", 1),
                car("1110", "TC-A", 1), car("1111", "TC-B", 1), car("1112", "2N-2", 1), car("1113", "2N-1", 1), car("1114", "ES-1", 1),
                car("1115", "1B", 1), car("1116", "TT", 3));
        Map<String, Map<String, Map<String, Object>>> m = new HashMap<>();
        m.put("VHYT08C", Map.of("XDCONTROL", Map.of("urc", 0, "urowcnt", 2), "VHYT08C_DATA", Map.of("dataRow", List.of(
                Map.of("lftOrientationCd", "<", "rgtOrientationCd", ">", "carType", "A2"), Map.of("lftOrientationCd", "v", "rgtOrientationCd", "^", "carType", "K1")))));
        m.put("VHYT04A", Map.of("XDCONTROL", Map.of("urc", urc, "urowcnt", cars.size()), "VHYT04A-DATA", Map.of("dataRow", cars)));
        return m;
    }

    /** Richmond: rows on RR-01/RR-03 (several positions), S-1, TR-1, B-PIT-03, 1A, TA-6 */
    static Map<String, Map<String, Map<String, Object>>> richmond(long urc) {
        List<Map<String, Object>> cars = List.of(car("1201", "RR-01", 2), car("1202", "RR-03", 7), car("1203", "RR-03", 6), car("1204", "S-1", 2),
                car("1205", "TR-1", 4), car("1206", "B-PIT-03", 1), car("1207", "1A", 1), car("1208", "TA-6", 1), car("1209", "RR-01", 1));
        Map<String, Map<String, Map<String, Object>>> m = new HashMap<>();
        m.put("VHYT95A", Map.of("XDCONTROL", Map.of("urc", urc, "urowcnt", cars.size()), "VHYT95A-DATA", Map.of("dataRow", cars)));
        return m;
    }

    static final List<Map<String, Map<String, Map<String, Object>>>> BACKENDS = List.of(hayward(0), hayward(100), hayward(8), richmond(0), richmond(4), Map.of());

    static EngineYardTrackingShopAdminService oldApi(Differential d) {
        return new EngineYardTrackingShopAdminService(d.legacy(), d.messages(), Parity.bundle(), d.clock);
    }

    static YardTrackingShopAdminService newApi(Differential d) {
        return new YardTrackingShopAdminService(d.legacy(), d.messages());
    }

    static List<String> clicks(String s) {
        if (s == null || s.isEmpty()) return List.of();
        List<String> out = new ArrayList<>();
        for (String x : s.split(",", -1)) out.add(x.equals("~") ? null : x);
        return out;
    }

    @ParameterizedTest
    @CsvSource(value = {
            "hayward|TT/2,1A/1",                         // a move: car on TT 2 to 1A
            "hayward|1A/1,1A/1,TT/3,S-25/10",            // same spot twice resets; then a move to S-25 (passes POSN-NO-TO)
            "hayward|2N-2/1,2N-2/1,1B/1,2N-2/1",         // 2N2's reset clears CLICK-2N: the later 2N-2 click does not open
            "hayward|SI-1A/1,TC-B/1",                    // VHYT01IS-SI1A, TC-B on window record SI-B
            "hayward|T-23A/3,T-24/5,ES-1/1",             // opens on the second click; the third is never clicked
            "hayward|TT-1/3,TT/10",                      // TT-X (position 10)
            "hayward|1C/1",                              // CLICK-1C passes no position: no such spot
            "hayward|B-PIT-01/1,~",                      // no spot
            "richmond|RR-01/2,RR-03/7",
            "richmond|RR-03/7,RR-03/7,S-1/2,RR-03/7",    // RR03-7's reset clears CLICK-RR03-6
            "richmond|TR-1/4,S-1/2",
            "richmond|1A/1",                             // one click: nothing opens
            "richmond|",                                 // no click
            "nowhere|TT/2"}, delimiter = '|')
    void select(String map, String clicked) {
        for (var b : BACKENDS)
            assertThat(Differential.compare(SEEDS, POOL, b, d -> oldApi(d).select(map, clicks(clicked)), d -> newApi(d).select(map, clicks(clicked))))
                    .as(map + " " + clicked + " " + b.keySet()).isEmpty();
    }

    @Test
    void map() {
        for (var b : BACKENDS)
            for (String map : List.of("hayward", "richmond"))
                assertThat(Differential.compare(SEEDS, POOL, b, d -> oldApi(d).map(map), d -> newApi(d).map(map))).as(map + " " + b.keySet()).isEmpty();
    }

    /** every spot of each map: a first click on it, then a second on another (or the same) spot */
    @ParameterizedTest
    @CsvSource({"hayward", "richmond"})
    void everySpot(String map) {
        List<String> spots = new ArrayList<>(ShopAdminRules.spots(map.equals("hayward") ? ShopAdminRules.HAYWARD : ShopAdminRules.RICHMOND));
        assertThat(spots).hasSizeGreaterThan(60);
        Map<String, Map<String, Map<String, Object>>> b = map.equals("hayward") ? hayward(0) : richmond(0);
        for (int i = 0; i < spots.size(); i++) {
            List<String> seq = Arrays.asList(spots.get(i), spots.get((i * 7 + 3) % spots.size()));
            List<String> same = Arrays.asList(spots.get(i), spots.get(i), spots.get((i + 1) % spots.size()), spots.get(i));
            for (List<String> c : List.of(seq, same))
                assertThat(Differential.compare(2, POOL, b, d -> oldApi(d).select(map, c), d -> newApi(d).select(map, c))).as(map + " " + c).isEmpty();
        }
    }
}
