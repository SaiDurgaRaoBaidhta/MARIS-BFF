package com.bart.maris.rules.consist;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

/**
 * Reconfigure a train (old VHTR01I, with its confirmation window VHTR02I). Service Reduction splits cars off an in-service
 * train (the split buttons between its cars: -MV-RIGHT, VHSC2A1, -MV-RIGHTX, -BLANK-CAR); Build-Up joins an in-service
 * train and a pseudo train (-VALD-PSEU, VHTR014, -VALD-LR4, -MOVE-CAR1). The train check is -VALID-CON (VHTR011, then
 * -MOVE-CAR and VHTS2A3), Reconfigure is -RECONFIG (the time, the yard and track, -VALID-CAR with VHTR015 and -NOGO), and
 * VHTR02I's Yes runs -CONT-REC: -CKCO-IND and the groups shared with VHLT01I ({@link LayUpCore}), writing through VHTR016
 * (-UPD-CON with -MOVE-PSEU and -BUILD-UP), VHLT016..VHLT019 and VHTR01A. Translated from VHTR01IS-INIT, -YRD-LOC, -DATE,
 * -TIME, -LOC, -CLEAR, -CLEAR-MSG, -SRV-ACT, -RIGHT-CON, -VALID-CON, -MOVE-CAR, -CON-MSG, -VALD-PSEU, -PSEUDO, -MOVE-PSEX,
 * -VALD-LR4, -MOVE-CAR1, -MOVE-LR, -MV-RIGHT, -MV-RIGHT1, -VALD-LR, -VALD-LR1, -VALD-LR2, -VALD-LR3, -MV-RIGHTX,
 * -BLANK-CAR, -BLANK-CA1, -BLANK-CA2, -RECONFIG, -VALID-CAR, -NOGO, -CONT-REC, -MOVE-PSEU, -BUILD-UP, -SPLIT (empty here)
 * and the shared groups, wired as the screen's connections wired them: the consist trigger fields (CON-NOT-EXIST,
 * CON-NOT-INSRV, CON-NUMERIC-ERR, CON-STAT-ERROR, CON-TRBL) and COMPL-CLEAR run -CON-MSG, the time ones run -TIME-MSG,
 * after the group writing them returns ({@link Logic}).
 *
 * <p>Kept as the screen did it:
 * <ul>
 * <li>-INIT and -LOC call themselves VHLT01I in XXEXT_CALL (copied from the lay-up screen);</li>
 * <li>a train with a train incident (CON) gets "TRAIN HAS TRAIN INCIDENT CANNOT BE RECONFIGURED" with "-CONSIST NOT IN
 *     SERVICE" after it; -CON-MSG then clears CON-NOT-INSRV instead of CON-TRBL, so the message comes back whenever
 *     -CON-MSG runs again;</li>
 * <li>-MOVE-CAR's orientation sets differ by car (car 3 has no "k", cars 5-10 add "&lt;"); -MV-RIGHT always runs the split
 *     (CLICK-COUNT was just set to 0, so the -MV-LEFTX branch is never reached and is left out);</li>
 * <li>-BLANK-CA1 / -BLANK-CA2 at car positions 3 and 4 copy the first cars' states into the right consist, then overwrite
 *     them, so the left consist gets no states; -BLANK-CA2 makes the left consist's size the two trains' sizes added;</li>
 * <li>-MV-RIGHTX's "at least 2 cars" check reads NEW-CON-SIZE, a NUM without sign: a split past the train's end
 *     (CON-SIZE - (CAR-POS - 1) = -2, -3 ...) passes it;</li>
 * <li>-VALID-CON fills LEFT-CON-NO but not LEFT-CON-NO-X, so a split with the left box left as the screen filled it
 *     stops at "Left consist not numeric" (-VALD-LR1) and leaves Reconfigure disabled;</li>
 * <li>the Build-Up messages say "xxx" where a number was meant ("The train no.xxx not valid pseudo train", "Car xxx is No
 *     Go or Usable ..."), and "Transfer/Storage Tack cannot be blank";</li>
 * <li>-VALD-LR4 compares the pseudo train's yard with YRD-TRKG-YRD, which only the yard drop-down sets;</li>
 * <li>see {@link LayUpCore} for the shared groups' oddities.</li>
 * </ul>
 */
public final class ReconfigureRules extends LayUpCore {
    /** the orientations -MOVE-CAR puts on a car's left side, by car */
    private static final String LEFT_1 = "{vb(Olmk", LEFT_3 = "{vb(Olm", LEFT_5 = "{(v<bOlmk";
    /** the orientations -MOVE-CAR1 puts on the left */
    private static final String LEFT_PSEUDO = "{(vb<Olmk";

