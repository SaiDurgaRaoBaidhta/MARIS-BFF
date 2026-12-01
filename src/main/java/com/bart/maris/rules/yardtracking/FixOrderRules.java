package com.bart.maris.rules.yardtracking;

import com.bart.maris.rules.Backend;
import com.bart.maris.rules.Egl;
import com.bart.maris.rules.Programs;
import com.bart.maris.rules.Rec;
import java.util.ArrayList;
import java.util.List;

/**
 * Fix the order of cars on a track (old VHYT14I). Translated from VHYT14IS-LOAD-DATA, VHYT14IS-CHANGE, VHYT14IS-CHK-CARS,
 * VHYT14IS-CHK-CON-X (after) / VHYT14IS-CHK-C1-X (before), VHYT14IS-RE-ORDER, VHYT14IS-CAR-LOC, VHYT14IS-CAR-CON,
 * VHYT14IS-LOC-CON, VHYT14IS-GO-UPD, VHYT14IS-UPDATE (after) / VHYT14IS-UPDATE2 (before), VHYT14IS-ADD-HIS,
 * VHYT14IS-RESET-CON and VHYT14IS-RELOAD.
 *
 * <p>Kept as the screen had it: the program calls are not followed by XXA0IS-CHECK_EXT (a call that does not go through
 * carries on with the records as they were); a VHYT14B error other than URC 100 leaves "cars moved" off and the fix goes
 * on; VHYT14B's row count replaces the window's (ROW-CNT); a car clicked on the track (POSN-NO) selects it in the list but
 * leaves CAR1-INDEX 0; FINAL-MSG-5 is not cleared by the "inserted" message (it was blanked when Fix Order started).
 */
public final class FixOrderRules {
    public static final String NO_CAR = "Yard or sub loc has no car";
    public static final String DB_CHANGED = "Cars not moved.  Data base has changed - cars no longer in current positions. ";
    private static final int ROWS = 600;

    private final Programs programs;
    private final Rec aCrit = new Rec("VHYT14A_CRIT"), aData = new Rec("VHYT14A_DATA");

    // VHYT14IW-PASSVALUE: YRD-SUB-LOC (10), YRD-TRKG-YRD (4), TERM-LAST-UPD (15), POSN-NO (smallint)
    private final String yard, track, terminal;
    private long passedPosition;
    // VHYT14IW (smallints), POS[1..600], CON-NO-2 (3), SAVE-CAR-NO (4), SAVE-POSN-NO
    private long car1, car2, carx, firstCar, lastCar, moveToPos, beforeAfter, savePosnNo;
    private long[] pos = new long[ROWS];
    private String conNo2 = "", saveCarNo = "";
    /** VHYT14IW-X.INIT-CAR-INDEX */
    private long initCarIndex;
    // VHYT14IW-TRIGGER
    private long rowCnt;
    private String carMoved = "", updateSw = "";
    private String carReOrderInCon = "", carLocInCon = "", carInCon = "", locInCon = "";
    // VHYT14IW-MSG: FINAL-MESSAGE (100), WARNING-A (133), WARNING-B (166), WARNING-C (114)
    private String finalMessage = "", warningA = "", warningB = "", warningC = "";
    /** whether VHYT14D (renumbering) was called since the last {@link #change} began */
    private boolean renumbered;

    public FixOrderRules(Backend backend, String yard, String track, long position, String terminal) {
        this.programs = new Programs(backend);
        this.yard = Egl.fit(yard, 4);
        this.track = Egl.fit(track, 10);
        this.passedPosition = Egl.smallint(position);
        this.terminal = Egl.fit(terminal, 15);
    }

    public record Car(String car, long position, String pseudoTrain, boolean partial) {}

