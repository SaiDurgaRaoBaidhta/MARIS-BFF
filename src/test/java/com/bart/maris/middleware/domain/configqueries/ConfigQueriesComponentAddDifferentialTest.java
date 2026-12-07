package com.bart.maris.middleware.domain.configqueries;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.support.Differential;
import com.bart.maris.middleware.support.Parity;
import com.bart.maris.rules.config.ComponentAddRules;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The Java rules of VHCF21I (add a component serial) against the engine-run original, on randomized backends. */
class ConfigQueriesComponentAddDifferentialTest {
    static final int SEEDS = 200;
    static final String TERMINAL = "MARIS-UI";
    static final List<String> POOL = Differential.literals("MRSConfigurTrackQuery.RUIFunctions.egl", "VHCF21",
            "BEARING", "AXLE", "T", "W", "Y", "N", "STO", "11-14-2026", "01-02-1989", "13-40-2026", "12-01-2030", "AB-CD-12345", "SER123");

    /** VHCF21C does not find the serial (URC 100), so the add runs; the rest stays random */
    static final Map<String, Map<String, Map<String, Object>>> NEW_SERIAL = Map.of("VHCF21C", Map.of("XDCONTROL", Map.of("urc", 100)),
            "VHCF21A", Map.of("VHCF21A_DATA", Map.of("dataRow", List.of(Map.of("cmpntEquipType", "AXLE"), Map.of("cmpntEquipType", "BEARING")))),
            "VHCF21B", Map.of("VHCF21B_DATA", Map.of("dataRow", List.of(Map.of("stockNoL", "AB-CD-12345"), Map.of("stockNoL", "12-34-56789")))));

    static EngineConfigQueriesComponentAddService oldApi(Differential d) {
        return new EngineConfigQueriesComponentAddService(new ConfigQueriesRuleScreens(Parity.bundle(), d.legacy(), d.messages(), d.clock, TERMINAL));
    }

    static ConfigQueriesComponentAddService newApi(Differential d) {
        return new ConfigQueriesComponentAddService(d.legacy(), d.clock, TERMINAL);
    }

    @Test
    void textsAreTheScreensOwn() {
        assertThat(ComponentAddRules.ACTIONS).isEqualTo(ConfigQueriesEglBundle.listItems(Parity.bundle(), "VHCF21I", "Drop-down_List3"));
        assertThat(ComponentAddRules.SUCCESS).isEqualTo(ConfigQueriesEglBundle.assignedTexts(Parity.bundle(), "VHCF21I-ADD", "MRSConfigurTrackQuery", "MSG").get(0).strip());
    }

    @Test
    void options() {
        assertThat(Differential.compare(SEEDS, POOL, Map.of(), d -> oldApi(d).options("GRP1"), d -> newApi(d).options("GRP1"))).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(value = {"AXLE", "BEARING", "''", "A-VERY-LONG-COMPONENT-TYPE-NAME"}, delimiter = '|')
    void stocks(String type) {
        assertThat(Differential.compare(SEEDS, POOL, Map.of(), d -> oldApi(d).stocks("GRP1", type), d -> newApi(d).stocks("GRP1", type))).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(value = {"AXLE|AB-CD-12345|SER123|11-14-2026", "BEARING|12-34-56789|26ABC|11-01-2026", "AXLE|AB-CD-12345|SER123|12-01-2030",
            "AXLE|AB-CD-12345|SER123|01-02-1989", "AXLE|AB-CD-12345|SER123|13-40-2026", "AXLE|AB-CD-12345||11-14-2026", "AXLE|||11-14-2026",
            "||SER123|11-14-2026", "AXLE|AB-CD-12345|SER123|", "AXLE|AB-CD-12345|SER123|1114202", "AXLE|AB-CD-12345|SER123|aa-bb-cccc",
            "AXLE|AB-CD-12345|SERIAL-NUMBER-TOO-LONG|11-14-2026"}, delimiter = '|')
    void add(String type, String stock, String serial, String date) {
        assertThat(Differential.compare(SEEDS, POOL, Map.of(), d -> oldApi(d).add("GRP1", type, stock, serial, date),
                d -> newApi(d).add("GRP1", type, stock, serial, date))).isEmpty();
        assertThat(Differential.compare(SEEDS, POOL, NEW_SERIAL, d -> oldApi(d).add("GRP1", type, stock, serial, date),
                d -> newApi(d).add("GRP1", type, stock, serial, date))).isEmpty();
    }
}
