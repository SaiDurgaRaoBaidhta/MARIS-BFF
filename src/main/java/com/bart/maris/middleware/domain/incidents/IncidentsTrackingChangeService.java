package com.bart.maris.middleware.domain.incidents;

import com.bart.maris.middleware.domain.InvalidRequestException;
import com.bart.maris.middleware.domain.common.EglTexts;
import com.bart.maris.middleware.domain.common.LegacyBackend;
import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.middleware.legacy.control.MessageResolver;
import com.bart.maris.rules.Backend;
import com.bart.maris.rules.incidents.TrackingChangeRules;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Vehicle tracking change incident (old VHCI02I): list a car's incidents for one of seven actions (car status GO / NO GO
 * / PM / USABLE, defer, delete, error NO GO, undelete, force close, move to another car), mark the incidents to change,
 * and apply the action.
 * <p>
 * The rules are in {@link TrackingChangeRules}; programs go through the legacy layer. They are taken in the order the
 * old screen takes them: pick the action, pick the status, type the car, List, then Change. A change rebuilds the list
 * first without calling the programs that write (the old list for DI / UD / DF / FC resets a pseudo consist through
 * VHINXB), so nothing is written twice. The choices and the opening screen of "Maint Actions" are the screen's own texts.
 */
public final class IncidentsTrackingChangeService {
    static final String SCREEN = "VHCI02I";
    private static final int ACTIONS = 7;

    private final Backend backend;
    private final MessageResolver messages;
    private final Clock clock;
    private final String terminal;
    private final List<String> actions, statuses;
    private final String maintenanceFrom;
    private final Set<String> writers;

    public IncidentsTrackingChangeService(LegacyProgramService legacy, MessageResolver messages, EglTexts t, Clock clock, String terminal, Set<String> writers) {
        this.backend = new LegacyBackend(legacy);
        this.messages = messages;
        this.clock = clock;
        this.terminal = terminal;
        this.writers = writers;
        actions = t.items(SCREEN, "rbtActions");
        statuses = t.items(SCREEN, "ddlStatus");
        maintenanceFrom = t.assigned("VHCI02IS-OPN-VM", "MRSVehicleIncident", "PASS-FROM-GUI", null);
        if (actions.size() != ACTIONS) throw new IllegalStateException(SCREEN + " has " + actions.size() + " actions");
    }

    /** {@code maintenanceFrom}: what "Maint Actions" passes to VHVM11I as the opening screen (VHCI02IS-OPN-VM) */
    public record Options(String date, String time, List<String> actions, List<String> statuses, String defaultStatus, boolean canChangeLocation,
                          String maintenanceFrom) {}

    public record Row(String incident, String eventType, String eventSubType, String status, String type, String date, String symptom, String change) {}

    /** what the user chose: action 1..7 (as listed), the status for action 1, and the car */
    public record ListRequest(int action, String status, String car) {}

    /** {@code changeEnabled}: whether the old screen leaves Change enabled after this list (VHCI01IW-TRIGGER ENABLE- / DISABLE-CHANGE) */
    public record Listing(String message, String currentStatus, String heading, List<Row> rows, boolean changeEnabled) {}

    /** a change: the list's choices, the CHANGE value typed for each incident, and the fields below the list */
    public record ChangeRequest(int action, String status, String car, Map<String, String> changes, String date, String time, String narrative,
                                String pmLocation, String pmTeam, String selected) {}

    public record Result(String message, String currentStatus, Listing listing) {}

    /** the screen opened (VHCI01IS-INIT) */
    private TrackingChangeRules open(String group) {
        TrackingChangeRules s = new TrackingChangeRules(backend, () -> LocalDateTime.now(clock), group == null ? "" : group, terminal);
        s.init();
        return s;
    }

    /** VHCI01IS-INIT: the backend's date and time (VHCI02G), the choices, the status VHCI01IS-CAR-STAT picks, and VHCI02B's location right */
    public Options options(String group) {
        TrackingChangeRules s = open(group);
        String date = s.date(), time = s.time();
        s.chooseAction(1);
        return new Options(date, time, actions, statuses, s.status(), s.locationChangeable(), maintenanceFrom);
    }

    /** the old order: action (VHCI01IS-CAR-STAT), status (VHCI01IS-CHK-PM), car, List (VHCI01IS-LIST and the action's list) */
    private static void list(TrackingChangeRules s, int action, String status, String car) {
        if (action < 1 || action > ACTIONS) action = 0;
        s.chooseAction(action);
        if (action == 1) s.chooseStatus(status == null ? "" : status.strip().toUpperCase(Locale.ROOT));
        s.typeCar(car == null ? "" : car.strip());
        s.listIncidents();
    }

    private static boolean move(int action) {
        return action == 7;
    }

    private Listing listing(TrackingChangeRules s, int action) {
        long count = s.count(action);
        List<Row> rows = new ArrayList<>();
        for (long i = 1; i <= count; i++) {
            TrackingChangeRules.Row r = s.row(move(action), i);
            if (r.incident().isBlank()) continue;
            rows.add(new Row(r.incident(), r.eventType(), r.eventSubType(), r.status(), r.type(), r.date(), r.symptom(), r.change()));
        }
        return new Listing(message(s), s.vehicleStatus(), s.heading(), rows, s.changeEnabled());
    }

    /** the screen's message, or the catalog message a failed program left in XXMESSAGE */
    private String message(TrackingChangeRules s) {
        String m = s.message().strip();
        if (!m.isEmpty()) return m;
        String code = s.messageCode().strip();
        if (code.isEmpty()) return "";
        MessageResolver.Message r = messages.resolve(code, List.of(s.messageInsert(1), s.messageInsert(2), s.messageInsert(3)));
        return r == null || r.text() == null ? code : r.text();
    }

    /** List Incds */
    public Listing list(ListRequest r, String group) {
        TrackingChangeRules s = open(group);
        list(s, r.action(), r.status(), r.car());
        return listing(s, r.action());
    }

    /** Change: the list rebuilt (no writes), the typed CHANGE values put on its rows, then VHCI02IS-VALIDAT2 and the action's change */
    public Result change(ChangeRequest r, String group) {
        TrackingChangeRules s = open(group);
        s.replay(writers);
        list(s, r.action(), r.status(), r.car());
        s.replay(Set.of());
        String before = message(s);
        Listing listed = listing(s, r.action());
        if (!listed.changeEnabled()) throw new InvalidRequestException(before.isEmpty() ? "Change is not available for this car and action." : before);
        long count = s.count(r.action());
        int selected = 0;
        for (int i = 1; i <= count; i++) {
            String incident = s.row(move(r.action()), i).incident().strip();
            if (r.changes() != null && r.changes().containsKey(incident)) s.typeChange(move(r.action()), i, r.changes().get(incident).strip().toUpperCase(Locale.ROOT));
            if (incident.equals(r.selected() == null ? "" : r.selected().strip())) selected = i;
        }
        s.select(selected);
        if (r.date() != null) s.typeDate(r.date().strip());
        if (r.time() != null) s.typeTime(r.time().strip());
        s.typeDetails(r.narrative() == null ? "" : r.narrative(), r.pmLocation() == null ? "" : r.pmLocation().strip().toUpperCase(Locale.ROOT),
                r.pmTeam() == null ? "" : r.pmTeam().strip().toUpperCase(Locale.ROOT));
        s.change();
        return new Result(message(s), s.vehicleStatus(), listing(s, r.action()));
    }
}
