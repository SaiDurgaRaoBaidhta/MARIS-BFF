package com.bart.maris.middleware.domain.common;

import com.bart.maris.middleware.engine.ScreenBundle;
import com.bart.maris.middleware.engine.egl.Ast;
import com.bart.maris.middleware.legacy.layout.FieldLayout;
import com.bart.maris.middleware.legacy.layout.RecordLayout;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;

/**
 * TEST ONLY. Where the screen data constants ({@link ScreenData}) come from: every lookup key computed again from the
 * old screen bundle, with the code the services used before (EglTextsBundle and the modules' *Bundle classes). Used by
 * Docs/work/partb-tools/GenScreenData.java to write the constant classes and by the *ScreenDataTest classes to check
 * them. A value is returned as plain lists / maps / texts / numbers, the same shape the constants keep as JSON.
 */
public final class ScreenDataSource {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Map<String, BiFunction<ScreenBundle, String[], Object>> KINDS = new ConcurrentHashMap<>();

    private ScreenDataSource() {}

    /** a module adds its own lookups (its *Bundle class registers them in a static block) */
    public static void register(String kind, BiFunction<ScreenBundle, String[], Object> f) {
        KINDS.put(kind, f);
    }

    static {
        register("EglTexts.prompt", (b, a) -> t(b).prompt(a[0], a[1]));
        register("EglTexts.assigned", (b, a) -> t(b).assigned(a[0], a[1], a[2], a[3]));
        register("EglTexts.triggeredPrompt", (b, a) -> t(b).triggeredPrompt(a[0], a[1]));
        register("EglTexts.compared", (b, a) -> t(b).compared(a[0], a[1], a[2]));
        register("EglTexts.assignedUnder", (b, a) -> t(b).assignedUnder(a[0], a[1], a[2], a[3]));
        register("EglTexts.assignedNumber", (b, a) -> t(b).assignedNumber(a[0], a[1], a[2]).toPlainString());
        register("EglTexts.copiedInto", (b, a) -> t(b).copiedInto(a[0], a[1], a[2]).stream()
                .map(c -> List.of(c.target(), c.sourceRecord(), c.sourceField())).toList());
        register("EglTexts.startText", (b, a) -> t(b).startText(a[0], a[1], a[2]));
        register("EglTexts.buttonFor", (b, a) -> t(b).buttonFor(a[0], a[1]));
        register("EglTexts.windowTitle", (b, a) -> t(b).windowTitle(a[0]));
        register("EglTexts.columns", (b, a) -> columns(t(b).columns(a[0])));
        register("EglTexts.tableColumns", (b, a) -> columns(t(b).tableColumns(a[0], a[1])));
        register("EglTexts.indexed", (b, a) -> {
            Map<String, String> m = new LinkedHashMap<>();
            t(b).indexed(a[0], a[1], a[2]).forEach((k, v) -> m.put(String.valueOf(k), v));
            return m;
        });
        register("EglTexts.assignedAll", (b, a) -> t(b).assignedAll(a[0], a[1], a[2]));
        register("EglTexts.assignedRaw", (b, a) -> t(b).assignedRaw(a[0], a[1], a[2]));
        register("EglTexts.callText", (b, a) -> t(b).callText(a[0], a[1], a[2]));
        register("EglTexts.orRules", (b, a) -> t(b).orRules(a[0], a[1], a[2]).stream()
                .map(r -> List.of(r.target(), r.sourceRow(), r.tests().stream().map(e -> List.of(e.getKey(), e.getValue())).toList())).toList());
        register("EglTexts.openingValue", (b, a) -> t(b).openingValue(a[0], a[1]));
        register("EglTexts.cells", (b, a) -> t(b).cells(a[0], a[1], a[2]).stream()
                .map(c -> List.of(c.field(), c.row(), terms(c.value()))).toList());
        register("EglTexts.label", (b, a) -> t(b).label(a[0], a[1]));
        register("EglTexts.items", (b, a) -> t(b).items(a[0], a[1]));
        // the bundle's own text lookups (used directly by some services)
        register("Bundle.assignedText", (b, a) -> b.assignedText(a[0], a[1], a[2]));
        // module helpers (their former main code, kept in the modules' *Bundle test classes)
        register("ConfigQueriesEgl.assignedTexts", (b, a) -> com.bart.maris.middleware.domain.configqueries.ConfigQueriesEglBundle.assignedTexts(b, a[0], a[1], a[2]));
        register("ConfigQueriesEgl.listItems", (b, a) -> com.bart.maris.middleware.domain.configqueries.ConfigQueriesEglBundle.listItems(b, a[0], a[1]));
        register("Bundle.promptText", (b, a) -> b.promptText(a[0], a[1]));
        register("IncidentEventsEgl.inText", (b, a) -> com.bart.maris.middleware.domain.incidentevents.IncidentEventsEglBundle.inText(b, a[0], a[1], a[2]));
        register("Tables2Egl.assigned", (b, a) -> com.bart.maris.middleware.domain.tables2.Tables2EglBundle.assigned(b, a[0], a[1]));
        register("Tables2MessagesService.sorts", (b, a) -> {
            List<String> s = new ArrayList<>();
            JsonNode screen = b.screen(a[0]);
            if (screen != null) for (JsonNode i : screen.path("widgets").path(a[1]).path("props").path("items")) s.add(i.asText());
            if (s.isEmpty()) throw new IllegalStateException(a[0] + " has no sort choices");
            return s;
        });
        register("Tables3Egl.assigned", (b, a) -> com.bart.maris.middleware.domain.tables3.Tables3EglBundle.assigned(b, a[0], a[1]));
        register("Tables3Egl.compared", (b, a) -> com.bart.maris.middleware.domain.tables3.Tables3EglBundle.compared(b, a[0], a[1]));
        register("Tables3Egl.fieldChecks", (b, a) -> com.bart.maris.middleware.domain.tables3.Tables3EglBundle.fieldChecks(b, a[0], a[1]).stream()
                .map(e -> List.of(e.getKey(), e.getValue())).toList());
        register("Tables3SerialService.converted", (b, a) -> com.bart.maris.middleware.domain.tables3.Tables3SerialServiceBundle.converted(b, a[0], a[1]));
        register("Tables3SerialService.boundDates", (b, a) -> com.bart.maris.middleware.domain.tables3.Tables3SerialServiceBundle.boundDates(b, a[0]));
        register("IncidentScreens.field", (b, a) -> field(new com.bart.maris.middleware.domain.incidents.IncidentScreensBundle(b).field(a[0], a[1], a[2])));
        register("IncidentScreens.inText", (b, a) -> new com.bart.maris.middleware.domain.incidents.IncidentScreensBundle(b).inText(a[0], a[1]));
        register("IncidentScreens.comparedNumber", (b, a) -> new com.bart.maris.middleware.domain.incidents.IncidentScreensBundle(b).comparedNumber(a[0], a[1], a[2]));
        register("IncidentsVehicleSupport.record", (b, a) -> record(recordType(b, a[0], List.of(a[1]))));
        register("IncidentsVehicleSupport.inText", (b, a) -> new com.bart.maris.middleware.domain.incidents.IncidentsVehicleSupportBundle(b).inText(a[0]));
        register("SecondaryRepairOutTheDoorService.width", (b, a) -> width(recordType(b, a[0], List.of(a[1])).fields(), a[2]));
        register("VehicleMaintEgl.testedFields", (b, a) -> com.bart.maris.middleware.domain.vehiclemaint.VehicleMaintEglBundle.testedFields(b, a[0], a[1], a[2]));
        register("VehicleMaintEgl.comparedFields", (b, a) -> com.bart.maris.middleware.domain.vehiclemaint.VehicleMaintEglBundle.comparedFields(b, a[0], a[1], a[2], a[3]));
        register("VehicleMaintScreenFields.bound", (b, a) -> new com.bart.maris.middleware.domain.vehiclemaint.VehicleMaintScreenFieldsBundle(b, a[2]).bound(a[0], a[1]));
        register("VehicleMaintScreenFields.disabledBy", (b, a) -> List.copyOf(new com.bart.maris.middleware.domain.vehiclemaint.VehicleMaintScreenFieldsBundle(b, null).disabledBy(a[0], a[1])));
        register("VehicleMaintCarService.cameraWidget", (b, a) -> com.bart.maris.middleware.domain.vehiclemaint.VehicleMaintServicesBundle.cameraWidget(b, a[0]));
        register("VehicleMaintCarService.layout", (b, a) -> record(recordType(b, a[0], List.of(a[1]))));
        register("VehicleMaintTrackingService.openingIndex", (b, a) -> com.bart.maris.middleware.domain.vehiclemaint.VehicleMaintServicesBundle.openingIndex(b, a[0], a[1]));
        register("VehicleQueriesProgramArguments.text", (b, a) -> com.bart.maris.middleware.domain.vehiclequeries.VehicleQueriesProgramArgumentsBundle.text(b, a[0], a[1], a[2]));
        register("VehicleQueriesConsistTrackingService.searchedText", (b, a) -> com.bart.maris.middleware.domain.vehiclequeries.VehicleQueriesServicesBundle.searchedText(b, a[0], a[1]));
    }

