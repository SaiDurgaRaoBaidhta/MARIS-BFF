package com.bart.maris.middleware.domain.yardtracking;

import com.bart.maris.middleware.domain.InvalidRequestException;
import com.bart.maris.middleware.domain.common.LegacyBackend;
import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.rules.Backend;
import com.bart.maris.rules.yardtracking.ShopActivityRules;
import java.time.Clock;
import java.util.List;
import java.util.Locale;

/**
 * Shop activity for a day (old VHYT31I: yards VHYT31A, yard name VHYT31H, the working date VHYT31E, the cars and counts
 * VHYT31B) and the prints that go with it: VHYT23I (the shop activity report, VHYT23A, opened by VHYT31I's Print) and
 * VHYT22I (a car's history report, VHYT22A, opened by VHSV06I). The rules are in {@link ShopActivityRules}; printers
 * come from WS70A01. VHYT31B and VHYT31E write, so List is a POST.
 */
public class YardTrackingShopActivityService {
    private final Backend backend;
    private final Clock clock;

    public YardTrackingShopActivityService(LegacyProgramService legacy, Clock clock) {
        this.backend = new LegacyBackend(legacy);
        this.clock = clock;
    }

    public record Yard(String code, String name) {}

    /** what VHYT31I shows when it opens: the yards, the yard chosen, its name and today's date as the old screen writes it */
    public record Options(List<Yard> yards, String yard, String yardName, String date, String message) {}

    public record Car(String car, String availabilityDate, String availabilityTime, String status, String track, long position,
                      String inShopDate, String inShopTime, String outShopDate, String outShopTime, String moveReason) {}

    public record Totals(long arrivals, long departures, long releases, long remaining, long production, long productionGainLoss,
                         long availabilityGainLoss, long available0400, long remaining3) {}

    public record Activity(String yard, String date, List<Car> cars, Totals totals, String message, boolean printable) {}

    public record Printer(int index, String name, String description) {}

    private ShopActivityRules open(String yard) {
        ShopActivityRules r = new ShopActivityRules(backend, clock);
        r.open(yard == null ? "" : yard.strip().toUpperCase(Locale.ROOT));
        return r;
    }

    private static List<Yard> yards(ShopActivityRules r) {
        return r.yards().stream().map(y -> new Yard(y.code(), y.name())).toList();
    }

    /** VHYT31IS-INIT, for the yard the opening screen passes (blank: the first yard VHYT31A lists) */
    public Options options(String yard) {
        ShopActivityRules r = open(yard);
        return new Options(yards(r), r.yard(), r.yardDesc(), r.date(), "");
    }

    /** VHYT31IS-LIST2 for a yard (a VHYT31A yard, or ALL) and a date (MM-DD-YYYY or YYYY-MM-DD, as typed) */
    public Activity list(String yard, String date) {
        String y = yard == null ? "" : yard.strip().toUpperCase(Locale.ROOT);
        if (y.isEmpty()) throw new InvalidRequestException("Choose a yard.");
        ShopActivityRules r = open("");
        ShopActivityRules.Yard chosen = r.yards().stream().filter(x -> x.code().equals(y)).findFirst()
                .orElseThrow(() -> new InvalidRequestException("Unknown yard " + y + ". Choose one of the listed yards."));
        r.choose(chosen, date);
        r.list();
        List<Car> cars = r.cars().stream().map(c -> new Car(c.car(), c.availabilityDate(), c.availabilityTime(), c.status(), c.track(),
                c.position(), c.inShopDate(), c.inShopTime(), c.outShopDate(), c.outShopTime(), c.moveReason())).toList();
        ShopActivityRules.Totals t = r.totals();
        return new Activity(chosen.code(), r.date(), cars, new Totals(t.arrivals(), t.departures(), t.releases(), t.remaining(), t.production(),
                t.productionGainLoss(), t.availabilityGainLoss(), t.available0400(), t.remaining3()), r.message(), r.printable());
    }

    /** the printers a print window lists (WS70A01) */
    public List<Printer> printers() {
        return new ShopActivityRules(backend, clock).printerList().stream().map(p -> new Printer(p.index(), p.name(), p.description())).toList();
    }

    /** VHYT23IS-SUBMIT: the shop activity report for a yard and date on a printer (WS70A01 row, 1-based) */
    public String printActivity(String yard, String date, int printer) {
        ShopActivityRules r = printWindow(printer);
        return r.submitActivityReport(yard == null ? "" : yard.strip().toUpperCase(Locale.ROOT), date == null ? "" : date.strip());
    }

    /** VHYT24IS-SUBMIT (VHYT22I's Hard Copy): a car's history report on a printer */
    public String printCarHistory(String car, int printer) {
        String c = car == null ? "" : car.strip();
        if (c.isEmpty()) throw new InvalidRequestException("A car number is required.");
        return printWindow(printer).submitCarHistory(c);
    }

    /** opens the print window (its printers) and picks the printer like a click on its row */
    private ShopActivityRules printWindow(int printer) {
        ShopActivityRules r = new ShopActivityRules(backend, clock);
        int printers = r.loadPrinters().size();
        if (printer < 1 || printer > printers) throw new InvalidRequestException("Choose one of the listed printers.");
        r.pickPrinter(printer);
        return r;
    }
}
