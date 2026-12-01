package com.bart.maris.rules.yardtracking;

import com.bart.maris.rules.Backend;
import com.bart.maris.rules.Egl;
import com.bart.maris.rules.Programs;
import com.bart.maris.rules.Rec;
import java.util.ArrayList;
import java.util.List;

/**
 * The shop car move (old VHYT03I) and its reason check (VHYT42I). Translated from VHYT03IS-INIT, VHYT03IS-INIT-S,
 * VHYT03IS-INIT-X, VHYT03IS-INIT-Y, VHYT03IS-CHECK-CAR, VHYT03IS-CK-LABEL, VHYT03IS-CHECK-LOC, VHYT03IS-GET-CAR,
 * VHYT03IS-FND-MOVE, VHYT03IS-FND-2CAR, VHYT03IS-FND-TOLOC, VGTT03IS-PRE-VAL, VHYT03IS-VAL-NEWL, VHYT03IS-PRE-UPD,
 * VH03IS-UPDATE, VHYT03IS-ONLY-MOVE (VHYT03G), VHYT03IS-BOTH-CHG (VHYT03H), VHYT03IS-CK-MSG, VHYT03IS-CK-MSGX, VHYT42IS
 * and VHYT03IS-VHYT42.
 *
 * <p>Kept as the screen had it: the car is checked before the reason codes are loaded, so the opening's first
 * FND-MOVE always finds no reason ("Reason cannot be blank ...", cleared again by INIT-S's FND-MOVE); choosing a new
 * location the first time only sets FIRST-SW, so VHYT03J (location occupied) is never called by one choice; the old
 * WHICH-GUI-FROM-X is never set, so the "car has moved" check always runs; XXMESSAGE (program errors) is not shown.
 */
public final class ShopMoveRules {
    public static final String REASON_BLANK = "Reason cannot be blank, please select valid reason";
    public static final String SELECT_REASON = "Please select a new reason code from the drop down";
    public static final String REASON_17 = "Reason code 17 must be changed.  Please select a new reason code from the drop down";
    private static final int ROWS = 200;

    private final Programs programs;
    private final Rec aCrit = new Rec("VHYT03A_CRIT"), aData = new Rec("VHYT03A_DATA");
    private final Rec bCrit = new Rec("VHYT03B_CRIT"), bData = new Rec("VHYT03B_DATA");
    private final Rec dCrit = new Rec("VHYT03D_CRIT"), dData = new Rec("VHYT03D_DATA");
    private final Rec eCrit = new Rec("VHYT03E_CRIT"), eData = new Rec("VHYT03E_DATA");
    private final Rec jCrit = new Rec("VHYT03J_CRIT"), jData = new Rec("VHYT03J_DATA");

    /** VH01A01_DATA: USER-GROUP (8), TERM-ID (15) */
    private final String userGroup, terminal;
    // VHYT10IW-PASSVALUE (what the map passes)
    private String p10CarNo, p10CarNo2, p10Yard, p10SubLoc, p10NewLoc, p10WhichGui;
    // VHYT03IW-PASSVALUE
    private final long posnFrom, posnTo;
    private long pvMoveCounter, pvCounter;
    // VHYT03IW
    private String carNo = "", yard = "", yrdSubLoc = "", newYardLoc = "", firstSw = "", moveSw = "", runJ = "";
    // VHYT03IW-CAR-DA
    private String daCarNo = "", daOrientation = "", daVehStat = "", daVehTi = "", daSubLoc = "", daFiller = "", daSubLocDesc = "";
    private String daYrd = "", daFillerX = "", daYrdDesc = "";
    private long daCounter, daMoveCounter;
    // VHYT03IW-CAR-DAX
    private String daxCarNo = "", daxSubLocSave = "", daxReasonX = "", daxNewLocX = "";
    /** VHYT03IW-CAR-SHIFT.CAR-SHIFT-SW (NUM 1) */
    private long carShift;
    // VHYT03IW-LABEL
    private String label1 = "", label2 = "";
    /** VHYT03IW-MESSAGE.ERROR-MESSAGE (100) */
    private String message = "";
    /** VHYT42IW.CONTINUE-UPDATE */
    private String continueUpdate = "";
    /** VHYT03IW-TRIGGER.OPEN-VHYT42I written (the reason check window opened) and VAGen_UPDATE */
    private boolean reasonCheckOpened;
    private String triggerUpdate = "";

