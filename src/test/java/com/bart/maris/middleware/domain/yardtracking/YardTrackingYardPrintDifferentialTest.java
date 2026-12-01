package com.bart.maris.middleware.domain.yardtracking;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.support.Differential;
import com.bart.maris.middleware.support.Parity;
import com.bart.maris.rules.yardtracking.YardPrintRules;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The Java rules of VHYT24I (yard car list hard copy) against the engine-run original, on randomized backends. */
class YardTrackingYardPrintDifferentialTest {
    static final int SEEDS = 300;
    static final List<String> POOL = Differential.literals("MRSYardTracking.RUIFunctions.egl", "VHYT24", "PRT01", "PRT02", "HY", "CY");

    static EngineYardTrackingYardPrintService oldApi(Differential d) {
        return new EngineYardTrackingYardPrintService(d.legacy(), d.messages(), Parity.bundle(), d.clock);
    }

    static YardTrackingYardPrintService newApi(Differential d) {
        return new YardTrackingYardPrintService(d.legacy(), d.messages());
    }

    @Test
    void theYardsAreTheScreens() {
        assertThat(YardPrintRules.YARDS).isEqualTo(new EngineYardTrackingYardPrintService(null, null, Parity.bundle(), null).yards());
    }

    @ParameterizedTest
    @CsvSource(value = {"HY", "cy", "XX", "''"})
    void options(String yard) {
        assertThat(Differential.compare(SEEDS, POOL, Map.of(), d -> oldApi(d).options(yard), d -> newApi(d).options(yard))).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(value = {"HY|PRT01", "DPX|PRT02", "PBX|P", "CY|PRT01", "RY|PRT01", "DY|PRT01", "MBX|PRT01", "SVB|PRT01", "SW|PRINTER-LONG-NAME",
            "HY|", "ZZ|PRT01"}, delimiter = '|')
    void print(String yard, String printer) {
        assertThat(Differential.compare(SEEDS, POOL, Map.of(), d -> { oldApi(d).print(yard, printer); return "ok"; },
                d -> { newApi(d).print(yard, printer); return "ok"; })).isEmpty();
    }
}
