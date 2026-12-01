package com.bart.maris.middleware.domain.incidents;

import static com.bart.maris.middleware.domain.incidents.IncidentsTrackingChangeDifferentialTest.AFTERNOON;
import static com.bart.maris.middleware.domain.incidents.IncidentsTrackingChangeDifferentialTest.MESSAGES;
import static com.bart.maris.middleware.domain.incidents.IncidentsTrackingChangeDifferentialTest.POOL;
import static com.bart.maris.middleware.domain.incidents.IncidentsTrackingChangeDifferentialTest.PROGRAMS;
import static com.bart.maris.middleware.domain.incidents.IncidentsTrackingChangeDifferentialTest.happy;
import static com.bart.maris.middleware.domain.incidents.IncidentsTrackingChangeDifferentialTest.m;
import static com.bart.maris.middleware.domain.incidents.IncidentsTrackingChangeDifferentialTest.newApi;
import static com.bart.maris.middleware.domain.incidents.IncidentsTrackingChangeDifferentialTest.oldApi;
import static com.bart.maris.middleware.domain.incidents.IncidentsTrackingChangeDifferentialTest.tweak;
import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.support.Differential;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Change of VHCI02I (vehicle tracking change incident), Java rules against the engine-run original on randomized
 * backends: every action, with fixed answers that let the list and the change go through and variations that take each
 * check, program answer and message the other way. All 27 programs and every change message must have been reached.
 */
class IncidentsTrackingChangeApplyDifferentialTest {
    static final int SEEDS = 80;
    static final IncidentsTrackingChangeDifferentialTest.Coverage CHANGES = new IncidentsTrackingChangeDifferentialTest.Coverage();

    /** a small pool, so that the texts the checks look for (CON, a car type, Y, REV ...) come up often */
    static final List<String> SMALL = List.of("Y", "N", "YES", "CON", "YRD", "A", "T", "D", "GO", "NO GO", "USABLE", "ERROR", "REV", "0095", "0099", "1101",
            "H0000101", "S0000102", "11-14-2026", "2026-11-13", "!", "03");

    static Map<String, Map<String, Map<String, Object>>> writers(Map<String, Map<String, Map<String, Object>>> base, String field, Object value) {
        Map<String, Map<String, Map<String, Object>>> f = base;
        for (String w : List.of("VHCIP", "VHCIQ", "VHCIR", "VHCIS", "VHCIT", "VHCIU", "VHCIW", "VHCIX", "VHCIY", "VHCIZ")) f = tweak(f, w, "VHCI01IW-TEMP-MI", field, value);
        return f;
    }

    record Change(String name, int action, String status, String group, Map<String, String> changes, String date, String time, String narr, String pmLoc,
                  String pmTeam, String selected, Map<String, Map<String, Map<String, Object>>> fixed, Clock clock, List<String> pool) {
        Change with(Map<String, Map<String, Map<String, Object>>> f) {
            return new Change(name, action, status, group, changes, date, time, narr, pmLoc, pmTeam, selected, f, clock, pool);
        }

        Change at(Clock c) {
            return new Change(name, action, status, group, changes, date, time, narr, pmLoc, pmTeam, selected, fixed, c, pool);
        }

        Change named(String n) {
            return new Change(n, action, status, group, changes, date, time, narr, pmLoc, pmTeam, selected, fixed, clock, pool);
        }

        Change pool(List<String> p) {
            return new Change(name, action, status, group, changes, date, time, narr, pmLoc, pmTeam, selected, fixed, clock, p);
        }

        Change dated(String d, String t) {
            return new Change(name + " " + d + " " + t, action, status, group, changes, d, t, narr, pmLoc, pmTeam, selected, fixed, clock, pool);
        }

        Change typed(Map<String, String> c, String sel, String team, String loc, String n) {
            return new Change(name, action, status, group, c, date, time, n, loc, team, sel, fixed, clock, pool);
        }

        @Override
        public String toString() {
            return name;
        }
    }

