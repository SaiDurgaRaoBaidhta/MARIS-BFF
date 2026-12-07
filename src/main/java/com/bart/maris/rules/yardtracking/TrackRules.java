package com.bart.maris.rules.yardtracking;

import com.bart.maris.rules.Backend;
import java.math.BigDecimal;

/**
 * One track's cars (old VHYT08I "Yard Detail Inquiry", module MRSYardTracking), translated from the screen's statement
 * groups: VHYT08IS-CK-USER (with -CLEAR, -CAR-COLOR) -&gt; -PSEUDO-L -&gt; -INIT-X (-L-SHOP) -&gt; -INIT-Y (-CAR-TYPE) -&gt; -INIT
 * (-VALIDATE, -LABEL, VHYT08I-LOAD-DATA / -LOAD-DATA1, -PRE-LOAD, -LOAD-T-95, -LOAD-T95X) -&gt; VHYT01IS-INIT-Y and
 * -ACC-FIX -&gt; -GRP-ACCES (the "hasExecuted" chain the window runs when it opens); -NXT; the 30 position buttons
 * VHYT08IS-POS-n; Change Reason (-CHANGE, -REASON); -MOVE and VHYTIS-ACCES-FIX / -CAR / -MOVE; and what their trigger
 * fields run: -PRE-FIX (-FIX), -MOVE-CAR (-MVECARX, -FROM-CAR*, -TO-CAR*, -MOVE-CAR1), -MVECON and -MVECON1. Plus
 * MRSCommonCode.XXA0IS-CHECK_EXT. The records are kept as the old bytes ({@link Mem}, layouts {@link TrackLayouts}).
 *
 * <p>Like the old window, the trigger fields a statement group writes act after the group returns, each once, in the
 * order first written ({@link #run}): OPEN-FIX runs -PRE-FIX, OPEN-MOVECAR -MOVE-CAR, OPEN-MOVEYRD -MVECON,
 * NO-ERROR-SW-MC -MVECON1; RUN-VHYT06I, RUN-FIX, OPEN-MOVEYRD1 and NO-ERROR-SW-MCX open a window ({@link #opened}).
 * Any write counts, whatever the value. A group called from another group's code does not run its "hasExecuted" chain.
 *
 * <p>VHYT08IS-ABLE (enables / disables the position buttons on the maximum car count) is not translated: nothing reads
 * the VHYT08IW-ABLE fields, they only drew the buttons. VHYT08IS-PRV and the VHYT08IS-SV06-n buttons are not offered.
 *
 * <p>Kept as the screen did it:
 * <ul>
 *   <li>VHYT08IS-REASON takes the car of position 27 from CAR-NO-2-CENTER (copy-paste slip).</li>
 *   <li>a GO / USABLE car with an open train incident is shown red: VEH-STAT-n is compared with its "TI" mark.</li>
 *   <li>CLICK-COUNT is NUM(3): unclicking at 0 stores 1 (unsigned).</li>
 *   <li>VHYT08IS-VALIDATE sets START-COUNTER 1 only when the pass value's track is "T-95" (VHYT08IS-INIT decides on
 *   VHYT08IW-2.SUB-LOC): a long non-T-95 track starts its first page at row 0 (read as empty).</li>
 *   <li>the move checks look at VHYT11IW-PASSVALUE.CLICK-COUNT, which this window never sets (always 0).</li>
 *   <li>VHYT08IS-L-SHOP and -MOVE-CAR1 do not run XXA0IS-CHECK_EXT: a call that did not go through is judged on the
 *   XDCONTROL of the call before. VHYT08IS-INIT-Y calls VHYT08C with an empty VHYT08C_CRIT.</li>
 *   <li>an error after CHECK_EXT in VHYT08IS-CK-USER replaces "EXT CALL ERROR" with XDCONTROL's (old) message.</li>
 *   <li>VHIC03IW-PASSVALUE.FROM-YRD-TRKG-YRD gets the first 4 characters of the whole VHYT08IW-2.YRD-TRKG-YRD group.</li>
 * </ul>
 */
