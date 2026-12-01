package com.bart.maris.rules.yardtracking;

import com.bart.maris.rules.Backend;
import com.bart.maris.rules.Egl;
import com.bart.maris.rules.Programs;
import com.bart.maris.rules.Rec;
import java.util.ArrayList;
import java.util.List;

/**
 * Changing a car's orientation (old VHYT13I). Translated from VHYT13IS-LOAD-DATA, VHYT13IS-GET-INDEX, VHYT13IS-GET-ORIEN,
 * VHYT13IS-VALID, VHYT13IS-CHANGE, VHYT13IS-UPDATE, VHYT13IS-UPDATE-2 and VHYT13IS-RELOAD.
 *
 * <p>Kept as the screen had it: VHYT13A, VHYT13B and VHYT13E are not followed by XXA0IS-CHECK_EXT, so a call that does
 * not go through carries on with what the records held (XDCONTROL included); VHYT13E's return code is not looked at at
 * all; when a car was passed in, the opening list leaves CAR-AND-ORIEN blank until the car list selects it.
 */
public final class OrientationRules {
    public static final String NO_CAR = "Yard or sub loc has no car";
    public static final String NOT_UPDATED = "Error - orientation not updated.";

    private final Programs programs;
    public final ScreenMessage message = new ScreenMessage();
    private final Rec aCrit = new Rec("VHYT13A_CRIT"), aData = new Rec("VHYT13A_DATA");
    private final Rec bCrit = new Rec("VHYT13B_CRIT"), bData = new Rec("VHYT13B_DATA");

    // VHYT13IW-PASSVALUE: YRD-TRKG-YRD (4), YRD-SUB-LOC (10), CAR-NO (4), TERM-LAST-UPD (15)
    private final String yard, track, passedCar, terminal;
    /** VHYT13IW: CAR-AND-ORIEN (6: LFT-OR, CAR-NO, RGT-OR), CAR-INDEX, ORIEN-INDEX, INIT-CAR-INDEX (smallint) */
    private String carAndOrien = "";
    private long carIndex, orienIndex, initCarIndex;
    /** VHYT13IW-TRIGGER */
    private long rowCnt;
    private String updateSw = "";
    /** VHYT13IW-MSG.FINAL-MESSAGE (100) */
    private String finalMessage = "";
    /** Change's state (pbChange): enabled by ENABLE-CHANGE, disabled by DISABLE-CHANGE */
    private boolean canChange;

    public OrientationRules(Backend backend, String yard, String track, String car, String terminal) {
        this.programs = new Programs(backend);
        this.yard = Egl.fit(yard, 4);
        this.track = Egl.fit(track, 10);
        this.passedCar = Egl.fit(car, 4);
        this.terminal = Egl.fit(terminal, 15);
    }

    /** the window opens: VHYT13IS-LOAD-DATA, then (a car found) the car list selects INIT-CAR-INDEX and the mark list ORIEN-INDEX */
    public void open() {
        finalMessage = "";
        rowCnt = 0;
        carAndOrien = "";
        carIndex = orienIndex = initCarIndex = 0;
        aData.clear();
        updateSw = "N";
        aCrit.set("yrdTrkgYrd", yard);
        aCrit.set("yrdSubLoc", track);
        programs.call("VHYT13A", aCrit, aData);
        long urc = programs.urc();
        if (urc == 0 || urc == 4) {
            if (Egl.eq(aData.text("carFound"), "Y")) {
                rowCnt = Egl.smallint(programs.rowCount());
                if (!Egl.blank(passedCar)) {
                    findCar();
                } else {
                    carAndOrien = carAndOr(1);
                    initCarIndex = 1;
                }
            }
        } else if (urc == 100) {
            finalMessage = NO_CAR;
        } else {
            message.fromControl(programs);                                   // LOAD-DATA returns; the window still opens
        }
        if (Egl.eq(aData.text("carFound"), "Y")) {                          // the car list's rows: it selects INIT-CAR-INDEX
            carIndex = initCarIndex;
            getOrientation();
            choose(orienIndex);
        }
    }

