package com.bart.maris.middleware.domain.configtracking;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.domain.configqueries.ConfigQueriesEglBundle;
import com.bart.maris.middleware.domain.configqueries.ConfigQueriesRuleScreens;
import com.bart.maris.middleware.support.Differential;
import com.bart.maris.middleware.support.Parity;
import com.bart.maris.rules.config.CarConfigRules;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The Java rules of VHCF01I (car configuration) against the engine-run original, on randomized backends: opening, an
 * action chosen and List. Update is in the ConfigTrackingCar*DifferentialTest classes beside this one.
 */
class ConfigTrackingCarDifferentialTest {
    static final int SEEDS = 60;
    static final String TERMINAL = "MARIS-UI";
    static final List<String> POOL = new ArrayList<>(Differential.literals("MRSConfigureTracking.RUIFunctions.egl", "VHCF01",
            "TRUCK", "AXLE", "WHEEL", "BRAKE DISC", "TRACTION MOTOR", "GEAR BOX", "BEARING", "X", "Y", "1 ", "2 ", "3 ", "4 ", "5 ", "6 ", "7 ", "8 ",
            "CAR", "INV", "SRP", "DC", "AC", "C1", "C2", "CY", "DY", "HY", "RY", "pbtSurveyUpd", "N", "VHMSRI", "1101", "TRKX1", "TRKY1"));

