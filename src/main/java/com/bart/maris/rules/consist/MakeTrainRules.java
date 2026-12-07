package com.bart.maris.rules.consist;

import com.bart.maris.rules.Egl;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Make train (old VHMT01I): a consist number is typed (its cars are filled in when VHMT015 knows it as a pseudo
 * consist), the in-service date, time and up to 10 cars are typed, and Create checks the cars (VHMT014) and puts the
 * consist in service: VHMT013 when VHMT011 finds it out of service or swapped, VHMT012 when it is new. Translated from
 * VHMT01I-CLEAR, VHMT01IS-INIT, -DATE, -REV-TIME, -YT-CON, -YT-CAR, -YT-CL, -PROCESS, -CLEAR-MSG, -VALID-CON, -VALID-CAR,
 * -CAR-TYPE, -VALID-CR1..9, -VALID-CRX, -VALID-TYP, -REV-ORINT, -CONV-TIME, -VALID-TME, -UPD-CON, -ADD-CON, -CON-MSG,
 * -TIME-MSG, -CAR-MSG, -MSG-RT, -TYPE-INV, -SOFT_VER-INV, -LOC-INV, -NOGO, -DUP-CAR, -NUM-ERR and -NOT-EXIST, with the
 * vehicle menu's VH001IS-INIT-Y / VH001IS-ACCE-MT access check, wired as the screen's connections wired them (see
 * {@link #connect}): opening runs INIT (= VHMT01I-CLEAR); leaving the consist box runs YT-CON; Create runs INIT-Y and
 * ACCE-MT, whose OPEN-MAKE-TRAIN runs PROCESS; Clear runs VHMT01I-CLEAR; the error trigger fields run CAR-MSG, TIME-MSG
 * and CON-MSG. (VHMT01IS-COMP-TIME, -IN-SERV and -NOGO-TI are not reached from anything the screen does; the six
 * duplicate-car message prompters are never opened, so the screen asks no questions.)
 *
 * <p>The records are kept as the screen kept them ({@link Mem}) and the boxes and field events run as its runtime ran
 * them ({@link Screen}): the events of a statement group fire after it returns, so the car messages come before the
 * time messages, and the consist message box shows whichever of its three records was written last.
 *
 * <p>Kept as the screen did it:
 * <ul>
 * <li>the message box (ConMsgTXT1) is bound both ways to the consist message (CON-MSG-1), the car / time messages
 *     (WS-MSG.MESSAGES-PRINT) and the menu's ERROR-MESSAGE, so whatever it shows last is pushed into the other two;</li>
 * <li>the car and time messages are built character by character into MESSAGES-X and appended (two blanks apart) to
 *     MESSAGES-PRINT up to 99 characters; a message is copied up to its MSG-LAST-BYTE, so "RANGE 2 - 10 CAR SHOULD BE
 *     ENTER" carries one character left over from the message before it; car 10's "must be numeric" message reads
 *     "Car 1  Must Be Numeric"; a type error of the last of 4 cars reads "EnD-Invalid", of car 1 always "End";</li>
 * <li>"Loc Not Same", "Car(S) Not Serviceable" and "Soft_ver Not Same" carry the first car's number in CAR-MSG; a car in
 *     another consist (WHERE-IS-CAR "CON") is reported as "Loc Not Same";</li>
 * <li>the first car is checked against A2 / C1 / C2 / D1 / L1 (C1 / C2 / D1 / L1 needing ATO); the last car the same,
 *     with A1 also allowed only when it is car 9 or 10; the middle ones against B1 / B2 / C1 / C2 / D1 / E1 / K1 / K2 /
 *     L1 / M1; cars 2..10 must have the first car's software version and location (in that order); the first car is
 *     not checked for duplicates, software version or location;</li>
 * <li>a car VHMT014 does not list keeps the type, state, ATO etc. of the car looked up before it; its orientation is
 *     the one VHMT015 listed for it when the consist was typed, else VHMT014's row COUNTER (the row after the match);</li>
 * <li>a time typed with a colon ("10:30") is not taken apart (only "1030" or "10.30" are), so it ends "TIME INSERVICE
 *     SHOULD BE NUMERIC" (the hours read "0 "); a missing time is "TIME INSERVICE SHOULD NOT BE BLANK";</li>
 * <li>a consist that is not all digits or not 100..999 gets "CONSIST NUMBER SHOULD BETWEEN 100 - 999"; VHMT011 not
 *     going through (or NO-RECORD-FOUND neither Y nor N) shows nothing; VHMT015 not going through with URC other than
 *     100 only fills XXMESSAGE, which the screen does not show;</li>
 * <li>the date box is bound both ways, so a blank date typed blanks the in-service date sent on;</li>
 * <li>OrintationTXT7 is bound both ways, the other orientation boxes show only.</li>
 * </ul>
 * A loop whose 3-digit counter can never pass its limit (VALID-TYP over a VHMT014 row count of 999) never ends in the old
 * screen; the rules stop with {@link IllegalStateException} there (the engine stopped at its step limit).
 */
public final class MakeTrainRules {
    private static final BigDecimal ONE = BigDecimal.ONE;
    /** the most turns of a 3-digit loop counter before it is clear it never ends */
    private static final int ENDLESS = 100_000;

    private final Calls calls;
    private final Clock clock;
    private final MenuAccess access;
    private final Screen screen = new Screen();

    final Mem iw = rec("MRSVehicleConsist.VHMT01IW"), trig = rec("MRSVehicleConsist.VHMT01IW-TRIGGER");
    final Mem pass = rec("MRSVehicleConsist.VHMT01IW-PASSVALUE");
    final Mem timeMsg = rec("MRSVehicleConsist.VHMT01IW-TIME-MSG"), conMsg = rec("MRSVehicleConsist.VHMT01IW-CON-MSG");
    final Mem carMsg = rec("MRSVehicleConsist.VHMT01IW-CAR-MSG"), ws = rec("MRSVehicleConsist.VHMT01IW-WS-MSG");
    final Mem time = rec("MRSWaysideRepair.WS15IW-TIME");
    final Mem mt11Crit = rec("MRSVehicleConsist.VHMT011_CRIT"), mt11Data = rec("MRSVehicleConsist.VHMT011_DATA");
    final Mem mt12Crit = rec("MRSVehicleConsist.VHMT012_CRIT"), mt12Data = rec("MRSVehicleConsist.VHMT012_DATA");
    final Mem mt12Data1 = rec("MRSVehicleConsist.VHMT012_DATA_1");
    final Mem mt13Crit = rec("MRSVehicleConsist.VHMT013_CRIT"), mt13Data = rec("MRSVehicleConsist.VHMT013_DATA");
    final Mem mt13Data1 = rec("MRSVehicleConsist.VHMT013_DATA_1");
    final Mem mt14Crit = rec("MRSVehicleConsist.VHMT014_CRIT"), mt14Data = rec("MRSVehicleConsist.VHMT014_DATA");
    final Mem mt15Crit = rec("MRSVehicleConsist.VHMT015_CRIT"), mt15Data = rec("MRSVehicleConsist.VHMT015_DATA");
    final Mem mt016 = rec("MRSVehicleConsist.VHMT016_DATA");
    final Mem revc = rec("MRSCommonCode.VHXREVC_DATA"), dates = rec("MRSCommonCode.XXDATEW");
    /** REV-TIME here does not copy the date into VHXREVA_DATA ({@link Revenue#revTime} does): a scratch record takes it */
    private final Mem revaScratch = rec("MRSCommonCode.VHXREVA_DATA");
    final Mem a01 = rec("MRSVehicleMenu.VH01A01_DATA");
    final Mem buttom = rec("MRSVehicleMenu.VH001IW-BUTTOM"), menuMsg = rec("MRSVehicleMenu.VH001IW-MESSAGE");
    final Mem xxmsg = rec("MRSCommonCode.XXMESSAGE"), ext = rec("MRSCommonCode.XXEXT_CALL_Level77Items");

    private static Mem rec(String q) {
        return ConsistLayouts.record(q);
    }

    /** the screen for a signed-on group: the sign-on puts the group and terminal in every record field that holds them */
    public MakeTrainRules(Calls calls, Clock clock, String group, String terminal) {
        this.calls = calls;
        this.clock = clock;
        this.access = new MenuAccess(group, terminal, false);
        iw.set("USER-GRP", group);
        for (Mem m : new Mem[]{mt13Crit, mt12Crit, a01}) {
            m.set("USER-GROUP", group);
            m.set("TERM-ID", terminal);
        }
        connect();
    }

    /** the screen's connections: its boxes (in connection order) and the field events that do something */
    private void connect() {
        Screen s = screen;
        s.watch(iw, trig, ws, conMsg, menuMsg, buttom);
        s.bind("DateSrvtxt1", iw, "DATE-INSRV");
        s.bind("ConNotxt1", iw, "CON-NO");
        s.show("TimeSrvTXT1", iw, "TIME-INSRV");
        for (int k = 1; k <= 10; k++) s.bind("CarsNumTXT" + k, iw, "CON-CAR-NO-" + k);
        for (int k = 1; k <= 10; k++) {
            if (k == 7) s.bind("OrintationTXT7", iw, "CAR-7-ORIENT-NO");
            else s.show("OrintationTXT" + k, iw, "CAR-" + k + "-ORIENT-NO");
        }
        s.feed("TimeSrvTXT1", time, "TIME-IN");
        s.feed("ConNotxt1", iw, "CON-NO-X");
        for (int k = 1; k <= 10; k++) s.feed("CarsNumTXT" + k, iw, "CON-CAR-NO-X-" + k);
        s.bind("ConMsgTXT1", conMsg, "CON-MSG-1");
        s.bind("ConMsgTXT1", ws, "MESSAGES-PRINT");
        for (int k = 1; k <= 10; k++) s.show("LocTXT" + k, iw, "CON-NO-ERROR-" + k);
        for (int k = 1; k <= 10; k++) s.show("SoftVerTXT" + k, iw, "SOFT_VER-" + k);
        for (int k = 1; k <= 10; k++) s.show("VehStatusTXT" + k, iw, "CAR-" + k + "-CURR-LOC");
        s.bind("ConMsgTXT1", menuMsg, "ERROR-MESSAGE");
        // the field events that run something (the focus moves change nothing here)
        s.on(trig, "NOSPACE-CAR1", () -> s.run(this::carMessages));
        s.on(trig, "NO2CAR-ERROR", () -> s.run(this::carMessages));
        for (int k = 1; k <= 10; k++) {
            for (String f : new String[]{"NONUMERIC-CAR" + k, "CAR" + k + "-NO-EXIST", "CAR" + k + "-IN-SERV", "CAR" + k + "-NO-GO-TI",
                    "CAR" + k + "-NO-GO", "TYPE-ERROR-CAR" + k, "CAR" + k + "-LOC-ERR"}) {
                s.on(trig, f, () -> s.run(this::carMessages));
            }
            if (k >= 2) {
                s.on(trig, "DUPL-CAR" + k, () -> s.run(this::carMessages));
                s.on(trig, "CAR" + k + "-SOFTVER-ERR", () -> s.run(this::carMessages));
            }
        }
        for (String f : new String[]{"CON-NO-NUMERIC", "CON-STAT-ERR", "COMPLETE-MT"}) s.on(trig, f, () -> s.run(this::conMessages));
        for (String f : new String[]{"TIME-ERROR", "TIME-OUT-RANGE", "TIME-COMP-ERR", "TIME-NOT-NUMERIC"}) {
            s.on(trig, f, () -> s.run(this::timeMessages));
        }
        s.on(buttom, "OPEN-MAKE-TRAIN", () -> s.run(this::process));
    }

    // ---- what the user does ----------------------------------------------------------------------------------------

    /** the window opens: INIT */
    public void open() {
        screen.run(this::clearScreen);                                    // VHMT01IS-INIT is VHMT01I-CLEAR
    }

    /** a consist typed into the consist box (ConNotxt1) */
    public void typeConsist(String consist) {
        screen.type("ConNotxt1", consist);
    }

    /** the consist box left: YT-CON */
    public void leaveConsist() {
        screen.run(this::ytCon);
    }

    /** the in-service date typed (DateSrvtxt1) */
    public void typeDate(String date) {
        screen.type("DateSrvtxt1", date);
    }

    /** the in-service time typed (TimeSrvTXT1) */
    public void typeTime(String time) {
        screen.type("TimeSrvTXT1", time);
    }

    /** a car number typed into car box {@code car} (1..10: CarsNumTXT1..10) */
    public void typeCar(int car, String number) {
        screen.type("CarsNumTXT" + car, number);
    }

    /** Create (Create_btn1): VH001IS-INIT-Y, then VH001IS-ACCE-MT */
    public void create() {
        screen.run(this::initY);
        screen.run(this::acceMt);
    }

    /** Clear (Clear_btn2): VHMT01I-CLEAR */
    public void clear() {
        screen.run(this::clearScreen);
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
        if (checkExt() && !(calls.urc() == 0 || calls.urc() == 4 || calls.urc() == 100)) {
            xxmsg.set("UMSGCODE", calls.msgCode());
            for (int i = 1; i <= 3; i++) xxmsg.set("UMSGINS", calls.msgIns(i), i);
        }
    }

    /** VH001IS-ACCE-MT: OPEN-MAKE-TRAIN (which runs PROCESS), unless the group may not use pbtMakeTrain */
    private void acceMt() {
        if (access.allowed("pbtMakeTrain")) {
            buttom.set("ENABLE-MAKE-TRAIN", "Y");
            buttom.set("OPEN-MAKE-TRAIN", "Y");
        } else {
            buttom.set("DISABLE-MAKE-TRAIN", "Y");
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

    // ---- opening, clearing ---------------------------------------------------------------------------------------------

    /** VHMT01I-CLEAR (INIT, the Clear button, and after a train was made) */
    private void clearScreen() {
        ws.clear();
        menuMsg.clear();
        iw.set("TIME-INSRV", " ");
        iw.set("CON-NO", " ");
        iw.set("DASH-NO-X", " ");
        iw.set("DASH-NO", 0);
        iw.set("TIME-INSRV", " ");
        for (int k = 1; k <= 10; k++) iw.set("CON-CAR-NO-" + k, " ");
        for (int k = 1; k <= 10; k++) iw.set("CAR-" + k + "-ORIENT-NO", " ");
        for (int k = 1; k <= 10; k++) iw.set("CONSIST-YARD-" + k, " ");
        date();
        timeMsg.set("MSG-1", " ");
        conMsg.set("CON-MSG-1", " ");
        carMsg.set("CAR-MSG-1", " ");
        for (int k = 1; k <= 10; k++) iw.set("CON-NO-ERROR-" + k, " ");
        for (int k = 1; k <= 10; k++) iw.set("CAR-" + k + "-CURR-LOC", " ");
        for (int k = 1; k <= 10; k++) iw.set("SOFT_VER-" + k, " ");
        ytCl();
    }

    /** VHMT01IS-DATE: the revenue date (REV-TIME) as the in-service date, the time 15 minutes on, today's date */
    private void date() {
        Revenue.revTime(calls, clock, mt016, revc, revaScratch, dates);     // VHMT01IS-REV-TIME
        if (!calls.done()) return;
        iw.at("TEMP-DATE").set(revc.at("REVENUE-DATE"));
        iw.at("DATE-INSRV").set(iw.at("TEMP-DATE"));
        iw.set("DATE-FILLER-1", "-");
        iw.set("DATE-FILLER-2", "-");
        LocalDateTime now = LocalDateTime.now(clock);
        iw.set("CURRENT-TIME", Egl.formattedTime(now));
        iw.at("CURRENT-MIN-WORK").set(iw.at("CURRENT-TIME-MM"));
        iw.set("CURRENT-MIN-WORK", iw.num("CURRENT-MIN-WORK").add(BigDecimal.valueOf(15)));
        if (Mem.compare(iw.at("CURRENT-MIN-WORK"), 59) > 0) {
            iw.at("CURRENT-HR-WORK").set(iw.at("CURRENT-TIME-HH"));
            iw.set("CURRENT-HR-WORK", iw.num("CURRENT-HR-WORK").add(ONE));
            iw.set("CURRENT-MIN-WORK", iw.num("CURRENT-MIN-WORK").subtract(BigDecimal.valueOf(60)));
            iw.at("CURRENT-TIME-MM").set(iw.at("CURRENT-MIN-WORK"));
            iw.at("CURRENT-TIME-HH").set(iw.at("CURRENT-HR-WORK"));
        } else {
            iw.at("CURRENT-TIME-MM").set(iw.at("CURRENT-MIN-WORK"));
        }
        revc.set("SYSTEM-TIME", Egl.formattedTime(now));
        iw.set("DATE-INSRV-SYSTEM", new BigDecimal(now.format(DateTimeFormatter.ofPattern("yyyyMMdd"))));
        iw.at("DATE-INSRV-SYS-YY-X").set(iw.at("DATE-INSRV-SYS-YY"));
        iw.at("DATE-INSRV-SYS-MM-X").set(iw.at("DATE-INSRV-SYS-MM"));
        iw.at("DATE-INSRV-SYS-DD-X").set(iw.at("DATE-INSRV-SYS-DD"));
        iw.set("FIELD-1", "-");
        iw.set("FIELD-2", "-");
    }

    // ---- the consist typed ---------------------------------------------------------------------------------------------

    /** VHMT01IS-YT-CON: VHMT015, the pseudo consist's cars and orientations filled in */
    private void ytCon() {
        pass.set("PSEUDO-SW", "N");
        mt15Crit.clear();
        if (Mem.eq(iw.at("CON-NO"), " ")) return;
        mt15Crit.at("CON-NO").set(iw.at("CON-NO"));
        calls.call("VHMT015", mt15Crit, mt15Data);
        if (calls.done()) {
            pass.set("PSEUDO-SW", "Y");
            mt13Crit.at("MT-REVERSE-IND").set(mt15Crit.at("MT-REVERSE-IND"));
            ytCar();
        } else if (calls.urc() == 100) {
            ytCl();
        } else {
            xxmsg.set("UMSGCODE", calls.msgCode());
            for (int i = 1; i <= 3; i++) xxmsg.set("UMSGINS", calls.msgIns(i), i);
        }
    }

    /** VHMT01IS-YT-CAR: VHMT015's first 10 rows into the car and orientation boxes */
    private void ytCar() {
        for (int k = 1; k <= 10; k++) iw.at("CON-CAR-NO-" + k).set(mt15Data.at("CAR-NO", k));
        for (int k = 1; k <= 10; k++) iw.at("CAR-" + k + "-ORIENT-NO").set(mt15Data.at("VAGen_ORIENTATION", k));
    }

    /** VHMT01IS-YT-CL: the car and orientation boxes cleared */
    private void ytCl() {
        for (int k = 1; k <= 10; k++) iw.set("CON-CAR-NO-" + k, " ");
        for (int k = 1; k <= 10; k++) iw.set("CAR-" + k + "-ORIENT-NO", " ");
    }

    // ---- Create --------------------------------------------------------------------------------------------------------

    /** VHMT01IS-PROCESS */
    private void process() {
        clearMsg();
        validCon();
    }

    /** VHMT01IS-CLEAR-MSG: the messages, the cars' error, state and version boxes cleared */
    private void clearMsg() {
        conMsg.set("CON-MSG-1", " ");
        timeMsg.set("MSG-1", " ");
        timeMsg.set("MSG-2", " ");
        carMsg.set("CAR-MSG-1", " ");
        ws.clear();
        ws.set("MSG-BYTE-COUNT-X", 0);
        ws.set("MSG-BYTE-COUNT", 0);
        for (int k = 1; k <= 10; k++) iw.set("CON-NO-ERROR-" + k, " ");
        for (int k = 1; k <= 10; k++) iw.set("CAR-" + k + "-CURR-LOC", " ");
        for (int k = 1; k <= 10; k++) iw.set("SOFT_VER-" + k, " ");
    }

    /**
     * VHMT01IS-VALID-CON: VHMT011 for the consist on the in-service date; out of service or swapped: the cars and time
     * checked and VHMT013; not found: the same and VHMT012; in service: CON-STAT-ERR
     */
    private void validCon() {
        trig.set("CON-ERROR", "N");
        trig.set("CAR-ERROR", "N");
        if (!numeric(iw.at("CON-NO")) || !(Mem.compare(iw.at("CON-NO-X"), 99) > 0 && Mem.compare(iw.at("CON-NO-X"), 1000) < 0)) {
            trig.set("CON-NO-NUMERIC", "Y");
            trig.set("CON-ERROR", "Y");
            return;
        }
        mt11Crit.at("CON-NO").set(iw.at("CON-NO"));
        mt11Crit.at("DATE-INSRV-REV").set(reversedDate());
        calls.call("VHMT011", mt11Crit, mt11Data);
        if (calls.done() && Mem.eq(mt11Crit.at("NO-RECORD-FOUND"), "N")) {
            if (Mem.eq(mt11Data.at("CON-STAT"), "OUT") || Mem.eq(mt11Data.at("CON-STAT"), "SWP")) {
                validCar();
                convTime();
                if (noErrors()) {
                    updCon(mt13Crit);
                    calls.call("VHMT013", mt13Crit, mt13Data, mt13Data1);
                    if (calls.done()) {
                        trig.set("COMPLETE-MT", "Y");
                        clearScreen();
                    }
                }
            } else {
                trig.set("CON-STAT-ERR", "Y");
                trig.set("CON-ERROR", "Y");
            }
        } else if (calls.done() && Mem.eq(mt11Crit.at("NO-RECORD-FOUND"), "Y")) {
            iw.set("DASH-NO-X", " ");
            validCar();
            convTime();
            if (noErrors()) {
                addCon();
                calls.call("VHMT012", mt12Crit, mt12Data, mt12Data1);
                if (calls.done()) {
                    trig.set("COMPLETE-MT", "Y");
                    clearScreen();
                }
            }
        }
    }

    private boolean noErrors() {
        return Mem.eq(trig.at("CON-ERROR"), "N") && Mem.eq(trig.at("CAR-ERROR"), "N") && Mem.eq(trig.at("TIME-ERROR-X"), "N");
    }

    /** XXDATES-CONVERT "YMD" of the in-service date (MM-DD-YYYY to YYYY-MM-DD) */
    private Mem.Ref reversedDate() {
        dates.at("DATE-MM-DD-YYYY").set(iw.at("DATE-INSRV"));
        dates.set("VAGen_FUNCTION", "YMD");
        Dates.convert(dates);
        return dates.at("DATE-YYYY-MM-DD");
    }

    /** VHMT01IS-VALID-CAR: the first car there, the consist's size (its last car), VHMT014 for the cars, each car checked */
    private void validCar() {
        for (int k = 2; k <= 10; k++) trig.set("LAST-CAR-" + k, " ");
        trig.set("CAR-ERROR", "N");
        if (blank(1)) {
            trig.set("NOSPACE-CAR1", "Y");
            trig.set("CAR-ERROR", "Y");
        }
        int size = 10;
        while (size > 1 && blank(size)) size--;
        if (size == 1) {
            trig.set("NO2CAR-ERROR", "Y");
            trig.set("CAR-ERROR", "Y");
            return;
        }
        trig.set("LAST-CAR-" + size, "Y");
        iw.set("CON-CAR-SIZE", size);
        carType();
        validCr1();
        for (int k = 2; k <= size; k++) validCr(k);
    }

    private boolean blank(int car) {
        return Mem.eq(iw.at("CON-CAR-NO-" + car), " ");
    }

    /** VHMT01IS-CAR-TYPE: VHMT014 for the cars up to the last; its row count kept in VAGen_COUNT */
    private void carType() {
        for (int n = 2; n <= 10; n++) {
            if (!Mem.eq(trig.at("LAST-CAR-" + n), "Y")) continue;
            if (n <= 3) mt14Crit.set("LAST-CAR", String.format("%02d", n));      // 2 and 3 set LAST-CAR first
            for (int k = 1; k <= n; k++) mt14Crit.at("CAR-NO-" + k).set(iw.at("CON-CAR-NO-" + k));
            if (n > 3) mt14Crit.set("LAST-CAR", String.format("%02d", n));
        }
        calls.call("VHMT014", mt14Crit, mt14Data);
        if (calls.done()) pass.set("VAGen_COUNT", calls.programs.rowCount());
    }

    /** VHMT01IS-VALID-CR1: the first car (A2 / C1 / C2 / D1 / L1, the cab cars with ATO); its location and version kept */
    private void validCr1() {
        pass.set("CAR-NOT-EXIST", "N");
        mt13Crit.set("ORIENTATION-1", " ");
        mt12Crit.set("ORIENTATION-1", " ");
        if (!numeric(iw.at("CON-CAR-NO-1"))) {
            trig.set("NONUMERIC-CAR1", "Y");
            trig.set("CAR-ERROR", "Y");
            return;
        }
        pass.at("CAR-NO").set(iw.at("CON-CAR-NO-1"));
        validTyp();
        iw.at("SOFT_VER-1").set(pass.at("SOFT_VER"));
        mt13Crit.at("ORIENTATION-1").set(pass.at("VAGen_ORIENTATION"));
        mt12Crit.at("ORIENTATION-1").set(pass.at("VAGen_ORIENTATION"));
        pass.at("CURR-LOC-SAVE").set(pass.at("CURR-LOC"));
        pass.at("SOFT_VER-SAVE").set(pass.at("SOFT_VER"));
        iw.at("CON-NO-ERROR-1").set(pass.at("CURR-LOC"));
        iw.at("CAR-1-CURR-LOC").set(pass.at("VEH-STAT"));
        if (Mem.eq(pass.at("CAR-NOT-EXIST"), "Y")) {
            trig.set("CAR1-NO-EXIST", "Y");
            trig.set("CAR-ERROR", "Y");
            notFoundBoxes(1);
        } else if (!typeIn("A2", "C1", "C2", "D1", "L1") || typeIn("C1", "C2", "D1", "L1") && !yesPass("ATO-PRESENT-IND")) {
            trig.set("TYPE-ERROR-CAR1", "Y");
            trig.set("CAR-ERROR", "Y");
        } else if (Mem.eq(pass.at("WHERE-IS-CAR"), "CON")) {
            inService(1);
        } else if (yesPass("TRAIN-INCD-IND")) {
            trainIncident(1);
        } else if (Mem.eq(pass.at("VEH-STAT"), "NO GO") || notServiceable()) {
            trig.set("CAR1-NO-GO", "Y");
            trig.set("CAR-ERROR", "Y");
        }
    }

    /**
     * VHMT01IS-VALID-CR2..9 / -CRX: car {@code k} (2..10): numeric, not a car before it, then its type (the last car a
     * cab car, A1 allowed only as car 9 or 10; a middle one B1 / B2 / C1 / C2 / D1 / E1 / K1 / K2 / L1 / M1), in another
     * consist, train incident, not serviceable, then the first car's software version and location. (The writes the
     * copies make in a different order, and the LOC-SH / LOC-HI marks, are to fields nothing shows or listens to.)
     */
    private void validCr(int k) {
        pass.set("CAR-NOT-EXIST", "N");
        mt13Crit.set("ORIENTATION-" + k, " ");
        mt12Crit.set("ORIENTATION-" + k, " ");
        boolean last = Mem.eq(trig.at("LAST-CAR-" + k), "Y");
        if (!numeric(iw.at("CON-CAR-NO-" + k))) {
            trig.set("NONUMERIC-CAR" + k, "Y");
            trig.set("CAR-ERROR", "Y");
            return;
        }
        boolean dup = false;
        for (int j = 1; j < k; j++) dup |= Mem.eq(iw.at("CON-CAR-NO-" + k), iw.at("CON-CAR-NO-" + j));
        if (dup) {
            trig.set(!last && k == 10 ? "DUPL-CAR7" : "DUPL-CAR" + k, "Y");        // (sic) CRX's middle-car branch, never reached
            trig.set("CAR-ERROR", "Y");
            return;
        }
        pass.at("CAR-NO").set(iw.at("CON-CAR-NO-" + k));
        validTyp();
        boolean versionFirst = !(last && k == 2);                                  // CR2's last-car branch writes it after the boxes
        if (versionFirst) iw.at("SOFT_VER-" + k).set(pass.at("SOFT_VER"));
        mt13Crit.at("ORIENTATION-" + k).set(pass.at("VAGen_ORIENTATION"));
        mt12Crit.at("ORIENTATION-" + k).set(pass.at("VAGen_ORIENTATION"));
        iw.at("CON-NO-ERROR-" + k).set(pass.at("CURR-LOC"));
        iw.at("CAR-" + k + "-CURR-LOC").set(pass.at("VEH-STAT"));
        if (!versionFirst) iw.at("SOFT_VER-" + k).set(pass.at("SOFT_VER"));
        boolean marks = k >= 3;                                                    // CR2 sets no LOC-SH marks but its last-car LOC-ERR ones
        if (Mem.eq(pass.at("CAR-NOT-EXIST"), "Y")) {
            trig.set("CAR" + k + "-NO-EXIST", "Y");
            trig.set("CAR-ERROR", "Y");
            notFoundBoxes(k);
        } else if (last ? !typeIn(k >= 9 ? new String[]{"A1", "A2", "C1", "C2", "D1", "L1"} : new String[]{"A2", "C1", "C2", "D1", "L1"})
                || typeIn("C1", "C2", "D1", "L1") && !yesPass("ATO-PRESENT-IND")
                : !typeIn("B1", "B2", "C1", "C2", "D1", "E1", "L1", "M1", "K1", "K2")) {
            trig.set("TYPE-ERROR-CAR" + k, "Y");
            trig.set("CAR-ERROR", "Y");
        } else if (Mem.eq(pass.at("WHERE-IS-CAR"), "CON")) {
            inService(k);
            if (marks) trig.set("CAR" + k + "-LOC-SH", "Y");
        } else if (yesPass("TRAIN-INCD-IND")) {
            trainIncident(k);
        } else if (Mem.eq(pass.at("VEH-STAT"), "NO GO")) {
            trig.set("CAR" + k + "-NO-GO", "Y");
            trig.set("CAR-ERROR", "Y");
            if (marks) trig.set("CAR" + k + "-LOC-SH", "Y");
        } else if (notServiceable()) {
            trig.set("CAR" + k + "-NO-GO", "Y");
            trig.set("CAR-ERROR", "Y");
        } else if (!Mem.eq(pass.at("SOFT_VER"), pass.at("SOFT_VER-SAVE"))) {
            trig.set("CAR" + k + "-SOFTVER-ERR", "Y");
            trig.set("CAR-ERROR", "Y");
        } else if (!Mem.eq(pass.at("CURR-LOC"), pass.at("CURR-LOC-SAVE"))) {
            trig.set("CAR" + k + "-LOC-ERR", "Y");
            trig.set("CAR-ERROR", "Y");
            if (marks || last) {
                trig.set("CAR" + k + "-LOC-SH", "Y");
                trig.set("CAR1-LOC-SH", "Y");
            }
        } else {
            trig.set("CAR" + k + "-LOC-HI", "Y");
            trig.set("CAR1-LOC-HI", "Y");
        }
    }

    private void notFoundBoxes(int k) {
        iw.set("CAR-" + k + "-CURR-LOC", " ");
        iw.set("CON-NO-ERROR-" + k, " ");
        iw.set("SOFT_VER-" + k, " ");
    }

    /** the car is in another consist: its consist number and dash in the error box */
    private void inService(int k) {
        trig.set("CAR" + k + "-IN-SERV", "Y");
        trig.set("CAR-ERROR", "Y");
        pass.set("CON-FILLER", "-");
        iw.at("CON-NO-ERROR-" + k).set(pass.at("CON-PASSVALUE"));
    }

    /** the car is in a train incident: "NO TI" / "GO TI" in its state box */
    private void trainIncident(int k) {
        trig.set("CAR" + k + "-NO-GO-TI", "Y");
        trig.set("CAR-ERROR", "Y");
        iw.set("CAR-" + k + "-CURR-LOC", Mem.eq(pass.at("VEH-STAT"), "NO GO") ? "NO TI" : "GO TI");
    }

    private boolean notServiceable() {
        return !Mem.eq(pass.at("VEH-STAT"), "GO") && !Mem.eq(pass.at("VEH-STAT"), "USABLE") && !Mem.eq(pass.at("VEH-STAT"), "ERROR");
    }

    private boolean typeIn(String... types) {
        for (String t : types) if (Mem.eq(pass.at("CAR-TYPE"), t)) return true;
        return false;
    }

    private boolean yesPass(String field) {
        return Mem.eq(pass.at(field), "Y");
    }

    /** VHMT01IS-VALID-TYP: the car (PASSVALUE.CAR-NO) looked up in VHMT014's rows; CAR-NOT-EXIST when it is not there */
    private void validTyp() {
        if (Mem.compare(iw.at("CON-CAR-SIZE"), pass.at("VAGen_COUNT")) > 0) pass.at("VAGen_COUNT").set(iw.at("CON-CAR-SIZE"));
        trig.set("COUNTER", 1);
        pass.set("NO-MORE-SW", "N");
        if (Mem.compare(pass.at("VAGen_COUNT"), 0) > 0) {
            int turns = 0;
            while (Mem.compare(trig.at("COUNTER"), pass.at("VAGen_COUNT")) <= 0) {
                if (++turns > ENDLESS) throw endless();
                int c = trig.at("COUNTER").num().intValue();
                if (Mem.eq(pass.at("CAR-NO"), mt14Data.at("CAR-NO", c))) {
                    for (String f : new String[]{"CAR-TYPE", "SOFT_VER", "VEH-STAT", "WHERE-IS-CAR", "CURR-LOC", "ATO-PRESENT-IND", "TRAIN-INCD-IND",
                            "CON-NO", "DASH-NO"}) {
                        pass.at(f).set(mt14Data.at(f, c));
                    }
                    revOrint();
                    trig.set("COUNTER", trig.num("COUNTER").add(ONE));
                    pass.set("NO-MORE-SW", "Y");
                } else {
                    trig.set("COUNTER", trig.num("COUNTER").add(ONE));
                }
            }
        } else {
            pass.set("NO-MORE-SW", "Y");
        }
        if (Mem.eq(pass.at("NO-MORE-SW"), "N")) pass.set("CAR-NOT-EXIST", "Y");
    }

    /** VHMT01IS-REV-ORINT: the orientation VHMT015 listed for the car (rows 1..10), else VHMT014's row COUNTER */
    private void revOrint() {
        for (int r = 1; r <= 10; r++) {
            if (Mem.eq(pass.at("CAR-NO"), mt15Data.at("CAR-NO", r))) {
                pass.at("VAGen_ORIENTATION").set(mt15Data.at("VAGen_ORIENTATION", r));
                return;
            }
        }
        pass.at("VAGen_ORIENTATION").set(mt14Data.at("VAGen_ORIENTATION", trig.at("COUNTER").num().intValue()));
    }

    /** VHMT01IS-CONV-TIME: the time typed (WS15IW-TIME) taken apart into HH:MM:SS, then VALID-TME; blank: TIME-ERROR */
    private void convTime() {
        trig.set("TIME-ERROR-X", "N");
        if (Mem.eq(time.at("TIME-IN"), " ")) {
            trig.set("TIME-ERROR", "Y");
            trig.set("TIME-ERROR-X", "Y");
            return;
        }
        if (!Mem.eq(time.at("POS6"), ".") && !Mem.eq(time.at("POS6"), ":")) timeOut("POS6", "POS5");
        if (Mem.eq(time.at("POS6"), ".")) timeOut("POS5", "POS4");
        if (Mem.eq(time.at("SEC1"), " ")) time.set("SEC1", "0");
        if (Mem.eq(time.at("SEC2"), " ")) time.set("SEC2", "0");
        if (Mem.eq(time.at("HOURS1"), " ")) time.set("HOURS1", "0");
        iw.at("TIME-INSRV").set(time.at("TIME-OUT"));
        validTme();
    }

    private void timeOut(String minutes1, String minutes2) {
        time.at("HOURS1").set(time.at("POS8"));
        time.at("HOURS2").set(time.at("POS7"));
        time.set("COLON", ":");
        time.at("MINUTES1").set(time.at(minutes1));
        time.at("MINUTES2").set(time.at(minutes2));
        time.set("COLON2", ":");
        time.at("SEC1").set(time.at("POS2"));
        time.at("SEC2").set(time.at("POS1"));
    }

    /** VHMT01IS-VALID-TME: hours 00..23 and minutes 00..59, both digits */
    private void validTme() {
        if (!numeric(iw.at("TIME-INSRV-HR"))) {
            timeError("TIME-NOT-NUMERIC");
        } else if (Mem.compare(iw.at("TIME-INSRV-HR"), 0) < 0 || Mem.compare(iw.at("TIME-INSRV-HR"), 23) > 0) {
            timeError("TIME-OUT-RANGE");
        } else if (!numeric(iw.at("TIME-INSRV-MIN"))) {
            timeError("TIME-NOT-NUMERIC");
        } else if (Mem.compare(iw.at("TIME-INSRV-MIN"), 0) < 0 || Mem.compare(iw.at("TIME-INSRV-MIN"), 59) > 0) {
            timeError("TIME-OUT-RANGE");
        } else {
            iw.at("COMP-TIME-INSRV-HH").set(iw.at("TIME-INSRV-HR"));
            iw.at("COMP-TIME-INSRV-MM").set(iw.at("TIME-INSRV-MIN"));
            iw.at("COMP-TIME-SYSTEM-HH").set(iw.at("CURRENT-TIME-HH"));
            iw.at("COMP-TIME-SYSTEM-MM").set(iw.at("CURRENT-TIME-MM"));
        }
    }

    private void timeError(String trigger) {
        trig.set(trigger, "Y");
        trig.set("TIME-ERROR-X", "Y");
    }

    /** VHMT01IS-UPD-CON: VHMT013_CRIT for the consist put back in service (the next dash number) */
    private void updCon(Mem crit) {
        pass.at("DATE-INSRV-REV").set(reversedDate());
        crit.at("DATE-INSRV-REV").set(pass.at("DATE-INSRV-REV"));
        iw.set("DASH-NO", mt11Data.num("MAX-DASH-NO").add(ONE));
        iw.at("DASH-NO-XX").set(iw.at("DASH-NO"));
        iw.at("DASH-NO-X").set(iw.at("DASH-NO-XX"));
        crit.at("DASH-NO").set(iw.at("DASH-NO"));
        crit.at("CON-NO").set(iw.at("CON-NO"));
        conMsg.at("CON-NO").set(iw.at("CON-NO"));
        conMsg.at("DASH-NO").set(iw.at("DASH-NO"));
        crit.at("DATE-INSRV-REV").set(pass.at("DATE-INSRV-REV"));
        crit.at("TIME-INSRV").set(iw.at("TIME-INSRV"));
        crit.at("DATE-INSRV").set(iw.at("DATE-INSRV-SYSTEM-X"));
        crit.set("CON-STAT", "SRV");
        crit.at("TERM-ID").set(a01.at("TERM-ID"));
        crit.at("USER-GROUP").set(a01.at("USER-GROUP"));
        crit.at("PSEUDO-SW").set(pass.at("PSEUDO-SW"));
        consistRest(crit);
    }

    /** VHMT01IS-ADD-CON: VHMT012_CRIT for the new consist (the next dash number) */
    private void addCon() {
        pass.at("DATE-INSRV-REV").set(reversedDate());
        mt12Crit.at("DATE-INSRV-REV").set(pass.at("DATE-INSRV-REV"));
        iw.set("DASH-NO", mt11Data.num("MAX-DASH-NO").add(ONE));
        mt12Crit.at("DASH-NO").set(iw.at("DASH-NO"));
        mt12Crit.at("CON-NO").set(iw.at("CON-NO"));
        conMsg.at("DASH-NO").set(iw.at("DASH-NO"));
        conMsg.at("CON-NO").set(iw.at("CON-NO"));
        mt12Crit.at("DATE-INSRV-REV").set(pass.at("DATE-INSRV-REV"));
        mt12Crit.at("TIME-INSRV").set(iw.at("TIME-INSRV"));
        mt12Crit.at("DATE-INSRV").set(iw.at("DATE-INSRV-SYSTEM-X"));
        mt12Crit.at("TERM-ID").set(a01.at("TERM-ID"));
        mt12Crit.at("USER-GROUP").set(a01.at("USER-GROUP"));
        mt12Crit.at("PSEUDO-SW").set(pass.at("PSEUDO-SW"));
        mt12Crit.set("CON-STAT", "SRV");
        consistRest(mt12Crit);
    }

    /** the end of UPD-CON / ADD-CON: size, origin, cars, terminal and the pseudo consists' numbers */
    private void consistRest(Mem crit) {
        for (int n = 2; n <= 10; n++) {
            if (Mem.eq(trig.at("LAST-CAR-" + n), "Y")) {
                crit.set("CON-SIZE", n);
                break;
            }
        }
        crit.at("ORIGIN-LOC").set(pass.at("CURR-LOC-SAVE"));
        crit.at("ORIGIN-LOC-SWAP").set(pass.at("CURR-LOC-SAVE"));
        for (int k = 1; k <= 10; k++) crit.at("CON-CAR-NO-" + k).set(iw.at("CON-CAR-NO-" + k));
        crit.at("TERM-LAST-UPD").set(a01.at("TERM-ID"));
        for (int k = 1; k <= 10; k++) crit.at("PART-CON-NO-" + k).set(mt15Data.at("PART-CON-NO", k));
    }

    // ---- the consist and time messages --------------------------------------------------------------------------------

    /** VHMT01IS-CON-MSG: the consist message for each consist trigger set (each put back to blank) */
    private void conMessages() {
        if (yes("CON-STAT-ERR")) {
            conMsg.set("CON-MSG-1", "CONSIST INVALID");
            trig.set("CON-STAT-ERR", " ");
            consistInMessage();
            conMsg.set("CON-MSG-1-XX", "-CONSIST IN SERVICE");
        }
        if (yes("CON-NO-NUMERIC")) {
            conMsg.set("CON-MSG-1", "CONSIST NUMBER SHOULD BETWEEN 100 - 999");
            trig.set("CON-NO-NUMERIC", " ");
            consistInMessage();
            conMsg.set("CON-MSG-1-XX", "-CONSIST MUST BE > 99");
        }
        if (yes("COMPLETE-MT")) {
            conMsg.set("CON-MSG-1", "MAKE TRAIN COMPLETED");
            trig.set("COMPLETE-MT", " ");
            conMsg.set("CON-MSG-2-X", "TRAIN ");
            conMsg.at("CON-MSG-2-XX").set(conMsg.at("CON-NO"));
            conMsg.set("CON-MSG-2-XXX", "-");
            conMsg.at("CON-MSG-2-XXXX").set(conMsg.at("DASH-NO"));
            conMsg.set("CON-MSG-2-XXXXX", " MADE SUCCESSFULLY");
            conMsg.at("CON-MSG-1").set(conMsg.at("CON-MSG-2"));
        }
    }

    private void consistInMessage() {
        conMsg.at("CON-MESSAGE").set(iw.at("CON-NO"));
        conMsg.at("CON-MSG-1-X").set(conMsg.at("CON-MESSAGE"));
    }

    /** VHMT01IS-TIME-MSG: a message appended to the message box for each time trigger set (each put back to blank) */
    private void timeMessages() {
        if (yes("TIME-OUT-RANGE")) {
            timeMessage("TIME INSERVICE HOURS SHOULD BETWEEN 00 - 24", "TIME-OUT-RANGE", 15);
            chars(6, "-OUT RANGE");
            msgRt();
        }
        if (yes("TIME-NOT-NUMERIC")) {
            timeMessage("TIME INSERVICE SHOULD BE NUMERIC", "TIME-NOT-NUMERIC", 21);
            chars(6, "-MUST BE NUMERIC");
            msgRt();
        }
        if (yes("TIME-ERROR")) {
            timeMsg.set("MSG-1", "TIME INSERVICE SHOULD NOT BE BLANK");
            trig.set("TIME-ERROR", " ");
            timeMsg.at("TIME-MESSAGE").set(iw.at("TIME-INSRV-HRMIN"));
            nextMessage();
            ws.set("MSG-LAST-BYTE", 34);
            chars(1, "TIME INSERVICE SHOULD NOT BE BLANK");
            msgRt();
        }
        if (yes("TIME-COMP-ERR")) {
            timeMessage("TIME INSERVICE CANNOT BE FUTURE TIME", "TIME-COMP-ERR", 17);
            chars(6, "-FUTURE TIME");
            msgRt();
        }
    }

    /** the start of a time message: MSG-1, the trigger put back, the time typed (HH:MM) in MESSAGES-X 1..5 */
    private void timeMessage(String text, String trigger, int lastByte) {
        timeMsg.set("MSG-1", text);
        trig.set(trigger, " ");
        timeMsg.at("TIME-MESSAGE").set(iw.at("TIME-INSRV-HRMIN"));
        nextMessage();
        ws.set("MSG-LAST-BYTE", lastByte);
        for (int i = 1; i <= 5; i++) ws.at("MESSAGES-X", i).set(timeMsg.at("TIME-MESSAGE-X", i));
    }

    // ---- the car messages ----------------------------------------------------------------------------------------------

    /** VHMT01IS-CAR-MSG: a message appended to the message box for each car trigger set (each put back to blank) */
    private void carMessages() {
        if (yes("NOSPACE-CAR1")) {
            carMsg.set("CAR-MSG-1", "FIRST CAR CANNOT BE BLANK");
            trig.set("NOSPACE-CAR1", " ");
            nextMessage();
            ws.set("MSG-LAST-BYTE", 18);
            chars(1, "First Car Required");
            msgRt();
        }
        if (yes("NO2CAR-ERROR")) {
            carMsg.set("CAR-MSG-1", "RANGE 2 - 10 CAR SHOULD BE ENTER");
            trig.set("NO2CAR-ERROR", " ");
            nextMessage();
            ws.set("MSG-LAST-BYTE", 33);
            chars(1, "RANGE 2 - 10 CAR SHOULD BE ENTER");
            msgRt();
        }
        for (int k = 1; k <= 10; k++) {
            if (!yes("TYPE-ERROR-CAR" + k)) continue;
            carInMessage(k, " TYPE INVALID", "TYPE-ERROR-CAR" + k);
            chars(14, k == 1 ? "End" : !yes("LAST-CAR-" + k) ? "Mid" : k == 4 ? "EnD" : "End");
            ws.set("MSG-LAST-BYTE", 20);                                          // VHMT01IS-TYPE-INV
            chars(5, "-Invalid ");
            chars(17, " Car");
            msgRt();
        }
        if (anyCar("-SOFTVER-ERR")) {
            firstCarMessage(" SOFT_VER SHOULD BE THE SAME AS LEAD CAR", "-SOFTVER-ERR");
            ws.set("MSG-LAST-BYTE", 17);                                          // VHMT01IS-SOFT_VER-INV
            chars(1, "Soft_ver Not Same");
            msgRt();
        }
        if (anyCar("-LOC-ERR") || anyCar("-IN-SERV")) {
            firstCarMessage(" LOC SHOULD SAME AS LEAD CAR", "-LOC-ERR", "-IN-SERV");
            ws.set("MSG-LAST-BYTE", 12);                                          // VHMT01IS-LOC-INV
            chars(1, "Loc Not Same");
            msgRt();
        }
        if (anyCar("-NO-GO") || anyCar("-NO-GO-TI")) {
            firstCarMessage(" NOT SERVICABLE - TI", "-NO-GO", "-NO-GO-TI");
            ws.set("MSG-LAST-BYTE", 22);                                          // VHMT01IS-NOGO
            chars(1, "Car(S) Not Serviceable");
            msgRt();
        }
        for (int k = 2; k <= 10; k++) {
            if (!yes("DUPL-CAR" + k)) continue;
            carInMessage(k, " CANNOT BE DUPLICATE", "DUPL-CAR" + k);
            ws.set("MSG-LAST-BYTE", 18);                                          // VHMT01IS-DUP-CAR
            chars(5, "-Duplicate ");
            chars(16, "C");
            chars(17, "ar");
            msgRt();
        }
        for (int k = 1; k <= 10; k++) {
            if (!yes("NONUMERIC-CAR" + k)) continue;
            carMsg.set("CAR-MSG-1", "CAR NO " + k + (k == 1 ? " SHOULE" : " SHOULD") + " BE NUMERIC");
            trig.set("NONUMERIC-CAR" + k, " ");
            carMsg.at("CAR-NO-MSG").set(iw.at("CON-CAR-NO-" + k));
            carMsg.at("CAR-NO-MSG-X").set(carMsg.at("CAR-NO-MSG"));
            nextMessage();
            chars(5, String.valueOf(k));
            ws.set("MSG-LAST-BYTE", 22);                                          // VHMT01IS-NUM-ERR
            chars(1, "Car ");
            chars(6, "  Must Be Numeric");
            msgRt();
        }
        for (int k = 1; k <= 10; k++) {
            if (!yes("CAR" + k + "-NO-EXIST")) continue;
            carInMessage(k, " NOT EXIST", "CAR" + k + "-NO-EXIST");
            ws.set("MSG-LAST-BYTE", 16);                                          // VHMT01IS-NOT-EXIST
            chars(5, "-Invalid Car");
            msgRt();
        }
    }

    /** the start of a car's message: "CAR nnnn ..." in CAR-MSG, its trigger put back, the car number in MESSAGES-X 1..4 */
    private void carInMessage(int k, String what, String trigger) {
        carMsg.set("CAR-MSG-1-1", "CAR ");
        carMsg.set("CAR-MSG-2-1", what);
        carMsg.at("CAR-NO-MSG").set(iw.at("CON-CAR-NO-" + k));
        trig.set(trigger, " ");
        carMsg.at("CAR-NO-MSG-X").set(carMsg.at("CAR-NO-MSG"));
        nextMessage();
        for (int i = 1; i <= 4; i++) ws.at("MESSAGES-X", i).set(carMsg.at("CAR-NO-MSG-XX", i));
    }

    /** the start of a message about all cars: the first car's number in CAR-MSG, the cars' triggers put back */
    private void firstCarMessage(String what, String... suffixes) {
        carMsg.set("CAR-MSG-1-1", "CAR ");
        carMsg.set("CAR-MSG-2-1", what);
        carMsg.at("CAR-NO-MSG").set(iw.at("CON-CAR-NO-1"));
        for (String s : suffixes) for (int k = 1; k <= 10; k++) if (yes("CAR" + k + s)) trig.set("CAR" + k + s, " ");
        carMsg.at("CAR-NO-MSG-X").set(carMsg.at("CAR-NO-MSG"));
        nextMessage();
    }

    private boolean anyCar(String suffix) {
        for (int k = 1; k <= 10; k++) if (yes("CAR" + k + suffix)) return true;
        return false;
    }

    private boolean yes(String trigger) {
        return Mem.eq(trig.at(trigger), "Y");
    }

    private void nextMessage() {
        ws.set("MSG-NO", ws.num("MSG-NO").add(ONE));
    }

    /** MESSAGES-X[from], [from + 1], ... = the characters of {@code s}, one by one */
    private void chars(int from, String s) {
        for (int i = 0; i < s.length(); i++) ws.set("MESSAGES-X", String.valueOf(s.charAt(i)), from + i);
    }

    /** VHMT01IS-MSG-RT: MESSAGES-X 1..MSG-LAST-BYTE appended to MESSAGES-PRINT (two blanks after a message before it) */
    private void msgRt() {
        ws.set("MSG-BYTE-COUNT", 1);
        ws.set("MSG-BYTE-COUNT-X", ws.num("MSG-BYTE-COUNT-X").add(ONE));
        if (Mem.compare(ws.at("MSG-BYTE-COUNT-X"), 1) > 0 && Mem.compare(ws.at("MSG-BYTE-COUNT-X"), 99) <= 0) {
            ws.set("MESSAGES", " ", ws.at("MSG-BYTE-COUNT-X").num().intValue());
            ws.set("MSG-BYTE-COUNT-X", ws.num("MSG-BYTE-COUNT-X").add(ONE));
            ws.set("MESSAGES", " ", ws.at("MSG-BYTE-COUNT-X").num().intValue());
            ws.set("MSG-BYTE-COUNT-X", ws.num("MSG-BYTE-COUNT-X").add(ONE));
        }
        if (Mem.compare(ws.at("MSG-BYTE-COUNT-X"), 99) < 0) {
            while (Mem.compare(ws.at("MSG-BYTE-COUNT"), ws.at("MSG-LAST-BYTE")) <= 0 && Mem.compare(ws.at("MSG-BYTE-COUNT-X"), 99) <= 0) {
                ws.at("MESSAGES", ws.at("MSG-BYTE-COUNT-X").num().intValue()).set(ws.at("MESSAGES-X", ws.at("MSG-BYTE-COUNT").num().intValue()));
                ws.set("MSG-BYTE-COUNT", ws.num("MSG-BYTE-COUNT").add(ONE));
                ws.set("MSG-BYTE-COUNT-X", ws.num("MSG-BYTE-COUNT-X").add(ONE));
            }
        }
    }

    // ---- helpers -------------------------------------------------------------------------------------------------------

    /** EGL "is numeric" on a text field: not blank, and digits only (blanks at the end left off) */
    private static boolean numeric(Mem.Ref field) {
        return Dates.numeric(field.text());
    }

    private static IllegalStateException endless() {
        return new IllegalStateException("the screen logic did not finish (loop)");
    }
}
