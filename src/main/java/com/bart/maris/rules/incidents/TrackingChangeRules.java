package com.bart.maris.rules.incidents;

import static com.bart.maris.rules.incidents.Fields.chars;
import static com.bart.maris.rules.incidents.Fields.eq;
import static com.bart.maris.rules.incidents.Fields.num;
import static com.bart.maris.rules.incidents.Fields.raw;
import static com.bart.maris.rules.incidents.Fields.readZoned;
import static com.bart.maris.rules.incidents.Fields.zoned;

import com.bart.maris.rules.Backend;
import com.bart.maris.rules.Egl;
import com.bart.maris.rules.Programs;
import com.bart.maris.rules.Rec;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Vehicle tracking change incident (old VHCI02I): one opened screen. A car's incidents are listed for one of seven
 * actions (1 car status GO / PM / USABLE / NO GO, 2 defer, 3 delete, 4 error NO GO, 5 undelete, 6 force close, 7 move to
 * another car), the user marks the incidents to change, and Change applies the action.
 *
 * <p>Translated from the screen's statement groups. This class holds the screen's records and the groups every action
 * shares: VHCI01IS-INIT, VHCI02IS-YRD-TRK, XXA0IS-CHECK_EXT, VHCI01IS-CAR-STAT, VHCI02IS-CLR-LIST, VHCI01IS-CHK-PM,
 * VHCI01IS-LIST, VHCI02IS-PSEUDO, VHCI01IS-CICS-MSG, VHCI02IS-STAT, VHCI02IS-UPD-TRK, VHCI01IS-SHOP-STAT,
 * VHCI01IS-ERR-MSG and VHCI01IS-CLR-AFTDB. The lists of the actions are in {@link IncidentLists}, the checks Change makes
 * first in {@link ChangeChecks}, and the changes themselves in {@link CarStatusChanges} (action 1),
 * {@link IncidentChanges} (actions 2 to 6) and {@link IncidentMove} (action 7).
 *
 * <p>The working record VHCI01IW is kept field by field; a text field holds exactly as many characters as the old field,
 * so its groups (DATE-STAT-CHG with its NUM month, day and year, FINAL-ERROR-MESSAGE, DISP-ERR-MSG ...) are the
 * concatenation of their parts. The records the programs take are {@link Rec}s named like the programs' parameters.
 * Flags of the old VHCI01IW-TRIGGER that only moved the focus or enabled a widget are left out; the ones the screen
 * reads back (ENABLE-CHANGE / DISABLE-CHANGE, the ACTION-* flags, ERROR-MSG, ERROR-IND and the INVALID-* flags) are kept.
 *
 * <p>Kept as the old screen did them, though they look like slips:
 * <ul>
 *   <li>VHCI01A's rows (46 characters) are moved whole into VHCI01IW-STORE-MI's and VHCI01IW-TEMP-MI's rows (48): the
 *       two characters left over are blanks, so WORST-CASE-RANK (SMALLINT) of a moved row is 0x2020 = 8224;</li>
 *   <li>the month table XDATECON-GREG2JUL uses is loaded only after VHCI02G answered with one row: otherwise every month
 *       counts as day 0 of the year;</li>
 *   <li>VHCI01IS-ERR-MSG puts together STORE-ERR-MSG 1 to 4 only up to the first blank one, so "Open Incidents remain"
 *       (4) shows only when the car's status changed (3);</li>
 *   <li>VHCI02IS-PSEUDO's "EXT CALL ERROR" names VHCI02I / VHCI02B, the names VHCI02IS-YRD-TRK left in XXEXT_CALL;</li>
 *   <li>a program call that does not go through leaves every record as it was (XDCONTROL included): the checks after it
 *       read what the previous call left.</li>
 * </ul>
 * The others are noted on the groups.
 */
public final class TrackingChangeRules {
    static final int D_ROWS = 390, A_ROWS = 350, TEMP_ROWS = 350, STORE_ROWS = 390;
    /** loops of the old groups that never end (a count of 999 wraps the NUM(3) index to 0) stop here */
    static final long MAX_STEPS = 1_000_000;
    private static final DateTimeFormatter JULIAN = DateTimeFormatter.ofPattern("yyyyDDD");

    final Programs programs;
    private final Supplier<LocalDateTime> clock;
    /** programs not called while a list the user already saw is rebuilt (they write) */
    private Set<String> replaying = Set.of();

