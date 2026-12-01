package com.bart.maris.rules;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Program calls the way the old screens made them: {@code try call "PROG"(XDCONTROL, CRIT, DATA); end}.
 *
 * <p>XDCONTROL is one record shared by every call of a screen: each call sends it as it is and gets it back.
 * When a call does not go through, every record keeps its values (XDCONTROL included) and {@link #errorCode} is not
 * "00000000", which is what the screens' XXA0IS-CHECK_EXT looked at.
 */
public final class Programs {
    public static final String OK = "00000000";

    private final Backend backend;
    /** the screen's XDCONTROL: urc, urowcnt, umsgcode, umsgins[1..3] */
    public final Rec xd = new Rec("XDCONTROL");
    /** sysVar.errorCode after the last call */
    public String errorCode = OK;

    public Programs(Backend backend) {
        this.backend = backend;
    }

    /** runs a program with XDCONTROL first, then the given records in the program's parameter order */
    public boolean call(String program, Rec... records) {
        return callWith(program, true, records);
    }

    /** runs a program that has no XDCONTROL parameter */
    public boolean callWithoutControl(String program, Rec... records) {
        return callWith(program, false, records);
    }

    private boolean callWith(String program, boolean control, Rec... records) {
        Map<String, Map<String, Object>> in = new LinkedHashMap<>();
        if (control) in.put(xd.name, Rec.deepCopy(xd.values()));
        for (Rec r : records) in.put(r.name, Rec.deepCopy(r.values()));
        Map<String, Map<String, Object>> out;
        try {
            out = backend.call(program, in);
        } catch (BackendException e) {
            errorCode = "SVCFAIL";
            return false;
        }
        if (control && out.containsKey(xd.name)) xd.replace(out.get(xd.name));
        for (Rec r : records) if (out.containsKey(r.name)) r.replace(out.get(r.name));
        errorCode = OK;
        return true;
    }

    /** XDCONTROL.URC */
    public long urc() {
        return xd.num("urc");
    }

    /** XDCONTROL.UROWCNT */
    public long rowCount() {
        return xd.num("urowcnt");
    }

    /** URC 0 or 4: the program did its work */
    public boolean done() {
        long u = urc();
        return u == 0 || u == 4;
    }
}
