package com.bart.maris.rules.config;

import com.bart.maris.rules.Backend;
import java.time.Clock;

/**
 * Car configuration (old VHCF01I): the axle and brake disc serial checks Update ADD (a car without trucks) and SERIAL ON
 * use. Translated from VHCF01IS-V-AXLE / V2-AXLE / V-AXLE1..4 (the axle serials: blank, the same, already noted as an
 * exception, where VHCF01D finds them, the wheel ranges from VHCF01P), CK-SER (VHCF01D: where a serial is), CK-SEC (an
 * axle's status), EXP / EXPX (an axle exception, VHCF01Q), EXP-AX01..04 (a survey exception row per axle), and
 * VHCF01IS-V-DISC / V-DISC1..4 with EXP-DISC1..4 (the same for the brake discs).
 *
 * <p>V-AXLE1..4, EXP-AX01..04, V-DISC1..4 and EXP-DISC1..4 are each one method taking the position, after diffing the
 * copies; every difference between the copies is kept (see below).
 *
 * <p>Kept as the screen did it:
 * <ul>
 * <li>V2-AXLE checks axle 1 even when INVALID-IND is already "Y" (axles 2..4 only when it is "N"); for axle 3 it
 * compares the serial with SV-AXLE-SER-02 (not -03) but checks and sets SV-AXLE-SER-03;</li>
 * <li>V-AXLE1's last check ("must already exist", EXPX) runs for "TRUCK,AXLE, MOTOR, DISC - SERIAL ON", V-AXLE2..4's
 * for "AXLE, MOTOR, DISC - SERIAL ON", an action the screen does not offer; CK-SEC also only runs for that action;</li>
 * <li>every V-AXLEn says "AXLE#1 serial has been scrapped" for a scrapped serial;</li>
 * <li>axles / discs 1 and 2 note another car's number in VHCF01F_CRIT_X, 3 and 4 in VHCF01F_CRIT_Y, all four in
 * VHCF01T_CRIT_X; axles / discs 1, 2 are checked against the X truck, 3, 4 against the Y truck;</li>
 * <li>EXP-AX04 sets EXCEPT-AXLE03 (not -04);</li>
 * <li>EXP and EXPX write EXCP-MSG-6 twice (AXLE-MSG-01-6, then the position) and the text goes to EXCEP-TEXT, while
 * EXP-AX / EXP-DISC fill EXCEPT-TEXT;</li>
 * <li>the disc piston message shows the anvil range; disc 2's piston message writes its second "." into DISC-MSG-2-
 * (so DISC-MSG-4- keeps what it had); disc 1 is a "SURV" exception, discs 2..4 "INCP", and only discs 2..4 set
 * SAVE-DISC-SER to "A-EXCEPT" when the serial is SV-DISC-SER (disc 1 leaves both as they were);</li>
 * <li>a disc found in the DB on this truck (parent matches) does not set DISC-0n-IN-TABLE (axles do); nothing is done
 * for a disc serial not found;</li>
 * <li>V-DISCn runs its SAVE- / SV-DISC-SER exception checks and then goes on to CK-SER even after noting an exception
 * (V2-AXLE skips V-AXLEn then); V-DISCn never clears VHCF01D_DATA.STOCK-NO, keeps no DATE-BUILD, does not reset
 * VHCF01D_DATA.AXLE-SERIAL-NO and has no CK-SEC or "must already exist" check.</li>
 * </ul>
 */
public abstract class CarAxleCheckGroups extends CarCommonGroups {
    /** an action the screen's list does not have, compared with by V-AXLE2..4 and CK-SEC */
    private static final String AXLE_SERIAL_ON = "AXLE, MOTOR, DISC - SERIAL ON";

    protected CarAxleCheckGroups(Backend backend, Clock clock) {
        super(backend, clock);
    }

    private int errorCnt() {
        return n(IW_MSG.at("ERROR-CNT")).intValue();
    }

    private int recCnt() {
        return n(Q_DATA.at("REC-CNT")).intValue();
    }

    private static String k(int i) {
        return "0" + i;
    }

    // ---- axles -----------------------------------------------------------------------------------------------------

