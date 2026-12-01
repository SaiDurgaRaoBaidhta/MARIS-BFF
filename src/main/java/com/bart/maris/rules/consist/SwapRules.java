package com.bart.maris.rules.consist;

import com.bart.maris.rules.Egl;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Train swap (old VHTS01I): from / to consist pairs are added to the swap list one at a time (Swap Consists), then Update
 * swaps them (VHTSX). Translated from VHTS01IS-REV-TIME, -CLEAR, -ADD, -GET-CONS, -REV-TRN1, -MOVE-CONS, -ORIENT,
 * -REV-TRN2, VHTS01US-REV-TRN3, -REV-TRN4, -VALID-CON, -CHK-SAME, -CHECK, -PROCESS and -CLR-AFTDB, with the vehicle
 * menu's VH001IS-INIT-Y / VH001IS-ACCE-TS access check that Update runs first, wired as the screen's connections wired
 * them: opening runs REV-TIME then CLEAR and disables Update; Swap Consists runs ADD; Update runs INIT-Y and ACCE-TS,
 * whose OPEN-TRAIN-SWAP runs PROCESS.
 *
 * <p>The records the programs are sent are kept as the screen kept them ({@link Mem}), so every byte matches. The
 * screen's field events are reproduced where they show: VHTS01IW-TRIGGER's ENABLE- / DISABLE-UPDATE and ENABLE- /
 * DISABLE-SWAP enable or disable the buttons after the statement group that wrote them returns, in the order the group
 * first wrote them, whatever value was written (so ENABLE-UPDATE = "N" enables Update, DISABLE-UPDATE = "N" disables
 * it); the message box shows VHTS01IW-MSG.MSG after a group that wrote it, or the menu's VH001IW-MESSAGE when the access
 * check refuses; the From / To boxes show VHTS01W_DATA.CON-FROM / CON-TO.
 *
 * <p>Kept as the screen did it:
 * <ul>
 * <li>a disabled Swap Consists or Update button does nothing (the pair is not added, the swap not done);</li>
 * <li>CON-INDEX is NUM(3): taking a row off at index 0 leaves it 1 (unsigned);</li>
 * <li>a car's reverse indicator (CAR-REV-IND-k) and the reverse train plan are only copied when the list row number is
 *     k; car 10's left orientation is checked against VHTS2A3's first row;</li>
 * <li>REV-TRN2 reverses the cars position by position (the last first; for an odd size the middle car last, except a
 *     3-car consist whose middle car is done second); when VHTS2A2 does not answer for a car, the car keeps its
 *     orientation and gets the previous car's left / right orientation marks;</li>
 * <li>VHINC1B, VHMT016 and VHTSX are not checked with XXA0IS-CHECK_EXT: a call that does not go through is judged on
 *     XDCONTROL and the records as they were;</li>
 * <li>the chain check (CHK-SAME) only ever compares against the first non-blank CON-FROM-k, which the screen never
 *     fills, so it answers "NO".</li>
 * </ul>
 * XXMESSAGE (filled when a call fails) is not shown by this screen and is left out.
 */
public final class SwapRules {
    private final Calls calls;
    private final Clock clock;
    private final MenuAccess access;

    final Mem list = rec("MRSVehicleConsist.VHTS01IW-CON-LIST"), msg = rec("MRSVehicleConsist.VHTS01IW-MSG");
    final Mem w = rec("MRSVehicleConsist.VHTS01W_DATA"), trig = rec("MRSVehicleConsist.VHTS01IW-TRIGGER");
    final Mem conbCrit = rec("MRSCommonCode.VHXCONB_CRIT"), conbData = rec("MRSCommonCode.VHXCONB_DATA");
    final Mem conaCrit = rec("MRSVehicleConsist.VHXCONA_CRIT"), conaData = rec("MRSVehicleConsist.VHXCONA_DATA");
    final Mem a1Crit = rec("MRSVehicleConsist.VHTS2A1_CRIT"), a1Data = rec("MRSVehicleConsist.VHTS2A1_DATA");
    final Mem a2Crit = rec("MRSVehicleConsist.VHTS2A2_CRIT"), a2Data = rec("MRSVehicleConsist.VHTS2A2_DATA");
    final Mem a3Crit = rec("MRSVehicleConsist.VHTS2A3_CRIT"), a3Data = rec("MRSVehicleConsist.VHTS2A3_DATA");
    final Mem a9Crit = rec("MRSVehicleConsist.VHTS1A9_CRIT"), a9Data = rec("MRSVehicleConsist.VHTS1A9_DATA");
    final Mem inc1b = rec("MRSVehicleIncident.VHINC1B_DATA"), mt016 = rec("MRSVehicleConsist.VHMT016_DATA");
    final Mem revc = rec("MRSCommonCode.VHXREVC_DATA"), reva = rec("MRSCommonCode.VHXREVA_DATA"), dates = rec("MRSCommonCode.XXDATEW");
    final Mem chk = rec("MRSVehicleConsist.VHTS01IW-CHK-SAME"), pass = rec("MRSVehicleConsist.VHTS01IW-PASSVALUE");
    final Mem iw = rec("MRSVehicleConsist.VHTS01IW"), a2Crit1 = rec("MRSVehicleConsist.VHTS1A2_CRIT");
    /** VHTS01IW-REV-TRN: the cars' numbers and orientations before REV-TRN2 reverses them */
    private final String[] savedCar = new String[11], savedOrient = new String[11];

