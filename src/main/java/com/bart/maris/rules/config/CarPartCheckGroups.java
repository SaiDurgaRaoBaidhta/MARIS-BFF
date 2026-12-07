package com.bart.maris.rules.config;

import com.bart.maris.rules.Backend;
import java.time.Clock;

/**
 * Car configuration (old VHCF01I): the checks of the traction motors, gear boxes, bearings and wheels that Update ADD
 * and SERIAL ON run. Translated from VHCF01IS-V-TM (with its copies V-TM1 .. V-TM4: the DC readings against VHCF01P's
 * ranges and the serial looked up with CK-SER / VHCF01D), EXP-TM and EXP-TM1 .. EXP-TM4 (exception rows in
 * VHCF01Q_DATA), V-GEAR with CK-GEAR (VHCF01K) / CK-GEAR2 (VHCF01L) / EXP-GEAR, V-BEAR with CK-BEAR (VHCF01N) /
 * CK-BEAR2 (VHCF01M) / EXP-BEAR, CK-WHEEL (VHCF01H) and G-W-SER (VHCF01J).
 *
 * <p>The copies V-TM1 .. V-TM4, EXP-TM1 .. EXP-TM4 and the four axle blocks of V-GEAR / V-BEAR are one parameterized
 * method each; every difference between the copies is kept (listed below).
 *
 * <p>Kept as the screen did it:
 * <ul>
 * <li>V-GEAR / V-BEAR run each axle block when ACTION-DATA is not "AXLE, MOTOR, DISC - SERIAL ON" (an action the list
 * does not have, so always); V-TM1 .. V-TM4 end with a check for that same action (so it never runs);</li>
 * <li>V-TM1 .. V-TM4 check the DC readings only when SV2.EQ-PARM is "TM1" .. "TM4" (ADD leaves it blank);</li>
 * <li>V-TM1's tir-B message says "tir-b", the others "tir-B"; V-TM2 sets CMPNT-STAT "SURV", the others "INCP";
 * motors 1-2 are checked against truck X (F_CRIT_X), 3-4 against truck Y (F_CRIT_Y), all four write T_CRIT_X;</li>
 * <li>V-TMn's "on another truck" branch (serial = SV-TM-SER) sets SAVE-TM-SER-0n, not SV-TM-SER-0n, to "A-EXCEPT";</li>
 * <li>V-TMn returns at once (skipping its last check) when CONTINUE-CAR-TM0n is "Y" and the serial is SAVEX's;</li>
 * <li>the range message moves VALID-FROM-X / VALID-TO-X (NUM 6,4) into TM-MSG-2 / -4 (NUM 1) and -2X / -4X (NUM 4,4);</li>
 * <li>EXP-TM sets EXCP-MSG-6 twice (AXLE-MSG-01-6, then POSN-CD[1]) and leaves POSN-CD[1] when EQ-PARM is no TM;
 * it fills EXCEP-TEXT[1] while EXP-TM1 .. 4 / EXP-GEAR / EXP-BEAR fill EXCEPT-TEXT[REC-CNT];</li>
 * <li>V-GEAR: only axle 1's "config is not complete" branch sets CMPNT-STAT "INCP"; only axle 3 resets INVALID-IND
 * before VHCF01L; axle 1 writes DATE-REBUILT-GEAR before ADD-GEAR, axles 2-4 after; the gear row EXP-GEAR adds always
 * takes VHCF01K_DATA's stock and serial (also after VHCF01L);</li>
 * <li>V-BEAR: only axle 1's "on other config axle" branch sets ADD-BEAR-01 "N" first; axle 4 adds its exception rows
 * with EXP-GEAR (a "GEAR BOX" row) instead of EXP-BEAR; EXP-BEAR takes VHCF01N_DATA's first row's serial;</li>
 * <li>CK-GEAR sets K_CRIT's K1/K2/L1/M1 and C1/C2/A2/B2/D1/E1 indicators in two separate chains.</li>
 * </ul>
 */
public abstract class CarPartCheckGroups extends CarAxleCheckGroups {
    private static final String AMD_SERIAL_ON = "AXLE, MOTOR, DISC - SERIAL ON";

    protected CarPartCheckGroups(Backend backend, Clock clock) {
        super(backend, clock);
    }

    // ---- traction motors ------------------------------------------------------------------------------------------

