package com.bart.maris.middleware.domain.configtracking;

import static com.bart.maris.middleware.domain.configtracking.CarUpdates.values;
import static com.bart.maris.middleware.domain.configtracking.ConfigTrackingCarDifferentialTest.m;

import com.bart.maris.middleware.domain.configtracking.ConfigTrackingCarService.Change;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * VHCF01I Update with GEOMETRY DATA (VHCF01IS-GEO: SV-DA3_1 .. 5, BUILD-3 / VHCF01U, LIST3), old against new: readings
 * typed valid, out of the VHCF01P ranges, unchanged, blank, not a number, flanges not ending in .0 / .5, employee and
 * location given or not, for truck X and Y, on fixed and random backends.
 */
class ConfigTrackingCarGeometryDifferentialTest {
    static final String GEO = "GEOMETRY DATA";

    static BigDecimal d(String s) {
        return new BigDecimal(s);
    }

    /** VHCF01P: the measurement ranges */
    static final Map<String, Map<String, Object>> RANGES = Map.of("XDCONTROL", m("urc", 0), "VHCF01P_DATA", m(
            "anvilValidFrom", d("0.005"), "anvilValidTo", d("0.050"), "pistonValidFrom", d("0.010"), "pistonValidTo", d("0.400"),
            "readTirAValidFrom", d("0.000"), "readTirAValidTo", d("0.500"), "readTirBValidFrom", d("0.100"), "readTirBValidTo", d("0.500"),
            "readTirCValidFrom", d("0.000"), "readTirCValidTo", d("0.300"), "readMtbtAValidFrom", d("0.0000"), "readMtbtAValidTo", d("0.5000"),
            "readMtbtBValidFrom", d("0.0010"), "readMtbtBValidTo", d("0.5000"), "readMtbtCValidFrom", d("0.0000"), "readMtbtCValidTo", d("0.2500"),
            "flangeValidFrom", d("1.000"), "flangeValidTo", d("3.000"), "diameterValidFrom", d("28.000"), "diameterValidTo", d("32.500")));

    static Map<String, Map<String, Object>> written(int urc) {
        return Map.of("XDCONTROL", m("urc", urc, "umsgcode", "VH0001"));
    }

    static Map<String, Map<String, Map<String, Object>>> with(Map<String, Map<String, Map<String, Object>>> base, Object... kv) {
        Map<String, Map<String, Map<String, Object>>> out = new HashMap<>(base);
        for (int i = 0; i < kv.length; i += 2) {
            @SuppressWarnings("unchecked")
            Map<String, Map<String, Object>> v = (Map<String, Map<String, Object>>) kv[i + 1];
            out.put((String) kv[i], v);
        }
        return out;
    }

    static final Map<String, Map<String, Map<String, Object>>> FULL = ConfigTrackingCarDifferentialTest.FULL,
            PARTLY = ConfigTrackingCarDifferentialTest.PARTLY;

    /** random, both trucks written fine, one truck written fine, the writing refused (8 / 100), ranges at random */
    static final List<Map<String, Map<String, Map<String, Object>>>> FIXTURES = List.of(Map.of(),
            with(FULL, "VHCF01P", RANGES, "VHCF01U", written(0)),
            with(PARTLY, "VHCF01P", RANGES, "VHCF01U", written(4)),
            with(FULL, "VHCF01P", RANGES, "VHCF01U", written(8)),
            with(FULL, "VHCF01P", RANGES, "VHCF01U", written(100), "VHCF01B", Map.of("XDCONTROL", m("urc", 100, "urowcnt", 0))),
            with(FULL, "VHCF01U", written(0)));

    /** every reading changed and in range: 48 rows for VHCF01IW-SV3's 36 */
    static Map<String, String> everything() {
        Map<String, String> v = new LinkedHashMap<>();
        for (int i = 1; i <= 4; i++) {
            v.put("DISC-" + i + "-ANVIL", "0.02" + i);
            v.put("DISC-" + i + "-PISTON", "0.03" + i);
            for (String c : List.of("A", "B", "C")) {
                v.put("DC-READING-TIR-" + i + c, "0.2" + i);
                v.put("DC-READING-MTBT-" + i + c, "0.1" + i);
            }
        }
        for (int i = 1; i <= 8; i++) {
            v.put("FLANGE-" + i, i % 2 == 0 ? "2.5" : "2.0");
            v.put("DIAMETER-" + i, "30." + i);
        }
        return v;
    }

