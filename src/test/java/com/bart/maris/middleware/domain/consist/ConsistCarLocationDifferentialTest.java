package com.bart.maris.middleware.domain.consist;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.support.Differential;
import com.bart.maris.middleware.support.Parity;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The Java rules of VHCY01I (change yard) against the engine-run original, on randomized backends. */
class ConsistCarLocationDifferentialTest {
    static final int SEEDS = 300;
    static final List<String> POOL = Differential.literals("MRSVehicleConsist.RUIFunctions.egl", "VHCY01",
            "D", "T", "M", "A2", "B2", "D1", "K1", "M1", "C", "Y", "N", "SW", "CON", "SHP", "YRD", "T-95", "HY", "CY", "RY", "$", "1101", "$1101");

    /** VHCY1A1 lists HY, CY and RY; VHCY1A4 finds a movable car type (the rest random) */
    static final Map<String, Map<String, Map<String, Object>>> MOVABLE = Map.of(
            "VHCY1A1", Map.of("VHCY1A1_DATA", Map.of("vagenIndex", 3, "dataRow", List.of(
                    Map.of("loc", "HY", "vagenTable", "YRD"), Map.of("loc", "CY", "vagenTable", "SHP"), Map.of("loc", "RY", "vagenTable", "YRD")))),
            "VHCY1A4", Map.of("VHCY1A4_DATA", movable()));

    static Map<String, Object> movable() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("carType", "A2");
        m.put("carNo", "1101");
        m.put("shopLocInd", "N");
        m.put("yrdLocInd", "N");
        m.put("currLoc", "DP");
        return m;
    }

    static EngineConsistCarLocationService oldApi(Differential d) {
        return new EngineConsistCarLocationService(new ConsistRuleScreens(Parity.bundle(), d.legacy(), d.messages(), d.clock, "MARIS-UI"));
    }

    static ConsistCarLocationService newApi(Differential d) {
        return new ConsistCarLocationService(d.legacy());
    }

    @ParameterizedTest
    @CsvSource(value = {"GRP1|1101", "GRP1|$1101", "GRP1| 1102 ", "GRP1|$", "GRP1|1101234", "LONGGROUP99|11"}, delimiter = '|')
    void car(String group, String car) {
        assertThat(Differential.compare(SEEDS, POOL, Map.of(), d -> oldApi(d).car(group, car), d -> newApi(d).car(group, car))).isEmpty();
        assertThat(Differential.compare(SEEDS, POOL, MOVABLE, d -> oldApi(d).car(group, car), d -> newApi(d).car(group, car))).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(value = {"GRP1|1101|HY", "GRP1|1101|CY", "GRP1|$1101|RY", "GRP1|1101|SW", "GRP1|1101|", "GRP1|1101|DP", "GRP1|1101|XX",
            "GRP1|1101|HYWD1"}, delimiter = '|')
    void move(String group, String car, String location) {
        assertThat(Differential.compare(SEEDS, POOL, Map.of(), d -> oldApi(d).move(group, car, location), d -> newApi(d).move(group, car, location))).isEmpty();
        assertThat(Differential.compare(SEEDS, POOL, MOVABLE, d -> oldApi(d).move(group, car, location), d -> newApi(d).move(group, car, location))).isEmpty();
    }
}
