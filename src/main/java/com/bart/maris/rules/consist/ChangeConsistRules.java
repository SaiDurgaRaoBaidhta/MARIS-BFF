package com.bart.maris.rules.consist;

import com.bart.maris.rules.Egl;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Change consist (old VHCC01I): a consist in service is listed with its cars, new car numbers are typed under them (the
 * first car and at least two in all), and Update checks the new cars (VHMT014) and changes the consist (VHCC013, and
 * VHCC014 when it has an ICS in-service date). Translated from VHCC01IS-INIT, -CLEAR-X, -DATE, -TEXT, -VALID-CON,
 * -MOVE-CAR, -ENA-CAR, -CLR-CON, -VALID-COX, -CLEAR-MSG, -VALID-CAR, -CAR-TYPE, -VALID-CR1..9, -VALID-CRX, -VALID-TYP,
 * -CHK-SAME, -UPD-CON, -CURR-LOC, -RE-VALID, -CLEAR-XX, -CON-MSG, -LOG, -CAR-MSG, -MSG-RT, -TYPE-INV, -LOC-INV, -NOGO,
 * -DUP-CAR, -NUM-ERR, -NOT-EXIST and -CLEAR, with the vehicle menu's VH001IS-INIT-Y / VH001IS-ACCE-CC access check,
 * wired as the screen's connections wired them (see {@link #connect}): opening runs INIT; leaving the consist box runs
 * TEXT, whose RUN-VALID-CON runs VALID-CON; Update runs INIT-Y and ACCE-CC, whose OPEN-CHANGE-CONSIST runs VALID-COX;
 * the error trigger fields run CAR-MSG (the car messages) and CON-MSG (the consist messages); CON-ENB / CON-DIS enable and
 * disable Update. (VHCC01IS-PROCESS, -IN-SERV and -RETURN's switch are not reached from anything the screen does; the two
 * message prompters are never opened.)
 *
 * <p>The records are kept as the screen kept them ({@link Mem}) and the boxes and field events run as its runtime ran
 * them ({@link Screen}): the events of a statement group fire after it returns.
 *
 * <p>Kept as the screen did it:
 * <ul>
 * <li>the message box (Text35) shows the consist message (CON-MSG-1), the car messages (WS-MSG.MESSAGES-PRINT) and the
 *     menu's ERROR-MESSAGE, and is bound both ways to the last two, so whatever it shows last is pushed into both;</li>
 * <li>the car messages are built character by character into MESSAGES-X and appended (two blanks apart) to
 *     MESSAGES-PRINT up to 99 characters; a message is copied up to its MSG-LAST-BYTE, so "consist must have at least 2
 *     cars" carries one character left over from the message before it; car 10's "must be numeric" message reads
 *     "Car 1  Must Be Numeric" (the "0" is overwritten);</li>
 * <li>a car in another consist ("in service") is reported as "Loc Not Same"; that message and the "Not Serviceable"
 *     one carry the first new car's number;</li>
 * <li>a middle car 5 of the wrong type raises car 1's type error (TYPE-ERROR-CAR1); the first car is checked against
 *     A2/C1/C2/D1/L1, the last against A1/A2/C1/C2/D1/L1 (C1/C2/D1/L1 needing ATO), the middle ones against
 *     B1/B2/C1/C2/D1/E1/K1/K2/L1/M1; the first car is not checked for duplicates;</li>
 * <li>a car VHMT014 does not list keeps the location and state of the car looked up before it in its error boxes;</li>
 * <li>a consist number that is not all digits gets "CONSIST NUMBER CANNOT BE BLANK"; one not found gets "... SHOULD BE
 *     BETWEEN 100 - 999" with "-CONSIST NOT IN SERVICE";</li>
 * <li>VHCC014 is sent VHCC016_CRIT's consist number, not its own (left blank);</li>
 * <li>Update when VHCC016 does not find the consist, or VHCC015's re-check fails without a car mismatch, sets
 *     RE-VALID-ERROR without a reason, so no message is shown;</li>
 * <li>Text27 (car 3's state) is bound both ways, the other state boxes show only; disabled new-car boxes still take
 *     what is typed;</li>
 * <li>an enable / disable trigger acts whatever was written to it.</li>
 * </ul>
 * A loop whose 3-digit counter can never pass its limit (CHK-SAME over a VHCC011 consist size of 999 or more, VALID-TYP
 * or MOVE-CAR over a row count of 999) never ends in the old screen; the rules stop with {@link IllegalStateException}
 * there (the engine stopped at its step limit).
 */
public final class ChangeConsistRules {
    private static final BigDecimal ONE = BigDecimal.ONE;
    /** the most turns of a 3-digit loop counter before it is clear it never ends */
    private static final int ENDLESS = 100_000;

    private final Calls calls;
    private final Clock clock;
    private final MenuAccess access;
    private final Screen screen = new Screen();

    final Mem iw = rec("MRSVehicleConsist.VHCC01IW"), pass = rec("MRSVehicleConsist.VHCC01IW-PASSVALUE");
    final Mem trig = rec("MRSVehicleConsist.VHCC01IW-TRIGGER"), yard = rec("MRSVehicleConsist.VHCC01IW-YARD-CD");
    final Mem cc11Crit = rec("MRSVehicleConsist.VHCC011_CRIT"), cc11Data = rec("MRSVehicleConsist.VHCC011_DATA");
    final Mem mt14Crit = rec("MRSVehicleConsist.VHMT014_CRIT"), mt14Data = rec("MRSVehicleConsist.VHMT014_DATA");
    final Mem cc13Crit = rec("MRSVehicleConsist.VHCC013_CRIT"), cc13Data = rec("MRSVehicleConsist.VHCC013_DATA");
    final Mem cc13Data1 = rec("MRSVehicleConsist.VHCC013_DATA_1");
    final Mem cc15Crit = rec("MRSVehicleConsist.VHCC015_CRIT"), cc15Data = rec("MRSVehicleConsist.VHCC015_DATA");
    final Mem cc16Crit = rec("MRSVehicleConsist.VHCC016_CRIT"), cc16Data = rec("MRSVehicleConsist.VHCC016_DATA");
    final Mem cc14Crit = rec("MRSVehicleConsist.VHCC014_CRIT"), cc14Data = rec("MRSVehicleConsist.VHCC014_DATA");
    final Mem cc17Data = rec("MRSVehicleConsist.VHCC017_DATA");
    final Mem conMsg = rec("MRSVehicleConsist.VHCC01IW-CON-MSG"), carMsg = rec("MRSVehicleConsist.VHCC01IW-CAR-MSG");
    final Mem ws = rec("MRSVehicleConsist.VHCC01IW-WS-MSG");
    final Mem revcCrit = rec("MRSCommonCode.VHXREVC_CRIT"), revcData = rec("MRSCommonCode.VHXREVC_DATA");
    final Mem a01 = rec("MRSVehicleMenu.VH01A01_DATA");
    final Mem buttom = rec("MRSVehicleMenu.VH001IW-BUTTOM"), menuMsg = rec("MRSVehicleMenu.VH001IW-MESSAGE");
    final Mem xxmsg = rec("MRSCommonCode.XXMESSAGE"), ext = rec("MRSCommonCode.XXEXT_CALL_Level77Items");

    /** Update (Push_Button1): enabled as the screen opens, then by CON-ENB / CON-DIS */
    private boolean updateEnabled = true;

    private static Mem rec(String q) {
        return ConsistLayouts.record(q);
    }

    /** the screen for a signed-on group: the sign-on puts the group and terminal in every record field that holds them */
    public ChangeConsistRules(Calls calls, Clock clock, String group, String terminal) {
        this.calls = calls;
        this.clock = clock;
        this.access = new MenuAccess(group, terminal, false);
        pass.set("USER-GRP", group);
        cc13Crit.set("USER-GROUP", group);
        a01.set("USER-GROUP", group);
        a01.set("TERM-ID", terminal);
        cc17Data.set("USER-GROUP", group);
        cc17Data.set("TERM-ID", terminal);
        connect();
    }

    /** the screen's connections: its boxes (in connection order) and the field events that do something */
    private void connect() {
        Screen s = screen;
        s.watch(iw, trig, ws, conMsg, menuMsg, buttom);
        s.bind("Text1", iw, "CON-NO");
        s.bind("Text2", iw, "DASH-NO");
        s.bind("Text3", iw, "TIME-INSRV");
        s.bind("Text4", iw, "DATE-INSRV-X");
        for (int k = 1; k <= 10; k++) s.bind("Text" + (4 + k), iw, "CAR-NO-" + k + "-MARIS");
        s.bind("Text15", iw, "CAR-NO-1-NEW");
        s.bind("Text24", iw, "CAR-NO-10-NEW");
        for (int k = 2; k <= 9; k++) s.bind("Text" + (14 + k), iw, "CAR-NO-" + k + "-NEW");
        s.show("Text2", iw, "DASH-NO-X");
        s.feed("Text1", iw, "CON-NO-X");
        s.show("Text34", iw, "CAR-10-CURR-LOC");
        s.show("Text26", iw, "CAR-2-CURR-LOC");
        s.bind("Text27", iw, "CAR-3-CURR-LOC");
        s.show("Text28", iw, "CAR-4-CURR-LOC");
        s.show("Text29", iw, "CAR-5-CURR-LOC");
        s.show("Text31", iw, "CAR-7-CURR-LOC");
        s.show("Text30", iw, "CAR-6-CURR-LOC");
        s.show("Text32", iw, "CAR-8-CURR-LOC");
        s.show("Text33", iw, "CAR-9-CURR-LOC");
        s.bind("Text35", ws, "MESSAGES-PRINT");
        for (int k = 1; k <= 10; k++) s.show("Text" + (24 + k) + "1", iw, "CON-NO-ERROR-" + k);
        s.show("Text262", iw, "CAR-1-CURR-LOC");
        s.show("Text35", conMsg, "CON-MSG-1");
        s.show("Text510", iw, "CAR-NO-10-ORIENT");
        for (int k = 1; k <= 9; k++) s.show("Text5" + k, iw, "CAR-NO-" + k + "-ORIENT");
        s.bind("Text35", menuMsg, "ERROR-MESSAGE");
        // the field events that run something (focus moves and new-car boxes enabled / disabled change nothing here)
        for (String f : new String[]{"CON-NOT-EXIST", "CON-NOT-SPACE", "CON-STAT-ERR", "CON-OUT-RANGE", "COMPLETE-CC", "RE-VALID-ERROR"}) {
            s.on(trig, f, () -> s.run(this::conMsg));
        }
        for (int k = 1; k <= 10; k++) {
            for (String f : new String[]{"NONUMERIC-CAR" + k, "CAR" + k + "-NO-EXIST", "TYPE-ERROR-CAR" + k, "CAR" + k + "-IN-SERV",
                    "CAR" + k + "-NO-GO", "CAR" + k + "-LOC-ERR", "CAR" + k + "-NO-GO-TI"}) {
                s.on(trig, f, () -> s.run(this::carMsg));
            }
            if (k >= 2) s.on(trig, "DUPL-CAR" + k, () -> s.run(this::carMsg));
        }
        s.on(trig, "NO2CAR-ERROR", () -> s.run(this::carMsg));
        s.on(trig, "RUN-VALID-CON", () -> s.run(this::validCon));
        s.on(trig, "CON-DIS", () -> updateEnabled = false);
        s.on(trig, "CON-ENB", () -> updateEnabled = true);
        s.on(buttom, "OPEN-CHANGE-CONSIST", () -> s.run(this::validCox));
    }

    // ---- what the user does ----------------------------------------------------------------------------------------

    /** the window opens: INIT */
    public void open() {
        screen.run(this::init);
    }

    /** a consist typed into the Consist No box (Text1) */
    public void typeConsist(String consist) {
        screen.type("Text1", consist);
    }

    /** the Consist No box left: TEXT */
    public void leaveConsist() {
        screen.run(this::text);
    }

    /** a new car number typed under car {@code car} (1..10: Text15..Text24) */
    public void typeNewCar(int car, String number) {
        screen.type("Text" + (14 + car), number);
    }

    /** Update (Push_Button1): VH001IS-INIT-Y, then VH001IS-ACCE-CC (nothing while it is disabled) */
    public void update() {
        if (!updateEnabled) return;
        screen.run(this::initY);
        screen.run(this::acceCc);
    }

    /** Clear (Push_Button2): CLEAR */
    public void clear() {
        screen.run(this::clearAll);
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

    /** VH001IS-ACCE-CC: OPEN-CHANGE-CONSIST (which runs VALID-COX), unless the group may not use pbtChangeConsist */
    private void acceCc() {
        if (access.allowed("pbtChangeConsist")) {
            buttom.set("ENABLE-CHANGE-CONSIST", "Y");
            buttom.set("OPEN-CHANGE-CONSIST", "Y");
        } else {
            buttom.set("DISABLE-CHANGE-CONSIST", "Y");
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

    /** VHCC01IS-INIT */
    private void init() {
        trig.set("RETURN-SW", "N");
        trig.set("CLEAR-SW", "N");
        clearX();
        date();
        String[] yards = {"DY", "CY", "RY", "HY"};
        for (int i = 1; i <= 4; i++) yard.set("YARD-LOC", yards[i - 1], i);
    }

    /** VHCC01IS-CLEAR-X */
    private void clearX() {
        iw.clear();
        ws.clear();
        menuMsg.clear();
    }

    /** VHCC01IS-CLEAR (the Clear button) */
    private void clearAll() {
        iw.clear();
        menuMsg.clear();
        cc15Crit.clear();
        cc15Data.clear();
        cc11Crit.clear();
        cc11Data.clear();
        trig.set("CLEAR-SW", "Y");
        trig.set("RETURN-SW", "Y");
        ws.clear();
    }

    /** VHCC01IS-CLEAR-XX: after a change went through */
    private void clearXX() {
        iw.clear();
        cc15Crit.clear();
        cc15Data.clear();
        cc11Crit.clear();
        cc11Data.clear();
        trig.set("CLEAR-SW", "Y");
        trig.set("RETURN-SW", "Y");
    }

    /** VHCC01IS-DATE: the revenue date (VHXREVC) and today's date, kept in PASSVALUE */
    private void date() {
        revcCrit.set("SEL-IDX", 3);
        calls.call("VHXREVC", revcCrit, revcData);
        if (calls.done()) {
            pass.at("TEMP-DATE").set(revcData.at("REVENUE-DATE"));
            pass.at("DATE-INSRV").set(pass.at("TEMP-DATE"));
            pass.set("DATE-FILLER-1", "-");
            pass.set("DATE-FILLER-2", "-");
            LocalDateTime now = LocalDateTime.now(clock);
            revcData.set("SYSTEM-TIME", Egl.formattedTime(now));
            pass.set("DATE-INSRV-SYSTEM", new BigDecimal(now.format(DateTimeFormatter.ofPattern("yyyyMMdd"))));
            pass.at("DATE-INSRV-SYS-YY-X").set(pass.at("DATE-INSRV-SYS-YY"));
            pass.at("DATE-INSRV-SYS-MM-X").set(pass.at("DATE-INSRV-SYS-MM"));
            pass.at("DATE-INSRV-SYS-DD-X").set(pass.at("DATE-INSRV-SYS-DD"));
            pass.set("FIELD-1", "-");
            pass.set("FIELD-2", "-");
        }
    }

    // ---- listing the consist -----------------------------------------------------------------------------------------

    /** VHCC01IS-TEXT: a consist typed runs VALID-CON (RUN-VALID-CON) and clears the consist message */
    private void text() {
        trig.set("CLEAR-SW", "N");
        trig.set("RETURN-SW", "N");
        if (!Mem.eq(iw.at("CON-NO"), " ")) {
            trig.set("RUN-VALID-CON", "Y");
            conMsg.clear();
        }
    }

    /** VHCC01IS-VALID-CON: VHCC011, the consist and its cars listed when it is in service (SRV / CAR) */
    private void validCon() {
        if (Mem.eq(trig.at("RETURN-SW"), "Y")) return;
        if (!numeric(iw.at("CON-NO"))) {
            conError("CON-NOT-SPACE");
            return;
        }
        if (!(Mem.compare(iw.at("CON-NO-X"), 99) > 0 && Mem.compare(iw.at("CON-NO-X"), 1000) < 0)) {
            conError("CON-OUT-RANGE");
            return;
        }
        cc11Crit.at("CON-NO").set(iw.at("CON-NO"));
        calls.call("VHCC011", cc11Crit, cc11Data);
        if (calls.done() && Mem.eq(cc11Crit.at("NO-RECORD-FOUND"), "N")) {
            iw.at("DASH-NO").set(cc11Data.at("DASH-NO"));
            iw.at("ORGIN-LOC").set(cc11Data.at("ORGIN-LOC"));
            if (Mem.eq(cc11Data.at("CON-STAT"), "SRV") || Mem.eq(cc11Data.at("CON-STAT"), "CAR")) {
                trig.set("CON-ENB", "Y");
                moveCar();
                enaCar();
            } else {
                if (Mem.eq(cc11Data.at("CON-STAT"), "CON")) {
                    trig.set("CON-STAT-CON", "Y");
                    trig.set("CON-STAT-ERR", "Y");
                    trig.set("CON-DIS", "Y");
                    clrCon();
                }
                if (Mem.eq(cc11Data.at("CON-STAT"), "OUT")) {
                    trig.set("CON-STAT-OUT", "Y");
                    trig.set("CON-STAT-ERR", "Y");
                    trig.set("CON-DIS", "Y");
                    clrCon();
                }
            }
        } else if (calls.done() && Mem.eq(cc11Crit.at("NO-RECORD-FOUND"), "Y")) {
            iw.set("DASH-NO-X", " ");
            iw.set("DASH-NO", 0);
            conError("CON-NOT-EXIST");
        }
    }

    /** a consist error trigger, Update disabled, the listed cars cleared */
    private void conError(String trigger) {
        trig.set(trigger, "Y");
        trig.set("CON-DIS", "Y");
        clrCon();
    }

    /** VHCC01IS-MOVE-CAR: VHCC011's rows into the car boxes by their CAR-ORDER (1..10), then the in-service date and time */
    private void moveCar() {
        pass.set("COUNTERX", 1);
        int turns = 0;
        while (Mem.compare(pass.at("COUNTERX"), calls.programs.rowCount()) <= 0) {
            if (++turns > ENDLESS) throw endless();
            int c = pass.at("COUNTERX").num().intValue();
            BigDecimal order = cc11Data.num("CAR-ORDER", c);
            for (int k = 1; k <= 10; k++) {
                if (order.compareTo(BigDecimal.valueOf(k)) != 0) continue;
                iw.at("CAR-NO-" + k + "-MARIS").set(cc11Data.at("CAR-NO", c));
                iw.at("CAR-TYPE-" + k + "-NEW").set(cc11Data.at("CAR-TYPE", c));
                iw.at("CURR-LOC-" + k + "-NEW").set(cc11Data.at("CURR-LOC", c));
                iw.at("WHERE-IS-CAR-" + k + "-NEW").set(cc11Data.at("WHERE-IS-CAR", c));
                iw.at("CAR-NO-" + k + "-ORIENT").set(cc11Data.at("VAGen_ORIENTATION", c));
                break;
            }
            pass.set("COUNTERX", pass.num("COUNTERX").add(ONE));
        }
        iw.at("DASH-NO").set(cc11Data.at("DASH-NO", 1));
        iw.at("TIME-INSRV").set(cc11Data.at("TIME-INSRV", 1));
        iw.at("DATE-INSRV").set(cc11Data.at("DATE-INSRV", 1));
        iw.at("DATE-INSRV-X-YY").set(iw.at("DATE-INSRV-YY"));
        iw.at("DATE-INSRV-X-MM").set(iw.at("DATE-INSRV-MM"));
        iw.at("DATE-INSRV-X-DD").set(iw.at("DATE-INSRV-DD"));
        iw.set("DATE-INSRV-X-1", "-");
        iw.set("DATE-INSRV-X-2", "-");
    }

    /** VHCC01IS-ENA-CAR: the ten new-car boxes enabled */
    private void enaCar() {
        for (int k = 1; k <= 10; k++) trig.set("CAR-NO-" + k + "-ENABLE", "Y");
    }

    /** VHCC01IS-CLR-CON: the listed cars, date and time cleared */
    private void clrCon() {
        for (int k = 1; k <= 10; k++) iw.set("CAR-NO-" + k + "-MARIS", " ");
        iw.set("DATE-INSRV-X", " ");
        iw.set("TIME-INSRV", " ");
    }

    // ---- Update --------------------------------------------------------------------------------------------------------

    /** VHCC01IS-VALID-COX: the consist re-read (VHCC016), the new cars checked, the consist changed (VHCC013 / VHCC014) */
    private void validCox() {
        clearMsg();
        trig.set("RE-VALID-SW-CON", " ");
        trig.set("RE-VALID-SW-CAR", " ");
        trig.set("CON-ERROR", "N");
        trig.set("CAR-ERROR", "N");
        if (Mem.eq(iw.at("CON-NO"), " ")) {
            conMsg.set("CON-MSG-1", "PLEASE ENTER CON NO");
            trig.set("CON-ERROR", "Y");
            trig.set("CON-ERROR-X", "Y");
            return;
        }
        if (!numeric(iw.at("CON-NO")) || !(Mem.compare(iw.at("CON-NO-X"), 99) > 0 && Mem.compare(iw.at("CON-NO-X"), 1000) < 0)) return;
        cc16Crit.at("CON-NO").set(iw.at("CON-NO"));
        cc16Crit.at("DASH-NO").set(cc11Data.at("DASH-NO", 1));
        cc16Crit.at("DATE-INSRV-REV").set(cc11Data.at("DATE-INSRV-REV", 1));
        cc16Crit.at("DATE-INSRV").set(cc11Data.at("DATE-INSRV", 1));
        cc16Crit.at("TIME-INSRV").set(cc11Data.at("TIME-INSRV", 1));
        calls.call("VHCC016", cc16Crit, cc16Data);
        if (!(calls.done() && Mem.eq(cc16Crit.at("NO-RECORD-FOUND"), "N"))) {
            trig.set("RE-VALID-ERROR", "Y");
            return;
        }
        if (Mem.eq(cc16Data.at("CON-STAT"), "SWP")) {
            trig.set("RE-VALID-ERROR", "Y");
            trig.set("RE-VALID-SW-CON", "Y");
            return;
        }
        if (!(Mem.eq(cc16Data.at("CON-STAT"), "SRV") || Mem.eq(cc16Data.at("CON-STAT"), "CAR"))) {
            trig.set("CON-STAT-ERR", "Y");
            trig.set("CON-ERROR", "Y");
            return;
        }
        validCar();
        if (!(Mem.eq(trig.at("CON-ERROR"), "N") && Mem.eq(trig.at("CAR-ERROR"), "N"))) return;
        updCon();
        trig.set("RE-VALID-SW", "N");
        reValid();
        if (Mem.eq(trig.at("RE-VALID-SW"), "Y")) {
            trig.set("RE-VALID-ERROR", "Y");
            return;
        }
        calls.call("VHCC013", cc13Crit, cc13Data, cc13Data1);
        if (calls.done()) {
            trig.set("COMPLETE-CC", "Y");
            if (!Mem.eq(cc11Data.at("DATE-INSRV-ICS", 1), " ")) {
                cc16Crit.at("CON-NO").set(iw.at("CON-NO"));                  // (sic: VHCC014_CRIT.CON-NO stays blank)
                cc14Crit.at("DASH-NO").set(cc11Data.at("DASH-NO", 1));
                cc14Crit.at("DATE-INSRV-REV").set(cc11Data.at("DATE-INSRV-REV", 1));
                cc14Crit.at("DATE-INSRV").set(cc11Data.at("DATE-INSRV", 1));
                cc14Crit.at("TIME-INSRV").set(cc11Data.at("TIME-INSRV", 1));
                cc14Crit.at("DATE-INSRV-ICS").set(cc11Data.at("DATE-INSRV-ICS", 1));
                calls.call("VHCC014", cc14Crit, cc14Data);
            }
            clearXX();
        }
    }

    /** VHCC01IS-CLEAR-MSG: the messages, the cars' error and state boxes cleared */
    private void clearMsg() {
        conMsg.set("CON-MSG-1", " ");
        carMsg.set("CAR-MSG-1", " ");
        ws.clear();
        ws.set("MSG-BYTE-COUNT-X", 0);
        ws.set("MSG-BYTE-COUNT", 0);
        for (int k = 1; k <= 10; k++) iw.set("CON-NO-ERROR-" + k, " ");
        for (int k = 1; k <= 10; k++) iw.set("CAR-" + k + "-CURR-LOC", " ");
    }

    /** VHCC01IS-VALID-CAR: the new consist's size (its last new car), VHMT014 for the new cars, each car checked */
    private void validCar() {
        for (int k = 2; k <= 10; k++) trig.set("LAST-CAR-" + k, " ");
        trig.set("CAR-ERROR", "N");
        boolean none = true;
        for (int k = 1; k <= 10; k++) none &= blank(k);
        if (none) {
            conMsg.set("CON-MSG-1", "MUST ENTER NEW CAR DATA");
            trig.set("CAR-ERROR-X", "Y");
            trig.set("CAR-ERROR", "Y");
            return;
        }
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
        return Mem.eq(iw.at("CAR-NO-" + car + "-NEW"), " ");
    }

    /** VHCC01IS-CAR-TYPE: VHMT014 for the new cars up to the last; its row count kept in VAGen_COUNT */
    private void carType() {
        for (int n = 2; n <= 10; n++) {
            if (!Mem.eq(trig.at("LAST-CAR-" + n), "Y")) continue;
            if (n <= 3) mt14Crit.set("LAST-CAR", String.format("%02d", n));      // 2 and 3 set LAST-CAR first
            for (int k = 1; k <= n; k++) mt14Crit.at("CAR-NO-" + k).set(iw.at("CAR-NO-" + k + "-NEW"));
            if (n > 3) mt14Crit.set("LAST-CAR", String.format("%02d", n));
        }
        calls.call("VHMT014", mt14Crit, mt14Data);
        if (calls.done()) pass.set("VAGen_COUNT", calls.programs.rowCount());
    }

    /** VHCC01IS-VALID-CR1: the first new car (A2 / C1 / C2 / D1 / L1, the cab cars with ATO) */
    private void validCr1() {
        pass.set("CAR-NOT-EXIST", "N");
        cc13Crit.set("ORIENTATION-1", " ");
        if (!numeric(iw.at("CAR-NO-1-NEW"))) {
            trig.set("NONUMERIC-CAR1", "Y");
            trig.set("CAR-ERROR", "Y");
            return;
        }
        pass.at("CAR-NO").set(iw.at("CAR-NO-1-NEW"));
        validTyp();
        cc13Crit.at("ORIENTATION-1").set(pass.at("VAGen_ORIENTATION"));
        pass.at("CURR-LOC-SAVE").set(iw.at("ORGIN-LOC"));
        iw.at("CON-NO-ERROR-1").set(pass.at("CURR-LOC"));
        iw.at("CAR-1-CURR-LOC").set(pass.at("VEH-STAT"));
        if (Mem.eq(pass.at("CAR-NOT-EXIST"), "Y")) {
            trig.set("CAR1-NO-EXIST", "Y");
            trig.set("CAR-ERROR", "Y");
        } else if (!typeIn("A2", "C1", "C2", "D1", "L1") || typeIn("C1", "C2", "D1", "L1") && !Mem.eq(pass.at("ATO-PRESENT-IND"), "Y")) {
            trig.set("TYPE-ERROR-CAR1", "Y");
            trig.set("CAR-ERROR", "Y");
        } else {
            carState(1);
        }
    }

    /**
     * VHCC01IS-VALID-CR2..9 / -CRX: new car {@code k} (2..10): numeric, not a car before it, then its type: the last car
     * a cab car (A1 / A2 / C1 / C2 / D1 / L1, C1 / C2 / D1 / L1 with ATO), a middle one B1 / B2 / C1 / C2 / D1 / E1 / K1 /
     * K2 / L1 / M1
     */
    private void validCr(int k) {
        pass.set("CAR-NOT-EXIST", "N");
        cc13Crit.set("ORIENTATION-" + k, " ");
        boolean last = Mem.eq(trig.at("LAST-CAR-" + k), "Y");
        if (!numeric(iw.at("CAR-NO-" + k + "-NEW"))) {
            trig.set("NONUMERIC-CAR" + k, "Y");
            trig.set("CAR-ERROR", "Y");
            return;
        }
        boolean dup = false;
        for (int j = 1; j < k; j++) dup |= Mem.eq(iw.at("CAR-NO-" + k + "-NEW"), iw.at("CAR-NO-" + j + "-NEW"));
        if (dup) {
            trig.set(!last && k == 10 ? "DUPL-CAR7" : "DUPL-CAR" + k, "Y");        // (sic) CRX's middle-car branch, never reached
            trig.set("CAR-ERROR", "Y");
            return;
        }
        pass.at("CAR-NO").set(iw.at("CAR-NO-" + k + "-NEW"));
        validTyp();
        cc13Crit.at("ORIENTATION-" + k).set(pass.at("VAGen_ORIENTATION"));
        iw.at("CON-NO-ERROR-" + k).set(pass.at("CURR-LOC"));
        iw.at("CAR-" + k + "-CURR-LOC").set(pass.at("VEH-STAT"));
        if (Mem.eq(pass.at("CAR-NOT-EXIST"), "Y")) {
            trig.set("CAR" + k + "-NO-EXIST", "Y");
            trig.set("CAR-ERROR", "Y");
        } else if (last ? !typeIn("A1", "A2", "C1", "C2", "D1", "L1") || typeIn("C1", "C2", "D1", "L1") && !Mem.eq(pass.at("ATO-PRESENT-IND"), "Y")
                : !typeIn("B1", "B2", "C1", "C2", "D1", "E1", "K1", "K2", "L1", "M1")) {
            trig.set(!last && k == 5 ? "TYPE-ERROR-CAR1" : "TYPE-ERROR-CAR" + k, "Y");   // (sic) a middle car 5: car 1's error
            trig.set("CAR-ERROR", "Y");
        } else {
            carState(k);
        }
    }

    private boolean typeIn(String... types) {
        for (String t : types) if (Mem.eq(pass.at("CAR-TYPE"), t)) return true;
        return false;
    }

    /** the end of VALID-CRk: the car in another consist, in a train incident, or not serviceable */
    private void carState(int k) {
        pass.at("CAR-NO-NEW").set(iw.at("CAR-NO-" + k + "-NEW"));
        chkSame();
        boolean other = Mem.eq(trig.at("SAME-OLD-CAR"), "N");
        if (Mem.eq(pass.at("WHERE-IS-CAR"), "CON") && other) {
            trig.set("CAR" + k + "-IN-SERV", "Y");
            trig.set("CAR-ERROR", "Y");
            pass.set("CON-FILLER", "-");
            iw.at("CON-NO-ERROR-" + k).set(pass.at("CON-PASSVALUE"));
        } else if (Mem.eq(pass.at("TRAIN-INCD-IND"), "Y")) {
            trig.set("CAR" + k + "-NO-GO-TI", "Y");
            trig.set("CAR-ERROR", "Y");
            iw.set("CAR-" + k + "-CURR-LOC", Mem.eq(pass.at("VEH-STAT"), "NO GO") ? "NO TI" : "GO TI");
        } else if (!Mem.eq(pass.at("VEH-STAT"), "GO") && !Mem.eq(pass.at("VEH-STAT"), "USABLE") && !Mem.eq(pass.at("VEH-STAT"), "ERROR") && other) {
            trig.set("CAR" + k + "-NO-GO", "Y");
            trig.set("CAR-ERROR", "Y");
        }
    }

    /** VHCC01IS-VALID-TYP: the car (PASSVALUE.CAR-NO) looked up in VHMT014's rows; CAR-NOT-EXIST when it is not there */
    private void validTyp() {
        if (Mem.compare(iw.at("CON-CAR-SIZE"), pass.at("VAGen_COUNT")) > 0) pass.at("VAGen_COUNT").set(iw.at("CON-CAR-SIZE"));
        trig.set("COUNTER", 1);
        trig.set("NO-MORE-SW", "N");
        if (Mem.compare(pass.at("VAGen_COUNT"), 0) > 0) {
            int turns = 0;
            while (Mem.compare(trig.at("COUNTER"), pass.at("VAGen_COUNT")) <= 0) {
                if (++turns > ENDLESS) throw endless();
                int c = trig.at("COUNTER").num().intValue();
                if (Mem.eq(pass.at("CAR-NO"), mt14Data.at("CAR-NO", c))) {
                    for (String f : new String[]{"CAR-TYPE", "VEH-STAT", "WHERE-IS-CAR", "CURR-LOC", "SOFT_VER", "ATO-PRESENT-IND", "TRAIN-INCD-IND",
                            "CON-NO", "DASH-NO", "VAGen_ORIENTATION"}) {
                        pass.at(f).set(mt14Data.at(f, c));
                    }
                    trig.set("COUNTER", trig.num("COUNTER").add(ONE));
                    trig.set("NO-MORE-SW", "Y");
                } else {
                    trig.set("COUNTER", trig.num("COUNTER").add(ONE));
                }
            }
        } else {
            trig.set("NO-MORE-SW", "Y");
        }
        if (Mem.eq(trig.at("NO-MORE-SW"), "N")) pass.set("CAR-NOT-EXIST", "Y");
    }

    /** VHCC01IS-CHK-SAME: SAME-OLD-CAR "Y" when the new car is one of the consist's cars (VHCC011) */
    private void chkSame() {
        trig.set("SAME-OLD-CAR", "N");
        pass.set("SAME-OLD-COUNT", 1);
        int turns = 0;
        while (Mem.compare(pass.at("SAME-OLD-COUNT"), cc11Data.at("CON-SIZE", 1)) <= 0) {
            if (++turns > ENDLESS) throw endless();
            if (Mem.eq(pass.at("CAR-NO-NEW"), cc11Data.at("CAR-NO", pass.at("SAME-OLD-COUNT").num().intValue()))) trig.set("SAME-OLD-CAR", "Y");
            pass.set("SAME-OLD-COUNT", pass.num("SAME-OLD-COUNT").add(ONE));
        }
    }

    /** VHCC01IS-UPD-CON: VHCC013_CRIT from the consist as listed and the new cars */
    private void updCon() {
        cc13Crit.at("DASH-NO").set(cc11Data.at("DASH-NO", 1));
        cc13Crit.at("CON-NO").set(iw.at("CON-NO"));
        cc13Crit.at("DATE-INSRV-REV").set(cc11Data.at("DATE-INSRV-REV", 1));
        cc13Crit.at("TIME-INSRV").set(cc11Data.at("TIME-INSRV", 1));
        cc13Crit.at("DATE-INSRV").set(cc11Data.at("DATE-INSRV", 1));
        cc13Crit.at("CON-NO").set(iw.at("CON-NO"));
        cc13Crit.at("CON-SIZE-OLD").set(cc11Data.at("CON-SIZE", 1));
        cc13Crit.at("CURR-LOC-OLD").set(cc11Data.at("ORGIN-LOC", 1));
        currLoc();
        for (int n = 2; n <= 10; n++) {
            if (Mem.eq(trig.at("LAST-CAR-" + n), "Y")) {
                cc13Crit.set("CON-SIZE", n);
                break;
            }
        }
        for (int k = 1; k <= 10; k++) cc13Crit.at("CON-CAR-NO-" + k).set(iw.at("CAR-NO-" + k + "-NEW"));
        for (int k = 1; k <= 10; k++) cc13Crit.at("CON-CAR-NO-" + k + "-MARIS").set(iw.at("CAR-NO-" + k + "-MARIS"));
        for (int k = 1; k <= 10; k++) cc13Crit.at("VEH-STAT-PREV-" + k).set(cc11Data.at("VEH-STAT", k));
        for (int k = 1; k <= 10; k++) cc13Crit.at("VEH-STAT-NEW-" + k).set(cc16Data.at("VEH-STAT", k));
        cc13Crit.at("TERM-LAST-UPD").set(a01.at("TERM-ID"));
        cc13Crit.at("USER-GROUP").set(a01.at("USER-GROUP"));
    }

    /** VHCC01IS-CURR-LOC: WHERE-IS-CAR-OLD "YRD" when the consist's origin is one of the four yards */
    private void currLoc() {
        trig.set("WHERE-SW", "N");
        yard.set("YARD-LOC-COUNT", 4);
        yard.set("YARD-COUNTER", 1);
        while (Mem.compare(yard.at("YARD-COUNTER"), yard.at("YARD-LOC-COUNT")) <= 0) {
            if (Mem.eq(cc11Data.at("ORGIN-LOC", 1), yard.at("YARD-LOC", yard.at("YARD-COUNTER").num().intValue()))) {
                cc13Crit.set("WHERE-IS-CAR-OLD", "YRD");
            }
            yard.set("YARD-COUNTER", yard.num("YARD-COUNTER").add(ONE));
        }
    }

    /** VHCC01IS-RE-VALID: VHCC015 re-reads the consist; RE-VALID-SW(-CAR) when its 20 rows are not VHCC011's */
    private void reValid() {
        cc15Crit.at("CON-NO").set(cc11Crit.at("CON-NO"));
        calls.call("VHCC015", cc15Crit, cc15Data);
        if (!calls.done()) {
            trig.set("RE-VALID-SW", "Y");
            trig.set("RE-VALID-SW-CAR", "Y");
            return;
        }
        trig.set("RE-VALID-CNT", 1);
        while (Mem.compare(trig.at("RE-VALID-CNT"), 20) <= 0) {
            int i = trig.at("RE-VALID-CNT").num().intValue();
            boolean same = true;
            for (String f : new String[]{"CON-SIZE", "CAR-NO", "CAR-ORDER", "WHERE-IS-CAR"}) same &= Mem.eq(cc15Data.at(f, i), cc11Data.at(f, i));
            if (!same) {
                trig.set("RE-VALID-SW", "Y");
                trig.set("RE-VALID-SW-CAR", "Y");
                return;
            }
            trig.set("RE-VALID-CNT", trig.num("RE-VALID-CNT").add(ONE));
        }
    }

    // ---- the consist messages ------------------------------------------------------------------------------------------

    /** VHCC01IS-CON-MSG: the consist message for each consist trigger set (each trigger put back to blank) */
    private void conMsg() {
        if (yes("CON-STAT-ERR")) {
            conMsg.set("CON-MSG-1", "CONSIST INVALID");
            trig.set("CON-STAT-ERR", " ");
            consistInMessage();
            if (yes("CON-STAT-CON")) {
                trig.set("CON-STAT-CON", " ");
                conMsg.set("CON-MSG-1-XX", "-CONSIST HAS TRAIN INCIDENT");
            } else if (yes("CON-STAT-OUT")) {
                trig.set("CON-STAT-OUT", " ");
                conMsg.set("CON-MSG-1-XX", "-CONSIST NOT IN SERVICE");
            } else {
                conMsg.set("CON-MSG-1-XX", "CONSIST STATUS ERROR");
            }
        }
        if (yes("CON-OUT-RANGE")) {
            conMsg.set("CON-MSG-1", "CONSIST NUMBER SHOULD BETWEEN 100 - 999");
            trig.set("CON-OUT-RANGE", " ");
            consistInMessage();
            conMsg.set("CON-MSG-1-XX", "-CONSIST MUST BE > 99");
        }
        if (yes("CON-NOT-EXIST")) {
            conMsg.set("CON-MSG-1", "CONSIST NUMBER SHOULD BETWEEN 100 - 999");
            trig.set("CON-NOT-EXIST", " ");
            consistInMessage();
            conMsg.set("CON-MSG-1-XX", "-CONSIST NOT IN SERVICE");
        }
        if (yes("CON-NOT-SPACE")) {
            conMsg.set("CON-MSG-1", "CONSIST NUMBER CANNOT BE BLANK");
            trig.set("CON-NOT-SPACE", " ");
        }
        if (yes("COMPLETE-CC")) {
            conMsg.set("CON-MSG-1", "CHANGE CONSIST COMPLETED");
            trig.set("COMPLETE-CC", " ");
        }
        if (yes("RE-VALID-ERROR") && yes("RE-VALID-SW-CON")) {
            trig.set("RE-VALID-ERROR", " ");
            trig.set("RE-VALID-SW-CON", " ");
            reValidMessage("sted changes not made,  Con Status = SWP, Please try again", "CONSIST CHANGE CONFIGURATION PROBLEM, CON STATUS = SWP");
        }
        if (yes("RE-VALID-ERROR") && yes("RE-VALID-SW-CAR")) {
            trig.set("RE-VALID-ERROR", " ");
            trig.set("RE-VALID-SW-CAR", " ");
            reValidMessage("sted changes not made,  Car size, car order has been changed, Please try again",
                    "CONSIST CHANGE CONFIGURATION PROBLEM, CAR SIZE, CAR ORDER NOT SAME");
        }
    }

    private boolean yes(String trigger) {
        return Mem.eq(trig.at(trigger), "Y");
    }

    /** the consist number at the start of the consist message */
    private void consistInMessage() {
        conMsg.at("CON-MESSAGE").set(iw.at("CON-NO"));
        conMsg.at("CON-MSG-1-X").set(conMsg.at("CON-MESSAGE"));
    }

    /** "configuration changed" in the consist message, and logged (VHCC01IS-LOG: VHCC017) */
    private void reValidMessage(String rest, String log) {
        conMsg.set("CON-MSG-3-X", "Consist configuration have changed reque");
        conMsg.set("CON-MSG-3-XX", rest);
        conMsg.at("CON-MSG-1").set(conMsg.at("CON-MSG-3"));
        cc17Data.set("LOG-MSG", log);
        cc17Data.at("CON-NO").set(iw.at("CON-NO"));
        cc17Data.at("DATE-INSRV-REV").set(cc11Data.at("DATE-INSRV-REV", 1));
        cc17Data.at("DATE-INSRV").set(cc11Data.at("DATE-INSRV", 1));
        calls.call("VHCC017", cc17Data);
    }

    // ---- the car messages ----------------------------------------------------------------------------------------------

    /** VHCC01IS-CAR-MSG: a message appended to the message box for each car trigger set (each put back to blank) */
    private void carMsg() {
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
            ws.set("MSG-LAST-BYTE", 34);
            chars(1, "CONSIST MUST HAVE AT LEAST 2 CARS");
            msgRt();
        }
        for (int k = 1; k <= 10; k++) {
            if (!yes("TYPE-ERROR-CAR" + k)) continue;
            carInMessage(k, " TYPE INVALID", "TYPE-ERROR-CAR" + k);
            chars(14, k == 1 || yes("LAST-CAR-" + k) ? "End" : "Mid");
            ws.set("MSG-LAST-BYTE", 20);                                          // VHCC01IS-TYPE-INV
            chars(5, "-Invalid ");
            chars(17, " Car");
            msgRt();
        }
        if (anyCar("-LOC-ERR") || anyCar("-IN-SERV")) {
            carMsg.set("CAR-MSG-1-1", "CAR ");
            carMsg.set("CAR-MSG-2-1", " LOC SHOULD SAME AS LEAD CAR");
            carMsg.at("CAR-NO-MSG").set(iw.at("CAR-NO-1-NEW"));
            resetCars("-LOC-ERR");
            resetCars("-IN-SERV");
            carMsg.at("CAR-NO-MSG-X").set(carMsg.at("CAR-NO-MSG"));
            nextMessage();
            ws.set("MSG-LAST-BYTE", 12);                                          // VHCC01IS-LOC-INV
            chars(1, "Loc Not Same");
            msgRt();
        }
        if (anyCar("-NO-GO") || anyCar("-NO-GO-TI")) {
            carMsg.set("CAR-MSG-1-1", "CAR ");
            carMsg.set("CAR-MSG-2-1", " NOT SERVICABLE - TI");
            carMsg.at("CAR-NO-MSG").set(iw.at("CAR-NO-1-NEW"));
            resetCars("-NO-GO");
            resetCars("-NO-GO-TI");
            carMsg.at("CAR-NO-MSG-X").set(carMsg.at("CAR-NO-MSG"));
            nextMessage();
            ws.set("MSG-LAST-BYTE", 22);                                          // VHCC01IS-NOGO
            chars(1, "Car(S) Not Serviceable");
            msgRt();
        }
        for (int k = 2; k <= 10; k++) {
            if (!yes("DUPL-CAR" + k)) continue;
            carInMessage(k, " CANNOT BE DUPLICATE", "DUPL-CAR" + k);
            ws.set("MSG-LAST-BYTE", 18);                                          // VHCC01IS-DUP-CAR
            chars(5, "-Duplicate ");
            chars(16, "C");
            chars(17, "ar");
            msgRt();
        }
        for (int k = 1; k <= 10; k++) {
            if (!yes("NONUMERIC-CAR" + k)) continue;
            carMsg.set("CAR-MSG-1", "CAR NO " + k + (k == 1 ? " SHOULE" : " SHOULD") + " BE NUMERIC");
            trig.set("NONUMERIC-CAR" + k, " ");
            carMsg.at("CAR-NO-MSG").set(iw.at("CAR-NO-" + k + "-NEW"));
            carMsg.at("CAR-NO-MSG-X").set(carMsg.at("CAR-NO-MSG"));
            nextMessage();
            chars(5, String.valueOf(k));
            ws.set("MSG-LAST-BYTE", 22);                                          // VHCC01IS-NUM-ERR
            chars(1, "Car ");
            chars(6, "  Must Be Numeric");
            msgRt();
        }
        for (int k = 1; k <= 10; k++) {
            if (!yes("CAR" + k + "-NO-EXIST")) continue;
            carInMessage(k, " NOT EXIST", "CAR" + k + "-NO-EXIST");
            ws.set("MSG-LAST-BYTE", 16);                                          // VHCC01IS-NOT-EXIST
            chars(5, "-Invalid Car");
            msgRt();
        }
    }

    /** the start of a car's message: "CAR nnnn ..." in CAR-MSG, its trigger put back, the car number in MESSAGES-X 1..4 */
    private void carInMessage(int k, String what, String trigger) {
        carMsg.set("CAR-MSG-1-1", "CAR ");
        carMsg.set("CAR-MSG-2-1", what);
        carMsg.at("CAR-NO-MSG").set(iw.at("CAR-NO-" + k + "-NEW"));
        trig.set(trigger, " ");
        carMsg.at("CAR-NO-MSG-X").set(carMsg.at("CAR-NO-MSG"));
        nextMessage();
        for (int i = 1; i <= 4; i++) ws.at("MESSAGES-X", i).set(carMsg.at("CAR-NO-MSG-XX", i));
    }

    private boolean anyCar(String suffix) {
        for (int k = 1; k <= 10; k++) if (yes("CAR" + k + suffix)) return true;
        return false;
    }

    private void resetCars(String suffix) {
        for (int k = 1; k <= 10; k++) if (yes("CAR" + k + suffix)) trig.set("CAR" + k + suffix, " ");
    }

    private void nextMessage() {
        ws.set("MSG-NO", ws.num("MSG-NO").add(ONE));
    }

    /** MESSAGES-X[from], [from + 1], ... = the characters of {@code s}, one by one */
    private void chars(int from, String s) {
        for (int i = 0; i < s.length(); i++) ws.set("MESSAGES-X", String.valueOf(s.charAt(i)), from + i);
    }

    /** VHCC01IS-MSG-RT: MESSAGES-X 1..MSG-LAST-BYTE appended to MESSAGES-PRINT (two blanks after a message before it) */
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
