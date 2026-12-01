package com.bart.maris.middleware.domain.vehiclequeries;

import static com.bart.maris.middleware.domain.common.Programs.rows;
import static com.bart.maris.middleware.domain.common.Programs.text;

import com.bart.maris.middleware.domain.InvalidRequestException;
import com.bart.maris.middleware.domain.common.LegacyBackend;
import com.bart.maris.middleware.domain.common.Programs;
import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.middleware.legacy.control.MessageResolver;
import com.bart.maris.rules.vehiclequeries.DailyStatusRules;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Daily vehicle status (old VHDVS1I, with its Next pages VHDVS2I and VHDVS3I and its printer window VHDVS4I). The
 * report is the old screen's arithmetic, in {@link DailyStatusRules}: as the window opens (VHDVS11 the dates, VHDVS03
 * the cars required, VHDVS01 the counts) or when Retrieve Data is clicked for another day. The tables are the old
 * windows' tables, with their column headings as the screens show them.
 */
public final class VehicleQueriesDailyStatusService {
    private static final DateTimeFormatter MDY = DateTimeFormatter.ofPattern("MM-dd-yyyy");
    /** VHDVS4I's message box on SUBMIT */
    static final String PRINTED = "The report is sumitted, please go to your local printer to pick up your report";

    /** a table of the old windows: the window it was on, the record it shows, its columns (field, heading) in the window's order */
    private record TableDef(String screen, String record, List<Column> columns) {}

