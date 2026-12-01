package com.bart.maris.rules.vehiclequeries;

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
 * Daily vehicle status (old VHDVS1I with its Next pages VHDVS2I and VHDVS3I). Translated from the statement groups the
 * window runs when it opens (VHDVS1IS-CLEAR, -LOAD, -CONVERT, -HOME-YRD, -GET-DATA) or when Retrieve Data is clicked for
 * another day (VHDVS1IS-CLEAR, VHDVSCLICK, -CONVERT, -GET-DATA), each GET-DATA followed by the counting groups
 * (VHDVS1IS-CALCULATE, -CAL-FAIL, -CAL-RET, -OOS, -AT-0400, -AVAIL), and VHDVS3I's VHDVS3IS-MOVE. The date arithmetic is
 * MRSCommonCode's XDATECON-LOAD-TBL / -GREG2JUL / -JUL2GREG and XXDATES-CONVERT.
 *
 * <p>The counting is one rule per table: a program row of a yard (CY, DY, HY, RY) and a car type adds its count into the
 * table's column for that yard and car letter (A2 A, B2 B, C1/C2 C, D1 D, E1 E, L1 L, M1 M, K1/K2 CB). The old code
 * wrote that out yard by yard and letter by letter, and a few of its lines do something else; they are kept, each one
 * marked "old code:" where it is applied:
 *
 * <ul>
 *   <li>VHDVS1IS-HOME-YRD: Hayward K cars required for service go into HY-E;</li>
 *   <li>VHDVS1IS-CALCULATE: the operating fleet total adds only the A to E cars;</li>
 *   <li>VHDVS1IS-CAL-FAIL: a Concord L car's warranty failures replace CY-D's (CY-D[1] = CY-L[1] + count); Hayward M cars
 *       go into HY-E; the fleet total counts the K cars twice and not the M cars;</li>
 *   <li>VHDVS1IS-OOS: A and B also take types A1 and B1; a Daly City K car's awaiting-parts count replaces DY-E's
 *       (DY-E[2] = DY-K[2] + count);</li>
 *   <li>VHDVS1IS-CLEAR labels VHDVS2I's third return row "Modicications" (VHDVS1IS-LOAD: "Modifications").</li>
 * </ul>
 *
 * <p>The records are kept as the old screen kept them ({@link Mem}): counts are NUM fields (unsigned, high-order digits
 * dropped) and the date arithmetic runs on overlaid NUM and text fields.
 */
public final class DailyStatusRules {
    static final String VQ = "MRSVehicleQueries.", CC = "MRSCommonCode.";
    static final List<String> YARDS = List.of("CY", "DY", "HY", "RY");
    static final List<String> LETTERS = List.of("A", "B", "C", "D", "E", "L", "M", "K");

    private final Programs programs;
    private final Clock clock;
    final Mem v1 = vq("VHDVS1IW_VALUES"), fail = vq("VHDVS1I_FAIL"), crit01 = vq("VHDVS01_CRIT"), trig = vq("VHDVS1IW-TRIGGERS"),
            data01 = vq("VHDVS01_DATA"), data02 = vq("VHDVS02_DATA"), avail = vq("VHDVS2IW_AVAIL"), v3 = vq("VHDVS3IW_VALUES"),
            fleet = vq("VHDVS3I_FLEET"), ops = vq("VHDVS3IW_OPSFLEET"), crit03 = vq("VHDVS03_CRIT"), data03 = vq("VHDVS03_DATA"),
            ret = vq("VHDVS2I_RETURN"), v2 = vq("VHDVS2IW_VALUES"), dt = vq("VHDVS2IW-DATETIME"), data11 = vq("VHDVS11_DATA"),
            ops2 = vq("VHDVS3IW_OPSFLEET2"), w1 = QueriesLayouts.record(CC + "XDATECON-W1"),
            w1x = QueriesLayouts.record(CC + "XDATECON-W1_Level77Items"), w2 = QueriesLayouts.record(CC + "XDATECON-W2"),
            dates = QueriesLayouts.record(CC + "XXDATEW");

