package com.bart.maris.rules.config;

import com.bart.maris.rules.Backend;
import java.time.Clock;

/**
 * Car configuration (old VHCF01I): opening the window, Clear, choosing an action and List. Translated from
 * VHCF01IS-CLEAR / INIT4 (Clear, also run when the window opens), VHCF01IS-INIT with INIT-X (VH01A02, the user group's
 * access) and GRP-ACCES, VHCF01IS-INIT3 (an action chosen), and VHCF01IS-LIST with VALID (VHCF01A), G-TRUCK (VHCF01B),
 * M-DATA, EMP-NOX, WHEEL / DISC / TM with G-DETAIL (VHCF01C), SET-EDIT, S-UNEDIT, INIT2 and INIT2-C.
 *
 * <p>Kept as the screen did it: VHCF01IS-INIT calls VHCF01G for the yard list but nothing shows it; INIT2 (SERIAL ON)
 * sets the bare TRK-X-UNEDIT .. flags, which are VHCF01IW-FLAG's; a "No data found" List leaves DISABLE-TRUCK-Y set,
 * which clicks Push_Button21 and so disables the axle 3 serial button too.
 */
public abstract class CarListGroups extends CarScreen {
    protected static final String NO_ACTION = "NO ACTION SELECTED", SERIAL_OFF = "TRUCK,AXLE, MOTOR, DISC - SERIAL OFF",
            SERIAL_ON = "TRUCK,AXLE, MOTOR, DISC - SERIAL ON", GEOMETRY = "GEOMETRY DATA",
            NO_DATA = "No data found for this Car; Please enter new data and press UPDATE Button to add";

    protected CarListGroups(Backend backend, Clock clock) {
        super(backend, clock);
        group("VHCF01IS-CLEAR", this::clear);
        group("VHCF01IS-INIT4", this::init4);
        group("VHCF01IS-INIT", this::init);
        group("VHCF01IS-INIT-X", this::initX);
        group("VHCF01IS-GRP-ACCES", this::grpAcces);
        group("VHCF01IS-INIT3", this::init3);
        group("VHCF01IS-LIST", this::list);
        group("VHCF01IS-PRINT", this::print);
    }

    // ---- small helpers --------------------------------------------------------------------------------------------

    /** each VHCF01IW-FLAG field named set to "Y", in order */
    protected void flag(String... fields) {
        for (String f : fields) IW_FLAG.set(f, "Y");
    }

    /** VHCF01IW-FLAG.F == "Y" */
    protected boolean flagged(String field) {
        return eq(IW_FLAG.at(field), "Y");
    }

    protected boolean action(String a) {
        return eq(IW_01.at("ACTION-DATA"), a);
    }

    /** XDCONTROL.URC == 0 || XDCONTROL.URC == 4 */
    protected boolean urcOk() {
        return eq(XDCONTROL.at("URC"), 0) || eq(XDCONTROL.at("URC"), 4);
    }

    protected boolean urc(int code) {
        return eq(XDCONTROL.at("URC"), code);
    }

    /** XXMESSAGE.UMSGCODE / UMSGINS[1..3] = XDCONTROL's */
    protected void xxMessage() {
        XXMESSAGE.set("UMSGCODE", XDCONTROL.at("UMSGCODE"));
        for (int i = 1; i <= 3; i++) XXMESSAGE.set("UMSGINS", XDCONTROL.at("UMSGINS", i), i);
    }

    /** VHCF01IW-CNT.X (the row the M-DATA loop is on) */
    protected int x() {
        return n(IW_CNT.at("X")).intValue();
    }

    /** the 14 serial buttons disabled, both trucks selectable (the block INIT2 / INIT3 / INIT4 / LIST share) */
    protected void disableSerialButtons() {
        flag("DISABLE-AXLE-01", "DISABLE-AXLE-02", "DISABLE-AXLE-03", "DISABLE-AXLE-04", "DISABLE-DISC-01", "DISABLE-DISC-02",
                "DISABLE-DISC-03", "DISABLE-DISC-04", "DISABLE-TM-01", "DISABLE-TM-02", "DISABLE-TM-03", "DISABLE-TM-04",
                "DISABLE-TRUCK-X", "DISABLE-TRUCK-Y", "Y-IS-SELECT", "X-IS-SELECT");
    }

    // ---- Clear and opening --------------------------------------------------------------------------------------

