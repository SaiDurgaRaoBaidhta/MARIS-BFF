package com.bart.maris.middleware.domain.configqueries;

import com.bart.maris.middleware.domain.common.LegacyBackend;
import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.rules.Backend;
import com.bart.maris.rules.config.ComponentAddRules;
import java.time.Clock;
import java.util.List;

/**
 * Add a component serial to stock (old screen VHCF21I): the component types (VHCF21A) and today's date, a type's stock
 * numbers (VHCF21B), and Update: the date and missing-data checks, serial already there? (VHCF21C), then the tracking
 * code (VHCF21E) and the insert as STO / INV (VHCF21D). The rules are in {@link ComponentAddRules}.
 */
public final class ConfigQueriesComponentAddService {
    public record Options(List<String> componentTypes, List<String> actions, String date, List<String> notices) {}

    public record Stocks(List<String> stocks, List<String> notices) {}

    /** @param added the old screen's success text was shown */
    public record Result(boolean added, String message, List<String> notices) {}

    private final Backend backend;
    private final Clock clock;
    private final String terminal;

    public ConfigQueriesComponentAddService(LegacyProgramService legacy, Clock clock, String terminal) {
        this.backend = new LegacyBackend(legacy);
        this.clock = clock;
        this.terminal = terminal == null ? "" : terminal;
    }

    private ComponentAddRules open() {
        ComponentAddRules r = new ComponentAddRules(backend, clock, terminal);
        r.open();
        return r;
    }

    /** the screen opens: its component types (VHCF21A) and the date it proposes */
    public Options options(String group) {
        ComponentAddRules r = open();
        return new Options(r.types(), ComponentAddRules.ACTIONS, r.date(), List.of());
    }

    /** a component type chosen: its stock numbers (VHCF21B) */
    public Stocks stocks(String group, String type) {
        ComponentAddRules r = open();
        choose(r, type);
        return new Stocks(r.stocks(), List.of());
    }

    /** Update: the checks, then the serial added to stock */
    public Result add(String group, String type, String stock, String serial, String date) {
        ComponentAddRules r = open();
        choose(r, type);
        r.enter(nz(stock), nz(serial), nz(date));
        r.update();
        String msg = r.message().strip();
        return new Result(msg.equals(ComponentAddRules.SUCCESS), msg, List.of());
    }

    /** choosing a type in the list runs VHCF21I-GET-STOCK; nothing chosen, the list never fired */
    private static void choose(ComponentAddRules r, String type) {
        if (!nz(type).isEmpty()) r.chooseType(nz(type));
    }

    private static String nz(String s) {
        return s == null ? "" : s.strip();
    }
}