    /** VHCF01IS-V-AXLE: the four axle serials (none blank on an ADD, none the same), then V2-AXLE */
    protected void vAxle() {
        IW_FLAG.set("INVALID-IND", "N");
        if ((eq(IW.at("AXLE-SERIAL-01"), "  ") || eq(IW.at("AXLE-SERIAL-02"), "  ") || eq(IW.at("AXLE-SERIAL-03"), "  ")
                || eq(IW.at("AXLE-SERIAL-04"), "  ")) && (action(NO_ACTION) || action("  "))) {
            IW_FLAG.set("INVALID-IND", "Y");
            IW_MSG.set("FINAL-MESSAGE", "AXLE Serial #s can not be blank. Please double check. ");
        } else if (same("AXLE-SERIAL-")) {
            IW_FLAG.set("INVALID-IND", "Y");
            IW_MSG.set("FINAL-MESSAGE", "AXLE Serial #s can not be the same.  Please double check. ");
        } else {
            v2Axle();
        }
    }

    /** two of PREFIX01..04 equal and not blank */
    private boolean same(String prefix) {
        for (int a = 1; a <= 3; a++) {
            for (int b = a + 1; b <= 4; b++) {
                if (eq(IW.at(prefix + k(a)), IW.at(prefix + k(b))) && ne(IW.at(prefix + k(a)), "   ")) return true;
            }
        }
        return false;
    }

    /** VHCF01IS-V2-AXLE: each axle (all of them, or on SERIAL ON the one chosen): a noted exception, or V-AXLEn */
    protected void v2Axle() {
        for (int i = 1; i <= 4; i++) {
            if (!(ne(IW_01.at("ACTION-DATA"), SERIAL_ON) || eq(IW_SV2.at("EQ-PARM"), "AXLE" + i))) continue;
            if (i > 1 && !eq(IW_FLAG.at("INVALID-IND"), "N")) continue;
            String ser = "AXLE-SERIAL-" + k(i);
            if (eq(IW.at(ser), IW_SAVE.at("SAVE-AXLE-SER-" + k(i))) && ne(IW_SAVE.at("SAVE-AXLE-SER-" + k(i)), "A-EXCEPT")) {
                IW_FLAG.set("AXLE-" + k(i) + "-IN-TABLE", "Y");
                IW_SAVE.set("SAVE-AXLE-SER-" + k(i), "A-EXCEPT");
                IW_FLAG.set("CMPNT-STAT", "SURV");
                Q_DATA.set("MSG-02A", "is on another car.  ");
                expAx(i);
            } else if (eq(IW.at(ser), IW_SAVE.at("SV-AXLE-SER-" + k(i == 3 ? 2 : i)))
                    && ne(IW_SAVE.at("SV-AXLE-SER-" + k(i)), "A-EXCEPT")) {
                IW_FLAG.set("AXLE-" + k(i) + "-IN-TABLE", "Y");
                IW_SAVE.set("SV-AXLE-SER-" + k(i), "A-EXCEPT");
                IW_FLAG.set("CMPNT-STAT", "SURV");
                Q_DATA.set("MSG-02A", "is on another truck.  ");
                expAx(i);
            } else {
                vAxleN(i);
            }
        }
    }

    /** VHCF01IS-V-AXLE1 */
    protected void vAxle1() {
        vAxleN(1);
    }

    /** VHCF01IS-V-AXLE2 */
    protected void vAxle2() {
        vAxleN(2);
    }

    /** VHCF01IS-V-AXLE3 */
    protected void vAxle3() {
        vAxleN(3);
    }

    /** VHCF01IS-V-AXLE4 */
    protected void vAxle4() {
        vAxleN(4);
    }