    static Map<String, Object> m(Object... kv) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) out.put((String) kv[i], kv[i + 1]);
        return out;
    }

    static Map<String, Object> part(String type, String posn, String serial, String parent, String parentPosn) {
        Map<String, Object> m = m("carNo", "1101", "stockNo", "17355" + posn.strip() + "001", "posnCd", posn, "cmpntSerialNo", serial,
                "cmpntEquipType", type, "serialStat", "CAR", "parentStockNo", "173588520", "parentSerialNo", parent, "parentPosnCd", parentPosn,
                "parentEquipType", parent.isEmpty() ? "" : "TRUCK", "cmpntCumHrs", 1200, "emplNo", "12345", "shopLoc", "HY",
                "dateConfigUpd", "2025-10-10", "timeConfigUpd", "10.11.12");
        m.put("termConfigUpd", "OLDTERM");
        return m;
    }

    /** a car with both trucks and every part (VHCF01B), the given car type / AC-DC code (VHCF01A) */
    static List<Object> carRows() {
        List<Object> rows = new ArrayList<>();
        rows.add(part("TRUCK", "X", "TRKX1", "", ""));
        rows.add(part("TRUCK", "Y", "TRKY1", "", ""));
        for (int i = 1; i <= 4; i++) {
            String t = i <= 2 ? "TRKX1" : "TRKY1", tp = i <= 2 ? "X" : "Y";
            rows.add(part("AXLE", i + " ", "AX" + i, t, tp));
            rows.add(part("BRAKE DISC", i + " ", "BD" + i, t, tp));
            rows.add(part("TRACTION MOTOR", i + " ", "TM" + i, t, tp));
            rows.add(part("GEAR BOX", i + " ", "GB" + i, "AX" + i, i + " "));
        }
        for (int i = 1; i <= 8; i++) {
            rows.add(part("WHEEL", i + " ", "WH" + i, "AX" + ((i + 1) / 2), ((i + 1) / 2) + " "));
            rows.add(part("BEARING", i + " ", "BR" + i, "AX" + ((i + 1) / 2), ((i + 1) / 2) + " "));
        }
        return rows;
    }

    static Map<String, Map<String, Object>> car(String carType, String acDc) {
        return Map.of("XDCONTROL", m("urc", 0), "VHCF01A_DATA", m("carNo", "1101", "carType", carType, "homeYrd", "HY", "acDcCd", acDc));
    }

    static Map<String, Map<String, Object>> trucks(int rows) {
        List<Object> all = carRows();
        return Map.of("XDCONTROL", m("urc", 0, "urowcnt", rows), "VHCF01B_DATA", m("dataRow", all.subList(0, Math.min(rows, all.size())),
                "finalEmplNo", "12345", "finalShopLoc", "HY"));
    }

    static final Map<String, Map<String, Object>> DETAIL = Map.of("XDCONTROL", m("urc", 0), "VHCF01C_DATA", m("flangeThickness",
            new BigDecimal("1.250"), "diameter", new BigDecimal("30.125"), "wall", new BigDecimal("0.750"), "overall", new BigDecimal("1.500"),
            "anvil", new BigDecimal("0.010"), "piston", new BigDecimal("0.020"), "dcReadingTirA", new BigDecimal("0.001234"),
            "dcReadingMtbtA", new BigDecimal("0.002345")));

    /** a valid DC car with both trucks and all their parts listed */
    static final Map<String, Map<String, Map<String, Object>>> FULL = Map.of("VHCF01A", car("C1", "DC"), "VHCF01B", trucks(40), "VHCF01C", DETAIL);
    /** an AC car with one truck and some parts */
    static final Map<String, Map<String, Map<String, Object>>> PARTLY = Map.of("VHCF01A", car("A2", "AC"), "VHCF01B", trucks(9), "VHCF01C", DETAIL);
    /** a DC car with both trucks but some parts missing (axle 2, disc 3, TM 4, wheel 5) */
    static final Map<String, Map<String, Map<String, Object>>> GAPS;
    static {
        List<Object> rows = new ArrayList<>(carRows());
        rows.removeIf(r -> List.of("AX2", "BD3", "TM4", "WH5").contains(((Map<?, ?>) r).get("cmpntSerialNo")));
        GAPS = Map.of("VHCF01A", car("C2", "DC"), "VHCF01B", Map.of("XDCONTROL", m("urc", 0, "urowcnt", rows.size()), "VHCF01B_DATA",
                m("dataRow", rows, "finalEmplNo", "12345", "finalShopLoc", "HY")), "VHCF01C", DETAIL);
    }
    /** a valid car without trucks (VHCF01B: none) */
    static final Map<String, Map<String, Map<String, Object>>> NO_TRUCKS = Map.of("VHCF01A", car("C2", "DC"),
            "VHCF01B", Map.of("XDCONTROL", m("urc", 100, "urowcnt", 0)));
    /** an unknown car */
    static final Map<String, Map<String, Map<String, Object>>> NO_CAR = Map.of("VHCF01A", Map.of("XDCONTROL", m("urc", 100)));

    static final List<Map<String, Map<String, Map<String, Object>>>> FIXTURES = List.of(Map.of(), FULL, PARTLY, GAPS, NO_TRUCKS, NO_CAR);

    static EngineConfigTrackingCarService oldApi(Differential d) {
        return new EngineConfigTrackingCarService(new ConfigQueriesRuleScreens(Parity.bundle(), d.legacy(), d.messages(), d.clock, TERMINAL));
    }

    static ConfigTrackingCarService newApi(Differential d) {
        return new ConfigTrackingCarService(d.legacy(), d.clock, TERMINAL);
    }

    @Test
    void optionsAreTheOldLists() {
        assertThat(CarConfigRules.ACTIONS).isEqualTo(ConfigQueriesEglBundle.listItems(Parity.bundle(), "VHCF01I", "Drop-down_List1"));
        assertThat(CarConfigRules.TRUCKS).isEqualTo(ConfigQueriesEglBundle.listItems(Parity.bundle(), "VHCF01I", "Radio_Button_Set1"));
        assertThat(CarConfigRules.LOCATIONS).isEqualTo(ConfigQueriesEglBundle.listItems(Parity.bundle(), "VHCF01I", "Drop-down_List3"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"|X", "NO ACTION SELECTED|X", "LIST DATA|Y", "TRUCK,AXLE, MOTOR, DISC - SERIAL OFF|X",
            "TRUCK,AXLE, MOTOR, DISC - SERIAL OFF|Y", "TRUCK,AXLE, MOTOR, DISC - SERIAL ON|X", "TRUCK,AXLE, MOTOR, DISC - SERIAL ON|Truck Y",
            "GEOMETRY DATA|X", "GEOMETRY DATA|Y", "BOGUS|X"})
    void list(String c) {
        String[] a = c.split("\\|", -1);
        for (var fixed : FIXTURES) {
            for (String car : List.of("1101", " ")) {
                assertThat(Differential.compare(SEEDS, POOL, fixed, d -> oldApi(d).list("G", car, a[0], a[1]), d -> newApi(d).list("G", car, a[0], a[1])))
                        .isEmpty();
            }
        }
    }
}
