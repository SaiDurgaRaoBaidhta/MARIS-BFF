package com.bart.maris.middleware.domain.configqueries;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.support.Differential;
import com.bart.maris.middleware.support.Parity;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The Java rules of VHCF06I (axle / gear box maintenance) against the engine-run original, on randomized backends. */
class ConfigQueriesAxleDifferentialTest {
    static final int SEEDS = 100;
    static final String TERMINAL = "MARIS-UI";
    static final List<String> POOL;
    static {
        List<String> p = new ArrayList<>(Differential.literals("MRSConfigureTracking.RUIFunctions.egl", "VHCF06",
                "AXLE", "GEAR BOX", "BEARING", "WHEEL", "B", "N", "Y", "SRP", "CAR", "INV", "AX100", "GB100", "BB100", "NB100", "W100", "W200",
                "11-14-2026", "01-01-2020", "2026-11-14", "20261114", "20201114", "20251114", "1101"));
        POOL = p;
    }

    static Map<String, Object> m(Object... kv) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) out.put((String) kv[i], kv[i + 1]);
        return out;
    }

    static Map<String, Object> part(String type, String serial, String posn, String stat) {
        return m("cmpntEquipType", type, "cmpntSerialNo", serial, "posnCd", posn, "serialStat", stat, "stockNox", "123456789", "carNo", "1101",
                "dateBuyRebuilt", "11-01-2026", "dateHubCoupRepl", "10-01-2026", "parentStockNo", "987654321", "parentSerialNo", "AX100",
                "parentPosnCd", "1", "jobNo", "J00001", "subJobDocNo", 7, "homeYrd", "HY", "dateLastUpd", "2026-11-01", "timeLastUpd", "10:00:00",
                "termLastUpd", "T1", "dateLastRemoved", "2026-10-01");
    }

    static Map<String, Object> wheel2(Map<String, Object> p) {
        p.put("stockNox", "222222222");
        return p;
    }

    /** an axle with all its parts (VHCF06A), measurements (VHCF06K) and wheel ranges (VHCF01P); return codes random elsewhere */
    static final Map<String, Map<String, Map<String, Object>>> AXLE = Map.of(
            "VHCF06A", Map.of("XDCONTROL", m("urc", 0), "VHCF06A_CRIT", m("listCounter", 6, "axleNotFound", ""),
                    "VHCF06A_DATA", m("dataRow", List.of(part("AXLE", "AX100", "1", "INV"), part("GEAR BOX", "GB100", "1", "INV"),
                            part("BEARING", "BB100", "B", "INV"), part("BEARING", "NB100", "N", "INV"), part("WHEEL", "W100", "B", "INV"),
                            wheel2(part("WHEEL", "W200", "N", "INV"))))),
            "VHCF06K", Map.of("VHCF06K_DATA", m("measurementFlange", new BigDecimal("1.250000"), "measurementDiameter", new BigDecimal("30.123456"))),
            "VHCF01P", Map.of("VHCF01P_DATA", m("flangeValidFrom", new BigDecimal("1.000"), "flangeValidTo", new BigDecimal("2.000"),
                    "diameterValidFrom", new BigDecimal("28.000"), "diameterValidTo", new BigDecimal("34.000"))),
            "VHCF06D", Map.of("VHCF06D_CRIT", m("finalDates", "20201114")));
    /** the same axle with only gear box and N bearing listed (so parts can go on) and the rest random */
    static final Map<String, Map<String, Map<String, Object>>> AXLE_PARTLY = Map.of(
            "VHCF06A", Map.of("VHCF06A_CRIT", m("listCounter", 3), "VHCF06A_DATA", m("dataRow", List.of(part("AXLE", "AX100", "1", "INV"),
                    part("GEAR BOX", "GB100", "1", "INV"), part("BEARING", "NB100", "N", "INV")))),
            "VHCF01P", Map.of("VHCF01P_DATA", m("flangeValidFrom", new BigDecimal("1.000"), "flangeValidTo", new BigDecimal("2.000"),
                    "diameterValidFrom", new BigDecimal("28.000"), "diameterValidTo", new BigDecimal("34.000"))));
    /** the listed axle is on a car (VHCF06L exception) */
    static final Map<String, Map<String, Map<String, Object>>> ON_CAR = Map.of(
            "VHCF06A", Map.of("XDCONTROL", m("urc", 0), "VHCF06A_CRIT", m("listCounter", 1, "axleNotFound", ""),
                    "VHCF06A_DATA", m("dataRow", List.of(part("AXLE", "AX100", "1", "CAR")))));

    static EngineConfigQueriesAxleService oldApi(Differential d) {
        return new EngineConfigQueriesAxleService(new ConfigQueriesRuleScreens(Parity.bundle(), d.legacy(), d.messages(), d.clock, TERMINAL));
    }

    static ConfigQueriesAxleService newApi(Differential d) {
        return new ConfigQueriesAxleService(d.legacy(), d.clock, TERMINAL);
    }

    static final List<Map<String, Map<String, Map<String, Object>>>> FIXTURES = List.of(Map.of(), AXLE, AXLE_PARTLY, ON_CAR);

    @ParameterizedTest
    @ValueSource(strings = {"axle|AX100", "axle|", "gearbox|GB100", "gearbox|", "AXLE| AX100 "})
    void list(String c) {
        String[] a = (c + "| ").split("\\|", -1);
        for (var fixed : FIXTURES) {
            assertThat(Differential.compare(SEEDS, POOL, fixed, d -> oldApi(d).list("G", a[0], a[1]), d -> newApi(d).list("G", a[0], a[1]))).isEmpty();
        }
    }

    record Case(String kind, Map<String, String> values, Set<String> checks) {}

    static Set<String> s(String... x) {
        return new LinkedHashSet<>(List.of(x));
    }

    static final List<Case> CASES = List.of(
            new Case("axle", Map.of(), s()),
            new Case("axle", Map.of(), s("wheel1Off", "wheel1Update")),
            new Case("axle", Map.of("axleRebuiltDate", "11-10-2026"), s("axleDateUpdate")),
            new Case("axle", Map.of("hubCouplingReplacedDate", "11-10-2026"), s("hubDateUpdate", "gearBoxRebuiltDateUpdate")),
            new Case("axle", Map.of("flange1", "1.5", "diameter1", "30"), s("wheel1Update", "wheel2Update")),
            new Case("axle", Map.of("flange1", "1.53", "diameter1", "40", "flange2", "abc"), s("wheel1Update", "wheel2On")),
            new Case("axle", Map.of(), s("gearBoxOff", "bBearingOff", "nBearingOff", "wheel1Off", "wheel2Off")),
            new Case("axle", Map.of("bBearingSerial", "BB200", "wheel2Serial", "W300", "flange2", "1.5", "diameter2", "30"),
                    s("bBearingOn", "gearBoxOn", "wheel2On", "wheel1On")),
            new Case("axle", Map.of("gearBoxSerial", "GB200", "gearBoxRebuiltDate", "", "axleRebuiltDate", ""), s("gearBoxOn", "nBearingOn")),
            new Case("axle", Map.of("gearBoxRebuiltDate", "01-01-2001", "axleRebuiltDate", "11-01-2026"), s("axleDateUpdate", "gearBoxRebuiltDateUpdate")),
            new Case("gearbox", Map.of("gearBoxRebuiltDate", "11-10-2026"), s("gearBoxRebuiltDateUpdate")),
            new Case("gearbox", Map.of(), s("gearBoxOn")),
            new Case("axle", Map.of(), s("gearBoxOff", "bBearingOff", "nBearingOff")),
            new Case("axle", Map.of("flange2", "1.5", "diameter2", "30"), s("wheel2On")));

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13})
    void update(int i) {
        Case c = CASES.get(i);
        String serial = c.kind().equals("gearbox") ? "GB100" : "AX100";
        for (var fixed : FIXTURES) {
            assertThat(Differential.compare(SEEDS, POOL, fixed, d -> oldApi(d).update("G", c.kind(), serial, c.values(), c.checks()),
                    d -> newApi(d).update("G", c.kind(), serial, c.values(), c.checks()))).isEmpty();
        }
    }
}