    /** VHYT14IS-LOAD-DATA */
    public void load() {
        finalMessage = "";
        rowCnt = 0;
        clearWork();
        aData.clear();
        aCrit.set("yrdTrkgYrd", yard);
        aCrit.set("yrdSubLoc", track);
        programs.call("VHYT14A", aCrit, aData);
        long urc = programs.urc();
        if (urc == 0 || urc == 4) {
            if (Egl.eq(aData.text("carFound"), "Y")) {
                rowCnt = Egl.smallint(programs.rowCount());
                if (passedPosition != 0) {
                    initCarIndex = passedPosition;
                    passedPosition = 0;
                } else {
                    initCarIndex = 1;
                    car1 = 1;
                }
                car2 = 1;
            }
        } else if (urc == 100) {
            finalMessage = NO_CAR;
        }
    }

    /** set VHYT14IW empty */
    private void clearWork() {
        car1 = car2 = carx = firstCar = lastCar = moveToPos = beforeAfter = savePosnNo = 0;
        pos = new long[ROWS];
        conNo2 = "";
        saveCarNo = "";
    }

    /** Fix Order with the two cars chosen (1-based list rows) and before (1) or after (2): VHYT14IS-CHANGE */
    public void change(long carIndex, long relativeIndex, boolean after) {
        car1 = Egl.smallint(carIndex);
        car2 = Egl.smallint(relativeIndex);
        beforeAfter = after ? 2 : 1;
        finalMessage = "";
        carReOrderInCon = carLocInCon = carInCon = locInCon = "";
        renumbered = false;

        saveCarNo = Egl.fit(carNo(car1), 4);
        savePosnNo = Egl.smallint(posnNo(car1));
        finalMessage = "";
        if (beforeAfter == 2) {
            carx = Egl.smallint(car2 + 1);
            if (car1 == car2) {
                finalMessage = "Car cannot be moved after itselt";
            } else if (carx == car1) {
                finalMessage = notMoved(" already present after car  ");
            } else {
                checkCars();
                if (Egl.eq(carMoved, "Y")) finalMessage = DB_CHANGED;
                else checkTrains(Egl.smallint(car2 + 1));
            }
        } else {
            if (car2 > 1) carx = Egl.smallint(car2 - 1);
            if (car1 == car2) {
                finalMessage = "Car cannot be moved before itselt";
            } else if (carx == car1) {
                finalMessage = notMoved(" already present before car  ");
            } else {
                checkCars();
                if (Egl.eq(carMoved, "Y")) finalMessage = DB_CHANGED;
                else checkTrains(car2 > 1 ? Egl.smallint(car2 - 1) : -1);
            }
        }
    }

    /** FINAL-MSG-1 (4), -2 (4), -3 (29), -4 (4), -5 (59) */
    private String notMoved(String middle) {
        return Egl.pad("Car ", 4) + Egl.pad(carNo(car1), 4) + Egl.pad(middle, 29) + Egl.pad(carNo(car2), 4) + Egl.pad(". Car not moved. ", 59);
    }

    /** VHYT14IS-CHK-CARS: the track still has the same cars in the same rows (VHYT14B) */
    private void checkCars() {
        Rec bCrit = new Rec("VHYT14B_CRIT"), bData = new Rec("VHYT14B_DATA");
        bCrit.set("yrdTrkgYrd", yard);
        bCrit.set("yrdSubLoc", track);
        carMoved = "N";
        programs.call("VHYT14B", bCrit, bData);
        long urc = programs.urc();
        if (urc == 0 || urc == 4) {
            rowCnt = Egl.smallint(programs.rowCount());
            long chk = 1;
            int steps = 0;
            while (chk <= rowCnt) {
                if (++steps > 1_000_000) throw new IllegalStateException("the screen logic did not finish (loop)");
                String b = chk >= 1 && chk <= ROWS ? bData.text("dataRow[" + chk + "].carAndOr.carNo") : "";
                if (Egl.eq(carNo(chk), b)) {
                    chk = Egl.smallint(chk + 1);
                } else {
                    chk = Egl.smallint(rowCnt + 1);
                    carMoved = "Y";
                }
            }
        } else if (urc == 100) {
            carMoved = "Y";
        }
    }