    private static EglTextsBundle t(ScreenBundle b) {
        return new EglTextsBundle(b);
    }

    private static List<List<String>> columns(List<EglTextsBundle.Column> cols) {
        return cols.stream().map(c -> List.of(c.widget(), c.heading(), c.field())).toList();
    }

    /** an expression of + and - as its signed terms (see EglTexts.Cell) */
    static List<String> terms(Ast.Expr e) {
        List<String> out = new ArrayList<>();
        terms(e, "+", out);
        return out;
    }

    private static void terms(Ast.Expr e, String sign, List<String> out) {
        switch (e) {
            case Ast.Binary b when b.op().equals("+") -> { terms(b.left(), sign, out); terms(b.right(), sign, out); }
            case Ast.Binary b when b.op().equals("-") -> { terms(b.left(), sign, out); terms(b.right(), sign.equals("+") ? "-" : "+", out); }
            case Ast.Num n -> out.add(sign + n.value().intValue());
            case Ast.Name n -> {
                Ast.Segment last = n.segments().get(n.segments().size() - 1);
                String name = last.name().toUpperCase(Locale.ROOT);
                if (last.subscripts().size() == 1 && last.subscripts().get(0) instanceof Ast.Num row) out.add(sign + name + "[" + row.value().intValue() + "]");
                else out.add(sign + name);
            }
            default -> { }
        }
    }

