package com.bart.maris.middleware.domain.consist;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.domain.consist.ConsistReconfigureService.Steps;
import com.bart.maris.middleware.engine.runtime.EngineException;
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

/** The Java rules of VHTR01I (reconfigure a train) against the engine-run original: fixed scenarios, then random backends. */
class ReconfigureDifferentialTest {
    static final List<String> POOL = Differential.literals("MRSVehicleConsist.RUIFunctions.egl", "VHTR01",
            "SRV", "CAR", "CON", "OUT", "SWP", "Y", "N", "GO", "NO GO", "USABLE", "C1", "C2", "D1", "L1", "B2", "HY", "CY",
            "T-10", "2026-11-14", "11-14-2026", "05:10:00", "03:00:00", "23:50:00", "{", "<", "v", "(", ">", "201", "950");
    static final String GROUP = "GRP1";
    static final List<String> CARS = List.of("1101", "1102", "1103", "1104", "1105", "1106");

    static Object old(Differential d, Function<EngineConsistReconfigureService, Object> f) {
        try {
            return f.apply(new EngineConsistReconfigureService(Parity.bundle(), d.legacy(), d.messages(), d.clock, "MARIS-UI"));
        } catch (EngineException e) {
            throw new IllegalStateException(e.getMessage());                   // the rules say so with IllegalStateException
        }
    }

    static Object neu(Differential d, Function<ConsistReconfigureService, Object> f) {
        return f.apply(new ConsistReconfigureService(d.legacy(), d.messages(), d.clock, "MARIS-UI"));
    }

    static Map<String, Object> ok(int rows) {
        return Map.of("urc", 0, "urowcnt", rows);
    }