    // ---- VHCI01IW, the working record ------------------------------------------------------------------------------
    long actionOpt, carNoNum;
    String carNo = blank(4), conNo = blank(3);
    /** DATE-STAT-CHG: MON (NUM 2), "-", DAY (NUM 2), "-", YEAR (NUM 4); a blank record holds the NUM parts' zeros */
    String dateStatChg = "00 00 0000";
    /** TIME-STAT-CHG: HR, ":", MIN, ":", SEC (NUM 2 each) */
    String timeStatChg = "00 00 00";
    /** DISP-TIME-STAT-CHG: HR and MIN (NUM 2 each), as typed */
    String dispTimeStatChg = "0000";
    String narr = blank(1000);
    long moveIncdsCount, carStatusCount, storeIncdsCount, ciCount, loopIndex, tempIndex, storeIndex;
    String colHeading = blank(30);
    /** ERROR-MESSAGE: ERROR-MSG-1 (28), -2 (4), -3 (16), -4 (8) */
    String errorMessage = blank(56);
    String invalidChange = blank(1);
    /** SCR-DISP-VEH-STAT: SCR-VEH-STAT (6), filler (3), SCR-VEH-STAT-DESC (30) */
    String scrDispVehStat = blank(39);
    String carError = blank(1);
    String systemDate = "00 00 0000", systemTime = "00 00 00";
    long julianDate1, julianDate2, julianDateDiff;
    String sameCarNo = blank(1), status = blank(6), storeStatus = blank(6), dispAreaMsg = blank(100), pmLoc = blank(4);
    String termLastUpd = blank(15), userGrp = blank(8);
    String finalErrorMessage = blank(150);
    long selectionIndex;
    String incdNo = blank(8);
    final String[] storeErrMsg = new String[5];
    long outerIndex, innerIndex, concatIndex;
    /** TEMP-STAT: TEMP-STAT-1 (6), TEMP-STAT-2 (2) */
    String tempStat = blank(8);
    long carCntX, totalIncd, incdIndex;
    String carInConX = blank(1);
    /** ERROR-CONF-MSG: CONF-MSG-1 (74), CONF-MSG-2 (20) */
    String errorConfMsg = blank(94);
    String pmTeam = blank(1);
    // VHCI01IW-TEMP-WS
    /** DISP-ERR-MSG: DISP-ERR-MSG-1 (25), -2 (8), -3 (31) */
    String dispErrMsg = blank(64);
    String pmTeamErr = blank(1);
    // VHCI01IW-SAVE
    String saveCarNo = blank(4);
    // VHCI01IW-TRIGGER (the flags read back), VHCI01IW-TRIGGER-X, VHCI02I-TRIGGER
    String enableChange = blank(1), disableChange = blank(1), errorMsg = blank(1), errorInd = blank(1);
    String invalidDate = blank(1), invalidTime = blank(1), invalidNarr = blank(1), invalidDateFuture = blank(1), invalidTimeFuture = blank(1),
            invalidDateOld = blank(1), invalidPmloc = blank(1);
    /** ACTION-CARSTATUS, ACTION-DF, ACTION-DI, ACTION-ERR, ACTION-UD, ACTION-FC, ACTION-MOVE, by action option (1..7) */
    final String[] actionTrigger = new String[8];
    String enableChangeLocation = blank(1);
    // XXMESSAGE, XXEXT_CALL_Level77Items
    String umsgcode = blank(20);
    final String[] umsgins = {blank(25), blank(25), blank(25)};
    long extUrc;
    String uapplnam = blank(7), uextnam = blank(8);
    // VHCI02IW-YRD-TRK and what VHYT03I / VHYT10I pass: nothing opens this screen with them, so they stay blank
    String yrdTrkCarNo = blank(4), yrdTrkYrd = blank(4), whichGui = blank(8);
    private final String passCarNo = blank(4), passYrd03 = blank(3), passYrd10 = blank(3);
    /** XDATECON-LOAD-TBL ran (the month table holds the days before each month) */
    boolean monthTableLoaded;
    /** VHCI01IW-STORE-MI: the listed rows' INCD-NO and CHANGE as the list showed them (only these two are read) */
    final String[] storeIncdNo = new String[STORE_ROWS], storeChange = new String[STORE_ROWS];

    // ---- the programs' records ---------------------------------------------------------------------------------------
    final Rec g02Crit = new Rec("VHCI02G_CRIT"), g02Data = new Rec("VHCI02G_DATA"), b02Crit = new Rec("VHCI02B_CRIT"), b02Data = new Rec("VHCI02B_DATA");
    final Rec inc6aCrit = new Rec("VHINC6A_CRIT"), inc6aData = new Rec("VHINC6A_DATA");
    final Rec bData = new Rec("VHCI01B_DATA"), dCrit = new Rec("VHCI01D_CRIT"), dData = new Rec("VHCI01D_DATA");
    final Rec aCrit = new Rec("VHCI01A_CRIT"), aData = new Rec("VHCI01A_DATA"), cCrit = new Rec("VHCI01C_CRIT");
    final Rec eCrit = new Rec("VHCI01E_CRIT"), eData = new Rec("VHCI01E_DATA"), fCrit = new Rec("VHCI01F_CRIT"), fData = new Rec("VHCI01F_DATA");
    final Rec d02Crit = new Rec("VHCI02D_CRIT"), d02Data = new Rec("VHCI02D_DATA");
    final Rec inxaCrit = new Rec("VHINXA_CRIT"), inxaData = new Rec("VHINXA_DATA"), inxbCrit = new Rec("VHINXB_CRIT"), inxbData = new Rec("VHINXB_DATA");
    final Rec inxdCrit = new Rec("VHINXD_CRIT"), inxdData = new Rec("VHINXD_DATA"), invbCrit = new Rec("VHINVB_CRIT"), invbData = new Rec("VHINVB_DATA");
    final Rec tempMi = new Rec("VHCI01IW-TEMP-MI");
    final Rec yCrit = new Rec("VHCIY_CRIT_X"), zCrit = new Rec("VHCIZ_CRIT_X"), qCrit = new Rec("VHCIQ_CRIT_X");
    final Rec xrevaCrit = new Rec("VHXREVA_CRIT"), xrevaData = new Rec("VHXREVA_DATA"), incdData = new Rec("VHINCD_DATA");
    final Rec afcCrit = new Rec("AFCXVLD_CRIT");

