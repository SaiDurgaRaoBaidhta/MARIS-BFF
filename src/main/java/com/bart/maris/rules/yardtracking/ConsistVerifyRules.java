package com.bart.maris.rules.yardtracking;

import com.bart.maris.rules.Backend;
import com.bart.maris.rules.Egl;
import com.bart.maris.rules.Programs;
import com.bart.maris.rules.Rec;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Verify / reset a pseudo train (old VHYT12I): up to ten cars picked on a track. Translated from VHYT12IS-INIT,
 * VHYT12IS-LOAD-CARS, VHYT12IS-MOVE-CARS, VHYT12IS-IDENT-CRS (with IDENT-CR1..9 / CRX), VHYT12IS-VALID-OR,
 * VHYT12IS-VALID-CRS (with VALID-CR1..9 / CRX, VALID-END, VALID-MID), VHYT12IS-MOVE-MSG, VHYT12IS-VALID-CON,
 * VHYT12IS-CLEAR-X1, VHYT12IS-VERIFY, VHYT12IS-COMP-CARS, VHYT12IS-MOVE-CONS, VHYT12IS-RESET-CON, VHYT12IS-MOVE-CON2
 * and VHYT12IS-ORIENT.
 *
 * <p>Each public step is one statement group as the window ran it; the message boxes its trigger fields open are
 * returned in the order the fields were first written (CON-HAS-CARS, CARS-IN-CON, CAR-ERROR_widget, CAR-MOVED_widget),
 * and OR-ERROR-PROMPT runs VHYT12IS-ORIENT after the group, as the connections did.
 *
 * <p>Kept as the screen had it: VHYT12B and VHYT12C are not followed by XXA0IS-CHECK_EXT; a car that is not numeric is
 * reported with the car number of the previous car checked (VHYT12IW-SAVE); Verify keeps the error lines of the opening
 * that it does not overwrite (VHYT12IW-MSG.ERROR-MESSAGE is not cleared), so they show again; the loop counters X and
 * CAR-CNT live in VHYT12D_DATA and CAR-CNT-E in VHYT12E_DATA, so those records are sent with them; Verify sends car 1's
 * number as VHYT12A gave it and cars 2..10 as the window holds them.
 */
public final class ConsistVerifyRules {
    public static final String CON_HAS_CARS = "CON-HAS-CARS", CARS_IN_CON = "CARS-IN-CON", CAR_ERROR = "CAR-ERROR_WIDGET", CAR_MOVED = "CAR-MOVED_WIDGET";
    private static final List<String> END_TYPES = List.of("A2", "C1", "C2", "D1", "L1");
    private static final List<String> MID_TYPES = List.of("B1", "B2", "C1", "C2", "D1", "E1", "K1", "K2", "L1", "M1");
    private static final int CARS = 10, A_ROWS = 50;

    private final Programs programs;
    public final ScreenMessage message = new ScreenMessage();
    private final Rec aCrit = new Rec("VHYT12A_CRIT"), aData = new Rec("VHYT12A_DATA");
    private final Rec bCrit = new Rec("VHYT12B_CRIT"), bData = new Rec("VHYT12B_DATA");
    private final Rec cCrit = new Rec("VHYT12C_CRIT"), cData = new Rec("VHYT12C_DATA");
    private final Rec dCrit = new Rec("VHYT12D_CRIT"), dData = new Rec("VHYT12D_DATA");
    private final Rec eCrit = new Rec("VHYT12E_CRIT"), eData = new Rec("VHYT12E_DATA");

    // VHYT12IW-PASSVALUE: TERM-LAST-UPD (15), FROM-POS, TO-POS (smallint), YRD-SUB-LOC (10), YRD-TRKG-YRD (4), USER-GROUP (8)
    private final String terminal, track, yard, userGroup;
    private final long fromPos, toPos;