    /** VHCF01IS-V-TM: the four motor serials not blank, not the same, then each motor checked */
    protected void vTm() {
        IW_FLAG.set("INVALID-IND", "N");
        if ((eq(IW.at("TM-SERIAL-01"), "  ") || eq(IW.at("TM-SERIAL-02"), "  ") || eq(IW.at("TM-SERIAL-03"), "  ") || eq(IW.at("TM-SERIAL-04"), "  "))
                && (action(NO_ACTION) || action("  "))) {
            IW_FLAG.set("INVALID-IND", "Y");
            IW_MSG.set("FINAL-MESSAGE", "TM Serial #s can not be blank. Please double check. ");
        } else if (sameTm(1, 2) || sameTm(1, 3) || sameTm(1, 4) || sameTm(2, 3) || sameTm(2, 4) || sameTm(3, 4)) {
            IW_FLAG.set("INVALID-IND", "Y");
            IW_MSG.set("FINAL-MESSAGE", "TM Serial #s can not be the same.  Please double check. ");
        } else {
            if (!action(SERIAL_ON) || eq(IW_SV2.at("EQ-PARM"), "TM1")) vTm1();
            if (eq(IW_FLAG.at("INVALID-IND"), "N")) {
                if (!action(SERIAL_ON) || eq(IW_SV2.at("EQ-PARM"), "TM2")) vTm2();
            }
            if (eq(IW_FLAG.at("INVALID-IND"), "N")) {
                if (!action(SERIAL_ON) || eq(IW_SV2.at("EQ-PARM"), "TM3")) vTm3();
            }
            if (eq(IW_FLAG.at("INVALID-IND"), "N")) {
                if (!action(SERIAL_ON) || eq(IW_SV2.at("EQ-PARM"), "TM4")) vTm4();
            }
        }
    }

    /** TM-SERIAL-0a == TM-SERIAL-0b && TM-SERIAL-0a != blank */
    private boolean sameTm(int a, int b) {
        return eq(IW.at("TM-SERIAL-0" + a), IW.at("TM-SERIAL-0" + b)) && ne(IW.at("TM-SERIAL-0" + a), "   ");
    }

    /** VHCF01IS-V-TM1 */
    protected void vTm1() {
        vTmN(1);
    }

    /** VHCF01IS-V-TM2 */
    protected void vTm2() {
        vTmN(2);
    }

    /** VHCF01IS-V-TM3 */
    protected void vTm3() {
        vTmN(3);
    }

    /** VHCF01IS-V-TM4 */
    protected void vTm4() {
        vTmN(4);
    }