    final Mem tr11c = rec("MRSVehicleConsist.VHTR011_CRIT"), tr11d = rec("MRSVehicleConsist.VHTR011_DATA");
    final Mem tr13c = rec("MRSVehicleConsist.VHTR013_CRIT"), tr13d = rec("MRSVehicleConsist.VHTR013_DATA");
    final Mem tr14c = rec("MRSVehicleConsist.VHTR014_CRIT"), tr14d = rec("MRSVehicleConsist.VHTR014_DATA");
    final Mem tr15c = rec("MRSVehicleConsist.VHTR015_CRIT"), tr15d = rec("MRSVehicleConsist.VHTR015_DATA");
    final Mem tr16 = rec("MRSVehicleConsist.VHTR016_CRIT"), tr16v = rec("MRSVehicleConsist.VHTR016_CRIT-VEH");
    final Mem tr16h = rec("MRSVehicleConsist.VHTR016_CRIT-VEH-H"), tr16s = rec("MRSVehicleConsist.VHTR016_CRIT-VEH-S");
    final Mem tr16p = rec("MRSVehicleConsist.VHTR016_CRIT-PSEU");
    final Mem tr1Ac = rec("MRSVehicleConsist.VHTR01A_CRIT"), tr1Ad = rec("MRSVehicleConsist.VHTR01A_DATA");
    final Mem msgSc = rec("MRSVehicleConsist.VHTR01W-MSG-SC"), dataSc = rec("MRSVehicleConsist.VHTR01W_DATA-SC");
    final Mem newRight = rec("MRSVehicleConsist.VHTR01W-NEW-RIGHT"), conList = rec("MRSVehicleConsist.VHTR01IW-CON-LIST");
    final Mem leftCon = rec("MRSVehicleConsist.VHTR01IW-LEFT-CON"), rightCon = rec("MRSVehicleConsist.VHTR01IW-RIGHT-CON");
    final Mem temp = rec("MRSVehicleConsist.VHTR01IW-TEMP-CAR"), tr02 = rec("MRSVehicleConsist.VHTR02IW");
    final Mem ts2a3c = rec("MRSVehicleConsist.VHTS2A3_CRIT"), ts2a3d = rec("MRSVehicleConsist.VHTS2A3_DATA");
    final Mem sc2a1c = rec("MRSVehicleConsist.VHSC2A1_CRIT"), sc2a1d = rec("MRSVehicleConsist.VHSC2A1_DATA");
    final Mem ts01 = rec("MRSVehicleConsist.VHTS01W_DATA");

    public ReconfigureRules(Calls calls, Clock clock) {
        super(calls, clock, "VHTR01IW");
        logic.watch(tr11c, tr11d, tr13c, tr13d, tr14c, tr14d, tr15c, tr15d, tr16, tr16v, tr16h, tr16s, tr16p, tr1Ac, tr1Ad, msgSc, dataSc,
                newRight, conList, leftCon, rightCon, temp, tr02, ts2a3c, ts2a3d, sc2a1c, sc2a1d, ts01);
        con = tr11d;
        upd = tr16;
        veh = tr16v;
        vehH = tr16h;
        vehS = tr16s;
        cicsC = tr1Ac;
        cicsD = tr1Ad;
        // the screen's record events, in its connection order
        for (String f : new String[]{"CON-NOT-EXIST", "CON-NOT-INSRV", "CON-NUMERIC-ERR", "CON-STAT-ERROR", "CON-TRBL"}) {
            logic.on(trig, f, "VHTR01IS-CON-MSG", this::conMsg);
        }
        for (String f : new String[]{"TIME-NOT-NUMERIC", "TIME-OUT-ERR", "TIME-OUT-ERROR", "TIME-OUT-RANGE"}) {
            logic.on(trig, f, "VHTR01IS-TIME-MSG", this::timeMsg);
        }
        logic.on(trig, "COMPL-CLEAR", "VHTR01IS-CON-MSG", this::conMsg);
    }

    @Override
    String screen() {
        return "VHTR01I";
    }

    // ---- what the user does ----------------------------------------------------------------------------------------

    /** the window opens for a signed-on group and terminal: -INIT, then its Clear (Service Reduction, -SRV-ACT, -CLEAR) */
    public void open(String group, String terminal) {
        a01.set("USER-GROUP", group);
        a01.set("TERM-ID", terminal);
        logic.run("VHTR01IS-INIT", this::init);
        chooseAction(2);
        logic.run("VHTR01IS-CLEAR", this::clear);
    }

    /** the radio buttons (SERVICE-ACTION-IDX): 1 = Build-Up, 2 = Service Reduction; -SRV-ACT */
    public void chooseAction(int action) {
        iw.set("SERVICE-ACTION-IDX", action);
        logic.run("VHTR01IS-SRV-ACT", this::srvAct);
    }

    /** a yard chosen (bound to YARD-LOC and YRD-TRKG-YRD; Push_Button4 runs -LOC) */
    public void chooseYard(String yard) {
        iw.set("YARD-LOC", yard);
        iw.set("YRD-TRKG-YRD", yard);
        logic.run("VHTR01IS-LOC", this::loc);
    }

    /** the train typed (Text1, also bound to CON-NO-X) and the box left: -VALID-CON */
    public void typeConsist(String consist) {
        iw.set("CON-NO", consist);
        iw.set("CON-NO-X", consist);
        logic.run("VHTR01IS-VALID-CON", this::validCon);
    }

    /** Build-Up: the left and right consists typed (txtRightCon left: -RIGHT-CON) */
    public void typeLeftRight(String left, String right) {
        iw.set("LEFT-CON-NO", left);
        iw.set("LEFT-CON-NO-X", left);
        iw.set("RIGHT-CON-NO", right);
        iw.set("RIGHT-CON-NO-X", right);
        logic.run("VHTR01IS-RIGHT-CON", this::rightConGroup);
    }

    /** Build-Up: the new pseudo train's box (txtLeftCon6) left; null keeps what the screen put there: -VALD-PSEU */
    public void typePseudo(String pseudo) {
        String p = pseudo != null ? pseudo : iw.text("NEW-PSEUDO-CON-NO");
        iw.set("NEW-PSEUDO-CON-NO", p);
        iw.set("NEW-PSEUDO-CON-NO-X", p);
        logic.run("VHTR01IS-VALD-PSEU", this::valdPseu);
    }

    /** a split button: its car position into CAR-POS, then -MOVE-LR (the one wired so) or -MV-RIGHT */
    public void split(int carPosition, boolean moveLr) {
        msgSc.set("CAR-POS", carPosition);
        if (moveLr) logic.run("VHTR01IS-MOVE-LR", this::moveLr);
        else logic.run("VHTR01IS-MV-RIGHT", () -> mvRight(false));
    }

