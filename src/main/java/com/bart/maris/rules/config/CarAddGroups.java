package com.bart.maris.rules.config;

import com.bart.maris.rules.Backend;
import java.time.Clock;

/**
 * Car configuration (old VHCF01I): Update, and Update on a car without trucks (ADD: both trucks and every part typed
 * are checked and built). Translated from VHCF01IS-UPDATE, VHCF01IS-ADD with VALID-0 (nothing blank; the measurement
 * ranges, G-GEO, then V2-DISC / V2-TM / V2-WHEEL), VALID-1 (V-TRUCK with EXP-TRKX / EXP-TRKY, then the part checks
 * V-AXLE .. V-BEAR, V-WHEEL here) and BUILD-1 (VHCF01F with VHCF01F_CRIT_X / _Y, then the car listed again).
 *
 * <p>Kept as the screen did it:
 * <ul>
 * <li>VALID-0 writes "-TM#3 serial is blank" through ER-SER-NO / ER-DESC (the other lines through the whole
 * ERROR-MESSAGE-OCCR); the disc, TM and wheel ranges are only checked when no serial is blank, VALID-0's AC check
 * skips V2-TM only for "NO ACTION SELECTED" (a blank action on an AC car is checked);</li>
 * <li>V2-DISC's piston messages show the anvil range (not the piston range) and leave DISC-MSG-2- / -2X / -4- / -4X
 * as the last anvil message left them; disc 4's piston message ends ") " (no "@", so MOVE-MSG runs it into the next
 * line);</li>
 * <li>V2-TM: the TIR-2C message is built but never stored (ER-DESC stays blank, ERROR-CNT still counts it); TMs 3 and
 * 4 are only checked when TMs 1 and 2 had no error; the labels' case differs per TM ("tir-B" for TM 1, "tir-b" for the
 * others, "mbtb-B" / "mbtb-b" likewise);</li>
 * <li>V2-WHEEL calls V-FLANGE for each wheel in range (FLANGE-SAVE times 10), the diameters only when no flange
 * failed;</li>
 * <li>V-TRUCK: SAVE-X-TRUCK-SER is an array of 2, so "on another car" saves the serial in both rows (and compares row
 * 1); truck Y's "on another car" does not save its stock number (truck X's does);</li>
 * <li>V-WHEEL calls V-FLANGE (with whatever FLANGE-SAVE holds) and, when the axle's wheel is found, wheels 4 and 6 go
 * into VHCF01H_DATA.WHEEL-SERIAL-04 / -06 instead of the working record;</li>
 * <li>BUILD-1: VHCF01F_CRIT_Y's L1-IND1 / M1-IND1 are not reset to "N"; VHCF01F is only called inside the truck Y
 * block; after it went through (URC 0 / 4) CLEARX runs twice (BUILD-1, then ADD), and ADD's DATABASE-SW check does nothing.</li>
 * </ul>
 */
public abstract class CarAddGroups extends CarPartCheckGroups {
    protected CarAddGroups(Backend backend, Clock clock) {
        super(backend, clock);
        group("VHCF01IS-UPDATE", this::update);
    }

    /** VHCF01IS-PRE-ON (CarOnGroups) */
    protected abstract void preOn();

    /** VHCF01IS-GEO (CarGeometryGroups) */
    protected abstract void geo();

    /** VHCF01IS-UPDATE: what Update does depends on the action and whether the car has trucks */
    protected void update() {
        IW_MSG.clear();
        IW_MSG.set("ERROR-CNT", 0);
        if (eq(IW.at("EMPL-NO"), " ") || eq(IW.at("LOC"), " ")) {
            IW_MSG.set("FINAL-MESSAGE", "PLEASE ENTER EMPLOYEE NO AND/OR  LOCATION");
        } else if ((action(NO_ACTION) && flaggedN("TRUCK-IS-FOUND")) || (action("        ") && flaggedN("TRUCK-IS-FOUND"))) {
            add();
        } else if (action(NO_ACTION) && flagged("TRUCK-IS-FOUND")) {
            IW_MSG.set("FINAL-MESSAGE", "CAR already has its components.  Please select another action option to update");
            IW_FLAG.set("DISABLE-UPDATE", "Y");
        } else if (action(SERIAL_OFF)) {
            off();
        } else if (action(SERIAL_ON)) {
            preOn();
        } else if (action(GEOMETRY)) {
            geo();
        }
    }

