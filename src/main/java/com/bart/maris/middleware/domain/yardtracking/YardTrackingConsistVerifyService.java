package com.bart.maris.middleware.domain.yardtracking;

import com.bart.maris.middleware.domain.common.LegacyBackend;
import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.rules.Backend;
import com.bart.maris.rules.yardtracking.ConsistVerifyRules;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Verify / reset a pseudo train (old VHYT12I, opened from the car move window with the track and positions of the cars
 * picked). The rules are in {@link ConsistVerifyRules}, run in the order the old window ran them: VHYT12IS-INIT and
 * VHYT12IS-LOAD-CARS when it opens (VHYT12A, VHYT12C per car, then the checks); Verify runs VHYT12IS-VALID-CON (VHYT12B,
 * then VHYT12IS-VERIFY: VHYT12A again and, when nothing moved, VHYT12D writes the train); Reset runs VHYT12IS-RESET-CON
 * (VHYT12E). The old message boxes become questions the caller answers and sends back: the request is replayed from the
 * opening with the answers given (the opening only reads).
 */
public class YardTrackingConsistVerifyService {
    /** the boxes that ask Yes/No: answer key -> box */
    private static final Map<String, String> QUESTIONS = Map.of("carsInConsist", ConsistVerifyRules.CARS_IN_CON, "override", ConsistVerifyRules.CON_HAS_CARS);
    /** the boxes' titles and their own texts (CON-HAS-CARS shows VHYT12IW-MSG.PROMPT-MSG) */
    private static final Map<String, String> TITLES = Map.of(
            ConsistVerifyRules.CON_HAS_CARS, "Consist number has already been identified",
            ConsistVerifyRules.CARS_IN_CON, "Cars identified on other Pseudo Train",
            ConsistVerifyRules.CAR_ERROR, "INVALID CAR(S)",
            ConsistVerifyRules.CAR_MOVED, "CAR(S) HAVE MOVED");
    private static final Map<String, String> TEXTS = Map.of(
            ConsistVerifyRules.CARS_IN_CON, "Cars have already been identified on other Pseudo Trains. Do you want to override the train number? Yes to override. No to return to Yard Detail",
            ConsistVerifyRules.CAR_ERROR, "Cars are not valid. Please return to Yard Detail and re-select cars.",
            ConsistVerifyRules.CAR_MOVED, "Pseudo Train not created. Cars have moved. Please return to Yard Detail Gui and re-select cars.");
    /** a box's button that clicks Return, which closes the window */
    private static final Set<String> CLOSERS = Set.of(ConsistVerifyRules.CAR_MOVED + ".okYesRetry", ConsistVerifyRules.CARS_IN_CON + ".noAbort",
            ConsistVerifyRules.CON_HAS_CARS + ".noAbort");

    /** the values the car move window passes in (VHYT12IW-PASSVALUE) */
    public record Pass(String yard, String track, int fromPosition, int toPosition, String userGroup, String terminal) {}

    /** one car as the window shows it: the car with its orientation marks, colour, the consist it is in, location, home yard */
    public record Car(int position, String car, String colour, String consist, String consistColour, String location, String homeYard) {}

    /** a Yes/No question the old window asked (key to answer with, title and text) */
    public record Question(String key, String title, String text) {}

    /**
     * the window after the request: the cars, the train number typed, the message, the buttons' state, an open question
     * (null: none), a notice the old window showed in a box (null: none), and whether the window closed (No / cars moved)
     */
    public record State(List<Car> cars, String consist, String message, boolean verifyEnabled, boolean resetEnabled, Question question,
                        String notice, boolean closed) {}

    private final Backend backend;
    private final String terminal;

    public YardTrackingConsistVerifyService(LegacyProgramService legacy, String terminal) {
        this.backend = new LegacyBackend(legacy);
        this.terminal = terminal;
    }

