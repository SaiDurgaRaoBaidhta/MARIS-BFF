package com.bart.maris.rules.config;

import com.bart.maris.rules.Backend;
import java.time.Clock;

/**
 * Car configuration (old VHCF01I): Update with GEOMETRY DATA. Translated from VHCF01IS-GEO, SV-DA3 with SV-DA3_1 ..
 * SV-DA3_5 (each changed reading checked against the VHCF01P ranges and kept in VHCF01IW-SV3's rows), BUILD-3 (one
 * VHCF01U call per changed reading) and LIST3 (the car listed again).
 *
 * <p>The readings, in the screen's order: SV-DA3_1 disc 1 and 2 anvil / piston, SV-DA3_2 disc 3 and 4, SV-DA3_3 motor 1
 * and 2 TIR-A, MTBT-A, TIR-B, MTBT-B, TIR-C, MTBT-C, SV-DA3_4 motor 3 and 4, SV-DA3_5 wheel 1 .. 4 then 5 .. 8 flange and
 * diameter. A reading is "changed" when VHCF01IW's value differs from the one List kept in VHCF01IW-SV3. The copies
 * were diffed: they differ only in the field, position, serial, stock, names, ranges and message text passed to
 * {@link #reading}.
 *
 * <p>Kept as the screen did it:
 * <ul>
 * <li>a disc piston out of range is checked against PISTON-VALID-FROM/TO but the message shows the anvil range
 * (ANVIL-VALID-FROM/TO), and its message has no decimals (DISC-MSG-2- / 2X / 4- / 4X are left as they were);</li>
 * <li>the motor and wheel readings are only looked at when no error was found before (SV-DA3_3, SV-DA3_4 and each half
 * of SV-DA3_5 check ERROR-CNT == 0 first), the discs always;</li>
 * <li>a flange is checked by V-FLANGE (.0 / .5) before the range; both can add an error line;</li>
 * <li>VHCF01IW-SV3 has 36 rows but up to 48 readings can change: the rows past 36 are not kept and BUILD-3 sends empty
 * serial / stock / name / measurement for them; CMPNT-EQUIP-TYPE is one field, so every VHCF01U call gets the type of
 * the last changed reading; CAR-NO is VHCF01IW-SV3's, set only at the end of SV-DA3_5's wheel 5 .. 8 block (blank when an error stopped it, but then nothing is sent);</li>
 * <li>GEO's own "Employee number or Shop Loc can not be blanck" check cannot be reached (Update checks the same first);
 * the URC tested after the VHCF01U calls is the last call's, or VHCF01P's when nothing was sent;</li>
 * <li>a range error is only shown through MOVE-MSG; the readings stay as typed (nothing is sent);</li>
 * <li>LIST3 empties VHCF01IW-MSG, then GEO sets the "BUILT/ADDED" message over whatever LIST3 said.</li>
 * </ul>
 */
public abstract class CarGeometryGroups extends CarOnGroups {
    protected CarGeometryGroups(Backend backend, Clock clock) {
        super(backend, clock);
    }

    /** VHCF01IS-GEO: the changed readings checked, then each sent to VHCF01U and the car listed again */
    @Override
    protected void geo() {
        svDa3();
        IW_SV3.set("U-CNT", 1);
        if (cmp(IW_SV3.at("SV3-CNT"), 0) > 0) {
            if (cmp(IW_MSG.at("ERROR-CNT"), 0) > 0) {
                moveMsg();
            } else {
                U_CRIT.set("HOME-YRD", IW_SAVE.at("HOME-YRD"));
                U_CRIT.set("CAR-NO", IW_01.at("CAR-NO"));
                U_CRIT.set("EMPL-NO", IW.at("EMPL-NO"));
                U_CRIT.set("SHOP-LOC", IW.at("LOC"));
                if (eq(IW.at("EMPL-NO"), " ") || eq(IW.at("LOC"), " ")) {
                    IW_MSG.set("FINAL-MESSAGE", "Employee number or Shop Loc can not be blanck ");
                    IW_FLAG.set("EMP-NO-SETFOCUS", "Y");
                } else {
                    while (cmp(IW_SV3.at("U-CNT"), IW_SV3.at("SV3-CNT")) <= 0) {
                        build3();
                        clearx();
                        increment(IW_SV3, "U-CNT", 1);
                    }
                }
                if (urcOk()) {
                    list3();
                    IW_MSG.set("FINAL-MESSAGE", "NEW  CHANGED GEOMETRY DATA ARE  BUILT/ADDED");
                } else {
                    xxMessage();
                }
            }
        } else {
            IW_MSG.set("FINAL-MESSAGE", "No  Geometry data is added or changed");
        }
    }

    /** VHCF01IS-SV-DA3 */
    protected void svDa3() {
        svDa3_1();
        svDa3_2();
        svDa3_3();
        svDa3_4();
        svDa3_5();
    }