    public DailyStatusRules(Backend backend, Clock clock) {
        this.programs = new Programs(backend);
        this.clock = clock;
    }

    private static Mem vq(String name) {
        return QueriesLayouts.record(VQ + name);
    }

    /** the window opens: CLEAR, LOAD (today; its date is the report date), CONVERT, HOME-YRD, GET-DATA and the counting */
    public void open() {
        clear("Modicications");
        load();
        reportDate();
        convert();
        homeYard();
        getData();
    }

    /** Retrieve Data for a day typed as MM-dd-yyyy: CLEAR, VHDVSCLICK, CONVERT, GET-DATA and the counting */
    public void retrieve(String mdy) {
        setWhole(dt, "currentDate", mdy);
        reportDate();
        clear("Modicications");
        trig.set("CLICKED-CLEAR", "Y");                                     // VHDVSCLICK
        convert();
        getData();
    }

    /** VHDVS1I's connection VHDVS2IW-DATETIME.CURRENT-DATE -> VHDVS01_CRIT.REPORT-DATE: the shown date is the report date */
    private void reportDate() {
        setWhole(crit01, "reportDate", dt.allValues().get("currentDate"));
    }

    /** a field set through the record's values (the window passes it on whole: every field comes back as it reads) */
    private static void setWhole(Mem m, String json, Object v) {
        Map<String, Object> all = m.allValues();
        all.put(json, v);
        m.load(all);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    // ---- CLEAR, LOAD -------------------------------------------------------------------------------------------------

    private void clear(String modifications) {
        for (Mem m : List.of(v1, fail, data01, data02, avail, ret, fleet)) m.clear();
        labels(modifications);
    }

    /** the rows' labels, as VHDVS1IS-CLEAR and VHDVS1IS-LOAD set them (they differ only in one spelling) */
    private void labels(String modifications) {
        v1.set("VAGen_DESC", "Previous", 1);
        String[] failRows = {"Warranty Failures", "Main Failures", "Yard Failures", "Shopped PM", "Modification", "Misc Action", "Total Removed"};
        for (int r = 1; r <= failRows.length; r++) fail.set("VAGen_DESC", failRows[r - 1], r);
        String[] v2Rows = {"Fleet Removals", "Fleet Returns", "Prod Gain/Loss"};
        for (int r = 1; r <= v2Rows.length; r++) v2.set("VAGen_DESC", v2Rows[r - 1], r);
        String[] retRows = {"Repairs", "PM", modifications, "Misc Action", "Warranty Reps", "Total Returned"};
        for (int r = 1; r <= retRows.length; r++) ret.set("VAGen_DESC", retRows[r - 1], r);
        ops.set("VAGen_DESC", "Fleet");
        String[] v3Rows = {"Req for Service", "Avail @ 0400", "Difference"};
        for (int r = 1; r <= v3Rows.length; r++) v3.set("VAGen_DESC", v3Rows[r - 1], r);
        String[] fleetRows = {"Engr Hold", "Parts", "Cars in PM", "Unschd Maint", "Modification", "Warnty Fail", "Tot Not Avail"};
        for (int r = 1; r <= fleetRows.length; r++) fleet.set("VAGen_DESC", fleetRows[r - 1], r);
    }

    /** VHDVS1IS-LOAD: today, valid as of 04:00 */
    private void load() {
        dt.set("CURRENT-DATE", Egl.formattedDate(now()));
        dt.set("CURRENT-TIME", "04:00");
        labels("Modifications");
    }

    // ---- CONVERT: the report's dates ---------------------------------------------------------------------------------

    /** VHDVS1IS-CONVERT: the day before the report date (VHDVS01_CRIT's dates), and VHDVS11's in service date */
    private void convert() {
        w2.set("WS-GREG-IN-FLAG", "R");
        w2.at("WS-RPT-GREG-IN").set(crit01.at("REPORT-DATE"));
        loadMonthTable();
        gregorianToJulian();
        w2.at("WS-JUL-IN").set(w1.at("WS-DATES-CYDDD"));
        julianToGregorian();
        crit01.at("DATE-INSRV-REV2-MDY").set(w1.at("WS-DATES-MDCY"));
        if (Mem.compare(w1.at("WS-DATES-CYDDD-DDD"), BigDecimal.ONE) == 0) {
            w1.set("WS-DATES-CYDDD-CY", w1.num("WS-DATES-CYDDD-CY").subtract(BigDecimal.ONE));
            w1.set("WS-DATES-CYDDD-DDD", 31);
        } else {
            w1.set("WS-DATES-CYDDD", w1.num("WS-DATES-CYDDD").subtract(BigDecimal.ONE));
        }
        w2.at("WS-JUL-IN").set(w1.at("WS-DATES-CYDDD"));
        julianToGregorian();
        crit01.at("DATE-INSRV-REV-MDY").set(w1.at("WS-DATES-MDCY"));
        ymd(crit01.at("DATE-INSRV-REV2-MDY"));
        crit01.at("DATE-INSRV-REPORT").set(dates.at("DATE-YYYY-MM-DD"));
        if (Mem.eq(crit01.at("REPORT-DATE"), "01-01-2000")) crit01.set("DATE-INSRV-REV-MDY", "12-31-1999");
        ymd(crit01.at("DATE-INSRV-REV-MDY"));
        crit01.at("DATE-INSRV-REV").set(dates.at("DATE-YYYY-MM-DD"));
        data11.clear();
        if (!Mem.eq(dt.at("CURRENT-DATE"), " ")) {
            data11.at("REPORT-DATE").set(dt.at("CURRENT-DATE"));
            ymd(data11.at("REPORT-DATE"));
            data11.at("REPORT-DATE").set(dates.at("DATE-YYYY-MM-DD"));
        } else {
            data11.set("REPORT-DATE", " ");
        }
        call("VHDVS11", data11);
        crit01.at("DATE-INSRV-REV").set(data11.at("FROM-DATE"));
        dates.set("VAGen_FUNCTION", "MDY");
        dates.at("DATE-YYYY-MM-DD").set(crit01.at("DATE-INSRV-REV"));
        Dates.convert(dates);
        crit01.at("DATE-INSRV-REV-MDY").set(dates.at("DATE-MM-DD-YYYY"));
    }

    /** XXDATES-CONVERT "YMD" of an MM-DD-YYYY date */
    private void ymd(Mem.Ref mdy) {
        dates.set("VAGen_FUNCTION", "YMD");
        dates.at("DATE-MM-DD-YYYY").set(mdy);
        Dates.convert(dates);
    }

    /** XDATECON-LOAD-TBL: month, days, days before it, name */
    private void loadMonthTable() {
        String[] months = {"JAN31000  JANUARY", "FEB28031 FEBRUARY", "MAR31059    MARCH", "APR30090    APRIL", "MAY31120      MAY",
                "JUN30151     JUNE", "JUL31181     JULY", "AUG31212   AUGUST", "SEP30243SEPTEMBER", "OCT31273  OCTOBER", "NOV30304 NOVEMBER",
                "DEC31334 DECEMBER"};
        for (int m = 1; m <= 12; m++) w2.set("WS-MO-TBL", months[m - 1], m);
    }

    /** XDATECON-GREG2JUL: the report date (flag R, MM-DD-CCYY) as CCYYDDD, a leap day added after February */
    private void gregorianToJulian() {
        w1.clear();
        if (Mem.eq(w2.at("WS-GREG-IN-FLAG"), "D")) {
            for (String p : List.of("CC", "YR", "MO", "DY")) w1.at("WS-DATES-CYMD-" + p).set(w2.at("WS-DB2-GREG-IN-" + p));
        } else if (Mem.eq(w2.at("WS-GREG-IN-FLAG"), "R")) {
            for (String p : List.of("CC", "YR", "MO", "DY")) w1.at("WS-DATES-CYMD-" + p).set(w2.at("WS-RPT-GREG-IN-" + p));
        } else if (Mem.eq(w2.at("WS-GREG-IN-FLAG"), "G") || Mem.eq(w2.at("WS-GREG-IN-FLAG"), " ")) {
            w1.at("WS-DATES-CYMD").set(w2.at("WS-GREG-IN"));
        }
        w1.at("WS-DATES-CYDDD-CC").set(w1.at("WS-DATES-CYMD-CC"));
        w1.at("WS-DATES-CYDDD-YR").set(w1.at("WS-DATES-CYMD-YR"));
        w1.at("WS-DATES-CYDDD-DDD").set(w2.at("WS-MO-TBL-JUL-DY", (int) w1.n("WS-DATES-CYMD-MO")));
        w1.set("WS-DATES-CYDDD-DDD", w1.num("WS-DATES-CYDDD-DDD").add(w1.num("WS-DATES-CYMD-DY")));
        w1.at("WS-DATES-DAYS-1").set(w1.at("WS-DATES-CYDDD-CY"));
        w1.set("WS-DATES-DAYS-2", Mem.div(w1.num("WS-DATES-DAYS-1"), BigDecimal.valueOf(4)));
        if (Mem.compare(w1.at("WS-DATES-DAYS-3"), BigDecimal.ZERO) == 0 && Mem.compare(w1.at("WS-DATES-CYMD-MO"), BigDecimal.valueOf(2)) > 0) {
            w1.set("WS-DATES-CYDDD-DDD", w1.num("WS-DATES-CYDDD-DDD").add(BigDecimal.ONE));
        }
    }

    /** XDATECON-JUL2GREG: WS-JUL-IN (CCYYDDD) as MM-DD-CCYY in WS-DATES-MDCY */
    private void julianToGregorian() {
        w1.clear();
        w1.at("WS-DATES-CYDDD").set(w2.at("WS-JUL-IN"));
        w1.at("WS-DATES-CYMD-CC").set(w1.at("WS-DATES-CYDDD-CC"));
        w1.at("WS-DATES-CYMD-YR").set(w1.at("WS-DATES-CYDDD-YR"));
        w1.at("WS-DATES-DAYS-1").set(w1.at("WS-DATES-CYDDD-DDD"));
        w1.set("WS-DATES-DAYS-2", Mem.div(w1.num("WS-DATES-CYDDD-CY"), BigDecimal.valueOf(4)));
        if (Mem.compare(w1.at("WS-DATES-DAYS-3"), BigDecimal.ZERO) == 0 && Mem.compare(w1.at("WS-DATES-CYDDD-DDD"), BigDecimal.valueOf(59)) > 0) {
            w1.set("WS-DATES-CYDDD-DDD", w1.num("WS-DATES-CYDDD-DDD").subtract(BigDecimal.ONE));
        }
        w1x.set("WS-DATES-SUB-1", 13);
        w1x.set("WS-DATES-MO-SEARCH", "N");
        int steps = 0;
        while (!Mem.eq(w1x.at("WS-DATES-MO-SEARCH"), "Y")) {
            if (++steps > 100_000) throw new IllegalStateException("the screen logic did not finish (loop)");
            w1x.set("WS-DATES-SUB-1", w1x.num("WS-DATES-SUB-1").subtract(BigDecimal.ONE));
            if (Mem.compare(w1.at("WS-DATES-CYDDD-DDD"), w2.at("WS-MO-TBL-JUL-DY", (int) w1x.n("WS-DATES-SUB-1"))) > 0) w1x.set("WS-DATES-MO-SEARCH", "Y");
        }
        w1.at("WS-DATES-CYMD-MO").set(w1x.at("WS-DATES-SUB-1"));
        w1.set("WS-DATES-CYMD-DY", w1.num("WS-DATES-CYDDD-DDD").subtract(w2.num("WS-MO-TBL-JUL-DY", (int) w1x.n("WS-DATES-SUB-1"))));
        if (Mem.compare(w1.at("WS-DATES-DAYS-3"), BigDecimal.ZERO) == 0 && Mem.compare(w1.at("WS-DATES-CYMD-MO"), BigDecimal.valueOf(2)) == 0
                && Mem.compare(w1.at("WS-DATES-DAYS-1"), BigDecimal.valueOf(60)) == 0) {
            w1.set("WS-DATES-CYMD-DY", w1.num("WS-DATES-CYMD-DY").add(BigDecimal.ONE));
        }
        for (String p : List.of("CC", "YR", "MO", "DY")) w1.at("WS-DATES-MDCY-" + p).set(w1.at("WS-DATES-CYMD-" + p));
        w1.set("WS-DATES-DASH1-MDCY", "-");
        w1.set("WS-DATES-DASH2-MDCY", "-");
    }

    // ---- the programs ------------------------------------------------------------------------------------------------

    private boolean wentThrough() {
        return Egl.eq(programs.errorCode, Programs.OK) || Egl.blank(programs.errorCode);
    }

    /** VHDVS1IS-HOME-YRD: the cars required for service by yard and type (VHDVS03), row 1 of VHDVS3I's first table */
    private void homeYard() {
        data03.clear();
        call("VHDVS03", crit03, data03);
        if (wentThrough()) {
            long urc = programs.urc();
            if (urc == 0 || urc == 4) {
                trig.set("GOT-DATA", "Y");
                trig.set("HOME-YRD-CNT", programs.rowCount());
            } else {
                programs.xd.set("urowcnt", 0);
            }
        }
        v3.clear();
        String[] v3Rows = {"Req for Service", "Avail @ 0400", "Difference"};
        for (int r = 1; r <= v3Rows.length; r++) v3.set("VAGen_DESC", v3Rows[r - 1], r);
        forEachRow(trig.at("HOME-YRD-CNT"), i -> {
            String[] yl = match(data03, i, false);
            if (yl == null) return;
            String yard = yl[0], letter = yl[1];
            String field = yard.equals("HY") && letter.equals("K") ? "HY-E" : yard + "-" + letter;      // old code: HY K into HY-E
            add(v3, field, 1, data03.num("CNT-CARS-REQD", i));
        });
        fleetTotals(v3, 1, List.of("A", "B", "C", "L", "M", "D", "E", "K"));
    }

    /** VHDVS1IS-GET-DATA: the day's counts (VHDVS01: by yard and type, today and the day before) */
    private void getData() {
        data01.clear();
        data02.clear();
        call("VHDVS01", crit01, data01, data02);
        if (wentThrough()) {
            long urc = programs.urc();
            if (urc == 0 || urc == 4) {
                trig.set("GOT-DATA", "Y");
                trig.set("UROWCNT", programs.rowCount());
            } else {
                programs.xd.set("urowcnt", 0);
            }
        }
        calculate();
        calFail();
        calReturn();
        outOfService();
        at0400();
        availability();
    }

    // ---- the counting ----------------------------------------------------------------------------------------------

    /** the yard and car letter of a program row, or null; {@code oos}: VHDVS1IS-OOS's types (A and B take A1 and B1 too) */
    private static String[] match(Mem data, int i, boolean oos) {
        String yard = null;
        for (String y : YARDS) if (Mem.eq(data.at("YRD", i), y)) yard = y;
        if (yard == null) return null;
        Mem.Ref type = data.at("CAR-TYPE", i);
        for (String l : LETTERS) {
            for (String t : types(l, oos)) if (Mem.eq(type, t)) return new String[]{yard, l};
        }
        return null;
    }

    private static List<String> types(String letter, boolean oos) {
        return switch (letter) {
            case "A" -> oos ? List.of("A1", "A2") : List.of("A2");
            case "B" -> oos ? List.of("B1", "B2") : List.of("B2");
            case "C" -> List.of("C1", "C2");
            case "K" -> List.of("K1", "K2");
            default -> List.of(letter + "1");
        };
    }

    /** the old loops over a program's rows: VAGen_COUNT from 1 while it is not past the count */
    private void forEachRow(Mem.Ref count, java.util.function.IntConsumer body) {
        trig.set("VAGen_COUNT", 1);
        int steps = 0;
        while (Mem.compare(trig.at("VAGen_COUNT"), count) <= 0) {
            if (++steps > 100_000) throw new IllegalStateException("the screen logic did not finish (loop)");
            body.accept((int) trig.n("VAGen_COUNT"));
            trig.set("VAGen_COUNT", trig.num("VAGen_COUNT").add(BigDecimal.ONE));
        }
    }

    private static void add(Mem m, String field, int row, BigDecimal v) {
        m.set(field, m.num(field, row).add(v), row);
    }

    private static BigDecimal sum(Mem m, int row, String... fields) {
        BigDecimal s = BigDecimal.ZERO;
        for (String f : fields) s = s.add(m.num(f, row));
        return s;
    }

    /** FLEET-x = the four yards' x; FLEET-TOT = the FLEET-x of the letters listed (as the old line listed them) */
    private static void fleetTotals(Mem m, int row, List<String> totalOf) {
        for (String l : LETTERS) m.set("FLEET-" + l, sum(m, row, "CY-" + l, "DY-" + l, "HY-" + l, "RY-" + l), row);
        BigDecimal tot = BigDecimal.ZERO;
        for (String l : totalOf) tot = tot.add(m.num("FLEET-" + l, row));
        m.set("FLEET-TOT", tot, row);
    }

    /** VHDVS1IS-CALCULATE: available this morning (row 1 of VHDVS1I's first table) and the operating fleet */
    private void calculate() {
        trig.set("VAGen_INDEX", 1);
        forEachRow(trig.at("UROWCNT"), i -> {
            String[] yl = match(data01, i, false);
            if (yl != null) add(v1, yl[0] + "-" + yl[1], 1, data01.num("CNT-CARS-AVAIL-AM", i));
        });
        fleetTotals(v1, 1, LETTERS);
        for (String l : LETTERS) ops.set(l + "-CARS", 0);
        trig.set("VAGen_INDEX", 1);
        forEachRow(trig.at("UROWCNT"), i -> {
            String[] yl = match(data02, i, false);
            if (yl != null) add(ops, yl[1] + "-CARS", 1, data02.num("CNT-CARS-IN-FLEET", i));
        });
        ops.set("TOTAL", sum(ops, 1, "C-CARS", "B-CARS", "A-CARS", "D-CARS", "E-CARS"));            // old code: A to E only
    }

    /** VHDVS1IS-CAL-FAIL: cars removed from service, by reason (rows 1-6) and in all (row 7) */
    private void calFail() {
        String[] reasons = {"CNT-CARS-SHOP-WAR", "CNT-CARS-ML-FAIL", "CNT-CARS-YRD-FAIL", "CNT-CARS-SHOP-PM", "CNT-CARS-SHOP-MOD", "CNT-CARS-SHOP-MISC"};
        forEachRow(trig.at("UROWCNT"), i -> {
            String[] yl = match(data01, i, false);
            if (yl == null) return;
            String field = yl[0].equals("HY") && yl[1].equals("M") ? "HY-E" : yl[0] + "-" + yl[1];     // old code: HY M into HY-E
            for (int r = 1; r <= 6; r++) {
                if (r == 1 && yl[0].equals("CY") && yl[1].equals("L")) {
                    fail.set("CY-D", fail.num("CY-L", 1).add(data01.num(reasons[0], i)), 1);           // old code: CY-D[1] = CY-L[1] + count
                } else {
                    add(fail, field, r, data01.num(reasons[r - 1], i));
                }
            }
            fail.set(field, sumRows(fail, field, 6), 7);
        });
        trig.set("VAGen_INDEX", 1);
        for (int r = 1; r <= 7; r++) fleetTotals(fail, r, List.of("A", "B", "C", "D", "E", "L", "K", "K"));    // old code: K twice, no M
        trig.set("VAGen_INDEX", 8);
    }

    private static BigDecimal sumRows(Mem m, String field, int rows) {
        BigDecimal s = BigDecimal.ZERO;
        for (int r = 1; r <= rows; r++) s = s.add(m.num(field, r));
        return s;
    }

    /** VHDVS1IS-CAL-RET: cars returned to service by reason (rows 1-5) and in all (row 6); VHDVS2I's removals and returns */
    private void calReturn() {
        String[] reasons = {"CNT-CARS-REPR-UM", "CNT-CARS-REPR-PM", "CNT-CARS-REPR-MOD", "CNT-CARS-REPR-MISC", "CNT-CARS-REPR-WAR"};
        forEachRow(trig.at("UROWCNT"), i -> {
            String[] yl = match(data01, i, false);
            if (yl == null) return;
            String field = yl[0] + "-" + yl[1];
            for (int r = 1; r <= 5; r++) add(ret, field, r, data01.num(reasons[r - 1], i));
            ret.set(field, sumRows(ret, field, 5), 6);
        });
        trig.set("VAGen_INDEX", 1);
        for (int r = 1; r <= 6; r++) fleetTotals(ret, r, List.of("A", "B", "C", "D", "E", "K", "L", "M"));
        trig.set("VAGen_INDEX", 7);
        for (String y : YARDS) {
            BigDecimal removed = BigDecimal.ZERO, returned = BigDecimal.ZERO;
            for (String l : LETTERS) {
                removed = removed.add(fail.num(y + "-" + l, 7));
                returned = returned.add(ret.num(y + "-" + l, 6));
            }
            v2.set(y + "-RMV", removed, 1);
            v2.set(y + "-RMV", returned, 2);
        }
        // FLEET-TOT-RMV[1] is set before the returns row (the old order), from the stored yard totals
        v2.set("FLEET-TOT-RMV", sum(v2, 1, "CY-RMV", "DY-RMV", "HY-RMV", "RY-RMV"), 1);
        v2.set("FLEET-TOT-RMV", sum(v2, 2, "CY-RMV", "DY-RMV", "HY-RMV", "RY-RMV"), 2);
    }

    /** VHDVS1IS-OOS: cars not available, by reason (rows 1-6) and in all (row 7) */
    private void outOfService() {
        String[] reasons = {"CNT-CARS-OOS-ENGR", "CNT-CARS-OOS-AWP", "CNT-CARS-OOS-PM", "CNT-CARS-OOS-UM", "CNT-CARS-OOS-MOD", "CNT-CARS-OOS-WAR"};
        forEachRow(trig.at("UROWCNT"), i -> {
            String[] yl = match(data02, i, true);
            if (yl == null) return;
            String field = yl[0] + "-" + yl[1];
            for (int r = 1; r <= 6; r++) {
                if (r == 2 && yl[0].equals("DY") && yl[1].equals("K")) {
                    fleet.set("DY-E", fleet.num("DY-K", 2).add(data02.num(reasons[1], i)), 2);        // old code: DY-E[2] = DY-K[2] + count
                } else {
                    add(fleet, field, r, data02.num(reasons[r - 1], i));
                }
            }
            fleet.set(field, sumRows(fleet, field, 6), 7);
        });
        trig.set("VAGen_INDEX", 1);
        for (int r = 1; r <= 7; r++) fleetTotals(fleet, r, LETTERS);
        trig.set("VAGen_INDEX", 8);
    }

    /** VHDVS1IS-AT-0400: available at 04:00 (row 2 of VHDVS3I's first table) and the difference from required (row 3) */
    private void at0400() {
        for (String y : YARDS) for (String l : LETTERS) v3.set(y + "-" + l, 0, 2);
        forEachRow(trig.at("UROWCNT"), i -> {
            String[] yl = match(data02, i, false);
            if (yl != null) add(v3, yl[0] + "-" + yl[1], 2, data02.num("CNT-CARS-AVAIL-AM", i));
        });
        fleetTotals(v3, 2, List.of("A", "B", "C", "D", "E", "K", "L", "M"));
        for (String y : YARDS) for (String l : LETTERS) v3.set(y + "-" + l, v3.num(y + "-" + l, 2).subtract(v3.num(y + "-" + l, 1)), 3);
        for (String l : LETTERS) v3.set("FLEET-" + l, v3.num("FLEET-" + l, 2).subtract(v3.num("FLEET-" + l, 1)), 3);
        v3.set("FLEET-TOT", v3.num("FLEET-TOT", 2).subtract(v3.num("FLEET-TOT", 1)), 3);
    }

    /** VHDVS1IS-AVAIL: VHDVS2I's production gain / loss and the gain per yard */
    private void availability() {
        for (String y : YARDS) v2.set(y + "-RMV", v2.num(y + "-RMV", 2).subtract(v2.num(y + "-RMV", 1)), 3);
        v2.set("FLEET-TOT-RMV", v2.num("FLEET-TOT-RMV", 2).subtract(v2.num("FLEET-TOT-RMV", 1)), 3);
        for (String y : YARDS) {
            BigDecimal at0400 = BigDecimal.ZERO, previous = BigDecimal.ZERO;
            for (String l : LETTERS) {
                at0400 = at0400.add(v3.num(y + "-" + l, 2));
                previous = previous.add(v1.num(y + "-" + l, 1));
            }
            avail.set(y + "-GAIN", at0400.subtract(previous));
        }
        avail.set("TOTAL-GAIN", sum(avail, 0, "CY-GAIN", "DY-GAIN", "HY-GAIN", "RY-GAIN"));
    }

    /** VHDVS3I's VHDVS3IS-MOVE: the operating fleet into its table's first row */
    public void moveOperatingFleet() {
        ops2.at("VAGen_DESC", 1).set(ops.at("VAGen_DESC"));
        for (String f : List.of("A-CARS", "B-CARS", "C-CARS", "D-CARS", "E-CARS", "L-CARS", "M-CARS", "K-CARS", "TOTAL")) ops2.at(f, 1).set(ops.at(f));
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

    /** a table's rows by the old field names, as VHDVS1I / VHDVS2I / VHDVS3I list them */
    public List<Map<String, Object>> rows(String record) {
        return switch (record) {
            case "VHDVS1IW_VALUES" -> v1.tableRows();
            case "VHDVS1I_FAIL" -> fail.tableRows();
            case "VHDVS2IW_VALUES" -> v2.tableRows();
            case "VHDVS2I_RETURN" -> ret.tableRows();
            case "VHDVS3IW_VALUES" -> v3.tableRows();
            case "VHDVS3I_FLEET" -> fleet.tableRows();
            case "VHDVS3IW_OPSFLEET2" -> ops2.tableRows();
            default -> throw new IllegalArgumentException("no table " + record);
        };
    }

    /** VHDVS2IW-DATETIME and VHDVS2IW_AVAIL as their values */
    public Map<String, Object> dateTime() { return dt.allValues(); }

    public Map<String, Object> gains() { return avail.allValues(); }
}