    /** the storage track chosen */
    public void chooseTrack(String track) {
        iw.set("YARD-SUB-LOC", track);
    }

    /** the time box (bound to TIME-OUTSRV and read into WS15IW-TIME.TIME-IN); null leaves the time shown */
    public void typeTime(String time) {
        if (time != null) iw.set("TIME-OUTSRV", time);
        ws15.set("TIME-IN", time != null ? time : iw.text("TIME-OUTSRV"));
    }

    /** Reconfigure: -RECONFIG */
    public void reconfigure() {
        logic.run("VHTR01IS-RECONFIG", this::reconfig);
    }

    /** VHTR02I answered (YESNO), then -CONT-REC */
    public void confirm(String answer) {
        tr02.set("YESNO", answer);
        logic.run("VHTR01IS-CONT-REC", this::contRec);
    }

    // ---- what the window shows -------------------------------------------------------------------------------------

    public List<String> yards() {
        return column(lt10d, "YRD");
    }

    public String timeShown() {
        return iw.text("TIME-OUTSRV");
    }

    public List<String> tracks() {
        return column(lt11d, "YRD-SUB-LOC");
    }

    /** the train's ten car boxes (CAR-NO-1 .. CAR-NO-10) */
    public List<String> trainCars() {
        return boxes(iw);
    }

    public List<String> leftCars() {
        return boxes(leftCon);
    }

    public List<String> rightCars() {
        return boxes(rightCon);
    }

    public String leftConsist() {
        return leftCon.text("LEFT-CON-NO");
    }

    public String rightConsist() {
        return rightCon.text("RIGHT-CON-NO");
    }

    public String newPseudo() {
        return iw.text("NEW-PSEUDO-CON-NO");
    }

    /** Reconfigure enabled: ENABLE-RECONFIG / DISABLE-RECONFIG, whichever was written last (disabled at first) */
    public boolean reconfigureEnabled() {
        return logic.enabled(trig, "ENABLE-RECONFIG", "DISABLE-RECONFIG", false);
    }

    public boolean splitEnabled() {
        return logic.enabled(trig, "ENABLE-SPLIT", "DISABLE-SPLIT", true);
    }

    public boolean pseudoEnabled() {
        return logic.enabled(trig, "ENABLE-PSEUDO", "DISABLE-PSEUDO", true);
    }

    /** whether -RECONFIG opens VHTR02I (OPEN-POP-UP) */
    public boolean asksToConfirm() {
        return is(trig, "OPEN-POP-UP", "Y");
    }

    /** Text4: CON-MSG-1, MSG-1 or the split message, whichever was written last */
    public String message() {
        return Logic.shown(logic, timeMsg, "MSG-1", conMsg, "CON-MSG-1", msgSc, "MSG");
    }

    private static List<String> boxes(Mem m) {
        List<String> out = new ArrayList<>();
        for (int k = 1; k <= 10; k++) out.add(m.text("CAR-NO-" + k));
        return out;
    }

    // ---- the groups ------------------------------------------------------------------------------------------------

    @Override
    void initDone() {
        yrdLoc();
        date();
        time();
    }

    /** -SPLIT is empty on this screen */
    @Override
    void split() {}

    @Override
    void updConExtra() {
        cp(upd, "YRD-TRKG-YRD", iw, "YARD-LOC");
    }

    @Override
    void updCall() {
        movePseu();
        buildUp();
        calls.call("VHTR016", tr16, tr16v, tr16h, tr16s, tr16p);
    }

    /** -CLEAR: the messages, the trains and the car boxes blanked; Reconfigure disabled */
    void clear() {
        msgSc.set("MSG", " ");
        trig.set("CLICK-COUNT", 0);
        trig.set("DISABLE-RECONFIG-X", " ");
        trig.set("DISABLE-RECONFIG", "Y");
        rightCon.clear();
        leftCon.clear();
        conMsg.clear();
        timeMsg.clear();
        iw.set("CON-NO", " ");
        iw.set("LEFT-CON-NO", " ");
        iw.set("RIGHT-CON-NO", " ");
        iw.set("NEW-PSEUDO-CON-NO", " ");
        for (int k = 1; k <= 10; k++) iw.set("CAR-NO-" + k, " ");
    }

    /** -CLEAR-MSG */
    void clearMsg() {
        timeMsg.clear();
        conMsg.clear();
        trig.set("CON-ERROR", " ");
        trig.set("YARD-ERROR", " ");
        trig.set("TIME-ERROR-X", " ");
        trig.set("CAR-ERROR", " ");
    }

    /** -SRV-ACT: Build-Up enables the pseudo train, Service Reduction the split buttons */
    void srvAct() {
        if (is(iw, "SERVICE-ACTION-IDX", 1)) {
            trig.set("DISABLE-SPLIT", "Y");
            trig.set("ENABLE-PSEUDO", "Y");
        }
        if (is(iw, "SERVICE-ACTION-IDX", 2)) {
            trig.set("DISABLE-PSEUDO", "Y");
            trig.set("ENABLE-SPLIT", "Y");
        }
    }

    /** -RIGHT-CON: Build-Up takes the right consist as the new pseudo train */
    void rightConGroup() {
        if (is(iw, "SERVICE-ACTION-IDX", 1)) cp(iw, "NEW-PSEUDO-CON-NO", iw, "RIGHT-CON-NO");
    }