    /** VHCF01IS-CLEAR */
    protected void clear() {
        IW_01.clear();
        IW.clear();
        IW_SAVE.clear();
        IW_CNT.clear();
        IW_MSG.clear();
        IW_01.set("OPTION-XY", 1);
        Q_DATA.set("REC-CNT", 0);
        IW_SAVEX.clear();
        T_CRIT_X.clear();
        F_CRIT_X.clear();
        F_CRIT_Y.clear();
        IW_FLAG.set("CAR-SETFOCUS", "Y");
        IW_FLAG2.set("LIST-DEFAULT", "Y");
        IW.set("SERIAL-LOCATED-AXLE01", "  ");
        for (String f : new String[] {"SERIAL-LOCATED-AXLE02", "SERIAL-LOCATED-AXLE03", "SERIAL-LOCATED-AXLE04", "SERIAL-LOCATED-DISC01",
                "SERIAL-LOCATED-DISC02", "SERIAL-LOCATED-DISC03", "SERIAL-LOCATED-DISC04", "SERIAL-LOCATED-TM01", "SERIAL-LOCATED-TM02",
                "SERIAL-LOCATED-TM03", "SERIAL-LOCATED-TM04", "CONTINUE-CAR-AXLE01", "CONTINUE-CAR-AXLE02", "CONTINUE-CAR-AXLE03",
                "CONTINUE-CAR-AXLE04", "CONTINUE-CAR-DISC01", "CONTINUE-CAR-DISC02", "CONTINUE-CAR-DISC03", "CONTINUE-CAR-DISC04",
                "CONTINUE-CAR-TM01", "CONTINUE-CAR-TM02", "CONTINUE-CAR-TM03", "CONTINUE-CAR-TM04"}) IW.set(f, " ");
        IW_PARM.set("TRUCK", " ");
        if (flagged("HIDE-UPDATE")) IW_FLAG.set("HIDE-UPDATE", "Y");
    }

    /** VHCF01IS-INIT4 (after Clear) */
    protected void init4() {
        IW_SV2.clear();
        IW_CLICK.clear();
        IW_COLOR.clear();
        IW_FLAG.set("INVALID-IND", "N");
        sUnedit();
        disableSerialButtons();
        if (eq(IW_MSG.at("FINAL-MESSAGE"), NO_DATA)) {
            IW_FLAG2.set("TRUCK-X-SETFOCUS", "Y");
        } else if (action(NO_ACTION)) {
            IW_FLAG.set("DISABLE-UPDATE", "Y");
        }
    }

    /** VHCF01IS-INIT (the window opened) */
    protected void init() {
        IW_SAVE.clear();
        IW_SV2.clear();
        IW_COLOR.clear();
        IW_FLAG.set("INVALID-IND", "N");
        IW_01.set("ACTION-IDX", 1);
        IW.clear();
        IW_FLAG.set("Y-IS-SELECT", "Y");
        IW_FLAG.set("X-IS-SELECT", "Y");
        call("VHCF01G", XDCONTROL, G_CRIT, G_DATA);
        if (urcOk()) {
            IW_CNT.set("YRD-ROW-CNT", XDCONTROL.at("UROWCNT"));
            IW_TRIGGER.set("LOAD-YRD-DATA", "Y");
        } else {
            xxMessage();
            return;
        }
        if (ne(IW_01.at("CAR-NO"), "  ")) IW_FLAG.set("EXE-LIST", "Y");
    }

    /** VHCF01IS-INIT-X: the user group's access to the screen's parts (VH01A02) */
    protected void initX() {
        VH01A02_CRIT.set("USER-GRP", VH01A01_DATA.at("USER-GROUP"));
        VH01A02_CRIT.set("GUI-NAME", "VHCF1I");
        XXEXT_CALL.set("UEXTNAM", "VH001I");
        XXEXT_CALL.set("UAPPLNAM", "VH01A02");
        call("VH01A02", XDCONTROL, VH01A02_CRIT, VH01A02_DATA);
        checkExt();
        if (eq(XXEXT_CALL.at("URC"), 0) && !urcOk()) xxMessage();
    }

    /** MRSCommonCode.XXA0IS-CHECK_EXT: whether the last call went through */
    protected void checkExt() {
        if (eq(errorCode, "00000000") || eq(errorCode, " ")) {
            XXEXT_CALL.set("URC", 0);
        } else {
            XXEXT_CALL.set("URC", 99);
            XXMESSAGE.set("UMSGCODE", "EXT CALL ERROR");
            XXMESSAGE.set("UMSGINS", XXEXT_CALL.at("UEXTNAM"), 1);
            XXMESSAGE.set("UMSGINS", XXEXT_CALL.at("UAPPLNAM"), 2);
            XXMESSAGE.set("UMSGINS", errorCode, 3);
        }
    }

    /** VHCF01IS-GRP-ACCES */
    protected void grpAcces() {
        if (in("pbtSurveyUpd", VH01A02_DATA, "PART-NAME")) {
            if (eq(VH01A02_DATA.at("ACCESS-ALLOW", arrayIndex), "N")) IW_FLAG.set("HIDE-UPDATE", "Y");
            else IW_FLAG.set("ENABLE-UPDATE", "Y");
        } else {
            IW_FLAG.set("ENABLE-UPDATE", "Y");
        }
    }

