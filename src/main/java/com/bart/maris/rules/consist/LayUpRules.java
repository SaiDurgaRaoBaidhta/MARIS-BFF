package com.bart.maris.rules.consist;

import java.time.Clock;
import java.util.List;

/**
 * Lay up a train (old VHLT01I): the yards the user group may use (VHLT010) and its default one (VHLT020), a yard's
 * storage tracks (VHLT011), the train check when the consist is typed (VHLT009, VHLT021, VHLT022), and the lay-up itself:
 * -PROCESS checks the time, yard and track, then -VALID-CON takes an in-service train out of service through the groups
 * shared with VHTR01I ({@link LayUpCore}), writing through VHLT012, VHLT016..VHLT019 and VHLT01A. Translated from
 * VHLT01IS-INIT, -YRD-LOC, -YRD-TRKG, -DATE, -TIME, -LOC, -TRAIN, -VALID-PSE, -VALID-PS1, -PROCESS, -CLEAR-MSG,
 * -CONV-TIME, -VALID-TME, -VALID-LOC, -VALID-CON, -CON-MSG, -TIME-MSG, -CAR-INCD, -CLEAR-CAR and the shared groups,
 * wired as the screen's connections wired them: the trigger fields run -TIME-MSG (the time and yard errors), -CON-MSG
 * (the consist errors and COMPL-CLEAR), -CKCO-IND (CON-TRBL) and -CHK-CAR (CON-INCD), after the group writing them returns
 * ({@link Logic}).
 *
 * <p>Kept as the screen did it:
 * <ul>
 * <li>-YRD-TRKG sets the time out of service from VHTR012_DATA before VHTR012 was called (blank); -TIME then sets it;</li>
 * <li>a train with car or train incidents (CON-STAT CAR / CON) is not refused by -VALID-CON: CON-TRBL runs -CKCO-IND,
 *     and train incidents found there (CON-INCD) run -CHK-CAR, without asking;</li>
 * <li>-CAR-INCD counts with CAR-COUNT but loops on INCD-COUNT, so it never ends once VHLT013 finds car incidents; the
 *     rules stop with {@link IllegalStateException} "the screen logic did not finish (loop)" (the engine stopped at its
 *     step limit);</li>
 * <li>the success message reads "TRAIN ccc SUCCESSFULLY LAYUP TO yyy. RUN TIME hh:mm" with the yard cut to 3 characters;
 *     "-CONSIST MUST BE > 99" follows both a numeric error and a consist not found;</li>
 * <li>a blank yard or track leaves MSG-1 as "yyy-LOC INVALID" / "yyy-TRANSFER/STORAGE TRACK INVALID" with the yard
 *     (not the track) in front; the train check's messages ("Cannot create pseudo train NO GO cars present", "Pseudo
 *     Train, ccc, already exists at: ...") are the screen's text;</li>
 * <li>see {@link LayUpCore} for the shared groups' oddities.</li>
 * </ul>
 */
public final class LayUpRules extends LayUpCore {
    final Mem lt09c = rec("MRSVehicleConsist.VHLT009_CRIT"), lt09d = rec("MRSVehicleConsist.VHLT009_DATA");
    final Mem lt12 = rec("MRSVehicleConsist.VHLT012_CRIT"), lt12v = rec("MRSVehicleConsist.VHLT012_CRIT-VEH");
    final Mem lt12h = rec("MRSVehicleConsist.VHLT012_CRIT-VEH-H"), lt12s = rec("MRSVehicleConsist.VHLT012_CRIT-VEH-S");
    final Mem lt1Ac = rec("MRSVehicleConsist.VHLT01A_CRIT"), lt1Ad = rec("MRSVehicleConsist.VHLT01A_DATA");
    final Mem lt20c = rec("MRSVehicleConsist.VHLT020_CRIT"), lt20d = rec("MRSVehicleConsist.VHLT020_DATA");
    final Mem lt21c = rec("MRSVehicleConsist.VHLT021_CRIT"), lt21d = rec("MRSVehicleConsist.VHLT021_DATA");
    final Mem lt22c = rec("MRSVehicleConsist.VHLT022_CRIT"), lt22d = rec("MRSVehicleConsist.VHLT022_DATA");