    /** the buttons' state and what the message box shows */
    private boolean swapEnabled = true, updateEnabled = true;
    private String shown = "";
    /** this statement group's writes that have field events: VHTS01IW-TRIGGER fields (first-written order), MSG, the menu message */
    private final Set<String> triggers = new LinkedHashSet<>();
    private boolean msgWritten;
    private String menuMessage;

    private static Mem rec(String q) {
        return ConsistLayouts.record(q);
    }

    public SwapRules(Calls calls, Clock clock, String group, String terminal) {
        this.calls = calls;
        this.clock = clock;
        this.access = new MenuAccess(group, terminal, false);
    }

    // ---- what the user does ----------------------------------------------------------------------------------------

    /** the window opens: REV-TIME, CLEAR, then Update is disabled */
    public void open() {
        revTime();
        signals();
        clear();
        signals();
        updateEnabled = false;
    }

    /** a consist typed into the From box (VHTS01W_DATA.CON-FROM) */
    public void typeFrom(String consist) {
        w.set("CON-FROM", consist);
    }

    /** a consist typed into the To box (VHTS01W_DATA.CON-TO) */
    public void typeTo(String consist) {
        w.set("CON-TO", consist);
    }

    /** Swap Consists: VHTS01IS-ADD (nothing while the button is disabled) */
    public void swap() {
        if (!swapEnabled) return;
        add();
        signals();
    }

    /** Update: VH001IS-INIT-Y, VH001IS-ACCE-TS and (allowed) PROCESS; nothing while the button is disabled */
    public void update() {
        if (!updateEnabled) return;
        access.initY(calls);
        signals();
        // VH001IS-ACCE-TS
        if (access.allowed("pbtTrainSwap")) {
            // VH001IW-BUTTOM.OPEN-TRAIN-SWAP = "Y": its event runs PROCESS, which disables Update when it has run
            process();
            signals();
            updateEnabled = false;
        } else {
            menuMessage = MenuAccess.NOT_AVAILABLE;                     // VH001IS-MESSAGE (DISABLE-TRAIN-SWAP has no event)
            signals();
        }
    }

    // ---- the statement groups ----------------------------------------------------------------------------------------

    /** VHTS01IS-REV-TIME: the revenue date (VHMT016's before 03:00, else today) */
    private void revTime() {
        calls.call("VHMT016", mt016);
        revc.at("DB-REVENUE-DATE").set(mt016.at("REVENUE-DATE"));
        revc.set("END-TIME-DAY", "24.00.00");
        revc.set("TIME-REV-START", "03.00.00");
        revc.set("TIME-REV-END", "02.59.59");
        LocalDateTime now = LocalDateTime.now(clock);
        revc.set("SYSTEM-TIME", Egl.formattedTime(now));
        revc.set("SYSTEM-DATE", Egl.formattedDate(now));
        revc.set("SYS-MINUTES", revc.num("SYSTEM-TIME-HR-NUM").multiply(BigDecimal.valueOf(60)).add(revc.num("SYSTEM-TIME-MIN-NUM")));
        if (Mem.compare(revc.at("SYS-MINUTES"), 180) < 0) {
            dates.at("DATE-YYYY-MM-DD").set(revc.at("DB-REVENUE-DATE"));
            dates.set("VAGen_FUNCTION", "MDY");
            Dates.convert(dates);
            revc.at("REVENUE-DATE").set(dates.at("DATE-MM-DD-YYYY"));
        } else {
            revc.at("REVENUE-DATE").set(revc.at("SYSTEM-DATE"));
        }
        reva.at("REVENUE-DATE").set(revc.at("REVENUE-DATE"));
    }

