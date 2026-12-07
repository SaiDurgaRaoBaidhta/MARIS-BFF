package com.bart.maris.rules.config;

import com.bart.maris.rules.Backend;
import java.time.Clock;

/**
 * Car configuration (old VHCF01I): a serial button clicked (VHCF01IS-CLICK with TRUCK-ENABLE-X / -Y and
 * TRUCK-DISABLE-X / -Y) and a truck serial typed (VHCF01IS-TRUCK: the truck, VHCF01W; MVE-TRK; AXLE1 / AXLE2 with
 * AXLE1-X .. AXLE4-X, its axles, VHCF01X; M-DATA-X .. X4 with WHEEL-X1 .. X4; CLEAR-X / CLEAR-Y).
 *
 * <p>Kept as the screen did it: Clear writes VHCF01IW-PARM.TRUCK, so VHCF01IS-TRUCK also runs when the window opens and
 * on every Clear (with a blank truck it does nothing); truck Y's VHCF01W rows are moved into VHCF01B_DATA even when the
 * call fails (truck X's only when it went through); a truck X call that comes back with another return code than 0 / 4
 * leaves the message and TRUCK-IS-FOUND as they were (truck Y's records 100 as not found); WHEEL-X3 does not show
 * position 1's wheel serial.
 */
public abstract class CarClickGroups extends CarListGroups {
    private static final String[] X_STOCKS = {"173588520", "193588603", "203588610"}, Y_STOCKS = {"173588515", "173588525", "193588618", "203588611"};

    protected CarClickGroups(Backend backend, Clock clock) {
        super(backend, clock);
        group("VHCF01IS-CLICK", this::click);
        group("VHCF01IS-TRUCK", this::truck);
    }

    // ---- a serial button clicked -----------------------------------------------------------------------------------

    /** VHCF01IS-CLICK: the part named by SER-PARM toggles between highlighted (1, YELLOW) and not (2, GRAY) */
    protected void click() {
        if (eq(IW_PARM.at("SER-PARM"), "TRUCK1") && ne(IW.at("X-TRUCK-SERIAL"), " ")) {
            if (toggle("TRUCK1")) truckEnableX();
            else truckDisableX();
        } else if (eq(IW_PARM.at("SER-PARM"), "TRUCK2") && ne(IW.at("Y-TRUCK-SERIAL"), " ")) {
            if (toggle("TRUCK2")) truckEnableY();
            else truckDisableY();
        }
        String[][] axlesDiscs = {{"AXLE1", "AXLE-SERIAL-01"}, {"AXLE2", "AXLE-SERIAL-02"}, {"AXLE3", "AXLE-SERIAL-03"}, {"AXLE4", "AXLE-SERIAL-04"},
                {"DISC1", "DISC-SERIAL-01"}, {"DISC2", "DISC-SERIAL-02"}, {"DISC3", "DISC-SERIAL-03"}, {"DISC4", "DISC-SERIAL-04"}};
        for (String[] p : axlesDiscs) {
            if (eq(IW_PARM.at("SER-PARM"), p[0]) && ne(IW.at(p[1]), " ")) { toggle(p[0]); break; }
        }
        for (int i = 1; i <= 4; i++) {
            if (eq(IW_PARM.at("SER-PARM"), "TM" + i) && ne(IW.at("TM-SERIAL-0" + i), " ")) { toggle("TM" + i); break; }
        }
        IW_FLAG.set("ENABLE-UPDATE", "Y");
    }

    /** a part's CLICK 1 -> 2 (GRAY, true), otherwise -> 1 (YELLOW, false) */
    private boolean toggle(String part) {
        if (eq(IW_CLICK.at(part + "-CLICK"), 1)) {
            IW_CLICK.set(part + "-CLICK", 2);
            IW_COLOR.set(part + "-COLOR", "GRAY");
            return true;
        }
        IW_CLICK.set(part + "-CLICK", 1);
        IW_COLOR.set(part + "-COLOR", "YELLOW");
        return false;
    }

    /** TRUCK-ENABLE-X */
    protected void truckEnableX() {
        flag("ENABLE-AXLE-01", "ENABLE-AXLE-02", "ENABLE-DISC-01", "ENABLE-DISC-02", "ENABLE-TM-01", "ENABLE-TM-02");
    }