    /** VHCF01IS-V-TM1 .. V-TM4: motor i's DC readings (when it is the one chosen) and its serial */
    private void vTmN(int i) {
        String k = "0" + i, ser = "TM-SERIAL-" + k;
        boolean x = i <= 2;
        if (eq(IW_SV2.at("EQ-PARM"), "TM" + i)) {
            gGeo();
            tmRange(i, "TIR-" + i + "A", "READ-TIR-A", "-DC READ-tir-A out of range: (");
            tmRange(i, "TIR-" + i + "B", "READ-TIR-B", i == 1 ? "-DC READ-tir-b out of range: (" : "-DC READ-tir-B out of range: (");
            tmRange(i, "TIR-" + i + "C", "READ-TIR-C", "-DC READ-tir-C out of range: (");
            tmRange(i, "MTBT-" + i + "A", "READ-MTBT-A", "-DC READ-MBTB-A out of range: (");
            tmRange(i, "MTBT-" + i + "B", "READ-MTBT-B", "-DC READ-MBTB-B out of range: (");
            tmRange(i, "MTBT-" + i + "C", "READ-MTBT-C", "-DC READ-MBTB-C out of range: (");
        }
        String stat = i == 2 ? "SURV" : "INCP";
        if (eq(IW.at(ser), IW_SAVE.at("SAVE-TM-SER-" + k)) && ne(IW_SAVE.at("SAVE-TM-SER-" + k), "A-EXCEPT")) {
            IW_FLAG.set("TM-" + k + "-IN-TABLE", "Y");
            IW_SAVE.set("SAVE-TM-SER-" + k, "A-EXCEPT");
            IW_FLAG.set("CMPNT-STAT", stat);
            Q_DATA.set("MSG-02A", "is on another car.  ");
            expTmN(i);
        } else if (eq(IW.at(ser), IW_SAVE.at("SV-TM-SER-" + k)) && ne(IW_SAVE.at("SV-TM-SER-" + k), "A-EXCEPT")) {
            IW_FLAG.set("TM-" + k + "-IN-TABLE", "Y");
            IW_SAVE.set("SAVE-TM-SER-" + k, "A-EXCEPT");
            IW_FLAG.set("CMPNT-STAT", stat);
            Q_DATA.set("MSG-02A", "is on another truck.  ");
            expTmN(i);
        } else {
            D_CRIT.set("SERIAL-NO", IW.at(ser));
            D_CRIT.set("CMPNT-EQUIP-TYPE", "TRACTION MOTOR");
            D_CRIT.set("POSN-CD", String.valueOf(i));
            ckSer();
            if (eq(IW.at("CONTINUE-CAR-TM" + k), "Y") && eq(IW.at(ser), IW_SAVEX.at("TM-SERIAL-" + k))) return;
            IW_SAVE.set("SV-TM-" + k + "-STOCK-NO", D_DATA.at("STOCK-NO"));
            if (eq(IW_FLAG.at("SERIAL-LOCATED"), "SRP")) {
                IW_MSG.set("MSG-01", "SERIAL#: ");
                IW_MSG.set("SERIAL-NO", IW.at(ser));
                IW_MSG.set("MSG-02", "-TM #" + i + " serial has been scrapped.  Please re-enter the serial number");
                IW_FLAG.set("INVALID-IND", "Y");
            } else if (eq(IW_FLAG.at("SERIAL-LOCATED"), "CAR")) {
                IW.set("SERIAL-LOCATED-TM" + k, "CAR");
                IW.set("CONTINUE-CAR-TM" + k, "Y");
                IW_FLAG.set("TM-" + k + "-IN-TABLE", "Y");
                IW_SAVE.set("SAVE-TM-SER-" + k, IW.at(ser));
                IW_SAVEX.set("TM-SERIAL-" + k, IW.at(ser));
                IW_MSG.set("MSG-01", "SERIAL#:");
                IW_MSG.set("SERIAL-NO", IW.at(ser));
                IW_MSG.set("MSG-02", "-TM #" + i + " is on anther car.  Do you want to continue (Press Update again to continue)");
                IW_FLAG.set("INVALID-IND", "Y");
                (x ? F_CRIT_X : F_CRIT_Y).set("EXCEP-CAR-NO-TM-" + i, D_DATA.at("CAR-NO"));
                T_CRIT_X.set("EXCEP-CAR-NO-TM-" + i, D_DATA.at("CAR-NO"));
            } else if (eq(IW_FLAG.at("SERIAL-LOCATED"), "DB")) {
                if (eq(D_DATA.at("PARENT-SERIAL-NO"), "  ")) {
                    IW_FLAG.set("TM-" + k + "-IN-TABLE", "Y");
                } else if (ne(D_DATA.at("PARENT-SERIAL-NO"), IW.at(x ? "X-TRUCK-SERIAL" : "Y-TRUCK-SERIAL"))
                        || ne(D_DATA.at("PARENT-STOCK-NO"), IW_SAVE.at(x ? "SV-X-STOCK-NO" : "SV-Y-STOCK-NO"))) {
                    IW_SAVE.set("SV-TM-SER-" + k, IW.at(ser));
                    IW_MSG.set("MSG-01", "SERIAL#:");
                    IW_MSG.set("SERIAL-NO", IW.at(ser));
                    IW_MSG.set("MSG-02", "-TM #" + i + " is on anther truck.  Do you want to continue (Press Update again to continue)");
                    IW_FLAG.set("INVALID-IND", "Y");
                }
            }
        }
        if (action(AMD_SERIAL_ON)) {
            if (ne(IW_FLAG.at("TM-" + k + "-IN-TABLE"), "Y")) {
                IW_MSG.set("AXLE-MSG-1", "TM Serial number ");
                IW_MSG.set("AXLE-MSG-2", IW.at(ser));
                IW_MSG.set("AXLE-MSG-3", "must already exist");
                IW_MSG.set("FINAL-MESSAGE", IW_MSG.at("AXLE-MSG"));
                IW_MSG.set("ERROR-CNT", 1);
                expTm();
            }
        }
    }