    private void vAxleN(int i) {
        String ki = k(i), ser = "AXLE-SERIAL-" + ki;
        String truck = i <= 2 ? "X" : "Y";
        CarMem fCrit = i <= 2 ? F_CRIT_X : F_CRIT_Y;
        if (eq(IW_SV2.at("EQ-PARM"), "AXLE" + i)) {
            gGeo();
            int w1 = 2 * i - 1, w2 = 2 * i;
            wheelRange("FLANGE-" + w1, "FLANGE", w1, "-Flange out of range: (");
            wheelRange("FLANGE-" + w2, "FLANGE", w2, "-Flange out of range: (");
            wheelRange("DIAMETER-" + w1, "DIAMETER", w1, "-Diameter out of range: (");
            wheelRange("DIAMETER-" + w2, "DIAMETER", w2, "-Diameter out of range: (");
        }
        D_CRIT.set("SERIAL-NO", IW.at(ser));
        D_CRIT.set("CMPNT-EQUIP-TYPE", "AXLE");
        D_DATA.set("AXLE-SERIAL-NO", "  ");
        D_CRIT.set("POSN-CD", String.valueOf(i));
        ckSer();
        if (action(AXLE_SERIAL_ON)) ckSec();
        if (eq(IW.at("CONTINUE-CAR-AXLE" + ki), "Y") && eq(IW.at(ser), IW_SAVEX.at(ser))) return;
        IW_SAVE.set("SV-AXLE-" + ki + "-STOCK-NO", D_DATA.at("STOCK-NO"));
        D_DATA.set("STOCK-NO", "  ");
        IW_SAVE.set("DATE-BUILD-" + ki, D_DATA.at("DATE-BUILD"));
        if (eq(IW_FLAG.at("SERIAL-LOCATED"), "SRP")) {
            IW_MSG.set("FINAL-MESSAGE", "AXLE#1 serial has been scrapped.  Please re-enter the Serial #.");
            IW_FLAG.set("INVALID-IND", "Y");
        } else if (eq(IW_FLAG.at("SERIAL-LOCATED"), "CAR")) {
            IW.set("SERIAL-LOCATED-AXLE" + ki, "CAR");
            IW.set("CONTINUE-CAR-AXLE" + ki, "Y");
            IW_FLAG.set("AXLE-" + ki + "-IN-TABLE", "Y");
            IW_SAVE.set("SAVE-AXLE-SER-" + ki, IW.at(ser));
            IW_SAVEX.set(ser, IW.at(ser));
            IW_MSG.set("MSG-01", "SERIAL#:");
            IW_MSG.set("SERIAL-NO", IW.at(ser));
            IW_MSG.set("MSG-02", "-AXLE #" + i + " is on anther car.  Do you want to continue (Press Update again to continue)");
            IW_FLAG.set("INVALID-IND", "Y");
            fCrit.set("EXCEP-CAR-NO-AXLE-" + i, D_DATA.at("CAR-NO"));
            T_CRIT_X.set("EXCEP-CAR-NO-AXLE-" + i, D_DATA.at("CAR-NO"));
        } else if (eq(IW_FLAG.at("SERIAL-LOCATED"), "DB")) {
            if (eq(D_DATA.at("PARENT-SERIAL-NO"), "  ")) {
                IW_FLAG.set("AXLE-" + ki + "-IN-TABLE", "Y");
            } else if (ne(D_DATA.at("PARENT-SERIAL-NO"), IW.at(truck + "-TRUCK-SERIAL"))
                    || ne(D_DATA.at("PARENT-STOCK-NO"), IW_SAVE.at("SV-" + truck + "-STOCK-NO"))) {
                IW_SAVE.set("SV-AXLE-SER-" + ki, IW.at(ser));
                IW_MSG.set("MSG-01", "SERIAL#:");
                IW_MSG.set("SERIAL-NO", IW.at(ser));
                IW_MSG.set("MSG-02", "-AXLE #" + i + " is on anther truck.  Do you want to continue (Press Update again to continue)");
                IW_FLAG.set("INVALID-IND", "Y");
            } else {
                IW_FLAG.set("AXLE-" + ki + "-IN-TABLE", "Y");
            }
        } else if (eq(IW_FLAG.at("SERIAL-LOCATED"), "NO")) {
            if (eq(D_DATA.at("AXLE-SERIAL-NO"), "   ")) {
                IW_FLAG.set("AXLE-" + ki + "-MISSING-CON", "Y");
                IW_FLAG.set("CMPNT-STAT", "AXLE");
                Q_DATA.set("MSG-02A", "is missing it's configuration data. ");
                expAx(i);
            }
        }
        if (action(i == 1 ? SERIAL_ON : AXLE_SERIAL_ON)) {
            if (ne(IW_FLAG.at("AXLE-" + ki + "-IN-TABLE"), "Y")) {
                IW_MSG.set("AXLE-MSG-1", "Axle Serial number ");
                IW_MSG.set("AXLE-MSG-2", IW.at(ser));
                IW_MSG.set("AXLE-MSG-3", "must already exist");
                IW_MSG.set("FINAL-MESSAGE", IW_MSG.at("AXLE-MSG"));
                IW_MSG.set("ERROR-CNT", 1);
                expx();
            }
        }
    }