public final class TrackRules extends TrackWindow {
    final Mem dData = rec("MRSYardTracking.VHYT08D_DATA"), dCrit = rec("MRSYardTracking.VHYT08D_CRIT"), color = rec("MRSYardTracking.VHYT08IW-COLOR"),
            msg = rec("MRSYardTracking.VHYT08IW-MESSAGE"), pseudoX = rec("MRSYardTracking.VHYT08IW-PSEUDO-X"), gData = rec("MRSYardTracking.VHYT08G_DATA"),
            gCrit = rec("MRSYardTracking.VHYT08G_CRIT");

    public TrackRules(Backend backend) {
        super(backend);
    }

    // ---- what the window does --------------------------------------------------------------------------------------

    /** aboutToOpenWidget: VHYT08IS-CK-USER and the groups chained after it */
    public void open() {
        run(this::ckUser);
        run(this::pseudoL);
        run(this::initX);
        run(this::initY);
        run(this::init);
        run(this::initYMenu);
        run(this::accFix);
        run(this::grpAcces);
    }

    /** the Next button: VHYT08IS-NXT */
    public void next() {
        run(this::nxt);
    }

    /** a position button: VHYT08IS-POS-n */
    public void click(int n) {
        run(() -> pos(n));
    }

    /** Change Reason: VHYT08IS-CHANGE */
    public void changeReason() {
        run(this::change);
    }

    /** VHYT08IS-MOVE (reads the user group's button access again) */
    public void move() {
        run(this::moveGroup);
    }

    /** VHYTIS-ACCES-FIX */
    public void accessFix() {
        run(() -> access("pbtFixOrder", "FIX", "OPEN-FIX"));
    }

    /** VHYTIS-ACCES-CAR */
    public void accessCar() {
        run(() -> access("pbtMoveCar", "MOVECAR", "OPEN-MOVECAR"));
    }

    /** VHYTIS-ACCES-MOVE */
    public void accessMove() {
        run(() -> access("pbtMoveYard", "MOVEYRD", "OPEN-MOVEYRD"));
    }

    @Override
    void react(String key) {
        switch (key) {
            case "VHYT08IW-TRIGGER.RUN-VHYT06I" -> opened.add("VHYT06I");
            case "VHYTIW-BUTTOM.RUN-FIX" -> opened.add("VHYT14I");
            case "VHYTIW-BUTTOM.OPEN-MOVEYRD1", "VHYT11IW-TRIGGER.NO-ERROR-SW-MCX" -> opened.add("VHIC03I");
            case "VHYTIW-BUTTOM.OPEN-FIX" -> run(this::preFix);
            case "VHYTIW-BUTTOM.OPEN-MOVECAR" -> run(this::moveCar);
            case "VHYTIW-BUTTOM.OPEN-MOVEYRD" -> run(this::mvecon);
            case "VHYT11IW-TRIGGER.NO-ERROR-SW-MC" -> run(this::mvecon1);
            default -> throw new IllegalStateException(key);
        }
    }

    // ---- opening ------------------------------------------------------------------------------------------------------

    /** VHYT08IS-CK-USER */
    private void ckUser() {
        clear();
        a02Crit.set("GUI-NAME", "VHYT08");
        dCrit.at("YRD-TRKG-YRD").set(pass.at("YRD_TRKG_YRD"));
        dCrit.at("USER-GRP").set(vh01.at("USER-GROUP"));
        ext("VHYT08I", "VHYT08D");
        calls.call("VHYT08D", dCrit, dData);
        if (checkExt()) {
            if (done() && (Mem.eq(pass.at("YRD_TRKG_YRD").read(), dData.at("YRD-TRKG-YRD").read()) || is(dData, "YRD-TRKG-YRD", "ALL")
                    || is(dData, "PSEUDO-YRD-IND", Y))) {
                pass.set("USER-OK", Y);
                pass.set("USER-NOT-OK", " ");
            } else {
                pass.set("USER-NOT-OK", Y);
                pass.set("USER-OK", " ");
            }
        } else {
            controlMessage();
        }
        if (is(pass, "USER-OK", Y)) trig.set("ENABLE-CHANGE", Y);
        else if (is(pass, "USER-NOT-OK", Y)) trig.set("DISABLE-CHANGE", Y);
    }