    /** the window as it opens (VHYT12IS-INIT, VHYT12IS-LOAD-CARS) and after the opening questions answered */
    public State open(Pass pass, Map<String, String> answers) {
        return start(pass, answers).state();
    }

    /** Verify: VHYT12IS-VALID-CON with the train number typed (and the questions answered) */
    public State verify(Pass pass, String consist, Map<String, String> answers) {
        Run r = start(pass, answers);
        if (r.stopped() || !r.rules.verifyEnabled()) return r.state();       // the old Verify button is disabled: nothing happens
        String c = consist == null ? "" : consist.strip();
        // Text2 also feeds CON-NO-X (the number the range check reads); text that is not a number leaves it 0
        r.step(() -> r.rules.validCon(c, c.matches("\\d{1,3}") ? Integer.parseInt(c) : 0));
        return r.state();
    }

    /** Reset: VHYT12IS-RESET-CON (VHYT12E takes the cars off their train) */
    public State reset(Pass pass, Map<String, String> answers) {
        Run r = start(pass, answers);
        if (r.stopped() || !r.rules.resetEnabled()) return r.state();        // the old Reset button is disabled: nothing happens
        r.step(r.rules::resetCon);
        return r.state();
    }

    private Run start(Pass pass, Map<String, String> answers) {
        String group = pass.userGroup() == null ? "" : pass.userGroup();
        String term = pass.terminal() == null || pass.terminal().isBlank() ? terminal : pass.terminal();
        ConsistVerifyRules rules = new ConsistVerifyRules(backend, nz(pass.yard()), nz(pass.track()), pass.fromPosition(), pass.toPosition(), group,
                term == null ? "" : term);
        Run r = new Run(rules, answers == null ? Map.of() : answers);
        r.step(rules::init);
        r.step(rules::loadCars);
        return r;
    }

    private static String nz(String s) {
        return s == null ? "" : s.strip();
    }

    /** one replay: runs groups, answers the boxes they open with the answers given, stops at the first unanswered one */
    private static final class Run {
        final ConsistVerifyRules rules;
        final Map<String, String> answers;
        Question question;
        String notice;
        boolean closed;

        Run(ConsistVerifyRules rules, Map<String, String> answers) {
            this.rules = rules;
            this.answers = answers;
        }

        boolean stopped() {
            return question != null || closed;
        }

        void step(Supplier<List<String>> group) {
            if (stopped()) return;
            for (String box : group.get()) {
                if (stopped()) return;
                String key = QUESTIONS.entrySet().stream().filter(e -> e.getValue().equals(box)).map(Map.Entry::getKey).findFirst().orElse(null);
                if (key == null) {                                             // an OK box: its text, and Return when OK closes
                    notice = TEXTS.getOrDefault(box, "");
                    if (CLOSERS.contains(box + ".okYesRetry")) closed = true;
                    continue;
                }
                String a = answers.getOrDefault(key, "");
                if (a.equalsIgnoreCase("yes")) {
                    step(box.equals(ConsistVerifyRules.CARS_IN_CON) ? rules::validOrGroup : rules::verifyGroup);
                } else if (a.equalsIgnoreCase("no")) {
                    closed = CLOSERS.contains(box + ".noAbort");
                } else {
                    question = new Question(key, TITLES.getOrDefault(box, ""), text(box));
                }
            }
        }

        String text(String box) {
            return box.equals(ConsistVerifyRules.CON_HAS_CARS) ? rules.promptMessage() : TEXTS.getOrDefault(box, "");
        }

        State state() {
            List<Car> cars = rules.cars().stream().map(c -> new Car(c.position(), c.car(), c.colour(), c.consist(), c.consistColour(), c.location(),
                    c.homeYard())).toList();
            return new State(cars, rules.consist(), rules.finalMessage(), rules.verifyEnabled(), rules.resetEnabled(), question, notice, closed);
        }
    }

    /** the programs the window calls that write (never called when only opening) */
    public static final List<String> WRITERS = List.of("VHYT12D", "VHYT12E");
}
