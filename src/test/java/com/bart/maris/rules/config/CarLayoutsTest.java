package com.bart.maris.rules.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.legacy.layout.FieldLayout;
import com.bart.maris.middleware.legacy.layout.RecordLayout;
import com.bart.maris.middleware.support.Parity;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Every layout the car configuration rules keep is the EGL record's, field by field (name, type, sizes, offsets,
 * arrays), and the variables are the VHCF01I screen's, in its declaration order.
 */
class CarLayoutsTest {
    @Test
    void layoutsMatchTheEglRecords() {
        List<String> bad = new ArrayList<>();
        for (String q : CarLayouts.SPECS.keySet()) {
            String pkg = q.substring(0, q.lastIndexOf('.')), name = q.substring(q.lastIndexOf('.') + 1);
            RecordLayout egl = Parity.bundle().recordType(name, List.of(pkg));
            if (egl == null) { bad.add(q + ": no such EGL record"); continue; }
            CarLayout mine = new CarLayout(name, CarLayouts.SPECS.get(q));
            if (egl.length() != mine.length) bad.add(q + ": length " + mine.length + " vs " + egl.length());
            compare(q, egl.fields(), mine.fields, bad);
        }
        assertThat(bad).isEmpty();
    }

    @Test
    void variablesAreTheScreens() {
        List<String> pkgs = List.of("MRSConfigureTracking", "MRSCommonCode", "MRSVehicleMenu");   // the screen's package, then its imports
        List<String> vars = new ArrayList<>(), bad = new ArrayList<>();
        for (JsonNode v : Parity.bundle().screen("VHCF01I").path("vars")) {
            RecordLayout egl = Parity.bundle().recordType(v.path("type").asText(), pkgs);
            if (egl == null) continue;
            String name = v.path("name").asText();
            vars.add(name);
            String type = CarLayouts.TYPES.get(name);
            if (type == null) continue;
            CarLayout mine = new CarLayout(name, CarLayouts.SPECS.get(type));
            compare(name, egl.fields(), mine.fields, bad);
        }
        assertThat(List.copyOf(CarLayouts.TYPES.keySet())).isEqualTo(vars);
        assertThat(bad).isEmpty();
    }

    private static void compare(String at, List<FieldLayout> egl, List<CarLayout.Field> mine, List<String> bad) {
        if (egl.size() != mine.size()) { bad.add(at + ": " + mine.size() + " fields vs " + egl.size()); return; }
        for (int i = 0; i < egl.size(); i++) {
            FieldLayout e = egl.get(i);
            CarLayout.Field m = mine.get(i);
            String a = e.name() + "|" + e.json() + "|" + e.type() + "|" + e.length() + "|" + e.decimals() + "|" + e.bytes() + "|" + e.offset() + "|" + e.occurs() + "|" + e.filler();
            String b = m.name() + "|" + m.json() + "|" + m.type() + "|" + m.length() + "|" + m.decimals() + "|" + m.bytes() + "|" + m.offset() + "|" + m.occurs() + "|" + m.filler();
            if (!a.equals(b)) bad.add(at + "." + e.name() + ": " + b + " vs " + a);
            compare(at + "." + e.name(), e.children(), m.children(), bad);
        }
    }
}