    /** VHYT08IS-CLEAR (the VHYT08IW-ABLE part left out, see the class notes) */
    private void clear() {
        carColor();
        pass.set("POSN-NO-X", 0);
        pass.set("POSN-NO-Y", 0);
        pass.set("CLICK-COUNT", 0);
        pass11.set("FROM-POST", 0);
        pass11.set("TO-POST", 0);
        pass11.set("FROM-POSITION", 0);
        pass11.set("TO-POSITION", 0);
        pass11.set("FROM-CAR", " ");
        pass11.set("TO-CAR", " ");
        msg.clear();
        carColor();
        pass.set("BUTTOM", " ");
    }

    /** VHYT08IS-CAR-COLOR */
    private void carColor() {
        for (int n = 1; n <= 30; n++) color.set("CAR-" + n + "-COLOR", GREY);
    }

    /** VHYT08IS-PSEUDO-L */
    private void pseudoL() {
        pseudoX.set("PSEUDO-LABEL-1", is(pass, "YRD-SUB-LOC", "T-95") ? "  From" : "Pseudo");
        pseudoX.set("PSEUDO-LABEL-2", "Train");
    }

    /** VHYT08IS-INIT: the cars on the track (VHYT08A) */
    private void init() {
        iw1.clear();
        validate();
        aCrit.at("YRD-TRKG-YRD").set(pass.at("YRD_TRKG_YRD"));
        ext("VHYT08I", "VHYT08A");
        calls.call("VHYT08A", aCrit, aData);
        if (!checkExt()) return;
        long urc = calls.urc();
        if (urc == 0 || urc == 4 || urc == 100) {
            long rows = calls.programs.rowCount();
            pass11.set("CAR-COUNT", rows);
            pass.set("UROWCNT", rows);
            if (rows <= 30) {
                if (!is(iw2, "SUB-LOC", "T-95")) loadData(false);
                else loadData(true);
                trig.set("DISABLE-NXT", Y);
                trig.set("DISABLE-PRV", Y);
            } else {
                trig.set("FINAL-COUNT", rows);
                trig.set("FC-SW", " ");
                trig.set("ENABLE-NXT", Y);
                trig.set("DISABLE-PRV", Y);
                preLoad();
            }
        } else {
            controlMessage();
        }
    }

    /** VHYT08I-LOAD-DATA (t95 false) and VHYT08I-LOAD-DATA1: rows 1..UROWCNT by their position number */
    private void loadData(boolean t95) {
        pass.set("COUNTER", 1);
        while (Mem.compare(pass.at("COUNTER").read(), pass.at("UROWCNT").read()) <= 0) {
            int row = (int) pass.n("COUNTER");
            for (int n = 1; n <= 30; n++) {
                if (Mem.eq(aData.at("POSN-NO", row).read(), n)) slot(color, n, row, t95, false, true, "VEH-STAT" + n, TYPES);
            }
            pass.set("COUNTER", pass.num("COUNTER").add(ONE));
        }
    }

    /** VHYT08IS-PRE-LOAD */
    private void preLoad() {
        if (trig.num("FINAL-COUNT").compareTo(THIRTY) > 0) loadT95(false);
        else loadT95(true);
    }

    /**
     * VHYT08IS-LOAD-T-95 (30 rows from START-COUNTER, by the page's position labels) and VHYT08IS-LOAD-T95X (x: FINAL-COUNT
     * rows, by their position number less the earlier pages)
     */
    private void loadT95(boolean x) {
        if (x) {
            trig.set("CALPAGE", trig.num("PAGENO").subtract(ONE));
            trig.set("CALPAGE", trig.num("CALPAGE").multiply(THIRTY));
        }
        trig.set("COUNTERS", 1);
        while (x ? Mem.compare(trig.at("COUNTERS").read(), trig.at("FINAL-COUNT").read()) <= 0
                : trig.num("COUNTERS").compareTo(THIRTY) <= 0) {
            int row = (int) trig.n("START-COUNTER");
            if (x) {
                pass.at("POSN-NO").set(aData.at("POSN-NO", row));
                pass.set("POSN-NO", aData.num("POSN-NO", row).subtract(trig.num("CALPAGE")));
                trig.at("POSN-NO").set(pass.at("POSN-NO"));
            }
            for (int n = 1; n <= 30; n++) {
                boolean hit = x ? Mem.eq(pass.at("POSN-NO").read(), n) : Mem.eq(aData.at("POSN-NO", row).read(), iw3.at("LABEL-" + n + "-CENTER").read());
                if (hit) slot(color, n, row, true, false, true, "VEH-STAT-" + n, TYPES);
            }
            trig.set("START-COUNTER", trig.num("START-COUNTER").add(ONE));
            trig.set("COUNTERS", trig.num("COUNTERS").add(ONE));
        }
    }