    public LayUpRules(Calls calls, Clock clock) {
        super(calls, clock, "VHLT01IW");
        logic.watch(lt09c, lt09d, lt12, lt12v, lt12h, lt12s, lt1Ac, lt1Ad, lt20c, lt20d, lt21c, lt21d, lt22c, lt22d);
        con = lt09d;
        upd = lt12;
        veh = lt12v;
        vehH = lt12h;
        vehS = lt12s;
        cicsC = lt1Ac;
        cicsD = lt1Ad;
        // the screen's record events, in its connection order
        for (String f : new String[]{"TIME-ERROR", "TIME-NOT-NUMERIC", "TIME-OUT-ERR", "TIME-OUT-ERROR", "TIME-OUT-RANGE", "YARD-LOC-BLANK",
                "YARD-SUB-LOC-BLANK"}) logic.on(trig, f, "VHLT01IS-TIME-MSG", this::timeMsg);
        for (String f : new String[]{"CON-NOT-EXIST", "CON-NOT-INSRV", "CON-NUMERIC-ERR", "CON-STAT-ERROR"}) {
            logic.on(trig, f, "VHLT01IS-CON-MSG", this::conMsg);
        }
        logic.on(trig, "CON-TRBL", "VHLT01IS-CKCO-IND", this::ckcoInd);
        logic.on(trig, "CON-INCD", "VHLT01IS-CHK-CAR", this::chkCar);
        logic.on(trig, "COMPL-CLEAR", "VHLT01IS-CON-MSG", this::conMsg);
    }

    @Override
    String screen() {
        return "VHLT01I";
    }

    // ---- what the user does ----------------------------------------------------------------------------------------

    /** the window opens for a signed-on group and terminal: -INIT */
    public void open(String group, String terminal) {
        a01.set("USER-GROUP", group);
        a01.set("TERM-ID", terminal);
        logic.run("VHLT01IS-INIT", this::init);
    }

    /** a yard chosen (bound to YARD-LOC and YRD-TRKG-YRD; Push_Button3 runs -LOC) */
    public void chooseYard(String yard) {
        iw.set("YARD-LOC", yard);
        iw.set("YRD-TRKG-YRD", yard);
        logic.run("VHLT01IS-LOC", this::loc);
    }

    /** a storage track chosen */
    public void chooseTrack(String track) {
        iw.set("YARD-SUB-LOC", track);
    }

    /** the consist typed (Text1, also bound to CON-NO-X) and the box left: -TRAIN */
    public void typeConsist(String consist) {
        iw.set("CON-NO", consist);
        iw.set("CON-NO-X", consist);
        logic.run("VHLT01IS-TRAIN", this::train);
    }

    /** the time box (Text2, bound to TIME-OUTSRV and read into WS15IW-TIME.TIME-IN); null leaves the time shown */
    public void typeTime(String time) {
        if (time != null) iw.set("TIME-OUTSRV", time);
        ws15.set("TIME-IN", time != null ? time : iw.text("TIME-OUTSRV"));
    }

    /** the train number the lay-up uses (Text11) */
    public void typePseudo(String pseudo) {
        iw.set("PSEUDO-CON-NO", pseudo);
    }

    /** Lay-up Train: -PROCESS */
    public void layUp() {
        logic.run("VHLT01IS-PROCESS", this::process);
    }

    // ---- what the window shows -------------------------------------------------------------------------------------

    public List<String> yards() {
        return column(lt10d, "YRD");
    }

    public String defaultYard() {
        return lt20d.text("YRD-TRKG-YRD");
    }

    public String timeShown() {
        return iw.text("TIME-OUTSRV");
    }

    public String revenueDate() {
        return pass.text("DATE-REV");
    }

    public List<String> tracks() {
        return column(lt11d, "YRD-SUB-LOC");
    }

    public String pseudo() {
        return iw.text("PSEUDO-CON-NO");
    }

