package com.bart.maris.middleware.domain.yardtracking;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.support.Differential;
import com.bart.maris.middleware.support.Parity;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** The Java rules of VHYT31I / VHYT23I / VHYT22I against the engine-run original, on randomized backends. */
class YardTrackingShopActivityDifferentialTest {
    static final int SEEDS = 400;
    static final List<String> POOL = Differential.literals("MRSYardTracking.RUIFunctions.egl", "VHYT31I",
            "HY", "CY", "RY", "ALL", "11-14-2026", "2026-11-14", "2026-11-13", "<", ">", "PRT01", "PRT02");
    /** VHYT31A lists HY, CY and ALL (so a chosen yard is found); the rest stays random */
    static final Map<String, Map<String, Map<String, Object>>> YARDS = Map.of("VHYT31A", Map.of("VHYT31A_DATA", Map.of("dataRow", List.of(
            Map.of("yard", Map.of("yrd", "HY", "yrdDesc", "HAYWARD")), Map.of("yard", Map.of("yrd", "CY", "yrdDesc", "CONCORD")),
            Map.of("yard", Map.of("yrd", "ALL", "yrdDesc", "ALL YARDS"))))));

    static EngineYardTrackingShopActivityService oldApi(Differential d) {
        return new EngineYardTrackingShopActivityService(d.legacy(), Parity.bundle(), d.clock);
    }

    static YardTrackingShopActivityService newApi(Differential d) {
        return new YardTrackingShopActivityService(d.legacy(), d.clock);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "HY", "ALL", "hy ", "TOOLONG"})
    void options(String yard) {
        assertThat(Differential.compare(SEEDS, POOL, Map.of(), d -> oldApi(d).options(yard), d -> newApi(d).options(yard))).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(value = {"HY|", "HY|11-14-2026", "CY|2026-11-14", "ALL|11-14-2026", "HY|1114", "HY|11-14-2026-EXTRA", "RY|", "|"}, delimiter = '|')
    void list(String yard, String date) {
        assertThat(Differential.compare(SEEDS, POOL, YARDS, d -> oldApi(d).list(yard, date), d -> newApi(d).list(yard, date))).isEmpty();
        assertThat(Differential.compare(SEEDS / 4, POOL, Map.of(), d -> oldApi(d).list(yard, date), d -> newApi(d).list(yard, date))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(ints = {0})
    void printers(int unused) {
        assertThat(Differential.compare(SEEDS, POOL, Map.of(), d -> oldApi(d).printers(), d -> newApi(d).printers())).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(value = {"HY|11-14-2026|1", "ALL|2026-11-14|2", "hy||3", "HY|11-14-2026|0", "HY|11-14-2026|9"}, delimiter = '|')
    void printActivity(String yard, String date, int printer) {
        assertThat(Differential.compare(SEEDS, POOL, Map.of(), d -> oldApi(d).printActivity(yard, date, printer),
                d -> newApi(d).printActivity(yard, date, printer))).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(value = {"1101|1", " 1102 |2", "|1", "11011|3", "1101|7"}, delimiter = '|')
    void printCarHistory(String car, int printer) {
        assertThat(Differential.compare(SEEDS, POOL, Map.of(), d -> oldApi(d).printCarHistory(car, printer),
                d -> newApi(d).printCarHistory(car, printer))).isEmpty();
    }
}