    /** one DC reading (VHCF01IW.DC-READING-{reading}) outside VHCF01P's {range}-VALID-FROM .. -TO: an error line */
    private void tmRange(int i, String reading, String range, String msg) {
        CarMem.Ref r = IW.at("DC-READING-" + reading);
        String from = range + "-VALID-FROM", to = range + "-VALID-TO";
        if (!(cmp(r, P_DATA.at(from)) < 0 || cmp(r, P_DATA.at(to)) > 0)) return;
        increment(IW_MSG, "ERROR-CNT", 1);
        IW_MSG.set("ER-SER-NO", IW.at("TM-SERIAL-0" + i), errorCnt());
        IW_MSG.set("TM-MSG-1", msg);
        IW_PASSVALUE.set("VALID-FROM-X", P_DATA.at(from));
        IW_PASSVALUE.set("VALID-TO-X", P_DATA.at(to));
        IW_MSG.set("TM-MSG-2", IW_PASSVALUE.at("VALID-FROM-X"));
        IW_MSG.set("TM-MSG-2-", ".");
        IW_MSG.set("TM-MSG-2X", IW_PASSVALUE.at("VALID-FROM-X"));
        IW_MSG.set("TM-MSG-3", " - ");
        IW_MSG.set("TM-MSG-4", IW_PASSVALUE.at("VALID-TO-X"));
        IW_MSG.set("TM-MSG-4-", ".");
        IW_MSG.set("TM-MSG-4X", IW_PASSVALUE.at("VALID-TO-X"));
        IW_MSG.set("TM-MSG-5", ") @");
        IW_MSG.set("ER-DESC", IW_MSG.at("TM-MSG"), errorCnt());
    }

    private int errorCnt() {
        return n(IW_MSG.at("ERROR-CNT")).intValue();
    }

    /** VHCF01IS-EXP-TM: a "SER-ON-INV" exception (VHCF01Q) for the motor serial VHCF01D_CRIT has */
    protected void expTm() {
        if (eq(IW_SV2.at("EQ-PARM"), "TM1")) Q_DATA.set("POSN-CD", "1", 1);
        else if (eq(IW_SV2.at("EQ-PARM"), "TM2")) Q_DATA.set("POSN-CD", "2", 1);
        else if (eq(IW_SV2.at("EQ-PARM"), "TM3")) Q_DATA.set("POSN-CD", "3", 1);
        else if (eq(IW_SV2.at("EQ-PARM"), "TM4")) Q_DATA.set("POSN-CD", "4", 1);
        IW_MSG.set("AXLE-EXCP-MSG", " ");
        Q_DATA.set("EXCEPT-TYPE", "SER-ON-INV", 1);
        Q_DATA.set("EXCEPT-STAT", "ACTIVE", 1);
        Q_DATA.set("CAR-NO", IW_01.at("CAR-NO"), 1);
        Q_DATA.set("HOME-YRD", IW_SAVE.at("HOME-YRD"), 1);
        Q_DATA.set("CMPNT-EQUIP-TYPE", "TM", 1);
        Q_DATA.set("STOCK-NO", D_DATA.at("STOCK-NO"), 1);
        Q_DATA.set("CMPNT-SERIAL-NO", D_CRIT.at("SERIAL-NO"), 1);
        Q_DATA.set("SERIAL-STAT", D_DATA.at("SERIAL-STAT"), 1);
        Q_DATA.set("EMPL-NO", IW.at("EMPL-NO"), 1);
        Q_DATA.set("SHOP-LOC", IW.at("LOC"), 1);
        Q_DATA.set("CONFIG-CMPNT-STAT", " ", 1);
        IW_MSG.set("EXCP-MSG-1", "TM Serial number ");
        IW_MSG.set("EXCP-MSG-2", D_CRIT.at("SERIAL-NO"));
        IW_MSG.set("EXCP-MSG-3", "does not exist.   Car ");
        IW_MSG.set("EXCP-MSG-4", IW_01.at("CAR-NO"));
        IW_MSG.set("EXCP-MSG-5", ", position ");
        IW_MSG.set("EXCP-MSG-6", IW_MSG.at("AXLE-MSG-01-6"));
        IW_MSG.set("EXCP-MSG-6", Q_DATA.at("POSN-CD", 1));
        IW_MSG.set("EXCP-MSG-7", "  ");
        Q_DATA.set("EXCEP-TEXT", IW_MSG.at("AXLE-EXCP-MSG"), 1);
        Q_DATA.set("TERM-LAST-UPD", IW_PASSVALUE.at("TERM-LAST-UPD"), 1);
        Q_DATA.set("REC-CNT", 1);
        call("VHCF01Q", XDCONTROL, Q_CRIT, Q_DATA);
    }