    /** VHCF01IS-PRINT: hands the car to the report window (VFCF05I), which this API does not open */
    protected void print() {
        IW05_PASSVALUE.set("CAR-NO", IW_PASSVALUE.at("CAR-NO"));
    }

    // ---- an action chosen ---------------------------------------------------------------------------------------

    /** VHCF01IS-INIT3 */
    protected void init3() {
        IW_SV2.clear();
        IW_CLICK.clear();
        IW_COLOR.clear();
        IW_FLAG.set("INVALID-IND", "N");
        if (flaggedN("TRUCK-IS-FOUND")) {
            setEdit();
            IW_FLAG2.set("TRUCK-Y-SETFOCUS", "Y");
            IW_FLAG2.set("UPDATE-DEFAULT", "Y");
        } else {
            sUnedit();
        }
        disableSerialButtons();
        if (eq(IW_MSG.at("FINAL-MESSAGE"), NO_DATA)) {
            IW_FLAG2.set("TRUCK-X-SETFOCUS", "Y");
        } else if (action(NO_ACTION)) {
            if (ne(IW_FLAG.at("HIDE-UPDATE"), "Y")) IW_FLAG.set("DISABLE-UPDATE", "Y");
            else IW_FLAG.set("HIDE-UPDATE", "Y");
        }
    }

    protected boolean flaggedN(String field) {
        return eq(IW_FLAG.at(field), "N");
    }

    /** VHCF01IS-SET-EDIT */
    protected void setEdit() {
        flag("TRK-X-EDIT", "TRK-Y-EDIT", "AXLE1-EDIT", "AXLE2-EDIT", "AXLE3-EDIT", "AXLE4-EDIT", "DISC1-EDIT", "DISC2-EDIT", "DISC3-EDIT",
                "DISC4-EDIT", "DISC1-GEO-EDIT", "DISC2-GEO-EDIT", "DISC3-GEO-EDIT", "DISC4-GEO-EDIT", "EMP-NO-EDIT", "SHOP-LOC-EDIT");
        boolean dc = eq(IW_SAVE.at("AC-DC-CD"), "DC");
        if (action(NO_ACTION) || action(" ")) {
            flag("TM1-EDIT", "TM2-EDIT", "TM3-EDIT", "TM4-EDIT");
            if (dc) flag("TM1-GEO-EDIT", "TM2-GEO-EDIT", "TM3-GEO-EDIT", "TM4-GEO-EDIT");
            else flag("TM1-GEO-UNEDIT", "TM2-GEO-UNEDIT", "TM3-GEO-UNEDIT", "TM4-GEO-UNEDIT");
        } else if (dc) {
            flag("TM1-EDIT", "TM2-EDIT", "TM3-EDIT", "TM4-EDIT", "TM1-GEO-EDIT", "TM2-GEO-EDIT", "TM3-GEO-EDIT", "TM4-GEO-EDIT");
        } else {
            flag("TM1-UNEDIT", "TM2-UNEDIT", "TM3-UNEDIT", "TM4-UNEDIT", "TM1-GEO-UNEDIT", "TM2-GEO-UNEDIT", "TM3-GEO-UNEDIT", "TM4-GEO-UNEDIT");
        }
        flag("WHEEL12-EDIT", "WHEEL34-EDIT", "WHEEL56-EDIT", "WHEEL78-EDIT");
    }

    /** VHCF01IS-S-UNEDIT */
    protected void sUnedit() {
        flag("TRK-X-UNEDIT", "TRK-Y-UNEDIT", "AXLE1-UNEDIT", "AXLE2-UNEDIT", "AXLE3-UNEDIT", "AXLE4-UNEDIT", "DISC1-UNEDIT", "DISC2-UNEDIT",
                "DISC3-UNEDIT", "DISC4-UNEDIT", "DISC1-GEO-UNEDIT", "DISC2-GEO-UNEDIT", "DISC3-GEO-UNEDIT", "DISC4-GEO-UNEDIT", "TM1-UNEDIT",
                "TM2-UNEDIT", "TM3-UNEDIT", "TM4-UNEDIT", "TM1-GEO-UNEDIT", "TM2-GEO-UNEDIT", "TM3-GEO-UNEDIT", "TM4-GEO-UNEDIT",
                "WHEEL12-UNEDIT", "WHEEL34-UNEDIT", "WHEEL56-UNEDIT", "WHEEL78-UNEDIT");
    }

    // ---- List ---------------------------------------------------------------------------------------------------