    private final IncidentLists lists = new IncidentLists(this);
    private final ChangeChecks checks = new ChangeChecks(this);

    /**
     * a screen opened by a user group on a terminal (what the screen kept in USER-GRP and TERM-LAST-UPD); {@code clock}
     * is VGVar's current date and time
     */
    public TrackingChangeRules(Backend backend, Supplier<LocalDateTime> clock, String group, String terminal) {
        this.programs = new Programs(backend);
        this.clock = clock;
        Arrays.fill(storeErrMsg, blank(75));
        Arrays.fill(actionTrigger, blank(1));
        Arrays.fill(storeIncdNo, blank(8));
        Arrays.fill(storeChange, blank(4));
        userGrp = chars(group, 8);
        termLastUpd = chars(terminal, 15);
    }

    static String blank(int len) {
        return " ".repeat(len);
    }

    // ---- the steps the screen's user takes ---------------------------------------------------------------------------

    /** VHCI01IS-INIT: the backend's date and time (VHCI02G), then the location right (VHCI02IS-YRD-TRK) */
    public void init() {
        call("VHCI02G", g02Crit, g02Data);
        if (programs.rowCount() == 1) {
            dateStatChg = raw(g02Crit, "currentDate", 10);
            timeStatChg = raw(g02Crit, "currentTime", 8);
        } else {
            messageFromControl();
            return;
        }
        dispTimeStatChg = zoned(num(readZoned(timeStatChg.substring(0, 2)), 2), 2) + zoned(num(readZoned(timeStatChg.substring(3, 5)), 2), 2);
        monthTableLoaded = true;                                                    // XDATECON-LOAD-TBL
        disableChange = "Y";
        dispAreaMsg = blank(100);
        carNo = blank(4);
        pmLoc = blank(4);
        narr = blank(1000);
        finalErrorMessage = blank(150);
        scrDispVehStat = blank(39);
        tempMi.set("storeNarr.narr", "");
        moveIncdsCount = 0;
        carStatusCount = 0;
        ciCount = 0;
        if (eq(whichGui, "VHYT10I")) {
            if (!eq(passCarNo, " ")) yrdTrkCarNo = chars(passCarNo, 4);
            yrdTrkYrd = chars(passYrd10, 4);
        } else if (eq(whichGui, "VHYT03I")) {
            if (!eq(passCarNo, " ")) yrdTrkCarNo = chars(passCarNo, 4);
            yrdTrkYrd = chars(passYrd03, 4);
        }
        carNo = chars(yrdTrkCarNo, 4);
        yardTracking();
    }

    /** VHCI02IS-YRD-TRK: whether the user group may change a car's location (VHCI02B) */
    private void yardTracking() {
        tempMi.set("yrdTrkgYrd", chars(yrdTrkYrd, 3));
        b02Crit.set("userGrp", userGrp);
        uextnam = chars("VHCI02I", 8);
        uapplnam = chars("VHCI02B", 7);
        call("VHCI02B", b02Crit, b02Data);
        checkExt();
        if (extUrc == 0) {
            if (programs.done()) enableChangeLocation = "Y";
            // else DISABLE-CHANGE-LOCATION
        }
    }

    /** the action chosen (1..7, 0 for none): ACTION-OPT, then VHCI01IS-CAR-STAT */
    public void chooseAction(int option) {
        actionOpt = num(option, 2);
        carStatus();
    }

    /** VHCI01IS-CAR-STAT: the status shown for action 1, the column heading, and the list cleared */
    private void carStatus() {
        status = blank(6);
        narr = blank(1000);
        pmLoc = blank(4);
        scrDispVehStat = blank(39);
        if (actionOpt == 1) {
            status = chars(eq(userGrp, "VEHSUPR") ? "USABLE" : "GO", 6);
        } else {
            status = blank(6);
        }
        if (actionOpt == 7) colHeading = chars("Move to Car No", 30);
        else if (actionOpt == 2) colHeading = chars("Def Priority A/B/C", 30);
        else colHeading = chars("Change - Yes/No", 30);
        clearList();
    }

    /** VHCI02IS-CLR-LIST */
    private void clearList() {
        if (actionOpt == 1) {
            dData.clear();
            carStatusCount = 0;
        } else if (actionOpt == 2 || actionOpt == 3 || actionOpt == 5 || actionOpt == 6) {
            aData.clear();
            ciCount = 0;
        } else if (actionOpt == 4) {
            ciCount = 0;
            carStatusCount = 0;
            moveIncdsCount = 0;
        } else if (actionOpt == 7) {
            aData.clear();
            moveIncdsCount = 0;
        } else {
            aData.clear();
        }
        disableChange = "Y";
    }