    /** VHTS01IS-CLEAR */
    private void clear() {
        clearChain();
        pass.set("IND", 0);
        chk.set("COUNTER", 0);
        chk.set("COUNTER-FROM", 0);
        trigger("SAME", " ");
        w.clear();
        trigger("DISABLE-UPDATE", "Y");
        w.set("IND", 1);
        list.set("CON-INDEX", 0);
        list.clear();
        message(" ");
        clearScreen();
        trigger("ENABLE-SWAP", "Y");
        menuMessage = "";                                               // set VH001IW-MESSAGE empty
    }

    /**
     * set VHTS01IW-CLEARSCR empty: its CON-FROM / CON-TO also feed the From / To boxes, which showed VHTS01W_DATA's
     * "000" (set empty fills the NUM overlay CON-FROM-N / CON-TO-N with zeros); the boxes go blank and pass the blank on
     * to VHTS01W_DATA.CON-FROM / CON-TO
     */
    private void clearScreen() {
        w.set("CON-FROM", " ");
        w.set("CON-TO", " ");
    }

    /** CON-FROM-1..10 and CON-TO-1..10 of VHTS01IW-CHK-SAME blanked */
    private void clearChain() {
        for (int k = 1; k <= 10; k++) chk.set("CON-FROM-" + k, " ");
        for (int k = 1; k <= 10; k++) chk.set("CON-TO-" + k, " ");
    }