    /** VHYT08IS-ACC-FIX: whether the track is one whose order can be fixed (VHYT08H) */
    private void accFix() {
        cnt.set("COUNTER-X", 1);
        cnt.set("YES-FIX", " ");
        while (Mem.compare(cnt.at("COUNTER-X").read(), cnt.at("FIX-ROW-CNT").read()) <= 0) {
            if (Mem.eq(iw2.at("SUB-LOC").read(), hData.at("YRD-SUB-LOC", (int) cnt.n("COUNTER-X")).read())) cnt.set("YES-FIX", Y);
            cnt.set("COUNTER-X", cnt.num("COUNTER-X").add(ONE));
        }
    }

    // ---- paging and positions -----------------------------------------------------------------------------------------

    /** VHYT08IS-NXT */
    private void nxt() {
        carColor();
        iw1.clear();
        trig.set("PAGENO", trig.num("PAGENO").add(ONE));
        label();
        if (trig.num("PAGENO").compareTo(ONE) > 0) trig.set("ENABLE-PRV", Y);
        else trig.set("DISABLE-PRV", Y);
        preLoad();
        if (trig.num("FINAL-COUNT").compareTo(BigDecimal.valueOf(29)) > 0) {
            trig.set("FINAL-COUNT", trig.num("FINAL-COUNT").subtract(THIRTY));
            if (trig.num("FINAL-COUNT").compareTo(THIRTY) > 0) trig.set("ENABLE-NXT", Y);
            else trig.set("DISABLE-NXT", Y);
        }
    }

    /** VHYT08IS-POS-n: a position clicked (marked yellow, or unmarked) */
    private void pos(int n) {
        String c = "CAR-" + n + "-COLOR";
        msg.set("MESSAGE", " ");
        if (!blank(iw1, "CAR-NO-" + n)) {
            if (is(color, c, YELLOW)) {
                color.set(c, is(iw1, "VEH-STAT-PREV-" + n, "USABLE") ? SKY : GREY);
                pass.set("CLICK-COUNT", pass.num("CLICK-COUNT").subtract(ONE));
            } else {
                color.set(c, YELLOW);
                pass.set("CLICK-COUNT", pass.num("CLICK-COUNT").add(ONE));
            }
        }
        long clicks = pass.n("CLICK-COUNT");
        if (clicks > 1) {
            trig.set("DISABLE-CHANGE", Y);
            trig.set("DISABLE-FIX", Y);
        }
        boolean mine = is(color, c, YELLOW) && is(pass, "USER-OK", Y);
        if (clicks > 2) {
            if (!is(pass, "BUTTOM", "MOVECAR")) {
                msg.set("MESSAGE", "Too many cars selected, Please select only 1 car");
                trig.set("DISABLE-CHANGE", Y);
                trig.set("DISABLE-FIX", Y);
            } else if (mine) {
                trig.set("ENABLE-CHANGE", Y);
                trig.set("ENABLE-FIX", Y);
                pass.set("POSN-NO-Y", n);
                pass.at("POSN-NO-Y").set(iw3.at("LABEL-" + n + "-CENTER"));
            }
        } else if (mine) {
            trig.set("ENABLE-CHANGE", Y);
            trig.set("ENABLE-FIX", Y);
            pass.at("CAR-NO-X").set(iw1.at("CAR-NO-" + n));
            pass.set("POSN-NO-X", n);
            pass.at("POSN-NO-X").set(iw3.at("LABEL-" + n + "-CENTER"));
        } else {
            trig.set("DISABLE-CHANGE", Y);
            trig.set("DISABLE-FIX", Y);
        }
    }