    /** the status chosen for action 1 (STATUS), then VHCI01IS-CHK-PM */
    public void chooseStatus(String value) {
        status = chars(value, 6);
        clearList();                                                                // VHCI01IS-CHK-PM (the rest enables widgets)
    }

    /** the car typed: CAR-NO-NUM (NUM 4: a text that is not a number is 0, digits past four are dropped) */
    public void typeCar(String car) {
        carNoNum = num(Fields.number(car), 4);
    }

    /**
     * List Incds: ENABLE-CHANGE and DISABLE-CHANGE cleared, VHCI01IS-LIST, then the list of the action it raised
     * (the old screen ran it when VHCI01IW-TRIGGER's ACTION-* flag changed)
     */
    public void listIncidents() {
        enableChange = blank(1);
        disableChange = blank(1);
        list();
        for (int a = 1; a <= 7; a++) {
            if (!eq(actionTrigger[a], "Y")) continue;
            actionTrigger[a] = blank(1);
            lists.run(a);
        }
    }

    /** VHCI01IS-LIST: the car checked (VHINC6A), then the action's list raised */
    private void list() {
        finalErrorMessage = blank(150);
        dispAreaMsg = blank(100);
        carNo = zoned(carNoNum, 4);                                                // a NUM moved to text keeps its digits
        saveCarNo = carNo;
        if (eq(carNo, "0000")) {
            message("Please enter a valid car no.");
            carNo = blank(4);
            return;
        }
        if (!Fields.numeric(carNo)) {
            message("Invalid car no.");
            carNo = blank(4);
        } else {
            inc6aCrit.set("carNo", carNo);
            call("VHINC6A", inc6aCrit, inc6aData);
            if (programs.rowCount() != 1) {
                if (programs.urc() == 100) {
                    message("Entered car no. does not exist in the database.");
                    return;
                }
                messageFromControl();
                return;
            }
        }
        if (actionOpt == 0) {
            message("Please select an action option.");
        } else {
            storeStatus = status;
            if (actionOpt == 1) {
                if (eq(status, " ")) message("Invalid car status.");
                else actionTrigger[1] = "Y";
            } else if (actionOpt >= 2 && actionOpt <= 7) {
                actionTrigger[(int) actionOpt] = "Y";
            }
        }
    }

    /** the CHANGE typed on a listed row (VHCI01A_DATA's for a move, else VHCI01D_DATA's), 1-based */
    public void typeChange(boolean move, int row, String value) {
        if (row < 1 || row > (move ? A_ROWS : D_ROWS)) return;
        (move ? aData : dData).set("dataRow[" + row + "].change", chars(value, 4));
    }

    /** the row the user selected (SELECTION-INDEX) */
    public void select(int row) {
        selectionIndex = num(row, 3);
    }

    /** the status-change date typed (DATE-STAT-CHG) */
    public void typeDate(String date) {
        dateStatChg = chars(date, 10);
    }

    /** the status-change time typed (DISP-TIME-STAT-CHG) */
    public void typeTime(String time) {
        dispTimeStatChg = chars(time, 4);
    }

    /** the narrative, PM location and PM team typed */
    public void typeDetails(String narrative, String location, String team) {
        narr = chars(narrative, 1000);
        pmLoc = chars(location, 4);
        pmTeam = chars(team, 1);
    }

    /** Change: the message cleared, then VHCI02IS-VALIDAT2 (the checks, then the action's change) */
    public void change() {
        finalErrorMessage = blank(150);
        checks.validate();
    }

    /** while set, these programs are not called again (they answer as if they had run, leaving their records as they were) */
    public void replay(Set<String> programsThatWrite) {
        replaying = programsThatWrite;
    }

    // ---- what the screen shows ---------------------------------------------------------------------------------------

    public String date() {
        return Fields.rtrim(dateStatChg);
    }

    public String time() {
        return Fields.rtrim(dispTimeStatChg);
    }

    public String status() {
        return Fields.rtrim(status);
    }

    public boolean locationChangeable() {
        return eq(enableChangeLocation, "Y");
    }

    public String vehicleStatus() {
        return Fields.rtrim(scrDispVehStat);
    }

    public String heading() {
        return Fields.rtrim(colHeading);
    }

    /** whether Change is left enabled: ENABLE-CHANGE raised and DISABLE-CHANGE not */
    public boolean changeEnabled() {
        return eq(enableChange, "Y") && !eq(disableChange, "Y");
    }

    /** FINAL-ERROR-MESSAGE */
    public String message() {
        return Fields.rtrim(finalErrorMessage);
    }

    /** XXMESSAGE.UMSGCODE, the catalog message a failed program left */
    public String messageCode() {
        return Fields.rtrim(umsgcode);
    }

    /** XXMESSAGE.UMSGINS 1..3 */
    public String messageInsert(int i) {
        return Fields.rtrim(umsgins[i - 1]);
    }