    public ShopMoveRules(Backend backend, String userGroup, String terminal, String carNo, String yard, String subLoc, String newLoc, String carNo2,
                         String whichGui, long posnFrom, long posnTo) {
        this.programs = new Programs(backend);
        this.userGroup = Egl.fit(userGroup, 8);
        this.terminal = Egl.fit(terminal, 15);
        this.p10CarNo = Egl.fit(carNo, 4);
        this.p10CarNo2 = Egl.fit(carNo2, 4);
        this.p10Yard = Egl.fit(yard, 4);
        this.p10SubLoc = Egl.fit(subLoc, 10);
        this.p10NewLoc = Egl.fit(newLoc, 10);
        this.p10WhichGui = Egl.fit(whichGui, 8);
        this.posnFrom = Egl.smallint(posnFrom);
        this.posnTo = Egl.smallint(posnTo);
    }

    public record Choice(String code, String text) {}

    // ---- opening ------------------------------------------------------------------------------------------------

    /** VHYT03IS-INIT, then (its hasExecuted) VHYT03IS-INIT-S */
    public void open() {
        continueUpdate = "";
        message = "";
        p10WhichGui = "VHYT03I";
        if (Egl.eq(p10CarNo, "0000")) p10CarNo = "";
        carNo = p10CarNo;
        newYardLoc = p10NewLoc;
        daxSubLocSave = p10NewLoc;
        yard = p10Yard;
        yrdSubLoc = p10SubLoc;
        dData.clear();
        if (Egl.blank(carNo)) {
            message = "No car present at 'from location', please enter car number";
        } else {
            daCarNo = carNo;
            daxCarNo = carNo;
            checkCar();
        }
        // VHYT03IS-INIT-S
        programs.call("VHYT03A", aCrit, aData);
        if (!wentThrough()) return;
        long urc = programs.urc();
        if (urc != 0 && urc != 4 && urc != 100) return;
        aCrit.set("moveReasonCount", Egl.num(programs.rowCount(), 3));
        findReason();
        // VHYT03IS-INIT-X
        bCrit.set("yrdTrkgYrd", yard);
        programs.call("VHYT03B", bCrit, bData);
        if (!wentThrough() || !urcOk()) return;
        bCrit.set("locCounter", Egl.num(programs.rowCount(), 3));
        findLocation();
        // VHYT03IS-INIT-Y
        Rec fCrit = new Rec("VHYT03F_CRIT"), fData = new Rec("VHYT03F_DATA");
        fCrit.set("yrd", Egl.fit(yard, 3));
        programs.call("VHYT03F", fCrit, fData);
        if (!wentThrough() || !urcOk()) return;
        daYrd = Egl.fit(fCrit.text("yrd"), 3);
        daFillerX = " - ";
        daYrdDesc = Egl.fit(fData.text("yrdDesc"), 30);
    }

    /** the car box typed (CAR-DAX.CAR-NO) and left: VHYT03IS-CHECK-CAR */
    public void typeCar(String car) {
        daxCarNo = Egl.fit(car, 4);
        checkCar();
    }

    public String typedCar() {
        return Egl.rtrim(daxCarNo);
    }

    /** VHYT03IS-CHECK-CAR */
    private void checkCar() {
        if (Egl.eq(daxCarNo, "0000")) daxCarNo = "";
        if (Egl.blank(daxCarNo)) {
            message = "Please enter car number";
            return;
        }
        dCrit.set("yrdTrkgYrd", daYrd);
        dCrit.set("carNo", daxCarNo);
        dCrit.set("newYrdLoc", newYardLoc);
        if (Egl.blank(daYrd)) {
            dCrit.set("yrdTrkgYrd", Egl.fit(p10Yard, 3));
            daYrd = Egl.fit(p10Yard, 3);
        }
        programs.call("VHYT03D", dCrit, dData);
        if (!wentThrough()) return;
        long urc = programs.urc();
        if (urc == 0 || urc == 4) {
            checkLabel();
            checkLocation();
            getCar();
        } else if (urc == 100) {
            message = "Car not in Shop";
        }
    }

