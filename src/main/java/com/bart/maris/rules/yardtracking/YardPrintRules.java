package com.bart.maris.rules.yardtracking;

import com.bart.maris.rules.Backend;
import com.bart.maris.rules.Egl;
import com.bart.maris.rules.Programs;
import com.bart.maris.rules.Rec;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The yard car list hard copy (old VHYT24I): the printers (VHYT01IS-INIT-X, WS70A01), and Hard Copy (VHYT24IS-SUB), which
 * submits the yard's report program: VHYT24A for HY (always sent as HY), VHYT02E DPX, VHYT02C PBX, VHYT24B CY, VHYT24C RY,
 * VHYT24D DY, VHYT24E MBX, VHYT02F SVB, VHYT02G SW. Any other yard submits nothing.
 *
 * <p>Kept as the screen had it: a URC of 100 counts as submitted, and the message-box inserts name the screen as VHYT01I
 * for the VHYT24A / VHYT02x programs and VHYT24I for VHYT24B..E, with VHYT24A as the program for all the VHYT02x ones.
 */
public final class YardPrintRules {
    /** the yards VHYT24IS-SUB prints for, in its order */
    public static final List<String> YARDS = List.of("HY", "DPX", "PBX", "CY", "RY", "DY", "MBX", "SVB", "SW");

    /** one yard's submit: program, the screen and program names its message box shows */
    private record Submit(String program, String screen, String applName, boolean hayward) {}

    private static final Map<String, Submit> SUBMITS = Map.of(
            "HY", new Submit("VHYT24A", "VHYT01I", "VHYT24A", true),
            "DPX", new Submit("VHYT02E", "VHYT01I", "VHYT24A", false),
            "PBX", new Submit("VHYT02C", "VHYT01I", "VHYT24A", false),
            "CY", new Submit("VHYT24B", "VHYT24I", "VHYT24B", false),
            "RY", new Submit("VHYT24C", "VHYT24I", "VHYT24C", false),
            "DY", new Submit("VHYT24D", "VHYT24I", "VHYT24D", false),
            "MBX", new Submit("VHYT24E", "VHYT24I", "VHYT24E", false),
            "SVB", new Submit("VHYT02F", "VHYT01I", "VHYT24A", false),
            "SW", new Submit("VHYT02G", "VHYT01I", "VHYT24A", false));

    private final Programs programs;
    public final ScreenMessage message = new ScreenMessage();

    public YardPrintRules(Backend backend) {
        this.programs = new Programs(backend);
    }

    public record Printer(String location, String name) {}

    /** VHYT01IS-INIT-X: WS70A01's printers (rows with a VTAM name) */
    public List<Printer> printers() {
        Rec data = new Rec("WS70A01_DATA");
        programs.call("WS70A01", data);
        message.after("WS70A01", programs);
        if (message.checkExt(programs, "WS100I", "WS70A01")) {
            long urc = programs.urc();
            if (urc != 0 && urc != 4) message.fromControl(programs);
        }
        List<Printer> out = new ArrayList<>();
        for (Object r : data.rows("dataRow")) {
            if (!(r instanceof Map<?, ?> m)) continue;
            String name = text(m.get("vtamName")).strip();
            if (!name.isEmpty()) out.add(new Printer(text(m.get("prtrLocDesc")).strip(), name));
        }
        return out;
    }

    /** VHYT24IS-SUB for a yard on a printer (VHDVS4IW-PASSVALUE.VTAM-NAME, char 8) */
    public void submit(String yard, String printer) {
        Submit s = SUBMITS.get(Egl.rtrim(Egl.fit(yard, 3)));
        if (s == null) return;
        String program = s.program();
        Rec crit = new Rec(program + "_CRIT"), data = new Rec(program + "_DATA");
        crit.set("yrdTrkgYrd", s.hayward() ? "HY" : Egl.fit(yard, 3));
        crit.set("reptType", Egl.fit(printer, 8));
        programs.call(program, crit, data);
        message.after(program, programs);
        if (message.checkExt(programs, s.screen(), s.applName())) {
            long urc = programs.urc();
            if (urc != 0 && urc != 4 && urc != 100) message.fromControl(programs);
        }
    }

    private static String text(Object v) {
        return v == null ? "" : v instanceof Number n ? Egl.plain(n) : v.toString();
    }
}
