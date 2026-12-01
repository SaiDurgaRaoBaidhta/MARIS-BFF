package com.bart.maris.middleware.domain.yardtracking;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.support.Differential;
import com.bart.maris.middleware.support.Parity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The Java rules of VHYT14I (fix car order) against the engine-run original, on randomized backends. */
class YardTrackingTrackFixOrderDifferentialTest {
    static final int SEEDS = 200;
    static final List<String> POOL = Differential.literals("MRSYardTracking.RUIFunctions.egl", "VHYT14", "Y", "N", "101", "102", "1101", "1102", "1103");

    /** a track of 6 cars: 1-2 in partial pseudo 101, 3 alone, 4-5 in complete pseudo 102, 6 alone; VHYT14B the same cars */
    static Map<String, Map<String, Map<String, Object>>> track(boolean sameCars) {
        String[][] cars = {{"1101", "101", "Y"}, {"1102", "101", "Y"}, {"1103", "", ""}, {"1104", "102", "N"}, {"1105", "102", "N"}, {"1106", "", ""}};
        List<Object> a = new ArrayList<>(), b = new ArrayList<>();
        for (int i = 0; i < cars.length; i++) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("carNo", cars[i][0]);
            r.put("posnNo", i + 1);
            r.put("conNo", cars[i][1]);
            r.put("partConInd", cars[i][2]);
            a.add(r);
            b.add(Map.of("carAndOr", Map.of("carNo", sameCars || i != 2 ? cars[i][0] : "9999")));
        }
        Map<String, Map<String, Map<String, Object>>> m = new HashMap<>();
        m.put("VHYT14A", Map.of("XDCONTROL", Map.of("urc", 0, "urowcnt", 6), "VHYT14A_DATA", Map.of("carFound", "Y", "dataRow", a)));
        m.put("VHYT14B", Map.of("XDCONTROL", Map.of("urc", 0, "urowcnt", 6), "VHYT14B_DATA", Map.of("dataRow", b)));
        return m;
    }

    static EngineYardTrackingTrackFixOrderService oldApi(Differential d) {
        return new EngineYardTrackingTrackFixOrderService(d.legacy(), Parity.bundle(), d.clock, "T1");
    }

    static YardTrackingTrackFixOrderService newApi(Differential d) {
        return new YardTrackingTrackFixOrderService(d.legacy(), "T1");
    }

    @ParameterizedTest
    @CsvSource(value = {"HY|T-10|", "HY|T-10|3", "hy| t-10 |0", "|T-10|"}, delimiter = '|')
    void view(String yard, String track, Integer position) {
        assertThat(Differential.compare(SEEDS, POOL, Map.of(), d -> oldApi(d).view(yard, track, position), d -> newApi(d).view(yard, track, position))).isEmpty();
        assertThat(Differential.compare(SEEDS / 4, POOL, track(true), d -> oldApi(d).view(yard, track, position), d -> newApi(d).view(yard, track, position))).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(value = {"1|2|false|false", "1|2|true|true", "2|1|true|false", "3|1|true|true", "3|5|false|true", "3|4|true|true", "6|4|false|true",
            "1|4|true|true", "1|5|false|true", "4|1|true|true", "6|3|true|true", "3|6|false|false", "2|2|true|true", "2|2|false|true",
            "1|6|true|true", "6|1|false|true", "5|3|false|true", "9|1|true|true"}, delimiter = '|')
    void fix(int car, int rel, boolean after, boolean confirm) {
        var f = new YardTrackingTrackFixOrderService.Fix("HY", "T-10", null, car, rel, after, confirm);
        var g = new EngineYardTrackingTrackFixOrderService.Fix("HY", "T-10", null, car, rel, after, confirm);
        assertThat(Differential.compare(SEEDS / 2, POOL, track(true), d -> oldApi(d).fix(g), d -> newApi(d).fix(f))).isEmpty();
        assertThat(Differential.compare(SEEDS / 8, POOL, track(false), d -> oldApi(d).fix(g), d -> newApi(d).fix(f))).isEmpty();
        assertThat(Differential.compare(SEEDS / 4, POOL, Map.of(), d -> oldApi(d).fix(g), d -> newApi(d).fix(f))).isEmpty();
    }
}
