package com.bart.maris.middleware.domain.yardtracking;

import com.bart.maris.middleware.domain.InvalidRequestException;
import com.bart.maris.middleware.domain.common.LegacyBackend;
import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.rules.Backend;
import com.bart.maris.rules.yardtracking.FixOrderRules;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Fix the order of cars on a track (old VHYT14I, opened by Fix Order on the track windows): the track's cars (VHYT14A);
 * Fix Order inserts one car before or after another after checking the track did not change (VHYT14B), asks first when
 * a pseudo train would be un-made (then VHYT14F resets it), renumbers the cars (VHYT14D), parks the moved car (VHYT14C),
 * adds the history row (VHYT14E) and reads the track again. The rules are in {@link FixOrderRules}.
 */
public final class YardTrackingTrackFixOrderService {
    private final Backend backend;
    private final String terminal;

    public YardTrackingTrackFixOrderService(LegacyProgramService legacy, String terminal) {
        this.backend = new LegacyBackend(legacy);
        this.terminal = terminal == null ? "" : terminal;
    }

    /** a car on the track: its list index, number, position, pseudo train and whether that train is partial */
    public record Car(int index, String car, int position, String pseudoTrain, boolean partial) {}

    /** the window: the cars, the car first chosen (the one clicked on the track), and the message */
    public record View(List<Car> cars, int selected, String message) {}

    /**
     * Fix Order: move car {@code carIndex} before (or {@code after}) car {@code relativeIndex}; {@code confirm} answers the old
     * screen's "will be un-made. Continue?" question
     */
    public record Fix(String yard, String subLocation, Integer position, Integer carIndex, Integer relativeIndex, Boolean after, Boolean confirm) {}

    /** what Fix Order did: the message, the question when one must be confirmed first, whether cars moved, the track after */
    public record Fixed(String message, String question, boolean moved, View track) {}

    /** VHYT14IS-LOAD-DATA */
    public View view(String yard, String subLocation, Integer position) {
        return view(open(yard, subLocation, position));
    }

    /** VHYT14IS-CHANGE (and VHYT14IS-RESET-CON when the question is answered yes) */
    public Fixed fix(Fix f) {
        FixOrderRules r = open(f.yard(), f.subLocation(), f.position());
        long count = r.rowCount();
        int car = f.carIndex() == null ? 0 : f.carIndex(), rel = f.relativeIndex() == null ? 0 : f.relativeIndex();
        if (car < 1 || car > count || rel < 1 || rel > count) throw new InvalidRequestException("Choose two cars of the track (1 to " + count + ").");
        r.change(car, rel, Boolean.TRUE.equals(f.after()));
        String question = r.question();
        if (question != null) {
            if (!Boolean.TRUE.equals(f.confirm())) return new Fixed("", question, false, view(r));
            r.resetTrains();
        }
        return new Fixed(r.message(), null, r.renumbered(), view(r));
    }

    private FixOrderRules open(String yard, String subLocation, Integer position) {
        String y = yard == null ? "" : yard.strip().toUpperCase(Locale.ROOT), t = subLocation == null ? "" : subLocation.strip().toUpperCase(Locale.ROOT);
        if (y.isEmpty() || t.isEmpty()) throw new InvalidRequestException("A yard and a track are required.");
        FixOrderRules r = new FixOrderRules(backend, y, t, position == null ? 0 : position, terminal);
        r.load();
        return r;
    }

    private static View view(FixOrderRules r) {
        List<Car> cars = new ArrayList<>();
        int i = 0;
        for (FixOrderRules.Car c : r.cars()) cars.add(new Car(++i, c.car(), (int) c.position(), c.pseudoTrain(), c.partial()));
        return new View(cars, (int) r.selected(), r.message());
    }
}
