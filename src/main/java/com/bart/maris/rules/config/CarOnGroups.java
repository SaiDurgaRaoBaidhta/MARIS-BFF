package com.bart.maris.rules.config;

import com.bart.maris.rules.Backend;
import java.time.Clock;

/**
 * Car configuration (old VHCF01I): Update with "TRUCK,AXLE, MOTOR, DISC - SERIAL ON". Translated from VHCF01IS-PRE-ON
 * (a truck serial typed: ON-TRUCK, otherwise ON), VHCF01IS-ON with SV-DA2 (the highlighted parts into VHCF01IW-SV2),
 * V-WHEEL2, V-TM0 with V-TMX1 .. V-TMX4, BUILD-2 and SER-ON-X (VHCF01T), and VHCF01IS-ON-TRUCK with VALID-0X / VALID-0Y
 * and BUILD-1X / BUILD-1Y (VHCF01Y).
 *
 * <p>Kept as the screen did it:
 * <ul>
 * <li>ON and ON-TRUCK check the employee and the shop location again, but Update has already stopped when either is
 * blank (their message there cannot show up);</li>
 * <li>V-TM0 and V-TMX* compare the action with "AXLE, MOTOR, DISC - SERIAL ON", which is not the screen's action
 * ("TRUCK,AXLE, ...") so V-TM0 always checks all four motors (until one is invalid) and V-TMX's "must already exist"
 * check never runs; V-TMX2 marks CMPNT-STAT "SURV" where the others mark "INCP"; a motor found on another truck
 * (SV-TM-SER) is marked done in SAVE-TM-SER, not SV-TM-SER; motors 3 and 4 keep their other car in VHCF01F_CRIT_Y;</li>
 * <li>V-WHEEL2 puts the found serial of wheels 4 and 6 into VHCF01H_DATA.WHEEL-SERIAL-04 / -06 instead of the
 * screen;</li>
 * <li>BUILD-2 gives both bearings of an axle VHCF01N's first stock number;</li>
 * <li>SER-ON-X hands VHCF01T VHCF01IW-SV2's 22nd part twice (as ON-PARM 22 and 23) and never its 23rd, and calls it only
 * when the first part is not blank; it tests VHCF01T_CRIT.DATABASE-SW and BUILD-1X / -1Y test
 * VHCF01F_CRIT.DATABASE-SW, which only the programs set; V-TM0's "TM Serial #s can not be blank" check cannot fire
 * here (the action is always SERIAL ON);</li>
 * <li>VALID-0Y writes the TM#3 message into ER-SER-NO / ER-DESC (so the error line starts with the blank serial) where
 * the other messages fill the whole line;</li>
 * <li>BUILD-1X sets VHCF01F_CRIT_Y's TERM-LAST-UPD and CURRENT-ACTION and then empties it; BUILD-1Y fills
 * VHCF01F_CRIT_X's indicators and home yard and then empties it, and with a blank Y truck serial calls nothing; BUILD-1X
 * calls VHCF01Y even with a blank X truck serial; both run LIST as a plain function (inside Update's run).</li>
 * </ul>
 */
public abstract class CarOnGroups extends CarAddGroups {
    /** the action V-TM0 / V-TMX* look for (no screen action has this text) */
    private static final String OLD_SERIAL_ON = "AXLE, MOTOR, DISC - SERIAL ON";
    private static final String BLANK_EMP_LOC = "Employee number or Shop Loc can not be blanck ";
    private static final String CONTINUE = " Do you want to continue (Press Update again to continue)";

    protected CarOnGroups(Backend backend, Clock clock) {
        super(backend, clock);
    }

    /** VHCF01IS-PRE-ON: no truck serial typed -> ON (the parts highlighted), else ON-TRUCK (the truck typed) */
    @Override
    protected void preOn() {
        if (eq(IW_PARM.at("TRUCK"), " ")) on();
        else onTruck();
    }

    // ---- the parts typed into empty positions ----------------------------------------------------------------------

