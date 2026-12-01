package com.bart.maris.middleware.domain.configqueries;

import com.bart.maris.middleware.domain.InvalidRequestException;
import com.bart.maris.middleware.domain.common.LegacyBackend;
import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.rules.Backend;
import com.bart.maris.rules.config.AxleRules;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Axle / gear box maintenance (old screen VHCF06I, opened by the truck build's "Axle Gui"): List (the axle or gear box,
 * VHCF06A, and its parts) and Update (the checked boxes decide what is written: parts taken off or put on, dates and
 * wheel measurements updated; VHCF06C..VHCF06M, VHCF01J, VHCF01P). The rules are in {@link AxleRules}. The Axle / Gear
 * Box / Bearing buttons only fill a pass record for a screen that is not part of the old web UI, so they are not offered.
 */
public final class ConfigQueriesAxleService {
    /** the values a user types, by API name -> VHCF06IW field (the old boxes' fields) */
    static final Map<String, String> INPUTS = ordered(
            "axleRebuiltDate", "AXLE-REBUILT-DATE", "hubCouplingReplacedDate", "AXLE-HUB-COUP-REPL-DATE", "gearBoxSerial", "GEAR-BOX-SERIAL-NO",
            "gearBoxRebuiltDate", "GEAR-DATE-REBUILT", "bBearingSerial", "B-SERIAL-NO", "bBearingRebuiltDate", "BEAR-B-DATE-REBUILT",
            "nBearingSerial", "N-SERIAL-NO", "nBearingRebuiltDate", "BEAR-N-DATE-REBUILT", "wheel1Serial", "WHEEL-01-SERIAL-NO",
            "wheel2Serial", "WHEEL-02-SERIAL-NO", "flange1", "FLANGE-01-MEASUREMENT", "flange2", "FLANGE-02-MEASUREMENT",
            "diameter1", "DIAMETER-01-MEASUREMENT", "diameter2", "DIAMETER-02-MEASUREMENT");

    /** the boxes a user checks, by API name -> old toggle button and the VHCF06IW field it feeds */
    static final Map<String, String[]> CHECKS = new LinkedHashMap<>();
    static {
        String[][] c = {{"gearBoxOff", "Toggle_Button1", "GEAR-CHECK-OFF"}, {"gearBoxOn", "Toggle_Button11", "GEAR-CHECK-ON"},
                {"bBearingOff", "Toggle_Button12", "B-CHECK-OFF"}, {"bBearingOn", "Toggle_Button111", "B-CHECK-ON"},
                {"nBearingOff", "Toggle_Button13", "N-CHECK-OFF"}, {"nBearingOn", "Toggle_Button112", "N-CHECK-ON"},
                {"wheel1Off", "Toggle_Button14", "WHEEL-01-CHECK-OFF"}, {"wheel1On", "Toggle_Button113", "WHEEL-01-CHECK-ON"},
                {"wheel2Off", "Toggle_Button15", "WHEEL-02-CHECK-OFF"}, {"wheel2On", "Toggle_Button114", "WHEEL-02-CHECK-ON"},
                {"wheel1Update", "Toggle_Button2", "WHEEL-01-CHECK-UPDATE"}, {"wheel2Update", "Toggle_Button4", "WHEEL-02-CHECK-UPDATE"},
                {"gearBoxRebuiltDateUpdate", "Toggle_Button3", "GEAR-DATE-REBUILT-UPDATE"}, {"hubDateUpdate", "Toggle_Button5", "HUB-DATE-CHECK-UPDATE"},
                {"axleDateUpdate", "Toggle_Button6", "AXLE-DATE-CHECK-UPDATE"}};
        for (String[] x : c) CHECKS.put(x[0], new String[] {x[1], x[2]});
    }