    // VHYT12IW
    private final String[] carNo = new String[CARS], lftOr = new String[CARS], car = new String[CARS], rgtOr = new String[CARS];
    private final String[] carCurrLoc = new String[CARS], conNo = new String[CARS], partInd = new String[CARS], homeYrd = new String[CARS];
    private String consist = "", currLoc = "";
    private long conSize, conNoX;
    // VHYT12IW-COLOR
    private final String[] carColor = new String[CARS], conColor = new String[CARS];
    // VHYT12IW-TRIGGER
    private String conError = "", carError = "", carInCon = "", carMoved = "", carNoGo = "", leadOrError = "", endOrError = "";
    // VHYT12IW-SAVE
    private String saveCarNo = "", saveVehStat = "", saveCarType = "", saveTrainIncd = "", saveAto = "";
    // VHYT12IW-MSG
    private String finalMessage = "", promptMsg = "", promptMsgA = "";
    private final String[] errorOccr = new String[CARS];
    private long errorCnt;
    /** Verify / Reset buttons: the last ENABLE- / DISABLE- trigger written (both start enabled) */
    private boolean verifyEnabled = true, resetEnabled = true;
    /** the watched trigger fields written in the current statement group, in first-write order */
    private final Set<String> signals = new LinkedHashSet<>();

    public ConsistVerifyRules(Backend backend, String yard, String track, long fromPos, long toPos, String userGroup, String terminal) {
        this.programs = new Programs(backend);
        this.yard = Egl.fit(yard, 4);
        this.track = Egl.fit(track, 10);
        this.fromPos = Egl.smallint(fromPos);
        this.toPos = Egl.smallint(toPos);
        this.userGroup = Egl.fit(userGroup, 8);
        this.terminal = Egl.fit(terminal, 15);
        clearWork();
        Arrays.fill(carColor, "");
        Arrays.fill(conColor, "");
        Arrays.fill(errorOccr, "");
    }

    public record Car(int position, String car, String colour, String consist, String consistColour, String location, String homeYard) {}

    // ---- the statement groups the window runs ---------------------------------------------------------------------

    /** VHYT12IS-INIT (aboutToOpenWidget) */
    public List<String> init() {
        signals.clear();
        consist = "";
        clearWork();
        clearMsg();
        Arrays.fill(conColor, "RED");
        return afterGroup();
    }

    /** VHYT12IS-LOAD-CARS (openedWidget) */
    public List<String> loadCars() {
        signals.clear();
        aData.clear();
        clearWork();
        aCrit.set("yrdSubLoc", track);
        aCrit.set("fromPos", fromPos);
        aCrit.set("toPos", toPos);
        aCrit.set("yrdTrkgYrd", Egl.fit(yard, 3));
        programs.call("VHYT12A", aCrit, aData);
        message.after("VHYT12A", programs);
        if (message.checkExt(programs, "", "")) {
            if (urcOk()) moveCars();
            else message.fromControl(programs);
        }
        return afterGroup();
    }

    /** Verify with the train number typed (Text2 feeds CON-NO and CON-NO-X): VHYT12IS-VALID-CON */
    public List<String> validCon(String typed, long typedNumber) {
        consist = Egl.fit(typed, 3);
        conNoX = Egl.num(typedNumber, 3);
        signals.clear();
        clearFinalMsg();
        errorCnt = 0;
        conError = "N";
        if (Egl.eq(carError, "Y")) {
            signal("CAR-ERROR-PROMPT");
        } else if (Egl.blank(consist)) {
            conError("Con No can not be blank.");
        } else if (numeric(consist)) {
            if (conNoX > 99 && conNoX < 1000) {
                bCrit.set("conNo", consist);
                bData.set("carInConCnt", 0);
                programs.call("VHYT12B", bCrit, bData);
                if (urcOk()) {
                    if (bData.num("carInConCnt") > 0) {
                        if (!Egl.eq(bData.text("yrdTrkgYrd"), yard)) {
                            promptMsgA = Egl.pad("  Train ", 8) + Egl.pad(consist, 3) + Egl.pad(" already exists in ", 19)
                                    + Egl.pad(bData.text("yrdTrkgYrd"), 3) + Egl.pad(" yard.", 7) + Egl.pad("Please enter another train number.", 40);
                            // VHYT12IS-CLEAR-X1
                            consist = "";
                            conNoX = 0;
                            bCrit.set("conNo", "");
                            finalMessage = Egl.fit(promptMsgA, 320);
                            enableVerify(true);
                        } else {
                            promptMsg = Egl.pad("  Train ", 8) + Egl.pad(consist, 3) + Egl.pad(" has already been identified:", 29)
                                    + Egl.zoned(Egl.num(bData.num("carInConCnt"), 4), 4) + Egl.pad(" cars.  Do you want to override the train number?", 56);
                            signal("CON-HAS-CAR-PROMPT");
                        }
                    } else {
                        verifyTrain();
                    }
                } else if (programs.urc() == 100) {
                    verifyTrain();
                } else {
                    message.after("VHYT12B", programs);
                    message.fromControl(programs);
                }
            } else {
                conError("-Con No out of range.");
            }
        } else {
            conError("-Con No is not numeric.");
        }
        return afterGroup();
    }

