package com.bart.maris.middleware.domain.consist;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.support.Differential;
import com.bart.maris.middleware.support.Parity;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The Java rules of VHMT01I (make train) against the engine-run original: fixed scenarios (the backend's answers laid
 * down per program, 2 seeds each for the rest), then a random run of 20 seeds on unshaped answers.
 */
class MakeTrainDifferentialTest {
    static final List<String> POOL = Differential.literals("MRSVehicleConsist.RUIFunctions.egl", "VHMT01",
            "SRV", "OUT", "SWP", "CON", "Y", "N", "GO", "NO GO", "USABLE", "ERROR", "A1", "A2", "B1", "B2", "C1", "C2", "D1", "E1",
            "K1", "K2", "L1", "M1", "HY", "RY", "pbtMakeTrain", "11-14-2026", "2026-11-14", "1101", "1102", "S1");

    static EngineConsistMaintenanceService oldApi(Differential d) {
        return new EngineConsistMaintenanceService(screens(d));
    }

    static ConsistMaintenanceService newApi(Differential d) {
        return new ConsistMaintenanceService(d.messages(), d.legacy(), d.clock, "MARIS-UI");
    }

    static ConsistRuleScreens screens(Differential d) {
        return new ConsistRuleScreens(Parity.bundle(), d.legacy(), d.messages(), d.clock, "MARIS-UI");
    }

    private static String cycle(String list, int i) {
        String[] p = list.split(",", -1);
        return p[i % p.length];
    }

