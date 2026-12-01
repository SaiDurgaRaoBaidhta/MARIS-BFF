package com.bart.maris.middleware.domain.yardtracking;

import com.bart.maris.middleware.domain.InvalidRequestException;
import com.bart.maris.middleware.domain.LegacyBusinessException;
import com.bart.maris.middleware.domain.common.LegacyBackend;
import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.middleware.legacy.control.MessageResolver;
import com.bart.maris.middleware.legacy.control.XdControl;
import com.bart.maris.rules.Backend;
import com.bart.maris.rules.yardtracking.ScreenMessage;
import com.bart.maris.rules.yardtracking.YardPrintRules;
import java.util.List;
import java.util.Locale;

/**
 * The yard car list hard copy (old VHYT24I, opened from the yard maps with the yard): the printers (WS70A01), then Hard Copy
 * submits the yard's report program, which VHYT24IS-SUB chooses by yard (VHYT24A Hayward, VHYT02E/VHYT02C Dublin and
 * Pittsburg, VHYT24B..E Concord, Richmond, Daly City, Millbrae, VHYT02F/G the others). The rules are in {@link YardPrintRules}.
 */
public final class YardTrackingYardPrintService {
    private final Backend backend;
    private final MessageResolver messages;

    public YardTrackingYardPrintService(LegacyProgramService legacy, MessageResolver messages) {
        this.backend = new LegacyBackend(legacy);
        this.messages = messages;
    }

    /** the yards the old Hard Copy prints for */
    public List<String> yards() {
        return YardPrintRules.YARDS;
    }

    /** the printers (VHYT01IS-INIT-X, WS70A01) */
    public YardTrackingMove.PrintOptions options(String yard) {
        String y = yard(yard);
        YardPrintRules r = new YardPrintRules(backend);
        List<YardPrintRules.Printer> printers = r.printers();
        failed(r.message);
        return new YardTrackingMove.PrintOptions(y, printers.stream().map(p -> new YardTrackingMove.Printer(p.location(), p.name())).toList());
    }

    /** Hard Copy on a printer: the yard's report program (VHYT24IS-SUB) */
    public void print(String yard, String printer) {
        String y = yard(yard), p = printer == null ? "" : printer.strip();
        if (p.isEmpty()) throw new InvalidRequestException("Choose a printer.");
        YardPrintRules r = new YardPrintRules(backend);
        r.submit(y, p);
        failed(r.message);
    }

    private static String yard(String yard) {
        String y = yard == null ? "" : yard.strip().toUpperCase(Locale.ROOT);
        if (!YardPrintRules.YARDS.contains(y)) throw new InvalidRequestException("The yard is one of " + String.join(", ", YardPrintRules.YARDS) + ".");
        return y;
    }

    /** a program's error the old screen shows in its message box (XXMESSAGE) */
    private void failed(ScreenMessage m) {
        if (!m.shown()) return;
        throw new LegacyBusinessException(m.program(), XdControl.from(m.control()), messages.resolve(m.code(), m.inserts()));
    }
}
