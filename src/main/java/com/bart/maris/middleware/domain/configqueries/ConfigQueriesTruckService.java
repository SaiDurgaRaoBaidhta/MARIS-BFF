package com.bart.maris.middleware.domain.configqueries;

import com.bart.maris.middleware.domain.InvalidRequestException;
import com.bart.maris.middleware.domain.common.LegacyBackend;
import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.rules.Backend;
import com.bart.maris.rules.config.TruckRules;
import java.util.List;
import java.util.Map;

/**
 * Truck build (old VHCF35I) and truck inquiry (VHCF37I), which share their statement groups:
 * <ul>
 * <li>opening: the truck stock numbers (VHCF35C);</li>
 * <li>a stock chosen: the component names for that truck type;</li>
 * <li>Retrieve: the truck (VHCF35D), its components (VHCF35B), each axle's wheels, bearings and gear boxes (VHCF37F);</li>
 * <li>Update (VHCF35I only): highlighted serials taken off the truck (VHCF35H), or the typed serials checked (VHCF35D per
 * new part) and added to the truck (VHCF35G).</li>
 * </ul>
 * The rules are in {@link TruckRules}. The inquiry screen's Print has no logic in the old code, so it is not offered.
 */
public final class ConfigQueriesTruckService {
    public static final String BUILD = TruckRules.BUILD, INQUIRY = TruckRules.INQUIRY;
    /** VHCF35I's N-bearing boxes the user types into */
    private static final List<String> N_BEARINGS = List.of("nBearing1", "nBearing2");

    public record Stock(String stock, String description) {}

    public record Options(List<Stock> stocks, List<String> statuses, List<String> locations, List<String> notices) {}

    /** @param highlighted the part is highlighted (yellow) to be taken off the truck */
    public record Component(String key, String name, String serial, boolean highlighted) {}

    public record AxlePart(String key, String name, String serial) {}

    /** @param updatable VHCF35I's Update is enabled */
    public record Truck(String message, String car, String dateRebuilt, String status, String location, String comments, List<Component> components,
                        List<AxlePart> axleParts, boolean updatable, List<String> notices) {}

    /**
     * a VHCF35I Update: the serials typed per part key (axle1, tractionMotor1, ...), the parts highlighted to come off,
     * the N-bearing serials, status, location and comments
     */
    public record Build(String stock, String serial, Map<String, String> components, List<String> takeOff, Map<String, String> axleParts, String status,
                        String location, String comments) {}

    private final Backend backend;
    private final String terminal;

    public ConfigQueriesTruckService(LegacyProgramService legacy, String terminal) {
        this.backend = new LegacyBackend(legacy);
        this.terminal = terminal == null ? "" : terminal;
    }

    private TruckRules open(String screen) {
        TruckRules r = new TruckRules(backend, screen, terminal);
        r.open();
        return r;
    }

    /** the truck stock numbers (VHCF35C), and the status and location lists */
    public Options options(String group) {
        TruckRules r = open(INQUIRY);
        return new Options(r.stocks().stream().map(s -> new Stock(s.stock(), s.description())).toList(), TruckRules.STATUSES, TruckRules.LOCATIONS, List.of());
    }

    /** Retrieve on the inquiry (VHCF37I) or build (VHCF35I) screen */
    public Truck retrieve(String group, String screen, String stock, String serial) {
        TruckRules r = retrieved(screen, stock, serial);
        return truck(r, screen);
    }

    /** VHCF35I: Retrieve, the user's changes, then Update */
    public Truck build(String group, Build b) {
        TruckRules r = retrieved(BUILD, b.stock(), b.serial());
        Map<String, String> typed = b.components() == null ? Map.of() : b.components();
        for (String key : TruckRules.PART_KEYS) if (typed.containsKey(key)) r.typePart(key, nz(typed.get(key)));
        Map<String, String> axle = b.axleParts() == null ? Map.of() : b.axleParts();
        for (String key : N_BEARINGS) if (axle.containsKey(key)) r.typeAxlePart(key, nz(axle.get(key)));
        if (b.status() != null) r.typeStatus(nz(b.status()));
        if (b.location() != null) r.typeLocation(nz(b.location()));
        if (b.comments() != null) r.typeComments(b.comments());
        for (String key : b.takeOff() == null ? List.<String>of() : b.takeOff()) {
            if (!TruckRules.PART_KEYS.contains(key)) throw new InvalidRequestException("takeOff: one of " + TruckRules.PART_KEYS);
            r.toggle(key);
        }
        r.update();
        return truck(r, BUILD);
    }

    /** the screen opened, the stock chosen (when given), the truck serial typed and Retrieve clicked */
    private TruckRules retrieved(String screen, String stock, String serial) {
        TruckRules r = open(screen);
        String display = r.display(nz(stock));
        if (!display.isEmpty()) r.chooseStock(display);
        r.typeSerial(nz(serial));
        r.retrieve();
        return r;
    }

    private static Truck truck(TruckRules r, String screen) {
        return new Truck(r.message(), r.car(), r.dateRebuilt(), r.status(), r.location(), r.comments(),
                r.components().stream().map(c -> new Component(c.key(), c.name(), c.serial(), c.highlighted())).toList(),
                r.axleParts().stream().map(a -> new AxlePart(a.key(), a.name(), a.serial())).toList(), screen.equals(BUILD) && r.updatable(), List.of());
    }

    private static String nz(String s) {
        return s == null ? "" : s.strip();
    }
}