    /** VHTS01IS-ADD: checks the pair and adds it to the swap list */
    private void add() {
        trigger("TO-ERROR", " ");
        w.set("SWAP-OK", "Y");
        w.set("LAST-EQ-FIRST", "N");
        chk.at("CON-TO-SAVE").set(w.at("CON-TO"));
        chk.at("CON-FROM-SAVE").set(w.at("CON-FROM"));
        if (Mem.eq(list.at("CON-INDEX"), 20)) {
            w.set("SWAP-OK", "N");
            message("The number of swaps allowed has exceeded 20. Train swap stopped.");
            trigger("DISABLE-FROMCON", "Y");
            trigger("DISABLE-TOCON", "Y");
            trigger("DISABLE-SWAP", "Y");
            trigger("DISABLE-UPDATE", "Y");
            return;
        }
        if (Mem.eq(list.at("CON-INDEX"), 0)) {
            String bad = consistError(w.at("CON-FROM"), w.at("CON-FROM-N"), "FROM");
            if (bad != null) {
                w.set("SWAP-OK", "N");
                message(bad);
                trigger("DISABLE-UPDATE", "N");
                trigger("FROMCON-SETFOCUS", "Y");
                return;
            }
            w.set("SWAP-OK", "Y");
        }
        if (Mem.eq(w.at("SWAP-OK"), "Y")) {
            String bad = consistError(w.at("CON-TO"), w.at("CON-TO-N"), "TO");
            if (bad != null) {
                w.set("SWAP-OK", "N");
                message(bad);
                trigger("DISABLE-UPDATE", "N");
                trigger("TOCON-SETFOCUS", "Y");
                return;
            }
            w.set("SWAP-OK", "Y");
        }
        if (Mem.eq(w.at("SWAP-OK"), "Y") && Mem.eq(w.at("CON-FROM"), w.at("CON-TO"))) {
            w.set("SWAP-OK", "N");
            message("To Consist No. cannot be same as the From Consist No.");
            trigger("DISABLE-UPDATE", "N");
            trigger("TOCON-SETFOCUS", "Y");
            return;
        }
        if (Mem.eq(w.at("SWAP-OK"), "Y")) {
            w.set("VAGen_EXISTS", "N");
            conbCrit.at("CON-NO").set(w.at("CON-FROM"));
            getCons();
            if (Mem.eq(w.at("FOUND-CON"), "Y")) {
                if (Mem.eq(conbData.at("CON-STAT", 1), "CON")) {
                    w.set("SWAP-OK", "N");
                    message("Swap Invalid - Train Incident present.");
                    trigger("DISABLE-UPDATE", "N");
                    trigger("FROMCON-SETFOCUS", "Y");
                    return;
                }
                if (fromRow(w.at("CON-TO")) > 0 && !Mem.eq(list.at("FROM-CON-NO", 1), w.at("CON-TO"))) {
                    w.set("SWAP-OK", "N");
                    message("Same consist  number in chain sequence cannot be used.");
                    trigger("DISABLE-UPDATE", "N");
                    trigger("TOCON-SETFOCUS", "Y");
                    return;
                }
                moveCons();
                w.set("VAGen_EXISTS", "Y");
                w.set("SWAP-OK", "Y");
            } else {
                w.set("VAGen_EXISTS", "N");
                w.set("SWAP-OK", "N");
                message("From Consist is not valid");
                trigger("DISABLE-UPDATE", "N");
                trigger("FROMCON-SETFOCUS", "Y");
                return;
            }
        }
        if (Mem.eq(w.at("SWAP-OK"), "Y") && toRow(w.at("CON-TO")) > 0) {
            w.set("SWAP-OK", "N");
            message("TO consist is already in the list of swapped consists");
            dropLastRow();
            trigger("DISABLE-UPDATE", "N");
            trigger("TOCON-SETFOCUS", "Y");
            return;
        }
        if (Mem.eq(w.at("SWAP-OK"), "Y")) {
            w.set("FOUND-CON", "N");
            w.set("VAGen_EXISTS", "N");
            conbCrit.at("CON-NO").set(w.at("CON-TO"));
            getCons();
            if (Mem.eq(w.at("FOUND-CON"), "X")) {
                w.set("SWAP-OK", "N");
                message("Consist NEVER EXISTED, cannot swap");
                dropLastRow();
                trigger("DISABLE-UPDATE", "N");
                trigger("TOCON-SETFOCUS", "Y");
                return;
            }
            if (Mem.eq(w.at("FOUND-CON"), "Y")) {
                w.set("VAGen_EXISTS", "Y");
                w.set("SWAP-OK", "Y");
                int i = index();
                list.at("TO-CON-NO", i).set(w.at("CON-TO"));
                list.set("TO-DASH", "-", i);
                list.set("TO-CON-DASH-N", conbData.num("DASH-NO", 1).add(BigDecimal.ONE), i);
                validCon();
                if (Mem.eq(trig.at("TO-ERROR"), "Y")) {
                    trigger("DISABLE-UPDATE", "N");
                    trigger("TOCON-SETFOCUS", "Y");
                    return;
                }
                // "Y" or "N": either way the write enables Update
                trigger("ENABLE-UPDATE", Mem.eq(trig.at("TO-ERROR"), "N") ? "Y" : "N");
            }
            if (Mem.eq(w.at("FOUND-CON"), "N")) {
                if (fromRow(w.at("CON-TO")) > 0) {
                    w.set("SWAP-OK", "N");
                    message("Same consist  number in chain sequence cannot be used");
                    trigger("DISABLE-UPDATE", "N");
                    dropLastRow();
                    trigger("TOCON-SETFOCUS", "Y");
                    return;
                }
                check();
                if (Mem.eq(a9Data.at("VAGen_FOUND"), "Y")) {
                    message("TO Consist NOT in Service, Swap Stopped. Press UPDATE to Complete");
                    trigger("ENABLE-UPDATE", "Y");
                    trigger("DISABLE-FROMCON", "Y");
                    trigger("DISABLE-TOCON", "Y");
                    trigger("UPDATE-SETFOCUS", "Y");
                    trigger("DISABLE-SWAP", "Y");
                    w.set("VAGen_EXISTS", "N");
                    w.set("SWAP-OK", "Y");
                    int i = index();
                    list.at("TO-CON-NO", i).set(w.at("CON-TO"));
                    list.set("TO-DASH", "-", i);
                    list.set("TO-CON-DASH-N", a9Data.num("MAX-DASH-NO").add(BigDecimal.ONE), i);
                } else {
                    message("PROBLEM EXISTS READING THE CONSIST FILE FOR DASH NO");
                    trigger("DISABLE-UPDATE", "Y");
                    return;
                }
            }
        }
        if (Mem.eq(trig.at("ENABLE-UPDATE"), "N") && !Mem.eq(w.at("FOUND-CON"), "X")) {
            w.at("CON-FROM").set(w.at("CON-TO"));
            w.set("CON-TO", "     ");
        }
    }

    /** the FROM / TO consist checks of ADD: blank, not numeric, not 100..999 (null when it is fine) */
    private static String consistError(Mem.Ref consist, Mem.Ref asNumber, String which) {
        if (Mem.eq(consist, " ")) return which + " Consist No cannot be blank";
        if (!Dates.numeric(consist.text())) return which + " Consist No not valid";
        if (Mem.compare(asNumber, 100) >= 0 && Mem.compare(asNumber, 999) <= 0) return null;
        return "Invalid " + which + " Consist No - out of range";
    }