    static Change change(String name, int action, String status, String vehStat, String type1, Map<String, String> changes) {
        return new Change(name, action, status, "GRP1", changes, "11-14-2026", "0200", "Wheel flat fixed", "HY", "A", "H0000101",
                happy(vehStat, type1, "N", 1), null, SMALL);
    }

    static final Map<String, String> YES_MARKS = Map.of("H0000101", "y", "S0000102", "YES", "S0000103", "n");

    static Stream<Arguments> changes() {
        List<Change> c = new ArrayList<>();
        Change go = change("GO", 1, "GO", "NO GO", "A", YES_MARKS);
        c.add(go);
        c.add(go.named("GO modify, none open").with(writers(writers(go.fixed(), "dispMoveMsg", "Y"), "finalIncdCount", 0)));
        c.add(go.named("GO no status update").with(writers(go.fixed(), "statusUpd", "N")));
        c.add(go.named("GO not into shop, VHCI02D stops").with(tweak(writers(go.fixed(), "intoShopUpd", "N"), "VHCI02D", "VHCI02D_CRIT", "updTrk", "N")));
        c.add(go.named("GO refused by the program").with(writers(go.fixed(), "errFound", "Y")));
        c.add(go.named("GO program answers at random").with(writers(writers(go.fixed(), "errFound", null), "statusUpd", null)));
        c.add(go.named("GO configuration incomplete").with(tweak(go.fixed(), "VHCI01F", "VHCI01F_CRIT", "validSw", "N")));
        c.add(go.named("GO wrong mark").typed(Map.of("S0000102", "maybe"), "H0000101", "A", "", "x"));
        c.add(go.named("GO nothing marked").typed(Map.of("S0000102", "n"), "S0000102", "", "", ""));
        c.add(go.named("GO H incident without team").typed(YES_MARKS, "H0000101", "", "", "x"));
        c.add(go.named("GO team digit").typed(YES_MARKS, "S0000102", "7", "", "x"));
        c.add(go.named("GO team letter not allowed").typed(YES_MARKS, "S0000102", "Z", "", "x"));
        c.add(go.named("GO no row selected").typed(YES_MARKS, "", "N", "", "x"));
        for (String[] dt : new String[][]{{"", "0200"}, {"13-45-2026", "0200"}, {"11-15-2026", "0200"}, {"12-01-2025", "0200"}, {"01-01-2025", "0200"},
                {"11-13-2026", "2400"}, {"11-13-2026", "2401"}, {"11-13-2026", "0000"}, {"11-13-2026", "0060"}, {"11-13-2026", "12"}, {"11-13-2026", "ab"},
                {"11-13-2026", ""}, {"11-14-2026", "0216"}, {"11-14-2026", "0215"}, {"11-13-2026", "2359"}, {"02-29-2024", "1200"}, {"03-01-2026", "1200"},
                {"1114-2026", "0100"}, {"11-14-26", "0100"}, {"11-14-2026", "0300"}}) {
            c.add(go.dated(dt[0], dt[1]));
        }
        c.add(go.named("GO opening at random").with(tweak(tweak(go.fixed(), "VHCI02G", "XDCONTROL", "urowcnt", null), "VHCI02G", "VHCI02G_CRIT",
                "currentDate", null)).dated("01-01-2026", "0100"));
        c.add(go.named("GO opening at random").with(tweak(go.fixed(), "VHCI02G", "XDCONTROL", "urowcnt", null)).dated("03-15-2025", "0100"));
        c.add(go.named("GO date refused").with(tweak(go.fixed(), "AFCXVLD", "AFCXVLD_CRIT", "dateError", "Y")));
        c.add(go.named("GO date check failed").with(tweak(go.fixed(), "AFCXVLD", "AFCXVLD_CRIT", "otherSqlError", "Y")));
        c.add(go.named("GO date check at random").with(tweak(tweak(go.fixed(), "AFCXVLD", "AFCXVLD_CRIT", "dateError", null), "AFCXVLD", "AFCXVLD_CRIT",
                "otherSqlError", null)));
        Change pm = change("PM", 1, "PM", "GO", "A", YES_MARKS);
        c.add(pm);
        c.add(pm.named("PM no location").typed(YES_MARKS, "S0000102", "", "", "x"));
        c.add(pm.named("PM wrong location").typed(YES_MARKS, "S0000102", "", "XY", "x"));
        c.add(pm.named("PM no narrative").typed(YES_MARKS, "S0000102", "", "CY", " "));
        c.add(pm.named("PM refused").with(writers(pm.fixed(), "errFound", "Y")));
        c.add(pm.named("PM no status update").with(writers(pm.fixed(), "statusUpd", "N")));
        c.add(pm.named("PM pseudo consist at random").with(tweak(pm.fixed(), "VHINXA", "XDCONTROL", "urc", null)));
        Change us = change("USABLE", 1, "USABLE", "NO GO", "A", YES_MARKS);
        c.add(us);
        c.add(us.named("USABLE afternoon").at(AFTERNOON).dated("11-14-2026", "1200"));
        c.add(us.named("USABLE none open").with(writers(us.fixed(), "finalIncdCount", 0)));
        c.add(us.named("USABLE configuration incomplete").with(tweak(us.fixed(), "VHCI01F", "VHCI01F_CRIT", "validSw", "N")));
        c.add(us.named("USABLE refused").with(writers(us.fixed(), "errFound", "Y")));
        Change no = change("NO GO", 1, "NO GO", "GO", "A", YES_MARKS);
        c.add(no);
        c.add(no.named("NO GO refused").with(writers(no.fixed(), "errFound", "Y")));
        c.add(no.named("NO GO no status update").with(writers(no.fixed(), "statusUpd", "N")));
        Map<String, String> priorities = Map.of("H0000101", "a", "S0000102", "E", "S0000103", "");
        Change df = change("DF", 2, "", "GO", "A", priorities);
        c.add(df);
        c.add(df.named("DF wrong priority").typed(Map.of("S0000103", "F"), "", "", "", "x"));
        c.add(df.named("DF none").typed(Map.of(), "", "", "", "x"));
        c.add(df.named("DF refused").with(writers(df.fixed(), "errFound", "Y")));
        c.add(df.named("DF no status update, none open").with(writers(writers(df.fixed(), "statusUpd", "N"), "finalIncdCount", 0)));
        for (int a : new int[]{3, 5, 6}) {
            Change x = change(a == 3 ? "DI" : a == 5 ? "UD" : "FC", a, "", "GO", "A", YES_MARKS);
            c.add(x);
            c.add(x.named(x.name() + " modify").with(writers(x.fixed(), "dispMoveMsg", "Y")));
            c.add(x.named(x.name() + " wrong mark").typed(Map.of("H0000101", "X"), "", "", "", "x"));
            c.add(x.named(x.name() + " refused").with(writers(x.fixed(), "errFound", "Y")));
            c.add(x.named(x.name() + " no status update").with(writers(writers(x.fixed(), "statusUpd", "N"), "finalIncdCount", 0)));
            c.add(x.named(x.name() + " revenue date at random").with(tweak(x.fixed(), "VHXREVA", "XDCONTROL", "urc", 4)));
        }
        Change err = change("ERR", 4, "", "NO GO", "A", Map.of());
        c.add(err);
        c.add(err.named("ERR refused").with(writers(err.fixed(), "errFound", "Y")));
        c.add(err.named("ERR no status update").with(writers(err.fixed(), "statusUpd", "N")));
        Change mv = change("MOVE", 7, "", "NO GO", "A", Map.of("S0000102", "1104", "S0000103", "1105"));
        c.add(mv);
        c.add(mv.named("MOVE 0095").typed(Map.of("S0000102", "1104", "H0000101", "0099"), "", "", "", "x"));
        c.add(mv.named("MOVE illogical").typed(Map.of("S0000103", "1101"), "", "", "", "x"));
        c.add(mv.named("MOVE nothing moves").typed(Map.of(), "", "", "", "x"));
        c.add(mv.named("MOVE target type").with(tweak(mv.fixed(), "VHCI01B", "VHCI01B_DATA", "carType", m("carType1", "T", "carTypeRem", "2"))));
        c.add(mv.named("MOVE target at random").with(tweak(tweak(mv.fixed(), "VHCI01B", "VHCI01B_DATA", "whereIsCar", null), "VHCI01B", "XDCONTROL", "urc",
                null)));
        c.add(mv.named("MOVE not same consist").with(tweak(mv.fixed(), "VHCI01C", "VHCI01C_CRIT", "carRowCount", 2)));
        c.add(mv.named("MOVE consist at random").with(tweak(mv.fixed(), "VHCI01C", "VHCI01C_CRIT", "carRowCount", null)));
        c.add(mv.named("MOVE refused").with(writers(mv.fixed(), "errFound", "Y")));
        c.add(mv.named("MOVE no status update").with(writers(mv.fixed(), "statusUpd", "N")));
        List<Arguments> out = new ArrayList<>();
        for (Change x : c) out.add(Arguments.of(x));
        out.add(Arguments.of(new Change("GO VEHSUPR group", 1, "GO", "VEHSUPR", YES_MARKS, "11-14-2026", "0200", "x", "", "A", "", go.fixed(), null, SMALL)));
        out.add(Arguments.of(new Change("MOVE from 0095", 7, "", "GRP1", Map.of("S0000102", "1104", "S0000103", "0099"), "11-14-2026", "0200", "x", "", "", "",
                mv.fixed(), null, SMALL)));
        out.add(Arguments.of(new Change("odd input", 1, " go ", "GRP1", Map.of("H0000101", " yes ", "S0000102", "\u00e9t\u00e9"), " 11-14-2026 ", " 0200 ",
                "Caf\u00e9 \u2713 narrative", " hy ", " a ", " H0000101 ", go.fixed(), null, SMALL)));
        return out.stream();
    }

