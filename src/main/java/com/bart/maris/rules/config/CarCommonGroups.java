package com.bart.maris.rules.config;

import com.bart.maris.rules.Backend;
import java.math.BigDecimal;
import java.time.Clock;

/**
 * Car configuration (old VHCF01I): the groups the Update actions share, and SERIAL OFF. Translated from
 * VHCF01IS-MOVE-MSG (the error lines into the message), CLEARX, LIST-ON (List again after an Update), G-GEO (VHCF01P),
 * V-FLANGE, and VHCF01IS-OFF with SV-DATA (the highlighted parts, VHCF01S).
 *
 * <p>Kept as the screen did it: MOVE-MSG reads at most 10 error lines and stops at the first blank one, and cuts each
 * line at its first "@" (or at 89 characters); V-FLANGE checks the flange times 10 kept in a NUM(3,1) (so 12.5 is
 * checked as 25.0); SERIAL OFF with nothing highlighted only says so.
 */
public abstract class CarCommonGroups extends CarClickGroups {
    protected CarCommonGroups(Backend backend, Clock clock) {
        super(backend, clock);
    }

    /** VHCF01IS-MOVE-MSG: the error lines (ERROR-MESSAGE-OCCR, up to their "@") into FINAL-MESSAGE, comma separated */
    protected void moveMsg() {
        IW_MSG.set("ERROR-LOOP-INDEX", 1);
        IW_MSG.set("FINAL-INDEX", 0);
        IW_MSG.set("FINAL-ERROR-MSG", " ");
        IW_MSG.set("TEMP-ERROR-MSG", " ");
        IW_FLAG2.set("ERROR-SETFOCUS", "Y");
        if (cmp(IW_MSG.at("ERROR-CNT"), 0) <= 0) return;
        while (cmp(IW_MSG.at("ERROR-LOOP-INDEX"), 10) <= 0 && ne(IW_MSG.at("ERROR-MESSAGE-OCCR", n(IW_MSG.at("ERROR-LOOP-INDEX")).intValue()), " ")) {
            IW_MSG.set("CHAR-CNT", 1);
            IW_MSG.set("TEMP-ERROR-MSG", IW_MSG.at("ERROR-MESSAGE-OCCR", n(IW_MSG.at("ERROR-LOOP-INDEX")).intValue()));
            while (cmp(IW_MSG.at("CHAR-CNT"), 90) < 0) {
                CarMem.Ref c = IW_MSG.at("TEMP-MSG", n(IW_MSG.at("CHAR-CNT")).intValue());
                if (ne(c, "@")) {
                    increment(IW_MSG, "FINAL-INDEX", 1);
                    IW_MSG.set("FINAL-MSG", c, finalIndex());
                } else {
                    increment(IW_MSG, "FINAL-INDEX", 1);
                    IW_MSG.set("FINAL-MSG", ",", finalIndex());
                    increment(IW_MSG, "FINAL-INDEX", 1);
                    IW_MSG.set("FINAL-MSG", " ", finalIndex());
                    IW_MSG.set("CHAR-CNT", 82);
                }
                increment(IW_MSG, "CHAR-CNT", 1);
            }
            increment(IW_MSG, "ERROR-LOOP-INDEX", 1);
        }
        if (ne(IW_MSG.at("FINAL-INDEX"), 0)) {
            increment(IW_MSG, "FINAL-INDEX", -1);
            IW_MSG.set("FINAL-MSG", " ", finalIndex());
            IW_MSG.set("FINAL-MESSAGE", IW_MSG.at("FINAL-ERROR-MSG"));
        }
    }

    private int finalIndex() {
        return n(IW_MSG.at("FINAL-INDEX")).intValue();
    }

    /** {@code F = F + by} */
    protected static void increment(CarMem r, String field, int by) {
        r.set(field, n(r.at(field)).add(BigDecimal.valueOf(by)));
    }

