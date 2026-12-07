package com.bart.maris.middleware.domain.configtracking;

import static com.bart.maris.middleware.domain.configtracking.CarFixtures.*;
import static com.bart.maris.middleware.domain.configtracking.CarUpdates.values;
import static com.bart.maris.middleware.domain.configtracking.ConfigTrackingCarGeometryDifferentialTest.RANGES;
import static com.bart.maris.middleware.domain.configtracking.ConfigTrackingCarGeometryDifferentialTest.written;

import com.bart.maris.middleware.domain.configtracking.ConfigTrackingCarService.Change;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * VHCF01I Update with SERIAL ON, old against new: parts highlighted on a listed car (VHCF01IS-ON: SV-DA2, the axle with
 * its gears, bearings and wheels (V-WHEEL2), discs, motors (V-TM, or V-TM0 / V-TMX* on an A2 / B2 car), BUILD-2 and
 * SER-ON-X / VHCF01T), and a truck typed on a car without trucks (ON-TRUCK: VALID-0X / 0Y, BUILD-1X / 1Y / VHCF01Y).
 */
class ConfigTrackingCarOnDifferentialTest {
    static final String ON = "TRUCK,AXLE, MOTOR, DISC - SERIAL ON";

    static final Map<String, Map<String, Map<String, Object>>> FULL = ConfigTrackingCarDifferentialTest.FULL,
            PARTLY = ConfigTrackingCarDifferentialTest.PARTLY, GAPS = ConfigTrackingCarDifferentialTest.GAPS;

    /** GAPS as an AC car of type B2 (motors checked by V-TM0 / V-TMX*) */
    static final Map<String, Map<String, Map<String, Object>>> GAPS_AC = with(GAPS, "VHCF01A", ConfigTrackingCarDifferentialTest.car("B2", "AC"));

    /** a DC car with both trucks but axle 1, discs 1 and 2, TMs 1, 2 and 4 and wheel 1 missing */
    static final Map<String, Map<String, Map<String, Object>>> HOLES;
    static {
        List<Object> rows = new java.util.ArrayList<>(ConfigTrackingCarDifferentialTest.carRows());
        rows.removeIf(r -> List.of("AX1", "BD1", "BD2", "TM1", "TM2", "TM4", "WH1").contains(((Map<?, ?>) r).get("cmpntSerialNo")));
        HOLES = Map.of("VHCF01A", ConfigTrackingCarDifferentialTest.car("C1", "DC"), "VHCF01B", Map.of("XDCONTROL",
                ConfigTrackingCarDifferentialTest.m("urc", 0, "urowcnt", rows.size()), "VHCF01B_DATA",
                ConfigTrackingCarDifferentialTest.m("dataRow", rows, "finalEmplNo", "12345", "finalShopLoc", "HY")),
                "VHCF01C", ConfigTrackingCarDifferentialTest.DETAIL);
    }

    /**
     * listed cars with parts missing: List marks each empty position as clicked (INIT2-C), so a serial typed there is
     * put on (GAPS lacks axle 2, disc 3, TM 4, wheel 5; PARTLY has no parts under truck Y)
     */
    static final List<Map<String, Map<String, Map<String, Object>>>> LISTED = List.of(
            Map.of(),
            with(GAPS, "VHCF01P", RANGES, "VHCF01D", D_DB, "VHCF01H", H_FOUND, "VHCF01J", J_NEXT, "VHCF01K", K_FOUND, "VHCF01L", L_FOUND,
                    "VHCF01M", M_FOUND, "VHCF01N", N_BOTH, "VHCF01Q", written(0), "VHCF01T", written(0)),
            with(GAPS, "VHCF01P", RANGES, "VHCF01D", D_NEW, "VHCF01H", H_NONE, "VHCF01J", J_NEXT, "VHCF01K", K_NONE, "VHCF01L", L_NONE,
                    "VHCF01M", M_ELSEWHERE, "VHCF01N", N_SWAPPED, "VHCF01T", written(8)),
            with(GAPS_AC, "VHCF01P", RANGES, "VHCF01D", D_PARENT, "VHCF01K", K_FOUND, "VHCF01M", M_NONE, "VHCF01N", N_ONE, "VHCF01T", written(4)),
            with(PARTLY, "VHCF01P", RANGES, "VHCF01D", D_DB, "VHCF01H", H_FOUND, "VHCF01K", K_FOUND, "VHCF01L", L_FOUND, "VHCF01M", M_FOUND,
                    "VHCF01N", N_BOTH, "VHCF01Q", written(0), "VHCF01T", written(0)),
            with(GAPS, "VHCF01P", RANGES, "VHCF01D", D_CAR, "VHCF01Q", written(0)),
            with(GAPS_AC, "VHCF01P", RANGES, "VHCF01D", D_SRP),
            with(PARTLY, "VHCF01D", D_BARE, "VHCF01Q", written(0), "VHCF01N", N_NONE),
            with(GAPS, "VHCF01D", D_NONE),
            with(FULL, "VHCF01P", RANGES, "VHCF01D", D_DB));