    /** -VALID-CON: the train (100-999, VHTR011): in service or with a car incident shows its cars (-MOVE-CAR) */
    void validCon() {
        trig.set("CON-ERROR", "N");
        cp(iw, "LEFT-CON-NO", iw, "CON-NO");
        conMsg.clear();
        if (!numeric(iw.at("CON-NO")) || !(Mem.compare(iw.at("CON-NO-X"), 99) > 0 && Mem.compare(iw.at("CON-NO-X"), 1000) < 0)) {
            trig.set("CON-NUMERIC-ERR", "Y");
            trig.set("CON-ERROR", "Y");
            return;
        }
        cp(tr11c, "CON-NO", iw, "CON-NO");
        calls.call("VHTR011", tr11c, tr11d);
        if (done() && is(tr11c, "NO-RECORD-FOUND", "N")) {
            cp(pass, "DATE-INSRV-REV", tr11d, "DATE-INSRV-REV");
            cp(pass, "TIME-INSRV-X", tr11d, "TIME-INSRV");
            if (is(tr11d, "CON-STAT", "OUT", 1) || is(tr11d, "CON-STAT", "SWP", 1)) {
                trig.set("CON-NOT-INSRV", "Y");
                trig.set("CON-ERROR", "Y");
            } else if (is(tr11d, "CON-STAT", "CON", 1)) {
                trig.set("CON-TRBL", "Y");
                trig.set("CON-ERROR", "Y");
            } else if (is(tr11d, "CON-STAT", "SRV", 1) || is(tr11d, "CON-STAT", "CAR", 1)) {
                showCars();
            } else {
                trig.set("CON-STAT-ERROR", "Y");
                trig.set("CON-ERROR", "Y");
            }
        } else if (done() && is(tr11c, "NO-RECORD-FOUND", "Y")) {
            trig.set("CON-ERROR", "Y");
            trig.set("CON-NOT-EXIST", "Y");
        }
    }

    /** -MOVE-CAR: VHTR011's cars into the car boxes by CAR-ORDER, the orientation on the left or right; then VHTS2A3 */
    void showCars() {
        pass.set("LEFT-CON-SIZE", calls.programs.rowCount());
        pass.set("COUNTERX", 1);
        int steps = 0;
        while (Mem.compare(pass.at("COUNTERX"), calls.programs.rowCount()) <= 0) {
            if (++steps > ENDLESS) throw new IllegalStateException(LOOP);
            int c = pass.at("COUNTERX").num().intValue();
            for (int k = 1; k <= 10; k++) {
                if (!Mem.eq(tr11d.at("CAR-ORDER", c), k)) continue;
                cp(iw, "CAR-" + k, tr11d, "CAR-NO", c);
                cp(ts2a3c, "CAR-NO-" + k, tr11d, "CAR-NO", c);
                cp(iw, "VEH-STAT-" + k, tr11d, "VEH-STAT", c);
                cp(iw, "CAR-TYPE-" + k, tr11d, "CAR-TYPE", c);
                cp(iw, "CURR-LOC-" + k, tr11d, "CURR-LOC", c);
                cp(iw, "WHERE-IS-CAR-" + k, tr11d, "WHERE-IS-CAR", c);
                Mem.Ref o = tr11d.at("VAGen_ORIENTATION", c);
                String left = k == 3 ? LEFT_3 : k <= 4 ? LEFT_1 : LEFT_5;
                iw.at("CAR-" + k + (oneOf(o, left) ? "-LFT-ORT" : "-RGT-ORT")).set(o);
                break;
            }
            add(pass, "COUNTERX", 1);
        }
        cp(ts2a3c, "CON-SIZE", tr11d, "CON-SIZE", 1);
        cp(iw, "DASH-NO", tr11d, "DASH-NO", 1);
        cp(iw, "TIME-INSRV", tr11d, "TIME-INSRV", 1);
        cp(iw, "DATE-INSRV", tr11d, "DATE-INSRV", 1);
        cp(iw, "DATE-INSRV-X-YY", iw, "DATE-INSRV-YY");
        cp(iw, "DATE-INSRV-X-MM", iw, "DATE-INSRV-MM");
        cp(iw, "DATE-INSRV-X-DD", iw, "DATE-INSRV-DD");
        iw.set("DATE-INSRV-X-1", "-");
        calls.call("VHTS2A3", ts2a3c, ts2a3d);
        iw.set("DATE-INSRV-X-2", "-");
    }

    private static boolean oneOf(Mem.Ref r, String chars) {
        for (char ch : chars.toCharArray()) if (Mem.eq(r, String.valueOf(ch))) return true;
        return false;
    }

    /** -CON-MSG: the consist messages and the reconfiguration done message (run by the trigger fields) */
    void conMsg() {
        conError("CON-NOT-INSRV", "CON-NOT-INSRV", "CONSIST NOT IN SERVICE", "-CONSIST NOT IN SERVICE");
        conError("CON-TRBL", "CON-NOT-INSRV", "TRAIN HAS TRAIN INCIDENT CANNOT BE RECONFIGURED", "-CONSIST NOT IN SERVICE");
        conError("CON-STAT-ERROR", "CON-STAT-ERROR", "CONSIST STATUS ERROR", "-CONSIST STATUS ERROR");
        conError("CON-NUMERIC-ERR", "CON-NUMERIC-ERR", "CONSIST NUMERIC ERROR", "-CONSIST MUST BE > 99");
        conError("CON-NOT-EXIST", "CON-NOT-EXIST", "CONSIST NOT EXIST", "-CONSIST MUST BE > 99");
        if (is(trig, "COMPL-CLEAR", "Y")) {
            trig.set("COMPL-CLEAR", " ");
            conMsg.set("CON-MSG-2-X", "TRAIN ");
            cp(conMsg, "CON-MSG-2-XX", iw, "CON-NO");
            conMsg.set("CON-MSG-2-XXX", " SUCCESSFULLY RE-CONFIGURATION TO ");
            cp(conMsg, "CON-MSG-2-XXXX", iw, "YARD-LOC");
            conMsg.set("CON-MSG-2-XXXXX", ". RUN TIME ");
            conMsg.set("CON-MSG-FILLER", ":");
            cp(conMsg, "CON-MSG-1", conMsg, "CON-MSG-2");
        }
    }

