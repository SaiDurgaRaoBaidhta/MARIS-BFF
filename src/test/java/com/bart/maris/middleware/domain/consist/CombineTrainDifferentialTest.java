package com.bart.maris.middleware.domain.consist;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.support.Differential;
import com.bart.maris.middleware.support.Parity;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The Java rules of VHCM01I (combine trains) against the engine-run original, on fixed and randomized backends. */
class CombineTrainDifferentialTest {
    static final int SEEDS = 2;
    static final List<String> POOL = Differential.literals("MRSVehicleConsist.RUIFunctions.egl", "VHCM01",
            "SRV", "CAR", "CON", "OUT", "SWP", "Y", "N", "GO", "NO GO", "USABLE", "ERROR", "A1", "A2", "B1", "B2", "C1", "C2", "D1",
            "L1", "HY", "RY", "DY", "pbtCombineTrain", "2026-11-14", "10.30.00", "101", "202");

    static EngineConsistMaintenanceService oldApi(Differential d) {
        return new EngineConsistMaintenanceService(screens(d));
    }

    static ConsistMaintenanceService newApi(Differential d) {
        return new ConsistMaintenanceService(d.messages(), d.legacy(), d.clock, "MARIS-UI");
    }

    static ConsistRuleScreens screens(Differential d) {
        return new ConsistRuleScreens(Parity.bundle(), d.legacy(), d.messages(), d.clock, "MARIS-UI");
    }

