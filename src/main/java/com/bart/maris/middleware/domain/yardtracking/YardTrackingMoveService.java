package com.bart.maris.middleware.domain.yardtracking;

import com.bart.maris.middleware.domain.InvalidRequestException;
import com.bart.maris.middleware.domain.common.LegacyBackend;
import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.middleware.legacy.control.MessageResolver;
import com.bart.maris.rules.Backend;
import com.bart.maris.rules.yardtracking.MoveRules;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Moving cars on a track (old VHYT11I "Car Move", opened from the yard maps with a yard, a track and the positions clicked
 * there): the yard and track (VHYT08B), the car types' marks (VHYT08C), the cars (VHYT08A), the "Move to" tracks (VHYT11A),
 * the user group's button access (VH01A02); then position buttons clicked and a button: Move (VHYT11C checks the pseudo
 * trains, VHYT11B moves, writes), Pseudo MT (opens VHYT12I), Reverse (VHYT11F, writes), Fix Order (opens VHYT14I),
 * Orientation (opens VHYT13I), Mve Yrd (opens VHIC03I) and Print (opens VHYT02I). The screen's rules are {@link MoveRules};
 * this service opens the window like the old one, clicks the positions, presses the button and reads the result.
 */
public final class YardTrackingMoveService {
    private static final int SLOTS = 30;
    private static final List<String> ACTIONS = List.of("move", "pseudo-train", "reverse", "fix-order", "orientation", "move-yard", "print");
    /** the colour the old screen paints a selected car (VHYT11IS-POS-1: if CAR-1-COLOR == "YELLOW") */
    private static final String SELECTED = "YELLOW";

    private final Backend backend;
    private final MessageResolver messages;
    private final String terminal;

    public YardTrackingMoveService(LegacyProgramService legacy, MessageResolver messages, String terminal) {
        this.backend = new LegacyBackend(legacy);
        this.messages = messages;
        this.terminal = terminal == null ? "" : terminal;
    }

    /** the colour the old screen paints a selected car */
    public String selectedColor() {
        return SELECTED;
    }

    /** the old window as it opens on a yard and track, then paged forward to {@code page} */
    public YardTrackingMove.Track track(String yard, String subLocation, String toSubLocation, Integer page, String group) {
        return open(yard, subLocation, toSubLocation, page, group).track();
    }

    /** positions clicked on a page, then a button: what the old window does */
    public YardTrackingMove.Result act(YardTrackingMove.Action a, String group) {
        String action = a.action() == null ? "" : a.action().strip().toLowerCase(Locale.ROOT);
        if (!ACTIONS.contains(action)) throw new InvalidRequestException("action is one of " + String.join(", ", ACTIONS));
        Session s = open(a.yard(), a.subLocation(), a.toSubLocation(), a.page(), group);
        for (Integer slot : a.slots() == null ? List.<Integer>of() : a.slots()) {
            if (slot == null || slot < 1 || slot > SLOTS) throw new InvalidRequestException("a position button is 1 to " + SLOTS);
            if (!s.enabled(slot)) throw new InvalidRequestException("position " + slot + " cannot be selected on this track.");
            s.l.click(slot);
        }
        if (a.toSubLocation() != null && !a.toSubLocation().isBlank()) s.chooseTrack(a.toSubLocation().strip().toUpperCase(Locale.ROOT));
        s.l.rules.opened.clear();
        String opens = null, question = null;
        switch (action) {
            case "move" -> {
                if (s.l.move()) {                                                       // the old "un-make the pseudo train(s)?" prompt
                    if (a.confirm() == null) question = s.l.question();
                    else s.l.confirmMove(a.confirm());
                }
            }
            case "pseudo-train" -> s.l.pseudoTrain();
            case "reverse" -> s.l.reverseCars();
            case "fix-order" -> { s.l.fixOrder(); opens = "VHYT14I"; }                 // the window opens after the group, unconditionally
            case "orientation" -> { s.l.orientation(); opens = "VHYT13I"; }
            case "move-yard" -> s.l.moveYard();
            default -> opens = "VHYT02I";
        }
        if (!s.l.rules.opened.isEmpty()) opens = s.l.rules.opened.get(s.l.rules.opened.size() - 1);
        Map<String, Object> with = new LinkedHashMap<>();
        if (opens != null) {
            String yard = s.text("VHYT08IW-PASSVALUE", "YRD_TRKG_YRD"), track = s.text("VHYT08IW-PASSVALUE", "YRD-SUB-LOC");
            switch (opens) {
                case "VHYT12I" -> {                                                   // the values VHYT11I connects into VHYT12IW-PASSVALUE
                    with.put("yrdTrkgYrd", yard);
                    with.put("yrdSubLoc", track);
                    with.put("fromPos", s.l.number("VHYT11IW-PASSVALUE", "FROM-POSITION"));
                    with.put("toPos", s.l.number("VHYT11IW-PASSVALUE", "TO-POSITION"));
                }
                case "VHYT13I" -> {
                    with.put("yrdTrkgYrd", yard);
                    with.put("yrdSubLoc", track);
                    with.put("carNo", s.text("VHYT11IW-PASSVALUE", "FROM-CAR").strip());
                    with.put("posnNo", s.l.number("VHYT11IW-PASSVALUE", "FROM-POSITION"));
                }
                case "VHYT14I" -> {
                    with.put("yrdTrkgYrd", yard);
                    with.put("yrdSubLoc", track);
                    with.put("posnNo", s.l.number("VHYT11IW-PASSVALUE", "FROM-POSITION"));
                }
                case "VHIC03I" -> {
                    for (String f : List.of("FROM-YRD-TRKG-YRD", "TO-YRD-TRKG-YRD", "FROM-YRD-SUB-LOC", "TO-YRD-SUB-LOC", "FROM-CON-NO", "TO-CON-NO")) {
                        with.put(camel(f), s.text("VHIC03IW-PASSVALUE", f));
                    }
                    with.put("fromPosnNo", s.l.number("VHYT11IW-PASSVALUE", "FROM-POSITION"));
                    with.put("toPosnNo", s.l.number("VHYT11IW-PASSVALUE", "TO-POSITION"));
                }
                default -> {
                    with.put("yrdTrkgYrd", yard);
                    with.put("yrdSubLoc", track);
                }
            }
        }
        YardTrackingMove.Track t = s.track();
        return new YardTrackingMove.Result(question != null ? question : t.message(), question, question != null ? null : opens,
                question != null ? Map.of() : with, t);
    }

