package com.bart.maris.middleware.domain.consist;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.support.Differential;
import com.bart.maris.middleware.support.Parity;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The Java rules of VHSC01I (split consist) against the engine-run original, on randomized backends. */
class SplitConsistDifferentialTest {
    static final int SEEDS = 10;
    static final List<String> POOL = Differential.literals("MRSVehicleConsist.RUIFunctions.egl", "VHSC01",
            "CON", "SRV", "CAR", "OOS", "Y", "N", "C1", "C2", "A2", "B2", "D1", "E1", "L1", "M1", "K1", "K2", ")", "(", ">", "<", "o", "O",
            "V", "v", "}", "{", "L", "l", "M", "m", "B", "b", "101", "303", "404", "NO GO", "pbtSplitConsist", "CHG-ORGCONSTAT",
            "CHG-ORGCONSIZE", "CHG-ORGCARORDER", "CHG-CARONCON", "CHG-LEFTCONSTAT", "CHG-RIGHTCONSTAT", "DB-ERROR", "2026-11-14",
            "11-14-2026", "10.30.00");

    static EngineConsistMaintenanceService oldApi(Differential d) {
        return new EngineConsistMaintenanceService(screens(d));
    }

    static ConsistMaintenanceService newApi(Differential d) {
        return new ConsistMaintenanceService(d.messages(), d.legacy(), d.clock, "MARIS-UI");
    }

    static ConsistRuleScreens screens(Differential d) {
        return new ConsistRuleScreens(Parity.bundle(), d.legacy(), d.messages(), d.clock, "MARIS-UI");
    }

    /**
     * the consist found ({@code size} cars, row 1's status {@code stat}), the cars either side of the split of types
     * {@code left} / {@code right}, VHSC2A2's reverse indicator, the turned cars' type, VHSCX's answer, the group's access
     * to the split, whether VHSCY finds the new consists, and the cars' state (VHCI01B)
     */
    static Map<String, Map<String, Map<String, Object>>> fixture(int size, String stat, String left, String right, String reverse, String carType,
                                                                String dbInd, String exactError, String access, boolean scyFinds, String vehStat) {
        return fixture(size, stat, left, right, reverse, carType, dbInd, exactError, access, scyFinds, vehStat, -1);
    }

