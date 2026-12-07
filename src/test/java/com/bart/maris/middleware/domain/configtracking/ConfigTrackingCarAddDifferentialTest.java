package com.bart.maris.middleware.domain.configtracking;

import static com.bart.maris.middleware.domain.configtracking.CarFixtures.*;
import static com.bart.maris.middleware.domain.configtracking.ConfigTrackingCarGeometryDifferentialTest.written;

import com.bart.maris.middleware.domain.configtracking.ConfigTrackingCarService.Change;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * VHCF01I Update on a car without trucks (VHCF01IS-ADD: VALID-0 with V2-DISC / V2-TM / V2-WHEEL, VALID-1 with V-TRUCK,
 * the axle, disc, TM, wheel, gear and bearing checks, BUILD-1 / VHCF01F), old against new: every serial typed or some
 * blank or the same, readings in and out of range, serials new, in the database, under a truck, on another car or
 * scrapped, wheels / gears / bearings found or not, the build going through or refused.
 */
class ConfigTrackingCarAddDifferentialTest {
    static final String NONE = "NO ACTION SELECTED";

    static final List<Map<String, Map<String, Map<String, Object>>>> FIXTURES = List.of(
            Map.of(),
            with(bare("C2", "DC")),
            with(bare("C1", "DC"), "VHCF01D", D_NEW, "VHCF01H", H_FOUND, "VHCF01J", J_NEXT, "VHCF01K", K_FOUND, "VHCF01L", L_FOUND,
                    "VHCF01M", M_FOUND, "VHCF01N", N_BOTH, "VHCF01Q", written(0), "VHCF01F", written(0)),
            with(bare("K1", "DC"), "VHCF01D", D_DB, "VHCF01H", H_NONE, "VHCF01J", J_NEXT, "VHCF01K", K_NONE, "VHCF01L", L_NONE,
                    "VHCF01M", M_ELSEWHERE, "VHCF01N", N_SWAPPED, "VHCF01Q", written(0), "VHCF01F", written(4)),
            with(bare("A2", "AC"), "VHCF01D", D_PARENT, "VHCF01H", H_FOUND, "VHCF01K", K_FOUND, "VHCF01L", L_NONE,
                    "VHCF01M", M_NONE, "VHCF01N", N_ONE, "VHCF01F", written(8)),
            with(bare("L1", "DC"), "VHCF01D", D_BARE, "VHCF01Q", written(0), "VHCF01K", K_NONE, "VHCF01N", N_NONE, "VHCF01F", written(0)),
            with(bare("D1", "DC"), "VHCF01D", D_DB, "VHCF01H", H_FOUND, "VHCF01J", J_NEXT, "VHCF01K", K_FOUND, "VHCF01L", L_FOUND,
                    "VHCF01M", M_FOUND, "VHCF01N", N_BOTH, "VHCF01F", written(8)),
            with(bare("E1", "DC"), "VHCF01D", D_CAR),
            with(bare("M1", "DC"), "VHCF01D", D_SRP),
            with(bare("B2", "AC"), "VHCF01D", D_NONE));

    static Change add(Map<String, String> values) {
        return new Change("1101", NONE, "X", values, List.of(), "12345", "HY");
    }

    static final List<Change> CASES = List.of(
            // everything typed and in range
            add(complete()),
            new Change("1101", NONE, "Y", complete(), List.of(), "54321", "CY"),
            // serials only (the readings 0: out of range)
            add(serials()),
            // blanks: TM 3 (its own message), a truck and an axle, a disc
            add(but(complete(), "TM-SERIAL-03", "")),
            add(but(complete(), "X-TRUCK-SERIAL", "", "AXLE-SERIAL-02", "")),
            add(but(complete(), "DISC-SERIAL-01", "", "TM-SERIAL-04", "")),
            add(but(complete(), "DISC-SERIAL-04", "")),
            // the same serials
            add(but(complete(), "Y-TRUCK-SERIAL", "TRKX9")),
            add(but(complete(), "AXLE-SERIAL-03", "AXN1")),
            add(but(complete(), "DISC-SERIAL-04", "BDN2")),
            // readings out of range: disc, motor, wheel flange (.0 / .5 and range), diameter
            add(but(complete(), "DISC-2-ANVIL", "0.9", "DISC-3-PISTON", "0.001")),
            add(but(complete(), "DC-READING-TIR-1A", "0.9", "DC-READING-MTBT-2C", "0.9", "DC-READING-TIR-3B", "0.01")),
            add(but(complete(), "FLANGE-1", "1.3", "FLANGE-6", "9.0")),
            add(but(complete(), "DIAMETER-3", "40", "DIAMETER-8", "1")),
            // nothing typed, employee / location missing
            add(Map.of()),
            new Change("1101", NONE, "X", complete(), List.of(), " ", "HY"));

    static List<Integer> cases() {
        return java.util.stream.IntStream.range(0, CASES.size()).boxed().toList();
    }

    @ParameterizedTest
    @MethodSource("cases")
    void update(int i) {
        CarUpdates.same(FIXTURES, CASES.get(i), 12);
    }
}