    /** VHYT13IS-GET-INDEX: the passed car's row (else 1) */
    private void findCar() {
        long x = 1;
        int steps = 0;
        while (x <= rowCnt) {
            if (++steps > 1_000_000) throw new IllegalStateException("the screen logic did not finish (loop)");
            if (Egl.eq(aText(x, "carAndOr.carNo"), passedCar)) {
                initCarIndex = x;
                x = Egl.smallint(rowCnt + 1);
            }
            x = Egl.smallint(x + 1);
        }
        if (initCarIndex == 0) initCarIndex = 1;
    }

    /** VHYT13IS-GET-ORIEN for the car at CAR-INDEX: VHYT13B, its two marks */
    private void getOrientation() {
        bCrit.set("carNo", Egl.fit(aText(carIndex, "carAndOr.carNo"), 4));
        carAndOrien = carAndOr(carIndex);
        programs.call("VHYT13B", bCrit, bData);
        long urc = programs.urc();
        if (urc == 0 || urc == 4) {
            bData.set("dataRow[1].vagenOrientation", Egl.fit(bData.text("lftOrientationCd"), 1));
            bData.set("dataRow[2].vagenOrientation", Egl.fit(bData.text("rgtOrientationCd"), 1));
            orienIndex = Egl.blank(lftOr()) ? 2 : 1;
        } else {
            message.fromControl(programs);
        }
    }

    /** the mark list selects a row: VHYT13IS-VALID, which enables or disables Change */
    public void choose(long index) {
        orienIndex = Egl.smallint(index);
        finalMessage = "";
        String mark = mark(orienIndex);
        if (Egl.blank(mark)) return;
        if (Egl.eq(mark, lftOr()) || Egl.eq(mark, rgtOr())) {
            if (Egl.eq(updateSw, "Y") || Egl.eq(updateSw, "X")) {
                updateSw = Egl.eq(updateSw, "X") ? "N" : "X";
                finalMessage = Egl.fit(Egl.pad("Orientation for car ", 20) + Egl.pad(carNo(), 4) + Egl.pad(" is updated. ", 76), 100);
            } else {
                finalMessage = "Select new orientation for car. ";
            }
            canChange = false;
        } else {
            finalMessage = " Press CHANGE button to change the orientation. ";
            canChange = true;
        }
    }

    /** Change (only while enabled): VHYT13IS-CHANGE; true when it updated the mark (UPDATE-SW "Y") */
    public boolean change() {
        if (!canChange) return false;
        Rec eCrit = new Rec("VHYT13E_CRIT"), eData = new Rec("VHYT13E_DATA");
        eCrit.set("vagenOrientation", Egl.blank(lftOr()) ? rgtOr() : lftOr());
        eCrit.set("carNo", carNo());
        programs.call("VHYT13E", eCrit, eData);
        if (Egl.eq(eCrit.text("dbNotChg"), "Y")) {
            if (Egl.eq(eCrit.text("carInCon"), "Y") && !Egl.eq(eCrit.text("endCarInd"), "N")) {
                finalMessage = "Car is an end car. can not be changed.";   // its DISABLE-CHANGE: see canChange()
            } else {
                update();
            }
        } else {
            finalMessage = "Car not Updated.  Data base has changed - Car orientation not same.";
        }
        return Egl.eq(updateSw, "Y");
    }

    /** VHYT13IS-UPDATE: VHYT13C, then VHYT13IS-UPDATE-2: VHYT13D and VHYT13IS-RELOAD */
    private void update() {
        Rec cCrit = new Rec("VHYT13C_CRIT"), cData = new Rec("VHYT13C_DATA");
        cCrit.set("yrdTrkgYrd", Egl.fit(yard, 3));
        cCrit.set("yrdSubLoc", track);
        cData.set("termLastUpd", terminal);
        cCrit.set("carNo", carNo());
        cData.set("vagenOrientation", mark(orienIndex));
        programs.call("VHYT13C", cCrit, cData);
        if (!written()) return;
        Rec dCrit = new Rec("VHYT13D_CRIT"), dData = new Rec("VHYT13D_DATA");
        dData.set("termLastUpd", terminal);
        dCrit.set("carNo", carNo());
        dData.set("vagenOrientation", mark(orienIndex));
        programs.call("VHYT13D", dCrit, dData);
        if (written()) reload();
        updateSw = "Y";
    }

