package com.bart.maris.middleware.domain.yardtracking;

import com.bart.maris.middleware.domain.InvalidRequestException;
import com.bart.maris.middleware.domain.common.LegacyBackend;
import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.rules.Backend;
import com.bart.maris.rules.yardtracking.OverridesRules;
import com.bart.maris.rules.yardtracking.OverridesRules.Box;
import com.bart.maris.rules.yardtracking.OverridesRules.TimeList;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Make / break overrides of a yard's trains for a revenue date (old VHYT34I, module MrsYardTrackingQueries): the date and
 * schedule (VHYT34A, VHYT34B), the make / break times (VHYT34C/D), the trains (VHYT34H) and their arrival times (VHYT34J),
 * what a train is scheduled for (VHYT34K, VHYT34L, VHYT34M), the single-train overrides (VHYT34N), and the two updates:
 * Make/Break Overrides (VHYT34F) and Single Train Override (VHYT34G). Every request opens the screen like the old
 * window (its opening groups call VHYT34B, which writes), applies the request and runs the screen's rules
 * ({@link OverridesRules}).
 */
public class YardTrackingOverridesService {
    /** a time drop-down: its list and whether it is the TO time */
    private record TimeChoice(TimeList list, boolean to) {}

    /** the time lists by request name */
    private static final Map<String, TimeChoice> TIMES = new LinkedHashMap<>();

    static {
        TIMES.put("amMakeFrom", new TimeChoice(TimeList.AM_MAKE, false));
        TIMES.put("amMakeTo", new TimeChoice(TimeList.AM_MAKE, true));
        TIMES.put("amBreakFrom", new TimeChoice(TimeList.AM_BREAK, false));
        TIMES.put("amBreakTo", new TimeChoice(TimeList.AM_BREAK, true));
        TIMES.put("pmMakeFrom", new TimeChoice(TimeList.PM_MAKE, false));
        TIMES.put("pmMakeTo", new TimeChoice(TimeList.PM_MAKE, true));
        TIMES.put("pmBreakFrom", new TimeChoice(TimeList.PM_BREAK, false));
        TIMES.put("pmBreakTo", new TimeChoice(TimeList.PM_BREAK, true));
    }

    /** the check boxes by request name */
    private static final Map<String, Box> BOXES = new LinkedHashMap<>();

    static {
        BOXES.put("allCancel", Box.ALL_CANCEL);
        BOXES.put("allReactivate", Box.ALL_REACTIVATE);
        BOXES.put("amMakeCancel", Box.AM_MAKE_CANCEL);
        BOXES.put("amMakeReactivate", Box.AM_MAKE_REACTIVATE);
        BOXES.put("amBreakCancel", Box.AM_BREAK_CANCEL);
        BOXES.put("amBreakReactivate", Box.AM_BREAK_REACTIVATE);
        BOXES.put("pmMakeCancel", Box.PM_MAKE_CANCEL);
        BOXES.put("pmMakeReactivate", Box.PM_MAKE_REACTIVATE);
        BOXES.put("pmBreakCancel", Box.PM_BREAK_CANCEL);
        BOXES.put("pmBreakReactivate", Box.PM_BREAK_REACTIVATE);
    }

    private static final List<String> STATUS_FIELDS = List.of("ALL-STAT", "AM-MAKE-STAT", "AM-BREAK-STAT", "PM-MAKE-STAT", "PM-BREAK-STAT");

    private final Backend backend;
    private final String terminal;

    public YardTrackingOverridesService(LegacyProgramService legacy, String terminal) {
        this.backend = new LegacyBackend(legacy);
        this.terminal = terminal == null ? "" : terminal;
    }

    public record SingleTrain(String train, String arrival, String breakScheduled, String breakCancelled, String makeScheduled, String makeCancelled) {}

    /**
     * @param times    each time list (amMakeFrom ...) as the old drop-downs offer it
     * @param statuses ALL, AM make / break, PM make / break status texts
     */
    public record State(String yard, String revenueDate, String schedule, String message, Map<String, List<String>> times,
                        Map<String, String> statuses, List<String> trains, List<SingleTrain> singleTrains) {}

    /** a single train's arrival times (VHYT34J) and, for an arrival, what it is scheduled for (VHYT34I-SCHED-FOR) */
    public record TrainTimes(String train, List<String> arrivals, String scheduledFor) {}

    /** what a request sets: the times chosen (by request name), the boxes checked, and the single train's choices */
    public record Overrides(Map<String, String> times, Map<String, Boolean> boxes) {}

