package com.bart.maris.rules.consist;

import com.bart.maris.rules.Egl;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * The statement groups old VHLT01I (lay-up) and VHTR01I (reconfigure) share word for word, on each screen's own records:
 * the yards and the clock (-INIT, -YRD-LOC, -LOC, -DATE, -TIME), the time checks (-VALID-TME, -OSRV-TIME, -TIME-MSG), and
 * taking a train out of service: -CKCO-IND (VHLT014 train incidents), -CHK-CAR (VHLT015 cars, -MOVE-CAR / -MOVE-CARX,
 * -MOV-CARH), -CHK-INCD (VHLT013 car incidents), -OTIME, -RUN-TIME, -VALD-CAR with -CAL1..-CAL10 and the hour groups
 * (-C-CAR, -SPLIT, -SPLIT-TME, -ACCU-TIME, -BRK-HRS, -PM-HRS, -SVC-HIST, -SVC-HIT1, -STATUS, -INCD-STAT, -UPD-INC, -CHK-DVS,
 * -UPD-DVS), -UPD-CON with -MOVE-HIST, and -CALL-CICS. Where the two differ (the program -UPD-CON calls, what -OTIME and
 * -CHK-INCD add) the screen's class says.
 *
 * <p>Kept as the screens did it:
 * <ul>
 * <li>-CAL4 looks at car 1's warranty flag (CAR-NO-1-WAR-IND), not car 4's;</li>
 * <li>-UPD-CON's "No room on ... Pseudo Track" message (CON-MSG-3) is built but never shown;</li>
 * <li>a loop whose 3-digit counter can never pass its limit (a VHLT015 history count of 999) never ends; the rules stop
 *     with {@link IllegalStateException} there (the engine stopped at its step limit).</li>
 * </ul>
 */
abstract class LayUpCore {
    static final String LOOP = "the screen logic did not finish (loop)";
    /** the most turns of a 3-digit loop counter before it is clear it never ends */
    static final int ENDLESS = 100_000;

    final Calls calls;
    final Clock clock;
    final Logic logic = new Logic();

    final Mem iw, pass, svr, trig, conMsg, timeMsg;
    final Mem ws15 = rec("MRSWaysideRepair.WS15IW-TIME");
    final Mem lt10c = rec("MRSVehicleConsist.VHLT010_CRIT"), lt10d = rec("MRSVehicleConsist.VHLT010_DATA");
    final Mem lt11c = rec("MRSVehicleConsist.VHLT011_CRIT"), lt11d = rec("MRSVehicleConsist.VHLT011_DATA");
    final Mem lt13c = rec("MRSVehicleConsist.VHLT013_CRIT"), lt13d = rec("MRSVehicleConsist.VHLT013_DATA");
    final Mem lt14c = rec("MRSVehicleConsist.VHLT014_CRIT"), lt14d = rec("MRSVehicleConsist.VHLT014_DATA");
    final Mem lt15c = rec("MRSVehicleConsist.VHLT015_CRIT"), lt15d = rec("MRSVehicleConsist.VHLT015_DATA");
    final Mem lt16c = rec("MRSVehicleConsist.VHLT016_CRIT"), lt16d = rec("MRSVehicleConsist.VHLT016_DATA");
    final Mem lt17c = rec("MRSVehicleConsist.VHLT017_CRIT"), lt17d = rec("MRSVehicleConsist.VHLT017_DATA");
    final Mem lt18c = rec("MRSVehicleConsist.VHLT018_CRIT"), lt18d = rec("MRSVehicleConsist.VHLT018_DATA");
    final Mem lt19c = rec("MRSVehicleConsist.VHLT019_CRIT"), lt19d = rec("MRSVehicleConsist.VHLT019_DATA");
    final Mem tr12d = rec("MRSVehicleConsist.VHTR012_DATA");
    final Mem revcC = rec("MRSCommonCode.VHXREVC_CRIT"), revcD = rec("MRSCommonCode.VHXREVC_DATA");
    final Mem dates = rec("MRSCommonCode.XXDATEW");
    final Mem a01 = rec("MRSVehicleMenu.VH01A01_DATA");
    final Mem xxmsg = rec("MRSCommonCode.XXMESSAGE"), ext = rec("MRSCommonCode.XXEXT_CALL_Level77Items");
    /** the train being taken out of service (VHLT009_DATA, or VHTR011_DATA's first row) */
    Mem con;
    /** what -UPD-CON writes with (VHLT012_CRIT.. / VHTR016_CRIT..) */
    Mem upd, veh, vehH, vehS;
    /** -CALL-CICS's records */
    Mem cicsC, cicsD;

    LayUpCore(Calls calls, Clock clock, String prefix) {
        this.calls = calls;
        this.clock = clock;
        iw = rec("MRSVehicleConsist." + prefix);
        pass = rec("MRSVehicleConsist." + prefix + "-PASSVALUE");
        svr = rec("MRSVehicleConsist." + prefix + "-SVR-REC");
        trig = rec("MRSVehicleConsist." + prefix + "-TRIGGER");
        conMsg = rec("MRSVehicleConsist." + prefix + "-CON-MSG");
        timeMsg = rec("MRSVehicleConsist." + prefix + "-TIME-MSG");
        logic.watch(iw, pass, svr, trig, conMsg, timeMsg, ws15, lt10c, lt10d, lt11c, lt11d, lt13c, lt13d, lt14c, lt14d, lt15c, lt15d,
                lt16c, lt16d, lt17c, lt17d, lt18c, lt18d, lt19c, lt19d, tr12d, revcC, revcD, dates, a01, xxmsg, ext);
    }

    static Mem rec(String q) {
        return ConsistLayouts.record(q);
    }

    /** the old screen's name (XXEXT_CALL.UEXTNAM) */
    abstract String screen();

    // ---- small EGL helpers ----------------------------------------------------------------------------------------

    static void cp(Mem to, String tf, Mem from, String ff, int... idx) {
        to.at(tf).set(from.at(ff, idx));
    }

    static boolean is(Mem m, String f, Object v, int... idx) {
        return Mem.eq(m.at(f, idx), v);
    }

    static void add(Mem m, String f, Object v) {
        m.set(f, m.num(f).add(Mem.number(v instanceof Mem.Ref r ? r.read() : v)));
    }

    static BigDecimal n(Mem m, String f, int... idx) {
        return m.num(f, idx);
    }

    /** EGL "is numeric": a NUM field's characters all digits, a text all digits (blanks at the end left off) */
    static boolean numeric(Mem.Ref r) {
        Layout.Field f = r.field();
        if (!f.group() && f.type().zoned()) {
            String s = r.raw();
            return s.chars().allMatch(Character::isDigit);
        }
        if (!f.group() && (f.type().binary() || f.type().packed())) return true;
        return Dates.numeric(r.text());
    }

    boolean done() {
        return calls.done();
    }

    /** XDCONTROL's message (UMSGCODE, UMSGINS[1..3]) into XXMESSAGE */
    void programMessage() {
        xxmsg.set("UMSGCODE", calls.msgCode());
        for (int i = 1; i <= 3; i++) xxmsg.set("UMSGINS", calls.msgIns(i), i);
    }