    /** VHTS01IW-CON-LIST.CON-INDEX */
    private int index() {
        return list.num("CON-INDEX").intValue();
    }

    /** {@code consist in VHTS01IW-CON-LIST.FROM-CON-NO}: the first row (1..20) whose FROM-CON-NO is the consist, else 0 */
    private int fromRow(Mem.Ref consist) {
        for (int i = 1; i <= 20; i++) if (Mem.eq(list.at("FROM-CON-NO", i), consist)) return i;
        return 0;
    }

    private int toRow(Mem.Ref consist) {
        for (int i = 1; i <= 20; i++) if (Mem.eq(list.at("TO-CON-NO", i), consist)) return i;
        return 0;
    }

    /** DATA-RECORD[CON-INDEX] = " "; CON-INDEX = CON-INDEX - 1 (NUM(3): 0 - 1 is stored as 1) */
    private void dropLastRow() {
        list.set("DATA-RECORD", " ", index());
        list.set("CON-INDEX", list.num("CON-INDEX").subtract(BigDecimal.ONE));
    }

    /** VHTS01IS-GET-CONS: VHXCONB for VHXCONB_CRIT.CON-NO (FOUND-CON Y, with REV-TRN1), else VHXCONA (X: never existed) */
    private void getCons() {
        conbData.clear();
        calls.call("VHXCONB", conbCrit, conbData);
        if (calls.wentThrough()) {
            if (calls.done()) {
                w.set("FOUND-CON", "Y");
                revTrn1();
            } else {
                w.set("FOUND-CON", "N");
            }
        }
        if (Mem.eq(w.at("FOUND-CON"), "N")) {
            conaData.clear();
            conaCrit.at("CON-NO").set(conbCrit.at("CON-NO"));
            calls.call("VHXCONA", conaCrit, conaData);
            if (calls.wentThrough() && !calls.done()) w.set("FOUND-CON", "X");
        }
    }

    /** VHTS01IS-REV-TRN1: VHTS2A1, whether the swap reverses the train (REVERSE-IND) */
    private void revTrn1() {
        a1Data.clear();
        a1Crit.at("CON-NO-FROM").set(w.at("CON-FROM"));
        a1Crit.at("CON-NO-TO").set(w.at("CON-TO"));
        a1Crit.at("ORIGIN-LOC-SWAP").set(conbData.at("ORIGIN-LOC-SWAP", 1));
        calls.call("VHTS2A1", a1Crit, a1Data);
        if (calls.wentThrough() && !calls.done()) a1Data.set("REVERSE-IND", " ");
    }

    /** VHTS01IS-MOVE-CONS: the FROM consist (VHXCONB's first row) becomes the next row of the swap list */
    private void moveCons() {
        orient();
        if (!Mem.eq(w.at("FOUND-CON"), "Y")) return;
        list.set("CON-INDEX", list.num("CON-INDEX").add(BigDecimal.ONE));
        w.set("XIND", 1);
        int i = index();
        list.at("FROM-CON-NO", i).set(w.at("CON-FROM"));
        list.set("FROM-DASH", "-", i);
        list.at("FROM-CON-DASH-N", i).set(conbData.at("DASH-NO", 1));
        for (String f : List.of("DATE-INSRV-REV", "DATE-INSRV", "CON-STAT", "TIME-INSRV", "TIME-INSRV-ICS", "CON-SIZE", "ORIGIN-LOC",
                "ORIGIN-LOC-SWAP", "OUTSRV-LOC", "CON-NO-SPLIT", "DASH-NO-SPLIT", "RUN-TIME-SPLIT-HRS", "RUN-TIME-SPLIT-MIN")) {
            list.at(f, i).set(conbData.at(f, 1));
        }
        for (int k = 1; k <= 10; k++) {
            list.at("CAR-NO" + k, i).set(conbData.at("CAR-NO", k));        // the whole box (left mark, car, right mark), then the car
            list.at("CAR-NO-" + k, i).set(conbData.at("CAR-NO", k));
            list.at("CAR-ORDER" + k, i).set(conbData.at("CAR-ORDER", k));
            list.at("CAR-ORIENT" + k, i).set(conbData.at("CAR-ORIENTATION", k));
            list.set("CAR-LEFT-ORIENT-" + k, " ", i);
            list.set("CAR-RIGHT-ORIENT-" + k, " ", i);
            Mem.Ref orient = list.at("CAR-ORIENT" + k, i);
            if (Mem.eq(orient, a3Data.at("LFT-ORIENTATION-CD", k == 10 ? 1 : k))) {   // car 10 is checked against row 1
                list.at("CAR-LEFT-ORIENT-" + k, i).set(orient);
            } else if (Mem.eq(orient, a3Data.at("RGT-ORIENTATION-CD", k))) {
                list.at("CAR-RIGHT-ORIENT-" + k, i).set(orient);
            }
            if (i == k) {
                list.at("CAR-REV-IND-" + k, i).set(a1Data.at("REVERSE-IND"));
                list.at("REV-TRAIN-PLAN", i).set(a1Crit.at("REV-TRAIN-PLAN"));
            }
        }
        if (Mem.eq(a1Data.at("REVERSE-IND"), "Y")) revTrn2();
    }