    /** VHCF01IS-EXP-TM1 */
    protected void expTm1() {
        expTmN(1);
    }

    /** VHCF01IS-EXP-TM2 */
    protected void expTm2() {
        expTmN(2);
    }

    /** VHCF01IS-EXP-TM3 */
    protected void expTm3() {
        expTmN(3);
    }

    /** VHCF01IS-EXP-TM4 */
    protected void expTm4() {
        expTmN(4);
    }

    /** VHCF01IS-EXP-TM1 .. EXP-TM4: a "SURVEY-ADD" row for motor i at VHCF01Q_DATA's next row */
    private void expTmN(int i) {
        String k = "0" + i;
        increment(Q_DATA, "REC-CNT", 1);
        int r = recCnt();
        Q_DATA.set("EXCEPT-TYPE", "SURVEY-ADD", r);
        Q_DATA.set("EXCEPT-STAT", "ACTIVE", r);
        Q_DATA.set("CAR-NO", IW_01.at("CAR-NO"), r);
        Q_DATA.set("HOME-YRD", IW_SAVE.at("HOME-YRD"), r);
        Q_DATA.set("CMPNT-EQUIP-TYPE", "TRACTION MOTOR", r);
        Q_DATA.set("STOCK-NO", IW_SAVE.at("SV-TM-" + k + "-STOCK-NO"), r);
        Q_DATA.set("CMPNT-SERIAL-NO", IW.at("TM-SERIAL-" + k), r);
        Q_DATA.set("POSN-CD", i + " ", r);
        Q_DATA.set("SERIAL-STAT", D_DATA.at("SERIAL-STAT"), r);
        Q_DATA.set("EMPL-NO", IW.at("EMPL-NO"), r);
        Q_DATA.set("SHOP-LOC", IW.at("LOC"), r);
        Q_DATA.set("CONFIG-CMPNT-STAT", "SURVEY", r);
        Q_DATA.set("TERM-LAST-UPD", "VHCF01Q", r);
        Q_DATA.set("MSG-01A", "TM " + k + "-SERIAL # ");
        Q_DATA.set("MSG-SER-A", IW.at("TM-SERIAL-" + k));
        Q_DATA.set("EXCEPT-TEXT", Q_DATA.at("MSG-ALL-A"), recCnt());
    }

    private int recCnt() {
        return n(Q_DATA.at("REC-CNT")).intValue();
    }

    // ---- gear boxes -----------------------------------------------------------------------------------------------

    /** VHCF01IS-V-GEAR: each axle's gear box (VHCF01K, else VHCF01L) */
    protected void vGear() {
        IW_FLAG.set("INVALID-IND", "N");
        for (int a = 1; a <= 4; a++) {
            if (!action(AMD_SERIAL_ON) || eq(IW_SV2.at("EQ-PARM"), "AXLE" + a)) vGearAxle(a);
        }
    }