    /** VHCF01IS-ON: each part highlighted (SV-DA2) checked, then built into VHCF01T_CRIT_X (BUILD-2); all good -> SER-ON-X */
    protected void on() {
        IW_MSG.set("FINAL-MESSAGE", " ");
        svDa2();
        if (cmp(IW_SV2.at("SV2-CNT"), 0) > 0) {
            carTypeIndicators(T_CRIT);
            T_CRIT.set("HOME-YRD", IW_SAVE.at("HOME-YRD"));
            T_CRIT.set("CAR-NO", IW_01.at("CAR-NO"));
            T_CRIT.set("EMPL-NO", IW.at("EMPL-NO"));
            T_CRIT.set("SHOP-LOC", IW.at("LOC"));
            T_CRIT.set("CURR-SCHD-PM-NO", IW_SAVE.at("CURR-SCHD-PM-NO"));
            IW_SV2.set("T-CNT", 1);
            if (eq(IW.at("EMPL-NO"), " ") || eq(IW.at("LOC"), " ")) {
                IW_MSG.set("FINAL-MESSAGE", BLANK_EMP_LOC);
                IW_FLAG.set("EMP-NO-SETFOCUS", "Y");
            } else {
                while (cmp(IW_SV2.at("T-CNT"), IW_SV2.at("SV2-CNT")) <= 0) {
                    if (okSoFar()) {
                        IW_SV2.set("EQ-PARM", IW_SV2.at("ON-PARM", tCnt()));
                        if (eq(IW_SV2.at("EQ-PARM-A"), "AX")) {
                            vAxle();
                            if (okSoFar()) vGear();
                            if (okSoFar()) vBear();
                            if (okSoFar()) vWheel2();
                        } else if (eq(IW_SV2.at("EQ-PARM-A"), "DI")) {
                            vDisc();
                        } else if (eq(IW_SV2.at("EQ-PARM-A"), "TM")) {
                            if (eq(T_CRIT.at("A2-IND1"), "Y") || eq(T_CRIT.at("B2-IND1"), "Y")) vTm0();
                            else vTm();
                        }
                        if (okSoFar()) build2();
                        else if (flaggedN("INVALID-IND")) moveMsg();
                    } else {
                        IW_SV2.set("SV2-CNT", 0);
                    }
                    increment(IW_SV2, "T-CNT", 1);
                }
            }
        } else {
            IW_MSG.set("ERROR-CNT", 1);
            IW_MSG.set("FINAL-MESSAGE", "No data is entered for Serial On. ");
        }
        if (okSoFar()) {
            T_CRIT_X.set("SV-CNT", IW_SV2.at("SV2-CNT"));
            serOnX();
        }
    }

    /** INVALID-IND == "N" && ERROR-CNT == 0 */
    private boolean okSoFar() {
        return flaggedN("INVALID-IND") && eq(IW_MSG.at("ERROR-CNT"), 0);
    }

    /** VHCF01IW-SV2.T-CNT (the part ON is on) */
    private int tCnt() {
        return n(IW_SV2.at("T-CNT")).intValue();
    }

    /** the C1 .. M1 indicators: every IND2 "Y", every IND1 "N" but the car type's (K1 K2 L1 M1, then C1 C2 A2 B2 D1 E1) */
    private void carTypeIndicators(CarMem crit) {
        String[] types = {"C1", "C2", "A2", "B2", "D1", "E1", "K1", "K2", "L1", "M1"};
        for (String t : types) crit.set(t + "-IND2", "Y");
        for (String t : types) crit.set(t + "-IND1", "N");
        for (String t : new String[] {"K1", "K2", "L1", "M1"}) {
            if (eq(IW_SAVE.at("CAR-TYPE"), t)) { crit.set(t + "-IND1", "Y"); break; }
        }
        for (String t : new String[] {"C1", "C2", "A2", "B2", "D1", "E1"}) {
            if (eq(IW_SAVE.at("CAR-TYPE"), t)) { crit.set(t + "-IND1", "Y"); break; }
        }
    }

    /** VHCF01IS-SV-DA2: the highlighted (CLICK 1) parts with a serial into VHCF01IW-SV2's rows (ON-PARM, POSN-CD, serial) */
    protected void svDa2() {
        IW_FLAG.set("INVALID-IND", "N");
        IW_MSG.set("ERROR-CNT", 0);
        IW_SV2.set("SV2-CNT", 0);
        IW_SV2.set("ACTION-SELECTED", IW_01.at("ACTION-DATA"));
        for (String part : new String[] {"AXLE", "DISC", "TM"}) {
            for (int i = 1; i <= 4; i++) {
                if (!(eq(IW_CLICK.at(part + i + "-CLICK"), 1) && ne(IW.at(part + "-SERIAL-0" + i), " "))) continue;
                increment(IW_SV2, "SV2-CNT", 1);
                int row = n(IW_SV2.at("SV2-CNT")).intValue();
                IW_SV2.set("ON-PARM", part + i, row);
                IW_SV2.set("POSN-CD", i + " ", row);
                IW_SV2.set("CMPNT-SERIAL-NO", IW.at(part + "-SERIAL-0" + i), row);
            }
        }
        IW_SV2.set("CAR-NO", IW_01.at("CAR-NO"));
    }