    // VHDVS3I's fourth table (Container_Details4) repeats VHDVS3I_FLEET under unnamed columns and shows only blank rows: left out
    private static final List<TableDef> TABLES = List.of(
            new TableDef("VHDVS1I", "VHDVS1IW_VALUES", cols("DESC", "Previous Day", "CY-A", "A", "CY-B", "B", "CY-C", "C", "CY-D", "D", "CY-E", "E", "CY-L", "L", "CY-M", "M", "CY-K", "CB", "DY-A", "A", "DY-B", "B", "DY-C", "C", "DY-D", "D", "DY-E", "E", "DY-L", "L", "DY-M", "M", "DY-K", "CB", "HY-A", "A", "HY-B", "B", "HY-C", "C", "HY-D", "D", "HY-E", "E", "HY-L", "L", "HY-M", "M", "HY-K", "CB", "RY-A", "A", "RY-B", "B", "RY-C", "C", "RY-D", "D", "RY-E", "E", "RY-L", "L", "RY-M", "M", "RY-K", "CB", "FLEET-A", "A", "FLEET-B", "B", "FLEET-C", "C", "FLEET-D", "D", "FLEET-E", "E", "FLEET-L", "L", "FLEET-K", "CB", "FLEET-K", "CB", "FLEET-TOT", "Total")),
            new TableDef("VHDVS1I", "VHDVS1I_FAIL", cols("DESC", "From Service", "CY-A", "A", "CY-B", "B", "CY-C", "C", "CY-D", "D", "CY-E", "E", "CY-L", "L", "CY-M", "M", "CY-K", "CB", "DY-A", "A", "DY-B", "B", "DY-C", "C", "DY-D", "D", "DY-E", "E", "DY-L", "L", "DY-M", "M", "DY-K", "CB", "HY-A", "A", "HY-B", "B", "HY-C", "C", "HY-D", "D", "HY-E", "E", "HY-L", "l", "HY-M", "M", "HY-K", "CB", "RY-A", "A", "RY-B", "B", "RY-C", "C", "RY-D", "D", "RY-E", "E", "RY-M", "M", "RY-K", "CB", "RY-K", "CB", "FLEET-A", "A", "FLEET-B", "B", "FLEET-C", "C", "FLEET-D", "D", "FLEET-E", "E", "FLEET-L", "L", "FLEET-M", "M", "FLEET-K", "CB", "FLEET-TOT", "Total")),
            new TableDef("VHDVS2I", "VHDVS2IW_VALUES", cols("DESC", "YARD TOTALS", "CY-RMV", "Concord", "DY-RMV", "Daly City", "HY-RMV", "Hayward", "RY-RMV", "Richmond", "FLEET-TOT-RMV", "Total Vehicles")),
            new TableDef("VHDVS2I", "VHDVS2I_RETURN", cols("DESC", "To Service", "CY-A", "A", "CY-B", "B", "CY-C", "C", "CY-D", "D", "CY-E", "E", "CY-L", "L", "CY-E", "E", "CY-K", "CB", "DY-A", "A", "DY-B", "B", "DY-C", "C", "DY-D", "D", "DY-E", "E", "DY-L", "L", "DY-M", "M", "DY-K", "CB", "HY-A", "A", "HY-B", "B", "HY-C", "C", "HY-D", "D", "HY-E", "E", "HY-L", "L", "HY-M", "M", "HY-K", "CB", "RY-A", "A", "RY-B", "B", "RY-C", "C", "RY-D", "D", "RY-E", "E", "RY-L", "L", "RY-M", "M", "RY-K", "CB", "FLEET-A", "A", "FLEET-B", "B", "FLEET-C", "C", "FLEET-D", "D", "FLEET-E", "E", "FLEET-L", "L", "FLEET-M", "M", "FLEET-K", "CB", "FLEET-TOT", "Total")),
            new TableDef("VHDVS3I", "VHDVS3IW_VALUES", cols("DESC", "", "CY-A", "A", "CY-B", "B", "CY-C", "C", "CY-D", "D", "CY-E", "E", "CY-L", "L", "CY-M", "M", "CY-K", "CB", "DY-A", "A", "DY-B", "B", "DY-C", "C", "DY-D", "D", "DY-E", "E", "DY-L", "L", "DY-M", "M", "DY-K", "CB", "HY-A", "A", "HY-B", "B", "HY-C", "C", "HY-D", "D", "HY-E", "E", "HY-L", "L", "HY-M", "M", "HY-K", "CB", "RY-A", "A", "RY-B", "B", "RY-C", "C", "RY-D", "D", "RY-E", "E", "RY-L", "L", "RY-M", "M", "RY-K", "CB", "FLEET-A", "A", "FLEET-B", "B", "FLEET-C", "C", "FLEET-D", "D", "FLEET-E", "E", "FLEET-L", "L", "FLEET-M", "M", "FLEET-K", "CB", "FLEET-TOT", "Total")),
            new TableDef("VHDVS3I", "VHDVS3I_FLEET", cols("DESC", "Reason", "CY-A", "A", "CY-B", "B", "CY-C", "C", "CY-D", "D", "CY-E", "E", "CY-L", "L", "CY-M", "M", "CY-K", "CB", "DY-A", "A", "DY-B", "B", "DY-C", "C", "DY-D", "D", "DY-E", "E", "DY-L", "L", "DY-M", "M", "DY-K", "CB", "HY-A", "A", "HY-B", "B", "HY-C", "C", "HY-D", "D", "HY-E", "E", "HY-L", "L", "HY-M", "M", "HY-K", "CB", "RY-A", "A", "RY-B", "B", "RY-C", "C", "RY-D", "D", "RY-E", "E", "RY-L", "L", "RY-M", "M", "RY-K", "CB", "FLEET-A", "A", "FLEET-B", "B", "FLEET-C", "C", "FLEET-D", "D", "FLEET-E", "E", "FLEET-L", "L", "FLEET-M", "M", "FLEET-K", "CB", "FLEET-TOT", "Total")),
            new TableDef("VHDVS3I", "VHDVS3IW_OPSFLEET2", cols("DESC", "DESC", "A-CARS", "A-CARS", "B-CARS", "B-CARS", "C-CARS", "C-CARS", "D-CARS", "D-CARS", "E-CARS", "E-CARS", "K-CARS", "K-CARS", "L-CARS", "L-CARS", "M-CARS", "M-CARS", "TOTAL", "TOTAL")));