    /** Yes to CARS-IN-CON: VHYT12IS-VALID-OR */
    public List<String> validOrGroup() {
        signals.clear();
        validOr();
        return afterGroup();
    }

    /** Yes to CON-HAS-CARS: VHYT12IS-VERIFY */
    public List<String> verifyGroup() {
        signals.clear();
        verifyTrain();
        return afterGroup();
    }

    /** Reset: VHYT12IS-RESET-CON */
    public List<String> resetCon() {
        signals.clear();
        clearFinalMsg();
        errorCnt = 0;
        conError = "N";
        consist = "";
        carMoved = "N";
        aData.clear();
        programs.call("VHYT12A", aCrit, aData);
        message.after("VHYT12A", programs);
        if (message.checkExt(programs, "", "")) {
            if (urcOk()) compareCars();
            else message.fromControl(programs);
        }
        if (errorCnt == 0 && Egl.eq(carMoved, "N")) {
            eCrit.set("yrdSubLoc", track);
            eCrit.set("fromPos", fromPos);
            eCrit.set("toPos", toPos);
            eCrit.set("yrdTrkgYrd", Egl.fit(yard, 3));
            eData.set("conNo", "");
            eData.set("termLastUpd", terminal);
            eData.set("userGroup", userGroup);
            for (int k = 1; k <= CARS; k++) eData.set("conNo" + k, conNo[k - 1]);
            for (int k = 1; k <= CARS; k++) {
                String p = "dataRow[" + k + "].";
                eData.set(p + "carNum", aText(k, "carNo"));
                eData.set("conData", conDataWith(eData, k, aText(k, "conNo")));
                eData.set(p + "carType", aText(k, "carType"));
                eData.set(p + "vagenOrientation", aText(k, "vagenOrientation"));
                eData.set(p + "posnNum", aNum(k, "posnNo"));
                eData.set(p + "vehStat", aText(k, "vehStat"));
            }
            eData.set("carCntE", 11);
            for (int k = 1; k <= CARS; k++) eData.set("dataRow[" + k + "].carNum", carNo[k - 1]);
            programs.call("VHYT12E", eCrit, eData);
            message.after("VHYT12E", programs);
            if (message.checkExt(programs, "", "")) {
                if (urcOk()) moveCon2();
                else message.fromControl(programs);
            }
        }
        return afterGroup();
    }

    // ---- the groups they call ------------------------------------------------------------------------------------

    /** VHYT12IS-MOVE-CARS */
    private void moveCars() {
        for (int k = 1; k <= CARS; k++) {
            carNo[k - 1] = Egl.fit(aText(k, "carNo"), 4);
            homeYrd[k - 1] = Egl.fit(aText(k, "homeYrd"), 3);
        }
        identCars();
    }