    /** Lay-up Train enabled: by ENABLE-LAY-UP / DISABLE-LAY-UP, whichever was written last (disabled as the window opens) */
    public boolean layUpEnabled() {
        return logic.enabled(trig, "ENABLE-LAY-UP", "DISABLE-LAY-UP", false);
    }

    /** Text3: CON-MSG-1 or MSG-1, whichever was written last */
    public String message() {
        return Logic.shown(logic, timeMsg, "MSG-1", conMsg, "CON-MSG-1");
    }

    // ---- the groups ------------------------------------------------------------------------------------------------

    @Override
    void initDone() {
        yrdLoc();
        yrdTrkg();
        date();
        time();
    }

    /** -YRD-TRKG: the user group's yard (VHLT020) */
    void yrdTrkg() {
        cp(lt20c, "USER-GRP", a01, "USER-GROUP");
        calls.call("VHLT020", lt20c, lt20d);
        if (done()) cp(iw, "TIME-OUTSRV", tr12d, "CURRENT-TIME");
    }

    /** -TRAIN: the train typed (VHLT009): only an in-service one without NO GO / USABLE cars and not yet a pseudo train */
    void train() {
        cp(lt09c, "CON-NO", iw, "CON-NO");
        calls.call("VHLT009", lt09c, lt09d);
        if (!(done() && is(lt09c, "NO-RECORD-FOUND", "N"))) return;
        cp(pass, "DATE-INSRV-REV", lt09d, "DATE-INSRV-REV");
        cp(pass, "TIME-INSRV-X", lt09d, "TIME-INSRV");
        if (is(lt09d, "CON-STAT", "OUT") || is(lt09d, "CON-STAT", "SWP")) {
            refuse("Consist not In Service");
        } else if (is(lt09d, "CON-STAT", "CAR")) {
            refuse("Cannot Create Pseudo Train, Car incident present");
        } else if (is(lt09d, "CON-STAT", "CON")) {
            refuse("Cannot Create Pseudo Train, Train incident Present");
        } else if (is(lt09d, "CON-STAT", "SRV")) {
            validPse();
            if (is(trig, "PSEUDO-CON-ERROR", "Y")) {
                trig.set("DISABLE-LAY-UP", "Y");
                conMsg.set("CON-MSG-1", "Cannot create pseudo train NO GO cars present");
                return;
            }
            validPs1();
            if (is(trig, "PSEUDO-CON-ERROR", "Y")) {
                trig.set("DISABLE-LAY-UP", "Y");
                conMsg.set("CON-MSG-5-1", "Pseudo Train, ");
                cp(conMsg, "CON-MSG-5-2", iw, "CON-NO");
                conMsg.set("CON-MSG-5-3", ", already exists at: ");
                cp(conMsg, "CON-MSG-5-4", lt22d, "YRD-TRKG-YRD");
                cp(conMsg, "CON-MSG-5-5", lt22d, "YRD-SUB-LOC");
                cp(conMsg, "CON-MSG-1", conMsg, "CON-MSG-5");
            } else {
                trig.set("ENABLE-LAY-UP", "Y");
                cp(iw, "PSEUDO-CON-NO", iw, "CON-NO");
            }
        }
    }

    private void refuse(String message) {
        trig.set("PSEUDO-CON-ERROR", "Y");
        trig.set("DISABLE-LAY-UP", "Y");
        conMsg.set("CON-MSG-1", message);
    }

