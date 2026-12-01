package com.bart.maris.rules.yardqueries;

import com.bart.maris.rules.Backend;
import com.bart.maris.rules.Egl;
import com.bart.maris.rules.Programs;
import com.bart.maris.rules.Rec;
import com.bart.maris.rules.queries.Mem;
import com.bart.maris.rules.queries.QueriesLayouts;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The yard location status report (old VHYT26I, opened by VHYT27I's Display for report 2). Translated from the window's
 * opening chain, in the order its connections ran it:
 *
 * <ol>
 *   <li>VHYT26IS-INITIAL: run date, yard name;</li>
 *   <li>VHYT26IS-GET-DATA: the yard's cars (VHYT26A); its REFORMAT trigger runs VHYT26IS-REFORMAT (the cars into the
 *       report's rows, the elapsed times, the home yard counts of VHYT26IS-HYCOUNT), whose DO-NEWTEST trigger runs
 *       VHYT26IW-NEWTEST (the out of service reasons and their totals, the home yard summary), whose PUSH-DATA-2 trigger
 *       runs VHYT26IS-SORT (VHYT26C sorts the reasons through MARIS's report work table);</li>
 *   <li>VHYT30IS-INITIAL and VHYT30IS-GET-DATA: the shop / yard exchange (VHYT30A); its REFORMAT trigger runs
 *       VHYT30IS-REFORMAT, then (hasExecuted) VHYT26IS-COPYARRAY (the yard's rows without the transfer track) and
 *       VHYT26IS-TOTCARS (the grand total);</li>
 *   <li>VHYT26IS-TT-MSG (window opened): the test tracks note for Hayward.</li>
 * </ol>
 *
 * <p>The records are kept as the old screen kept them ({@link Mem}): its rules read times typed as text through their NUM
 * hours and minutes and copy groups of counts whole into text columns, and the report shows exactly those characters.
 *
 * <p>Kept as the old screen did it: VHYT26IS-HYCOUNT adds a Concord M car into CY-E (CY-M + 1), not CY-M; VHYT26IW-NEWTEST
 * and VHYT26IS-COPYARRAY loop over the first CARCT / NUMCT rows whatever they hold; VHYT30IS-REFORMAT always runs once
 * (its trigger is set even when VHYT30A fails).
 */
public final class YardLocationRules {
    static final String PKG = "MrsYardTrackingQueries.";
    public static final String TITLE = "YARD LOCATION STATUS REPORT FOR:", TOTAL_CAPTION = "STORAGE TRACKS / YARD TOTAL (Including Shop Deliveries)",
            TEST_TRACKS = "(Includes Test Tracks)", EXCHANGE_TITLE = "SHOP / YARD EXCHANGE", HOME_YARDS_BUTTON = "Hm Yrd Sum",
            REASONS_BUTTON = "Out Srv Sum";
    static final List<String> CAR_HEADINGS = List.of("Sub Loc", "Pos", "Car", "Home Yrd", "Car Status", "Date In Yard", "Time In Yard",
            "Elap Time In Yard", "Car Status Detail");
    static final List<String> CAR_COLUMNS = List.of("SUB-LOC", "POS", "CAR_INFO", "HOME_YRD", "STATUS", "DATE_IN_YRD", "TIME_IN_YRD",
            "ELAPSED-TIME", "OUT_OF_SERVICE");
    static final List<String> REASON_HEADINGS = List.of("Summary By Out of Service Reason", "A Cars", "B Cars", "C Cars", "Total Cars");
    static final List<String> REASON_COLUMNS = List.of("OUT_OF_SERVICE", "TOTAL_ACARS", "TOTAL_BCARS", "TOTAL_CCARS", "TOTAL_CARS");
    static final List<String> HOME_HEADINGS = List.of("Out of Town Summary By Car Type", "CY", "DY", "HY", "RY", "Total");
    static final List<String> HOME_COLUMNS = List.of("CAR_TYPE", "TOTAL_CY", "TOTAL_DY", "TOTAL_HY", "TOTAL_RY", "TOTAL");
    static final List<String> EXCHANGE_HEADINGS = List.of("Origin", "Sub Loc", "Pos", "Car", "Car Status", "Date Deliver/Release",
            "Time Deliver/Release", "Elap Time On Track", "Car Status Detail");
    static final List<String> EXCHANGE_COLUMNS = List.of("ORIGIN", "SUB-LOC", "POS", "CAR_INFO", "STATUS", "DATE_IN_SHOP", "TIME_IN_SHOP",
            "ELAPSED-TIME", "OUT_OF_SERVICE");
    /** the car letters VHYT26IW-NEWTEST counts, with their total field */
    private static final String[][] LETTERS = {{"A", "TOTAL_ACARS"}, {"B", "TOTAL_BCARS"}, {"C", "TOTAL_CCARS"}, {"D", "TOTAL_DCARS"},
            {"E", "TOTAL_ECARS"}, {"L", "TOTAL_LCARS"}, {"M", "TOTAL_MCARS"}, {"K", "TOTAL_KCARS"}};
    /** the home yard summary rows: label and VHYT26-HYARD letter, in VHYT26IW-NEWTEST's order */
    private static final String[][] HOME_ROWS = {{"A CARS ", "A"}, {"B CARS ", "B"}, {"C CARS ", "C"}, {"D CARS ", "D"}, {"E CARS ", "E"},
            {"L CARS ", "L"}, {"M CARS ", "M"}, {"K CARS ", "K"}};
    private static final List<String> HOME_YARDS = List.of("CY", "DY", "HY", "RY");

    private final Programs programs;
    private final Clock clock;
    private final Mem w = rec("VHYT26IW"), work = rec("VHYT26IWORK"), trig = rec("VHYT26IW-TRIGGERS"), aCrit = rec("VHYT26A_CRIT"),
            aData = rec("VHYT26A_DATA"), arr = rec("VHYT26IW-ARRAY"), pass = rec("VHYT26W_PASSVALUE"), reason = rec("VHYT26IW-REASON"),
            hyard = rec("VHYT26-HYARD"), hysum = rec("VHYT26-HYSUM"), work30 = rec("VHYT30IWORK"), w30 = rec("VHYT30IW"),
            a30Crit = rec("VHYT30A_CRIT"), a30Data = rec("VHYT30A_DATA"), arr30 = rec("VHYT30IW-ARRAY"), pass25 = rec("VHYT25W_PASSVALUE"),
            copy = rec("VHYT26IW-COPY"), cCrit = rec("VHYT26C_CRIT"), cData = rec("VHYT26C_DATA");

    public YardLocationRules(Backend backend, Clock clock) {
        this.programs = new Programs(backend);
        this.clock = clock;
    }

    private static Mem rec(String name) {
        return QueriesLayouts.record(PKG + name);
    }

    /** one of the report's tables: headings and the cells of rows 1..last */
    public record Table(List<String> headings, List<List<String>> rows) {}

    /** what VHYT27I hands the window: the yard (to both pass records) and the terminal id */
    public void passed(String yard, String terminal) {
        pass.set("YRD-TRKG-YRD", yard);
        pass25.set("YRD-TRKG-YRD", yard);
        pass.set("TERM-ID", terminal);
    }

    /** the window opens and is opened: the whole chain (see the class comment) */
    public void open() {
        initial();
        getData();
        // VHYT30IS-INITIAL only sets VHYT30IW's run date and shop name, which this report does not show
        getExchange();
        if (Mem.eq(pass.at("YRD-TRKG-YRD"), "HY")) trig.set("INC-TEST-TRACK", "Y");        // VHYT26IS-TT-MSG
    }

    /** VHYT26IS-INITIAL */
    private void initial() {
        w.set("RUN_DATE", Egl.formattedDate(LocalDateTime.now(clock)));
        w.set("SHOP", "HAYWARD YARD");
        Object yard = pass.at("YRD-TRKG-YRD").read();
        if (Mem.eq(yard, "HY")) {
            w.set("SHOP", "HAYWARD YARD");
            trig.set("INC-TEST-TRACK", "Y");
        }
        for (String[] y : new String[][]{{"CY", "CONCORD YARD"}, {"RY", "RICHMOND YARD"}, {"DY", "DALY CITY YARD"}, {"DPX", "DUBLIN/PLEASANTON"},
                {"PBX", "PITTSBURG/BAYPOINT"}, {"MBX", "MILLBRAE STORAGE"}, {"SVB", "BERRYESSA STORAGE"}}) {
            if (Mem.eq(yard, y[0])) w.set("SHOP", y[1]);
        }
    }

    // ---- the yard's cars ------------------------------------------------------------------------------------------------

    /** VHYT26IS-GET-DATA, then REFORMAT (and from it NEWTEST and SORT) when VHYT26A found cars */
    private void getData() {
        aCrit.at("YRD-TRKG-YRD").set(pass.at("YRD-TRKG-YRD"));
        aData.clear();
        hysum.clear();
        copy.clear();
        reason.clear();
        arr.clear();
        w.set("NUMCT", 0);
        w.set("CARCT", 0);
        w.set("AVERAGE_TIME", " ");
        call("VHYT26A", aCrit, aData);
        if (!wentThrough()) return;
        long urc = programs.urc();
        if (urc == 0 || urc == 4) {
            w.set("NUMCT", programs.rowCount());
            reformat();
        }
    }

    private boolean wentThrough() {
        return Egl.eq(programs.errorCode, Programs.OK) || Egl.blank(programs.errorCode);
    }

    private BigDecimal rows() {
        return BigDecimal.valueOf(programs.rowCount());
    }

    /** VHYT26IS-REFORMAT: VHYT26A's cars into the report's rows, with their elapsed time in the yard */
    private void reformat() {
        if (Mem.eq(aCrit.at("YRD-TRKG-YRD"), "HY")) w30.set("TRANSFER-TRACK", "T-24 T-23A");
        arr.clear();
        hyard.clear();
        w.set("CODECT", 1);
        w.at("RUN_TIME").set(aData.at("CURRENT-TIME", 1));
        w.set("RUN_TIME_TOTAL_MIN", w.num("RHRS-IN").multiply(BigDecimal.valueOf(60)).add(w.num("RMIN-IN")));
        w.set("CARCT", 0);
        w.set("ICT", 1);
        w.set("T24CT", 0);
        while (Mem.compare(w.at("ICT"), rows()) <= 0) {
            int i = (int) w.n("ICT");
            arr.at("SUB-LOC", i).set(aData.at("YRD-SUB-LOC", i));
            arr.at("POS", i).set(aData.at("POSN-NO", i));
            arr.at("STATUS1", i).set(aData.at("VEH-STAT", i));
            arr.set("TI", Mem.eq(aData.at("TRAIN-INCD-IND", i), "Y") ? "TI" : " ", i);
            arr.at("DATE_IN_YRD", i).set(aData.at("DATE-IN-YRD", i));
            arr.at("TIME_IN_YRD", i).set(aData.at("TIME-IN-HHMM", i));
            arr.at("CODE", i).set(aData.at("MOVE-REASON-CD", i));
            arr.at("REASON", i).set(aData.at("MOVE-REASON-DSC", i));
            arr.at("CAR", i).set(aData.at("CAR-NO", i));
            arr.at("HOME_YRD", i).set(aData.at("HOME-YRD", i));
            arr.at("CAR-TYPE", i).set(aData.at("CAR-TYPE", i));
            orient(aData, arr, i);
            if (!Mem.eq(aData.at("YRD-SUB-LOC", i), "T-24      ") && !Mem.eq(aData.at("TIME-IN-YRD", i), "        ")) {
                work.set("EDAYS-IN", aData.num("TS-DD", i).add(aData.num("TS-MO", i).multiply(BigDecimal.valueOf(30)))
                        .add(aData.num("TS-YR", i).multiply(BigDecimal.valueOf(365))));
                work.at("EHRS-IN").set(aData.at("TS-HH", i));
                work.at("EMIN-IN").set(aData.at("TS-MM", i));
                work.set("TOTAL-ELAP-MINS", minutes(work.num("EDAYS-IN"), work.num("EHRS-IN"), work.num("EMIN-IN")));
                w.set("GRAND-TOTAL-MINS", w.num("GRAND-TOTAL-MINS").add(work.num("TOTAL-ELAP-MINS")));
                if (Mem.compare(work.at("EMIN-IN"), BigDecimal.valueOf(30)) > 0) work.set("EHRS-IN", work.num("EHRS-IN").add(BigDecimal.ONE));
                if (Mem.compare(work.at("EHRS-IN"), BigDecimal.valueOf(24)) == 0) {
                    work.set("EHRS-IN", 0);
                    work.set("EDAYS-IN", work.num("EDAYS-IN").add(BigDecimal.ONE));
                }
                w.set("GRAND-TOTAL-HRS", w.num("GRAND-TOTAL-HRS").add(work.num("EDAYS-IN").multiply(BigDecimal.valueOf(24)).add(work.num("EHRS-IN"))));
                work.set("ECOLON1", Mem.compare(work.at("EDAYS-IN"), BigDecimal.ONE) >= 0 ? "-Days " : "      ");
                work.set("ECOLON2", "-Hrs");
                work.at("EDAYS-IN2").set(work.at("EDAYS-IN"));
                work.at("ECOLON12").set(work.at("ECOLON1"));
                work.at("EHRS-IN2").set(work.at("EHRS-IN"));
                work.at("ECOLON22").set(work.at("ECOLON2"));
                arr.at("ELAPSED-TIME", i).set(work.at("ELAP-TIME2"));
                w.set("CARCT", w.num("CARCT").add(BigDecimal.ONE));
            } else {
                w.set("T24CT", w.num("T24CT").add(BigDecimal.ONE));
            }
            homeYardCount(i);
            w.set("ICT", w.num("ICT").add(BigDecimal.ONE));
        }
        w.set("TOTAL_AVG_MINS", Mem.div(w.num("GRAND-TOTAL-MINS"), w.num("CARCT")));
        w.set("AVG_DAYS", Mem.div(w.num("TOTAL_AVG_MINS"), BigDecimal.valueOf(1440)));
        w.set("AVG_HRS", Mem.div(w.num("TOTAL_AVG_MINS").subtract(w.num("AVG_DAYS").multiply(BigDecimal.valueOf(1440))), BigDecimal.valueOf(60)));
        w.set("AVG_MIN", w.num("TOTAL_AVG_MINS").subtract(w.num("AVG_DAYS").multiply(BigDecimal.valueOf(1440)).add(w.num("AVG_HRS").multiply(BigDecimal.valueOf(60)))));
        w.set("AVG_DOT1", Mem.compare(w.at("AVG_DAYS"), BigDecimal.ONE) >= 0 ? "d " : "   ");
        w.set("AVG_DOT2", "h ");
        w.set("AVG_DOT3", "m");
        newTest();                                                                 // DO-NEWTEST
    }

    private static BigDecimal minutes(BigDecimal days, BigDecimal hours, BigDecimal mins) {
        return days.multiply(BigDecimal.valueOf(1440)).add(hours.multiply(BigDecimal.valueOf(60))).add(mins);
    }

    /** the car's orientation marks: the code on the side its orientation names (none for a Z car) */
    private static void orient(Mem data, Mem rows, int i) {
        if (!Mem.eq(data.at("CAR-LETTER", i), "Z")) {
            if (Mem.eq(data.at("VAGen_ORIENTATION", i), data.at("RGT-ORIENT-CD", i))) {
                rows.at("ORIENT2", i).set(data.at("RGT-ORIENT-CD", i));
                rows.set("ORIENT1", " ", i);
            }
            if (Mem.eq(data.at("VAGen_ORIENTATION", i), data.at("LFT-ORIENT-CD", i))) {
                rows.at("ORIENT1", i).set(data.at("LFT-ORIENT-CD", i));
                rows.set("ORIENT2", " ", i);
            }
        } else {
            rows.set("ORIENT1", " ", i);
            rows.set("ORIENT2", " ", i);
        }
    }

    /** VHYT26IS-HYCOUNT: a car whose home yard is another of the four yards counts in that yard's column for its letter */
    private void homeYardCount(int i) {
        for (String yard : HOME_YARDS) {
            if (Mem.eq(pass.at("YRD-TRKG-YRD"), yard)) continue;
            if (!Mem.eq(aData.at("HOME-YRD", i), yard)) continue;
            for (String[] l : LETTERS) {
                String letter = l[0];
                if (!Mem.eq(aData.at("CAR-LETTER", i), letter)) continue;
                String field = yard + "-" + letter;
                // the old code adds a Concord M car into CY-E
                String into = yard.equals("CY") && letter.equals("M") ? "CY-E" : field;
                hyard.set(into, hyard.num(field).add(BigDecimal.ONE));
                hyard.set("TOTAL-" + letter, hyard.num("TOTAL-" + letter).add(BigDecimal.ONE));
            }
        }
    }

    /** VHYT26IW-NEWTEST: the out of service reasons (GO and 50 left out), their totals by car letter, the home yard summary */
    private void newTest() {
        reason.clear();
        w.set("IDX", 1);
        w.set("CODECT", 1);
        while (Mem.compare(w.at("IDX"), w.at("CARCT")) <= 0) {
            int idx = (int) w.n("IDX");
            if (!Mem.eq(aData.at("MOVE-REASON-CD", idx), "GO ") && !Mem.eq(aData.at("MOVE-REASON-CD", idx), "50 ")) {
                w.set("FLAG", "N");
                w.set("ZCT", 1);
                while (Mem.compare(w.at("ZCT"), w.at("CODECT")) <= 0) {
                    if (Mem.eq(reason.at("CODE", (int) w.n("ZCT")), aData.at("MOVE-REASON-CD", idx))) w.set("FLAG", "Y");
                    w.set("ZCT", w.num("ZCT").add(BigDecimal.ONE));
                }
                if (Mem.eq(w.at("FLAG"), "N")) {
                    int c = (int) w.n("CODECT");
                    reason.at("CODE", c).set(aData.at("MOVE-REASON-CD", idx));
                    reason.at("REASON", c).set(aData.at("MOVE-REASON-DSC", idx));
                    w.set("CODECT", w.num("CODECT").add(BigDecimal.ONE));
                }
            }
            w.set("IDX", w.num("IDX").add(BigDecimal.ONE));
        }
        w.set("RCT", w.num("CODECT").subtract(BigDecimal.ONE));
        w.set("TOTCT", w.num("RCT").add(BigDecimal.ONE));
        int tot = (int) w.n("TOTCT");
        reason.set("OUT_OF_SERVICE", "9999** Cars Out of Service Grand Totals:", tot);
        w.set("ICT", 1);
        while (Mem.compare(w.at("ICT"), w.at("CARCT")) <= 0) {
            int ict = (int) w.n("ICT");
            w.set("XCT", 1);
            while (Mem.compare(w.at("XCT"), w.at("RCT")) <= 0) {
                int x = (int) w.n("XCT");
                if (Mem.eq(reason.at("CODE", x), arr.at("CODE", ict))) {
                    reason.set("TOTAL_CARS", reason.num("TOTAL_CARS", x).add(BigDecimal.ONE), x);
                    for (String[] l : LETTERS) {
                        if (Mem.eq(arr.at("CAR-LETTER", ict), l[0])) reason.set(l[1], reason.num(l[1], x).add(BigDecimal.ONE), x);
                    }
                }
                w.set("XCT", w.num("XCT").add(BigDecimal.ONE));
            }
            w.set("ICT", w.num("ICT").add(BigDecimal.ONE));
        }
        w.set("XCT", 1);
        while (Mem.compare(w.at("XCT"), w.at("RCT")) <= 0) {
            int x = (int) w.n("XCT");
            for (String f : List.of("TOTAL_ACARS", "TOTAL_BCARS", "TOTAL_CCARS", "TOTAL_DCARS", "TOTAL_ECARS", "TOTAL_LCARS", "TOTAL_MCARS",
                    "TOTAL_KCARS", "TOTAL_CARS")) {
                reason.set(f, reason.num(f, tot).add(reason.num(f, x)), tot);
            }
            w.set("XCT", w.num("XCT").add(BigDecimal.ONE));
        }
        for (int r = 1; r <= HOME_ROWS.length; r++) {
            String letter = HOME_ROWS[r - 1][1];
            hysum.set("CAR_TYPE", HOME_ROWS[r - 1][0], r);
            BigDecimal total = BigDecimal.ZERO;
            for (String yard : HOME_YARDS) {
                hysum.at("TOTAL_" + yard, r).set(hyard.at(yard + "-" + letter));
                total = total.add(hyard.num(yard + "-" + letter));
            }
            hysum.set("TOTAL", total, r);
        }
        hysum.set("CAR_TYPE", "TOTAL CARS BY HOME YARD", 9);
        for (String yard : HOME_YARDS) {
            BigDecimal sum = BigDecimal.ZERO;
            for (int r = 1; r <= 8; r++) sum = sum.add(hysum.num("TOTAL_" + yard, r));
            hysum.set("TOTAL_" + yard, sum, 9);
        }
        BigDecimal all = BigDecimal.ZERO;
        for (String yard : HOME_YARDS) all = all.add(hysum.num("TOTAL_" + yard, 9));
        hysum.set("TOTAL", all, 9);
        sort();                                                                    // PUSH-DATA-2
    }

    /** VHYT26IS-SORT: VHYT26C sorts the reasons through MARIS's report work table */
    private void sort() {
        cCrit.set("MARIS-SUBSYS", "VEHICLE");
        cCrit.at("TERM-ID").set(pass.at("TERM-ID"));
        cCrit.set("USER-GRP", "TEST");
        cCrit.set("GUI-NAME", "VHYT26");
        cCrit.at("NUM-OF-ROWS").set(w.at("TOTCT"));
        cData.clear();
        call("VHYT26C", reason, cCrit, cData);
        cData.set("CODE", "    ", (int) w.n("TOTCT"));
    }

    // ---- the shop / yard exchange ------------------------------------------------------------------------------------

    /** VHYT30IS-GET-DATA, then (its REFORMAT trigger is always set) REFORMAT, COPYARRAY and TOTCARS */
    private void getExchange() {
        a30Crit.at("YRD-TRKG-YRD").set(pass25.at("YRD-TRKG-YRD"));
        if (Mem.eq(a30Crit.at("YRD-TRKG-YRD"), "  ")) a30Crit.set("YRD-TRKG-YRD", "HY");
        if (Mem.eq(a30Crit.at("YRD-TRKG-YRD"), "HY")) a30Crit.set("YRD-SUB-LOC", "T-24");
        a30Data.clear();
        arr30.clear();
        call("VHYT30A", a30Crit, a30Data);
        if (wentThrough()) {
            long urc = programs.urc();
            if (urc == 0 || urc == 4) w30.set("NUMCOUNT", programs.rowCount());
            else if (urc == 100) w30.set("NUMCOUNT", 0);
        }
        reformatExchange();
        copyArray();
        countTotalCars();
    }

    /** VHYT30IS-REFORMAT: the cars delivered to or released from the shop, with their time on the track */
    private void reformatExchange() {
        if (Mem.compare(w30.at("NUMCOUNT"), BigDecimal.ZERO) <= 0) return;
        arr30.clear();
        w30.at("RUN_TIME").set(a30Data.at("CURRENT-TIME", 1));
        w30.set("RUN_TIME_TOTAL_MIN", w30.num("RHRS-IN").multiply(BigDecimal.valueOf(60)).add(w30.num("RMIN-IN")));
        w30.set("CARCOUNT", 0);
        w30.set("ICOUNT", 1);
        w30.set("T24COUNT", 0);
        while (Mem.compare(w30.at("ICOUNT"), rows()) <= 0) {
            int i = (int) w30.n("ICOUNT");
            arr30.at("SUB-LOC", i).set(a30Data.at("YRD-SUB-LOC", i));
            arr30.at("POS", i).set(a30Data.at("POSN-NO", i));
            arr30.at("STATUS1", i).set(a30Data.at("VEH-STAT", i));
            arr30.set("TI", Mem.eq(a30Data.at("TRAIN-INCD-IND", i), "Y") ? "TI" : " ", i);
            String p;
            if (Mem.compare(a30Data.at("TSY-DT", i), a30Data.at("TS-DT", i)) < 0 || Mem.compare(a30Data.at("TS-DT", i), BigDecimal.ZERO) == 0) {
                arr30.at("DATE_IN_SHOP", i).set(a30Data.at("DATE-OUT-YRD", i));
                arr30.at("TIME_IN_SHOP", i).set(a30Data.at("Y-TIME-OUT-HHMM", i));
                arr30.set("ORIGIN", "YARD", i);
                p = "TSY-";
            } else {
                arr30.at("DATE_IN_SHOP", i).set(a30Data.at("DATE-OUT-SHOP", i));
                arr30.at("TIME_IN_SHOP", i).set(a30Data.at("TIME-OUT-HHMM", i));
                arr30.set("ORIGIN", "SHOP", i);
                p = "TS-";
            }
            work30.set("EDAYS-IN", a30Data.num(p + "DD", i).add(a30Data.num(p + "MO", i).multiply(BigDecimal.valueOf(30)))
                    .add(a30Data.num(p + "YR", i).multiply(BigDecimal.valueOf(365))));
            work30.at("EHRS-IN").set(a30Data.at(p + "HH", i));
            work30.at("EMIN-IN").set(a30Data.at(p + "MM", i));
            arr30.at("REASON", i).set(a30Data.at("MOVE-REASON-DSC", i));
            arr30.at("CAR", i).set(a30Data.at("CAR-NO", i));
            orient(a30Data, arr30, i);
            work30.set("TOTAL-ELAP-MINS", minutes(work30.num("EDAYS-IN"), work30.num("EHRS-IN"), work30.num("EMIN-IN")));
            w30.set("GRAND-TOTAL-HRS", w30.num("GRAND-TOTAL-HRS").add(work30.num("EDAYS-IN").multiply(BigDecimal.valueOf(24)).add(work30.num("EHRS-IN"))));
            work30.set("ECOLON1", "-Day ");
            work30.set("ECOLON2", "-Hrs");
            work30.set("ECOLON3", "-Min");
            arr30.at("ELAPSED-TIME", i).set(work30.at("ELAP-TIME"));
            w30.set("CARCOUNT", w30.num("CARCOUNT").add(BigDecimal.ONE));
            w30.set("ICOUNT", w30.num("ICOUNT").add(BigDecimal.ONE));
        }
        w30.set("TOTAL_AVG_HRS", Mem.div(w30.num("GRAND-TOTAL-HRS"), w30.num("CARCOUNT")));
        w30.set("AVG_DAYS", Mem.div(w30.num("TOTAL_AVG_HRS"), BigDecimal.valueOf(24)));
        w30.set("AVG_HRS", w30.num("TOTAL_AVG_HRS").subtract(w30.num("AVG_DAYS").multiply(BigDecimal.valueOf(24))));
        if (Mem.compare(w30.at("AVG_DAYS"), BigDecimal.ONE) >= 0) {
            w30.set("AVG_DOT1", "-Day ");
        } else {
            w30.set("AVG_DOT1", "   ");
            w30.set("AVG_DAYS_CHAR", "  ");
        }
        w30.set("AVG_DOT2", "-Hrs");
        w30.set("CARCOUNT", w30.num("CARCOUNT").add(w30.num("T24COUNT")));
    }

    /** VHYT26IS-COPYARRAY: the yard's rows without the transfer track, as the cars table shows them */
    private void copyArray() {
        w.set("XCT", 1);
        w.set("ICT", 1);
        while (Mem.compare(w.at("ICT"), w.at("NUMCT")) <= 0) {
            int i = (int) w.n("ICT");
            if (!Mem.eq(arr.at("SUB-LOC", i), w30.at("TRANSFER-TRACK"))) {
                int x = (int) w.n("XCT");
                copy.at("SUB-LOC", x).set(arr.at("SUB-LOC", i));
                copy.at("POS", x).set(arr.at("POS", i));
                copy.at("STATUS", x).set(arr.at("STATUS", i));
                copy.at("DATE_IN_YRD", x).set(arr.at("DATE_IN_YRD", i));
                copy.at("TIME_IN_YRD", x).set(arr.at("TIME_IN_YRD", i));
                copy.at("OUT_OF_SERVICE", x).set(arr.at("REASON", i));
                copy.at("CAR_INFO", x).set(arr.at("CAR_INFO", i));
                copy.at("HOME_YRD", x).set(arr.at("HOME_YRD", i));
                copy.at("ELAPSED-TIME", x).set(arr.at("ELAPSED-TIME", i));
                for (String digit : List.of("EDAYS-IN-ONE", "EDAYS-IN-TWO", "EDAYS-IN-THREE")) {
                    if (Mem.eq(copy.at(digit, x), "0")) copy.set(digit, " ", x);
                }
                w.set("XCT", w.num("XCT").add(BigDecimal.ONE));
            }
            w.set("ICT", w.num("ICT").add(BigDecimal.ONE));
        }
    }

    /** VHYT26IS-TOTCARS: the yard's cars plus the cars the exchange shows on the yard */
    private void countTotalCars() {
        w.set("ICT", 1);
        w30.set("YARDCOUNT", 0);
        while (Mem.compare(w.at("ICT"), w30.at("CARCOUNT")) <= 0) {
            if (Mem.eq(arr30.at("SUB-LOC", (int) w.n("ICT")), "YARD  ")) w30.set("YARDCOUNT", w30.num("YARDCOUNT").add(BigDecimal.ONE));
            w.set("ICT", w.num("ICT").add(BigDecimal.ONE));
        }
        w.set("GRAND-TOTAL-CARS", w.num("NUMCT").add(w30.num("YARDCOUNT")));
    }

    // ---- calls and results -------------------------------------------------------------------------------------------

    /** runs a program with XDCONTROL and the records (by the program's parameter names); records come back as it hands them */
    private void call(String program, Mem... records) {
        Rec[] recs = new Rec[records.length];
        for (int i = 0; i < records.length; i++) {
            recs[i] = new Rec(records[i].name);
            for (Map.Entry<String, Object> e : records[i].values().entrySet()) recs[i].set(e.getKey(), e.getValue());
        }
        Object[] before = new Object[recs.length];
        for (int i = 0; i < recs.length; i++) before[i] = recs[i].values();
        programs.call(program, recs);
        for (int i = 0; i < recs.length; i++) if (recs[i].values() != before[i]) records[i].load(recs[i].values());
    }

    public String yardName() { return w.text("SHOP"); }

    public String runDate() { return w.text("RUN_DATE"); }

    public String runTime() { return w.text("RUN_TIME"); }

    public String totalCars() { return w.text("GRAND-TOTAL-CARS").strip(); }

    /** INC-TEST-TRACK: the window shows the test tracks note */
    public boolean testTracks() { return Mem.eq(trig.at("INC-TEST-TRACK"), "Y"); }

    /** the cars table: VHYT26IW-COPY rows 1..NUMCT */
    public Table cars() { return table(CAR_HEADINGS, copy, CAR_COLUMNS, w.n("NUMCT")); }

    /** the summary by out of service reason: VHYT26C_DATA rows 1..TOTCT */
    public Table reasons() { return table(REASON_HEADINGS, cData, REASON_COLUMNS, w.n("TOTCT")); }

    /** the out of town summary: VHYT26-HYSUM rows 1..4 (the window's connection takes four) */
    public Table homeYards() { return table(HOME_HEADINGS, hysum, HOME_COLUMNS, 4); }

    /** the shop / yard exchange: VHYT30IW-ARRAY rows 1..CARCOUNT */
    public Table exchange() { return table(EXCHANGE_HEADINGS, arr30, EXCHANGE_COLUMNS, w30.n("CARCOUNT")); }

    /** a table as the window fills it: each cell the row's field (numbers without decimals, text trimmed), blank past the array */
    static Table table(List<String> headings, Mem rec, List<String> columns, long last) {
        List<List<String>> rows = new ArrayList<>();
        for (long i = 1; i <= last; i++) {
            List<String> row = new ArrayList<>();
            for (String c : columns) {
                Mem.Ref r = rec.at(c, (int) Math.min(i, Integer.MAX_VALUE));
                row.add(r.inRange() ? cell(r.read()) : "");
            }
            rows.add(row);
        }
        return new Table(headings, rows);
    }

    static String cell(Object v) {
        if (v == null) return "";
        if (v instanceof BigDecimal b) return b.stripTrailingZeros().scale() <= 0 ? b.toBigInteger().toString() : b.toPlainString();
        return Mem.string(v).strip();
    }
}