    /** VHCF01IS-LIST */
    protected void list() {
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
                if (ne(IW_FLAG.at("HIDE-UPDATE"), "Y")) IW_FLAG.set("ENABLE-UPDATE", "Y");
                else IW_FLAG.set("HIDE-UPDATE", "Y");
                IW_FLAG.set("TRUCK-SETFOCUS", "Y");
                IW_MSG.set("FINAL-MESSAGE", NO_DATA);
            } else if (action(NO_ACTION)) {
                IW_FLAG.set("DISABLE-UPDATE", "Y");
            }
        } else {
            IW_FLAG.set("DISABLE-UPDATE", "Y");
            IW_FLAG.set("DISABLE-UPDATE", "Y");
            IW_FLAG.set("CAR-IS-VALID", "N");
            notValidCar();
        }
        if (flaggedN("TRUCK-IS-FOUND") && action(NO_ACTION)) {
            setEdit();
            IW_FLAG2.set("TRUCK-X-SETFOCUS", "Y");
            disableSerialButtons();
        } else {
            init2();
        }
    }

    /** "CAR is not a valid Car No" */
    private void notValidCar() {
        IW_MSG.set("FINAL-MSG-1", A_CRIT.at("CAR-NO"));
        IW_MSG.set("FINAL-MSG-2", " is not a valid Car No");
        IW_MSG.set("FINAL-MESSAGE", IW_MSG.at("FINAL-MSG-ALL"));
        IW_FLAG.set("CAR-SETFOCUS", "Y");
    }

    /** VHCF01IS-VALID: the car (VHCF01A) */
    protected void valid() {
        A_CRIT.set("CAR-NO", IW_01.at("CAR-NO"));
        call("VHCF01A", XDCONTROL, A_CRIT, A_DATA);
        if (urcOk()) {
            IW_FLAG.set("CAR-IS-VALID", "Y");
            for (String f : new String[] {"CAR-TYPE", "HOME-YRD", "CURR-SCHD-PM-NO", "AC-DC-CD", "CONFIG-CMPNT-STAT"}) IW_SAVE.set(f, A_DATA.at(f));
        } else if (urc(100)) {
            IW_FLAG.set("CAR-IS-VALID", "N");
            notValidCar();
        } else {
            xxMessage();
        }
    }

    /** VHCF01IS-G-TRUCK: the car's trucks and parts (VHCF01B) */
    protected void gTruck() {
        B_CRIT.set("CAR-NO", IW_01.at("CAR-NO"));
        call("VHCF01B", XDCONTROL, B_CRIT, B_DATA);
        if (urcOk()) {
            IW_FLAG.set("TRUCK-IS-FOUND", "Y");
            IW_CNT.set("NUM-OF-ROW", XDCONTROL.at("UROWCNT"));
            mData();
        } else if (urc(100)) {
            IW_FLAG.set("TRUCK-IS-FOUND", "N");
        } else {
            xxMessage();
        }
    }

    /** VHCF01IS-M-DATA: VHCF01B's rows into the working record */
    protected void mData() {
        mDataRows(this::wheel, 0, "", 0, "");
    }

    /**
     * VHCF01IS-M-DATA and its copies M-DATA-X .. X4 (a truck typed: its axles' parts): the copies use WHEEL-X1 .. X4,
     * and on truck {@code gearTruck} a blank gear box position means position {@code gearAlt}; on truck
     * {@code bearTruck} a bearing at "B" means position {@code bearAlt} and one at "N" the position after it (0: none)
     */
    protected void mDataRows(Runnable wheel, int gearAlt, String gearTruck, int bearAlt, String bearTruck) {
        if (action(NO_ACTION) || action(" ") || action("LIST DATA")) {
            empNox();
            if (ne(IW.at("EMPL-NOX"), " ")) IW_MSG.set("FINAL-MESSAGE", " Employe ID and Shop Location represent final Survey");
        } else {
            IW.set("LOCX", " ");
            IW.set("EMPL-NOX", " ");
        }
        IW_CNT.set("X", 1);
        IW.set("DATE-CONFIG-UPD", B_DATA.at("DATE-CONFIG-UPD", x()));
        IW.set("TIME-CONFIG-UPD", B_DATA.at("TIME-CONFIG-UPD", x()));
        IW.set("DATE-CONFIG-UPDX", B_DATA.at("DATE-CONFIG-UPD", x()));
        IW.set("TIME-CONFIG-UPDX", B_DATA.at("TIME-CONFIG-UPD", x()));
        IW.set("TERM-CONFIG-UPD", B_DATA.at("TERM-CONFIG-UPD", x()));
        while (cmp(IW_CNT.at("X"), IW_CNT.at("NUM-OF-ROW")) <= 0) {
            int x = x();
            Object type = v(B_DATA.at("CMPNT-EQUIP-TYPE", x));
            if (eq(type, "TRUCK")) {
                String t = eq(B_DATA.at("POSN-CD", x), "X") ? "X" : "Y";
                IW.set(t + "-TRUCK-SERIAL", B_DATA.at("CMPNT-SERIAL-NO", x));
                IW.set(t + "-TRUCK-STOCK", B_DATA.at("STOCK-NO", x));
            } else if (eq(type, "AXLE")) {
                String k = "0" + posn(x, 3, 0, "");
                IW.set("AXLE-SERIAL-" + k, B_DATA.at("CMPNT-SERIAL-NO", x));
                IW.set("AXLE-STOCK-" + k, B_DATA.at("STOCK-NO", x));
                parents("AXLE", k, x);
            } else if (eq(type, "WHEEL")) {
                wheel.run();
            } else if (eq(type, "BRAKE DISC")) {
                disc();
            } else if (eq(type, "TRACTION MOTOR")) {
                tm();
            } else if (eq(type, "GEAR BOX")) {
                String k = "0" + posn(x, 3, gearAlt, gearTruck, " ");
                IW.set("GEAR-SERIAL-" + k, B_DATA.at("CMPNT-SERIAL-NO", x));
                IW.set("GEAR-STOCK-" + k, B_DATA.at("STOCK-NO", x));
            } else if (eq(type, "BEARING")) {
                String k = "0" + posn(x, 7, bearAlt, bearTruck, "B", "N");
                IW.set("BEAR-SERIAL-" + k, B_DATA.at("CMPNT-SERIAL-NO", x));
                IW.set("BEAR-STOCK-" + k, B_DATA.at("STOCK-NO", x));
            }
            IW_CNT.set("X", n(IW_CNT.at("X")).add(java.math.BigDecimal.ONE));
        }
    }

    /**
     * the position VHCF01B row x is in: "1 " .. "n " give 1 .. n (also, on truck {@code truck}, codes[j] gives position
     * altPos + j), checked in order; anything else is the last position (the old code's last "else" took it)
     */
    protected int posn(int x, int checked, int altPos, String truck, String... codes) {
        for (int i = 1; i <= checked; i++) {
            if (eq(B_DATA.at("POSN-CD", x), i + " ")) return i;
            int j = i - altPos;
            if (altPos > 0 && j >= 0 && j < codes.length && eq(IW_PARM.at("TRUCK"), truck) && eq(B_DATA.at("POSN-CD", x), codes[j])) return i;
        }
        return checked + 1;
    }

    /** VHCF01IW-03's parent stock, serial, position and hours for a part (AXLE, DISC, TM) at position k ("01" ..) */
    private void parents(String part, String k, int x) {
        IW_03.set(part + "-PARENT-STOCK-" + k, B_DATA.at("PARENT-STOCK-NO", x));
        IW_03.set(part + "-PARENT-SERIAL-" + k, B_DATA.at("PARENT-SERIAL-NO", x));
        IW_03.set(part + "-PARENT-POSN-" + k, B_DATA.at("PARENT-POSN-CD", x));
        IW_03.set(part + "-CMPNT-CUM-HR-" + k, B_DATA.at("CMPNT-CUM-HRS", x));
    }

    /** VHCF01IS-EMP-NOX: the final survey's employee and shop location */
    protected void empNox() {
        IW.set("EMPL-NO", B_DATA.at("FINAL-EMPL-NO"));
        IW.set("EMPL-NOX", IW.at("EMPL-NO"));
        if (eq(IW.at("LOC"), " ")) {
            IW.set("LOC", B_DATA.at("FINAL-SHOP-LOC"));
            IW.set("LOCX", IW.at("LOC"));
        }
        String[] yards = {"CY", "DY", "HY", "RY"};
        for (int i = 0; i < yards.length; i++) if (eq(B_DATA.at("FINAL-SHOP-LOC"), yards[i])) IW.set("LOC-IDX", i + 1);
    }

    /** VHCF01C_CRIT for VHCF01B row X, then VHCF01IS-G-DETAIL */
    private void detail(String partDesc) {
        C_CRIT.set("CMPNT-SERIAL-NO", B_DATA.at("CMPNT-SERIAL-NO", x()));
        C_CRIT.set("CMPNT-STOCK-NO", B_DATA.at("STOCK-NO", x()));
        C_CRIT.set("PART-DESC", partDesc);
        gDetail();
    }

    /** VHCF01IS-G-DETAIL: a part's measurements (VHCF01C) */
    protected void gDetail() {
        call("VHCF01C", XDCONTROL, C_CRIT, C_DATA);
        if (urcOk()) IW_FLAG.set("DETAIL-IS-FOUND", "Y");
        else if (urc(100)) IW_FLAG.set("DETAIL-IS-FOUND", "N");
        else xxMessage();
    }

    /** VHCF01IS-WHEEL (positions 1 .. 8; any other position is not shown) */
    protected void wheel() {
        wheelRow(0, "", false);
    }

    /**
     * VHCF01IS-WHEEL and its copies WHEEL-X1 .. X4: on truck {@code truck} a wheel at "B" is position {@code altPos} and
     * one at "N" the position after it; WHEEL-X3 does not show position 1's serial ({@code noSerial1})
     */
    protected void wheelRow(int altPos, String truck, boolean noSerial1) {
        detail("WHEEL");
        int x = x();
        for (int i = 1; i <= 8; i++) {
            int j = i - altPos;
            boolean alt = altPos > 0 && j >= 0 && j < 2 && eq(IW_PARM.at("TRUCK"), truck) && eq(B_DATA.at("POSN-CD", x), j == 0 ? "B" : "N");
            if (!eq(B_DATA.at("POSN-CD", x), i + " ") && !alt) continue;
            if (!(noSerial1 && i == 1)) IW.set("WHEEL-SERIAL-0" + i, B_DATA.at("CMPNT-SERIAL-NO", x));
            IW.set("WHEEL-STOCK-0" + i, B_DATA.at("STOCK-NO", x));
            IW.set("FLANGE-" + i, C_DATA.at("FLANGE-THICKNESS"));
            IW.set("DIAMETER-" + i, C_DATA.at("DIAMETER"));
            return;
        }
    }

    /** VHCF01IS-DISC (positions 1 .. 4; any other position is not shown) */
    protected void disc() {
        detail("DISC");
        int x = x();
        for (int i = 1; i <= 4; i++) {
            if (!eq(B_DATA.at("POSN-CD", x), i + " ")) continue;
            String k = "0" + i;
            IW.set("DISC-SERIAL-" + k, B_DATA.at("CMPNT-SERIAL-NO", x));
            IW.set("DISC-STOCK-" + k, B_DATA.at("STOCK-NO", x));
            parents("DISC", k, x);
            for (String m : new String[] {"WALL", "OVERALL", "ANVIL", "PISTON"}) IW.set("DISC-" + i + "-" + m, C_DATA.at(m));
            return;
        }
    }

    /** VHCF01IS-TM: the readings come in thousandths (positions 1 .. 3, anything else is 4) */
    protected void tm() {
        detail("TM");
        for (String r : new String[] {"TIR-A", "TIR-B", "TIR-C", "MTBT-A", "MTBT-B", "MTBT-C"}) {
            C_DATA.set("DC-READING-" + r, n(C_DATA.at("DC-READING-" + r)).multiply(java.math.BigDecimal.valueOf(1000)));
        }
        int x = x(), i = posn(x, 3, 0, "");
        String k = "0" + i;
        IW.set("TM-SERIAL-" + k, B_DATA.at("CMPNT-SERIAL-NO", x));
        IW.set("TM-STOCK-" + k, B_DATA.at("STOCK-NO", x));
        parents("TM", k, x);
        for (String r : new String[] {"TIR", "MTBT"}) {
            for (String c : new String[] {"A", "B", "C"}) IW.set("DC-READING-" + r + "-" + i + c, C_DATA.at("DC-READING-" + r + "-" + c));
        }
    }

    /** VHCF01IS-INIT2: what the chosen action lets the user edit and click */
    protected void init2() {
        IW_SV2.clear();
        IW_CLICK.clear();
        IW_COLOR.clear();
        IW_FLAG.set("INVALID-IND", "N");
        if (action(NO_ACTION) || action(" ") || action("LIST DATA")) {
            if (flaggedN("TRUCK-IS-FOUND")) {
                setEdit();
                IW_FLAG2.set("TRUCK-Y-SETFOCUS", "Y");
                if (ne(IW_FLAG.at("HIDE-UPDATE"), "Y")) IW_FLAG2.set("UPDATE-DEFAULT", "Y");
                else IW_FLAG.set("HIDE-UPDATE", "Y");
            } else {
                sUnedit();
            }
            disableSerialButtons();
        }
        if (action(SERIAL_OFF)) {
            IW_FLAG2.set("LIST-DEFAULT", "Y");
            if (eq(IW_01.at("OPTION-XY"), 1)) flag("X-IS-SELECT", "Y-IS-NOT-SELECT");
            else flag("Y-IS-SELECT", "X-IS-NOT-SELECT");
            enableUpdateUnlessHidden();
            sUnedit();
            serialButton("X-TRUCK-SERIAL", "TRUCK-X");
            serialButton("Y-TRUCK-SERIAL", "TRUCK-Y");
            serialButton("AXLE-SERIAL-01", "AXLE-01");
            serialButton("AXLE-SERIAL-02", "AXLE-02");
            serialButton("DISC-SERIAL-01", "DISC-01");
            serialButton("DISC-SERIAL-02", "DISC-02");
            serialButton("TM-SERIAL-01", "TM-01");
            serialButton("TM-SERIAL-02", "TM-02");
            serialButton("AXLE-SERIAL-03", "AXLE-03");
            serialButton("AXLE-SERIAL-04", "AXLE-04");
            serialButton("DISC-SERIAL-03", "DISC-03");
            serialButton("DISC-SERIAL-04", "DISC-04");
            serialButton("TM-SERIAL-03", "TM-03");
            serialButton("TM-SERIAL-04", "TM-04");
        }
        if (action(SERIAL_ON)) {
            IW_FLAG2.set("LIST-DEFAULT", "Y");
            enableUpdateUnlessHidden();
            boolean x = eq(IW_01.at("OPTION-XY"), 1);
            String t = x ? "X" : "Y";
            if (ne(IW.at(t + "-TRUCK-SERIAL"), "  ")) {
                IW_FLAG.set("TRK-" + t + "-UNEDIT", "Y");
                init2C();
            } else {
                IW_FLAG2.set("TRUCK-" + t + "-SETFOCUS", "Y");
                flag("TRK-" + t + "-EDIT", "AXLE1-UNEDIT", "WHEEL12-UNEDIT", "AXLE2-UNEDIT", "WHEEL34-UNEDIT", "AXLE3-UNEDIT", "WHEEL56-UNEDIT",
                        "AXLE4-UNEDIT", "WHEEL78-UNEDIT", "DISC1-UNEDIT", "DISC1-GEO-UNEDIT", "DISC2-UNEDIT", "DISC2-GEO-UNEDIT", "DISC3-UNEDIT",
                        "DISC3-GEO-UNEDIT", "DISC4-UNEDIT", "DISC4-GEO-UNEDIT", "TM1-UNEDIT", "TM1-GEO-UNEDIT", "TM2-UNEDIT", "TM2-GEO-UNEDIT",
                        "TM3-UNEDIT", "TM3-GEO-UNEDIT", "TM4-UNEDIT", "TM4-GEO-UNEDIT");
            }
            selectTruckAndFocus("AXLE1-SETFOCUS", "AXLE3-SETFOCUS");
        }
        if (action(GEOMETRY)) {
            selectTruckAndFocus("DISC1-GEO-SETFOCUS", "DISC3-GEO-SETFOCUS");
            if (ne(IW_FLAG.at("HIDE-UPDATE"), "Y")) {
                IW_FLAG.set("ENABLE-UPDATE", "Y");
                IW_FLAG2.set("UPDATE-DEFAULT", "Y");
            } else {
                IW_FLAG.set("HIDE-UPDATE", "Y");
            }
            flag("TRK-X-UNEDIT", "TRK-Y-UNEDIT", "AXLE1-UNEDIT", "AXLE2-UNEDIT", "AXLE3-UNEDIT", "AXLE4-UNEDIT", "DISC1-UNEDIT", "DISC2-UNEDIT",
                    "DISC3-UNEDIT", "DISC4-UNEDIT", "TM1-UNEDIT", "TM2-UNEDIT", "TM3-UNEDIT", "TM4-UNEDIT", "DISABLE-AXLE-01", "DISABLE-AXLE-02",
                    "DISABLE-AXLE-03", "DISABLE-AXLE-04", "DISABLE-DISC-01", "DISABLE-DISC-02", "DISABLE-DISC-03", "DISABLE-DISC-04",
                    "DISABLE-TM-01", "DISABLE-TM-02", "DISABLE-TM-03", "DISABLE-TM-04", "DISABLE-TRUCK-X", "DISABLE-TRUCK-Y");
            for (int i = 1; i <= 4; i++) {
                String w = "WHEEL" + (2 * i - 1) + (2 * i);
                IW_FLAG.set(ne(IW.at("AXLE-SERIAL-0" + i), "  ") ? w + "-EDIT" : w + "-UNEDIT", "Y");
            }
            for (int i = 1; i <= 4; i++) IW_FLAG.set(ne(IW.at("DISC-SERIAL-0" + i), "  ") ? "DISC" + i + "-GEO-EDIT" : "DISC" + i + "-GEO-UNEDIT", "Y");
            for (int i = 1; i <= 4; i++) {
                boolean edit = ne(IW.at("TM-SERIAL-0" + i), "  ") && eq(IW_SAVE.at("AC-DC-CD"), "DC");
                IW_FLAG.set(edit ? "TM" + i + "-GEO-EDIT" : "TM" + i + "-GEO-UNEDIT", "Y");
            }
            for (int i = 1; i <= 4; i++) IW_SV3.set("DISC-" + i + "-ANVIL", IW.at("DISC-" + i + "-ANVIL"));
            for (int i = 1; i <= 4; i++) IW_SV3.set("DISC-" + i + "-PISTON", IW.at("DISC-" + i + "-PISTON"));
            for (int i = 1; i <= 4; i++) {
                for (String c : new String[] {"A", "B", "C"}) {
                    IW_SV3.set("DC-READING-TIR-" + i + c, IW.at("DC-READING-TIR-" + i + c));
                    IW_SV3.set("DC-READING-MTBT-" + i + c, IW.at("DC-READING-MTBT-" + i + c));
                }
            }
            for (int i = 1; i <= 8; i++) IW_SV3.set("FLANGE-" + i, IW.at("FLANGE-" + i));
            for (int i = 1; i <= 8; i++) IW_SV3.set("DIAMETER-" + i, IW.at("DIAMETER-" + i));
        }
    }

    protected void enableUpdateUnlessHidden() {
        if (ne(IW_FLAG.at("HIDE-UPDATE"), "Y")) IW_FLAG.set("ENABLE-UPDATE", "Y");
        else IW_FLAG.set("HIDE-UPDATE", "Y");
    }

    /** OPTION-XY 1: truck X selectable (Y not), else the other way round; and a field to focus */
    protected void selectTruckAndFocus(String xFocus, String yFocus) {
        if (eq(IW_01.at("OPTION-XY"), 1)) {
            flag("X-IS-SELECT", "Y-IS-NOT-SELECT");
            IW_FLAG2.set(xFocus, "Y");
        } else {
            flag("Y-IS-SELECT", "X-IS-NOT-SELECT");
            IW_FLAG2.set(yFocus, "Y");
        }
    }

    /** a serial button enabled when its serial is shown, disabled otherwise */
    private void serialButton(String serial, String button) {
        if (eq(IW.at(serial), "  ")) IW_FLAG.set("DISABLE-" + button, "Y");
        else IW_FLAG.set("ENABLE-" + button, "Y");
    }

    /** VHCF01IS-INIT2-C: SERIAL ON for a truck that is on the car: the empty positions may be typed into */
    protected void init2C() {
        String[][] parts = {{"AXLE-SERIAL-01", "AXLE-01", "AXLE1", "AXLE-1-FOCUS", "WHEEL12"}, {"AXLE-SERIAL-02", "AXLE-02", "AXLE2", "AXLE-2-FOCUS", "WHEEL34"},
                {"AXLE-SERIAL-03", "AXLE-03", "AXLE3", "AXLE-3-FOCUS", "WHEEL56"}, {"AXLE-SERIAL-04", "AXLE-04", "AXLE4", "AXLE-4-FOCUS", "WHEEL78"}};
        for (String[] p : parts) {
            if (ne(IW.at(p[0]), "  ")) {
                IW_FLAG.set("DISABLE-" + p[1], "Y");
                IW_CLICK.set(p[2] + "-CLICK", 2);
                flag(p[2] + "-UNEDIT", p[4] + "-UNEDIT");
            } else {
                IW_CLICK.set(p[2] + "-CLICK", 1);
                flag("DISABLE-" + p[1], p[3], p[2] + "-EDIT", p[4] + "-EDIT");
            }
        }
        for (int i = 1; i <= 4; i++) {
            if (ne(IW.at("DISC-SERIAL-0" + i), "  ")) {
                IW_FLAG.set("DISABLE-DISC-0" + i, "Y");
                IW_CLICK.set("DISC" + i + "-CLICK", 2);
                flag("DISC" + i + "-UNEDIT", "DISC" + i + "-GEO-UNEDIT");
            } else {
                IW_FLAG.set("DISABLE-DISC-0" + i, "Y");
                IW_CLICK.set("DISC" + i + "-CLICK", 1);
                flag("DISC-" + i + "-FOCUS", "DISC" + i + "-EDIT", "DISC" + i + "-GEO-EDIT");
            }
        }
        for (int i = 1; i <= 4; i++) {
            if (ne(IW.at("TM-SERIAL-0" + i), "  ")) {
                IW_FLAG.set("DISABLE-TM-0" + i, "Y");
                IW_CLICK.set("TM" + i + "-CLICK", 2);
                flag("TM" + i + "-UNEDIT", "TM" + i + "-GEO-UNEDIT");
            } else {
                IW_CLICK.set("TM" + i + "-CLICK", 1);
                flag("DISABLE-TM-0" + i, "TM-" + i + "-FOCUS", "TM" + i + "-EDIT");
                if (eq(IW_SAVE.at("CAR-TYPE"), "C1") || eq(IW_SAVE.at("CAR-TYPE"), "C2")) IW_FLAG.set("TM" + i + "-GEO-EDIT", "Y");
            }
        }
        selectTruckAndFocus("AXLE1-SETFOCUS", "AXLE3-SETFOCUS");
    }
}