    /** how many rows the list has: MOVE-INCDS-COUNT for a move, CAR-STATUS-COUNT for action 1, else CI-COUNT */
    public long count(int action) {
        return action == 7 ? moveIncdsCount : action == 1 ? carStatusCount : ciCount;
    }

    /** one listed incident as the table shows it */
    public record Row(String incident, String eventType, String eventSubType, String status, String type, String date, String symptom, String change) {}

    /** a listed row (1-based) of VHCI01A_DATA (a move) or VHCI01D_DATA; blank outside the record */
    public Row row(boolean move, long i) {
        Rec data = move ? aData : dData;
        if (i < 1 || i > (move ? A_ROWS : D_ROWS)) return new Row("", "", "", "", "", "", "", "");
        String p = "dataRow[" + i + "].";
        return new Row(t(data, p + "incdNo", 8), t(data, p + "eventTypeX.eventType", 3), t(data, p + "eventTypeX.eventSubType", 1),
                t(data, p + "vehIncdStat", 3), t(data, p + "incdType", 3), t(data, p + "dateIncdOccr", 10), t(data, p + "sympCd", 4), t(data, p + "change", 4));
    }

    private static String t(Rec r, String path, int len) {
        return Fields.rtrim(raw(r, path, len));
    }

    // ---- shared groups -----------------------------------------------------------------------------------------------

    /** a program call ({@code try call ... end}); while replaying, a program that writes is not called */
    void call(String program, Rec... records) {
        if (replaying.contains(program)) {
            programs.errorCode = Programs.OK;
            return;
        }
        programs.call(program, records);
    }

    /** FINAL-ERROR-MESSAGE = a text */
    void message(String text) {
        finalErrorMessage = chars(text, 150);
    }

    /** XXMESSAGE = XDCONTROL's message: the catalog message a program answered with */
    void messageFromControl() {
        umsgcode = raw(programs.xd, "umsgcode", 20);
        for (int i = 0; i < 3; i++) umsgins[i] = raw(programs.xd, "umsgins[" + (i + 1) + "]", 25);
    }

    /** XXA0IS-CHECK_EXT: the call went through (URC 0) or not (99, "EXT CALL ERROR" with the names and the error code) */
    void checkExt() {
        if (eq(programs.errorCode, Programs.OK) || eq(programs.errorCode, " ")) {
            extUrc = 0;
        } else {
            extUrc = 99;
            umsgcode = chars("EXT CALL ERROR", 20);
            umsgins[0] = chars(uextnam, 25);
            umsgins[1] = chars(uapplnam, 25);
            umsgins[2] = chars(programs.errorCode, 25);
        }
    }

    LocalDateTime now() {
        return clock.get();
    }

    /** VGVar.currentFormattedGregorianDate (MM-DD-YYYY) */
    String today() {
        return Egl.formattedDate(now());
    }

    /** VGVar.currentFormattedTime (HH:MM:SS) */
    String timeNow() {
        return Egl.formattedTime(now());
    }

    /** VGVar.currentJulianDate (YYYYDDD) */
    long julianToday() {
        return Long.parseLong(now().format(JULIAN));
    }

    /** guards the old loops that could run forever */
    static long step(long steps) {
        if (steps > MAX_STEPS) throw new IllegalStateException("the screen logic did not finish (loop)");
        return steps + 1;
    }

    /** VHCI02IS-PSEUDO: a car in a pseudo consist (VHINXA) has the consist reset (VHINXB), and the CI message says so */
    void pseudo() {
        carInConX = "N";
        inxaData.clear();
        inxaCrit.set("carNo", carNo);
        call("VHINXA", inxaCrit, inxaData);
        checkExt();
        if (extUrc == 0 && programs.done()) carInConX = "Y";
        if (!eq(carInConX, "Y")) return;
        inxbCrit.set("conNo", raw(inxaData, "dataRow[1].conNo", 3));                 // VHINXA_DATA.CON-NO: row 1
        inxbData.set("termLastUpd", termLastUpd);
        inxbData.set("userGroup", userGrp);
        for (carCntX = 1; carCntX <= 10; carCntX = Fields.smallint(carCntX + 1)) {
            inxbData.set("dataRow[" + carCntX + "].carNum", raw(inxaData, "dataRow[" + carCntX + "].carNo", 4));
            inxbData.set("conData.conNum[" + carCntX + "]", raw(inxaData, "dataRow[" + carCntX + "].conNo", 3));
        }
        inxbCrit.set("yrdSubLoc", raw(inxaData, "dataRow[1].yrdSubLoc", 10));
        call("VHINXB", inxbCrit, inxbData);
        checkExt();
        if (extUrc == 0) {
            if (programs.done()) eCrit.set("sendResetMsg", "Y");
            else messageFromControl();
        }
    }

    /** VHCI01IS-CICS-MSG: the CI message for the car's new status (VHCI01E) */
    void ciMessage() {
        eCrit.set("conCar1", tempChange(tempMi.num("rowCount")));
        eCrit.set("reptId", "CI");
        eCrit.set("userGroup", raw(tempMi, "userGrp", 8));
        eCrit.set("termId", raw(tempMi, "termLastUpd", 15));
        eCrit.set("reptType", scrDispVehStat.substring(0, 6));
        eCrit.set("reptMisc", raw(tempMi, "newVehStat", 6));
        call("VHCI01E", eCrit, eData);
    }

