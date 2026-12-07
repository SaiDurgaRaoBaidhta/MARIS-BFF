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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The Java rules of VHCC01I (change consist) against the engine-run original, on randomized backends. */
class ChangeConsistDifferentialTest {
    static final int SEEDS = 2;
    static final List<String> POOL = Differential.literals("MRSVehicleConsist.RUIFunctions.egl", "VHCC01",
            "SRV", "CAR", "CON", "OUT", "SWP", "Y", "N", "GO", "NO GO", "USABLE", "ERROR", "A1", "A2", "B1", "B2", "C1", "C2", "D1", "E1",
            "K1", "K2", "L1", "M1", "HY", "DY", "RY", "CY", "pbtChangeConsist", "2026-11-14", "10.30.00");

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
     * the consist listed (VHCC011: {@code size} cars numbered from {@code oldBase} + 1, status {@code stat}, found or
     * not), the new cars' look-up (VHMT014: cars 1101..1110 with the types, ATO, states, whereabouts and train incident
     * flags cycled from the lists), VHCC016's consist status, whether VHCC015 re-reads the same cars, VHCC013's URC, an ICS
     * in-service date or not, and the group's access to the change
     */
    static Map<String, Map<String, Map<String, Object>>> fixture(int size, int oldBase, String stat, String found, String types, String ato,
                                                                String vehStat, String where, String incident, String stat16, boolean same,
                                                                int urc13, String ics, String access) {
        Map<String, Map<String, Map<String, Object>>> f = new LinkedHashMap<>();
        f.put("VHCC011#1", Map.of("XDCONTROL", Map.of("urc", 0, "urowcnt", size)));
        f.put("VHCC016#1", Map.of("XDCONTROL", Map.of("urc", 0)));
        f.put("VHMT014#1", Map.of("XDCONTROL", Map.of("urc", 0, "urowcnt", 10)));
        f.put("VHCC015#1", Map.of("XDCONTROL", Map.of("urc", 0)));
        f.put("VHCC013#1", Map.of("XDCONTROL", Map.of("urc", urc13)));
        String[] orient = {">", "<", ")", "(", "o", "O", "V", "v", "}", "{"};
        List<Object> old = new ArrayList<>(), again = new ArrayList<>(), state16 = new ArrayList<>(), cars = new ArrayList<>();
        for (int k = 1; k <= 20; k++) {
            boolean in = k <= size;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("conStat", stat);
            row.put("dashNo", 7);
            row.put("dateInsrv", "2026-11-14");
            row.put("timeInsrv", "10.30.00");
            row.put("dateInsrvRev", "2026-11-13");
            row.put("dateInsrvIcs", ics);
            row.put("conSize", in ? size : 0);
            row.put("carNo", in ? Integer.toString(oldBase + k) : "");
            row.put("carOrder", in ? size + 1 - k : 0);
            row.put("carType", in ? "C1" : "");
            row.put("whereIsCar", in ? "CON" : "");
            row.put("currLoc", in ? "HY" : "");
            row.put("orginLoc", k == 1 ? "HY" : "RY");
            row.put("vagenOrientation", in ? orient[(k - 1) % 10] : "");
            row.put("vehStat", in ? (k % 2 == 0 ? "GO" : "NO GO") : "");
            old.add(row);
            Map<String, Object> re = new LinkedHashMap<>(row);
            re.remove("dateInsrvIcs");
            re.remove("vagenOrientation");
            re.remove("vehStat");
            if (!same && k == size) re.put("carOrder", 99);
            again.add(re);
            state16.add(Map.of("vehStat", k % 3 == 0 ? "NO GO" : "GO"));
        }
        for (int i = 0; i < 10; i++) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("carNo", Integer.toString(1101 + i));
            row.put("carType", cycle(types, i));
            row.put("vehStat", cycle(vehStat, i));
            row.put("whereIsCar", cycle(where, i));
            row.put("currLoc", "HY");
            row.put("atoPresentInd", cycle(ato, i));
            row.put("trainIncdInd", cycle(incident, i));
            row.put("conNo", "202");
            row.put("dashNo", 3);
            row.put("vagenOrientation", orient[i]);
            row.put("softVer", "S1");
            cars.add(row);
        }
        f.put("VHCC011", Map.of("VHCC011_CRIT", Map.of("noRecordFound", found), "VHCC011_DATA", Map.of("dataRow", old)));
        f.put("VHCC015", Map.of("VHCC015_DATA", Map.of("dataRow", again)));
        f.put("VHCC016", Map.of("VHCC016_CRIT", Map.of("noRecordFound", "N"), "VHCC016_DATA", Map.of("dataRow", state16, "conStat", stat16)));
        f.put("VHMT014", Map.of("VHMT014_DATA", Map.of("dataRow", cars)));
        f.put("VH01A02", Map.of("VH01A02_DATA", Map.of("userGroupAccess", List.of(Map.of("partName", "pbtSwap", "accessAllow", "N"),
                Map.of("partName", "pbtChangeConsist", "accessAllow", access)))));
        f.put("VHXREVC", Map.of("VHXREVC_DATA", Map.of("revenueDate", "11-14-2026")));
        return f;
    }

    static final List<Map<String, Map<String, Map<String, Object>>>> FIXTURES = List.of(
            Map.of(),
            // all good: cab cars at the ends with ATO, middle cars B2, cars GO and not in another consist
            fixture(4, 1100, "SRV", "N", "C1,B2,B2,B2,B2,B2,B2,B2,B2,C1", "Y", "GO", "YRD", "N", "SRV", true, 0, "", "Y"),
            fixture(6, 1200, "CAR", "N", "A2,K1,E1,M1,L1,D1,K2,B1,B2,A1", "Y", "GO,USABLE,ERROR", "YRD", "N", "CAR", true, 0, "2026-11-14", "Y"),
            fixture(10, 1100, "SRV", "N", "C2,C2,C2,C2,C2,C2,C2,C2,C2,C2", "Y", "GO", "YRD", "N", "SRV", true, 4, "2026-11-14", "Y"),
            // cars in another consist, not serviceable, train incidents
            fixture(5, 1200, "SRV", "N", "C1,B2,B2,B2,B2,B2,B2,B2,B2,C1", "Y", "NO GO,GO", "CON,YRD", "N", "SRV", true, 0, "", "Y"),
            fixture(3, 1100, "SRV", "N", "C1,B2,B2,B2,B2,B2,B2,B2,B2,C1", "Y", "NO GO,BAD", "YRD,CON", "Y,N", "SRV", true, 0, "", "Y"),
            // wrong types, no ATO
            fixture(8, 1200, "SRV", "N", "B2,C1,A1,X9,C1,D1,B2,A2,L1,K1", "N,Y", "GO", "YRD", "N", "SRV", true, 0, "", "Y"),
            // consist not in service, not found, status CON / OUT
            fixture(4, 1100, "CON", "N", "C1,B2", "Y", "GO", "YRD", "N", "SRV", true, 0, "", "Y"),
            fixture(4, 1100, "OUT", "N", "C1,B2", "Y", "GO", "YRD", "N", "SRV", true, 0, "", "Y"),
            fixture(4, 1100, "SRV", "Y", "C1,B2", "Y", "GO", "YRD", "N", "SRV", true, 0, "", "Y"),
            // Update: swapped meanwhile, re-read differs, VHCC013 fails, no access, VHCC016 status not in service
            fixture(4, 1100, "SRV", "N", "C1,B2,B2,B2,B2,B2,B2,B2,B2,C1", "Y", "GO", "YRD", "N", "SWP", true, 0, "", "Y"),
            fixture(4, 1100, "SRV", "N", "C1,B2,B2,B2,B2,B2,B2,B2,B2,C1", "Y", "GO", "YRD", "N", "SRV", false, 0, "", "Y"),
            fixture(4, 1100, "SRV", "N", "C1,B2,B2,B2,B2,B2,B2,B2,B2,C1", "Y", "GO", "YRD", "N", "SRV", true, 8, "", "Y"),
            fixture(4, 1100, "SRV", "N", "C1,B2,B2,B2,B2,B2,B2,B2,B2,C1", "Y", "GO", "YRD", "N", "OUT", true, 0, "", "N"),
            fixture(7, 1300, "CAR", "N", "D1,B1,B2,E1,K1,K2,M1,L1,C2,L1", "Y", "GO", "YRD", "N", "CAR", true, 100, "X", "Y"));

    static void compare(Function<Differential, Object> oldSide, Function<Differential, Object> newSide) {
        for (var fixed : FIXTURES) assertThat(Differential.compare(SEEDS, POOL, fixed, oldSide, newSide)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"101", "9", "ABCD", "1001", "1 1"})
    void list(String consist) {
        compare(d -> oldApi(d).changeList("GRP1", consist), d -> newApi(d).changeList("GRP1", consist));
    }

    /** consist|new cars (comma separated, blank keeps a box empty) */
    @ParameterizedTest
    @ValueSource(strings = {"101|1101,1102,1103,1110", "101|1101,1102", "101|1101,1102,1103,1104,1105,1106,1107,1108,1109,1110",
            "101|1101,1102,1103,1104,1105", "101|1101,1102,1103,1104,1105,1106,1107,1108,1109", "101|,1102,1103",
            "101|1101", "101|", "101|1101,1101,1103", "101|1101,1102,1102,1104,1104,1106,1107,1108,1109,1101",
            "101|1101,AB,1103", "101|11X1,1102,,1104,1105,1106,1107,1108,1109,12 4", "101|1101,1102,1103,1104,1105,1106,1107",
            "101|1101,1102,1103,1104,1105,1106,1107,1108", "101|1101,1102,1103,1104,1105,1106", "9|1101,1102", "ABC|1101,1102",
            "101|1201,1202,1203,1204,1205,1206,1207,1208,1209,1210"})
    void changeAndUpdate(String spec) {
        String[] p = spec.split("\\|", -1);
        List<String> cars = p[1].isEmpty() ? List.of() : Arrays.asList(p[1].split(",", -1));
        compare(d -> oldApi(d).change("LONGGROUP99", p[0], cars, null), d -> newApi(d).change("LONGGROUP99", p[0], cars, null));
    }

    /** Update pressed twice, and Clear between two listings: the screen's rules straight, every box compared */
    @ParameterizedTest
    @ValueSource(strings = {"twice", "clear"})
    void steps(String what) {
        List<String> show = new ArrayList<>(List.of("Text1", "Text2", "Text3", "Text4", "Text35", "Text262"));
        for (int k = 5; k <= 34; k++) show.add("Text" + k);
        for (int k = 1; k <= 10; k++) { show.add("Text5" + k); show.add("Text" + (24 + k) + "1"); }
        compare(d -> {
            ConsistRuleScreens screens = screens(d);
            ConsistRuleRunner logic = screens.open("VHCC01I", "GRP1");
            logic.type("Text1", "101");
            logic.fire("Text1", "losingFocus");
            logic.type("Text15", "1101");
            logic.type("Text16", "1102");
            if (what.equals("clear")) {
                logic.fire("Push_Button2", "clicked");
                logic.type("Text1", "101");
                logic.fire("Text1", "losingFocus");
                logic.type("Text15", "1101");
                logic.type("Text17", "1103");
            }
            logic.fire("Push_Button1", "clicked");
            logic.type("Text18", "1104");
            logic.fire("Push_Button1", "clicked");
            return screens.view(logic, show).fields();
        }, d -> {
            com.bart.maris.rules.consist.ChangeConsistRules r = new com.bart.maris.rules.consist.ChangeConsistRules(
                    new com.bart.maris.rules.consist.Calls(new com.bart.maris.middleware.domain.common.LegacyBackend(d.legacy())), d.clock, "GRP1",
                    "MARIS-UI");
            r.open();
            r.typeConsist("101");
            r.leaveConsist();
            r.typeNewCar(1, "1101");
            r.typeNewCar(2, "1102");
            if (what.equals("clear")) {
                r.clear();
                r.typeConsist("101");
                r.leaveConsist();
                r.typeNewCar(1, "1101");
                r.typeNewCar(3, "1103");
            }
            r.update();
            r.typeNewCar(4, "1104");
            r.update();
            Map<String, String> fields = new LinkedHashMap<>();
            for (String w : show) fields.put(w, r.shown(w));
            return fields;
        });
    }
}