    /** VHCF01IS-V-WHEEL2: the axle's two wheels (EQ-PARM AXLE1 .. AXLE4): flange checked, serial found (CK-WHEEL) or new (G-W-SER) */
    protected void vWheel2() {
        IW_FLAG.set("INVALID-IND", "N");
        J_DATA.set("SAVE-SERIAL-CNT", 0);
        for (int a = 1; a <= 4; a++) {
            if (!eq(IW_SV2.at("EQ-PARM"), "AXLE" + a)) continue;
            String k = "0" + a;
            int p = 2 * a - 1, q = 2 * a;
            if (flagged("AXLE-" + k + "-IN-TABLE")) {
                H_CRIT.set("PARENT-SERIAL-NO", IW.at("AXLE-SERIAL-" + k));
                H_CRIT.set("PARENT-STOCK-NO", IW_SAVE.at("SV-AXLE-" + k + "-STOCK-NO"));
                H_CRIT.set("PARENT-EQUIP-TYPE", "AXLE");
                H_CRIT.set("CMPNT-EQUIP-TYPE", "WHEEL");
                wheel2(p, IW);
                wheel2(q, a == 2 || a == 3 ? H_DATA : IW);
            } else {
                gWSer();
                IW.set("WHEEL-SERIAL-0" + p, J_DATA.at("WHEEL-SERIAL-NO"));
                gWSer();
                IW.set("WHEEL-SERIAL-0" + q, J_DATA.at("WHEEL-SERIAL-NO"));
            }
        }
    }

    /** one wheel of V-WHEEL2: a found serial goes to {@code found}'s WHEEL-SERIAL-0p (VHCF01IW, or VHCF01H_DATA for 4 and 6) */
    private void wheel2(int p, CarMem found) {
        H_CRIT.set("POSN-CD", p + " ");
        IW_PASSVALUE.set("FLANGE-SAVE", IW.at("FLANGE-" + p));
        IW_MSG.set("FLANGE-MSG-02", String.valueOf(p));
        vFlange();
        ckWheel();
        if (eq(H_DATA.at("SERIAL-FOUND"), "Y")) {
            found.set("WHEEL-SERIAL-0" + p, H_DATA.at("CMPNT-SERIAL-NO"));
        } else {
            gWSer();
            IW.set("WHEEL-SERIAL-0" + p, J_DATA.at("WHEEL-SERIAL-NO"));
        }
    }

    /** VHCF01IS-V-TM0: the four motors (A2 / B2 cars): none blank (no-action only), none the same, then V-TMX1 .. 4 */
    protected void vTm0() {
        IW_FLAG.set("INVALID-IND", "N");
        for (int i = 1; i <= 4; i++) IW_FLAG.set("TM-0" + i + "-IN-TABLE", "N");
        CarMem.Ref t1 = IW.at("TM-SERIAL-01"), t2 = IW.at("TM-SERIAL-02"), t3 = IW.at("TM-SERIAL-03"), t4 = IW.at("TM-SERIAL-04");
        if ((eq(t1, "  ") || eq(t2, "  ") || eq(t3, "  ") || eq(t4, "  ")) && (action(NO_ACTION) || action("  "))) {
            IW_FLAG.set("INVALID-IND", "Y");
            IW_MSG.set("FINAL-MESSAGE", "TM Serial #s can not be blank. Please double check. ");
        } else if ((eq(t1, t2) && ne(t1, "   ")) || (eq(t1, t3) && ne(t1, "   ")) || (eq(t1, t4) && ne(t1, "    "))
                || (eq(t2, t3) && ne(t2, "    ")) || (eq(t2, t4) && ne(t2, "   ")) || (eq(t3, t4) && ne(t3, "   "))) {
            IW_FLAG.set("INVALID-IND", "Y");
            IW_MSG.set("FINAL-MESSAGE", "TM Serial #s can not be the same.  Please double check. ");
        } else {
            if (!action(OLD_SERIAL_ON) || eq(IW_SV2.at("EQ-PARM"), "TM1")) vTmx1();
            if (flaggedN("INVALID-IND")) {
                if (!action(OLD_SERIAL_ON) || eq(IW_SV2.at("EQ-PARM"), "TM2")) vTmx2();
            }
            if (flaggedN("INVALID-IND")) {
                if (!action(OLD_SERIAL_ON) || eq(IW_SV2.at("EQ-PARM"), "TM3")) vTmx3();
            }
            if (flaggedN("INVALID-IND")) {
                if (!action(OLD_SERIAL_ON) || eq(IW_SV2.at("EQ-PARM"), "TM4")) vTmx4();
            }
        }
    }