    /** MRSCommonCode.XXA0IS-CHECK_EXT */
    void checkExt() {
        if (calls.wentThrough()) {
            ext.set("URC", 0);
            return;
        }
        ext.set("URC", 99);
        xxmsg.set("UMSGCODE", "EXT CALL ERROR");
        xxmsg.at("UMSGINS", 1).set(ext.at("UEXTNAM"));
        xxmsg.at("UMSGINS", 2).set(ext.at("UAPPLNAM"));
        xxmsg.set("UMSGINS", calls.errorCode(), 3);
    }

    // ---- opening: yards, date, time -------------------------------------------------------------------------------

    /** -INIT: the yards the user group may use (VHLT010), then the screen's own opening groups */
    void init() {
        cp(lt10c, "USER-GROUP", a01, "USER-GROUP");
        ext.set("UEXTNAM", "VHLT01I");                                    // VHTR01I's says VHLT01I too
        ext.set("UAPPLNAM", "VHLT010");
        calls.call("VHLT010", lt10c, lt10d);
        if (is(ext, "URC", 0)) {
            if (done()) initDone();
            else programMessage();
        }
    }

    /** what -INIT does once the yards are read */
    abstract void initDone();

    /** -YRD-LOC: the index of the user group's yard among the yards */
    void yrdLoc() {
        iw.set("COUNTER", 1);
        pass.set("YRD-IDX", 0);
        int steps = 0;
        while (Mem.compare(iw.at("COUNTER"), calls.programs.rowCount()) <= 0) {
            if (++steps > ENDLESS) throw new IllegalStateException(LOOP);
            int c = iw.at("COUNTER").num().intValue();
            if (Mem.eq(lt10d.at("YRD", c), lt10c.at("YRD-TRKG-YRD"))) {
                pass.at("YRD-IDX").set(iw.at("COUNTER"));
                add(iw, "COUNTER", 1);
            }
            add(iw, "COUNTER", 1);
        }
    }

    /** -LOC: a yard's transfer / storage tracks (VHLT011) */
    void loc() {
        cp(lt11c, "YRD-TRKG-YRD", iw, "YRD-TRKG-YRD");
        ext.set("UEXTNAM", "VHLT01I");
        ext.set("UAPPLNAM", "VHLT011");
        calls.call("VHLT011", lt11c, lt11d);
        if (is(ext, "URC", 0) && !done()) programMessage();
    }

    /** -DATE: the revenue date (VHXREVC) as YYYY-MM-DD, today's date and the revenue day's start */
    void date() {
        revcC.set("SEL-IDX", 3);
        calls.call("VHXREVC", revcC, revcD);
        if (done()) {
            cp(pass, "TEMP-DATE", revcD, "REVENUE-DATE");
            cp(pass, "DATE-REV", pass, "TEMP-DATE");
            cp(dates, "DATE-MM-DD-YYYY", pass, "DATE-REV");
            dates.set("VAGen_FUNCTION", "YMD");
            Dates.convert(dates);
            cp(pass, "DATE-REV", dates, "DATE-YYYY-MM-DD");
            LocalDateTime now = LocalDateTime.now(clock);
            revcD.set("SYSTEM-TIME", Egl.formattedTime(now));
            pass.set("DATE-CURRENT", new BigDecimal(now.format(DateTimeFormatter.ofPattern("yyyyMMdd"))));
            cp(pass, "TIME-REV-START", revcD, "TIME-REV-START");
        }
    }

    /** -TIME: the current time (VHTR012) as the time out of service */
    void time() {
        calls.call("VHTR012", tr12d);
        if (done()) cp(iw, "TIME-OUTSRV", tr12d, "CURRENT-TIME");
    }

    // ---- the time out of service ----------------------------------------------------------------------------------

