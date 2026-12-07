package com.bart.maris.rules.yardtracking;

import com.bart.maris.rules.Backend;
import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * What the two track windows (old VHYT08I "Yard Detail Inquiry" and VHYT11I "Car Move") share: their records (kept as the
 * old bytes, {@link Mem}), the VHYT08IS statement groups both run (-INIT-X with -L-SHOP, -INIT-Y with -CAR-TYPE,
 * -VALIDATE with -LABEL, -GRP-ACCES, VHYT01IS-INIT-Y, VHYTIS-ACCES-MOVE), the per-position load block, the "first car
 * marked, then the car after it" search (-FROM-CAR / -TO-CAR, written out for each group of ten positions), and
 * MRSCommonCode.XXA0IS-CHECK_EXT.
 *
 * <p>Like the old window, the trigger fields a statement group writes act after the group returns, each once, in the
 * order first written ({@link #run}); any write counts, whatever the value. A group called from another group's code
 * runs neither those nor its "hasExecuted" chain: only {@link #run} does.
 */
abstract class TrackWindow {
    static final String Y = "Y", YELLOW = "YELLOW", GREY = "GREY80", SKY = "SKY BLUE";
    /** the orientation marks' car types, in the order the load groups compare them */
    static final String[] TYPES = {"A", "C", "B", "D", "E", "L", "M", "K"};
    static final BigDecimal ONE = BigDecimal.ONE, THIRTY = BigDecimal.valueOf(30);

    final Calls calls;
    private final Map<String, Mem> byName = new LinkedHashMap<>();
    final Mem pass = rec("MRSYardTracking.VHYT08IW-PASSVALUE"), aCrit = rec("MRSYardTracking.VHYT08A_CRIT"), aData = rec("MRSYardTracking.VHYT08A_DATA"),
            xxMessage = rec("MRSCommonCode.XXMESSAGE"), ext = rec("MRSCommonCode.XXEXT_CALL_Level77Items"), iw1 = rec("MRSYardTracking.VHYT08IW-1"),
            trig = rec("MRSYardTracking.VHYT08IW-TRIGGER"), iw2 = rec("MRSYardTracking.VHYT08IW-2"), iw3 = rec("MRSYardTracking.VHYT08IW-3"),
            bData = rec("MRSYardTracking.VHYT08B_DATA"), bCrit = rec("MRSYardTracking.VHYT08B_CRIT"), cCrit = rec("MRSYardTracking.VHYT08C_CRIT"),
            cData = rec("MRSYardTracking.VHYT08C_DATA"), statCor = rec("MRSYardTracking.VHYT11IW-STAT-COR"), vh01 = rec("MRSVehicleMenu.VH01A01_DATA"),
            pass11 = rec("MRSYardTracking.VHYT11IW-PASSVALUE"), trig11 = rec("MRSYardTracking.VHYT11IW-TRIGGER"),
            ic03 = rec("MRSYardTrackingReport.VHIC03IW-PASSVALUE"), msg11 = rec("MRSYardTracking.VHYT11IW-MESSAGE"),
            a02Crit = rec("MRSVehicleMenu.VH01A02_CRIT"), a02Data = rec("MRSVehicleMenu.VH01A02_DATA"), buttom = rec("MRSYardTracking.VHYTIW-BUTTOM"),
            fData = rec("MRSYardTracking.VHYT08F_DATA"), fCrit = rec("MRSYardTracking.VHYT08F_CRIT"), cnt = rec("MRSYardTracking.VHYT08IW-CNT"),
            hCrit = rec("MRSYardTracking.VHYT08H_CRIT"), hData = rec("MRSYardTracking.VHYT08H_DATA");

    /** the windows the screen opened, in order */
    public final List<String> opened = new ArrayList<>();
    /** per running statement group: the connected trigger fields it wrote, in first-write order */
    private final Deque<Set<String>> written = new ArrayDeque<>();
    /** sysVar.arrayIndex after an "in" test */
    private int arrayIndex;

    TrackWindow(Backend backend) {
        this.calls = new Calls(backend);
    }

    final Mem rec(String qualified) {
        Mem m = TrackLayouts.record(qualified);
        byName.put(m.name.toUpperCase(Locale.ROOT), m);
        return m;
    }

    /** a record variable of the old screen by its name (VHYT08IW-1, VHYT08IW-TRIGGER ...) */
    public Mem record(String var) {
        Mem m = byName.get(var.toUpperCase(Locale.ROOT));
        if (m == null) throw new IllegalArgumentException("no record " + var);
        return m;
    }

    // ---- statement groups and their triggers -----------------------------------------------------------------------

    /** runs a statement group, then what the trigger fields it wrote are connected to (each once, first write first) */
    final void run(Runnable group) {
        written.push(new LinkedHashSet<>());
        Set<String> fired;
        try {
            group.run();
        } finally {
            fired = written.pop();
        }
        for (String key : fired) react(key);
    }

    /** what the window does when a connected trigger field ("REC.FIELD") was written by a group */
    abstract void react(String key);

    /** a write to a trigger field the window connected to a group or a window */
    final void fire(Mem m, String field, String value) {
        m.set(field, value);
        if (!written.isEmpty()) written.peek().add(m.name + "." + field);
    }

    /** "Y" written to an ENABLE- / DISABLE- field (a button's state) */
    final void flag(Mem m, String field) {
        m.set(field, Y);
        switched(m, field);
    }

    /** a button state written; the screens that read them back keep them */
    void switched(Mem m, String field) {}

    // ---- helpers ------------------------------------------------------------------------------------------------------

    static boolean is(Mem m, String field, Object value) {
        return Mem.eq(m.at(field).read(), value);
    }

    static boolean is(Mem.Ref r) {
        return Mem.eq(r.read(), Y);
    }

    static boolean blank(Mem m, String field) {
        return Mem.eq(m.at(field).read(), " ");
    }

    static void inc(Mem m, String field, long by) {
        m.set(field, m.num(field).add(BigDecimal.valueOf(by)));
    }

    /** XDCONTROL.URC 0 or 4 */
    final boolean done() {
        return calls.done();
    }

    /** MRSCommonCode.XXA0IS-CHECK_EXT; true when XXEXT_CALL.URC is 0 */
    final boolean checkExt() {
        if (calls.wentThrough()) {
            ext.set("URC", 0);
        } else {
            ext.set("URC", 99);
            xxMessage.set("UMSGCODE", "EXT CALL ERROR");
            xxMessage.at("UMSGINS", 1).set(ext.at("UEXTNAM"));
            xxMessage.at("UMSGINS", 2).set(ext.at("UAPPLNAM"));
            xxMessage.at("UMSGINS", 3).set(calls.errorCode());
        }
        return ext.n("URC") == 0;
    }

    /** XXMESSAGE = XDCONTROL's message */
    final void controlMessage() {
        xxMessage.set("UMSGCODE", calls.msgCode());
        for (int i = 1; i <= 3; i++) xxMessage.at("UMSGINS", i).set(calls.msgIns(i));
    }

    final void ext(String screen, String program) {
        ext.set("UEXTNAM", screen);
        ext.set("UAPPLNAM", program);
    }

    // ---- VHYT08IS groups both windows run ----------------------------------------------------------------------------

    /** VHYT08IS-INIT-X: the yard and track (VHYT08B), then -L-SHOP */
    final void initX() {
        iw2.clear();
        pass.set("POSN-NO-X", 0);
        pass.set("POSN-NO-Y", 0);
        pass.set("CLICK-COUNT", 0);
        pass11.set("FROM-POST", 0);
        pass11.set("TO-POST", 0);
        pass11.set("FROM-POSITION", 0);
        pass11.set("TO-POSITION", 0);
        pass11.set("FROM-CAR", " ");
        pass11.set("TO-CAR", " ");
        aCrit.at("YRD-SUB-LOC").set(pass.at("YRD-SUB-LOC"));
        iw2.at("YRD").set(pass.at("YRD_TRKG_YRD"));
        iw2.set("YRD-FILLER1", " - ");
        bCrit.at("YRD").set(pass.at("YRD_TRKG_YRD"));
        iw2.at("YRD-SUB-LOC").set(pass.at("YRD-SUB-LOC"));
        bCrit.at("YRD-SUB-LOC").set(pass.at("YRD-SUB-LOC"));
        iw2.set("LOC-FILLER1", "-");
        ext("VHYT08I", "VHYT08B");
        calls.call("VHYT08B", bCrit, bData);
        if (checkExt()) {
            if (done()) {
                iw2.at("YRD-DESC").set(bData.at("YRD-DESC"));
                iw2.at("YRD-SUB-LOC-DESC").set(bData.at("YRD-SUB-LOC-DESC"));
                lShop();
            } else {
                controlMessage();
            }
        }
    }

    /** VHYT08IS-L-SHOP: the move-to locations (VHYT08F) and the tracks whose order can be fixed (VHYT08H); no CHECK_EXT */
    private void lShop() {
        fCrit.at("YRD-TRKG-YRD").set(iw2.at("YRD"));
        fCrit.at("YRD-SUB-LOC").set(iw2.at("SUB-LOC"));
        calls.call("VHYT08F", fCrit, fData);
        if (!done()) {
            controlMessage();
            return;
        }
        cnt.set("SHOP-ROW-CNT", calls.programs.rowCount());
        trig.set("LOAD-SHOP-LOC", Y);
        hCrit.at("YRD-TRKG-YRD").set(iw2.at("YRD"));
        hCrit.at("YRD-SUB-LOC").set(iw2.at("SUB-LOC"));
        calls.call("VHYT08H", hCrit, hData);
        if (!done()) {
            controlMessage();
            return;
        }
        cnt.set("FIX-ROW-CNT", calls.programs.rowCount());
    }

    /** VHYT08IS-INIT-Y: the car types' orientation marks (VHYT08C, with an empty VHYT08C_CRIT) */
    final void initY() {
        ext("VHYT08I", "VHYT08C");
        calls.call("VHYT08C", cCrit, cData);
        if (checkExt()) {
            if (done()) {
                pass.set("CAR-TYPE-COUNT", calls.programs.rowCount());
                carType();
            } else {
                controlMessage();
            }
        }
    }

    /** VHYT08IS-CAR-TYPE: each car type's left / right orientation marks */
    private void carType() {
        pass.set("CAR-COUNTER", 1);
        while (Mem.compare(pass.at("CAR-COUNTER").read(), pass.at("CAR-TYPE-COUNT").read()) <= 0) {
            int i = (int) pass.n("CAR-COUNTER");
            Object type = cData.at("CAR-TYPE", i).read();
            if (Mem.eq(type, "A2")) marks("A", i);
            else if (Mem.eq(type, "C1") || Mem.eq(type, "C2")) marks("C", i);
            else if (Mem.eq(type, "B2")) marks("B", i);
            if (Mem.eq(type, "D1")) marks("D", i);
            else if (Mem.eq(type, "E1")) marks("E", i);
            if (Mem.eq(type, "L1")) marks("L", i);
            else if (Mem.eq(type, "M1")) marks("M", i);
            if (Mem.eq(type, "K1") || Mem.eq(type, "K2")) marks("K", i);
            inc(pass, "CAR-COUNTER", 1);
        }
    }

    private void marks(String t, int i) {
        pass.at("CAR-" + t + "-LEFT-ORIENTATION").set(cData.at("LFT-ORIENTATION-CD", i));
        pass.at("CAR-" + t + "-RIGHT-ORIENTATION").set(cData.at("RGT-ORIENTATION-CD", i));
    }

    /** VHYT08IS-VALIDATE (START-COUNTER 1 only when the pass value's track is T-95) */
    final void validate() {
        trig.set("PAGENO", 1);
        if (is(pass, "YRD-SUB-LOC", "T-95")) {
            trig.set("START-COUNTER", 1);
        } else {
            flag(trig, "DISABLE-NXT");
            flag(trig, "DISABLE-PRV");
        }
        label();
    }

    /** VHYT08IS-LABEL: the 30 position numbers of the page */
    final void label() {
        for (int n = 1; n <= 30; n++) {
            iw3.set("LABEL-" + n + "-RIGHT", "-");
            iw3.set("LABEL-" + n + "-LEFT", "-");
        }
        trig.set("LABELNO", trig.num("PAGENO").subtract(ONE));
        trig.set("LABELNO", trig.num("LABELNO").multiply(THIRTY));
        for (int n = 1; n <= 30; n++) iw3.set("LABEL-" + n + "-CENTER", trig.num("LABELNO").add(BigDecimal.valueOf(n)));
    }

    /**
     * the block every load group writes for position n from a VHYT08A row. t95: the pseudo train column may show the
     * train and dash (VEH-CON, CON-DASH) — always when the row has one (VHYT08I), only when the row has no consist
     * (conBlank, VHYT11I's T-95 groups); stat: the status field written (VEH-STATn, 6 characters, or VEH-STAT-n, 8 with
     * the "TI" mark); con: whether the group writes CON-n from CON-NO; rightTypes: the car types whose right mark counts
     */
    final void slot(Mem color, int n, int row, boolean t95, boolean conBlank, boolean con, String stat, String[] rightTypes) {
        iw1.at("HOME-YRD-" + n).set(aData.at("HOME-YRD", row));
        if (con) iw1.at("CON-" + n).set(aData.at("CON-NO", row));
        if (t95) {
            pass.at("VEH-CON-NO").set(aData.at("VEH-CON-NO", row));
            pass.set("VEH-FILLER", "-");
            pass.at("VEH-DASH-NO").set(aData.at("VEH-DASH-NO", row));
            if ((!conBlank || blank(iw1, "CON-" + n)) && !blank(pass, "VEH-CON-NO")) iw1.at("CON-" + n).set(pass.at("VEH-CON"));
        }
        iw1.at("CAR-NO-" + n + "-CENTER").set(aData.at("CAR-NO", row));
        iw1.at(stat).set(aData.at("VEH-STAT", row));
        iw1.at("VEH-STAT-PREV-" + n).set(aData.at("VEH-STAT-PREV", row));
        iw1.set("VEH-STAT" + n + "-TI", is(aData.at("TRAIN-INCD-IND", row)) ? "TI" : " ");
        statCor.set("CAR-" + n + "-STAT-COLOR", is(iw1, "VEH-STAT-" + n, "GO") || is(iw1, "VEH-STAT-" + n, "USABLE") ? "BLACK" : "red");
        color.set("CAR-" + n + "-COLOR", is(iw1, "VEH-STAT-PREV-" + n, "USABLE") ? SKY : GREY);
        Object o = aData.at("VAGen_ORIENTATION", row).read();
        if (anyMark(o, "LEFT", TYPES)) iw1.at("CAR-NO-" + n + "-LEFT").set(aData.at("VAGen_ORIENTATION", row));
        else if (anyMark(o, "RIGHT", rightTypes)) iw1.at("CAR-NO-" + n + "-RIGHT").set(aData.at("VAGen_ORIENTATION", row));
    }

    private boolean anyMark(Object orientation, String side, String[] types) {
        for (String t : types) if (Mem.eq(orientation, pass.at("CAR-" + t + "-" + side + "-ORIENTATION").read())) return true;
        return false;
    }

    /** VHYT01IS-INIT-Y: the user group's button access (VH01A02) */
    final void initYMenu() {
        a02Crit.at("USER-GRP").set(vh01.at("USER-GROUP"));
        ext("VH001I", "VH01A02");
        calls.call("VH01A02", a02Crit, a02Data);
        if (checkExt() && !done()) controlMessage();
    }

    /** "part" in VH01A02_DATA.PART-NAME: sets sysVar.arrayIndex (0 when not found) */
    final boolean hasPart(String part) {
        for (int i = 1; i <= 30; i++) {
            if (Mem.eq(a02Data.at("PART-NAME", i).read(), part)) {
                arrayIndex = i;
                return true;
            }
        }
        arrayIndex = 0;
        return false;
    }

    final boolean allowed() {
        return is(a02Data.at("ACCESS-ALLOW", arrayIndex));
    }

    /** VHYT08IS-GRP-ACCES: which of Move Yard, Move Car and Fix Order the group may use */
    final void grpAcces() {
        if (is(iw2, "SUB-LOC", "T-95")) {
            if (hasPart("pbtMoveYard")) flag(buttom, allowed() ? "ENABLE-MOVEYRD" : "DISABLE-MOVEYRD");
            else flag(buttom, "DISABLE-MOVEYRD");
        } else {
            flag(buttom, "DISABLE-MOVEYRD");
        }
        if (hasPart("pbtMoveCar")) flag(buttom, allowed() ? "ENABLE-MOVECAR" : "DISABLE-MOVECAR");
        else flag(buttom, "DISABLE-MOVECAR");
        if (is(cnt, "YES-FIX", Y)) {
            if (hasPart("pbtFixOrder")) {
                if (allowed()) {
                    flag(buttom, "ENABLE-FIX");
                    flag(trig, "ENABLE-FIX");
                } else {
                    flag(buttom, "DISABLE-FIX");
                }
            } else {
                flag(buttom, "DISABLE-FIX");
            }
        } else {
            flag(buttom, "DISABLE-FIX");
        }
    }

    /** VHYTIS-ACCES-FIX / -CAR / -MOVE: the button's access, and its OPEN trigger when allowed */
    final void access(String part, String what, String open) {
        if (hasPart(part) && allowed()) {
            flag(buttom, "ENABLE-" + what);
            fire(buttom, open, Y);
        } else {
            flag(buttom, "DISABLE-" + what);
        }
    }

    /**
     * -FROM-CAR, -FROM-CAR1, -FROM-CAR2 (VHYT08IS- or VHYT11IS-, on the window's colour record): the first car marked in
     * positions 1-10, else 11-20, else 21-30 is the from car (-TO-CAR / -TO-CAR1 / -TO-CAR2 then look for the to car after
     * it); no to car: the from car; then {@code found} (VHYT11I: -MOVE-CAR and -CON-NO)
     */
    final void fromCar(Mem color, Runnable found) {
        for (int g = 1; g <= 3; g++) {
            if (!blank(pass11, "FROM-CAR")) continue;
            for (int n = g * 10 - 9; n <= g * 10; n++) {
                if (is(color, "CAR-" + n + "-COLOR", YELLOW)) {
                    pass11.at("FROM-CAR").set(iw1.at("CAR-NO-" + n + "-CENTER"));
                    pass11.set("FROM-POST", n);
                    pass11.at("FROM-POSITION").set(iw3.at("LABEL-" + n + "-CENTER"));
                    toCar(color, g);
                    break;
                }
            }
        }
        if (blank(pass11, "FROM-CAR")) {
            msg11.set("MESSAGE", "Please select valid car to move");
            trig11.set("ERROR-SW", Y);
        } else {
            if (blank(pass11, "TO-CAR")) {
                pass11.at("TO-CAR").set(pass11.at("FROM-CAR"));
                pass11.at("TO-POSITION").set(pass11.at("FROM-POSITION"));
                pass11.at("TO-POST").set(pass11.at("FROM-POST"));
            }
            found.run();
        }
    }

    /**
     * -TO-CAR (g 1), -TO-CAR1 (2), -TO-CAR2 (3): the first car marked after the from car in the group's ten positions
     * (all ten when the from car is in an earlier group); none: the next group
     */
    private void toCar(Mem color, int g) {
        if (!blank(pass11, "TO-CAR")) return;
        long f = pass11.n("FROM-POST");
        int start = g * 10 - 9, end = g * 10;
        int from;
        if (g > 1 && f <= start - 1) from = start;
        else if (f >= start && f < end) from = (int) f + 1;
        else if (f == end) from = end + 1;
        else return;
        for (int n = from; n <= end; n++) {
            if (is(color, "CAR-" + n + "-COLOR", YELLOW)) {
                pass11.at("TO-CAR").set(iw1.at("CAR-NO-" + n + "-CENTER"));
                pass11.set("TO-POST", n);
                pass11.at("TO-POSITION").set(iw3.at("LABEL-" + n + "-CENTER"));
                return;
            }
        }
        if (g < 3) toCar(color, g + 1);
    }

    /** every position's CAR-NO-n is blank: no car on the page (the "no car present" checks) */
    final boolean noCars() {
        for (int n = 1; n <= 30; n++) if (!blank(iw1, "CAR-NO-" + n)) return false;
        return true;
    }

    // ---- what the services read ----------------------------------------------------------------------------------------

    /** XXMESSAGE.UMSGCODE */
    public String messageCode() {
        return xxMessage.text("UMSGCODE");
    }

    /** XXMESSAGE.UMSGINS[1..3] */
    public List<String> messageInserts() {
        List<String> out = new ArrayList<>();
        for (int i = 1; i <= 3; i++) out.add(xxMessage.text("UMSGINS", i));
        return out;
    }
}