    /** VHYT03IS-CK-LABEL */
    private void checkLabel() {
        String shift = dData.text("shiftCarsCd");
        if (Egl.eq(shift, "SN") || Egl.eq(shift, "SO")) carShift = 1;
        else if (Egl.eq(shift, "NS") || Egl.eq(shift, "NO")) carShift = 2;
        else carShift = 0;
        if (Egl.eq(dData.text("biDirInsertInd"), "Y")) {
            label1 = Egl.pad("Insert car ", 10) + Egl.pad(daCarNo, 4) + Egl.pad(" ON ", 4);
            label2 = Egl.pad("END OF TRACK", 13) + Egl.pad(newYardLoc, 8);
        } else {
            label1 = "";
            label2 = "";
        }
        reasonMessages();
    }

    private void reasonMessages() {
        String reason = dData.text("moveReasonCdX.moveReasonCd");
        if (Egl.eq(reason, "17")) message = REASON_17;
        if (Egl.eq(reason, "GO")) message = SELECT_REASON;
    }

    /** VHYT03IS-CHECK-LOC */
    private void checkLocation() {
        daSubLoc = Egl.fit(dData.text("yrdSubLoc"), 10);
        daFiller = " - ";
        daSubLocDesc = Egl.fit(dData.text("yrdSubLocDesc"), 30);
        if (!Egl.eq(dData.text("yrdSubLoc"), yrdSubLoc)) {
            // ERROR-MESSAGE-1: FIELD-1 (4), CAR-NO (4), FIELD-2 (18), YRD-SUB-LOC-FROM (10), FIELD-3 (3), YRD-SUB-LOC-TO (10)
            message = Egl.pad("Car", 4) + Egl.pad(daxCarNo, 4) + Egl.pad(" has moved from ", 18) + Egl.pad(yrdSubLoc, 10) + Egl.pad("to ", 3)
                    + Egl.pad(dData.text("yrdSubLoc"), 10);
        }
    }

    /** VHYT03IS-GET-CAR: VHYT03E, the car's status and orientation */
    private void getCar() {
        eCrit.set("carNo", daxCarNo);
        programs.call("VHYT03E", eCrit, eData);
        if (!wentThrough()) return;
        long urc = programs.urc();
        if (urc == 0 || urc == 4) {
            daVehStat = Egl.fit(eData.text("vehStat"), 6);
            daVehTi = Egl.eq(eData.text("trainIncdInd"), "Y") ? "TI" : "";
            daOrientation = Egl.fit(eData.text("vagenOrientation"), 1);
            findReason();
            findSecondCar();
        } else if (urc == 100) {
            message = "Invalid Car No";
        }
    }

    /** VHYT03IS-FND-MOVE: the car's reason among VHYT03A's */
    private void findReason() {
        moveSw = "N";
        if (Egl.eq(message, REASON_BLANK)) message = "";
        String reason = dData.text("moveReasonCdX.moveReasonCd");
        long count = aCrit.num("moveReasonCount");
        pvMoveCounter = 1;
        int steps = 0;
        while (pvMoveCounter <= count) {
            if (++steps > 100_000) throw new IllegalStateException("the screen logic did not finish (loop)");
            if (!Egl.blank(reason)) {
                if (Egl.eq(reason, aText(pvMoveCounter, "moveReasonCd"))) daMoveCounter = pvMoveCounter;
                moveSw = "Y";
            }
            pvMoveCounter = Egl.num(pvMoveCounter + 1, 3);
        }
        if (Egl.eq(moveSw, "N")) {
            message = REASON_BLANK;
            pvMoveCounter = 0;
        }
        reasonMessages();
    }

    /** VHYT03IS-FND-2CAR: the new location occupied (the map's second car) */
    private void findSecondCar() {
        if (Egl.eq(moveSw, "N")) return;
        if (!Egl.blank(p10CarNo2)) {
            message = occupied("New location is occupied by Car No. ", p10CarNo2);
        }
    }

    /** ERROR-MESSAGE-3: MSG-3-1 (36), CAR-NO-3 (4), MSG-3-2 (3, blank) */
    private static String occupied(String text, String car) {
        return Egl.pad(text, 36) + Egl.pad(car, 4);
    }

