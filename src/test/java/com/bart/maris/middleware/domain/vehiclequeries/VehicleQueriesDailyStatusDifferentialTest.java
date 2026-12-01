package com.bart.maris.middleware.domain.vehiclequeries;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.domain.common.EglTexts;
import com.bart.maris.middleware.support.Differential;
import com.bart.maris.middleware.support.Parity;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The Java rules of VHDVS1I (daily vehicle status, with VHDVS2I and VHDVS3I) against the engine-run original. */
class VehicleQueriesDailyStatusDifferentialTest {
    static final int SEEDS = 120;
    static final List<String> YARDS = List.of("CY", "DY", "HY", "RY");
    static final List<String> TYPES = List.of("A1", "A2", "B1", "B2", "C1", "C2", "D1", "E1", "L1", "M1", "K1", "K2", "X9");
    static final List<String> POOL;
    static {
        List<String> p = new ArrayList<>(Differential.literals("MRSVehicleQueries.RUIFunctions.egl", "VHDVS", "2026-11-13", "2026-11-14", "11-14-2026"));
        p.addAll(YARDS);
        p.addAll(TYPES);
        POOL = p;
    }

    /** every yard with every type (and some types twice), with distinct counts, so each column and each odd line of the old code is reached */
    static final Map<String, Map<String, Map<String, Object>>> FLEET;
    static {
        List<Object> rows01 = new ArrayList<>(), rows02 = new ArrayList<>(), rows03 = new ArrayList<>();
        int n = 0;
        for (String y : YARDS) {
            for (String t : TYPES) {
                n++;
                if (rows01.size() < 50) rows01.add(counts(y, t, n));
                if (rows02.size() < 50) rows02.add(counts(y, t, n + 7));
                rows03.add(Map.of("yrd", y, "carType", t, "cntCarsReqd", n % 9 + 1));
            }
        }
        FLEET = Map.of(
                "VHDVS01", Map.of("XDCONTROL", Map.of("urc", 0, "urowcnt", 50), "VHDVS01_DATA", Map.of("dataRow", rows01),
                        "VHDVS02_DATA", Map.of("dataRow", rows02)),
                "VHDVS03", Map.of("XDCONTROL", Map.of("urc", 0, "urowcnt", rows03.size()), "VHDVS03_DATA", Map.of("dataRow", rows03)),
                "VHDVS11", Map.of("VHDVS11_DATA", Map.of("fromDate", "2026-11-13")));
    }

    static Map<String, Object> counts(String yard, String type, int n) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("yrd", yard);
        m.put("carType", type);
        String[] fields = {"cntCarsAvailAm", "cntCarsInFleet", "cntCarsMlFail", "cntCarsOosAwp", "cntCarsOosEngr", "cntCarsOosMod", "cntCarsOosPm",
                "cntCarsOosUm", "cntCarsOosWar", "cntCarsReprMisc", "cntCarsReprMlx", "cntCarsReprMod", "cntCarsReprPm", "cntCarsReprUm",
                "cntCarsReprWar", "cntCarsShopMisc", "cntCarsShopMod", "cntCarsShopPm", "cntCarsShopWar", "cntCarsYrdFail"};
        for (int i = 0; i < fields.length; i++) m.put(fields[i], (n * 7 + i * 3) % 40);
        return m;
    }

    static EngineVehicleQueriesDailyStatusService oldApi(Differential d) {
        return new EngineVehicleQueriesDailyStatusService(Parity.bundle(), d.legacy(), d.messages(), new EglTexts(Parity.bundle()), d.clock);
    }

    static VehicleQueriesDailyStatusService newApi(Differential d) {
        return new VehicleQueriesDailyStatusService(d.legacy(), d.messages(), d.clock);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "2026-11-13", "2024-03-01", "2024-01-01", "2000-01-01", "2026-12-31", "not-a-date"})
    void report(String date) {
        assertThat(Differential.compare(SEEDS, POOL, Map.of(), d -> oldApi(d).report(date), d -> newApi(d).report(date))).isEmpty();
        assertThat(Differential.compare(SEEDS / 2, POOL, FLEET, d -> oldApi(d).report(date), d -> newApi(d).report(date))).isEmpty();
    }
}