    /** the URC check after VHYT13C / VHYT13D: false (and the message) when it did not write */
    private boolean written() {
        long urc = programs.urc();
        if (urc == 0 || urc == 4) return true;
        if (urc == 100) finalMessage = NOT_UPDATED;
        else message.fromControl(programs);
        return false;
    }

    /** VHYT13IS-RELOAD: the track's cars again, the same row chosen */
    private void reload() {
        rowCnt = 0;
        aData.clear();
        aCrit.set("yrdTrkgYrd", yard);
        aCrit.set("yrdSubLoc", track);
        programs.call("VHYT13A", aCrit, aData);
        long urc = programs.urc();
        if (urc == 0 || urc == 4) {
            if (Egl.eq(aData.text("carFound"), "Y")) {
                rowCnt = Egl.smallint(programs.rowCount());
                carAndOrien = carAndOr(carIndex);
            }
        } else if (urc == 100) {
            finalMessage = NO_CAR;
        } else {
            message.fromControl(programs);
        }
    }

    private static boolean inRows(long i) {
        return i >= 1 && i <= 600;
    }

    private String aText(long i, String field) {
        return inRows(i) ? aData.text("dataRow[" + i + "]." + field) : "";
    }

    /** VHYT13A_DATA.CAR-AND-OR[i]: LFT-OR (1), CAR-NO (4), RGT-OR (1) */
    private String carAndOr(long i) {
        if (!inRows(i)) return "";
        return Egl.rtrim(Egl.pad(aText(i, "carAndOr.lftOr"), 1) + Egl.pad(aText(i, "carAndOr.carNo"), 4) + Egl.pad(aText(i, "carAndOr.rgtOr"), 1));
    }

    /** VHYT13B_DATA.VAGen_ORIENTATION[i] (out of 1..2: blank) */
    private String mark(long i) {
        return i >= 1 && i <= 2 ? bData.text("dataRow[" + i + "].vagenOrientation") : "";
    }

    private String lftOr() {
        return Egl.sub(carAndOrien, 6, 1, 1);
    }

    private String carNo() {
        return Egl.rtrim(Egl.sub(carAndOrien, 6, 2, 5));
    }

    private String rgtOr() {
        return Egl.sub(carAndOrien, 6, 6, 6);
    }

    /** the cars as the car list shows them (VHYT13A_DATA.CAR-AND-OR, ROW-CNT rows) */
    public List<String> cars() {
        List<String> out = new ArrayList<>();
        for (long i = 1; i <= rowCnt; i++) out.add(carAndOr(i));
        return out;
    }

    /** the two marks the mark list shows */
    public List<String> marks() {
        return List.of(mark(1).strip(), mark(2).strip());
    }

    /** the index (1 or 2) of a mark the list shows, or -1 */
    public int markIndex(String want) {
        int idx = -1;
        for (int i = 1; i <= 2; i++) if (!want.isEmpty() && mark(i).strip().equals(want)) idx = i;
        return idx;
    }

    public String car() {
        return carNo().strip();
    }

    /** the car's current mark: LFT-OR, else RGT-OR */
    public String current() {
        return Egl.blank(lftOr()) ? rgtOr().strip() : lftOr().strip();
    }

    /**
     * Change's state as the last mark chosen left it. The old service read the button's state only after a mark was chosen,
     * so the DISABLE-CHANGE that Change itself sets for an end car is not reflected (kept).
     */
    public boolean canChange() {
        return canChange;
    }

    public String finalMessage() {
        return Egl.rtrim(finalMessage).strip();
    }
}