    /** VERIFY ERROR-CNT == 0 */
    private boolean noErrors() {
        return eq(IW_MSG.at("ERROR-CNT"), 0);
    }

    /** ERROR-CNT = ERROR-CNT + 1, and its value as a subscript */
    private int nextError() {
        increment(IW_MSG, "ERROR-CNT", 1);
        return n(IW_MSG.at("ERROR-CNT")).intValue();
    }

    /** VHCF01IS-ADD: both trucks and all their parts, checked (VALID-0, VALID-1) and built (BUILD-1) */
    protected void add() {
        IW_MSG.set("ERROR-CNT", 0);
        Q_DATA.set("REC-CNT", 0);
        IW_FLAG.set("CMPNT-STAT", "NONE");
        valid0();
        if (noErrors()) {
            valid1();
            if (noErrors() && flaggedN("INVALID-IND")) {
                build1();
                clearx();
                // if (VHCF01F_CRIT.DATABASE-SW != "Y") with an empty body
            } else if (flaggedN("INVALID-IND")) {
                moveMsg();
            }
        } else {
            moveMsg();
        }
    }

    /** VHCF01IS-VALID-0: no serial blank, then the measurements in their ranges (VHCF01P) */
    protected void valid0() {
        blankLine("X-TRUCK-SERIAL", "-X Truck serial is blank @ ");
        blankLine("Y-TRUCK-SERIAL", "-Y Truck serial is blank @ ");
        for (int i = 1; i <= 4; i++) blankLine("AXLE-SERIAL-0" + i, "-AXLE#" + i + " serial is blank @ ");
        if (noErrors()) {
            for (int i = 1; i <= 4; i++) blankLine("DISC-SERIAL-0" + i, "-DISC#" + i + " serial is blank @ ");
            blankLine("TM-SERIAL-01", "-TM#1 serial is blank @ ");
            blankLine("TM-SERIAL-02", "-TM#2 serial is blank @ ");
            if (eq(IW.at("TM-SERIAL-03"), "  ")) {
                int c = nextError();
                IW_MSG.set("ER-SER-NO", IW.at("TM-SERIAL-03"), c);
                IW_MSG.set("ER-DESC", "-TM#3 serial is blank @ ", c);
            }
            blankLine("TM-SERIAL-04", "-TM#4 serial is blank @ ");
        }
        if (noErrors()) gGeo();
        if (noErrors()) v2Disc();
        if (!(action(NO_ACTION) && eq(IW_SAVE.at("AC-DC-CD"), "AC"))) {
            if (noErrors()) v2Tm();
        }
        if (noErrors()) v2Wheel();
    }

    /** a blank serial: ERROR-MESSAGE-OCCR[ERROR-CNT + 1] = line */
    private void blankLine(String serial, String line) {
        if (!eq(IW.at(serial), "  ")) return;
        IW_MSG.set("ERROR-MESSAGE-OCCR", line, nextError());
    }

    /** VHCF01IS-VALID-1: the trucks, then each kind of part, while nothing is wrong */
    protected void valid1() {
        IW_MSG.set("FINAL-MESSAGE", " ");
        IW_MSG.set("ERROR-MESSAGE", " ");
        IW_MSG.set("ERROR-CNT", 0);
        for (String f : new String[] {"INVALID-TRUCK-X-Y", "INVALID-TRUCK-X", "INVALID-TRUCK-Y", "INVALID-AXLE-01", "INVALID-AXLE-02",
                "INVALID-AXLE-03", "INVALID-AXLE-04", "INVALID-DISC-01", "INVALID-DISC-02", "INVALID-DISC-03", "INVALID-DISC-04", "INVALID-TM-01",
                "INVALID-TM-02", "INVALID-TM-03", "INVALID-TM-04", "INVALID-IND"}) IW_FLAG.set(f, "N");
        vTruck();
        if (stillValid()) vAxle();
        if (stillValid()) vDisc();
        if (stillValid()) vTm();
        if (stillValid()) vWheel();
        if (stillValid()) vGear();
        if (stillValid()) vBear();
    }

    private boolean stillValid() {
        return flaggedN("INVALID-IND") && noErrors();
    }

