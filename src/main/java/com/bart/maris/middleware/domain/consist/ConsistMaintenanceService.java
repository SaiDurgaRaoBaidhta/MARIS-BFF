package com.bart.maris.middleware.domain.consist;

import com.bart.maris.middleware.domain.InvalidRequestException;
import com.bart.maris.middleware.domain.common.LegacyBackend;
import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.middleware.legacy.control.MessageResolver;
import com.bart.maris.rules.Backend;
import com.bart.maris.rules.consist.Calls;
import com.bart.maris.rules.consist.ChangeConsistRules;
import com.bart.maris.rules.consist.ClearTrainRules;
import com.bart.maris.rules.consist.CombineTrainRules;
import com.bart.maris.rules.consist.MakeTrainRules;
import com.bart.maris.rules.consist.SplitRules;
import com.bart.maris.rules.consist.SwapRules;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The consist maintenance screens. Train swap, split consist, change consist, clear train, make train and combine trains
 * run on their Java rules ({@link SwapRules}, {@link SplitRules}, {@link ChangeConsistRules}, {@link ClearTrainRules},
 * {@link MakeTrainRules}, {@link CombineTrainRules}); none of them runs the old screen code any more:
 * <ul>
 * <li>make train (old VHMT01I): the consist checked when it is typed (VHMT01IS-YT-CON), Create (VHMT011..016);</li>
 * <li>combine trains (VHCM01I): the trains listed (VHC01IS-COM-TRAIN, VHCM01IS-LIST), Combine (VHCM011..018);</li>
 * <li>clear train (VHCT01I): Clear Train (VHCT011..019, VHCT01A) with its questions;</li>
 * <li>change consist (VHCC01I): the consist listed (VHCC01IS-TEXT), Update with the new cars (VHCC011..017);</li>
 * <li>train swap (VHTS01I): pairs added to the swap list (VHTS01IS-ADD), Update (VHTS2A1..3, VHTSX);</li>
 * <li>split consist (VHSC01I): the consist listed (VHSC01IS-ORG-CON), the split car chosen, Update (VHSC2A1/2, VHSCX/Y).</li>
 * </ul>
 * Every call opens the screen fresh for the signed-on group (its access check, VH01A02, included) and takes the user's
 * steps; a question box the screen asks comes back as {@code question}, and is answered by sending the call again
 * with {@code answers}.
 */
public final class ConsistMaintenanceService {
    /** one row of a screen's car table, by column */
    public record Result(String message, List<String> notices, Question question, Map<String, String> fields, List<Map<String, String>> cars,
                         List<Map<String, String>> swaps) {}

    /** a screen: its code, message box, single fields and car table columns (10 widgets each) */
    private record Spec(String screen, String message, Map<String, String> fields, Map<String, List<String>> columns) {}

    private static List<String> numbered(String prefix, int n) {
        List<String> out = new ArrayList<>();
        for (int i = 1; i <= n; i++) out.add(prefix + i);
        return out;
    }

    private static List<String> list(String... w) { return List.of(w); }

