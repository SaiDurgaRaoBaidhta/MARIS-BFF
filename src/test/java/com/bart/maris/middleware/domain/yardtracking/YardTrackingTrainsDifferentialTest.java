package com.bart.maris.middleware.domain.yardtracking;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.support.Differential;
import com.bart.maris.middleware.support.Parity;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The Java rules of VHYT52I (pseudo correction) and VHYT54I (force clear) against the engine-run original, on randomized backends. */
class YardTrackingTrainsDifferentialTest {
    static final int SEEDS = 400;
    static final List<String> POOL;
    static {
        List<String> p = new ArrayList<>(Differential.literals("MRSYardTracking.RUIFunctions.egl", "VHYT52",
                "<", "(", "O", "{", "v", "b", "l", "m", ">", "CON", "CAR", "Y", "N", "NO GO", "HY", "CY", "VH001I", "101", "250", "-", "099", "1000"));
        for (String l : Differential.literals("MRSYardTracking.RUIFunctions.egl", "VHYT54")) if (!p.contains(l)) p.add(l);
        POOL = p;
    }

    /**
     * VHYT52A lists four trains, one per way Retrieve can go: 201 has a NO GO first car (status CAR), 202 has no cars,
     * 203 has a train incident (CON), 204 is retrievable (VHYT52B). Orientation marks vary; the rest stays random.
     */
    static final Map<String, Map<String, Map<String, Object>>> TRAINS = Map.of("VHYT52A", Map.of(
            "XDCONTROL", Map.of("urc", 0, "urowcnt", 8),
            "VHYT52A_DATA", Map.of("dataRow", List.of(
                    car("1101", "201", 1, "<", "NO GO", "N", "CAR"), car("1102", "201", 1, ">", "", "N", "CAR"), car("1103", "201", 1, "O", "NO GO", "N", "CAR"),
                    car("1201", "202", 2, "{", "NO GO", "Y", ""), car("1202", "202", 2, "m", "", "Y", ""),
                    car("1301", "203", 3, "b", "", "N", "CON"),
                    car("1401", "204", 4, "v", "", "N", ""), car("1402", "204", 4, "x", "", "N", "")))));

    static Map<String, Object> car(String car, String con, int dash, String mark, String vehStat, String noCars, String conStat) {
        Map<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("carNo", car);
        m.put("consist", Map.of("conNo", con, "conHyphen", "-", "dashNo", dash));
        m.put("vagenOrientation", mark);
        m.put("lftOrientationCd", "L");
        m.put("rgtOrientationCd", "R");
        m.put("vehStat", vehStat);
        m.put("noCarsInd", noCars);
        m.put("conStat", conStat);
        m.put("dateInsrvRev", "2026-11-14");
        m.put("dateInsrv", "11-14-2026");
        m.put("timeInsrv", "10:15:30");
        return m;
    }

    static EngineYardTrackingTrainsService oldApi(Differential d, String terminal) {
        return new EngineYardTrackingTrainsService(d.legacy(), Parity.bundle(), d.clock, terminal);
    }

    static YardTrackingTrainsService newApi(Differential d, String terminal) {
        return new YardTrackingTrainsService(d.legacy(), terminal);
    }

    @ParameterizedTest
    @CsvSource(value = {"HY|VHYT01I||GRP1", "HY|VH001I||GRP1", "HY|VH001I|CY|GRP1", "hy |VHYT01I|cy|GRP1", "|||", "HY|VHYT01I|CY|LONGGROUP99"}, delimiter = '|')
    void trains(String yard, String gui, String location, String group) {
        assertThat(Differential.compare(SEEDS, POOL, Map.of(), d -> oldApi(d, "T1").trains(yard, gui, location, group),
                d -> newApi(d, "T1").trains(yard, gui, location, group))).isEmpty();
        assertThat(Differential.compare(SEEDS / 4, POOL, TRAINS, d -> oldApi(d, "T1").trains(yard, gui, location, group),
                d -> newApi(d, "T1").trains(yard, gui, location, group))).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(value = {"HY|VHYT01I||1", "HY|VHYT01I||2", "HY|VHYT01I||3", "HY|VHYT01I||4", "HY|VH001I|CY|1", "HY|VH001I|CY|4", "HY|VH001I|CY|2", "HY|VH001I||1",
            "HY|VHYT01I|CY|0", "HY|VHYT01I||9"}, delimiter = '|')
    void retrieve(String yard, String gui, String location, int row) {
        assertThat(Differential.compare(SEEDS, POOL, Map.of(), d -> oldApi(d, "T1").retrieve(yard, gui, location, row, "GRP1"),
                d -> newApi(d, "T1").retrieve(yard, gui, location, row, "GRP1"))).isEmpty();
        assertThat(Differential.compare(SEEDS, POOL, TRAINS, d -> oldApi(d, "T1").retrieve(yard, gui, location, row, "GRP1"),
                d -> newApi(d, "T1").retrieve(yard, gui, location, row, "GRP1"))).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(value = {"201|HY|GRP1|T1", "099|HY|GRP1|T1", "1000|CY|GRP1|T1", "|HY|GRP1|T1", "abc|HY||", " 250 | cy |LONGGROUP99|TERMINAL-ID-TOO-LONG", "999|HYWD|GRP1|T1"},
            delimiter = '|')
    void forceClear(String train, String location, String group, String terminal) {
        assertThat(Differential.compare(SEEDS, POOL, Map.of(), d -> oldApi(d, terminal).forceClear(train, location, group),
                d -> newApi(d, terminal).forceClear(train, location, group))).isEmpty();
    }
}