    /** VHYT12IS-IDENT-CRS */
    private void identCars() {
        leadOrError = endOrError = carInCon = carError = "N";
        conSize = 0;
        clearMsg();
        errorCnt = 0;
        if (Egl.blank(carNo[0])) {
            addError("First car cannot be blank.");
            carError = "Y";
        } else if (Egl.blank(carNo[1])) {
            identCar(1);
            addError("Train has less than 2 cars.");
            carError = "Y";
            conSize = 1;
        } else {
            int size = CARS;
            for (int k = 3; k <= CARS; k++) if (Egl.blank(carNo[k - 1])) { size = k - 1; break; }
            conSize = size;
            for (int k = 1; k <= size; k++) identCar(k);
        }
        if (errorCnt > 0) moveMsg();
        else if (Egl.eq(carInCon, "Y")) signal("CAR-IN-CON-PROMPT");
        else validOr();
    }

    /** VHYT12IS-IDENT-CR1..CR9 / CRX: the car's orientation mark, then VHYT12C (the train it is on) */
    private void identCar(int k) {
        if (!Egl.eq(aText(k, "carType"), "XX")) {
            String mark = aText(k, "vagenOrientation");
            if (Egl.eq(mark, aText(k, "lftOrientationCd"))) {
                lftOr[k - 1] = Egl.fit(mark, 1);
                if (k == CARS || (k > 1 && conSize == k)) endOrError = "Y";
            } else {
                rgtOr[k - 1] = Egl.fit(mark, 1);
                if (k == 1) leadOrError = "Y";
            }
        }
        car[k - 1] = Egl.fit(aText(k, "carNo"), 4);
        if (numeric(carNo[k - 1])) {
            cCrit.set("carNo", carNo[k - 1]);
            programs.call("VHYT12C", cCrit, cData);
            if (urcOk()) {
                carInCon = "Y";
                conColor[k - 1] = "RED";
                conNo[k - 1] = Egl.fit(cData.text("conNo"), 3);
                partInd[k - 1] = Egl.fit(cData.text("partInd"), 2);
            }
        }
    }

    /** VHYT12IS-VALID-OR */
    private void validOr() {
        promptMsg = "";
        if (Egl.eq(leadOrError, "Y") && Egl.eq(endOrError, "Y")) {
            promptMsg = "Both Lead and End car orientation values are invalid.  Do you wish to continue? ";
            signal("OR-ERROR-PROMPT");
        } else if (Egl.eq(leadOrError, "Y")) {
            promptMsg = "Lead car orientation value is invalid.  Do you wish to continue?";
            signal("OR-ERROR-PROMPT");
        } else if (Egl.eq(endOrError, "Y")) {
            promptMsg = "End car orientation value is invalid.  Do you wish to continue?";
            signal("OR-ERROR-PROMPT");
        } else {
            validCars();
        }
    }

    /** VHYT12IS-VALID-CRS */
    private void validCars() {
        int last = conSize >= 2 && conSize <= 9 ? (int) conSize : CARS;
        for (int k = 1; k <= last; k++) validCar(k);
        if (errorCnt > 0) {
            moveMsg();
            enableVerify(false);
        } else {
            enableVerify(true);
            enableReset(!Egl.blank(conNo[0]));
        }
    }

    /** VHYT12IS-VALID-CR1..CR9 / CRX */
    private void validCar(int k) {
        if (numeric(carNo[k - 1])) {
            saveCarNo = carNo[k - 1];
            saveVehStat = Egl.fit(aText(k, "vehStat"), 6);
            saveCarType = Egl.fit(aText(k, "carType"), 4);
            saveTrainIncd = Egl.fit(aText(k, "trainIncdInd"), 1);
            saveAto = Egl.fit(aText(k, "atoPresentInd"), 1);
            carNoGo = "N";
            if (k == 1 || conSize == k) validEnd();
            else validMid();
            carColor[k - 1] = Egl.eq(carNoGo, "Y") ? "RED" : "BLACK";
            carCurrLoc[k - 1] = currLoc;
        } else {
            addError(saveCarNo, "-Car " + k + " is not numeric.");
            carError = "Y";
        }
    }