    /** HOLES: a blank position next to a typed one is taken as an exception (EXP-TM / EXP-DISC), axle 1 must already exist (EXPX) */
    static final List<Map<String, Map<String, Map<String, Object>>>> HOLED = List.of(
            Map.of(),
            with(HOLES, "VHCF01P", RANGES, "VHCF01D", D_NEW, "VHCF01Q", written(0), "VHCF01T", written(0)),
            with(HOLES, "VHCF01P", RANGES, "VHCF01D", D_DB, "VHCF01H", H_NONE, "VHCF01J", J_NEXT, "VHCF01K", K_FOUND, "VHCF01L", L_FOUND,
                    "VHCF01M", M_FOUND, "VHCF01N", N_SWAPPED, "VHCF01Q", written(8), "VHCF01T", written(0)),
            with(HOLES, "VHCF01A", ConfigTrackingCarDifferentialTest.car("A2", "AC"), "VHCF01P", RANGES, "VHCF01D", D_DB, "VHCF01Q", written(0),
                    "VHCF01T", written(4)));

    static final List<Change> HOLED_CASES = List.of(
            on("X", values("AXLE-SERIAL-01", "NEWAX1", "FLANGE-1", "2.0", "DIAMETER-1", "30")),
            on("X", values("DISC-SERIAL-02", "NEWBD2", "DISC-2-ANVIL", "0.02", "DISC-2-PISTON", "0.03")),
            on("X", values("TM-SERIAL-02", "NEWTM2")),
            on("X", values("TM-SERIAL-01", "NEWTM1", "DC-READING-TIR-1A", "0.2", "DC-READING-TIR-1B", "0.2", "DC-READING-TIR-1C", "0.2")),
            on("Y", values("TM-SERIAL-04", "NEWTM4", "DISC-SERIAL-01", "NEWBD1")),
            on("X", values("AXLE-SERIAL-01", "NEWAX1", "DISC-SERIAL-01", "NEWBD1", "DISC-SERIAL-02", "NEWBD2", "TM-SERIAL-01", "NEWTM1",
                    "TM-SERIAL-02", "NEWTM2", "TM-SERIAL-04", "NEWTM4")));

    /** cars without trucks: a truck and its parts typed */
    static final List<Map<String, Map<String, Map<String, Object>>>> BARE = List.of(
            Map.of(),
            with(bare("C1", "DC"), "VHCF01Y", written(0)),
            with(bare("A2", "AC"), "VHCF01Y", written(4)),
            with(bare("K2", "DC"), "VHCF01Y", written(8)),
            with(bare("D1", "DC")));

    static Change on(String truck, Map<String, String> values, String... parts) {
        return new Change("1101", ON, truck, values, List.of(parts), "12345", "DY");     // not the car's home yard
    }