    /** -VALID-PSE: a NO GO or USABLE car among the train's (VHLT021) */
    void validPse() {
        trig.set("PSEUDO-CON-ERROR", "N");
        cp(lt21c, "CON-NO", iw, "CON-NO");
        cp(lt21c, "DATE-INSRV-REV", lt09d, "DATE-INSRV-REV");
        cp(lt21c, "TIME-INSRV", lt09d, "TIME-INSRV");
        cp(lt21c, "DATE-INSRV", lt09d, "DATE-INSRV");
        calls.call("VHLT021", lt21c, lt21d);
        pass.set("PSEUDO-COUNTER", 1);
        int steps = 0;
        while (Mem.compare(pass.at("PSEUDO-COUNTER"), calls.programs.rowCount()) <= 0) {
            if (++steps > ENDLESS) throw new IllegalStateException(LOOP);
            int c = pass.at("PSEUDO-COUNTER").num().intValue();
            if (is(lt21d, "VEH-STAT", "NO GO", c) || is(lt21d, "VEH-STAT", "USABLE", c)) {
                trig.set("PSEUDO-CON-ERROR", "Y");
                pass.set("PSEUDO-COUNTER", calls.programs.rowCount());
            }
            add(pass, "PSEUDO-COUNTER", 1);
        }
    }

    /** -VALID-PS1: the train already a pseudo train somewhere (VHLT022) */
    void validPs1() {
        trig.set("PSEUDO-CON-ERROR", "N");
        cp(lt22c, "CON-NO", iw, "CON-NO");
        calls.call("VHLT022", lt22c, lt22d);
        if (!is(lt22d, "CON-NO", " ")) trig.set("PSEUDO-CON-ERROR", "Y");
    }

    /** -PROCESS: the time, the yard and track, then the train */
    void process() {
        clearMsg();
        convTime();
        validLoc();
        if (is(trig, "TIME-ERROR-X", "N") && is(trig, "YARD-ERROR", "N") && is(trig, "YARD-SUB-LOC-ERROR", "N")) validCon();
    }

    /** -CLEAR-MSG */
    void clearMsg() {
        timeMsg.clear();
        conMsg.clear();
    }