    /** VHCF01IS-V-TMX1 */
    protected void vTmx1() {
        vTmx(1, this::expTm1);
    }

    /** VHCF01IS-V-TMX2 (CMPNT-STAT "SURV") */
    protected void vTmx2() {
        vTmx(2, this::expTm2);
    }

    /** VHCF01IS-V-TMX3 */
    protected void vTmx3() {
        vTmx(3, this::expTm3);
    }

    /** VHCF01IS-V-TMX4 */
    protected void vTmx4() {
        vTmx(4, this::expTm4);
    }

    /**
     * V-TMX1 .. 4: motor i accepted again after "continue" (SAVE-TM-SER / SV-TM-SER), else looked up (CK-SER: scrapped,
     * on another car, on another truck); motors 1 and 2 belong to truck X (VHCF01F_CRIT_X), 3 and 4 to Y (VHCF01F_CRIT_Y)
     */
    private void vTmx(int i, Runnable expTmI) {
        String k = "0" + i;
        boolean x = i <= 2;
        String stat = i == 2 ? "SURV" : "INCP";
        CarMem.Ref serial = IW.at("TM-SERIAL-" + k);
        if (eq(serial, IW_SAVE.at("SAVE-TM-SER-" + k)) && ne(IW_SAVE.at("SAVE-TM-SER-" + k), "A-EXCEPT")) {
            IW_FLAG.set("TM-" + k + "-IN-TABLE", "Y");
            IW_SAVE.set("SAVE-TM-SER-" + k, "A-EXCEPT");
            IW_FLAG.set("CMPNT-STAT", stat);
            Q_DATA.set("MSG-02A", "is on another car.  ");
            expTmI.run();
        } else if (eq(serial, IW_SAVE.at("SV-TM-SER-" + k)) && ne(IW_SAVE.at("SV-TM-SER-" + k), "A-EXCEPT")) {
            IW_FLAG.set("TM-" + k + "-IN-TABLE", "Y");
            IW_SAVE.set("SAVE-TM-SER-" + k, "A-EXCEPT");
            IW_FLAG.set("CMPNT-STAT", stat);
            Q_DATA.set("MSG-02A", "is on another truck.  ");
            expTmI.run();
        } else {
            D_CRIT.set("SERIAL-NO", serial);
            D_CRIT.set("CMPNT-EQUIP-TYPE", "TRACTION MOTOR");
            D_CRIT.set("POSN-CD", String.valueOf(i));
            ckSer();
            IW_SAVE.set("SV-TM-" + k + "-STOCK-NO", D_DATA.at("STOCK-NO"));
            if (eq(IW_FLAG.at("SERIAL-LOCATED"), "SRP")) {
                IW_MSG.set("MSG-01", "SERIAL#: ");
                IW_MSG.set("SERIAL-NO", serial);
                IW_MSG.set("MSG-02", "-TM #" + i + " serial has been scrapped.  Please re-enter the serial number");
                IW_FLAG.set("INVALID-IND", "Y");
            } else if (eq(IW_FLAG.at("SERIAL-LOCATED"), "CAR")) {
                IW.set("SERIAL-LOCATED-TM" + k, "CAR");
                IW.set("CONTINUE-CAR-TM" + k, "Y");
                IW_FLAG.set("TM-" + k + "-IN-TABLE", "Y");
                IW_SAVE.set("SAVE-TM-SER-" + k, serial);
                IW_SAVEX.set("TM-SERIAL-" + k, serial);
                IW_MSG.set("MSG-01", "SERIAL#:");
                IW_MSG.set("SERIAL-NO", serial);
                IW_MSG.set("MSG-02", "-TM #" + i + " is on anther car. " + CONTINUE);
                IW_FLAG.set("INVALID-IND", "Y");
                (x ? F_CRIT_X : F_CRIT_Y).set("EXCEP-CAR-NO-TM-" + i, D_DATA.at("CAR-NO"));
                T_CRIT_X.set("EXCEP-CAR-NO-TM-" + i, D_DATA.at("CAR-NO"));
            } else if (eq(IW_FLAG.at("SERIAL-LOCATED"), "DB")) {
                if (eq(D_DATA.at("PARENT-SERIAL-NO"), "  ")) {
                    IW_FLAG.set("TM-" + k + "-IN-TABLE", "Y");
                } else {
                    String t = x ? "X" : "Y";
                    if (ne(D_DATA.at("PARENT-SERIAL-NO"), IW.at(t + "-TRUCK-SERIAL")) || ne(D_DATA.at("PARENT-STOCK-NO"), IW_SAVE.at("SV-" + t + "-STOCK-NO"))) {
                        IW_SAVE.set("SV-TM-SER-" + k, serial);
                        IW_MSG.set("MSG-01", "SERIAL#:");
                        IW_MSG.set("SERIAL-NO", serial);
                        IW_MSG.set("MSG-02", "-TM #" + i + " is on anther truck. " + CONTINUE);
                        IW_FLAG.set("INVALID-IND", "Y");
                    }
                }
            }
        }
        if (action(OLD_SERIAL_ON)) {
            if (ne(IW_FLAG.at("TM-" + k + "-IN-TABLE"), "Y")) {
                IW_MSG.set("AXLE-MSG-1", "TM Serial number ");
                IW_MSG.set("AXLE-MSG-2", serial);
                IW_MSG.set("AXLE-MSG-3", "must already exist");
                IW_MSG.set("FINAL-MESSAGE", IW_MSG.at("AXLE-MSG"));
                IW_MSG.set("ERROR-CNT", 1);
                expTm();
            }
        }
    }