    /** VHCF01IS-V-TRUCK: the two truck serials (VHCF01D through CK-SER) */
    protected void vTruck() {
        IW_FLAG.set("INVALID-IND", "N");
        IW_FLAG.set("TRUCK-X-IN-TABLE", "N");
        IW_FLAG.set("TRUCK-Y-IN-TABLE", "N");
        if (eq(IW.at("X-TRUCK-SERIAL"), IW.at("Y-TRUCK-SERIAL"))) {
            IW_MSG.set("FINAL-MESSAGE", "Truck X  serial is same as Truck Y.   Serial #s can not be the same.");
            IW_FLAG.set("INVALID-IND", "Y");
            return;
        }
        if (eq(IW.at("X-TRUCK-SERIAL"), IW_SAVE.at("SAVE-X-TRUCK-SER")) && ne(IW_SAVE.at("SAVE-X-TRUCK-SER"), "A-EXCEPT")) {
            IW_FLAG.set("TRUCK-X-IN-TABLE", "Y");
            IW_SAVE.set("SAVE-X-TRUCK-SER", "A-EXCEPT");
            IW_FLAG.set("CMPNT-STAT", "SURV");
            expTrkx();
        } else {
            D_CRIT.set("SERIAL-NO", IW.at("X-TRUCK-SERIAL"));
            D_CRIT.set("CMPNT-EQUIP-TYPE", "TRUCK");
            D_CRIT.set("POSN-CD", "X");
            ckSer();
            if (located("SRP")) {
                IW_MSG.set("FINAL-MESSAGE", "Truck X  serial has been scrapped.  Please re-enter the Serial #.");
                IW_FLAG.set("INVALID-IND", "Y");
            } else if (located("CAR")) {
                IW_MSG.set("FINAL-MESSAGE", "Truck X  serial is on another car.  Press update to continue or re-enter the Serial #.");
                IW_SAVE.set("SAVE-X-TRUCK-SER", IW.at("X-TRUCK-SERIAL"));
                IW_SAVE.set("SV-X-STOCK-NO", D_DATA.at("STOCK-NO"));
                IW_FLAG.set("INVALID-IND", "Y");
            } else if (located("DB")) {
                IW_SAVE.set("SV-X-STOCK-NO", D_DATA.at("STOCK-NO"));
                IW_FLAG.set("TRUCK-X-IN-TABLE", "Y");
            }
        }
        if (!flaggedN("INVALID-IND")) return;
        if (eq(IW.at("Y-TRUCK-SERIAL"), IW_SAVE.at("SAVE-Y-TRUCK-SER")) && ne(IW_SAVE.at("SAVE-Y-TRUCK-SER"), "A-EXCEPT")) {
            IW_FLAG.set("TRUCK-Y-IN-TABLE", "Y");
            IW_SAVE.set("SAVE-Y-TRUCK-SER", "A-EXCEPT");
            IW_FLAG.set("CMPNT-STAT", "SURV");
            expTrky();
        } else {
            D_CRIT.set("SERIAL-NO", IW.at("Y-TRUCK-SERIAL"));
            D_CRIT.set("CMPNT-EQUIP-TYPE", "TRUCK");
            D_CRIT.set("POSN-CD", "Y");
            ckSer();
            if (located("SRP")) {
                IW_MSG.set("FINAL-MESSAGE", "Truck Y  serial has been scrapped.  Please re-enter the Serial #.");
                IW_FLAG.set("INVALID-IND", "Y");
            } else if (located("CAR")) {
                IW_MSG.set("FINAL-MESSAGE", "Truck Y  serial is on another car.  Press update to continue or re-enter the Serial #.");
                IW_SAVE.set("SAVE-Y-TRUCK-SER", IW.at("Y-TRUCK-SERIAL"));
                IW_FLAG.set("INVALID-IND", "Y");
            } else if (located("DB")) {
                IW_SAVE.set("SV-Y-STOCK-NO", D_DATA.at("STOCK-NO"));
                IW_FLAG.set("TRUCK-Y-IN-TABLE", "Y");
            }
        }
    }

    /** VHCF01IW-FLAG.SERIAL-LOCATED == where */
    private boolean located(String where) {
        return eq(IW_FLAG.at("SERIAL-LOCATED"), where);
    }