    /** the car's new status shown: SCR-VEH-STAT and SCR-VEH-STAT-DESC from VHCI01IW-TEMP-MI */
    void showNewStatus() {
        scrDispVehStat = Fields.part(scrDispVehStat, 0, 6, raw(tempMi, "newVehStat", 6));
        scrDispVehStat = Fields.part(scrDispVehStat, 9, 30, raw(tempMi, "newVehStatDesc", 30));
    }

    /** VHCI02IS-STAT: "Status changed to " and the new status, for VHCI01IS-ERR-MSG */
    void statusChanged() {
        storeErrMsg[1] = chars("Status changed to !", 75);
        tempStat = blank(8);
        tempStat = Fields.part(tempStat, 0, 6, scrDispVehStat.substring(0, 6));
        tempStat = Fields.part(tempStat, 6, 2, " !");
        storeErrMsg[2] = chars(tempStat, 75);
    }

    /**
     * VHCI02IS-UPD-TRK: each changed incident's tracking updated (VHCI02D) while the program answers UPD-TRK "Y". Only
     * VHCI01IS-GO-STATU2 sets TOTAL-INCD, so after the other changes it is 0 and nothing is called.
     */
    void updateTracking() {
        incdIndex = 1;
        d02Crit.set("carNo", carNo);
        d02Data.set("termLastUpd", raw(tempMi, "termLastUpd", 15));
        long steps = 0;
        while (incdIndex <= totalIncd) {
            steps = step(steps);
            d02Crit.set("incdNo", tempIncdNo(incdIndex));
            call("VHCI02D", d02Data, d02Crit);
            if (eq(raw(d02Crit, "updTrk", 1), "Y")) incdIndex = num(incdIndex + 1, 3);
            else incdIndex = 999;
        }
    }

    /** VHCI01IS-SHOP-STAT: the car goes into the shop (VHINXD) */
    void intoShop() {
        inxdCrit.set("carNo", carNo);
        inxdData.set("termLastUpd", termLastUpd);
        call("VHINXD", inxdCrit, inxdData);
        long urc = programs.urc();
        if (!(urc == 0 || urc == 4 || urc == 100)) messageFromControl();
    }

    /**
     * VHCI01IS-ERR-MSG: STORE-ERR-MSG 1 to 4, each up to its "!", put together into FINAL-ERROR-MESSAGE; it stops at the
     * first blank one
     */
    void errorMessages() {
        outerIndex = 1;
        concatIndex = 0;
        char[] concat = blank(150).toCharArray();
        long steps = 0;
        while (outerIndex <= 4 && !eq(storeErrMsg[(int) outerIndex - 1], " ")) {
            String tempErrorMessage = storeErrMsg[(int) outerIndex - 1];
            innerIndex = 1;
            while (!eq(charAt(tempErrorMessage, innerIndex), "!")) {
                steps = step(steps);
                concatIndex = num(concatIndex + 1, 3);
                if (concatIndex >= 1 && concatIndex <= 150) concat[(int) concatIndex - 1] = chars(charAt(tempErrorMessage, innerIndex), 1).charAt(0);
                innerIndex = num(innerIndex + 1, 3);
            }
            outerIndex = num(outerIndex + 1, 3);
        }
        finalErrorMessage = new String(concat);
    }

    /** TEMP-ERROR-MESSAGE-1[i]: one character, "" outside the 75 */
    private static String charAt(String s, long i) {
        return i >= 1 && i <= s.length() ? s.substring((int) i - 1, (int) i) : "";
    }

    /** VHCI01IS-CLR-AFTDB: after a change the screen is back to action 1 with today's date and time, the list emptied */
    void clearAfterChange() {
        carNo = blank(4);
        pmLoc = blank(4);
        storeStatus = blank(6);
        scrDispVehStat = blank(39);
        incdNo = blank(8);
        selectionIndex = 0;
        tempMi.set("storeNarr.narr", "");
        dispErrMsg = blank(64);
        pmTeam = blank(1);
        bData.clear();
        dateStatChg = chars(today(), 10);
        timeStatChg = chars(timeNow(), 8);
        dispTimeStatChg = zoned(num(readZoned(timeStatChg.substring(0, 2)), 2), 2) + zoned(num(readZoned(timeStatChg.substring(3, 5)), 2), 2);
        if (actionOpt == 1) {
            dData.clear();
            carStatusCount = 0;
        } else if (actionOpt == 2 || actionOpt == 3 || actionOpt == 5 || actionOpt == 6) {
            aData.clear();
            ciCount = 0;
        } else if (actionOpt == 7) {
            aData.clear();
            moveIncdsCount = 0;
        }
        disableChange = "Y";
        actionOpt = 1;
        status = chars(eq(userGrp, "VEHSUPR") ? "USABLE" : "GO", 6);
    }

    // ---- rows ----------------------------------------------------------------------------------------------------------

