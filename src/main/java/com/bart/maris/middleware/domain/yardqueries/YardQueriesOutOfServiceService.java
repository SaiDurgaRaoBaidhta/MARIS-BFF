package com.bart.maris.middleware.domain.yardqueries;

import com.bart.maris.middleware.domain.InvalidRequestException;
import com.bart.maris.middleware.domain.common.LegacyBackend;
import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.rules.Backend;
import com.bart.maris.rules.yardqueries.OutOfServiceRules;
import com.bart.maris.rules.yardqueries.YardLocationRules;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Set;

/**
 * The reason out of service report (old VHYT32I, opened by VHYT27I's Display for report 6, detail, or 7, summary): the reason
 * changes in the date range (VHYT32A), their out of service times (VHYT32B, which records the run in MARIS's validation
 * date table) and, for the summary, the totals by reason (VHYT32C) sorted by VHYT32D (MARIS's report work table). The rules
 * are in {@link OutOfServiceRules}; for report 7 the window presses its Show Summary button itself, and so does the API.
 */
public class YardQueriesOutOfServiceService {
    /** VHYT27IW.REPORT-INDEX of the two reports, as VHYT27I-DISPLAY opens VHYT32I for them */
    static final int DETAIL = 6, SUMMARY = OutOfServiceRules.SUMMARY;

    private final Backend backend;
    private final Clock clock;
    private final String terminal;

    public YardQueriesOutOfServiceService(LegacyProgramService legacy, Clock clock, String terminal) {
        this.backend = new LegacyBackend(legacy);
        this.clock = clock;
        this.terminal = terminal == null ? "" : terminal;
    }

    public YardQueriesOutOfService report(String yard, String from, String to, boolean summary, String group) {
        return report(yard, from, to, summary, group, Set.of());
    }

    /** the report; {@code notCalled}: programs not called (only for the read-only live test: VHYT32B and VHYT32D write) */
    public YardQueriesOutOfService report(String yard, String from, String to, boolean summary, String group, Set<String> notCalled) {
        String f = mdy(from), t = mdy(to);
        String y = yard == null ? "" : yard.strip().toUpperCase(Locale.ROOT);
        OutOfServiceRules r = new OutOfServiceRules(notCalled.isEmpty() ? backend : new YardQueriesSkippingBackend(backend, notCalled), clock);
        r.passed(y, f, t, summary ? SUMMARY : DETAIL, group == null ? "" : group, terminal);
        r.open();
        // nothing changed in the range: VHYT32IS-REFORMAT never runs, so there are no totals (the work fields keep their start values)
        boolean timed = r.timed();
        return new YardQueriesOutOfService(r.heading(), r.shop(), r.from(), r.to(), r.runTime(), OutOfServiceRules.DAYS_CAPTION,
                timed ? r.totalDays() : null, OutOfServiceRules.TIME_CAPTION, timed ? r.totalTime() : null, OutOfServiceRules.DETAIL_GROUPS,
                table(r.detail()), summary ? OutOfServiceRules.SUMMARY_NOTE : null, summary ? table(r.summary()) : null);
    }

    private static YardQueriesYardLocation.Table table(YardLocationRules.Table t) {
        return YardQueriesYardLocationService.table(t);
    }

    /** yyyy-MM-dd -&gt; the MM-DD-YYYY VHYT27I's date fields hold; anything else is refused with VHYT27I's date message */
    private static String mdy(String iso) {
        String d = iso == null ? "" : iso.strip();
        try {
            LocalDate.parse(d);
        } catch (DateTimeParseException e) {
            throw new InvalidRequestException(OutOfServiceRules.BAD_DATES);
        }
        return d.substring(5, 7) + "-" + d.substring(8) + "-" + d.substring(0, 4);
    }
}