    /** VHCF01IS-BUILD-2: the part checked (EQ-PARM, row T-CNT) into VHCF01T_CRIT_X */
    protected void build2() {
        CarMem.Ref serial = IW_SV2.at("CMPNT-SERIAL-NO", tCnt()), posn = IW_SV2.at("POSN-CD", tCnt());
        for (int a = 1; a <= 4; a++) {
            if (!eq(IW_SV2.at("EQ-PARM"), "AXLE" + a)) continue;
            String k = "0" + a;
            truckX(a);
            T_CRIT_X.set("AXLE-SERVIAL-NO-" + a, serial);
            T_CRIT_X.set("AXLE-POSN-CD-" + a, posn);
            T_CRIT_X.set("AXLE-" + k + "-IN-TABLE", IW_FLAG.at("AXLE-" + k + "-IN-TABLE"));
            T_CRIT_X.set("SERIAL-LOCATED-AXLE" + k, IW.at("SERIAL-LOCATED-AXLE" + k));
            T_CRIT_X.set("AXLE-STOCK-NO-" + a, IW_SAVE.at("SV-AXLE-" + k + "-STOCK-NO"));
            T_CRIT_X.set("ADD-GEAR-" + a, IW_FLAG.at("ADD-GEAR-" + k));
            T_CRIT_X.set("GEAR-SERIAL-" + k, K_DATA.at("CMPNT-SERIAL-NO"));
            T_CRIT_X.set("GEAR-STOCK-" + k, K_DATA.at("STOCK-NO"));
            T_CRIT_X.set("GEAR-POSN-" + k, a + " ");
            for (int p = 2 * a - 1; p <= 2 * a; p++) {
                String w = "0" + p;
                T_CRIT_X.set("WHEEL-SERIAL-" + w, IW.at("WHEEL-SERIAL-" + w));
                T_CRIT_X.set("WHEEL-POSN-" + w, p + " ");
                T_CRIT_X.set("ADD-BEAR-" + p, IW_FLAG.at("ADD-BEAR-" + w));
                T_CRIT_X.set("FLANGE-" + p, IW.at("FLANGE-" + p));
                T_CRIT_X.set("DIAMETER-" + p, IW.at("DIAMETER-" + p));
                T_CRIT_X.set("BEAR-SERIAL-" + w, IW.at("BEAR-SERIAL-" + w));
                T_CRIT_X.set("BEAR-STOCK-" + w, N_DATA.at("STOCK-NO", 1));
                T_CRIT_X.set("BEAR-POSN-" + w, p + " ");
            }
        }
        for (int d = 1; d <= 4; d++) {
            if (!eq(IW_SV2.at("EQ-PARM"), "DISC" + d)) continue;
            String k = "0" + d;
            truckX(d);
            T_CRIT_X.set("DISC-SERIAL-NO-" + d, serial);
            T_CRIT_X.set("DISC-POSN-CD-" + d, posn);
            T_CRIT_X.set("DISC-" + k + "-IN-TABLE", IW_FLAG.at("DISC-" + k + "-IN-TABLE"));
            T_CRIT_X.set("DISC-STOCK-NO-" + d, IW_SAVE.at("SV-DISC-" + k + "-STOCK-NO"));
            T_CRIT_X.set("SERIAL-LOCATED-DISC" + k, IW.at("SERIAL-LOCATED-DISC" + k));
            for (String m : new String[] {"WALL", "OVERALL", "ANVIL", "PISTON"}) T_CRIT_X.set("DISC-" + d + "-" + m, IW.at("DISC-" + d + "-" + m));
        }
        for (int t = 1; t <= 4; t++) {
            if (!eq(IW_SV2.at("EQ-PARM"), "TM" + t)) continue;
            String k = "0" + t;
            truckX(t);
            T_CRIT_X.set("TM-SERIAL-" + k, serial);
            T_CRIT_X.set("TM-POSN-CD-" + t, posn);
            T_CRIT_X.set("TM-" + k + "-IN-TABLE", IW_FLAG.at("TM-" + k + "-IN-TABLE"));
            T_CRIT_X.set("TM-STOCK-NO-" + t, IW_SAVE.at("SV-TM-" + k + "-STOCK-NO"));
            T_CRIT_X.set("SERIAL-LOCATED-TM" + k, IW.at("SERIAL-LOCATED-TM" + k));
            for (String r : new String[] {"TIR", "MTBT"}) {
                for (String c : new String[] {"A", "B", "C"}) T_CRIT_X.set("DC-READING-" + r + "-" + t + c, IW.at("DC-READING-" + r + "-" + t + c));
            }
        }
    }