    /** a wheel's flange or diameter outside VHCF01P's range: an error line (WHEEL # nn) */
    private void wheelRange(String field, String range, int wheel, String msg1) {
        String from = range + "-VALID-FROM", to = range + "-VALID-TO";
        if (!(cmp(IW.at(field), P_DATA.at(from)) < 0 || cmp(IW.at(field), P_DATA.at(to)) > 0)) return;
        increment(IW_MSG, "ERROR-CNT", 1);
        IW_MSG.set("ER-SER-NO", "WHEEL # " + k(wheel), errorCnt());
        IW_MSG.set("WHEELX-MSG-1", msg1);
        IW_PASSVALUE.set("VALID-FROM-X", P_DATA.at(from));
        IW_PASSVALUE.set("VALID-TO-X", P_DATA.at(to));
        IW_MSG.set("WHEELX-MSG-2", IW_PASSVALUE.at("VALID-FROM-X"));
        IW_MSG.set("WHEELX-MSG-2-", ".");
        IW_MSG.set("WHEELX-MSG-2X", IW_PASSVALUE.at("VALID-FROM-X"));
        IW_MSG.set("WHEELX-MSG-3", " - ");
        IW_MSG.set("WHEELX-MSG-4", IW_PASSVALUE.at("VALID-TO-X"));
        IW_MSG.set("WHEELX-MSG-4-", ".");
        IW_MSG.set("WHEELX-MSG-4X", IW_PASSVALUE.at("VALID-TO-X"));
        IW_MSG.set("WHEELX-MSG-5", ") @");
        IW_MSG.set("ER-DESC", IW_MSG.at("WHEELX-MSG"), errorCnt());
    }

    /** VHCF01IS-EXP: an "AXLENOTSEC" exception (VHCF01Q) */
    protected void exp() {
        axleException("AXLENOTSEC", "was not added to car ", false);
    }

    /** VHCF01IS-EXPX: a "SER-ON-INV" exception (VHCF01Q) */
    protected void expx() {
        axleException("SER-ON-INV", "does not exist.   Car ", true);
    }

    private void axleException(String type, String msg3, boolean msg7) {
        if (eq(IW_SV2.at("EQ-PARM"), "AXLE1")) Q_DATA.set("POSN-CD", "1", 1);
        else if (eq(IW_SV2.at("EQ-PARM"), "AXLE2")) Q_DATA.set("POSN-CD", "2", 1);
        else if (eq(IW_SV2.at("EQ-PARM"), "AXLE3")) Q_DATA.set("POSN-CD", "3", 1);
        else if (eq(IW_SV2.at("EQ-PARM"), "AXLE4")) Q_DATA.set("POSN-CD", "4", 1);
        IW_MSG.set("AXLE-EXCP-MSG", " ");
        Q_DATA.set("EXCEPT-TYPE", type, 1);
        Q_DATA.set("EXCEPT-STAT", "ACTIVE", 1);
        Q_DATA.set("CAR-NO", IW_01.at("CAR-NO"), 1);
        Q_DATA.set("HOME-YRD", IW_SAVE.at("HOME-YRD"), 1);
        Q_DATA.set("CMPNT-EQUIP-TYPE", "AXLE", 1);
        Q_DATA.set("STOCK-NO", D_DATA.at("STOCK-NO"), 1);
        Q_DATA.set("CMPNT-SERIAL-NO", D_CRIT.at("SERIAL-NO"), 1);
        Q_DATA.set("SERIAL-STAT", D_DATA.at("SERIAL-STAT"), 1);
        Q_DATA.set("EMPL-NO", IW.at("EMPL-NO"), 1);
        Q_DATA.set("SHOP-LOC", IW.at("LOC"), 1);
        Q_DATA.set("CONFIG-CMPNT-STAT", " ", 1);
        IW_MSG.set("EXCP-MSG-1", "Axle Serial number ");
        IW_MSG.set("EXCP-MSG-2", D_CRIT.at("SERIAL-NO"));
        IW_MSG.set("EXCP-MSG-3", msg3);
        IW_MSG.set("EXCP-MSG-4", IW_01.at("CAR-NO"));
        IW_MSG.set("EXCP-MSG-5", ", position ");
        IW_MSG.set("EXCP-MSG-6", IW_MSG.at("AXLE-MSG-01-6"));
        IW_MSG.set("EXCP-MSG-6", Q_DATA.at("POSN-CD", 1));
        if (msg7) IW_MSG.set("EXCP-MSG-7", ".  ");
        Q_DATA.set("EXCEP-TEXT", IW_MSG.at("AXLE-EXCP-MSG"), 1);
        Q_DATA.set("TERM-LAST-UPD", IW_PASSVALUE.at("TERM-LAST-UPD"), 1);
        Q_DATA.set("REC-CNT", 1);
        call("VHCF01Q", XDCONTROL, Q_CRIT, Q_DATA);
    }