    /** VHCF01IS-SV-DA3_1: the ranges (VHCF01P), then disc 1 and 2 anvil / piston */
    protected void svDa3_1() {
        gGeo();
        IW_MSG.clear();
        IW_SV3.set("SV3-CNT", 0);
        disc(1);
        disc(2);
    }

    /** VHCF01IS-SV-DA3_2: disc 3 and 4 anvil / piston */
    protected void svDa3_2() {
        disc(3);
        disc(4);
    }

    /** VHCF01IS-SV-DA3_3: motor 1 and 2 readings, when no error so far */
    protected void svDa3_3() {
        if (eq(IW_MSG.at("ERROR-CNT"), 0)) {
            motor(1);
            motor(2);
        }
    }

    /** VHCF01IS-SV-DA3_4: motor 3 and 4 readings, when no error so far */
    protected void svDa3_4() {
        if (eq(IW_MSG.at("ERROR-CNT"), 0)) {
            motor(3);
            motor(4);
        }
    }

    /** VHCF01IS-SV-DA3_5: wheel 1 .. 4 flange and diameter when no error so far, then 5 .. 8 the same way */
    protected void svDa3_5() {
        if (eq(IW_MSG.at("ERROR-CNT"), 0)) {
            for (int w = 1; w <= 4; w++) wheel(w);
        }
        if (eq(IW_MSG.at("ERROR-CNT"), 0)) {
            for (int w = 5; w <= 8; w++) wheel(w);
            IW_SV3.set("CAR-NO", IW_01.at("CAR-NO"));
        }
    }

    private void disc(int d) {
        String k = "0" + d;
        reading("DISC-" + d + "-ANVIL", "BREAK DISC", "BRK DISC ANVIL", d, "DISC-SERIAL-" + k, "DISC-STOCK-" + k, "ANVIL-VALID-FROM",
                "ANVIL-VALID-TO", "ANVIL-VALID-FROM", "ANVIL-VALID-TO", IW.at("DISC-SERIAL-" + k), "DISC", "-DISC #" + d + " anvil out of range: (",
                true, false);
        reading("DISC-" + d + "-PISTON", "BREAK DISC", "BRK DISC PISTON", d, "DISC-SERIAL-" + k, "DISC-STOCK-" + k, "PISTON-VALID-FROM",
                "PISTON-VALID-TO", "ANVIL-VALID-FROM", "ANVIL-VALID-TO", IW.at("DISC-SERIAL-" + k), "DISC", "-DISC #" + d + " piston out of range: (",
                false, false);
    }

    private void motor(int m) {
        String k = "0" + m;
        for (String c : new String[] {"A", "B", "C"}) {
            reading("DC-READING-TIR-" + m + c, "TRACTION MOTOR", "DC TM TIR-" + c, m, "TM-SERIAL-" + k, "TM-STOCK-" + k, "READ-TIR-" + c + "-VALID-FROM",
                    "READ-TIR-" + c + "-VALID-TO", "READ-TIR-" + c + "-VALID-FROM", "READ-TIR-" + c + "-VALID-TO", IW.at("TM-SERIAL-" + k), "TM",
                    "-DC READ-tir-" + c + " out of range: (", true, false);
            reading("DC-READING-MTBT-" + m + c, "TRACTION MOTOR", "DC TM MTBT-" + c, m, "TM-SERIAL-" + k, "TM-STOCK-" + k,
                    "READ-MTBT-" + c + "-VALID-FROM", "READ-MTBT-" + c + "-VALID-TO", "READ-MTBT-" + c + "-VALID-FROM", "READ-MTBT-" + c + "-VALID-TO",
                    IW.at("TM-SERIAL-" + k), "TM", "-DC READ-MTBT-" + c + " out of range: (", true, false);
        }
    }

    private void wheel(int w) {
        String k = "0" + w;
        reading("FLANGE-" + w, "WHEEL", "WHEEL FLNG FNGR", w, "WHEEL-SERIAL-" + k, "WHEEL-STOCK-" + k, "FLANGE-VALID-FROM", "FLANGE-VALID-TO",
                "FLANGE-VALID-FROM", "FLANGE-VALID-TO", "WHEEL # " + k, "WHEELX", "-Flange out of range: (", true, true);
        reading("DIAMETER-" + w, "WHEEL", "WHEEL DIAMETER", w, "WHEEL-SERIAL-" + k, "WHEEL-STOCK-" + k, "DIAMETER-VALID-FROM", "DIAMETER-VALID-TO",
                "DIAMETER-VALID-FROM", "DIAMETER-VALID-TO", "WHEEL # " + k, "WHEELX", "-Diameter out of range: (", true, false);
    }