    /** VHCM013's answer: {@code size} cars numbered from {@code base} + 1, of the types given (cycled), and their service history */
    private static Map<String, Map<String, Object>> cars(int size, int base, String types, String incident) {
        String[] t = types.split(",");
        String[] orient = {">", "<", ")", "("};
        List<Object> rows = new ArrayList<>(), srv = new ArrayList<>();
        for (int k = 1; k <= size; k++) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("carNo", Integer.toString(base + k));
            row.put("conNo", Integer.toString(base / 10));
            row.put("conSize", size);
            row.put("carOrder", k);
            row.put("carType", t[(k - 1) % t.length]);
            row.put("currLoc", "HY");
            row.put("vehStat", k % 3 == 0 ? "NO GO" : "GO");
            row.put("vehStatPrev", "GO");
            row.put("homeYrd", "HY");
            row.put("endCarHrs", 10 * k);
            row.put("endCarMin", 7 * k);
            row.put("midCarHrs", 3 * k);
            row.put("midCarMin", 50);
            row.put("cumHrs", 1000 + k);
            row.put("cumMin", 45);
            row.put("brkInHrs", k % 2 == 0 ? 5 : 100);
            row.put("brkInHrsMax", 50);
            row.put("hrsToNextPm", 200);
            row.put("hrsFromLastPm", 300);
            row.put("hrsToNextPmMax", 500);
            row.put("warInd", k % 2 == 0 ? "Y" : "N");
            row.put("dateEndCarRev", k == 2 ? "2026-11-13" : "");
            row.put("timeEndCar", k == 2 ? "09.10.00" : "");
            row.put("whereIsCar", "SRV");
            row.put("atoPresentInd", "Y");
            row.put("trainIncdInd", incident);
            rows.add(row);
            Map<String, Object> h = new LinkedHashMap<>();
            h.put("carNoSrv", Integer.toString(base + k));
            h.put("carOrderSrv", k);
            h.put("carTypeSrv", t[(k - 1) % t.length]);
            h.put("histEndCarHrsSrv", 4 * k);
            h.put("histEndCarMinSrv", 40);
            h.put("histMidCarHrsSrv", 2 * k);
            h.put("histMidCarMinSrv", 15);
            h.put("cumHrsPrevSrv", 900 + k);
            h.put("cumMinPrevSrv", 30);
            h.put("currCarHrsSrv", 20 + k);
            h.put("currCarMinSrv", 55);
            h.put("dateRevSrv", "11-13-2026");
            h.put("vagenOrientation", orient[(k - 1) % 4]);
            h.put("lftOrientationCd", ">");
            h.put("rgtOrientationCd", "<");
            srv.add(h);
        }
        return Map.of("XDCONTROL", Map.of("urc", 0, "urowcnt", size), "VHCM013_CRIT", Map.of("histCount", size),
                "VHCM013_DATA", Map.of("dataRow", rows, "dataRowSrv", srv));
    }

    private static Map<String, Map<String, Object>> consist(String found, String stat, int size) {
        return Map.of("XDCONTROL", Map.of("urc", 0), "VHCM011_CRIT", Map.of("noRecordFound", found),
                "VHCM011_DATA", Map.of("conStat", stat, "conSize", size, "dashNo", 2, "maxDashNo", 3, "dateInsrv", "2026-11-14",
                        "timeInsrv", "10.30.00", "dateInsrvRev", "2026-11-14"));
    }

    private static Map<String, Map<String, Object>> reread(int size, int base, boolean same) {
        List<Object> rows = new ArrayList<>();
        for (int k = 1; k <= 10; k++) rows.add(Map.of("carNo", k <= size ? Integer.toString(base + k + (same || k != 1 ? 0 : 50)) : ""));
        return Map.of("XDCONTROL", Map.of("urc", 0), "VHCM018_CRIT", Map.of("noRecordFound", "N"), "VHCM018_DATA", Map.of("conStat", "SRV", "carData", rows));
    }

    /**
     * the combine train 101 ({@code sizeL} cars 1101.., status {@code statL}, found or not) and the train 202 ({@code sizeR}
     * cars 1201.., status {@code statR}; a yard train (VHCM014) when not in service), the incident look-up's rows, whether
     * VHCM018 reads the same cars again, VHCM015's URC and the group's access to Combine
     */
    static Map<String, Map<String, Map<String, Object>>> fixture(int sizeL, String statL, String foundL, int sizeR, String statR, String types,
                                                                int incidents, boolean same, int urc15, String access) {
        Map<String, Map<String, Map<String, Object>>> f = new LinkedHashMap<>();
        f.put("VHCM011", consist("N", statL, sizeL));
        f.put("VHCM011#1", consist(foundL, statL, sizeL));
        f.put("VHCM011#2", consist("N", statR, sizeR));
        f.put("VHCM012", Map.of("XDCONTROL", Map.of("urc", 0, "urowcnt", incidents)));
        f.put("VHCM013#1", cars(sizeL, 1100, types, "N"));
        f.put("VHCM013#2", cars(sizeR, 1200, types, "N"));
        List<Object> yard = new ArrayList<>();
        for (int k = 1; k <= sizeR; k++) {
            yard.add(Map.of("carNo", Integer.toString(1200 + k), "carType", k == 1 ? "C1" : "B2", "vehStat", "GO", "atoPresentInd", "Y",
                    "trainIncdInd", "N", "vagenOrientation", ">", "lftOrientationCd", ">", "rgtOrientationCd", "<", "cumHrs", 77, "conNo", "202"));
        }
        f.put("VHCM014", Map.of("XDCONTROL", Map.of("urc", 0, "urowcnt", sizeR), "VHCM014_CRIT", Map.of("mtReverseInd", "N"),
                "VHCM014_DATA", Map.of("dataRow", yard)));
        f.put("VHCM018#1", reread(sizeL, 1100, true));
        f.put("VHCM018#2", reread(sizeR, 1200, same));
        f.put("VHCM016", Map.of("XDCONTROL", Map.of("urc", 0), "VHCM016_CRIT", Map.of("distinctConNo", "202")));
        f.put("VHCM017", Map.of("XDCONTROL", Map.of("urc", 0, "urowcnt", 3), "VHCM017_CRIT", Map.of("yrdIdx", 3),
                "VHCM017_DATA", Map.of("dataRow", List.of(Map.of("combLoc", "RY"), Map.of("combLoc", "HY"), Map.of("combLoc", "DY")))));
        f.put("VHCM015", Map.of("XDCONTROL", Map.of("urc", urc15), "VHCM015_CRIT", Map.of("errorYardTrack", "N")));
        f.put("VH01A02", Map.of("XDCONTROL", Map.of("urc", 0), "VH01A02_DATA", Map.of("userGroupAccess",
                List.of(Map.of("partName", "pbtCombineTrain", "accessAllow", access)))));
        f.put("VHXREVC", Map.of("XDCONTROL", Map.of("urc", 0), "VHXREVC_DATA", Map.of("revenueDate", "11-14-2026", "timeRevStart", "02.30.00")));
        f.put("VHMT016", Map.of("XDCONTROL", Map.of("urc", 0)));
        return f;
    }

    static final Map<String, Map<String, Map<String, Map<String, Object>>>> FIXTURES = new LinkedHashMap<>();
    static {
        String good = "C1,B2,B2,C2";
        FIXTURES.put("ok", fixture(4, "SRV", "N", 4, "SRV", good, 0, true, 0, "Y"));
        FIXTURES.put("okCar", fixture(3, "CAR", "N", 5, "CAR", "C1,B2,D1", 0, true, 0, "Y"));
        FIXTURES.put("notFound", fixture(4, "SRV", "Y", 4, "SRV", good, 0, true, 0, "Y"));
        FIXTURES.put("conStat", fixture(4, "CON", "N", 4, "SRV", good, 0, true, 0, "Y"));
        FIXTURES.put("outStat", fixture(4, "OUT", "N", 4, "SRV", good, 0, true, 0, "Y"));
        FIXTURES.put("yardTrain", fixture(4, "SRV", "N", 3, "OUT", good, 0, true, 0, "Y"));
        FIXTURES.put("incident", fixture(4, "SRV", "N", 4, "SRV", good, 2, true, 0, "Y"));
        FIXTURES.put("tooLong", fixture(6, "SRV", "N", 6, "SRV", good, 0, true, 0, "Y"));
        FIXTURES.put("midA1", fixture(3, "SRV", "N", 3, "SRV", "C1,A1,C2", 0, true, 0, "Y"));
        FIXTURES.put("changed", fixture(4, "SRV", "N", 4, "SRV", good, 0, false, 0, "Y"));
        FIXTURES.put("urc8", fixture(4, "SRV", "N", 4, "SRV", good, 0, true, 8, "Y"));
        FIXTURES.put("noAccess", fixture(4, "SRV", "N", 4, "SRV", good, 0, true, 0, "N"));
    }

    static void compare(int seeds, Map<String, Map<String, Map<String, Object>>> fixed, Function<Differential, Object> oldSide,
                        Function<Differential, Object> newSide) {
        assertThat(Differential.compare(seeds, POOL, fixed, oldSide, newSide)).isEmpty();
    }

    /** fixture|combine train|train|before-after|new train|time|location */
    @ParameterizedTest
    @ValueSource(strings = {
            "ok|101|202|A|101|1630|HY", "ok|101|202|b|202|16:45|RY", "ok|101|202|B|303|1630|HY", "okCar|101|202|a|101|16.45.10|DY",
            "notFound|101|202|A|101|1630|HY", "ok|AB|202|A|101|1630|HY", "ok|9|202|A|101|1630|HY", "ok|101|101|A|101|1630|HY",
            "conStat|101|202|A|101|1630|HY", "outStat|101|202|A|101|1630|HY", "yardTrain|101|202|A|101|1630|HY",
            "yardTrain|101|202|B|202|1630|HY", "incident|101|202|A|101|1630|HY", "ok|101|202|X|101|1630|HY",
            "tooLong|101|202|A|101|1630|HY", "midA1|101|202|A|101|1630|HY", "ok|101|202|A|101|0915|HY", "ok|101|202|A|101|25AB|HY",
            "ok|101|202|A|101||HY", "ok|101|202|A|101|1630|ZZ", "ok|101|202|A|101|1630|", "changed|101|202|A|101|1630|HY",
            "urc8|101|202|A|101|1630|HY", "noAccess|101|202|A|101|1630|HY"})
    void fixed(String spec) {
        String[] p = spec.split("\\|", -1);
        var fx = FIXTURES.get(p[0]);
        compare(SEEDS, fx, d -> oldApi(d).combineList("GRP1", p[1], p[2], p[3]), d -> newApi(d).combineList("GRP1", p[1], p[2], p[3]));
        compare(SEEDS, fx, d -> oldApi(d).combine("GRP1", p[1], p[2], p[3], p[4], p[5], p[6], null),
                d -> newApi(d).combine("GRP1", p[1], p[2], p[3], p[4], p[5], p[6], null));
    }

    /** about 20 seeds each: a good backend with random gaps (and SVCFAIL), and a fully random one */
    @Test
    void random() {
        for (String ba : new String[]{"A", "B"}) {
            compare(20, FIXTURES.get("ok"), d -> oldApi(d).combine("LONGGROUP99", "101", "202", ba, "101", "1630", "HY", null),
                    d -> newApi(d).combine("LONGGROUP99", "101", "202", ba, "101", "1630", "HY", null));
        }
        compare(20, Map.of(), d -> oldApi(d).combine("GRP1", "101", "202", "A", "101", "1630", "HY", null),
                d -> newApi(d).combine("GRP1", "101", "202", "A", "101", "1630", "HY", null));
    }
}