    /** VHCF01IS-EXP-AX01 */
    protected void expAx01() {
        expAx(1);
    }

    /** VHCF01IS-EXP-AX02 */
    protected void expAx02() {
        expAx(2);
    }

    /** VHCF01IS-EXP-AX03 */
    protected void expAx03() {
        expAx(3);
    }

    /** VHCF01IS-EXP-AX04 */
    protected void expAx04() {
        expAx(4);
    }

    private void expAx(int i) {
        surveyRow("AXLE", i);
        IW.set("EXCEPT-AXLE" + k(i == 4 ? 3 : i), "Y");
    }

    /** a "SURVEY-ADD" row (EXP-AXnn / EXP-DISCn) after VHCF01Q_DATA's REC-CNT rows */
    private void surveyRow(String part, int i) {
        String ki = k(i), equip = part.equals("AXLE") ? "AXLE" : "BRAKE DISC";
        Q_DATA.set("REC-CNT", n(Q_DATA.at("REC-CNT")).add(java.math.BigDecimal.ONE));
        Q_DATA.set("EXCEPT-TYPE", "SURVEY-ADD", recCnt());
        Q_DATA.set("EXCEPT-STAT", "ACTIVE", recCnt());
        Q_DATA.set("CAR-NO", IW_01.at("CAR-NO"), recCnt());
        Q_DATA.set("HOME-YRD", IW_SAVE.at("HOME-YRD"), recCnt());
        Q_DATA.set("CMPNT-EQUIP-TYPE", equip, recCnt());
        Q_DATA.set("STOCK-NO", IW_SAVE.at("SV-" + part + "-" + ki + "-STOCK-NO"), recCnt());
        Q_DATA.set("CMPNT-SERIAL-NO", IW.at(part + "-SERIAL-" + ki), recCnt());
        Q_DATA.set("POSN-CD", i + " ", recCnt());
        Q_DATA.set("SERIAL-STAT", D_DATA.at("SERIAL-STAT"), recCnt());
        Q_DATA.set("EMPL-NO", IW.at("EMPL-NO"), recCnt());
        Q_DATA.set("SHOP-LOC", IW.at("LOC"), recCnt());
        Q_DATA.set("CONFIG-CMPNT-STAT", "SURVEY", recCnt());
        Q_DATA.set("TERM-LAST-UPD", "VHCF01Q", recCnt());
        Q_DATA.set("MSG-01A", part + " " + ki + "-SERIAL # ");
        Q_DATA.set("MSG-SER-A", IW.at(part + "-SERIAL-" + ki));
        Q_DATA.set("EXCEPT-TEXT", Q_DATA.at("MSG-ALL-A"), recCnt());
    }