    /** VHTS01IS-ORIENT: VHTS2A3, the left / right orientation codes of the consist's cars */
    private void orient() {
        a3Data.clear();
        a3Crit.at("CON-SIZE").set(conbData.at("CON-SIZE", 1));
        for (int k = 1; k <= 10; k++) a3Crit.at("CAR-NO-" + k).set(conbData.at("CAR-NO", k));
        calls.call("VHTS2A3", a3Crit, a3Data);
    }

    /** VHTS01IS-REV-TRN2: the train is reversed: the cars in the other order, each turned round (REV-TRN3) */
    private void revTrn2() {
        int i = index();
        for (int k = 1; k <= 10; k++) list.set("CAR-REV-IND-" + k, " ", i);
        long size = conbData.num("CON-SIZE", 1).longValue();
        if (size >= 2 && size <= 10) reverse(i, (int) size);
        for (int k = 1; k <= 10; k++) list.at("CAR-REV-IND-" + k, i).set(a1Data.at("REVERSE-IND"));      // every car, whatever the size
    }

    /** REV-TRN2 for a consist of n cars (2..10) */
    private void reverse(int i, int n) {
        for (int k = 1; k <= n; k++) {
            savedCar[k] = list.at("CAR-NO-" + k, i).raw();
            savedOrient[k] = list.at("CAR-ORIENT" + k, i).raw();
        }
        List<Integer> order = new ArrayList<>();                      // the positions in the order the screen did them
        int middle = n % 2 == 1 ? (n + 1) / 2 : 0;
        for (int p = n; p >= 1; p--) if (p != middle || n == 3) order.add(p);
        if (middle > 0 && n != 3) order.add(middle);
        for (int p : order) {
            if (p != middle) {
                list.set("CAR-NO-" + p, savedCar[n + 1 - p], i);
                list.set("CAR-ORIENT" + p, savedOrient[n + 1 - p], i);
            }
            a2Crit.at("CAR-NO").set(list.at("CAR-NO-" + p, i));
            if (p != middle) pass.at("CAR-ORDER").set(list.at("CAR-ORDER" + p, i));
            pass.at("CAR-ORIENT").set(list.at("CAR-ORIENT" + p, i));
            revTrn3();
            list.at("CAR-ORIENT" + p, i).set(pass.at("CAR-ORIENT"));
            list.at("CAR-RIGHT-ORIENT-" + p, i).set(pass.at("RIGHT-ORIENTATION"));
            list.at("CAR-LEFT-ORIENT-" + p, i).set(pass.at("LEFT-ORIENTATION"));
        }
    }

    /** VHTS01US-REV-TRN3: VHTS2A2 (the car's type), then REV-TRN4 turns the car round */
    private void revTrn3() {
        a2Data.clear();
        calls.call("VHTS2A2", a2Crit, a2Data);
        if (calls.wentThrough() && calls.done()) revTrn4();
    }

    /** VHTS01IS-REV-TRN4: the car's orientation mark turned round, by car type */
    private void revTrn4() {
        pass.set("RIGHT-ORIENTATION", " ");
        pass.set("LEFT-ORIENTATION", " ");
        String[][] marks = {{"C1", ")", "("}, {"C2", ")", "("}, {"A2", ">", "<"}, {"B2", "o", "O"}, {"D1", "V", "v"}, {"E1", "}", "{"},
                {"L1", "L", "l"}, {"M1", "M", "m"}, {"K1", "B", "b"}, {"K2", "B", "b"}};
        for (String[] m : marks) {
            if (!Mem.eq(a2Data.at("CAR-TYPE"), m[0]) || Mem.eq(pass.at("CAR-ORIENT"), " ")) continue;
            // the mark facing right becomes the left one; anything else becomes the right one
            if (Mem.eq(pass.at("CAR-ORIENT"), m[1])) {
                pass.set("CAR-ORIENT", m[2]);
                pass.set("LEFT-ORIENTATION", m[2]);
            } else {
                pass.set("CAR-ORIENT", m[1]);
                pass.set("RIGHT-ORIENTATION", m[1]);
            }
            break;
        }
    }

