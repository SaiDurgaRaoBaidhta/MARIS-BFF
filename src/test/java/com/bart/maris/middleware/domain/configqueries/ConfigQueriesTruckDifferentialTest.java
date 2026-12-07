package com.bart.maris.middleware.domain.configqueries;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.support.Differential;
import com.bart.maris.middleware.support.Parity;
import com.bart.maris.rules.config.TruckRules;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The Java rules of VHCF35I (truck build) and VHCF37I (truck inquiry) against the engine-run original, on randomized backends. */
class ConfigQueriesTruckDifferentialTest {
    static final int SEEDS = 120;
    static final String TERMINAL = "MARIS-UI";
    static final List<String> POOL;
    static {
        List<String> p = new ArrayList<>(Differential.literals("MRSConfigurTrackQuery.RUIFunctions.egl", "VHCF35",
                "AXLE", "TRACTION MOTOR", "BRAKE DISC", "WHEEL", "BEARING", "GEAR BOX", "1", "2", "3", "4", "5", "6", "7", "8", "B", "N", "Y", "X",
                "17-35-88520", "17-35-88515", "19-35-88603", "TRK001", "AX100", "AX200", "TM100", "BD100", "1101", "REPAIR", "HY"));
        for (String l : Differential.literals("MRSConfigurTrackQuery.RUIFunctions.egl", "VHCF37IS")) if (!p.contains(l)) p.add(l);
        POOL = p;
    }