    /** VHCF01IS-CK-SER: where VHCF01D finds the serial (FLAG.SERIAL-LOCATED: SRP, DB, CAR or NO) */
    protected void ckSer() {
        D_CRIT.set("CAR-NO", IW_01.at("CAR-NO"));
        IW_FLAG.set("SERIAL-LOCATED", "   ");
        call("VHCF01D", XDCONTROL, D_CRIT, D_DATA);
        if (eq(D_DATA.at("SERIAL-FOUND"), "Y")) {
            if (eq(D_DATA.at("SERIAL-STAT"), "SRP")) IW_FLAG.set("SERIAL-LOCATED", "SRP");
            else if (eq(D_DATA.at("CAR-NO"), "0001") || eq(D_DATA.at("CAR-NO"), "  ")) IW_FLAG.set("SERIAL-LOCATED", "DB");
            else IW_FLAG.set("SERIAL-LOCATED", "CAR");
        } else if (eq(D_DATA.at("SERIAL-FOUND"), "N")) {
            IW_FLAG.set("SERIAL-LOCATED", "NO");
        } else {
            xxMessage();
        }
    }

    /** VHCF01IS-CK-SEC: an axle that is not in service, or not whole, is an exception (EXP / EXPX) */
    protected void ckSec() {
        if (eq(IW_SV2.at("EQ-PARM"), "AXLE1")) IW_MSG.set("AXLE-MSG-01-6", "1");
        else if (eq(IW_SV2.at("EQ-PARM"), "AXLE2")) IW_MSG.set("AXLE-MSG-01-6", "2");
        else if (eq(IW_SV2.at("EQ-PARM"), "AXLE3")) IW_MSG.set("AXLE-MSG-01-6", "3");
        else if (eq(IW_SV2.at("EQ-PARM"), "AXLE4")) IW_MSG.set("AXLE-MSG-01-6", "4");
        if (eq(IW_FLAG.at("SERIAL-LOCATED"), "SRP") || eq(IW_FLAG.at("SERIAL-LOCATED"), "CAR")) return;
        CarMem.Ref stat = D_DATA.at("SERIAL-STAT");
        if (eq(stat, "RMV") || eq(stat, "STO") || eq(stat, "VEN") || eq(stat, "SRV")) {
            IW_MSG.set("AXLE-MSG-01-1", "Axle Serial number ");
            IW_MSG.set("AXLE-MSG-01-2", D_CRIT.at("SERIAL-NO"));
            IW_MSG.set("AXLE-MSG-01-3", " was not added to car ");
            IW_MSG.set("AXLE-MSG-01-4", IW_01.at("CAR-NO"));
            IW_MSG.set("AXLE-MSG-01-5", ", position ");
            IW_MSG.set("AXLE-MSG-01-7", ". Invalid Axle status = ");
            IW_MSG.set("AXLE-MSG-01-8", D_DATA.at("SERIAL-STAT"));
            IW_MSG.set("FINAL-MESSAGE", IW_MSG.at("AXLE-MSG-01"));
            IW_MSG.set("ERROR-CNT", 1);
            exp();
        } else if (ne(stat, "SEC")) {
            missingParts();
            exp();
        } else if (ne(D_DATA.at("FINAL-COUNT"), 5)) {
            missingParts();
            expx();
        }
    }

    private void missingParts() {
        IW_MSG.set("AXLE-MSG-1", "Axle Serial number ");
        IW_MSG.set("AXLE-MSG-2", D_CRIT.at("SERIAL-NO"));
        IW_MSG.set("AXLE-MSG-3", "is invalid.  Missing part(s)");
        IW_MSG.set("FINAL-MESSAGE", IW_MSG.at("AXLE-MSG"));
        IW_MSG.set("ERROR-CNT", 1);
    }

    // ---- brake discs ----------------------------------------------------------------------------------------------

