package com.bart.maris.middleware.domain.incidents;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.domain.common.EglTexts;
import com.bart.maris.middleware.support.Differential;
import com.bart.maris.middleware.support.Parity;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentSkipListSet;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The Java rules of VHCI02I (vehicle tracking change incident) against the engine-run original, on randomized backends:
 * opening and List for every action, on random answers and on fixed ones that let the lists go through. Change is in
 * {@link IncidentsTrackingChangeApplyDifferentialTest}; the fixtures here serve both.
 */
class IncidentsTrackingChangeDifferentialTest {
    static final int SEEDS = 120;
    static final List<String> POOL = Differential.literals("MRSVehicleIncident.RUIFunctions.egl", "VHCI0",
            "Y", "N", "YES", "NO", "CON", "YRD", "D", "T", "A", "K", "GO", "NO GO", "USABLE", "ERROR", "PM", "REV", "0095", "0099", "1101", "1102",
            "H0000101", "S0000102", "11-14-2026", "11-13-2026", "2026-11-13", "02:00:00", "03:30:00", "00", "0", "!");
    static final EglTexts TEXTS = new EglTexts(Parity.bundle());
    static final Set<String> WRITERS = IncidentsTrackingChangeConfig.VHCI02I_WRITERS;
    /** 15:00 local: VHCI02IS-REV-TIME's afternoon branch (the Differential clock is 02:15) */
    static final Clock AFTERNOON = Clock.fixed(Instant.parse("2026-11-14T23:00:00Z"), ZoneId.of("America/Los_Angeles"));
    static final List<String> PROGRAMS = List.of("VHCI02G", "VHCI02B", "VHINC6A", "VHCI01B", "VHCI01D", "VHINXA", "VHINXB", "VHCI01A", "AFCXVLD", "VHCI01F",
            "VHINVB", "VHCIY", "VHCI01E", "VHCI02D", "VHINXD", "VHCIZ", "VHCIW", "VHINCD", "VHCIQ", "VHXREVA", "VHCIR", "VHCIU", "VHCIS", "VHCIT",
            "VHCIP", "VHCI01C", "VHCIX");

    static EngineIncidentsTrackingChangeService oldApi(Differential d, Clock clock) {
        return new EngineIncidentsTrackingChangeService(Parity.bundle(), d.legacy(), d.messages(), TEXTS, clock, "T1", WRITERS);
    }

    static IncidentsTrackingChangeService newApi(Differential d, Clock clock) {
        return new IncidentsTrackingChangeService(d.legacy(), d.messages(), TEXTS, clock, "T1", WRITERS);
    }

    /** every message the rules can give (but "Invalid car no.": a car number is always digits); each must have been seen */
    static final List<String> MESSAGES = List.of("Please enter a valid car no.", "Entered car no. does not exist in the database.",
            "Please select an action option.", "Invalid car status.", "Car In Use.", "Not valid for Dummy cars.", "Invalid Action for Car.",
            "Car not found in the database.", "Invalid Action - Error NO GO", "Invalid Action for car", "Not Scheduled", "Invalid Action - train incd",
            "No Incidents on file for this vehicle.", "Car not No Go", "No Unsent Incidents on file for this vehicle.", "Invalid PM TEAM", "Invalid Date",
            "Future Date not allowed.", "Date more than 1 year ago.", "Invalid Time.", "Future Time not allowed.", "Invalid Location.", "Narrative required.",
            "GO/Usable action not allowed.  Car configuration is incomplete - missing", "Invalid Response for", "Incidents changed, Status changed to GO",
            "Open Incidents remain", "Modify counts as needed for DVS Report.", "Illogical Move", "Invalid - Car", "Invalid car type for Car No",
            "Invalid Car no", "Invalid - Not same consist", "Change is not available");

    /** which programs the new side reached and which of {@link #MESSAGES} it gave */
    static final class Coverage {
        final Set<String> reached = new ConcurrentSkipListSet<>(), seen = new ConcurrentSkipListSet<>();

        Function<Differential, Object> noting(Function<Differential, Object> f) {
            return d -> {
                String text = "";
                try {
                    Object r = f.apply(d);
                    text = String.valueOf(r);
                    return r;
                } catch (RuntimeException e) {
                    text = String.valueOf(e.getMessage());
                    throw e;
                } finally {
                    for (String s : d.sent) reached.add(s.substring(0, s.indexOf(' ')));
                    for (String m : MESSAGES) if (text.contains(m)) seen.add(m);
                }
            };
        }

        void check(List<String> programs, List<String> messages) {
            assertThat(new TreeSet<>(reached)).as("programs reached").containsAll(programs);
            assertThat(new TreeSet<>(seen)).as("messages given").containsAll(messages);
        }
    }

    static final Coverage LISTS = new Coverage();
    static final List<String> LIST_PROGRAMS = List.of("VHCI02G", "VHCI02B", "VHINC6A", "VHCI01B", "VHCI01D", "VHINXA", "VHINXB", "VHCI01A");
    static final List<String> LIST_MESSAGES = MESSAGES.subList(0, 15);