    /** VHCF01IS-CLEARX */
    protected void clearx() {
        IW_SAVEX.clear();
        IW_FLAG.set("CAR-SETFOCUS", "Y");
        IW_FLAG2.set("LIST-DEFAULT", "Y");
        IW.set("SERIAL-LOCATED-AXLE01", "  ");
        for (String p : new String[] {"SERIAL-LOCATED-", "CONTINUE-CAR-"}) {
            for (String part : new String[] {"AXLE", "DISC", "TM"}) {
                for (int i = 1; i <= 4; i++) if (!(p.startsWith("SERIAL") && part.equals("AXLE") && i == 1)) IW.set(p + part + "0" + i, " ");
            }
        }
        for (String part : new String[] {"AXLE", "DISC", "TM"}) for (int i = 1; i <= 4; i++) IW_FLAG.set(part + "-0" + i + "-IN-TABLE", "N");
    }

    /** VHCF01IS-LIST-ON: the car listed again after an Update */
    protected void listOn() {
        IW.clear();
        IW_MSG.clear();
        IW_COLOR.clear();
        IW_SV2.clear();
        if (eq(IW_PASSVALUE.at("WHICH-GUI"), "VHMSRI")) IW_FLAG.set("HIDE-UPDATE", "Y");
        else IW_FLAG.set("SHOW-UPDATE", "Y");
        if (eq(IW_01.at("ACTION-IDX"), 0)) {
            IW_01.set("ACTION-IDX", 1);
            IW_01.set("ACTION-DATA", NO_ACTION);
        }
        IW05_PASSVALUE.set("CAR-NO", IW_PASSVALUE.at("CAR-NO"));
        valid();
        if (flagged("CAR-IS-VALID")) {
            IW_FLAG2.set("LIST-DISABLE", "Y");
            gTruck();
            if (flaggedN("TRUCK-IS-FOUND")) {
                enableUpdateUnlessHidden();
                IW_FLAG.set("TRUCK-SETFOCUS", "Y");
                IW_MSG.set("FINAL-MESSAGE", NO_DATA);
            } else if (action(NO_ACTION)) {
                IW_FLAG.set("DISABLE-UPDATE", "Y");
            }
        } else {
            IW_FLAG.set("DISABLE-UPDATE", "Y");
        }
        IW_FLAG2.set("TRUCK-X-SETFOCUS", "Y");
        disableSerialButtons();
    }

    /** VHCF01IS-G-GEO: the wheel measurement ranges (VHCF01P) */
    protected void gGeo() {
        call("VHCF01P", XDCONTROL, P_CRIT, P_DATA);
    }

    /** VHCF01IS-V-FLANGE: the flange (PASSVALUE.FLANGE-SAVE) must end with .0 or .5 */
    protected void vFlange() {
        IW_PASSVALUE.set("FLANGE-SAVE-REMAINDER", 0);
        IW_PASSVALUE.set("FLANGE-SAVE", n(IW_PASSVALUE.at("FLANGE-SAVE")).multiply(BigDecimal.TEN));
        IW_PASSVALUE.set("FLANGE-SAVE-REMAINDER", n(IW_PASSVALUE.at("FLANGE-SAVE")).remainder(BigDecimal.valueOf(5)));
        if (eq(IW_PASSVALUE.at("FLANGE-SAVE-REMAINDER"), 0)) return;
        increment(IW_MSG, "ERROR-CNT", 1);
        IW_MSG.set("FLANGE-MSG-01", "Wheel ");
        IW_MSG.set("FLANGE-MSG-03", "-Flange should end with '.0' or '.5'");
        IW_MSG.set("ER-DESC", IW_MSG.at("FLANGE-MSG"), n(IW_MSG.at("ERROR-CNT")).intValue());
    }

    // ---- SERIAL OFF ----------------------------------------------------------------------------------------------