    /** VHCF01IS-V-DISC: the four disc serials (none blank on an ADD, none the same), then each disc (V-DISCn) */
    protected void vDisc() {
        IW_FLAG.set("INVALID-IND", "N");
        if ((eq(IW.at("DISC-SERIAL-01"), "  ") || eq(IW.at("DISC-SERIAL-02"), "  ") || eq(IW.at("DISC-SERIAL-03"), "  ")
                || eq(IW.at("DISC-SERIAL-04"), "  ")) && (action(NO_ACTION) || action("  "))) {
            IW_FLAG.set("INVALID-IND", "Y");
            IW_MSG.set("FINAL-MESSAGE", "DISC Serial #s can not be blank. Please double check. ");
        } else if (same("DISC-SERIAL-")) {
            IW_FLAG.set("INVALID-IND", "Y");
            IW_MSG.set("FINAL-MESSAGE", "DISC Serial #s can not be the same.  Please double check. ");
        } else {
            for (int i = 1; i <= 4; i++) {
                if (i > 1 && !eq(IW_FLAG.at("INVALID-IND"), "N")) continue;
                if (ne(IW_01.at("ACTION-DATA"), SERIAL_ON) || eq(IW_SV2.at("EQ-PARM"), "DISC" + i)) vDiscN(i);
            }
        }
    }

    /** VHCF01IS-V-DISC1 */
    protected void vDisc1() {
        vDiscN(1);
    }

    /** VHCF01IS-V-DISC2 */
    protected void vDisc2() {
        vDiscN(2);
    }

    /** VHCF01IS-V-DISC3 */
    protected void vDisc3() {
        vDiscN(3);
    }

    /** VHCF01IS-V-DISC4 */
    protected void vDisc4() {
        vDiscN(4);
    }

    private void vDiscN(int i) {
        String ki = k(i), ser = "DISC-SERIAL-" + ki;
        String truck = i <= 2 ? "X" : "Y";
        CarMem fCrit = i <= 2 ? F_CRIT_X : F_CRIT_Y;
        String stat = i == 1 ? "SURV" : "INCP";
        if (eq(IW_SV2.at("EQ-PARM"), "DISC" + i)) {
            gGeo();
            discRange("DISC-" + i + "-ANVIL", "ANVIL", ser, "-DISC #" + i + " anvil out of range: (", "DISC-MSG-4-");
            discRange("DISC-" + i + "-PISTON", "PISTON", ser, "-DISC #" + i + " piston out of range: (", i == 2 ? "DISC-MSG-2-" : "DISC-MSG-4-");
        }
        if (eq(IW.at(ser), IW_SAVE.at("SAVE-DISC-SER-" + ki)) && ne(IW_SAVE.at("SAVE-DISC-SER-" + ki), "A-EXCEPT")) {
            IW_FLAG.set("DISC-" + ki + "-IN-TABLE", "Y");
            IW_SAVE.set("SAVE-DISC-SER-" + ki, "A-EXCEPT");
            IW_FLAG.set("CMPNT-STAT", stat);
            Q_DATA.set("MSG-02A", "is on another car.  ");
            expDisc(i);
        } else if (eq(IW.at(ser), IW_SAVE.at("SV-DISC-SER-" + ki)) && ne(IW_SAVE.at("SV-DISC-SER-" + ki), "A-EXCEPT")) {
            IW_FLAG.set("DISC-" + ki + "-IN-TABLE", "Y");
            if (i > 1) IW_SAVE.set("SAVE-DISC-SER-" + ki, "A-EXCEPT");
            IW_FLAG.set("CMPNT-STAT", stat);
            Q_DATA.set("MSG-02A", "is on another truck.  ");
            expDisc(i);
        }
        D_CRIT.set("SERIAL-NO", IW.at(ser));
        D_CRIT.set("CMPNT-EQUIP-TYPE", "BRAKE DISC");
        D_CRIT.set("POSN-CD", String.valueOf(i));
        ckSer();
        if (eq(IW.at("CONTINUE-CAR-DISC" + ki), "Y") && eq(IW.at(ser), IW_SAVEX.at(ser))) return;
        IW_SAVE.set("SV-DISC-" + ki + "-STOCK-NO", D_DATA.at("STOCK-NO"));
        if (eq(IW_FLAG.at("SERIAL-LOCATED"), "SRP")) {
            IW_MSG.set("MSG-01", "SERIAL#: ");
            IW_MSG.set("SERIAL-NO", IW.at(ser));
            IW_MSG.set("MSG-02", "-DISC #" + i + " serial has been scrapped.  Please re-enter the serial number");
            IW_FLAG.set("INVALID-IND", "Y");
        } else if (eq(IW_FLAG.at("SERIAL-LOCATED"), "CAR")) {
            IW.set("SERIAL-LOCATED-DISC" + ki, "CAR");
            IW.set("CONTINUE-CAR-DISC" + ki, "Y");
            IW_FLAG.set("DISC-" + ki + "-IN-TABLE", "Y");
            IW_SAVE.set("SAVE-DISC-SER-" + ki, IW.at(ser));
            IW_SAVEX.set(ser, IW.at(ser));
            IW_MSG.set("MSG-01", "SERIAL#:");
            IW_MSG.set("SERIAL-NO", IW.at(ser));
            IW_MSG.set("MSG-02", "-DISC #" + i + " is on anther car.  Do you want to continue (Press Update again to continue)");
            IW_FLAG.set("INVALID-IND", "Y");
            fCrit.set("EXCEP-CAR-NO-DC-" + i, D_DATA.at("CAR-NO"));
            T_CRIT_X.set("EXCEP-CAR-NO-DC-" + i, D_DATA.at("CAR-NO"));
        } else if (eq(IW_FLAG.at("SERIAL-LOCATED"), "DB")) {
            if (eq(D_DATA.at("PARENT-SERIAL-NO"), "  ")) {
                IW_FLAG.set("DISC-" + ki + "-IN-TABLE", "Y");
            } else if (ne(D_DATA.at("PARENT-SERIAL-NO"), IW.at(truck + "-TRUCK-SERIAL"))
                    || ne(D_DATA.at("PARENT-STOCK-NO"), IW_SAVE.at("SV-" + truck + "-STOCK-NO"))) {
                IW_SAVE.set("SV-DISC-SER-" + ki, IW.at(ser));
                IW_MSG.set("MSG-01", "SERIAL#:");
                IW_MSG.set("SERIAL-NO", IW.at(ser));
                IW_MSG.set("MSG-02", "-DISC #" + i + " is on anther truck.  Do you want to continue (Press Update again to continue)");
                IW_FLAG.set("INVALID-IND", "Y");
            }
        }
    }