    /** one axle block of V-GEAR (the four copies differ only as listed in the class comment) */
    private void vGearAxle(int a) {
        String k = "0" + a, posn = a + " ", axle = "AXLE-SERIAL-" + k;
        IW_FLAG.set("ADD-GEAR-" + k, "N");
        K_CRIT.set("PARENT-SERIAL-NO", IW.at(axle));
        K_CRIT.set("PARENT-STOCK-NO", IW_SAVE.at("SV-AXLE-" + k + "-STOCK-NO"));
        K_CRIT.set("PARENT-EQUIP-TYPE", "AXLE");
        K_CRIT.set("CMPNT-EQUIP-TYPE", "GEAR BOX");
        ckGear();
        if (eq(K_DATA.at("SERIAL-FOUND"), "Y")) {
            IW.set("GEAR-SERIAL-" + k, K_DATA.at("CMPNT-SERIAL-NO"));
        } else if (eq(K_DATA.at("SERIAL-FOUND"), "S")) {
            IW.set("GEAR-SERIAL-" + k, K_DATA.at("CMPNT-SERIAL-NO"));
            IW_FLAG.set("CMPNT-STAT", "INCP");
            Q_DATA.set("TEMP-POSN-CD", posn);
            Q_DATA.set("MSG-ALL-A", "Gear box stock # is not valid for Car type of car entered.  ");
            expGear();
        } else {
            if (a == 3) IW_FLAG.set("INVALID-IND", "N");
            L_CRIT.set("AXLE-SERIAL-NO", IW.at(axle));
            L_CRIT.set("CMPNT-EQUIP-TYPE", "GEAR BOX");
            ckGear2();
            if (eq(L_DATA.at("SERIAL-FOUND"), "Y")) {
                IW.set("GEAR-SERIAL-" + k, L_DATA.at("CMPNT-SERIAL-NO"));
                L_DATA.set("GEAR-STOCK-" + k, L_DATA.at("STOCK-NO"));
                if (a == 1) {
                    IW_SAVE.set("DATE-REBUILT-GEAR-" + k, L_DATA.at("DATE-LAST-REBUILT"));
                    IW_FLAG.set("ADD-GEAR-" + k, "Y");
                } else {
                    IW_FLAG.set("ADD-GEAR-" + k, "Y");
                    IW_SAVE.set("DATE-REBUILT-GEAR-" + k, L_DATA.at("DATE-LAST-REBUILT"));
                }
            } else if (eq(L_DATA.at("SERIAL-FOUND"), "A")) {
                IW_FLAG.set("ADD-GEAR-" + k, "N");
                IW_FLAG.set("CMPNT-STAT", "INCP");
                Q_DATA.set("TEMP-POSN-CD", posn);
                Q_DATA.set("MSG-ALL-A", "Gear box is on other config Axle (Not entered Axle).  ");
                expGear();
            } else {
                if (a == 1) IW_FLAG.set("CMPNT-STAT", "INCP");
                Q_DATA.set("TEMP-POSN-CD", posn);
                Q_DATA.set("MSG-01A", "AXLE SERIAL # ");
                Q_DATA.set("MSG-SER-A", IW.at(axle));
                Q_DATA.set("MSG-02A", " Config is not complete");
                expGear();
                IW_FLAG.set("ADD-GEAR-" + k, "N");
            }
        }
    }

    /** VHCF01IS-CK-GEAR: the gear box on the axle in K_CRIT (VHCF01K) for this car type; K_DATA.SERIAL-FOUND Y / N */
    protected void ckGear() {
        for (String t : new String[] {"C1", "C2", "A2", "B2", "D1", "E1", "K1", "K2", "L1", "M1"}) K_CRIT.set(t + "-IND2", "Y");
        for (String t : new String[] {"C1", "C2", "A2", "B2", "D1", "E1", "K1", "K2", "L1", "M1"}) K_CRIT.set(t + "-IND1", "N");
        for (String t : new String[] {"K1", "K2", "L1", "M1"}) {
            if (eq(IW_SAVE.at("CAR-TYPE"), t)) { K_CRIT.set(t + "-IND1", "Y"); break; }
        }
        for (String t : new String[] {"C1", "C2", "A2", "B2", "D1", "E1"}) {
            if (eq(IW_SAVE.at("CAR-TYPE"), t)) { K_CRIT.set(t + "-IND1", "Y"); break; }
        }
        call("VHCF01K", XDCONTROL, K_CRIT, K_DATA);
        if (urcOk()) K_DATA.set("SERIAL-FOUND", "Y");
        else if (urc(100)) K_DATA.set("SERIAL-FOUND", "N");
        else xxMessage();
    }

    /** VHCF01IS-CK-GEAR2: the gear box by axle serial (VHCF01L) */
    protected void ckGear2() {
        call("VHCF01L", XDCONTROL, L_CRIT, L_DATA);
    }

    /** VHCF01IS-EXP-GEAR: a "GEAR BOX" "SURVEY-ADD" row unless the axle at TEMP-POSN-CD already has an exception */
    protected void expGear() {
        surveyRow("GEAR BOX", K_DATA.at("STOCK-NO"), K_DATA.at("CMPNT-SERIAL-NO"));
    }

