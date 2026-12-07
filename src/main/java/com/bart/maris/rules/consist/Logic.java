package com.bart.maris.rules.consist;

import com.bart.maris.rules.consist.Layout.Field;
import com.bart.maris.rules.consist.Layout.Path;
import java.util.AbstractMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * How an old screen without a window (VHLT01I lay-up, VHTR01I reconfigure) ran its statement groups on its records: the
 * fields a group writes are noted, and when the group returns each written field the screen listens to runs its groups,
 * in the order first written (a field also counts as written when a field inside it is; a whole record written - set
 * empty, or handed to a program - runs every group listening to any of its fields). A write from outside any group runs
 * the listeners at once. A group run again by its own writes stops there when that changed nothing (the old window would
 * have spun). It also keeps when each field was last written, for the boxes and buttons that show "the last one written".
 *
 * <p>The listeners are kept in a {@link HashMap} keyed "RECORD|FIELD" as the screen's runtime kept them, so a whole
 * record runs its listeners in the same order the old runtime did.
 */
final class Logic implements Mem.Watcher {
    /** a statement group run by an event */
    record Group(String name, Runnable body) {}

    private final List<Mem> records = new ArrayList<>();
    private final Map<String, List<Group>> onData = new HashMap<>();
    private final Deque<List<Map.Entry<Mem, Path>>> updates = new ArrayDeque<>();
    private final Map<String, Long> writes = new HashMap<>();
    private long tick;
    private int depth;

    Logic(Mem... records) {
        watch(records);
    }

    /** listens to these records' writes (every record the screen has: all count for "last written" and "changed") */
    void watch(Mem... more) {
        for (Mem m : more) {
            records.add(m);
            m.watch(this);
        }
    }

    /** the screen's connection "RECORD FIELD data -&gt; group execute" */
    void on(Mem rec, String field, String group, Runnable body) {
        onData.computeIfAbsent((rec.name + "|" + field).toUpperCase(Locale.ROOT), k -> new ArrayList<>()).add(new Group(group, body));
    }

    /** runs a statement group from outside (a button, a box losing focus), then what its writes trigger */
    void run(String group, Runnable body) {
        run(new Group(group, body), null);
    }

    private void run(Group g, String triggeredBy) {
        if (depth > 40) throw new IllegalStateException("statement groups call each other without end at " + g.name());
        depth++;
        boolean self = g.name().equalsIgnoreCase(triggeredBy);
        int before = self ? state() : 0;
        List<Map.Entry<Mem, Path>> mine;
        updates.push(new ArrayList<>());
        try {
            g.body().run();
        } finally {
            mine = updates.pop();
        }
        try {
            if (self && state() == before) return;
            for (Map.Entry<Mem, Path> w : mine) fire(w.getKey(), w.getValue(), g.name());
        } finally {
            depth--;
        }
    }

    private int state() {
        int h = 1;
        for (Mem m : records) h = 31 * h + m.allValues().hashCode();
        return h;
    }

    @Override
    public void written(Mem rec, Path path) {
        String r = rec.name.toUpperCase(Locale.ROOT);
        if (path == null) {
            for (Field f : rec.layout.fields) mark(r, f);
        } else {
            for (Field f : path.chain()) writes.put(r + "|" + f.name().toUpperCase(Locale.ROOT), ++tick);
        }
        if (onData.isEmpty()) return;
        if (updates.isEmpty()) { fire(rec, path, null); return; }
        List<Map.Entry<Mem, Path>> l = updates.peek();
        for (Map.Entry<Mem, Path> e : l) if (e.getKey() == rec && Objects.equals(e.getValue(), path)) return;
        l.add(new AbstractMap.SimpleEntry<>(rec, path));
    }

    private void fire(Mem rec, Path path, String by) {
        String r = rec.name.toUpperCase(Locale.ROOT);
        List<Group> run = new ArrayList<>();
        if (path == null) {
            for (Map.Entry<String, List<Group>> e : onData.entrySet()) if (e.getKey().startsWith(r + "|")) run.addAll(e.getValue());
        } else {
            for (Field f : path.chain()) run.addAll(onData.getOrDefault(r + "|" + f.name().toUpperCase(Locale.ROOT), List.of()));
        }
        for (Group g : run) run(g, by);
    }

    private void mark(String r, Field f) {
        writes.put(r + "|" + f.name().toUpperCase(Locale.ROOT), ++tick);
        for (Field c : f.children()) mark(r, c);
    }

    /** when a field was last written (0: never) */
    long lastWritten(Mem rec, String field) {
        return writes.getOrDefault((rec.name + "|" + field).toUpperCase(Locale.ROOT), 0L);
    }

    /** the text of whichever of these fields was written last ("" when none was) */
    static String shown(Logic l, Object... recAndField) {
        String best = "";
        long when = -1;
        for (int i = 0; i < recAndField.length; i += 2) {
            Mem m = (Mem) recAndField[i];
            String f = (String) recAndField[i + 1];
            long w = l.lastWritten(m, f);
            if (w > when) { when = w; best = m.text(f); }
        }
        return best;
    }

    /** a button enabled and disabled through two trigger fields: the one written last wins */
    boolean enabled(Mem rec, String enable, String disable, boolean initially) {
        long e = lastWritten(rec, enable), d = lastWritten(rec, disable);
        return e == 0 && d == 0 ? initially : e > d;
    }
}