    /**
     * the same, with the program answers that lead to the split fixed ({@code scx} >= 0): the consist found by the first
     * VHXCONB and the new consists not by the next ones, VHSC2A1 answering, and VHSCX answering with URC {@code scx}
     */
    static Map<String, Map<String, Map<String, Object>>> fixture(int size, String stat, String left, String right, String reverse, String carType,
                                                                String dbInd, String exactError, String access, boolean scyFinds, String vehStat,
                                                                int scx) {
        Map<String, Map<String, Map<String, Object>>> f = new LinkedHashMap<>();
        if (scx >= 0) {
            f.put("VHXCONB#1", Map.of("XDCONTROL", Map.of("urc", 0)));
            f.put("VHXCONB#2", Map.of("XDCONTROL", Map.of("urc", 100)));
            f.put("VHXCONB#3", Map.of("XDCONTROL", Map.of("urc", 100)));
            f.put("VHSC2A1#1", Map.of("XDCONTROL", Map.of("urc", 0)));
            f.put("VHSCX#1", Map.of("XDCONTROL", Map.of("urc", scx)));
        }
        String[] orient = {">", "<", ")", "(", "o", "O", "V", "v", "}", "{"};
        List<Object> cars = new ArrayList<>(), marks = new ArrayList<>();
        for (int k = 1; k <= 10; k++) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("conNo", "101");
            row.put("conStat", stat);
            row.put("conSize", size);
            row.put("dashNo", 7);
            row.put("carNo", k <= size ? Integer.toString(1100 + k) : "");
            row.put("carOrder", k);
            row.put("carOrientation", orient[k - 1]);
            row.put("originLocSwap", "HY");
            row.put("dateInsrv", "2026-11-14");
            row.put("timeInsrv", "10.30.00");
            cars.add(row);
            // odd sizes: row 10's codes miss car 10's mark but its right code is car 1's (MOVE-CONS checks car 10 with car 1)
            boolean odd = k == 10 && size % 2 == 1;
            marks.add(Map.of("lftOrientationCd", odd ? "V" : orient[k - 1], "rgtOrientationCd", odd ? orient[0] : orient[(k + 1) % 10]));
        }
        f.put("VHXCONB", Map.of("VHXCONB_DATA", Map.of("dataRow", cars)));
        f.put("VHTS2A3", Map.of("VHTS2A3_DATA", Map.of("dataRow", marks)));
        f.put("VHSC2A1", Map.of("VHSC2A1_DATA", Map.of("dataRow", List.of(Map.of("carType", left), Map.of("carType", right)))));
        f.put("VHSC2A2", Map.of("VHSC2A2_DATA", Map.of("reverseInd", reverse)));
        f.put("VHTS2A2", Map.of("VHTS2A2_DATA", Map.of("carType", carType)));
        f.put("VHSCX", Map.of("VHSC01W-TEMP-REC", Map.of("dbprocessInd", dbInd, "exactError", exactError)));
        f.put("VH01A02", Map.of("VH01A02_DATA", Map.of("userGroupAccess", List.of(Map.of("partName", "pbtSwap", "accessAllow", "N"),
                Map.of("partName", "pbtSplitConsist", "accessAllow", access)))));
        f.put("VHTS1A9", Map.of("VHTS1A9_DATA", Map.of("vagenFound", "Y", "maxDashNo", 3)));
        if (scyFinds) f.put("VHSCY", Map.of("XDCONTROL", Map.of("urc", 0, "urowcnt", 1)));
        f.put("VHCI01B", Map.of("VHCI01B_DATA", Map.of("dispVehStat", Map.of("vehStat", vehStat))));
        f.put("VHMT016", Map.of("VHMT016_DATA", Map.of("revenueDate", "2026-11-14")));
        return f;
    }

    static final List<Map<String, Map<String, Map<String, Object>>>> FIXTURES = List.of(
            Map.of(),
            fixture(6, "SRV", "C1", "C2", "Y", "C1", "Y", "", "Y", true, "NO GO"),
            fixture(10, "CAR", "C2", "C1", "Y", "A2", "N", "CHG-ORGCONSTAT", "Y", true, "GO", 0),
            fixture(9, "SRV", "D1", "D1", "Y", "B2", "N", "", "Y", true, "NO GO", 8),
            fixture(7, "SRV", "L1", "L1", "Y", "D1", "Y", "", "Y", false, "GO", 0),
            fixture(8, "SRV", "C1", "A2", "Y", "E1", "Y", "", "Y", true, "GO", 0),
            fixture(5, "SRV", "C1", "C1", "N", "L1", "N", "DB-ERROR", "N", true, "GO", 4),
            fixture(4, "SRV", "C2", "C2", "Y", "M1", "N", "CHG-CARONCON", "Y", true, "NO GO", 0),
            fixture(3, "SRV", "C1", "C1", "Y", "K1", "Y", "", "Y", true, "GO", 0),
            fixture(10, "CON", "C1", "C1", "Y", "K2", "Y", "", "Y", true, "GO", 0),
            fixture(9, "SRV", "C1", "C2", "Y", "C2", "N", "CHG-RIGHTCONSTAT", "Y", true, "GO", 0),
            fixture(10, "SRV", "D1", "D1", "Y", "C1", "Y", "", "Y", true, "GO", 0),
            fixture(10, "SRV", "C2", "C2", "Y", "B2", "N", "CHG-ORGCONSIZE", "Y", true, "NO GO", 100),
            fixture(8, "CAR", "L1", "L1", "Y", "L1", "N", "CHG-LEFTCONSTAT", "Y", true, "GO", 0),
            fixture(7, "SRV", "C1", "C2", "Y", "A2", "N", "CHG-ORGCARORDER", "Y", true, "GO", 0));

    static void compare(Function<Differential, Object> oldSide, Function<Differential, Object> newSide) {
        for (var fixed : FIXTURES) assertThat(Differential.compare(SEEDS, POOL, fixed, oldSide, newSide)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"101", "9", "ABCD"})
    void list(String consist) {
        compare(d -> oldApi(d).splitList("GRP1", consist), d -> newApi(d).splitList("GRP1", consist));
    }

    /** consist|car|left|right|time|location */
    @ParameterizedTest
    @ValueSource(strings = {"101|3|101|303|0930|HY", "101|4|303|404|1045|HY", "101|5|303|101|1130|RICH", "101|6|303|404|0001|HY",
            "101|7|101|303|2460|HY", "101|8|303|404|AB30|HY", "101|9|303|404||HY", "101|5|303|404|1130|", "101|6|303|303|1130|HY",
            "101|4||303|1130|HY", "101|4|303||1130|HY", "101|5|101|303|1 30|HY", "101|3|303|404|1029|HY"})
    void splitAndUpdate(String spec) {
        String[] p = spec.split("\\|", -1);
        int car = Integer.parseInt(p[1]);
        compare(d -> oldApi(d).split("LONGGROUP99", p[0], car, p[2], p[3], p[4], p[5], null),
                d -> newApi(d).split("LONGGROUP99", p[0], car, p[2], p[3], p[4], p[5], null));
    }

    /**
     * the split buttons clicked several times (the second click of a valid split puts the cars back, MV-LEFTX), then
     * Update: the screen's rules straight, old (engine) against new, every box and message box compared
     */
    @ParameterizedTest
    @ValueSource(strings = {"6,6", "5,5,7", "9,3", "7,7,5,5"})
    void clicks(String spec) {
        int[] cars = java.util.Arrays.stream(spec.split(",")).mapToInt(Integer::parseInt).toArray();
        List<String> show = new ArrayList<>(List.of("txtFooter", "txtConNo", "txtDashNo", "txtTimeInService", "txtLeftCon", "txtRightCon",
                "txtSplitTime", "txtSplitLocation"));
        for (int k = 1; k <= 10; k++) { show.add("txtLeftCon" + k); show.add("txtRightCon" + k); }
        compare(d -> {
            ConsistRuleScreens screens = screens(d);
            ConsistRuleRunner logic = screens.open("VHSC01I", "GRP1");
            logic.type("txtConNo", "101");
            logic.fire("txtConNo", "losingFocus");
            logic.type("txtLeftCon", "101");
            logic.type("txtRightCon", "303");
            for (int c : cars) logic.fire("pbtSplitButton" + c, "clicked");
            logic.type("txtSplitTime", "1130");
            logic.type("txtSplitLocation", "HY");
            logic.fire("pbtUpdate", "clicked");
            ConsistRuleScreens.View v = screens.view(logic, show);
            return List.of(v.fields(), v.notices());
        }, d -> {
            ConsistRuleScreens screens = screens(d);
            com.bart.maris.rules.consist.SplitRules r = new com.bart.maris.rules.consist.SplitRules(
                    new com.bart.maris.rules.consist.Calls(new com.bart.maris.middleware.domain.common.LegacyBackend(d.legacy())), d.clock, "GRP1",
                    "MARIS-UI");
            r.open();
            r.typeConsist("101");
            r.leaveConsist();
            r.typeLeft("101");
            r.typeRight("303");
            for (int c : cars) r.splitAt(c);
            r.typeSplitTime("1130");
            r.typeSplitLocation("HY");
            r.update();
            Map<String, String> fields = new LinkedHashMap<>();
            for (String w : show) fields.put(w, r.shown(w));
            List<String> notices = new ArrayList<>();
            for (int i = 0; i < r.notices(); i++) if (!r.messageCode().isBlank()) notices.add(screens.message(r.messageCode(), r.messageInserts()));
            return List.of(fields, notices);
        });
    }
}