    /** move VHCI01D_DATA / VHCI01A_DATA's rows to VHCI01IW-STORE-MI.DATA_ROW[1] for all */
    void storeRows(Rec data, int rows) {
        for (int i = 1; i <= Math.min(rows, STORE_ROWS); i++) {
            storeIncdNo[i - 1] = raw(data, "dataRow[" + i + "].incdNo", 8);
            storeChange[i - 1] = raw(data, "dataRow[" + i + "].change", 4);
        }
    }

    /** VHCI01D_DATA.field[i] ("" outside its 390 rows) */
    String dRow(long i, String field, int len) {
        return i >= 1 && i <= D_ROWS ? raw(dData, "dataRow[" + i + "]." + field, len) : "";
    }

    /** VHCI01A_DATA.field[i] ("" outside its 350 rows) */
    String aRow(long i, String field, int len) {
        return i >= 1 && i <= A_ROWS ? raw(aData, "dataRow[" + i + "]." + field, len) : "";
    }

    /**
     * VHCI01IW-TEMP-MI.DATA_ROW[to] = a VHCI01D_DATA or VHCI01A_DATA row, moved whole: VHCI01A's row is two characters
     * shorter, so WORST-CASE-RANK gets two blanks (8224); a row outside its record moves as blanks
     */
    void copyRow(long to, Rec data, long from, int rows, boolean shortRow) {
        if (to < 1 || to > TEMP_ROWS) return;
        boolean in = from >= 1 && from <= rows;
        String p = "dataRow[" + from + "].";
        String incd = in ? raw(data, p + "incdNo", 8) : blank(8);
        Map<String, Object> row = new java.util.LinkedHashMap<>();
        row.put("incdNo", new java.util.LinkedHashMap<>(Map.of("incdNoF1", incd.substring(0, 1), "incdNoL7", incd.substring(1))));
        row.put("trkgRefNo", in ? raw(data, p + "trkgRefNo", 9) : blank(9));
        Map<String, Object> event = new java.util.LinkedHashMap<>();
        event.put("eventType", in ? raw(data, p + "eventTypeX.eventType", 3) : blank(3));
        event.put("filler", in ? raw(data, p + "eventTypeX.filler", 1) : blank(1));
        event.put("eventSubType", in ? raw(data, p + "eventTypeX.eventSubType", 1) : blank(1));
        row.put("eventTypeX", event);
        row.put("vehIncdStat", in ? raw(data, p + "vehIncdStat", 3) : blank(3));
        row.put("incdType", in ? raw(data, p + "incdType", 3) : blank(3));
        row.put("sympCd", in ? raw(data, p + "sympCd", 4) : blank(4));
        row.put("change", in ? raw(data, p + "change", 4) : blank(4));
        row.put("dateIncdOccr", in ? raw(data, p + "dateIncdOccr", 10) : blank(10));
        row.put("worstCaseRank", in && !shortRow ? Fields.smallint(data.num(p + "worstCaseRank")) : 0x2020L);
        tempMi.set("dataRow[" + to + "]", row);
    }

    /** VHCI01IW-TEMP-MI.CHANGE[i] ("" outside its 350 rows) */
    String tempChange(long i) {
        return i >= 1 && i <= TEMP_ROWS ? raw(tempMi, "dataRow[" + i + "].change", 4) : "";
    }

    /** VHCI01IW-TEMP-MI.INCD-NO[i] (a group: INCD-NO-F1 and INCD-NO-L7) */
    String tempIncdNo(long i) {
        if (i < 1 || i > TEMP_ROWS) return "";
        return raw(tempMi, "dataRow[" + i + "].incdNo.incdNoF1", 1) + raw(tempMi, "dataRow[" + i + "].incdNo.incdNoL7", 7);
    }

    /** VHCI01IW-TEMP-MI.INCD-TYPE[i] */
    String tempIncdType(long i) {
        return i >= 1 && i <= TEMP_ROWS ? raw(tempMi, "dataRow[" + i + "].incdType", 3) : "";
    }

    /** the row that closes VHCI01IW-TEMP-MI's list: the car in CHANGE, INCD-NO blank */
    void closingRow(long i) {
        if (i < 1 || i > TEMP_ROWS) return;
        tempMi.set("dataRow[" + i + "].change", carNo);
        tempMi.set("dataRow[" + i + "].incdNo.incdNoF1", "");
        tempMi.set("dataRow[" + i + "].incdNo.incdNoL7", "");
    }

    /**
     * the status change's date and time into VHCI01IW-TEMP-MI: TIME-STAT-CHG rebuilt from the time typed (HR, ":", MIN,
     * ":", SEC 00)
     */
    void statusChangeTime() {
        tempMi.set("dateStatChg", dateStatChg);
        timeStatChg = Fields.part(timeStatChg, 0, 2, zoned(num(readZoned(dispTimeStatChg.substring(0, 2)), 2), 2));
        timeStatChg = Fields.part(timeStatChg, 2, 1, ":");
        timeStatChg = Fields.part(timeStatChg, 3, 2, zoned(num(readZoned(dispTimeStatChg.substring(2, 4)), 2), 2));
        timeStatChg = Fields.part(timeStatChg, 5, 1, ":");
        timeStatChg = Fields.part(timeStatChg, 6, 2, "00");
        tempMi.set("timeStatChg", timeStatChg);
    }

