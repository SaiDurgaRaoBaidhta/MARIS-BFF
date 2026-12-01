package com.bart.maris.rules.consist;

import com.bart.maris.rules.Backend;
import com.bart.maris.rules.Egl;
import com.bart.maris.rules.Programs;
import com.bart.maris.rules.Rec;
import java.util.List;

/**
 * Move a car that is not in a consist to another location (old VHCY01I, Change Yard). Translated from VHCY01IS-CLEAR,
 * VHCY01IS-GET-DATA, VHCY01IS-GET-CAR (with getCarNo), VHCY01IS-SW, VHCY01IS-SW-UPDATE, VHCY01IS-VAL-YRD,
 * VHCY01IW-VAL-LOC, VHCY01IS-VAL-YT, VHCY01IS-VALIDATE, VHCY01IS-UPDATE-X and VHCY01IS-CLEAR-X, wired as the screen's
 * connections wired them: opening runs CLEAR then GET-DATA (VHCY1A1, the locations), leaving the car box runs GET-CAR
 * (VHCY1A4), leaving the new location box runs SW, Update runs SW-UPDATE, and its RUN-UPDATE trigger runs UPDATE-X
 * (VHCY1A3, the move).
 *
 * <p>One thing the screen's connections did is kept: the terminal id (VH01A01_DATA.TERM-ID) is two-way connected to
 * VHVM1A1_DATA / VHVM1A2_DATA.TERM-LAST-UPD, so CLEAR blanking those records blanks it, and the VHVM1A2 look-up before
 * the move sets it to that program's TERM-LAST-UPD, which is what VHCY1A3 is sent.
 */
public final class ChangeYardRules {
    public static final String ENTER_CAR = "Enter the Car Number";
    private static final List<String> NOT_ABC = List.of("D", "T", "M");
    private static final List<String> MOVABLE_TYPES = List.of("A2", "B2", "D1", "E1", "K1", "K2", "L1", "M1");

    private final Programs programs;
    private final Rec a1Crit = new Rec("VHCY1A1_CRIT"), a1Data = new Rec("VHCY1A1_DATA");
    private final Rec a4Crit = new Rec("VHCY1A4_CRIT"), a4Data = new Rec("VHCY1A4_DATA");
    private final Rec a2Crit = new Rec("VHCY1A2_CRIT"), a2Data = new Rec("VHCY1A2_DATA");
    private final Rec vm2Crit = new Rec("VHVM1A2_CRIT"), vm2Data = new Rec("VHVM1A2_DATA");
    private static final List<String> CHECKED_TYPES = List.of("A2", "B2", "C1", "C2", "D1", "E1", "L1", "M1", "K1", "K2");
    /** VH01A01_DATA.TERM-ID: blanked when the screen opens, then whatever VHVM1A2 hands back in TERM-LAST-UPD */
    private String termId = "";

    /** VH01A01_DATA.USER-GROUP (char 8); TERM-ID is blank once the screen has opened (see above) */
    private final String userGroup;
    /** VHVM1A2_CRIT: CAR-NO (4), CarText (6) */
    private String critCarNo = "", critCarText = "";
    /** VHVM1A1_DATA: CAR-NO (4), CURR-LOC (4, the New Location box), WHERE-IS-CAR (3) */
    private String carNo = "", newLoc = "", whereIsCar = "";
    /** VHCY01W-CON.CURRENT-LOC (6) */
    private String currentLoc = "";
    /** VHCY01W-MSG.MSG (87) */
    private String msg = "";
    /** VHCY01IW-PASSVALUE */
    private long counter, ndx;
    private String okRun = "", locError = "", noRun = "";
    /** Update_btn's state (connections: opening disables it, ENABLE-UPDATE enables, DISABLE-UPDATE / NO-RUN disable) */
    private boolean updateEnabled = true;
    private boolean moveCalled;

    public ChangeYardRules(Backend backend, String userGroup) {
        this.programs = new Programs(backend);
        this.userGroup = Egl.fit(userGroup, 8);
    }

    /** the window opens: VHCY01IS-CLEAR, VHCY01IS-GET-DATA, then Update is disabled */
    public void open() {
        msg = "";
        critCarNo = critCarText = "";
        carNo = newLoc = whereIsCar = "";
        currentLoc = "";
        a4Data.clear();
        // VHCY01IS-GET-DATA
        programs.call("VHCY1A1", a1Crit, a1Data);
        msg = ENTER_CAR;
        updateEnabled = false;
    }