    /** VHYT03IS-FND-TOLOC: the new location among VHYT03B's */
    private void findLocation() {
        long count = bCrit.num("locCounter");
        pvCounter = 1;
        int steps = 0;
        while (pvCounter <= count) {
            if (++steps > 100_000) throw new IllegalStateException("the screen logic did not finish (loop)");
            if (Egl.eq(newYardLoc, bText(pvCounter, "yrdSubLoc"))) daCounter = pvCounter;
            pvCounter = Egl.num(pvCounter + 1, 3);
        }
    }

    // ---- the window's choices -----------------------------------------------------------------------------------

    /** NRsnCD_Drpwn's selectedItem: the reason row goes to CAR-DAX.MOVE-REASON-X (nothing runs) */
    public void chooseReason(int row) {
        daxReasonX = Egl.fit(aRow(row), 47);
    }

    /** Drop-down_List2's selectedItem goes to NEW-YARD-LOC-X, and selectionIsValid runs VGTT03IS-PRE-VAL */
    public void chooseLocation(int row) {
        daxNewLocX = Egl.fit(bRow(row), 43);
        if (daMoveCounter == 0 || Egl.blank(daxReasonX)) return;
        // VHYT03IS-VAL-NEWL
        if (Egl.blank(daxNewLocX)) return;
        runJ = "";
        if (Egl.blank(firstSw)) {
            firstSw = "Y";
            return;
        }
        String newSub = Egl.sub(daxNewLocX, 43, 1, 10);
        if (Egl.eq(newSub, daxSubLocSave)) return;
        daxSubLocSave = Egl.fit(newSub, 10);
        jCrit.set("yrdSubLoc", Egl.fit(daxNewLocX, 10));
        jCrit.set("yrdTrkgYrd", Egl.fit(p10Yard, 3));
        programs.call("VHYT03J", jCrit, jData);
        if (!wentThrough()) return;
        long urc = programs.urc();
        if (urc == 0 || urc == 4) {
            message = occupied("New location is occupied by Car No. ", jData.text("dataRow[1].carNo"));
            runJ = "Y";
        } else if (urc == 100) {
            message = "";
            runJ = "Y";
        }
    }

    /** Radio_Button_Set1's selectionIndex: CAR-SHIFT-SW */
    public void chooseCompress(long sw) {
        carShift = Egl.num(sw, 1);
    }

    /** Update: VHYT03IS-PRE-UPD, then (its hasExecuted) VH03IS-UPDATE; true when the reason check window opened */
    public boolean update() {
        reasonCheckOpened = false;
        if (!Egl.blank(runJ)) p10CarNo2 = Egl.fit(jData.text("dataRow[1].carNo"), 4);
        String newReason = Egl.sub(daxReasonX, 47, 1, 4), oldReason = dData.text("moveReasonCdX.moveReasonCd");
        String daSubLocX = daSubLocX(), newLocX = Egl.rtrim(daxNewLocX);
        if (!Egl.blank(p10CarNo2)) {
            message = occupied("To location is occupied by Car No. ", p10CarNo2);
        } else if (Egl.eq(newReason, "17")) {
            message = REASON_17;
        } else if (Egl.blank(newReason)) {
            message = SELECT_REASON;
        } else if (Egl.eq(oldReason, newReason) && !Egl.eq(continueUpdate, "Y")) {
            reasonCheckOpened = true;
        } else if (!Egl.eq(oldReason, newReason) && (Egl.eq(daSubLocX, newLocX) || Egl.blank(newLocX))) {
            onlyReason();
        } else if (!Egl.eq(daSubLocX, newLocX) || posnFrom != posnTo) {
            move();
        } else {
            message = "Update action invalid since neither Reason nor Sub-Location has changed";
        }
        return reasonCheckOpened;
    }

    /** "Reason Is Not Changing": VHYT42IS, then VHYT03IS-VHYT42 clicks Update again (TRIGGER.UPDATE) */
    public void keepReason() {
        continueUpdate = "Y";
        triggerUpdate = "Y";
        update();
    }

    /** the compress direction a both-ends track needs (CAR-SHIFT-SW), or the message asking for it; -1 when asked */
    private long shift() {
        if (!Egl.eq(dData.text("biDirInsertInd"), "Y")) return 0;
        if (carShift != 0) return carShift;
        message = "Please select north or south in the compress box";
        return -1;
    }