    /** VHYT12IS-VALID-END: an end car */
    private void validEnd() {
        currLoc = "";
        if (END_TYPES.stream().noneMatch(t -> Egl.eq(saveCarType, t))) {
            addError(saveCarNo, "-Invalid type for end car.");
            carError = "Y";
        } else if (!Egl.eq(saveAto, "Y")) {
            addError(saveCarNo, "-Invalid type for end car.");
            carError = "Y";
        } else {
            serviceable();
        }
    }

    /** VHYT12IS-VALID-MID: a car in the middle */
    private void validMid() {
        currLoc = "";
        if (MID_TYPES.stream().noneMatch(t -> Egl.eq(saveCarType, t))) {
            addError(saveCarNo, "-Invalid Car Type.");
            carError = "Y";
        } else {
            serviceable();
        }
    }

    /** the train incident / status checks VALID-END and VALID-MID share */
    private void serviceable() {
        if (Egl.eq(saveTrainIncd, "Y")) {
            carError = "Y";
            addError(saveCarNo, "-Not servicable.");
            if (Egl.eq(saveVehStat, "NO GO")) {
                carNoGo = "Y";
                currLoc = "NO GO TI";
            } else {
                currLoc = Egl.pad(saveVehStat, 6) + " " + "TI";               // CAR-LOC, CAR-SPACE (kept blank), CAR-TI
            }
        } else if (Egl.eq(saveVehStat, "NO GO")) {
            carNoGo = "Y";
            carError = "Y";
            addError(saveCarNo, "-Not servicable.");
            currLoc = Egl.fit(saveVehStat, 9);
        } else if (!Egl.eq(saveVehStat, "GO") && !Egl.eq(saveVehStat, "USABLE") && !Egl.eq(saveVehStat, "ERROR")) {
            addError(saveCarNo, "-Not servicable.");
            carError = "Y";
            currLoc = Egl.fit(saveVehStat, 9);
        }
    }

    /** VHYT12IS-VERIFY: VHYT12A again; when nothing moved, VHYT12D writes the train */
    private void verifyTrain() {
        carMoved = "N";
        aData.clear();
        programs.call("VHYT12A", aCrit, aData);
        message.after("VHYT12A", programs);
        if (message.checkExt(programs, "", "")) {
            if (urcOk()) compareCars();
            else message.fromControl(programs);
        }
        if (errorCnt != 0 || !Egl.eq(carMoved, "N")) return;
        dCrit.set("yrdSubLoc", track);
        dCrit.set("fromPos", fromPos);
        dCrit.set("toPos", toPos);
        dCrit.set("yrdTrkgYrd", Egl.fit(yard, 3));
        dData.set("conNo", consist);
        dData.set("termLastUpd", terminal);
        dData.set("userGroup", userGroup);
        for (int k = 1; k <= CARS; k++) dData.set("conNo" + k, conNo[k - 1]);
        for (int k = 1; k <= CARS; k++) {
            String p = "dataRow[" + k + "].";
            dData.set(p + "carNum", aText(k, "carNo"));
            dData.set(p + "carType", aText(k, "carType"));
            dData.set(p + "vagenOrientation", aText(k, "vagenOrientation"));
            dData.set(p + "posnNum", aNum(k, "posnNo"));
            dData.set(p + "vehStat", aText(k, "vehStat"));
        }
        dData.set("carCnt", 11);
        for (int k = 2; k <= CARS; k++) dData.set("dataRow[" + k + "].carNum", carNo[k - 1]);
        programs.call("VHYT12D", dCrit, dData);
        message.after("VHYT12D", programs);
        if (message.checkExt(programs, "", "")) {
            if (urcOk()) moveCons();
            else message.fromControl(programs);
        }
    }

    /** VHYT12IS-COMP-CARS: the cars VHYT12A lists now against the window's */
    private void compareCars() {
        for (int k = 1; k <= CARS; k++) {
            if (!Egl.eq(aText(k, "carNo"), carNo[k - 1])) {
                signal("CAR-MOVED-PROMPT");
                carMoved = "Y";
                return;
            }
        }
    }