    static Change geo(String truck, Map<String, String> values) {
        return new Change("1101", GEO, truck, values, List.of(), "12345", "HY");
    }

    static final List<Change> CASES = List.of(
            // nothing changed
            geo("X", Map.of()),
            geo("Y", Map.of()),
            // wheels: valid, flange not .0/.5, flange out of range, diameter out of range, blank, not a number
            geo("X", values("FLANGE-1", "1.5")),
            geo("Y", values("FLANGE-2", "1.3", "DIAMETER-2", "29.75")),
            geo("X", values("FLANGE-3", "9.0", "DIAMETER-4", "40")),
            geo("Y", values("FLANGE-4", "3.7", "DIAMETER-1", "27")),
            geo("X", values("FLANGE-1", "", "DIAMETER-3", " ")),
            geo("Y", values("FLANGE-2", "abc", "DIAMETER-2", "x1")),
            geo("X", values("FLANGE-5", "2.5", "FLANGE-6", "2.25", "DIAMETER-7", "31", "DIAMETER-8", "33", "FLANGE-8", "0.5")),
            // an error in wheels 1..4 stops wheels 5..8
            geo("X", values("FLANGE-1", "1.1", "FLANGE-7", "2.0", "DIAMETER-6", "29")),
            // discs: valid, piston out (shows the anvil range), anvil out, then motors / wheels skipped
            geo("X", values("DISC-1-ANVIL", "0.02", "DISC-2-PISTON", "0.2")),
            geo("Y", values("DISC-3-PISTON", "0.5", "DISC-4-ANVIL", "0.9", "DC-READING-TIR-3A", "0.1", "FLANGE-5", "2.0")),
            geo("X", values("DISC-1-ANVIL", "0.001", "DISC-1-PISTON", "0.001", "DISC-2-ANVIL", "abc", "DISC-2-PISTON", "")),
            // motors
            geo("X", values("DC-READING-TIR-1A", "0.2", "DC-READING-MTBT-1A", "0.12", "DC-READING-TIR-2B", "0.05", "DC-READING-MTBT-2C", "0.9")),
            geo("Y", values("DC-READING-TIR-3C", "0.25", "DC-READING-MTBT-3B", "0.0005", "DC-READING-TIR-4A", "0.6", "DC-READING-MTBT-4A", "0.3",
                    "DC-READING-TIR-4B", "0.3", "DC-READING-MTBT-4C", "0.2")),
            geo("X", values("DC-READING-TIR-1B", "0.01", "FLANGE-1", "2.0")),
            geo("Y", values("DC-READING-TIR-1C", "x", "DC-READING-MTBT-2B", " ", "DIAMETER-5", "30")),
            // unchanged values typed again
            geo("X", values("FLANGE-1", "1.2", "DIAMETER-1", "30.125", "DISC-1-ANVIL", "0.010", "DISC-1-PISTON", "0.020",
                    "DC-READING-TIR-1A", "0.001", "DC-READING-MTBT-1A", "0.0023")),
            // everything changed (more rows than VHCF01IW-SV3 holds)
            geo("X", everything()),
            geo("Y", everything()),
            // employee / location missing
            new Change("1101", GEO, "X", values("FLANGE-1", "1.5"), List.of(), null, "HY"),
            new Change("1101", GEO, "Y", values("FLANGE-1", "1.5"), List.of(), "12345", null),
            new Change("1101", GEO, "X", values("FLANGE-1", "1.5"), List.of(), " ", " "),
            new Change("1101", GEO, "Y", values("DISC-1-ANVIL", "0.02"), List.of("AXLE1"), "54321", "CY"));

    static List<Integer> cases() {
        return java.util.stream.IntStream.range(0, CASES.size()).boxed().toList();
    }

    @ParameterizedTest
    @MethodSource("cases")
    void update(int i) {
        CarUpdates.same(FIXTURES, CASES.get(i), 20);
    }
}