    // ---- buttons ------------------------------------------------------------------------------------------------------

    static final String NO_CAR = "No car present in position selected - please correct selection";

    /** VHYT08IS-CHANGE */
    private void change() {
        if (pass.n("CLICK-COUNT") == 0) {
            msg.set("MESSAGE", NO_CAR);
        } else {
            reason();
            fire(trig, "RUN-VHYT06I", Y);
        }
    }

    /** VHYT08IS-REASON: the car marked last (position 27 reads position 2's car) */
    private void reason() {
        for (int n = 1; n <= 30; n++) {
            if (is(color, "CAR-" + n + "-COLOR", YELLOW)) pass.at("CAR-NO").set(iw1.at("CAR-NO-" + (n == 27 ? 2 : n) + "-CENTER"));
        }
    }

    /** VHYT08IS-MOVE */
    private void moveGroup() {
        a02Crit.set("GUI-NAME", "VHYT08");
        initYMenu();
    }

    /** VHYT08IS-PRE-FIX */
    private void preFix() {
        msg.set("MESSAGE", " ");
        if (pass.n("CLICK-COUNT") == 0) {
            msg.set("MESSAGE", NO_CAR);
        } else {
            fix();
            fire(buttom, "RUN-FIX", Y);
        }
    }

    /** VHYT08IS-FIX: the car marked last and its position */
    private void fix() {
        for (int n = 1; n <= 30; n++) {
            if (is(color, "CAR-" + n + "-COLOR", YELLOW)) {
                pass.at("FROM-CAR").set(iw1.at("CAR-NO-" + n + "-CENTER"));
                pass.at("FROM-POSITION").set(iw3.at("LABEL-" + n + "-CENTER"));
            }
        }
    }

    // ---- Move Car / Move Yard -----------------------------------------------------------------------------------------

    /** VHYT08IS-MOVE-CAR */
    private void moveCar() {
        msg.set("MESSAGE", "  ");
        gData.set("TRK-IS-FULL", " ");
        gData.set("DB-CHANGE", " ");
        gData.set("GO-CAR-FOUND", " ");
        gCrit.at("FR-YRD-SUB-LOC").set(pass.at("YRD-SUB-LOC"));
        gCrit.at("TO-YRD-SUB-LOC").set(pass.at("YRD-SUB-LOC-TO"));
        checkMove();
        gCrit.at("FR-POSN-NO").set(pass11.at("FROM-POSITION"));
        gCrit.at("TO-POSN-NO").set(pass11.at("TO-POSITION"));
        if (!is(trig11, "ERROR-SW-MC", Y)) {
            moveCar1();
            if (is(buttom, "OPEN-MOVEYRD", Y)) fire(buttom, "OPEN-MOVEYRD1", Y);
        } else if (pass11.n("FROM-POSITION") == 0 || pass11.n("TO-POSITION") == 0) {
            msg11.set("MESSAGE", NO_CAR_MOVED);
        }
    }

    static final String NO_CAR_MOVED = "No car selected on the track - no cars moved";

    /** VHYT08IS-MVECARX (and the same checks at the start of VHYT08IS-MVECON): the cars marked, checked */
    private void checkMove() {
        pass.set("BUTTOM", "MOVECAR");
        fromCar(color, () -> {});
        trig11.set("ERROR-SW-MC", "N");
        if (blank(pass11, "FROM-CAR")) {
            msg11.set("MESSAGE", "Please select valid car to move");
            trig11.set("ERROR-SW-MC", Y);
        } else if (pass11.n("FROM-POSITION") == 0 || pass11.n("TO-POSITION") == 0) {
            msg11.set("MESSAGE", NO_CAR_MOVED);
            trig11.set("ERROR-SW-MC", Y);
        } else {
            boolean none = true;
            for (int n = 1; n <= 30; n++) none &= blank(iw1, "CAR-NO-" + n);
            if (none) {
                msg11.set("MESSAGE", "No car present on current track = no con moved");
                trig11.set("ERROR-SW-MC", Y);
            } else if (pass11.n("CLICK-COUNT") > 2) {
                msg11.set("MESSAGE", "Car selected invalid, please select  a range of car.");
                trig11.set("ERROR-SW-MC", Y);
            }
        }
    }