    /** VHCF01IS-EXP-TRKX: truck X on another car, an exception row (VHCF01Q_DATA) */
    protected void expTrkx() {
        truckException("X", "SV-X-STOCK-NO");
    }

    /** VHCF01IS-EXP-TRKY: truck Y on another car, an exception row (VHCF01Q_DATA) */
    protected void expTrky() {
        truckException("Y", "SV-Y-STOCK-NO");
    }

    /** EXP-TRKX / EXP-TRKY (the same but for the truck) */
    private void truckException(String t, String stock) {
        increment(Q_DATA, "REC-CNT", 1);
        int r = n(Q_DATA.at("REC-CNT")).intValue();
        Q_DATA.set("EXCEPT-TYPE", "SURVEY-ADD", r);
        Q_DATA.set("EXCEPT-STAT", "ACTIVE", r);
        Q_DATA.set("CAR-NO", IW_01.at("CAR-NO"), r);
        Q_DATA.set("HOME-YRD", IW_SAVE.at("HOME-YRD"), r);
        Q_DATA.set("CMPNT-EQUIP-TYPE", "TRUCK", r);
        Q_DATA.set("STOCK-NO", IW_SAVE.at(stock), r);
        Q_DATA.set("CMPNT-SERIAL-NO", IW.at(t + "-TRUCK-SERIAL"), r);
        Q_DATA.set("POSN-CD", t + " ", r);
        Q_DATA.set("SERIAL-STAT", D_DATA.at("SERIAL-STAT"), r);
        Q_DATA.set("EMPL-NO", IW.at("EMPL-NO"), r);
        Q_DATA.set("SHOP-LOC", IW.at("LOC"), r);
        Q_DATA.set("CONFIG-CMPNT-STAT", "SURVEY", r);
        Q_DATA.set("TERM-LAST-UPD", "VHCF01Q", r);
        Q_DATA.set("MSG-01A", "TRUCK " + t + "-SERIAL # ");
        Q_DATA.set("MSG-SER-A", IW.at(t + "-TRUCK-SERIAL"));
        Q_DATA.set("MSG-02A", "is on another car.  ");
        Q_DATA.set("EXCEPT-TEXT", Q_DATA.at("MSG-ALL-A"), r);
    }

    /** VHCF01IS-V-WHEEL: each axle's two wheels: the one on the axle (CK-WHEEL, VHCF01H) or a new serial (G-W-SER) */
    protected void vWheel() {
        IW_FLAG.set("INVALID-IND", "N");
        J_DATA.set("SAVE-SERIAL-CNT", 0);
        for (int a = 1; a <= 4; a++) {
            int w1 = 2 * a - 1, w2 = 2 * a;
            if (eq(IW_FLAG.at("AXLE-0" + a + "-IN-TABLE"), "Y")) {
                H_CRIT.set("PARENT-SERIAL-NO", IW.at("AXLE-SERIAL-0" + a));
                H_CRIT.set("PARENT-STOCK-NO", IW_SAVE.at("SV-AXLE-0" + a + "-STOCK-NO"));
                H_CRIT.set("PARENT-EQUIP-TYPE", "AXLE");
                H_CRIT.set("CMPNT-EQUIP-TYPE", "WHEEL");
                axleWheel(w1, IW);
                axleWheel(w2, w2 == 4 || w2 == 6 ? H_DATA : IW);
            } else {
                gWSer();
                IW.set("WHEEL-SERIAL-0" + w1, J_DATA.at("WHEEL-SERIAL-NO"));
                gWSer();
                IW.set("WHEEL-SERIAL-0" + w2, J_DATA.at("WHEEL-SERIAL-NO"));
            }
        }
    }

    /** a wheel of an axle in the table: the one found goes into {@code found}.WHEEL-SERIAL-0w, else a new serial into the working record */
    private void axleWheel(int w, CarMem found) {
        H_CRIT.set("POSN-CD", w + " ");
        vFlange();
        ckWheel();
        if (eq(H_DATA.at("SERIAL-FOUND"), "Y")) {
            found.set("WHEEL-SERIAL-0" + w, H_DATA.at("CMPNT-SERIAL-NO"));
        } else {
            gWSer();
            IW.set("WHEEL-SERIAL-0" + w, J_DATA.at("WHEEL-SERIAL-NO"));
        }
    }