    /** a disc's anvil or piston outside VHCF01P's range: an error line (the message shows the anvil range) */
    private void discRange(String field, String range, String ser, String msg1, String secondDot) {
        if (!(cmp(IW.at(field), P_DATA.at(range + "-VALID-FROM")) < 0 || cmp(IW.at(field), P_DATA.at(range + "-VALID-TO")) > 0)) return;
        increment(IW_MSG, "ERROR-CNT", 1);
        IW_MSG.set("ER-SER-NO", IW.at(ser), errorCnt());
        IW_MSG.set("DISC-MSG-1", msg1);
        IW_PASSVALUE.set("VALID-FROM-X", P_DATA.at("ANVIL-VALID-FROM"));
        IW_PASSVALUE.set("VALID-TO-X", P_DATA.at("ANVIL-VALID-TO"));
        IW_MSG.set("DISC-MSG-2", IW_PASSVALUE.at("VALID-FROM-X"));
        IW_MSG.set("DISC-MSG-2-", ".");
        IW_MSG.set("DISC-MSG-2X", IW_PASSVALUE.at("VALID-FROM-X"));
        IW_MSG.set("DISC-MSG-3", " - ");
        IW_MSG.set("DISC-MSG-4", IW_PASSVALUE.at("VALID-TO-X"));
        IW_MSG.set(secondDot, ".");
        IW_MSG.set("DISC-MSG-4X", IW_PASSVALUE.at("VALID-TO-X"));
        IW_MSG.set("DISC-MSG-5", ") @");
        IW_MSG.set("ER-DESC", IW_MSG.at("DISC-MSG"), errorCnt());
    }

    /** VHCF01IS-EXP-DISC1 */
    protected void expDisc1() {
        expDisc(1);
    }

    /** VHCF01IS-EXP-DISC2 */
    protected void expDisc2() {
        expDisc(2);
    }

    /** VHCF01IS-EXP-DISC3 */
    protected void expDisc3() {
        expDisc(3);
    }

    /** VHCF01IS-EXP-DISC4 */
    protected void expDisc4() {
        expDisc(4);
    }

    private void expDisc(int i) {
        surveyRow("DISC", i);
    }
}
