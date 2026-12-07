package com.bart.maris.middleware.domain.configtracking;

import static com.bart.maris.middleware.domain.configtracking.ConfigTrackingCarDifferentialTest.car;
import static com.bart.maris.middleware.domain.configtracking.ConfigTrackingCarDifferentialTest.m;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Fixed backend answers for the VHCF01I Update tests (ADD, SERIAL ON): where VHCF01D finds a serial, the wheels,
 * gears and bearings found or not, the writes going through or refused. Laid over the random answers.
 */
final class CarFixtures {
    private CarFixtures() {}

    static Map<String, Map<String, Object>> control(int urc) {
        return Map.of("XDCONTROL", m("urc", urc, "urowcnt", 1, "umsgcode", "VH0001"));
    }

    static Map<String, Map<String, Object>> data(String record, int urc, Object... kv) {
        return Map.of("XDCONTROL", m("urc", urc, "urowcnt", 1, "umsgcode", "VH0002"), record, m(kv));
    }

    /** VHCF01D: a new serial (not found, with configuration data) */
    static final Map<String, Map<String, Object>> D_NEW = data("VHCF01D_DATA", 0, "serialFound", "N", "axleSerialNo", "AXS1",
            "stockNo", "173550009", "dateBuild", "2020-01-01");
    /** VHCF01D: not found and missing its configuration data (the survey exception rows) */
    static final Map<String, Map<String, Object>> D_BARE = data("VHCF01D_DATA", 0, "serialFound", "N", "axleSerialNo", "",
            "stockNo", "", "dateBuild", "");
    /** VHCF01D: in the database, on no car and no parent */
    static final Map<String, Map<String, Object>> D_DB = data("VHCF01D_DATA", 0, "serialFound", "Y", "serialStat", "INV", "carNo", "0001",
            "parentSerialNo", "", "stockNo", "173550009", "dateBuild", "2019-05-05");
    /** VHCF01D: in the database under truck TRKX9 (stock 173550009, which truck X then also gets) */
    static final Map<String, Map<String, Object>> D_PARENT = data("VHCF01D_DATA", 0, "serialFound", "Y", "serialStat", "INV", "carNo", "  ",
            "parentSerialNo", "TRKX9", "parentStockNo", "173550009", "stockNo", "173550009", "dateBuild", "2019-05-05");
    /** VHCF01D: on another car */
    static final Map<String, Map<String, Object>> D_CAR = data("VHCF01D_DATA", 0, "serialFound", "Y", "serialStat", "CAR", "carNo", "2202",
            "stockNo", "173550009", "parentSerialNo", "TRKZ1");
    /** VHCF01D: scrapped */
    static final Map<String, Map<String, Object>> D_SRP = data("VHCF01D_DATA", 0, "serialFound", "Y", "serialStat", "SRP", "carNo", "2202");
    /** VHCF01D: the call not answered (no SERIAL-FOUND) */
    static final Map<String, Map<String, Object>> D_NONE = data("VHCF01D_DATA", 8, "serialFound", "");

    static final Map<String, Map<String, Object>> H_FOUND = data("VHCF01H_DATA", 0, "serialFound", "Y", "cmpntSerialNo", "WHF1",
            "wheelSerial04", "WH4X", "wheelSerial06", "WH6X");
    static final Map<String, Map<String, Object>> H_NONE = data("VHCF01H_DATA", 100, "serialFound", "N", "cmpntSerialNo", "");
    static final Map<String, Map<String, Object>> J_NEXT = data("VHCF01J_DATA", 0, "wheelSerialNo", "W0000012", "saveSerialCnt", 12);
    static final Map<String, Map<String, Object>> K_FOUND = data("VHCF01K_DATA", 0, "serialFound", "Y", "cmpntSerialNo", "GBK1", "stockNo", "173560001");
    static final Map<String, Map<String, Object>> K_NONE = data("VHCF01K_DATA", 100, "serialFound", "N", "cmpntSerialNo", "");
    static final Map<String, Map<String, Object>> L_FOUND = data("VHCF01L_DATA", 0, "serialFound", "Y", "cmpntSerialNo", "GBL1", "stockNo",
            "173560002", "dateLastRebuilt", "2021-02-02", "gearStock01", "173560003");
    static final Map<String, Map<String, Object>> L_NONE = data("VHCF01L_DATA", 100, "serialFound", "N");

    static Map<String, Object> row(String serial, String posn, String stock) {
        return m("cmpntSerialNo", serial, "posnCd", posn, "stockNo", stock, "dateLastRebuilt", "2022-03-03");
    }