    private Session open(String yard, String subLocation, String toSubLocation, Integer page, String group) {
        String y = yard == null ? "" : yard.strip().toUpperCase(Locale.ROOT), t = subLocation == null ? "" : subLocation.strip().toUpperCase(Locale.ROOT);
        if (y.isEmpty() || t.isEmpty()) throw new InvalidRequestException("A yard and a track are required.");
        Session s = new Session(new MoveRules(backend));
        s.l.store("VH01A01_DATA", "USER-GROUP", group == null ? "" : group);              // what the opening map connects in
        s.l.store("VH01A01_DATA", "TERM-ID", terminal);
        s.l.store("VHYT08IW-PASSVALUE", "YRD_TRKG_YRD", y);
        s.l.store("VHYT08IW-PASSVALUE", "YRD-SUB-LOC", t);
        s.l.store("VHYT11IW-PASSVALUE", "FROM-YRD-SUB-LOC", t);
        s.l.store("VHYT11IW-PASSVALUE", "TO-YRD-SUB-LOC", toSubLocation == null ? "" : toSubLocation.strip().toUpperCase(Locale.ROOT));
        s.l.open();                                                                     // aboutToOpenWidget, and what it chains
        s.selectTrack();
        int want = page == null || page < 1 ? 1 : page;
        while (s.page < want && s.state("VHYT08IW-TRIGGER", "NXT")) {
            s.l.next();
            s.page++;
        }
        return s;
    }

    private static String camel(String f) {
        StringBuilder b = new StringBuilder();
        boolean up = false;
        for (char c : f.toLowerCase(Locale.ROOT).toCharArray()) {
            if (c == '-' || c == '_') up = true;
            else { b.append(up ? Character.toUpperCase(c) : c); up = false; }
        }
        return b.toString();
    }

    /** one run of the old window */
    private final class Session {
        final Rules l;
        int page = 1;

        Session(MoveRules rules) {
            this.l = new Rules(rules);
        }

        String text(String rec, String field, int... index) {
            return l.text(rec, field, index);
        }

        /** a button's state: the last ENABLE-x / DISABLE-x the groups raised (enabled when neither was raised and {@code dflt}) */
        boolean state(String rec, String what, boolean dflt) {
            return l.rules.state(rec, what, dflt);
        }

        boolean state(String rec, String what) {
            return state(rec, what, false);
        }

        boolean enabled(int slot) {
            return l.rules.state("VHYT11IW-ABLE", "POS-" + slot, true);
        }