    /** the car typed into its box (VHVM1A2_CRIT.CarText and VHVM1A1_DATA.CarText) */
    public void typeCar(String car) {
        critCarText = Egl.fit(car, 6);
    }

    /** the car box loses focus: VHCY01IS-GET-CAR */
    public void getCar() {
        currentLoc = "";                                                  // set VHCY01W-CON empty
        if (!Egl.blank(critCarText)) {
            String no = carNoOf(critCarText);
            critCarNo = no;
            carNo = no;
        }
        a4Crit.set("carNo", critCarNo);
        if (Egl.blank(critCarNo)) return;
        programs.call("VHCY1A4", a4Crit, a4Data);
        if (!callWentThrough()) return;
        long urc = programs.urc();
        if (urc == 0 || urc == 4 || urc == 100) {
            String type = a4Data.text("carType");
            if (NOT_ABC.stream().anyMatch(t -> Egl.eq(type, t))) {
                msg = "Car NOT moved.  Car type is not A,B,C";
                return;
            }
            if (MOVABLE_TYPES.stream().noneMatch(t -> Egl.eq(type, t))) return;
            // vgLib.findStr(SOFT_VER, 1, 4, "$") >= 0 holds whether or not "$" is found (it answers 0 or 1)
            critCarText = Egl.fit("$" + Egl.rtrim(critCarNo), 6);
            String currLoc = a4Data.text("currLoc");
            if (Egl.eq(a4Data.text("shopLocInd"), "Y") && Egl.eq(a4Data.text("transferTrkInd"), "N") && !Egl.eq(currLoc, "SW")) {
                currentLoc = Egl.fit(a4Data.text("yrdTrkgYrd"), 6);
                updateEnabled = false;
                msg = "Car NOT moved.  Car in the shop, Please call Shop Foreworker";
            } else if (Egl.eq(a4Data.text("yrdLocInd"), "Y") && Egl.eq(a4Data.text("transferTrkInd"), "N") && !Egl.eq(a4Data.text("yrdSubLoc"), "T-95")
                    && !Egl.eq(currLoc, "SW")) {
                currentLoc = Egl.fit(a4Data.text("yrdTrkgYrd"), 6);
                updateEnabled = false;
                msg = "Car NOT moved.  Car in the YRD, Please call TOWER Foreworker";
            } else if (!Egl.eq(a4Data.text("whereIsCar"), "CON") && !Egl.eq(a4Data.text("whereIsCar"), "SHP")) {
                msg = "Enter the Move To Yard or Location";
                updateEnabled = true;
                currentLoc = Egl.fit(currLoc, 6);
            } else {
                msg = "The car is either IN SERVICE or IN THE SHOP and cannot be moved";
                if (Egl.eq(a4Data.text("whereIsCar"), "CON")) {
                    // VHCY01W-CON.CON: CON-NO (3), DASH (1), NO-N (NUM 2)
                    currentLoc = Egl.fit(Egl.pad(a4Data.text("conNo"), 3) + "-" + Egl.zoned(Egl.num(a4Data.num("dashNo"), 2), 2), 6);
                }
                if (Egl.eq(a4Data.text("whereIsCar"), "SHP")) currentLoc = Egl.fit(currLoc, 6);
            }
        } else if (!Egl.blank(a4Data.text("currLoc")) && Egl.blank(a4Data.text("yrdSubLoc"))) {
            currentLoc = Egl.fit(a4Data.text("currLoc"), 6);
            updateEnabled = true;
        } else {
            msg = "Invaid Car";
        }
    }

    /** getCarNo: the car number in a car box ("$1234" or "1234") */
    static String carNoOf(String carText) {
        String tmp = Egl.pad(Egl.rtrim(carText), 6);
        return Egl.fit(tmp.startsWith("$") ? tmp.substring(1, 5) : tmp, 4);
    }

    /** XXA0IS-CHECK_EXT: XXEXT_CALL.URC 0 when the call went through */
    private boolean callWentThrough() {
        return Egl.eq(programs.errorCode, Programs.OK) || Egl.blank(programs.errorCode);
    }

    /** the new location typed into its box (VHVM1A1_DATA.CURR-LOC) */
    public void typeLocation(String location) {
        newLoc = Egl.fit(location, 4);
    }

    /** the new location box loses focus: VHCY01IS-SW */
    public void leaveLocation() {
        if (Egl.eq(newLoc, "SW")) {
            updateEnabled = false;
            msg = "Invalid New Location";
        } else {
            updateEnabled = true;
        }
    }