    static void same(int seeds, Map<String, Map<String, Map<String, Object>>> fixed, Function<Differential, Object> oldSide, Function<Differential, Object> newSide) {
        assertThat(Differential.compare(seeds, POOL, fixed, oldSide, LISTS.noting(newSide))).isEmpty();
    }

    // ---- fixed answers ----------------------------------------------------------------------------------------------

    static Map<String, Object> m(Object... kv) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) out.put((String) kv[i], kv[i + 1]);
        return out;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static Map<String, Map<String, Object>> prog(Object... kv) {
        return (Map) m(kv);
    }

    static Map<String, Object> incident(String no, String type, String change) {
        return m("incdNo", no, "trkgRefNo", "T" + no.substring(1), "eventTypeX", m("eventType", "AWP", "filler", "-", "eventSubType", "1"), "vehIncdStat", "OPN",
                "incdType", type, "sympCd", "0120", "change", change, "dateIncdOccr", "10-02-2026", "worstCaseRank", 12);
    }

    static final List<Object> ROWS = List.of(incident("H0000101", "SHP", ""), incident("S0000102", "REV", "1102"), incident("S0000103", "SHP", "1103"));
    /** VHCI01A's rows have no WORST-CASE-RANK */
    static final List<Object> MOVE_ROWS = ROWS.stream().map(r -> {
        @SuppressWarnings("unchecked")
        Map<String, Object> c = new LinkedHashMap<>((Map<String, Object>) r);
        c.remove("worstCaseRank");
        return (Object) c;
    }).toList();

    /**
     * a backend where opening and listing go through: VHCI02G answers today, VHINC6A finds the car, VHCI01B gives it
     * {@code vehStat} (type {@code type1}, PM scheduled), VHCI01D / VHCI01A list three incidents, VHINXA a pseudo consist,
     * AFCXVLD accepts the date, VHCI01F the configuration; the change programs answer ERR-FOUND "N" with a status
     * update, into shop, and {@code more} open incidents. The other answers stay random.
     */
    static Map<String, Map<String, Map<String, Object>>> happy(String vehStat, String type1, String dispMoveMsg, int more) {
        Map<String, Map<String, Map<String, Object>>> f = new LinkedHashMap<>();
        Map<String, Object> ok = m("urc", 0, "urowcnt", 1);
        f.put("VHCI02G", prog("XDCONTROL", ok, "VHCI02G_CRIT", m("currentDate", "11-14-2026", "currentTime", "02:15:30")));
        f.put("VHCI02B", prog("XDCONTROL", ok));
        f.put("VHINC6A", prog("XDCONTROL", ok));
        f.put("VHCI01B", prog("XDCONTROL", m("urc", 0, "urowcnt", 1), "VHCI01B_DATA", m("whereIsCar", "YRD", "dispVehStat", m("vehStat", vehStat, "vehStatFiller", "",
                "vehStatDesc", "STATUS " + vehStat), "carType", m("carType1", type1, "carTypeRem", "2"), "currSchdPmNo", "03", "worstCaseRank", 10, "trainIncdInd", "N")));
        f.put("VHCI01D", prog("XDCONTROL", m("urc", 0, "urowcnt", 3), "VHCI01D_DATA", m("dataRow", ROWS)));
        f.put("VHCI01A", prog("XDCONTROL", m("urc", 0, "urowcnt", 3), "VHCI01A_DATA", m("dataRow", MOVE_ROWS)));
        f.put("VHINXA", prog("XDCONTROL", m("urc", 0, "urowcnt", 2), "VHINXA_DATA", m("dataRow", List.of(m("carNo", "1101", "conNo", "201", "yrdSubLoc", "HY-T12"),
                m("carNo", "1102", "conNo", "201")))));
        f.put("AFCXVLD", prog("AFCXVLD_CRIT", m("dateError", "N", "otherSqlError", "N")));
        f.put("VHCI01F", prog("VHCI01F_CRIT", m("validSw", "Y")));
        f.put("VHCI02D", prog("VHCI02D_CRIT", m("updTrk", "Y")));
        f.put("VHCI01C", prog("VHCI01C_CRIT", m("carRowCount", 1)));
        for (String w : List.of("VHCIP", "VHCIQ", "VHCIR", "VHCIS", "VHCIT", "VHCIU", "VHCIW", "VHCIX", "VHCIY", "VHCIZ")) {
            f.put(w, prog("VHCI01IW-TEMP-MI", m("errFound", "N", "statusUpd", "Y", "intoShopUpd", "Y", "newVehStat", "GO", "newVehStatDesc", "GOOD TO GO",
                    "finalIncdCount", more, "dispMoveMsg", dispMoveMsg, "rowCount", 3)));
        }
        return f;
    }

    /** one program's fixed answer field changed (null: left random) */
    static Map<String, Map<String, Map<String, Object>>> tweak(Map<String, Map<String, Map<String, Object>>> base, String program, String record, String field,
                                                                Object value) {
        Map<String, Map<String, Map<String, Object>>> f = new LinkedHashMap<>(base);
        Map<String, Map<String, Object>> p = new LinkedHashMap<>(f.getOrDefault(program, Map.of()));
        Map<String, Object> r = new LinkedHashMap<>(p.getOrDefault(record, Map.of()));
        if (value == null) r.remove(field);
        else r.put(field, value);
        if (r.isEmpty()) p.remove(record);
        else p.put(record, r);
        f.put(program, p);
        return f;
    }

    // ---- opening and List -------------------------------------------------------------------------------------------

    @ParameterizedTest
    @CsvSource(value = {"GRP1", "VEHSUPR", "''"}, delimiter = '|')
    void options(String group) {
        same(SEEDS, Map.of(), d -> oldApi(d, d.clock).options(group), d -> newApi(d, d.clock).options(group));
        same(SEEDS / 4, happy("GO", "A", "N", 0), d -> oldApi(d, d.clock).options(group), d -> newApi(d, d.clock).options(group));
    }

    static Stream<Arguments> lists() {
        List<Arguments> out = new ArrayList<>();
        String[][] cases = {{"1", "GO", "1101"}, {"1", "pm", "1101"}, {"1", "USABLE", "1101"}, {"1", "NO GO", "1101"}, {"1", "", "1101"}, {"1", "ERROR", "1101"},
                {"2", "", "1101"}, {"3", "", "1101"}, {"4", "", "1101"}, {"5", "", "1101"}, {"6", "", "1101"}, {"7", "", "1101"}, {"0", "", "1101"},
                {"9", "", "1101"}, {"2", "", "0095"}, {"7", "", "95"}, {"3", "", "0"}, {"5", "", "abc"}, {"6", "", " 12345 "}, {"1", "GO", "+1.5e3"}};
        for (String[] c : cases) for (String g : List.of("GRP1", "VEHSUPR")) out.add(Arguments.of(Integer.parseInt(c[0]), c[1], c[2], g));
        return out.stream();
    }

    @ParameterizedTest
    @MethodSource("lists")
    void list(int action, String status, String car, String group) {
        var req = new IncidentsTrackingChangeService.ListRequest(action, status, car);
        var oldReq = new EngineIncidentsTrackingChangeService.ListRequest(action, status, car);
        same(SEEDS, Map.of(), d -> oldApi(d, d.clock).list(oldReq, group), d -> newApi(d, d.clock).list(req, group));
        for (String vs : List.of("NO GO", "GO", "ERROR", "USABLE")) {
            for (String t1 : List.of("A", "D", "T")) {
                same(SEEDS / 16, happy(vs, t1, "N", 0), d -> oldApi(d, d.clock).list(oldReq, group), d -> newApi(d, d.clock).list(req, group));
            }
        }
    }

    /**
     * PM not scheduled (CURR-SCHD-PM-NO 0), no incidents to move for a USABLE car (VHCI01A 100), VHCI01D / VHINXA at
     * random, a car in a consist and a car VHCI01B does not find
     */
    @ParameterizedTest
    @CsvSource(value = {"1|PM", "7|", "2|", "6|"}, delimiter = '|')
    void listEdges(int action, String status) {
        var req = new IncidentsTrackingChangeService.ListRequest(action, status, "1101");
        var oldReq = new EngineIncidentsTrackingChangeService.ListRequest(action, status, "1101");
        for (var f : List.of(tweak(happy("GO", "A", "N", 0), "VHCI01B", "VHCI01B_DATA", "currSchdPmNo", "00"),
                tweak(happy("GO", "A", "N", 0), "VHCI01B", "VHCI01B_DATA", "currSchdPmNo", " 0"),
                tweak(happy("USABLE", "A", "N", 0), "VHCI01A", "XDCONTROL", "urc", 100),
                tweak(happy("NO GO", "A", "N", 0), "VHCI01A", "XDCONTROL", "urc", 100),
                tweak(tweak(happy("GO", "A", "N", 0), "VHCI01D", "XDCONTROL", "urc", null), "VHINXA", "XDCONTROL", "urc", null),
                tweak(happy("GO", "A", "N", 0), "VHCI01B", "VHCI01B_DATA", "whereIsCar", "CON"),
                tweak(happy("GO", "A", "N", 0), "VHCI01B", "XDCONTROL", "urc", 100))) {
            same(SEEDS / 2, f, d -> oldApi(d, d.clock).list(oldReq, "GRP1"), d -> newApi(d, d.clock).list(req, "GRP1"));
        }
    }

    @AfterAll
    static void everyListProgramAndMessage() {
        LISTS.check(LIST_PROGRAMS, LIST_MESSAGES);
    }
}
