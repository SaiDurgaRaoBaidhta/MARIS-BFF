package com.bart.maris.middleware.domain.yardqueries;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.support.Differential;
import com.bart.maris.middleware.support.Parity;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The Java rules of VHYT26I (yard location status report) against the engine-run original, on randomized backends. */
class YardQueriesYardLocationDifferentialTest {
    static final int SEEDS = 150;
    static final List<String> POOL;
    static {
        List<String> p = new ArrayList<>(Differential.literals("MrsYardTrackingQueries.RUIFunctions.egl", "VHYT26",
                "HY", "CY", "DY", "RY", "T-24", "T-23A", "YARD", "GO", "50", "Z", "A", "B", "C", "D", "E", "L", "M", "K", "A2", "B2", "Y", "<", ">",
                "10:15:30", "09:45:00", "11-14-2026"));
        for (String l : Differential.literals("MrsYardTrackingQueries.RUIFunctions.egl", "VHYT30")) if (!p.contains(l)) p.add(l);
        POOL = p;
    }

    /** VHYT26A: six cars of several home yards, letters, reasons and times; VHYT30A: three exchange cars */
    static final Map<String, Map<String, Map<String, Object>>> CARS = Map.of(
            "VHYT26A", Map.of("XDCONTROL", Map.of("urc", 0, "urowcnt", 6), "VHYT26A_DATA", Map.of("dataRow", List.of(
                    car("T-3", 1, "1101", "CY", "A", "OS", 1, 2, 3, 4, 31), car("T-3", 2, "1102", "DY", "B", "GO", 0, 0, 1, 23, 45),
                    car("T-24", 1, "1103", "HY", "C", "OS", 0, 1, 2, 5, 10), car("T-5", 1, "1104", "RY", "M", "BR", 2, 11, 30, 23, 59),
                    car("T-5", 2, "1105", "CY", "M", "50", 0, 0, 0, 0, 0), car("T-6", 1, "1106", "HY", "K", "BR", 1, 0, 5, 12, 31)))),
            "VHYT30A", Map.of("XDCONTROL", Map.of("urc", 0, "urowcnt", 3), "VHYT30A_DATA", Map.of("dataRow", List.of(
                    ex("YARD", "1201", 5, 3), ex("T-24", "1202", 0, 9), ex("YARD", "1203", 7, 7)))));

    static Map<String, Object> car(String track, int pos, String car, String home, String letter, String reason, int yr, int mo, int dd, int hh, int mm) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("yrdSubLoc", track);
        m.put("posnNo", pos);
        m.put("carNo", car);
        m.put("vagenOrientation", pos % 2 == 0 ? "<" : ">");
        m.put("rgtOrientCd", ">");
        m.put("lftOrientCd", "<");
        m.put("vehStat", "OOS");
        m.put("dateInYrd", "11-14-2026");
        m.put("timeInYrd", Map.of("timeInHhmm", "10:15", "timeInSs", ":30"));
        m.put("moveReasonCd", reason);
        m.put("moveReasonDsc", "REASON " + reason);
        m.put("currentTime", "10:15:30");
        m.put("homeYrd", home);
        m.put("trainIncdInd", pos == 1 ? "Y" : "N");
        m.put("carType", Map.of("carLetter", letter, "carOther", "2"));
        m.put("tsYr", yr);
        m.put("tsMo", mo);
        m.put("tsDd", dd);
        m.put("tsHh", hh);
        m.put("tsMm", mm);
        return m;
    }

    static Map<String, Object> ex(String track, String car, long ts, long tsy) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("yrdSubLoc", track);
        m.put("posnNo", 1);
        m.put("carNo", car);
        m.put("currentTime", "09:45:00");
        m.put("tsDt", ts);
        m.put("tsyDt", tsy);
        m.put("tsDd", 3);
        m.put("tsHh", 4);
        m.put("tsyDd", 1);
        m.put("tsyHh", 2);
        m.put("moveReasonDsc", "SHOP WORK");
        m.put("dateOutShop", "11-13-2026");
        m.put("dateOutYrd", "11-12-2026");
        return m;
    }

    static EngineYardQueriesYardLocationService oldApi(Differential d) {
        return new EngineYardQueriesYardLocationService(d.legacy(), Parity.bundle(), d.clock, "MARIS-UI");
    }

    static YardQueriesYardLocationService newApi(Differential d) {
        return new YardQueriesYardLocationService(d.legacy(), d.clock, "MARIS-UI");
    }

    @ParameterizedTest
    @ValueSource(strings = {"HY", "CY", "DY", "RY", "DPX", "", "hy ", "SVB"})
    void report(String yard) {
        assertThat(Differential.compare(SEEDS, POOL, Map.of(), d -> oldApi(d).report(yard), d -> newApi(d).report(yard))).isEmpty();
        assertThat(Differential.compare(SEEDS, POOL, CARS, d -> oldApi(d).report(yard), d -> newApi(d).report(yard))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"HY", "CY"})
    void reportWithoutTheSort(String yard) {
        assertThat(Differential.compare(SEEDS, POOL, CARS, d -> oldApi(d).report(yard, Set.of("VHYT26C")),
                d -> newApi(d).report(yard, Set.of("VHYT26C")))).isEmpty();
    }
}