    // ---- the measurement ranges (VHCF01P_DATA) ------------------------------------------------------------------

    /**
     * a value out of its range: ER-SER-NO / ER-DESC[ERROR-CNT + 1] from the message record {@code msg} (DISC-MSG,
     * TM-MSG, WHEELX-MSG) built with the range {@code from} .. {@code to}; {@code full} also writes the "." and the
     * decimals (-2-, -2X, -4-, -4X); {@code store} false leaves ER-DESC as it was
     */
    private void rangeError(Object serial, String msg, String text, String from, String to, boolean full, String end, boolean store) {
        int c = nextError();
        IW_MSG.set("ER-SER-NO", serial, c);
        IW_MSG.set(msg + "-1", text);
        IW_PASSVALUE.set("VALID-FROM-X", P_DATA.at(from));
        IW_PASSVALUE.set("VALID-TO-X", P_DATA.at(to));
        IW_MSG.set(msg + "-2", IW_PASSVALUE.at("VALID-FROM-X"));
        if (full) {
            IW_MSG.set(msg + "-2-", ".");
            IW_MSG.set(msg + "-2X", IW_PASSVALUE.at("VALID-FROM-X"));
        }
        IW_MSG.set(msg + "-3", " - ");
        IW_MSG.set(msg + "-4", IW_PASSVALUE.at("VALID-TO-X"));
        if (full) {
            IW_MSG.set(msg + "-4-", ".");
            IW_MSG.set(msg + "-4X", IW_PASSVALUE.at("VALID-TO-X"));
        }
        IW_MSG.set(msg + "-5", end);
        if (store) IW_MSG.set("ER-DESC", IW_MSG.at(msg), c);
    }

    /** VHCF01IW.field < VHCF01P_DATA.from || VHCF01IW.field > VHCF01P_DATA.to */
    private boolean outOfRange(String field, String from, String to) {
        return cmp(IW.at(field), P_DATA.at(from)) < 0 || cmp(IW.at(field), P_DATA.at(to)) > 0;
    }

    /** VHCF01IS-V2-DISC: anvils, then pistons */
    protected void v2Disc() {
        for (int i = 1; i <= 4; i++) {
            if (outOfRange("DISC-" + i + "-ANVIL", "ANVIL-VALID-FROM", "ANVIL-VALID-TO")) {
                rangeError(IW.at("DISC-SERIAL-0" + i), "DISC-MSG", "-DISC #" + i + " anvil out of range: (", "ANVIL-VALID-FROM", "ANVIL-VALID-TO", true, ") @",
                        true);
            }
        }
        for (int i = 1; i <= 4; i++) {
            if (outOfRange("DISC-" + i + "-PISTON", "PISTON-VALID-FROM", "PISTON-VALID-TO")) {
                rangeError(IW.at("DISC-SERIAL-0" + i), "DISC-MSG", "-DISC #" + i + " piston out of range: (", "ANVIL-VALID-FROM", "ANVIL-VALID-TO", false,
                        i == 4 ? ") " : ") @", true);
            }
        }
    }

    /** VHCF01IS-V2-TM: each TM's TIR and MTBT readings A .. C (TMs 3 and 4 only when 1 and 2 were in range) */
    protected void v2Tm() {
        tmReadings(1);
        tmReadings(2);
        if (noErrors()) {
            tmReadings(3);
            tmReadings(4);
        }
    }

    private void tmReadings(int t) {
        for (String kind : new String[] {"TIR", "MTBT"}) {
            for (String c : new String[] {"A", "B", "C"}) {
                String range = "READ-" + kind + "-" + c + "-VALID-";
                if (!outOfRange("DC-READING-" + kind + "-" + t + c, range + "FROM", range + "TO")) continue;
                String label = (kind.equals("TIR") ? "tir-" : "mbtb-") + (c.equals("A") || (t == 1 && !(kind.equals("MTBT") && c.equals("C"))) ? c : c.toLowerCase());
                rangeError(IW.at("TM-SERIAL-0" + t), "TM-MSG", "-DC READ-" + label + " out of range: (", range + "FROM", range + "TO", true, ") @",
                        !(t == 2 && kind.equals("TIR") && c.equals("C")));
            }
        }
    }