    /** VHYT03IS-ONLY-MOVE: VHYT03G changes the reason only */
    private void onlyReason() {
        if (shift() < 0) return;
        Rec g = new Rec("VHYT03G_CRIT"), gData = new Rec("VHYT03G_DATA");
        g.set("moveReasonCd", dData.text("moveReasonCdX.moveReasonCd"));
        g.set("moveReasonCdNew", Egl.sub(daxReasonX, 47, 1, 4));
        g.set("yrdSubLoc", Egl.fit(daSubLocX(), 10));
        g.set("carNo", daxCarNo);
        g.set("posnNo", dData.num("posnNo"));
        g.set("posnNoS25", posnTo);
        g.set("posnNoTt", posnTo);
        g.set("posnNoTt1", posnTo);
        g.set("yrdTrkgYrd", Egl.fit(yard, 3));
        g.set("userGroup", userGroup);
        g.set("termId", terminal);
        programs.call("VHYT03G", g, gData);
        if (!wentThrough() || !(urcOk() || programs.urc() == 100)) return;
        if (!Egl.blank(g.text("errorSubLoc")) || !Egl.blank(g.text("errorMove")) || !Egl.blank(g.text("errorPosition"))) message = notUpdated();
        else message = "Update successful";
    }

    /** VHYT03IS-BOTH-CHG: VHYT03H moves the car (and changes the reason) */
    private void move() {
        long sw = shift();
        if (sw < 0) return;
        Rec h = new Rec("VHYT03H_CRIT"), hData = new Rec("VHYT03H_DATA"), h1 = new Rec("VHYT03H_DATA_1"), h2 = new Rec("VHYT03H_DATA_2");
        h.set("carShiftSw", sw);
        h.set("moveReasonCd", dData.text("moveReasonCdX.moveReasonCd"));
        h.set("moveReasonCdNew", Egl.sub(daxReasonX, 47, 1, 4));
        h.set("yrdSubLoc", daSubLoc);
        h.set("newYrdSubLoc", Egl.sub(daxNewLocX, 43, 1, 10));
        h.set("carNo", daxCarNo);
        h.set("posnNo", dData.num("posnNo"));
        h.set("posnNoS25", posnTo);
        h.set("posnNoTt", posnTo);
        h.set("posnNoTt1", posnTo);
        h.set("yrdTrkgYrd", Egl.fit(yard, 3));
        h.set("userGroup", userGroup);
        h.set("termId", terminal);
        programs.call("VHYT03H", h, hData, h1, h2);
        if (!wentThrough() || !(urcOk() || programs.urc() == 100)) return;
        if (!Egl.blank(h.text("errorSubLoc")) || !Egl.blank(h.text("errorMove")) || !Egl.blank(h.text("errorPosition"))) {
            message = notUpdated();
        } else if (!Egl.blank(h.text("errorPosnNewLoc"))) {
            String to = h.text("newYrdSubLoc");
            int cars = Egl.eq(to, "T-24") ? 5 : Egl.eq(to, "TS") ? 3 : Egl.eq(to, "3-N") ? 4 : 0;
            if (cars > 0) {
                // ERROR-MESSAGE-5: MSG-5-1 (32), then six CAR-NO-5-k (4) each followed by FILLER-5-k (1) up to the fifth
                StringBuilder s = new StringBuilder(Egl.pad("The new location is full - cars: ", 32));
                for (int k = 1; k <= 6; k++) {
                    s.append(Egl.pad(k <= cars ? h1.text("dataRow[" + k + "].carNo") : "", 4));
                    if (k <= 5) s.append(k <= Math.min(cars, 4) ? "," : " ");
                }
                message = s.toString();
            } else {
                // ERROR-MESSAGE-4: MSG-4-1 (4), CAR-NO-4 (4), MSG-4-2 (36)
                message = Egl.pad("Car ", 4) + Egl.pad(h1.text("dataRow[1].carNo"), 4) + Egl.pad(" is already present at New Location.", 36);
            }
        } else {
            message = "Update successful";
        }
    }

    /** ERROR-MESSAGE-2: MSG-1 (27), CAR-NO-1 (4), MSG-2 (13) */
    private String notUpdated() {
        return Egl.pad("Data base has changed.  Car ", 27) + Egl.pad(daxCarNo, 4) + Egl.pad("NOT updated", 13);
    }

    // ---- helpers -------------------------------------------------------------------------------------------------

