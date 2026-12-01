package com.bart.maris.middleware.domain.yardtracking;

import static com.bart.maris.middleware.domain.yardtracking.YardTrackingOverridesDifferentialTest.all;
import static com.bart.maris.middleware.domain.yardtracking.YardTrackingOverridesDifferentialTest.newApi;
import static com.bart.maris.middleware.domain.yardtracking.YardTrackingOverridesDifferentialTest.oldApi;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The Java rules of VHYT34I against the engine-run original, on randomized backends (fixtures in
 * {@link YardTrackingOverridesDifferentialTest}): the window as it opens (with a date change), a train and its arrival
 * (VHYT34J / K / L / M) and Single Train Override (VHYT34G).
 */
class YardTrackingOverridesWindowDifferentialTest {
    static final int SEEDS = 60;

    @ParameterizedTest
    @CsvSource(value = {"HY||G1", "hy |11-20-2026|G1", "|11-15-2026|", "HY|2026-11-20|G1", "HY|1x-20-20zz|G1", "HY|11-14-2026|G1"}, delimiter = '|')
    void window(String yard, String date, String group) {
        all(SEEDS / 2, d -> oldApi(d).window(yard, date, group), d -> newApi(d).window(yard, date, group));
    }

    @ParameterizedTest
    @CsvSource(value = {"|201|", "|201|09.10.00", "11-20-2026|3051|17.20.00", "|201|12.00.00", "|201|99.99.99", "|999|"}, delimiter = '|')
    void train(String date, String train, String arrival) {
        all(SEEDS, d -> oldApi(d).train("HY", date, train, arrival, "G1"), d -> newApi(d).train("HY", date, train, arrival, "G1"));
    }

    @ParameterizedTest
    @CsvSource(value = {"|201|09.10.00|true|true|true|true", "|201|17.20.00|true|false|false|true", "11-20-2026|3051|12.00.00|false|true|true|false",
            "|201||true|true|true|true", "|201|17.20.00|false|false|false|false"}, delimiter = '|')
    void singleOverride(String date, String train, String arrival, boolean bc, boolean mc, boolean bs, boolean ms) {
        all(SEEDS, d -> oldApi(d).singleOverride("HY", date, new EngineYardTrackingOverridesService.SingleOverride(train, arrival, bc, mc, bs, ms), "G1"),
                d -> newApi(d).singleOverride("HY", date, new YardTrackingOverridesService.SingleOverride(train, arrival, bc, mc, bs, ms), "G1"));
    }
}
