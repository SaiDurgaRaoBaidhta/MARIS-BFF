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

/**
 * The Java rules of VHCT01I (clear train) against the engine-run original: fixed scenarios on one seed (the backend's
 * answers fixed on the path each takes), then the main paths again on 20 seeds (the fields not fixed random).
 */
class ClearTrainDifferentialTest {
    static final List<String> POOL = Differential.literals("MRSVehicleConsist.RUIFunctions.egl", "VHCT01",
            "SRV", "CAR", "CON", "OUT", "SWP", "Y", "N", "GO", "NO GO", "USABLE", "ERROR", "C1", "C2", "B2", "HY", "DY", "A10", "MLS1",
            "pbtClearTrain", "2026-11-14", "11-13-2026", "08:15:00");

    static EngineConsistMaintenanceService oldApi(Differential d) {
        return new EngineConsistMaintenanceService(screens(d));
    }

    static ConsistMaintenanceService newApi(Differential d) {
        return new ConsistMaintenanceService(d.messages(), d.legacy(), d.clock, "MARIS-UI");
    }

    static ConsistRuleScreens screens(Differential d) {
        return new ConsistRuleScreens(Parity.bundle(), d.legacy(), d.messages(), d.clock, "MARIS-UI");
    }

    /** a run that stops (the old screen's endless loop, a bad request) compares by its message */
    static Function<Differential, Object> stops(Function<Differential, Object> f) {
        return d -> {
            try {
                return f.apply(d);
            } catch (RuntimeException e) {
                return "stopped: " + e.getMessage();
            }
        };
    }

    /** the backend for a clear: the knobs are the ones the screen branches on */
    record Knobs(String found, String stat, int conIncd, int size, int carIncd, int urc12, String yardTrack, String access, String timeInsrv,
                 boolean split) {
        static Knobs ok() {
            return new Knobs("N", "SRV", 0, 4, 0, 0, "N", "Y", "08:15:00", false);
        }

        Knobs found(String f) { return new Knobs(f, stat, conIncd, size, carIncd, urc12, yardTrack, access, timeInsrv, split); }
        Knobs stat(String s) { return new Knobs(found, s, conIncd, size, carIncd, urc12, yardTrack, access, timeInsrv, split); }
        Knobs conIncd(int n) { return new Knobs(found, stat, n, size, carIncd, urc12, yardTrack, access, timeInsrv, split); }
        Knobs size(int n) { return new Knobs(found, stat, conIncd, n, carIncd, urc12, yardTrack, access, timeInsrv, split); }
        Knobs carIncd(int n) { return new Knobs(found, stat, conIncd, size, n, urc12, yardTrack, access, timeInsrv, split); }
        Knobs urc12(int u, String track) { return new Knobs(found, stat, conIncd, size, carIncd, u, track, access, timeInsrv, split); }
        Knobs access(String a) { return new Knobs(found, stat, conIncd, size, carIncd, urc12, yardTrack, a, timeInsrv, split); }
        Knobs timeInsrv(String t) { return new Knobs(found, stat, conIncd, size, carIncd, urc12, yardTrack, access, t, split); }
        Knobs split(boolean s) { return new Knobs(found, stat, conIncd, size, carIncd, urc12, yardTrack, access, timeInsrv, s); }
    }

    private static Map<String, Map<String, Object>> xd(int urc, int rows) {
        return Map.of("XDCONTROL", Map.of("urc", urc, "urowcnt", rows));
    }

