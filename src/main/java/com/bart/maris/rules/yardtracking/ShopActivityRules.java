package com.bart.maris.rules.yardtracking;

import com.bart.maris.rules.Backend;
import com.bart.maris.rules.Egl;
import com.bart.maris.rules.Programs;
import com.bart.maris.rules.Rec;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Shop activity for a day (old VHYT31I) and its prints (VHYT23I, the activity report; VHYT22I, a car's history).
 * Translated from VHYT31IS-INIT, VHYT31IS-LIST2, VHYT31IS-MOVE-TOT, VHYT01IS-INIT-X, VHDVS4IS-HARD-COPY,
 * VHYT23IS-SUBMIT and VHYT24IS-SUBMIT.
 *
 * <p>One instance is one opened screen: XDCONTROL and the records carry over from one step to the next, as they did.
 */
public final class ShopActivityRules {
    /** VHYT31IW-MSG.FINAL-MSG when ALL is chosen (VHYT31IS-LIST2) */
    public static final String ALL_YARDS = "All yards selected.  Print report only.";
    /** VHYT31IW-MSG.FINAL-MSG when VHYT31B finds nothing (VHYT31IS-LIST2) */
    public static final String NO_DATA = "Report has no data for this selection.";

    private final Programs programs;
    private final Clock clock;

    // VHYT31I's records
    private final Rec h31Crit = new Rec("VHYT31H_CRIT"), h31Data = new Rec("VHYT31H_DATA");
    private final Rec a31Crit = new Rec("VHYT31A_CRIT"), a31Data = new Rec("VHYT31A_DATA");
    private final Rec e31Crit = new Rec("VHYT31E_CRIT"), e31Data = new Rec("VHYT31E_DATA");
    private final Rec b31Crit = new Rec("VHYT31B_CRIT"), b31Data = new Rec("VHYT31B_DATA");
    // VHYT31IW: YARD (YRD-TRKG-YRD char(3), YRD-DESC char(20)), WS-DATE / WS-DATE2 / WS-DATEX char(10)
    private String yard = "", yardDesc = "", wsDate = "", wsDate2 = "", wsDatex = "";
    /** VHYT31IW-PASSVALUE.YRD-TRKG-YRD, char(4) */
    private String passedYard = "";
    /** VHYT31IW-CNT */
    private long rowCnt, yrdCnt;
    /** VHYT31IW-TOT */
    private long arrivals, departures, releases, remaining, production, productionGainLoss, availabilityGainLoss, available0400, remaining3;
    /** VHYT31IW-MSG.FINAL-MSG, char(45) */
    private String finalMsg = "";
    /** VHYT31IW-TRIGGER.DISABLE-PRINT and PRINT-REPORT-SW */
    private String disablePrint = "", printReportSw = "";

    // the print windows' records (VHYT23I / VHYT22I)
    private final Rec printers = new Rec("WS70A01_DATA");
    /** VHDVS4IW-PASSVALUE.VTAM-NAME, char(8) */
    private String vtamName = "";

    public ShopActivityRules(Backend backend, Clock clock) {
        this.programs = new Programs(backend);
        this.clock = clock;
    }

    public record Yard(String code, String name) {}

    public record Car(String car, String availabilityDate, String availabilityTime, String status, String track, long position,
                      String inShopDate, String inShopTime, String outShopDate, String outShopTime, String moveReason) {}

    public record Totals(long arrivals, long departures, long releases, long remaining, long production, long productionGainLoss,
                         long availabilityGainLoss, long available0400, long remaining3) {}

    public record Printer(int index, String name, String description) {}

    // ---- VHYT31I ---------------------------------------------------------------------------------------------

    /** VHYT31IS-INIT, for the yard the opening screen passes (blank: the first yard VHYT31A lists) */
    public void open(String passed) {
        passedYard = Egl.fit(passed, 4);
        rowCnt = 0;
        yrdCnt = 0;
        b31Data.clear();
        h31Data.clear();
        clearTotals();
        finalMsg = "";
        wsDatex = Egl.formattedDate(LocalDateTime.now(clock));
        if (!Egl.blank(passedYard)) {
            h31Crit.set("yrd", passedYard);
            programs.call("VHYT31H", h31Crit, h31Data);
            if (programs.done()) {
                yard = Egl.fit(passedYard, 3);
                yardDesc = Egl.fit(h31Data.text("yrdDesc"), 20);
            } else {
                return;
            }
        }
        programs.call("VHYT31A", a31Crit, a31Data);
        if (programs.done()) {
            yrdCnt = Egl.smallint(programs.rowCount());
            if (Egl.blank(passedYard)) {
                yard = Egl.fit(a31Data.text("dataRow[1].yard.yrd"), 3);
                yardDesc = Egl.fit(a31Data.text("dataRow[1].yard.yrdDesc"), 20);
            }
        } else {
            return;
        }
        if (!Egl.blank(passedYard)) {
            yard = Egl.fit(passedYard, 3);
            passedYard = "";
        } else {
            disablePrint = "Y";
        }
        wsDate = wsDatex;
    }

    /** the yards VHYT31A listed (rows without a code left out) */
    public List<Yard> yards() {
        List<Yard> out = new ArrayList<>();
        for (Object row : a31Data.rows("dataRow")) {
            if (!(row instanceof Map<?, ?> r) || !(r.get("yard") instanceof Map<?, ?> y)) continue;
            String code = text(y.get("yrd")).strip();
            if (!code.isEmpty()) out.add(new Yard(code, text(y.get("yrdDesc")).strip()));
        }
        return out;
    }

    /** chooses a yard in the drop-down (its code and name) and, when given, the date as typed */
    public void choose(Yard y, String date) {
        yard = Egl.fit(y.code(), 3);
        yardDesc = Egl.fit(y.name(), 20);
        if (date != null && !date.isBlank()) wsDatex = Egl.fit(date.strip(), 10);
        disablePrint = "";
    }

    /** VHYT31IS-LIST2 */
    public void list() {
        rowCnt = 0;
        yrdCnt = 0;
        b31Data.clear();
        clearTotals();
        finalMsg = "";
        if (Egl.eq(yard, "ALL")) {
            finalMsg = ALL_YARDS;
            disablePrint = "Y";
            rowCnt = 0;
            yrdCnt = 0;
            printReportSw = "Y";
            return;
        }
        b31Crit.set("yrdTrkgYrd", yard);
        wsDate = wsDatex;
        if (Egl.sub(wsDate, 10, 5, 5).equals("-")) {                      // WS-1: typed as YYYY-MM-DD
            e31Crit.set("dateWork", wsDate);
        } else {                                                         // MM-DD-YYYY turned round (XXDATEW)
            String mdy = Egl.pad(wsDate, 10);
            String ymd = mdy.substring(6, 10) + "-" + mdy.substring(0, 2) + "-" + mdy.substring(3, 5);
            e31Crit.set("dateWork", ymd);
            wsDate = Egl.fit(ymd, 10);
        }
        programs.call("VHYT31E", e31Crit, e31Data);
        if (programs.done()) {
            wsDate2 = wsDate;
            wsDate = Egl.fit(e31Data.text("dateWork"), 10);
        } else {
            return;
        }
        b31Crit.set("yrdTrkgYrd", yard);
        b31Crit.set("wsDate", wsDate);
        b31Crit.set("wsDate2", wsDate2);
        programs.call("VHYT31B", b31Crit, b31Data);
        if (programs.done()) {
            rowCnt = Egl.smallint(b31Data.num("rowCnt"));
            arrivals = Egl.smallint(b31Data.num("arrivalCnt"));                  // VHYT31IS-MOVE-TOT
            departures = Egl.smallint(b31Data.num("departCnt"));
            releases = Egl.smallint(b31Data.num("releaseCnt"));
            production = Egl.smallint(b31Data.num("productCnt"));
            productionGainLoss = Egl.smallint(b31Data.num("prodGainLossCnt"));
            availabilityGainLoss = Egl.smallint(b31Data.num("availGainLossCnt"));
            available0400 = Egl.smallint(b31Data.num("a400Cnt"));
            remaining = Egl.smallint(programs.rowCount() + b31Data.num("carInCnt"));
            remaining3 = Egl.smallint(b31Data.num("rowCnt3") + b31Data.num("carInCnt3"));
        } else if (programs.urc() == 100) {
            disablePrint = "Y";
            finalMsg = NO_DATA;
        }
    }

    private void clearTotals() {
        arrivals = departures = releases = remaining = production = productionGainLoss = availabilityGainLoss = available0400 = remaining3 = 0;
    }

    /** the cars VHYT31B listed, as many as its row count */
    public List<Car> cars() {
        List<Car> out = new ArrayList<>();
        for (int i = 1; i <= Math.min(rowCnt, 200); i++) {
            String p = "dataRow[" + i + "].";
            String car = (Egl.pad(b31Data.text(p + "carInfo.lftOr"), 1) + Egl.pad(b31Data.text(p + "carInfo.carNo"), 4)
                    + Egl.pad(b31Data.text(p + "carInfo.rgtOr"), 1)).strip();
            String reason = (Egl.pad(b31Data.text(p + "moveReason.moveReasonCd"), 4) + Egl.pad(b31Data.text(p + "moveReason.moveReasonDesc"), 40)).strip();
            out.add(new Car(car, b31Data.text(p + "dateAvailability").strip(), b31Data.text(p + "timeAvailability").strip(),
                    b31Data.text(p + "vehStat").strip(), b31Data.text(p + "yrdSubLoc").strip(), b31Data.num(p + "posnNo"),
                    b31Data.text(p + "dateInShop").strip(), b31Data.text(p + "timeInShop").strip(), b31Data.text(p + "dateOutShop").strip(),
                    b31Data.text(p + "timeOutShop").strip(), reason));
        }
        return out;
    }

    public String yard() { return yard; }

    public String yardDesc() { return yardDesc; }

    /** VHYT31IW.WS-DATEX: the date as shown */
    public String date() { return wsDatex; }

    public String message() { return finalMsg; }

    public Totals totals() {
        return new Totals(arrivals, departures, releases, remaining, production, productionGainLoss, availabilityGainLoss, available0400, remaining3);
    }

    /** Print is on unless the list disabled it (no data); ALL disables it but offers the report (PRINT-REPORT-SW) */
    public boolean printable() {
        return Egl.blank(disablePrint) || !Egl.blank(printReportSw);
    }

    // ---- the print windows (VHYT23I, VHYT22I) ----------------------------------------------------------------

    /** VHYT01IS-INIT-X: the printers (WS70A01), up to the last row that has anything in it */
    public List<Map<String, Object>> loadPrinters() {
        programs.call("WS70A01", printers);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object r : printers.rows("dataRow")) {
            @SuppressWarnings("unchecked") Map<String, Object> m = r instanceof Map<?, ?> x ? (Map<String, Object>) x : Map.of();
            out.add(m);
        }
        while (!out.isEmpty() && out.get(out.size() - 1).values().stream().allMatch(v -> v == null || text(v).isBlank())) out.remove(out.size() - 1);
        return out;
    }

    /** the printers a print window lists, numbered by their WS70A01 row */
    public List<Printer> printerList() {
        List<Printer> out = new ArrayList<>();
        int i = 0;
        for (Map<String, Object> r : loadPrinters()) {
            i++;
            String name = text(r.get("vtamName")).strip();
            if (!name.isEmpty()) out.add(new Printer(i, name, (text(r.get("prtrName")).strip() + " " + text(r.get("prtrLocDesc")).strip()).strip()));
        }
        return out;
    }

    /** VHDVS4IS-HARD-COPY: a click on a printer's row (1-based) */
    public void pickPrinter(int index) {
        long idx = Egl.num(index, 3);
        if (idx > 0) vtamName = Egl.fit(printers.text("dataRow[" + idx + "].vtamName"), 8);
    }

    /** VHYT23IS-SUBMIT: the shop activity report; answers VHYT23A_CRIT.REPT-TYPE as VHYT23A handed it back */
    public String submitActivityReport(String passedYard, String reportDate) {
        Rec crit = new Rec("VHYT23A_CRIT"), data = new Rec("VHYT23A_DATA");
        crit.set("yrdTrkgYrd", Egl.fit(passedYard, 3));
        crit.set("dateReptFrom", Egl.fit(reportDate, 10));
        crit.set("reptType", vtamName);
        programs.call("VHYT23A", crit, data);
        return crit.text("reptType").strip();
    }

    /** VHYT24IS-SUBMIT (VHYT22I's Hard Copy): a car's history report; answers VHYT22A_CRIT.REPT-TYPE as handed back */
    public String submitCarHistory(String car) {
        Rec crit = new Rec("VHYT22A_CRIT"), data = new Rec("VHYT22A_DATA");
        crit.set("carNo", Egl.fit(car, 4));
        crit.set("yrdTrkgYrd", "HY");
        crit.set("reptType", vtamName);
        programs.call("VHYT22A", crit, data);
        return crit.text("reptType").strip();
    }

    private static String text(Object v) {
        return v == null ? "" : v instanceof Number n ? Egl.plain(n) : v.toString();
    }
}