    private static Map<String, String> fields(String... pairs) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) m.put(pairs[i], pairs[i + 1]);
        return m;
    }

    static final Spec MAKE_TRAIN = new Spec("VHMT01I", "ConMsgTXT1", fields("consist", "ConNotxt1", "date", "DateSrvtxt1", "time", "TimeSrvTXT1"),
            columnsOf("car", numbered("CarsNumTXT", 10), "location", numbered("VehStatusTXT", 10), "orientation", numbered("OrintationTXT", 10),
                    "softwareVersion", numbered("SoftVerTXT", 10), "error", numbered("LocTXT", 10)));
    static final Spec COMBINE = new Spec("VHCM01I", "Text1", fields("combineTrain", "Text11", "train", "Text31", "beforeAfter", "Text2",
            "newTrain", "Text411", "time", "Text511", "location", "Text3"),
            columnsOf("car", list("Text4", "Text5", "Text6", "Text7", "Text8", "Text9", "Text10", "Text111", "Text12", "Text13"),
                    "consist", list("Text41", "Text51", "Text61", "Text71", "Text81", "Text91", "Text101", "Text112", "Text121", "Text131"),
                    "status", list("Text42", "Text52", "Text62", "Text72", "Text82", "Text92", "Text102", "Text113", "Text122", "Text132")));
    static final Spec CLEAR = new Spec("VHCT01I", "Text15", fields("consist", "Text1", "time", "Text2", "yard", "Text13", "madeInError", "Text14"),
            columnsOf("car", list("Text3", "Text4", "Text5", "Text6", "Text7", "Text8", "Text9", "Text10", "Text11", "Text12")));
    static final Spec CHANGE = new Spec("VHCC01I", "Text35", fields("consist", "Text1", "dash", "Text2", "time", "Text3", "date", "Text4"),
            columnsOf("car", list("Text5", "Text6", "Text7", "Text8", "Text9", "Text10", "Text11", "Text12", "Text13", "Text14"),
                    "newCar", list("Text15", "Text16", "Text17", "Text18", "Text19", "Text20", "Text21", "Text22", "Text23", "Text24"),
                    "location", list("Text262", "Text26", "Text27", "Text28", "Text29", "Text30", "Text31", "Text32", "Text33", "Text34"),
                    "orientation", list("Text51", "Text52", "Text53", "Text54", "Text55", "Text56", "Text57", "Text58", "Text59", "Text510"),
                    "error", list("Text251", "Text261", "Text271", "Text281", "Text291", "Text301", "Text311", "Text321", "Text331", "Text341")));
    static final Spec SPLIT = new Spec("VHSC01I", "txtFooter", fields("consist", "txtConNo", "dash", "txtDashNo", "time", "txtTimeInService",
            "leftConsist", "txtLeftCon", "rightConsist", "txtRightCon", "splitTime", "txtSplitTime", "splitLocation", "txtSplitLocation"),
            columnsOf("left", numbered("txtLeftCon", 10), "right", numbered("txtRightCon", 10)));

    private static Map<String, List<String>> columnsOf(Object... pairs) {
        Map<String, List<String>> m = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            @SuppressWarnings("unchecked") List<String> w = (List<String>) pairs[i + 1];
            m.put((String) pairs[i], w);
        }
        return m;
    }

    private final MessageResolver messages;
    private final Backend backend;
    private final Clock clock;
    private final String terminal;

    /** {@code terminal}: the terminal id the old screens were signed on with (maris.engine.terminal-id) */
    public ConsistMaintenanceService(MessageResolver messages, LegacyProgramService legacy, Clock clock, String terminal) {
        this.messages = messages;
        this.backend = new LegacyBackend(legacy);
        this.clock = clock;
        this.terminal = terminal;
    }

    // ---- the screens ---------------------------------------------------------------------------------------------

    /** VHMT01I: the consist typed (VHMT01IS-YT-CON): what the screen fills in for it */
    public Result makeTrainCheck(String group, String consist) {
        String c = required(consist);
        MakeTrainRules r = makeTrainScreen(group);
        r.typeConsist(c);
        r.leaveConsist();
        return result(MAKE_TRAIN, r::shown, List.of(), null);
    }

    /** VHMT01I: consist, in-service date and time and up to 10 cars typed, then Create */
    public Result makeTrain(String group, String consist, String date, String time, List<String> cars, Map<String, Boolean> answers) {
        String c = required(consist);
        if (cars != null && cars.size() > 10) throw new InvalidRequestException("At most 10 cars.");
        MakeTrainRules r = makeTrainScreen(group);
        r.typeConsist(c);
        r.leaveConsist();
        r.typeDate(text(date));
        r.typeTime(text(time));
        if (cars != null) for (int i = 0; i < cars.size(); i++) {
            if (cars.get(i) != null && !cars.get(i).isBlank()) r.typeCar(i + 1, cars.get(i).strip());
        }
        r.create();                                                     // VHMT01I asks no questions: answers are not used
        return result(MAKE_TRAIN, r::shown, List.of(), null);
    }

    private MakeTrainRules makeTrainScreen(String group) {
        MakeTrainRules r = new MakeTrainRules(new Calls(backend), clock, group == null ? "" : group, terminal);
        r.open();
        return r;
    }

    /** VHCM01I: the train to combine into, and the train and its before/after position: the cars of both */
    public Result combineList(String group, String combineTrain, String train, String beforeAfter) {
        CombineTrainRules r = combineScreen(group, combineTrain, train, beforeAfter);
        return result(COMBINE, r::shown, List.of(), null);
    }

    /** VHCM01I opened, the combine train typed and left (COM-TRAIN), the train and before/after typed, before/after left (LIST) */
    private CombineTrainRules combineScreen(String group, String combineTrain, String train, String beforeAfter) {
        String c = required(combineTrain);
        CombineTrainRules r = new CombineTrainRules(new Calls(backend), clock, group == null ? "" : group, terminal);
        r.open();
        r.typeCombineTrain(c);
        r.leaveCombineTrain();
        r.typeTrain(text(train));
        r.typeBeforeAfter(text(beforeAfter));
        r.leaveBeforeAfter();
        return r;
    }

    /** VHCM01I: the trains listed, the new train number, out-of-service time and location typed, then Combine */
    public Result combine(String group, String combineTrain, String train, String beforeAfter, String newTrain, String time, String location,
                          Map<String, Boolean> answers) {
        CombineTrainRules r = combineScreen(group, combineTrain, train, beforeAfter);
        r.typeNewTrain(text(newTrain));
        r.typeTime(text(time));
        r.typeLocation(text(location));
        r.combine();                                                    // VHCM01I asks no questions: answers are not used
        return result(COMBINE, r::shown, List.of(), null);
    }

    /** VHCT01I: the screen as it opens (VHCT01IS-INIT: the revenue date) */
    public Result clearStart(String group) {
        ClearTrainRules r = clearScreen(group, null);
        return clearResult(r);
    }

    /** VHCT01I: consist, out-of-service time, yard and made-in-error typed, then Clear Train */
    public Result clear(String group, String consist, String time, String yard, String madeInError, Map<String, Boolean> answers) {
        String c = required(consist);
        ClearTrainRules r = clearScreen(group, answers);
        r.typeConsist(c);
        if (time != null) r.typeTime(time);
        r.typeYard(text(yard));
        r.typeMadeInError(text(madeInError));
        r.clearTrain();
        return clearResult(r);
    }

    /** VHCT01I opened from the vehicle menu: the menu's tables (VH01A01) loaded first, then INIT */
    private ClearTrainRules clearScreen(String group, Map<String, Boolean> answers) {
        ClearTrainRules r = new ClearTrainRules(new Calls(backend), clock, group == null ? "" : group, terminal);
        if (answers != null) answers.forEach(r::answer);
        r.menuTables();
        r.open();
        return r;
    }

    private static Result clearResult(ClearTrainRules r) {
        List<String> q = r.question();
        return result(CLEAR, r::shown, r.notices(), q == null ? null : new Question(q.get(0), q.get(1)));
    }

    /** VHCC01I: the consist typed (VHCC01IS-TEXT): its cars */
    public Result changeList(String group, String consist) {
        String c = required(consist);
        ChangeConsistRules r = changeScreen(group);
        r.typeConsist(c);
        r.leaveConsist();
        return result(CHANGE, r::shown, List.of(), null);
    }

    /** VHCC01I: the consist listed, the new car numbers typed (blank keeps a car), then Update */
    public Result change(String group, String consist, List<String> newCars, Map<String, Boolean> answers) {
        String c = required(consist);
        if (newCars != null && newCars.size() > 10) throw new InvalidRequestException("At most 10 cars.");
        ChangeConsistRules r = changeScreen(group);
        r.typeConsist(c);
        r.leaveConsist();
        if (newCars != null) for (int i = 0; i < newCars.size(); i++) {
            if (newCars.get(i) != null && !newCars.get(i).isBlank()) r.typeNewCar(i + 1, newCars.get(i).strip());
        }
        r.update();                                                     // VHCC01I asks no questions: answers are not used
        return result(CHANGE, r::shown, List.of(), null);
    }

    private ChangeConsistRules changeScreen(String group) {
        ChangeConsistRules r = new ChangeConsistRules(new Calls(backend), clock, group == null ? "" : group, terminal);
        r.open();
        return r;
    }

    /** VHTS01I: each from/to pair added to the swap list (Swap Consists), then Update */
    public Result swap(String group, List<List<String>> pairs, boolean update, Map<String, Boolean> answers) {
        if (pairs == null || pairs.isEmpty()) throw new InvalidRequestException("At least one from / to consist pair is required.");
        SwapRules r = new SwapRules(new Calls(backend), clock, group == null ? "" : group, terminal);
        r.open();
        for (List<String> p : pairs) {
            r.typeFrom(p.isEmpty() ? "" : text(p.get(0)));
            r.typeTo(p.size() < 2 ? "" : text(p.get(1)));
            r.swap();
        }
        if (update) r.update();
        return new Result(r.message(), List.of(), null, fields("from", r.from(), "to", r.to()), List.of(), r.swaps());
    }

    /** VHSC01I: the consist typed (VHSC01IS-ORG-CON): its cars */
    public Result splitList(String group, String consist) {
        String c = required(consist);
        SplitRules r = splitScreen(group);
        r.typeConsist(c);
        r.leaveConsist();
        return splitResult(r);
    }

    /** VHSC01I: the consist listed, the new consists typed, the split car (3..9) chosen, split time and location typed, then Update */
    public Result split(String group, String consist, int atCar, String leftConsist, String rightConsist, String splitTime, String splitLocation,
                        Map<String, Boolean> answers) {
        if (atCar < 3 || atCar > 9) throw new InvalidRequestException("The split car is car 3 to 9.");
        String c = required(consist);
        SplitRules r = splitScreen(group);
        r.typeConsist(c);
        r.leaveConsist();
        r.typeLeft(text(leftConsist));                                  // the split car button needs both new consist numbers
        r.typeRight(text(rightConsist));
        r.splitAt(atCar);
        r.typeSplitTime(text(splitTime));
        r.typeSplitLocation(text(splitLocation));
        r.update();
        return splitResult(r);
    }

    private SplitRules splitScreen(String group) {
        SplitRules r = new SplitRules(new Calls(backend), clock, group == null ? "" : group, terminal);
        r.open();
        return r;
    }

    /** what VHSC01I shows: its boxes by the SPLIT spec, and an XXM0I box per time it opened (the message as it ends) */
    private Result splitResult(SplitRules r) {
        List<String> notices = new ArrayList<>();
        String code = r.messageCode();
        for (int i = 0; i < r.notices(); i++) if (!code.isBlank()) notices.add(messages.resolve(code, r.messageInserts()).text());
        return result(SPLIT, r::shown, notices, null);
    }

    // ---- helpers -------------------------------------------------------------------------------------------------

    private static String required(String consist) {
        String c = consist == null ? "" : consist.strip();
        if (c.isEmpty()) throw new InvalidRequestException("A consist number is required.");
        return c;
    }

    private static String text(String v) {
        return v == null ? "" : v.strip();
    }

    /** a screen's result: its single fields and its car table (rows with something in them), read by widget name */
    private static Result result(Spec spec, java.util.function.Function<String, String> shown, List<String> notices, Question question) {
        Map<String, String> f = new LinkedHashMap<>();
        spec.fields().forEach((k, w) -> f.put(k, shown.apply(w)));
        List<Map<String, String>> cars = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            Map<String, String> row = new LinkedHashMap<>();
            boolean any = false;
            for (var c : spec.columns().entrySet()) {
                String val = i < c.getValue().size() ? shown.apply(c.getValue().get(i)) : "";
                row.put(c.getKey(), val);
                any |= !val.isEmpty();
            }
            if (any) { row.put("position", String.valueOf(i + 1)); cars.add(row); }
        }
        return new Result(shown.apply(spec.message()), notices, question, f, cars, List.of());
    }
}