    static Map<String, Map<String, Map<String, Object>>> fixture(Knobs k) {
        Map<String, Map<String, Map<String, Object>>> f = new LinkedHashMap<>();
        f.put("VH01A01", Map.of("VH01A01_DATA", Map.of("userGroup", "GRP1", "termId", "MARIS-UI",
                "numYrd", 2, "yardRow", List.of(Map.of("yrd", "HY", "yrdDesc", "HAYWARD"), Map.of("yrd", "DY", "yrdDesc", "DALY CITY")),
                "numVehStn", 1, "vehStnRow", List.of(Map.of("vehLoc", "A10", "vehLocDesc", "LAKE MERRITT")),
                "numStorTrk", 1, "storTrkRow", List.of(Map.of("storTrkLoc", "MLS1", "storTrkDesc", "STORAGE 1")))));
        f.put("VHXREVC", Map.of("XDCONTROL", Map.of("urc", 0), "VHXREVC_DATA", Map.of("revenueDate", "11-14-2026", "timeRevStart", "03:00:00")));
        f.put("VH01A02", Map.of("XDCONTROL", Map.of("urc", 0), "VH01A02_DATA", Map.of("userGroupAccess",
                List.of(Map.of("partName", "pbtSwap", "accessAllow", "N"), Map.of("partName", "pbtClearTrain", "accessAllow", k.access())))));
        f.put("VHCT011", Map.of("XDCONTROL", Map.of("urc", 0), "VHCT011_CRIT", Map.of("noRecordFound", k.found()),
                "VHCT011_DATA", Map.of("conStat", k.stat(), "conSize", k.size(), "dashNo", 7, "dateInsrv", "2026-11-14",
                        "timeInsrv", k.timeInsrv(), "dateInsrvRev", "2026-11-14")));
        f.put("VHCT014", xd(0, k.conIncd()));
        String[] states = {"GO", "USABLE", "ERROR", "NO GO"};
        List<Object> rows = new ArrayList<>(), hist = new ArrayList<>();
        for (int c = 1; c <= k.size(); c++) {
            boolean end = c == 1 || c == k.size();
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("carNo", Integer.toString(1100 + c));
            r.put("carOrder", k.size() + 1 - c);
            r.put("conSize", k.size());
            r.put("carType", end ? (c == 1 ? "C1" : "C2") : "B2");
            r.put("currLoc", "HY");
            r.put("vehStat", states[c % 4]);
            r.put("vehStatPrev", c % 2 == 0 ? "GO" : "USABLE");
            r.put("homeYrd", "HY");
            r.put("endCarHrs", 10 * c);
            r.put("endCarMin", 50);
            r.put("midCarHrs", 5 * c);
            r.put("midCarMin", 45);
            r.put("cumHrs", 1000 + c);
            r.put("cumMin", 30 + c);
            r.put("brkInHrs", c % 2 == 0 ? 100 : 20);
            r.put("brkInHrsMax", 50);
            r.put("hrsToNextPm", 40);
            r.put("hrsFromLastPm", 60);
            r.put("hrsToNextPmMax", 200);
            r.put("warInd", c % 3 == 0 ? "Y" : "N");
            r.put("dateEndCarRev", k.split() && end ? "2026-11-14" : "");
            r.put("timeEndCar", k.split() && end ? "09:40:00" : "");
            rows.add(r);
            Map<String, Object> h = new LinkedHashMap<>();
            h.put("carNoSrv", Integer.toString(1100 + c));
            h.put("carOrderSrv", c);
            h.put("carTypeSrv", r.get("carType"));
            h.put("histEndCarHrsSrv", 3 * c);
            h.put("histEndCarMinSrv", 55);
            h.put("histMidCarHrsSrv", 2 * c);
            h.put("histMidCarMinSrv", 10);
            h.put("cumHrsPrevSrv", 900 + c);
            h.put("cumMinPrevSrv", 20);
            h.put("currCarHrsSrv", c);
            h.put("currCarMinSrv", 40);
            h.put("dateRevSrv", "11-13-2026");
            hist.add(h);
        }
        f.put("VHCT015", Map.of("XDCONTROL", Map.of("urc", 0, "urowcnt", k.size()), "VHCT015_CRIT", Map.of("histCount", k.size()),
                "VHCT015_DATA", Map.of("dataRow", rows, "dataRowSrv", hist)));
        f.put("VHCT013", xd(0, k.carIncd()));
        f.put("VHCT016", Map.of("XDCONTROL", Map.of("urc", 0, "urowcnt", 1), "VHCT016_DATA", Map.of("incdNo", "I0000042", "incdType", "TRB",
                "sympCd", "S001")));
        f.put("VHCT017", xd(0, 0));
        f.put("VHCT019", Map.of("XDCONTROL", Map.of("urc", 0, "urowcnt", 0), "VHCT019_DATA", Map.of("incdCountX", 2, "incdType", "DVS")));
        f.put("VHCT018", xd(0, 0));
        f.put("VHCT012", Map.of("XDCONTROL", Map.of("urc", k.urc12(), "umsgcode", "VH0012E"),
                "VHCT012_CRIT", Map.of("errorYardTrack", k.yardTrack(), "maxPosn", 12, "currLoc", "HY")));
        f.put("VHCT01A", xd(0, 0));
        return f;
    }

    /** a clear: consist|time (blank: none typed)|yard|made in error|answers (name=y/n, comma separated) */
    static Function<ConsistMaintenanceService, Object> newClear(String spec) {
        String[] p = spec.split("\\|", -1);
        return api -> api.clear("GRP1", p[0], p[1].isEmpty() ? null : p[1], p[2], p[3], answers(p[4]));
    }

    static Function<EngineConsistMaintenanceService, Object> oldClear(String spec) {
        String[] p = spec.split("\\|", -1);
        return api -> api.clear("GRP1", p[0], p[1].isEmpty() ? null : p[1], p[2], p[3], answers(p[4]));
    }

    static Map<String, Boolean> answers(String s) {
        Map<String, Boolean> a = new LinkedHashMap<>();
        if (s.isEmpty()) return a;
        for (String e : s.split(",")) {
            String[] kv = e.split("=");
            a.put(kv[0], kv[1].equals("y"));
        }
        return a;
    }

