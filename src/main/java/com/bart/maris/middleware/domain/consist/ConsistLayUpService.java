package com.bart.maris.middleware.domain.consist;

import com.bart.maris.middleware.domain.InvalidRequestException;
import com.bart.maris.middleware.domain.LegacyBusinessException;
import com.bart.maris.middleware.domain.common.LegacyBackend;
import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.middleware.legacy.control.MessageResolver;
import com.bart.maris.middleware.legacy.control.XdControl;
import com.bart.maris.rules.consist.Calls;
import com.bart.maris.rules.consist.LayUpRules;
import java.time.Clock;
import java.util.List;

/**
 * Lay up a train (old VHLT01I): the yards the user group may use (VHLT010) and the default one (VHLT020), a yard's
 * storage tracks (VHLT011), the train check when the consist is typed (VHLT009, VHLT021, VHLT022), and the lay-up itself
 * (VHLT01IS-PROCESS and the groups its triggers run, which write through VHLT012, VHLT017 and VHLT018).
 *
 * <p>The rules are the old screen's statement groups translated in {@link LayUpRules}; the messages are the ones those
 * groups put in VHLT01IW-TIME-MSG / VHLT01IW-CON-MSG. Each call replays the old screen from its opening, as the old
 * window kept everything between the train check and the lay-up.
 */
public final class ConsistLayUpService {
    static final String SCREEN = "VHLT01I";

    private final LegacyProgramService legacy;
    private final MessageResolver messages;
    private final Clock clock;
    private final String terminal;

    public ConsistLayUpService(LegacyProgramService legacy, MessageResolver messages, Clock clock, String terminal) {
        this.legacy = legacy;
        this.messages = messages;
        this.clock = clock;
        this.terminal = terminal == null ? "" : terminal;
    }

    public record Options(List<String> yards, String yard, String time, String revenueDate) {}

    public record Train(String consist, boolean layUp, String pseudoConsist, String message) {}

    public record Result(String message) {}

    /** VHLT01IS-INIT: the yards, the user group's yard and the current time */
    public Options options(String userGroup) {
        LayUpRules r = open(userGroup);
        return new Options(r.yards(), r.defaultYard(), r.timeShown(), r.revenueDate());
    }

    /** VHLT01IS-LOC: a yard's transfer / storage tracks */
    public List<String> tracks(String userGroup, String yard) {
        LayUpRules r = open(userGroup);
        yard(r, yard);
        return r.tracks();
    }

    /** VHLT01IS-TRAIN (Text1 losing focus): whether the train may be laid up, and the old message when not */
    public Train train(String userGroup, String consist) {
        return train(open(userGroup), consist);
    }

    /** VHLT01IS-PROCESS (Lay-up Train): the checks, then the lay-up; the old message either way */
    public Result layUp(String userGroup, String yard, String track, String consist, String time) {
        LayUpRules r = open(userGroup);
        yard(r, yard);
        r.chooseTrack(track == null ? "" : track.strip());
        Train t = train(r, consist);
        if (!t.layUp()) throw new InvalidRequestException(t.message());          // the old Lay-up button stays disabled
        r.typeTime(time == null ? null : time.strip());
        r.typePseudo(t.pseudoConsist());
        r.layUp();
        failure(r);
        return new Result(r.message());
    }

    private LayUpRules open(String userGroup) {
        LayUpRules r = new LayUpRules(new Calls(new LegacyBackend(legacy)), clock);
        r.open(userGroup == null ? "" : userGroup, terminal);
        failure(r);
        return r;
    }

    /** Drop-down_List1's selectedItem is bound to YARD-LOC and YRD-TRKG-YRD; choosing it presses Push_Button3 (VHLT01IS-LOC) */
    private void yard(LayUpRules r, String yard) {
        r.chooseYard(yard == null ? "" : yard.strip());
        failure(r);
    }

    private Train train(LayUpRules r, String consist) {
        String c = consist == null ? "" : consist.strip();
        r.typeConsist(c);
        failure(r);
        return new Train(c, r.layUpEnabled(), r.pseudo(), r.message());
    }

    /** a program that failed: the old screen's message box (XXMESSAGE from XDCONTROL) */
    private void failure(LayUpRules r) {
        fail(SCREEN, r.failureCode(), r.failureInserts(), messages);
    }

    static void fail(String screen, String code, List<String> ins, MessageResolver messages) {
        if (code.isBlank()) return;
        XdControl c = new XdControl(code, ins, 12, 0, false, false, "", "", "");
        throw new LegacyBusinessException(screen, c, messages.resolve(code, ins));
    }
}
