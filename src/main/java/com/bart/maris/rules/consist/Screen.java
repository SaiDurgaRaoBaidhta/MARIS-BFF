package com.bart.maris.rules.consist;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The text boxes and field events of an old consist screen, as its runtime ran them. A screen class lists its
 * connections here by hand ({@link #bind}, {@link #on}): which record fields a box shows and feeds, and what a write to a
 * field sets off. The runtime's order is kept, because these screens lean on it:
 *
 * <ul>
 *   <li>the writes of a statement group ({@link #run}) fire their events only after the group returns: record by
 *       record in the order the group first wrote them, and in a record field by field in the order first written (a
 *       record written whole, by {@code set empty} or a program call, fires every field in declaration order); a field
 *       inside a group also redraws the boxes showing the group;</li>
 *   <li>the values the events see are the values when they fire, not when written;</li>
 *   <li>a write outside a group (a value typed, a box passing its value on) fires at once;</li>
 *   <li>a box redrawn with a different value passes it on to the other fields it feeds (two-way connections), so a box
 *       bound to two records keeps them in step, whichever was written;</li>
 *   <li>an event fires on every write, whatever the value;</li>
 *   <li>a message box ({@link #tell}) is noted and its OK runs at once; a question box ({@link #ask}) runs its Yes or No
 *       when the caller gave an answer for it (each answer is used once), and otherwise stops everything where it is:
 *       the rest of the events, the groups waiting to fire theirs and the user's further steps ({@link #act}).</li>
 * </ul>
 */
final class Screen {
    /** a box connected to a record field: the box feeds the field ({@code toRecord}) and / or shows it ({@code toBox}) */
    private record Bind(String box, Mem rec, String field, boolean toRecord, boolean toBox) {}

    private final List<Bind> binds = new ArrayList<>();
    private final Map<String, List<Runnable>> events = new HashMap<>();
    private final Map<String, String> boxes = new HashMap<>();
    private final Set<String> passing = new HashSet<>();
    private final Deque<List<Object[]>> groups = new ArrayDeque<>();
    private final Map<String, Boolean> answers = new HashMap<>();
    private final List<String> notices = new ArrayList<>();
    private String[] unanswered;

    /** thrown through the rules when a question box has no answer: the screen stops there */
    private static final class Unanswered extends RuntimeException {
        Unanswered() {
            super(null, null, false, false);
        }
    }

    /** the records whose writes are watched (the screen's records that have boxes or events) */
    void watch(Mem... records) {
        for (Mem m : records) m.watch(this::written);
    }

    /** a box showing and feeding a field (connectAttributes) */
    void bind(String box, Mem rec, String field) {
        binds.add(new Bind(box, rec, field, true, true));
    }

    /** a box showing a field it does not feed */
    void show(String box, Mem rec, String field) {
        binds.add(new Bind(box, rec, field, false, true));
    }

    /** a box feeding a field it does not show */
    void feed(String box, Mem rec, String field) {
        binds.add(new Bind(box, rec, field, true, false));
    }

    /** what a write to the field sets off ("FIELD data" event), in the order connected */
    void on(Mem rec, String field, Runnable action) {
        events.computeIfAbsent(key(rec, field), k -> new ArrayList<>()).add(action);
    }

    /** a statement group run from an event: its writes fire after it returns */
    void run(Runnable group) {
        groups.push(new ArrayList<>());
        List<Object[]> mine;
        try {
            group.run();
        } finally {
            mine = groups.pop();
        }
        signal(mine);
    }

    /** a value typed into a box: every field it feeds gets it */
    void type(String box, String value) {
        boxes.put(up(box), value);
        for (Bind b : List.copyOf(binds)) if (b.toRecord() && b.box().equalsIgnoreCase(box)) b.rec().set(b.field(), value);
    }

    /** what a box shows: what was last written to it, else its first shown field */
    String shown(String box) {
        String v = boxes.get(up(box));
        if (v == null) for (Bind b : binds) if (b.toBox() && b.box().equalsIgnoreCase(box)) return b.rec().text(b.field());
        return v == null ? "" : Mem.rtrim(v);
    }

    // ---- message and question boxes -----------------------------------------------------------------------------------

    /** the answer to give a question box the next time it opens: true = Yes / OK, false = No */
    void answer(String prompter, boolean yes) {
        answers.put(up(prompter), yes);
    }

    /** a question box (Yes / No): runs {@code yes} or {@code no} by the answer given, or stops the screen without one */
    void ask(String prompter, String text, Runnable yes, Runnable no) {
        Boolean a = answers.remove(up(prompter));
        if (a == null) {
            unanswered = new String[]{prompter, text};
            throw new Unanswered();
        }
        (a ? yes : no).run();
    }

    /** a message box (OK only): its text noted, then what its OK runs */
    void tell(String text, Runnable ok) {
        notices.add(text);
        ok.run();
    }

    /** a step the user takes: nothing once a question went unanswered; a question it opens without an answer stops it */
    void act(Runnable step) {
        if (unanswered != null) return;
        try {
            step.run();
        } catch (Unanswered stop) {
            groups.clear();
        }
    }

    /** the question box left open (its name and text), or null */
    String[] unanswered() {
        return unanswered;
    }

    /** the message boxes shown, in order */
    List<String> notices() {
        return List.copyOf(notices);
    }

    // ---- the runtime's event order ------------------------------------------------------------------------------------

    private void written(Mem rec, Layout.Path path) {
        if (groups.isEmpty()) signal(List.<Object[]>of(new Object[]{rec, path}));
        else groups.peek().add(new Object[]{rec, path});
    }

    private void signal(List<Object[]> writes) {
        Map<Mem, List<Layout.Path>> byRecord = new LinkedHashMap<>();
        for (Object[] w : writes) {
            List<Layout.Path> l = byRecord.computeIfAbsent((Mem) w[0], k -> new ArrayList<>());
            Layout.Path p = (Layout.Path) w[1];
            if (!l.contains(p)) l.add(p);
        }
        for (Map.Entry<Mem, List<Layout.Path>> e : byRecord.entrySet()) {
            Mem rec = e.getKey();
            List<String> fields = new ArrayList<>();
            if (e.getValue().contains(null)) {
                names(rec.layout.fields, fields);
            } else {
                for (Layout.Path p : e.getValue()) {
                    fields.add(p.field().name());
                    names(p.field().children(), fields);
                    for (Layout.Field g : p.chain()) if (g != p.field()) redraw(rec, g.name());
                }
            }
            Set<String> seen = new HashSet<>();
            for (String f : fields) {
                if (!seen.add(up(f))) continue;
                redraw(rec, f);
                List<Runnable> actions = events.get(key(rec, f));
                if (actions != null) for (Runnable a : List.copyOf(actions)) a.run();
            }
        }
    }

    private static void names(List<Layout.Field> fields, List<String> out) {
        for (Layout.Field f : fields) {
            if (!f.filler()) out.add(f.name());
            names(f.children(), out);
        }
    }

    /** the boxes showing a field show its value; a box that changed passes it on to the other fields it feeds */
    private void redraw(Mem rec, String field) {
        for (Bind b : List.copyOf(binds)) {
            if (!b.toBox() || b.rec() != rec || !b.field().equalsIgnoreCase(field)) continue;
            String box = up(b.box());
            if (passing.contains(box)) continue;
            String v = rec.text(field);
            String before = boxes.put(box, v);
            if (before != null && v.equals(Mem.rtrim(before))) continue;
            passing.add(box);
            try {
                for (Bind o : List.copyOf(binds)) {
                    if (o == b || !o.toRecord() || !o.box().equalsIgnoreCase(b.box())) continue;
                    if (!o.rec().text(o.field()).equals(v)) o.rec().set(o.field(), v);
                }
            } finally {
                passing.remove(box);
            }
        }
    }

    private static String key(Mem rec, String field) {
        return rec.name.toUpperCase(Locale.ROOT) + "." + up(field);
    }

    private static String up(String s) {
        return s.toUpperCase(Locale.ROOT);
    }
}
