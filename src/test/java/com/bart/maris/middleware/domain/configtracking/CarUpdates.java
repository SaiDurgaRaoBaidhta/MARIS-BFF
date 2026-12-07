package com.bart.maris.middleware.domain.configtracking;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.domain.configtracking.ConfigTrackingCarService.Change;
import com.bart.maris.middleware.support.Differential;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Update cases of VHCF01I run on both sides (the engine-run original and the Java rules) for the differential tests. */
final class CarUpdates {
    private CarUpdates() {}

    static final int SEEDS = 40;

    static Map<String, String> values(String... kv) {
        Map<String, String> out = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) out.put(kv[i], kv[i + 1]);
        return out;
    }

    /** List, the changes and Update, old against new, on each fixture */
    static void same(List<Map<String, Map<String, Map<String, Object>>>> fixtures, Change c) {
        same(fixtures, c, SEEDS);
    }

    static void same(List<Map<String, Map<String, Map<String, Object>>>> fixtures, Change c, int seeds) {
        for (var fixed : fixtures) {
            assertThat(Differential.compare(seeds, ConfigTrackingCarDifferentialTest.POOL, fixed,
                    d -> ConfigTrackingCarDifferentialTest.oldApi(d).update("G", c), d -> ConfigTrackingCarDifferentialTest.newApi(d).update("G", c)))
                    .as("fixture %s", fixtures.indexOf(fixed)).isEmpty();
        }
    }
}
