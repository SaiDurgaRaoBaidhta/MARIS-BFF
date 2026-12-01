package com.bart.maris.middleware.domain.yardqueries;

import com.bart.maris.middleware.domain.common.LegacyBackend;
import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.rules.Backend;
import com.bart.maris.rules.yardqueries.YardLocationRules;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The yard location status report (old VHYT26I, opened by VHYT27I's Display for report 2): the yard's cars (VHYT26A), the
 * shop / yard exchange (VHYT30A), the summary by out of service reason (sorted by VHYT26C, which writes MARIS's report work
 * table) and the out of town summary by home yard and car type. The rules are in {@link YardLocationRules}.
 */
public class YardQueriesYardLocationService {
    private final Backend backend;
    private final Clock clock;
    private final String terminal;

    public YardQueriesYardLocationService(LegacyProgramService legacy, Clock clock, String terminal) {
        this.backend = new LegacyBackend(legacy);
        this.clock = clock;
        this.terminal = terminal == null ? "" : terminal;
    }

    /** the report for a yard (VHYT27I passes the chosen yard as it is; blank stays blank for VHYT26A) */
    public YardQueriesYardLocation report(String yard) {
        return report(yard, Set.of());
    }

    /**
     * the report, with the given programs not called (they answer with their own input): only for the read-only live test,
     * which must never call VHYT26C (it writes MARIS's report work table)
     */
    public YardQueriesYardLocation report(String yard, Set<String> notCalled) {
        String y = yard == null ? "" : yard.strip().toUpperCase(Locale.ROOT);
        YardLocationRules r = new YardLocationRules(notCalled.isEmpty() ? backend : new YardQueriesSkippingBackend(backend, notCalled), clock);
        r.passed(y, terminal);
        r.open();
        return new YardQueriesYardLocation(YardLocationRules.TITLE, r.yardName(), r.runDate(), r.runTime(), YardLocationRules.TOTAL_CAPTION,
                r.totalCars(), r.testTracks() ? YardLocationRules.TEST_TRACKS : null, table(r.cars()), table(r.reasons()), table(r.homeYards()),
                YardLocationRules.EXCHANGE_TITLE, table(r.exchange()), YardLocationRules.HOME_YARDS_BUTTON, YardLocationRules.REASONS_BUTTON);
    }

    /** a table as the window shows it, without the blank rows at its end (the old lists stop at the last filled row on screen) */
    static YardQueriesYardLocation.Table table(YardLocationRules.Table t) {
        List<List<String>> rows = new ArrayList<>(t.rows());
        while (!rows.isEmpty() && rows.get(rows.size() - 1).stream().allMatch(c -> c.isEmpty() || c.equals("0"))) rows.remove(rows.size() - 1);
        return new YardQueriesYardLocation.Table(t.headings(), rows);
    }
}