    /** VHTS01IS-VALID-CON: the TO consist's state (VHINC1B) when it is found in service */
    private void validCon() {
        chkSame();
        w.set("LAST-EQ-FIRST", "N");
        if (Mem.eq(trig.at("SAME"), "NO") || Mem.eq(trig.at("SAME"), " ")) {
            inc1b.at("CON-NO").set(w.at("CON-TO"));
            calls.call("VHINC1B", inc1b);
            if (!calls.done()) return;
            boolean inService = Mem.eq(inc1b.at("CON-STAT"), "SRV") || Mem.eq(inc1b.at("CON-STAT"), "CAR");
            boolean firstFrom = Mem.eq(list.at("FROM-CON-NO", 1), w.at("CON-TO"));
            if (inService && !firstFrom) {
                message("Enter To consist number or Out of service consist number");
                w.at("CON-FROM").set(w.at("CON-TO"));
                w.set("CON-TO", "     ");
                trigger("DISABLE-UPDATE", "Y");
                trigger("DISABLE-FROMCON", "Y");
                trigger("TO-ERROR", "Y");
            } else if (inService) {
                message("Valid Out of Service entered. Swap Stopped. Press UPDATE to Complete");
                trigger("ENABLE-UPDATE", "Y");
                trigger("DISABLE-FROMCON", "Y");
                trigger("DISABLE-TOCON", "Y");
                trigger("UPDATE-SETFOCUS", "Y");
                trigger("DISABLE-SWAP", "Y");
                w.set("VAGen_EXISTS", "N");
                w.set("SWAP-OK", "Y");
                w.set("LAST-EQ-FIRST", "Y");
                trigger("TO-ERROR", "N");
            } else if (Mem.eq(inc1b.at("CON-STAT"), "CON")) {
                message("Swap Invalid - Train Incident present.");
                w.set("CON-TO", "     ");
                dropLastRow();
                trigger("DISABLE-UPDATE", "Y");
                trigger("TO-ERROR", "Y");
            }
        } else {
            dropLastRow();
            trigger("DISABLE-UPDATE", "Y");
        }
    }

    /** VHTS01IS-CHK-SAME: the TO consist against the first non-blank CON-FROM-k of the chain ("NO" when there is none) */
    private void chkSame() {
        trigger("SAME", " ");
        for (int k = 1; k <= 10; k++) {
            if (Mem.eq(chk.at("CON-FROM-" + k), " ")) continue;
            if (Mem.eq(chk.at("CON-TO-SAVE"), chk.at("CON-FROM-" + k))) {
                message("Same consist number in chain swap sequence cannot be used");
                trigger("SAME", "YES");
                trigger("DISABLE-UPDATE", "Y");
            }
            return;
        }
        trigger("SAME", "NO");
    }

    /** VHTS01IS-CHECK: VHTS1A9, the TO consist's highest dash number on the revenue date */
    private void check() {
        a9Data.clear();
        dates.set("VAGen_FUNCTION", "YMD");
        dates.at("DATE-MM-DD-YYYY").set(reva.at("REVENUE-DATE"));
        Dates.convert(dates);
        a9Crit.at("DATE-INSRV-REV").set(dates.at("DATE-YYYY-MM-DD"));
        a9Crit.at("CON-NO").set(w.at("CON-TO"));
        calls.call("VHTS1A9", a9Crit, a9Data);
    }

