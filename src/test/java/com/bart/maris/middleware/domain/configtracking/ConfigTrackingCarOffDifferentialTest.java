package com.bart.maris.middleware.domain.configtracking;

import static com.bart.maris.middleware.domain.configtracking.CarUpdates.values;

import com.bart.maris.middleware.domain.configtracking.ConfigTrackingCarService.Change;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** VHCF01I Update with SERIAL OFF (and the checks every Update makes first), old against new. */
class ConfigTrackingCarOffDifferentialTest {
    static final String OFF = "TRUCK,AXLE, MOTOR, DISC - SERIAL OFF";
    static final List<Map<String, Map<String, Map<String, Object>>>> FIXTURES = List.of(Map.of(), ConfigTrackingCarDifferentialTest.FULL,
            ConfigTrackingCarDifferentialTest.PARTLY, ConfigTrackingCarDifferentialTest.GAPS);

    static final List<Change> CASES = List.of(
            new Change("1101", OFF, "X", Map.of(), List.of(), null, null),
            new Change("1101", OFF, "X", Map.of(), List.of("AXLE1"), "12345", "HY"),
            new Change("1101", OFF, "X", Map.of(), List.of(), "12345", "CY"),
            new Change("1101", OFF, "X", Map.of(), List.of("TRUCK1", "AXLE1", "AXLE2", "DISC1", "DISC2", "TM1", "TM2"), "12345", "DY"),
            new Change("1101", OFF, "Y", Map.of(), List.of("TRUCK2", "AXLE3", "AXLE4", "DISC3", "DISC4", "TM3", "TM4"), "12345", "RY"),
            new Change("1101", OFF, "X", Map.of(), List.of("TRUCK1", "TRUCK1", "AXLE1", "TM4", "DISC3", "AXLE1"), "12345", "HY"),
            new Change("1101", OFF, "Y", values("AXLE-SERIAL-01", "NEWAX"), List.of("AXLE3", "TRUCK2"), " ", "HY"),
            new Change("1101", "NO ACTION SELECTED", "X", Map.of(), List.of(), "12345", "HY"),
            new Change("1101", "LIST DATA", "X", Map.of(), List.of("AXLE1"), "12345", "HY"));

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 3, 4, 5, 6, 7, 8})
    void update(int i) {
        CarUpdates.same(FIXTURES, CASES.get(i));
    }
}