    /** one consist error: its flag set, the message, the flag (or, for CON-TRBL, CON-NOT-INSRV) reset */
    private void conError(String flag, String reset, String first, String reason) {
        if (!is(trig, flag, "Y")) return;
        conMsg.set("CON-MSG-1", first);
        trig.set(reset, " ");
        cp(conMsg, "CON-MESSAGE", iw, "CON-NO");
        cp(conMsg, "CON-MSG-1-X", conMsg, "CON-MESSAGE");
        conMsg.set("CON-MSG-1-XX", reason);
    }

    /** a Build-Up / split refusal: the message, Reconfigure disabled */
    private void refuse(String message) {
        conMsg.set("CON-MSG-1", message);
        trig.set("DISABLE-RECONFIG", "Y");
        trig.set("DISABLE-RECONFIG-X", "Y");
    }

    // ---- Build-Up ----------------------------------------------------------------------------------------------------

    /** -VALD-PSEU: both consists typed, exactly one of them the train; the other must be a pseudo train (-PSEUDO) */
    void valdPseu() {
        rightCon.clear();
        leftCon.clear();
        boolean l = is(iw, "LEFT-CON-NO", " "), r = is(iw, "RIGHT-CON-NO", " ");
        if (l || r) {
            refuse("Left consist and/or Right consist cannot be blank");
        } else if (!Mem.eq(iw.at("LEFT-CON-NO"), iw.at("CON-NO"))) {
            if (!Mem.eq(iw.at("RIGHT-CON-NO"), iw.at("CON-NO"))) {
                refuse("Either Left Consist or Right Consist have to be inservice train");
            } else {
                cp(tr14c, "CON-NO", iw, "LEFT-CON-NO");
                pseudo();
            }
        } else if (Mem.eq(iw.at("RIGHT-CON-NO"), iw.at("CON-NO"))) {
            refuse("Only one consist has to be inservice train");
        } else {
            cp(tr14c, "CON-NO", iw, "RIGHT-CON-NO");
            pseudo();
        }
    }

    /** -PSEUDO: the pseudo train (VHTR014); found goes on to -MOVE-PSEX and -VALD-LR4 */
    void pseudo() {
        ext.set("UEXTNAM", "VHTR01I");
        ext.set("UAPPLNAM", "VHTR014");
        calls.call("VHTR014", tr14c, tr14d);
        checkExt();
        if (!is(ext, "URC", 0)) return;
        if (done()) {
            if (!is(tr14c, "NO-RECORD-FOUND", "Y")) {
                cp(iw, "NEW-PSEUDO-CON-NO", tr14c, "CON-NO");
                cp(tr16p, "PSEUDO-CON-NO-OLD", tr14c, "CON-NO");
                pass.set("RIGHT-CON-SIZE", calls.programs.rowCount());
                movePsex();
                valdLr4();
            } else {
                refuse("The train no.xxx not valid pseudo train");
            }
        } else {
            if (is(tr14c, "NO-RECORD-FOUND", "Y")) refuse("The train no.xxx is not valid pseudo train");
            programMessage();
        }
    }

    /** -MOVE-PSEX: the pseudo train as it was, for VHTR016 */
    void movePsex() {
        for (int k = 1; k <= 10; k++) cp(tr16p, "CAR-NO-" + k + "-OLD", tr14d, "CAR-NO", k);
        cp(tr16p, "YRD-SUB-LOC-OLD", tr14d, "YRD-SUB-LOC", 1);
        cp(tr16p, "YRD-TRKG-YRD-OLD", tr14d, "YRD-TRKG-YRD", 1);
        cp(tr16p, "CON-SIZE-OLD", tr14d, "CON-SIZE", 1);
        for (int k = 1; k <= 10; k++) cp(tr16p, "POSN-NO-" + k + "-OLD", tr14d, "POSN-NO", k);
    }

    /** -VALD-LR4: the pseudo train in the chosen yard, at most 10 cars together, the train without a car incident */
    void valdLr4() {
        pass.set("NEW-PSEUDO-CON-SIZE", n(pass, "LEFT-CON-SIZE").add(n(pass, "RIGHT-CON-SIZE")));
        if (!Mem.eq(iw.at("YRD-TRKG-YRD"), tr14d.at("YRD-TRKG-YRD", 1))) {
            refuse("The Pseudo Train xxx location not match with the seleced location in the drop down box");
        } else if (Mem.compare(pass.at("NEW-PSEUDO-CON-SIZE"), 10) > 0) {
            refuse("Total consist Length cannot greater than 10");
        } else if (is(tr11d, "CON-STAT", "CAR")) {
            refuse("Consist xxx status is invalid for build up");
        } else {
            trig.set("ENABLE-RECONFIG", "Y");
            cp(leftCon, "LEFT-CON-NO", iw, "NEW-PSEUDO-CON-NO");
            moveCar1();
        }
    }