    /** TRUCK-ENABLE-Y */
    protected void truckEnableY() {
        flag("ENABLE-AXLE-03", "ENABLE-AXLE-04", "ENABLE-DISC-03", "ENABLE-DISC-04", "ENABLE-TM-03", "ENABLE-TM-04");
    }

    /** TRUCK-DISABLE-X */
    protected void truckDisableX() {
        flag("DISABLE-AXLE-01", "DISABLE-AXLE-02", "DISABLE-DISC-01", "DISABLE-DISC-02", "DISABLE-TM-01", "DISABLE-TM-02");
    }

    /** TRUCK-DISABLE-Y */
    protected void truckDisableY() {
        flag("DISABLE-AXLE-03", "DISABLE-AXLE-04", "DISABLE-DISC-03", "DISABLE-DISC-04", "DISABLE-TM-03", "DISABLE-TM-04");
    }

    // ---- a truck serial typed --------------------------------------------------------------------------------------

    /** VHCF01IS-TRUCK: the truck typed (VHCF01W) and, when its stock fits the position, its axles' parts */
    protected void truck() {
        if (eq(IW_PARM.at("TRUCK"), "X")) {
            if (ne(IW.at("X-TRUCK-SERIAL"), " ")) {
                W_CRIT.set("CMPNT-SERIAL-NO", IW.at("X-TRUCK-SERIAL"));
                call("VHCF01W", XDCONTROL, W_CRIT, W_DATA);
                if (urcOk()) {
                    IW_FLAG.set("TRUCK-IS-FOUND", "Y");
                    IW_CNT.set("NUM-OF-ROW", XDCONTROL.at("UROWCNT"));
                    if (oneOf(W_CRIT.at("TRUCK-STOCK-NO"), X_STOCKS) || oneOf(W_CRIT.at("PREV-TRK-STOCK-NO"), X_STOCKS)) {
                        truckParts();
                    } else {
                        IW_MSG.set("FINAL-MESSAGE", "THE TRUCK SERIAL NO IS NOT VALID FOR X TRUCK");
                        clearX();
                        IW_FLAG.set("DISABLE-UPDATE", "Y");
                    }
                }
            }
        } else if (eq(IW_PARM.at("TRUCK"), "Y")) {
            if (ne(IW.at("Y-TRUCK-SERIAL"), " ")) {
                W_CRIT.set("CMPNT-SERIAL-NO", IW.at("Y-TRUCK-SERIAL"));
                call("VHCF01W", XDCONTROL, W_CRIT, W_DATA);
                mveTrk();
                if (urcOk()) {
                    IW_FLAG.set("TRUCK-IS-FOUND", "Y");
                    IW_CNT.set("NUM-OF-ROW", XDCONTROL.at("UROWCNT"));
                    if (oneOf(W_CRIT.at("TRUCK-STOCK-NO"), Y_STOCKS)) {
                        truckParts();
                    } else {
                        IW_MSG.set("FINAL-MESSAGE", "THE TRUCK SERIAL NO IS NOT VALID FOR Y TRUCK");
                        clearY();
                        IW_FLAG.set("DISABLE-UPDATE", "Y");
                    }
                } else if (urc(100)) {
                    IW_FLAG.set("TRUCK-IS-FOUND", "N");
                } else {
                    xxMessage();
                }
            }
        }
    }

    private static boolean oneOf(CarMem.Ref r, String[] values) {
        for (String v : values) if (eq(r, v)) return true;
        return false;
    }

    /** a truck that fits: its rows, M-DATA, its axles' parts, Update on */
    private void truckParts() {
        mveTrk();
        mData();
        axle1();
        axle2();
        IW_FLAG.set("ENABLE-UPDATE", "Y");
    }

    /** VHCF01IS-MVE-TRK: VHCF01W's rows into VHCF01B_DATA */
    protected void mveTrk() {
        moveRows(W_DATA, B_DATA);
    }

    /** {@code move FROM.DATA_ROW to TO.DATA_ROW[1] for all}: every row's characters */
    protected void moveRows(CarMem from, CarMem to) {
        for (int i = 1; i <= 100; i++) to.set("DATA_ROW", from.at("DATA_ROW", i), i);
    }

    /** VHCF01IS-AXLE1 */
    protected void axle1() {
        if (eq(IW_PARM.at("TRUCK"), "X") && ne(IW.at("AXLE-SERIAL-01"), " ")) axle1X();
        if (eq(IW_PARM.at("TRUCK"), "Y") && ne(IW.at("AXLE-SERIAL-03"), " ")) axle3X();
    }

