package com.bart.maris.rules.yardtracking;

import com.bart.maris.rules.Backend;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The shop administration maps' car move clicks (old VHYT10I Hayward shop and VHYT95I Richmond shop, module
 * MRSYardTracking), translated from VHYT10IS-INIT / VHYT95IS-INIT-S with what they call (-CLEAR, -CAR-TYPE, -INIT-S,
 * -LOAD and its per-track placers) and the spot buttons' click groups (VHYT10IS-CLICK-x, -CLK-x, VHYT01IS-SI1A,
 * VHYT95IS-CK-x). The first click picks the car, the second the place it goes to; then the map opens the shop car move
 * VHYT03I (its OPEN-YT03I trigger) with VHYT10IW-PASSVALUE. The records the clicks pass on are kept as the old bytes
 * ({@link Mem}).
 *
 * <p>Every click group is one block written out per spot, and every placer one block per track: they differ only in
 * their flag, car field, track and position, which are the rows of {@link #HAYWARD_CLICKS}, {@link #RICHMOND_CLICKS},
 * {@link #HAYWARD_PLACES} and {@link #RICHMOND_PLACES} (one row per EGL group, in the screen's button order / the LOAD's
 * order). The car fields a click reads (VHYT10IW-x.CAR-NO-k-CENTER, VHYT95IW-x.CAR-k: CHAR(4), filled with the row's
 * CHAR(4) CAR-NO) are kept as {@link #window} "x/k".
 *
 * <p>Not translated, because nothing a click passes on reads them: the LOAD's labels and colours (BUTTONTXT, FCOLOR,
 * dy100Color), the placers' orientation marks and ORIENTATION-k fields, CLEAR's ORIENTATION-k = "-", VHMVSIW-EXIT.TITLE-NAME
 * (the shop menu's record), and each click group's last statement (ENABLE-SVHV / DISABLE-SVHV: the SV/HV and Change
 * Reason buttons' state).
 *
 * <p>Kept as the screen did it:
 * <ul>
 *   <li>VHYT10IS-CLICK-TT-X (TT position 10), after a third click, sets CLICK-TT-1, not its own CLICK-TT-10.</li>
 *   <li>VHYT10IS-CLICK-2N2, clicked twice, resets CLICK-2N, not its own CLICK-2N2 (so a later second click on 2N-2 never
 *       opens the move); VHYT95IS-CK-RR03-7 likewise resets CLICK-RR03-6.</li>
 *   <li>The "too many clicks" text differs per group: "TOO MANY CLICKS", "Too many clicks" (ES-1, ES-2, ES1-N, ES2-N,
 *       ES1-S, ES2-S), "You click more than 2 times, please try it again" (3A), "You clicked more  than 2 times, please try
 *       it again" (2S-1), "TOO MANY CLICK......" (SI-1A, which runs VHYT01IS-SI1A, and every Richmond spot).</li>
 *   <li>Richmond's clicks and Hayward's SI-1A never clear the message on a first or second click.</li>
 *   <li>VHYT10IS-CLICK-1C sets no POSN-NO-FROM, so it has no spot "1C/position" (the service cannot click it).</li>
 *   <li>Only TT, TT-1 and S-25 pass POSN-NO-TO; the other spots leave it 0 (CLEAR).</li>
 *   <li>The Hayward placers of one-car tracks (1A, B-PIT-01, ST-A ...) blank the car first for every row of their track,
 *       whatever its position: a row at position 2 after the car at position 1 leaves the spot empty. Richmond's do not.</li>
 *   <li>A third click (both CLICK-ONE and CLICK-TWO set) cannot happen through two-click selections: the second click
 *       either opens VHYT03I or resets both; the block is translated anyway.</li>
 *   <li>Both LOADs read the rows up to XDCONTROL.UROWCNT: more than 500 rows (DATA_ROW occurs 500) is the old runtime's
 *       index error, and VHYT10IS-CAR-TYPE likewise past VHYT08C_DATA's 200 rows; the rules throw there.</li>
 * </ul>
 */
public final class ShopAdminRules {
    public static final String HAYWARD = "VHYT10I", RICHMOND = "VHYT95I";
    private static final String Y = "Y", BLANK4 = "    ";

    /** one click group: its flag, the car field it reads (window record x, car k), the track/position it passes */
    record Click(String group, String flag, String rec, int car, String track, Integer from, Integer to, boolean clearsMessage,
                 String tooMany, String sameFlag, String thirdFlag) {}

    /** one LOAD placer: the track (YRD-SUB-LOC) it places, its window record, how many positions, whether it blanks car 1 first */
    record Place(String track, String group, String rec, int positions, boolean blanksFirst) {}

    private static Click click(String group, String flag, String rec, int car, String track, Integer from, Integer to, boolean clears, String tooMany) {
        return new Click(group, flag, rec, car, track, from, to, clears, tooMany, flag, flag);
    }

    /** a click group whose "same spot twice" branch or third-click branch names another spot's flag */
    private static Click odd(String group, String flag, String rec, int car, String track, Integer from, Integer to, boolean clears, String tooMany,
                             String sameFlag, String thirdFlag) {
        return new Click(group, flag, rec, car, track, from, to, clears, tooMany, sameFlag, thirdFlag);
    }

    private static Place place(String track, String group, String rec, int positions, boolean blanksFirst) {
        return new Place(track, group, rec, positions, blanksFirst);
    }

    /** VHYT10I's spot buttons' click groups, in the screen's button order */
    static final List<Click> HAYWARD_CLICKS = List.of(
            click("VHYT10IS-CLICK-1B", "CLICK-1B", "1B", 1, "1B", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-1A", "CLICK-1A", "1A", 1, "1A", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-WTN", "CLICK-WT-N", "WT-N", 1, "WT-N", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-TT1-1", "CLICK-TT1-1", "TT-1", 1, "TT-1", 1, 1, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-TT1-2", "CLICK-TT1-2", "TT-1", 2, "TT-1", 2, 2, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-TT1-3", "CLICK-TT1-3", "TT-1", 3, "TT-1", 3, 3, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-TT1-4", "CLICK-TT1-4", "TT-1", 4, "TT-1", 4, 4, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-TT1-5", "CLICK-TT1-5", "TT-1", 5, "TT-1", 5, 5, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-TT1-6", "CLICK-TT1-6", "TT-1", 6, "TT-1", 6, 6, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-TT1-7", "CLICK-TT1-7", "TT-1", 7, "TT-1", 7, 7, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-TT1-8", "CLICK-TT1-8", "TT-1", 8, "TT-1", 8, 8, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-TT-1", "CLICK-TT-1", "TT", 1, "TT", 1, 1, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-TT-2", "CLICK-TT-2", "TT", 2, "TT", 2, 2, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-TT-3", "CLICK-TT-3", "TT", 3, "TT", 3, 3, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-TT-4", "CLICK-TT-4", "TT", 4, "TT", 4, 4, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-TT-5", "CLICK-TT-5", "TT", 5, "TT", 5, 5, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-TT-6", "CLICK-TT-6", "TT", 6, "TT", 6, 6, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-TT-7", "CLICK-TT-7", "TT", 7, "TT", 7, 7, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-TT-8", "CLICK-TT-8", "TT", 8, "TT", 8, 8, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-TT-9", "CLICK-TT-9", "TT", 9, "TT", 9, 9, true, "TOO MANY CLICKS"),
            odd("VHYT10IS-CLICK-TT-X", "CLICK-TT-10", "TT", 10, "TT", 10, 10, true, "TOO MANY CLICKS", "CLICK-TT-10", "CLICK-TT-1"),
            click("VHYT10IS-CLICK-WTS", "CLICK-WT-S", "WT-S", 1, "WT-S", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-B-PIT-01", "CLICK-B-PIT-01", "B-PIT-01", 1, "B-PIT-01", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-B-PIT-02", "CLICK-B-PIT-02", "B-PIT-02", 1, "B-PIT-02", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-B-PIT-03", "CLICK-B-PIT-03", "B-PIT-03", 1, "B-PIT-03", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-B-PIT-04", "CLICK-B-PIT-04", "B-PIT-04", 1, "B-PIT-04", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-B-PIT-05", "CLICK-B-PIT-05", "B-PIT-05", 1, "B-PIT-05", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-B-PIT-06", "CLICK-B-PIT-06", "B-PIT-06", 1, "B-PIT-06", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-B-PIT-07", "CLICK-B-PIT-07", "B-PIT-07", 1, "B-PIT-07", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-B-PIT-08", "CLICK-B-PIT-08", "B-PIT-08", 1, "B-PIT-08", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-B-PIT-09", "CLICK-B-PIT-09", "B-PIT-09", 1, "B-PIT-09", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-B-PIT-10", "CLICK-B-PIT-10", "B-PIT-10", 1, "B-PIT-10", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-B-PIT-11", "CLICK-B-PIT-11", "B-PIT-11", 1, "B-PIT-11", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-B-PIT-12", "CLICK-B-PIT-12", "B-PIT-12", 1, "B-PIT-12", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-B-PIT-13", "CLICK-B-PIT-13", "B-PIT-13", 1, "B-PIT-13", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-B-PIT-14", "CLICK-B-PIT-14", "B-PIT-14", 1, "B-PIT-14", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-B-PIT-15", "CLICK-B-PIT-15", "B-PIT-15", 1, "B-PIT-15", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-B-PIT-16", "CLICK-B-PIT-16", "B-PIT-16", 1, "B-PIT-16", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-B-PIT-17", "CLICK-B-PIT-17", "B-PIT-17", 1, "B-PIT-17", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-B-PIT-18", "CLICK-B-PIT-18", "B-PIT-18", 1, "B-PIT-18", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-B-PIT-19", "CLICK-B-PIT-19", "B-PIT-19", 1, "B-PIT-19", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-B-PIT-20", "CLICK-B-PIT-20", "B-PIT-20", 1, "B-PIT-20", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-B-PIT-21", "CLICK-B-PIT-21", "B-PIT-21", 1, "B-PIT-21", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-B-PIT-22", "CLICK-B-PIT-22", "B-PIT-22", 1, "B-PIT-22", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-B-PIT-23", "CLICK-B-PIT-23", "B-PIT-23", 1, "B-PIT-23", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-B-PIT-24", "CLICK-B-PIT-24", "B-PIT-24", 1, "B-PIT-24", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-1N-1", "CLICK-1N-1", "1N-1", 1, "1N-1", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-1N-2", "CLICK-1N-2", "1N-2", 1, "1N-2", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-ES-1", "CLICK-ES-1", "ES-1", 1, "ES-1", 1, null, true, "Too many clicks"),
            click("VHYT10IS-CLICK-ES-2", "CLICK-ES-2", "ES-2", 1, "ES-2", 1, null, true, "Too many clicks"),
            click("VHYT10IS-CLICK-ES1-N", "CLICK-ES1-N", "ES1-N", 1, "ES1-N", 1, null, true, "Too many clicks"),
            click("VHYT10IS-CLICK-ES2-N", "CLICK-ES2-N", "ES2-N", 1, "ES2-N", 1, null, true, "Too many clicks"),
            click("VHYT10IS-CLICK-ES1-S", "CLICK-ES1-S", "ES1-S", 1, "ES1-S", 1, null, true, "Too many clicks"),
            click("VHYT10IS-CLICK-ES2-S", "CLICK-ES2-S", "ES2-S", 1, "ES2-S", 1, null, true, "Too many clicks"),
            click("VHYT10IS-CLICK-SIA", "CLICK-SI-A", "TC-A", 1, "TC-A", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-2A", "CLICK-2A", "2A", 1, "2A", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-1C", "CLICK-1C", "1C", 1, "1C", null, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-3A", "CLICK-3A", "3A", 1, "3A", 1, null, true, "You click more than 2 times, please try it again"),
            click("VHYT10IS-CLICK-2B", "CLICK-2B", "2B", 1, "2B", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-3B", "CLICK-3B", "3B", 1, "3B", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-2C", "CLICK-2C", "2C", 1, "2C", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-3C", "CLICK-3C", "3C", 1, "3C", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT01IS-SI1A", "CLICK-SI-1A", "SI-1A", 1, "SI-1A", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT10IS-CLICK-S1B", "CLICK-SI-1B", "SI-1B", 1, "SI-1B", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-SIB", "CLICK-SI-B", "SI-B", 1, "TC-B", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-STD", "CLICK-ST-D", "ST-D", 1, "ST-D", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-STC", "CLICK-ST-C", "ST-C", 1, "ST-C", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-STB", "CLICK-ST-B", "ST-B", 1, "ST-B", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-STA", "CLICK-ST-A", "ST-A", 1, "ST-A", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-2N", "CLICK-2N", "2N", 1, "2N-1", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-3N1", "CLICK-3N-1", "3N-1", 1, "3N-1", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-3N2", "CLICK-3N-2", "3N-2", 1, "3N-2", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-3N3", "CLICK-3N-3", "3N-3", 1, "3N-3", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLK-T24-5", "CLICK-T24-5", "T24", 5, "T-24", 5, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLK-T24-4", "CLICK-T24-4", "T24", 4, "T-24", 4, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLK-T24-3", "CLICK-T24-3", "T24", 3, "T-24", 3, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLK-T24-2", "CLICK-T24-2", "T24", 2, "T-24", 2, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLK-T24-1", "CLICK-T24-1", "T24", 1, "T-24", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-1S1", "CLICK-1S1", "1S1", 1, "1S-1", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-1S2", "CLICK-1S2", "1S2", 1, "1S-2", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-2S1", "CLICK-2S1", "2S1", 1, "2S-1", 1, null, true, "You clicked more  than 2 times, please try it again"),
            click("VHYT10IS-CLICK-3S1", "CLICK-3S1", "3S1", 1, "3S-1", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLK-S25-1", "CLICK-S25-1", "S25", 1, "S-25", 1, 1, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLK-S25-2", "CLICK-S25-2", "S25", 2, "S-25", 2, 2, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLK-S25-3", "CLICK-S25-3", "S25", 3, "S-25", 3, 3, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLK-S25-4", "CLICK-S25-4", "S25", 4, "S-25", 4, 4, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLK-S25-5", "CLICK-S25-5", "S25", 5, "S-25", 5, 5, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLK-S25-6", "CLICK-S25-6", "S25", 6, "S-25", 6, 6, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLK-S25-7", "CLICK-S25-7", "S25", 7, "S-25", 7, 7, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLK-S25-8", "CLICK-S25-8", "S25", 8, "S-25", 8, 8, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLK-S25-9", "CLICK-S25-9", "S25", 9, "S-25", 9, 9, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLK-S25-X", "CLICK-S25-10", "S25", 10, "S-25", 10, 10, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-S1C", "CLICK-SI-1C", "SI-1C", 1, "SI-1C", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-S1D", "CLICK-SI-1D", "SI-1D", 1, "SI-1D", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLICK-S1E", "CLICK-SI-1E", "SI-1E", 1, "SI-1E", 1, null, true, "TOO MANY CLICKS"),
            odd("VHYT10IS-CLICK-2N2", "CLICK-2N2", "2N-2", 1, "2N-2", 1, null, true, "TOO MANY CLICKS", "CLICK-2N", "CLICK-2N2"),
            click("VHYT10IS-CLK-T23-1", "CLICK-T23-1", "T23", 1, "T-23A", 1, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLK-T23-2", "CLICK-T23-2", "T23", 2, "T-23A", 2, null, true, "TOO MANY CLICKS"),
            click("VHYT10IS-CLK-T23-3", "CLICK-T23-3", "T23", 3, "T-23A", 3, null, true, "TOO MANY CLICKS"));

    /** VHYT95I's spot buttons' click groups, in the screen's button order */
    static final List<Click> RICHMOND_CLICKS = List.of(
            click("VHYT95IS-CK-B-PIT-01", "CLICK-B-PIT-01", "B-PIT-01", 1, "B-PIT-01", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-B-PIT-02", "CLICK-B-PIT-02", "B-PIT-02", 1, "B-PIT-02", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-B-PIT-03", "CLICK-B-PIT-03", "B-PIT-03", 1, "B-PIT-03", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-B-PIT-04", "CLICK-B-PIT-04", "B-PIT-04", 1, "B-PIT-04", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-B-PIT-05", "CLICK-B-PIT-05", "B-PIT-05", 1, "B-PIT-05", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-B-PIT-06", "CLICK-B-PIT-06", "B-PIT-06", 1, "B-PIT-06", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-1A", "CLICK-1A", "1A", 1, "1A", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-1B", "CLICK-1B", "1B", 1, "1B", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-1C", "CLICK-1C", "1C", 1, "1C", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-1D", "CLICK-1D", "1D", 1, "1D", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-2A", "CLICK-2A", "2A", 1, "2A", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-2B", "CLICK-2B", "2B", 1, "2B", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-2C", "CLICK-2C", "2C", 1, "2C", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-2D", "CLICK-2D", "2D", 1, "2D", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-3A", "CLICK-3A", "3A", 1, "3A", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-3B", "CLICK-3B", "3B", 1, "3B", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-3C", "CLICK-3C", "3C", 1, "3C", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-3D", "CLICK-3D", "3D", 1, "3D", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-S8BP", "CLICK-S8-BP", "S8-BP", 1, "S8-BP", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-BP1A", "CLICK-BP-1A", "BP-1A", 1, "BP-1A", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-BP1B", "CLICK-BP-1B", "BP-1B", 1, "BP-1B", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-BP2A", "CLICK-BP-2A", "BP-2A", 1, "BP-2A", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-RRP2A", "CLICK-RRP-2A", "RRP-2A", 1, "RRP-2A", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-RRP2B", "CLICK-RRP-2B", "RRP-2B", 1, "RRP-2B", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-RRP2C", "CLICK-RRP-2C", "RRP-2C", 1, "RRP-2C", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-RRP3A", "CLICK-RRP-3A", "RRP-3A", 1, "RRP-3A", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-RRP3B", "CLICK-RRP-3B", "RRP-3B", 1, "RRP-3B", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-RRP3C", "CLICK-RRP-3C", "RRP-3C", 1, "RRP-3C", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-RR02-1", "CLICK-RR02-1", "RR02", 1, "RR-02", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-RR02-2", "CLICK-RR02-2", "RR02", 2, "RR-02", 2, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-RR02-3", "CLICK-RR02-3", "RR02", 3, "RR-02", 3, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-RR02-4", "CLICK-RR02-4", "RR02", 4, "RR-02", 4, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-RR01-1", "CLICK-RR01-1", "RR01", 1, "RR-01", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-RR01-2", "CLICK-RR01-2", "RR01", 2, "RR-01", 2, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-RR01-3", "CLICK-RR01-3", "RR01", 3, "RR-01", 3, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-RR01-4", "CLICK-RR01-4", "RR01", 4, "RR-01", 4, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-RR01-5", "CLICK-RR01-5", "RR01", 5, "RR-01", 5, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-RR03-1", "CLICK-RR03-1", "RR03", 1, "RR-03", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-RR03-2", "CLICK-RR03-2", "RR03", 2, "RR-03", 2, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-RR03-3", "CLICK-RR03-3", "RR03", 3, "RR-03", 3, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-RR03-4", "CLICK-RR03-4", "RR03", 4, "RR-03", 4, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-RR03-5", "CLICK-RR03-5", "RR03", 5, "RR-03", 5, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-RR03-6", "CLICK-RR03-6", "RR03", 6, "RR-03", 6, null, false, "TOO MANY CLICK......"),
            odd("VHYT95IS-CK-RR03-7", "CLICK-RR03-7", "RR03", 7, "RR-03", 7, null, false, "TOO MANY CLICK......", "CLICK-RR03-6", "CLICK-RR03-7"),
            click("VHYT95IS-CK-RR03-8", "CLICK-RR03-8", "RR03", 8, "RR-03", 8, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-BP1C", "CLICK-BP-1C", "BP-1C", 1, "BP-1C", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-TA1", "CLICK-TA1", "TA1", 1, "TA-1", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-TA2", "CLICK-TA2", "TA2", 1, "TA-2", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-TA3", "CLICK-TA3", "TA3", 1, "TA-3", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-WT-1", "CLICK-WT-1", "WT-1", 1, "WT-1", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-TR1A", "CLICK-TR1-A", "TR-1", 1, "TR-1", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-TR1B", "CLICK-TR1-B", "TR-1", 2, "TR-1", 2, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-TR1C", "CLICK-TR1-C", "TR-1", 3, "TR-1", 3, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-TR1D", "CLICK-TR1-D", "TR-1", 4, "TR-1", 4, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-RT92-1", "CLICK-RT-92-1", "RT92", 1, "RT-92", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-RT92-2", "CLICK-RT-92-2", "RT92", 2, "RT-92", 2, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-RT92-3", "CLICK-RT-92-3", "RT92", 3, "RT-92", 3, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-RT92-4", "CLICK-RT-92-4", "RT92", 4, "RT-92", 4, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-SA-1", "CLICK-SA-1", "SA-1", 1, "S-1", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-SA-2", "CLICK-SA-2", "SA-2", 1, "S-2", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-SA-3", "CLICK-SA-3", "SA-3", 1, "S-3", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-SA1-2", "CLICK-SA1-2", "SA-1", 2, "S-1", 2, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-SA2-2", "CLICK-SA2-2", "SA-2", 2, "S-2", 2, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-SA3-2", "CLICK-SA3-2", "SA-3", 2, "S-3", 2, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-WT-0", "CLICK-WT-0", "WT-0", 1, "WT-0", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-BP0A", "CLICK-BP-0A", "BP-0A", 1, "BP-0A", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-TA4", "CLICK-TA4", "TA4", 1, "TA-4", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-RR02-5", "CLICK-RR02-5", "RR02", 5, "RR-02", 5, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-TA5", "CLICK-TA5", "TA5", 1, "TA-5", 1, null, false, "TOO MANY CLICK......"),
            click("VHYT95IS-CK-TA6", "CLICK-TA6", "TA6", 1, "TA-6", 1, null, false, "TOO MANY CLICK......"));

    /** VHYT10IS-LOAD: track -&gt; its placer */
    static final List<Place> HAYWARD_PLACES = List.of(
            place("B-PIT-01", "VHYT10IS-B-PIT-01", "B-PIT-01", 1, true),
            place("B-PIT-02", "VHYT10IS-B-PIT-02", "B-PIT-02", 1, true),
            place("B-PIT-03", "VHYT10IS-B-PIT-03", "B-PIT-03", 1, true),
            place("B-PIT-04", "VHYT10IS-B-PIT-04", "B-PIT-04", 1, true),
            place("B-PIT-05", "VHYT10IS-B-PIT-05", "B-PIT-05", 1, true),
            place("B-PIT-06", "VHYT10IS-B-PIT-06", "B-PIT-06", 1, true),
            place("B-PIT-07", "VHYT10IS-B-PIT-07", "B-PIT-07", 1, true),
            place("B-PIT-08", "VHYT10IS-B-PIT-08", "B-PIT-08", 1, true),
            place("B-PIT-09", "VHYT10IS-B-PIT-09", "B-PIT-09", 1, true),
            place("B-PIT-10", "VHYT10IS-B-PIT-10", "B-PIT-10", 1, true),
            place("B-PIT-11", "VHYT10IS-B-PIT-11", "B-PIT-11", 1, true),
            place("B-PIT-12", "VHYT10IS-B-PIT-12", "B-PIT-12", 1, true),
            place("B-PIT-13", "VHYT10IS-B-PIT-13", "B-PIT-13", 1, true),
            place("B-PIT-14", "VHYT10IS-B-PIT-14", "B-PIT-14", 1, true),
            place("B-PIT-15", "VHYT10IS-B-PIT-15", "B-PIT-15", 1, true),
            place("B-PIT-16", "VHYT10IS-B-PIT-16", "B-PIT-16", 1, true),
            place("B-PIT-17", "VHYT10IS-B-PIT-17", "B-PIT-17", 1, true),
            place("B-PIT-18", "VHYT10IS-B-PIT-18", "B-PIT-18", 1, true),
            place("B-PIT-19", "VHYT10IS-B-PIT-19", "B-PIT-19", 1, true),
            place("B-PIT-20", "VHYT10IS-B-PIT-20", "B-PIT-20", 1, true),
            place("B-PIT-21", "VHYT10IS-B-PIT-21", "B-PIT-21", 1, true),
            place("B-PIT-22", "VHYT10IS-B-PIT-22", "B-PIT-22", 1, true),
            place("B-PIT-23", "VHYT10IS-B-PIT-23", "B-PIT-23", 1, true),
            place("B-PIT-24", "VHYT10IS-B-PIT-24", "B-PIT-24", 1, true),
            place("TT-1", "VHYT10IS-TT1", "TT-1", 8, false),
            place("TT", "VHYT10IS-TT", "TT", 10, false),
            place("1N-1", "VHYT10IS-1N-1", "1N-1", 1, false),
            place("1N-2", "VHYT10IS-1N-2", "1N-2", 1, false),
            place("ES-1", "VHYT10IS-ES-1", "ES-1", 1, false),
            place("ES-2", "VHYT10IS-ES-2", "ES-2", 1, false),
            place("ES1-N", "VHYT10IS-ES1-N", "ES1-N", 1, false),
            place("ES2-N", "VHYT10IS-ES2-N", "ES2-N", 1, false),
            place("ES1-S", "VHYT10IS-ES1-S", "ES1-S", 1, false),
            place("ES2-S", "VHYT10IS-ES2-S", "ES2-S", 1, false),
            place("1-N", "VHYT10IS-1-N", "1N", 1, false),
            place("2N-1", "VHYT10IS-2-N", "2N", 1, false),
            place("2N-2", "VHYT10IS-2-N2", "2N-2", 1, false),
            place("3N-1", "VHYT10IS-3N-1", "3N-1", 1, false),
            place("3N-2", "VHYT10IS-3N-2", "3N-2", 1, false),
            place("3N-3", "VHYT10IS-3N-3", "3N-3", 1, false),
            place("3N-4", "VHYT10IS-3N-4", "3N-4", 1, false),
            place("T-24", "VHYT10IS-T24", "T24", 5, false),
            place("T-23A", "VHYT10IS-T23A", "T23", 3, false),
            place("WT-N", "VHYT10IS-WT-N", "WT-N", 1, true),
            place("WT-S", "VHYT10IS-WT-S", "WT-S", 1, true),
            place("TC-A", "VHYT10IS-TC-A", "TC-A", 1, true),
            place("TC-B", "VHYT10IS-SI-B", "SI-B", 1, true),
            place("FOA", "VHYT10IS-FLOA", "FLOA", 1, true),
            place("SI-1A", "VHYT10IS-SI-1A", "SI-1A", 1, true),
            place("SI-1B", "VHYT10IS-SI-1B", "SI-1B", 1, true),
            place("SI-1C", "VHYT10IS-SI-C", "SI-1C", 1, true),
            place("SI-1D", "VHYT10IS-SI-D", "SI-1D", 1, true),
            place("SI-1E", "VHYT10IS-SI-E", "SI-1E", 1, true),
            place("ST-1", "VHYT10IS-ST-1", "ST-1", 10, false),
            place("1A", "VHYT10IS-1A", "1A", 1, true),
            place("1B", "VHYT10IS-1B", "1B", 1, true),
            place("1C", "VHYT10IS-1C", "1C", 1, true),
            place("2A", "VHYT10IS-2A", "2A", 1, true),
            place("2B", "VHYT10IS-2B", "2B", 1, true),
            place("2C", "VHYT10IS-2C", "2C", 1, true),
            place("3A", "VHYT10IS-3A", "3A", 1, true),
            place("3B", "VHYT10IS-3B", "3B", 1, true),
            place("3C", "VHYT10IS-3C", "3C", 1, true),
            place("1S-1", "VHYT10IS-1S1", "1S1", 1, true),
            place("1S-2", "VHYT10IS-1S2", "1S2", 1, true),
            place("2S-1", "VHYT10IS-2S1", "2S1", 1, true),
            place("3S-1", "VHYT10IS-3S1", "3S1", 1, true),
            place("S-25", "VHYT10IS-S25", "S25", 10, false),
            place("ST-A", "VHYT10IS-ST-A", "ST-A", 1, true),
            place("ST-B", "VHYT10IS-ST-B", "ST-B", 1, true),
            place("ST-C", "VHYT10IS-ST-C", "ST-C", 1, true),
            place("ST-D", "VHYT10IS-ST-D", "ST-D", 1, true));

    /** VHYT95IS-LOAD: track -&gt; its placer */
    static final List<Place> RICHMOND_PLACES = List.of(
            place("B-PIT-01", "VHYT95IS-B-PIT-01", "B-PIT-01", 1, false),
            place("B-PIT-02", "VHYT95IS-B-PIT-02", "B-PIT-02", 1, false),
            place("B-PIT-03", "VHYT95IS-B-PIT-03", "B-PIT-03", 1, false),
            place("B-PIT-04", "VHYT95IS-B-PIT-04", "B-PIT-04", 1, false),
            place("B-PIT-05", "VHYT95IS-B-PIT-05", "B-PIT-05", 1, false),
            place("B-PIT-06", "VHYT95IS-B-PIT-06", "B-PIT-06", 1, false),
            place("RR-01", "VHYT95IS-RR01", "RR01", 5, false),
            place("RR-02", "VHYT95IS-RR02", "RR02", 5, false),
            place("RR-03", "VHYT95IS-RR03", "RR03", 8, false),
            place("1A", "VHYT95IS-1A", "1A", 1, false),
            place("1B", "VHYT95IS-1B", "1B", 1, false),
            place("1C", "VHYT95IS-1C", "1C", 1, false),
            place("1D", "VHYT95IS-1D", "1D", 1, false),
            place("2A", "VHYT95IS-2A", "2A", 1, false),
            place("2B", "VHYT95IS-2B", "2B", 1, false),
            place("2C", "VHYT95IS-2C", "2C", 1, false),
            place("2D", "VHYT95IS-2D", "2D", 1, false),
            place("3A", "VHYT95IS-3A", "3A", 1, false),
            place("3B", "VHYT95IS-3B", "3B", 1, false),
            place("3C", "VHYT95IS-3C", "3C", 1, false),
            place("3D", "VHYT95IS-3D", "3D", 1, false),
            place("BP-1A", "VHYT95IS-BP-1A", "BP-1A", 1, false),
            place("BP-1B", "VHYT95IS-BP-1B", "BP-1B", 1, false),
            place("BP-2A", "VHYT95IS-BP-2A", "BP-2A", 1, false),
            place("RRP-2A", "VHYT95IS-RRP-2A", "RRP-2A", 1, false),
            place("RRP-2B", "VHYT95IS-RRP-2B", "RRP-2B", 1, false),
            place("RRP-2C", "VHYT95IS-RRP-2C", "RRP-2C", 1, false),
            place("RRP-3A", "VHYT95IS-RRP-3A", "RRP-3A", 1, false),
            place("RRP-3B", "VHYT95IS-RRP-3B", "RRP-3B", 1, false),
            place("RRP-3C", "VHYT95IS-RRP-3C", "RRP-3C", 1, false),
            place("RRP-3D", "VHYT95IS-RRP-3D", "RRP-3D", 1, false),
            place("RT-91A", "VHYT95IS-RT-91A", "RT-91A", 1, false),
            place("RT-91B", "VHYT95IS-RT-91B", "RT-91B", 1, false),
            place("S8-BP", "VHYT95IS-S8-BP", "S8-BP", 1, false),
            place("TR-1A", "VHYT95IS-TR-1A", "TR-1A", 1, false),
            place("BP-1C", "VHYT95IS-BP-1C", "BP-1C", 1, false),
            place("RT-92", "VHYT95IS-RT-92", "RT92", 4, false),
            place("TA-1", "VHYT95IS-TA1", "TA1", 1, false),
            place("TA-2", "VHYT95IS-TA2", "TA2", 1, false),
            place("TA-3", "VHYT95IS-TA3", "TA3", 1, false),
            place("TR1-A", "VHYT95IS-TR1-A", "TR1-A", 1, false),
            place("TR1-B", "VHYT95IS-TR1-B", "TR1-B", 1, false),
            place("TR1-C", "VHYT95IS-TR1-C", "TR1-C", 1, false),
            place("TR1-D", "VHYT95IS-TR1-D", "TR1-D", 1, false),
            place("WT-1", "VHYT95IS-WT-1", "WT-1", 1, false),
            place("S-1", "VHYT95IS-SA-1", "SA-1", 2, false),
            place("S-2", "VHYT95IS-SA-2", "SA-2", 2, false),
            place("S-3", "VHYT95IS-SA-3", "SA-3", 2, false),
            place("TR-1", "VHYT95IS-TR-1", "TR-1", 4, false),
            place("WT-0", "VHYT95IS-WT-0", "WT-0", 1, false),
            place("BP-0A", "VHYT95IS-BP-0A", "BP-0A", 1, false),
            place("TA-4", "VHYT95IS-TA4", "TA4", 1, false),
            place("TA-5", "VHYT95IS-TA5", "TA5", 1, false),
            place("TA-6", "VHYT95IS-TA6", "TA6", 1, false));

    /** VHYT10IS-CLEAR: the window records it sets empty and the click flags it blanks */
    private static final List<String> HAYWARD_CLEAR_RECORDS = List.of(
            "T24", "T23", "3N-1", "3N-2", "3N-3", "3N-4", "ST-A", "ST-B", "ST-C", "ST-D", "B-PIT-01", "B-PIT-02",
            "B-PIT-03", "B-PIT-04", "B-PIT-05", "B-PIT-06", "B-PIT-07", "B-PIT-08", "B-PIT-09", "B-PIT-10", "B-PIT-11",
            "B-PIT-12", "B-PIT-13", "B-PIT-14", "B-PIT-15", "B-PIT-16", "B-PIT-17", "B-PIT-18", "B-PIT-19", "B-PIT-20",
            "B-PIT-21", "B-PIT-22", "B-PIT-23", "B-PIT-24", "1N-1", "1N-2", "ES-1", "ES-2", "ES1-N", "ES2-N", "ES1-S",
            "ES2-S", "TT", "TT-1", "1A", "1B", "1C", "2A", "2B", "2C", "3A", "3B", "3C", "SI-1A", "SI-1B", "FLOA", "2N",
            "2N-2", "SI-B", "TC-A", "WT-S", "WT-N", "1S1", "1S2", "2S1", "3S1", "SI-1A", "SI-1B", "SI-1C", "SI-1D",
            "SI-1E", "S25");
    private static final List<String> HAYWARD_CLEAR_FLAGS = List.of(
            "CLICK-B-PIT-01", "CLICK-B-PIT-02", "CLICK-B-PIT-03", "CLICK-B-PIT-04", "CLICK-B-PIT-05", "CLICK-B-PIT-06",
            "CLICK-B-PIT-07", "CLICK-B-PIT-08", "CLICK-B-PIT-09", "CLICK-B-PIT-10", "CLICK-B-PIT-11", "CLICK-B-PIT-12",
            "CLICK-B-PIT-13", "CLICK-B-PIT-14", "CLICK-B-PIT-15", "CLICK-B-PIT-16", "CLICK-B-PIT-17", "CLICK-B-PIT-18",
            "CLICK-B-PIT-19", "CLICK-B-PIT-20", "CLICK-B-PIT-21", "CLICK-B-PIT-22", "CLICK-B-PIT-23", "CLICK-B-PIT-24",
            "CLICK-1N-1", "CLICK-1N-2", "CLICK-ES1-N", "CLICK-ES2-N", "CLICK-ES1-S", "CLICK-ES2-S", "CLICK-3N-1",
            "CLICK-3N-2", "CLICK-3N-3", "CLICK-3N-4", "CLICK-2N", "CLICK-2N2", "CLICK-T24-1", "CLICK-T24-2", "CLICK-T24-3",
            "CLICK-T24-4", "CLICK-T24-5", "CLICK-T23-1", "CLICK-T23-2", "CLICK-T23-3", "CLICK-WT-N", "CLICK-WT-S",
            "CLICK-1A", "CLICK-1B", "CLICK-1C", "CLICK-2A", "CLICK-2B", "CLICK-2C", "CLICK-3A", "CLICK-3B", "CLICK-3C",
            "CLICK-SI-A", "CLICK-SI-B", "CLICK-SI-1C", "CLICK-SI-1D", "CLICK-SI-1E", "CLICK-SI-1A", "CLICK-SI-1B",
            "CLICK-3S1", "CLICK-1S1", "CLICK-1S2", "CLICK-2S1", "CLICK-S25-1", "CLICK-S25-2", "CLICK-S25-3", "CLICK-S25-4",
            "CLICK-S25-5", "CLICK-S25-6", "CLICK-S25-7", "CLICK-S25-8", "CLICK-S25-9", "CLICK-S25-10", "CLICK-TT-1",
            "CLICK-TT-2", "CLICK-TT-3", "CLICK-TT-4", "CLICK-TT-5", "CLICK-TT-6", "CLICK-TT-7", "CLICK-TT-8", "CLICK-TT-9",
            "CLICK-TT-10", "CLICK-TT1-1", "CLICK-TT1-2", "CLICK-TT1-3", "CLICK-TT1-4", "CLICK-TT1-5", "CLICK-TT1-6",
            "CLICK-TT1-7", "CLICK-TT1-8");
    /** VHYT95IS-CLEAR: the same */
    private static final List<String> RICHMOND_CLEAR_RECORDS = List.of(
            "RR01", "RR02", "RR03", "1A", "1B", "1C", "1D", "2D", "2A", "2B", "2C", "3A", "3B", "3C", "3D", "TR-1A",
            "BP-0A", "BP-1A", "BP-1B", "BP-1C", "BP-2A", "RRP-2A", "RRP-2B", "RRP-2C", "RRP-3A", "RRP-3B", "RRP-3C",
            "RRP-3D", "RT-91A", "RT-91B", "S8-BP", "TA1", "TA2", "TA3", "TA4", "TA5", "TA6", "WT-0", "WT-1", "TR1-A",
            "TR1-B", "TR1-C", "TR1-D", "RT92", "SA-1", "SA-2", "SA-3", "TR-1", "B-PIT-01", "B-PIT-02", "B-PIT-03",
            "B-PIT-04", "B-PIT-05", "B-PIT-06");
    private static final List<String> RICHMOND_CLEAR_FLAGS = List.of(
            "CLICK-RR01-1", "CLICK-RR01-2", "CLICK-RR01-3", "CLICK-RR01-4", "CLICK-RR01-5", "CLICK-RR02-1", "CLICK-RR02-2",
            "CLICK-RR02-3", "CLICK-RR02-4", "CLICK-RR02-5", "CLICK-RT-92-1", "CLICK-RT-92-2", "CLICK-RT-92-3",
            "CLICK-RT-92-4", "CLICK-RR03-1", "CLICK-RR03-2", "CLICK-RR03-3", "CLICK-RR03-4", "CLICK-RR03-5",
            "CLICK-RR03-6", "CLICK-RR03-7", "CLICK-RR03-8", "CLICK-1A", "CLICK-1B", "CLICK-1C", "CLICK-1D", "CLICK-2A",
            "CLICK-2B", "CLICK-2C", "CLICK-2D", "CLICK-3A", "CLICK-3B", "CLICK-3C", "CLICK-3D", "CLICK-TR-1A", "CLICK-TA1",
            "CLICK-TA2", "CLICK-TA3", "CLICK-TA4", "CLICK-TA5", "CLICK-TA6", "CLICK-S8-BP", "CLICK-BP-0A", "CLICK-BP-1A",
            "CLICK-BP-1B", "CLICK-BP-1C", "CLICK-BP-2A", "CLICK-RRP-2A", "CLICK-RRP-2B", "CLICK-RRP-2C", "CLICK-RRP-3A",
            "CLICK-RRP-3B", "CLICK-RRP-3C", "CLICK-RRP-3D", "CLICK-RT-91A", "CLICK-RT-91B", "CLICK-S8-BP", "CLICK-WT-1",
            "CLICK-WT-0", "CLICK-TR1-A", "CLICK-TR1-B", "CLICK-TR1-C", "CLICK-TR1-D", "CLICK-SA-1", "CLICK-SA-2",
            "CLICK-SA-3", "CLICK-SA1-2", "CLICK-SA2-2", "CLICK-SA3-2", "CLICK-B-PIT-01", "CLICK-B-PIT-02",
            "CLICK-B-PIT-03", "CLICK-B-PIT-04", "CLICK-B-PIT-05", "CLICK-B-PIT-06");

    private static final Map<String, Map<String, Click>> SPOTS = Map.of(HAYWARD, spots(HAYWARD_CLICKS), RICHMOND, spots(RICHMOND_CLICKS));

    /** "track/position" -&gt; the click group whose first branch passes that YRD-SUB-LOC and POSN-NO-FROM (first button wins) */
    private static Map<String, Click> spots(List<Click> clicks) {
        Map<String, Click> out = new LinkedHashMap<>();
        for (Click c : clicks) if (c.from() != null) out.putIfAbsent(c.track() + "/" + c.from(), c);
        return out;
    }

    /** the spots a map's buttons can click ("track/position", e.g. "TT/2") */
    public static Set<String> spots(String screen) {
        return SPOTS.get(screen).keySet();
    }

    private final String screen;
    private final Calls calls;
    /** VHYT10IW-PASSVALUE: what VHYT03I opens with (both maps) */
    final Mem pass = TrackLayouts.record("MRSYardTracking.VHYT10IW-PASSVALUE");
    /** the record holding the map's CLICK-x flags (VHYT10I: VHYT10IW-PASSVALUE itself; VHYT95I: VHYT95IW-PASSVALUE) */
    final Mem flags;
    final Mem trigger, message, cnt, crit, data;
    final Mem cCrit = TrackLayouts.record("MRSYardTracking.VHYT08C_CRIT"), cData = TrackLayouts.record("MRSYardTracking.VHYT08C_DATA"),
            ext = TrackLayouts.record("MRSCommonCode.XXEXT_CALL_Level77Items"), xxMessage = TrackLayouts.record("MRSCommonCode.XXMESSAGE");
    /** the window records' car fields the clicks read: "x/k" -&gt; VHYT10IW-x.CAR-NO-k-CENTER / VHYT95IW-x.CAR-k (CHAR(4)) */
    final Map<String, String> window = new LinkedHashMap<>();
    private boolean opened;

    public ShopAdminRules(String screen, Backend backend) {
        if (!SPOTS.containsKey(screen)) throw new IllegalArgumentException("no shop map " + screen);
        this.screen = screen;
        this.calls = new Calls(backend);
        boolean hy = screen.equals(HAYWARD);
        this.flags = hy ? pass : TrackLayouts.record("MRSYardTracking.VHYT95IW-PASSVALUE");
        this.trigger = TrackLayouts.record(hy ? "MRSYardTracking.VHYT10IW-TRIGGER" : "MRSYardTracking.VHYT95IW-TRIGGER");
        this.message = TrackLayouts.record(hy ? "MRSYardTracking.VHYT10IW-MESSAGE" : "MRSYardTracking.VHYT95IW-MESSAGE");
        this.cnt = TrackLayouts.record(hy ? "MRSYardTracking.VHYT10IW" : "MRSYardTracking.VHYT95IW");
        this.crit = TrackLayouts.record(hy ? "MRSYardTracking.VHYT04A-CRIT" : "MRSYardTracking.VHYT95A-CRIT");
        this.data = TrackLayouts.record(hy ? "MRSYardTracking.VHYT04A-DATA" : "MRSYardTracking.VHYT95A-DATA");
    }

    // ---- opening -----------------------------------------------------------------------------------------------------

    /** what the map runs when it opens (and on Refresh): VHYT10IS-INIT or VHYT95IS-INIT-S */
    public void open() {
        if (screen.equals(HAYWARD)) haywardInit();
        else richmondInitS();
    }

    /** VHYT10IS-INIT: the car types' orientation marks (VHYT08C), then the cars (VHYT10IS-INIT-S) */
    private void haywardInit() {
        haywardClear();
        pass.set("WHICH-GUI", "VHYT03I");
        pass.set("WHICH-GUI-FROM", "VHYT10I");
        pass.set("YRD-TRKG-YRD", "HY");
        ext.set("UEXTNAM", "VHYT10I");
        ext.set("UAPPLNAM", "VHYT08C");
        calls.call("VHYT08C", cCrit, cData);
        if (checkExt()) {
            if (urcFound()) {
                pass.set("CAR-TYPE-COUNTER", calls.programs.rowCount());
                haywardCarType();
                haywardInitS();
            } else {
                controlMessage();
            }
        }
    }

    /** VHYT10IS-CLEAR */
    private void haywardClear() {
        clear(HAYWARD_CLEAR_RECORDS, HAYWARD_CLEAR_FLAGS);
    }

    /** VHYT10IS-CAR-TYPE: each car type's left and right orientation marks (VHYT08C_DATA rows 1 .. CAR-TYPE-COUNTER) */
    private void haywardCarType() {
        pass.set("COUNTER", 1);
        while (pass.num("COUNTER").compareTo(pass.num("CAR-TYPE-COUNTER")) <= 0) {
            int i = pass.num("COUNTER").intValue();
            if (!cData.at("CAR-TYPE", i).inRange()) throw new IllegalStateException("index " + i + " out of range for VHYT08C_DATA.DATA_ROW[200]");
            if (carType(i, "A1") || carType(i, "A2")) marks(i, "A");
            else if (carType(i, "C1") || carType(i, "C2")) marks(i, "C");
            else if (carType(i, "B1") || carType(i, "B2")) marks(i, "B");
            if (carType(i, "D1")) marks(i, "D");
            else if (carType(i, "E1")) marks(i, "E");
            if (carType(i, "L1")) marks(i, "L");
            else if (carType(i, "M1")) marks(i, "M");
            if (carType(i, "K1") || carType(i, "K2")) marks(i, "K");
            pass.set("COUNTER", pass.num("COUNTER").add(java.math.BigDecimal.ONE));
        }
    }

    private boolean carType(int i, String type) {
        return Mem.eq(cData.at("CAR-TYPE", i).read(), type);
    }

    private void marks(int i, String type) {
        pass.at("CAR-" + type + "-LEFT-ORIENTATION").set(cData.at("LFT-ORIENTATION-CD", i));
        pass.at("CAR-" + type + "-RIGHT-ORIENTATION").set(cData.at("RGT-ORIENTATION-CD", i));
    }

    /** VHYT10IS-INIT-S: the shop's cars (VHYT04A, its CRIT never set) placed by VHYT10IS-LOAD */
    private void haywardInitS() {
        ext.set("UEXTNAM", "VHYT04I");
        ext.set("UAPPLNAM", "VHYT04A");
        calls.call("VHYT04A", crit, data);
        if (checkExt()) {
            if (urcFound()) load(HAYWARD_PLACES);
            else controlMessage();
        }
    }

    /** VHYT95IS-INIT-S: VHYT95IS-CLEAR, then the shop's cars (VHYT95A, its CRIT never set) placed by VHYT95IS-LOAD */
    private void richmondInitS() {
        clear(RICHMOND_CLEAR_RECORDS, RICHMOND_CLEAR_FLAGS);
        pass.set("WHICH-GUI", "VHYT03I");
        pass.set("WHICH-GUI-FROM", "VHYT95I");
        pass.set("YRD-TRKG-YRD", "RY");
        ext.set("UEXTNAM", "VHYT95I");
        ext.set("UAPPLNAM", "VHYT95A");
        calls.call("VHYT95A", crit, data);
        if (checkExt()) {
            if (urcFound()) load(RICHMOND_PLACES);
            else controlMessage();
        }
    }

    /** VHYT10IS-CLEAR / VHYT95IS-CLEAR (VHYT95IS-CLEAR's flags are VHYT95IW-PASSVALUE's) */
    private void clear(List<String> records, List<String> clickFlags) {
        for (String r : records) window.keySet().removeIf(k -> k.startsWith(r + "/"));
        for (String f : clickFlags) flags.set(f, " ");
        trigger.set("CLICK-ONE", " ");
        trigger.set("CLICK-TWO", " ");
        trigger.set("DISABLE-SVHV", Y);
        pass.set("POSN-NO-FROM", 0);
        pass.set("POSN-NO-TO", 0);
    }

    /**
     * VHYT10IS-LOAD / VHYT95IS-LOAD: rows 1 .. XDCONTROL.UROWCNT (counter VHYT10IW.CNT / VHYT95IW.CNT), each given to the
     * placer of its YRD-SUB-LOC (none for other tracks)
     */
    private void load(List<Place> places) {
        cnt.set("CNT", 1);
        while (cnt.num("CNT").compareTo(java.math.BigDecimal.valueOf(calls.programs.rowCount())) <= 0) {
            int i = cnt.num("CNT").intValue();
            if (!data.at("CAR-NO", i).inRange()) throw new IllegalStateException("index " + i + " out of range for " + data.name + ".DATA_ROW[500]");
            for (Place p : places) if (Mem.eq(data.at("YRD-SUB-LOC", i).read(), p.track())) placer(p, i);
            cnt.set("CNT", cnt.num("CNT").add(java.math.BigDecimal.ONE));
        }
    }

    /** a per-track placer (VHYT10IS-1A, -TT, VHYT95IS-RR01 ...): the row's car at its position, if the track has it */
    private void placer(Place p, int row) {
        if (p.blanksFirst()) window.put(p.rec() + "/1", BLANK4);                          // x.CAR-NO-1 = " "
        for (int k = 1; k <= p.positions(); k++) {
            if (Mem.eq(data.at("POSN-NO", row).read(), k)) window.put(p.rec() + "/" + k, data.at("CAR-NO", row).raw());
        }
    }

    // ---- the spot buttons ---------------------------------------------------------------------------------------------

    /** whether the map has a button for this spot ("track/position") */
    public boolean has(String spot) {
        return SPOTS.get(screen).containsKey(spot);
    }

    /** a spot button clicked: its click group; true when the map opens VHYT03I (OPEN-YT03I written) */
    public boolean click(String spot) {
        Click c = SPOTS.get(screen).get(spot);
        if (c == null) throw new IllegalArgumentException("no spot " + spot);
        click(c);
        return opened;
    }

    /** VHYT10IS-CLICK-x / -CLK-x / VHYT01IS-SI1A / VHYT95IS-CK-x: the one block every click group is */
    private void click(Click c) {
        String car = window.getOrDefault(c.rec() + "/" + c.car(), BLANK4);
        if (blank(trigger, "CLICK-ONE")) {
            if (c.clearsMessage()) message.set("TOO-MANY-CLICK", " ");
            trigger.set("CLICK-ONE", Y);
            flags.set(c.flag(), Y);
            pass.set("CAR-NO", car);
            pass.set("YRD-SUB-LOC", c.track());
            if (c.from() != null) pass.set("POSN-NO-FROM", c.from());
        } else if (blank(trigger, "CLICK-TWO")) {
            if (c.clearsMessage()) message.set("TOO-MANY-CLICK", " ");
            trigger.set("CLICK-TWO", Y);
            if (blank(flags, c.flag())) {
                flags.set(c.flag(), Y);
                pass.set("NEW-YRD-LOC", c.track());
                if (c.to() != null) pass.set("POSN-NO-TO", c.to());
                pass.set("CAR-NO-2", car);
                trigger.set("OPEN-YT03I", Y);
                opened = true;
            } else {
                flags.set(c.sameFlag(), " ");
                trigger.set("CLICK-ONE", " ");
                trigger.set("CLICK-TWO", " ");
            }
        } else {
            trigger.set("CLICK-ONE", " ");
            trigger.set("CLICK-TWO", " ");
            flags.set(c.thirdFlag(), Y);
            message.set("TOO-MANY-CLICK", c.tooMany());
        }
    }

    // ---- what the clicks leave -----------------------------------------------------------------------------------------

    /** whether a click opened VHYT03I */
    public boolean opened() {
        return opened;
    }

    /** the map's message (VHYT10IW-MESSAGE / VHYT95IW-MESSAGE.TOO-MANY-CLICK) */
    public String message() {
        return message.text("TOO-MANY-CLICK");
    }

    /** a VHYT10IW-PASSVALUE field as text */
    public String text(String field) {
        return pass.text(field);
    }

    /** a VHYT10IW-PASSVALUE field as a number */
    public long number(String field) {
        return pass.n(field);
    }

    // ---- helpers ------------------------------------------------------------------------------------------------------

    private static boolean blank(Mem m, String field) {
        return Mem.eq(m.at(field).read(), " ");
    }

    /** XDCONTROL.URC 0, 4 or 100 */
    private boolean urcFound() {
        long u = calls.urc();
        return u == 0 || u == 4 || u == 100;
    }

    /** MRSCommonCode.XXA0IS-CHECK_EXT; true when XXEXT_CALL.URC is 0 */
    private boolean checkExt() {
        if (calls.wentThrough()) {
            ext.set("URC", 0);
        } else {
            ext.set("URC", 99);
            xxMessage.set("UMSGCODE", "EXT CALL ERROR");
            xxMessage.at("UMSGINS", 1).set(ext.at("UEXTNAM"));
            xxMessage.at("UMSGINS", 2).set(ext.at("UAPPLNAM"));
            xxMessage.at("UMSGINS", 3).set(calls.errorCode());
        }
        return ext.n("URC") == 0;
    }

    /** XXMESSAGE = XDCONTROL's message */
    private void controlMessage() {
        xxMessage.set("UMSGCODE", calls.msgCode());
        for (int i = 1; i <= 3; i++) xxMessage.set("UMSGINS", calls.msgIns(i), i);
    }
}