    static IncidentsTrackingChangeService.ChangeRequest request(Change x, String car) {
        return new IncidentsTrackingChangeService.ChangeRequest(x.action(), x.status(), car, x.changes(), x.date(), x.time(), x.narr(), x.pmLoc(), x.pmTeam(),
                x.selected());
    }

    static EngineIncidentsTrackingChangeService.ChangeRequest oldRequest(Change x, String car) {
        return new EngineIncidentsTrackingChangeService.ChangeRequest(x.action(), x.status(), car, x.changes(), x.date(), x.time(), x.narr(), x.pmLoc(),
                x.pmTeam(), x.selected());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("changes")
    void change(Change x) {
        String car = x.name().contains("0095") ? "0095" : "1101";
        var req = request(x, car);
        var oldReq = oldRequest(x, car);
        assertThat(Differential.compare(SEEDS, x.pool(), x.fixed(), d -> oldApi(d, x.clock() == null ? d.clock : x.clock()).change(oldReq, x.group()),
                CHANGES.noting(d -> newApi(d, x.clock() == null ? d.clock : x.clock()).change(req, x.group())))).isEmpty();
        assertThat(Differential.compare(SEEDS / 8, POOL, Map.of(), d -> oldApi(d, d.clock).change(oldReq, x.group()),
                CHANGES.noting(d -> newApi(d, d.clock).change(req, x.group())))).isEmpty();
    }

    @AfterAll
    static void everyProgramAndMessage() {
        CHANGES.check(PROGRAMS, MESSAGES.subList(15, MESSAGES.size()));
    }
}