    /** VHCF01IS-AXLE2 */
    protected void axle2() {
        if (eq(IW_PARM.at("TRUCK"), "X") && ne(IW.at("AXLE-SERIAL-02"), " ")) axle2X();
        if (eq(IW_PARM.at("TRUCK"), "Y") && ne(IW.at("AXLE-SERIAL-04"), " ")) axle4X();
    }

    /** VHCF01IS-AXLE1-X */
    protected void axle1X() {
        if (axleRows("AXLE-SERIAL-01")) mDataX();
    }

    /** VHCF01IS-AXLE2-X */
    protected void axle2X() {
        if (axleRows("AXLE-SERIAL-02")) mDataX2();
    }

    /** VHCF01IS-AXLE3-X */
    protected void axle3X() {
        if (axleRows("AXLE-SERIAL-03")) mDataX3();
    }

    /** VHCF01IS-AXLE4-X */
    protected void axle4X() {
        if (axleRows("AXLE-SERIAL-04")) mDataX4();
    }

    /** an axle's parts (VHCF01X, "OLD") into VHCF01B_DATA; false (and the message kept) when the call did not find them */
    private boolean axleRows(String serial) {
        X_CRIT.set("CMPNT-SERIAL-NO", IW.at(serial));
        X_CRIT.set("AXLE-NEW-OLD", "OLD");
        call("VHCF01X", XDCONTROL, X_CRIT, X_DATA);
        if (urcOk()) {
            moveRows(X_DATA, B_DATA);
            return true;
        }
        xxMessage();
        return false;
    }

    /** VHCF01IS-M-DATA-X */
    protected void mDataX() {
        mDataRows(this::wheelX1, 1, "X", 1, "X");
    }

    /** VHCF01IS-M-DATA-X2 */
    protected void mDataX2() {
        mDataRows(this::wheelX2, 2, "X", 3, "X");
    }

    /** VHCF01IS-M-DATA-X3 */
    protected void mDataX3() {
        mDataRows(this::wheelX3, 3, "Y", 5, "Y");
    }

    /** VHCF01IS-M-DATA-X4 (no other gear box position code: position 4 is the last "else" anyway) */
    protected void mDataX4() {
        mDataRows(this::wheelX4, 0, "", 7, "Y");
    }

    /** VHCF01IS-WHEEL-X1 */
    protected void wheelX1() {
        wheelRow(1, "X", false);
    }

    /** VHCF01IS-WHEEL-X2 */
    protected void wheelX2() {
        wheelRow(3, "X", false);
    }

    /** VHCF01IS-WHEEL-X3 */
    protected void wheelX3() {
        wheelRow(5, "Y", true);
    }

    /** VHCF01IS-WHEEL-X4 */
    protected void wheelX4() {
        wheelRow(7, "Y", false);
    }

    /** VHCF01IS-CLEAR-X: truck X's parts and readings blanked */
    protected void clearX() {
        clearTruck(1, 1, 1, 1);
    }

    /** VHCF01IS-CLEAR-Y: truck Y's parts and readings blanked */
    protected void clearY() {
        clearTruck(3, 5, 5, 3);
    }

    /** two axles / gear boxes / TMs / discs from {@code a}, four bearings from {@code b}, four wheels from {@code w} */
    private void clearTruck(int a, int b, int w, int d) {
        for (String p : new String[] {"AXLE", "GEAR"}) for (int i = a; i < a + 2; i++) IW.set(p + "-SERIAL-0" + i, " ");
        for (int i = b; i < b + 4; i++) IW.set("BEAR-SERIAL-0" + i, " ");
        for (String p : new String[] {"TM", "DISC"}) for (int i = a; i < a + 2; i++) IW.set(p + "-SERIAL-0" + i, " ");
        for (int i = w; i < w + 4; i++) IW.set("FLANGE-" + i, 0);
        for (int i = w; i < w + 4; i++) IW.set("DIAMETER-" + i, 0);
        for (int i = d; i < d + 2; i++) {
            IW.set("DISC-" + i + "-ANVIL", 0);
            IW.set("DISC-" + i + "-PISTON", 0);
        }
        for (int i = d; i < d + 2; i++) {
            for (String c : new String[] {"A", "B", "C"}) IW.set("DC-READING-TIR-" + i + c, 0);
            for (String c : new String[] {"A", "B", "C"}) IW.set("DC-READING-MTBT-" + i + c, 0);
        }
    }
}
