package com.bart.maris.middleware.domain.yardtracking;

import com.bart.maris.middleware.domain.InvalidRequestException;
import com.bart.maris.middleware.domain.common.LegacyBackend;
import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.rules.Backend;
import com.bart.maris.rules.Egl;
import com.bart.maris.rules.yardtracking.ForceClearRules;
import com.bart.maris.rules.yardtracking.PseudoCorrectionRules;
import java.util.List;
import java.util.Locale;

/**
 * In-service trains: old VHYT52I (pseudo correction: the in-service trains of a dispatch location, VHYT52A, and the
 * request to retrieve a train's cars into the pseudo track, VHYT52B) and VHYT54I (force clear a train to a location:
 * VHYT54A, VHYT54B, then the message VHYT54C). The rules are in {@link PseudoCorrectionRules} and
 * {@link ForceClearRules}; programs go through the legacy layer.
 */
public class YardTrackingTrainsService {
    private final Backend backend;
    private final String terminal;

    public YardTrackingTrainsService(LegacyProgramService legacy, String terminal) {
        this.backend = new LegacyBackend(legacy);
        this.terminal = terminal == null ? "" : terminal;
    }

    /** one listed train: consist (CON-NO-D), its cars with orientation marks (CAR-01..10), status and the no-cars mark */
    public record Train(String consist, List<String> cars, String status, String noCars) {}

    /** @param yardChoosable the dispatch location can be chosen (opened from VH001I); otherwise it is the caller's yard */
    public record Trains(String yard, boolean yardChoosable, List<Train> trains, String message) {}

    public record Result(String message, List<Train> trains) {}

    private static String yard(String y) {
        return y == null ? "" : y.strip().toUpperCase(Locale.ROOT);
    }

    /** opens VHYT52I (VHYT52A_INIT) and, with a location, lists it (VHYT52A_LIST) */
    private PseudoCorrectionRules open(String yard, String whichGui, String group) {
        PseudoCorrectionRules r = new PseudoCorrectionRules(backend);
        r.passed(yard(yard), whichGui == null ? "" : whichGui, group == null ? "" : group);
        r.init();
        return r;
    }

    private static void listLocation(PseudoCorrectionRules r, String location) {
        if (location != null && !location.isBlank()) r.list(yard(location));
    }

    /**
     * VHYT52A_INIT (opening, the caller's yard) or, with {@code location}, VHYT52A_LIST (List for a chosen dispatch location)
     */
    public Trains trains(String yard, String whichGui, String location, String group) {
        PseudoCorrectionRules r = open(yard, whichGui, group);
        boolean choosable = r.locationChoosable();
        listLocation(r, location);
        return new Trains(yard(yard), choosable, trains(r), message(r));
    }

    /** VHYT52IS-SEL-ITEM then VHYT52A-RETRIEVE for the selected row (1-based, as listed by {@link #trains}) */
    public Result retrieve(String yard, String whichGui, String location, int row, String group) {
        PseudoCorrectionRules r = open(yard, whichGui, group);
        listLocation(r, location);
        if (row < 1 || row > r.trains().size()) throw new InvalidRequestException(
                message(r).isBlank() ? "Select one of the listed trains." : message(r));
        r.select(row);
        r.retrieve();
        return new Result(message(r), trains(r));
    }

    private static String message(PseudoCorrectionRules r) {
        return Egl.fit(r.message(), 105);
    }

    private static List<Train> trains(PseudoCorrectionRules r) {
        return r.trains().stream().map(t -> new Train(t.consist(), t.cars(), t.status(), t.noCars())).toList();
    }

    /** VHYT54-FORCE: checks the train and the location, then sends the force-clear message; returns the screen's message */
    public String forceClear(String train, String location, String group) {
        return new ForceClearRules(backend, group == null ? "" : group, terminal)
                .force(train == null ? "" : train.strip(), location == null ? "" : location.strip());   // as typed, like the old text boxes
    }
}