    /**
     * One reading block of SV-DA3_1 .. SV-DA3_5: when VHCF01IW.{@code field} differs from VHCF01IW-SV3's, a row of SV3
     * gets it; out of the VHCF01P range {@code from} .. {@code to}, an error line names the range {@code msgFrom} ..
     * {@code msgTo} in the {@code msg} group of VHCF01IW-MSG ({@code decimals}: with its "." and fraction parts).
     */
    private void reading(String field, String equip, String geoName, int posn, String serial, String stock, String from, String to, String msgFrom,
            String msgTo, Object erSerNo, String msg, String msg1, boolean decimals, boolean flange) {
        if (!ne(IW.at(field), IW_SV3.at(field))) return;
        increment(IW_SV3, "SV3-CNT", 1);
        IW_SV3.set("CMPNT-EQUIP-TYPE", equip);
        int row = n(IW_SV3.at("SV3-CNT")).intValue();
        IW_SV3.set("GEO-DATA-NAME", geoName, row);
        IW_SV3.set("MEASUREMENT", IW.at(field), row);
        IW_SV3.set("POSN-CD", posn + " ", row);
        IW_SV3.set("CMPNT-SERIAL-NO", IW.at(serial), row);
        IW_SV3.set("STOCK-NO", IW.at(stock), row);
        if (flange) {
            IW_PASSVALUE.set("FLANGE-SAVE", IW.at(field));
            IW_MSG.set("FLANGE-MSG-02", String.valueOf(posn));
            vFlange();
        }
        if (cmp(IW.at(field), P_DATA.at(from)) < 0 || cmp(IW.at(field), P_DATA.at(to)) > 0) {
            increment(IW_MSG, "ERROR-CNT", 1);
            int e = n(IW_MSG.at("ERROR-CNT")).intValue();
            IW_MSG.set("ER-SER-NO", erSerNo, e);
            IW_MSG.set(msg + "-MSG-1", msg1);
            IW_PASSVALUE.set("VALID-FROM-X", P_DATA.at(msgFrom));
            IW_PASSVALUE.set("VALID-TO-X", P_DATA.at(msgTo));
            IW_MSG.set(msg + "-MSG-2", IW_PASSVALUE.at("VALID-FROM-X"));
            if (decimals) {
                IW_MSG.set(msg + "-MSG-2-", ".");
                IW_MSG.set(msg + "-MSG-2X", IW_PASSVALUE.at("VALID-FROM-X"));
            }
            IW_MSG.set(msg + "-MSG-3", " - ");
            IW_MSG.set(msg + "-MSG-4", IW_PASSVALUE.at("VALID-TO-X"));
            if (decimals) {
                IW_MSG.set(msg + "-MSG-4-", ".");
                IW_MSG.set(msg + "-MSG-4X", IW_PASSVALUE.at("VALID-TO-X"));
            }
            IW_MSG.set(msg + "-MSG-5", ") @");
            IW_MSG.set("ER-DESC", IW_MSG.at(msg + "-MSG"), e);
        }
    }

    /** VHCF01IS-BUILD-3: the reading in VHCF01IW-SV3's row U-CNT sent to VHCF01U */
    protected void build3() {
        int u = n(IW_SV3.at("U-CNT")).intValue();
        U_CRIT.set("CMPNT-SERIAL-NO", IW_SV3.at("CMPNT-SERIAL-NO", u));
        U_CRIT.set("POSN-CD", IW_SV3.at("POSN-CD", u));
        U_CRIT.set("GEO-DATA-NAME", IW_SV3.at("GEO-DATA-NAME", u));
        U_CRIT.set("MEASUREMENT", IW_SV3.at("MEASUREMENT", u));
        U_CRIT.set("STOCK-NO", IW_SV3.at("STOCK-NO", u));
        U_CRIT.set("CAR-NO", IW_SV3.at("CAR-NO"));
        U_CRIT.set("EMPL-NO", IW.at("EMPL-NO"));
        U_CRIT.set("CMPNT-EQUIP-TYPE", IW_SV3.at("CMPNT-EQUIP-TYPE"));
        U_CRIT.set("TERM-LAST-UPD", IW_PASSVALUE.at("TERM-LAST-UPD"));
        call("VHCF01U", XDCONTROL, U_CRIT, U_DATA);
    }

    /** VHCF01IS-LIST3: the car's trucks read again (G-TRUCK) after the readings were sent */
    protected void list3() {
        IW_MSG.clear();
        IW_01.set("ACTION-IDX", 1);
        IW_01.set("ACTION-DATA", NO_ACTION);
        gTruck();
        if (flaggedN("TRUCK-IS-FOUND")) {
            IW_FLAG.set("ENABLE-UPDATE", "Y");
            IW_FLAG.set("TRUCK-SETFOCUS", "Y");
            IW_MSG.set("FINAL-MESSAGE", NO_DATA);
        } else if (eq(IW_01.at("ACTION-DATA"), "   ")) {
            IW_FLAG.set("DISABLE-UPDATE", "Y");
        }
    }
}
