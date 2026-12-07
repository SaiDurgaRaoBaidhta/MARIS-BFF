package com.bart.maris.rules.consist;

import com.bart.maris.rules.Backend;
import com.bart.maris.rules.Programs;
import com.bart.maris.rules.Rec;
import java.util.Map;

/**
 * The consist screens' program calls on their {@link Mem} records: {@code try call "PROG"(XDCONTROL, A, B); end}.
 * XDCONTROL is the screen's one shared record ({@link Programs#xd}); a call that does not go through leaves every record
 * as it was and {@link #errorCode} not "00000000".
 */
public final class Calls {
    public final Programs programs;

    public Calls(Backend backend) {
        this.programs = new Programs(backend);
    }

    /** runs a program with XDCONTROL first, then the records in the program's parameter order; true when it went through */
    public boolean call(String program, Mem... records) {
        return run(program, true, records);
    }

    /** runs a program that has no XDCONTROL parameter */
    public boolean callWithoutControl(String program, Mem... records) {
        return run(program, false, records);
    }

    private boolean run(String program, boolean control, Mem... records) {
        Rec[] recs = new Rec[records.length];
        Object[] before = new Object[records.length];
        for (int k = 0; k < records.length; k++) {
            recs[k] = new Rec(records[k].name);
            for (Map.Entry<String, Object> e : records[k].values().entrySet()) recs[k].set(e.getKey(), e.getValue());
            before[k] = recs[k].values();
        }
        boolean ok = control ? programs.call(program, recs) : programs.callWithoutControl(program, recs);
        for (int k = 0; k < recs.length; k++) if (recs[k].values() != before[k]) records[k].load(recs[k].values());
        for (Mem r : records) r.touched();                                  // every record handed over counts as written, gone through or not
        return ok;
    }

    /** sysVar.errorCode after the last call */
    public String errorCode() {
        return programs.errorCode;
    }

    /** MRSCommonCode.XXA0IS-CHECK_EXT: XXEXT_CALL.URC 0 when the last call went through (99 otherwise) */
    public boolean wentThrough() {
        return Mem.eq(programs.errorCode, Programs.OK) || Mem.eq(programs.errorCode, " ");
    }

    /** XDCONTROL.URC */
    public long urc() {
        return programs.urc();
    }

    /** XDCONTROL.URC is 0 or 4 */
    public boolean done() {
        long u = urc();
        return u == 0 || u == 4;
    }

    /** XDCONTROL.UMSGCODE */
    public String msgCode() {
        return programs.xd.text("umsgcode");
    }

    /** XDCONTROL.UMSGINS[i] */
    public String msgIns(int i) {
        return programs.xd.text("umsgins[" + i + "]");
    }
}