    /** EXP-GEAR / EXP-BEAR: the row (only when the axle at TEMP-POSN-CD has no EXCEPT-AXLE0n "Y") */
    private void surveyRow(String type, Object stock, Object serial) {
        boolean add = false;
        for (int a = 1; a <= 4 && !add; a++) add = eq(Q_DATA.at("TEMP-POSN-CD"), a + " ") && ne(IW.at("EXCEPT-AXLE0" + a), "Y");
        if (!add) return;
        increment(Q_DATA, "REC-CNT", 1);
        int r = recCnt();
        Q_DATA.set("EXCEPT-TYPE", "SURVEY-ADD", r);
        Q_DATA.set("EXCEPT-STAT", "ACTIVE", r);
        Q_DATA.set("CAR-NO", IW_01.at("CAR-NO"), r);
        Q_DATA.set("HOME-YRD", IW_SAVE.at("HOME-YRD"), r);
        Q_DATA.set("CMPNT-EQUIP-TYPE", type, r);
        Q_DATA.set("STOCK-NO", stock, r);
        Q_DATA.set("CMPNT-SERIAL-NO", serial, r);
        Q_DATA.set("POSN-CD", Q_DATA.at("TEMP-POSN-CD"), r);
        Q_DATA.set("SERIAL-STAT", D_DATA.at("SERIAL-STAT"), r);
        Q_DATA.set("EMPL-NO", IW.at("EMPL-NO"), r);
        Q_DATA.set("SHOP-LOC", IW.at("LOC"), r);
        Q_DATA.set("CONFIG-CMPNT-STAT", "SURVEY", r);
        Q_DATA.set("TERM-LAST-UPD", "VHCF01Q", r);
        Q_DATA.set("EXCEPT-TEXT", Q_DATA.at("MSG-ALL-A"), r);
    }

    // ---- bearings -------------------------------------------------------------------------------------------------

    /** VHCF01IS-V-BEAR: each axle's two bearings (VHCF01N, else VHCF01M) */
    protected void vBear() {
        IW_FLAG.set("INVALID-IND", "N");
        for (int a = 1; a <= 4; a++) {
            if (!action(AMD_SERIAL_ON) || eq(IW_SV2.at("EQ-PARM"), "AXLE" + a)) vBearAxle(a);
        }
    }