    /** VHYT08IS-MOVE-CAR1: VHYT08G moves the cars (no CHECK_EXT) */
    private void moveCar1() {
        gCrit.at("YRD-TRKG-YRD").set(pass.at("YRD_TRKG_YRD"));
        gCrit.at("FR-POSN-NO").set(pass11.at("FROM-POSITION"));
        gCrit.at("TO-POSN-NO").set(pass11.at("TO-POSITION"));
        gCrit.set("TOT-CAR-MOVED", gCrit.num("TO-POSN-NO").subtract(gCrit.num("FR-POSN-NO")).add(ONE));
        gCrit.at("TERM-ID").set(vh01.at("TERM-ID"));
        gCrit.at("USER-GROUP").set(vh01.at("USER-GROUP"));
        if (gCrit.n("FR-POSN-NO") > 0 && !Mem.eq(pass.at("YRD-SUB-LOC-TO").read(), "   ")) {
            for (int i = 1; i <= 500; i++) gData.at("SV-DATA-ROW", i).set(aData.at("SV-DATA-ROW", i));
            calls.call("VHYT08G", gCrit, gData);
            if (!done()) {
                controlMessage();
                return;
            }
            if (is(gData, "DB-CHANGE", Y)) {
                msg.set("TEMP-MSG-1", " Data base has been changed.  Car can not be moved.  Please re-do this function ");
                msg.at("MESSAGE").set(msg.at("TEMP-MESSAGE"));
                msg.set("TEMP-MESSAGE", "  ");
                pass11.set("FROM-CAR", " ");
                pass11.set("TO-CAR", " ");
            } else if (is(gData, "TRK-IS-FULL", Y)) {
                msg.set("TEMP-MSG-1", " Car can not be moved. Please select another track. No enough room on Track ");
                msg.at("TEMP-MSG-2").set(gCrit.at("TO-YRD-SUB-LOC"));
                msg.at("MESSAGE").set(msg.at("TEMP-MESSAGE"));
                msg.set("TEMP-MESSAGE", "  ");
                pass11.set("FROM-CAR", " ");
                pass11.set("TO-CAR", " ");
            } else if (is(gData, "GO-CAR-FOUND", Y)) {
                msg.set("FINAL-MSG-ALL", " Selected Car(s) not moved, only 'No Go / Never Go'  cars can be moved");
                msg.at("MESSAGE").set(msg.at("FINAL-MSG-ALL"));
                pass11.set("FROM-CAR", " ");
                pass11.set("TO-CAR", " ");
            } else {
                msg.set("MESSAGE", "  Car(s) selected are moved ");
                init();
            }
        } else {
            msg.set("MESSAGE", "No car/track selected.  Please select a car/track before press MOVE CAR button");
            if (blank(pass, "YRD-SUB-LOC-TO")) trig.set("MOVE-TRK-SETFOCUS", Y);
        }
    }

    /** VHYT08IS-MVECON (Move Yard): the Move Car checks, then NO-ERROR-SW-MC */
    private void mvecon() {
        checkMove();
        if (!is(trig11, "ERROR-SW-MC", Y)) fire(trig11, "NO-ERROR-SW-MC", Y);
    }

    /** VHYT08IS-MVECON1: only T-95's trains move to another yard (opens VHIC03I) */
    private void mvecon1() {
        if (!is(iw2, "SUB-LOC", "T-95")) {
            msg11.set("MESSAGE", "It can only move from T-95 cons");
            trig11.set("ERROR-SW-MC", Y);
        }
        if (!is(trig11, "ERROR-SW-MC", Y)) {
            fire(trig11, "NO-ERROR-SW-MCX", Y);
            ic03.at("FROM-YRD-SUB-LOC").set(iw2.at("SUB-LOC"));
            ic03.at("TO-YRD-SUB-LOC").set(iw2.at("SUB-LOC"));
            ic03.at("FROM-YRD-TRKG-YRD").set(iw2.at("YRD-TRKG-YRD"));
            ic03.at("FROM-POSN-NO").set(pass11.at("FROM-POSITION"));
            ic03.at("TO-POSN-NO").set(pass11.at("TO-POSITION"));
        }
    }

}