    /** VHYT12IS-MOVE-CONS: the train number into every car of the train (VHYT12D_DATA.CON-DATA) */
    private void moveCons() {
        String con = dData.text("conNo");
        String data = conData(con);
        for (int k = 1; k <= CARS; k++) {
            conNo[k - 1] = Egl.rtrim(Egl.sub(data, 30, 3 * k - 2, 3 * k));
            partInd[k - 1] = "";
            conColor[k - 1] = "NAVY";
        }
        finalMessage = "Pseudo train is verified";
        enableVerify(false);
        enableReset(true);
    }

    /** VHYT12IS-MOVE-CON2 (after Reset) */
    private void moveCon2() {
        String con = eData.text("conNo");
        String data = conData(con);
        for (int k = 1; k <= CARS; k++) {
            conNo[k - 1] = Egl.rtrim(Egl.sub(data, 30, 3 * k - 2, 3 * k));
            partInd[k - 1] = "";
        }
        finalMessage = "Pseudo train is Reset";
        enableReset(false);
        enableVerify(true);
    }

    /** CON-DATA set blank, then CON-NUM[1..CON-SIZE] = the train number */
    private String conData(String con) {
        StringBuilder s = new StringBuilder(" ".repeat(30));
        for (long x = 1; x <= Math.min(conSize, CARS); x++) {
            String c = Egl.pad(con, 3);
            s.replace((int) (3 * x - 3), (int) (3 * x), c);
        }
        return Egl.rtrim(s.toString());
    }

    /** E_DATA.CON-NUM[k] = value, keeping the rest of CON-DATA */
    private static String conDataWith(Rec r, int k, String value) {
        StringBuilder s = new StringBuilder(Egl.pad(r.text("conData"), 30));
        s.replace(3 * k - 3, 3 * k, Egl.pad(value, 3));
        return Egl.rtrim(s.toString());
    }

    /** VHYT12IS-MOVE-MSG: the error lines into FINAL-MESSAGE, each cut at its first "." and followed by ", " */
    private void moveMsg() {
        char[] fin = new char[320];
        Arrays.fill(fin, ' ');
        int index = 0;
        if (errorCnt <= 0) return;
        for (int i = 1; i <= CARS && !Egl.blank(errorOccr[i - 1]); i++) {
            String temp = Egl.pad(errorOccr[i - 1], 32);
            for (int c = 1; c < 32; c++) {
                char ch = temp.charAt(c - 1);
                if (ch != '.') {
                    index = (int) Egl.smallint(index + 1);
                    put(fin, index, ch);
                } else {
                    index = (int) Egl.smallint(index + 1);
                    put(fin, index, ',');
                    index = (int) Egl.smallint(index + 1);
                    put(fin, index, ' ');
                    break;
                }
            }
        }
        index = (int) Egl.smallint(index - 1);
        put(fin, index, ' ');
        finalMessage = Egl.rtrim(new String(fin));
        if (Egl.eq(carError, "Y")) {
            enableVerify(false);
        } else if (Egl.eq(conError, "Y")) {
            signal("CON-NO-SETFOCUS");
            enableVerify(true);
        }
    }

    private static void put(char[] a, int index, char c) {
        if (index >= 1 && index <= a.length) a[index - 1] = c;
    }

    private void conError(String text) {
        addError(consist, text);
        conError = "Y";
        moveMsg();
    }

    /** ERROR-MESSAGE-OCCR[ERROR-CNT] as a whole */
    private void addError(String whole) {
        errorCnt = Egl.smallint(errorCnt + 1);
        if (errorCnt >= 1 && errorCnt <= CARS) errorOccr[(int) errorCnt - 1] = Egl.fit(whole, 32);
    }

    /** ER-CAR-NO (4) and ER-DESC (28) of ERROR-MESSAGE-OCCR[ERROR-CNT] */
    private void addError(String carNumber, String desc) {
        errorCnt = Egl.smallint(errorCnt + 1);
        if (errorCnt >= 1 && errorCnt <= CARS) errorOccr[(int) errorCnt - 1] = Egl.fit(Egl.pad(carNumber, 4) + Egl.pad(desc, 28), 32);
    }

    private void enableVerify(boolean on) {
        verifyEnabled = on;
    }