    /** one axle block of V-BEAR: axle a holds bearings 2a-1 and 2a */
    private void vBearAxle(int a) {
        String k = "0" + a, posn = a + " ", axle = "AXLE-SERIAL-" + k;
        String b1 = "0" + (2 * a - 1), b2 = "0" + (2 * a), first = (2 * a - 1) + " ";
        Runnable exp = a == 4 ? this::expGear : this::expBear;
        IW_FLAG.set("ADD-BEAR-" + b1, "N");
        IW_FLAG.set("ADD-BEAR-" + b2, "N");
        N_CRIT.set("PARENT-SERIAL-NO", IW.at(axle));
        N_CRIT.set("PARENT-STOCK-NO", IW_SAVE.at("SV-AXLE-" + k + "-STOCK-NO"));
        N_CRIT.set("PARENT-EQUIP-TYPE", "AXLE");
        N_CRIT.set("CMPNT-EQUIP-TYPE", "BEARING");
        N_CRIT.set("PARENT-POSN-CD", posn);
        ckBear();
        if (eq(N_DATA.at("SERIAL-FOUND"), "2")) {
            if (eq(N_DATA.at("POSN-CD", 1), first)) {
                IW.set("BEAR-SERIAL-" + b1, N_DATA.at("CMPNT-SERIAL-NO", 1));
                IW.set("BEAR-SERIAL-" + b2, N_DATA.at("CMPNT-SERIAL-NO", 2));
            } else {
                IW.set("BEAR-SERIAL-" + b2, N_DATA.at("CMPNT-SERIAL-NO", 1));
                IW.set("BEAR-SERIAL-" + b1, N_DATA.at("CMPNT-SERIAL-NO", 2));
            }
        } else if (eq(N_DATA.at("SERIAL-FOUND"), "1")) {
            IW_FLAG.set("CMPNT-STAT", "INCP");
            Q_DATA.set("TEMP-POSN-CD", posn);
            Q_DATA.set("MSG-01A", "AXLE SERIAL # ");
            Q_DATA.set("MSG-SER-A", IW.at(axle));
            Q_DATA.set("MSG-02A", " only one bearing is found");
            expBear();
            if (eq(N_DATA.at("POSN-CD", 1), first)) IW.set("BEAR-SERIAL-" + b1, N_DATA.at("CMPNT-SERIAL-NO", 1));
            else IW.set("BEAR-SERIAL-" + b2, N_DATA.at("CMPNT-SERIAL-NO", 1));
        } else {
            M_CRIT.set("AXLE-SERIAL-NO", IW.at(axle));
            M_CRIT.set("CMPNT-EQUIP-TYPE", "BEARING");
            M_CRIT.set("PARENT-POSN-CD", posn);
            ckBear2();
            if (eq(M_DATA.at("SERIAL-FOUND"), "Y")) {
                boolean straight = eq(M_DATA.at("POSN-CD", 1), first);
                String r1 = straight ? b1 : b2, r2 = straight ? b2 : b1;
                IW.set("BEAR-SERIAL-" + r1, M_DATA.at("CMPNT-SERIAL-NO", 1));
                M_DATA.set("BEAR-STOCK-" + r1, M_DATA.at("STOCK-NO", 1));
                M_DATA.set("DATE-REBUILT-BEAR-" + r1, M_DATA.at("DATE-LAST-REBUILT", 1));
                IW.set("BEAR-SERIAL-" + r2, M_DATA.at("CMPNT-SERIAL-NO", 2));
                M_DATA.set("BEAR-STOCK-" + r2, M_DATA.at("STOCK-NO", 2));
                M_DATA.set("DATE-REBUILT-BEAR-" + r2, M_DATA.at("DATE-LAST-REBUILT", 2));
                IW_FLAG.set("ADD-BEAR-" + b1, "Y");
                IW_FLAG.set("ADD-BEAR-" + b2, "Y");
            } else if (eq(M_DATA.at("SERIAL-FOUND"), "A")) {
                if (a == 1) IW_FLAG.set("ADD-BEAR-" + b1, "N");
                IW_FLAG.set("CMPNT-STAT", "INCP");
                Q_DATA.set("TEMP-POSN-CD", posn);
                Q_DATA.set("MSG-ALL-A", "Bearing is on other config Axle (Not entered Axle).  ");
                exp.run();
                IW_FLAG.set("ADD-BEAR-" + b1, "N");
                IW_FLAG.set("ADD-BEAR-" + b2, "N");
            } else {
                Q_DATA.set("TEMP-POSN-CD", posn);
                Q_DATA.set("MSG-01A", "AXLE SERIAL # ");
                Q_DATA.set("MSG-SER-A", IW.at(axle));
                Q_DATA.set("MSG-02A", "-Bearing is not found");
                exp.run();
                IW_FLAG.set("ADD-BEAR-" + b1, "N");
                IW_FLAG.set("ADD-BEAR-" + b2, "N");
            }
        }
    }

    /** VHCF01IS-CK-BEAR: the bearings on the axle in N_CRIT (VHCF01N) */
    protected void ckBear() {
        call("VHCF01N", XDCONTROL, N_CRIT, N_DATA);
    }

    /** VHCF01IS-CK-BEAR2: the bearings by axle serial (VHCF01M) */
    protected void ckBear2() {
        call("VHCF01M", XDCONTROL, M_CRIT, M_DATA);
    }

    /** VHCF01IS-EXP-BEAR: a "BEARING" "SURVEY-ADD" row unless the axle at TEMP-POSN-CD already has an exception */
    protected void expBear() {
        surveyRow("BEARING", "     ", N_DATA.at("CMPNT-SERIAL-NO"));
    }

    // ---- wheels ---------------------------------------------------------------------------------------------------

    /** VHCF01IS-CK-WHEEL: the wheel (VHCF01H); H_DATA.SERIAL-FOUND Y / N */
    protected void ckWheel() {
        call("VHCF01H", XDCONTROL, H_CRIT, H_DATA);
        if (urcOk()) H_DATA.set("SERIAL-FOUND", "Y");
        else if (urc(100)) H_DATA.set("SERIAL-FOUND", "N");
        else xxMessage();
    }

    /** VHCF01IS-G-W-SER: the wheel serial (VHCF01J) */
    protected void gWSer() {
        call("VHCF01J", XDCONTROL, J_CRIT, J_DATA);
    }
}
