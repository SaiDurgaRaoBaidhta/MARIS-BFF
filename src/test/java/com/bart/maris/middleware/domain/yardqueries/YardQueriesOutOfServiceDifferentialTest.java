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
import org.junit.jupiter.params.provider.CsvSource;

/** The Java rules of VHYT32I (reason out of service report, detail and summary) against the engine-run original. */
class YardQueriesOutOfServiceDifferentialTest {
    static final int SEEDS = 150;
    static final List<String> POOL = Differential.literals("MrsYardTrackingQueries.RUIFunctions.egl", "VHYT32",
            "HY", "CY", "GO", "50", "CT", "CC", "MT", "BR", "OS", "1101", "1102", "1103", "T-3", "T-5", "2026-11-13", "2026-11-14", "11-14-2026",
            "10:15:30", "24.00.00", "00.00.01");

    /** VHYT32A: changes for three cars (out of service, between reasons, back to service); VHYT32B times them; VHYT32C lists reasons */
    static final Map<String, Map<String, Map<String, Object>>> CHANGES = Map.of(
            "VHYT32A", Map.of("XDCONTROL", Map.of("urc", 0, "urowcnt", 6), "VHYT32A_DATA", Map.of("dataRow", List.of(
                    change("1101", "GO", "BR", "2026-11-12"), change("1101", "BR", "OS", "2026-11-13"), change("1101", "OS", "GO", "2026-11-14"),
                    change("1102", "BR", "OS", "2026-11-13"), change("1103", "OS", "50", "2026-11-12"), change("1103", "50", "BR", "2026-11-13")))),
            "VHYT32B", Map.of("VHYT32B_DATA", Map.of("vagenData", List.of(times(0, 2, 5, 31), times(2, 1, 0, 0), times(0, 0, 0, 0), times(1, 3, 23, 59),
                    times(0, 0, 4, 10), times(3, 0, 1, 1)))),
            "VHYT32C", Map.of("XDCONTROL", Map.of("urc", 0, "urowcnt", 3), "VHYT32C_DATA", Map.of("dataRow", List.of(
                    Map.of("moveReasonCd", "BR", "moveReasonDsc", "BRAKES"), Map.of("moveReasonCd", "OS", "moveReasonDsc", "OUT OF SERVICE"),
                    Map.of("moveReasonCd", "50", "moveReasonDsc", "FIFTY")))));

    static Map<String, Object> change(String car, String prv, String nw, String date) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("yrdSubLoc", "T-3");
        m.put("yrdSubLocPrev", car.equals("1102") ? "T-5" : "");
        m.put("carNo", car);
        m.put("moveReasonCdPrv", prv);
        m.put("moveReasonCdNew", nw);
        m.put("dateUpdReason", date);
        m.put("timeUpdReason", Map.of("timeInHhmm", "10:15", "tuneInSs", ":30"));
        m.put("prvMoveReasonDsc", "WAS " + prv);
        m.put("newMoveReasonDsc", "NOW " + nw);
        return m;
    }

    static Map<String, Object> times(int mo, int dd, int hh, int mm) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("tsMo", mo);
        m.put("tsDd", dd);
        m.put("tsHh", hh);
        m.put("tsMm", mm);
        return m;
    }

    static EngineYardQueriesOutOfServiceService oldApi(Differential d) {
        return new EngineYardQueriesOutOfServiceService(d.legacy(), Parity.bundle(), d.clock, "MARIS-UI");
    }

    static YardQueriesOutOfServiceService newApi(Differential d) {
        return new YardQueriesOutOfServiceService(d.legacy(), d.clock, "MARIS-UI");
    }

    @ParameterizedTest
    @CsvSource(value = {"HY|2026-11-01|2026-11-14|false", "HY|2026-11-01|2026-11-14|true", "CY|2026-11-14|2026-11-14|true", "|2026-11-10|2026-11-13|false",
            "RY|2026-11-10|2026-11-13|true", "HY|2026-11-01|not-a-date|true"}, delimiter = '|')
    void report(String yard, String from, String to, boolean summary) {
        assertThat(Differential.compare(SEEDS, POOL, Map.of(), d -> oldApi(d).report(yard, from, to, summary, "GRP1"),
                d -> newApi(d).report(yard, from, to, summary, "GRP1"))).isEmpty();
        assertThat(Differential.compare(SEEDS, POOL, CHANGES, d -> oldApi(d).report(yard, from, to, summary, "GRP1"),
                d -> newApi(d).report(yard, from, to, summary, "GRP1"))).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(value = {"HY|2026-11-01|2026-11-14|true"}, delimiter = '|')
    void reportWithoutTheWrites(String yard, String from, String to, boolean summary) {
        assertThat(Differential.compare(SEEDS, POOL, CHANGES, d -> oldApi(d).report(yard, from, to, summary, "GRP1", Set.of("VHYT32B", "VHYT32D")),
                d -> newApi(d).report(yard, from, to, summary, "GRP1", Set.of("VHYT32B", "VHYT32D")))).isEmpty();
    }
}