    /** -VALID-TME: hours 00-23 and minutes 00-59, digits */
    void validTme() {
        cp(iw, "TIME-OUTSRV-HH-X", iw, "TIME-OUTSRV-HH");
        cp(iw, "TIME-OUTSRV-MM-X", iw, "TIME-OUTSRV-MM");
        cp(iw, "TIME-OUTSRV-HH-Y", iw, "TIME-OUTSRV-HH");
        cp(iw, "TIME-OUTSRV-MM-Y", iw, "TIME-OUTSRV-MM");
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

    /** -OSRV-TIME: the time out of service must not be before the train went into service (hours 00-02 count as 24-26) */
    void osrvTime() {
        cp(iw, "TIME-INSRV-HH-Y", pass, "TIME-INSRV-X-HH");
        cp(iw, "TIME-INSRV-MM-Y", pass, "TIME-INSRV-X-MM");
        cp(iw, "TIME-OUTSRV-HH-Y", iw, "TIME-OUTSRV-HH-X");
        cp(iw, "TIME-OUTSRV-MM-Y", iw, "TIME-OUTSRV-MM-X");
        if (Mem.compare(iw.at("TIME-OUTSRV-HH-Y"), 0) >= 0 && Mem.compare(iw.at("TIME-OUTSRV-HH-Y"), 2) <= 0) add(iw, "TIME-OUTSRV-HH-Y", 24);
        if (Mem.compare(iw.at("TIME-INSRV-HH-Y"), 0) >= 0 && Mem.compare(iw.at("TIME-INSRV-HH-Y"), 2) <= 0) add(iw, "TIME-INSRV-HH-Y", 24);
        int h = Mem.compare(iw.at("TIME-OUTSRV-HH-Y"), iw.at("TIME-INSRV-HH-Y"));
        if (h < 0 || h == 0 && Mem.compare(iw.at("TIME-OUTSRV-MM-Y"), iw.at("TIME-INSRV-MM-Y")) < 0) {
            trig.set("TIME-OUT-ERROR", "Y");
            trig.set("CON-ERROR", "Y");
            trig.set("TIME-OUT-ERR", "Y");
        }
    }

    /** -TIME-MSG: the time and yard messages (run by the trigger fields) */
    void timeMsg() {
        if (is(trig, "TIME-NOT-NUMERIC", "Y")) {
            timeMsg.set("MSG-1", "TIME OUT OF SERVICE SHOULD BE NUMERIC");
            trig.set("TIME-NOT-NUMERIC", " ");
        }
        if (is(trig, "TIME-OUT-RANGE", "Y")) {
            timeMsg.set("MSG-1", "TIME HOURS SHOULD BETWEEN 00-23, TIME MINUTES SHOULD BETWEEN 00-59");
            trig.set("TIME-OUT-RANGE", " ");
        }
        if (is(trig, "TIME-ERROR", "Y")) {
            timeMsg.set("MSG-1", "TIME OUT OF SERVICE SHOULD NOT BE BLANK");
            trig.set("TIME-ERROR", " ");
        }
        if (is(trig, "TIME-OUT-ERROR", "Y")) {
            timeMsg.set("MSG-3", "Out-of-Service time must be greater than In-Service time");
            cp(timeMsg, "MSG-3-XX-1", iw, "TIME-INSRV-HH-Y");
            timeMsg.set("MSG-3-XX-2", ":");
            cp(timeMsg, "MSG-3-XX-3", iw, "TIME-INSRV-MM-Y");
            cp(timeMsg, "MSG-1", timeMsg, "MSG-3");
            trig.set("TIME-OUT-ERROR", " ");
        }
        if (is(trig, "MADE-IN-ERROR-SW", "Y")) {
            timeMsg.set("MSG-1", "MADE IN ERROR SHOULD BE Y OR N");
            trig.set("MADE-IN-ERROR-SW", " ");
        }
        if (is(trig, "YARD-LOC-BLANK", "Y")) {
            timeMsg.set("MSG-1-XX", "-LOC INVALID");
            cp(timeMsg, "MSG-1-X", iw, "YARD-LOC");
            trig.set("YARD-LOC-BLANK", " ");
        }
        if (is(trig, "YARD-SUB-LOC-BLANK", "Y")) {
            timeMsg.set("MSG-1-XX", "-TRANSFER/STORAGE TRACK INVALID");
            cp(timeMsg, "MSG-1-X", iw, "YARD-LOC");
            trig.set("YARD-SUB-LOC-BLANK", " ");
        }
    }

    // ---- out of service: incidents, cars ----------------------------------------------------------------------------

    /** -CKCO-IND: the time check, then the train's incidents (VHLT014): none goes on to the cars, some set CON-INCD */
    void ckcoInd() {
        trig.set("TIME-OUT-ERR", " ");
        osrvTime();
        if (is(trig, "TIME-OUT-ERR", " ")) {
            cp(lt14c, "CON-NO", iw, "CON-NO");
            cp(lt14c, "DASH-NO", con, "DASH-NO");
            cp(lt14c, "DATE-INSRV-REV", con, "DATE-INSRV-REV");
            cp(lt14c, "DATE-INSRV", con, "DATE-INSRV");
            cp(lt14c, "TIME-INSRV", con, "TIME-INSRV");
            calls.call("VHLT014", lt14c, lt14d);
            if (done()) {
                if (calls.programs.rowCount() == 0) chkCar();
                else trig.set("CON-INCD", "Y");
            }
        }
    }

    /** -CHK-CAR: the train's cars and their service history (VHLT015) */
    void chkCar() {
        cp(lt15c, "WS-DATE-REV", pass, "DATE-REV");
        cp(lt15c, "CON-NO", iw, "CON-NO");
        calls.call("VHLT015", lt15c, lt15d);
        if (done()) {
            pass.set("CAR-COUNT", calls.programs.rowCount());
            cp(svr, "HIST-COUNT", lt15c, "HIST-COUNT");
            moveCar();
            movCarh();
            chkIncd();
        } else {
            trig.set("CON-ERROR", "Y");
        }
    }

    /** -CHK-INCD: the cars' incidents (VHLT013): none goes on to -OTIME */
    void chkIncd() {
        cp(lt13c, "CON-NO", iw, "CON-NO");
        cp(lt13c, "DASH-NO", con, "DASH-NO");
        cp(lt13c, "DATE-INSRV-REV", con, "DATE-INSRV-REV");
        cp(lt13c, "DATE-INSRV", con, "DATE-INSRV");
        cp(lt13c, "TIME-INSRV", con, "TIME-INSRV");
        calls.call("VHLT013", lt13c, lt13d);
        if (done()) {
            pass.set("CAR-INCD-COUNT", calls.programs.rowCount());
            if (calls.programs.rowCount() == 0) {
                otime();
            } else {
                carIncd();
                trig.set("OPEN-CAR-INCD", "Y");
            }
        }
    }

    /** what the screen does with cars that have incidents (VHLT01I: -CAR-INCD) */
    void carIncd() {}

    /** -OTIME: the run time, each car's hours, and the update */
    void otime() {
        otimeFirst();
        cp(pass, "TIME-INSRV", con, "TIME-INSRV");
        runTime();
        valdCar();
        updCon();
    }

    /** what -OTIME does first (VHLT01I: -CLEAR-CAR) */
    void otimeFirst() {}

    /** -MOVE-CAR (VHTR01I: -MOVE-CARX): each VHLT015 car into its place by CAR-ORDER, then the last car's flag by CON-SIZE */
    void moveCar() {
        clValue();
        pass.set("COUNTER", 1);
        int steps = 0;
        while (Mem.compare(pass.at("COUNTER"), pass.at("CAR-COUNT")) <= 0) {
            if (++steps > ENDLESS) throw new IllegalStateException(LOOP);
            int c = pass.at("COUNTER").num().intValue();
            for (int k = 1; k <= 10; k++) {
                if (!Mem.eq(lt15d.at("CAR-ORDER", c), k)) continue;
                String p = "CAR-NO-" + k;
                cp(pass, p, lt15d, "CAR-NO", c);
                cp(pass, "CAR-TYPE-" + k, lt15d, "CAR-TYPE", c);
                cp(pass, p + "-CURR-LOC", lt15d, "CURR-LOC", c);
                cp(pass, p + "-END-HRS", lt15d, "END-CAR-HRS", c);
                cp(pass, p + "-END-MIN", lt15d, "END-CAR-MIN", c);
                cp(pass, p + "-MID-HRS", lt15d, "MID-CAR-HRS", c);
                cp(pass, p + "-MID-MIN", lt15d, "MID-CAR-MIN", c);
                cp(pass, p + "-CUM-HRS", lt15d, "CUM-HRS", c);
                cp(svr, p + "-PRV-HRS", lt15d, "CUM-HRS", c);
                cp(pass, p + "-CUM-MIN", lt15d, "CUM-MIN", c);
                cp(svr, p + "-PRV-MIN", lt15d, "CUM-MIN", c);
                cp(pass, p + "-BRK-HRS", lt15d, "BRK-IN-HRS", c);
                cp(pass, p + "-NEXT-PM", lt15d, "HRS-TO-NEXT-PM", c);
                cp(pass, p + "-FROM-PM", lt15d, "HRS-FROM-LAST-PM", c);
                cp(pass, p + "-MAX-PM", lt15d, "HRS-TO-NEXT-PM-MAX", c);
                cp(pass, p + "-MAX-BRK", lt15d, "BRK-IN-HRS-MAX", c);
                cp(pass, p + "-WAR-IND", lt15d, "WAR-IND", c);
                cp(pass, p + "-VEH-STAT", lt15d, "VEH-STAT", c);
                cp(pass, p + "-VEH-STAT-PREV", lt15d, "VEH-STAT-PREV", c);
                cp(pass, p + "-HOME-YRD", lt15d, "HOME-YRD", c);
                cp(pass, "DATE-END-CAR-REV-" + k, lt15d, "DATE-END-CAR-REV", c);
                cp(pass, "TIME-END-CAR-" + k, lt15d, "TIME-END-CAR", c);
                break;
            }
            add(pass, "COUNTER", 1);
        }
        for (int k = 2; k <= 10; k++) {
            if (Mem.eq(lt15d.at("CON-SIZE", 1), k)) {
                pass.set("LAST-CAR-NO-" + k, "Y");
                break;
            }
        }
    }

    /** -CL-VALUE: the cars' values blanked */
    void clValue() {
        for (int k = 1; k <= 10; k++) {
            pass.set("CAR-NO-" + k, " ");
            if (k >= 2) pass.set("LAST-CAR-NO-" + k, " ");
            pass.set("CAR-TYPE-" + k, " ");
            String p = "CAR-NO-" + k;
            pass.set(p + "-CURR-LOC", " ");
            for (String f : new String[]{"-END-HRS", "-END-MIN", "-MID-HRS", "-MID-MIN", "-CUM-HRS", "-CUM-MIN", "-BRK-HRS", "-NEXT-PM", "-FROM-PM",
                    "-MAX-PM"}) pass.set(p + f, 0);
            for (String f : new String[]{"-WAR-IND", "-STAT-CHG", "-INCD-NO", "-INCD-TYPE", "-SYMP-CD"}) pass.set(p + f, " ");
        }
    }

    /** -CL-HIST: the cars' service history blanked */
    void clHist() {
        for (int k = 1; k <= 10; k++) {
            String p = "CAR-NO-" + k;
            for (String f : new String[]{"-CUR-HRS", "-CUR-MIN", "-PRV-HRS", "-PRV-MIN", "-END-HRS-SVC", "-END-MIN-SVC", "-MID-HRS-SVC", "-MID-MIN-SVC"}) {
                svr.set(p + f, 0);
            }
            svr.set(p + "-DATE-REV", " ");
        }
    }

    /** -MOV-CARH: each VHLT015 history row into its car's place by CAR-ORDER-SRV (its date turned YYYY-MM-DD in VHLT015_DATA) */
    void movCarh() {
        clHist();
        svr.set("COUNT-H", 1);
        int steps = 0;
        while (Mem.compare(svr.at("COUNT-H"), svr.at("HIST-COUNT")) <= 0) {
            if (++steps > ENDLESS) throw new IllegalStateException(LOOP);
            int h = svr.at("COUNT-H").num().intValue();
            for (int k = 1; k <= 10; k++) {
                if (!Mem.eq(lt15d.at("CAR-ORDER-SRV", h), k)) continue;
                String p = "CAR-NO-" + k;
                cp(svr, "HIST-CAR-NO-" + k, lt15d, "CAR-NO-SRV", h);
                cp(svr, "HIST-CAR-TYPE-" + k, lt15d, "CAR-TYPE-SRV", h);
                cp(svr, p + "-END-HRS-SVC", lt15d, "HIST-END-CAR-HRS-SRV", h);
                cp(svr, p + "-END-MIN-SVC", lt15d, "HIST-END-CAR-MIN-SRV", h);
                cp(svr, p + "-MID-HRS-SVC", lt15d, "HIST-MID-CAR-HRS-SRV", h);
                cp(svr, p + "-MID-MIN-SVC", lt15d, "HIST-MID-CAR-MIN-SRV", h);
                cp(svr, p + "-PRV-HRS", lt15d, "CUM-HRS-PREV-SRV", h);
                cp(svr, p + "-PRV-MIN", lt15d, "CUM-MIN-PREV-SRV", h);
                cp(svr, p + "-CUR-HRS", lt15d, "CURR-CAR-HRS-SRV", h);
                cp(svr, p + "-CUR-MIN", lt15d, "CURR-CAR-MIN-SRV", h);
                cp(dates, "DATE-MM-DD-YYYY", lt15d, "DATE-REV-SRV", h);
                dates.set("VAGen_FUNCTION", "YMD");
                Dates.convert(dates);
                lt15d.at("DATE-REV-SRV", h).set(dates.at("DATE-YYYY-MM-DD"));
                cp(svr, p + "-DATE-REV", lt15d, "DATE-REV-SRV", h);
                break;
            }
            add(svr, "COUNT-H", 1);
        }
    }

    // ---- the hours -------------------------------------------------------------------------------------------------

    /** -RUN-TIME: the train's run time (DIFF-HH:DIFF-MM), hours before the revenue day's start counting as the next day */
    void runTime() {
        cp(pass, "WS-TIME-OUTSRV-HH", iw, "TIME-OUTSRV-HH");
        cp(pass, "WS-TIME-OUTSRV-MM", iw, "TIME-OUTSRV-MM");
        cp(pass, "WS-TIME-OUTSRV-SS", iw, "TIME-OUTSRV-SS");
        cp(pass, "WS-TIME-INSRV-HH", pass, "TIME-INSRV-HH");
        cp(pass, "WS-TIME-INSRV-MM", pass, "TIME-INSRV-MM");
        cp(pass, "WS-TIME-INSRV-SS", pass, "TIME-INSRV-SS");
        nextDay("WS-TIME-OUTSRV-HH", "WS-TIME-OUTSRV-MM");
        nextDay("WS-TIME-INSRV-HH", "WS-TIME-INSRV-MM");
        if (Mem.compare(pass.at("WS-TIME-OUTSRV-MM"), pass.at("WS-TIME-INSRV-MM")) < 0) {
            add(pass, "WS-TIME-OUTSRV-MM", 60);
            add(pass, "WS-TIME-OUTSRV-HH", -1);
        }
        if (Mem.compare(pass.at("WS-TIME-OUTSRV-HH"), pass.at("WS-TIME-INSRV-HH")) >= 0) {
            pass.set("DIFF-HH", n(pass, "WS-TIME-OUTSRV-HH").subtract(n(pass, "WS-TIME-INSRV-HH")));
            pass.set("DIFF-MM", n(pass, "WS-TIME-OUTSRV-MM").subtract(n(pass, "WS-TIME-INSRV-MM")));
        } else if (Mem.compare(pass.at("WS-TIME-OUTSRV-HH"), pass.at("WS-TIME-INSRV-HH")) < 0) {
            if (Mem.compare(pass.at("WS-TIME-OUTSRV-MM"), 59) > 0) {
                add(pass, "WS-TIME-OUTSRV-MM", -60);
                add(pass, "WS-TIME-OUTSRV-HH", 1);
            }
            if (Mem.compare(pass.at("WS-TIME-INSRV-MM"), pass.at("WS-TIME-OUTSRV-MM")) < 0) {
                add(pass, "WS-TIME-INSRV-MM", 60);
                add(pass, "WS-TIME-INSRV-HH", -1);
            }
            pass.set("DIFF-HH", n(pass, "WS-TIME-OUTSRV-HH").subtract(n(pass, "WS-TIME-INSRV-HH")));
            pass.set("DIFF-MM", n(pass, "WS-TIME-OUTSRV-MM").subtract(n(pass, "WS-TIME-INSRV-MM")));
            pass.set("DIFF-HH", n(pass, "DIFF-HH").negate());
            pass.set("DIFF-MM", n(pass, "DIFF-MM").negate());
        }
        cp(conMsg, "CON-MSG-HH", pass, "DIFF-HH");
        cp(conMsg, "CON-MSG-MM", pass, "DIFF-MM");
    }

    private void nextDay(String hh, String mm) {
        if (Mem.compare(pass.at(hh), pass.at("TIME-REV-START-HH")) < 0) {
            add(pass, hh, 24);
        } else if (Mem.eq(pass.at(hh), pass.at("TIME-REV-START-HH")) && Mem.compare(pass.at(mm), pass.at("TIME-REV-START-MM")) < 0) {
            add(pass, hh, 24);
        }
    }

    /** -VALD-CAR: -CALn for the last car down to car 1 */
    void valdCar() {
        for (int last = 10; last >= 2; last--) {
            if (is(pass, "LAST-CAR-NO-" + last, "Y")) {
                for (int k = last; k >= 1; k--) cal(k);
                return;
            }
        }
    }

    private boolean cab(int k) {
        Mem.Ref t = pass.at("CAR-TYPE-" + k);
        return Mem.eq(t, "C1") || Mem.eq(t, "C2") || Mem.eq(t, "D1") || Mem.eq(t, "L1");
    }

    /** -CAL1 .. -CAL10: one car's hours (cab cars' end / middle hours, break-in, total, PM), state and service history */
    void cal(int k) {
        String p = "CAR-NO-" + k;
        if (k == 1 || k == 10 || is(pass, "LAST-CAR-NO-" + k, "Y")) {
            trig.set("END-CAR-SW", "Y");
            trig.set("MID-CAR-SW", "N");
        } else {
            trig.set("END-CAR-SW", "N");
            trig.set("MID-CAR-SW", "Y");
        }
        if (cab(k)) {
            cp(pass, "END-CAR-HRS", pass, p + "-END-HRS");
            cp(pass, "END-CAR-MIN", pass, p + "-END-MIN");
            cp(pass, "MID-CAR-HRS", pass, p + "-MID-HRS");
            cp(pass, "MID-CAR-MIN", pass, p + "-MID-MIN");
            cp(pass, "DATE-END-CAR-REV", pass, "DATE-END-CAR-REV-" + k);
            cp(pass, "TIME-END-CAR", pass, "TIME-END-CAR-" + k);
            cCar();
            cp(pass, p + "-END-HRS", pass, "END-CAR-HRS");
            cp(pass, p + "-END-MIN", pass, "END-CAR-MIN");
            cp(pass, p + "-MID-HRS", pass, "MID-CAR-HRS");
            cp(pass, p + "-MID-MIN", pass, "MID-CAR-MIN");
            breakIn(p);
        } else if (is(pass, "CAR-NO-" + (k == 4 ? 1 : k) + "-WAR-IND", "Y")) {   // -CAL4 looks at car 1's flag
            breakIn(p);
        }
        cp(pass, "CUM-HRS", pass, p + "-CUM-HRS");
        cp(pass, "CUM-MIN", pass, p + "-CUM-MIN");
        cp(svr, p + "-PRV-HRS", pass, p + "-CUM-HRS");
        cp(svr, p + "-PRV-MIN", pass, p + "-CUM-MIN");
        accuTime();
        cp(pass, p + "-CUM-HRS", pass, "CUM-HRS");
        cp(pass, p + "-CUM-MIN", pass, "CUM-MIN");
        cp(pass, "HRS-TO-NEXT-PM", pass, p + "-NEXT-PM");
        cp(pass, "HRS-FROM-LAST-PM", pass, p + "-FROM-PM");
        cp(pass, "HRS-TO-NEXT-PM-MAX", pass, p + "-MAX-PM");
        pmHrs();
        cp(pass, p + "-NEXT-PM", pass, "HRS-TO-NEXT-PM");
        cp(pass, p + "-FROM-PM", pass, "HRS-FROM-LAST-PM");
        cp(pass, "VEH-STAT", pass, p + "-VEH-STAT");
        cp(pass, "VEH-STAT-PREV", pass, p + "-VEH-STAT-PREV");
        cp(pass, "CAR-NO-INCD", pass, p);
        cp(pass, "HOME-YRD", pass, p + "-HOME-YRD");
        cp(pass, "CAR-NO", pass, p);
        pass.set("NO-GO-IND", "N");
        status();
        cp(pass, p + "-NO-GO", pass, "NO-GO-IND");
        pass.set(p + "-STAT-CHG", is(pass, "STAT-CHG-SW", "Y") ? "Y" : "N");
        cp(pass, p + "-VEH-STAT", pass, "VEH-STAT");
        cp(pass, p + "-VEH-STAT-PREV", pass, "VEH-STAT-PREV");
        cp(pass, p + "-INCD-NO", lt16d, "INCD-NO");
        cp(pass, p + "-INCD-TYPE", lt16d, "INCD-TYPE");
        cp(pass, p + "-SYMP-CD", lt16d, "SYMP-CD");
        if (cab(k)) {
            cp(svr, "END-CAR-HRS-HIST", svr, p + "-END-HRS-SVC");
            cp(svr, "END-CAR-MIN-HIST", svr, p + "-END-MIN-SVC");
            cp(svr, "MID-CAR-HRS-HIST", svr, p + "-MID-HRS-SVC");
            cp(svr, "MID-CAR-MIN-HIST", svr, p + "-MID-MIN-SVC");
            svcHist();
            cp(svr, p + "-END-HRS-SVC", svr, "END-CAR-HRS-HIST");
            cp(svr, p + "-END-MIN-SVC", svr, "END-CAR-MIN-HIST");
            cp(svr, p + "-MID-HRS-SVC", svr, "MID-CAR-HRS-HIST");
            cp(svr, p + "-MID-MIN-SVC", svr, "MID-CAR-MIN-HIST");
        }
        cp(svr, "CURR-CAR-HRS", svr, p + "-CUR-HRS");
        cp(svr, "CURR-CAR-MIN", svr, p + "-CUR-MIN");
        svcHit1();
        cp(svr, p + "-CUR-HRS", svr, "CURR-CAR-HRS");
        cp(svr, p + "-CUR-MIN", svr, "CURR-CAR-MIN");
    }

    private void breakIn(String p) {
        cp(pass, "BRK-IN-HRS", pass, p + "-BRK-HRS");
        cp(pass, "BRK-IN-HRS-MAX", pass, p + "-MAX-BRK");
        brkHrs();
        cp(pass, p + "-BRK-HRS", pass, "BRK-IN-HRS");
    }

    /** -C-CAR: a cab car's end / middle hours, split at the end-car date when it has one */
    void cCar() {
        trig.set("YES-SPLIT", "N");
        cp(pass, "WS-DATE-END-CAR-REV-YY", pass, "DATE-END-CAR-REV-YY");
        cp(pass, "WS-DATE-END-CAR-REV-MM", pass, "DATE-END-CAR-REV-MM");
        cp(pass, "WS-DATE-END-CAR-REV-DD", pass, "DATE-END-CAR-REV-DD");
        if (is(trig, "END-CAR-SW", "Y") && numeric(pass.at("WS-DATE-END-CAR-REV"))) {
            trig.set("YES-SPLIT", "Y");
            split();
            return;
        }
        cp(pass, "DATE-END-CAR-REV-X", pass, "DATE-END-CAR-REV");
        cp(pass, "WS-DATE-END-CAR-REV-YY", pass, "DATE-END-CAR-REV-YY-X");
        cp(pass, "WS-DATE-END-CAR-REV-MM", pass, "DATE-END-CAR-REV-MM-X");
        cp(pass, "WS-DATE-END-CAR-REV-DD", pass, "DATE-END-CAR-REV-DD-X");
        if (is(trig, "END-CAR-SW", "Y") && numeric(pass.at("WS-DATE-END-CAR-REV"))) {
            split();
            trig.set("YES-SPLIT", "Y");
            return;
        }
        if (is(trig, "END-CAR-SW", "Y")) addTime(pass, "END-CAR-HRS", "END-CAR-MIN", pass.at("DIFF-HH"), pass.at("DIFF-MM"));
        if (is(trig, "MID-CAR-SW", "Y")) addTime(pass, "MID-CAR-HRS", "MID-CAR-MIN", pass.at("DIFF-HH"), pass.at("DIFF-MM"));
    }

    /** hours and minutes added, minutes over 59 carried once */
    private static void addTime(Mem m, String hrs, String min, Mem.Ref dh, Mem.Ref dm) {
        add(m, hrs, dh);
        add(m, min, dm);
        if (Mem.compare(m.at(min), 59) > 0) {
            add(m, hrs, 1);
            add(m, min, -60);
        }
    }

    /** -SPLIT: the end / middle hours split at the end-car time */
    void split() {
        splitTme();
        addTime(pass, "END-CAR-HRS", "END-CAR-MIN", pass.at("DIFF-HH-SPLIT-END"), pass.at("DIFF-MM-SPLIT-END"));
        addTime(pass, "MID-CAR-HRS", "MID-CAR-MIN", pass.at("DIFF-HH-SPLIT-MID"), pass.at("DIFF-MM-SPLIT-MID"));
    }

    /** -SPLIT-TME: the time from the end-car time to out of service, and from in service to the end-car time */
    void splitTme() {
        cp(pass, "WS-TIME-END-CAR-HH", pass, "TIME-END-CAR-HH");
        cp(pass, "WS-TIME-END-CAR-MM", pass, "TIME-END-CAR-MM");
        cp(pass, "WS-TIME-END-CAR-SS", pass, "TIME-END-CAR-SS");
        cp(pass, "WS-TIME-INSRV-HH", pass, "TIME-INSRV-HH");
        cp(pass, "WS-TIME-INSRV-MM", pass, "TIME-INSRV-MM");
        cp(pass, "WS-TIME-INSRV-SS", pass, "TIME-INSRV-SS");
        if (Mem.compare(pass.at("WS-TIME-OUTSRV-MM"), pass.at("WS-TIME-END-CAR-MM")) < 0) {
            add(pass, "WS-TIME-OUTSRV-MM", 60);
            add(pass, "WS-TIME-OUTSRV-HH", -1);
        }
        if (Mem.compare(pass.at("WS-TIME-OUTSRV-HH"), pass.at("WS-TIME-END-CAR-HH")) >= 0) {
            pass.set("DIFF-HH-SPLIT-END", n(pass, "WS-TIME-OUTSRV-HH").subtract(n(pass, "WS-TIME-END-CAR-HH")));
            pass.set("DIFF-MM-SPLIT-END", n(pass, "WS-TIME-OUTSRV-MM").subtract(n(pass, "WS-TIME-END-CAR-MM")));
        } else if (Mem.compare(pass.at("WS-TIME-OUTSRV-HH"), pass.at("WS-TIME-END-CAR-HH")) < 0) {
            if (Mem.compare(pass.at("WS-TIME-OUTSRV-MM"), 59) > 0) {
                add(pass, "WS-TIME-OUTSRV-MM", -60);
                add(pass, "WS-TIME-OUTSRV-HH", 1);
            }
            if (Mem.compare(pass.at("WS-TIME-END-CAR-MM"), pass.at("WS-TIME-OUTSRV-MM")) < 0) {
                add(pass, "WS-TIME-END-CAR-MM", 60);
                add(pass, "WS-TIME-END-CAR-HH", -1);
            }
            pass.set("DIFF-HH-SPLIT-END", n(pass, "WS-TIME-OUTSRV-HH").subtract(n(pass, "WS-TIME-END-CAR-HH")));
            pass.set("DIFF-MM-SPLIT-END", n(pass, "WS-TIME-OUTSRV-MM").subtract(n(pass, "WS-TIME-END-CAR-MM")));
        }
        if (Mem.compare(pass.at("WS-TIME-END-CAR-MM"), pass.at("WS-TIME-INSRV-MM")) < 0) {
            add(pass, "WS-TIME-END-CAR-MM", 60);
            add(pass, "WS-TIME-END-CAR-HH", -1);
        }
        if (Mem.compare(pass.at("WS-TIME-END-CAR-HH"), pass.at("WS-TIME-INSRV-HH")) >= 0) {
            pass.set("DIFF-HH-SPLIT-MID", n(pass, "WS-TIME-END-CAR-HH").subtract(n(pass, "WS-TIME-INSRV-HH")));
            pass.set("DIFF-MM-SPLIT-MID", n(pass, "WS-TIME-END-CAR-MM").subtract(n(pass, "WS-TIME-INSRV-MM")));
        } else if (Mem.compare(pass.at("WS-TIME-END-CAR-HH"), pass.at("WS-TIME-INSRV-HH")) < 0) {
            if (Mem.compare(pass.at("WS-TIME-INSRV-MM"), 59) > 0) {
                add(pass, "WS-TIME-INSRV-MM", -60);
                add(pass, "WS-TIME-INSRV-HH", 1);
            }
            if (Mem.compare(pass.at("WS-TIME-END-CAR-MM"), pass.at("WS-TIME-INSRV-MM")) < 0) {
                add(pass, "WS-TIME-END-CAR-MM", 60);
                add(pass, "WS-TIME-END-CAR-HH", -1);
            }
            pass.set("DIFF-HH-SPLIT-MID", n(pass, "WS-TIME-END-CAR-HH").subtract(n(pass, "WS-TIME-INSRV-HH")));
            pass.set("DIFF-MM-SPLIT-MID", n(pass, "WS-TIME-END-CAR-MM").subtract(n(pass, "WS-TIME-INSRV-MM")));
            pass.set("DIFF-HH-SPLIT-END", n(pass, "DIFF-HH").negate());
        }
    }

    /** -ACCU-TIME: the run time added to the car's total */
    void accuTime() {
        addTime(pass, "CUM-HRS", "CUM-MIN", pass.at("DIFF-HH"), pass.at("DIFF-MM"));
    }

    /** -BRK-HRS: break-in hours (half hours and more count as an hour) */
    void brkHrs() {
        svr.set("CURR-SVC-HRS", 0);
        if (Mem.compare(pass.at("BRK-IN-HRS"), pass.at("BRK-IN-HRS-MAX")) >= 0) {
            cp(svr, "CURR-SVC-HRS", pass, "DIFF-HH");
            if (Mem.compare(pass.at("DIFF-MM"), 29) > 0) add(svr, "CURR-SVC-HRS", 1);
            svr.set("CURR-SVC-HRS", n(pass, "BRK-IN-HRS").subtract(n(pass, "BRK-IN-HRS-MAX")));
        } else if (Mem.compare(pass.at("BRK-IN-HRS"), pass.at("BRK-IN-HRS-MAX")) < 0) {
            add(pass, "BRK-IN-HRS", pass.at("DIFF-HH"));
            if (Mem.compare(pass.at("DIFF-MM"), 29) > 0) add(pass, "BRK-IN-HRS", 1);
            if (Mem.compare(pass.at("BRK-IN-HRS"), pass.at("BRK-IN-HRS-MAX")) > 0) {
                svr.set("CURR-SVC-HRS", n(pass, "BRK-IN-HRS").subtract(n(pass, "BRK-IN-HRS-MAX")));
            }
        }
    }

    /** -PM-HRS: hours since the last PM and to the next one */
    void pmHrs() {
        add(pass, "HRS-FROM-LAST-PM", pass.at("DIFF-HH"));
        if (Mem.compare(pass.at("DIFF-MM"), 29) > 0) add(pass, "HRS-FROM-LAST-PM", 1);
        pass.set("HRS-TO-NEXT-PM", n(pass, "HRS-TO-NEXT-PM-MAX").subtract(n(pass, "HRS-FROM-LAST-PM")));
    }

    /** -SVC-HIST: a cab car's end / middle service hours */
    void svcHist() {
        if (is(trig, "YES-SPLIT", "Y")) {
            addTime(svr, "END-CAR-HRS-HIST", "END-CAR-MIN-HIST", pass.at("DIFF-HH-SPLIT-END"), pass.at("DIFF-MM-SPLIT-END"));
            addTime(svr, "MID-CAR-HRS-HIST", "MID-CAR-MIN-HIST", pass.at("DIFF-HH-SPLIT-MID"), pass.at("DIFF-MM-SPLIT-MID"));
        } else {
            if (is(trig, "END-CAR-SW", "Y")) addTime(svr, "END-CAR-HRS-HIST", "END-CAR-MIN-HIST", pass.at("DIFF-HH"), pass.at("DIFF-MM"));
            if (is(trig, "MID-CAR-SW", "Y")) addTime(svr, "MID-CAR-HRS-HIST", "MID-CAR-MIN-HIST", pass.at("DIFF-HH"), pass.at("DIFF-MM"));
        }
    }

    /** -SVC-HIT1: the car's current service hours */
    void svcHit1() {
        addTime(svr, "CURR-CAR-HRS", "CURR-CAR-MIN", pass.at("DIFF-HH"), pass.at("DIFF-MM"));
    }

    /** -STATUS: ERROR goes back to the state before, USABLE becomes NO GO (with its incident), others check DVS */
    void status() {
        if (is(pass, "VEH-STAT", "ERROR")) {
            cp(pass, "VEH-STAT", pass, "VEH-STAT-PREV");
            pass.set("VEH-STAT-PREV", " ");
            pass.set("STAT-CHG-SW", "Y");
        } else if (is(pass, "VEH-STAT", "USABLE")) {
            incdStat();
            cp(pass, "VEH-STAT-PREV", pass, "VEH-STAT");
            pass.set("VEH-STAT", "NO GO");
            pass.set("STAT-CHG-SW", "Y");
            pass.set("NO-GO-IND", "Y");
        } else {
            pass.set("STAT-CHG-SW", "N");
            chkDvs();
        }
    }

    /** -INCD-STAT: the car's incident (VHLT016), updated by -UPD-INC */
    void incdStat() {
        cp(lt16c, "CAR-NO", pass, "CAR-NO-INCD");
        calls.call("VHLT016", lt16c, lt16d);
        if (done() && calls.programs.rowCount() > 0) updInc();
        else trig.set("NO-INCD", "Y");
    }

    /** -UPD-INC: VHLT017 */
    void updInc() {
        cp(lt17c, "INCD-NO", lt16d, "INCD-NO");
        cp(lt17d, "TERM-LAST-UPD", a01, "TERM-ID");
        cp(lt17d, "HOME-YRD", pass, "HOME-YRD");
        calls.call("VHLT017", lt17c, lt17d);
        if (!done()) programMessage();
    }

    /** -CHK-DVS: a car that was GO / USABLE: its defects (VHLT019), then -UPD-DVS */
    void chkDvs() {
        if (is(pass, "VEH-STAT-PREV", "GO") || is(pass, "VEH-STAT-PREV", "USABLE")) {
            cp(lt19c, "CAR-NO", pass, "CAR-NO");
            calls.call("VHLT019", lt19c, lt19d);
            if (done() && (calls.programs.rowCount() > 0 || Mem.compare(lt19d.at("INCD-COUNT-X"), 0) > 0)) updDvs();
        }
    }

    /** -UPD-DVS: VHLT018 */
    void updDvs() {
        cp(lt18d, "CAR-NO", pass, "CAR-NO");
        cp(lt18c, "TYPE-IND", lt19d, "INCD-TYPE");
        cp(lt18d, "DATE-INCD-OCCR-REV", pass, "DATE-REV");
        cp(lt18d, "CURR-LOC", iw, "YARD-LOC");
        calls.call("VHLT018", lt18c, lt18d);
        if (!done()) programMessage();
    }

    // ---- the update ------------------------------------------------------------------------------------------------

    /** -UPD-CON: the train, its cars and their history written (VHLT012 / VHTR016), then the message or -CALL-CICS */
    void updCon() {
        cp(upd, "CON-NO", iw, "CON-NO");
        cp(upd, "DASH-NO", con, "DASH-NO");
        cp(upd, "DATE-INSRV-REV", con, "DATE-INSRV-REV");
        cp(upd, "DATE-INSRV", con, "DATE-INSRV");
        cp(upd, "TIME-INSRV", con, "TIME-INSRV");
        cp(upd, "RUN-TIME-HRS", pass, "DIFF-HH");
        cp(upd, "RUN-TIME-MIN", pass, "DIFF-MM");
        cp(upd, "TIME-OUTSRV", iw, "TIME-OUTSRV");
        cp(upd, "DATE-OUTSRV", pass, "DATE-REV");
        cp(upd, "CON-SIZE", con, "CON-SIZE");
        cp(upd, "TERM-LAST-UPD", a01, "TERM-ID");
        cp(upd, "CURR-LOC", iw, "YARD-LOC");
        updConExtra();
        cp(upd, "WHERE-IS-CAR", iw, "WHERE-IS-CAR");
        cp(upd, "TERM-ID", a01, "TERM-ID");
        cp(upd, "USER-GROUP", a01, "USER-GROUP");
        cp(upd, "YRD-SUB-LOC", iw, "YARD-SUB-LOC");
        cp(veh, "CON-NO", iw, "CON-NO");
        cp(veh, "DASH-NO", con, "DASH-NO");
        cp(veh, "WHERE-IS-CAR", iw, "WHERE-IS-CAR");
        cp(veh, "CURR-LOC", iw, "YARD-LOC");
        cp(upd, "MADE-IN-ERR-IND", iw, "MADE-IN-ERR-IND");
        for (int k = 1; k <= 10; k++) {
            String p = "CAR-NO-" + k;
            cp(veh, "VEH-STAT-" + k, pass, p + "-VEH-STAT");
            cp(veh, "VEH-STAT-X-" + k, lt15d, "VEH-STAT", k);
            cp(veh, "CAR-NO-" + k, pass, p);
            cp(veh, "VEH-STAT-PREV-" + k, pass, p + "-VEH-STAT-PREV");
            cp(veh, "END-CAR-HRS-" + k, pass, p + "-END-HRS");
            cp(veh, "END-CAR-MIN-" + k, pass, p + "-END-MIN");
            cp(veh, "MID-CAR-HRS-" + k, pass, p + "-MID-HRS");
            cp(veh, "MID-CAR-MIN-" + k, pass, p + "-MID-MIN");
            cp(veh, "CUM-HRS-" + k, pass, p + "-CUM-HRS");
            cp(veh, "CUM-MIN-" + k, pass, p + "-CUM-MIN");
            cp(veh, "BRK-IN-HRS-" + k, pass, p + "-BRK-HRS");
            cp(veh, "HRS-TO-NEXT-PM-" + k, pass, p + "-NEXT-PM");
            cp(veh, "HRS-FROM-LAST-PM-" + k, pass, p + "-FROM-PM");
        }
        cp(vehH, "WS-DATE-REV", pass, "DATE-REV");
        for (int k = 1; k <= 10; k++) {
            String p = "CAR-NO-" + k;
            cp(vehH, "DATE-REV-" + k, svr, p + "-DATE-REV");
            cp(vehH, "CAR-NO-" + k, svr, "HIST-CAR-NO-" + k);
            cp(vehH, "CURR-CAR-HRS-" + k, svr, p + "-CUR-HRS");
            cp(vehH, "CURR-CAR-MIN-" + k, svr, p + "-CUR-MIN");
            cp(vehH, "END-CAR-HRS-" + k, svr, p + "-END-HRS-SVC");
            cp(vehH, "END-CAR-MIN-" + k, svr, p + "-END-MIN-SVC");
            cp(vehH, "MID-CAR-HRS-" + k, svr, p + "-MID-HRS-SVC");
            cp(vehH, "MID-CAR-MIN-" + k, svr, p + "-MID-MIN-SVC");
            cp(vehH, "CUM-HRS-PREV-" + k, svr, p + "-PRV-HRS");
            cp(vehH, "CUM-MIN-PREV-" + k, svr, p + "-PRV-MIN");
        }
        moveHist();
        updCall();
        if (done()) {
            if (is(upd, "ERROR-YARD-TRACK", "Y")) {
                conMsg.set("CON-MSG-3-X", "No room on ");
                cp(conMsg, "CON-MSG-3-XX", upd, "CURR-LOC");
                conMsg.set("CON-MSG-3-XXX", " Pseudo Track for new location (can only hold");
                cp(conMsg, "CON-MSG-3-XXXX", upd, "MAX-POSN");
                conMsg.set("CON-MSG-3-XXXXX", " cars).");
            } else if (is(upd, "POSITION-FULL", "Y")) {
                conMsg.set("CON-MSG-4-X", "No room on Track ");
                cp(conMsg, "CON-MSG-4-XX", upd, "YRD-SUB-LOC");
                conMsg.set("CON-MSG-4-XXX", " (has ");
                cp(conMsg, "CON-MSG-4-XXXX", upd, "MAX-ROWS");
                conMsg.set("CON-MSG-4-XXXXX", " cars )");
                cp(conMsg, "CON-MSG-1", conMsg, "CON-MSG-4");
            } else {
                trig.set("COMPL-CLEAR", "Y");
                callCics();
            }
        } else {
            programMessage();
        }
    }

    /** what the screen adds to -UPD-CON's train record (VHTR01I: the yard) */
    void updConExtra() {}

    /** -UPD-CON's program call (and what the screen does just before it) */
    abstract void updCall();

    /** -MOVE-HIST: the cars' state changes */
    void moveHist() {
        for (int k = 1; k <= 10; k++) cp(vehS, "STAT-CHG-" + k, pass, "CAR-NO-" + k + "-STAT-CHG");
        for (int k = 1; k <= 10; k++) cp(vehS, "CAR-NO-" + k, pass, "CAR-NO-" + k);
        cp(vehS, "DATE-STAT-CHG-REV", pass, "DATE-REV");
        for (int k = 1; k <= 10; k++) cp(vehS, "VEH-STAT-NEW-" + k, pass, "CAR-NO-" + k + "-VEH-STAT");
        for (int k = 1; k <= 10; k++) cp(vehS, "VEH-STAT-PREV-" + k, pass, "CAR-NO-" + k + "-VEH-STAT-PREV");
        cp(vehS, "STAT-CHG-LOC", iw, "YARD-LOC");
        for (int k = 1; k <= 10; k++) cp(vehS, "HOME-YRD-" + k, pass, "CAR-NO-" + k + "-HOME-YRD");
        cp(vehS, "WHERE-IS-CAR", iw, "WHERE-IS-CAR");
        cp(vehS, "CON-NO", iw, "CON-NO");
        cp(vehS, "DASH-NO", con, "DASH-NO");
        for (int k = 1; k <= 10; k++) cp(vehS, "INCD-NO-" + k, pass, "CAR-NO-" + k + "-INCD-NO");
        for (int k = 1; k <= 10; k++) cp(vehS, "INCD-TYPE-" + k, pass, "CAR-NO-" + k + "-INCD-TYPE");
        for (int k = 1; k <= 10; k++) cp(vehS, "SYMP-CD-" + k, pass, "CAR-NO-" + k + "-SYMP-CD");
        for (int k = 1; k <= 10; k++) cp(vehS, "CUM-HRS-" + k, pass, "CAR-NO-" + k + "-CUM-HRS");
        for (int k = 1; k <= 10; k++) cp(vehS, "CUM-MIN-" + k, pass, "CAR-NO-" + k + "-CUM-MIN");
        cp(vehS, "TERM-LAST-UPD", a01, "TERM-ID");
    }

    /** -CALL-CICS: the out-of-service message and D&amp;C sheet (VHLT01A / VHTR01A) */
    void callCics() {
        cicsC.clear();
        cp(cicsC, "YARD-LOC", iw, "YARD-LOC");
        cp(cicsC, "TIME-OUTSRV", iw, "TIME-OUTSRV");
        cp(cicsC, "CON-NO", iw, "CON-NO");
        cp(cicsC, "DASH-NO", con, "DASH-NO");
        cp(cicsC, "DATE-INSRV-REV", con, "DATE-INSRV-REV");
        cp(cicsC, "DATE-INSRV", con, "DATE-INSRV");
        cp(cicsC, "TIME-INSRV", con, "TIME-INSRV");
        cp(cicsC, "USER-GROUP", a01, "USER-GROUP");
        cp(cicsC, "TERM-ID", a01, "TERM-ID");
        cp(cicsC, "CON-SIZE", con, "CON-SIZE");
        cp(cicsC, "CON-STAT", con, "CON-STAT");
        for (int k = 1; k <= 10; k++) cp(cicsC, "CON-CAR-" + k, pass, "CAR-NO-" + k);
        for (int k = 1; k <= 10; k++) cp(cicsC, "NOGO-MSG-IND-" + k, pass, "CAR-NO-" + k + "-NO-GO");
        String program = cicsC.name.substring(0, cicsC.name.indexOf('_'));
        ext.set("UEXTNAM", screen());
        ext.set("UAPPLNAM", program);
        calls.call(program, cicsC, cicsD);
        checkExt();
        if (is(ext, "URC", 0)) {
            long u = calls.urc();
            if (!(u == 0 || u == 4 || u == 100)) programMessage();
        }
    }

    // ---- what the service reads --------------------------------------------------------------------------------------

    /** a record's table column, up to its last filled row */
    static java.util.List<String> column(Mem m, String field) {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (java.util.Map<String, Object> row : m.tableRows()) {
            Object v = row.get(field);
            String t = v == null ? "" : v.toString().strip();
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }

    /** XXMESSAGE's code ("" when no program failed) */
    public String failureCode() {
        return xxmsg.text("UMSGCODE");
    }

    /** XXMESSAGE's inserts 1..3 */
    public java.util.List<String> failureInserts() {
        java.util.List<String> ins = new java.util.ArrayList<>();
        for (int i = 1; i <= 3; i++) ins.add(xxmsg.text("UMSGINS", i));
        return ins;
    }
}