    public record SingleOverride(String train, String arrival, boolean breakCancel, boolean makeCancel, boolean breakScheduled, boolean makeScheduled) {}

    private OverridesRules open(String yard, String date, String group) {
        String y = yard == null ? "" : yard.strip().toUpperCase(Locale.ROOT);         // blank as the old window opened without one
        OverridesRules r = new OverridesRules(backend, y, group == null ? "" : group, terminal);
        r.open();
        if (date != null && !date.isBlank() && !date.strip().equals(r.revenueDate())) r.changeDate(date.strip());   // Text5, then losing focus
        return r;
    }

    private State state(OverridesRules r) {
        Map<String, List<String>> times = new LinkedHashMap<>();
        TIMES.forEach((k, v) -> times.put(k, r.times(v.list())));
        Map<String, String> statuses = new LinkedHashMap<>();
        List<String> st = r.statuses();
        for (int i = 0; i < STATUS_FIELDS.size(); i++) statuses.put(STATUS_FIELDS.get(i), st.get(i));
        List<SingleTrain> single = new ArrayList<>();
        for (OverridesRules.SingleTrain s : r.singleTrains()) {
            single.add(new SingleTrain(s.train(), s.arrival(), s.breakScheduled(), s.breakCancelled(), s.makeScheduled(), s.makeCancelled()));
        }
        return new State(r.yard(), r.revenueDate(), r.schedule(), r.message(), times, statuses, r.trains(), single);
    }

    /** the window as it opens (for another revenue date when {@code date} differs from the screen's own) */
    public State window(String yard, String date, String group) {
        return state(open(yard, date, group));
    }

    /** VHYT34I-OVERRIDES with the chosen times and boxes */
    public State overrides(String yard, String date, Overrides o, String group) {
        OverridesRules r = open(yard, date, group);
        Map<String, String> times = o == null || o.times() == null ? Map.of() : o.times();
        for (var e : times.entrySet()) {
            TimeChoice f = TIMES.get(e.getKey());
            if (f == null) throw new InvalidRequestException("Unknown time " + e.getKey() + ". Known: " + String.join(", ", TIMES.keySet()));
            String t = e.getValue() == null ? "" : e.getValue().strip();
            int idx = r.times(f.list()).indexOf(t) + 1;
            if (!t.isEmpty() && idx == 0) throw new InvalidRequestException("Time " + t + " is not one of the " + e.getKey() + " times.");
            r.chooseTime(f.list(), f.to(), t, idx);
        }
        Map<String, Boolean> boxes = o == null || o.boxes() == null ? Map.of() : o.boxes();
        for (var e : boxes.entrySet()) {
            Box b = BOXES.get(e.getKey());
            if (b == null) throw new InvalidRequestException("Unknown choice " + e.getKey() + ". Known: " + String.join(", ", BOXES.keySet()));
            r.check(b, Boolean.TRUE.equals(e.getValue()));
        }
        r.makeBreakOverrides();
        return state(r);
    }

    /** VHYT34I-TRAIN-SEL, and VHYT34I-SCHED-FOR for an arrival time */
    public TrainTimes train(String yard, String date, String train, String arrival, String group) {
        OverridesRules r = open(yard, date, group);
        select(r, train, arrival);
        return new TrainTimes(r.train(), r.arrivals(), r.scheduledFor());
    }

    private static void select(OverridesRules r, String train, String arrival) {
        String t = train == null ? "" : train.strip();
        if (!r.trains().contains(t)) throw new InvalidRequestException("Train " + t + " is not one of the listed trains.");
        r.selectTrain(t);
        if (arrival == null || arrival.isBlank()) return;
        int idx = r.arrivals().indexOf(arrival.strip()) + 1;
        if (idx == 0) throw new InvalidRequestException("Arrival " + arrival.strip() + " is not one of train " + t + "'s arrival times.");
        r.chooseArrival(arrival.strip(), idx);
    }

    /** VHYT34I-SINGLEOVER for a train, an arrival and its boxes */
    public State singleOverride(String yard, String date, SingleOverride o, String group) {
        if (o == null) throw new InvalidRequestException("A train and an arrival time are required.");
        OverridesRules r = open(yard, date, group);
        select(r, o.train(), o.arrival());
        r.singleOverride(o.breakCancel(), o.makeCancel(), o.breakScheduled(), o.makeScheduled());
        return state(r);
    }
}