    /**
     * VHYT14IS-CHK-CON-X (after: the neighbour checked is the row after the relative car) and VHYT14IS-CHK-C1-X (before:
     * the row before it, only when there is one, {@code neighbour} -1 otherwise): pseudo trains that a move would un-make
     */
    private void checkTrains(long neighbour) {
        String con1 = conNo(car1), con2 = conNo(car2);
        if (!Egl.blank(con1) && !Egl.blank(con2)) {
            if (Egl.eq(con1, con2)) reOrder();
            else if (neighbour >= 0 && Egl.eq(conNo(neighbour), con2)) carLocation();
            else carInTrain();
        } else if (!Egl.blank(con1)) {
            carInTrain();
        } else if (!Egl.blank(con2) && neighbour >= 0 && Egl.eq(conNo(neighbour), con2)) {
            locationInTrain();
        } else {
            goUpdate();
        }
    }

    private boolean partial(long i) {
        return Egl.eq(aText(i, "partConInd"), "Y");
    }

    private boolean notPartial(long i) {
        return Egl.eq(aText(i, "partConInd"), "N");
    }

    /** VHYT14IS-RE-ORDER: both cars in the same pseudo train (WARNING-A: 61, 3, 38, 3, 28) */
    private void reOrder() {
        carReOrderInCon = "Y";
        boolean part = partial(car1);
        warningA = Egl.pad(part ? "Car being moved and new location are part of Partial Pseudo " : "Car being moved and new location are part of Complete Pseudo ", 61)
                + Egl.pad(conNo(car1), 3) + Egl.pad(part ? " If the car is moved,  Partial Pseudo " : " If the car is moved, Complete Pseudo ", 38)
                + Egl.pad(conNo(car1), 3) + Egl.pad(" will be un-made.  Continue?", 28);
        conNo2 = Egl.fit(conNo(car2), 3);
    }

    /** VHYT14IS-CAR-LOC: the car and the new place in different pseudo trains (WARNING-B: 43, 3, 45, 3, 37, 3, 1, 3, 28) */
    private void carLocation() {
        carLocInCon = "Y";
        String w1, w3, w5;
        if (partial(car1) && partial(car2)) {
            w1 = "Car being moved is part of Partial Pseudo ";
            w3 = " and new location is within Partial Pseudo ";
            w5 = " If the car is moved, Partial Pseudo ";
        } else if (partial(car1) && notPartial(car2)) {
            w1 = "Car being moved is part of Partial Pseudo ";
            w3 = " and new location is within Complete Pseudo ";
            w5 = " If the car is moved,  Pseudo Trains ";
        } else if (notPartial(car1) && partial(car2)) {
            w1 = "Car being moved is part of Complete Pseudo ";
            w3 = " and new location is within the Partial Pseudo ";
            w5 = " If the car is moved,  Pseudo Trains ";
        } else {
            w1 = "Car being moved is part of Complete Pseudo ";
            w3 = " and new location is within Complete Pseudo ";
            w5 = " If the car is moved,  Pseudo Trains ";
        }
        // WARN-B-7 is never set: it keeps what it had (blank)
        warningB = Egl.pad(w1, 43) + Egl.pad(conNo(car1), 3) + Egl.pad(w3, 45) + Egl.pad(conNo(car2), 3) + Egl.pad(w5, 37)
                + Egl.pad(conNo(car1), 3) + Egl.pad(Egl.sub(warningB, 166, 135, 135), 1) + Egl.pad(conNo(car2), 3) + Egl.pad(" will be un-made.  Continue?", 28);
        conNo2 = Egl.fit(conNo(car2), 3);
    }