    /** Update clicked (nothing happens while the button is disabled): VHCY01IS-SW-UPDATE, then UPDATE-X on RUN-UPDATE */
    public void update() {
        if (!updateEnabled) return;
        if (Egl.blank(newLoc)) {
            msg = "Please enter new Location";
        } else if (Egl.eq(newLoc, "SW")) {
            msg = "INVALID YARD";
        } else if (validateYard()) {
            updateX();
        }
    }

    /** VHCY01IS-VAL-YRD; true when it set RUN-UPDATE */
    private boolean validateYard() {
        findLocation();
        if (ndx > 0) whereIsCar = locationTable(ndx);
        locError = "N";
        if (Egl.eq(a4Data.text("currLoc"), newLoc)) {                     // VHCY01IW-VAL-LOC
            locError = "Y";
            msg = "Cannot move to same location";
        }
        if (!Egl.eq(locError, "N")) return false;
        checkYardTrack();
        if (Egl.eq(a2Crit.text("sameYrd"), "Y") || Egl.eq(a2Crit.text("maxPos"), "Y")) return false;
        // VHCY01IS-VALIDATE: GET-CAR-X looks the car up again (VHVM1A2); its returns only leave VALIDATE / GET-CAR-X
        boolean valid = getCarX();
        if (valid) {
            if (Egl.blank(carNo)) {
                msg = " INVALID CAR NO ";
                okRun = " ";
            } else {
                findLocation();
            }
            if (Egl.eq(okRun, "Y")) {
                whereIsCar = locationTable(ndx);
                return true;
            }
            msg = "The Location You are Moving To is Not Valid";
        }
        return false;
    }

    /** VHCY01IS-GET-CAR-X: VHVM1A2 for the car; false when it set NO-VALID to "N" (the car cannot be moved) */
    private boolean getCarX() {
        programs.call("VHVM1A2", vm2Crit(), vm2Data);
        // VHVM1A2_DATA.TERM-LAST-UPD is two-way connected to VH01A01_DATA.TERM-ID: the terminal id now is the program's
        termId = Egl.fit(vm2Data.text("termLastUpd"), 15);
        if (!callWentThrough()) return true;
        long urc = programs.urc();
        String type = vm2Data.text("carType");
        if (urc == 0 || urc == 4 && CHECKED_TYPES.stream().anyMatch(t -> Egl.eq(type, t))) {
            String where = vm2Data.text("whereIsCar");
            if (Egl.eq(where, "CON") || Egl.eq(where, "SHP")) msg = "The car is either IN SERVICE or IN THE SHOP and cannot be moved";
            if (Egl.eq(where, "CON")) {
                currentLoc = Egl.fit(Egl.pad(vm2Data.text("conNo"), 3) + "-" + Egl.zoned(Egl.num(vm2Data.num("dashNo"), 2), 2), 6);
                return false;
            }
            if (Egl.eq(where, "SHP")) {
                currentLoc = Egl.fit(vm2Data.text("currLoc"), 6);
                return false;
            }
            return true;
        }
        msg = "Invaid Car";
        return false;
    }

    /** VHVM1A2_CRIT as GET-CAR left it: CAR-NO (4), CarText (6) */
    private Rec vm2Crit() {
        vm2Crit.set("carNo", critCarNo);
        vm2Crit.set("cartext", critCarText);
        return vm2Crit;
    }

    /** the COUNTER loop: OK-RUN "Y" and NDX the last VHCY1A1 location equal to the new location */
    private void findLocation() {
        counter = 1;
        okRun = "N";
        int steps = 0;
        while (counter <= a1Data.num("vagenIndex")) {
            if (++steps > 100_000) throw new IllegalStateException("the screen logic did not finish (loop)");
            if (Egl.eq(newLoc, locationAt(counter))) {
                ndx = Egl.num(counter, 3);
                okRun = "Y";
            }
            counter = Egl.num(counter + 1, 3);
        }
    }

    private String locationAt(long i) {
        return i >= 1 && i <= 200 ? a1Data.text("dataRow[" + i + "].loc") : "";
    }

    private String locationTable(long i) {
        return Egl.fit(i >= 1 && i <= 200 ? a1Data.text("dataRow[" + i + "].vagenTable") : "", 3);
    }