    /** VHTS01IS-PROCESS: VHTSX swaps the listed consists */
    private void process() {
        w.at("REVERSE-IND").set(a1Data.at("REVERSE-IND"));
        w.set("TIME-INSRV", Egl.formattedTime(LocalDateTime.now(clock)));
        a2Crit1.set("VAGen_FIRST", "N");
        iw.set("ERROR-MESSAGE", " ");
        dates.at("DATE-MM-DD-YYYY").set(reva.at("REVENUE-DATE"));
        dates.set("VAGen_FUNCTION", "YMD");
        Dates.convert(dates);
        w.at("REVENUE-DATE-DB2").set(dates.at("DATE-YYYY-MM-DD"));
        w.at("TERM-LAST-UPD").set(pass.at("TERM-LAST-UPD"));
        calls.call("VHTSX", w, list, a2Crit1, chk);
        if (Mem.eq(w.at("ERR-IND"), "N") && Mem.eq(w.at("ERR-CHANGE"), " ")) {
            message("The Consists have been swapped");
            clrAftdb();
        } else if (Mem.eq(w.at("ERR-IND"), "Y")) {
            String change = w.text("ERR-CHANGE");
            if (Mem.eq(change, "CHG-LASTCONSTAT")) {
                errorMessage("             Last TO Consist (", ") Status has changed - Train Swap not done.");
            } else if (Mem.eq(change, "CHG-CONSTAT")) {
                errorMessage("                FROM Consist (", ") Status has changed - Train Swap not done.");
            } else if (Mem.eq(change, "CHG-CARORDER")) {
                errorMessage("Car Configuration for Consist ", " has changed(revenue date not today) - Train Swap not done.");
            } else {
                message("Train Swap Unsuccessful");                       // with XDCONTROL's message in XXMESSAGE (not shown)
            }
        } else {
            iw.at("ERROR-MESSAGE-1").set(w.at("ERR-CHANGE"));
            iw.set("ERROR-MESSAGE-2", " ");
            iw.set("ERROR-MESSAGE-3", "Nothing successful");
            msg.at("MSG").set(iw.at("ERROR-MESSAGE"));
            msgWritten = true;
        }
    }

    /** VHTS01IW.ERROR-MESSAGE built from its three parts (the consist from ERR-CON-NO) and shown */
    private void errorMessage(String before, String after) {
        iw.set("ERROR-MESSAGE-1", before);
        iw.at("ERROR-MESSAGE-2").set(w.at("ERR-CON-NO"));
        iw.set("ERROR-MESSAGE-3", after);
        msg.at("MSG").set(iw.at("ERROR-MESSAGE"));
        msgWritten = true;
    }

    /** VHTS01IS-CLR-AFTDB: the screen cleared after the swap */
    private void clrAftdb() {
        clearChain();
        chk.set("COUNTER", 0);
        chk.set("COUNTER-FROM", 0);
        trigger("SAME", " ");
        w.clear();
        w.set("IND", 1);
        list.set("CON-INDEX", 0);
        list.clear();
        clearScreen();
        trigger("ENABLE-FROMCON", "Y");
        trigger("ENABLE-TOCON", "Y");
        trigger("ENABLE-SWAP", "Y");
        trigger("DISABLE-UPDATE", "Y");
        trigger("FROMCON-SETFOCUS", "Y");
    }

    // ---- field events ------------------------------------------------------------------------------------------------

    private void trigger(String field, String value) {
        trig.set(field, value);
        triggers.add(field);
    }

    private void message(String text) {
        msg.set("MSG", text);
        msgWritten = true;
    }

    /** the statement group returned: its writes' events, in the order it first wrote the fields */
    private void signals() {
        for (String f : triggers) {
            switch (f) {
                case "ENABLE-UPDATE" -> updateEnabled = true;
                case "DISABLE-UPDATE" -> updateEnabled = false;
                case "ENABLE-SWAP" -> swapEnabled = true;
                case "DISABLE-SWAP" -> swapEnabled = false;
                default -> { }                                          // focus moves and box enabling show nothing here
            }
        }
        triggers.clear();
        if (msgWritten) shown = msg.text("MSG");
        msgWritten = false;
        if (menuMessage != null) shown = menuMessage;
        menuMessage = null;
    }

    // ---- what the screen shows -----------------------------------------------------------------------------------------

    /** the message box */
    public String message() {
        return Mem.rtrim(shown);
    }

    /** the From box */
    public String from() {
        return w.text("CON-FROM");
    }

    /** the To box */
    public String to() {
        return w.text("CON-TO");
    }

    /** the swap list's rows (VHTS01IW-CON-LIST.DATA-RECORD) by their old field names; empty rows at the end left out */
    public List<Map<String, String>> swaps() {
        Layout.Field row = list.layout.path("DATA-RECORD").field();
        List<Map<String, String>> out = new ArrayList<>();
        for (int i = 1; i <= row.occurs(); i++) {
            Map<String, String> r = new LinkedHashMap<>();
            for (Layout.Field c : row.children()) {
                if (c.filler()) continue;
                r.put(c.name(), Mem.string(list.at(c.name(), i).read()).strip());
            }
            out.add(r);
        }
        while (!out.isEmpty() && out.get(out.size() - 1).values().stream().allMatch(v -> v.isEmpty() || v.matches("0+"))) out.remove(out.size() - 1);
        return out;
    }
}