    /** VHYT14IS-CAR-CON: the car being moved is in a pseudo train (WARNING-C: 43, 3, 37, 3, 28) */
    private void carInTrain() {
        carInCon = "Y";
        boolean part = partial(car1);
        warningC = Egl.pad(part ? "Car being moved is part of Partial Pseudo " : "Car being moved is part of Complete Pseudo ", 43) + Egl.pad(conNo(car1), 3)
                + Egl.pad(part ? " if the car is moved, Partial Pseudo " : " If the car is moved,  Pseudo Trains ", 37) + Egl.pad(conNo(car1), 3)
                + Egl.pad(" will be un-made.  Continue?", 28);
        conNo2 = "";
    }

    /** VHYT14IS-LOC-CON: the new place is inside a pseudo train (WARNING-C) */
    private void locationInTrain() {
        locInCon = "Y";
        boolean part = partial(car2);
        warningC = Egl.pad(part ? "    New location is within Partial Pseudo " : "   New location is within Complete Pseudo ", 43) + Egl.pad(conNo(car2), 3)
                + Egl.pad(part ? " if the car is moved, Partial Pseudo " : " If the car is moved,Complete Pseudo ", 37) + Egl.pad(conNo(car2), 3)
                + Egl.pad(" will be un-made.  Continue?", 28);
        conNo2 = Egl.fit(conNo(car2), 3);
    }

    /** the question a warning raised (in the old order of checking), or null */
    public String question() {
        if (Egl.eq(carReOrderInCon, "Y")) return Egl.rtrim(warningA);
        if (Egl.eq(carLocInCon, "Y")) return Egl.rtrim(warningB);
        if (Egl.eq(carInCon, "Y") || Egl.eq(locInCon, "Y")) return Egl.rtrim(warningC);
        return null;
    }

    /** the question answered yes: VHYT14IS-RESET-CON (VHYT14F un-makes the pseudo trains), then VHYT14IS-GO-UPD */
    public void resetTrains() {
        Rec fCrit = new Rec("VHYT14F_CRIT"), fData = new Rec("VHYT14F_DATA");
        fCrit.set("conNo", Egl.fit(conNo(car1), 3));
        fCrit.set("conNo2", conNo2);
        fCrit.set("yrdTrkgYrd", Egl.fit(yard, 3));
        fCrit.set("yrdSubLoc", track);
        fData.set("termLastUpd", terminal);
        programs.call("VHYT14F", fCrit, fData);
        long urc = programs.urc();
        if (urc == 0 || urc == 4) goUpdate();
    }

    /** VHYT14IS-GO-UPD */
    private void goUpdate() {
        renumber(beforeAfter == 2);
        if (Egl.eq(updateSw, "Y")) {
            String body = Egl.pad("Car ", 4) + Egl.pad(carNo(car1), 4)
                    + Egl.pad(beforeAfter == 2 ? " is  inserted  after  car  " : " is  inserted  before  car  ", 29) + Egl.pad(carNo(car2), 4);
            finalMessage = body + Egl.sub(finalMessage, 100, 42, 100);              // FINAL-MSG-5 keeps what it had
            reload();
        }
    }