    /** -CONV-TIME: the time typed (hh:mm:ss, hhmmss or hh.mm.ss) into TIME-OUTSRV, then -VALID-TME */
    void convTime() {
        trig.set("TIME-ERROR-X", "N");
        if (is(ws15, "TIME-IN", " ")) {
            trig.set("TIME-ERROR", "Y");
            trig.set("TIME-ERROR-X", "Y");
            return;
        }
        if (!is(ws15, "POS6", ".") && !is(ws15, "POS6", ":")) {
            cp(ws15, "HOURS1", ws15, "POS8");
            cp(ws15, "HOURS2", ws15, "POS7");
            ws15.set("COLON", ":");
            cp(ws15, "MINUTES1", ws15, "POS6");
            cp(ws15, "MINUTES2", ws15, "POS5");
            ws15.set("COLON2", ":");
            cp(ws15, "SEC1", ws15, "POS2");
            cp(ws15, "SEC2", ws15, "POS1");
        }
        if (is(ws15, "POS6", ".")) {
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
    }

    /** -VALID-LOC: a yard and a track chosen */
    void validLoc() {
        trig.set("YARD-ERROR", "N");
        trig.set("YARD-SUB-LOC-ERROR", "N");
        if (is(iw, "YARD-LOC", " ")) {
            trig.set("YARD-ERROR", "Y");
            trig.set("YARD-LOC-BLANK", "Y");
        }
        if (is(iw, "YARD-SUB-LOC", " ")) {
            trig.set("YARD-SUB-LOC-ERROR", "Y");
            trig.set("YARD-SUB-LOC-BLANK", "Y");
        }
    }

    /** -VALID-CON: the consist (100-999, VHLT009): in service goes on to -CKCO-IND, with incidents sets CON-TRBL */
    void validCon() {
        pass.set("YES-CONTINUE", 0);
        pass.set("NO-CONTINUE", 0);
        trig.set("CON-ERROR", "N");
        trig.set("CAR-ERROR", "N");
        if (!numeric(iw.at("CON-NO")) || !(Mem.compare(iw.at("CON-NO-X"), 99) > 0 && Mem.compare(iw.at("CON-NO-X"), 1000) < 0)) {
            trig.set("CON-NUMERIC-ERR", "Y");
            trig.set("CON-ERROR", "Y");
            return;
        }
        cp(lt09c, "CON-NO", iw, "CON-NO");
        calls.call("VHLT009", lt09c, lt09d);
        if (done() && is(lt09c, "NO-RECORD-FOUND", "N")) {
            cp(pass, "DATE-INSRV-REV", lt09d, "DATE-INSRV-REV");
            cp(pass, "TIME-INSRV-X", lt09d, "TIME-INSRV");
            if (is(lt09d, "CON-STAT", "OUT") || is(lt09d, "CON-STAT", "SWP")) {
                trig.set("CON-NOT-INSRV", "Y");
                trig.set("CON-ERROR", "Y");
            } else if (is(lt09d, "CON-STAT", "CAR") || is(lt09d, "CON-STAT", "CON")) {
                trig.set("CON-TRBL", "Y");
            } else if (is(lt09d, "CON-STAT", "SRV")) {
                ckcoInd();
            } else {
                trig.set("CON-STAT-ERROR", "Y");
                trig.set("CON-ERROR", "Y");
            }
        } else if (done() && is(lt09c, "NO-RECORD-FOUND", "Y")) {
            trig.set("CON-ERROR", "Y");
            trig.set("CON-NOT-EXIST", "Y");
        }
    }

    /** -CON-MSG: the consist messages and the lay-up done message (run by the trigger fields) */
    void conMsg() {
        conError("CON-NOT-INSRV", "CONSIST NOT IN SERVICE", "-CONSIST NOT IN SERVICE");
        conError("CON-STAT-ERROR", "CONSIST STATUS ERROR", "-CONSIST STATUS ERROR");
        conError("CON-NUMERIC-ERR", "CONSIST NUMERIC ERROR", "-CONSIST MUST BE > 99");
        conError("CON-NOT-EXIST", "CONSIST NOT EXIST", "-CONSIST MUST BE > 99");
        if (is(trig, "COMPL-CLEAR", "Y")) {
            trig.set("COMPL-CLEAR", " ");
            conMsg.set("CON-MSG-2-X", "TRAIN ");
            cp(conMsg, "CON-MSG-2-XX", iw, "CON-NO");
            conMsg.set("CON-MSG-2-XXX", " SUCCESSFULLY LAYUP TO ");
            cp(conMsg, "CON-MSG-2-XXXX", iw, "YARD-LOC");
            conMsg.set("CON-MSG-2-XXXXX", ". RUN TIME ");
            conMsg.set("CON-MSG-FILLER", ":");
            cp(conMsg, "CON-MSG-1", conMsg, "CON-MSG-2");
        }
    }

    private void conError(String flag, String first, String reason) {
        if (!is(trig, flag, "Y")) return;
        conMsg.set("CON-MSG-1", first);
        trig.set(flag, " ");
        cp(conMsg, "CON-MESSAGE", iw, "CON-NO");
        cp(conMsg, "CON-MSG-1-X", conMsg, "CON-MESSAGE");
        conMsg.set("CON-MSG-1-XX", reason);
    }

    /** -CLEAR-CAR */
    @Override
    void otimeFirst() {
        for (int k = 1; k <= 10; k++) trig.set("CAR-NO-" + k + "-HI", "Y");
    }

    /** -CAR-INCD: marks the cars with incidents, but counts the wrong counter: it never ends when there is one */
    @Override
    void carIncd() {
        pass.set("INCD-COUNT", 1);
        for (int k = 1; k <= 10; k++) trig.set("CAR-NO-" + k + "-HI", "Y");
        int steps = 0;
        while (Mem.compare(pass.at("INCD-COUNT"), pass.at("CAR-INCD-COUNT")) <= 0) {
            if (++steps > ENDLESS) throw new IllegalStateException(LOOP);
            int c = pass.at("INCD-COUNT").num().intValue();
            for (int k = 1; k <= 10; k++) {
                if (Mem.eq(pass.at("CAR-NO-" + k), lt13d.at("CAR-NO", c))) {
                    trig.set("CAR-NO-" + k + "-SH", "Y");
                    break;
                }
            }
            add(pass, "CAR-COUNT", 1);
        }
    }

    @Override
    void updCall() {
        calls.call("VHLT012", lt12, lt12v, lt12h, lt12s);
    }
}