    /** VHCF01IS-V2-WHEEL: the flanges (V-FLANGE for those in range), then the diameters */
    protected void v2Wheel() {
        for (int i = 1; i <= 8; i++) {
            if (outOfRange("FLANGE-" + i, "FLANGE-VALID-FROM", "FLANGE-VALID-TO")) {
                rangeError("WHEEL # 0" + i, "WHEELX-MSG", "-Flange out of range: (", "FLANGE-VALID-FROM", "FLANGE-VALID-TO", true, ") @", true);
            } else {
                IW_PASSVALUE.set("FLANGE-SAVE", IW.at("FLANGE-" + i));
                vFlange();
            }
        }
        if (!noErrors()) return;
        for (int i = 1; i <= 8; i++) {
            if (outOfRange("DIAMETER-" + i, "DIAMETER-VALID-FROM", "DIAMETER-VALID-TO")) {
                rangeError("WHEEL # 0" + i, "WHEELX-MSG", "-Diameter out of range: (", "DIAMETER-VALID-FROM", "DIAMETER-VALID-TO", true, ") @", true);
            }
        }
    }

    // ---- building the trucks (VHCF01F) ---------------------------------------------------------------------------

    private static final String[] IND_TYPES = {"C1", "C2", "A2", "B2", "D1", "E1", "K1", "K2", "L1", "M1"};

    /** VHCF01IS-BUILD-1: truck X's and truck Y's parts into VHCF01F_CRIT_X / _Y, VHCF01F, then the car listed again */
    protected void build1() {
        indicators(F_CRIT_X, IND_TYPES.length);
        F_CRIT_X.set("HOME-YRD", IW_SAVE.at("HOME-YRD"));
        if (ne(IW.at("X-TRUCK-SERIAL"), " ")) {
            truckCrit(F_CRIT_X, "X", 1, 1);
        }
        indicators(F_CRIT_Y, 8);
        F_CRIT_Y.set("HOME-YRD", IW_SAVE.at("HOME-YRD"));
        if (ne(IW.at("Y-TRUCK-SERIAL"), " ")) {
            truckCrit(F_CRIT_Y, "Y", 3, 5);
            F_CRIT.set("CURRENT-ACTION", "ADD");
            F_CRIT_X.set("CURRENT-ACTION", "ADD");
            F_CRIT_Y.set("CURRENT-ACTION", "ADD");
            call("VHCF01F", XDCONTROL, F_CRIT, F_CRIT_X, F_CRIT_Y, F_DATA, F_DATA_1);
            if (ne(F_CRIT.at("DATABASE-SW"), "Y")) {
                if (urcOk()) {
                    clearx();
                    list();
                    IW_MSG.set("FINAL-MESSAGE", "TRUCKS AND ITS COMPONENTS ARE BUILT");
                    IW_FLAG.set("DISABLE-UPDATE", "Y");
                    IW_FLAG2.set("LIST-ENABLE", "Y");
                } else {
                    xxMessage();
                }
            } else {
                IW_MSG.set("FINAL-MESSAGE", "Update not made, database error - sql code xxxx");
            }
        }
    }

    /** DATABASE-SW "N", every IND2 "Y", the first {@code resetInd1} IND1s "N", then the car type's IND1 "Y" */
    private void indicators(CarMem crit, int resetInd1) {
        crit.set("DATABASE-SW", "N");
        for (String t : IND_TYPES) crit.set(t + "-IND2", "Y");
        for (int i = 0; i < resetInd1; i++) crit.set(IND_TYPES[i] + "-IND1", "N");
        for (String t : new String[] {"K1", "K2", "L1", "M1"}) {
            if (eq(IW_SAVE.at("CAR-TYPE"), t)) { crit.set(t + "-IND1", "Y"); break; }
        }
        for (String t : new String[] {"C1", "C2", "A2", "B2", "D1", "E1"}) {
            if (eq(IW_SAVE.at("CAR-TYPE"), t)) { crit.set(t + "-IND1", "Y"); break; }
        }
    }

