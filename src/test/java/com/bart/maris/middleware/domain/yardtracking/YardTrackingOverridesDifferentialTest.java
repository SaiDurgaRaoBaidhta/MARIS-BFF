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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The Java rules of VHYT34I (make / break overrides) against the engine-run original, on randomized backends: Make/Break
 * Overrides. The window, train choice and Single Train Override are in {@link YardTrackingOverridesWindowDifferentialTest}.
 */
class YardTrackingOverridesDifferentialTest {
    static final int SEEDS = 40;
    static final List<String> POOL = Differential.literals("MrsYardTrackingQueries.RUIFunctions.egl", "VHYT34", "Y", "N", "MA", "MP", "BA", "BP",
            "201", "305", "05.00.00", "06.00.00", "13.00.00", "2026-11-15", "2026-11-16", "11-15-2026");

    static Map<String, Object> xd(int urc, int rows) {
        return Map.of("urc", urc, "urowcnt", rows);
    }

    static Map<String, Object> m(Object... kv) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) out.put((String) kv[i], kv[i + 1]);
        return out;
    }

    /** time rows: time, date */
    static List<Object> times(String... td) {
        List<Object> out = new ArrayList<>();
        for (int i = 0; i < td.length; i += 2) out.add(m("timeOfArrival", td[i], "dateArrivalWork", td[i + 1]));
        return out;
    }

    /**
     * a scripted yard. variant: E rows (0 none, 1 AM break + PM make cancelled, 2 all cancelled, 3 AM make + PM break),
     * K's code and J's codes vary with it too; {@code control} false leaves every XDCONTROL random (rc 0/4/100/8, failures)
     */
    static Map<String, Map<String, Map<String, Object>>> yard(int variant, boolean control) {
        Map<String, Map<String, Map<String, Object>>> f = new HashMap<>();
        String d1 = "2026-11-15", d2 = variant == 3 ? "2026-11-16" : d1;
        put(f, control, "VHYT34A", 1, "VHYT34A_DATA", m("currentDate", d1, "currentTime", variant % 2 == 0 ? "10.00.00" : "01.00.00", "timeRevEnd", "03.00.00", "yesterday", "2026-11-14"));
        put(f, control, "VHYT34B", 1, "VHYT34B_DATA", m("cntDayOfWeek", variant + 3 * (variant / 2)));
        put(f, control, "VHYT34C", 1, "VHYT34C_DATA", m("schedCd", variant == 1 ? "SAT" : "WK"));
        Map<String, Map<String, Object>> d = new HashMap<>();
        if (control) d.put("XDCONTROL", xd(0, 2));
        d.put("VHYT34D_CRIT", m("maCnt", 2, "baCnt", variant == 2 ? 0 : 2, "mpCnt", 3, "bpCnt", variant == 1 ? 0 : 2));
        d.put("VHYT34D_DATA", m("dataRow", times("05.00.00", d1, "06.00.00", d2)));
        d.put("VHYT34D_BA_DATA", m("dataRow", times("07.00.00", d1, "08.00.00", d1)));
        d.put("VHYT34D_MP_DATA", m("dataRow", times("23.00.00", d1, "01.00.00", d2, "13.00.00", d1)));
        d.put("VHYT34D_BP_DATA", m("dataRow", times("18.00.00", d1, "19.00.00", d1)));
        f.put("VHYT34D", d);
        List<Object> e = new ArrayList<>();
        if (variant == 1) { e.add(m("cancelAmBrkInd", "Y", "timeOfArrivalFr", "07.00.00", "timeOfArrivalTo", "08.00.00")); e.add(m("cancelPmMkInd", "Y")); }
        if (variant == 2) e.add(m("cancelAllInd", "Y", "cancelAmMkInd", "Y"));
        if (variant == 3) { e.add(m("cancelAmMkInd", "Y")); e.add(m("cancelPmBrkInd", "Y", "timeOfArrivalTo", "19.00.00")); e.add(m("cancelAllInd", "N")); }
        put(f, control, "VHYT34E", e.size(), "VHYT34E_DATA", m("dataRow", e));
        put(f, control, "VHYT34H", 2, "VHYT34H_DATA", m("dataRow", List.of(m("conNo", "201"), m("conNo", ""), m("conNo", "3051"))));
        String[] codes = {"  ", "BA", "MP", "BP"};
        put(f, control, "VHYT34J", 3, "VHYT34J_DATA", m("dataRow", List.of(
                m("timeOfArrival", "09.10.00", "dateArrivalWork", d1, "bldUpReductnCd", codes[variant], "conSize", 6),
                m("timeOfArrival", "17.20.00", "dateArrivalWork", d2, "bldUpReductnCd", codes[(variant + 1) % 4], "conSize", 4),
                m("timeOfArrival", "12.00.00", "dateArrivalWork", d2, "bldUpReductnCd", "MA", "conSize", 8))));
        put(f, control, "VHYT34K", 1, "VHYT34K_DATA", m("bldUpReductnCd", new String[] {"MA", "BP", "XX", "BA"}[variant]));
        put(f, control, "VHYT34L", variant == 1 ? 1 : 0, "VHYT34L_DATA", m("dataRow", List.of(m("cancelAmBrkInd", variant == 3 ? "Y" : "N", "cancelAllInd", variant == 1 ? "Y" : ""))));
        // variant 3: VHYT34L counts no rows, but VHYT34M's check reads VHYT34L_DATA's CANCEL-AM-BRK-IND "Y" (CANCELLED)
        put(f, control, "VHYT34M", variant >= 1 ? 1 : 0, "VHYT34M_DATA", m("cancelPmMkInd", variant == 2 ? "Y" : "", "schedPmBrkInd", variant == 1 ? "Y" : "", "schedAmMkInd", variant == 2 ? "Y" : ""));
        put(f, control, "VHYT34N", 2, "VHYT34N_DATA", m("dataRow", List.of(m("conNoFrom", "201", "timeOfArrivalFr", "09.10.00", "breakSched", "Y", "makeCancel", "N"),
                m("conNoFrom", "305", "timeOfArrivalFr", "17.20.00", "makeSched", "Y"))));
        if (control) for (String p : List.of("VHYT34F", "VHYT34G")) f.put(p, Map.of("XDCONTROL", xd(variant == 2 ? 4 : 0, 1)));
        return f;
    }

    static void put(Map<String, Map<String, Map<String, Object>>> f, boolean control, String program, int rows, String rec, Map<String, Object> values) {
        Map<String, Map<String, Object>> p = new HashMap<>();
        if (control) p.put("XDCONTROL", xd(0, rows));
        p.put(rec, values);
        f.put(program, p);
    }

    static EngineYardTrackingOverridesService oldApi(Differential d) {
        return new EngineYardTrackingOverridesService(d.legacy(), Parity.bundle(), d.clock, "T1");
    }

    static YardTrackingOverridesService newApi(Differential d) {
        return new YardTrackingOverridesService(d.legacy(), "T1");
    }

    static void same(int seeds, Map<String, Map<String, Map<String, Object>>> fixed, Function<Differential, Object> o, Function<Differential, Object> n) {
        assertThat(Differential.compare(seeds, POOL, fixed, o, n)).isEmpty();
    }

    /** every fixture: four scripted yards with fixed return codes, the same with random ones */
    static void all(int seeds, Function<Differential, Object> o, Function<Differential, Object> n) {
        same(seeds, Map.of(), o, n);
        for (int v = 0; v < 4; v++) {
            same(seeds / 4, yard(v, true), o, n);
            same(seeds / 8, yard(v, false), o, n);
        }
    }

    @ParameterizedTest
    @CsvSource(value = {
            "||allCancel",
            "||allReactivate",
            "11-20-2026||allReactivate amMakeReactivate",
            "||amMakeCancel amBreakCancel pmMakeCancel pmBreakCancel",
            "11-20-2026||allCancel amMakeCancel pmBreakCancel",
            "|amMakeFrom=05.00.00 amMakeTo=06.00.00|amMakeCancel amMakeReactivate",
            "|amMakeFrom=06.00.00 amMakeTo=05.00.00|amMakeCancel",
            "|amBreakFrom=08.00.00 amBreakTo=07.00.00|amBreakCancel",
            "|pmMakeFrom=23.00.00 pmMakeTo=01.00.00|pmMakeCancel pmMakeReactivate",
            "|pmMakeFrom=13.00.00 pmMakeTo=01.00.00|pmMakeReactivate",
            "|pmBreakFrom=19.00.00 pmBreakTo=18.00.00|pmBreakReactivate",
            "|pmBreakFrom=18.00.00 pmBreakTo=19.00.00 amBreakFrom=07.00.00 amBreakTo=08.00.00|amBreakReactivate pmBreakReactivate pmBreakCancel",
            "11-20-2026|amMakeTo=06.00.00|amBreakReactivate amMakeCancel",
            "|amMakeFrom=04.00.00|amMakeCancel",
            "|nope=1|amMakeCancel",
            "||bogus"}, delimiter = '|')
    void overrides(String date, String times, String boxes) {
        Map<String, String> t = new LinkedHashMap<>();
        if (times != null) for (String kv : times.split(" ")) t.put(kv.substring(0, kv.indexOf('=')), kv.substring(kv.indexOf('=') + 1));
        Map<String, Boolean> b = new LinkedHashMap<>();
        if (boxes != null) for (String x : boxes.split(" ")) b.put(x, true);
        all(SEEDS, d -> oldApi(d).overrides("HY", date, new EngineYardTrackingOverridesService.Overrides(t, b), "G1"),
                d -> newApi(d).overrides("HY", date, new YardTrackingOverridesService.Overrides(t, b), "G1"));
    }

}