    /** XXA0IS-CHECK_EXT: the call went through */
    private boolean wentThrough() {
        return Egl.eq(programs.errorCode, Programs.OK) || Egl.blank(programs.errorCode);
    }

    private boolean urcOk() {
        long u = programs.urc();
        return u == 0 || u == 4;
    }

    private String aText(long i, String field) {
        return i >= 1 && i <= ROWS ? aData.text("dataRow[" + i + "]." + field) : "";
    }

    private String bText(long i, String field) {
        return i >= 1 && i <= ROWS ? bData.text("dataRow[" + i + "]." + field) : "";
    }

    /** VHYT03A_DATA.DATA_ROW[i] as text: MOVE-REASON-CD (4), FILLER (3), MOVE-REASON-DESC (40) */
    private String aRow(long i) {
        return Egl.rtrim(Egl.pad(aText(i, "moveReasonCd"), 4) + Egl.pad(aText(i, "filler"), 3) + Egl.pad(aText(i, "moveReasonDesc"), 40));
    }

    /** VHYT03B_DATA.DATA_ROW[i] as text: YRD-SUB-LOC (10), FILLER (3), YRD-SUB-LOC-DESC (30) */
    private String bRow(long i) {
        return Egl.rtrim(Egl.pad(bText(i, "yrdSubLoc"), 10) + Egl.pad(bText(i, "filler"), 3) + Egl.pad(bText(i, "yrdSubLocDesc"), 30));
    }

    /** CAR-DA.YRD-SUB-LOC-X: YRD-SUB-LOC (10), FILLER (3), YRD-SUB-LOC-DESC (30) */
    private String daSubLocX() {
        return Egl.rtrim(Egl.pad(daSubLoc, 10) + Egl.pad(daFiller, 3) + Egl.pad(daSubLocDesc, 30));
    }

    private static List<Choice> choices(int count, java.util.function.LongFunction<String> row, int codeLength) {
        List<Choice> out = new ArrayList<>();
        for (int k = 1; k <= count; k++) {
            String r = row.apply(k);
            out.add(new Choice(r.substring(0, Math.min(codeLength, r.length())).strip(), r.strip()));
        }
        return out;
    }

    // ---- what the window shows -----------------------------------------------------------------------------------

    public List<Choice> reasons() {
        return choices((int) aCrit.num("moveReasonCount"), this::aRow, 4);
    }

    public List<Choice> locations() {
        return choices((int) bCrit.num("locCounter"), this::bRow, 10);
    }

    public long reasonRow() {
        return daMoveCounter;
    }

    public long locationRow() {
        return daCounter;
    }

    public String carNo() {
        return Egl.rtrim(daCarNo);
    }

    public String orientation() {
        return Egl.rtrim(daOrientation);
    }

    /** CAR-DA.VEH-STAT: VEH-STAT1 (6), VEH-STAT1-TI (2) */
    public String status() {
        return Egl.rtrim(Egl.pad(daVehStat, 6) + Egl.pad(daVehTi, 2));
    }

    public String location() {
        return daSubLocX();
    }

    /** CAR-DA.YRD-X: YRD (3), FILLER-X (3), YRD-DESCRIPTION (30) */
    public String yard() {
        return Egl.rtrim(Egl.pad(daYrd, 3) + Egl.pad(daFillerX, 3) + Egl.pad(daYrdDesc, 30));
    }

    /** VHYT03D_DATA.MOVE-REASON-CD-X: MOVE-REASON-CD (4), MOVE-FILLER (1), MOVE-REASON-DESC (40) */
    public String currentReason() {
        return Egl.rtrim(Egl.pad(dData.text("moveReasonCdX.moveReasonCd"), 4) + Egl.pad(dData.text("moveReasonCdX.moveFiller"), 1)
                + Egl.pad(dData.text("moveReasonCdX.moveReasonDesc"), 40));
    }

    public boolean compressAsked() {
        return Egl.eq(dData.text("biDirInsertInd"), "Y");
    }

    public List<String> label() {
        if (Egl.blank(label1) && Egl.blank(label2)) return List.of();
        return List.of(Egl.rtrim(label1), Egl.rtrim(label2));
    }

    public String message() {
        return Egl.rtrim(Egl.fit(message, 100)).strip();
    }
}