    /** what the screen shows, by API name -> VHCF06IW field */
    static final Map<String, String> SHOWN = ordered(
            "axleSerial", "AXLE-SERIAL-NO", "axleStatus", "AXLE-SERIAL-STAT", "axleStock", "AXLE-STOCK-NO", "axleRebuiltDate", "AXLE-REBUILT-DATE",
            "hubCouplingReplacedDate", "AXLE-HUB-COUP-REPL-DATE", "gearBoxSerial", "GEAR-BOX-SERIAL-NO", "gearBoxStock", "GEAR-BOX-STOCK-NO",
            "gearBoxRebuiltDate", "GEAR-DATE-REBUILT", "bBearingSerial", "B-SERIAL-NO", "bBearingRebuiltDate", "BEAR-B-DATE-REBUILT",
            "nBearingSerial", "N-SERIAL-NO", "nBearingRebuiltDate", "BEAR-N-DATE-REBUILT", "wheel1Serial", "WHEEL-01-SERIAL-NO",
            "wheel2Serial", "WHEEL-02-SERIAL-NO", "flange1", "FLANGE-01-MEASUREMENT", "flange2", "FLANGE-02-MEASUREMENT",
            "diameter1", "DIAMETER-01-MEASUREMENT", "diameter2", "DIAMETER-02-MEASUREMENT", "car", "CAR-NO", "homeYard", "HOME-YRD",
            "dateRemoved", "DATE-REMOVED",
            "axleLastUpdated", "AXLE-DATE-LAST-UPD", "axleLastUpdatedTime", "AXLE-TIME-LAST-UPD", "axleLastUpdatedBy", "AXLE-TERM-LAST-UPD",
            "gearBoxLastUpdated", "GEAR-DATE-LAST-UPD", "gearBoxLastUpdatedTime", "GEAR-TIME-LAST-UPD", "gearBoxLastUpdatedBy", "GEAR-TERM-LAST-UPD",
            "bBearingLastUpdated", "BEAR-B-DATE-LAST-UPD", "bBearingLastUpdatedTime", "BEAR-B-TIME-LAST-UPD", "bBearingLastUpdatedBy", "BEAR-B-TERM-LAST-UPD",
            "nBearingLastUpdated", "BEAR-N-DATE-LAST-UPD", "nBearingLastUpdatedTime", "BEAR-N-TIME-LAST-UPD", "nBearingLastUpdatedBy", "BEAR-N-TERM-LAST-UPD",
            "wheel1LastUpdated", "WHEEL-01-DATE-LAST-UPD", "wheel1LastUpdatedTime", "WHEEL-01-TIME-LAST-UPD", "wheel1LastUpdatedBy", "WHEEL-01-TERM-LAST-UPD",
            "wheel2LastUpdated", "WHEEL-02-DATE-LAST-UPD", "wheel2LastUpdatedTime", "WHEEL-02-TIME-LAST-UPD", "wheel2LastUpdatedBy", "WHEEL-02-TERM-LAST-UPD");

    /** @param checkable the boxes the screen leaves enabled after the step; @param updatable Update is enabled */
    public record Axle(String message, Map<String, String> values, List<String> checkable, boolean updatable, List<String> notices) {}

    private final Backend backend;
    private final Clock clock;
    private final String terminal;

    public ConfigQueriesAxleService(LegacyProgramService legacy, Clock clock, String terminal) {
        this.backend = new LegacyBackend(legacy);
        this.clock = clock;
        this.terminal = terminal == null ? "" : terminal;
    }

    /** List: kind "axle" (the default) or "gearbox" */
    public Axle list(String group, String kind, String serial) {
        return view(listed(kind, serial));
    }

    /** List, the values typed and boxes checked, then Update */
    public Axle update(String group, String kind, String serial, Map<String, String> values, Set<String> checks) {
        AxleRules r = listed(kind, serial);
        Map<String, String> v = values == null ? Map.of() : values;
        for (String k : v.keySet()) {
            if (!INPUTS.containsKey(k)) throw new InvalidRequestException("values: one of " + INPUTS.keySet());
            r.type(INPUTS.get(k), v.get(k) == null ? "" : v.get(k));
        }
        for (String c : checks == null ? Set.<String>of() : checks) {
            if (!CHECKS.containsKey(c)) throw new InvalidRequestException("checks: one of " + CHECKS.keySet());
            r.check(CHECKS.get(c)[1]);                                       // a checked toggle button writes "1" into its field
        }
        r.update();
        return view(r);
    }

    /**
     * the screen opens on "Axle Serial No:" but its Clear empties AXLE-SELECTION after the radio set it, and choosing the
     * item already selected fires nothing: an axle is listed with AXLE-SELECTION 0 (so a blank axle serial is listed
     * rather than refused, as on the old screen); "Gearbox Serial No:" is a real change (2)
     */
    private AxleRules listed(String kind, String serial) {
        boolean gear = "gearbox".equalsIgnoreCase(kind == null ? "" : kind.strip());
        AxleRules r = new AxleRules(backend, clock, terminal);
        r.open();
        if (gear) r.chooseGearBox();
        r.typeSerial(gear, serial == null ? "" : serial.strip());
        r.list();
        return r;
    }

    private static Axle view(AxleRules r) {
        Map<String, String> values = new LinkedHashMap<>();
        SHOWN.forEach((k, f) -> values.put(k, r.value(f)));
        List<String> checkable = CHECKS.entrySet().stream().filter(e -> r.enabled(e.getValue()[0])).map(Map.Entry::getKey).toList();
        return new Axle(r.message(), values, checkable, r.enabled("Push_Button2"), List.of());
    }

    private static Map<String, String> ordered(String... pairs) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) m.put(pairs[i], pairs[i + 1]);
        return m;
    }
}
