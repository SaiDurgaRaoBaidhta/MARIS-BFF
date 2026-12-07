package com.bart.maris.middleware.domain.vehiclemaint;

import com.bart.maris.middleware.domain.common.ScreenData;
import com.bart.maris.middleware.legacy.layout.FieldLayout;
import com.bart.maris.middleware.legacy.layout.RecordLayout;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * What an old screen's wiring says about a record: which widget shows which field (connections "screen.Widget object /
 * selectedItem" to "RECORD FIELD data") and which widgets a trigger disables, so the clean services follow the old screen
 * instead of a typed field list. Java constants ({@link VehicleMaintScreenData}, generated from the old screens and
 * checked by VehicleMaintScreenDataTest).
 */
final class VehicleMaintScreenFields {
    private final String pkg;

    VehicleMaintScreenFields(String pkg) {
        this.pkg = pkg;
    }

    /** widget -> JSON name of the record field it shows, in wiring order */
    Map<String, String> bound(String screen, String record) {
        return ScreenData.pairs(ScreenData.get(VehicleMaintScreenData.DATA, "VehicleMaintScreenFields.bound", screen, record, pkg));
    }

    /** the widgets a trigger field disables, e.g. VHVM03IW-TRIGGERS DISABLE */
    Set<String> disabledBy(String screen, String trigger) {
        return new LinkedHashSet<>(ScreenData.texts(VehicleMaintScreenData.DATA, "VehicleMaintScreenFields.disabledBy", screen, trigger));
    }

    /** the JSON name of a record field (EGL name; VAGen_ prefixed names answer to their short name too) */
    static String json(RecordLayout layout, String egl) {
        for (FieldLayout f : flat(layout.fields())) {
            String n = f.name().toUpperCase(Locale.ROOT);
            if (n.equals(egl.toUpperCase(Locale.ROOT)) || n.equals("VAGEN_" + egl.toUpperCase(Locale.ROOT))) return f.json();
        }
        return null;
    }

    static List<FieldLayout> flat(List<FieldLayout> fields) {
        List<FieldLayout> out = new java.util.ArrayList<>();
        for (FieldLayout f : fields) {
            out.add(f);
            if (f.children() != null) out.addAll(flat(f.children()));
        }
        return out;
    }
}
