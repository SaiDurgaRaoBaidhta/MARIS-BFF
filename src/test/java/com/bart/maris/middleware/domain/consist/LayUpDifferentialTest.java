package com.bart.maris.middleware.domain.consist;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.engine.runtime.EngineException;
import com.bart.maris.middleware.support.Differential;
import com.bart.maris.middleware.support.Parity;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The Java rules of VHLT01I (lay up a train) against the engine-run original: fixed scenarios, then random backends. */
class LayUpDifferentialTest {
    static final List<String> POOL = Differential.literals("MRSVehicleConsist.RUIFunctions.egl", "VHLT01",
            "SRV", "CAR", "CON", "OUT", "SWP", "Y", "N", "GO", "NO GO", "USABLE", "ERROR", "C1", "C2", "D1", "L1", "B2", "HY", "CY", "RY",
            "T-10", "2026-11-14", "11-14-2026", "05:10:00", "03:00:00", "23:50:00");
    static final String GROUP = "GRP1";

    static Object old(Differential d, Function<EngineConsistLayUpService, Object> f) {
        try {
            return f.apply(new EngineConsistLayUpService(Parity.bundle(), d.legacy(), d.messages(), d.clock, "MARIS-UI"));
        } catch (EngineException e) {
            throw new IllegalStateException(e.getMessage());                   // the rules say so with IllegalStateException
        }
    }

    static Object neu(Differential d, Function<ConsistLayUpService, Object> f) {
        return f.apply(new ConsistLayUpService(d.legacy(), d.messages(), d.clock, "MARIS-UI"));
    }

    static Map<String, Object> ok(int rows) {
        return Map.of("urc", 0, "urowcnt", rows);
    }

