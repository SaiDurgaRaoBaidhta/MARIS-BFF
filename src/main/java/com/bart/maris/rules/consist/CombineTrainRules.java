package com.bart.maris.rules.consist;

import com.bart.maris.rules.Egl;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Combine trains (old VHCM01I): the train to combine into and the train to add, before (B) or after (A) it, are listed
 * with their cars (VHCM011 / VHCM012 / VHCM013, or VHCM014 for a train only in the yard), then Combine checks both
 * trains again (VHCM018, VHCM011, VHCM016), the new train number, the out-of-service time and the combine location
 * (VHCM017's yards), works out each car's hours, and combines them (VHCM015).
 *
 * <p>Translated from VHC01IS-COM-TRAIN, VHCM015-COMPLETE and VHCM01IS-ACCU-TIME, -BE-AF, -BE-AF-1, -BE-AF-2, -BE-AF-2H,
 * -BE-AF-3, -BE-AF-3H, -BRK-HRS, -C-CAR, -CAL1..10, -CAR-MSG, -CHK-CAR, -CHK-CAR1, -CK-CONG, -CK-OSRV, -CKCO-IND,
 * -CKCO-IND1, -CL-VALUE, -CLEAR, -CLEAR-M, -COMBINE, -CON-INCD, -CON-MSG, -CONG-MSG, -CONV-TIME, -CT, -CT-1, -CT-2, -CT-X,
 * -CTYPE-MSG, -DATE, -FND-LEFT, -FND-RIGH, -LIST, -MOV-CAR1H, -MOV-CARH, -MOVE-BOTH, -MOVE-CAR, -MOVE-CAR1, -MOVE-HIL1..7,
 * -MOVE-HIR1..7, -MOVE-HISL, -MOVE-HISR, -MOVE-HRS, -MOVE-HRSH, -MOVE-LEFT, -MOVE-RIGH, -NTRAN-MSG, -OSRV-TIME,
 * -OSRV-TIMX, -OTIME, -PM-HRS, -PROCESS, -PSEU, -REV-TIME, -RUN-TIME, -SPLIT, -SPLIT-TME, -STATUS, -SVC-HIST, -SVC-HIT1,
 * -TIME, -TIME-MSG, -TRAIN-MSG, -UPD-CON, -VALD-CAR, -VALID-CAR, -VALID-TME, -VALID-YRD, -VLD-YRD1, -YARD, -YT-CAR,
 * -YT-CL and -YT-CON, with the vehicle menu's VH001IS-INIT-Y / VH001IS-ACCE-TC access check, wired as the screen's
 * connections wired them ({@link #connect}): opening and Clear run CLEAR, then TIME and DATE, and disable Combine;
 * leaving the combine train box runs COM-TRAIN, leaving the before/after box runs LIST; Combine runs INIT-Y and
 * ACCE-TC, whose OPEN-COMBINE-TRAIN runs PROCESS; the trigger fields CON-INCD / TRAIN-INCD run CON-INCD, CAR-ERROR runs
 * CAR-MSG, ENABLE-COMBINE enables Combine and COMPLETE-COMBINE runs VHCM015-COMPLETE, then CLEAR-M. The screen has no
 * question boxes and no XXM0I box. (The groups' calls of one another follow the EGL; MOVE-HIL1..7 / -HIR1..7 are
 * MOVE-HISL / -HISR with the cars shifted, see {@link #moveHis}; CAL1..10 are one {@link #cal} with their differences.)
 *
 * <p>The records are kept as the screen kept them ({@link Mem}) and the boxes and field events run as its runtime ran
 * them ({@link Screen}): the events of a statement group fire after it returns.
 *
 * <p>Kept as the screen did it:
 * <ul>
 * <li>CON-INCD / TRAIN-INCD (the incident answers of VHCM012) are never set back, so after one, LIST stops before the
 *     second train for as long as the screen is open; CON-INCD then only shows a message when CON-NOT-INSRV is "Y";</li>
 * <li>any write to ENABLE-COMBINE enables Combine; DISABLE-COMBINE disables nothing (only opening and Clear do);</li>
 * <li>the message box (Text1) shows CON-MSG-1, TIME-MSG.MSG-1 and the menu's ERROR-MESSAGE, and is bound both ways to
 *     CON-MSG-1 and ERROR-MESSAGE, so whatever it shows last is pushed into both;</li>
 * <li>a combine or new train VHCM011 does not find says "nnn -CONSIST MUST BE > 99" (CON-NOT-EXIST's text); a new train
 *     that is CAR / CON or not found gets no message at all;</li>
 * <li>the new-train messages (NTRAN-MSG) clear the consist triggers (CON-NOT-INSRV, CON-STAT-ERROR, ...) instead of
 *     their own; a train status error (TRAIN-STAT-ERROR) is never set back;</li>
 * <li>"No room on ... Pseudo Track" (VHCM015's ERROR-YARD-TRACK) goes to CON-MSG-3, which nothing shows;</li>
 * <li>CAL4 checks car 1's warranty flag (CAR-NO-1-WAR-IND) for car 4; every car's pseudo status error raises
 *     CAR10-NO-GO; car 4's duplicate check compares with car 3's number without its orientation marks; a car's train
 *     incident status reads car 1's state (CAR-STAT without a subscript);</li>
 * <li>cars 2..4 are checked for duplicates, type and incidents only when the car is the last one; cars 5..9 only
 *     when they are an end car;</li>
 * <li>FND-RIGH copies cars 1..9 only (not 10) when the train goes before; with 8 cars in front, car 10's
 *     hours-from-last-PM is not copied (FND-LEFT and FND-RIGH);</li>
 * <li>MOVE-RIGH writes the left consist history's WHERE-IS-CAR; SPLIT-TME's "earlier" branch sets the split end hours
 *     from DIFF-HH; MOVE-BOTH leaves CON-SIZE as it was for a last car number outside 2..10.</li>
 * </ul>
 * A loop whose 3-digit counter can never pass its limit (a row count of 999) never ends in the old screen; the rules
 * stop with {@link IllegalStateException} there (the engine stopped at its step limit).
 */
public final class CombineTrainRules {
    /** the most turns of a 3-digit loop counter before it is clear it never ends */
    private static final int ENDLESS = 100_000;
    private static final BigDecimal ONE = BigDecimal.ONE;

    private final Calls calls;
    private final Clock clock;
    private final MenuAccess access;
    private final Screen screen = new Screen();

    final Mem iw = rec("MRSVehicleConsist.VHCM01IW"), iwMsg = rec("MRSVehicleConsist.VHCM01IW-MESSAGE");
    final Mem car = rec("MRSVehicleConsist.VHCM01IW-CAR"), con = rec("MRSVehicleConsist.VHCM01IW-CON");
    final Mem status = rec("MRSVehicleConsist.VHCM01IW-STATUS");
    final Mem cm11Crit = rec("MRSVehicleConsist.VHCM011_CRIT"), cm11Data = rec("MRSVehicleConsist.VHCM011_DATA");
    final Mem pass = rec("MRSVehicleConsist.VHCM01IW-PASSVALUE"), a01 = rec("MRSVehicleMenu.VH01A01_DATA");
    final Mem trig = rec("MRSVehicleConsist.VHCM01IW-TRIGGER"), conMsg = rec("MRSVehicleConsist.VHCM01IW-CON-MSG");
    final Mem cm12Crit = rec("MRSVehicleConsist.VHCM012_CRIT"), cm12Data = rec("MRSVehicleConsist.VHCM012_DATA");
    final Mem mt016 = rec("MRSVehicleConsist.VHMT016_DATA"), revc = rec("MRSCommonCode.VHXREVC_DATA");
    final Mem svr = rec("MRSVehicleConsist.VHCM01IW-SVR-REC");
    final Mem cm13Crit = rec("MRSVehicleConsist.VHCM013_CRIT"), cm13Data = rec("MRSVehicleConsist.VHCM013_DATA");
    final Mem dates = rec("MRSCommonCode.XXDATEW");
    final Mem left = rec("MRSVehicleConsist.VHCM01IW-PASS-LEFT"), righ = rec("MRSVehicleConsist.VHCM01IW-PASS-RIGH");
    final Mem cm14Crit = rec("MRSVehicleConsist.VHCM014_CRIT"), cm14Data = rec("MRSVehicleConsist.VHCM014_DATA");
    final Mem mt = rec("MRSVehicleConsist.VHCM01IW-PASS-MT"), w1 = rec("MRSVehicleConsist.VHCM01IW-1");
    final Mem xxmsg = rec("MRSCommonCode.XXMESSAGE"), ws15 = rec("MRSWaysideRepair.WS15IW-TIME");
    final Mem timeMsg = rec("MRSVehicleConsist.VHCM01IW-TIME-MSG");
    final Mem cm15Crit = rec("MRSVehicleConsist.VHCM015_CRIT"), cm15Veh = rec("MRSVehicleConsist.VHCM015_CRIT-VEH");
    final Mem vehL = rec("MRSVehicleConsist.VHCM015_CRIT-VEH-L"), vehR = rec("MRSVehicleConsist.VHCM015_CRIT-VEH-R");
    final Mem w2 = rec("MRSVehicleConsist.VHCM01IW-2");
    final Mem svrRecR = rec("MRSVehicleConsist.VHCM01IW-SVR-REC-R"), svrRecL = rec("MRSVehicleConsist.VHCM01IW-SVR-REC-L");
    final Mem hisL = rec("MRSVehicleConsist.VHCM015_CRIT-HIS-L"), hisR = rec("MRSVehicleConsist.VHCM015_CRIT-HIS-R");
    final Mem critSvrL = rec("MRSVehicleConsist.VHCM015_CRIT-SVR-L"), critSvrR = rec("MRSVehicleConsist.VHCM015_CRIT-SVR-R");
    final Mem conhl = rec("MRSVehicleConsist.VHCM015_CRIT-CONHL"), conhr = rec("MRSVehicleConsist.VHCM015_CRIT-CONHR");
    final Mem cm16Crit = rec("MRSVehicleConsist.VHCM016_CRIT");
    final Mem cm17Crit = rec("MRSVehicleConsist.VHCM017_CRIT"), cm17Data = rec("MRSVehicleConsist.VHCM017_DATA");
    final Mem buttom = rec("MRSVehicleMenu.VH001IW-BUTTOM"), menuMsg = rec("MRSVehicleMenu.VH001IW-MESSAGE");
    final Mem cm18Crit = rec("MRSVehicleConsist.VHCM018_CRIT"), cm18Data = rec("MRSVehicleConsist.VHCM018_DATA");
    final Mem ext = rec("MRSCommonCode.XXEXT_CALL_Level77Items");
    /** REV-TIME's copy of the revenue date into VHXREVA_DATA (a record this screen does not have; nothing reads it) */
    private final Mem unusedReva = rec("MRSCommonCode.VHXREVA_DATA");

    /** Combine (Push_Button4): disabled as the screen opens and by Clear, enabled by any ENABLE-COMBINE write */
    private boolean combineEnabled = true;

    private static Mem rec(String q) {
        return ConsistLayouts.record(q);
    }

    /** the screen for a signed-on group: the sign-on puts the group and terminal in every record field that holds them */
    public CombineTrainRules(Calls calls, Clock clock, String group, String terminal) {
        this.calls = calls;
        this.clock = clock;
        this.access = new MenuAccess(group, terminal, false);
        for (Mem m : new Mem[]{a01, cm15Crit, cm15Veh, vehL, vehR, conhl, conhr}) {
            m.set("USER-GROUP", group);
            m.set("TERM-ID", terminal);
        }
        connect();
    }

    /** the screen's connections: its boxes (in connection order) and the field events that do something */
    private void connect() {
        Screen s = screen;
        s.watch(iw, conMsg, car, con, status, timeMsg, menuMsg, trig, buttom);
        s.bind("Text11", iw, "COMBINE-TRAIN");
        s.bind("Text31", iw, "TRAIN");
        s.bind("Text2", iw, "BEFORE-AFTER");
        s.bind("Text411", iw, "NEW-TRAIN");
        s.bind("Text511", iw, "TIME-OUTSRV");
        s.bind("Text1", conMsg, "CON-MSG-1");
        s.feed("Text11", iw, "COMBINE-TRAIN-X");
        s.feed("Text31", iw, "TRAIN-X");
        s.feed("Text411", iw, "NEW-TRAIN-X");
        String[] carBox = {"Text4", "Text5", "Text6", "Text7", "Text8", "Text9", "Text10", "Text111", "Text12", "Text13"};
        String[] conBox = {"Text41", "Text51", "Text61", "Text71", "Text81", "Text91", "Text101", "Text112", "Text121", "Text131"};
        String[] statBox = {"Text42", "Text52", "Text62", "Text72", "Text82", "Text92", "Text102", "Text113", "Text122", "Text132"};
        int[] order = {1, 10, 2, 3, 4, 5, 6, 7, 8, 9};                     // the connections' order
        for (int k : order) s.show(carBox[k - 1], car, "CAR-NO" + k);
        for (int k : order) s.show(conBox[k - 1], con, "CON-NO-" + k);
        for (int k : order) s.show(statBox[k - 1], status, "CAR-STATUS-" + k);
        s.feed("Text511", ws15, "TIME-IN");
        s.show("Text1", timeMsg, "MSG-1");
        s.bind("Text3", iw, "YARD-LOC");
        s.bind("Text1", menuMsg, "ERROR-MESSAGE");
        // the field events that run something (the focus moves change nothing here)
        s.on(trig, "CON-INCD", () -> s.run(this::conIncd));
        s.on(trig, "TRAIN-INCD", () -> s.run(this::conIncd));
        s.on(trig, "ENABLE-COMBINE", () -> combineEnabled = true);
        s.on(trig, "COMPLETE-COMBINE", () -> {
            s.run(this::complete);
            s.run(this::clearM);                                        // VHCM015-COMPLETE hasExecuted
        });
        s.on(trig, "CAR-ERROR", () -> s.run(this::carMsg));
        s.on(buttom, "OPEN-COMBINE-TRAIN", () -> s.run(this::process));
    }

    // ---- what the user does ----------------------------------------------------------------------------------------

    /** the window opens: CLEAR, then (CLEAR hasExecuted) TIME and DATE; Combine disabled */
    public void open() {
        clearScreen();
    }

    /** Clear (Push_Button2): the same as opening */
    public void clear() {
        clearScreen();
    }

    private void clearScreen() {
        screen.run(this::clearAll);
        screen.run(this::time);
        screen.run(this::date);
        combineEnabled = false;
    }

    /** the train to combine into, typed into Text11 */
    public void typeCombineTrain(String v) {
        screen.type("Text11", v);
    }

    /** Text11 left: COM-TRAIN */
    public void leaveCombineTrain() {
        screen.run(this::comTrain);
    }

    /** the train to add, typed into Text31 */
    public void typeTrain(String v) {
        screen.type("Text31", v);
    }

    /** before / after (A or B), typed into Text2 */
    public void typeBeforeAfter(String v) {
        screen.type("Text2", v);
    }

    /** Text2 left: LIST */
    public void leaveBeforeAfter() {
        screen.run(this::list);
    }

    /** the new train number, typed into Text411 */
    public void typeNewTrain(String v) {
        screen.type("Text411", v);
    }

    /** the out-of-service time, typed into Text511 */
    public void typeTime(String v) {
        screen.type("Text511", v);
    }

    /** the combine location, typed into Text3 */
    public void typeLocation(String v) {
        screen.type("Text3", v);
    }

    /** Combine (Push_Button4): VH001IS-INIT-Y, then VH001IS-ACCE-TC (nothing while it is disabled) */
    public void combine() {
        if (!combineEnabled) return;
        screen.run(this::initY);
        screen.run(this::acceTc);
    }

    /** what a box shows, by its old widget name (blank for a box the screen does not have) */
    public String shown(String box) {
        return screen.shown(box);
    }

    // ---- the menu's access check ---------------------------------------------------------------------------------------

    /** VH001IS-INIT-Y: VH01A02, the screen parts the group may use */
    private void initY() {
        ext.set("UEXTNAM", "VH001I");
        ext.set("UAPPLNAM", "VH01A02");
        access.initY(calls);
        if (checkExt() && !(calls.urc() == 0 || calls.urc() == 4 || calls.urc() == 100)) xdMessage();
    }

    /** VH001IS-ACCE-TC: OPEN-COMBINE-TRAIN (which runs PROCESS), unless the group may not use pbtCombineTrain */
    private void acceTc() {
        if (access.allowed("pbtCombineTrain")) {
            buttom.set("ENABLE-COMBINE-TRAIN", "Y");
            buttom.set("OPEN-COMBINE-TRAIN", "Y");
        } else {
            buttom.set("DISABLE-COMBINE-TRAIN", "Y");
            menuMsg.set("ERROR-MESSAGE", MenuAccess.NOT_AVAILABLE);   // VH001IS-MESSAGE
        }
    }

    /** MRSCommonCode.XXA0IS-CHECK_EXT: true when the last call went through */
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

    /** XXMESSAGE = XDCONTROL's message (nothing shows XXMESSAGE on this screen) */
    private void xdMessage() {
        xxmsg.set("UMSGCODE", calls.msgCode());
        for (int i = 1; i <= 3; i++) xxmsg.set("UMSGINS", calls.msgIns(i), i);
    }

    // ---- opening, clearing ---------------------------------------------------------------------------------------------

    /** VHCM01IS-CLEAR */
    private void clearAll() {
        conMsg.set("CON-MSG-1", " ");
        iw.clear();
        menuMsg.clear();
        iw.set("TIME-OUTSRV", " ");
        iw.set("TIME-FILLER-2", " ");
        iw.set("TIME-OUTSRV-SS", " ");
        for (Mem m : new Mem[]{iwMsg, conMsg, pass, left, righ, status, con, w1, car, status, timeMsg, svr, svrRecL, svrRecR}) m.clear();
        trig.set("DISABLE-COMBINE", "Y");
        for (Mem m : new Mem[]{cm15Crit, cm15Veh, vehL, vehR, conhl, conhr, critSvrL, critSvrR, status}) m.clear();
        date();
        yard();
    }

    /** VHCM01IS-CLEAR-M: after a combine went through */
    private void clearM() {
        iw.clear();
        iw.set("TIME-OUTSRV", " ");
        iw.set("TIME-FILLER-2", " ");
        iw.set("TIME-OUTSRV-SS", " ");
        for (Mem m : new Mem[]{pass, left, righ, status, con, w1, car, status, svr, svrRecL, svrRecR}) m.clear();
        trig.set("DISABLE-COMBINE", "Y");
        for (Mem m : new Mem[]{cm15Crit, cm15Veh, vehL, vehR, conhl, conhr, critSvrL, critSvrR}) m.clear();
        date();
    }

    /** VHCM01IS-TIME */
    private void time() {
        iw.set("TIME-FILLER-2", " ");
        iw.set("TIME-OUTSRV-SS", " ");
    }

    /** VHCM01IS-DATE: the revenue date (REV-TIME) turned YYYY-MM-DD into DATE-REV, today's date, the revenue day start */
    private void date() {
        Revenue.revTime(calls, clock, mt016, revc, unusedReva, dates);
        if (calls.done()) {
            pass.at("TEMP-DATE").set(revc.at("REVENUE-DATE"));
            pass.at("DATE-REV").set(pass.at("TEMP-DATE"));
            dates.at("DATE-MM-DD-YYYY").set(pass.at("DATE-REV"));
            dates.set("VAGen_FUNCTION", "YMD");
            Dates.convert(dates);
            pass.at("DATE-REV").set(dates.at("DATE-YYYY-MM-DD"));
            LocalDateTime now = LocalDateTime.now(clock);
            revc.set("SYSTEM-TIME", Egl.formattedTime(now));
            pass.set("DATE-CURRENT", new BigDecimal(now.format(DateTimeFormatter.ofPattern("yyyyMMdd"))));
            pass.at("TIME-REV-START").set(revc.at("TIME-REV-START"));
        }
    }

    /** VHCM01IS-YARD: the combine locations (VHCM017) */
    private void yard() {
        cm17Crit.clear();
        cm17Data.clear();
        calls.call("VHCM017", cm17Crit, cm17Data);
    }

    /** VHC01IS-COM-TRAIN: the new train is the combine train unless one was typed */
    private void comTrain() {
        if (is(iw, "NEW-TRAIN", " ")) cp(iw, "NEW-TRAIN", iw, "COMBINE-TRAIN");
    }

    // ---- the field events -------------------------------------------------------------------------------------------

    /** VHCM01IS-CON-INCD */
    private void conIncd() {
        if (is(trig, "CON-NOT-INSRV", "Y")) {
            conMsg.set("CON-MSG-1", "CONSIST HAS INCIDENT");
            trig.set("CON-NOT-INSRV", " ");
            cp(conMsg, "CON-MESSAGE", iw, "COMBINE-TRAIN");
            cp(conMsg, "CON-MSG-1-X", conMsg, "CON-MESSAGE");
            conMsg.set("CON-MSG-1-XX", "-CONSIST HAS INCIDENT");
        }
    }

    /** VHCM01IS-CAR-MSG */
    private void carMsg() {
        if (is(trig, "CAR-ERROR", "Y")) cp(conMsg, "CON-MSG-1", conMsg, "CON-MSG-6");
    }

    /** VHCM015-COMPLETE */
    private void complete() {
        conMsg.set("CON-MSG-1", "TRAIN COMPLETE COMBINED");
    }

    // ---- listing the trains --------------------------------------------------------------------------------------------

    /** VHCM01IS-LIST: the combine train (CT), then the train (CT-1), then before / after (BE-AF) */
    private void list() {
        trig.set("CON-ERROR", " ");
        trig.set("TRAIN-ERROR", " ");
        trig.set("DISABLE-COMBINE", "Y");
        pass.set("LEFT-RIGHT", " ");
        pass.set("LEFT-COUNT", 0);
        pass.set("RIGHT-COUNT", 0);
        left.set("CAR-COUNT", 0);
        righ.set("CAR-COUNT", 0);
        for (int i = 1; i <= 10; i++) pass.set("CAR-LR-X", " ", i);
        for (Mem m : new Mem[]{left, con, status, righ, w1, car, status, conMsg, svr, svrRecL, svrRecR}) m.clear();
        ct();
        if (!is(trig, "CON-ERROR", "Y") && !is(trig, "CON-INCD", "Y")) {
            ct1();
            if (!is(trig, "TRAIN-ERROR", "Y") && !is(trig, "TRAIN-INCD", "Y")) beAf();
        }
    }

    /** VHCM01IS-CT: the combine train (VHCM011), in service: its cars (CKCO-IND) */
    private void ct() {
        trig.set("CON-NOT-INSRV", " ");
        trig.set("CON-ERROR", " ");
        trig.set("COMBINE-TRAIN-ERROR", " ");
        trig.set("CON-TRBL", "  ");
        trig.set("CON-STAT-ERROR", "  ");
        trig.set("CON-NOT-EXIST", "  ");
        trig.set("CON-NUMERIC-ERR", "  ");
        trig.set("PSEUDO-CON-OUT", "N");
        trig.set("PSEUDO-NOT-FOUND", "N");
        if (!is(iw, "COMBINE-TRAIN", " ")) {
            if (numeric(iw.at("COMBINE-TRAIN"))) {
                if (Mem.compare(iw.at("COMBINE-TRAIN-X"), 99) > 0 && Mem.compare(iw.at("COMBINE-TRAIN-X"), 1000) < 0) {
                    cp(cm11Crit, "CON-NO", iw, "COMBINE-TRAIN");
                    cp(cm11Crit, "DATE-INSRV-REV", pass, "DATE-REV");
                    calls.call("VHCM011", cm11Crit, cm11Data);
                    if (calls.done() && is(cm11Crit, "NO-RECORD-FOUND", "N")) {
                        cp(pass, "DATE-INSRV-REV", cm11Data, "DATE-INSRV-REV");
                        cp(left, "DATE-INSRV-REV", cm11Data, "DATE-INSRV-REV");
                        cp(pass, "TIME-INSRV-X", cm11Data, "TIME-INSRV");
                        cp(left, "TIME-INSRV-X", cm11Data, "TIME-INSRV");
                        cp(left, "TIME-INSRV", cm11Data, "TIME-INSRV");
                        cp(left, "CON-SIZE", cm11Data, "CON-SIZE");
                        cp(iw, "CON-NO", iw, "COMBINE-TRAIN");
                        if (is(cm11Data, "CON-STAT", "OUT") || is(cm11Data, "CON-STAT", "SWP")) {
                            cp(iw, "COMBINE-TRAIN-SAVE", iw, "COMBINE-TRAIN");
                            trig.set("CON-NOT-INSRV", "Y");
                            trig.set("CON-ERROR", "Y");
                            trig.set("COMBINE-TRAIN-ERROR", "Y");
                        } else if (is(cm11Data, "CON-STAT", "CON")) {
                            cp(iw, "COMBINE-TRAIN-SAVE", iw, "COMBINE-TRAIN");
                            trig.set("CON-TRBL", "Y");
                            trig.set("CON-ERROR", "Y");
                        } else if (is(cm11Data, "CON-STAT", "SRV") || is(cm11Data, "CON-STAT", "CAR")) {
                            osrvTime();
                            if (is(trig, "TIME-OUT-ERR", "Y")) {
                                cp(timeMsg, "MSG-4-1", iw, "COMBINE-TRAIN");
                                timeMsg.set("MSG-4-2", " - TIME SHOULD BE >= IN SERVICE TIME");
                                cp(timeMsg, "MSG-1", timeMsg, "MSG-4");
                            } else {
                                vehL.set("DASH-NO", cm11Data.num("MAX-DASH-NO").add(ONE));
                                cp(conhl, "DASH-NO", cm11Data, "DASH-NO");
                                cp(vehL, "DATE-INSRV-REV", cm11Data, "DATE-INSRV-REV");
                                cp(vehL, "DATE-INSRV", cm11Data, "DATE-INSRV");
                                cp(vehL, "TIME-INSRV", cm11Data, "TIME-INSRV");
                                cp(vehL, "CON-SIZE", cm11Data, "CON-SIZE");
                                cp(vehL, "CON-STAT", cm11Data, "CON-STAT");
                            }
                            if (is(iw, "NEW-TRAIN", " ")) cp(iw, "NEW-TRAIN", iw, "COMBINE-TRAIN");
                            iw.set("COMBINE-TRAIN-SAVE", " ");
                            ckcoInd();
                        } else {
                            cp(iw, "COMBINE-TRAIN-SAVE", iw, "COMBINE-TRAIN");
                            trig.set("CON-STAT-ERROR", "Y");
                            trig.set("CON-ERROR", "Y");
                            trig.set("COMBINE-TRAIN-ERROR", "Y");
                        }
                    } else if (calls.done() && is(cm11Crit, "NO-RECORD-FOUND", "Y")) {
                        cp(iw, "COMBINE-TRAIN-SAVE", iw, "COMBINE-TRAIN");
                        trig.set("CON-ERROR", "Y");
                        trig.set("CON-NOT-EXIST", "Y");
                        trig.set("COMBINE-TRAIN-ERROR", "Y");
                    }
                } else {
                    conNumericError();
                }
            } else {
                conNumericError();
            }
        }
        conMessages();
    }

    private void conNumericError() {
        cp(iw, "COMBINE-TRAIN-SAVE", iw, "COMBINE-TRAIN");
        trig.set("CON-NUMERIC-ERR", "Y");
        trig.set("CON-ERROR", "Y");
        trig.set("COMBINE-TRAIN-ERROR", "Y");
    }

    /** VHCM01IS-CT-1: the train to add (CT-X), when it is a number 100..999 other than the combine train */
    private void ct1() {
        trig.set("TRAIN-NOT-INSRV", " ");
        trig.set("TRAIN-ERROR", " ");
        trig.set("TRAIN-ERROR", " ");
        trig.set("TRAIN-TRBL", "  ");
        trig.set("TRAIN-STAT-ERROR", "  ");
        trig.set("TRAIN-NOT-EXIST", "  ");
        trig.set("TRAIN-NUMERIC-ERR", "  ");
        if (!is(iw, "TRAIN", " ") && numeric(iw.at("TRAIN"))) {
            if (!is(iw, "TRAIN", " ")) {
                if ((Mem.compare(iw.at("TRAIN-X"), 99) > 0 && Mem.compare(iw.at("TRAIN-X"), 1000) < 0)
                        && !Mem.eq(iw.at("TRAIN"), iw.at("COMBINE-TRAIN"))) {
                    ctX();
                } else {
                    trig.set("TRAIN-NUMERIC-ERR", "Y");
                    trig.set("TRAIN-ERROR", "Y");
                }
            } else {
                trig.set("TRAIN-NUMERIC-ERR", "Y");
                trig.set("TRAIN-ERROR", "Y");
            }
        }
        trainMessages();
    }

    /** VHCM01IS-CT-X: the train to add (VHCM011); a train not in service or not found is looked up in the yard (YT-CON) */
    private void ctX() {
        cp(cm11Crit, "CON-NO", iw, "TRAIN");
        cp(cm11Crit, "DATE-INSRV-REV", pass, "DATE-REV");
        calls.call("VHCM011", cm11Crit, cm11Data);
        if (calls.done() && is(cm11Crit, "NO-RECORD-FOUND", "N")) {
            cp(pass, "DATE-INSRV-REV", cm11Data, "DATE-INSRV-REV");
            cp(righ, "DATE-INSRV-REV", cm11Data, "DATE-INSRV-REV");
            cp(pass, "TIME-INSRV-X", cm11Data, "TIME-INSRV");
            cp(righ, "TIME-INSRV-X", cm11Data, "TIME-INSRV");
            cp(righ, "TIME-INSRV", cm11Data, "TIME-INSRV");
            cp(righ, "CON-SIZE", cm11Data, "CON-SIZE");
            cp(iw, "CON-NO", iw, "TRAIN");
            if (is(cm11Data, "CON-STAT", "OUT") || is(cm11Data, "CON-STAT", "SWP")) {
                ytCon();
            } else if (is(cm11Data, "CON-STAT", "CON")) {
                trig.set("TRAIN-TRBL", "Y");
                trig.set("TRAIN-ERROR", "Y");
            } else if (is(cm11Data, "CON-STAT", "SRV") || is(cm11Data, "CON-STAT", "CAR")) {
                osrvTime();
                if (is(trig, "TIME-OUT-ERR", "Y")) {
                    cp(timeMsg, "MSG-4-1", iw, "TRAIN");
                    timeMsg.set("MSG-4-2", " - TIME SHOULD BE >= IN SERVICE TIME");
                    cp(timeMsg, "MSG-1", timeMsg, "MSG-4");
                } else {
                    vehR.set("DASH-NO", cm11Data.num("MAX-DASH-NO").add(ONE));
                    cp(conhr, "DASH-NO", cm11Data, "DASH-NO");
                    cp(vehR, "DATE-INSRV-REV", cm11Data, "DATE-INSRV-REV");
                    cp(vehR, "DATE-INSRV", cm11Data, "DATE-INSRV");
                    cp(vehR, "TIME-INSRV", cm11Data, "TIME-INSRV");
                    cp(vehR, "CON-SIZE", cm11Data, "CON-SIZE");
                    cp(vehR, "CON-STAT", cm11Data, "CON-STAT");
                    ckcoInd1();
                }
            } else {
                trig.set("TRAIN-STAT-ERROR", "Y");
                trig.set("TRAIN-ERROR", "Y");
            }
        } else if (calls.done() && is(cm11Crit, "NO-RECORD-FOUND", "Y")) {
            ytCon();
        }
    }

    /** VHCM01IS-OSRV-TIME: TIME-OUT-ERR when the out-of-service time typed is before the train's in-service time */
    private void osrvTime() {
        osrv("TIME-OUTSRV-HH-X", "TIME-OUTSRV-MM-X");
    }

    /** VHCM01IS-OSRV-TIMX: the same, from the time as CONV-TIME left it */
    private void osrvTimx() {
        osrv("TIME-OUTSRV-HH", "TIME-OUTSRV-MM");
    }

    private void osrv(String outHh, String outMm) {
        trig.set("TIME-OUT-ERR", " ");
        cp(iw, "TIME-INSRV-HH-Y", pass, "TIME-INSRV-X-HH");
        cp(iw, "TIME-INSRV-MM-Y", pass, "TIME-INSRV-X-MM");
        cp(iw, "TIME-OUTSRV-HH-Y", iw, outHh);
        cp(iw, "TIME-OUTSRV-MM-Y", iw, outMm);
        plus24(iw, "TIME-OUTSRV-HH-Y");
        plus24(iw, "TIME-INSRV-HH-Y");
        if (Mem.compare(iw.at("TIME-OUTSRV-HH-Y"), iw.at("TIME-INSRV-HH-Y")) < 0) {
            trig.set("TIME-OUT-ERR", "Y");
        } else if (Mem.compare(iw.at("TIME-OUTSRV-HH-Y"), iw.at("TIME-INSRV-HH-Y")) == 0
                && Mem.compare(iw.at("TIME-OUTSRV-MM-Y"), iw.at("TIME-INSRV-MM-Y")) < 0) {
            trig.set("TIME-OUT-ERR", "Y");
        }
    }

    /** {@code if (F >= 00 && F <= 02) F = F + 24} */
    private static void plus24(Mem r, String f) {
        if (Mem.compare(r.at(f), 0) >= 0 && Mem.compare(r.at(f), 2) <= 0) r.set(f, r.num(f).add(BigDecimal.valueOf(24)));
    }

    /** VHCM01IS-CKCO-IND: the combine train's incidents (VHCM012): none, its cars (CHK-CAR); some, CON-INCD */
    private void ckcoInd() {
        ckco(iw, "COMBINE-TRAIN", true);
    }

    /** VHCM01IS-CKCO-IND1: the same for the train to add (CHK-CAR1, TRAIN-INCD) */
    private void ckcoInd1() {
        ckco(iw, "TRAIN", false);
    }

    private void ckco(Mem from, String train, boolean combineTrain) {
        cp(cm12Crit, "CON-NO", from, train);
        cp(cm12Crit, "DASH-NO", cm11Data, "DASH-NO");
        cp(cm12Crit, "DATE-INSRV-REV", cm11Data, "DATE-INSRV-REV");
        cp(cm12Crit, "DATE-INSRV", cm11Data, "DATE-INSRV");
        cp(cm12Crit, "TIME-INSRV", cm11Data, "TIME-INSRV");
        calls.call("VHCM012", cm12Crit, cm12Data);
        if (calls.done()) {
            if (calls.programs.rowCount() == 0) {
                if (combineTrain) chkCar();
                else chkCar1();
            } else {
                trig.set(combineTrain ? "CON-INCD" : "TRAIN-INCD", "Y");
            }
        }
    }

    /** VHCM01IS-CHK-CAR: the combine train's cars (VHCM013) into PASS-LEFT (MOVE-CAR) and SVR-REC-L (MOV-CARH) */
    private void chkCar() {
        cp(cm13Crit, "WS-DATE-REV", pass, "DATE-REV");
        cp(cm13Crit, "CON-NO", iw, "COMBINE-TRAIN");
        calls.call("VHCM013", cm13Crit, cm13Data);
        if (calls.done()) {
            left.set("CAR-COUNT", calls.programs.rowCount());
            pass.set("LEFT-COUNT", calls.programs.rowCount());
            cp(svrRecL, "HIST-COUNT", cm13Crit, "HIST-COUNT");
            moveCar(left, vehL);
            movCarH(svrRecL);
        } else {
            trig.set("CON-ERROR", "Y");
        }
    }

    /** VHCM01IS-CHK-CAR1: the same for the train to add (PASS-RIGH, SVR-REC-R) */
    private void chkCar1() {
        cp(cm13Crit, "WS-DATE-REV", pass, "DATE-REV");
        cp(cm13Crit, "CON-NO", iw, "TRAIN");
        calls.call("VHCM013", cm13Crit, cm13Data);
        if (calls.done()) {
            righ.set("CAR-COUNT", calls.programs.rowCount());
            pass.set("RIGHT-COUNT", calls.programs.rowCount());
            cp(svrRecR, "HIST-COUNT", cm13Crit, "HIST-COUNT");
            moveCar(righ, vehR);
            movCarH(svrRecR);
        } else {
            trig.set("CON-ERROR", "Y");
        }
    }

    /**
     * VHCM01IS-MOVE-CAR (side PASS-LEFT, VEH-L) / -MOVE-CAR1 (PASS-RIGH, VEH-R): each VHCM013 row goes to the car of its
     * CAR-ORDER (1..10), then the last car flag of the consist size (row 1's CON-SIZE)
     */
    private void moveCar(Mem side, Mem veh) {
        clValue();
        side.set("COUNTER", 1);
        int turns = 0;
        while (Mem.compare(side.at("COUNTER"), side.at("CAR-COUNT")) <= 0) {
            if (++turns > ENDLESS) throw endless();
            int i = n(side, "COUNTER");
            for (int k = 1; k <= 10; k++) {
                if (!Mem.eq(cm13Data.at("CAR-ORDER", i), k)) continue;
                String c = "CAR-NO-" + k;
                cp(side, c, cm13Data, "CAR-NO", i);
                cp(side, "CON-NO-" + k, cm13Data, "CON-NO", i);
                cp(side, "CAR-TYPE-" + k, cm13Data, "CAR-TYPE", i);
                cp(side, c + "-CURR-LOC", cm13Data, "CURR-LOC", i);
                cp(side, c + "-END-HRS", cm13Data, "END-CAR-HRS", i);
                cp(side, c + "-END-MIN", cm13Data, "END-CAR-MIN", i);
                cp(side, c + "-MID-HRS", cm13Data, "MID-CAR-HRS", i);
                cp(side, c + "-MID-MIN", cm13Data, "MID-CAR-MIN", i);
                cp(side, c + "-CUM-HRS", cm13Data, "CUM-HRS", i);
                cp(svr, c + "-PRV-HRS", cm13Data, "CUM-HRS", i);
                cp(side, c + "-CUM-MIN", cm13Data, "CUM-MIN", i);
                cp(svr, c + "-PRV-MIN", cm13Data, "CUM-MIN", i);
                cp(side, c + "-BRK-HRS", cm13Data, "BRK-IN-HRS", i);
                cp(side, c + "-NEXT-PM", cm13Data, "HRS-TO-NEXT-PM", i);
                cp(side, c + "-FROM-PM", cm13Data, "HRS-FROM-LAST-PM", i);
                cp(side, c + "-MAX-PM", cm13Data, "HRS-TO-NEXT-PM-MAX", i);
                cp(side, c + "-MAX-BRK", cm13Data, "BRK-IN-HRS-MAX", i);
                cp(side, c + "-WAR-IND", cm13Data, "WAR-IND", i);
                cp(side, c + "-VEH-STAT", cm13Data, "VEH-STAT", i);
                cp(side, c + "-VEH-STAT-PREV", cm13Data, "VEH-STAT-PREV", i);
                cp(side, c + "-HOME-YRD", cm13Data, "HOME-YRD", i);
                cp(side, "WHERE-IS-CAR-" + k, cm13Data, "WHERE-IS-CAR", i);
                cp(side, "ATO-PRESENT-IND-CAR-" + k, cm13Data, "ATO-PRESENT-IND", i);
                cp(side, "TRAIN-INCD-IND-CAR-" + k, cm13Data, "TRAIN-INCD-IND", i);
                cp(side, "DATE-END-CAR-REV-" + k, cm13Data, "DATE-END-CAR-REV", i);
                cp(side, "TIME-END-CAR-" + k, cm13Data, "TIME-END-CAR", i);
                cp(veh, "END-CAR-HRS-" + k + "-X", cm13Data, "END-CAR-HRS", i);
                cp(veh, "END-CAR-MIN-" + k + "-X", cm13Data, "END-CAR-MIN", i);
                cp(veh, "MID-CAR-HRS-" + k + "-X", cm13Data, "MID-CAR-HRS", i);
                cp(veh, "MID-CAR-MIN-" + k + "-X", cm13Data, "MID-CAR-MIN", i);
                cp(veh, "CUM-HRS-" + k + "-X", cm13Data, "CUM-HRS", i);
                cp(veh, "CUM-MIN-" + k + "-X", cm13Data, "CUM-MIN", i);
                cp(veh, "HRS-TO-NEXT-PM-" + k + "-X", cm13Data, "HRS-TO-NEXT-PM", i);
                cp(veh, "HRS-FROM-LAST-PM-" + k + "-X", cm13Data, "HRS-FROM-LAST-PM", i);
                cp(veh, "ORIENTATION-" + k, cm13Data, "VAGen_ORIENTATION", i);
                cp(side, "ORIENTATION-" + k, cm13Data, "VAGen_ORIENTATION", i);
                orientation(side, c, cm13Data, i);
                break;
            }
            side.set("COUNTER", side.num("COUNTER").add(ONE));
        }
        for (int k = 2; k <= 10; k++) {
            if (Mem.eq(cm13Data.at("CON-SIZE", 1), k)) {
                side.set("LAST-CAR-NO-" + k, "Y");
                break;
            }
        }
    }

    /** a car's orientation mark on its left or right side, by the type's left / right marks (row {@code i}) */
    private static void orientation(Mem side, String c, Mem data, int i) {
        if (Mem.eq(data.at("VAGen_ORIENTATION", i), data.at("LFT-ORIENTATION-CD", i))) {
            cp(side, c + "-LFT-ORIENT", data, "VAGen_ORIENTATION", i);
            side.set(c + "-RGT-ORIENT", " ");
        } else if (Mem.eq(data.at("VAGen_ORIENTATION", i), data.at("RGT-ORIENTATION-CD", i))) {
            cp(side, c + "-RGT-ORIENT", data, "VAGen_ORIENTATION", i);
            side.set(c + "-LFT-ORIENT", " ");
        }
    }

    /** VHCM01IS-MOV-CARH (SVR-REC-L) / -MOV-CAR1H (SVR-REC-R): each VHCM013 service history row to the car of its order */
    private void movCarH(Mem s) {
        s.set("COUNTER-H", 1);
        int turns = 0;
        while (Mem.compare(s.at("COUNTER-H"), s.at("HIST-COUNT")) <= 0) {
            if (++turns > ENDLESS) throw endless();
            int i = n(s, "COUNTER-H");
            for (int k = 1; k <= 10; k++) {
                if (!Mem.eq(cm13Data.at("CAR-ORDER-SRV", i), k)) continue;
                String c = "CAR-NO-" + k;
                cp(s, "HIST-CAR-NO-" + k, cm13Data, "CAR-NO-SRV", i);
                cp(s, "HIST-CAR-TYPE-" + k, cm13Data, "CAR-TYPE-SRV", i);
                cp(s, c + "-END-HRS-SVC", cm13Data, "HIST-END-CAR-HRS-SRV", i);
                cp(s, c + "-END-MIN-SVC", cm13Data, "HIST-END-CAR-MIN-SRV", i);
                cp(s, c + "-MID-HRS-SVC", cm13Data, "HIST-MID-CAR-HRS-SRV", i);
                cp(s, c + "-MID-MIN-SVC", cm13Data, "HIST-MID-CAR-MIN-SRV", i);
                cp(s, c + "-PRV-HRS", cm13Data, "CUM-HRS-PREV-SRV", i);
                cp(s, c + "-PRV-MIN", cm13Data, "CUM-MIN-PREV-SRV", i);
                cp(s, c + "-CUR-HRS", cm13Data, "CURR-CAR-HRS-SRV", i);
                cp(s, c + "-CUR-MIN", cm13Data, "CURR-CAR-MIN-SRV", i);
                cp(dates, "DATE-MM-DD-YYYY", cm13Data, "DATE-REV-SRV", i);
                dates.set("VAGen_FUNCTION", "YMD");
                Dates.convert(dates);
                cm13Data.at("DATE-REV-SRV", i).set(dates.at("DATE-YYYY-MM-DD"));
                cp(s, c + "-DATE-REV", cm13Data, "DATE-REV-SRV", i);
                break;
            }
            s.set("COUNTER-H", s.num("COUNTER-H").add(ONE));
        }
    }

    /** VHCM01IS-CL-VALUE: PASSVALUE's per-car values blanked */
    private void clValue() {
        for (int k = 1; k <= 10; k++) {
            String c = "CAR-NO-" + k;
            pass.set(c, " ");
            pass.set("CAR-TYPE-" + k, " ");
            pass.set(c + "-CURR-LOC", " ");
            for (String f : new String[]{"-END-HRS", "-END-MIN", "-MID-HRS", "-MID-MIN", "-CUM-HRS", "-CUM-MIN", "-BRK-HRS", "-NEXT-PM",
                    "-FROM-PM", "-MAX-PM"}) pass.set(c + f, 0);
            for (String f : new String[]{"-WAR-IND", "-STAT-CHG", "-INCD-NO", "-INCD-TYPE", "-SYMP-CD"}) pass.set(c + f, " ");
            if (k >= 2) pass.set("LAST-CAR-NO-" + k, " ");
        }
    }

    /**
     * VHCM01IS-YT-CON: the train to add looked up in the yard (VHCM014): found, its cars (YT-CAR, pseudo cars); not found
     * (URC 100), "not in service" or "not exist"
     */
    private void ytCon() {
        mt.set("PSEUDO-SW", "N");
        righ.set("PSEUDO-CAR-SW", "N");
        cm14Crit.clear();
        cp(cm14Crit, "CON-NO", iw, "TRAIN");
        calls.call("VHCM014", cm14Crit, cm14Data);
        if (calls.done()) {
            mt.set("PSEUDO-SW", "Y");
            righ.set("PSEUDO-CAR-SW", "Y");
            cp(mt, "PSEUDO-CON-NO", iw, "TRAIN");
            vehR.set("CON-SIZE", calls.programs.rowCount());
            pass.set("RIGHT-COUNT", calls.programs.rowCount());
            vehR.set("CON-STAT", " ");
            cp(cm15Crit, "MT-REVERSE-IND", cm14Crit, "MT-REVERSE-IND");
            ytCar();
        } else if (calls.urc() == 100) {
            ytCl();
            if (is(trig, "PSEUDO-CON-OUT", "Y")) {
                trig.set("TRAIN-NOT-INSRV", "Y");
                trig.set("TRAIN-ERROR", "Y");
            } else {
                trig.set("TRAIN-NOT-EXIST", "Y");
                trig.set("TRAIN-ERROR", "Y");
            }
        } else {
            xdMessage();
        }
    }

    /** VHCM01IS-YT-CAR: VHCM014's rows 1..10 into PASS-RIGH as pseudo cars */
    private void ytCar() {
        righ.set("CAR-COUNT", calls.programs.rowCount());
        righ.set("COUNTER", 1);
        int turns = 0;
        while (Mem.compare(righ.at("COUNTER"), righ.at("CAR-COUNT")) <= 0) {
            if (++turns > ENDLESS) throw endless();
            int k = n(righ, "COUNTER");
            if (k >= 1 && k <= 10) {
                String c = "CAR-NO-" + k;
                righ.set(c + "-PSEUDO", "Y");
                cp(righ, c, cm14Data, "CAR-NO", k);
                cp(righ, "CON-NO-" + k, cm14Data, "CON-NO", k);
                cp(righ, "CAR-TYPE-" + k, cm14Data, "CAR-TYPE", k);
                cp(righ, c + "-CURR-LOC", cm14Data, "CURR-LOC", k);
                cp(righ, c + "-END-HRS", cm14Data, "END-CAR-HRS", k);
                cp(righ, c + "-END-MIN", cm14Data, "END-CAR-MIN", k);
                cp(righ, c + "-MID-HRS", cm14Data, "MID-CAR-HRS", k);
                cp(righ, c + "-MID-MIN", cm14Data, "MID-CAR-MIN", k);
                cp(righ, c + "-CUM-HRS", cm14Data, "CUM-HRS", k);
                cp(svr, c + "-PRV-HRS", cm14Data, "CUM-HRS", k);
                cp(righ, c + "-CUM-MIN", cm14Data, "CUM-MIN", k);
                cp(svr, c + "-PRV-MIN", cm14Data, "CUM-MIN", k);
                cp(righ, c + "-BRK-HRS", cm14Data, "BRK-IN-HRS", k);
                cp(righ, c + "-NEXT-PM", cm14Data, "HRS-TO-NEXT-PM", k);
                cp(righ, c + "-FROM-PM", cm14Data, "HRS-FROM-LAST-PM", k);
                cp(righ, c + "-MAX-PM", cm14Data, "HRS-TO-NEXT-PM-MAX", k);
                cp(righ, c + "-MAX-BRK", cm14Data, "BRK-IN-HRS-MAX", k);
                cp(righ, c + "-WAR-IND", cm14Data, "WAR-IND", k);
                cp(righ, c + "-VEH-STAT", cm14Data, "VEH-STAT", k);
                cp(righ, c + "-VEH-STAT-PREV", cm14Data, "VEH-STAT-PREV", k);
                cp(righ, c + "-HOME-YRD", cm14Data, "HOME-YRD", k);
                cp(righ, "DATE-END-CAR-REV-" + k, cm14Data, "DATE-END-CAR-REV", k);
                cp(righ, "TIME-END-CAR-" + k, cm14Data, "TIME-END-CAR", k);
                cp(righ, "ATO-PRESENT-IND-CAR-" + k, cm14Data, "ATO-PRESENT-IND", k);
                cp(righ, "TRAIN-INCD-IND-CAR-" + k, cm14Data, "TRAIN-INCD-IND", k);
                cp(righ, "ORIENTATION-" + k, cm14Data, "VAGen_ORIENTATION", k);
                cp(vehR, "ORIENTATION-" + k, cm14Data, "VAGen_ORIENTATION", k);
                orientation(righ, c, cm14Data, k);
                cp(righ, c + "-STAT", cm14Data, "VEH-STAT", k);
                // VHCM01IS-CHK-STAT does nothing
            }
            righ.set("COUNTER", righ.num("COUNTER").add(ONE));
        }
    }

    /** VHCM01IS-YT-CL */
    private void ytCl() {
        for (int k = 1; k <= 10; k++) righ.set("CAR-NO-" + k, " ");
    }

    /** VHCM01IS-CON-MSG: the combine train's message */
    private void conMessages() {
        String[][] m = {{"CON-NOT-INSRV", "CONSIST NOT IN SERVICE", "-CONSIST NOT IN SERVICE"},
                {"CON-STAT-ERROR", "CONSIST STATUS ERROR", "-CONSIST STATUS ERROR"},
                {"CON-NUMERIC-ERR", "CONSIST NUMERIC ERROR", "-CONSIST MUST BE > 99"},
                {"CON-NOT-EXIST", "CONSIST NOT EXIST", "-CONSIST MUST BE > 99"},
                {"CON-TRBL", "CONSIST HAS TRAIN INCIDENT", "-CONSIST HAS TRAIN INCIDENT"}};
        for (String[] e : m) {
            if (!is(trig, e[0], "Y")) continue;
            conMsg.set("CON-MSG-1", e[1]);
            trig.set(e[0], " ");
            cp(conMsg, "CON-MESSAGE", iw, "COMBINE-TRAIN");
            cp(conMsg, "CON-MSG-1-X", conMsg, "CON-MESSAGE");
            conMsg.set("CON-MSG-1-XX", e[2]);
        }
        if (is(trig, "COMPL-CLEAR", "Y")) {
            trig.set("COMPL-CLEAR", " ");
            cleared("COMBINE-TRAIN");
        }
    }

    /** the COMPL-CLEAR message: "TRAIN nnn SUCCESSFULLY CLEARED TO yard. RUN TIME hh:mm" */
    private void cleared(String train) {
        conMsg.set("CON-MSG-2-X", "TRAIN ");
        cp(conMsg, "CON-MSG-2-XX", iw, train);
        conMsg.set("CON-MSG-2-XXX", " SUCCESSFULLY CLEARED TO ");
        cp(conMsg, "CON-MSG-2-XXXX", iw, "YARD-LOC");
        conMsg.set("CON-MSG-2-XXXXX", ". RUN TIME ");
        conMsg.set("CON-MSG-FILLER", ":");
        cp(conMsg, "CON-MSG-1", conMsg, "CON-MSG-2");
    }

    /** VHCM01IS-TRAIN-MSG: the train's message (TRAIN-STAT-ERROR is not set back) */
    private void trainMessages() {
        String[][] m = {{"TRAIN-NOT-INSRV", "CONSIST NOT IN SERVICE", "-CONSIST NOT IN SERVICE", "Y"},
                {"TRAIN-STAT-ERROR", "CONSIST STATUS ERROR", "-CONSIST STATUS ERROR", "N"},
                {"TRAIN-NUMERIC-ERR", "CONSIST NUMERIC ERROR", "-CONSIST MUST BE > 99 OR CANNOT BE SAME AS COMBINE TRAIN NO", "Y"},
                {"TRAIN-NOT-EXIST", "CONSIST NOT EXIST", "-CONSIST MUST BE > 99", "Y"},
                {"TRAIN-TRBL", "CONSIST HAS TRAIN INCIDENT", "-CONSIST HAS TRAIN INCIDENT", "Y"}};
        for (String[] e : m) {
            if (!is(trig, e[0], "Y")) continue;
            conMsg.set("CON-MSG-1", e[1]);
            if (e[3].equals("Y")) trig.set(e[0], " ");
            cp(conMsg, "CON-MESSAGE", iw, "TRAIN");
            cp(conMsg, "CON-MSG-1-X", conMsg, "CON-MESSAGE");
            conMsg.set("CON-MSG-1-XX", e[2]);
            trig.set("TRAIN", "Y");
        }
        if (is(trig, "COMPL-CLEAR", "Y")) {
            trig.set("COMPL-CLEAR", " ");
            cleared("TRAIN");
            trig.set("TRAIN", "Y");
        }
    }

    /** VHCM01IS-BE-AF: A or B (either case), else "Please enter A or B" */
    private void beAf() {
        if (is(iw, "BEFORE-AFTER", "A") || is(iw, "BEFORE-AFTER", "B") || is(iw, "BEFORE-AFTER", "a") || is(iw, "BEFORE-AFTER", "b")) {
            beAf1();
        } else {
            conMsg.set("CON-MSG-1", "Please enter A or B");
            trig.set("BE-AF-ERROR", "Y");
        }
    }

    /** VHCM01IS-BE-AF-1: at most 10 cars in all; A: combine train first (BE-AF-2), B: the train first (BE-AF-3) */
    private void beAf1() {
        iw.set("TOTAL-CAR-COUNT", left.num("CAR-COUNT").add(righ.num("CAR-COUNT")));
        if (Mem.compare(iw.at("TOTAL-CAR-COUNT"), 10) > 0) {
            conMsg.set("CON-MSG-4-1", "Total Car Length cannot over 10");
            conMsg.set("CON-MSG-4-2", " ( ");
            cp(conMsg, "CON-MSG-4-3", iw, "COMBINE-TRAIN");
            conMsg.set("CON-MSG-4-4", " - ");
            cp(conMsg, "CON-MSG-4-5", left, "CAR-COUNT");
            conMsg.set("CON-MSG-4-6", " , ");
            cp(conMsg, "CON-MSG-4-7", iw, "TRAIN");
            conMsg.set("CON-MSG-4-8", " - ");
            cp(conMsg, "CON-MSG-4-9", righ, "CAR-COUNT");
            conMsg.set("CON-MSG-4-10", " ) ");
            cp(conMsg, "CON-MSG-1", conMsg, "CON-MSG-4");
        } else if (is(iw, "BEFORE-AFTER", "A") || is(iw, "BEFORE-AFTER", "a")) {
            pass.set("LEFT-RIGHT", "L");
            beAf23(left, "L", false, righ, "R", true, false);
            beAfH(svrRecL, left, svrRecR, righ);
        } else if (is(iw, "BEFORE-AFTER", "B") || is(iw, "BEFORE-AFTER", "b")) {
            pass.set("LEFT-RIGHT", "R");
            beAf23(righ, "R", true, left, "L", false, true);
            beAfH(svrRecR, righ, svrRecL, left);
        }
    }

    /**
     * VHCM01IS-BE-AF-2 (A: PASS-LEFT then PASS-RIGH) / -BE-AF-3 (B: PASS-RIGH then PASS-LEFT): both trains' cars in
     * the order of the new train into VHCM01IW-1 (only the right train's pseudo flags), the boxes and PASSVALUE
     */
    private void beAf23(Mem first, String firstLr, boolean firstPseudo, Mem second, String secondLr, boolean secondPseudo, boolean b) {
        trig.set("ENABLE-COMBINE", "Y");
        iw.set("COUNTER", 1);
        int turns = 0;
        while (Mem.compare(iw.at("COUNTER"), first.at("CAR-COUNT")) <= 0) {
            if (++turns > ENDLESS) throw endless();
            int k = n(iw, "COUNTER");
            if (k >= 1 && k <= 10) rowFrom(first, k, k, firstLr, firstPseudo);
            iw.set("COUNTER", iw.num("COUNTER").add(ONE));
        }
        cp(iw, "NEW-COUNTER", iw, "COUNTER");
        iw.set("COUNTER", 1);
        turns = 0;
        while (Mem.compare(iw.at("COUNTER"), second.at("CAR-COUNT")) <= 0) {
            if (++turns > ENDLESS) throw endless();
            int k = n(iw, "COUNTER");
            if (k >= 1 && k <= 10) rowFrom(second, k, n(iw, "NEW-COUNTER"), secondLr, secondPseudo);
            iw.set("NEW-COUNTER", iw.num("NEW-COUNTER").add(ONE));
            iw.set("COUNTER", iw.num("COUNTER").add(ONE));
        }
        for (int k = 1; k <= 10; k++) cp(car, "CAR-NO-" + k, w1, "CAR-NO-X", k);
        for (int k = 1; k <= 10; k++) cp(con, "CON-NO-" + k, w1, "CON-NO-X", k);
        for (int k = 1; k <= 10; k++) {
            cp(car, "CAR-NO-" + k + "-LEFT-ORIENT", w1, "CAR-NO-LEFT-ORIENTATION", k);
            cp(car, "CAR-NO-" + k + "-RIGHT-ORIENT", w1, "CAR-NO-RIGHT-ORIENTATION", k);
        }
        if (!b) moveHrs();
        for (int k = 1; k <= 10; k++) cp(pass, "CAR-NO-" + k + "-VEH-STAT", w1, "CAR-STAT", k);
        for (int k = 1; k <= 10; k++) cp(pass, "PSEUDO-CAR-" + k + "-SW", w1, "PSEUDO-CAR-SW-X", k);
        if (b) moveHrs();
        if (is(trig, "TRAIN-STAT-ERROR", "Y")) {
            for (int k = 1; k <= 10; k++) cp(status, "CAR-STATUS-" + k, w1, "CAR-STAT-X", k);
            trig.set("DISABLE-COMBINE", "Y");
        } else {
            trig.set("ENABLE-COMBINE", "Y");
        }
    }

    /** one car (k) of a side into row {@code row} of VHCM01IW-1, and its side (L / R) into CAR-LR-X */
    private void rowFrom(Mem side, int k, int row, String lr, boolean pseudo) {
        String c = "CAR-NO-" + k;
        pass.set("CAR-LR-X", lr, row);
        cp(w1, "CAR-NO-X", row, side, c);
        cp(w1, "CON-NO-X", row, side, "CON-NO-" + k);
        cp(w1, "ORIENTATION-X", row, side, "ORIENTATION-" + k);
        cp(w1, "CAR-NO-LEFT-ORIENTATION", row, side, c + "-LFT-ORIENT");
        cp(w1, "CAR-NO-RIGHT-ORIENTATION", row, side, c + "-RGT-ORIENT");
        cp(w1, "CAR-TYPE-X", row, side, "CAR-TYPE-" + k);
        cp(w1, "CAR-STAT-X", row, side, c + "-VEH-STAT");
        cp(w1, "WHERE-IS-CAR-X", row, side, "WHERE-IS-CAR-" + k);
        cp(w1, "ATO-PRESENT-IND-X", row, side, "ATO-PRESENT-IND-CAR-" + k);
        cp(w1, "TRAIN-INCD-IND-X", row, side, "TRAIN-INCD-IND-CAR-" + k);
        cp(w1, "CAR-END-HRS-X", row, side, c + "-END-HRS");
        cp(w1, "CAR-END-MIN-X", row, side, c + "-END-MIN");
        cp(w1, "CAR-MID-HRS-X", row, side, c + "-MID-HRS");
        cp(w1, "CAR-MID-MIN-X", row, side, c + "-MID-MIN");
        cp(w1, "CAR-CUM-HRS-X", row, side, c + "-CUM-HRS");
        cp(w1, "CAR-CUM-MIN-X", row, side, c + "-CUM-MIN");
        cp(w1, "CAR-BRK-HRS-X", row, side, c + "-BRK-HRS");
        cp(w1, "CAR-NEXT-PM-X", row, side, c + "-NEXT-PM");
        cp(w1, "CAR-MAX-PM-X", row, side, c + "-MAX-PM");
        cp(w1, "CAR-FROM-PM-X", row, side, c + "-FROM-PM");
        cp(w1, "CAR-MAX-BRK", row, side, c + "-MAX-BRK");
        cp(w1, "CAR-WAR-IND-X", row, side, c + "-WAR-IND");
        cp(w1, "CAR-PRV-HRS-X", row, side, c + "-PRV-HRS");
        cp(w1, "CAR-PRV-MIN-X", row, side, c + "-PRV-MIN");
        cp(w1, "DATE-END-CAR-REV-X", row, side, "DATE-END-CAR-REV-" + k);
        cp(w1, "TIME-END-CAR-X", row, side, "TIME-END-CAR-" + k);
        if (pseudo) cp(w1, "PSEUDO-CAR-SW-X", row, side, c + "-PSEUDO");
    }

    /** VHCM01IS-BE-AF-2H / -BE-AF-3H: both trains' service history rows in the new train's order into VHCM01IW-2 */
    private void beAfH(Mem firstSvr, Mem firstSide, Mem secondSvr, Mem secondSide) {
        iw.set("COUNTER", 1);
        int turns = 0;
        while (Mem.compare(iw.at("COUNTER"), firstSide.at("CAR-COUNT")) <= 0) {
            if (++turns > ENDLESS) throw endless();
            int k = n(iw, "COUNTER");
            if (k >= 1 && k <= 10) histRow(firstSvr, k, k);
            iw.set("COUNTER", iw.num("COUNTER").add(ONE));
        }
        cp(iw, "NEW-COUNTER", iw, "COUNTER");
        iw.set("COUNTER", 1);
        turns = 0;
        while (Mem.compare(iw.at("COUNTER"), secondSide.at("CAR-COUNT")) <= 0) {
            if (++turns > ENDLESS) throw endless();
            int k = n(iw, "COUNTER");
            if (k >= 1 && k <= 10) histRow(secondSvr, k, n(iw, "NEW-COUNTER"));
            iw.set("NEW-COUNTER", iw.num("NEW-COUNTER").add(ONE));
            iw.set("COUNTER", iw.num("COUNTER").add(ONE));
        }
        moveHrsH();
    }

    private void histRow(Mem s, int k, int row) {
        String c = "CAR-NO-" + k;
        cp(w2, "CAR-NO-SRV-X", row, s, "HIST-CAR-NO-" + k);
        cp(w2, "CAR-TYPE-SRV-X", row, s, "HIST-CAR-TYPE-" + k);
        cp(w2, "CAR-END-HRS-SRV-X", row, s, c + "-END-HRS-SVC");
        cp(w2, "CAR-END-MIN-SRV-X", row, s, c + "-END-MIN-SVC");
        cp(w2, "CAR-MID-HRS-SRV-X", row, s, c + "-MID-HRS-SVC");
        cp(w2, "CAR-MID-MIN-SRV-X", row, s, c + "-MID-MIN-SVC");
        cp(w2, "CAR-CUM-HRS-SRV-X", row, s, c + "-PRV-HRS");
        cp(w2, "CAR-CUM-MIN-SRV-X", row, s, c + "-PRV-MIN");
        cp(w2, "CAR-CUR-HRS-SRV-X", row, s, c + "-CUR-HRS");
        cp(w2, "CAR-CUR-MIN-SRV-X", row, s, c + "-CUR-MIN");
        cp(w2, "DATE-REV-X", row, s, c + "-DATE-REV");
    }

    /** VHCM01IS-MOVE-HRS: VHCM01IW-1's hours (new train order) into PASSVALUE */
    private void moveHrs() {
        String[][] f = {{"-END-HRS", "CAR-END-HRS-X"}, {"-END-MIN", "CAR-END-MIN-X"}, {"-MID-HRS", "CAR-MID-HRS-X"},
                {"-MID-MIN", "CAR-MID-MIN-X"}, {"-CUM-HRS", "CAR-CUM-HRS-X"}, {"-CUM-MIN", "CAR-CUM-MIN-X"}, {"-PRV-HRS", "CAR-PRV-HRS-X"},
                {"-PRV-MIN", "CAR-PRV-MIN-X"}, {"-BRK-HRS", "CAR-BRK-HRS-X"}, {"-NEXT-PM", "CAR-NEXT-PM-X"}, {"-FROM-PM", "CAR-FROM-PM-X"},
                {"-MAX-PM", "CAR-MAX-PM-X"}, {"-MAX-BRK", "CAR-MAX-BRK-X"}, {"-WAR-IND", "CAR-WAR-IND-X"}};
        for (int k = 1; k <= 10; k++) {
            for (String[] e : f) cp(pass, "CAR-NO-" + k + e[0], w1, e[1], k);
            cp(pass, "DATE-END-CAR-REV-" + k, w1, "DATE-END-CAR-REV-X", k);
            cp(pass, "TIME-END-CAR-" + k, w1, "TIME-END-CAR-X", k);
            cp(pass, "ORIENTATION-" + k, w1, "VAGen_ORIENTATION", k);
        }
    }

    /** VHCM01IS-MOVE-HRSH: VHCM01IW-2's service history (new train order) into SVR-REC */
    private void moveHrsH() {
        String[][] f = {{"-END-HRS-SVC", "CAR-END-HRS-SRV-X"}, {"-END-MIN-SVC", "CAR-END-MIN-SRV-X"}, {"-MID-HRS-SVC", "CAR-MID-HRS-SRV-X"},
                {"-MID-MIN-SVC", "CAR-MID-MIN-SRV-X"}, {"-PRV-HRS", "CAR-CUM-HRS-SRV-X"}, {"-PRV-MIN", "CAR-CUM-MIN-SRV-X"},
                {"-CUR-HRS", "CAR-CUR-HRS-SRV-X"}, {"-CUR-MIN", "CAR-CUR-MIN-SRV-X"}, {"-DATE-REV", "DATE-REV-X"}};
        for (int k = 1; k <= 10; k++) {
            for (String[] e : f) cp(svr, "CAR-NO-" + k + e[0], w2, e[1], k);
            cp(svr, "HIST-CAR-NO-" + k, w2, "CAR-NO-SRV-X", k);
        }
    }

    // ---- Combine ---------------------------------------------------------------------------------------------------------

    /**
     * VHCM01IS-PROCESS: both trains read again (VHCM018; the yard train with VHCM014, PSEU); unchanged, the new train
     * checked and combined (CT-2)
     */
    private void process() {
        conMsg.set("CON-MSG-1", " ");
        cp(cm18Crit, "CON-NO", iw, "COMBINE-TRAIN");
        cp(cm18Crit, "DATE-INSRV-REV", pass, "DATE-REV");
        calls.call("VHCM018", cm18Crit, cm18Data);
        if (calls.done() && is(cm18Crit, "NO-RECORD-FOUND", "N")) {
            if (is(cm18Data, "CON-STAT", "OUT") || is(cm18Data, "CON-STAT", "SWP") || is(cm18Data, "CON-STAT", "CON")) {
                conMsg.set("CON-MSG-1", "Train Configuration has been changed, Updates NOT made");
                return;
            } else if ((is(cm18Data, "CON-STAT", "SRV") || is(cm18Data, "CON-STAT", "CAR")) && changed(cm18Data, left)) {
                conMsg.set("CON-MSG-1", "Train Configuration has been changed, Updates NOT made");
                return;
            }
        }
        conMsg.set("CON-MSG-1", " ");
        cp(cm18Crit, "CON-NO", iw, "TRAIN");
        cp(cm18Crit, "DATE-INSRV-REV", pass, "DATE-REV");
        calls.call("VHCM018", cm18Crit, cm18Data);
        if (calls.done() && is(cm18Crit, "NO-RECORD-FOUND", "N")) {
            if (is(cm18Data, "CON-STAT", "OUT") || is(cm18Data, "CON-STAT", "SWP") || is(cm18Data, "CON-STAT", "CON")) {
                pseu();
            } else if ((is(cm18Data, "CON-STAT", "SRV") || is(cm18Data, "CON-STAT", "CAR")) && changed(cm18Data, righ)) {
                conMsg.set("CON-MSG-1", "Train Configuration has been changed, Updates NOT made");
                return;
            }
        }
        if (is(conMsg, "CON-MSG-1", " ")) ct2();
    }

    /** a program's CAR-NO[1..10] differ from the side's CAR-NO-1..10 */
    private static boolean changed(Mem data, Mem side) {
        for (int k = 1; k <= 10; k++) if (!Mem.eq(data.at("CAR-NO", k), side.at("CAR-NO-" + k))) return true;
        return false;
    }

    /** VHCM01IS-PSEU: the yard train's cars (VHCM014) changed: "Train Configuration has been changed" */
    private void pseu() {
        cm14Crit.clear();
        cp(cm14Crit, "CON-NO", iw, "TRAIN");
        calls.call("VHCM014", cm14Crit, cm14Data);
        if (calls.done() && changed(cm14Data, righ)) conMsg.set("CON-MSG-1", "Train Configuration has been changed, Updates NOT made");
    }

    /** VHCM01IS-CT-2: the new train: one of the two (COMBINE), or a train out of service / swapped (VHCM011) */
    private void ct2() {
        status.clear();
        trig.set("CAR-ERROR", " ");
        if (is(trig, "TRAIN-STAT-ERROR", "Y")) {
            conMsg.set("CON-MSG-1", "CONSIST STATUS ERROR");
            cp(conMsg, "CON-MESSAGE", iw, "TRAIN");
            cp(conMsg, "CON-MSG-1-X", conMsg, "CON-MESSAGE");
            conMsg.set("CON-MSG-1-XX", "-CONSIST STATUS ERROR");
            trig.set("TRAIN", "Y");
            return;
        }
        trig.set("NEW-TRAIN-NOT-INSRV", " ");
        trig.set("NEW-TRAIN-ERROR", " ");
        trig.set("NEW-TRAIN-ERROR", " ");
        trig.set("CAR-ERROR", " ");
        trig.set("NEW-TRAIN-STAT-ERROR", "  ");
        trig.set("NEW-TRAIN-EXIST", "  ");
        trig.set("NEW-TRAIN-NUMERIC-ERR", "  ");
        trig.set("NEW-TRAIN-BLANK-ERR", " ");
        if (Mem.eq(iw.at("NEW-TRAIN"), iw.at("COMBINE-TRAIN"))) {
            cp(cm15Crit, "DASH-NO", vehL, "DASH-NO");
            combineTrains();
            return;
        }
        if (Mem.eq(iw.at("NEW-TRAIN"), iw.at("TRAIN")) && !is(mt, "PSEUDO-SW", "Y")) {
            cp(cm15Crit, "DASH-NO", vehR, "DASH-NO");
            combineTrains();
            return;
        }
        if (!is(iw, "NEW-TRAIN", " ")) {
            if (numeric(iw.at("NEW-TRAIN")) && Mem.compare(iw.at("NEW-TRAIN-X"), 99) > 0 && Mem.compare(iw.at("NEW-TRAIN-X"), 1000) < 0) {
                cp(cm11Crit, "CON-NO", iw, "NEW-TRAIN");
                cp(cm11Crit, "DATE-INSRV-REV", pass, "DATE-REV");
                calls.call("VHCM011", cm11Crit, cm11Data);
                if (calls.done() && is(cm11Crit, "NO-RECORD-FOUND", "N")) {
                    cp(cm15Crit, "DATE-INSRV-REV", cm11Data, "DATE-INSRV-REV");
                    cp(cm15Crit, "TIME-INSRV-X", cm11Data, "TIME-INSRV");
                    cp(cm15Crit, "CON-NO", iw, "NEW-TRAIN");
                    if (is(cm11Data, "CON-STAT", "OUT") || is(cm11Data, "CON-STAT", "SWP")) {
                        cm15Crit.set("DASH-NO", cm11Data.num("MAX-DASH-NO").add(ONE));
                        combineTrains();
                    } else if (is(cm11Data, "CON-STAT", "CAR") || is(cm11Data, "CON-STAT", "CON")) {
                        trig.set("NEW-TRAIN-TRBL", "Y");
                        trig.set("NEW-TRAIN-ERROR", "Y");
                    } else if (is(cm11Data, "CON-STAT", "SRV")) {
                        trig.set("NEW-TRAIN-ERROR", "Y");
                        trig.set("NEW-TRAIN-EXIST", "Y");
                    } else {
                        trig.set("NEW-TRAIN-STAT-ERROR", "Y");
                        trig.set("NEW-TRAIN-ERROR", "Y");
                    }
                } else if (calls.done() && is(cm11Crit, "NO-RECORD-FOUND", "Y")) {
                    trig.set("NEW-TRAIN-NOT-EXIST", "Y");
                    trig.set("NEW-TRAIN-ERROR", "Y");
                }
            } else {
                trig.set("NEW-TRAIN-NUMERIC-ERR", "Y");
                trig.set("NEW-TRAIN-ERROR", "Y");
            }
        } else {
            trig.set("NEW-TRAIN-BLANK-ERR", "Y");
            trig.set("NEW-TRAIN-ERROR", "Y");
        }
        newTrainMessages();
    }

    /** VHCM01IS-NTRAN-MSG: the new train's message (it sets back the combine train's triggers, not its own) */
    private void newTrainMessages() {
        String[][] m = {{"NEW-TRAIN-NOT-INSRV", "CONSIST NOT IN SERVICE", "CON-NOT-INSRV", "-CONSIST NOT IN SERVICE"},
                {"NEW-TRAIN-STAT-ERROR", "CONSIST STATUS ERROR", "CON-STAT-ERROR", "-CONSIST STATUS ERROR"},
                {"NEW-TRAIN-NUMERIC-ERR", "CONSIST NUMERIC ERROR", "CON-NUMERIC-ERR", "-CONSIST MUST BE > 99 OR CANNOT BE SAME AS COMBINE TRAIN NO"},
                {"NEW-TRAIN-EXIST", "CONSIST EXIST", "CON-NOT-EXIST", "-CONSIST IN SERVICE"}};
        for (String[] e : m) {
            if (!is(trig, e[0], "Y")) continue;
            conMsg.set("CON-MSG-1", e[1]);
            trig.set(e[2], " ");
            cp(conMsg, "CON-MESSAGE", iw, "NEW-TRAIN");
            cp(conMsg, "CON-MSG-1-X", conMsg, "CON-MESSAGE");
            conMsg.set("CON-MSG-1-XX", e[3]);
            trig.set("NEW-TRAIN", "Y");
        }
        if (is(trig, "NEW-TRAIN-BLANK-ERR", "Y")) {
            conMsg.set("CON-MSG-1", "NEW TRAIN CANNOT BE BLANK");
            trig.set("NEW-TRAIN", "Y");
        }
        if (is(trig, "COMPL-CLEAR", "Y")) {
            trig.set("COMPL-CLEAR", " ");
            cleared("NEW-TRAIN");
            trig.set("NEW-TRAIN", "Y");
        }
    }

    /**
     * VHCM01IS-COMBINE: both trains still in service (CK-CONG) and the time after both in-service times (CK-OSRV): the
     * cars, the location and the time checked, then OTIME; otherwise CONG-MSG
     */
    private void combineTrains() {
        ckCong();
        ckOsrv();
        if (is(iw, "LEFT-CONG", "Y") && is(iw, "RIGH-CONG", "Y") && !is(trig, "TIME-OUT-ERR-LEFT", "Y") && !is(trig, "TIME-OUT-ERR-RIGH", "Y")) {
            validCar();
            validYrd();
            convTime();
            if (!is(trig, "TIME-ERROR-X", "Y") && !is(trig, "YARD-ERROR", "Y") && !is(trig, "TRAIN-STAT-ERROR", "Y")
                    && !is(trig, "CAR-TYPE-ERROR", "Y") && !is(trig, "CAR-ERROR", "Y")) {
                otime();
            }
        } else {
            congMsg();
        }
    }

    /** VHCM01IS-CK-CONG: LEFT-CONG / RIGH-CONG "Y" when the train is still SRV / CAR (the yard train: VHCM016 finds it) */
    private void ckCong() {
        iw.set("LEFT-CONG", " ");
        cp(cm11Crit, "CON-NO", iw, "COMBINE-TRAIN");
        cp(cm11Crit, "DATE-INSRV-REV", pass, "DATE-REV");
        calls.call("VHCM011", cm11Crit, cm11Data);
        iw.set("LEFT-CONG", is(cm11Data, "CON-STAT", "SRV") || is(cm11Data, "CON-STAT", "CAR") ? "Y" : "N");
        iw.set("RIGH-CONG", " ");
        if (!is(righ, "PSEUDO-CAR-SW", "Y")) {
            cp(cm11Crit, "CON-NO", iw, "TRAIN");
            cp(cm11Crit, "DATE-INSRV-REV", pass, "DATE-REV");
            calls.call("VHCM011", cm11Crit, cm11Data);
            iw.set("RIGH-CONG", is(cm11Data, "CON-STAT", "SRV") || is(cm11Data, "CON-STAT", "CAR") ? "Y" : "N");
        } else {
            cp(cm16Crit, "CON-NO", iw, "TRAIN");
            calls.call("VHCM016", cm16Crit);
            iw.set("RIGH-CONG", Mem.eq(cm16Crit.at("DISTINCT-CON-NO"), iw.at("TRAIN")) ? "Y" : "N");
        }
    }

    /** VHCM01IS-CK-OSRV: the out-of-service time against each train's in-service time (OSRV-TIMX) */
    private void ckOsrv() {
        cp(pass, "TIME-INSRV-X", left, "TIME-INSRV-X");
        trig.set("TIME-OUT-ERR-LEFT", " ");
        trig.set("TIME-OUT-ERR-RIGH", " ");
        osrvTimx();
        cp(trig, "TIME-OUT-ERR-LEFT", trig, "TIME-OUT-ERR");
        if (is(trig, "TIME-OUT-ERR-LEFT", "Y")) {
            cp(timeMsg, "MSG-4-1", iw, "COMBINE-TRAIN");
            timeMsg.set("MSG-4-2", " - TIME SHOULD BE >= IN SERVICE TIME");
            cp(timeMsg, "MSG-1", timeMsg, "MSG-4");
        }
        if (!is(righ, "PSEUDO-CAR-SW", "Y")) {
            cp(pass, "TIME-INSRV-X", righ, "TIME-INSRV-X");
            osrvTimx();
            cp(trig, "TIME-OUT-ERR-RIGH", trig, "TIME-OUT-ERR");
            if (is(trig, "TIME-OUT-ERR-RIGH", "Y")) {
                cp(timeMsg, "MSG-4-1", iw, "TRAIN");
                timeMsg.set("MSG-4-2", " - TIME SHOULD BE >= IN SERVICE TIME");
                cp(timeMsg, "MSG-1", timeMsg, "MSG-4");
            }
        }
    }

    /** VHCM01IS-CONG-MSG: "nnn - CONFIGURATION HAS CHANGED, CANNOT COMBINE" for each train no longer in service */
    private void congMsg() {
        if (!is(iw, "LEFT-CONG", "Y")) {
            cp(conMsg, "CON-MSG-5-1", iw, "COMBINE-TRAIN");
            conMsg.set("CON-MSG-5-2", " - CONFIGURATION HAS CHANGED, CANNOT COMBINE");
        } else {
            conMsg.set("CON-MSG-5-1", " ");
            conMsg.set("CON-MSG-5-2", " ");
        }
        if (!is(iw, "RIGH-CONG", "Y")) {
            cp(conMsg, "CON-MSG-5-3", iw, "TRAIN");
            conMsg.set("CON-MSG-5-4", " - CONFIGURATION HAS CHANGED, CANNOT COMBINE");
        } else {
            conMsg.set("CON-MSG-5-3", " ");
            conMsg.set("CON-MSG-5-4", " ");
        }
        cp(conMsg, "CON-MSG-1", conMsg, "CON-MSG-5");
    }

    /** VHCM01IS-VALID-CAR: no A1 / A2 in the middle of the new train; the new train's types and numbers into PASSVALUE */
    private void validCar() {
        cp(pass, "LAST-CAR-NO", iw, "TOTAL-CAR-COUNT");
        cp(pass, "CON-SIZE", iw, "TOTAL-CAR-COUNT");
        trig.set("CAR-TYPE-ERROR", " ");
        iw.set("COUNTER", 2);
        int turns = 0;
        while (Mem.compare(iw.at("COUNTER"), pass.at("LAST-CAR-NO")) < 0) {
            if (++turns > ENDLESS) throw endless();
            int i = n(iw, "COUNTER");
            if (Mem.eq(w1.at("CAR-TYPE-X", i), "A1") || Mem.eq(w1.at("CAR-TYPE-X", i), "A2")) {
                trig.set("CAR-TYPE-ERROR", "Y");
                cp(trig, "CAR-TYPE-ERR-NO", w1, "CAR-NO-X", i);
                ctypeMsg();
            }
            iw.set("COUNTER", iw.num("COUNTER").add(ONE));
        }
        for (int k = 1; k <= 10; k++) cp(pass, "CAR-TYPE-" + k, w1, "CAR-TYPE-X", k);
        for (int k = 1; k <= 10; k++) cp(pass, "CAR-NO-" + k, w1, "CAR-NO-X", k);
    }

    /** VHCM01IS-CTYPE-MSG */
    private void ctypeMsg() {
        if (is(trig, "CAR-TYPE-ERROR", "Y")) {
            conMsg.set("CON-MSG-1", "MID CAR TYPE ERROR");
            cp(conMsg, "CON-MESSAGE", trig, "CAR-TYPE-ERR-NO");
            cp(conMsg, "CON-MSG-1-X", conMsg, "CON-MESSAGE");
            conMsg.set("CON-MSG-1-XX", "-MID CAR TYPE ERROR");
        }
    }

    /** VHCM01IS-VALID-YRD: the combine location not blank and one of VHCM017's (VLD-YRD1) */
    private void validYrd() {
        trig.set("WHERE-SW", "N");
        trig.set("YARD-ERROR", "N");
        if (is(iw, "YARD-LOC", " ")) {
            trig.set("YARD-LOC-BLANK", "Y");
            trig.set("YARD-ERROR", "Y");
            conMsg.set("CON-MSG-1", "COMBINE LOC CANNOT BE BLANK");
        } else {
            vldYrd1();
        }
    }

    /** VHCM01IS-VLD-YRD1 */
    private void vldYrd1() {
        iw.set("YARD-COUNTER", 1);
        trig.set("SAME-YRD-LOC", "N");
        int turns = 0;
        while (Mem.compare(iw.at("YARD-COUNTER"), cm17Crit.at("YRD-IDX")) <= 0) {
            if (++turns > ENDLESS) throw endless();
            if (Mem.eq(iw.at("YARD-LOC"), cm17Data.at("COMB-LOC", n(iw, "YARD-COUNTER")))) {
                trig.set("SAME-YRD-LOC", "Y");
                return;
            }
            iw.set("YARD-COUNTER", iw.num("YARD-COUNTER").add(ONE));
        }
        if (Mem.compare(iw.at("YARD-COUNTER"), cm17Crit.at("YRD-IDX")) > 0 && is(trig, "SAME-YRD-LOC", "N")) {
            trig.set("YARD-ERROR", "Y");
            conMsg.set("CON-MSG-1", "INVALID YARD LOCATION");
        }
    }

    /** VHCM01IS-CONV-TIME: the time typed (hhmm, hh.mm or hh:mm, seconds optional) as HH:MM:SS into TIME-OUTSRV */
    private void convTime() {
        trig.set("TIME-ERROR-X", "N");
        if (!is(ws15, "TIME-IN", " ")) {
            boolean sep = is(ws15, "POS6", ".") || is(ws15, "POS6", ":");
            if (!sep) {
                cp(ws15, "HOURS1", ws15, "POS8");
                cp(ws15, "HOURS2", ws15, "POS7");
                ws15.set("COLON", ":");
                cp(ws15, "MINUTES1", ws15, "POS6");
                cp(ws15, "MINUTES2", ws15, "POS5");
                ws15.set("COLON2", ":");
                cp(ws15, "SEC1", ws15, "POS2");
                cp(ws15, "SEC2", ws15, "POS1");
            }
            if (is(ws15, "POS6", ".") || is(ws15, "POS6", ":")) {
                cp(ws15, "HOURS1", ws15, "POS8");
                cp(ws15, "HOURS2", ws15, "POS7");
                ws15.set("COLON", ":");
                cp(ws15, "MINUTES1", ws15, "POS5");
                cp(ws15, "MINUTES2", ws15, "POS4");
                ws15.set("COLON2", ":");
                cp(ws15, "SEC1", ws15, "POS2");
                cp(ws15, "SEC2", ws15, "POS1");
            }
            if (is(ws15, "SEC1", " ")) ws15.set("SEC1", "0");
            if (is(ws15, "SEC2", " ")) ws15.set("SEC2", "0");
            if (is(ws15, "HOURS1", " ")) ws15.set("HOURS1", "0");
            cp(iw, "TIME-OUTSRV", ws15, "TIME-OUT");
            validTme();
        } else {
            trig.set("TIME-ERROR", "Y");
            trig.set("TIME-ERROR-X", "Y");
            timeMsg.set("MSG-1", "TIME CANNOT BE BLANK");
        }
    }

    /** VHCM01IS-VALID-TME: hours 00..23 and minutes 00..59, digits */
    private void validTme() {
        cp(iw, "TIME-OUTSRV-HH-X", iw, "TIME-OUTSRV-HH");
        cp(iw, "TIME-OUTSRV-MM-X", iw, "TIME-OUTSRV-MM");
        cp(iw, "TIME-OUTSRV-HH-Y", iw, "TIME-OUTSRV-HH");
        cp(iw, "TIME-OUTSRV-MM-Y", iw, "TIME-OUTSRV-MM");
        if (numeric(iw.at("TIME-OUTSRV-HH"))) {
            if (Mem.compare(iw.at("TIME-OUTSRV-HH-X"), 0) < 0 || Mem.compare(iw.at("TIME-OUTSRV-HH-X"), 23) > 0) {
                timeError("TIME-OUT-RANGE");
            } else if (numeric(iw.at("TIME-OUTSRV-MM"))) {
                if (Mem.compare(iw.at("TIME-OUTSRV-MM-X"), 0) < 0 || Mem.compare(iw.at("TIME-OUTSRV-MM-X"), 59) > 0) timeError("TIME-OUT-RANGE");
            } else {
                timeError("TIME-NOT-NUMERIC");
            }
        } else {
            timeError("TIME-NOT-NUMERIC");
        }
        timeMessages();
    }

    private void timeError(String what) {
        trig.set(what, "Y");
        trig.set("TIME-ERROR", "Y");
        trig.set("TIME-ERROR-X", "Y");
    }

    /** VHCM01IS-TIME-MSG */
    private void timeMessages() {
        if (is(trig, "TIME-NOT-NUMERIC", "Y")) {
            timeMsg.set("MSG-1", "TIME  SHOULD BE NUMERIC");
            trig.set("TIME-NOT-NUMERIC", " ");
        }
        if (is(trig, "TIME-OUT-RANGE", "Y")) {
            timeMsg.set("MSG-1", "TIME HOURS SHOULD BETWEEN 00-23, TIME MINUTES SHOULD BETWEEN 00-59");
            trig.set("TIME-OUT-RANGE", " ");
        }
        if (is(trig, "TIME-OUT-ERROR", "Y")) {
            timeMsg.set("MSG-3", "Out-of-Service time must be greater than In-Service time");
            cp(timeMsg, "MSG-3-XX-1", iw, "TIME-INSRV-HH-Y");
            timeMsg.set("MSG-3-XX-2", ":");
            cp(timeMsg, "MSG-3-XX-3", iw, "TIME-INSRV-MM-Y");
            cp(timeMsg, "MSG-1", timeMsg, "MSG-3");
            trig.set("TIME-OUT-ERROR", " ");
        }
    }

    /** VHCM01IS-OTIME: the run times (RUN-TIME), each car's hours (VALD-CAR), then the combine (UPD-CON) */
    private void otime() {
        cp(pass, "TIME-INSRV", cm11Data, "TIME-INSRV");
        runTime();
        valdCar();
        if (!is(trig, "CAR-ERROR", "Y")) updCon();
    }

    /** VHCM01IS-RUN-TIME: each train's run time (in service to out of service, the revenue day starting at TIME-REV-START) */
    private void runTime() {
        plus24(iw, "TIME-OUTSRV-HH-Y");
        plus24(iw, "TIME-INSRV-HH-Y");
        runTime(left);
        runTime(righ);
    }

    private void runTime(Mem p) {
        cp(p, "WS-TIME-OUTSRV-HH", iw, "TIME-OUTSRV-HH-Y");
        cp(p, "WS-TIME-OUTSRV-MM", iw, "TIME-OUTSRV-MM-Y");
        cp(p, "WS-TIME-OUTSRV-SS", iw, "TIME-OUTSRV-SS");
        cp(p, "WS-TIME-INSRV-HH", p, "TIME-INSRV-HH");
        cp(p, "WS-TIME-INSRV-MM", p, "TIME-INSRV-MM");
        cp(p, "WS-TIME-INSRV-SS", p, "TIME-INSRV-SS");
        dayStart(p, "WS-TIME-OUTSRV-HH", "WS-TIME-OUTSRV-MM");
        dayStart(p, "WS-TIME-INSRV-HH", "WS-TIME-INSRV-MM");
        diff(p, "WS-TIME-OUTSRV-HH", "WS-TIME-OUTSRV-MM", "WS-TIME-INSRV-HH", "WS-TIME-INSRV-MM", "DIFF-HH", "DIFF-MM", true);
        cp(conMsg, "CON-MSG-HH", p, "DIFF-HH");
        cp(conMsg, "CON-MSG-MM", p, "DIFF-MM");
    }

    /** a time before the revenue day's start (TIME-REV-START) counts as the next day: hours + 24 */
    private static void dayStart(Mem p, String hh, String mm) {
        if (Mem.compare(p.at(hh), p.at("TIME-REV-START-HH")) < 0) {
            p.set(hh, p.num(hh).add(BigDecimal.valueOf(24)));
        } else if (Mem.compare(p.at(hh), p.at("TIME-REV-START-HH")) == 0 && Mem.compare(p.at(mm), p.at("TIME-REV-START-MM")) < 0) {
            p.set(hh, p.num(hh).add(BigDecimal.valueOf(24)));
        }
    }

    /**
     * the hours and minutes from (fromHh:fromMm) to (toHh:toMm) into (dHh, dMm), as RUN-TIME and SPLIT-TME work it out:
     * minutes borrowed from the hours; a negative span turned round ({@code negate}: both parts times -1)
     */
    private static void diff(Mem p, String toHh, String toMm, String fromHh, String fromMm, String dHh, String dMm, boolean negate) {
        if (Mem.compare(p.at(toMm), p.at(fromMm)) < 0) {
            p.set(toMm, p.num(toMm).add(BigDecimal.valueOf(60)));
            p.set(toHh, p.num(toHh).subtract(ONE));
        }
        if (Mem.compare(p.at(toHh), p.at(fromHh)) >= 0) {
            p.set(dHh, p.num(toHh).subtract(p.num(fromHh)));
            p.set(dMm, p.num(toMm).subtract(p.num(fromMm)));
        } else if (Mem.compare(p.at(toHh), p.at(fromHh)) < 0) {
            if (Mem.compare(p.at(toMm), 59) > 0) {
                p.set(toMm, p.num(toMm).subtract(BigDecimal.valueOf(60)));
                p.set(toHh, p.num(toHh).add(ONE));
            }
            if (Mem.compare(p.at(fromMm), p.at(toMm)) < 0) {
                p.set(fromMm, p.num(fromMm).add(BigDecimal.valueOf(60)));
                p.set(fromHh, p.num(fromHh).subtract(ONE));
            }
            p.set(dHh, p.num(toHh).subtract(p.num(fromHh)));
            p.set(dMm, p.num(toMm).subtract(p.num(fromMm)));
            if (negate) {
                p.set(dHh, p.num(dHh).negate());
                p.set(dMm, p.num(dMm).negate());
            }
        }
    }

    /** VHCM01IS-VALD-CAR: CAL n .. CAL1 for the new train's n (2..10) cars */
    private void valdCar() {
        for (int n = 10; n >= 2; n--) {
            if (Mem.eq(pass.at("LAST-CAR-NO"), n)) {
                for (int k = n; k >= 1; k--) cal(k);
                return;
            }
        }
    }

    /**
     * VHCM01IS-CAL1 .. -CAL10: car k's end / middle car, brake-in, cumulative, PM and service hours, its state, and
     * (as the EGL copies differ) its duplicate, ATO and train incident checks
     */
    private void cal(int k) {
        String c = "CAR-NO-" + k;
        pass.set("END-CAR-HRS", 0);
        pass.set("END-CAR-MIN", 0);
        cp(pass, "CAR-LR", pass, "CAR-LR-X", k);
        if (k == 1 || k == 10 || Mem.eq(pass.at("LAST-CAR-NO"), k) || Mem.eq(left.at("CON-SIZE"), k)) {
            pass.set("END-CAR-SW", "Y");
            pass.set("MID-CAR-SW", "N");
        } else {
            pass.set("END-CAR-SW", "N");
            pass.set("MID-CAR-SW", "Y");
        }
        boolean cab = cabType(pass.at("CAR-TYPE-" + k));
        if (cab) {
            cp(pass, "END-CAR-HRS", pass, c + "-END-HRS");
            cp(pass, "END-CAR-MIN", pass, c + "-END-MIN");
            cp(pass, "MID-CAR-HRS", pass, c + "-MID-HRS");
            cp(pass, "MID-CAR-MIN", pass, c + "-MID-MIN");
            cp(pass, "DATE-END-CAR-REV", pass, "DATE-END-CAR-REV-" + k);
            cp(pass, "TIME-END-CAR", pass, "TIME-END-CAR-" + k);
            cCar();
            cp(pass, c + "-END-HRS", pass, "END-CAR-HRS");
            cp(pass, c + "-END-MIN", pass, "END-CAR-MIN");
            cp(pass, c + "-MID-HRS", pass, "MID-CAR-HRS");
            cp(pass, c + "-MID-MIN", pass, "MID-CAR-MIN");
            brakeIn(c);
        } else if (is(pass, "CAR-NO-" + (k == 4 ? 1 : k) + "-WAR-IND", "Y")) {
            brakeIn(c);
        }
        cp(pass, "CUM-HRS", pass, c + "-CUM-HRS");
        cp(pass, "CUM-MIN", pass, c + "-CUM-MIN");
        cp(svr, c + "-PRV-HRS", pass, c + "-CUM-HRS");
        cp(svr, c + "-PRV-MIN", pass, c + "-CUM-MIN");
        accuTime();
        cp(pass, c + "-CUM-HRS", pass, "CUM-HRS");
        cp(pass, c + "-CUM-MIN", pass, "CUM-MIN");
        cp(pass, "HRS-TO-NEXT-PM", pass, c + "-NEXT-PM");
        cp(pass, "HRS-FROM-LAST-PM", pass, c + "-FROM-PM");
        cp(pass, "HRS-TO-NEXT-PM-MAX", pass, c + "-MAX-PM");
        pmHrs();
        cp(pass, c + "-NEXT-PM", pass, "HRS-TO-NEXT-PM");
        cp(pass, c + "-FROM-PM", pass, "HRS-FROM-LAST-PM");
        cp(pass, "VEH-STAT", pass, c + "-VEH-STAT");
        cp(pass, "VEH-STAT-PREV", pass, c + "-VEH-STAT-PREV");
        cp(pass, "CAR-NO-INCD", pass, c);
        cp(pass, "HOME-YRD", pass, c + "-HOME-YRD");
        cp(pass, "CAR-NO", pass, c);
        pass.set("NO-GO-IND", "N");
        vehStatus();
        if (is(pass, "PSEUDO-CAR-" + k + "-SW", "Y")) {
            if (!is(pass, "VEH-STAT", "GO") && !is(pass, "VEH-STAT", "USABLE") && !is(pass, "VEH-STAT", "ERROR")) {
                cp(status, "CAR-STATUS-" + k, pass, "VEH-STAT");
                trig.set("CAR10-NO-GO", "Y");
                trig.set("CAR-ERROR", "Y");
                conMsg.set("CON-MSG-6-1", "CAR NO " + k + " PSEUDO VEH-STAT ERROR");
            }
        }
        cp(pass, c + "-NO-GO", pass, "NO-GO-IND");
        pass.set(c + "-STAT-CHG", is(pass, "STAT-CHG-SW", "Y") ? "Y" : "N");
        cp(pass, c + "-VEH-STAT", pass, "VEH-STAT");
        cp(pass, c + "-VEH-STAT-PREV", pass, "VEH-STAT-PREV");
        if (cabType(pass.at("CAR-TYPE-" + k))) {
            cp(svr, "END-CAR-HRS-HIST", svr, c + "-END-HRS-SVC");
            cp(svr, "END-CAR-MIN-HIST", svr, c + "-END-MIN-SVC");
            cp(svr, "MID-CAR-HRS-HIST", svr, c + "-MID-HRS-SVC");
            cp(svr, "MID-CAR-MIN-HIST", svr, c + "-MID-MIN-SVC");
            svcHist();
            cp(svr, c + "-END-HRS-SVC", svr, "END-CAR-HRS-HIST");
            cp(svr, c + "-END-MIN-SVC", svr, "END-CAR-MIN-HIST");
            cp(svr, c + "-MID-HRS-SVC", svr, "MID-CAR-HRS-HIST");
            cp(svr, c + "-MID-MIN-SVC", svr, "MID-CAR-MIN-HIST");
        }
        cp(svr, "CURR-CAR-HRS", svr, c + "-CUR-HRS");
        cp(svr, "CURR-CAR-MIN", svr, c + "-CUR-MIN");
        svcHit1();
        cp(svr, c + "-CUR-HRS", svr, "CURR-CAR-HRS");
        cp(svr, c + "-CUR-MIN", svr, "CURR-CAR-MIN");
        pass.set("CAR-NOT-EXIST", "N");
        cm15Crit.set("ORIENTATION-" + k, " ");
        if (k == 1 || k == 10) {
            atoAndIncident(k);
        } else if (k <= 4) {
            if (Mem.eq(pass.at("LAST-CAR-NO"), k) && numeric(car.at("CAR-NO" + k))) {
                boolean dup = Mem.eq(car.at("CAR-NO" + k), car.at("CAR-NO1"));
                if (k >= 3) dup |= Mem.eq(car.at("CAR-NO" + k), car.at("CAR-NO2"));
                if (k == 4) dup |= Mem.eq(car.at("CAR-NO4"), car.at("CAR-NO-3"));
                if (dup) {
                    trig.set("DUPL-CAR" + k, "Y");
                    trig.set("CAR-ERROR", "Y");
                } else if (is(pass, "END-CAR-SW", "Y")) {
                    atoAndIncident(k);
                }
            }
        } else if (is(pass, "END-CAR-SW", "Y")) {
            atoAndIncident(k);
        }
    }

    /** a cab car type: C1, C2, D1 or L1 */
    private static boolean cabType(Mem.Ref type) {
        return Mem.eq(type, "C1") || Mem.eq(type, "C2") || Mem.eq(type, "D1") || Mem.eq(type, "L1");
    }

    /** CALk's brake-in hours: BRK-HRS on the car's values */
    private void brakeIn(String c) {
        cp(pass, "BRK-IN-HRS", pass, c + "-BRK-HRS");
        cp(pass, "BRK-IN-HRS-MAX", pass, c + "-MAX-BRK");
        brkHrs();
        cp(pass, c + "-BRK-HRS", pass, "BRK-IN-HRS");
    }

    /** CALk's last check: a cab car without ATO, else a car with a train incident (VHCM01IW-1 row k) */
    private void atoAndIncident(int k) {
        if (cabType(w1.at("CAR-TYPE", k)) && !Mem.eq(w1.at("ATO-PRESENT-IND", k), "Y")) {
            trig.set("TYPE-ERROR-CAR" + k, "Y");
            trig.set("CAR-ERROR", "Y");
            conMsg.set("CON-MSG-6-1", "CAR NO " + k + " ATO PRESENT IND NOT = Y");
        } else if (Mem.eq(w1.at("TRAIN-INCD-IND", k), "Y")) {
            trig.set("CAR" + k + "-NO-GO-TI", "Y");
            trig.set("CAR-ERROR", "Y");
            conMsg.set("CON-MSG-6-1", "CAR NO " + k + " HAS TRAIN INCIDENT");
            status.set("CAR-STATUS-" + k, Mem.eq(w1.at("CAR-STAT", 1), "NO GO") ? "NO TI" : "GO TI");
        } else {
            trig.set("CAR" + k + "-LOC-HI", "Y");
            trig.set("CAR" + k + "-LOC-HI", "Y");
        }
    }

    /** VHCM01IS-C-CAR: an end car's split hours (SPLIT) when it has a split date, else its run time added */
    private void cCar() {
        trig.set("YES-SPLIT", "N");
        cp(pass, "WS-DATE-END-CAR-REV-YY", pass, "DATE-END-CAR-REV-YY");
        cp(pass, "WS-DATE-END-CAR-REV-MM", pass, "DATE-END-CAR-REV-MM");
        cp(pass, "WS-DATE-END-CAR-REV-DD", pass, "DATE-END-CAR-REV-DD");
        if (numeric(pass.at("WS-DATE-END-CAR-REV"))) {
            trig.set("YES-SPLIT", "Y");
            split();
        } else {
            cp(pass, "DATE-END-CAR-REV-X", pass, "DATE-END-CAR-REV");
            cp(pass, "WS-DATE-END-CAR-REV-YY", pass, "DATE-END-CAR-REV-YY-X");
            cp(pass, "WS-DATE-END-CAR-REV-MM", pass, "DATE-END-CAR-REV-MM-X");
            cp(pass, "WS-DATE-END-CAR-REV-DD", pass, "DATE-END-CAR-REV-DD-X");
            if (numeric(pass.at("WS-DATE-END-CAR-REV"))) {
                split();
                trig.set("YES-SPLIT", "Y");
            } else {
                if (is(pass, "END-CAR-SW", "Y")) addSide(pass, "END-CAR-HRS", "END-CAR-MIN");
                if (is(pass, "MID-CAR-SW", "Y")) addSide(pass, "MID-CAR-HRS", "MID-CAR-MIN");
            }
        }
    }

    /** hours / minutes + the car's train's run time (PASS-LEFT or PASS-RIGH by CAR-LR), minutes over 59 carried */
    private void addSide(Mem to, String hrs, String min) {
        Mem side = is(pass, "CAR-LR", "L") ? left : righ;
        to.set(hrs, to.num(hrs).add(side.num("DIFF-HH")));
        to.set(min, to.num(min).add(side.num("DIFF-MM")));
        carry(to, hrs, min);
    }

    /** {@code if (MIN > 59) HRS + 1, MIN - 60} */
    private static void carry(Mem r, String hrs, String min) {
        if (Mem.compare(r.at(min), 59) > 0) {
            r.set(hrs, r.num(hrs).add(ONE));
            r.set(min, r.num(min).subtract(BigDecimal.valueOf(60)));
        }
    }

    /** VHCM01IS-SPLIT: the split times added to the end and middle car hours */
    private void split() {
        splitTme();
        pass.set("END-CAR-HRS", pass.num("END-CAR-HRS").add(pass.num("DIFF-HH-SPLIT-END")));
        pass.set("END-CAR-MIN", pass.num("END-CAR-MIN").add(pass.num("DIFF-MM-SPLIT-END")));
        carry(pass, "END-CAR-HRS", "END-CAR-MIN");
        pass.set("MID-CAR-HRS", pass.num("MID-CAR-HRS").add(pass.num("DIFF-HH-SPLIT-MID")));
        pass.set("MID-CAR-MIN", pass.num("MID-CAR-MIN").add(pass.num("DIFF-MM-SPLIT-MID")));
        carry(pass, "MID-CAR-HRS", "MID-CAR-MIN");
    }

    /** VHCM01IS-SPLIT-TME: end car time to out of service (SPLIT-END), in service to end car time (SPLIT-MID) */
    private void splitTme() {
        cp(pass, "WS-TIME-END-CAR-HH", pass, "TIME-END-CAR-HH");
        cp(pass, "WS-TIME-END-CAR-MM", pass, "TIME-END-CAR-MM");
        cp(pass, "WS-TIME-END-CAR-SS", pass, "TIME-END-CAR-SS");
        cp(pass, "WS-TIME-OUTSRV-HH", iw, "TIME-OUTSRV-HH-Y");
        cp(pass, "WS-TIME-OUTSRV-MM", iw, "TIME-OUTSRV-MM-Y");
        cp(pass, "WS-TIME-OUTSRV-SS", iw, "TIME-OUTSRV-SS");
        cp(pass, "WS-TIME-INSRV-HH", pass, "TIME-INSRV-HH");
        cp(pass, "WS-TIME-INSRV-MM", pass, "TIME-INSRV-MM");
        cp(pass, "WS-TIME-INSRV-SS", pass, "TIME-INSRV-SS");
        diff(pass, "WS-TIME-OUTSRV-HH", "WS-TIME-OUTSRV-MM", "WS-TIME-END-CAR-HH", "WS-TIME-END-CAR-MM", "DIFF-HH-SPLIT-END", "DIFF-MM-SPLIT-END", false);
        // the second span: as diff, except the "earlier" branch carries the in-service minutes and ends with SPLIT-END = DIFF-HH * -1
        String toHh = "WS-TIME-END-CAR-HH", toMm = "WS-TIME-END-CAR-MM", fromHh = "WS-TIME-INSRV-HH", fromMm = "WS-TIME-INSRV-MM";
        if (Mem.compare(pass.at(toMm), pass.at(fromMm)) < 0) {
            pass.set(toMm, pass.num(toMm).add(BigDecimal.valueOf(60)));
            pass.set(toHh, pass.num(toHh).subtract(ONE));
        }
        if (Mem.compare(pass.at(toHh), pass.at(fromHh)) >= 0) {
            pass.set("DIFF-HH-SPLIT-MID", pass.num(toHh).subtract(pass.num(fromHh)));
            pass.set("DIFF-MM-SPLIT-MID", pass.num(toMm).subtract(pass.num(fromMm)));
        } else if (Mem.compare(pass.at(toHh), pass.at(fromHh)) < 0) {
            if (Mem.compare(pass.at(fromMm), 59) > 0) {
                pass.set(fromMm, pass.num(fromMm).subtract(BigDecimal.valueOf(60)));
                pass.set(fromHh, pass.num(fromHh).add(ONE));
            }
            if (Mem.compare(pass.at(toMm), pass.at(fromMm)) < 0) {
                pass.set(toMm, pass.num(toMm).add(BigDecimal.valueOf(60)));
                pass.set(toHh, pass.num(toHh).subtract(ONE));
            }
            pass.set("DIFF-HH-SPLIT-MID", pass.num(toHh).subtract(pass.num(fromHh)));
            pass.set("DIFF-MM-SPLIT-MID", pass.num(toMm).subtract(pass.num(fromMm)));
            pass.set("DIFF-HH-SPLIT-END", pass.num("DIFF-HH").negate());
        }
    }

    /** VHCM01IS-BRK-HRS: brake-in hours, the current service hours past the brake-in limit */
    private void brkHrs() {
        pass.set("CURR-SVC-HRS", 0);
        if (Mem.compare(pass.at("BRK-IN-HRS"), pass.at("BRK-IN-HRS-MAX")) >= 0) {
            cp(pass, "CURR-SVC-HRS", pass, "DIFF-HH");
            if (Mem.compare(pass.at("DIFF-MM"), 29) > 0) pass.set("CURR-SVC-HRS", pass.num("CURR-SVC-HRS").add(ONE));
            pass.set("CURR-SVC-HRS", pass.num("BRK-IN-HRS").subtract(pass.num("BRK-IN-HRS-MAX")));
        } else if (Mem.compare(pass.at("BRK-IN-HRS"), pass.at("BRK-IN-HRS-MAX")) < 0) {
            Mem side = is(pass, "CAR-LR", "L") ? left : righ;
            pass.set("BRK-IN-HRS", pass.num("BRK-IN-HRS").add(side.num("DIFF-HH")));
            if (Mem.compare(pass.at("DIFF-MM"), 29) > 0) pass.set("BRK-IN-HRS", pass.num("BRK-IN-HRS").add(ONE));
            if (Mem.compare(pass.at("BRK-IN-HRS"), pass.at("BRK-IN-HRS-MAX")) > 0) {
                pass.set("CURR-SVC-HRS", pass.num("BRK-IN-HRS").subtract(pass.num("BRK-IN-HRS-MAX")));
            }
        }
    }

    /** VHCM01IS-ACCU-TIME: the cumulative hours + the train's run time */
    private void accuTime() {
        addSide(pass, "CUM-HRS", "CUM-MIN");
    }

    /** VHCM01IS-PM-HRS: hours from the last PM + the run time (+1 past 29 minutes of PASSVALUE.DIFF-MM), hours to the next */
    private void pmHrs() {
        Mem side = is(pass, "CAR-LR", "L") ? left : righ;
        pass.set("HRS-FROM-LAST-PM", pass.num("HRS-FROM-LAST-PM").add(side.num("DIFF-HH")));
        if (Mem.compare(pass.at("DIFF-MM"), 29) > 0) pass.set("HRS-FROM-LAST-PM", pass.num("HRS-FROM-LAST-PM").add(ONE));
        pass.set("HRS-TO-NEXT-PM", pass.num("HRS-TO-NEXT-PM-MAX").subtract(pass.num("HRS-FROM-LAST-PM")));
    }

    /** VHCM01IS-STATUS: a car in ERROR goes back to its previous state */
    private void vehStatus() {
        if (is(pass, "VEH-STAT", "ERROR")) {
            cp(pass, "VEH-STAT", pass, "VEH-STAT-PREV");
            pass.set("VEH-STAT-PREV", " ");
            pass.set("STAT-CHG-SW", "Y");
        }
    }

    /** VHCM01IS-SVC-HIST: the service history's end / middle car hours + the split or run time */
    private void svcHist() {
        if (is(trig, "YES-SPLIT", "Y")) {
            svr.set("END-CAR-HRS-HIST", svr.num("END-CAR-HRS-HIST").add(pass.num("DIFF-HH-SPLIT-END")));
            svr.set("END-CAR-MIN-HIST", svr.num("END-CAR-MIN-HIST").add(pass.num("DIFF-MM-SPLIT-END")));
            carry(svr, "END-CAR-HRS-HIST", "END-CAR-MIN-HIST");
            svr.set("MID-CAR-HRS-HIST", svr.num("MID-CAR-HRS-HIST").add(pass.num("DIFF-HH-SPLIT-MID")));
            svr.set("MID-CAR-MIN-HIST", svr.num("MID-CAR-MIN-HIST").add(pass.num("DIFF-MM-SPLIT-MID")));
            carry(svr, "MID-CAR-HRS-HIST", "MID-CAR-MIN-HIST");
        } else {
            if (is(pass, "END-CAR-SW", "Y")) addSide(svr, "END-CAR-HRS-HIST", "END-CAR-MIN-HIST");
            if (is(pass, "MID-CAR-SW", "Y")) addSide(svr, "MID-CAR-HRS-HIST", "MID-CAR-MIN-HIST");
        }
    }

    /** VHCM01IS-SVC-HIT1: the current car hours + the run time */
    private void svcHit1() {
        addSide(svr, "CURR-CAR-HRS", "CURR-CAR-MIN");
    }

    /** VHCM01IS-UPD-CON: VHCM015 with both trains' records (MOVE-LEFT, MOVE-RIGH) and the new train (MOVE-BOTH) */
    private void updCon() {
        cp(cm15Crit, "PSEUDO-CAR-SW", righ, "PSEUDO-CAR-SW");
        cp(cm15Crit, "LEFT-RIGHT", pass, "LEFT-RIGHT");
        moveLeft();
        moveRigh();
        moveBoth();
        calls.call("VHCM015", cm15Crit, vehL, vehR, conhl, conhr, hisL, hisR, critSvrL, critSvrR);
        if (calls.done()) {
            if (is(cm15Crit, "ERROR-YARD-TRACK", "Y")) {
                conMsg.set("CON-MSG-3-X", "No room on ");
                cp(conMsg, "CON-MSG-3-XX", cm15Crit, "CURR-LOC");
                conMsg.set("CON-MSG-3-XXX", " Pseudo Track for new location (can only hold");
                cp(conMsg, "CON-MSG-3-XXXX", cm15Crit, "MAX-POSN");
                conMsg.set("CON-MSG-3-XXXXX", " cars).");
            } else {
                trig.set("COMPLETE-COMBINE", "Y");
            }
        } else {
            xdMessage();
        }
    }

    /** VHCM01IS-MOVE-LEFT: the combine train's consist history and vehicle records, then FND-LEFT */
    private void moveLeft() {
        cp(conhl, "CON-NO", iw, "COMBINE-TRAIN");
        conHist(conhl, vehL, left);
        cp(critSvrL, "WS-DATE-REV", pass, "DATE-REV");
        cp(vehL, "DATE-OUTSRV", pass, "DATE-REV");
        cp(vehL, "TIME-OUTSRV", iw, "TIME-OUTSRV");
        cp(conhl, "CON-SIZE", vehL, "CON-SIZE");
        cp(conhl, "TERM-LAST-UPD", a01, "TERM-ID");
        cp(conhl, "CURR-LOC", iw, "YARD-LOC");
        cp(conhl, "WHERE-IS-CAR", iw, "WHERE-IS-CAR");
        cp(vehL, "WHERE-IS-CAR", iw, "WHERE-IS-CAR");
        cp(conhl, "TERM-ID", a01, "TERM-ID");
        cp(conhl, "USER-GROUP", a01, "USER-GROUP");
        cp(vehL, "CON-NO", iw, "COMBINE-TRAIN");
        vehRecord(vehL, left, false);
        cp(conhl, "WS-DATE-REV", pass, "DATE-REV");
        fndLeft();
        cp(conhl, "WS-DATE-REV", pass, "DATE-REV");
    }

    /** VHCM01IS-MOVE-RIGH: the same for the train added (with its size, and the left history's WHERE-IS-CAR), then FND-RIGH */
    private void moveRigh() {
        cp(conhr, "CON-NO", iw, "TRAIN");
        conHist(conhr, vehR, righ);
        cp(critSvrR, "WS-DATE-REV", pass, "DATE-REV");
        cp(vehR, "DATE-OUTSRV", pass, "DATE-REV");
        cp(vehR, "TIME-OUTSRV", iw, "TIME-OUTSRV");
        cp(conhr, "CON-SIZE", vehR, "CON-SIZE");
        cp(conhr, "TERM-LAST-UPD", a01, "TERM-ID");
        cp(conhr, "CURR-LOC", iw, "YARD-LOC");
        cp(conhr, "WHERE-IS-CAR", iw, "WHERE-IS-CAR");
        cp(conhl, "WHERE-IS-CAR", iw, "WHERE-IS-CAR");
        cp(vehR, "WHERE-IS-CAR", iw, "WHERE-IS-CAR");
        cp(conhr, "TERM-ID", a01, "TERM-ID");
        cp(conhr, "USER-GROUP", a01, "USER-GROUP");
        cp(vehR, "CON-NO", iw, "TRAIN");
        vehRecord(vehR, righ, true);
        fndRigh();
    }

    /** MOVE-LEFT / -RIGH's first lines: the consist history's in-service, run and out-of-service values */
    private void conHist(Mem conh, Mem veh, Mem side) {
        cp(conh, "DATE-INSRV-REV", veh, "DATE-INSRV-REV");
        cp(conh, "DATE-INSRV", veh, "DATE-INSRV");
        cp(conh, "TIME-INSRV", veh, "TIME-INSRV");
        cp(conh, "RUN-TIME-HRS", side, "DIFF-HH");
        cp(conh, "RUN-TIME-MIN", side, "DIFF-MM");
        cp(conh, "TIME-OUTSRV", iw, "TIME-OUTSRV");
        cp(conh, "DATE-OUTSRV", pass, "DATE-REV");
    }

    /** MOVE-LEFT / -RIGH's vehicle record: run time, out of service, location, the cars and their states */
    private void vehRecord(Mem veh, Mem side, boolean size) {
        cp(veh, "RUN-TIME-HRS", side, "DIFF-HH");
        cp(veh, "RUN-TIME-MIN", side, "DIFF-MM");
        cp(veh, "TIME-OUTSRV", iw, "TIME-OUTSRV");
        cp(veh, "DATE-OUTSRV", pass, "DATE-REV");
        if (size) cp(veh, "CON-SIZE", pass, "RIGHT-COUNT");
        cp(veh, "TERM-LAST-UPD", a01, "TERM-ID");
        cp(veh, "CURR-LOC", iw, "YARD-LOC");
        cp(veh, "WHERE-IS-CAR", side, "WHERE-IS-CAR");
        cp(veh, "TERM-ID", a01, "TERM-ID");
        cp(veh, "USER-GROUP", a01, "USER-GROUP");
        for (int k = 1; k <= 10; k++) {
            cp(veh, "VEH-STAT-" + k, side, "CAR-NO-" + k + "-VEH-STAT");
            cp(veh, "CAR-NO-" + k, side, "CAR-NO-" + k);
            cp(veh, "VEH-STAT-PREV-" + k, side, "CAR-NO-" + k + "-VEH-STAT-PREV");
        }
    }

    /**
     * VHCM01IS-FND-LEFT: the combine train's hours from PASSVALUE (new train order): A, its cars 1..10 (MOVE-HISL); B, the
     * cars after the train in front (RIGHT-COUNT 2..8; MOVE-HIL1..7)
     */
    private void fndLeft() {
        if (is(pass, "LEFT-RIGHT", "L")) {
            for (int j = 1; j <= 10; j++) vehHours(vehL, j, j);
            moveHis(hisL, critSvrL, 0);
        }
        if (is(pass, "LEFT-RIGHT", "R")) shifted(vehL, hisL, critSvrL, pass.at("RIGHT-COUNT"));
    }

    /** VHCM01IS-FND-RIGH: the train added: B, its cars 1..9 (MOVE-HISR); A, the cars after the combine train (MOVE-HIR1..7) */
    private void fndRigh() {
        if (is(pass, "LEFT-RIGHT", "R")) {
            for (int j = 1; j <= 9; j++) vehHours(vehR, j, j);
            moveHis(hisR, critSvrR, 0);
        }
        if (is(pass, "LEFT-RIGHT", "L")) shifted(vehR, hisR, critSvrR, pass.at("LEFT-COUNT"));
    }

    /** a train behind {@code count} (2..8) cars: its cars j from PASSVALUE car j + count, then the history (shifted) */
    private void shifted(Mem veh, Mem his, Mem critSvr, Mem.Ref count) {
        for (int s = 2; s <= 8; s++) {
            if (!Mem.eq(count, s)) continue;
            for (int j = 1; j <= 10 - s; j++) {
                if (s == 8 && j == 2) vehHours(veh, j, j + s, false);
                else vehHours(veh, j, j + s);
            }
            moveHis(his, critSvr, s);
            return;
        }
    }

    private void vehHours(Mem veh, int j, int m) {
        vehHours(veh, j, m, true);
    }

    /** VHCM015_CRIT-VEH-x's hours of car j from PASSVALUE car m (without HRS-FROM-LAST-PM when {@code fromPm} is false) */
    private void vehHours(Mem veh, int j, int m, boolean fromPm) {
        String c = "CAR-NO-" + m;
        cp(veh, "END-CAR-HRS-" + j, pass, c + "-END-HRS");
        cp(veh, "END-CAR-MIN-" + j, pass, c + "-END-MIN");
        cp(veh, "MID-CAR-HRS-" + j, pass, c + "-MID-HRS");
        cp(veh, "MID-CAR-MIN-" + j, pass, c + "-MID-MIN");
        cp(veh, "CUM-HRS-" + j, pass, c + "-CUM-HRS");
        cp(veh, "CUM-MIN-" + j, pass, c + "-CUM-MIN");
        cp(veh, "BRK-IN-HRS-" + j, pass, c + "-BRK-HRS");
        cp(veh, "HRS-TO-NEXT-PM-" + j, pass, c + "-NEXT-PM");
        if (fromPm) cp(veh, "HRS-FROM-LAST-PM-" + j, pass, c + "-FROM-PM");
    }

    /**
     * VHCM01IS-MOVE-HISL / -HISR (shift 0) and -MOVE-HIL1..7 / -HIR1..7 (shift 2..8): the state history (HIS-x) and the
     * service history (SVR-x) of cars j = 1 .. 10 - shift from PASSVALUE / SVR-REC car j + shift
     */
    private void moveHis(Mem his, Mem critSvr, int shift) {
        int n = 10 - shift;
        for (int j = 1; j <= n; j++) cp(his, "STAT-CHG-" + j, pass, "CAR-NO-" + (j + shift) + "-STAT-CHG");
        for (int j = 1; j <= n; j++) cp(his, "CAR-NO-" + j, pass, "CAR-NO-" + (j + shift));
        cp(his, "DATE-STAT-CHG-REV", pass, "DATE-REV");
        for (int j = 1; j <= n; j++) cp(his, "VEH-STAT-NEW-" + j, pass, "CAR-NO-" + (j + shift) + "-VEH-STAT");
        for (int j = 1; j <= n; j++) cp(his, "VEH-STAT-PREV-" + j, pass, "CAR-NO-" + (j + shift) + "-VEH-STAT-PREV");
        cp(his, "STAT-CHG-LOC", iw, "YARD-LOC");
        for (int j = 1; j <= n; j++) cp(his, "HOME-YRD-" + j, pass, "CAR-NO-" + (j + shift) + "-HOME-YRD");
        cp(his, "WHERE-IS-CAR", iw, "WHERE-IS-CAR");
        cp(his, "CON-NO", iw, "CON-NO");
        for (String f : new String[]{"INCD-NO", "INCD-TYPE", "SYMP-CD", "CUM-HRS", "CUM-MIN"}) {
            for (int j = 1; j <= n; j++) cp(his, f + "-" + j, pass, "CAR-NO-" + (j + shift) + "-" + f);
        }
        cp(his, "TERM-LAST-UPD", a01, "TERM-ID");
        for (int j = 1; j <= n; j++) {
            String c = "CAR-NO-" + (j + shift);
            cp(critSvr, "DATE-REV-" + j, svr, c + "-DATE-REV");
            cp(critSvr, "CAR-NO-" + j, svr, "HIST-CAR-NO-" + (j + shift));
            cp(critSvr, "CURR-CAR-HRS-" + j, svr, c + "-CUR-HRS");
            cp(critSvr, "CURR-CAR-MIN-" + j, svr, c + "-CUR-MIN");
            cp(critSvr, "END-CAR-HRS-" + j, svr, c + "-END-HRS-SVC");
            cp(critSvr, "END-CAR-MIN-" + j, svr, c + "-END-MIN-SVC");
            cp(critSvr, "MID-CAR-HRS-" + j, svr, c + "-MID-HRS-SVC");
            cp(critSvr, "MID-CAR-MIN-" + j, svr, c + "-MID-MIN-SVC");
            cp(critSvr, "CUM-HRS-PREV-" + j, svr, c + "-PRV-HRS");
            cp(critSvr, "CUM-MIN-PREV-" + j, svr, c + "-PRV-MIN");
        }
    }

    /** VHCM01IS-MOVE-BOTH: the new train's record (VHCM015_CRIT) */
    private void moveBoth() {
        cp(pass, "PSEUDO-SW", righ, "PSEUDO-CAR-SW");
        cp(cm15Crit, "PSEUDO-SW", pass, "PSEUDO-SW");
        cp(cm15Crit, "CON-NO", iw, "NEW-TRAIN");
        cp(cm15Crit, "DATE-INSRV-REV", pass, "DATE-REV");
        cp(cm15Crit, "DATE-INSRV", pass, "DATE-REV");
        cp(cm15Crit, "TIME-INSRV", iw, "TIME-OUTSRV");
        cp(cm15Crit, "RUN-TIME-HRS", pass, "DIFF-HH");
        cp(cm15Crit, "RUN-TIME-MIN", pass, "DIFF-MM");
        cp(cm15Crit, "TIME-OUTSRV", iw, "TIME-OUTSRV");
        cp(cm15Crit, "CON-SIZE-MK", pass, "LAST-CAR-NO");
        cp(cm15Crit, "TERM-LAST-UPD", a01, "TERM-ID");
        cp(cm15Crit, "TERM-ID", a01, "TERM-ID");
        cp(cm15Crit, "USER-GROUP", a01, "USER-GROUP");
        cp(cm15Crit, "PSEUDO-CAR-SW", pass, "PSEUDO-SW");
        for (int k = 2; k <= 10; k++) {
            if (Mem.eq(pass.at("LAST-CAR-NO"), k)) {
                cm15Crit.set("CON-SIZE", k);
                break;
            }
        }
        for (int k = 1; k <= 10; k++) cp(cm15Crit, "CON-CAR-NO-" + k, pass, "CAR-NO-" + k);
        for (int k = 1; k <= 10; k++) cp(cm15Crit, "ORIENTATION-" + k, pass, "ORIENTATION-" + k);
        cp(cm15Crit, "TERM-LAST-UPD", a01, "TERM-ID");
        for (int k = 1; k <= 10; k++) cp(cm15Crit, "PSEUDO-CAR-" + k + "-SW", pass, "PSEUDO-CAR-" + k + "-SW");
    }

    // ---- helpers -----------------------------------------------------------------------------------------------------

    private static int n(Mem r, String field) {
        return (int) r.n(field);
    }

    private static boolean is(Mem r, String field, String value) {
        return Mem.eq(r.at(field), value);
    }

    private static void cp(Mem to, String toField, Mem from, String fromField) {
        to.at(toField).set(from.at(fromField));
    }

    private static void cp(Mem to, String toField, Mem from, String fromField, int fromRow) {
        to.at(toField).set(from.at(fromField, fromRow));
    }

    private static void cp(Mem to, String toField, int toRow, Mem from, String fromField) {
        to.at(toField, toRow).set(from.at(fromField));
    }

    /** EGL "is numeric" on a text field or group: not blank, and digits up to the trailing blanks */
    private static boolean numeric(Mem.Ref field) {
        return Dates.numeric(field.text());
    }

    private static IllegalStateException endless() {
        return new IllegalStateException("the screen logic did not finish (loop)");
    }
}