    /** -MOVE-CAR1: the joined train's cars (the train's and the pseudo train's, in left-right order) into LEFT-CON */
    void moveCar1() {
        if (Mem.eq(iw.at("LEFT-CON-NO"), iw.at("CON-NO"))) {
            pass.set("COUNTERX", 1);
            loop("LEFT-CON-SIZE", c -> temp.at("TEMP-CAR-NO-X", c).set(iw.at("CAR-NO-" + c)), false);
            cp(pass, "COUNTERXX", pass, "COUNTERX");
            pass.set("COUNTERX", 1);
            loop("RIGHT-CON-SIZE", c -> pseudoCar(c, pass.at("COUNTERXX").num().intValue()), true);
        } else if (Mem.eq(iw.at("RIGHT-CON-NO"), iw.at("CON-NO"))) {
            pass.set("COUNTERX", 1);
            loop("RIGHT-CON-SIZE", c -> pseudoCar(c, c), false);
            cp(pass, "COUNTERXX", pass, "COUNTERX");
            pass.set("COUNTERX", 1);
            loop("LEFT-CON-SIZE", c -> temp.at("TEMP-CAR-NO-X", pass.at("COUNTERXX").num().intValue()).set(iw.at("CAR-NO-" + c)), true);
        }
        for (int k = 1; k <= 10; k++) cp(leftCon, "CAR-NO-" + k, temp, "TEMP-CAR-NO-X", k);
        leftCon.set("LEFT-CON-SIZE", n(pass, "COUNTERXX").subtract(BigDecimal.ONE));
    }

    /** a -MOVE-CAR1 loop: COUNTERX up to a size; cars 1..10 only; COUNTERXX counted along when asked */
    private void loop(String size, java.util.function.IntConsumer car, boolean both) {
        int steps = 0;
        while (Mem.compare(pass.at("COUNTERX"), pass.at(size)) <= 0) {
            if (++steps > ENDLESS) throw new IllegalStateException(LOOP);
            int c = pass.at("COUNTERX").num().intValue();
            if (c >= 1 && c <= 10) car.accept(c);
            add(pass, "COUNTERX", 1);
            if (both) add(pass, "COUNTERXX", 1);
        }
    }

    /** the pseudo train's car c into TEMP-CAR row t, its orientation on the left or right */
    private void pseudoCar(int c, int t) {
        temp.at("TEMP-CAR-NO", t).set(tr14d.at("CAR-NO", c));
        Mem.Ref o = tr14d.at("VAGen_ORIENTATION", c);
        temp.at(oneOf(o, LEFT_PSEUDO) ? "TEMP-LEFT-ORIENT" : "TEMP-RIGHT-ORIENT", t).set(o);
    }

    // ---- Service Reduction -------------------------------------------------------------------------------------------

    /** -MOVE-LR: Build-Up runs -MV-RIGHT1, Service Reduction -MV-RIGHT */
    void moveLr() {
        mvRight(is(iw, "SERVICE-ACTION-IDX", 1));
    }

    /** -MV-RIGHT / -MV-RIGHT1 (which checks with -VALD-LR3, the same as -VALD-LR): the two cars around the split (VHSC2A1) */
    void mvRight(boolean one) {
        msgSc.set("MSG", " ");
        trig.set("CLICK-COUNT", 0);
        trig.set("DISABLE-RECONFIG-X", " ");
        valdLr();
        if (!is(trig, "CLICK-COUNT", 0)) return;                          // -MV-LEFTX: never, CLICK-COUNT is 0 here
        ext.set("UEXTNAM", "VHSC01I");
        ext.set("UAPPLNAM", "VHSC2A1");
        msgSc.set("CAR-POS-1", n(msgSc, "CAR-POS").subtract(BigDecimal.ONE));
        cp(sc2a1c, "CAR-NO-L", tr11d, "CAR-NO", msgSc.at("CAR-POS-1").num().intValue());
        cp(sc2a1c, "CAR-NO-R", tr11d, "CAR-NO", msgSc.at("CAR-POS").num().intValue());
        pass.at("RIGHT-CAR-POS").set(msgSc.at("CAR-POS"));
        calls.call("VHSC2A1", sc2a1c, sc2a1d);
        checkExt();
        if (is(ext, "URC", 0)) {
            if (done()) mvRightX();
            else programMessage();
        }
    }

    /** -VALD-LR: the left / right consists typed: not both blank, not the same, each one valid (-VALD-LR1, -VALD-LR2) */
    void valdLr() {
        rightCon.clear();
        leftCon.clear();
        boolean l = is(iw, "LEFT-CON-NO", " "), r = is(iw, "RIGHT-CON-NO", " ");
        if (l && r) {
            refuse("Left consist and Right consist cannot both be blank");
        } else if (Mem.eq(iw.at("LEFT-CON-NO"), iw.at("RIGHT-CON-NO"))) {
            refuse("Left consist and Right consist cannot be same");
        } else if (!l && r) {
            valdSide("LEFT", "Left", "left");
        } else if (l) {
            valdSide("RIGHT", "Right", "right");
        } else {
            valdSide("LEFT", "Left", "left");
            valdSide("RIGHT", "Right", "right");
        }
    }

    /** -VALD-LR1 / -VALD-LR2: a consist number 100-999; another than the train must not be a pseudo train (VHTR013) */
    void valdSide(String side, String word, String lower) {
        String no = side + "-CON-NO";
        if (!numeric(iw.at(no)) || !(Mem.compare(iw.at(no + "-X"), 99) > 0 && Mem.compare(iw.at(no + "-X"), 1000) < 0)) {
            refuse(word + " consist not numeric");
            return;
        }
        if (Mem.eq(iw.at(no), iw.at("CON-NO"))) return;
        cp(tr13c, "CON-NO", iw, no);
        calls.call("VHTR013", tr13c, tr13d);
        if (done()) refuse(word + " consist is an assigned pseudo train, please enter different consist number");
        else if (calls.urc() != 100) refuse(lower + " consist invalid");
    }