    static Map<String, Object> car(String no, int order, String type, String stat, String prev) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("carNo", no);
        m.put("carOrder", order);
        m.put("carType", type);
        m.put("vehStat", stat);
        m.put("vehStatPrev", prev);
        m.put("conSize", 3);
        m.put("endCarHrs", 120);
        m.put("endCarMin", 50);
        m.put("midCarHrs", 30);
        m.put("midCarMin", 10);
        m.put("cumHrs", 5000);
        m.put("cumMin", 45);
        m.put("brkInHrs", 10);
        m.put("brkInHrsMax", 40);
        m.put("hrsToNextPm", 100);
        m.put("hrsFromLastPm", 20);
        m.put("hrsToNextPmMax", 120);
        m.put("warInd", order == 2 ? "Y" : "N");
        m.put("dateEndCarRev", order == 1 ? "2026-11-14" : "");
        m.put("timeEndCar", "08:20:00");
        m.put("homeYrd", "HY");
        return m;
    }

    /**
     * a train in service (VHLT009 status {@code stat}; the lay-up's second look {@code stat2}), its cars' states (VHLT021),
     * a pseudo train already somewhere or not (VHLT022), train / car incidents (VHLT014 / VHLT013 rows), and VHLT012's
     * answer (urc, ERROR-YARD-TRACK, POSITION-FULL)
     */
    static Map<String, Map<String, Map<String, Object>>> fixture(String stat, String stat2, String carStat, boolean pseudo, int trainIncd,
                                                                int carIncd, int urc12, String yardTrack, String full) {
        Map<String, Map<String, Map<String, Object>>> f = new LinkedHashMap<>();
        f.put("VHLT010", Map.of("XDCONTROL", ok(3), "VHLT010_DATA", Map.of("dataRow", List.of(Map.of("yrd", "CY"), Map.of("yrd", "HY"), Map.of("yrd", "RY")))));
        f.put("VHLT020", Map.of("XDCONTROL", ok(1), "VHLT020_DATA", Map.of("yrdTrkgYrd", "HY")));
        f.put("VHXREVC", Map.of("XDCONTROL", ok(1), "VHXREVC_DATA", Map.of("revenueDate", "11-14-2026", "timeRevStart", "03:00:00")));
        f.put("VHTR012", Map.of("XDCONTROL", ok(1), "VHTR012_DATA", Map.of("currentTime", "23:50:00")));
        f.put("VHLT011", Map.of("XDCONTROL", ok(2), "VHLT011_DATA", Map.of("dataRow", List.of(Map.of("yrdSubLoc", "T-10"), Map.of("yrdSubLoc", "T-11")))));
        Map<String, Object> con = Map.of("conStat", stat, "conSize", 3, "dashNo", 3, "dateInsrv", "11-14-2026", "timeInsrv", "05:10:00",
                "dateInsrvRev", "2026-11-14");
        f.put("VHLT009", Map.of("XDCONTROL", ok(1), "VHLT009_CRIT", Map.of("noRecordFound", stat.isEmpty() ? "Y" : "N"), "VHLT009_DATA", con));
        Map<String, Object> con2 = new LinkedHashMap<>(con);
        con2.put("conStat", stat2);
        f.put("VHLT009#2", Map.of("VHLT009_DATA", con2));
        f.put("VHLT021", Map.of("XDCONTROL", ok(3), "VHLT021_DATA", Map.of("dataRow", List.of(Map.of("vehStat", "GO"), Map.of("vehStat", carStat),
                Map.of("vehStat", "GO")))));
        f.put("VHLT022", Map.of("XDCONTROL", ok(pseudo ? 1 : 0), "VHLT022_DATA", pseudo ? Map.of("conNo", "201", "yrdTrkgYrd", "CY", "yrdSubLoc", "T-4")
                : Map.of("conNo", "")));
        f.put("VHLT014", Map.of("XDCONTROL", ok(trainIncd)));
        f.put("VHLT015", Map.of("XDCONTROL", ok(3), "VHLT015_CRIT", Map.of("histCount", 2), "VHLT015_DATA", Map.of(
                "dataRow", List.of(car("1101", 1, "C1", "GO", "GO"), car("1102", 2, "B2", "USABLE", "GO"), car("1103", 3, "C2", "ERROR", "NO GO")),
                "dataRowSrv", List.of(Map.of("carOrderSrv", 1, "carNoSrv", "1101", "dateRevSrv", "11-13-2026", "currCarHrsSrv", 7, "currCarMinSrv", 40),
                        Map.of("carOrderSrv", 3, "carNoSrv", "1103", "dateRevSrv", "11-12-2026", "histEndCarHrsSrv", 3)))));
        f.put("VHLT013", Map.of("XDCONTROL", ok(carIncd), "VHLT013_DATA", Map.of("dataRow", List.of(Map.of("carNo", "1102")))));
        f.put("VHLT016", Map.of("XDCONTROL", ok(1), "VHLT016_DATA", Map.of("incdNo", "I0001", "incdType", "CAR", "sympCd", "S1")));
        f.put("VHLT017", Map.of("XDCONTROL", ok(1)));
        f.put("VHLT019", Map.of("XDCONTROL", ok(1), "VHLT019_DATA", Map.of("incdType", "DVS", "incdCountX", 1)));
        f.put("VHLT018", Map.of("XDCONTROL", ok(1)));
        f.put("VHLT012", Map.of("XDCONTROL", Map.of("urc", urc12, "urowcnt", 1), "VHLT012_CRIT",
                Map.of("errorYardTrack", yardTrack, "positionFull", full, "maxRows", 6, "maxPosn", 8, "currLoc", "HY", "yrdSubLoc", "T-10")));
        f.put("VHLT01A", Map.of("XDCONTROL", ok(1)));
        return f;
    }

    static final Map<String, Map<String, Map<String, Object>>> GOOD = fixture("SRV", "SRV", "GO", false, 0, 0, 0, "N", "N");

    static void same(int seeds, Map<String, Map<String, Map<String, Object>>> f, Function<EngineConsistLayUpService, Object> o,
                     Function<ConsistLayUpService, Object> n) {
        assertThat(Differential.compare(seeds, POOL, f, d -> old(d, o), d -> neu(d, n))).isEmpty();
    }

    @Test
    void openingAndTracks() {
        same(2, GOOD, s -> s.options(GROUP), s -> s.options(GROUP));
        same(2, GOOD, s -> s.tracks(GROUP, "HY"), s -> s.tracks(GROUP, "HY"));
        same(4, Map.of(), s -> s.options(GROUP), s -> s.options(GROUP));        // random backends, VHLT010 failing too
    }

    /** the train check: in service, a NO GO car, already a pseudo train, out of service, car / train incident, not found */
    @ParameterizedTest
    @ValueSource(strings = {"SRV|GO|N", "SRV|NO GO|N", "SRV|USABLE|N", "SRV|GO|Y", "OUT|GO|N", "SWP|GO|N", "CAR|GO|N", "CON|GO|N", "|GO|N",
            "XYZ|GO|N"})
    void train(String spec) {
        String[] p = spec.split("\\|", -1);
        same(2, fixture(p[0], p[0], p[1], p[2].equals("Y"), 0, 0, 0, "N", "N"), s -> s.train(GROUP, "201"), s -> s.train(GROUP, "201"));
    }

    /** yard|track|time|fixture: laid up, blank track / yard, bad time, time before in service, the update refused or failing */
    @ParameterizedTest
    @ValueSource(strings = {"HY|T-10|2350|good", "HY|T-10|23:50|good", "HY|T-10||good", "HY||2350|good", "|T-10|2350|good", "HY|T-10|AB:CD|good",
            "HY|T-10|0400|good", "HY|T-10|235|good", "HY|T-10|01.15.00|good", "HY|T-10|2350|full", "HY|T-10|2350|yard",
            "HY|T-10|2350|urc8", "HY|T-10|2350|trouble", "HY|T-10|2350|trainIncd", "HY|T-10|2350|carIncd", "HY|T-10|2350|notInService"})
    void layUp(String spec) {
        String[] p = spec.split("\\|", -1);
        var f = switch (p[3]) {
            case "full" -> fixture("SRV", "SRV", "GO", false, 0, 0, 0, "N", "Y");
            case "yard" -> fixture("SRV", "SRV", "GO", false, 0, 0, 0, "Y", "N");
            case "urc8" -> fixture("SRV", "SRV", "GO", false, 0, 0, 8, "N", "N");
            case "trouble" -> fixture("SRV", "CAR", "GO", false, 0, 0, 0, "N", "N");
            case "trainIncd" -> fixture("SRV", "SRV", "GO", false, 2, 0, 0, "N", "N");
            case "carIncd" -> fixture("SRV", "SRV", "GO", false, 0, 1, 0, "N", "N");
            case "notInService" -> fixture("SRV", "OUT", "GO", false, 0, 0, 0, "N", "N");
            default -> GOOD;
        };
        String time = p[2].isEmpty() ? null : p[2];
        same(p[3].equals("carIncd") ? 1 : 2, f, s -> s.layUp(GROUP, p[0], p[1], "201", time), s -> s.layUp(GROUP, p[0], p[1], "201", time));
    }

    /** the lay-up on random backends (the train found in service, so the update is reached; no car incidents: endless) */
    @Test
    void layUpRandom() {
        Map<String, Map<String, Map<String, Object>>> f = new LinkedHashMap<>();
        f.put("VHLT009", Map.of("VHLT009_CRIT", Map.of("noRecordFound", "N"), "VHLT009_DATA", Map.of("conStat", "SRV", "timeInsrv", "05:10:00")));
        f.put("VHLT021", Map.of("VHLT021_DATA", Map.of("dataRow", List.of())));
        f.put("VHLT022", Map.of("VHLT022_DATA", Map.of("conNo", "")));
        f.put("VHLT013", Map.of("XDCONTROL", ok(0)));
        same(20, f, s -> s.layUp(GROUP, "HY", "T-10", "201", "2350"), s -> s.layUp(GROUP, "HY", "T-10", "201", "2350"));
    }
}
