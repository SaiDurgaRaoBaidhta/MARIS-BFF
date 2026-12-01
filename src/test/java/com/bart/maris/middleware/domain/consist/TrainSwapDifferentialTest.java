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

/** The Java rules of VHTS01I (train swap) against the engine-run original, on randomized backends. */
class TrainSwapDifferentialTest {
    static final int SEEDS = 25;
    static final List<String> POOL = Differential.literals("MRSVehicleConsist.RUIFunctions.egl", "VHTS01",
            "CON", "SRV", "CAR", "OOS", "Y", "N", "X", "C1", "C2", "A2", "B2", "D1", "E1", "L1", "M1", "K1", "K2", ")", "(", ">", "<", "o", "O",
            "V", "v", "}", "{", "L", "l", "M", "m", "B", "b", "101", "202", "303", "404", "pbtTrainSwap", "CHG-LASTCONSTAT", "CHG-CONSTAT",
            "CHG-CARORDER", "2026-11-13", "11-13-2026");

    static EngineConsistMaintenanceService oldApi(Differential d) {
        return new EngineConsistMaintenanceService(new ConsistRuleScreens(Parity.bundle(), d.legacy(), d.messages(), d.clock, "MARIS-UI"));
    }

    static ConsistMaintenanceService newApi(Differential d) {
        return new ConsistMaintenanceService(new ConsistRuleScreens(Parity.bundle(), d.legacy(), d.messages(), d.clock, "MARIS-UI"), d.legacy(),
                d.clock, "MARIS-UI");
    }

    /** the FROM consist found in service, its cars listed and turned round, the TO consist's state, and the swap's answer */
    static Map<String, Map<String, Map<String, Object>>> found(int size, String reverse, String carType, String incident, String errInd,
                                                               String errChange, String access) {
        Map<String, Map<String, Map<String, Object>>> f = new LinkedHashMap<>();
        List<Object> cars = new ArrayList<>();
        String[] orient = {">", "<", ")", "(", "o", "O", "V", "v", "}", "{"};
        for (int k = 1; k <= 10; k++) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("conStat", k == 1 ? "SRV" : "CON");
            row.put("conSize", size);
            row.put("dashNo", k);
            row.put("carNo", Integer.toString(1100 + k));
            row.put("carOrder", k);
            row.put("carOrientation", orient[k - 1]);
            row.put("originLocSwap", "HY");
            cars.add(row);
        }
        f.put("VHXCONB", Map.of("VHXCONB_DATA", Map.of("dataRow", cars)));
        f.put("VHTS2A1", Map.of("VHTS2A1_DATA", Map.of("reverseInd", reverse)));
        List<Object> marks = new ArrayList<>();
        for (int k = 1; k <= 10; k++) marks.add(Map.of("lftOrientationCd", orient[k - 1], "rgtOrientationCd", orient[(k + 1) % 10]));
        f.put("VHTS2A3", Map.of("VHTS2A3_DATA", Map.of("dataRow", marks)));
        f.put("VHTS2A2", Map.of("VHTS2A2_DATA", Map.of("carType", carType)));
        f.put("VHINC1B", Map.of("VHINC1B_DATA", Map.of("conStat", incident)));
        f.put("VHTSX", Map.of("VHTS01W_DATA", Map.of("errInd", errInd, "errChange", errChange, "errConNo", "202")));
        f.put("VH01A02", Map.of("VH01A02_DATA", Map.of("userGroupAccess", List.of(Map.of("partName", "pbtSwap", "accessAllow", "N"),
                Map.of("partName", "pbtTrainSwap", "accessAllow", access)))));
        f.put("VHTS1A9", Map.of("VHTS1A9_DATA", Map.of("vagenFound", "Y", "maxDashNo", 7)));
        return f;
    }

    static final List<Map<String, Map<String, Map<String, Object>>>> FIXTURES = List.of(
            Map.of(),
            found(4, "Y", "A2", "OOS", "N", "", "Y"),
            found(3, "Y", "C1", "SRV", "Y", "CHG-LASTCONSTAT", "Y"),
            found(5, "Y", "B2", "CON", "Y", "CHG-CONSTAT", "N"),
            found(2, "Y", "D1", "CAR", "Y", "CHG-CARORDER", "Y"),
            found(7, "Y", "E1", "SRV", "Y", "OTHER", "Y"),
            found(10, "Y", "K1", "OOS", "N", "SOMETHING", "Y"),
            found(9, "Y", "L1", "OOS", "X", "", "Y"),
            found(6, "Y", "M1", "OOS", "N", "", "Y"),
            found(8, "Y", "K2", "OOS", "N", "", "Y"),
            found(1, "N", "C2", "OOS", "N", "", "Y"),
            found(11, "Y", "A2", "SRV", "N", "", "Y"));

    static void compare(Function<Differential, Object> oldSide, Function<Differential, Object> newSide) {
        compare(SEEDS, oldSide, newSide);
    }

    /** every fixture with {@code seeds} random backends each */
    static void compare(int seeds, Function<Differential, Object> oldSide, Function<Differential, Object> newSide) {
        for (var fixed : FIXTURES) assertThat(Differential.compare(seeds, POOL, fixed, oldSide, newSide)).isEmpty();
    }

    static List<List<String>> pairs(String spec) {
        List<List<String>> out = new ArrayList<>();
        for (String p : spec.split(",")) {
            String[] ft = p.split("/", -1);
            out.add(List.of(ft[0], ft.length > 1 ? ft[1] : ""));
        }
        return out;
    }

    @ParameterizedTest
    @ValueSource(strings = {"101/202", "101/202,202/303", "101/202,202/101", "101/202,303/404,404/101", "/202", "AB/202", "12/202", "99/202",
            "1000/202", "101/101", "101/", "101/ 2", "101/A", "101/202,101/303", "101/202,303/202"})
    void swapAndUpdate(String spec) {
        List<List<String>> pairs = pairs(spec);
        compare(d -> oldApi(d).swap("GRP1", pairs, true, null), d -> newApi(d).swap("GRP1", pairs, true, null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"101/202", "101/202,202/303,303/101", "/", "202/101"})
    void swapOnly(String spec) {
        List<List<String>> pairs = pairs(spec);
        compare(d -> oldApi(d).swap("LONGGROUP99", pairs, false, null), d -> newApi(d).swap("LONGGROUP99", pairs, false, null));
    }

    @ParameterizedTest
    @ValueSource(ints = {20, 21})
    void manyPairs(int n) {
        List<List<String>> pairs = new ArrayList<>();
        for (int i = 0; i < n; i++) pairs.add(List.of(Integer.toString(100 + i), Integer.toString(101 + i)));
        compare(8, d -> oldApi(d).swap("GRP1", pairs, true, null), d -> newApi(d).swap("GRP1", pairs, true, null));
    }
}