    /** -MV-RIGHTX: a split only between two cab cars of a kind, leaving at least 2 cars; the right-hand cars, then -BLANK-CAR */
    void mvRightX() {
        Mem.Ref t1 = sc2a1d.at("CAR-TYPE", 1), t2 = sc2a1d.at("CAR-TYPE", 2);
        boolean ok = (Mem.eq(t2, "C1") || Mem.eq(t2, "C2")) && (Mem.eq(t1, "C1") || Mem.eq(t1, "C2"))
                || Mem.eq(t2, "D1") && Mem.eq(t1, "D1") || Mem.eq(t2, "L1") && Mem.eq(t1, "L1");
        if (!ok) {
            msgSc.set("MSG", "Split only between 1.{C1,C2}, 2.{D1}, 3.{L1}");
            trig.set("DISABLE-RECONFIG", "Y");
            trig.set("DISABLE-RECONFIG-X", "Y");
            trig.set("CLICK-COUNT", 0);
            return;
        }
        dataSc.set("VALID-FIRST-CAR", "Y");
        msgSc.set("NEW-CON-SIZE", n(tr11d, "CON-SIZE").subtract(n(msgSc, "CAR-POS-1")));
        if (!(Mem.compare(msgSc.at("NEW-CON-SIZE"), 2) >= 0)) {
            msgSc.set("MSG", "Consist is not at least 2 cars long");
            dataSc.set("VALID-FIRST-CAR", "N");
            trig.set("DISABLE-RECONFIG", "Y");
            trig.set("DISABLE-RECONFIG-X", "Y");
            trig.set("CLICK-COUNT", 0);
        }
        if (!is(dataSc, "VALID-FIRST-CAR", "Y")) return;
        trig.set("CLICK-COUNT", 1);
        dataSc.at("RIGHT-CON-SIZE").set(msgSc.at("NEW-CON-SIZE"));
        dataSc.set("LEFT-CON-SIZE", n(tr11d, "CON-SIZE").subtract(n(dataSc, "RIGHT-CON-SIZE")));
        ts01.at("IND").set(msgSc.at("CAR-POS"));
        for (int k = 1; k <= 8; k++) {
            if (k >= 3 && !(Mem.compare(ts01.at("IND"), 10) <= 0)) continue;
            int ind = ts01.at("IND").num().intValue();
            cp(newRight, "CAR-NO-" + k, tr11d, "CAR-NO", ind);
            newRight.set("CAR-ORDER" + k, k);
            cp(newRight, "CAR-ORIENT" + k, tr11d, "VAGen_ORIENTATION", ind);
            newRight.set("CAR-LEFT-ORIENT-" + k, " ");
            newRight.set("CAR-RIGHT-ORIENT-" + k, " ");
            int rp = pass.at("RIGHT-CAR-POS").num().intValue();
            Mem.Ref o = newRight.at("CAR-ORIENT" + k);
            if (Mem.eq(o, ts2a3d.at("LFT-ORIENTATION-CD", rp))) newRight.at("CAR-LEFT-ORIENT-" + k).set(o);
            else if (Mem.eq(o, ts2a3d.at("RGT-ORIENTATION-CD", rp))) newRight.at("CAR-RIGHT-ORIENT-" + k).set(o);
            if (k < 8) {
                add(ts01, "IND", 1);
                add(pass, "RIGHT-CAR-POS", 1);
            }
        }
        if (!is(trig, "DISABLE-RECONFIG-X", "Y")) blankCar();
    }

    /** -BLANK-CAR: Reconfigure enabled; the two new trains from the car boxes (-BLANK-CA1, Build-Up: -BLANK-CA2) */
    void blankCar() {
        trig.set("ENABLE-RECONFIG", "Y");
        leftCon.clear();
        rightCon.clear();
        if (is(iw, "SERVICE-ACTION-IDX", 2)) blankCa1();
        else blankCa2();
    }

    /** -BLANK-CA1: split at CAR-POS: the cars before it to the left train, from it on to the right (or as the one consist typed) */
    void blankCa1() {
        int p = msgSc.at("CAR-POS").num().intValue();
        boolean split = p >= 3 && p <= 9;
        boolean l = is(iw, "LEFT-CON-NO", " "), r = is(iw, "RIGHT-CON-NO", " ");
        if (!l && !r) {
            cp(leftCon, "LEFT-CON-NO", iw, "LEFT-CON-NO");
            cp(rightCon, "RIGHT-CON-NO", iw, "RIGHT-CON-NO");
            if (split) {
                if (p == 9) {
                    rightCon.set("RIGHT-CON-SIZE", 2);
                    leftCon.set("LEFT-CON-SIZE", 8);
                } else {
                    leftCon.set("LEFT-CON-SIZE", p - 1);
                    rightCon.set("RIGHT-CON-SIZE", n(tr11d, "CON-SIZE").subtract(n(leftCon, "LEFT-CON-SIZE")));
                }
                twoTrains(p);
            }
        }
        if (l && !r) {
            cp(leftCon, "LEFT-CON-NO", iw, "RIGHT-CON-NO");
            if (split) {
                leftCon.set("LEFT-CON-SIZE", p - 1);
                for (int j = 1; j <= 11 - p; j++) cp(leftCon, "CAR-NO-" + j, iw, "CAR-NO-" + (p - 1 + j));
                for (int j = 1; j <= 11 - p; j++) cp(leftCon, "VEH-STAT-" + j, iw, "VEH-STAT-" + (p - 1 + j));
            }
        }
        if (!l && r) {
            cp(leftCon, "LEFT-CON-NO", iw, "LEFT-CON-NO");
            if (split) {
                leftCon.set("LEFT-CON-SIZE", p - 1);
                for (int i = 1; i < p; i++) cp(leftCon, "CAR-NO-" + i, iw, "CAR-NO-" + i);
                for (int i = 1; i < p; i++) cp(leftCon, "VEH-STAT-" + i, iw, "VEH-STAT-" + i);
            }
        }
    }