    static final Map<String, Map<String, Object>> M_FOUND = data("VHCF01M_DATA", 0, "serialFound", "Y", "dataRow",
            List.of(row("BRM1", "1 ", "173570001"), row("BRM2", "2 ", "173570002")), "bearStock01", "173570001");
    /** VHCF01M: the bearings are on another axle */
    static final Map<String, Map<String, Object>> M_ELSEWHERE = data("VHCF01M_DATA", 0, "serialFound", "A", "dataRow", List.of(row("BRM1", "1 ", "173570001")));
    static final Map<String, Map<String, Object>> M_NONE = data("VHCF01M_DATA", 100, "serialFound", "N", "dataRow", List.of());
    static Map<String, Object> nrow(String serial, String posn, String stock) {
        return m("cmpntSerialNo", serial, "posnCd", posn, "stockNo", stock);
    }

    /** VHCF01N: both bearings of the axle found (in order, or the second first) */
    static final Map<String, Map<String, Object>> N_BOTH = data("VHCF01N_DATA", 0, "serialFound", "2", "dataRow",
            List.of(nrow("BRN1", "1 ", "173580001"), nrow("BRN2", "2 ", "173580002")));
    static final Map<String, Map<String, Object>> N_SWAPPED = data("VHCF01N_DATA", 0, "serialFound", "2", "dataRow",
            List.of(nrow("BRN2", "2 ", "173580002"), nrow("BRN1", "1 ", "173580001")));
    /** VHCF01N: one bearing found */
    static final Map<String, Map<String, Object>> N_ONE = data("VHCF01N_DATA", 0, "serialFound", "1", "dataRow", List.of(nrow("BRN1", "1 ", "173580001")));
    static final Map<String, Map<String, Object>> N_NONE = data("VHCF01N_DATA", 100, "serialFound", "N", "dataRow", List.of());

    /** a truck serial typed is not a known truck (VHCF01W: none), so TRUCK-IS-FOUND stays "N" */
    static final Map<String, Map<String, Object>> W_NONE = Map.of("XDCONTROL", m("urc", 100, "urowcnt", 0));

    static Map<String, Map<String, Map<String, Object>>> with(Map<String, Map<String, Map<String, Object>>> base, Object... kv) {
        return ConfigTrackingCarGeometryDifferentialTest.with(base, kv);
    }

    /** a car without trucks (VHCF01B: none, VHCF01W: none) of the given type, the ranges known (VHCF01P) */
    static Map<String, Map<String, Map<String, Object>>> bare(String carType, String acDc) {
        Map<String, Map<String, Map<String, Object>>> f = new HashMap<>(ConfigTrackingCarDifferentialTest.NO_TRUCKS);
        f.put("VHCF01A", car(carType, acDc));
        f.put("VHCF01W", W_NONE);
        f.put("VHCF01P", ConfigTrackingCarGeometryDifferentialTest.RANGES);
        return f;
    }

    /** every serial typed (trucks first: leaving a truck box runs VHCF01IS-TRUCK) */
    static Map<String, String> serials() {
        Map<String, String> v = new LinkedHashMap<>();
        v.put("X-TRUCK-SERIAL", "TRKX9");
        v.put("Y-TRUCK-SERIAL", "TRKY9");
        for (int i = 1; i <= 4; i++) {
            v.put("AXLE-SERIAL-0" + i, "AXN" + i);
            v.put("DISC-SERIAL-0" + i, "BDN" + i);
            v.put("TM-SERIAL-0" + i, "TMN" + i);
            v.put("GEAR-SERIAL-0" + i, "GBN" + i);
        }
        for (int i = 1; i <= 8; i++) v.put("BEAR-SERIAL-0" + i, "BRN" + i);
        return v;
    }

    /** every serial and every reading typed, all readings in the ranges of {@link ConfigTrackingCarGeometryDifferentialTest#RANGES} */
    static Map<String, String> complete() {
        Map<String, String> v = serials();
        v.putAll(ConfigTrackingCarGeometryDifferentialTest.everything());
        return v;
    }

    /** {@code base} with some entries replaced (a value "" leaves the box blank) */
    static Map<String, String> but(Map<String, String> base, String... kv) {
        Map<String, String> v = new LinkedHashMap<>(base);
        for (int i = 0; i < kv.length; i += 2) v.put(kv[i], kv[i + 1]);
        return v;
    }
}
