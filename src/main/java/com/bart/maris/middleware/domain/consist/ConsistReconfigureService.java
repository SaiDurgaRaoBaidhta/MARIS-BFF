package com.bart.maris.middleware.domain.consist;

import com.bart.maris.middleware.domain.InvalidRequestException;
import com.bart.maris.middleware.domain.common.LegacyBackend;
import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.middleware.legacy.control.MessageResolver;
import com.bart.maris.rules.consist.Calls;
import com.bart.maris.rules.consist.ReconfigureRules;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

/**
 * Reconfigure a train (old VHTR01I, with its confirmation window VHTR02I): Build-Up joins an in-service train and a pseudo
 * train, Service Reduction splits cars off an in-service train (the split buttons between its cars). The train check
 * (VHTR011), the pseudo train (VHTR014), the split checks (VHSC2A1, VHTS2A3, VHTR015) and the reconfiguration itself
 * (VHTR01IS-RECONFIG, then VHTR01IS-CONT-REC once VHTR02I answers Yes; it writes through VHTR016, VHLT017 and VHLT018).
 *
 * <p>The rules are the old screen's statement groups translated in {@link ReconfigureRules}. Each call replays the window
 * from its opening with the user's steps (the old window kept them), so the page sends them all.
 */
public final class ConsistReconfigureService {
    /** VHTR02I's question (its Label1 and Label2) and its Yes button's answer */
    static final String QUESTION = "Verify reconfiguration is correct, Press'Yes' to apply changes, 'No' to make additional changes.";
    static final String YES = "Yes";
    /** the split buttons: the car position each one sends (pbtSplitButtonN clicked -&gt; CAR-POS), and the one running MOVE-LR */
    static final List<Integer> SPLITS = List.of(3, 4, 5, 6, 7, 8, 9);
    static final int MOVE_LR = 4;

    private final LegacyProgramService legacy;
    private final MessageResolver messages;
    private final Clock clock;
    private final String terminal;

    public ConsistReconfigureService(LegacyProgramService legacy, MessageResolver messages, Clock clock, String terminal) {
        this.legacy = legacy;
        this.messages = messages;
        this.clock = clock;
        this.terminal = terminal == null ? "" : terminal;
    }

    /**
     * the user's steps on the window, in the order the old screen takes them
     *
     * @param action       1 = Build-Up, 2 = Service Reduction (the radio buttons; the window opens on 2)
     * @param consist      the in-service train (Text1)
     * @param leftConsist  Build-Up: the left consist (txtLeftCon)
     * @param rightConsist Build-Up: the right consist (txtRightCon)
     * @param pseudo       Build-Up: the new pseudo train (txtLeftCon6; null = as the screen fills it)
     * @param splits       Service Reduction: the split buttons pressed, by the car position they send
     */
    public record Steps(int action, String consist, String leftConsist, String rightConsist, String pseudo, List<Integer> splits) {}

    public record Consist(String consist, List<String> cars) {}

    public record State(List<String> cars, Consist left, Consist right, String newPseudo, boolean reconfigure, boolean split,
                        boolean pseudoEnabled, String message) {}

    public record Options(List<String> yards, String time, List<Integer> splitPositions) {}

    /** the answer: done (the old message), or VHTR02I's question when the user has not confirmed yet */
    public record Result(String message, String question) {}

    /** VHTR01IS-INIT: the yards and the current time; the split buttons' car positions */
    public Options options(String userGroup) {
        ReconfigureRules r = open(userGroup);
        return new Options(r.yards(), r.timeShown(), SPLITS);
    }

    /** VHTR01IS-LOC: a yard's transfer / storage tracks */
    public List<String> tracks(String userGroup, String yard) {
        ReconfigureRules r = open(userGroup);
        yard(r, yard);
        return r.tracks();
    }

    /** the window after the user's steps: the trains, the message and which buttons are enabled */
    public State state(String userGroup, Steps steps) {
        ReconfigureRules r = open(userGroup);
        steps(r, steps);
        return state(r);
    }

    /** Reconfigure: VHTR01IS-RECONFIG; when it asks (VHTR02I) and confirmed, VHTR01IS-CONT-REC with VHTR02I's Yes */
    public Result reconfigure(String userGroup, Steps steps, String yard, String track, String time, boolean confirmed) {
        ReconfigureRules r = open(userGroup);
        steps(r, steps);
        if (!r.reconfigureEnabled()) throw new InvalidRequestException(r.message());   // the old Reconfigure button is disabled
        yard(r, yard);
        r.chooseTrack(track == null ? "" : track.strip());
        r.typeTime(time == null ? null : time.strip());
        r.reconfigure();
        failure(r);
        if (!r.asksToConfirm()) return new Result(r.message(), null);
        if (!confirmed) return new Result(r.message(), QUESTION);
        r.confirm(YES);
        failure(r);
        return new Result(r.message(), null);
    }

    private ReconfigureRules open(String userGroup) {
        ReconfigureRules r = new ReconfigureRules(new Calls(new LegacyBackend(legacy)), clock);
        r.open(userGroup == null ? "" : userGroup, terminal);              // aboutToOpenWidget presses Clear (Service Reduction)
        failure(r);
        return r;
    }

    /** Drop-down_List1's selectedItem is bound to YARD-LOC and YRD-TRKG-YRD; choosing it presses Push_Button4 (VHTR01IS-LOC) */
    private void yard(ReconfigureRules r, String yard) {
        r.chooseYard(yard == null ? "" : yard.strip());
        failure(r);
    }

    private void steps(ReconfigureRules r, Steps st) {
        if (st.action() != 2) r.chooseAction(st.action());
        r.typeConsist(st.consist() == null ? "" : st.consist().strip());      // Text1 losing focus
        failure(r);
        if (st.action() == 1) {
            r.typeLeftRight(st.leftConsist() == null ? "" : st.leftConsist().strip(), st.rightConsist() == null ? "" : st.rightConsist().strip());
            r.typePseudo(st.pseudo() == null ? null : st.pseudo().strip());   // txtLeftCon6 losing focus
            failure(r);
        }
        for (int pos : st.splits() == null ? List.<Integer>of() : st.splits()) {
            if (!SPLITS.contains(pos)) throw new InvalidRequestException("There is no split button at car position " + pos + ".");
            r.split(pos, pos == MOVE_LR);
            failure(r);
        }
    }

    private static State state(ReconfigureRules r) {
        return new State(cars(r.trainCars()), new Consist(r.leftConsist(), cars(r.leftCars())), new Consist(r.rightConsist(), cars(r.rightCars())),
                r.newPseudo(), r.reconfigureEnabled(), r.splitEnabled(), r.pseudoEnabled(), r.message());
    }

    /** the old window's ten car boxes, without their leading blank, up to the last filled one */
    private static List<String> cars(List<String> boxes) {
        List<String> out = new ArrayList<>();
        for (String b : boxes) out.add(b.strip());
        while (!out.isEmpty() && out.get(out.size() - 1).isEmpty()) out.remove(out.size() - 1);
        return out;
    }

    /** a program that failed: the old screen's message box (reported, as the old service did, under VHLT01I) */
    private void failure(ReconfigureRules r) {
        ConsistLayUpService.fail(ConsistLayUpService.SCREEN, r.failureCode(), r.failureInserts(), messages);
    }
}