    /** VHCI01IW-TEMP-MI.STORE-NARR: "CI / ACTION- ", the action, today's date and time; then the narrative */
    void storeNarrative(String action, String narrative) {
        tempMi.set("storeNarr.storeNarrCi", "CI / ACTION- ");
        tempMi.set("storeNarr.storeNarrAction", chars(action, 3));
        tempMi.set("storeNarr.storeNarrDate", chars(today(), 10));
        tempMi.set("storeNarr.storeNarrTime", chars(timeNow(), 8));
        tempMi.set("userGrp", userGrp);
        tempMi.set("termLastUpd", termLastUpd);
        tempMi.set("storeNarr.narr", chars(narrative, 500));
    }

    /** VHINVB: the incident date and time checked against the revenue day (date as YYYY-MM-DD) */
    void incidentDate() {
        invbCrit.set("inputDate", Dates.ymd(raw(tempMi, "dateStatChg", 10)));
        invbCrit.set("inputTime", raw(tempMi, "timeStatChg", 8));
        invbCrit.set("userTermId", termLastUpd);
        call("VHINVB", invbData, invbCrit);
    }

    /** VHXREVA: the revenue date of the status change into DATE-STAT-CHG-REV (blank when the program did not answer) */
    void revenueDate() {
        xrevaCrit.set("selIdx", 1);
        xrevaCrit.set("systemDate", raw(tempMi, "dateStatChg", 10));
        xrevaCrit.set("systemTime", raw(tempMi, "timeStatChg", 8));             // the group's characters
        call("VHXREVA", xrevaCrit, xrevaData);
        revenueDateIntoChange();
    }

    /** XDCONTROL URC 0 / 4: VHXREVA_DATA.REVENUE-DATE as YYYY-MM-DD into DATE-STAT-CHG-REV; otherwise blank */
    void revenueDateIntoChange() {
        if (programs.done()) tempMi.set("dateStatChgRev", Dates.ymd(Dates.revenueDate(xrevaData)));
        else tempMi.set("dateStatChgRev", "");
    }

    /** the change's program answered: VHCI01IW-TEMP-MI.ERR-FOUND "N" */
    boolean changed() {
        return eq(raw(tempMi, "errFound", 1), "N");
    }

    boolean tempFlag(String field) {
        return eq(raw(tempMi, field, 1), "Y");
    }

    /** the change's program found an error: Change disabled, its message shown */
    void changeFailed() {
        disableChange = "Y";
        messageFromControl();
    }

    /** how the change groups start: VHCI01IW-TEMP-MI emptied (ERR-FOUND "N"), the message cleared, the indexes reset */
    void startChange() {
        tempMi.clear();
        tempMi.set("errFound", "N");
        dispErrMsg = blank(64);
        finalErrorMessage = blank(150);
        carError = "N";
        loopIndex = 1;
        storeIndex = 1;
        tempIndex = 0;
    }

    static boolean any(String v, java.util.List<String> values) {
        for (String x : values) if (eq(v, x)) return true;
        return false;
    }

    /**
     * the first loop of the change groups: the CHANGE typed on each of VHCI01D_DATA's first {@code count} rows
     * (STORE-INCDS-COUNT) must be one of {@code allowed}; the first that is not is the message "Invalid Response for" and
     * its incident
     */
    void checkResponses(long count, java.util.List<String> allowed) {
        storeIncdsCount = count;
        long steps = 0;
        while (loopIndex <= storeIncdsCount) {
            steps = step(steps);
            if (!any(dRow(loopIndex, "change", 4), allowed)) {
                carError = "Y";
                dispErrMsg = Fields.part(dispErrMsg, 0, 25, "Invalid Response for");
                dispErrMsg = Fields.part(dispErrMsg, 25, 8, dRow(loopIndex, "incdNo", 8));
                dispErrMsg = Fields.part(dispErrMsg, 33, 31, " ");
                finalErrorMessage = chars(dispErrMsg, 150);
                loopIndex = storeIncdsCount;
            }
            loopIndex = num(loopIndex + 1, 3);
        }
        loopIndex = 1;
    }

    /** the second loop: the rows whose CHANGE is one of {@code chosen} go to VHCI01IW-TEMP-MI, in order */
    void pickRows(long count, java.util.List<String> chosen) {
        long steps = 0;
        while (loopIndex <= count) {
            steps = step(steps);
            if (any(dRow(loopIndex, "change", 4), chosen)) {
                tempIndex = num(tempIndex + 1, 3);
                copyRow(tempIndex, dData, loopIndex, D_ROWS, false);
            }
            loopIndex = num(loopIndex + 1, 3);
        }
    }

    /** STORE-ERR-MSG 4: whether open incidents remain */
    void openIncidents() {
        storeErrMsg[3] = chars(tempMi.num("finalIncdCount") > 0 ? "Open Incidents remain!" : "!", 75);
    }
}