    private void enableReset(boolean on) {
        resetEnabled = on;
    }

    /** a watched trigger field written ("Y") */
    private void signal(String field) {
        signals.add(field);
    }

    /** the field events after a statement group returns: the boxes it opens, and OR-ERROR-PROMPT's VHYT12IS-ORIENT */
    private List<String> afterGroup() {
        List<String> boxes = new ArrayList<>();
        for (String s : List.copyOf(signals)) {
            switch (s) {
                case "CON-HAS-CAR-PROMPT" -> boxes.add(CON_HAS_CARS);
                case "CAR-IN-CON-PROMPT" -> boxes.add(CARS_IN_CON);
                case "CAR-ERROR-PROMPT" -> boxes.add(CAR_ERROR);
                case "CAR-MOVED-PROMPT" -> boxes.add(CAR_MOVED);
                case "OR-ERROR-PROMPT" -> finalMessage = "Orientation for end car is not valid, Please correct.  Cannot identify train.";
                default -> { }
            }
        }
        signals.clear();
        return boxes;
    }

    private void clearWork() {
        Arrays.fill(carNo, "");
        Arrays.fill(lftOr, "");
        Arrays.fill(car, "");
        Arrays.fill(rgtOr, "");
        Arrays.fill(carCurrLoc, "");
        Arrays.fill(conNo, "");
        Arrays.fill(partInd, "");
        Arrays.fill(homeYrd, "");
        consist = "";
        currLoc = "";
        conSize = 0;
        conNoX = 0;
    }

    /** set VHYT12IW-MSG empty */
    private void clearMsg() {
        finalMessage = "";
        promptMsg = "";
        promptMsgA = "";
        Arrays.fill(errorOccr, "");
        errorCnt = 0;
    }

    /** VHYT12IW-MSG.FINAL-MSG = " ": the work area MOVE-MSG builds in (it starts blank there anyway); FINAL-MESSAGE keeps its text */
    private void clearFinalMsg() {
        // nothing outside MOVE-MSG reads FINAL-ERROR-MSG
    }

    private boolean urcOk() {
        long u = programs.urc();
        return u == 0 || u == 4;
    }

    private static boolean numeric(String s) {
        String t = Egl.rtrim(s == null ? "" : s);
        return !t.isEmpty() && t.chars().allMatch(Character::isDigit);
    }

    private String aText(int k, String field) {
        return k >= 1 && k <= A_ROWS ? aData.text("dataRow[" + k + "]." + field) : "";
    }

    private long aNum(int k, String field) {
        return k >= 1 && k <= A_ROWS ? aData.num("dataRow[" + k + "]." + field) : 0;
    }

    // ---- what the window shows -----------------------------------------------------------------------------------

    public List<Car> cars() {
        List<Car> out = new ArrayList<>();
        for (int k = 1; k <= CARS; k++) {
            String button = (Egl.pad(lftOr[k - 1], 1) + Egl.pad(car[k - 1], 4) + Egl.pad(rgtOr[k - 1], 1)).strip();
            if (button.isEmpty() && Egl.blank(carNo[k - 1])) continue;
            out.add(new Car(k, button, Egl.rtrim(carColor[k - 1]), (Egl.pad(conNo[k - 1], 3) + Egl.pad(partInd[k - 1], 2)).strip(),
                    Egl.rtrim(conColor[k - 1]), Egl.rtrim(carCurrLoc[k - 1]).strip(), Egl.rtrim(homeYrd[k - 1])));
        }
        return out;
    }

    public String consist() {
        return Egl.rtrim(consist);
    }

    public String finalMessage() {
        return Egl.rtrim(Egl.fit(finalMessage, 320)).strip();
    }

    /** VHYT12IW-MSG.PROMPT-MSG, the text of CON-HAS-CARS */
    public String promptMessage() {
        return Egl.rtrim(Egl.fit(promptMsg, 100)).strip();
    }

    public boolean verifyEnabled() {
        return verifyEnabled;
    }

    public boolean resetEnabled() {
        return resetEnabled;
    }
}