    static void same(int seeds, Knobs k, String spec) {
        assertThat(Differential.compare(seeds, POOL, fixture(k), stops(d -> oldClear(spec).apply(oldApi(d))),
                stops(d -> newClear(spec).apply(newApi(d))))).isEmpty();
    }

    static final String OK = "101|1030|HY|N|";

    @Test
    void opens() {
        assertThat(Differential.compare(1, POOL, fixture(Knobs.ok()), d -> oldApi(d).clearStart("GRP1"), d -> newApi(d).clearStart("GRP1")))
                .isEmpty();
    }

    /** cleared: a yard, a station, a storage track; 2, 3, 4 and 10 cars, one with split end cars; times as HHMM, HHMMSS, HH.MM.SS, HH:MM:SS */
    @ParameterizedTest
    @ValueSource(strings = {"4|101|1030|HY|N|", "2|101|23.59.10|A10|Y|", "10|101|0105|MLS1|N|", "10s|101|103015|DY|Y|", "3|101|10:30:00|HY|N|"})
    void cleared(String spec) {
        String size = spec.substring(0, spec.indexOf('|'));
        Knobs k = Knobs.ok().size(Integer.parseInt(size.replace("s", ""))).split(size.endsWith("s"));
        same(1, k, spec.substring(spec.indexOf('|') + 1));
    }

    /** the checks before VHCT011: consist, time, yard, made in error */
    @ParameterizedTest
    @ValueSource(strings = {"ABC|1030|HY|N|", "9|1030|HY|N|", "101||HY|N|", "101|2500|HY|N|", "101|1075|HY|N|",
            "101|1A00|HY|N|", "101|1030|ZZ|N|", "101|1030||N|", "101|1030|HY|Q|", "101|25.00.00|ZZ|Q|", "101|10.3|HY|N|"})
    void checks(String spec) {
        same(1, Knobs.ok(), spec);
    }

    /** VHCT011: not found, out of service, swapped, an unknown status; out of service before in service */
    @ParameterizedTest
    @ValueSource(strings = {"notfound", "OUT", "SWP", "XYZ", "early"})
    void consist(String what) {
        Knobs k = switch (what) {
            case "notfound" -> Knobs.ok().found("Y");
            case "early" -> Knobs.ok().timeInsrv("11:45:00");
            default -> Knobs.ok().stat(what);
        };
        same(1, k, OK);
    }

    /** the questions: open trouble (CAR / CON), open consist incidents, open car incidents; unanswered, yes, no */
    @ParameterizedTest
    @ValueSource(strings = {"trouble|", "trouble|vhct01_con_trouble=y", "trouble|vhct01_con_trouble=n",
            "incd|", "incd|vhct01_con_incd=y", "incd|vhct01_con_incd=n", "trouble+incd|vhct01_con_trouble=y,vhct01_con_incd=y",
            "car|", "car|vhct01_open_car_incd=y", "car|vhct01_open_car_incd=n"})
    void questions(String spec) {
        String[] p = spec.split("\\|", -1);
        Knobs k = Knobs.ok();
        if (p[0].contains("trouble")) k = k.stat("CAR");
        if (p[0].contains("incd")) k = k.conIncd(2);
        if (p[0].equals("car")) k = k.carIncd(1000);                  // CAR-INCD-COUNT (3 digits) is 0: the loop is skipped
        same(1, k, OK.substring(0, OK.length()) + p[1]);
    }

    /** car incidents found: the old screen's endless loop */
    @Test
    void carIncidentsLoop() {
        same(1, Knobs.ok().carIncd(2), OK);
    }

    /** VHCT012 fails, or finds no room on the pseudo track; the group may not clear trains */
    @ParameterizedTest
    @ValueSource(strings = {"urc8", "track", "access"})
    void update(String what) {
        Knobs k = switch (what) {
            case "urc8" -> Knobs.ok().urc12(8, "N");
            case "track" -> Knobs.ok().urc12(0, "Y");
            default -> Knobs.ok().access("N");
        };
        same(1, k, OK);
    }

    /** the main paths on 20 seeds: the fields not fixed (and an occasional failed call) random */
    @ParameterizedTest
    @ValueSource(strings = {"ok", "split", "trouble", "incd", "car", "check"})
    void random(String what) {
        Knobs k = switch (what) {
            case "split" -> Knobs.ok().size(6).split(true);
            case "trouble" -> Knobs.ok().stat("CON");
            case "incd" -> Knobs.ok().conIncd(1);
            case "car" -> Knobs.ok().carIncd(1000);
            default -> Knobs.ok();
        };
        String spec = switch (what) {
            case "trouble" -> OK + "vhct01_con_trouble=y";
            case "incd" -> OK + "vhct01_con_incd=y";
            case "car" -> OK + "vhct01_open_car_incd=y";
            case "check" -> "101|1:3|ZZ|N|";
            default -> OK;
        };
        same(20, k, spec);
    }
}