    /** -BLANK-CA2: Build-Up: the left train named and sized as both trains; the cars split at CAR-POS as -BLANK-CA1 does */
    void blankCa2() {
        int p = msgSc.at("CAR-POS").num().intValue();
        cp(leftCon, "LEFT-CON-NO", iw, "LEFT-CON-NO");
        leftCon.set("LEFT-CON-SIZE", n(tr11d, "CON-SIZE", 1).add(n(tr14d, "CON-SIZE", 1)));
        if (p >= 3 && p <= 9) twoTrains(p);
    }

    /** the cars and states split at car position p: before it to LEFT-CON, from it on to RIGHT-CON */
    private void twoTrains(int p) {
        for (int j = 1; j <= 11 - p; j++) cp(rightCon, "CAR-NO-" + j, iw, "CAR-NO-" + (p - 1 + j));
        for (int i = 1; i < p; i++) cp(leftCon, "CAR-NO-" + i, iw, "CAR-NO-" + i);
        if (p >= 5) {
            for (int i = 1; i < p; i++) cp(leftCon, "VEH-STAT-" + i, iw, "VEH-STAT-" + i);
        } else {
            for (int i = 1; i < p; i++) cp(rightCon, "VEH-STAT-" + i, iw, "VEH-STAT-" + i);    // overwritten just below
        }
        for (int j = 1; j <= 11 - p; j++) cp(rightCon, "VEH-STAT-" + j, iw, "VEH-STAT-" + (p - 1 + j));
    }

    // ---- Reconfigure -----------------------------------------------------------------------------------------------

    /** -RECONFIG: the time, the train, yard and track, the cars (-VALID-CAR); no error opens VHTR02I (OPEN-POP-UP) */
    void reconfig() {
        clearMsg();
        validTme();
        if (is(iw, "CON-NO", " ")) {
            conMsg.set("CON-MSG-1", "Consist cannot be blank");
            trig.set("CON-ERROR", "Y");
        }
        if (is(iw, "YARD-LOC", " ")) {
            conMsg.set("CON-MSG-1", "Location cannot be blank");
            trig.set("YARD-ERROR", "Y");
        }
        if (is(iw, "YARD-SUB-LOC", " ")) {
            conMsg.set("CON-MSG-1", "Transfer/Storage Tack cannot be blank");
            trig.set("YARD-ERROR", "Y");
        }
        validCar();
        if (!is(trig, "CON-ERROR", "Y") && !is(trig, "YARD-ERROR", "Y") && !is(trig, "TIME-ERROR-X", "Y") && !is(trig, "CAR-ERROR", "Y")) {
            trig.set("OPEN-POP-UP", "Y");
        }
    }

    /** -VALID-CAR: each new train's cars (VHTR015), then -NOGO */
    void validCar() {
        for (Mem side : new Mem[]{leftCon, rightCon}) {
            String s = side == leftCon ? "LEFT" : "RIGHT";
            if (is(side, s + "-CON-NO", " ")) continue;
            cp(tr15c, "CON-SIZE", side, s + "-CON-SIZE");
            for (int k = 1; k <= 10; k++) cp(tr15c, "CAR-NO-" + k, side, "CAR-" + k);
            calls.call("VHTR015", tr15c, tr15d);
            if (done()) nogo();
        }
    }

    /** -NOGO: a NO GO or USABLE car stops the reconfiguration */
    void nogo() {
        for (int k = 1; k <= 10; k++) {
            Mem.Ref s = tr15d.at("CAR-NO-" + k + "-VEH-STAT");
            if (Mem.eq(s, "NO GO") || Mem.eq(s, "USABLE")) {
                conMsg.set("CON-MSG-1", "Car xxx is No Go or Usable, cannot reconfigure for build up");
                trig.set("CAR-ERROR", "Y");
            }
        }
    }

    /** -CONT-REC: VHTR02I's Yes goes on to -CKCO-IND (taking the train out of service through the shared groups) */
    void contRec() {
        if (is(tr02, "YESNO", "Yes")) ckcoInd();
    }

    /** -MOVE-PSEU: the two trains for VHTR016 */
    void movePseu() {
        cp(tr16p, "LEFT-CON-NO", leftCon, "LEFT-CON-NO");
        cp(tr16p, "RIGHT-CON-NO", rightCon, "RIGHT-CON-NO");
        cp(tr16p, "NEW-CON-NO", iw, "NEW-PSEUDO-CON-NO");
        for (int k = 1; k <= 10; k++) cp(tr16p, "LEFT-CAR-NO-" + k, leftCon, "CAR-" + k);
        for (int k = 1; k <= 10; k++) cp(tr16p, "RIGHT-CAR-NO-" + k, rightCon, "CAR-" + k);
        cp(tr16p, "LEFT-CON-SIZE", leftCon, "LEFT-CON-SIZE");
        cp(tr16p, "RIGHT-CON-SIZE", rightCon, "RIGHT-CON-SIZE");
        for (int k = 1; k <= 10; k++) cp(tr16p, "LEFT-VEH-STAT-" + k, leftCon, "VEH-STAT-" + k);
        for (int k = 1; k <= 10; k++) cp(tr16p, "RIGHT-VEH-STAT-" + k, rightCon, "VEH-STAT-" + k);
    }

    /** -BUILD-UP: VHTR016's switch */
    void buildUp() {
        tr16.set("BUILD-UP-SW", is(iw, "SERVICE-ACTION-IDX", 1) ? "1" : " ");
    }
}