    /** VHYT14IS-UPDATE (after) / VHYT14IS-UPDATE2 (before): new positions, VHYT14D per car, VHYT14C, VHYT14IS-ADD-HIS */
    private void renumber(boolean after) {
        if (car1 < car2) {
            firstCar = car1;
            lastCar = after ? car2 : Egl.smallint(car2 - 1);
            moveToPos = after ? car2 : Egl.smallint(car2 - 1);
            setPos(car1, 999);
            long loop = Egl.smallint(car1 + 1);
            while (after ? loop <= car2 : loop < car2) {
                setPos(loop, loop - 1);
                loop = Egl.smallint(loop + 1);
            }
        } else if (car1 > car2) {
            firstCar = after ? Egl.smallint(car2 + 1) : car2;
            lastCar = car1;
            moveToPos = after ? Egl.smallint(car2 + 1) : car2;
            setPos(car1, 999);
            long loop = after ? Egl.smallint(car2 + 1) : car2;
            while (loop < car1) {
                setPos(loop, loop + 1);
                loop = Egl.smallint(loop + 1);
            }
        }
        updateSw = "N";
        Rec dCrit = new Rec("VHYT14D_CRIT"), dData = new Rec("VHYT14D_DATA");
        dCrit.set("yrdTrkgYrd", yard);
        dCrit.set("yrdSubLoc", track);
        dData.set("termLastUpd", terminal);
        boolean up = car1 < car2;
        long u = up ? firstCar : lastCar;
        while (up ? u <= lastCar : u >= firstCar) {
            dCrit.set("carNo", Egl.fit(carNo(u), 4));
            dData.set("posnNo", Egl.smallint(pos(u)));
            renumbered = true;
            programs.call("VHYT14D", dCrit, dData);
            long urc = programs.urc();
            if (urc == 0 || urc == 4) {
                u = Egl.smallint(up ? u + 1 : u - 1);
                updateSw = "Y";
            } else {
                updateSw = "N";
                return;
            }
        }
        if (!Egl.eq(updateSw, "Y")) return;
        Rec cCrit = new Rec("VHYT14C_CRIT"), cData = new Rec("VHYT14C_DATA");
        cCrit.set("yrdTrkgYrd", Egl.fit(yard, 3));
        cCrit.set("yrdSubLoc", track);
        cData.set("posnNo", moveToPos);
        cCrit.set("posnNo", 999);
        programs.call("VHYT14C", cCrit, cData);
        long urc = programs.urc();
        if (urc != 0 && urc != 4) return;
        // VHYT14IS-ADD-HIS
        Rec eCrit = new Rec("VHYT14E_CRIT"), eData = new Rec("VHYT14E_DATA");
        eCrit.set("yrdTrkgYrd", Egl.fit(yard, 3));
        eCrit.set("yrdSubLoc", track);
        eCrit.set("carNo", saveCarNo);
        eData.set("posnNoPrev", savePosnNo);
        programs.call("VHYT14E", eCrit, eData);
    }

    /** VHYT14IS-RELOAD */
    private void reload() {
        rowCnt = 0;
        clearWork();
        aData.clear();
        aCrit.set("yrdTrkgYrd", yard);
        aCrit.set("yrdSubLoc", track);
        programs.call("VHYT14A", aCrit, aData);
        long urc = programs.urc();
        if (urc == 0 || urc == 4) {
            if (Egl.eq(aData.text("carFound"), "Y")) {
                rowCnt = Egl.smallint(programs.rowCount());
                initCarIndex = 0;
                car1 = 1;
                car2 = 1;
            }
        } else if (urc == 100) {
            finalMessage = NO_CAR;
        }
    }

    private void setPos(long i, long v) {
        if (i >= 1 && i <= ROWS) pos[(int) i - 1] = Egl.smallint(v);
    }

    private long pos(long i) {
        return i >= 1 && i <= ROWS ? pos[(int) i - 1] : 0;
    }

    private String aText(long i, String field) {
        return i >= 1 && i <= ROWS ? aData.text("dataRow[" + i + "]." + field) : "";
    }

    private String carNo(long i) {
        return aText(i, "carNo");
    }

    private String conNo(long i) {
        return aText(i, "conNo");
    }

    private long posnNo(long i) {
        return i >= 1 && i <= ROWS ? aData.num("dataRow[" + i + "].posnNo") : 0;
    }

    /** the window's list: ROW-CNT rows of VHYT14A_DATA */
    public List<Car> cars() {
        List<Car> out = new ArrayList<>();
        for (long i = 1; i <= rowCnt; i++) out.add(new Car(carNo(i).strip(), posnNo(i), conNo(i).strip(), partial(i)));
        return out;
    }

    public long rowCount() {
        return rowCnt;
    }

    public long selected() {
        return initCarIndex;
    }

    /** VHYT14IW-MSG.FINAL-MESSAGE, right-trimmed */
    public String message() {
        return Egl.rtrim(Egl.fit(finalMessage, 100));
    }

    public boolean renumbered() {
        return renumbered;
    }
}