    /** the truck of position 1 / 2 (X) or 3 / 4 (Y) into VHCF01T_CRIT_X */
    private void truckX(int pos) {
        String t = pos <= 2 ? "X" : "Y";
        T_CRIT_X.set("TRUCK-SERIAL-NO-" + t, IW.at(t + "-TRUCK-SERIAL"));
        T_CRIT_X.set("TRUCK-STOCK-NO-" + t, IW.at(t + "-TRUCK-STOCK"));
        T_CRIT_X.set("TRUCK-POSN-CD-" + t, t);
    }

    /** VHCF01IS-SER-ON-X: the parts go on (VHCF01T); done -> the car listed again */
    protected void serOnX() {
        for (int i = 1; i <= 30; i++) T_CRIT_X.set("ON-PARM", IW_SV2.at("ON-PARM", i == 23 ? 22 : i), i);
        T_CRIT_X.set("CAR-TYPE", A_DATA.at("CAR-TYPE"));
        T_CRIT_X.set("CONFIG-CMPNT-STAT", A_DATA.at("CONFIG-CMPNT-STAT"));
        T_CRIT_X.set("CONFIG-CMPNT-TYPE", A_DATA.at("CONFIG-CMPNT-TYPE"));
        T_CRIT.set("TERM-LAST-UPD", IW_PASSVALUE.at("TERM-LAST-UPD"));
        T_CRIT.set("CURRENT-ACTION", "ON");
        if (ne(T_CRIT_X.at("ON-PARM"), " ")) {
            call("VHCF01T", XDCONTROL, T_CRIT_X, T_CRIT, T_DATA, T_DATA_1);
            if (ne(T_CRIT.at("DATABASE-SW"), "Y")) {
                if (urcOk()) {
                    clearx();
                    sUnedit();
                    listOn();
                    IW_FLAG.set("DISABLE-UPDATE", "Y");
                    IW_MSG.set("FINAL-MESSAGE", "COMPONTS ARE BUILT/ADDED");
                } else {
                    xxMessage();
                }
            } else {
                IW_MSG.set("FINAL-MESSAGE", "Update not made, database error - sql code xxxx");
            }
        } else {
            IW_MSG.set("FINAL-MESSAGE", "Update not made, please verify the data");
        }
    }

    // ---- a truck typed -----------------------------------------------------------------------------------------------

