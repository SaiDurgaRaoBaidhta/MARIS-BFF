package com.bart.maris.middleware.domain.yardtracking;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.support.Differential;
import com.bart.maris.middleware.support.Parity;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The Java rules of VHYT03I (shop car move) and VHYT42I (reason check) against the engine-run original, on randomized backends. */
class YardTrackingShopMoveDifferentialTest {
    static final int SEEDS = 150;
    static final List<String> POOL = Differential.literals("MRSYardTracking.RUIFunctions.egl", "VHYT03",
            "Y", "N", "SN", "NS", "SO", "NO", "17", "GO", "05", "S-1", "S-2", "T-24", "TS", "3-N", "1101", "1102", "HY", "0000");

    /** the car 1101 in S-1 with reason 05; reasons 05 / 17 / 12; locations S-1 / S-2 / T-24; programs answer as given */
    static Map<String, Map<String, Map<String, Object>>> shop(String biDir, String reason, long hUrc, String hError, String newLoc) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("carNo", "1101");
        d.put("yrdSubLoc", "S-1");
        d.put("yrdSubLocDesc", "SHOP TRACK 1");
        d.put("moveReasonCdX", Map.of("moveReasonCd", reason, "moveFiller", "-", "moveReasonDesc", "REASON " + reason));
        d.put("posnNo", 2);
        d.put("biDirInsertInd", biDir);
        d.put("shiftCarsCd", "SN");
        Map<String, Map<String, Map<String, Object>>> m = new HashMap<>();
        m.put("VHYT03D", Map.of("XDCONTROL", Map.of("urc", 0), "VHYT03D_DATA", d));
        m.put("VHYT03E", Map.of("XDCONTROL", Map.of("urc", 0), "VHYT03E_DATA", Map.of("vagenOrientation", "<", "vehStat", "GO", "trainIncdInd", "N")));
        m.put("VHYT03A", Map.of("XDCONTROL", Map.of("urc", 0, "urowcnt", 3), "VHYT03A_DATA", Map.of("dataRow", List.of(
                Map.of("moveReasonCd", "05", "filler", " - ", "moveReasonDesc", "IN SHOP"), Map.of("moveReasonCd", "17", "filler", " - ", "moveReasonDesc", "HOLD"),
                Map.of("moveReasonCd", "12", "filler", " - ", "moveReasonDesc", "WAIT")))));
        m.put("VHYT03B", Map.of("XDCONTROL", Map.of("urc", 0, "urowcnt", 3), "VHYT03B_DATA", Map.of("dataRow", List.of(
                Map.of("yrdSubLoc", "S-1", "filler", " - ", "yrdSubLocDesc", "SHOP 1"), Map.of("yrdSubLoc", "S-2", "filler", " - ", "yrdSubLocDesc", "SHOP 2"),
                Map.of("yrdSubLoc", "T-24", "filler", " - ", "yrdSubLocDesc", "TRACK 24")))));
        m.put("VHYT03F", Map.of("XDCONTROL", Map.of("urc", 0), "VHYT03F_DATA", Map.of("yrdDesc", "HAYWARD")));
        Map<String, Object> err = new LinkedHashMap<>();
        err.put("errorMove", "");
        err.put("errorSubLoc", "");
        err.put("errorPosition", "");
        err.put("errorPosnNewLoc", hError);
        err.put("newYrdSubLoc", newLoc);
        m.put("VHYT03H", Map.of("XDCONTROL", Map.of("urc", hUrc), "VHYT03H_CRIT", err, "VHYT03H_DATA_1", Map.of("dataRow", List.of(
                Map.of("carNo", "2001"), Map.of("carNo", "2002"), Map.of("carNo", "2003"), Map.of("carNo", "2004"), Map.of("carNo", "2005"), Map.of("carNo", "2006")))));
        m.put("VHYT03G", Map.of("XDCONTROL", Map.of("urc", hUrc), "VHYT03G_CRIT", Map.of("errorMove", "", "errorSubLoc", "", "errorPosition", "")));
        return m;
    }

    static final List<Map<String, Map<String, Map<String, Object>>>> SHOPS = List.of(shop("N", "05", 0, "", "S-2"), shop("Y", "05", 0, "", "S-2"),
            shop("N", "17", 0, "", "S-2"), shop("N", "05", 0, "Y", "T-24"), shop("N", "05", 4, "Y", "TS"), shop("N", "05", 0, "Y", "3-N"),
            shop("N", "05", 100, "Y", "X-9"), shop("N", "GO", 8, "", "S-2"), Map.of());

    static EngineYardTrackingShopMoveService oldApi(Differential d) {
        return new EngineYardTrackingShopMoveService(d.legacy(), Parity.bundle(), d.clock, "T1");
    }

    static YardTrackingShopMoveService newApi(Differential d) {
        return new YardTrackingShopMoveService(d.legacy(), "T1");
    }

    static YardTrackingShopMoveService.Context ctx(String car, String car2, String newLoc, int from, int to) {
        return new YardTrackingShopMoveService.Context(car, "HY", "S-1", newLoc, car2, from, to, "VHYT10I");
    }

    static EngineYardTrackingShopMoveService.Context octx(String car, String car2, String newLoc, int from, int to) {
        return new EngineYardTrackingShopMoveService.Context(car, "HY", "S-1", newLoc, car2, from, to, "VHYT10I");
    }

    @ParameterizedTest
    @CsvSource(value = {"1101||S-2|1|2|", "0000||S-2|1|1|", "||S-2|1|1|1102", "1101|1102|S-2|1|2|", "1101||S-1|2|2|1103", "1101||S-2|1|2|1101"}, delimiter = '|')
    void open(String car, String car2, String newLoc, int from, int to, String typed) {
        for (var s : SHOPS)
            assertThat(Differential.compare(SEEDS, POOL, s, d -> oldApi(d).open(octx(car, car2, newLoc, from, to), "GRP1", typed),
                    d -> newApi(d).open(ctx(car, car2, newLoc, from, to), "GRP1", typed))).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(value = {"1101||S-1|1|2|12||||false", "1101||S-1|1|2|12|S-2|||false", "1101||S-1|2|2|||||false", "1101||S-1|2|2|||||true",
            "1101||S-1|1|2||T-24|NORTH||false", "1101||S-1|1|2|17||||false", "1101|1102|S-1|1|2|12||||false", "1101||S-1|1|2|05|S-2|SOUTH||true",
            "1101||S-1|1|2|99||||false", "1101||S-1|1|2||ZZ|||false", "||S-1|1|1|12|S-2||1102|false", "1101||S-2|1|2||S-1|||true"}, delimiter = '|')
    void update(String car, String car2, String newLoc, int from, int to, String reason, String location, String compress, String typed, boolean keep) {
        for (var s : SHOPS)
            assertThat(Differential.compare(SEEDS, POOL, s,
                    d -> oldApi(d).update(octx(car, car2, newLoc, from, to), "GRP1", typed, reason, location, compress, keep),
                    d -> newApi(d).update(ctx(car, car2, newLoc, from, to), "GRP1", typed, reason, location, compress, keep))).isEmpty();
    }
}
