package com.bart.maris.rules.yardtracking;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.legacy.layout.FieldLayout;
import com.bart.maris.middleware.legacy.layout.RecordLayout;
import com.bart.maris.middleware.support.Parity;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Every layout the yard tracking rules keep as bytes is the EGL record's, field by field (name, type, sizes, offsets, arrays). */
class TrackLayoutsTest {
    @Test
    void layoutsMatchTheEglRecords() {
        List<String> bad = new ArrayList<>();
        for (String q : TrackLayouts.names()) {
            String pkg = q.substring(0, q.lastIndexOf('.')), name = q.substring(q.lastIndexOf('.') + 1);
            RecordLayout egl = Parity.bundle().recordType(name, List.of(pkg));
            if (egl == null) { bad.add(q + ": no such EGL record"); continue; }
            Layout mine = TrackLayouts.of(q);
            if (egl.length() != mine.length) bad.add(q + ": length " + mine.length + " vs " + egl.length());
            compare(q, egl.fields(), mine.fields, bad);
        }
        assertThat(bad).isEmpty();
    }

    private static void compare(String at, List<FieldLayout> egl, List<Layout.Field> mine, List<String> bad) {
        if (egl.size() != mine.size()) { bad.add(at + ": " + mine.size() + " fields vs " + egl.size()); return; }
        for (int i = 0; i < egl.size(); i++) {
            FieldLayout e = egl.get(i);
            Layout.Field m = mine.get(i);
            String a = e.name() + "|" + e.json() + "|" + e.type() + "|" + e.length() + "|" + e.decimals() + "|" + e.bytes() + "|" + e.offset() + "|" + e.occurs() + "|" + e.filler();
            String b = m.name() + "|" + m.json() + "|" + m.type() + "|" + m.length() + "|" + m.decimals() + "|" + m.bytes() + "|" + m.offset() + "|" + m.occurs() + "|" + m.filler();
            if (!a.equals(b)) bad.add(at + "." + e.name() + ": " + b + " vs " + a);
            compare(at + "." + e.name(), e.children(), m.children(), bad);
        }
    }
}
