package com.bart.maris.rules.consist;

import com.bart.maris.rules.Egl;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Split consist (old VHSC01I): a consist in service is listed, split at a car (the split button of the first car of the
 * right half) into a left and a right consist, and Update splits it (VHSCX). Translated from VHSC01IS-REV-TIME, -BEGIN,
 * -ORG-CON, -GET-CONS, -ORIENT, -MOVE-CONS, -MV-RIGHT, -MV-RIGHTX, -MV-LEFTX, -REV-TRN1, -REV-TRN2, -REV-TRN3,
 * VHSC01US-REV-TRN4, VHSC01IS-REV-TRN5, -LEFT-CON, -RIGHT-CON, -SPLIT, -DBPROCESS, -MOVE-VAL, -LEFT-VAL, -RIGHT-VAL,
 * -CHK-ERROR and -CLR-AFTDB, with the vehicle menu's VH001IS-INIT-Y / VH001IS-ACCE-SC access check, wired as the screen's
 * connections wired them (see the constructor): opening runs REV-TIME, then BEGIN, and disables Update; leaving the
 * consist box runs ORG-CON; a split button puts its car in VHSC01W-MSG.CAR-POS and runs MV-RIGHT; Update runs INIT-Y and
 * ACCE-SC, whose OPEN-SPLIT-CONSIST runs LEFT-CON, whose RUN-RIGHT-CON runs RIGHT-CON, whose SPLIT-MSG runs SPLIT.
 *
 * <p>The records the programs are sent are kept as the screen kept them ({@link Mem}), and the boxes and field events
 * run as the screen's runtime ran them ({@link Screen}): the events of a statement group fire after it returns, so a
 * group run from an event (RIGHT-CON, SPLIT) runs before the rest of the group that set it off has redrawn its boxes.
 *
 * <p>Kept as the screen did it:
 * <ul>
 * <li>the Dash No box feeds VHXCONB_CRIT.DASH-NO (one way) as well as showing VHSC01W_DATA.DASH-NO and the CLEAR-SCR
 *     dash; whatever it last showed is what the next VHXCONB look-up is sent, and it pushes its value back into
 *     VHSC01W_DATA.DASH-NO, which the new dash numbers are counted from;</li>
 * <li>the consist, left, right and location boxes are bound to both VHSC01W_DATA and VHSC01W-CLEAR-SCR, so clearing
 *     CLEAR-SCR clears the data fields through the boxes;</li>
 * <li>the message box is bound to the menu's VH001IW-MESSAGE both ways, so every message shown is copied into it;</li>
 * <li>a disabled split or Update button does nothing; ENABLE- and DISABLE- trigger fields act whatever was written;</li>
 * <li>MOVE-CONS copies RUN-TIME-SPLIT-MIN into RUN-TIME-SPLIT-HRS, and checks car 10's right mark with car 1's
 *     orientation (and copies car 1's);</li>
 * <li>VHSC2A2's second answer (the right consist) replaces the first, REVERSE-IND-LEFT included;</li>
 * <li>REV-TRN2 runs (and calls REV-TRN3) whether or not the split car was valid, with the sizes as they stand;</li>
 * <li>REV-TRN2 / -TRN3 turn the cars from the last to the first, an odd-sized half's middle car last; a 5-car left
 *     half's middle car gets car 1's marks; a 9-car left half turns car 5 twice, the second time sent as its box (left
 *     mark and the first three characters of the car); a car VHTS2A2 does not answer for keeps the orientation it was
 *     given and the marks of the car turned before it;</li>
 * <li>(the 9- and 10-car left blocks are kept, though a left half is the split car's position less one, 2..8, or that
 *     plus 100: they cannot run);</li>
 * <li>a failed VHSCY look-up is judged on the XDCONTROL of the call before it;</li>
 * <li>CLR-AFTDB runs after Update whether the split went through or not;</li>
 * <li>DBPROCESS puts the revenue date in VHTS01W_DATA.REVENUE-DATE-DB2 (a train swap record), and GET-CONS sets
 *     VHTS01W_DATA.FOUND-CON; neither is sent anywhere.</li>
 * </ul>
 * A consist or half of 99 cars or more (LOOP-INDEX and IND are 2 digits, so 99 + 1 is 0) never ends in the old screen;
 * the rules stop with {@link IllegalStateException} there (the engine stopped at its step limit).
 */
public final class SplitRules {
    private static final BigDecimal ONE = BigDecimal.ONE;
    /** the most turns of a 2-digit loop counter before it is clear it never ends */
    private static final int ENDLESS = 10_000;

    private final Calls calls;
    private final Clock clock;
    private final MenuAccess access;
    private final Screen screen = new Screen();

    final Mem list = rec("MRSVehicleConsist.VHSC01IW-CON-LIST"), msg = rec("MRSVehicleConsist.VHSC01W-MSG");
    final Mem conbData = rec("MRSCommonCode.VHXCONB_DATA"), conbCrit = rec("MRSCommonCode.VHXCONB_CRIT");
    final Mem xxmsg = rec("MRSCommonCode.XXMESSAGE"), trig = rec("MRSVehicleConsist.VHSC01W-TRIGGER");
    final Mem reva = rec("MRSCommonCode.VHXREVA_DATA"), dates = rec("MRSCommonCode.XXDATEW");
    final Mem ci01b = rec("MRSVehicleIncident.VHCI01B_DATA"), w = rec("MRSVehicleConsist.VHSC01W_DATA");
    final Mem newRight = rec("MRSVehicleConsist.VHSC01W-NEW-RIGHT"), clr = rec("MRSVehicleConsist.VHSC01W-CLEAR-SCR");
    final Mem a9Data = rec("MRSVehicleConsist.VHTS1A9_DATA"), a9Crit = rec("MRSVehicleConsist.VHTS1A9_CRIT");
    final Mem temp = rec("MRSVehicleConsist.VHSC01W-TEMP-REC"), sc1Data = rec("MRSVehicleConsist.VHSC2A1_DATA");
    final Mem ts01w = rec("MRSVehicleConsist.VHTS01W_DATA"), sc1Crit = rec("MRSVehicleConsist.VHSC2A1_CRIT");
    final Mem iw = rec("MRSVehicleConsist.VHSC01IW"), data2 = rec("MRSVehicleConsist.VHXCONB_DATA2");
    final Mem scyCrit = rec("MRSVehicleConsist.VHSCY_CRIT");
    final Mem sc2Crit = rec("MRSVehicleConsist.VHSC2A2_CRIT"), sc2Data = rec("MRSVehicleConsist.VHSC2A2_DATA");
    final Mem rev = rec("MRSVehicleConsist.VHSC01W-REV-TRN"), pass = rec("MRSVehicleConsist.VHSC01IW-PASSVALUE");
    final Mem a2Crit = rec("MRSVehicleConsist.VHTS2A2_CRIT"), a2Data = rec("MRSVehicleConsist.VHTS2A2_DATA");
    final Mem a3Crit = rec("MRSVehicleConsist.VHTS2A3_CRIT"), a3Data = rec("MRSVehicleConsist.VHTS2A3_DATA");
    final Mem mt016 = rec("MRSVehicleConsist.VHMT016_DATA"), revc = rec("MRSCommonCode.VHXREVC_DATA");
    final Mem buttom = rec("MRSVehicleMenu.VH001IW-BUTTOM"), menuMsg = rec("MRSVehicleMenu.VH001IW-MESSAGE");
    final Mem ext = rec("MRSCommonCode.XXEXT_CALL_Level77Items");

    /** the buttons the rules enable and disable: split buttons 3..9 (index = car), Update */
    private final boolean[] splitEnabled = {true, true, true, true, true, true, true, true, true, true};
    private boolean updateEnabled = true;
    /** XXM0I message boxes opened (one per statement group that wrote XXMESSAGE.UMSGCODE) */
    private int notices;

    private static Mem rec(String q) {
        return ConsistLayouts.record(q);
    }

    public SplitRules(Calls calls, Clock clock, String group, String terminal) {
        this.calls = calls;
        this.clock = clock;
        this.access = new MenuAccess(group, terminal, false);
        connect();
    }

    /** the screen's connections: its boxes and the field events that do something */
    private void connect() {
        Screen s = screen;
        s.watch(list, msg, conbCrit, xxmsg, trig, w, newRight, clr, buttom, menuMsg);
        // the boxes, in the screen's connection order
        s.show("txtFooter", msg, "MSG");
        s.bind("txtConNo", w, "CON-NO");

        s.feed("txtDashNo", conbCrit, "DASH-NO");
        s.bind("txtDashNo", w, "DASH-NO");
        s.bind("txtLeftCon", w, "LEFT-CON-NO");
        s.bind("txtRightCon", w, "RIGHT-CON-NO");
        s.bind("txtSplitLocation", w, "SPLIT-LOC");
        for (int k : new int[]{1, 10, 9, 8, 7, 6, 5, 4, 3, 2}) s.bind("txtLeftCon" + k, list, "CAR-NO" + k);
        for (int k = 8; k >= 1; k--) {
            if (k == 4) s.show("txtRightCon4", newRight, "CAR-NO4");
            else s.bind("txtRightCon" + k, newRight, "CAR-NO" + k);
        }
        s.bind("txtTimeInService", list, "TIME-INSRV");
        s.bind("txtConNo", clr, "CON-NO");
        s.bind("txtDashNo", clr, "DASH-NO-STRING");
        s.bind("txtTimeInService", clr, "TIME-IN-SRV");
        s.bind("txtLeftCon", clr, "LEFT-CON-NO");
        s.bind("txtRightCon", clr, "RIGHT-CON-NO");
        s.bind("txtSplitLocation", clr, "SPLIT-LOC");
        s.bind("txtSplitTime", w, "TIME-CHK");
        s.bind("txtFooter", menuMsg, "ERROR-MESSAGE");
        // the field events (focus moves and group boxes enabled show nothing here)
        s.on(trig, "ENABLE-UPDATE", () -> updateEnabled = true);
        s.on(trig, "DISABLE-UPDATE", () -> updateEnabled = false);
        for (int k = 3; k <= 9; k++) {
            int car = k;
            s.on(trig, "ENABLE-SPLITBUTTON" + k, () -> splitEnabled[car] = true);
            s.on(trig, "DISABLE-SPLITBUTTON" + k, () -> splitEnabled[car] = false);
        }
        s.on(trig, "SPLIT-MSG", () -> s.run(this::split));
        s.on(trig, "RUN-RIGHT-CON", () -> s.run(this::rightCon));
        s.on(trig, "RUN-MV-RIGHT", () -> s.run(this::mvRight));
        s.on(xxmsg, "UMSGCODE", () -> notices++);
        s.on(buttom, "OPEN-SPLIT-CONSIST", () -> s.run(this::leftCon));
    }

    // ---- what the user does ----------------------------------------------------------------------------------------

    /** the window opens: REV-TIME, then BEGIN (REV-TIME's hasExecuted), then Update is disabled */
    public void open() {
        screen.run(this::revTime);
        screen.run(this::begin);
        updateEnabled = false;
    }

    /** a consist typed into the Consist No box */
    public void typeConsist(String consist) {
        screen.type("txtConNo", consist);
    }

    /** the Consist No box left: ORG-CON */
    public void leaveConsist() {
        screen.run(this::orgCon);
    }

    public void typeLeft(String consist) {
        screen.type("txtLeftCon", consist);
    }

    public void typeRight(String consist) {
        screen.type("txtRightCon", consist);
    }

    public void typeSplitTime(String time) {
        screen.type("txtSplitTime", time);
    }

    public void typeSplitLocation(String location) {
        screen.type("txtSplitLocation", location);
    }

    /** split button {@code car} (3..9): its car into VHSC01W-MSG.CAR-POS, then MV-RIGHT (nothing while it is disabled) */
    public void splitAt(int car) {
        if (car < 3 || car > 9 || !splitEnabled[car]) return;
        msg.set("CAR-POS", car);
        screen.run(this::mvRight);
    }

    /** Update: VH001IS-INIT-Y, then VH001IS-ACCE-SC (nothing while the button is disabled) */
    public void update() {
        if (!updateEnabled) return;
        screen.run(this::initY);
        screen.run(this::acceSc);
    }

    // ---- what the screen shows -----------------------------------------------------------------------------------------

    /** what a box shows, by its old widget name (blank for a box the screen does not have) */
    public String shown(String box) {
        return screen.shown(box);
    }

    /** how many times XXM0I (the program message box) was opened */
    public int notices() {
        return notices;
    }

    /** XXMESSAGE.UMSGCODE as it is now (what each XXM0I box shows) */
    public String messageCode() {
        return xxmsg.text("UMSGCODE");
    }

    /** XXMESSAGE.UMSGINS[1..3] */
    public List<String> messageInserts() {
        List<String> out = new ArrayList<>();
        for (int i = 1; i <= 3; i++) out.add(xxmsg.text("UMSGINS", i));
        return out;
    }

    // ---- the menu's access check ---------------------------------------------------------------------------------------

    /** VH001IS-INIT-Y: VH01A02, the screen parts the group may use */
    private void initY() {
        ext.set("UEXTNAM", "VH001I");
        ext.set("UAPPLNAM", "VH01A02");
        access.initY(calls);
        if (checkExt() && !(calls.urc() == 0 || calls.urc() == 4 || calls.urc() == 100)) programMessage();
    }

    /** VH001IS-ACCE-SC: OPEN-SPLIT-CONSIST (which runs LEFT-CON), unless the group may not use pbtSplitConsist */
    private void acceSc() {
        if (access.allowed("pbtSplitConsist")) {
            buttom.set("ENABLE-SPLIT-CONSIST", "Y");
            buttom.set("OPEN-SPLIT-CONSIST", "Y");
        } else {
            buttom.set("DISABLE-SPLIT-CONSIST", "Y");
            menuMsg.set("ERROR-MESSAGE", MenuAccess.NOT_AVAILABLE);   // VH001IS-MESSAGE
        }
    }

    // ---- opening and listing the consist -------------------------------------------------------------------------------

    /** VHSC01IS-REV-TIME */
    private void revTime() {
        Revenue.revTime(calls, clock, mt016, revc, reva, dates);
    }

    /** VHSC01IS-BEGIN: everything cleared */
    private void begin() {
        temp.clear();
        menuMsg.clear();
        w.set("TIME-CHK", " ");
        w.set("SPLIT-LOC", " ");
        w.set("CON-NO", " ");
        w.set("DASH-NO", 0);
        w.set("LEFT-CON-NO", " ");
        w.set("RIGHT-CON-NO", " ");
        clr.clear();
        newRight.clear();
        list.clear();
        msg.clear();
        say(" ");
        temp.set("LEFT-SAME-ORG", "N");
        temp.set("RIGHT-SAME-ORG", "N");
        temp.set("LEFT-RIGHT-NEW", "N");
        trig.set("DISABLE-LEFTCON", "Y");
        trig.set("DISABLE-RIGHTCON", "Y");
        trig.set("DISABLE-SPLITCRIT", "Y");
    }

    /** VHSC01IS-ORG-CON: the consist typed is looked up (VHXCONB) and listed when it can be split */
    private void orgCon() {
        temp.clear();
        w.set("TIME-CHK", " ");
        w.set("SPLIT-LOC", " ");
        w.set("DASH-NO", 0);
        w.set("LEFT-CON-NO", " ");
        w.set("RIGHT-CON-NO", " ");
        trig.set("CLICK-COUNT", 0);
        clr.clear();
        newRight.clear();
        list.clear();
        temp.set("LEFT-SAME-ORG", "N");
        temp.set("RIGHT-SAME-ORG", "N");
        temp.set("LEFT-RIGHT-NEW", "N");
        say(" ");
        w.set("FOUND-DATA", "N");
        if (Mem.eq(w.at("CON-NO"), " ")) {
            say("Please enter a consist no to be split");
            disableCriteria();
            return;
        }
        clr.at("CON-NO").set(w.at("CON-NO"));
        conbCrit.at("CON-NO").set(w.at("CON-NO"));
        conbCrit.at("DASH-NO").set(w.at("DASH-NO"));
        conbCrit.set("USE-DASH-NO", "N");
        getCons();
        if (Mem.eq(conbData.at("DASH-NO", 1), 8224)) {                 // a blank SMALLINT
            clr.set("DASH-NO-NUM", 0);
            w.set("DASH-NO", 0);
        } else {
            clr.at("DASH-NO-NUM").set(conbData.at("DASH-NO", 1));
            w.at("DASH-NO").set(conbData.at("DASH-NO", 1));
        }
        boolean inService = Mem.eq(conbData.at("CON-STAT", 1), "SRV") || Mem.eq(conbData.at("CON-STAT", 1), "CAR");
        if (!(found() && inService) && found()) {
            say("This Consist No has an Incident against it. Split cannot be done");
            disableCriteria();
            w.set("FOUND-DATA", "B");
        }
        if (found() && Mem.compare(conbData.at("CON-SIZE", 1), 4) < 0) {
            moveCons();
            say("The entered Consist No has less than 4 cars in it. Split cannot be done");
            disableCriteria();
            w.set("FOUND-DATA", "B");
        }
        if (found()) {
            trig.set("ENABLE-SPLITCRIT", "Y");
            trig.set("ENABLE-LEFTCON", "Y");
            trig.set("ENABLE-RIGHTCON", "Y");
            moveCons();
            trig.set("LEFTCON-SETFOCUS", "Y");
        }
        if (Mem.eq(w.at("FOUND-DATA"), "N")) {
            say("The entered Consist No is currently Not In Service.");
            disableCriteria();
        }
    }

    private boolean found() {
        return Mem.eq(w.at("FOUND-DATA"), "Y");
    }

    /** DISABLE-SPLITCRIT, -LEFTCON, -RIGHTCON */
    private void disableCriteria() {
        trig.set("DISABLE-SPLITCRIT", "Y");
        trig.set("DISABLE-LEFTCON", "Y");
        trig.set("DISABLE-RIGHTCON", "Y");
    }

    /** VHSC01IS-GET-CONS: VHXCONB for VHXCONB_CRIT.CON-NO (FOUND-DATA Y when found), then VHTS1A9 (its highest dash) */
    private void getCons() {
        ext.set("UEXTNAM", "VHTS01I");
        ext.set("UAPPLNAM", "VHXCONB");
        conbData.clear();
        calls.call("VHXCONB", conbCrit, conbData);
        if (checkExt()) {
            if (calls.done()) w.set("FOUND-DATA", "Y");
            else ts01w.set("FOUND-CON", "N");
        }
        ext.set("UEXTNAM", "VHTS01I");
        ext.set("UAPPLNAM", "VHTS1A9");
        a9Data.clear();
        dates.set("VAGen_FUNCTION", "YMD");
        dates.at("DATE-MM-DD-YYYY").set(reva.at("REVENUE-DATE"));
        Dates.convert(dates);
        a9Crit.at("DATE-INSRV-REV").set(dates.at("DATE-YYYY-MM-DD"));
        a9Crit.at("CON-NO").set(conbCrit.at("CON-NO"));
        calls.call("VHTS1A9", a9Crit, a9Data);
        checkExt();
    }

    /** VHSC01IS-ORIENT: VHTS2A3, the left / right orientation codes of the consist's cars */
    private void orient() {
        ext.set("UEXTNAM", "VHTS01I");
        ext.set("UAPPLNAM", "VHTS2A3");
        a3Data.clear();
        a3Crit.at("CON-SIZE").set(conbData.at("CON-SIZE", 1));
        for (int k = 1; k <= 10; k++) a3Crit.at("CAR-NO-" + k).set(conbData.at("CAR-NO", k));
        calls.call("VHTS2A3", a3Crit, a3Data);
        if (checkExt() && !calls.done()) xxmsg.set("UMSGCODE", calls.msgCode());
    }

    /** VHSC01IS-MOVE-CONS: the consist found (VHXCONB's first row) listed, its cars kept in VHXCONB_DATA2; split buttons 3..9 */
    private void moveCons() {
        orient();
        if (found()) {
            for (String f : List.of("CON-NO", "DASH-NO", "DATE-INSRV-REV", "DATE-INSRV", "CON-STAT", "TIME-INSRV")) list.at(f).set(conbData.at(f, 1));
            clr.at("TIME-IN-SRV").set(conbData.at("TIME-INSRV", 1));
            for (String f : List.of("TIME-INSRV-ICS", "CON-SIZE", "ORIGIN-LOC", "ORIGIN-LOC-SWAP", "OUTSRV-LOC", "CON-NO-SPLIT", "DASH-NO-SPLIT")) {
                list.at(f).set(conbData.at(f, 1));
            }
            list.at("RUN-TIME-SPLIT-HRS").set(conbData.at("RUN-TIME-SPLIT-MIN", 1));      // (sic)
            for (int k = 1; k <= 10; k++) {
                list.at("CAR-NO-" + k).set(conbData.at("CAR-NO", k));
                list.at("CAR-ORDER" + k).set(conbData.at("CAR-ORDER", k));
                list.at("CAR-ORIENT" + k).set(conbData.at("CAR-ORIENTATION", k));
                list.set("CAR-LEFT-ORIENT-" + k, " ");
                list.set("CAR-RIGHT-ORIENT-" + k, " ");
                if (Mem.eq(list.at("CAR-ORIENT" + k), a3Data.at("LFT-ORIENTATION-CD", k))) {
                    list.at("CAR-LEFT-ORIENT-" + k).set(list.at("CAR-ORIENT" + k));
                } else {
                    Mem.Ref orient = list.at("CAR-ORIENT" + (k == 10 ? 1 : k));               // car 10: car 1's (sic)
                    if (Mem.eq(orient, a3Data.at("RGT-ORIENTATION-CD", k))) list.at("CAR-RIGHT-ORIENT-" + k).set(orient);
                }
            }
            data2.clear();
            ts01w.set("IND", 1);
            temp.at("CON-SIZE").set(conbData.at("CON-SIZE", 1));
            while (Mem.compare(ts01w.at("IND"), 10) <= 0) {
                int i = ts01w.num("IND").intValue();
                data2.at("CAR-NO", i).set(conbData.at("CAR-NO", i));
                data2.at("CAR-ORDER", i).set(conbData.at("CAR-ORDER", i));
                data2.at("CAR-ORIENTATION", i).set(conbData.at("CAR-ORIENTATION", i));
                temp.at("ORG-CAR-NO", i).set(conbData.at("CAR-NO", i));
                temp.at("ORG-CAR-ORDER", i).set(conbData.at("CAR-ORDER", i));
                temp.at("ORG-CAR-ORIENTATION", i).set(conbData.at("CAR-ORIENTATION", i));
                ts01w.set("IND", ts01w.num("IND").add(ONE));
            }
        }
        for (int k = 3; k <= 9; k++) trig.set((Mem.eq(conbData.at("CAR-NO", k), " ") ? "DISABLE" : "ENABLE") + "-SPLITBUTTON" + k, "Y");
    }

    // ---- choosing the split car ------------------------------------------------------------------------------------------

    /** VHSC01IS-MV-RIGHT: the split button; the first click checks the two cars either side (VHSC2A1), a second puts the cars back */
    private void mvRight() {
        say(" ");
        if (Mem.eq(w.at("LEFT-CON-NO"), " ") || Mem.eq(w.at("RIGHT-CON-NO"), " ")) {
            say("Left consist no or Right consist no cannot be blank");
            return;
        }
        say(" ");
        w.set("VALID-FIRST-CAR", "N");
        revTrn1();
        if (Mem.eq(trig.at("CLICK-COUNT"), 0)) {
            ext.set("UEXTNAM", "VHSC01I");
            ext.set("UAPPLNAM", "VHSC2A1");
            msg.set("CAR-POS-1", msg.num("CAR-POS").subtract(ONE));
            sc1Crit.at("CAR-NO-L").set(data2.at("CAR-NO", msg.num("CAR-POS-1").intValue()));
            sc1Crit.at("CAR-NO-R").set(data2.at("CAR-NO", msg.num("CAR-POS").intValue()));
            pass.at("RIGHT-CAR-POS").set(msg.at("CAR-POS"));
            calls.call("VHSC2A1", sc1Crit, sc1Data);
            if (checkExt()) {
                if (calls.done()) mvRightx();
                else programMessage();
            }
        } else if (Mem.eq(trig.at("CLICK-COUNT"), 1)) {
            mvLeftx();
            trig.set("CLICK-COUNT", 0);
        }
    }

    /** VHSC01IS-REV-TRN1: VHSC2A2 for the left consist, then for the right: whether each is reversed */
    private void revTrn1() {
        sc2Data.clear();
        sc2Crit.clear();
        ext.set("UEXTNAM", "VHSC01I");
        ext.set("UAPPLNAM", "VHSC2A2");
        sc2Crit.at("CON-NO-FROM").set(w.at("CON-NO"));
        sc2Crit.at("CON-NO-TO").set(w.at("LEFT-CON-NO"));
        sc2Crit.at("ORIGIN-LOC-SWAP").set(conbData.at("ORIGIN-LOC-SWAP", 1));
        calls.call("VHSC2A2", sc2Crit, sc2Data);
        if (checkExt()) {
            if (calls.done()) {
                sc2Data.set("REVERSE-IND-LEFT", Mem.eq(sc2Data.at("REVERSE-IND"), "Y") ? "Y" : " ");
            } else {
                sc2Data.set("REVERSE-IND-LEFT", " ");
                sc2Data.set("REVERSE-IND", " ");
            }
        }
        ext.set("UEXTNAM", "VHSC01I");
        ext.set("UAPPLNAM", "VHSC2A2");
        sc2Crit.at("CON-NO-FROM").set(w.at("CON-NO"));
        sc2Crit.at("CON-NO-TO").set(w.at("RIGHT-CON-NO"));
        sc2Crit.at("ORIGIN-LOC-SWAP").set(conbData.at("ORIGIN-LOC-SWAP", 1));
        calls.call("VHSC2A2", sc2Crit, sc2Data);
        if (checkExt()) {
            if (calls.done()) {
                sc2Data.set("REVERSE-IND-RIGHT", Mem.eq(sc2Data.at("REVERSE-IND"), "Y") ? "Y" : " ");
            } else {
                sc2Data.set("REVERSE-IND", " ");
                sc2Data.set("REVERSE-IND-RIGHT", " ");
            }
        }
    }

    /**
     * VHSC01IS-MV-RIGHTX: the two cars either side of the split must be a pair that can part (C1 / C2, D1 / D1, L1 / L1)
     * and the right half at least 2 cars; the right half moves to VHSC01W-NEW-RIGHT and the left list keeps the rest
     */
    private void mvRightx() {
        String left = sc1Data.text("CAR-TYPE", 1), right = sc1Data.text("CAR-TYPE", 2);
        boolean cabs = (right.equals("C1") || right.equals("C2")) && (left.equals("C1") || left.equals("C2"));
        if (cabs || right.equals("D1") && left.equals("D1") || right.equals("L1") && left.equals("L1")) {
            w.set("VALID-FIRST-CAR", "Y");
        } else {
            say("Split can occur between C1 or C2 Cars only");
            trig.set("CLICK-COUNT", 0);
            return;
        }
        msg.set("NEW-CON-SIZE", list.num("CON-SIZE").subtract(msg.num("CAR-POS-1")));
        if (Mem.compare(msg.at("NEW-CON-SIZE"), 2) < 0) {
            say("Consist is not at least 2 cars long");
            w.set("VALID-FIRST-CAR", "N");
            trig.set("CLICK-COUNT", 0);
        }
        if (Mem.eq(w.at("VALID-FIRST-CAR"), "Y")) {
            trig.set("CLICK-COUNT", 1);
            w.at("RIGHT-CON-SIZE").set(msg.at("NEW-CON-SIZE"));
            w.set("LEFT-CON-SIZE", list.num("CON-SIZE").subtract(w.num("RIGHT-CON-SIZE")));
            ts01w.at("IND").set(msg.at("CAR-POS"));
            for (int k = 1; k <= 8; k++) {
                if (k >= 3 && Mem.compare(ts01w.at("IND"), 10) > 0) continue;
                int i = ts01w.num("IND").intValue(), at = pass.num("RIGHT-CAR-POS").intValue();
                newRight.at("CAR-NO-" + k).set(data2.at("CAR-NO", i));
                newRight.set("CAR-ORDER" + k, k);
                newRight.at("CAR-ORIENT" + k).set(data2.at("CAR-ORIENTATION", i));
                marks(newRight, k, at);
                if (k == 8) break;                                            // no step after the eighth car
                ts01w.set("IND", ts01w.num("IND").add(ONE));
                pass.set("RIGHT-CAR-POS", pass.num("RIGHT-CAR-POS").add(ONE));
            }
            int pos = msg.num("CAR-POS").intValue();
            if (pos >= 3 && pos <= 9) {
                for (int k = pos; k <= 10; k++) list.set("CAR-NO" + k, "    ");
                for (int k = pos + 1; k <= 9; k++) trig.set("DISABLE-SPLITBUTTON" + k, "Y");
            }
            trig.set("ENABLE-UPDATE", "Y");
        }
        revTrn2();
    }

    /** a car's left / right mark: its orientation when it is the left (or else the right) code of VHTS2A3's row {@code row} */
    private void marks(Mem half, int k, int row) {
        half.set("CAR-LEFT-ORIENT-" + k, " ");
        half.set("CAR-RIGHT-ORIENT-" + k, " ");
        Mem.Ref orient = half.at("CAR-ORIENT" + k);
        if (Mem.eq(orient, a3Data.at("LFT-ORIENTATION-CD", row))) half.at("CAR-LEFT-ORIENT-" + k).set(orient);
        else if (Mem.eq(orient, a3Data.at("RGT-ORIENTATION-CD", row))) half.at("CAR-RIGHT-ORIENT-" + k).set(orient);
    }

    /** VHSC01IS-MV-LEFTX: the cars after the left half put back in the list (a second click on a split button) */
    private void mvLeftx() {
        ts01w.set("IND", w.num("LEFT-CON-SIZE").add(ONE));
        int turns = 0;
        while (Mem.compare(ts01w.at("IND"), list.at("CON-SIZE")) <= 0) {
            if (++turns > ENDLESS) throw endless();
            int i = ts01w.num("IND").intValue();
            if (i >= 3 && i <= 10) {
                list.at("CAR-NO-" + i).set(data2.at("CAR-NO", i));
                list.set("CAR-ORDER" + i, i);
                list.at("CAR-ORIENT" + i).set(data2.at("CAR-ORIENTATION", i));
                marks(list, i, i);
                if (i <= 8) trig.set((Mem.eq(ts01w.at("IND"), list.at("CON-SIZE")) ? "DISABLE" : "ENABLE") + "-SPLITBUTTON" + (i + 1), "Y");
            }
            ts01w.set("IND", ts01w.num("IND").add(ONE));
        }
        newRight.clear();
        trig.set("CLICK-COUNT", 0);
        trig.set("DISABLE-UPDATE", "Y");
        trig.set("ENABLE-LEFTCON", "Y");
        trig.set("ENABLE-RIGHTCON", "Y");
    }

    // ---- reversing the halves --------------------------------------------------------------------------------------------

    /** VHSC01IS-REV-TRN2: the right half (2..8 cars) reversed when VHSC2A2 said so for the right consist; then REV-TRN3 */
    private void revTrn2() {
        if (Mem.eq(sc2Data.at("REVERSE-IND-RIGHT"), "Y")) {
            pass.at("CON-SIZE").set(w.at("RIGHT-CON-SIZE"));
            int n = size(w.at("RIGHT-CON-SIZE"));
            if (n >= 2 && n <= 8) reverse(newRight, n, true);
        }
        revTrn3();
    }

    /** VHSC01IS-REV-TRN3: the left half (2..10 cars) reversed when VHSC2A2 said so for the left consist */
    private void revTrn3() {
        if (Mem.eq(sc2Data.at("REVERSE-IND-LEFT"), "Y")) {
            pass.at("CON-SIZE").set(w.at("LEFT-CON-SIZE"));
            int n = size(w.at("LEFT-CON-SIZE"));
            if (n >= 2 && n <= 10) reverse(list, n, false);
        }
    }

    /** a half's size as the size blocks compare it (0 when it is not a whole number of cars) */
    private static int size(Mem.Ref v) {
        BigDecimal n = v.num();
        return n.stripTrailingZeros().scale() <= 0 && n.abs().compareTo(BigDecimal.valueOf(100)) < 0 ? n.intValue() : 0;
    }

    /**
     * the cars of a half in the other order, each turned round: the cars as they were are kept in VHSC01W-REV-TRN, then
     * position p gets car n + 1 - p, from the last position to the first; an odd half of up to 7 cars keeps its middle
     * car, turned last; a 9-car left half turns car 5 like the others, then again (see the class notes)
     */
    private void reverse(Mem half, int n, boolean right) {
        for (int k = 1; k <= n; k++) {
            rev.at("CAR-NO" + k).set(half.at("CAR-NO-" + k));
            rev.at("CAR-ORIENT" + k).set(half.at("CAR-ORIENT" + k));
            rev.at("CAR-ORDER" + k).set(half.at("CAR-ORDER" + k));
        }
        int middle = n % 2 == 1 && n < 9 ? (n + 1) / 2 : 0;
        for (int p = n; p >= 1; p--) if (p != middle) turnAt(half, n, p, right, false);
        if (middle > 0) turnAt(half, n, middle, right, true);
        if (!right && n == 9) {
            a2Crit.at("CAR-NO").set(half.at("CAR-NO5"));                    // the box: left mark and three characters of the car
            pass.at("CAR-ORIENT").set(rev.at("CAR-ORIENT5"));
            revTrn4();
            takeTurn(half, 5, 5);
        }
    }

    /** one position of REV-TRN2 / -TRN3: car n + 1 - p moved to p (the middle car stays) and turned round */
    private void turnAt(Mem half, int n, int p, boolean right, boolean middle) {
        int q = n + 1 - p;
        if (!middle) {
            half.at("CAR-NO-" + p).set(rev.at("CAR-NO" + q));
            if (right) half.at("CAR-ORIENT" + p).set(rev.at("CAR-ORIENT" + q));
            pass.at("CAR-NO").set(half.at("CAR-NO-" + p));
            pass.at("CAR-ORDER").set(half.at("CAR-ORDER" + p));
        }
        a2Crit.at("CAR-NO").set(half.at("CAR-NO-" + p));
        pass.at("CAR-ORIENT").set(right ? half.at("CAR-ORIENT" + p) : rev.at("CAR-ORIENT" + q));
        revTrn4();
        takeTurn(half, p, !right && n == 5 && middle ? 1 : p);              // 5-car left half: the middle car's marks go to car 1
    }

    /** the turned orientation back into car p, its marks into car {@code markedCar} */
    private void takeTurn(Mem half, int p, int markedCar) {
        half.at("CAR-ORIENT" + p).set(pass.at("CAR-ORIENT"));
        half.at("CAR-RIGHT-ORIENT-" + markedCar).set(pass.at("RIGHT-ORIENTATION"));
        half.at("CAR-LEFT-ORIENT-" + markedCar).set(pass.at("LEFT-ORIENTATION"));
    }

    /** VHSC01US-REV-TRN4: VHTS2A2 (the car's type), then REV-TRN5 turns the car round */
    private void revTrn4() {
        ext.set("UEXTNAM", "VHTS01I");
        ext.set("UAPPLNAM", "VHTS2A2");
        a2Data.clear();
        calls.call("VHTS2A2", a2Crit, a2Data);
        if (checkExt() && calls.done()) Revenue.turn(pass, a2Data);    // VHSC01IS-REV-TRN5
    }

    // ---- Update: the new consists checked, then the split ---------------------------------------------------------------

    /** VHSC01IS-LEFT-CON: the left consist must exist (VHSCY) and, unless it is the consist split, not be in service */
    private void leftCon() {
        say(" ");
        w.set("LEFT-CON-OK", "N");
        if (Mem.eq(w.at("LEFT-CON-NO"), " ")) {
            say("Left Consist No cannot be blank");
            trig.set("DISABLE-DISPCONSIST", "Y");
            trig.set("LEFTCON-SETFOCUS", "Y");
            return;
        }
        scyCrit.at("CON-NO").set(w.at("LEFT-CON-NO"));
        calls.call("VHSCY", scyCrit);
        if (calls.programs.rowCount() != 1) {
            if (calls.urc() == 100) {
                say("Entered Left Consist No does not exist in the database.");
                trig.set("LEFTCON-SETFOCUS", "Y");
            } else {
                programMessage();
            }
            return;
        }
        trig.set("ENABLE-DISPCONSIST", "Y");
        if (!Mem.eq(w.at("LEFT-CON-NO"), w.at("CON-NO"))) {
            w.set("FOUND-DATA", "N");
            conbCrit.at("CON-NO").set(w.at("LEFT-CON-NO"));
            conbCrit.set("USE-DASH-NO", "N");
            getCons();
            if (found()) {
                say("You entered a Left Consist No that is Already in Service");
                trig.set("LEFTCON-SETFOCUS", "Y");
            } else {
                w.set("LEFT-CON-OK", "Y");
                w.set("LEFT-DASH-NO", a9Data.num("MAX-DASH-NO").add(ONE));
            }
        } else {
            w.set("LEFT-CON-OK", "Y");
            w.set("LEFT-DASH-NO", w.num("DASH-NO").add(ONE));
        }
        if (Mem.eq(w.at("LEFT-CON-OK"), "Y")) trig.set("RUN-RIGHT-CON", "Y");
    }

    /** VHSC01IS-RIGHT-CON: the right consist checked as the left one was; which of the two is the consist split */
    private void rightCon() {
        w.set("FOUND-DATA", "N");
        if (Mem.eq(w.at("RIGHT-CON-NO"), " ")) {
            say("Right consist cannot be blank");
            trig.set("DISABLE-DISPCONSIST", "Y");
            trig.set("RIGHTCON-SETFOCUS", "Y");
            return;
        }
        if (Mem.eq(w.at("RIGHT-CON-NO"), w.at("LEFT-CON-NO"))) {
            say("Left and Right consist cannot have the same values");
            trig.set("DISABLE-DISPCONSIST", "Y");
            trig.set("LEFTCON-SETFOCUS", "Y");
            return;
        }
        scyCrit.at("CON-NO").set(w.at("RIGHT-CON-NO"));
        calls.call("VHSCY", scyCrit);
        if (calls.programs.rowCount() != 1) {
            if (calls.urc() == 100) {
                say("Entered Right Consist No does not exist in the database.");
                trig.set("RIGHTCON-SETFOCUS", "Y");
            } else {
                programMessage();
            }
            return;
        }
        if (!Mem.eq(w.at("RIGHT-CON-NO"), w.at("CON-NO"))) {
            w.set("FOUND-DATA", "N");
            conbCrit.at("CON-NO").set(w.at("RIGHT-CON-NO"));
            conbCrit.set("USE-DASH-NO", "N");
            getCons();
            if (Mem.eq(w.at("FOUND-DATA"), "N") && Mem.eq(w.at("LEFT-CON-OK"), "Y")) {
                w.set("RIGHT-DASH-NO", a9Data.num("MAX-DASH-NO").add(ONE));
                trig.set("ENABLE-DISPCONSIST", "Y");
            } else if (found()) {
                say("You entered a Right Consist No that is Already in Service");
                trig.set("DISABLE-DISPCONSIST", "Y");
                return;
            }
        } else {
            w.set("RIGHT-DASH-NO", w.num("DASH-NO").add(ONE));
        }
        boolean leftIsOld = Mem.eq(w.at("LEFT-CON-NO"), w.at("CON-NO")), rightIsOld = Mem.eq(w.at("RIGHT-CON-NO"), w.at("CON-NO"));
        if (!leftIsOld && !rightIsOld) sameAsOriginal("Y", "N", "N");
        else if (leftIsOld && !rightIsOld) sameAsOriginal("N", "Y", "N");
        else if (!leftIsOld) sameAsOriginal("N", "N", "Y");
        trig.set("SPLIT-MSG", "Y");
    }

    /** VHSC01W-TEMP-REC's LEFT-RIGHT-NEW, LEFT-SAME-ORG and RIGHT-SAME-ORG */
    private void sameAsOriginal(String bothNew, String leftSame, String rightSame) {
        temp.set("LEFT-RIGHT-NEW", bothNew);
        temp.set("LEFT-SAME-ORG", leftSame);
        temp.set("RIGHT-SAME-ORG", rightSame);
    }

    /** VHSC01IS-SPLIT: the split time and location checked, then DBPROCESS and CLR-AFTDB */
    private void split() {
        say(" ");
        dates.set("VAGen_FUNCTION", "MDY");
        dates.at("DATE-YYYY-MM-DD").set(list.at("DATE-INSRV"));
        Dates.convert(dates);
        iw.at("TEMP-DATE").set(dates.at("DATE-MM-DD-YYYY"));
        iw.set("SYSTEM-DATE", Egl.formattedDate(LocalDateTime.now(clock)));
        trig.set("RUN-SPLIT-2", "N");
        if (Mem.eq(w.at("TIME-CHK"), " ")) {
            say("Split Time field cannot be blank");
            trig.set("SPLITTIME-SETFOCUS", "Y");
        } else if (!Dates.numeric(w.text("TIME-CHK-HR")) || !Dates.numeric(w.text("TIME-CHK-MIN"))) {
            say("Split Time not numeric");
            trig.set("SPLITTIME-SETFOCUS", "Y");
        } else if (Mem.compare(w.at("TIME-CHK-HR-NUM"), 23) > 0 || Mem.compare(w.at("TIME-CHK-MIN-NUM"), 59) > 0) {
            say("Invalid Time entered");
            trig.set("TIME-ERROR", "Y");
        } else if (Mem.eq(w.at("SPLIT-LOC"), " ")) {
            say("Split Location field cannot be blank");
            trig.set("SPLITLOC-SETFOCUS", "Y");
        } else {
            trig.set("RUN-SPLIT-2", "Y");
            w.at("SPLIT-TIME-HH").set(w.at("TIME-CHK-HR-NUM"));
            w.at("SPLIT-TIME-MM").set(w.at("TIME-CHK-MIN-NUM"));
            w.set("SPLIT-TIME-DOT1", ":");
            w.set("SPLIT-TIME-REST", ":00");
        }
        if (!Mem.eq(trig.at("RUN-SPLIT-2"), "Y")) return;
        boolean today = Mem.eq(iw.at("TEMP-DATE-YEAR"), iw.at("SYSTEM-DATE-YEAR")) && Mem.eq(iw.at("TEMP-DATE-MON"), iw.at("SYSTEM-DATE-MON"))
                && Mem.eq(iw.at("TEMP-DATE-DAY"), iw.at("SYSTEM-DATE-DAY"));
        if (today) {
            String early = null;
            if (Mem.compare(w.at("SPLIT-TIME-HH"), list.at("TIME-INSRV-HH")) < 0) {
                early = "Split time hours is less than the time in service";
            } else if (Mem.eq(w.at("SPLIT-TIME-HH"), list.at("TIME-INSRV-HH")) && Mem.compare(w.at("SPLIT-TIME-MM"), list.at("TIME-INSRV-MM")) < 0) {
                early = "Split time minutes is less than the time in service";
            }
            if (early != null) {
                say(early);
                trig.set("SPLITTIME-SETFOCUS", "Y");
                trig.set("RUN-SPLIT-2", "N");
                return;
            }
        }
        dbProcess();
        clrAftdb();
    }

    /** VHSC01IS-DBPROCESS: the split record built (MOVE-VAL, LEFT-VAL, RIGHT-VAL) and VHSCX splits the consist */
    private void dbProcess() {
        dates.at("DATE-MM-DD-YYYY").set(reva.at("REVENUE-DATE"));
        dates.set("VAGen_FUNCTION", "YMD");
        Dates.convert(dates);
        ts01w.at("REVENUE-DATE-DB2").set(dates.at("DATE-YYYY-MM-DD"));
        moveVal();
        leftVal();
        rightVal();
        ext.set("UEXTNAM", "VHSC01I");
        ext.set("UAPPLNAM", "VHSCX");
        calls.call("VHSCX", temp);
        if (!checkExt()) return;
        if (calls.done() && Mem.eq(temp.at("DBPROCESS-IND"), "Y")) {
            msg.set("MSG-1", "Consist ");
            msg.at("MSG-2").set(temp.at("CON-NO"));
            msg.set("MSG-3", "-");
            msg.at("MSG-4").set(temp.at("DASH-NO"));
            msg.set("MSG-5", " has been successfully split into consist ");
            msg.at("MSG-6").set(temp.at("LEFT-CON-NO"));
            msg.set("MSG-7", "-");
            msg.at("MSG-8").set(temp.at("LEFT-DASH-NO"));
            msg.set("MSG-9", " and consist ");
            msg.at("MSG-10").set(temp.at("RIGHT-CON-NO"));
            msg.set("MSG-11", "-");
            msg.at("MSG-12").set(temp.at("RIGHT-DASH-NO"));
        } else {
            chkError();
        }
        trig.set("DISABLE-UPDATE", "Y");
    }

    /** VHSC01IS-MOVE-VAL: the consist split and the two new ones into VHSC01W-TEMP-REC */
    private void moveVal() {
        temp.at("CON-NO").set(w.at("CON-NO"));
        temp.at("DASH-NO").set(w.at("DASH-NO"));
        temp.at("CON-SIZE").set(list.at("CON-SIZE"));
        temp.at("REV-TRAIN-PLAN").set(sc2Crit.at("REV-TRAIN-PLAN"));
        temp.at("RIGHT-CON-NO").set(w.at("RIGHT-CON-NO"));
        temp.at("RIGHT-DASH-NO").set(w.at("RIGHT-DASH-NO"));
        temp.at("RIGHT-CON-SIZE").set(w.at("RIGHT-CON-SIZE"));
        temp.at("LEFT-CON-NO").set(w.at("LEFT-CON-NO"));
        temp.at("LEFT-DASH-NO").set(w.at("LEFT-DASH-NO"));
        temp.at("LEFT-CON-SIZE").set(w.at("LEFT-CON-SIZE"));
        temp.at("TIME-OUTSRV").set(w.at("SPLIT-TIME"));
        temp.at("DATE-INSRV-REV").set(list.at("DATE-INSRV-REV"));
        temp.at("DATE-INSRV").set(list.at("DATE-INSRV"));
        temp.at("TIME-INSRV").set(list.at("TIME-INSRV"));
        temp.at("OUTSRV-LOC").set(w.at("SPLIT-LOC"));
        temp.at("ORIGIN-LOC").set(list.at("ORIGIN-LOC"));
        temp.at("ORIGIN-LOC-SWAP").set(list.at("ORIGIN-LOC-SWAP"));
        temp.at("TIME-INSRV-ICS").set(list.at("TIME-INSRV-ICS"));
        temp.at("TERM-LAST-UPD").set(w.at("TERM-LAST-UPD"));
        temp.set("ORG-CON-STAT", "OUT");
        temp.set("RUN-TIME-HRS", 0);
        temp.set("RUN-TIME-MIN", 0);
        temp.at("CON-NO-SPLIT").set(w.at("CON-NO"));
        temp.at("DASH-NO-SPLIT").set(w.at("DASH-NO"));
        temp.set("RUN-TIME-SPLIT-HRS", 0);
        temp.set("RUN-TIME-SPLIT-MIN", 0);
    }

    /** VHSC01IS-LEFT-VAL: the left half's cars into TEMP-REC; the consist is CAR when VHCI01B says a car is NO GO */
    private void leftVal() {
        halfVal(list, "LEFT");
    }

    /** VHSC01IS-RIGHT-VAL: the same for the right half (VHSC01W-NEW-RIGHT) */
    private void rightVal() {
        halfVal(newRight, "RIGHT");
    }

    /** LEFT-VAL / RIGHT-VAL (the same statements on the two halves) */
    private void halfVal(Mem half, String side) {
        trig.set("LOOP-INDEX", 1);
        temp.set(side + "-CON-STAT", "SRV");
        int turns = 0;
        while (Mem.compare(trig.at("LOOP-INDEX"), temp.at(side + "-CON-SIZE")) <= 0) {
            boolean srv = Mem.eq(temp.at(side + "-CON-STAT"), "SRV");
            if (++turns > ENDLESS || turns > 100 && !srv) throw endless();
            int i = trig.num("LOOP-INDEX").intValue();
            if (i >= 1 && i <= 10) {
                temp.at(side + "-CAR-NO", i).set(half.at("CAR-NO-" + i));
                temp.at(side + "-CAR-ORIENTATION", i).set(half.at("CAR-ORIENT" + i));
                temp.at(side + "-CAR-ORDER", i).set(half.at("CAR-ORDER" + i));
            }
            if (srv) {
                ci01b.at("CAR-NO").set(temp.at(side + "-CAR-NO", i));
                calls.call("VHCI01B", ci01b);
                if (calls.done() && Mem.eq(ci01b.at("VEH-STAT"), "NO GO")) temp.set(side + "-CON-STAT", "CAR");
            }
            trig.set("LOOP-INDEX", trig.num("LOOP-INDEX").add(ONE));
        }
    }

    private static IllegalStateException endless() {
        return new IllegalStateException("the screen logic did not finish (loop)");
    }

    /** VHSC01IS-CHK-ERROR: why VHSCX did not split */
    private void chkError() {
        String why = switch (temp.text("EXACT-ERROR")) {
            case "CHG-ORGCONSTAT" -> "Original Consist Status has changed. Requested changes not made.";
            case "CHG-ORGCONSIZE" -> "Original Consist Size has changed. Requested changes not made.";
            case "CHG-ORGCARORDER" -> "Car Order in Original Consist has changed. Requested changes not made.";
            case "CHG-CARONCON" -> "Cars in the Original Consist have changed. Requested changes not made.";
            case "CHG-LEFTCONSTAT" -> "Left Consist Status has changed. Requested changes not made.";
            case "CHG-RIGHTCONSTAT" -> "Right Consist Status has changed. Requested changes not made.";
            case "DB-ERROR" -> "Database error. Requested changes not made.";
            default -> null;
        };
        if (why != null) {
            say(why);
        } else if (!(calls.urc() == 0 || calls.urc() == 4 || calls.urc() == 100)) {
            say("Consist Split Unsuccessful. Requested changes not made.");
            programMessage();
        }
    }

    /** VHSC01IS-CLR-AFTDB: the screen cleared after Update */
    private void clrAftdb() {
        temp.clear();
        w.set("TIME-CHK", " ");
        w.set("SPLIT-LOC", " ");
        w.set("CON-NO", " ");
        w.set("DASH-NO", 0);
        w.set("LEFT-CON-NO", " ");
        w.set("RIGHT-CON-NO", " ");
        clr.clear();
        newRight.clear();
        list.clear();
        temp.set("LEFT-SAME-ORG", "N");
        temp.set("RIGHT-SAME-ORG", "N");
        temp.set("LEFT-RIGHT-NEW", "N");
        trig.set("DISABLE-LEFTCON", "Y");
        trig.set("DISABLE-RIGHTCON", "Y");
        trig.set("DISABLE-SPLITCRIT", "Y");
        trig.set("CON-SETFOCUS", "Y");
    }

    // ---- shared steps ----------------------------------------------------------------------------------------------------

    private void say(String text) {
        msg.set("MSG", text);
    }

    /** MRSCommonCode.XXA0IS-CHECK_EXT: true when the last call went through; otherwise XXMESSAGE says EXT CALL ERROR */
    private boolean checkExt() {
        if (calls.wentThrough()) {
            ext.set("URC", 0);
            return true;
        }
        ext.set("URC", 99);
        xxmsg.set("UMSGCODE", "EXT CALL ERROR");
        xxmsg.at("UMSGINS", 1).set(ext.at("UEXTNAM"));
        xxmsg.at("UMSGINS", 2).set(ext.at("UAPPLNAM"));
        xxmsg.set("UMSGINS", calls.errorCode(), 3);
        return false;
    }

    /** XDCONTROL's message (UMSGCODE, UMSGINS[1..3]) into XXMESSAGE */
    private void programMessage() {
        xxmsg.set("UMSGCODE", calls.msgCode());
        for (int i = 1; i <= 3; i++) xxmsg.set("UMSGINS", calls.msgIns(i), i);
    }
}
