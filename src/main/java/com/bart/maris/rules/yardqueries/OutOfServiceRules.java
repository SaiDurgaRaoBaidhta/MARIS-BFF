package com.bart.maris.rules.yardqueries;

import com.bart.maris.rules.Backend;
import com.bart.maris.rules.Egl;
import com.bart.maris.rules.Programs;
import com.bart.maris.rules.Rec;
import com.bart.maris.rules.queries.Dates;
import com.bart.maris.rules.queries.Mem;
import com.bart.maris.rules.queries.QueriesLayouts;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * The reason out of service report (old VHYT32I, opened by VHYT27I's Display for report 6, detail, or 7, summary).
 * Translated from the window's chain, in the order its connections ran it:
 *
 * <ol>
 *   <li>VHYT32IS-INITIAL (heading, run time, shop);</li>
 *   <li>VHYT32IS-GET-DATA: the reason changes in the date range (VHYT32A); its REFORMAT trigger runs VHYT32IS-PREPARE (one
 *       out of service period per change, VHYT32IS-REASON-2 / -3 / -4), whose GET-TIMES trigger runs VHYT32IS-DB-CALC
 *       (VHYT32B times each period and records the run in MARIS's validation date table), whose CALCULATE-DATA trigger
 *       runs VHYT32IS-REFORMAT (the detail rows, the totals by car and for the report);</li>
 *   <li>VHYT32IS-PRESS-SUM (window opened): for report 7 it presses Show Summary, which runs VHYT32IS-RUNREASON (its
 *       RUN-REASON trigger runs VHYT32IS-GET-REASO: the totals by reason, VHYT32C, sorted by VHYT32D through MARIS's report
 *       work table) and VHYT32IS-BUTTON (the summary heading).</li>
 * </ol>
 *
 * <p>The records are kept as the old screen kept them ({@link Mem}): the report shows days and times read through
 * overlaid NUM and text fields. Kept as the old screen did it: VHYT32IS-GET-REASO clears VHYT32A_DATA and sends VHYT32C an
 * empty criteria record; VHYT32IS-SORTSUM sends the user group "TEST" whatever the opener passed.
 */
public final class OutOfServiceRules {
    static final String PKG = "MrsYardTrackingQueries.";
    /** VHYT27I's Message_Prompter1: the message its date checks show */
    public static final String BAD_DATES = "You Have Entered an Invalid Date Range";
    public static final String DAYS_CAPTION = "OUT OF SERVICE DAYS", TIME_CAPTION = "OUT OF SERVICE HRS:MINS",
            SUMMARY_NOTE = "Sorted By Occurences High to Low";
    /** Label6, Label8, Label9, Label10: the captions over the detail table's column groups */
    public static final List<String> DETAIL_GROUPS = List.of("--Reason - Changed--", "-Out-Of-Service-", "Out Of Service", "Totals For Car");
    static final List<String> DETAIL_HEADINGS = List.of("Car", "Date", "Time", "Sub Loc", "Days", "Hrs:Mins", "Days", "Hrs:Mins",
            "Reason Out Of Service");
    static final List<String> DETAIL_COLUMNS = List.of("CAR-NO", "DATE-UPD-REASON", "TIME-UPD-REASON", "YRD-SUB-LOC", "EDAYS-IN", "TIME-OOS",
            "GTDAYS", "CAR-TOTAL-HRS-MINS", "REASON-OOS");
    static final List<String> SUMMARY_HEADINGS = List.of("Reason", "Out Of Service", "Total Occurences", "Total Hours", "Avg Time Unavail");
    static final List<String> SUMMARY_COLUMNS = List.of("MOVE-REASON-CD", "MOVE-REASON-DESC", "VAGen_COUNT", "TOTAL-HOURS", "AVG-HOURS");
    /** VHYT27IW.REPORT-INDEX of the summary report */
    public static final int SUMMARY = 7;
    private static final List<String> OUT_OF_SERVICE_BEFORE = List.of("GO", "50", "CT", "CY", "CC");
    private static final List<String> IN_SERVICE_AFTER = List.of("GO", "50", "MT", "CC", "CY");

    private final Programs programs;
    private final Clock clock;
    private final Mem w = rec("VHYT32IW"), arr = rec("VHYT32IW-ARRAY"), pass = rec("VHYT32W_PASSVALUE"), aData = rec("VHYT32A_DATA"),
            work = rec("VHYT32IWORK"), aCrit = rec("VHYT32A_CRIT"), bData = rec("VHYT32B_DATA"), bCrit = rec("VHYT32B_CRIT"),
            sum = rec("VHYT32IW-REASONSUM"), cCrit = rec("VHYT32C_CRIT"), cData = rec("VHYT32C_DATA"), dCrit = rec("VHYT32D_CRIT"),
            dData = rec("VHYT32D_DATA"), dates = QueriesLayouts.record("MRSCommonCode.XXDATEW");
    private boolean pressSummary;

    public OutOfServiceRules(Backend backend, Clock clock) {
        this.programs = new Programs(backend);
        this.clock = clock;
    }

    private static Mem rec(String name) {
        return QueriesLayouts.record(PKG + name);
    }

    /** what VHYT27I hands the window: yard, dates as typed (MM-DD-YYYY), report number, user group, terminal id */
    public void passed(String yard, String from, String to, int report, String group, String terminal) {
        pass.set("YRD-TRKG-YRD", yard);
        pass.set("START-DATE", from);
        pass.set("END-DATE", to);
        pass.set("GUI-INDEX", report);
        dCrit.set("USER-GRP", group);
        dCrit.set("TERM-ID", terminal);
    }

    /** the window opens and is opened, and (report 7) Show Summary is pressed */
    public void open() {
        initial();
        getData();
        if (Mem.eq(pass.at("GUI-INDEX"), BigDecimal.valueOf(SUMMARY))) pressSummary = true;     // VHYT32IS-PRESS-SUM
        if (pressSummary) {
            // Show Summary: VHYT32IS-RUNREASON (then GET-REASO on its trigger), then VHYT32IS-BUTTON
            boolean run = Mem.eq(w.at("RUNREASON"), "Y");
            if (run) w.set("RUNREASON", "N");
            if (run) getReasons();
            w.set("HEADING", "REASON OUT OF SERVICE SUMMARY FOR:");
        }
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    /** VHYT32IS-INITIAL */
    private void initial() {
        dCrit.set("GUI-NAME", "VHYT32");
        dCrit.set("MARIS-SUBSYS", "VEHICLE");
        w.clear();
        w.set("RUNREASON", "Y");
        w.set("HEADING", "REASON OUT OF SERVICE DETAIL FOR:  ");
        w.set("HEADING-TIME", Egl.formattedTime(now()));
        w.set("RUN_DATE", Egl.formattedDate(now()));
        w.set("SHOP", "HAYWARD SHOP");
        Object yard = pass.at("YRD-TRKG-YRD").read();
        for (String[] y : new String[][]{{"HY", "HAYWARD SHOP"}, {"CY", "CONCORD SHOP"}, {"RY", "RICHMOND SHOP"}, {"DY", "DALY CITY SHOP"},
                {"DPX", "DUBLIN/PLEASANTON"}, {"PBX", "PITTSBURG/BAYPOINT"}, {"MBX", "MILLBRAE STORAGE"}, {"SVB", "BERRYESSA STORAGE"}}) {
            if (Mem.eq(yard, y[0])) w.set("SHOP", y[1]);
        }
    }

    /** XXDATES-CONVERT */
    private void convertDate() {
        Dates.convert(dates);
    }

    // ---- the detail ------------------------------------------------------------------------------------------------------

    /** VHYT32IS-GET-DATA, then (REFORMAT) PREPARE, (GET-TIMES) DB-CALC, (CALCULATE-DATA) REFORMAT */
    private void getData() {
        aCrit.at("YRD-TRKG-YRD").set(pass.at("YRD-TRKG-YRD"));
        dates.set("VAGen_FUNCTION", "YMD");
        dates.at("DATE-MM-DD-YYYY").set(pass.at("START-DATE"));
        convertDate();
        aCrit.at("START-DATE").set(dates.at("DATE-YYYY-MM-DD"));
        dates.at("DATE-MM-DD-YYYY").set(pass.at("END-DATE"));
        convertDate();
        aCrit.at("END-DATE").set(dates.at("DATE-YYYY-MM-DD"));
        if (Mem.eq(aCrit.at("YRD-TRKG-YRD"), "  ")) aCrit.set("YRD-TRKG-YRD", "HY");
        aData.clear();
        arr.clear();
        w.set("NUMCT", 0);
        w.set("CARCT", 0);
        call("VHYT32A", aCrit, aData);
        if (!wentThrough()) return;
        long urc = programs.urc();
        if (urc != 0 && urc != 4) return;
        w.set("NUMCT", programs.rowCount());
        prepare();
        if (timePeriods()) reformat();
    }

    private boolean wentThrough() {
        return Egl.eq(programs.errorCode, Programs.OK) || Egl.blank(programs.errorCode);
    }

    private void inc(Mem m, String field) {
        m.set(field, m.num(field).add(BigDecimal.ONE));
    }

    private int i(String field) {
        return (int) w.n(field);
    }

    /** VHYT32IS-PREPARE: one out of service period per reason change, into VHYT32B_DATA */
    private void prepare() {
        w.set("CARCT", 0);
        w.set("PICT", 0);
        w.set("ICT", 1);
        w.set("NICT", 2);
        w.set("WICT", 1);
        while (Mem.compare(w.at("ICT"), BigDecimal.valueOf(programs.rowCount())) <= 0) {
            int ict = i("ICT");
            bData.at("YRD-SUB-LOC", i("WICT")).set(aData.at("YRD-SUB-LOC", ict));
            bData.at("CAR-NO", i("WICT")).set(aData.at("CAR-NO", ict));
            boolean wasOut = anyOf(aData.at("MOVE-REASON-CD-PRV", ict), OUT_OF_SERVICE_BEFORE);
            boolean nowIn = anyOf(aData.at("MOVE-REASON-CD-NEW", ict), IN_SERVICE_AFTER);
            if (wasOut && !nowIn) reason2();
            if (!wasOut && !nowIn) reason3();
            if (!wasOut && nowIn) reason4();
            inc(w, "PICT");
            inc(w, "ICT");
            inc(w, "NICT");
            inc(w, "WICT");
        }
        w.set("WICT", w.num("WICT").subtract(BigDecimal.ONE));
    }

    private static boolean anyOf(Mem.Ref code, List<String> codes) {
        for (String c : codes) if (Mem.eq(code, c)) return true;
        return false;
    }

    /** the end of a period that runs to the end of the range: the end date, and now (today) or midnight */
    private void endOfRange(int wict) {
        bData.at("END-DATE", wict).set(aCrit.at("END-DATE"));
        bData.set("END-TIME", Mem.eq(pass.at("END-DATE"), w.at("RUN_DATE")) ? Egl.formattedTime(now()) : "24.00.00", wict);
    }

    /** the start of the range, at 00.00.01 when the range starts today or is one day */
    private void startOfRangeTime(int wict) {
        if (Mem.eq(pass.at("START-DATE"), w.at("RUN_DATE")) || Mem.eq(pass.at("START-DATE"), pass.at("END-DATE"))) {
            bData.set("START-TIME", "00.00.01", wict);
        }
    }

    /** the period up to the next change of the same car, or to the end of the range */
    private void endAtNextChange(int ict, int nict, int wict) {
        if (!Mem.eq(aData.at("CAR-NO", ict), aData.at("CAR-NO", nict))) {
            endOfRange(wict);
        } else {
            bData.at("END-DATE", wict).set(aData.at("DATE-UPD-REASON", nict));
            bData.at("END-TIME", wict).set(aData.at("TIME-UPD-REASON", nict));
        }
    }

    /** VHYT32IS-REASON-2: from in service to out of service */
    private void reason2() {
        int ict = i("ICT"), nict = i("NICT"), wict = i("WICT");
        bData.at("REASON-CD", wict).set(aData.at("MOVE-REASON-CD-NEW", ict));
        bData.at("REASON", wict).set(aData.at("NEW-MOVE-REASON-DSC", ict));
        bData.at("START-DATE", wict).set(aData.at("DATE-UPD-REASON", ict));
        bData.at("START-TIME", wict).set(aData.at("TIME-UPD-REASON", ict));
        bData.at("DATE-UPD-REASON", wict).set(aData.at("DATE-UPD-REASON", ict));
        bData.at("TIME-UPD-REASON", wict).set(aData.at("TIME-UPD-REASON", ict));
        if (!Mem.eq(aData.at("CAR-NO", ict), aData.at("CAR-NO", nict))) endOfRange(wict);
        if (Mem.eq(aData.at("CAR-NO", ict), aData.at("CAR-NO", nict))) {
            bData.at("END-DATE", wict).set(aData.at("DATE-UPD-REASON", nict));
            bData.at("END-TIME", wict).set(aData.at("TIME-UPD-REASON", nict));
        }
    }

    /** VHYT32IS-REASON-3: from one out of service reason to another */
    private void reason3() {
        int ict = i("ICT"), nict = i("NICT"), pict = i("PICT");
        int wict = i("WICT");
        bData.at("END-DATE", wict).set(aData.at("DATE-UPD-REASON", ict));
        bData.at("END-TIME", wict).set(aData.at("TIME-UPD-REASON", ict));
        if (Mem.compare(w.at("PICT"), BigDecimal.ZERO) > 0 && Mem.eq(aData.at("CAR-NO", ict), aData.at("CAR-NO", pict))) {
            bData.at("REASON-CD", wict).set(aData.at("MOVE-REASON-CD-NEW", ict));
            bData.at("REASON", wict).set(aData.at("NEW-MOVE-REASON-DSC", ict));
            if (!Mem.eq(aData.at("CAR-NO", ict), aData.at("CAR-NO", nict))) endOfRange(wict);
            if (Mem.eq(aData.at("CAR-NO", ict), aData.at("CAR-NO", nict))) {
                bData.at("END-DATE", wict).set(aData.at("DATE-UPD-REASON", nict));
                bData.at("END-TIME", wict).set(aData.at("TIME-UPD-REASON", nict));
            }
            w.set("X", w.num("WICT").subtract(BigDecimal.ONE));
            int x = i("X");
            bData.at("START-DATE", wict).set(bData.at("END-DATE", x));
            bData.at("START-TIME", wict).set(bData.at("END-TIME", x));
            bData.at("DATE-UPD-REASON", wict).set(aData.at("DATE-UPD-REASON", ict));
            bData.at("TIME-UPD-REASON", wict).set(aData.at("TIME-UPD-REASON", ict));
        }
        // the first change of a car: the period before it (from the start of the range), then the one after it
        boolean firstOfCar = Mem.compare(w.at("PICT"), BigDecimal.ZERO) > 0 && !Mem.eq(aData.at("CAR-NO", ict), aData.at("CAR-NO", pict));
        if (firstOfCar) {
            bData.at("REASON-CD", wict).set(aData.at("MOVE-REASON-CD-PRV", ict));
            bData.at("REASON", wict).set(aData.at("PRV-MOVE-REASON-DSC", ict));
            bData.at("END-DATE", wict).set(aData.at("DATE-UPD-REASON", ict));
            bData.at("END-TIME", wict).set(aData.at("TIME-UPD-REASON", ict));
            bData.at("START-DATE", wict).set(aCrit.at("START-DATE"));
            bData.set("DATE-UPD-REASON", " ", wict);
            bData.set("TIME-UPD-REASON", " ", wict);
            if (!Mem.eq(aData.at("YRD-SUB-LOC-PREV", ict), " ")) bData.at("YRD-SUB-LOC", wict).set(aData.at("YRD-SUB-LOC-PREV", ict));
            startOfRangeTime(wict);
            periodAfterFirstChange(ict, nict);
        }
        if (Mem.compare(w.at("PICT"), BigDecimal.ZERO) == 0) {
            bData.at("REASON-CD", wict).set(aData.at("MOVE-REASON-CD-PRV", ict));
            bData.at("REASON", wict).set(aData.at("PRV-MOVE-REASON-DSC", ict));
            bData.at("START-DATE", wict).set(aCrit.at("START-DATE"));
            bData.set("DATE-UPD-REASON", " ", wict);
            bData.set("TIME-UPD-REASON", " ", wict);
            startOfRangeTime(wict);
            periodAfterFirstChange(ict, nict);
        }
    }

    /** VHYT32IS-REASON-3's second row for a car's first change: the new reason, from the change on */
    private void periodAfterFirstChange(int ict, int nict) {
        inc(w, "WICT");
        int wict = i("WICT");
        bData.at("YRD-SUB-LOC", wict).set(aData.at("YRD-SUB-LOC", ict));
        bData.at("CAR-NO", wict).set(aData.at("CAR-NO", ict));
        bData.at("DATE-UPD-REASON", wict).set(aData.at("DATE-UPD-REASON", ict));
        bData.at("TIME-UPD-REASON", wict).set(aData.at("TIME-UPD-REASON", ict));
        bData.at("REASON-CD", wict).set(aData.at("MOVE-REASON-CD-NEW", ict));
        bData.at("REASON", wict).set(aData.at("NEW-MOVE-REASON-DSC", ict));
        bData.at("START-DATE", wict).set(aData.at("DATE-UPD-REASON", ict));
        bData.at("START-TIME", wict).set(aData.at("TIME-UPD-REASON", ict));
        endAtNextChange(ict, nict, wict);
        inc(w, "NUMCT");
    }

    /** VHYT32IS-REASON-4: from out of service back to service */
    private void reason4() {
        int ict = i("ICT"), pict = i("PICT"), wict = i("WICT");
        bData.at("END-DATE", wict).set(aData.at("DATE-UPD-REASON", ict));
        bData.at("END-TIME", wict).set(aData.at("TIME-UPD-REASON", ict));
        if (Mem.compare(w.at("PICT"), BigDecimal.ZERO) != 0) {
            if (!Mem.eq(aData.at("CAR-NO", ict), aData.at("CAR-NO", pict))) {
                bData.at("REASON-CD", wict).set(aData.at("MOVE-REASON-CD-PRV", ict));
                bData.at("REASON", wict).set(aData.at("PRV-MOVE-REASON-DSC", ict));
                bData.at("START-DATE", wict).set(aCrit.at("START-DATE"));
                bData.set("START-TIME", "00.00.01", wict);
                bData.at("DATE-UPD-REASON", wict).set(aData.at("DATE-UPD-REASON", ict));
                bData.at("TIME-UPD-REASON", wict).set(aData.at("TIME-UPD-REASON", ict));
            }
            if (Mem.eq(aData.at("CAR-NO", ict), aData.at("CAR-NO", pict))) {
                bData.at("START-DATE", wict).set(aData.at("DATE-UPD-REASON", ict));
                bData.at("START-TIME", wict).set(aData.at("TIME-UPD-REASON", ict));
                bData.at("REASON-CD", wict).set(aData.at("MOVE-REASON-CD-NEW", ict));
                bData.at("REASON", wict).set(aData.at("NEW-MOVE-REASON-DSC", ict));
                bData.at("DATE-UPD-REASON", wict).set(aData.at("DATE-UPD-REASON", ict));
                bData.at("TIME-UPD-REASON", wict).set(aData.at("TIME-UPD-REASON", ict));
            }
        } else {
            bData.at("REASON-CD", wict).set(aData.at("MOVE-REASON-CD-PRV", ict));
            bData.at("REASON", wict).set(aData.at("PRV-MOVE-REASON-DSC", ict));
            bData.at("DATE-UPD-REASON", wict).set(aData.at("DATE-UPD-REASON", ict));
            bData.at("TIME-UPD-REASON", wict).set(aData.at("TIME-UPD-REASON", ict));
            bData.at("START-DATE", wict).set(aCrit.at("START-DATE"));
            bData.set("DATE-UPD-REASON", " ", wict);
            bData.set("TIME-UPD-REASON", " ", wict);
            bData.set("START-TIME", "00.00.01", wict);
        }
    }

    /** VHYT32IS-DB-CALC: VHYT32B times the periods; true when its CALCULATE-DATA trigger is set (the call went through) */
    private boolean timePeriods() {
        bCrit.at("RECCOUNT").set(w.at("WICT"));
        call("VHYT32B", bCrit, bData);
        return wentThrough();
    }

    /** VHYT32IS-REFORMAT: the detail rows and the totals by car and for the report */
    private void reformat() {
        for (String f : List.of("CAR-TOT-DAYS", "CAR-TOT-HRS", "CAR-TOT-MIN", "RPT-TOT-DAYS", "RPT-TOT-HRS", "RPT-TOT-MIN")) work.set(f, 0);
        w.set("CARCT", 0);
        work.set("HOLDCAR", "    ");
        w.set("ICT", 1);
        w.set("NICT", 2);
        dates.set("VAGen_FUNCTION", "MDY");
        while (Mem.compare(w.at("ICT"), bCrit.at("RECCOUNT")) <= 0) {
            int ict = i("ICT"), nict = i("NICT");
            work.set("DAYS", 0);
            work.set("HOURS", 0);
            work.set("MINS", 0);
            if (!Mem.eq(work.at("HOLDCAR"), bData.at("CAR-NO", ict))) {
                arr.at("CAR-NO", ict).set(bData.at("CAR-NO", ict));
                work.at("HOLDCAR").set(bData.at("CAR-NO", ict));
            } else {
                arr.set("CAR-NO", "    ", ict);
            }
            arr.at("YRD-SUB-LOC", ict).set(bData.at("YRD-SUB-LOC", ict));
            dates.at("DATE-YYYY-MM-DD").set(bData.at("DATE-UPD-REASON", ict));
            convertDate();
            arr.at("DATE-UPD-REASON", ict).set(dates.at("DATE-MM-DD-YYYY"));
            arr.at("TIME-UPD-REASON", ict).set(bData.at("TIME-UPD-REASON", ict));
            arr.set("TIME-IN-SS", "   ", ict);
            arr.at("REASON-CD", ict).set(bData.at("REASON-CD", ict));
            arr.at("REASON", ict).set(bData.at("REASON", ict));
            if (Mem.compare(bData.at("TS-MO", ict), BigDecimal.ONE) > 0) {
                arr.set("EDAYS-IN", bData.num("TS-DD", ict).add(bData.num("TS-MO", ict).multiply(BigDecimal.valueOf(30))), ict);
            } else {
                arr.at("EDAYS-IN", ict).set(bData.at("TS-DD", ict));
            }
            arr.at("EHRS-IN", ict).set(bData.at("TS-HH", ict));
            arr.at("EMINS-IN", ict).set(bData.at("TS-MM", ict));
            arr.set("ECOLON1", " : ", ict);
            add(work, "CAR-TOT-DAYS", arr.num("EDAYS-IN", ict));
            add(work, "CAR-TOT-HRS", arr.num("EHRS-IN", ict));
            add(work, "CAR-TOT-MIN", arr.num("EMINS-IN", ict));
            add(work, "RPT-TOT-DAYS", arr.num("EDAYS-IN", ict));
            add(work, "RPT-TOT-HRS", arr.num("EHRS-IN", ict));
            add(work, "RPT-TOT-MIN", arr.num("EMINS-IN", ict));
            if (Mem.compare(arr.at("EDAYS-IN", ict), BigDecimal.ZERO) == 0 && Mem.compare(arr.at("EHRS-IN", ict), BigDecimal.ZERO) == 0
                    && Mem.compare(arr.at("EMINS-IN", ict), BigDecimal.ZERO) == 0) {
                arr.set("DAYS-OOS", "  ", ict);
                arr.set("EDAYS-IN-CHAR", "  ", ict);
                arr.set("TIME-OOS", "       ", ict);
            }
            if (!Mem.eq(bData.at("CAR-NO", nict), bData.at("CAR-NO", ict))) {
                splitMinutes("CAR-TOT-DAYS", "CAR-TOT-HRS", "CAR-TOT-MIN");
                arr.at("GTDAYS", ict).set(work.at("DAYS"));
                arr.at("GTHOURS", ict).set(work.at("HOURS"));
                arr.at("GTMINS", ict).set(work.at("MINS"));
                arr.set("GTCOLON1", " : ", ict);
                work.set("CAR-TOT-DAYS", 0);
                work.set("CAR-TOT-HRS", 0);
                work.set("CAR-TOT-MIN", 0);
            } else {
                arr.set("CAR-TOTAL-DAYS", " ", ict);
                arr.set("CAR-TOTAL-HRS-MINS", " ", ict);
            }
            inc(w, "ICT");
            inc(w, "NICT");
        }
        splitMinutes("RPT-TOT-DAYS", "RPT-TOT-HRS", "RPT-TOT-MIN");
        work.at("DISPLAY-TOT-DAYS").set(work.at("DAYS"));
        work.at("RPT-TOT-HH").set(work.at("HOURS"));
        work.at("RPT-TOT-MM").set(work.at("MINS"));
        work.set("RPT-TOT-COLON", " : ");
    }

    private static void add(Mem m, String field, BigDecimal v) {
        m.set(field, m.num(field).add(v));
    }

    /** days, hours and minutes into TOTAL-ELAP-MINS, then back into whole DAYS, HOURS and MINS */
    private void splitMinutes(String days, String hours, String mins) {
        work.set("TOTAL-ELAP-MINS", work.num(days).multiply(BigDecimal.valueOf(1440)).add(work.num(hours).multiply(BigDecimal.valueOf(60))).add(work.num(mins)));
        BigDecimal total = work.num("TOTAL-ELAP-MINS");
        work.set("DAYS", Mem.div(total, BigDecimal.valueOf(1440)));
        work.set("HOURS", Mem.div(total.subtract(work.num("DAYS").multiply(BigDecimal.valueOf(1440))), BigDecimal.valueOf(60)));
        work.set("MINS", total.subtract(work.num("DAYS").multiply(BigDecimal.valueOf(1440)).add(work.num("HOURS").multiply(BigDecimal.valueOf(60)))));
    }

    // ---- the summary -----------------------------------------------------------------------------------------------------

    /** VHYT32IS-GET-REASO: the totals by reason (VHYT32C), sorted by VHYT32D (SORTSUM), with a report totals row */
    private void getReasons() {
        aData.clear();
        call("VHYT32C", cCrit, cData);
        if (wentThrough()) {
            long urc = programs.urc();
            if (urc == 0 || urc == 4) w.set("REASON-CT", programs.rowCount());
        }
        w.set("ICT", 1);
        while (Mem.compare(w.at("ICT"), w.at("WICT")) <= 0) {
            int ict = i("ICT");
            w.set("NICT", 1);
            while (Mem.compare(w.at("NICT"), w.at("REASON-CT")) <= 0) {
                int nict = i("NICT");
                if (Mem.eq(arr.at("REASON-CD", ict), cData.at("MOVE-REASON-CD", nict))) {
                    cData.set("VAGen_COUNT", cData.num("VAGen_COUNT", nict).add(BigDecimal.ONE), nict);
                    if (!Mem.eq(arr.at("DAYS-OOS", ict), "  ")) {
                        cData.set("TOTAL-DAYS", cData.num("TOTAL-DAYS", nict).add(arr.num("EDAYS-IN", ict)), nict);
                    }
                    if (!Mem.eq(arr.at("TIME-OOS", ict), " ")) {
                        cData.set("TOTAL-HOURS", cData.num("TOTAL-HOURS", nict).add(arr.num("EHRS-IN", ict)), nict);
                        cData.set("TOTAL-MINUTES", cData.num("TOTAL-MINUTES", nict).add(arr.num("EMINS-IN", ict)), nict);
                    }
                }
                inc(w, "NICT");
            }
            inc(w, "ICT");
        }
        w.set("ICT", 1);
        w.set("NICT", 1);
        while (Mem.compare(w.at("NICT"), w.at("REASON-CT")) <= 0) {
            int nict = i("NICT");
            if (Mem.compare(cData.at("VAGen_COUNT", nict), BigDecimal.ZERO) > 0) {
                int ict = i("ICT");
                sum.at("MOVE-REASON-CD", ict).set(cData.at("MOVE-REASON-CD", nict));
                sum.at("MOVE-REASON-DESC", ict).set(cData.at("MOVE-REASON-DSC", nict));
                sum.at("VAGen_COUNT", ict).set(cData.at("VAGen_COUNT", nict));
                sum.set("TOTAL-HOURS", cData.num("TOTAL-DAYS", nict).multiply(BigDecimal.valueOf(24)).add(cData.num("TOTAL-HOURS", nict)), ict);
                if (Mem.compare(cData.at("TOTAL-MINUTES", nict), BigDecimal.valueOf(30)) > 0) {
                    sum.set("TOTAL-HOURS", sum.num("TOTAL-HOURS", ict).add(BigDecimal.ONE), ict);
                }
                sum.set("AVG-HOURS", Mem.div(sum.num("TOTAL-HOURS", ict), sum.num("VAGen_COUNT", ict)), ict);
                inc(w, "ICT");
            }
            inc(w, "NICT");
        }
        w.set("ICT", w.num("ICT").subtract(BigDecimal.ONE));
        dCrit.at("NUM-OF-ROWS").set(w.at("ICT"));
        // VHYT32IS-SORTSUM
        dCrit.set("MARIS-SUBSYS", "VEHICLE");
        dCrit.set("USER-GRP", "TEST");
        dCrit.set("GUI-NAME", "VHYT32");
        dData.clear();
        call("VHYT32D", sum, dCrit, dData);
        if (wentThrough()) {
            long urc = programs.urc();
            if (urc == 0 || urc == 4) w.set("SORTCT", programs.rowCount());
        }
        w.set("NICT", 1);
        while (Mem.compare(w.at("NICT"), dCrit.at("NUM-OF-ROWS")) <= 0) {
            int nict = i("NICT");
            w.set("TOTAL-REASON-COUNT", w.num("TOTAL-REASON-COUNT").add(dData.num("VAGen_COUNT", nict)));
            w.set("TOTAL-REASON-HOURS", w.num("TOTAL-REASON-HOURS").add(dData.num("TOTAL-HOURS", nict)));
            inc(w, "NICT");
        }
        w.set("ICT", w.num("SORTCT").add(BigDecimal.ONE));
        int ict = i("ICT");
        dData.set("MOVE-REASON-CD", " ", ict);
        dData.set("MOVE-REASON-DESC", "                REPORT TOTALS: ", ict);
        dData.at("VAGen_COUNT", ict).set(w.at("TOTAL-REASON-COUNT"));
        dData.at("TOTAL-HOURS", ict).set(w.at("TOTAL-REASON-HOURS"));
        if (Mem.compare(dData.at("VAGen_COUNT", ict), BigDecimal.ZERO) > 0) {
            dData.set("AVG-HOURS", Mem.div(dData.num("TOTAL-HOURS", ict), dData.num("VAGen_COUNT", ict)).add(new BigDecimal("0.5")), ict);
        } else {
            dData.set("AVG-HOURS", 0, ict);
        }
    }

    // ---- calls and results -------------------------------------------------------------------------------------------

    private void call(String program, Mem... records) {
        Rec[] recs = new Rec[records.length];
        Object[] before = new Object[records.length];
        for (int k = 0; k < records.length; k++) {
            recs[k] = new Rec(records[k].name);
            for (Map.Entry<String, Object> e : records[k].values().entrySet()) recs[k].set(e.getKey(), e.getValue());
            before[k] = recs[k].values();
        }
        programs.call(program, recs);
        for (int k = 0; k < recs.length; k++) if (recs[k].values() != before[k]) records[k].load(recs[k].values());
    }

    public String heading() { return w.text("HEADING"); }

    public String shop() { return w.text("SHOP"); }

    public String from() { return pass.text("START-DATE"); }

    public String to() { return pass.text("END-DATE"); }

    public String runTime() { return w.text("HEADING-TIME"); }

    /** whether VHYT32A found reason changes (otherwise REFORMAT never ran and there are no totals) */
    public boolean timed() { return w.n("NUMCT") > 0; }

    public String totalDays() { return work.text("DAYS").strip(); }

    public String totalTime() { return work.text("DISPLAY-TOT-HRS-MINS").strip(); }

    /** the detail table: VHYT32IW-ARRAY rows 1..WICT */
    public YardLocationRules.Table detail() { return YardLocationRules.table(DETAIL_HEADINGS, arr, DETAIL_COLUMNS, w.n("WICT")); }

    /** the summary table: VHYT32D_DATA rows 1..ICT */
    public YardLocationRules.Table summary() { return YardLocationRules.table(SUMMARY_HEADINGS, dData, SUMMARY_COLUMNS, w.n("ICT")); }
}
