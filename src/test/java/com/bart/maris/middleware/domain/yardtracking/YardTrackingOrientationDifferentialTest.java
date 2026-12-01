package com.bart.maris.middleware.domain.yardtracking;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.support.Differential;
import com.bart.maris.middleware.support.Parity;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The Java rules of VHYT13I (car orientation) against the engine-run original, on randomized backends. */
class YardTrackingOrientationDifferentialTest {
    static final int SEEDS = 300;
    static final List<String> POOL = Differential.literals("MRSYardTracking.RUIFunctions.egl", "VHYT13", "Y", "N", "<", ">", "(", ")", "1101", "1102", "HY");

    /** VHYT13A finds 3 cars (1101 with marks), VHYT13B answers < and > ; the rest (return codes, VHYT13E's checks) random */
    static final Map<String, Map<String, Map<String, Object>>> CARS = Map.of(
            "VHYT13A", Map.of("XDCONTROL", Map.of("urc", 0, "urowcnt", 3), "VHYT13A_DATA", Map.of("carFound", "Y", "dataRow", List.of(
                    Map.of("carAndOr", Map.of("lftOr", "<", "carNo", "1101", "rgtOr", "")), Map.of("carAndOr", Map.of("lftOr", "", "carNo", "1102", "rgtOr", ">")),
                    Map.of("carAndOr", Map.of("lftOr", "(", "carNo", "1103", "rgtOr", ""))))),
            "VHYT13B", Map.of("VHYT13B_DATA", Map.of("lftOrientationCd", "<", "rgtOrientationCd", ">")));

    /** CARS, with VHYT13E answering: the car did not change, it is in a consist, and the given end-car mark */
    static Map<String, Map<String, Map<String, Object>>> inConsist(String endCar) {
        Map<String, Map<String, Map<String, Object>>> m = new java.util.HashMap<>(CARS);
        m.put("VHYT13E", Map.of("XDCONTROL", Map.of("urc", 0), "VHYT13E_CRIT", Map.of("dbNotChg", "Y", "carInCon", "Y", "endCarInd", endCar)));
        return m;
    }

    static EngineYardTrackingOrientationService oldApi(Differential d) {
        return new EngineYardTrackingOrientationService(d.legacy(), d.messages(), Parity.bundle(), d.clock, "T1");
    }

    static YardTrackingOrientationService newApi(Differential d) {
        return new YardTrackingOrientationService(d.legacy(), d.messages(), "T1");
    }

    @ParameterizedTest
    @CsvSource(value = {"HY|T-10|1101", "HY|T-10|", "hy| t-10 |1102", "HY|T-10|9999", "|T-10|1101", "HY|T-10|11021"}, delimiter = '|')
    void orientation(String yard, String track, String car) {
        assertThat(Differential.compare(SEEDS, POOL, Map.of(), d -> oldApi(d).orientation(yard, track, car), d -> newApi(d).orientation(yard, track, car))).isEmpty();
        assertThat(Differential.compare(SEEDS / 3, POOL, CARS, d -> oldApi(d).orientation(yard, track, car), d -> newApi(d).orientation(yard, track, car))).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(value = {"HY|T-10|1101|>", "HY|T-10|1101|<", "HY|T-10|1102|<", "HY|T-10||>", "HY|T-10|1103|>", "HY|T-10|1101|X", "HY|T-10|1101|"}, delimiter = '|')
    void change(String yard, String track, String car, String mark) {
        assertThat(Differential.compare(SEEDS, POOL, Map.of(), d -> oldApi(d).change(yard, track, car, mark), d -> newApi(d).change(yard, track, car, mark))).isEmpty();
        assertThat(Differential.compare(SEEDS, POOL, CARS, d -> oldApi(d).change(yard, track, car, mark), d -> newApi(d).change(yard, track, car, mark))).isEmpty();
        for (String endCar : List.of("N", "Y", ""))
            assertThat(Differential.compare(SEEDS / 6, POOL, inConsist(endCar), d -> oldApi(d).change(yard, track, car, mark), d -> newApi(d).change(yard, track, car, mark))).isEmpty();
    }
}