    /** truck X's (or Y's) serial and its parts typed */
    static Map<String, String> truck(boolean x, String... blank) {
        Map<String, String> v = new LinkedHashMap<>();
        String t = x ? "X" : "Y";
        int a = x ? 1 : 3;
        v.put(t + "-TRUCK-SERIAL", "TRK" + t + "9");
        for (int i = a; i <= a + 1; i++) {
            v.put("AXLE-SERIAL-0" + i, "AXN" + i);
            v.put("DISC-SERIAL-0" + i, "BDN" + i);
            v.put("TM-SERIAL-0" + i, "TMN" + i);
        }
        for (String b : blank) v.put(b, "");
        return v;
    }

    static final List<Change> LISTED_CASES = List.of(
            // nothing typed into an empty position
            on("X", Map.of()),
            // GAPS: axle 2 (its wheels, gears, bearings), disc 3, TM 4, alone and together
            on("X", values("AXLE-SERIAL-02", "NEWAX2", "FLANGE-3", "2.0", "FLANGE-4", "2.5", "DIAMETER-3", "30.5", "DIAMETER-4", "31")),
            on("X", values("AXLE-SERIAL-02", "NEWAX2", "FLANGE-3", "1.3", "DIAMETER-4", "40")),
            on("Y", values("DISC-SERIAL-03", "NEWBD3", "DISC-3-ANVIL", "0.02", "DISC-3-PISTON", "0.03")),
            on("Y", values("TM-SERIAL-04", "NEWTM4", "DC-READING-TIR-4A", "0.2", "DC-READING-TIR-4B", "0.2", "DC-READING-TIR-4C", "0.2")),
            on("Y", values("AXLE-SERIAL-02", "NEWAX2", "DISC-SERIAL-03", "NEWBD3", "TM-SERIAL-04", "NEWTM4")),
            // PARTLY: everything under truck Y
            on("Y", values("AXLE-SERIAL-03", "NEWAX3", "AXLE-SERIAL-04", "NEWAX4", "DISC-SERIAL-03", "NEWBD3", "DISC-SERIAL-04", "NEWBD4",
                    "TM-SERIAL-03", "NEWTM3", "TM-SERIAL-04", "NEWTM4")),
            on("X", values("AXLE-SERIAL-03", "NEWAX3", "AXLE-SERIAL-04", "NEWAX3")),
            on("Y", values("TM-SERIAL-03", "NEWTM3", "TM-SERIAL-04", "NEWTM3", "DISC-SERIAL-04", "BD1")),
            // the same serial as a listed part, a serial typed over a listed one
            on("X", values("AXLE-SERIAL-02", "AX1", "AXLE-SERIAL-01", "AXZ")),
            new Change("1101", ON, "X", values("AXLE-SERIAL-02", "NEWAX2"), List.of(), " ", "HY"));

    static final List<Change> BARE_CASES = List.of(
            on("X", truck(true)),
            on("Y", truck(false)),
            on("X", truck(true, "AXLE-SERIAL-02")),
            on("X", truck(true, "DISC-SERIAL-01", "TM-SERIAL-02")),
            on("Y", truck(false, "Y-TRUCK-SERIAL")),
            on("Y", truck(false, "TM-SERIAL-03", "DISC-SERIAL-04")),
            new Change("1101", ON, "Y", truck(false), List.of(), "12345", null));

    static List<Integer> listed() {
        return java.util.stream.IntStream.range(0, LISTED_CASES.size()).boxed().toList();
    }

    static List<Integer> holedCases() {
        return java.util.stream.IntStream.range(0, HOLED_CASES.size()).boxed().toList();
    }

    static List<Integer> bareCases() {
        return java.util.stream.IntStream.range(0, BARE_CASES.size()).boxed().toList();
    }

    @ParameterizedTest
    @MethodSource("listed")
    void onListedCar(int i) {
        CarUpdates.same(LISTED, LISTED_CASES.get(i), 12);
    }

    @ParameterizedTest
    @MethodSource("holedCases")
    void onHoles(int i) {
        CarUpdates.same(HOLED, HOLED_CASES.get(i), 15);
    }

    @ParameterizedTest
    @MethodSource("bareCases")
    void onTruck(int i) {
        CarUpdates.same(BARE, BARE_CASES.get(i), 15);
    }
}
