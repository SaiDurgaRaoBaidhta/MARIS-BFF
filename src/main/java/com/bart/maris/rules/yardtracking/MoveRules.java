package com.bart.maris.rules.yardtracking;

import com.bart.maris.rules.Backend;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Moving cars on a track (old VHYT11I "Car Move", module MRSYardTracking), translated from the screen's statement groups:
 * VHYT11IS-CLEAR-X -&gt; -PSEUDO-L -&gt; VHYT08IS-INIT-X -&gt; VHYT08IS-INIT-Y -&gt; VHYT11IS-INIT-X (VHYT11I-LOAD-DATA, -PRE-LOAD,
 * -LOAD-T-95, -LOAD-T95X) -&gt; -INIT (-COLOR, -VAL-COLOR, -VAL-COLO1, -TRACK, -ABLE) -&gt; VHYT01IS-INIT-Y and VHYT08IS-GRP-ACCES
 * (the "hasExecuted" chain the window runs when it opens); -NXT; the 30 position buttons -POS-n (-POS23 for 23); Move
 * (-MOVE with -FROM-CAR*, -TO-CAR*, -MOVE-CAR, -CON-NO, -VALID, -CK-CON-X, -CK-CON-Z; then -MOVE-X, or -CLEAR when the
 * user does not want the pseudo trains un-made); Pseudo MT (-PSEUDO-MT); Reverse (-REVERSE, -REVERS1, -REV-CARS,
 * -REV-MSG); Fix Order (-FIX); Orientation (-ORIENT); Mve Yrd (-MOVEX, VHYTIS-ACCES-MOVE, -MVECON, -MVECON1); and
 * -UPD-MSG and -CLEAR-1 that a move's trigger fields run.
 *
 * <p>The trigger fields: REFRESH-SW runs VHYT08IS-INIT-X (with its chain) then -CLEAR-1, UPDATE-MSG -UPD-MSG, RUN-MOVE
 * -MOVE-X, NO-ERROR-SW -REVERS1 (whose chain runs -CLEAR-X, so the whole opening, then -REV-MSG), NO-ERROR-SW-MC -MVECON1,
 * OPEN-MOVEYRD -MVECON; RUN-PSEUDO opens VHYT12I, NO-ERROR-SW-MCX and OPEN-MOVEYRD1 VHIC03I. The buttons' states are the
 * last "Y" written to their ENABLE- / DISABLE- fields ({@link #state}).
 *
 * <p>VHYT08IS-ABLE (VHYT08IW-ABLE, never read here) is not translated.
 *
 * <p>Kept as the screen did it:
 * <ul>
 *   <li>-LOAD-T-95 position 16 ignores the D and E car types' right marks; -LOAD-T95X never writes CON-12 from the row (it
 *   keeps what VHYT11I-LOAD-DATA wrote); the T-95 groups show the train and dash only when the row has no consist.</li>
 *   <li>-INIT-X always runs -PRE-LOAD after the page was loaded (a short track is loaded twice, the second time by
 *   -LOAD-T95X, which starts again at row 1).</li>
 *   <li>-POS-14 unmarking a car checks position 13's previous status and paints position 13 sky blue (14 stays yellow).</li>
 *   <li>-VAL-COLOR / -VAL-COLO1 check CAR-NO-1 for position 19. POSITION-NO-FROM / -TO (from the yard map) are never set by
 *   this API, so -COLOR marks nothing.</li>
 *   <li>-MOVE calls VHYT11C whatever -VALID found; -MOVE-CAR copies VHYT08A rows by position number (CAR-NO[position]).</li>
 *   <li>-ORIENT passes the position button (1..30), not the position number; -MVECON1 passes VHYT11IW-PASSX's train,
 *   never set (blank).</li>
 *   <li>-INIT copies XDCONTROL's message over "EXT CALL ERROR" when VHYT11A did not go through.</li>
 *   <li>-TRACK counts with a NUM(2) up to VHYT11A_CRIT.TRACK-COUNTER (NUM(3)): from 100 tracks on it never ends (the old
 *   screen hangs); here that is an {@link IllegalStateException}.</li>
 * </ul>
 */
public final class MoveRules extends TrackWindow {
    static final String INVALID_RANGE = "Invalid car range selected, please hit clear and select cars again";
    static final String NOT_MOVED = "Cars NOT moved, cars no longer in current positions - Return to Yard Map and try again";
    static final String PSEUDO_RANGE = "Must select 2 to 10 cars for Pseudo Make Train";
    private static final String[] RIGHT_16 = {"A", "C", "B", "L", "M", "K"};

    final Mem color11 = rec("MRSYardTracking.VHYT11IW-COLOR"), able11 = rec("MRSYardTracking.VHYT11IW-ABLE"), track11 = rec("MRSYardTracking.VHYT11IW-TRACK"),
            msgx = rec("MRSYardTracking.VHYT11IW-MSG"), pseudoL = rec("MRSYardTracking.VHYT11IW-PSEUDO-L"), passx = rec("MRSYardTracking.VHYT11IW-PASSX"),
            a11Crit = rec("MRSYardTracking.VHYT11A_CRIT"), a11Data = rec("MRSYardTracking.VHYT11A_DATA"), b11Crit = rec("MRSYardTracking.VHYT11B_CRIT"),
            b11Data = rec("MRSYardTracking.VHYT11B_DATA"), b11Data1 = rec("MRSYardTracking.VHYT11B_DATA_1"), c11Crit = rec("MRSYardTracking.VHYT11C_CRIT"),
            c11Data = rec("MRSYardTracking.VHYT11C_DATA"), f11Crit = rec("MRSYardTracking.VHYT11F_CRIT"), f11Data = rec("MRSYardTracking.VHYT11F_DATA");

    /** the statement groups by name, and the groups the window chains after each ("hasExecuted") */
    private final Map<String, Runnable> groups = new HashMap<>();
    private final Map<String, List<String>> after = new HashMap<>();
    /** each button's state ("REC.WHAT", e.g. "VHYT08IW-TRIGGER.NXT", "VHYT11IW-ABLE.POS-3"): true enabled, false disabled */
    private final Map<String, Boolean> states = new LinkedHashMap<>();

    public MoveRules(Backend backend) {
        super(backend);
        groups.put("CLEAR-X", this::clearX);
        groups.put("PSEUDO-L", this::pseudoL);
        groups.put("VHYT08IS-INIT-X", this::initX);
        groups.put("VHYT08IS-INIT-Y", this::initY);
        groups.put("INIT-X", this::initX11);
        groups.put("INIT", this::init11);
        groups.put("VHYT01IS-INIT-Y", this::initYMenu);
        groups.put("VHYT08IS-GRP-ACCES", this::grpAcces);
        groups.put("CLEAR-1", this::clear1);
        groups.put("UPD-MSG", () -> msg11.set("MESSAGE", "SUCESSFUL MOVE"));
        groups.put("MOVE-X", this::moveX);
        groups.put("REVERS1", this::revers1);
        groups.put("REV-MSG", this::revMsg);
        groups.put("MVECON", this::mvecon);
        groups.put("MVECON1", this::mvecon1);
        groups.put("NXT", this::nxt);
        groups.put("MOVE", this::moveGroup);
        groups.put("CLEAR", this::clear);
        groups.put("PSEUDO-MT", this::pseudoMt);
        groups.put("REVERSE", this::reverse);
        groups.put("FIX", this::fix);
        groups.put("ORIENT", this::orient);
        groups.put("MOVEX", this::moveYardMenu);
        groups.put("ACCES-MOVE", () -> access("pbtMoveYard", "MOVEYRD", "OPEN-MOVEYRD"));
        after.put("CLEAR-X", List.of("PSEUDO-L"));
        after.put("PSEUDO-L", List.of("VHYT08IS-INIT-X"));
        after.put("VHYT08IS-INIT-X", List.of("VHYT08IS-INIT-Y"));
        after.put("VHYT08IS-INIT-Y", List.of("INIT-X"));
        after.put("INIT-X", List.of("INIT"));
        after.put("INIT", List.of("VHYT01IS-INIT-Y", "VHYT08IS-GRP-ACCES"));
        after.put("REVERS1", List.of("CLEAR-X", "REV-MSG"));
    }

    /** runs a statement group (VHYT11IS-name unless named in full), then the groups chained after it */
    private void group(String name) {
        run(groups.get(name));
        for (String next : after.getOrDefault(name, List.of())) group(next);
    }

    @Override
    void react(String key) {
        switch (key) {
            case "VHYT11IW-TRIGGER.REFRESH-SW" -> { group("VHYT08IS-INIT-X"); group("CLEAR-1"); }
            case "VHYT11IW-TRIGGER.UPDATE-MSG" -> group("UPD-MSG");
            case "VHYT11IW-TRIGGER.RUN-MOVE" -> group("MOVE-X");
            case "VHYT11IW-TRIGGER.NO-ERROR-SW" -> group("REVERS1");
            case "VHYT11IW-TRIGGER.NO-ERROR-SW-MC" -> group("MVECON1");
            case "VHYTIW-BUTTOM.OPEN-MOVEYRD" -> group("MVECON");
            case "VHYT11IW-TRIGGER.RUN-PSEUDO" -> opened.add("VHYT12I");
            case "VHYT11IW-TRIGGER.NO-ERROR-SW-MCX", "VHYTIW-BUTTOM.OPEN-MOVEYRD1" -> opened.add("VHIC03I");
            default -> throw new IllegalStateException(key);
        }
    }

    @Override
    void switched(Mem m, String field) {
        boolean on = field.startsWith("ENABLE-") || field.endsWith("-ENABLE");
        String what = field.startsWith("ENABLE-") ? field.substring(7) : field.startsWith("DISABLE-") ? field.substring(8)
                : field.substring(0, field.lastIndexOf('-'));
        states.put(m.name + "." + what, on);
    }

    /** a button's state: the last ENABLE- / DISABLE- "Y" written ({@code dflt} when none) */
    public boolean state(String rec, String what, boolean dflt) {
        return states.getOrDefault(rec + "." + what, dflt);
    }

    // ---- what the window does --------------------------------------------------------------------------------------

    /** aboutToOpenWidget: VHYT11IS-CLEAR-X and the groups chained after it */
    public void open() {
        group("CLEAR-X");
    }

    /** the Next button: VHYT11IS-NXT */
    public void next() {
        group("NXT");
    }

    /** a position button: VHYT11IS-POS-n */
    public void click(int n) {
        run(() -> pos(n));
    }

    /** Move: VHYT11IS-MOVE; true when it asks whether to un-make the pseudo trains (MESSAGE-SPLI) */
    public boolean move() {
        group("MOVE");
        return is(trig11, "MESSAGE-SPLI", Y);
    }

    /** the answer to the "un-make the pseudo train(s)?" question: VHYT11IS-MOVE-X (yes) or VHYT11IS-CLEAR (no) */
    public void confirmMove(boolean yes) {
        group(yes ? "MOVE-X" : "CLEAR");
    }

    /** the question: VHYT11IW-MSG.TEST-MSG */
    public String question() {
        return msgx.text("TEST-MSG").strip();
    }

    /** Pseudo MT: VHYT11IS-PSEUDO-MT */
    public void pseudoTrain() {
        group("PSEUDO-MT");
    }

    /** Reverse: VHYT11IS-REVERSE */
    public void reverseCars() {
        group("REVERSE");
    }

    /** Fix Order: VHYT11IS-FIX */
    public void fixOrder() {
        group("FIX");
    }

    /** Orientation: VHYT11IS-ORIENT */
    public void orientation() {
        group("ORIENT");
    }

    /** Mve Yrd: VHYT11IS-MOVEX, then VHYTIS-ACCES-MOVE */
    public void moveYard() {
        group("MOVEX");
        group("ACCES-MOVE");
    }

    // ---- opening ------------------------------------------------------------------------------------------------------

    /** VHYT11IS-CLEAR-X */
    private void clearX() {
        carColor();
        a02Crit.set("GUI-NAME", "VHYT11");
        pass11.set("CLICK-COUNT", 0);
        for (int n = 1; n <= 30; n++) flag(able11, "POS-" + n + "-ENABLE");
        flag(trig11, "ENABLE-MOVE");
    }

    /** VHYT11IS-CAR-COLOR */
    private void carColor() {
        for (int n = 1; n <= 30; n++) color11.set("CAR-" + n + "-COLOR", GREY);
    }

    /** VHYT11IS-PSEUDO-L */
    private void pseudoL() {
        pseudoL.set("PSEUDO-LABEL-1", "Pseudo");
        pseudoL.set("PSEUDO-LABEL-2", "Train");
    }

    /** VHYT11IS-INIT-X: the cars (VHYT08A) */
    private void initX11() {
        iw1.clear();
        validate();
        aData.clear();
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
                loadData();
                flag(trig, "DISABLE-NXT");
                flag(trig, "DISABLE-PRV");
            } else {
                trig.set("FINAL-COUNT", rows);
                trig.set("FC-SW", " ");
                flag(trig, "ENABLE-NXT");
                flag(trig, "DISABLE-PRV");
            }
            trig.set("FINAL-COUNT", rows);
            preLoad();
        } else {
            controlMessage();
        }
    }

    /** VHYT11I-LOAD-DATA: rows 1..UROWCNT by their position number */
    private void loadData() {
        pass.set("COUNTER", 1);
        while (Mem.compare(pass.at("COUNTER").read(), pass.at("UROWCNT").read()) <= 0) {
            int row = (int) pass.n("COUNTER");
            for (int n = 1; n <= 30; n++) {
                if (Mem.eq(aData.at("POSN-NO", row).read(), n)) slot(color11, n, row, false, false, true, "VEH-STAT" + n, TYPES);
            }
            inc(pass, "COUNTER", 1);
        }
    }

    /** VHYT11IS-PRE-LOAD */
    private void preLoad() {
        if (trig.num("FINAL-COUNT").compareTo(THIRTY) > 0) loadT95(false);
        else loadT95(true);
    }

    /**
     * VHYT11IS-LOAD-T-95 (30 rows from START-COUNTER, by the page's position labels) and VHYT11IS-LOAD-T95X (x: from row 1,
     * FINAL-COUNT rows, by their position number less the earlier pages)
     */
    private void loadT95(boolean x) {
        if (x) {
            trig.set("CALPAGE", trig.num("PAGENO").subtract(ONE));
            trig.set("CALPAGE", trig.num("CALPAGE").multiply(THIRTY));
            trig.set("START-COUNTER", 1);
        }
        trig.set("COUNTERS", 1);
        while (x ? Mem.compare(trig.at("COUNTERS").read(), trig.at("FINAL-COUNT").read()) <= 0 : trig.num("COUNTERS").compareTo(THIRTY) <= 0) {
            int row = (int) trig.n("START-COUNTER");
            if (x) {
                pass.at("POSN-NO").set(aData.at("POSN-NO", row));
                pass.set("POSN-NO", aData.num("POSN-NO", row).subtract(trig.num("CALPAGE")));
                trig.at("POSN-NO").set(pass.at("POSN-NO"));
            }
            for (int n = 1; n <= 30; n++) {
                boolean hit = x ? Mem.eq(pass.at("POSN-NO").read(), n) : Mem.eq(aData.at("POSN-NO", row).read(), iw3.at("LABEL-" + n + "-CENTER").read());
                if (hit) slot(color11, n, row, true, true, !(x && n == 12), "VEH-STAT-" + n, !x && n == 16 ? RIGHT_16 : TYPES);
            }
            inc(trig, "START-COUNTER", 1);
            inc(trig, "COUNTERS", 1);
        }
    }

    /** VHYT11IS-INIT: the marks passed in, the "Move to" tracks (VHYT11A), the track passed in, the positions' buttons */
    private void init11() {
        msg11.clear();
        pass11.set("FROM-CAR", " ");
        pass11.set("TO-CAR", " ");
        pass11.set("FROM-POSITION", 0);
        pass11.set("TO-POSITION", 0);
        color();
        a11Crit.at("YRD-TRKG-YRD").set(pass.at("YRD_TRKG_YRD"));
        a11Crit.at("YRD-SUB-LOC").set(pass11.at("FROM-YRD-SUB-LOC"));
        ext("VHYT11I", "VHYT11A");
        calls.call("VHYT11A", a11Crit, a11Data);
        if (checkExt()) {
            if (done()) {
                flag(trig11, is(a11Crit, "TRANSFER-TRK-IND", Y) ? "DISABLE-PSEUDO" : "ENABLE-PSEUDO");
                trig11.set("LOAD-LOC", Y);
                track();
                able();
            }
        } else {
            controlMessage();
        }
    }

    /** VHYT11IS-COLOR (with -VAL-COLOR and -VAL-COLO1): the positions passed in from the yard map, marked */
    private void color() {
        for (int n = 1; n <= 30; n++) {
            if (pass11.n("POSITION-NO-FROM") == n && blank(iw1, "CAR-NO-" + (n == 19 ? 1 : n))) msg11.set("MESSAGE", INVALID_RANGE);
        }
        for (int n = 1; n <= 30; n++) {
            if (pass11.n("POSITION-NO-TO") == n && blank(iw1, "CAR-NO-" + (n == 19 ? 1 : n))) {
                msg11.set("MESSAGE", INVALID_RANGE);
                flag(trig11, "DISABLE-MOVE");
            }
        }
        for (int n = 1; n <= 30; n++) {
            if (pass11.n("POSITION-NO-FROM") == n || pass11.n("POSITION-NO-TO") == n) {
                color11.set("CAR-" + n + "-COLOR", YELLOW);
                inc(pass11, "CLICK-COUNT", 1);
            }
        }
    }

    /** VHYT11IS-TRACK: the "Move to" row of the track passed in */
    private void track() {
        if (a11Crit.n("TRACK-COUNTER") > 99) throw new IllegalStateException("VHYT11IS-TRACK does not end: " + a11Crit.n("TRACK-COUNTER") + " tracks");
        pass11.set("TRACK-COUNTER", 1);
        while (Mem.compare(pass11.at("TRACK-COUNTER").read(), a11Crit.at("TRACK-COUNTER").read()) <= 0) {
            int i = (int) pass11.n("TRACK-COUNTER");
            if (Mem.eq(a11Data.at("YRD-SUB-LOC", i).read(), pass11.at("TO-YRD-SUB-LOC").read())) track11.at("TRACK-COUNTER").set(pass11.at("TRACK-COUNTER"));
            inc(pass11, "TRACK-COUNTER", 1);
        }
    }

    /** VHYT11IS-ABLE: positions past the track's maximum car count are disabled; Move Con only on T-95 */
    private void able() {
        long max = bData.n("CNT-CARS-MAX");
        if (max >= 1 && max <= 29) for (long p = max + 1; p <= 30; p++) flag(able11, "POS-" + p + "-DISABLE");
        flag(trig11, is(iw2, "SUB-LOC", "T-95") ? "ENABLE-MVCON" : "DISABLE-MVCON");
    }

    // ---- paging and positions -----------------------------------------------------------------------------------------

    /** VHYT11IS-NXT */
    private void nxt() {
        iw1.clear();
        inc(trig, "PAGENO", 1);
        label();
        flag(trig, trig.num("PAGENO").compareTo(ONE) > 0 ? "ENABLE-PRV" : "DISABLE-PRV");
        preLoad();
        if (trig.num("FINAL-COUNT").compareTo(BigDecimal.valueOf(29)) > 0) {
            trig.set("FINAL-COUNT", trig.num("FINAL-COUNT").subtract(THIRTY));
            flag(trig, trig.num("FINAL-COUNT").compareTo(THIRTY) > 0 ? "ENABLE-NXT" : "DISABLE-NXT");
        }
    }

    /** VHYT11IS-POS-n (-POS23): a position clicked (marked yellow, or unmarked; -POS-14 reads and paints 13) */
    private void pos(int n) {
        msg11.clear();
        pass11.set("FROM-CAR", " ");
        pass11.set("TO-CAR", " ");
        pass11.set("FROM-POSITION", 0);
        pass11.set("TO-POSITION", 0);
        pass11.set("DIFFERENCE-POSITION", 0);
        String c = "CAR-" + n + "-COLOR";
        if (!blank(iw1, "CAR-NO-" + n)) {
            if (is(color11, c, YELLOW)) {
                int prev = n == 14 ? 13 : n;
                if (is(iw1, "VEH-STAT-PREV-" + prev, "USABLE")) color11.set("CAR-" + prev + "-COLOR", SKY);
                else color11.set(c, GREY);
                inc(pass11, "CLICK-COUNT", -1);
            } else {
                color11.set(c, YELLOW);
                inc(pass11, "CLICK-COUNT", 1);
            }
        } else {
            color11.set(c, GREY);
            flag(trig11, "ENABLE-MOVE");
        }
    }

    // ---- Move ---------------------------------------------------------------------------------------------------------

    /** VHYT11IS-FROM-CAR: the cars marked, then -MOVE-CAR and -CON-NO */
    private void fromCar() {
        fromCar(color11, () -> {
            moveCar();
            conNo();
        });
    }

    /** VHYT11IS-MOVE */
    private void moveGroup() {
        fromCar();
        trig11.set("ERROR-SW", "N");
        valid();
        ckConX();
    }

    /** VHYT11IS-VALID */
    private void valid() {
        if (blank(pass11, "FROM-CAR")) error("Please select valid car to move");
        if (pass11.n("FROM-POSITION") == 0 || pass11.n("TO-POSITION") == 0) error("No cars selected on the track - no cars moved");
        if (noCars()) error("No cars present on current track = no cars moved");
        if (blank(track11, "YRD-SUB-LOC")) error("Must select a destination track from the Move to list");
        if (pass11.n("CLICK-COUNT") > 2) error("Too many cars selected, Can only move 1 car or a range of cars.");
    }

    private void error(String message) {
        msg11.set("MESSAGE", message);
        trig11.set("ERROR-SW", Y);
    }

    /** VHYT11IS-MOVE-CAR: the cars from FROM-POST to TO-POST into VHYT11B_CRIT.CAR-NOS (rows read by position number) */
    private void moveCar() {
        for (int i = 1; i <= 30; i++) b11Crit.set("CAR-NOS", " ", i);
        pass11.at("SUBX").set(pass11.at("FROM-POST"));
        pass11.at("SUBX1").set(pass11.at("FROM-POSITION"));
        pass11.set("SUB", 1);
        while (Mem.compare(pass11.at("SUBX").read(), pass11.at("TO-POST").read()) <= 0) {
            b11Crit.at("CAR-NOS", (int) pass11.n("SUB")).set(aData.at("CAR-NO", (int) pass11.n("SUBX1")));
            inc(pass11, "SUB", 1);
            inc(pass11, "SUBX", 1);
            inc(pass11, "SUBX1", 1);
        }
    }

    /** VHYT11IS-CON-NO: whether the cars from FROM-POSITION to TO-POSITION are in more than one train (CON-NO-NOSAME) */
    private void conNo() {
        if (pass11.n("FROM-POSITION") <= 0 || pass11.n("TO-POSITION") <= 0) return;
        pass11.at("CON-CNT").set(pass11.at("FROM-POSITION"));
        pass11.at("CON-NO-SAVE").set(aData.at("CON-NO", (int) pass11.n("CON-CNT")));
        pass11.set("CON-NO-NOSAME", "N");
        while (Mem.compare(pass11.at("CON-CNT").read(), pass11.at("TO-POSITION").read()) <= 0) {
            if (!Mem.eq(aData.at("CON-NO", (int) pass11.n("CON-CNT")).read(), pass11.at("CON-NO-SAVE").read())) {
                pass11.set("CON-NO-NOSAME", Y);
                pass11.at("CON-NO-SAVE").set(aData.at("CON-NO", (int) pass11.n("CON-CNT")));
                inc(pass11, "CON-CNT", 1);
            }
            pass11.at("CON-NO-SAVE").set(aData.at("CON-NO", (int) pass11.n("CON-CNT")));
            inc(pass11, "CON-CNT", 1);
        }
    }

    /** VHYT11IS-CK-CON-X: the pseudo trains the move would split (VHYT11C) */
    private void ckConX() {
        c11Crit.clear();
        c11Data.clear();
        c11Crit.at("FROM-POSITION").set(pass11.at("FROM-POSITION"));
        c11Crit.at("TO-POSITION").set(pass11.at("TO-POSITION"));
        c11Crit.at("YRD-TRKG-YRD").set(iw2.at("YRD"));
        c11Crit.at("FROM-SUB-LOC").set(iw2.at("SUB-LOC"));
        ext("VHYT11I", "VHYT11C");
        calls.call("VHYT11C", c11Crit, c11Data);
        if (checkExt()) {
            if (done()) ckConZ();
            else fire(trig11, "RUN-MOVE", Y);
        } else {
            controlMessage();
        }
    }

    /** VHYT11IS-CK-CON-Z: trains kept whole go to VHYT11B, split ones are asked about first */
    private void ckConZ() {
        pass11.set("COUNTERX", calls.programs.rowCount());
        pass11.set("COUNTER-NEXT", 1);
        b11Crit.set("SAME-CON-NO-SW", " ");
        pass11.set("NOT-SAME-CON-NO-SW", " ");
        pass11.set("IDX", 0);
        msg11.set("MESSAGE-2", " ");
        for (int i = 1; i <= 9; i++) pass11.set("CON-NO-SPLIT", " ", i);
        for (int i = 1; i <= 10; i++) b11Crit.set("SAME-CON-NO-X", " ", i);
        pass11.set("CON-NO-SPLIT", " ", 10);
        while (Mem.compare(pass11.at("COUNTER-NEXT").read(), pass11.at("COUNTERX").read()) <= 0) {
            int i = (int) pass11.n("COUNTER-NEXT");
            if (Mem.eq(c11Data.at("SPLIT-NOT", i).read(), "NOT")) {
                b11Crit.set("SAME-CON-NO-SW", Y);
                b11Crit.at("SAME-CON-NO-X", i).set(c11Data.at("CON-NO", i));
            } else {
                pass11.set("NOT-SAME-CON-NO-SW", Y);
                inc(pass11, "IDX", 1);
                pass11.at("CON-NO-SPLIT", (int) pass11.n("IDX")).set(c11Data.at("CON-NO", i));
            }
            inc(pass11, "COUNTER-NEXT", 1);
        }
        if (is(pass11, "NOT-SAME-CON-NO-SW", Y)) {
            msg11.set("MESSAGE-2-1", "All cars for Pseudo Train(s), ");
            msg11.at("MESSAGE-2-2").set(pass11.at("CON-NO-SPLIT", 1));
            msg11.set("MESSAGE-2-3", ",  ");
            msg11.at("MESSAGE-2-4").set(pass11.at("CON-NO-SPLIT", 2));
            msg11.set("MESSAGE-2-5", " are not being moved. ");
            msg11.set("MESSAGE-2-6", " This will result in the Pseudo Train(s) being 'un-made'. ");
            msg11.set("MESSAGE-2-7", " Do you want to continue?");
            msgx.at("TEST-MSG").set(msg11.at("MESSAGE-2"));
            trig11.set("MESSAGE-SPLI", Y);
        } else {
            fire(trig11, "RUN-MOVE", Y);
        }
    }

    /** VHYT11IS-MOVE-X: VHYT11B moves the cars */
    private void moveX() {
        if (!is(trig11, "ERROR-SW", "N")) return;
        b11Crit.at("FROM-CAR-NO").set(pass11.at("FROM-CAR"));
        b11Crit.at("TO-CAR-NO").set(pass11.at("TO-CAR"));
        b11Crit.at("FROM-POSITION").set(pass11.at("FROM-POSITION"));
        b11Crit.at("TO-POSITION").set(pass11.at("TO-POSITION"));
        b11Crit.at("YRD-TRKG-YRD").set(iw2.at("YRD-TRKG-YRD"));
        b11Crit.at("FROM-SUB-LOC").set(iw2.at("SUB-LOC"));
        b11Crit.at("TO-SUB-LOC").set(track11.at("YRD-SUB-LOC"));
        b11Crit.at("CON-NO-SW").set(pass11.at("CON-NO-NOSAME"));
        b11Crit.at("USER-GROUP").set(vh01.at("USER-GROUP"));
        b11Crit.at("TERM-ID").set(vh01.at("TERM-ID"));
        ext("VHYT11I", "VHYT11B");
        calls.call("VHYT11B", b11Crit, b11Data, b11Data1);
        if (!checkExt()) return;
        if (done()) {
            if (is(b11Crit, "RE-VALID-SW", Y)) {
                msg11.set("MESSAGE", NOT_MOVED);
            } else if (!is(b11Crit, "POSITION-FULL", Y)) {
                clear1();
                fire(trig11, "REFRESH-SW", Y);
                fire(trig11, "UPDATE-MSG", Y);
            } else {
                msg11.set("MESSAGE-1-1", "No room on Track ");
                msg11.at("MESSAGE-1-2").set(b11Crit.at("TO-SUB-LOC"));
                msg11.set("MESSAGE-1-3", " (has*");
                msg11.at("MESSAGE-1-4").set(b11Crit.at("MAX-ROWS"));
                msg11.set("MESSAGE-1-5", " cars )");
                msg11.at("MESSAGE").set(msg11.at("MESSAGE-1"));
            }
        } else {
            if (is(b11Crit, "RE-VALID-SW", Y)) msg11.set("MESSAGE", NOT_MOVED);
            controlMessage();
        }
    }

    /** VHYT11IS-CLEAR-1 */
    private void clear1() {
        pass11.set("CLICK-COUNT", 0);
        for (int n = 1; n <= 30; n++) color11.set("CAR-" + n + "-COLOR", GREY);
        pass11.set("POSITION-NO-FROM", 0);
        pass11.set("POSITION-NO-TO", 0);
    }

    /** VHYT11IS-CLEAR */
    private void clear() {
        msg11.clear();
        if (trig.num("PAGENO").compareTo(BigDecimal.valueOf(2)) < 0) {
            trig.set("PAGENO", 1);
            label();
        }
        clear1();
        pass11.set("FROM-CAR", " ");
        pass11.set("TO-CAR", " ");
        pass11.set("FROM-POSITION", 0);
        pass11.set("TO-POSITION", 0);
        pass11.set("DIFFERENCE-POSITION", 0);
    }

    // ---- the other buttons ---------------------------------------------------------------------------------------------

    /** VHYT11IS-PSEUDO-MT: 2 to 10 cars open VHYT12I */
    private void pseudoMt() {
        fromCar();
        pass11.set("DIFFERENCE-POSITION", pass11.num("TO-POSITION").subtract(pass11.num("FROM-POSITION")));
        long diff = pass11.n("DIFFERENCE-POSITION");
        if (pass11.n("FROM-POSITION") == pass11.n("TO-POSITION") || diff < 1 || diff > 10) msg11.set("MESSAGE", PSEUDO_RANGE);
        else fire(trig11, "RUN-PSEUDO", Y);
    }

    /** VHYT11IS-REVERSE: a range of cars, checked (NO-ERROR-SW runs -REVERS1) */
    private void reverse() {
        fromCar();
        trig11.set("ERROR-SW", "N");
        if (blank(pass11, "FROM-CAR")) {
            error("Please select valid car to reverse");
        } else if (pass11.n("FROM-POSITION") == 0 || pass11.n("TO-POSITION") == 0) {
            error("No cars selected on the track - no cars reversed");
        } else if (noCars()) {
            error("No cars present on current track = no cars reversed");
        } else if (pass11.n("CLICK-COUNT") > 2 || pass11.n("CLICK-COUNT") < 2) {
            error("Cars selected invalid, please select  a range of cars.");
        }
        if (!is(trig11, "ERROR-SW", Y)) fire(trig11, "NO-ERROR-SW", Y);
    }

    /** VHYT11IS-REVERS1 (-REV-CARS: VHYT11F reverses the cars) */
    private void revers1() {
        if (is(trig11, "ERROR-SW", Y)) return;
        f11Crit.clear();
        f11Data.clear();
        f11Crit.at("POSN-FROM").set(pass11.at("FROM-POSITION"));
        f11Crit.at("POSN-TO").set(pass11.at("TO-POSITION"));
        f11Crit.at("YRD-TRKG-YRD").set(iw2.at("YRD"));
        f11Crit.at("YRD-SUB-LOC").set(iw2.at("SUB-LOC"));
        f11Crit.at("TERM-ID").set(vh01.at("TERM-ID"));
        f11Crit.at("USER-GROUP").set(vh01.at("USER-GROUP"));
        ext("VHYT11I", "VHYT11F");
        calls.call("VHYT11F", f11Crit, f11Data);
        if (checkExt()) {
            if (done()) trig11.set("RUN-REVERSE", Y);
            else controlMessage();
        }
    }

    /** VHYT11IS-REV-MSG */
    private void revMsg() {
        msg11.set("MESSAGE-3-1", "POS NO ");
        msg11.at("MESSAGE-3-2").set(f11Crit.at("POSN-FROM"));
        msg11.set("MESSAGE-3-3", " THRU POSN NO ");
        msg11.at("MESSAGE-3-4").set(f11Crit.at("POSN-TO"));
        msg11.set("MESSAGE-3-5", " REVERSED");
        msg11.at("MESSAGE").set(msg11.at("MESSAGE-3"));
    }

    /** VHYT11IS-FIX: the car marked last and its position number */
    private void fix() {
        for (int n = 1; n <= 30; n++) {
            if (is(color11, "CAR-" + n + "-COLOR", YELLOW)) {
                pass11.at("FROM-CAR").set(iw1.at("CAR-NO-" + n + "-CENTER"));
                pass11.at("FROM-POSITION").set(iw3.at("LABEL-" + n + "-CENTER"));
            }
        }
    }

    /** VHYT11IS-ORIENT: the car marked last and its position button */
    private void orient() {
        for (int n = 1; n <= 30; n++) {
            if (is(color11, "CAR-" + n + "-COLOR", YELLOW)) {
                pass11.at("FROM-CAR").set(iw1.at("CAR-NO-" + n + "-CENTER"));
                pass11.set("FROM-POSITION", n);
            }
        }
    }

    /** VHYT11IS-MOVEX */
    private void moveYardMenu() {
        a02Crit.set("GUI-NAME", "VHYT11");
        initYMenu();
    }

    /** VHYT11IS-MVECON (Move Yard): the cars checked, then NO-ERROR-SW-MC and OPEN-MOVEYRD1 */
    private void mvecon() {
        fromCar();
        trig11.set("ERROR-SW-MC", "N");
        if (blank(pass11, "FROM-CAR")) {
            errorMc("Please select valid car to move");
        } else if (pass11.n("FROM-POSITION") == 0 || pass11.n("TO-POSITION") == 0) {
            errorMc("No car selected on the track - no cars moved");
        } else if (noCars()) {
            errorMc("No car present on current track = no con moved");
        } else if (pass11.n("CLICK-COUNT") > 2) {
            errorMc("Car selected invalid, please select  a range of car.");
        }
        if (!is(trig11, "ERROR-SW-MC", Y)) {
            fire(trig11, "NO-ERROR-SW-MC", Y);
            if (is(buttom, "OPEN-MOVEYRD", Y)) fire(buttom, "OPEN-MOVEYRD1", Y);
        }
    }

    private void errorMc(String message) {
        msg11.set("MESSAGE", message);
        trig11.set("ERROR-SW-MC", Y);
    }

    /** VHYT11IS-MVECON1: only T-95's trains move to another yard (opens VHIC03I) */
    private void mvecon1() {
        if (!is(iw2, "SUB-LOC", "T-95")) errorMc("It can only move from T-95 cons");
        if (!is(trig11, "ERROR-SW-MC", Y)) {
            fire(trig11, "NO-ERROR-SW-MCX", Y);
            ic03.at("FROM-YRD-SUB-LOC").set(iw2.at("SUB-LOC"));
            ic03.at("TO-YRD-SUB-LOC").set(iw2.at("SUB-LOC"));
            ic03.at("FROM-CON-NO").set(passx.at("VEH-CON-NO-SAVE"));
            ic03.at("TO-CON-NO").set(passx.at("VEH-CON-NO-SAVE"));
            ic03.at("FROM-YRD-TRKG-YRD").set(iw2.at("YRD-TRKG-YRD"));
            ic03.at("FROM-POSN-NO").set(pass11.at("FROM-POSITION"));
            ic03.at("TO-POSN-NO").set(pass11.at("TO-POSITION"));
        }
    }
}
