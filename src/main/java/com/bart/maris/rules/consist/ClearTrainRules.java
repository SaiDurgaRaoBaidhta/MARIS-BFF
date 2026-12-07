package com.bart.maris.rules.consist;

import com.bart.maris.rules.Egl;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.Clock;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Clear train (old VHCT01I): a consist in service is taken out of service at a yard (or station / storage track) at
 * the out-of-service time typed. Clear Train checks the time, the yard (against the vehicle menu's tables), the
 * made-in-error flag and the consist (VHCT011), asks when the consist has open trouble (status CAR / CON) or open
 * incidents (VHCT014), reads its cars (VHCT015) and their open car incidents (VHCT013), works out each car's run time,
 * service and PM hours and state (VHCT016 / VHCT017, VHCT019 / VHCT018), clears the train (VHCT012) and tells the CICS
 * side (VHCT01A). Translated from VHCT01IS-INIT, -DATE, -PROCESS, -CLEAR-MSG, -CONV-TIME, -VALID-TME, -VALID-YRD,
 * -VALID-MAD, -VALID-CON, -CKCO-IND, -OSRV-TIME, -CHK-CAR, -MOVE-CAR, -CL-VALUE, -MOV-CARH, -CL-HIST, -CHK-INCD,
 * -CAR-INCD, -OTIME, -CLEAR-CAR, -RUN-TIME, -VALD-CAR, -CAL1..10, -C-CAR, -SPLIT, -SPLIT-TME, -BRK-HRS, -ACCU-TIME,
 * -PM-HRS, -STATUS, -INCD-STAT, -UPD-INC, -CHK-DVS, -UPD-DVS, -SVC-HIST, -SVC-HIT1, -UPD-CON, -MOVE-HIST, -CALL-CICS,
 * -CALL-CICX, -CON-MSG, -TIME-MSG and -CLEAR, with the vehicle menu's VH001IS-INIT-Y / VH001IS-ACCE-CT access check,
 * wired as the screen's connections wired them (see {@link #connect}): opening runs INIT; Clear Train (Push_Button3)
 * runs INIT-Y and ACCE-CT, whose OPEN-CLEAR-TRAIN runs PROCESS; the error triggers run CON-MSG / TIME-MSG; CON-TRBL,
 * CON-INCD and OPEN-CAR-INCD ask their questions; COMPL-CLEAR runs CON-MSG and CLEAR; Clear (Push_Button2) runs CLEAR
 * and CLEAR-MSG.
 *
 * <p>The screen is opened from the vehicle menu, which hands it only VH01A01_DATA (the signed-on group and terminal,
 * and the tables it loaded with VH01A01, see {@link #menuTables}); every other record starts blank.
 *
 * <p>Kept as the screen did it:
 * <ul>
 * <li>when VHCT013 finds open car incidents, CAR-INCD loops while INCD-COUNT &lt;= CAR-INCD-COUNT but counts CAR-COUNT
 *     up, so it never ends (the rules stop with {@link IllegalStateException}, as the engine stopped at its step
 *     limit); only a VHCT013 row count that leaves CAR-INCD-COUNT (3 digits) at 0, e.g. 1000, gets to the "car has
 *     open incident" question;</li>
 * <li>REV-DATE-ERROR is never set, so the "dates not same" message never shows; the "Clear Train completed" box is
 *     never opened;</li>
 * <li>car 4's warranty check reads car 1's WAR-IND; the middle-car split hours use DIFF-HH * -1 for the end car
 *     (SPLIT-TME); BRK-HRS works out CURR-SVC-HRS from DIFF-HH and then overwrites it;</li>
 * <li>a VHCT012 "no room on the pseudo track" answer fills CON-MSG-3, which no box shows, so nothing is shown; a
 *     failing VHCT012 / VHCT017 / VHCT018 fills XXMESSAGE, which no box shows either; a VHCT015 failure only sets
 *     CON-ERROR;</li>
 * <li>the out-of-service time is read as HHMM[..SS] (characters 1-2 hours, 3-4 minutes, 7-8 seconds) or HH.MM.SS; typed
 *     as HH:MM:SS the reshuffle into TIME-OUT is skipped, TIME-OUTSRV gets "0     00" and the time is "not numeric";</li>
 * <li>CON-TRBL / CON-INCD / OPEN-CAR-INCD are never set back, and the success message shows the yard cut to 3
 *     characters.</li>
 * </ul>
 * A loop whose 3-digit counter can never pass its limit (MOVE-CAR over a VHCT015 row count of 999, MOV-CARH over a
 * HIST-COUNT of 999) never ends in the old screen either; the rules stop there with {@link IllegalStateException}.
 */
public final class ClearTrainRules {
    private static final BigDecimal ONE = BigDecimal.ONE;
    /** the most turns of a 3-digit loop counter before it is clear it never ends */
    private static final int ENDLESS = 100_000;

    static final String CON_TROUBLE = "vhct01_con_trouble", DATE_NOT_SAME = "VHCT01_DATE-NOT-SAME";
    static final String OPEN_CAR_INCD = "vhct01_open_car_incd", CON_INCD = "vhct01_con_incd";

    private final Calls calls;
    private final Clock clock;
    private final MenuAccess access;
    private final Screen screen = new Screen();

    final Mem iw = rec("MRSVehicleConsist.VHCT01IW"), trig = rec("MRSVehicleConsist.VHCT01IW-TRIGGER");
    final Mem pass = rec("MRSVehicleConsist.VHCT01IW-PASSVALUE"), svr = rec("MRSVehicleConsist.VHCT01IW-SVR-REC");
    final Mem vehIncd = rec("MRSVehicleConsist.VHCT01IW-VEH-INCD"), ws15 = rec("MRSWaysideRepair.WS15IW-TIME");
    final Mem conMsg = rec("MRSVehicleConsist.VHCT01IW-CON-MSG"), timeMsg = rec("MRSVehicleConsist.VHCT01IW-TIME-MSG");
    final Mem ct11Crit = rec("MRSVehicleConsist.VHCT011_CRIT"), ct11Data = rec("MRSVehicleConsist.VHCT011_DATA");
    final Mem ct12Crit = rec("MRSVehicleConsist.VHCT012_CRIT"), ct12Veh = rec("MRSVehicleConsist.VHCT012_CRIT-VEH");
    final Mem ct12VehH = rec("MRSVehicleConsist.VHCT012_CRIT-VEH-H"), ct12VehS = rec("MRSVehicleConsist.VHCT012_CRIT-VEH-S");
    final Mem ct13Crit = rec("MRSVehicleConsist.VHCT013_CRIT"), ct13Data = rec("MRSVehicleConsist.VHCT013_DATA");
    final Mem ct14Crit = rec("MRSVehicleConsist.VHCT014_CRIT"), ct14Data = rec("MRSVehicleConsist.VHCT014_DATA");
    final Mem ct15Crit = rec("MRSVehicleConsist.VHCT015_CRIT"), ct15Data = rec("MRSVehicleConsist.VHCT015_DATA");
    final Mem ct16Crit = rec("MRSVehicleConsist.VHCT016_CRIT"), ct16Data = rec("MRSVehicleConsist.VHCT016_DATA");
    final Mem ct17Crit = rec("MRSVehicleConsist.VHCT017_CRIT"), ct17Data = rec("MRSVehicleConsist.VHCT017_DATA");
    final Mem ct18Crit = rec("MRSVehicleConsist.VHCT018_CRIT"), ct18Data = rec("MRSVehicleConsist.VHCT018_DATA");
    final Mem ct19Crit = rec("MRSVehicleConsist.VHCT019_CRIT"), ct19Data = rec("MRSVehicleConsist.VHCT019_DATA");
    final Mem ct1aCrit = rec("MRSVehicleConsist.VHCT01A_CRIT"), ct1aData = rec("MRSVehicleConsist.VHCT01A_DATA");
    final Mem revcCrit = rec("MRSCommonCode.VHXREVC_CRIT"), revcData = rec("MRSCommonCode.VHXREVC_DATA");
    final Mem dates = rec("MRSCommonCode.XXDATEW");
    final Mem a01 = rec("MRSVehicleMenu.VH01A01_DATA");
    final Mem buttom = rec("MRSVehicleMenu.VH001IW-BUTTOM"), menuMsg = rec("MRSVehicleMenu.VH001IW-MESSAGE");
    final Mem xxmsg = rec("MRSCommonCode.XXMESSAGE"), ext = rec("MRSCommonCode.XXEXT_CALL_Level77Items");

    private static Mem rec(String q) {
        return ConsistLayouts.record(q);
    }

    /** the screen opened from the vehicle menu for a signed-on group: only VH01A01_DATA has the group and terminal */
    public ClearTrainRules(Calls calls, Clock clock, String group, String terminal) {
        this.calls = calls;
        this.clock = clock;
        this.access = new MenuAccess(group, terminal, true);
        a01.set("USER-GROUP", group);
        a01.set("TERM-ID", terminal);
        connect();
    }

    /** the screen's connections: its boxes (in connection order) and the field events that do something */
    private void connect() {
        Screen s = screen;
        s.watch(iw, trig, pass, conMsg, timeMsg, menuMsg, buttom);
        s.bind("Text1", iw, "CON-NO");
        s.bind("Text2", iw, "TIME-OUTSRV");
        s.bind("Text13", iw, "YARD-LOC");
        s.feed("Text2", ws15, "TIME-IN");
        s.feed("Text1", iw, "CON-NO-X");
        for (int k = 10; k >= 1; k--) s.show("Text" + (2 + k), pass, "CAR-NO-" + k);
        s.bind("Text14", iw, "MADE-IN-ERR-IND");
        s.bind("Text15", conMsg, "CON-MSG-1");
        s.bind("Text15", timeMsg, "MSG-1");
        s.bind("Text15", menuMsg, "ERROR-MESSAGE");
        // the field events that run something (focus moves and boxes hidden / shown change nothing here)
        s.on(trig, "CON-NOT-EXIST", () -> s.run(this::conMessage));
        s.on(trig, "CON-NUMERIC-ERR", () -> s.run(this::conMessage));
        s.on(trig, "YARD-LOC-BLANK", () -> s.run(this::timeMessage));
        s.on(trig, "TIME-ERROR", () -> s.run(this::timeMessage));
        s.on(trig, "TIME-NOT-NUMERIC", () -> s.run(this::timeMessage));
        s.on(trig, "CON-STAT-ERROR", () -> s.run(this::conMessage));
        s.on(trig, "CON-NOT-INSRV", () -> s.run(this::conMessage));
        s.on(trig, "CON-TRBL", () -> s.ask(CON_TROUBLE, "Consist has open trouble - want to continue (Y/N)?", () -> {
            pass.set("YES-CONTINUE", 1);
            s.run(this::ckcoInd);
        }, () -> {
            pass.set("NO-CONTINUE", 1);
            s.run(this::clearAll);
        }));
        s.on(trig, "TIME-OUT-RANGE", () -> s.run(this::timeMessage));
        s.on(trig, "REV-DATE-ERROR", () -> s.tell("Out service date and In service date not same", () -> {}));
        s.on(trig, "OPEN-CAR-INCD", () -> s.ask(OPEN_CAR_INCD, "Car has open incident, do you still want to clear (Y/N)?",
                () -> s.run(this::otime), () -> {
                    s.run(this::clearCar);
                    clickClear();
                }));
        s.on(trig, "CON-INCD", () -> s.ask(CON_INCD, "Consist has open incident, do you still want to clear?(Y/N)",
                () -> s.run(this::chkCar), this::clickClear));
        s.on(trig, "COMPL-CLEAR", () -> s.run(this::conMessage));
        s.on(trig, "COMPL-CLEAR", () -> s.run(this::clearAll));
        s.on(trig, "MADE-IN-ERROR-SW", () -> s.run(this::timeMessage));
        s.on(trig, "TIME-OUT-ERROR", () -> s.run(this::timeMessage));
        s.on(buttom, "OPEN-CLEAR-TRAIN", () -> s.run(this::process));
    }

    // ---- what the user does ----------------------------------------------------------------------------------------

    /**
     * the vehicle menu's tables (VH01A01: car types, yards, stations, storage tracks) loaded into VH01A01_DATA before it
     * opens the screen; a failed load leaves them as they were
     */
    public void menuTables() {
        calls.callWithoutControl("VH01A01", a01);
    }

    /** the window opens: INIT */
    public void open() {
        screen.act(() -> screen.run(this::init));
    }

    /** the answer for a question box the next time it opens (true = Yes) */
    public void answer(String prompter, boolean yes) {
        screen.answer(prompter, yes);
    }

    /** a consist typed into the Consist No box (Text1) */
    public void typeConsist(String consist) {
        screen.act(() -> screen.type("Text1", consist));
    }

    /** the out-of-service time typed (Text2) */
    public void typeTime(String time) {
        screen.act(() -> screen.type("Text2", time));
    }

    /** the yard typed (Text13) */
    public void typeYard(String yard) {
        screen.act(() -> screen.type("Text13", yard));
    }

    /** made in error (Y / N) typed (Text14) */
    public void typeMadeInError(String flag) {
        screen.act(() -> screen.type("Text14", flag));
    }

    /** Clear Train (Push_Button3): VH001IS-INIT-Y, then VH001IS-ACCE-CT */
    public void clearTrain() {
        screen.act(() -> {
            screen.run(this::initY);
            screen.run(this::acceCt);
        });
    }

    /** Clear (Push_Button2): CLEAR, then CLEAR-MSG */
    public void clear() {
        screen.act(this::clickClear);
    }

    private void clickClear() {
        screen.run(this::clearAll);
        screen.run(this::clearMsg);
    }

    /** what a box shows, by its old widget name (blank for a box the screen does not have) */
    public String shown(String box) {
        return screen.shown(box);
    }

    /** the question box left open without an answer: its name and text, or null */
    public List<String> question() {
        String[] q = screen.unanswered();
        return q == null ? null : List.of(q);
    }

    /** the message boxes shown, in order */
    public List<String> notices() {
        return screen.notices();
    }

    // ---- the menu's access check ---------------------------------------------------------------------------------------

    /** VH001IS-INIT-Y: VH01A02 for the menu (GUI-NAME VH001I) and VH01A01_DATA's group */
    private void initY() {
        access.crit.at("USER-GRP").set(a01.at("USER-GROUP"));
        access.crit.set("GUI-NAME", "VH001I");
        ext.set("UEXTNAM", "VH001I");
        ext.set("UAPPLNAM", "VH01A02");
        calls.call("VH01A02", access.crit, access.data);
        if (checkExt() && !(calls.urc() == 0 || calls.urc() == 4 || calls.urc() == 100)) failed();
    }

    /** VH001IS-ACCE-CT: OPEN-CLEAR-TRAIN (which runs PROCESS), unless the group may not use pbtClearTrain */
    private void acceCt() {
        if (access.allowed("pbtClearTrain")) {
            buttom.set("ENABLE-CLEAR-TRAIN", "Y");
            buttom.set("OPEN-CLEAR-TRAIN", "Y");
        } else {
            buttom.set("DISABLE-CLEAR-TRAIN", "Y");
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

    /** XDCONTROL's message into XXMESSAGE (no box shows it on this screen) */
    private void failed() {
        xxmsg.set("UMSGCODE", calls.msgCode());
        for (int i = 1; i <= 3; i++) xxmsg.set("UMSGINS", calls.msgIns(i), i);
    }

    // ---- opening, clearing ---------------------------------------------------------------------------------------------

    /** VHCT01IS-INIT: DATE */
    private void init() {
        date();
    }

    /** VHCT01IS-DATE: the revenue date (VHXREVC) as YYYY-MM-DD, today's date, the revenue day's start time */
    private void date() {
        revcCrit.set("SEL-IDX", 3);
        calls.call("VHXREVC", revcCrit, revcData);
        if (calls.done()) {
            pass.at("TEMP-DATE").set(revcData.at("REVENUE-DATE"));
            pass.at("DATE-REV").set(pass.at("TEMP-DATE"));
            dates.at("DATE-MM-DD-YYYY").set(pass.at("DATE-REV"));
            dates.set("VAGen_FUNCTION", "YMD");
            Dates.convert(dates);
            pass.at("DATE-REV").set(dates.at("DATE-YYYY-MM-DD"));
            LocalDateTime now = LocalDateTime.now(clock);
            revcData.set("SYSTEM-TIME", Egl.formattedTime(now));
            pass.set("DATE-CURRENT", new BigDecimal(now.format(DateTimeFormatter.ofPattern("yyyyMMdd"))));
            pass.at("TIME-REV-START").set(revcData.at("TIME-REV-START"));
        }
    }

    /** VHCT01IS-CLEAR: consist, time and yard boxes cleared, made in error back to N */
    private void clearAll() {
        iw.set("YARD-LOC", " ");
        iw.set("CON-NO", " ");
        iw.set("CON-NO-X", " ");
        iw.set("TIME-OUTSRV", " ");
        hideCars();
        iw.set("MADE-IN-ERR-IND", "N");
    }

    /** VHCT01IS-CLEAR-CAR: the car boxes hidden */
    private void clearCar() {
        hideCars();
    }

    private void hideCars() {
        for (int k = 1; k <= 10; k++) trig.set("CAR-NO-" + k + "-HI", "Y");
    }

    /** VHCT01IS-CLEAR-MSG */
    private void clearMsg() {
        timeMsg.clear();
        conMsg.clear();
        menuMsg.clear();
    }

    // ---- Clear Train: the checks ---------------------------------------------------------------------------------------

    /** VHCT01IS-PROCESS */
    private void process() {
        clearMsg();
        convTime();
        validYrd();
        validMad();
        if (yes("TIME-ERROR-X", "N") && yes("YARD-ERROR", "N") && yes("MADE-ERROR", "N")) validCon();
    }

    /** VHCT01IS-CONV-TIME: the typed time (WS15IW-TIME.TIME-IN) reshuffled into TIME-OUTSRV, then VALID-TME */
    private void convTime() {
        trig.set("TIME-ERROR-X", "N");
        if (!Mem.eq(ws15.at("TIME-IN"), " ")) {
            boolean dot = Mem.eq(ws15.at("POS6"), ".");
            if (!dot && !Mem.eq(ws15.at("POS6"), ":")) {
                ws15.at("HOURS1").set(ws15.at("POS8"));
                ws15.at("HOURS2").set(ws15.at("POS7"));
                ws15.set("COLON", ":");
                ws15.at("MINUTES1").set(ws15.at("POS6"));
                ws15.at("MINUTES2").set(ws15.at("POS5"));
                ws15.set("COLON2", ":");
                ws15.at("SEC1").set(ws15.at("POS2"));
                ws15.at("SEC2").set(ws15.at("POS1"));
            }
            if (Mem.eq(ws15.at("POS6"), ".")) {
                ws15.at("HOURS1").set(ws15.at("POS8"));
                ws15.at("HOURS2").set(ws15.at("POS7"));
                ws15.set("COLON", ":");
                ws15.at("MINUTES1").set(ws15.at("POS5"));
                ws15.at("MINUTES2").set(ws15.at("POS4"));
                ws15.set("COLON2", ":");
                ws15.at("SEC1").set(ws15.at("POS2"));
                ws15.at("SEC2").set(ws15.at("POS1"));
            }
            if (Mem.eq(ws15.at("SEC1"), " ")) ws15.set("SEC1", "0");
            if (Mem.eq(ws15.at("SEC2"), " ")) ws15.set("SEC2", "0");
            if (Mem.eq(ws15.at("HOURS1"), " ")) ws15.set("HOURS1", "0");
            iw.at("TIME-OUTSRV").set(ws15.at("TIME-OUT"));
            validTme();
        } else {
            trig.set("TIME-ERROR", "Y");
            trig.set("TIME-ERROR-X", "Y");
        }
    }

    /** VHCT01IS-VALID-TME: hours 00..23 and minutes 00..59, both digits */
    private void validTme() {
        iw.at("TIME-OUTSRV-HH-X").set(iw.at("TIME-OUTSRV-HH"));
        iw.at("TIME-OUTSRV-MM-X").set(iw.at("TIME-OUTSRV-MM"));
        iw.at("TIME-OUTSRV-HH-Y").set(iw.at("TIME-OUTSRV-HH"));
        iw.at("TIME-OUTSRV-MM-Y").set(iw.at("TIME-OUTSRV-MM"));
        if (numeric(iw.at("TIME-OUTSRV-HH"))) {
            if (Mem.compare(iw.at("TIME-OUTSRV-HH-X"), 0) < 0 || Mem.compare(iw.at("TIME-OUTSRV-HH-X"), 23) > 0) {
                trig.set("TIME-OUT-RANGE", "Y");
                trig.set("TIME-ERROR-X", "Y");
            } else if (numeric(iw.at("TIME-OUTSRV-MM"))) {
                if (Mem.compare(iw.at("TIME-OUTSRV-MM-X"), 0) < 0 || Mem.compare(iw.at("TIME-OUTSRV-MM-X"), 59) > 0) {
                    trig.set("TIME-OUT-RANGE", "Y");
                    trig.set("TIME-ERROR-X", "Y");
                }
            } else {
                trig.set("TIME-NOT-NUMERIC", "Y");
                trig.set("TIME-ERROR-X", "Y");
            }
        } else {
            trig.set("TIME-NOT-NUMERIC", "Y");
            trig.set("TIME-ERROR-X", "Y");
        }
    }

    /** VHCT01IS-VALID-YRD: the yard is a menu yard (YRD), else a station (STN), else a storage track (MLS) */
    private void validYrd() {
        trig.set("WHERE-SW", "N");
        trig.set("YARD-ERROR", "N");
        if (Mem.eq(iw.at("YARD-LOC"), " ")) {
            trig.set("YARD-LOC-BLANK", "Y");
            trig.set("YARD-ERROR", "Y");
            return;
        }
        findYard("NUM-YRD", "YRD", "YRD-DESC", "YRD");
        if (yes("WHERE-SW", "N")) findYard("NUM-VEH-STN", "VEH-LOC", "VEH-LOC-DESC", "STN");
        if (yes("WHERE-SW", "N")) findYard("NUM-STOR-TRK", "STOR-TRK-LOC", "STOR-TRK-DESC", "MLS");
        if (yes("WHERE-SW", "N")) {
            trig.set("YARD-LOC-BLANK", "Y");
            trig.set("YARD-ERROR", "Y");
        }
    }

    private void findYard(String count, String loc, String desc, String where) {
        int n = a01.at(count).num().intValue();
        for (int i = 1; i <= n; i++) {
            if (Mem.eq(iw.at("YARD-LOC"), a01.at(loc, i))) {
                ct1aCrit.at("YARD-LOC-DESC").set(a01.at(desc, i));
                iw.set("WHERE-IS-CAR", where);
                trig.set("WHERE-SW", "Y");
            }
        }
    }

    /** VHCT01IS-VALID-MAD: Y or N */
    private void validMad() {
        trig.set("MADE-ERROR", "N");
        if (!Mem.eq(iw.at("MADE-IN-ERR-IND"), "Y") && !Mem.eq(iw.at("MADE-IN-ERR-IND"), "N")) {
            trig.set("MADE-IN-ERROR-SW", "Y");
            trig.set("MADE-ERROR", "Y");
        }
    }

    /** VHCT01IS-VALID-CON: VHCT011; SRV goes on (CKCO-IND), CAR / CON asks about the open trouble first */
    private void validCon() {
        pass.set("YES-CONTINUE", 0);
        pass.set("NO-CONTINUE", 0);
        trig.set("CON-ERROR", "N");
        trig.set("CAR-ERROR", "N");
        if (!numeric(iw.at("CON-NO")) || !(Mem.compare(iw.at("CON-NO-X"), 99) > 0 && Mem.compare(iw.at("CON-NO-X"), 1000) < 0)) {
            trig.set("CON-NUMERIC-ERR", "Y");
            trig.set("CON-ERROR", "Y");
            return;
        }
        ct11Crit.at("CON-NO").set(iw.at("CON-NO"));
        calls.call("VHCT011", ct11Crit, ct11Data);
        if (calls.done() && Mem.eq(ct11Crit.at("NO-RECORD-FOUND"), "N")) {
            pass.at("DATE-INSRV-REV").set(ct11Data.at("DATE-INSRV-REV"));
            pass.at("TIME-INSRV-X").set(ct11Data.at("TIME-INSRV"));
            String stat = ct11Data.text("CON-STAT");
            if (Mem.eq(stat, "OUT") || Mem.eq(stat, "SWP")) {
                trig.set("CON-NOT-INSRV", "Y");
                trig.set("CON-ERROR", "Y");
            } else if (Mem.eq(stat, "CAR") || Mem.eq(stat, "CON")) {
                trig.set("CON-TRBL", "Y");
            } else if (Mem.eq(stat, "SRV")) {
                ckcoInd();
            } else {
                trig.set("CON-STAT-ERROR", "Y");
                trig.set("CON-ERROR", "Y");
            }
        } else if (calls.done() && Mem.eq(ct11Crit.at("NO-RECORD-FOUND"), "Y")) {
            trig.set("CON-ERROR", "Y");
            trig.set("CON-NOT-EXIST", "Y");
        }
    }

    /** VHCT01IS-CKCO-IND: the times checked (OSRV-TIME), then VHCT014: open consist incidents ask, none go on (CHK-CAR) */
    private void ckcoInd() {
        trig.set("TIME-OUT-ERR", " ");
        osrvTime();
        if (!yes("TIME-OUT-ERR", " ")) return;
        consistKey(ct14Crit);
        calls.call("VHCT014", ct14Crit, ct14Data);
        if (calls.done()) {
            if (calls.programs.rowCount() == 0) chkCar();
            else trig.set("CON-INCD", "Y");
        }
    }

    /** CON-NO from the box, DASH-NO, DATE-INSRV-REV, DATE-INSRV and TIME-INSRV from VHCT011 */
    private void consistKey(Mem crit) {
        crit.at("CON-NO").set(iw.at("CON-NO"));
        crit.at("DASH-NO").set(ct11Data.at("DASH-NO"));
        crit.at("DATE-INSRV-REV").set(ct11Data.at("DATE-INSRV-REV"));
        crit.at("DATE-INSRV").set(ct11Data.at("DATE-INSRV"));
        crit.at("TIME-INSRV").set(ct11Data.at("TIME-INSRV"));
    }

    /** VHCT01IS-OSRV-TIME: out of service not before in service (hours 00..02 count as 24..26) */
    private void osrvTime() {
        iw.at("TIME-INSRV-HH-Y").set(pass.at("TIME-INSRV-X-HH"));
        iw.at("TIME-INSRV-MM-Y").set(pass.at("TIME-INSRV-X-MM"));
        iw.at("TIME-OUTSRV-HH-Y").set(iw.at("TIME-OUTSRV-HH-X"));
        iw.at("TIME-OUTSRV-MM-Y").set(iw.at("TIME-OUTSRV-MM-X"));
        if (Mem.compare(iw.at("TIME-OUTSRV-HH-Y"), 0) >= 0 && Mem.compare(iw.at("TIME-OUTSRV-HH-Y"), 2) <= 0) add(iw, "TIME-OUTSRV-HH-Y", 24);
        if (Mem.compare(iw.at("TIME-INSRV-HH-Y"), 0) >= 0 && Mem.compare(iw.at("TIME-INSRV-HH-Y"), 2) <= 0) add(iw, "TIME-INSRV-HH-Y", 24);
        int hh = Mem.compare(iw.at("TIME-OUTSRV-HH-Y"), iw.at("TIME-INSRV-HH-Y"));
        if (hh < 0 || hh == 0 && Mem.compare(iw.at("TIME-OUTSRV-MM-Y"), iw.at("TIME-INSRV-MM-Y")) < 0) {
            trig.set("TIME-OUT-ERROR", "Y");
            trig.set("CON-ERROR", "Y");
            trig.set("TIME-OUT-ERR", "Y");
        }
    }

    // ---- the cars ------------------------------------------------------------------------------------------------------

    /** VHCT01IS-CHK-CAR: VHCT015, the cars and their service history, then CHK-INCD */
    private void chkCar() {
        ct15Crit.at("WS-DATE-REV").set(pass.at("DATE-REV"));
        ct15Crit.at("CON-NO").set(iw.at("CON-NO"));
        calls.call("VHCT015", ct15Crit, ct15Data);
        if (calls.done()) {
            pass.set("CAR-COUNT", calls.programs.rowCount());
            svr.at("HIST-COUNT").set(ct15Crit.at("HIST-COUNT"));
            moveCar();
            movCarh();
            chkIncd();
        } else {
            trig.set("CON-ERROR", "Y");
        }
    }

    /** VHCT01IS-MOVE-CAR: VHCT015's rows into the car fields by CAR-ORDER (1..10), then the last car by CON-SIZE */
    private void moveCar() {
        clValue();
        pass.set("COUNTER", 1);
        int turns = 0;
        while (Mem.compare(pass.at("COUNTER"), pass.at("CAR-COUNT")) <= 0) {
            if (++turns > ENDLESS) throw endless();
            int c = pass.at("COUNTER").num().intValue();
            for (int k = 1; k <= 10; k++) {
                if (Mem.compare(ct15Data.at("CAR-ORDER", c), k) != 0) continue;
                String p = "CAR-NO-" + k;
                pass.at(p).set(ct15Data.at("CAR-NO", c));
                pass.at("CAR-TYPE-" + k).set(ct15Data.at("CAR-TYPE", c));
                pass.at(p + "-CURR-LOC").set(ct15Data.at("CURR-LOC", c));
                pass.at(p + "-END-HRS").set(ct15Data.at("END-CAR-HRS", c));
                pass.at(p + "-END-MIN").set(ct15Data.at("END-CAR-MIN", c));
                pass.at(p + "-MID-HRS").set(ct15Data.at("MID-CAR-HRS", c));
                pass.at(p + "-MID-MIN").set(ct15Data.at("MID-CAR-MIN", c));
                pass.at(p + "-CUM-HRS").set(ct15Data.at("CUM-HRS", c));
                svr.at(p + "-PRV-HRS").set(ct15Data.at("CUM-HRS", c));
                pass.at(p + "-CUM-MIN").set(ct15Data.at("CUM-MIN", c));
                svr.at(p + "-PRV-MIN").set(ct15Data.at("CUM-MIN", c));
                pass.at(p + "-BRK-HRS").set(ct15Data.at("BRK-IN-HRS", c));
                pass.at(p + "-NEXT-PM").set(ct15Data.at("HRS-TO-NEXT-PM", c));
                pass.at(p + "-FROM-PM").set(ct15Data.at("HRS-FROM-LAST-PM", c));
                pass.at(p + "-MAX-PM").set(ct15Data.at("HRS-TO-NEXT-PM-MAX", c));
                pass.at(p + "-MAX-BRK").set(ct15Data.at("BRK-IN-HRS-MAX", c));
                pass.at(p + "-WAR-IND").set(ct15Data.at("WAR-IND", c));
                pass.at(p + "-VEH-STAT").set(ct15Data.at("VEH-STAT", c));
                pass.at(p + "-VEH-STAT-PREV").set(ct15Data.at("VEH-STAT-PREV", c));
                pass.at(p + "-HOME-YRD").set(ct15Data.at("HOME-YRD", c));
                pass.at("DATE-END-CAR-REV-" + k).set(ct15Data.at("DATE-END-CAR-REV", c));
                pass.at("TIME-END-CAR-" + k).set(ct15Data.at("TIME-END-CAR", c));
                ct12Veh.at("CUM-HRS-" + k + "-X").set(ct15Data.at("CUM-HRS", c));
                ct12Veh.at("CUM-MIN-" + k + "-X").set(ct15Data.at("CUM-MIN", c));
                ct12Veh.at("MID-CAR-HRS-" + k + "-X").set(ct15Data.at("MID-CAR-HRS", c));
                ct12Veh.at("MID-CAR-MIN-" + k + "-X").set(ct15Data.at("MID-CAR-MIN", c));
                ct12Veh.at("END-CAR-HRS-" + k + "-X").set(ct15Data.at("END-CAR-HRS", c));
                ct12Veh.at("END-CAR-MIN-" + k + "-X").set(ct15Data.at("END-CAR-MIN", c));
                ct12Veh.at("HRS-FROM-LAST-PM-" + k + "-X").set(ct15Data.at("HRS-FROM-LAST-PM", c));
                ct12Veh.at("HRS-TO-NEXT-PM-" + k + "-X").set(ct15Data.at("HRS-TO-NEXT-PM", c));
                break;
            }
            add(pass, "COUNTER", 1);
        }
        for (int n = 2; n <= 10; n++) {
            if (Mem.compare(ct15Data.at("CON-SIZE", 1), n) == 0) {
                pass.set("LAST-CAR-NO-" + n, "Y");
                break;
            }
        }
    }

    /** VHCT01IS-CL-VALUE */
    private void clValue() {
        for (int k = 1; k <= 10; k++) pass.set("CAR-NO-" + k, " ");
        for (int k = 2; k <= 10; k++) pass.set("LAST-CAR-NO-" + k, " ");
        for (int k = 1; k <= 10; k++) pass.set("CAR-TYPE-" + k, " ");
        for (String f : new String[]{"CURR-LOC", "END-HRS", "END-MIN", "MID-HRS", "MID-MIN", "CUM-HRS", "CUM-MIN", "BRK-HRS", "NEXT-PM",
                "FROM-PM", "MAX-PM", "WAR-IND", "STAT-CHG", "INCD-NO", "INCD-TYPE", "SYMP-CD"}) {
            boolean text = f.equals("CURR-LOC") || f.equals("WAR-IND") || f.equals("STAT-CHG") || f.startsWith("INCD") || f.equals("SYMP-CD");
            for (int k = 1; k <= 10; k++) pass.set("CAR-NO-" + k + "-" + f, text ? " " : 0);
        }
    }

    /** VHCT01IS-MOV-CARH: VHCT015's service history rows into SVR-REC by CAR-ORDER-SRV, their dates made YYYY-MM-DD */
    private void movCarh() {
        clHist();
        svr.set("COUNT-H", 1);
        int turns = 0;
        while (Mem.compare(svr.at("COUNT-H"), svr.at("HIST-COUNT")) <= 0) {
            if (++turns > ENDLESS) throw endless();
            int c = svr.at("COUNT-H").num().intValue();
            for (int k = 1; k <= 10; k++) {
                if (Mem.compare(ct15Data.at("CAR-ORDER-SRV", c), k) != 0) continue;
                String p = "CAR-NO-" + k;
                svr.at("HIST-CAR-NO-" + k).set(ct15Data.at("CAR-NO-SRV", c));
                svr.at("HIST-CAR-TYPE-" + k).set(ct15Data.at("CAR-TYPE-SRV", c));
                svr.at(p + "-END-HRS-SVC").set(ct15Data.at("HIST-END-CAR-HRS-SRV", c));
                svr.at(p + "-END-MIN-SVC").set(ct15Data.at("HIST-END-CAR-MIN-SRV", c));
                svr.at(p + "-MID-HRS-SVC").set(ct15Data.at("HIST-MID-CAR-HRS-SRV", c));
                svr.at(p + "-MID-MIN-SVC").set(ct15Data.at("HIST-MID-CAR-MIN-SRV", c));
                svr.at(p + "-PRV-HRS").set(ct15Data.at("CUM-HRS-PREV-SRV", c));
                svr.at(p + "-PRV-MIN").set(ct15Data.at("CUM-MIN-PREV-SRV", c));
                svr.at(p + "-CUR-HRS").set(ct15Data.at("CURR-CAR-HRS-SRV", c));
                svr.at(p + "-CUR-MIN").set(ct15Data.at("CURR-CAR-MIN-SRV", c));
                dates.at("DATE-MM-DD-YYYY").set(ct15Data.at("DATE-REV-SRV", c));
                dates.set("VAGen_FUNCTION", "YMD");
                Dates.convert(dates);
                ct15Data.at("DATE-REV-SRV", c).set(dates.at("DATE-YYYY-MM-DD"));
                svr.at(p + "-DATE-REV").set(ct15Data.at("DATE-REV-SRV", c));
                break;
            }
            add(svr, "COUNT-H", 1);
        }
    }

    /** VHCT01IS-CL-HIST */
    private void clHist() {
        for (String f : new String[]{"CUR-HRS", "CUR-MIN", "PRV-HRS", "PRV-MIN", "END-HRS-SVC", "END-MIN-SVC", "MID-HRS-SVC", "MID-MIN-SVC"}) {
            for (int k = 1; k <= 10; k++) svr.set("CAR-NO-" + k + "-" + f, 0);
        }
        for (int k = 1; k <= 10; k++) svr.set("CAR-NO-" + k + "-DATE-REV", " ");
    }

    /** VHCT01IS-CHK-INCD: VHCT013, the cars' open incidents: none go on (OTIME), some ask (after CAR-INCD) */
    private void chkIncd() {
        consistKey(ct13Crit);
        calls.call("VHCT013", ct13Crit, ct13Data);
        if (calls.done()) {
            pass.set("CAR-INCD-COUNT", calls.programs.rowCount());
            if (calls.programs.rowCount() == 0) {
                otime();
            } else {
                carIncd();
                trig.set("OPEN-CAR-INCD", "Y");
            }
        }
    }

    /**
     * VHCT01IS-CAR-INCD: the car boxes hidden, then (meant to) shown for the cars with incidents; the loop never moves
     * its own counter (INCD-COUNT), so it never ends when there is a row to look at
     */
    private void carIncd() {
        vehIncd.set("INCD-COUNT", 1);
        hideCars();
        if (Mem.compare(vehIncd.at("INCD-COUNT"), pass.at("CAR-INCD-COUNT")) <= 0) throw endless();
    }

    /** VHCT01IS-OTIME: run time, each car's hours and state, then the train cleared (UPD-CON) */
    private void otime() {
        clearCar();
        pass.at("TIME-INSRV").set(ct11Data.at("TIME-INSRV"));
        runTime();
        valdCar();
        updCon();
    }

    /** VHCT01IS-RUN-TIME: DIFF-HH / DIFF-MM, in to out of service (hours before the revenue day's start count +24) */
    private void runTime() {
        pass.at("WS-TIME-OUTSRV-HH").set(iw.at("TIME-OUTSRV-HH"));
        pass.at("WS-TIME-OUTSRV-MM").set(iw.at("TIME-OUTSRV-MM"));
        pass.at("WS-TIME-OUTSRV-SS").set(iw.at("TIME-OUTSRV-SS"));
        pass.at("WS-TIME-INSRV-HH").set(pass.at("TIME-INSRV-HH"));
        pass.at("WS-TIME-INSRV-MM").set(pass.at("TIME-INSRV-MM"));
        pass.at("WS-TIME-INSRV-SS").set(pass.at("TIME-INSRV-SS"));
        for (String w : new String[]{"WS-TIME-OUTSRV", "WS-TIME-INSRV"}) {
            int hh = Mem.compare(pass.at(w + "-HH"), pass.at("TIME-REV-START-HH"));
            if (hh < 0 || hh == 0 && Mem.compare(pass.at(w + "-MM"), pass.at("TIME-REV-START-MM")) < 0) add(pass, w + "-HH", 24);
        }
        if (cmp("WS-TIME-OUTSRV-MM", "WS-TIME-INSRV-MM") < 0) {
            add(pass, "WS-TIME-OUTSRV-MM", 60);
            add(pass, "WS-TIME-OUTSRV-HH", -1);
        }
        if (cmp("WS-TIME-OUTSRV-HH", "WS-TIME-INSRV-HH") >= 0) {
            diff("DIFF-HH", "WS-TIME-OUTSRV-HH", "WS-TIME-INSRV-HH");
            diff("DIFF-MM", "WS-TIME-OUTSRV-MM", "WS-TIME-INSRV-MM");
        } else if (cmp("WS-TIME-OUTSRV-HH", "WS-TIME-INSRV-HH") < 0) {
            if (Mem.compare(pass.at("WS-TIME-OUTSRV-MM"), 59) > 0) {
                add(pass, "WS-TIME-OUTSRV-MM", -60);
                add(pass, "WS-TIME-OUTSRV-HH", 1);
            }
            if (cmp("WS-TIME-INSRV-MM", "WS-TIME-OUTSRV-MM") < 0) {
                add(pass, "WS-TIME-INSRV-MM", 60);
                add(pass, "WS-TIME-INSRV-HH", -1);
            }
            diff("DIFF-HH", "WS-TIME-OUTSRV-HH", "WS-TIME-INSRV-HH");
            diff("DIFF-MM", "WS-TIME-OUTSRV-MM", "WS-TIME-INSRV-MM");
            pass.set("DIFF-HH", pass.num("DIFF-HH").negate());
            pass.set("DIFF-MM", pass.num("DIFF-MM").negate());
        }
        conMsg.at("CON-MSG-HH").set(pass.at("DIFF-HH"));
        conMsg.at("CON-MSG-MM").set(pass.at("DIFF-MM"));
    }

    /** VHCT01IS-VALD-CAR: CALn for the last car (LAST-CAR-NO-n) down to car 1 */
    private void valdCar() {
        for (int n = 10; n >= 2; n--) {
            if (!Mem.eq(pass.at("LAST-CAR-NO-" + n), "Y")) continue;
            for (int k = n; k >= 1; k--) cal(k);
            return;
        }
    }

    /**
     * VHCT01IS-CAL1..10: car k's hours: an end car (cars 1 and 10, or the last car) or a middle one; cab cars (C1 / C2 /
     * D1 / L1) get end / middle and break-in hours, others break-in hours under warranty; then cumulative and PM hours,
     * its state (STATUS) and the service history
     */
    private void cal(int k) {
        String p = "CAR-NO-" + k;
        if (k == 1 || k == 10 || Mem.eq(pass.at("LAST-CAR-NO-" + k), "Y")) {
            trig.set("END-CAR-SW", "Y");
            trig.set("MID-CAR-SW", "N");
        } else if (k <= 5) {
            trig.set("END-CAR-SW", "N");
            trig.set("MID-CAR-SW", "Y");
        } else {
            trig.set("MID-CAR-SW", "Y");
            trig.set("END-CAR-SW", "N");
        }
        if (cabCar(k)) {
            pass.at("END-CAR-HRS").set(pass.at(p + "-END-HRS"));
            pass.at("END-CAR-MIN").set(pass.at(p + "-END-MIN"));
            pass.at("MID-CAR-HRS").set(pass.at(p + "-MID-HRS"));
            pass.at("MID-CAR-MIN").set(pass.at(p + "-MID-MIN"));
            pass.at("DATE-END-CAR-REV").set(pass.at("DATE-END-CAR-REV-" + k));
            pass.at("TIME-END-CAR").set(pass.at("TIME-END-CAR-" + k));
            cCar();
            pass.at(p + "-END-HRS").set(pass.at("END-CAR-HRS"));
            pass.at(p + "-END-MIN").set(pass.at("END-CAR-MIN"));
            pass.at(p + "-MID-HRS").set(pass.at("MID-CAR-HRS"));
            pass.at(p + "-MID-MIN").set(pass.at("MID-CAR-MIN"));
            breakIn(p);
        } else if (Mem.eq(pass.at((k == 4 ? "CAR-NO-1" : p) + "-WAR-IND"), "Y")) {     // (sic) car 4 reads car 1's warranty
            breakIn(p);
        }
        pass.at("CUM-HRS").set(pass.at(p + "-CUM-HRS"));
        pass.at("CUM-MIN").set(pass.at(p + "-CUM-MIN"));
        svr.at(p + "-PRV-HRS").set(pass.at(p + "-CUM-HRS"));
        svr.at(p + "-PRV-MIN").set(pass.at(p + "-CUM-MIN"));
        accuTime();
        pass.at(p + "-CUM-HRS").set(pass.at("CUM-HRS"));
        pass.at(p + "-CUM-MIN").set(pass.at("CUM-MIN"));
        pass.at("HRS-TO-NEXT-PM").set(pass.at(p + "-NEXT-PM"));
        pass.at("HRS-FROM-LAST-PM").set(pass.at(p + "-FROM-PM"));
        pass.at("HRS-TO-NEXT-PM-MAX").set(pass.at(p + "-MAX-PM"));
        pmHrs();
        pass.at(p + "-NEXT-PM").set(pass.at("HRS-TO-NEXT-PM"));
        pass.at(p + "-FROM-PM").set(pass.at("HRS-FROM-LAST-PM"));
        pass.at("VEH-STAT").set(pass.at(p + "-VEH-STAT"));
        pass.at("VEH-STAT-PREV").set(pass.at(p + "-VEH-STAT-PREV"));
        pass.at("CAR-NO-INCD").set(pass.at(p));
        pass.at("HOME-YRD").set(pass.at(p + "-HOME-YRD"));
        pass.at("CAR-NO").set(pass.at(p));
        pass.set("NO-GO-IND", "N");
        status();
        pass.at(p + "-NO-GO").set(pass.at("NO-GO-IND"));
        pass.set(p + "-STAT-CHG", Mem.eq(pass.at("STAT-CHG-SW"), "Y") ? "Y" : "N");
        pass.at(p + "-VEH-STAT").set(pass.at("VEH-STAT"));
        pass.at(p + "-VEH-STAT-PREV").set(pass.at("VEH-STAT-PREV"));
        pass.at(p + "-INCD-NO").set(ct16Data.at("INCD-NO"));
        pass.at(p + "-INCD-TYPE").set(ct16Data.at("INCD-TYPE"));
        pass.at(p + "-SYMP-CD").set(ct16Data.at("SYMP-CD"));
        if (cabCar(k)) {
            svr.at("END-CAR-HRS-HIST").set(svr.at(p + "-END-HRS-SVC"));
            svr.at("END-CAR-MIN-HIST").set(svr.at(p + "-END-MIN-SVC"));
            svr.at("MID-CAR-HRS-HIST").set(svr.at(p + "-MID-HRS-SVC"));
            svr.at("MID-CAR-MIN-HIST").set(svr.at(p + "-MID-MIN-SVC"));
            svcHist();
            svr.at(p + "-END-HRS-SVC").set(svr.at("END-CAR-HRS-HIST"));
            svr.at(p + "-END-MIN-SVC").set(svr.at("END-CAR-MIN-HIST"));
            svr.at(p + "-MID-HRS-SVC").set(svr.at("MID-CAR-HRS-HIST"));
            svr.at(p + "-MID-MIN-SVC").set(svr.at("MID-CAR-MIN-HIST"));
        }
        svr.at("CURR-CAR-HRS").set(svr.at(p + "-CUR-HRS"));
        svr.at("CURR-CAR-MIN").set(svr.at(p + "-CUR-MIN"));
        svcHit1();
        svr.at(p + "-CUR-HRS").set(svr.at("CURR-CAR-HRS"));
        svr.at(p + "-CUR-MIN").set(svr.at("CURR-CAR-MIN"));
    }

    private boolean cabCar(int k) {
        Mem.Ref t = pass.at("CAR-TYPE-" + k);
        return Mem.eq(t, "C1") || Mem.eq(t, "C2") || Mem.eq(t, "D1") || Mem.eq(t, "L1");
    }

    /** the break-in hours of car p through BRK-HRS */
    private void breakIn(String p) {
        pass.at("BRK-IN-HRS").set(pass.at(p + "-BRK-HRS"));
        pass.at("BRK-IN-HRS-MAX").set(pass.at(p + "-MAX-BRK"));
        brkHrs();
        pass.at(p + "-BRK-HRS").set(pass.at("BRK-IN-HRS"));
    }

    /** VHCT01IS-C-CAR: a car split off at TIME-END-CAR on a revenue date (SPLIT), else the run time added end / middle */
    private void cCar() {
        trig.set("YES-SPLIT", "N");
        pass.at("WS-DATE-END-CAR-REV-YY").set(pass.at("DATE-END-CAR-REV-YY"));
        pass.at("WS-DATE-END-CAR-REV-MM").set(pass.at("DATE-END-CAR-REV-MM"));
        pass.at("WS-DATE-END-CAR-REV-DD").set(pass.at("DATE-END-CAR-REV-DD"));
        if (yes("END-CAR-SW", "Y") && numeric(pass.at("WS-DATE-END-CAR-REV"))) {
            trig.set("YES-SPLIT", "Y");
            split();
            return;
        }
        pass.at("DATE-END-CAR-REV-X").set(pass.at("DATE-END-CAR-REV"));
        pass.at("WS-DATE-END-CAR-REV-YY").set(pass.at("DATE-END-CAR-REV-YY-X"));
        pass.at("WS-DATE-END-CAR-REV-MM").set(pass.at("DATE-END-CAR-REV-MM-X"));
        pass.at("WS-DATE-END-CAR-REV-DD").set(pass.at("DATE-END-CAR-REV-DD-X"));
        if (yes("END-CAR-SW", "Y") && numeric(pass.at("WS-DATE-END-CAR-REV"))) {
            split();
            trig.set("YES-SPLIT", "Y");
            return;
        }
        if (yes("END-CAR-SW", "Y")) addTime(pass, "END-CAR-HRS", "END-CAR-MIN", "DIFF-HH", "DIFF-MM");
        if (yes("MID-CAR-SW", "Y")) addTime(pass, "MID-CAR-HRS", "MID-CAR-MIN", "DIFF-HH", "DIFF-MM");
    }

    /** VHCT01IS-SPLIT: the split times added to the end and middle hours */
    private void split() {
        splitTme();
        addTime(pass, "END-CAR-HRS", "END-CAR-MIN", "DIFF-HH-SPLIT-END", "DIFF-MM-SPLIT-END");
        addTime(pass, "MID-CAR-HRS", "MID-CAR-MIN", "DIFF-HH-SPLIT-MID", "DIFF-MM-SPLIT-MID");
    }

    /** hours += the hours added, minutes += the minutes added, then one hour carried when the minutes pass 59 */
    private void addTime(Mem m, String hrs, String min, String dh, String dm) {
        m.set(hrs, m.num(hrs).add(pass.num(dh)));
        m.set(min, m.num(min).add(pass.num(dm)));
        if (Mem.compare(m.at(min), 59) > 0) {
            add(m, hrs, 1);
            add(m, min, -60);
        }
    }

    /** VHCT01IS-SPLIT-TME: split to out of service (end car) and in service to split (middle cars) */
    private void splitTme() {
        pass.at("WS-TIME-END-CAR-HH").set(pass.at("TIME-END-CAR-HH"));
        pass.at("WS-TIME-END-CAR-MM").set(pass.at("TIME-END-CAR-MM"));
        pass.at("WS-TIME-END-CAR-SS").set(pass.at("TIME-END-CAR-SS"));
        pass.at("WS-TIME-INSRV-HH").set(pass.at("TIME-INSRV-HH"));
        pass.at("WS-TIME-INSRV-MM").set(pass.at("TIME-INSRV-MM"));
        pass.at("WS-TIME-INSRV-SS").set(pass.at("TIME-INSRV-SS"));
        if (cmp("WS-TIME-OUTSRV-MM", "WS-TIME-END-CAR-MM") < 0) {
            add(pass, "WS-TIME-OUTSRV-MM", 60);
            add(pass, "WS-TIME-OUTSRV-HH", -1);
        }
        if (cmp("WS-TIME-OUTSRV-HH", "WS-TIME-END-CAR-HH") >= 0) {
            diff("DIFF-HH-SPLIT-END", "WS-TIME-OUTSRV-HH", "WS-TIME-END-CAR-HH");
            diff("DIFF-MM-SPLIT-END", "WS-TIME-OUTSRV-MM", "WS-TIME-END-CAR-MM");
        } else if (cmp("WS-TIME-OUTSRV-HH", "WS-TIME-END-CAR-HH") < 0) {
            if (Mem.compare(pass.at("WS-TIME-OUTSRV-MM"), 59) > 0) {
                add(pass, "WS-TIME-OUTSRV-MM", -60);
                add(pass, "WS-TIME-OUTSRV-HH", 1);
            }
            if (cmp("WS-TIME-END-CAR-MM", "WS-TIME-OUTSRV-MM") < 0) {
                add(pass, "WS-TIME-END-CAR-MM", 60);
                add(pass, "WS-TIME-END-CAR-HH", -1);
            }
            diff("DIFF-HH-SPLIT-END", "WS-TIME-OUTSRV-HH", "WS-TIME-END-CAR-HH");
            diff("DIFF-MM-SPLIT-END", "WS-TIME-OUTSRV-MM", "WS-TIME-END-CAR-MM");
        }
        if (cmp("WS-TIME-END-CAR-MM", "WS-TIME-INSRV-MM") < 0) {
            add(pass, "WS-TIME-END-CAR-MM", 60);
            add(pass, "WS-TIME-END-CAR-HH", -1);
        }
        if (cmp("WS-TIME-END-CAR-HH", "WS-TIME-INSRV-HH") >= 0) {
            diff("DIFF-HH-SPLIT-MID", "WS-TIME-END-CAR-HH", "WS-TIME-INSRV-HH");
            diff("DIFF-MM-SPLIT-MID", "WS-TIME-END-CAR-MM", "WS-TIME-INSRV-MM");
        } else if (cmp("WS-TIME-END-CAR-HH", "WS-TIME-INSRV-HH") < 0) {
            if (Mem.compare(pass.at("WS-TIME-INSRV-MM"), 59) > 0) {
                add(pass, "WS-TIME-INSRV-MM", -60);
                add(pass, "WS-TIME-INSRV-HH", 1);
            }
            if (cmp("WS-TIME-END-CAR-MM", "WS-TIME-INSRV-MM") < 0) {
                add(pass, "WS-TIME-END-CAR-MM", 60);
                add(pass, "WS-TIME-END-CAR-HH", -1);
            }
            diff("DIFF-HH-SPLIT-MID", "WS-TIME-END-CAR-HH", "WS-TIME-INSRV-HH");
            diff("DIFF-MM-SPLIT-MID", "WS-TIME-END-CAR-MM", "WS-TIME-INSRV-MM");
            pass.set("DIFF-HH-SPLIT-END", pass.num("DIFF-HH").negate());       // (sic) DIFF-HH, not the split hours
        }
    }

    /** VHCT01IS-BRK-HRS: break-in hours up to their maximum, CURR-SVC-HRS what goes over */
    private void brkHrs() {
        svr.set("CURR-SVC-HRS", 0);
        int c = cmp("BRK-IN-HRS", "BRK-IN-HRS-MAX");
        if (c >= 0) {
            svr.at("CURR-SVC-HRS").set(pass.at("DIFF-HH"));
            if (Mem.compare(pass.at("DIFF-MM"), 29) > 0) add(svr, "CURR-SVC-HRS", 1);
            svr.set("CURR-SVC-HRS", pass.num("BRK-IN-HRS").subtract(pass.num("BRK-IN-HRS-MAX")));
        } else {
            pass.set("BRK-IN-HRS", pass.num("BRK-IN-HRS").add(pass.num("DIFF-HH")));
            if (Mem.compare(pass.at("DIFF-MM"), 29) > 0) add(pass, "BRK-IN-HRS", 1);
            if (cmp("BRK-IN-HRS", "BRK-IN-HRS-MAX") > 0) svr.set("CURR-SVC-HRS", pass.num("BRK-IN-HRS").subtract(pass.num("BRK-IN-HRS-MAX")));
        }
    }

    /** VHCT01IS-ACCU-TIME */
    private void accuTime() {
        addTime(pass, "CUM-HRS", "CUM-MIN", "DIFF-HH", "DIFF-MM");
    }

    /** VHCT01IS-PM-HRS */
    private void pmHrs() {
        pass.set("HRS-FROM-LAST-PM", pass.num("HRS-FROM-LAST-PM").add(pass.num("DIFF-HH")));
        if (Mem.compare(pass.at("DIFF-MM"), 29) > 0) add(pass, "HRS-FROM-LAST-PM", 1);
        pass.set("HRS-TO-NEXT-PM", pass.num("HRS-TO-NEXT-PM-MAX").subtract(pass.num("HRS-FROM-LAST-PM")));
    }

    /** VHCT01IS-STATUS: ERROR goes back to the state before; USABLE becomes NO GO (INCD-STAT); else CHK-DVS */
    private void status() {
        if (Mem.eq(pass.at("VEH-STAT"), "ERROR")) {
            pass.at("VEH-STAT").set(pass.at("VEH-STAT-PREV"));
            pass.set("VEH-STAT-PREV", " ");
            pass.set("STAT-CHG-SW", "Y");
        } else if (Mem.eq(pass.at("VEH-STAT"), "USABLE")) {
            incdStat();
            pass.at("VEH-STAT-PREV").set(pass.at("VEH-STAT"));
            pass.set("VEH-STAT", "NO GO");
            pass.set("STAT-CHG-SW", "Y");
            pass.set("NO-GO-IND", "Y");
        } else {
            pass.set("STAT-CHG-SW", "N");
            chkDvs();
        }
    }

    /** VHCT01IS-INCD-STAT: VHCT016, the car's open incident; found: UPD-INC */
    private void incdStat() {
        ct16Crit.at("CAR-NO").set(pass.at("CAR-NO-INCD"));
        calls.call("VHCT016", ct16Crit, ct16Data);
        if (calls.done() && calls.programs.rowCount() > 0) updInc();
        else trig.set("NO-INCD", "Y");
    }

    /** VHCT01IS-UPD-INC: VHCT017 */
    private void updInc() {
        ct17Crit.at("INCD-NO").set(ct16Data.at("INCD-NO"));
        ct17Data.at("TERM-LAST-UPD").set(a01.at("TERM-ID"));
        ct17Data.at("HOME-YRD").set(pass.at("HOME-YRD"));
        calls.call("VHCT017", ct17Crit, ct17Data);
        if (!calls.done()) failed();
    }

    /** VHCT01IS-CHK-DVS: a car that was GO / USABLE: VHCT019, its incidents; some: UPD-DVS */
    private void chkDvs() {
        if (!(Mem.eq(pass.at("VEH-STAT-PREV"), "GO") || Mem.eq(pass.at("VEH-STAT-PREV"), "USABLE"))) return;
        ct19Crit.at("CAR-NO").set(pass.at("CAR-NO"));
        calls.call("VHCT019", ct19Crit, ct19Data);
        if (calls.done() && (calls.programs.rowCount() > 0 || Mem.compare(ct19Data.at("INCD-COUNT-X"), 0) > 0)) updDvs();
    }

    /** VHCT01IS-UPD-DVS: VHCT018 */
    private void updDvs() {
        ct18Data.at("CAR-NO").set(pass.at("CAR-NO"));
        ct18Crit.at("TYPE-IND").set(ct19Data.at("INCD-TYPE"));
        ct18Data.at("DATE-INCD-OCCR-REV").set(pass.at("DATE-REV"));
        ct18Data.at("CURR-LOC").set(iw.at("YARD-LOC"));
        calls.call("VHCT018", ct18Crit, ct18Data);
        if (!calls.done()) failed();
    }

    /** VHCT01IS-SVC-HIST: the history's end / middle hours, by the split times or the run time */
    private void svcHist() {
        if (yes("YES-SPLIT", "Y")) {
            addTime(svr, "END-CAR-HRS-HIST", "END-CAR-MIN-HIST", "DIFF-HH-SPLIT-END", "DIFF-MM-SPLIT-END");
            addTime(svr, "MID-CAR-HRS-HIST", "MID-CAR-MIN-HIST", "DIFF-HH-SPLIT-MID", "DIFF-MM-SPLIT-MID");
        } else {
            if (yes("END-CAR-SW", "Y")) addTime(svr, "END-CAR-HRS-HIST", "END-CAR-MIN-HIST", "DIFF-HH", "DIFF-MM");
            if (yes("MID-CAR-SW", "Y")) addTime(svr, "MID-CAR-HRS-HIST", "MID-CAR-MIN-HIST", "DIFF-HH", "DIFF-MM");
        }
    }

    /** VHCT01IS-SVC-HIT1 */
    private void svcHit1() {
        addTime(svr, "CURR-CAR-HRS", "CURR-CAR-MIN", "DIFF-HH", "DIFF-MM");
    }

    // ---- clearing the train ----------------------------------------------------------------------------------------

    /** VHCT01IS-UPD-CON: VHCT012 with the consist, the cars, their history and states; then VHCT01A (CALL-CICS) */
    private void updCon() {
        ct12Crit.at("CON-NO").set(iw.at("CON-NO"));
        ct12Crit.at("DASH-NO").set(ct11Data.at("DASH-NO"));
        ct12Crit.at("DATE-INSRV-REV").set(ct11Data.at("DATE-INSRV-REV"));
        ct12Crit.at("DATE-INSRV").set(ct11Data.at("DATE-INSRV"));
        ct12Crit.at("TIME-INSRV").set(ct11Data.at("TIME-INSRV"));
        ct12Crit.at("RUN-TIME-HRS").set(pass.at("DIFF-HH"));
        ct12Crit.at("RUN-TIME-MIN").set(pass.at("DIFF-MM"));
        ct12Crit.at("TIME-OUTSRV").set(iw.at("TIME-OUTSRV"));
        ct12Crit.at("DATE-OUTSRV").set(pass.at("DATE-REV"));
        ct12Crit.at("CON-SIZE").set(ct11Data.at("CON-SIZE"));
        ct12Crit.at("TERM-LAST-UPD").set(a01.at("TERM-ID"));
        ct12Crit.at("CURR-LOC").set(iw.at("YARD-LOC"));
        ct12Crit.at("WHERE-IS-CAR").set(iw.at("WHERE-IS-CAR"));
        ct12Crit.at("TERM-ID").set(a01.at("TERM-ID"));
        ct12Crit.at("USER-GROUP").set(a01.at("USER-GROUP"));
        ct12Veh.at("CON-NO").set(iw.at("CON-NO"));
        ct12Veh.at("DASH-NO").set(ct11Data.at("DASH-NO"));
        ct12Veh.at("WHERE-IS-CAR").set(iw.at("WHERE-IS-CAR"));
        ct12Veh.at("CURR-LOC").set(iw.at("YARD-LOC"));
        ct12Crit.at("MADE-IN-ERR-IND").set(iw.at("MADE-IN-ERR-IND"));
        for (int k = 1; k <= 10; k++) {
            String p = "CAR-NO-" + k;
            ct12Veh.at("VEH-STAT-" + k).set(pass.at(p + "-VEH-STAT"));
            ct12Veh.at("VEH-STAT-X-" + k).set(ct15Data.at("VEH-STAT", k));
            ct12Veh.at("CAR-NO-" + k).set(pass.at(p));
            ct12Veh.at("VEH-STAT-PREV-" + k).set(pass.at(p + "-VEH-STAT-PREV"));
            ct12Veh.at("END-CAR-HRS-" + k).set(pass.at(p + "-END-HRS"));
            ct12Veh.at("END-CAR-MIN-" + k).set(pass.at(p + "-END-MIN"));
            ct12Veh.at("MID-CAR-HRS-" + k).set(pass.at(p + "-MID-HRS"));
            ct12Veh.at("MID-CAR-MIN-" + k).set(pass.at(p + "-MID-MIN"));
            ct12Veh.at("CUM-HRS-" + k).set(pass.at(p + "-CUM-HRS"));
            ct12Veh.at("CUM-MIN-" + k).set(pass.at(p + "-CUM-MIN"));
            ct12Veh.at("BRK-IN-HRS-" + k).set(pass.at(p + "-BRK-HRS"));
            ct12Veh.at("HRS-TO-NEXT-PM-" + k).set(pass.at(p + "-NEXT-PM"));
            ct12Veh.at("HRS-FROM-LAST-PM-" + k).set(pass.at(p + "-FROM-PM"));
        }
        ct12VehH.at("WS-DATE-REV").set(pass.at("DATE-REV"));
        for (int k = 1; k <= 10; k++) {
            String p = "CAR-NO-" + k;
            ct12VehH.at("DATE-REV-" + k).set(svr.at(p + "-DATE-REV"));
            ct12VehH.at("CAR-NO-" + k).set(svr.at("HIST-CAR-NO-" + k));
            ct12VehH.at("CURR-CAR-HRS-" + k).set(svr.at(p + "-CUR-HRS"));
            ct12VehH.at("CURR-CAR-MIN-" + k).set(svr.at(p + "-CUR-MIN"));
            ct12VehH.at("END-CAR-HRS-" + k).set(svr.at(p + "-END-HRS-SVC"));
            ct12VehH.at("END-CAR-MIN-" + k).set(svr.at(p + "-END-MIN-SVC"));
            ct12VehH.at("MID-CAR-HRS-" + k).set(svr.at(p + "-MID-HRS-SVC"));
            ct12VehH.at("MID-CAR-MIN-" + k).set(svr.at(p + "-MID-MIN-SVC"));
            ct12VehH.at("CUM-HRS-PREV-" + k).set(svr.at(p + "-PRV-HRS"));
            ct12VehH.at("CUM-MIN-PREV-" + k).set(svr.at(p + "-PRV-MIN"));
        }
        moveHist();
        calls.call("VHCT012", ct12Crit, ct12Veh, ct12VehH, ct12VehS);
        if (calls.done()) {
            if (Mem.eq(ct12Crit.at("ERROR-YARD-TRACK"), "Y")) {
                conMsg.set("CON-MSG-3-X", "No room on ");
                conMsg.at("CON-MSG-3-XX").set(ct12Crit.at("CURR-LOC"));
                conMsg.set("CON-MSG-3-XXX", " Pseudo Track for new location (can only hold");
                conMsg.at("CON-MSG-3-XXXX").set(ct12Crit.at("MAX-POSN"));
                conMsg.set("CON-MSG-3-XXXXX", " cars).");
            } else {
                trig.set("COMPL-CLEAR", "Y");
                callCics();
            }
        } else {
            failed();
        }
    }

    /** VHCT01IS-MOVE-HIST: the cars' state changes for VHCT012 */
    private void moveHist() {
        for (int k = 1; k <= 10; k++) ct12VehS.at("STAT-CHG-" + k).set(pass.at("CAR-NO-" + k + "-STAT-CHG"));
        for (int k = 1; k <= 10; k++) ct12VehS.at("CAR-NO-" + k).set(pass.at("CAR-NO-" + k));
        ct12VehS.at("DATE-STAT-CHG-REV").set(pass.at("DATE-REV"));
        for (int k = 1; k <= 10; k++) ct12VehS.at("VEH-STAT-NEW-" + k).set(pass.at("CAR-NO-" + k + "-VEH-STAT"));
        for (int k = 1; k <= 10; k++) ct12VehS.at("VEH-STAT-PREV-" + k).set(pass.at("CAR-NO-" + k + "-VEH-STAT-PREV"));
        ct12VehS.at("STAT-CHG-LOC").set(iw.at("YARD-LOC"));
        for (int k = 1; k <= 10; k++) ct12VehS.at("HOME-YRD-" + k).set(pass.at("CAR-NO-" + k + "-HOME-YRD"));
        ct12VehS.at("WHERE-IS-CAR").set(iw.at("WHERE-IS-CAR"));
        ct12VehS.at("CON-NO").set(iw.at("CON-NO"));
        ct12VehS.at("DASH-NO").set(ct11Data.at("DASH-NO"));
        for (int k = 1; k <= 10; k++) ct12VehS.at("INCD-NO-" + k).set(pass.at("CAR-NO-" + k + "-INCD-NO"));
        for (int k = 1; k <= 10; k++) ct12VehS.at("INCD-TYPE-" + k).set(pass.at("CAR-NO-" + k + "-INCD-TYPE"));
        for (int k = 1; k <= 10; k++) ct12VehS.at("SYMP-CD-" + k).set(pass.at("CAR-NO-" + k + "-SYMP-CD"));
        for (int k = 1; k <= 10; k++) ct12VehS.at("CUM-HRS-" + k).set(pass.at("CAR-NO-" + k + "-CUM-HRS"));
        for (int k = 1; k <= 10; k++) ct12VehS.at("CUM-MIN-" + k).set(pass.at("CAR-NO-" + k + "-CUM-MIN"));
        ct12VehS.at("TERM-LAST-UPD").set(a01.at("TERM-ID"));
    }

    /** VHCT01IS-CALL-CICS: VHCT01A once per NO GO car (cars 2..10 re-copy the consist first, CALL-CICX) */
    private void callCics() {
        ct1aCrit.clear();
        cicx();
        for (int k = 1; k <= 10; k++) {
            if (!Mem.eq(pass.at("CAR-NO-" + k + "-VEH-STAT"), "NO GO")) continue;
            ct1aCrit.at("CON-CAR-1").set(pass.at("CAR-NO-" + k));
            ct1aCrit.at("NOGO-MSG-IND-1").set(pass.at("CAR-NO-" + k + "-NO-GO"));
            if (k > 1) cicx();
            calls.call("VHCT01A", ct1aCrit, ct1aData);
        }
        if (Mem.eq(ct1aCrit.at("CON-CAR-1"), " ")) {
            ct1aCrit.at("CON-CAR-1").set(pass.at("CAR-NO-1"));
            ct1aCrit.at("NOGO-MSG-IND-1").set(pass.at("CAR-NO-1-NO-GO"));
        }
    }

    /** VHCT01IS-CALL-CICX (and the start of CALL-CICS): the consist and its cars into VHCT01A_CRIT */
    private void cicx() {
        ct1aCrit.at("YARD-LOC").set(iw.at("YARD-LOC"));
        ct1aCrit.at("TIME-OUTSRV").set(iw.at("TIME-OUTSRV"));
        ct1aCrit.at("CON-NO").set(iw.at("CON-NO"));
        ct1aCrit.at("DASH-NO").set(ct11Data.at("DASH-NO"));
        ct1aCrit.at("DATE-INSRV-REV").set(ct11Data.at("DATE-INSRV-REV"));
        ct1aCrit.at("DATE-INSRV").set(ct11Data.at("DATE-INSRV"));
        ct1aCrit.at("TIME-INSRV").set(ct11Data.at("TIME-INSRV"));
        ct1aCrit.at("USER-GROUP").set(a01.at("USER-GROUP"));
        ct1aCrit.at("TERM-ID").set(a01.at("TERM-ID"));
        ct1aCrit.at("CON-SIZE").set(ct11Data.at("CON-SIZE"));
        ct1aCrit.at("CON-STAT").set(ct11Data.at("CON-STAT"));
        for (int k = 1; k <= 10; k++) ct1aCrit.at("CON-CAR-X-" + k).set(pass.at("CAR-NO-" + k));
    }

    // ---- the messages --------------------------------------------------------------------------------------------------

    /** VHCT01IS-CON-MSG: the consist messages, and the success message (train, yard, run time) */
    private void conMessage() {
        conError("CON-NOT-INSRV", "CONSIST NOT IN SERVICE", "-CONSIST NOT IN SERVICE");
        conError("CON-STAT-ERROR", "CONSIST STATUS ERROR", "-CONSIST STATUS ERROR");
        conError("CON-NUMERIC-ERR", "CONSIST NUMERIC ERROR", "-CONSIST MUST BE > 99");
        conError("CON-NOT-EXIST", "CONSIST NOT EXIST", "-CONSIST MUST BE > 99");
        if (yes("COMPL-CLEAR", "Y")) {
            trig.set("COMPL-CLEAR", " ");
            conMsg.set("CON-MSG-2-X", "TRAIN ");
            conMsg.at("CON-MSG-2-XX").set(iw.at("CON-NO"));
            conMsg.set("CON-MSG-2-XXX", " SUCCESSFULLY CLEARED TO ");
            conMsg.at("CON-MSG-2-XXXX").set(iw.at("YARD-LOC"));
            conMsg.set("CON-MSG-2-XXXXX", ". RUN TIME ");
            conMsg.set("CON-MSG-FILLER", ":");
            conMsg.at("CON-MSG-1").set(conMsg.at("CON-MSG-2"));
        }
    }

    private void conError(String trigger, String text, String rest) {
        if (!yes(trigger, "Y")) return;
        conMsg.set("CON-MSG-1", text);
        trig.set(trigger, " ");
        conMsg.at("CON-MESSAGE").set(iw.at("CON-NO"));
        conMsg.at("CON-MSG-1-X").set(conMsg.at("CON-MESSAGE"));
        conMsg.set("CON-MSG-1-XX", rest);
    }

    /** VHCT01IS-TIME-MSG: the time, made-in-error and yard messages */
    private void timeMessage() {
        timeError("TIME-NOT-NUMERIC", "TIME OUT OF SERVICE SHOULD BE NUMERIC");
        timeError("TIME-OUT-RANGE", "TIME HOURS SHOULD BETWEEN 00-23, TIME MINUTES SHOULD BETWEEN 00-59");
        timeError("TIME-ERROR", "TIME OUT OF SERVICE SHOULD NOT BE BLANK");
        if (yes("TIME-OUT-ERROR", "Y")) {
            timeMsg.set("MSG-3", "Out-of-Service time must be greater than In-Service time");
            timeMsg.at("MSG-3-XX-1").set(iw.at("TIME-INSRV-HH-Y"));
            timeMsg.set("MSG-3-XX-2", ":");
            timeMsg.at("MSG-3-XX-3").set(iw.at("TIME-INSRV-MM-Y"));
            timeMsg.at("MSG-1").set(timeMsg.at("MSG-3"));
            trig.set("TIME-OUT-ERROR", " ");
        }
        if (yes("MADE-IN-ERROR-SW", "Y")) {
            timeMsg.set("MSG-1", "MADE IN ERROR SHOULD BE Y OR N");
            trig.set("MADE-IN-ERROR-SW", " ");
        }
        if (yes("YARD-LOC-BLANK", "Y")) {
            timeMsg.set("MSG-1-XX", "-YARD INVALID");
            timeMsg.at("MSG-1-X").set(iw.at("YARD-LOC"));
            trig.set("YARD-LOC-BLANK", " ");
        }
    }

    private void timeError(String trigger, String text) {
        if (!yes(trigger, "Y")) return;
        timeMsg.set("MSG-1", text);
        trig.set(trigger, " ");
    }

    // ---- helpers -------------------------------------------------------------------------------------------------------

    /** a trigger field equal to a value */
    private boolean yes(String trigger, String value) {
        return Mem.eq(trig.at(trigger), value);
    }

    /** PASSVALUE field a against field b */
    private int cmp(String a, String b) {
        return Mem.compare(pass.at(a), pass.at(b));
    }

    /** PASSVALUE: to = a - b */
    private void diff(String to, String a, String b) {
        pass.set(to, pass.num(a).subtract(pass.num(b)));
    }

    private static void add(Mem m, String field, int n) {
        m.set(field, m.num(field).add(BigDecimal.valueOf(n)));
    }

    /** EGL "is numeric" on a text field: not blank, and digits only (blanks at the end left off) */
    private static boolean numeric(Mem.Ref field) {
        return Dates.numeric(field.text());
    }

    private static IllegalStateException endless() {
        return new IllegalStateException("the screen logic did not finish (loop)");
    }
}