    /** VHCF01IS-OFF: the highlighted parts come off the car (VHCF01S), then the car is listed again */
    protected void off() {
        svData();
        if (cmp(IW_SV2.at("SV2-CNT"), 1) > 0) {
            for (int i = 1; i <= 30; i++) S_DATA.set("DATA_ROW", IW_SV2.at("DATA_ROW", i), i);
            S_DATA.set("S-REC-CNT", IW_SV2.at("SV2-CNT"));
            S_CRIT.set("CAR-NO", IW_SV2.at("CAR-NO"));
            S_CRIT.set("TERM-LAST-UPD", IW_PASSVALUE.at("TERM-LAST-UPD"));
            S_CRIT.set("SHOP-LOC", IW.at("LOC"));
            S_CRIT.set("EMPL-NO", IW.at("EMPL-NO"));
            S_DATA.set("CURR-SCHD-PM-NO", IW_SAVE.at("CURR-SCHD-PM-NO"));
            S_DATA.set("HOME-YRD", IW_SAVE.at("HOME-YRD"));
            S_CRIT.set("HOME-YRD", A_DATA.at("HOME-YRD"));
            S_CRIT.set("CURRENT-ACTION", "OFF");
            S_CRIT.set("CONFIG-CMPNT-STAT", A_DATA.at("CONFIG-CMPNT-STAT"));
            S_CRIT.set("CONFIG-CMPNT-TYPE", A_DATA.at("CONFIG-CMPNT-TYPE"));
            call("VHCF01S", XDCONTROL, S_CRIT, S_DATA, S_DATA_1);
            if (urcOk()) {
                clearx();
                listOn();
                IW_FLAG.set("DISABLE-UPDATE", "Y");
                IW_MSG.set("FINAL-MESSAGE", "COMPONENT(S) SELECTED ARE REMOVED");
            } else {
                xxMessage();
            }
        } else {
            IW_MSG.set("FINAL-MESSAGE", "No Component is Selected to Remove");
        }
    }

    /** VHCF01IS-SV-DATA: the highlighted parts (CLICK 1) into VHCF01IW-SV2's rows */
    protected void svData() {
        IW_SV2.set("SV2-CNT", 1);
        IW_SV2.set("ACTION-SELECTED", IW_01.at("ACTION-DATA"));
        svTruck("TRUCK1", "X");
        svTruck("TRUCK2", "Y");
        for (int[] side : new int[][] {{1, 2}, {3, 4}}) {
            for (String[] p : new String[][] {{"AXLE", "AXLE"}, {"DISC", "BRAKE DISC"}, {"TM", "TRACTION MOTOR"}}) {
                for (int i = side[0]; i <= side[1]; i++) {
                    String k = "0" + i;
                    if (!(eq(IW_CLICK.at(p[0] + i + "-CLICK"), 1) && ne(IW.at(p[0] + "-SERIAL-" + k), " "))) continue;
                    int row = sv2Cnt();
                    IW_SV2.set("CMPNT-SERIAL-NO", IW.at(p[0] + "-SERIAL-" + k), row);
                    IW_SV2.set("CMPNT-EQUIP-TYPE", p[1], row);
                    IW_SV2.set("POSN-CD", i + " ", row);
                    IW_SV2.set("STOCK-NO", IW.at(p[0] + "-STOCK-" + k), row);
                    IW_SV2.set("PARENT-STOCK-NO", IW_03.at(p[0] + "-PARENT-STOCK-" + k), row);
                    IW_SV2.set("PARENT-SERIAL-NO", IW_03.at(p[0] + "-PARENT-SERIAL-" + k), row);
                    IW_SV2.set("PARENT-POSN-CD", IW_03.at(p[0] + "-PARENT-POSN-" + k), row);
                    IW_SV2.set("CMPNT-CUM-HRS", IW_03.at(p[0] + "-CMPNT-CUM-HR-" + k), row);
                    increment(IW_SV2, "SV2-CNT", 1);
                }
            }
        }
        IW_SV2.set("CAR-NO", IW_01.at("CAR-NO"));
    }

    private int sv2Cnt() {
        return n(IW_SV2.at("SV2-CNT")).intValue();
    }

    private void svTruck(String part, String t) {
        if (!(eq(IW_CLICK.at(part + "-CLICK"), 1) && ne(IW.at(t + "-TRUCK-SERIAL"), " "))) return;
        int row = sv2Cnt();
        IW_SV2.set("CMPNT-SERIAL-NO", IW.at(t + "-TRUCK-SERIAL"), row);
        IW_SV2.set("CMPNT-EQUIP-TYPE", "TRUCK", row);
        IW_SV2.set("POSN-CD", t, row);
        IW_SV2.set("STOCK-NO", IW.at(t + "-TRUCK-STOCK"), row);
        increment(IW_SV2, "SV2-CNT", 1);
    }
}