    static Map<String, Object> m(Object... kv) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) out.put((String) kv[i], kv[i + 1]);
        return out;
    }

    static final Map<String, Object> STOCKS = m("dataRow", List.of(
            m("stockDisplay", m("stockNoL", "17-35-88520", "vagenSpace", "", "shortStockDesc", "TRUCK A")),
            m("stockDisplay", m("stockNoL", "17-35-88515", "vagenSpace", "", "shortStockDesc", "TRUCK B"))));
    static final Map<String, Object> COMPONENTS = m("dataRow", List.of(
            m("cmpntEquipType", "AXLE", "cmpntSerialNo", "AX100", "posnCd", "1", "stockNo", "111111111"),
            m("cmpntEquipType", "AXLE", "cmpntSerialNo", "AX200", "posnCd", "2", "stockNo", "222222222"),
            m("cmpntEquipType", "TRACTION MOTOR", "cmpntSerialNo", "TM100", "posnCd", "3", "stockNo", "333333333"),
            m("cmpntEquipType", "BRAKE DISC", "cmpntSerialNo", "BD100", "posnCd", "4", "stockNo", "444444444")));
    static final Map<String, Object> AXLE_PARTS = m("dataRow", List.of(
            m("cmpntEquipType", "WHEEL", "cmpntSerialNo", "W1", "posnCd", "1", "prevPosnCd", "1"),
            m("cmpntEquipType", "WHEEL", "cmpntSerialNo", "W2", "posnCd", "N", "prevPosnCd", "4"),
            m("cmpntEquipType", "BEARING", "cmpntSerialNo", "B1", "posnCd", "B", "prevPosnCd", "7"),
            m("cmpntEquipType", "GEAR BOX", "cmpntSerialNo", "G1", "posnCd", "3", "prevPosnCd", "6"),
            m("cmpntEquipType", "WHEEL", "cmpntSerialNo", "W5", "posnCd", "5", "prevPosnCd", "5"),
            m("cmpntEquipType", "BEARING", "cmpntSerialNo", "B6", "posnCd", "6", "prevPosnCd", "2"),
            m("cmpntEquipType", "WHEEL", "cmpntSerialNo", "W7", "posnCd", "7", "prevPosnCd", "3"),
            m("cmpntEquipType", "BEARING", "cmpntSerialNo", "B8", "posnCd", "8", "prevPosnCd", "8")));

    /** a valid truck (not on a car) with components and axle parts; return codes and the rest stay random */
    static final Map<String, Map<String, Map<String, Object>>> TRUCK = Map.of(
            "VHCF35C", Map.of("VHCF35C_DATA", STOCKS),
            "VHCF35D", Map.of("XDCONTROL", m("urc", 0, "urowcnt", 1), "VHCF35D_DATA", m("carNo", "", "cmpntSerialNo", "TRK001", "stockNo", "555555555")),
            "VHCF35B", Map.of("XDCONTROL", m("urc", 0, "urowcnt", 4), "VHCF35B_DATA", COMPONENTS),
            "VHCF37F", Map.of("XDCONTROL", m("urc", 0, "urowcnt", 8), "VHCF35F_DATA", AXLE_PARTS));
    /** the same, with every return code random */
    static final Map<String, Map<String, Map<String, Object>>> TRUCK_RANDOM_RC = Map.of(
            "VHCF35C", Map.of("VHCF35C_DATA", STOCKS),
            "VHCF35D", Map.of("VHCF35D_DATA", m("carNo", "", "cmpntSerialNo", "TRK001", "stockNo", "555555555")),
            "VHCF35B", Map.of("VHCF35B_DATA", COMPONENTS),
            "VHCF37F", Map.of("VHCF35F_DATA", AXLE_PARTS));

    static EngineConfigQueriesTruckService oldApi(Differential d) {
        return new EngineConfigQueriesTruckService(new ConfigQueriesRuleScreens(Parity.bundle(), d.legacy(), d.messages(), d.clock, TERMINAL));
    }

    static ConfigQueriesTruckService newApi(Differential d) {
        return new ConfigQueriesTruckService(d.legacy(), TERMINAL);
    }

    @Test
    void listsAreTheScreensOwn() {
        assertThat(TruckRules.STATUSES).isEqualTo(ConfigQueriesEglBundle.listItems(Parity.bundle(), "VHCF35I", "Drop-down_List2"));
        assertThat(TruckRules.LOCATIONS).isEqualTo(ConfigQueriesEglBundle.listItems(Parity.bundle(), "VHCF35I", "Drop-down_List3"));
    }

    @Test
    void options() {
        assertThat(Differential.compare(SEEDS, POOL, Map.of(), d -> oldApi(d).options("G"), d -> newApi(d).options("G"))).isEmpty();
        assertThat(Differential.compare(SEEDS, POOL, TRUCK, d -> oldApi(d).options("G"), d -> newApi(d).options("G"))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"VHCF35I|17-35-88520|TRK001", "VHCF37I|17-35-88515|TRK001", "VHCF35I||TRK001", "VHCF37I|99-99-99999|", "VHCF35I|17-35-88515|"})
    void retrieve(String c) {
        String[] a = (c + "| ").split("\\|", -1);
        for (Map<String, Map<String, Map<String, Object>>> fixed : List.of(Map.<String, Map<String, Map<String, Object>>>of(), TRUCK, TRUCK_RANDOM_RC)) {
            assertThat(Differential.compare(SEEDS, POOL, fixed, d -> oldApi(d).retrieve("G", a[0], a[1], a[2]), d -> newApi(d).retrieve("G", a[0], a[1], a[2])))
                    .isEmpty();
        }
    }

    static final List<ConfigQueriesTruckService.Build> BUILDS = List.of(
            new ConfigQueriesTruckService.Build("17-35-88520", "TRK001", Map.of(), List.of(), Map.of(), null, null, null),
            new ConfigQueriesTruckService.Build("17-35-88520", "TRK001", Map.of(), List.of("axle1", "brakeDisc1"), Map.of(), null, null, null),
            new ConfigQueriesTruckService.Build("17-35-88515", "TRK001", Map.of("tractionMotor2", "TM200", "brakeDisc2", "BD200"), List.of(),
                    Map.of("nBearing1", "NB1", "nBearing2", "NB2"), "REPAIR", "HY", "some comments"),
            new ConfigQueriesTruckService.Build("17-35-88520", "TRK001", Map.of("axle1", "", "axle2", "", "tractionMotor1", "", "tractionMotor2", "",
                    "brakeDisc1", ""), List.of(), Map.of(), null, null, null),
            new ConfigQueriesTruckService.Build("19-35-88603", "TRK001", Map.of("axle1", "AXNEW"), List.of("axle1", "axle1", "tractionMotor1"), Map.of(),
                    "REBUILT", "CYX", null),
            new ConfigQueriesTruckService.Build("", "", Map.of("axle1", "AX9", "tractionMotor1", "TM9"), List.of(), Map.of(), null, null, null));

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 3, 4, 5})
    void build(int i) {
        ConfigQueriesTruckService.Build b = BUILDS.get(i);
        for (Map<String, Map<String, Map<String, Object>>> fixed : List.of(Map.<String, Map<String, Map<String, Object>>>of(), TRUCK, TRUCK_RANDOM_RC)) {
            assertThat(Differential.compare(SEEDS, POOL, fixed, d -> oldApi(d).build("G", b), d -> newApi(d).build("G", b))).isEmpty();
        }
    }
}