    static RecordLayout recordType(ScreenBundle b, String record, List<String> pkgs) {
        RecordLayout r = b.recordType(record, pkgs);
        if (r == null) throw new IllegalStateException("record " + record + " not found");
        return r;
    }

    /** SecondaryRepairOutTheDoorService's former width(): the length of the first field of that name at any depth, 0 if none */
    static int width(List<FieldLayout> fields, String name) {
        for (FieldLayout f : fields) {
            if (f.name().equalsIgnoreCase(name)) return f.length();
            int w = width(f.children(), name);
            if (w > 0) return w;
        }
        return 0;
    }

    /** a record field in the compact form ScreenData.field reads */
    public static List<Object> field(FieldLayout f) {
        return Arrays.asList(f.name(), f.json(), f.type().name(), f.length(), f.decimals(), f.bytes(), f.occurs(), f.offset(), f.filler(),
                f.children().stream().map(ScreenDataSource::field).toList());
    }

    /** a record layout in the compact form ScreenData.record reads */
    public static List<Object> record(RecordLayout r) {
        return Arrays.asList(r.name(), r.pkg(), r.length(), r.fields().stream().map(ScreenDataSource::field).toList());
    }

    /** the value of a key ("kind|arg|arg", see ScreenData.key) computed from the bundle */
    public static Object compute(ScreenBundle bundle, String key) {
        String[] parts = key.split("\\|", -1);
        BiFunction<ScreenBundle, String[], Object> f = KINDS.get(parts[0]);
        if (f == null) throw new IllegalArgumentException("unknown screen data kind " + parts[0] + " (is its *Bundle class loaded?)");
        String[] args = Arrays.copyOfRange(parts, 1, parts.length);
        for (int i = 0; i < args.length; i++) if (args[i].equals(ScreenData.NULL)) args[i] = null;
        return f.apply(bundle, args);
    }

    /** the same, as JSON (what a constant holds) */
    public static JsonNode computeJson(ScreenBundle bundle, String key) {
        return JSON.valueToTree(compute(bundle, key));
    }

    public static String toJson(Object value) {
        try {
            return JSON.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** every key of a table must hold what the bundle gives; returns the keys that do not (key -> expected JSON) */
    public static Map<String, String> mismatches(ScreenBundle bundle, Map<String, String> table) {
        Map<String, String> out = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : table.entrySet()) {
            JsonNode expected;
            try {
                expected = computeJson(bundle, e.getKey());
            } catch (RuntimeException ex) {
                out.put(e.getKey(), "FAILS: " + ex);
                continue;
            }
            JsonNode actual;
            try {
                actual = JSON.readTree(e.getValue());
            } catch (Exception ex) {
                out.put(e.getKey(), "BAD JSON: " + e.getValue());
                continue;
            }
            if (!expected.equals(actual)) out.put(e.getKey(), expected.toString());
        }
        return out;
    }
}
