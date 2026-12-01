package com.bart.maris.middleware.domain.yardtracking;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.support.Differential;
import com.bart.maris.middleware.support.Parity;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The Java rules of VHYT12I (verify / reset a pseudo train) against the engine-run original, on randomized backends. */
class YardTrackingConsistVerifyDifferentialTest {
    static final int SEEDS = 120;
    static final List<String> POOL = Differential.literals("MRSYardTracking.RUIFunctions.egl", "VHYT12",
            "A2", "B2", "C1", "D1", "E1", "XX", "GO", "NO GO", "USABLE", "Y", "N", "<", ">", "HY", "CY", "1101", "1102", "201");

    /** VHYT12A lists cars (car, type, orientation, left code, status, incident, ATO); VHYT12C / VHYT12B / VHYT12D / VHYT12E as given */
    static Map<String, Map<String, Map<String, Object>>> scenario(int cars, String badCar, long cUrc, long bUrc, int bCount, String bYard, long dUrc) {
        List<Object> rows = new ArrayList<>();
        for (int i = 1; i <= cars; i++) {
            Map<String, Object> r = new LinkedHashMap<>();
            boolean end = i == 1 || i == cars;
            r.put("carNo", ("110" + i).equals(badCar) ? "11X" + i : "110" + i);
            r.put("carType", end ? "A2" : "B2");
            r.put("vagenOrientation", i == cars ? ">" : "<");
            r.put("lftOrientationCd", "<");
            r.put("vehStat", ("110" + i).equals(badCar) ? "NO GO" : "GO");
            r.put("trainIncdInd", "N");
            r.put("atoPresentInd", end ? "Y" : "N");
            r.put("homeYrd", "HY");
            r.put("conNo", "");
            r.put("posnNo", i);
            rows.add(r);
        }
        Map<String, Map<String, Map<String, Object>>> m = new HashMap<>();
        m.put("VHYT12A", Map.of("XDCONTROL", Map.of("urc", 0, "urowcnt", cars), "VHYT12A_DATA", Map.of("dataRow", rows)));
        m.put("VHYT12C", Map.of("XDCONTROL", Map.of("urc", cUrc), "VHYT12C_DATA", Map.of("conNo", "201", "partInd", "P")));
        m.put("VHYT12B", Map.of("XDCONTROL", Map.of("urc", bUrc), "VHYT12B_DATA", Map.of("carInConCnt", bCount, "yrdTrkgYrd", bYard)));
        m.put("VHYT12D", Map.of("XDCONTROL", Map.of("urc", dUrc), "VHYT12D_DATA", Map.of("conNo", "201")));
        m.put("VHYT12E", Map.of("XDCONTROL", Map.of("urc", dUrc), "VHYT12E_DATA", Map.of("conNo", "")));
        return m;
    }

    static final Map<String, Map<String, Map<String, Object>>> CLEAN = scenario(4, "", 100, 100, 0, "HY", 0);
    static final Map<String, Map<String, Map<String, Object>>> IN_CONSIST = scenario(3, "", 0, 0, 2, "HY", 0);
    static final Map<String, Map<String, Map<String, Object>>> OTHER_YARD = scenario(3, "", 100, 0, 2, "CY", 0);
    static final Map<String, Map<String, Map<String, Object>>> NO_GO = scenario(5, "1103", 100, 100, 0, "HY", 0);
    static final Map<String, Map<String, Map<String, Object>>> ONE_CAR = scenario(1, "", 100, 100, 0, "HY", 0);
    static final List<Map<String, Map<String, Map<String, Object>>>> SCENARIOS = List.of(CLEAN, IN_CONSIST, OTHER_YARD, NO_GO, ONE_CAR, Map.of());

    static EngineYardTrackingConsistVerifyService oldApi(Differential d) {
        return new EngineYardTrackingConsistVerifyService(Parity.bundle(), d.legacy(), Clock.systemDefaultZone(), "T1");
    }

    static YardTrackingConsistVerifyService newApi(Differential d) {
        return new YardTrackingConsistVerifyService(d.legacy(), "T1");
    }

    static Map<String, String> answers(String a) {
        Map<String, String> m = new HashMap<>();
        if (a != null) for (String kv : a.split(";")) m.put(kv.split("=")[0], kv.split("=")[1]);
        return m;
    }

    @ParameterizedTest
    @CsvSource(value = {"HY|T-10|1|4|GRP1|", "HY|T-10|1|4|GRP1|carsInConsist=yes", "HY|T-10|1|4|GRP1|carsInConsist=no", "hy|T-10|2|3||"}, delimiter = '|')
    void open(String yard, String track, int from, int to, String group, String a) {
        var p = new YardTrackingConsistVerifyService.Pass(yard, track, from, to, group, "");
        var q = new EngineYardTrackingConsistVerifyService.Pass(yard, track, from, to, group, "");
        for (var s : SCENARIOS)
            assertThat(Differential.compare(SEEDS, POOL, s, d -> oldApi(d).open(q, answers(a)), d -> newApi(d).open(p, answers(a)))).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(value = {"201|", "201|override=yes", "201|override=no", "|", "99|", "1000|", "2X1|", "201|carsInConsist=yes", "201|carsInConsist=yes;override=yes",
            "999|carsInConsist=no"}, delimiter = '|')
    void verify(String consist, String a) {
        var p = new YardTrackingConsistVerifyService.Pass("HY", "T-10", 1, 4, "GRP1", "TERM9");
        var q = new EngineYardTrackingConsistVerifyService.Pass("HY", "T-10", 1, 4, "GRP1", "TERM9");
        for (var s : SCENARIOS)
            assertThat(Differential.compare(SEEDS, POOL, s, d -> oldApi(d).verify(q, consist, answers(a)), d -> newApi(d).verify(p, consist, answers(a)))).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(value = {"''", "carsInConsist=yes", "carsInConsist=no"})
    void reset(String a) {
        var p = new YardTrackingConsistVerifyService.Pass("HY", "T-10", 1, 4, "GRP1", "");
        var q = new EngineYardTrackingConsistVerifyService.Pass("HY", "T-10", 1, 4, "GRP1", "");
        String ans = a == null || a.isBlank() ? null : a;
        for (var s : SCENARIOS)
            assertThat(Differential.compare(SEEDS, POOL, s, d -> oldApi(d).reset(q, answers(ans)), d -> newApi(d).reset(p, answers(ans)))).isEmpty();
    }
}