    static Map<String, Object> lt15car(String no, int order, String type) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("carNo", no);
        m.put("carOrder", order);
        m.put("carType", type);
        m.put("vehStat", "GO");
        m.put("vehStatPrev", "GO");
        m.put("conSize", CARS.size());
        m.put("endCarHrs", 120);
        m.put("endCarMin", 50);
        m.put("cumHrs", 5000);
        m.put("hrsToNextPm", 100);
        m.put("warInd", order == 2 ? "Y" : "N");
        m.put("dateEndCarRev", order == 1 ? "2026-11-14" : "");
        m.put("timeEndCar", "08:20:00");
        m.put("homeYrd", "HY");
        return m;
    }

    /**
     * a six-car train (VHTR011, status {@code stat}; "" = not found), the cars either side of a split (VHSC2A1 types
     * {@code left}/{@code right}), a pseudo train of {@code pseudoCars} cars in yard {@code pseudoYard} (VHTR014; 0 = none),
     * the second car's state for VHTR015, and VHTR016's answer (urc, ERROR-YARD-TRACK, POSITION-FULL)
     */
    static Map<String, Map<String, Map<String, Object>>> fixture(String stat, String left, String right, int pseudoCars, String pseudoYard,
                                                                String car2, int urc16, String yardTrack, String full) {
        Map<String, Map<String, Map<String, Object>>> f = new LinkedHashMap<>();
        f.put("VHLT010", Map.of("XDCONTROL", ok(2), "VHLT010_DATA", Map.of("dataRow", List.of(Map.of("yrd", "CY"), Map.of("yrd", "HY")))));
        f.put("VHXREVC", Map.of("XDCONTROL", ok(1), "VHXREVC_DATA", Map.of("revenueDate", "11-14-2026", "timeRevStart", "03:00:00")));
        f.put("VHTR012", Map.of("XDCONTROL", ok(1), "VHTR012_DATA", Map.of("currentTime", "23:50:00")));
        f.put("VHLT011", Map.of("XDCONTROL", ok(2), "VHLT011_DATA", Map.of("dataRow", List.of(Map.of("yrdSubLoc", "T-10"), Map.of("yrdSubLoc", "T-11")))));
        List<Map<String, Object>> rows = new ArrayList<>();
        String[] orient = {"<", "{", " ", "v", "(", ">"};
        for (int i = 0; i < CARS.size(); i++) {
            rows.add(Map.ofEntries(Map.entry("conStat", stat), Map.entry("dashNo", 3), Map.entry("dateInsrv", "2026-11-14"),
                    Map.entry("timeInsrv", "05:10:00"), Map.entry("dateInsrvRev", "2026-11-14"), Map.entry("conSize", CARS.size()),
                    Map.entry("carNo", CARS.get(i)), Map.entry("carOrder", i + 1), Map.entry("carType", i == 0 || i == 5 ? "C1" : "B2"),
                    Map.entry("whereIsCar", "SRV"), Map.entry("currLoc", "HY"), Map.entry("vagenOrientation", orient[i]), Map.entry("vehStat", "GO")));
        }
        f.put("VHTR011", Map.of("XDCONTROL", ok(CARS.size()), "VHTR011_CRIT", Map.of("noRecordFound", stat.isEmpty() ? "Y" : "N"),
                "VHTR011_DATA", Map.of("dataRow", rows)));
        f.put("VHTS2A3", Map.of("XDCONTROL", ok(3), "VHTS2A3_DATA", Map.of("dataRow", List.of(
                Map.of("lftOrientationCd", "<", "rgtOrientationCd", ">"), Map.of("lftOrientationCd", "{", "rgtOrientationCd", "}"),
                Map.of("lftOrientationCd", "v", "rgtOrientationCd", "^"), Map.of("lftOrientationCd", "(", "rgtOrientationCd", ">")))));
        f.put("VHSC2A1", Map.of("XDCONTROL", ok(2), "VHSC2A1_DATA", Map.of("dataRow", List.of(Map.of("carType", left), Map.of("carType", right)))));
        f.put("VHTR013", Map.of("XDCONTROL", Map.of("urc", 100, "urowcnt", 0)));
        List<Map<String, Object>> ps = new ArrayList<>();
        for (int i = 0; i < pseudoCars; i++) {
            ps.add(Map.of("conNo", "950", "carNo", "12" + (i + 10), "posnNo", i + 1, "vagenOrientation", i == 0 ? "<" : ">", "yrdTrkgYrd", pseudoYard,
                    "yrdSubLoc", "T-4", "conSize", pseudoCars));
        }
        f.put("VHTR014", Map.of("XDCONTROL", ok(pseudoCars), "VHTR014_CRIT", Map.of("noRecordFound", pseudoCars == 0 ? "Y" : "N"),
                "VHTR014_DATA", Map.of("dataRow", ps)));
        f.put("VHTR015", Map.of("XDCONTROL", ok(1), "VHTR015_DATA", Map.of("carNo1VehStat", "GO", "carNo2VehStat", car2)));
        f.put("VHLT014", Map.of("XDCONTROL", ok(0)));
        List<Map<String, Object>> lt15 = new ArrayList<>();
        for (int i = 0; i < CARS.size(); i++) lt15.add(lt15car(CARS.get(i), i + 1, i == 0 || i == 5 ? "C1" : "B2"));
        f.put("VHLT015", Map.of("XDCONTROL", ok(CARS.size()), "VHLT015_CRIT", Map.of("histCount", 1), "VHLT015_DATA", Map.of("dataRow", lt15,
                "dataRowSrv", List.of(Map.of("carOrderSrv", 1, "carNoSrv", "1101", "dateRevSrv", "11-13-2026", "currCarHrsSrv", 7)))));
        f.put("VHLT013", Map.of("XDCONTROL", ok(0)));
        f.put("VHLT016", Map.of("XDCONTROL", ok(1), "VHLT016_DATA", Map.of("incdNo", "I0001", "incdType", "CAR", "sympCd", "S1")));
        f.put("VHLT017", Map.of("XDCONTROL", ok(1)));
        f.put("VHLT018", Map.of("XDCONTROL", ok(1)));
        f.put("VHLT019", Map.of("XDCONTROL", ok(1), "VHLT019_DATA", Map.of("incdType", "DVS", "incdCountX", 1)));
        f.put("VHTR016", Map.of("XDCONTROL", Map.of("urc", urc16, "urowcnt", 1), "VHTR016_CRIT",
                Map.of("errorYardTrack", yardTrack, "positionFull", full, "maxRows", 6, "maxPosn", 8, "currLoc", "HY", "yrdSubLoc", "T-10")));
        f.put("VHTR01A", Map.of("XDCONTROL", ok(1)));
        return f;
    }

    static final Map<String, Map<String, Map<String, Object>>> GOOD = fixture("SRV", "C1", "C2", 2, "", "GO", 0, "N", "N");

    static void same(int seeds, Map<String, Map<String, Map<String, Object>>> f, Function<EngineConsistReconfigureService, Object> o,
                     Function<ConsistReconfigureService, Object> n) {
        assertThat(Differential.compare(seeds, POOL, f, d -> old(d, o), d -> neu(d, n))).isEmpty();
    }

    /** the same steps for the oracle */
    static EngineConsistReconfigureService.Steps o(Steps s) {
        return new EngineConsistReconfigureService.Steps(s.action(), s.consist(), s.leftConsist(), s.rightConsist(), s.pseudo(), s.splits());
    }

    static Steps reduce(String consist, Integer... splits) {
        return new Steps(2, consist, null, null, null, List.of(splits));
    }

    static Steps build(String left, String right, String pseudo) {
        return new Steps(1, "201", left, right, pseudo, List.of());
    }

    @Test
    void openingAndTracks() {
        same(2, GOOD, s -> s.options(GROUP), s -> s.options(GROUP));
        same(2, GOOD, s -> s.tracks(GROUP, "HY"), s -> s.tracks(GROUP, "HY"));
        same(4, Map.of(), s -> s.options(GROUP), s -> s.options(GROUP));        // random backends, VHLT010 failing too
    }

    /** the train typed: in service, car / train incident, out of service, swapped, not found, odd status, not a number */
    @ParameterizedTest
    @ValueSource(strings = {"SRV|201", "CAR|201", "CON|201", "OUT|201", "SWP|201", "|201", "XYZ|201", "SRV|abc", "SRV|50"})
    void train(String spec) {
        String[] p = spec.split("\\|", -1);
        same(2, fixture(p[0], "C1", "C2", 2, "", "GO", 0, "N", "N"), s -> s.state(GROUP, o(reduce(p[1]))), s -> s.state(GROUP, reduce(p[1])));
    }

    /** Service Reduction: split buttons (4 runs -MOVE-LR), cars of other kinds, too short, several presses */
    @ParameterizedTest
    @ValueSource(strings = {"3|C1|C2", "4|C1|C1", "5|D1|D1", "6|L1|L1", "7|C1|C2", "9|C1|C2", "3|B2|C2", "5|D1|L1", "3,5|C1|C2", "5,3|C2|C1"})
    void split(String spec) {
        String[] p = spec.split("\\|", -1);
        Integer[] pos = java.util.Arrays.stream(p[0].split(",")).map(Integer::valueOf).toArray(Integer[]::new);
        same(2, fixture("SRV", p[1], p[2], 2, "", "GO", 0, "N", "N"), s -> s.state(GROUP, o(reduce("201", pos))),
                s -> s.state(GROUP, reduce("201", pos)));
    }

    /** Build-Up: left|right|pseudo cars|pseudo yard: joined, swapped sides, not found, other yard, too long, blank, same, neither */
    @ParameterizedTest
    @ValueSource(strings = {"201|950|2|", "950|201|3|", "201|950|0|", "201|950|2|CY", "201|950|5|", "201||2|", "201|201|2|", "950|951|2|",
            "|950|2|", "201|abc|2|", "201|950|2||3", "201|950|2||4", "201|950|2||5", "950|201|2||7", "201|950|2||9"})
    void buildUp(String spec) {
        String[] p = spec.split("\\|", -1);
        Steps st = p.length > 4 ? new Steps(1, "201", p[0], p[1], null, List.of(Integer.valueOf(p[4]))) : build(p[0], p[1], null);
        same(3, fixture("SRV", "C1", "C2", Integer.parseInt(p[2]), p[3], "GO", 0, "N", "N"), s -> s.state(GROUP, o(st)),
                s -> s.state(GROUP, st));
    }

    /**
     * Service Reduction with the left / right consist boxes filled (the service never fills them for a split, so -BLANK-CA1
     * is driven here on the screen itself): pos|left|right, both, left only, right only
     */
    @ParameterizedTest
    @ValueSource(strings = {"3|201|950", "4|201|950", "5|201|950", "6|201|950", "7|201|950", "8|201|950", "9|201|950", "3|201|",
            "6|201|", "9|201|", "3||950", "6||950", "9||950", "5|201|201"})
    void splitBoxes(String spec) {
        String[] p = spec.split("\\|", -1);
        int pos = Integer.parseInt(p[0]);
        var f = fixture("SRV", "C1", "C2", 2, "", "GO", 0, "N", "N");
        assertThat(Differential.compare(3, POOL, f, d -> {
            ConsistScreenLogic s = new ConsistScreenLogic(Parity.bundle(), "VHTR01I", d.legacy(), d.clock);
            try {
                s.store("VH01A01_DATA", "USER-GROUP", GROUP);
                s.store("VH01A01_DATA", "TERM-ID", "MARIS-UI");
                s.run("VHTR01IS-INIT");
                s.store("VHTR01IW", "SERVICE-ACTION-IDX", 2);
                s.run("VHTR01IS-SRV-ACT");
                s.run("VHTR01IS-CLEAR");
                s.store("VHTR01IW", "CON-NO", "201");
                s.store("VHTR01IW", "CON-NO-X", "201");
                s.run("VHTR01IS-VALID-CON");
                for (String side : List.of("LEFT", "RIGHT")) {
                    String v = side.equals("LEFT") ? p[1] : p[2];
                    s.store("VHTR01IW", side + "-CON-NO", v);
                    s.store("VHTR01IW", side + "-CON-NO-X", v);
                }
                s.run("VHTR01IS-RIGHT-CON");
                s.store("VHTR01W-MSG-SC", "CAR-POS", pos);
                s.run(pos == 4 ? "VHTR01IS-MOVE-LR" : "VHTR01IS-MV-RIGHT");
            } catch (EngineException e) {
                throw new IllegalStateException(e.getMessage());
            }
            List<String> left = new ArrayList<>(), right = new ArrayList<>();
            for (int k = 1; k <= 10; k++) left.add(s.text("VHTR01IW-LEFT-CON", "CAR-NO-" + k));
            for (int k = 1; k <= 10; k++) right.add(s.text("VHTR01IW-RIGHT-CON", "CAR-NO-" + k));
            return List.of(s.text("VHTR01IW-LEFT-CON", "LEFT-CON-NO"), left, s.text("VHTR01IW-RIGHT-CON", "RIGHT-CON-NO"), right,
                    EngineConsistLayUpService.shown(s, "VHTR01IW-TIME-MSG|MSG-1", "VHTR01IW-CON-MSG|CON-MSG-1", "VHTR01W-MSG-SC|MSG"),
                    EngineConsistLayUpService.enabled(s, "VHTR01IW-TRIGGER", "ENABLE-RECONFIG", "DISABLE-RECONFIG", false),
                    s.text("XXMESSAGE", "UMSGCODE"));
        }, d -> {
            var r = new com.bart.maris.rules.consist.ReconfigureRules(new com.bart.maris.rules.consist.Calls(
                    new com.bart.maris.middleware.domain.common.LegacyBackend(d.legacy())), d.clock);
            r.open(GROUP, "MARIS-UI");
            r.typeConsist("201");
            r.typeLeftRight(p[1], p[2]);
            r.split(pos, pos == 4);
            return List.of(r.leftConsist(), r.leftCars(), r.rightConsist(), r.rightCars(), r.message(), r.reconfigureEnabled(), r.failureCode());
        })).isEmpty();
    }

    /** kind|time|track|fixture|confirmed: asked, done, blank track, bad time, a NO GO car, the update refused or failing */
    @ParameterizedTest
    @ValueSource(strings = {"reduce|2350|T-10|good|N", "reduce|2350|T-10|good|Y", "build|2350|T-10|good|N", "build|2350|T-10|good|Y",
            "reduce|2350||good|Y", "reduce|AB:CD|T-10|good|Y", "reduce|0400|T-10|good|Y", "reduce||T-10|good|Y", "reduce|2350|T-10|nogo|Y",
            "reduce|2350|T-10|full|Y", "reduce|2350|T-10|yard|Y", "reduce|2350|T-10|urc8|Y", "reduce|2350|T-10|carIncident|Y",
            "build|2350|T-10|usable|Y", "reduce2|2350|T-10|good|Y", "buildSplit|2350|T-10|good|Y", "buildSplit|2350|T-10|nogo|Y"})
    void reconfigure(String spec) {
        String[] p = spec.split("\\|", -1);
        var f = switch (p[3]) {
            case "nogo" -> fixture("SRV", "C1", "C2", 2, "", "NO GO", 0, "N", "N");
            case "usable" -> fixture("SRV", "C1", "C2", 2, "", "USABLE", 0, "N", "N");
            case "full" -> fixture("SRV", "C1", "C2", 2, "", "GO", 0, "N", "Y");
            case "yard" -> fixture("SRV", "C1", "C2", 2, "", "GO", 0, "Y", "N");
            case "urc8" -> fixture("SRV", "C1", "C2", 2, "", "GO", 8, "N", "N");
            case "carIncident" -> fixture("CAR", "C1", "C2", 2, "", "GO", 0, "N", "N");
            default -> GOOD;
        };
        Steps st = switch (p[0]) {
            case "build" -> build("201", "950", null);
            case "reduce2" -> reduce("201", 3, 5);
            case "buildSplit" -> new Steps(1, "201", "201", "950", null, List.of(5));
            default -> reduce("201", 4);
        };
        String time = p[1].isEmpty() ? null : p[1];
        boolean yes = p[4].equals("Y");
        same(3, f, s -> s.reconfigure(GROUP, o(st), "HY", p[2], time, yes), s -> s.reconfigure(GROUP, st, "HY", p[2], time, yes));
    }

    /**
     * the reconfiguration on random backends: Build-Up (a Service Reduction through the service always stops at "Left
     * consist not numeric", LEFT-CON-NO-X never being filled), the train and the pseudo train found and no incidents, so the update is reached
     */
    @Test
    void reconfigureRandom() {
        Map<String, Map<String, Map<String, Object>>> f = new LinkedHashMap<>();
        f.put("VHTR011", GOOD.get("VHTR011"));
        f.put("VHTR014", GOOD.get("VHTR014"));
        f.put("VHLT014", Map.of("XDCONTROL", ok(0)));                       // no train or car incidents: on to the update
        f.put("VHLT013", Map.of("XDCONTROL", ok(0)));
        same(20, f, s -> s.reconfigure(GROUP, o(build("201", "950", null)), "HY", "T-10", "2350", true),
                s -> s.reconfigure(GROUP, build("201", "950", null), "HY", "T-10", "2350", true));
    }
}