    /** one truck's block: axles / discs / TMs / gear boxes {@code a}, {@code a + 1}; wheels / bearings {@code w} .. {@code w + 3} */
    private void truckCrit(CarMem c, String t, int a, int w) {
        c.set("TRUCK-POSN-CD", t);
        for (String p : new String[] {"AXLE", "TM", "DISC"}) {
            c.set(p + "-POSN-CD-FR", a + " ");
            c.set(p + "-POSN-CD-TO", (a + 1) + " ");
        }
        c.set("WHEEL-POSN-CD-FR", w + " ");
        c.set("WHEEL-POSN-CD-TO", (w + 3) + " ");
        c.set("GEAR-POSN-CD-FR", a + " ");
        c.set("GEAR-POSN-CD-TO", (a + 1) + " ");
        c.set("BEAR-POSN-CD-FR", w + " ");
        c.set("BEAR-POSN-CD-TO", (w + 3) + " ");
        if (t.equals("X")) c.set("CURR-SCHD-PM-NO", IW_SAVE.at("CURR-SCHD-PM-NO"));
        c.set("CAR-NO", IW_01.at("CAR-NO"));
        c.set("EMPL-NO", IW.at("EMPL-NO"));
        c.set("SHOP-LOC", IW.at("LOC"));
        c.set("TRUCK-SERIAL-NO", IW.at(t + "-TRUCK-SERIAL"));
        for (int i = a; i <= a + 1; i++) {
            for (String p : new String[] {"AXLE", "DISC", "TM"}) {
                c.set(p + "-SERIAL-0" + i + "-F", IW.at(p + "-SERIAL-0" + i));
                c.set("SERIAL-LOCATED-" + p + "0" + i, IW.at("SERIAL-LOCATED-" + p + "0" + i));
            }
            F_DATA.set("DATE-BUILD-0" + i, IW_SAVE.at("DATE-BUILD-0" + i));
        }
        for (int j = w; j <= w + 3; j++) c.set("WHEEL-SERIAL-0" + j, IW.at("WHEEL-SERIAL-0" + j));
        c.set("TRUCK-IN-TABLE", IW_FLAG.at("TRUCK-" + t + "-IN-TABLE"));
        for (String p : new String[] {"AXLE", "DISC", "TM"}) {
            for (int i = a; i <= a + 1; i++) c.set(p + "-0" + i + "-IN-TABLE", IW_FLAG.at(p + "-0" + i + "-IN-TABLE"));
        }
        for (int i = a; i <= a + 1; i++) c.set("ADD-GEAR-0" + i, IW_FLAG.at("ADD-GEAR-0" + i));
        for (int j = w; j <= w + 3; j++) c.set("ADD-BEAR-0" + j, IW_FLAG.at("ADD-BEAR-0" + j));
        for (String m : new String[] {"WALL", "OVERALL", "ANVIL", "PISTON"}) {
            for (int i = a; i <= a + 1; i++) c.set("DISC-" + i + "-" + m, IW.at("DISC-" + i + "-" + m));
        }
        for (String kind : new String[] {"TIR", "MTBT"}) {
            for (int i = a; i <= a + 1; i++) {
                for (String r : new String[] {"A", "B", "C"}) c.set("DC-READING-" + kind + "-" + i + r, IW.at("DC-READING-" + kind + "-" + i + r));
            }
        }
        for (String m : new String[] {"FLANGE", "DIAMETER"}) {
            for (int j = w; j <= w + 3; j++) c.set(m + "-" + j, IW.at(m + "-" + j));
        }
        for (int i = a; i <= a + 1; i++) {
            c.set("GEAR-SERIAL-0" + i, IW.at("GEAR-SERIAL-0" + i));
            c.set("GEAR-STOCK-0" + i, L_DATA.at("GEAR-STOCK-0" + i));
            F_DATA.set("DATE-REBUILT-GEAR-0" + i, IW_SAVE.at("DATE-REBUILT-GEAR-0" + i));
        }
        for (int j = w; j <= w + 3; j++) {
            c.set("BEAR-SERIAL-0" + j, IW.at("BEAR-SERIAL-0" + j));
            F_DATA.set("BEAR-STOCK-0" + j, M_DATA.at("BEAR-STOCK-0" + j));
            F_DATA.set("DATE-REBUILT-BEAR-0" + j, M_DATA.at("DATE-REBUILT-BEAR-0" + j));
        }
        c.set("TERM-LAST-UPD", IW_PASSVALUE.at("TERM-LAST-UPD"));
    }
}