    /** VHCF01IS-ON-TRUCK: the typed truck (PARM.TRUCK X / Y) and its parts checked (VALID-0X / 0Y), then built */
    protected void onTruck() {
        if (eq(IW.at("EMPL-NO"), " ") || eq(IW.at("LOC"), " ")) {
            IW_MSG.set("FINAL-MESSAGE", BLANK_EMP_LOC);
            IW_FLAG.set("EMP-NO-SETFOCUS", "Y");
        } else if (eq(IW_PARM.at("TRUCK"), "X")) {
            valid0x();
            if (eq(IW_MSG.at("ERROR-CNT"), 0)) {
                build1x();
                clearx();
            }
        } else if (eq(IW_PARM.at("TRUCK"), "Y")) {
            valid0y();
            if (eq(IW_MSG.at("ERROR-CNT"), 0)) {
                build1y();
                clearx();
            }
        }
    }

    /** VHCF01IS-VALID-0X: truck X, its axles and (when they are there) its discs and motors must have serials */
    protected void valid0x() {
        blank("X-TRUCK-SERIAL", "-X Truck serial is blank @ ");
        blank("AXLE-SERIAL-01", "-AXLE#1 serial is blank @ ");
        blank("AXLE-SERIAL-02", "-AXLE#2 serial is blank @ ");
        if (eq(IW_MSG.at("ERROR-CNT"), 0)) {
            blank("DISC-SERIAL-01", "-DISC#1 serial is blank @ ");
            blank("DISC-SERIAL-02", "-DISC#2 serial is blank @ ");
            blank("TM-SERIAL-01", "-TM#1 serial is blank @ ");
            blank("TM-SERIAL-02", "-TM#2 serial is blank @ ");
        }
    }

    /** VHCF01IS-VALID-0Y: truck Y, its axles and (when they are there) its discs and motors must have serials */
    protected void valid0y() {
        blank("Y-TRUCK-SERIAL", "-Y Truck serial is blank @ ");
        blank("AXLE-SERIAL-03", "-AXLE#3 serial is blank @ ");
        blank("AXLE-SERIAL-04", "-AXLE#4 serial is blank @ ");
        if (eq(IW_MSG.at("ERROR-CNT"), 0)) {
            blank("DISC-SERIAL-03", "-DISC#3 serial is blank @ ");
            blank("DISC-SERIAL-04", "-DISC#4 serial is blank @ ");
            if (eq(IW.at("TM-SERIAL-03"), "  ")) {
                increment(IW_MSG, "ERROR-CNT", 1);
                int e = n(IW_MSG.at("ERROR-CNT")).intValue();
                IW_MSG.set("ER-SER-NO", IW.at("TM-SERIAL-03"), e);
                IW_MSG.set("ER-DESC", "-TM#3 serial is blank @ ", e);
                IW_MSG.set("FINAL-MESSAGE", "-TM#3 serial is blank @ ");
            }
            blank("TM-SERIAL-04", "-TM#4 serial is blank @ ");
        }
    }

    /** a blank serial: one more error line, and the message */
    private void blank(String serial, String msg) {
        if (!eq(IW.at(serial), "  ")) return;
        increment(IW_MSG, "ERROR-CNT", 1);
        IW_MSG.set("ERROR-MESSAGE-OCCR", msg, n(IW_MSG.at("ERROR-CNT")).intValue());
        IW_MSG.set("FINAL-MESSAGE", msg);
    }

    /** VHCF01IS-BUILD-1X: truck X and its parts into VHCF01F_CRIT_X, built by VHCF01Y; done -> List again */
    protected void build1x() {
        F_CRIT_X.set("DATABASE-SW", "N");
        carTypeIndicators(F_CRIT_X);
        F_CRIT_X.set("HOME-YRD", IW_SAVE.at("HOME-YRD"));
        if (ne(IW.at("X-TRUCK-SERIAL"), " ")) {
            F_CRIT_X.set("CURR-SCHD-PM-NO", IW_SAVE.at("CURR-SCHD-PM-NO"));
            truckCrit(F_CRIT_X, "X", 1, 1);
        }
        F_CRIT_Y.set("TERM-LAST-UPD", IW_PASSVALUE.at("TERM-LAST-UPD"));
        F_CRIT.set("CURRENT-ACTION", "ON");
        F_CRIT_X.set("CURRENT-ACTION", "ON");
        F_CRIT_Y.set("CURRENT-ACTION", "ON");
        F_CRIT_Y.clear();
        buildTruck();
    }