    /** VHCY01IS-VAL-YT: VHCY1A2 checks the new location's yard and its pseudo track room */
    private void checkYardTrack() {
        a2Crit.set("whereIsCarOld", a4Data.text("whereIsCar"));
        a2Crit.set("locOld", Egl.fit(a4Data.text("currLoc"), 3));
        a2Crit.set("carNo", Egl.fit(a4Data.text("carNo"), 4));
        a2Crit.set("locNew", Egl.fit(newLoc, 3));
        a2Crit.set("whereIsCarNew", whereIsCar);
        programs.call("VHCY1A2", a2Crit, a2Data);
        if (!callWentThrough()) return;
        long urc = programs.urc();
        if (urc != 0 && urc != 4) return;
        if (Egl.eq(a2Crit.text("sameYrd"), "Y")) {
            // VHCY01W-MSG.MSG-1: MSG-1-2 (36), MSG-1-3 (3), MSG-1-4 (31), MSG-1-5 (8)
            msg = Egl.fit(Egl.pad("Must use Yard Tracking function for", 36) + Egl.pad(a2Data.text("yrdTrkgYrdNew"), 3)
                    + Egl.pad(" to move car to new location, ", 31) + Egl.pad(newLoc, 8), 87);
        }
        if (Egl.eq(a2Crit.text("maxPos"), "Y")) {
            // VHCY01W-MSG.MSG-1-2-1: MSG-2-1 (11), MSG-2-2 (3), MSG-2-3 (46), MSG-2-4 (NUM 3), MSG-2-5 (7)
            msg = Egl.fit(Egl.pad("No room on ", 11) + Egl.pad(a2Crit.text("carNo"), 3) + Egl.pad(" Pseudo Track for new location (can only hold ", 46)
                    + Egl.zoned(Egl.num(a2Crit.num("maxPosn"), 3), 3) + Egl.pad(" cars).", 7), 87);
        }
    }

    /** VHCY01IS-UPDATE-X: VHCY1A3 moves the car */
    private void updateX() {
        Rec crit = new Rec("VHCY1A3_CRIT"), data = new Rec("VHCY1A3_DATA"), rows = new Rec("VHCY1A3_DATA_1");
        crit.set("carNo", carNo);
        crit.set("softVer", "");                                         // VHVM1A1_DATA.SOFT_VER: never filled on this screen
        data.set("currLoc", newLoc);
        data.set("termLastUpd", termId);
        data.set("userGroup", userGroup);
        crit.set("vehStat", Egl.fit(vm2Data.text("vehStat"), 6));
        data.set("whereIsCar", Egl.fit(vm2Data.text("whereIsCar"), 3)); // VHVM1A2_DATA's replaces VHVM1A1_DATA's
        moveCalled = true;
        programs.call("VHCY1A3", crit, data, rows);
        if (!callWentThrough()) return;
        long urc = programs.urc();
        if (urc != 0 && urc != 4) return;
        // MSG-2 (4), MSG-3 (4), MSG-4 (14), MSG-5 (6), MSG-6 (3), MSG-7 (10), MSG-8 (4), MSG-9 (3), MSG-10 (3), MSG-11 (6), MSG-12 (30)
        msg = Egl.fit(Egl.pad("CAR ", 4) + Egl.pad(carNo, 4) + Egl.pad(" CHANGED FROM ", 14) + Egl.pad(currentLoc, 6) + Egl.pad(" / ", 3)
                + Egl.pad(crit.text("yrdSubLocDel"), 10) + Egl.pad(" TO ", 4) + Egl.pad(newLoc, 3) + Egl.pad(" / ", 3)
                + Egl.pad(crit.text("yrdSubLocAdd"), 6) + Egl.pad(" ", 30), 87);
        // VHCY01IS-CLEAR-X
        carNo = newLoc = whereIsCar = "";
        critCarNo = critCarText = "";
        currentLoc = "";
        a4Data.clear();
        noRun = "Y";
        updateEnabled = false;
    }

    /** the car box: VHVM1A2_CRIT.CarText as GET-CAR left it */
    public String carText() {
        return Egl.rtrim(critCarText);
    }

    /** the Current Location box (VHCY01W-CON.CURRENT-LOC) */
    public String currentLocation() {
        return Egl.rtrim(currentLoc);
    }

    /** the Track box (VHCY1A4_DATA.YRD-SUB-LOC) */
    public String track() {
        return a4Data.text("yrdSubLoc");
    }

    /** the Position box (VHCY1A4_DATA.POSN-NO) */
    public String position() {
        return Long.toString(a4Data.num("posnNo"));
    }

    public boolean updateEnabled() {
        return updateEnabled;
    }

    /** the message line (VHCY01W-MSG.MSG) */
    public String message() {
        return Egl.rtrim(msg);
    }

    /** whether VHCY1A3 (the move) was called */
    public boolean moveCalled() {
        return moveCalled;
    }
}