    private static List<Column> cols(String... fieldsAndHeadings) {
        List<Column> out = new ArrayList<>();
        for (int i = 0; i < fieldsAndHeadings.length; i += 2) out.add(new Column(fieldsAndHeadings[i], fieldsAndHeadings[i + 1]));
        return out;
    }

    private final LegacyBackend backend;
    private final Programs programs;
    private final Clock clock;

    public VehicleQueriesDailyStatusService(LegacyProgramService legacy, MessageResolver messages, Clock clock) {
        this.backend = new LegacyBackend(legacy);
        this.programs = new Programs(legacy, messages);
        this.clock = clock;
    }

    public record Column(String field, String heading) {}

    /** one table of the old windows: {@code screen} is the window it was on; rows by field name (DESC and the counts) */
    public record Table(String screen, String title, List<Column> columns, List<Map<String, Object>> rows) {}

    /** the gain or loss per yard (VHDVS2I) */
    public record Gains(long concord, long dalyCity, long hayward, long richmond, long total) {}

    public record DailyStatus(String revenueDate, String validAsOf, List<Table> tables, Gains gains) {}

    /**
     * the report: with no date, as VHDVS1I opens (today); with a date (yyyy-MM-dd), as Retrieve Data shows it after the
     * window opened
     */
    public DailyStatus report(String revenueDate) {
        DailyStatusRules r = new DailyStatusRules(backend, clock);
        r.open();
        if (revenueDate != null && !revenueDate.isBlank()) r.retrieve(typed(revenueDate));
        r.moveOperatingFleet();                                                // VHDVS3IS-MOVE
        List<Table> tables = new ArrayList<>();
        for (TableDef t : TABLES) {
            String title = t.columns().isEmpty() ? "" : t.columns().get(0).heading();
            tables.add(new Table(t.screen(), title, t.columns(), r.rows(t.record())));
        }
        Map<String, Object> dt = r.dateTime(), avail = r.gains();
        Gains gains = new Gains(n(avail, "cyGain"), n(avail, "dyGain"), n(avail, "hyGain"), n(avail, "ryGain"), n(avail, "totalGain"));
        return new DailyStatus(text(dt, "currentDate"), text(dt, "currentTime"), tables, gains);
    }

    private static long n(Map<String, Object> m, String f) {
        Object v = m.get(f);
        return v instanceof Number x ? x.longValue() : 0;
    }

    /** the date as the old window holds it (MM-dd-yyyy); the API takes yyyy-MM-dd */
    private static String typed(String iso) {
        try {
            return MDY.format(LocalDate.parse(iso.strip()));
        } catch (DateTimeParseException e) {
            throw new InvalidRequestException("The revenue date must be yyyy-MM-dd.");
        }
    }

    public record Printer(String name, String vtamName) {}

    /** VHDVS4I's printers (VHYS01IS-INIT-X: WS70A01) */
    public List<Printer> printers() {
        List<Printer> out = new ArrayList<>();
        Programs.Outcome p = programs.attempt("WS70A01", Map.of());
        if (p.ok()) for (Map<String, Object> r : rows(p.result(), "WS70A01_DATA", "dataRow")) out.add(new Printer(text(r, "prtrLocDesc"), text(r, "vtamName")));
        return out;
    }

    /** Hard Copy (VHDVS4IS-SUBMIT: program VHDVS04) for the report date VHDVS1I shows (yyyy-MM-dd; none = today) */
    public String print(String revenueDate, String printer) {
        if (printer == null || printer.isBlank()) throw new InvalidRequestException("Select a printer.");
        String date = revenueDate == null || revenueDate.isBlank() ? MDY.format(LocalDate.now(clock)) : typed(revenueDate);
        Map<String, Object> crit = new LinkedHashMap<>();
        crit.put("reptType", printer.strip());
        crit.put("dateReptFrom", date);
        programs.run("VHDVS04", Map.of("VHDVS04_CRIT", crit));
        return PRINTED;
    }
}