    /**
     * the backend: VHMT015 (URC {@code urc15}, a pseudo consist of cars 1101..1104), VHMT011 (found {@code found}, status
     * {@code stat}, URC {@code urc11}), VHMT014 (cars 1101..1110 with the types, ATO, states, whereabouts, train incident
     * flags, locations and software versions cycled from the lists), VHMT012 / VHMT013 URC, and the group's access
     */
    static Map<String, Map<String, Map<String, Object>>> fixture(int urc15, int urc11, String found, String stat, String types, String ato,
                                                                String vehStat, String where, String incident, String loc, String soft,
                                                                int urcUpdate, String access) {
        Map<String, Map<String, Map<String, Object>>> f = new LinkedHashMap<>();
        f.put("VHMT016#1", Map.of("XDCONTROL", Map.of("urc", 0)));
        f.put("VHMT016", Map.of("VHMT016_DATA", Map.of("revenueDate", "2026-11-13")));
        f.put("VHMT015#1", Map.of("XDCONTROL", Map.of("urc", urc15)));
        f.put("VHMT011#1", Map.of("XDCONTROL", Map.of("urc", urc11)));
        f.put("VHMT014#1", Map.of("XDCONTROL", Map.of("urc", 0, "urowcnt", 10)));
        f.put("VHMT012#1", Map.of("XDCONTROL", Map.of("urc", urcUpdate)));
        f.put("VHMT013#1", Map.of("XDCONTROL", Map.of("urc", urcUpdate)));
        f.put("VH01A02#1", Map.of("XDCONTROL", Map.of("urc", 0)));
        String[] orient = {">", "<", ")", "(", "o", "O", "V", "v", "}", "{"};
        List<Object> pseudo = new ArrayList<>(), cars = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            pseudo.add(Map.of("carNo", Integer.toString(1101 + i), "vagenOrientation", orient[9 - i], "vehStat", "GO", "carType", "C1",
                    "partConNo", "7" + i, "softVer", "S1"));
        }
        for (int i = 0; i < 10; i++) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("carNo", Integer.toString(1101 + i));
            row.put("carType", cycle(types, i));
            row.put("vehStat", cycle(vehStat, i));
            row.put("whereIsCar", cycle(where, i));
            row.put("currLoc", cycle(loc, i));
            row.put("atoPresentInd", cycle(ato, i));
            row.put("trainIncdInd", cycle(incident, i));
            row.put("conNo", "202");
            row.put("dashNo", 3);
            row.put("vagenOrientation", orient[i]);
            row.put("softVer", cycle(soft, i));
            cars.add(row);
        }
        f.put("VHMT015", Map.of("VHMT015_CRIT", Map.of("mtReverseInd", "Y"), "VHMT015_DATA", Map.of("dataRow", pseudo)));
        f.put("VHMT011", Map.of("VHMT011_CRIT", Map.of("noRecordFound", found), "VHMT011_DATA", Map.of("conStat", stat, "maxDashNo", 7)));
        f.put("VHMT014", Map.of("VHMT014_DATA", Map.of("dataRow", cars)));
        f.put("VH01A02", Map.of("VH01A02_DATA", Map.of("userGroupAccess", List.of(Map.of("partName", "pbtSwap", "accessAllow", "N"),
                Map.of("partName", "pbtMakeTrain", "accessAllow", access)))));
        return f;
    }

    /** a good train: cab cars with ATO at the ends, B2 in the middle, all GO, in the yard HY, software S1 */
    static Map<String, Map<String, Map<String, Object>>> good(int urc15, String found, String stat, int urcUpdate) {
        return fixture(urc15, 0, found, stat, "C1,B2,B2,B2,B2,B2,B2,B2,B2,C1", "Y", "GO", "YRD", "N", "HY", "S1", urcUpdate, "Y");
    }

    static void compare(int seeds, Map<String, Map<String, Map<String, Object>>> fixed, Function<Differential, Object> oldSide,
                        Function<Differential, Object> newSide) {
        assertThat(Differential.compare(seeds, POOL, fixed, oldSide, newSide)).isEmpty();
    }

    static void make(int seeds, Map<String, Map<String, Map<String, Object>>> fixed, String consist, String date, String time, String cars) {
        List<String> c = cars.isEmpty() ? List.of() : Arrays.asList(cars.split(",", -1));
        compare(seeds, fixed, d -> oldApi(d).makeTrain("LONGGROUP99", consist, date, time, c, null),
                d -> newApi(d).makeTrain("LONGGROUP99", consist, date, time, c, null));
    }

    /** the consist typed: the pseudo consist's cars filled in (URC 0), cleared (100), or a failure (8) */
    @ParameterizedTest
    @ValueSource(ints = {0, 100, 8})
    void consistTyped(int urc15) {
        compare(2, good(urc15, "Y", "OUT", 0), d -> oldApi(d).makeTrainCheck("GRP1", "101"), d -> newApi(d).makeTrainCheck("GRP1", "101"));
    }

    /** made: a new consist (VHMT012) and one out of service or swapped (VHMT013), 2..10 cars, the pseudo consist's cars kept */
    @ParameterizedTest
    @ValueSource(strings = {"Y|OUT|1101,1102,1103,1110", "N|OUT|1101,1110", "N|SWP|1101,1102,1103,1104,1105,1106,1107,1108,1109,1110",
            "Y|SWP|,,,,1105,1106"})
    void made(String spec) {
        String[] p = spec.split("\\|", -1);
        make(2, good(0, p[0], p[1], 0), "101", "11-14-2026", "1030", p[2]);
    }

    /** the last car A1 (allowed as car 9 or 10 only), and the update not going through (URC 8) */
    @ParameterizedTest
    @ValueSource(strings = {"1101,1102,1103,1110", "1101,1102,1103,1104,1105,1106,1107,1108,1110", "1101,1102,1103,1104,1105,1106,1107,1108,1109,1110"})
    void lastCarA1AndFailedUpdate(String cars) {
        make(2, fixture(0, 0, "Y", "OUT", "C1,B2,B2,B2,B2,B2,B2,B2,B2,A1", "Y", "GO", "YRD", "N", "HY", "S1", 0, "Y"), "101", "11-14-2026",
                "10.30", cars);
        make(2, good(100, "N", "SWP", 8), "101", "11-14-2026", "1030", cars);
    }

    /** the consist: not digits, out of range, in service (SRV / CON), VHMT011 failing, no access to Make Train */
    @ParameterizedTest
    @ValueSource(strings = {"ABC|N|SRV|0|Y", "9|N|OUT|0|Y", "101|N|SRV|0|Y", "101|N|CON|0|Y", "101|N|OUT|8|Y", "101|X|OUT|0|Y", "101|Y|OUT|0|N"})
    void consistErrors(String spec) {
        String[] p = spec.split("\\|", -1);
        make(2, fixture(100, Integer.parseInt(p[3]), p[1], p[2], "C1,B2,B2,C1", "Y", "GO", "YRD", "N", "HY", "S1", 0, p[4]), p[0], "11-14-2026",
                "1030", "1101,1102,1103,1104");
    }

    /** the cars: wrong types, no ATO, not serviceable, in another consist, train incidents, other software or location */
    @ParameterizedTest
    @ValueSource(strings = {"B2,C1,A1,X9,C1,D1,B2,A2,L1,K1|N,Y|GO|YRD|N|HY|S1", "C1,B2,B2,B2,B2,B2,B2,B2,B2,C1|Y|NO GO,GO,BAD,USABLE|YRD|N|HY|S1",
            "C1,B2,B2,B2,B2,B2,B2,B2,B2,C1|Y|GO,NO GO|CON,YRD|Y,N,N|HY|S1", "C1,B2,B2,B2,B2,B2,B2,B2,B2,C1|Y|GO|YRD|N|HY,HY,RY|S1,S2",
            "C1,B2,B2,B2,B2,B2,B2,B2,B2,C1|Y|GO|YRD|N|HY,RY|S1"})
    void carErrors(String spec) {
        String[] p = spec.split("\\|", -1);
        var f = fixture(100, 0, "Y", "OUT", p[0], p[1], p[2], p[3], p[4], p[5], p[6], 0, "Y");
        make(2, f, "101", "11-14-2026", "1030", "1101,1102,1103,1104,1105,1106,1107,1108,1109,1110");
        make(2, f, "101", "11-14-2026", "1030", "1101,1102,1103,1104,1105");
    }

    /** cars typed wrong: first missing, one car, duplicates, not digits, not known to VHMT014 */
    @ParameterizedTest
    @ValueSource(strings = {",1102,1103", "1101", "", "1101,1101,1103", "1101,1102,1102,1104,1104,1106,1107,1108,1109,1101", "1101,AB,1103",
            "11X1,1102,,1104,1105,1106,1107,1108,1109,12 4", "1101,1199,1103,1104"})
    void carsTyped(String cars) {
        make(2, good(100, "Y", "OUT", 0), "101", "11-14-2026", "1030", cars);
    }

    /** the time: blank, with a colon, out of range, not digits, seconds; and a blank date */
    @ParameterizedTest
    @ValueSource(strings = {"11-14-2026|", "11-14-2026|10:30", "11-14-2026|2530", "11-14-2026|1075", "11-14-2026|AB30", "11-14-2026|103015",
            "|1030", "11-14-2026|9.5"})
    void timeAndDate(String spec) {
        String[] p = spec.split("\\|", -1);
        make(2, good(100, "Y", "OUT", 0), "101", p[0], p[1], "1101,1102,1103,1110");
        make(2, good(100, "Y", "OUT", 0), "101", p[0], p[1], "1101,AB,1103,1110");
    }

    /** a random run: unshaped answers (URC 0 / 4 / 100 / 8, calls not going through), 20 seeds */
    @Test
    void random() {
        make(20, Map.of(), "101", "11-14-2026", "1030", "1101,1102,1103,1104");
        make(20, Map.of(), "202", "", "0915", "1101,1102");
        compare(20, Map.of(), d -> oldApi(d).makeTrainCheck("GRP1", "101"), d -> newApi(d).makeTrainCheck("GRP1", "101"));
    }
}