    /** VHCF01IS-BUILD-1Y: truck Y and its parts into VHCF01F_CRIT_Y, built by VHCF01Y; done -> List again */
    protected void build1y() {
        F_CRIT_X.set("DATABASE-SW", "N");
        carTypeIndicators(F_CRIT_X);
        F_CRIT_X.set("HOME-YRD", IW_SAVE.at("HOME-YRD"));
        F_CRIT_Y.set("DATABASE-SW", "N");
        carTypeIndicators(F_CRIT_Y);
        F_CRIT_Y.set("HOME-YRD", IW_SAVE.at("HOME-YRD"));
        if (ne(IW.at("Y-TRUCK-SERIAL"), " ")) {
            truckCrit(F_CRIT_Y, "Y", 3, 5);
            F_CRIT.set("CURRENT-ACTION", "ON");
            F_CRIT_X.set("CURRENT-ACTION", "ON");
            F_CRIT_Y.set("CURRENT-ACTION", "ON");
            F_CRIT_X.clear();
            buildTruck();
        }
    }

    /** the VHCF01Y call and what BUILD-1X / -1Y do with its answer */
    private void buildTruck() {
        call("VHCF01Y", XDCONTROL, F_CRIT, F_CRIT_X, F_CRIT_Y, F_DATA, F_DATA_1);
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

    /**
     * a truck's part of BUILD-1X / -1Y: truck {@code t}, its axles / discs / motors / gear boxes from position {@code a}
     * (two), its wheels / bearings from position {@code w} (four)
     */
    private void truckCrit(CarMem c, String t, int a, int w) {
        c.set("CAR-NO", IW_01.at("CAR-NO"));
        c.set("EMPL-NO", IW.at("EMPL-NO"));
        c.set("SHOP-LOC", IW.at("LOC"));
        c.set("TRUCK-POSN-CD", t);
        for (String p : new String[] {"AXLE", "TM", "DISC", "GEAR"}) {
            c.set(p + "-POSN-CD-FR", a + " ");
            c.set(p + "-POSN-CD-TO", (a + 1) + " ");
        }
        for (String p : new String[] {"WHEEL", "BEAR"}) {
            c.set(p + "-POSN-CD-FR", w + " ");
            c.set(p + "-POSN-CD-TO", (w + 3) + " ");
        }
        c.set("TRUCK-SERIAL-NO", IW.at(t + "-TRUCK-SERIAL"));
        c.set("TRUCK-IN-TABLE", "Y");
        for (int i = a; i <= a + 1; i++) {
            String k = "0" + i;
            for (String p : new String[] {"AXLE", "DISC", "TM"}) {
                c.set(p + "-SERIAL-" + k + "-F", IW.at(p + "-SERIAL-" + k));
                c.set("SERIAL-LOCATED-" + p + k, IW.at("SERIAL-LOCATED-" + p + k));
                c.set(p + "-" + k + "-IN-TABLE", "Y");
            }
            F_DATA.set("DATE-BUILD-" + k, IW_SAVE.at("DATE-BUILD-" + k));
            c.set("ADD-GEAR-" + k, " ");
            for (String m : new String[] {"WALL", "OVERALL", "ANVIL", "PISTON"}) c.set("DISC-" + i + "-" + m, IW.at("DISC-" + i + "-" + m));
            for (String r : new String[] {"TIR", "MTBT"}) {
                for (String x : new String[] {"A", "B", "C"}) c.set("DC-READING-" + r + "-" + i + x, IW.at("DC-READING-" + r + "-" + i + x));
            }
            c.set("GEAR-SERIAL-" + k, IW.at("GEAR-SERIAL-" + k));
            c.set("GEAR-STOCK-" + k, L_DATA.at("GEAR-STOCK-" + k));
            F_DATA.set("DATE-REBUILT-GEAR-" + k, IW_SAVE.at("DATE-REBUILT-GEAR-" + k));
        }
        for (int i = w; i <= w + 3; i++) {
            String k = "0" + i;
            c.set("WHEEL-SERIAL-" + k, IW.at("WHEEL-SERIAL-" + k));
            c.set("ADD-BEAR-" + k, " ");
            c.set("FLANGE-" + i, IW.at("FLANGE-" + i));
            c.set("DIAMETER-" + i, IW.at("DIAMETER-" + i));
            c.set("BEAR-SERIAL-" + k, IW.at("BEAR-SERIAL-" + k));
            F_DATA.set("BEAR-STOCK-" + k, M_DATA.at("BEAR-STOCK-" + k));
            F_DATA.set("DATE-REBUILT-BEAR-" + k, M_DATA.at("DATE-REBUILT-BEAR-" + k));
        }
        c.set("TERM-LAST-UPD", IW_PASSVALUE.at("TERM-LAST-UPD"));
    }
}