        /** the "Move to" list selects row TRACK-COUNTER (the track passed in), whose row becomes VHYT11IW-TRACK.TRACK-ROW */
        void selectTrack() {
            int n = (int) l.number("VHYT11IW-TRACK", "TRACK-COUNTER");
            if (n < 1) return;
            l.store("VHYT11IW-TRACK", "YRD-SUB-LOC", text("VHYT11A_DATA", "YRD-SUB-LOC", n));
            l.store("VHYT11IW-TRACK", "YRD-SUB-LOC-DESC", text("VHYT11A_DATA", "YRD-SUB-LOC-DESC", n));
        }

        /** a track chosen in the "Move to" list */
        void chooseTrack(String code) {
            int rows = (int) l.number("VHYT11A_CRIT", "TRACK-COUNTER");
            for (int i = 1; i <= rows; i++) {
                if (text("VHYT11A_DATA", "YRD-SUB-LOC", i).strip().equalsIgnoreCase(code)) {
                    l.store("VHYT11IW-TRACK", "TRACK-COUNTER", i);
                    l.store("VHYT11IW-TRACK", "YRD-SUB-LOC", text("VHYT11A_DATA", "YRD-SUB-LOC", i));
                    l.store("VHYT11IW-TRACK", "YRD-SUB-LOC-DESC", text("VHYT11A_DATA", "YRD-SUB-LOC-DESC", i));
                    return;
                }
            }
            throw new InvalidRequestException(code + " is not in the Move to list of this track.");
        }

        YardTrackingMove.Track track() {
            List<YardTrackingMove.Position> out = new ArrayList<>();
            for (int n = 1; n <= SLOTS; n++) {
                out.add(new YardTrackingMove.Position(n, (int) l.number("VHYT08IW-3", "LABEL-" + n + "-CENTER"), text("VHYT08IW-1", "CAR-NO-" + n),
                        text("VHYT08IW-1", "CAR-NO-" + n + "-CENTER").strip(), text("VHYT08IW-1", "CON-" + n).strip(), text("VHYT08IW-1", "VEH-STAT-" + n),
                        text("VHYT08IW-1", "VEH-STAT-PREV-" + n), text("VHYT08IW-1", "HOME-YRD-" + n), text("VHYT11IW-COLOR", "CAR-" + n + "-COLOR").strip(),
                        text("VHYT11IW-STAT-COR", "CAR-" + n + "-STAT-COLOR").strip(), enabled(n)));
            }
            List<YardTrackingMove.Location> moveTo = new ArrayList<>();
            int rows = (int) l.number("VHYT11A_CRIT", "TRACK-COUNTER");
            for (int i = 1; i <= rows; i++) {
                moveTo.add(new YardTrackingMove.Location(text("VHYT11A_DATA", "YRD-SUB-LOC", i).strip(), text("VHYT11A_DATA", "YRD-SUB-LOC-DESC", i).strip()));
            }
            String message = text("VHYT11IW-MESSAGE", "MESSAGE").strip();
            String code = l.rules.messageCode();
            if (message.isBlank() && !code.isBlank()) message = messages.resolve(code, l.rules.messageInserts()).text();
            return new YardTrackingMove.Track(text("VHYT08IW-2", "YRD").strip(), text("VHYT08IW-2", "YRD-DESC").strip(), text("VHYT08IW-2", "SUB-LOC").strip(),
                    text("VHYT08IW-2", "YRD-SUB-LOC-DESC").strip(), text("VHYT11IW-TRACK", "YRD-SUB-LOC").strip(),
                    (text("VHYT11IW-PSEUDO-L", "PSEUDO-LABEL-1").strip() + " " + text("VHYT11IW-PSEUDO-L", "PSEUDO-LABEL-2").strip()).strip(), page,
                    state("VHYT08IW-TRIGGER", "PRV"), state("VHYT08IW-TRIGGER", "NXT"), out, moveTo, state("VHYT11IW-TRIGGER", "PSEUDO", true),
                    state("VHYTIW-BUTTOM", "MOVEYRD"), message);
        }
    }

    /** the rules with the record access the service needs: a field's text or number, and a store */
    private record Rules(MoveRules rules) {
        void open() { rules.open(); }

        void next() { rules.next(); }

        void click(int slot) { rules.click(slot); }

        boolean move() { return rules.move(); }

        void confirmMove(boolean yes) { rules.confirmMove(yes); }

        String question() { return rules.question(); }

        void pseudoTrain() { rules.pseudoTrain(); }

        void reverseCars() { rules.reverseCars(); }

        void fixOrder() { rules.fixOrder(); }

        void orientation() { rules.orientation(); }

        void moveYard() { rules.moveYard(); }

        String text(String rec, String field, int... index) { return rules.record(rec).text(field, index); }

        long number(String rec, String field, int... index) { return rules.record(rec).n(field, index); }

        void store(String rec, String field, Object value, int... index) { rules.record(rec).set(field, value, index); }
    }
}
