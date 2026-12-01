package com.bart.maris.middleware.domain.yardtracking;

import com.bart.maris.middleware.domain.InvalidRequestException;
import com.bart.maris.middleware.domain.common.LegacyBackend;
import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.middleware.legacy.control.MessageResolver;
import com.bart.maris.rules.Backend;
import com.bart.maris.rules.yardtracking.OrientationRules;
import java.util.List;
import java.util.Locale;

/**
 * Changing a car's orientation (old VHYT13I, opened from the car move window with the yard, track and car): the cars on the
 * track (VHYT13A), the chosen car's two orientation marks (VHYT13B), then Change: VHYT13E checks the car did not change
 * meanwhile and is not an end car of a consist, VHYT13C and VHYT13D write the new mark (writes), VHYT13A lists again. The
 * rules are in {@link OrientationRules}.
 */
public final class YardTrackingOrientationService {
    private final Backend backend;
    private final MessageResolver messages;
    private final String terminal;

    public YardTrackingOrientationService(LegacyProgramService legacy, MessageResolver messages, String terminal) {
        this.backend = new LegacyBackend(legacy);
        this.messages = messages;
        this.terminal = terminal == null ? "" : terminal;
    }

    /** the window as it opens for a track and car: the cars, the chosen car (the one passed in, else the first) and its marks */
    public YardTrackingMove.Orientation orientation(String yard, String subLocation, String car) {
        Opened o = open(yard, subLocation, car);
        return view(o);
    }

    /** a new mark chosen for the car, then Change */
    public YardTrackingMove.Orientation change(String yard, String subLocation, String car, String orientation) {
        Opened o = open(yard, subLocation, car);
        String want = orientation == null ? "" : orientation.strip();
        int idx = o.rules.markIndex(want);
        if (idx < 0) throw new InvalidRequestException("The orientation is one of " + o.rules.marks() + ".");
        o.rules.choose(idx);
        if (o.rules.canChange() && o.rules.change()) o.rules.choose(idx);       // the reloaded list selects again
        return view(o);
    }

    private record Opened(OrientationRules rules, String yard, String track) {}

    private Opened open(String yard, String subLocation, String car) {
        String y = yard == null ? "" : yard.strip().toUpperCase(Locale.ROOT), t = subLocation == null ? "" : subLocation.strip().toUpperCase(Locale.ROOT);
        if (y.isEmpty() || t.isEmpty()) throw new InvalidRequestException("A yard and a track are required.");
        OrientationRules r = new OrientationRules(backend, y, t, car == null ? "" : car.strip(), terminal);
        r.open();
        return new Opened(r, y, t);
    }

    private YardTrackingMove.Orientation view(Opened o) {
        OrientationRules r = o.rules();
        List<String> cars = r.cars();
        String message = r.finalMessage();
        if (message.isBlank() && r.message.shown()) message = messages.resolve(r.message.code(), r.message.inserts()).text();
        return new YardTrackingMove.Orientation(o.yard(), o.track(), cars, r.car(), cars.isEmpty() ? List.of() : r.marks(), r.current(),
                r.canChange(), message);
    }
}
