package com.bart.maris.middleware.domain.tables3;

import com.bart.maris.middleware.engine.ScreenBundle;
import com.bart.maris.middleware.engine.egl.Ast;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** TEST ONLY: Tables3SerialService's former bundle reads; generates and checks its screen data constants. */
public final class Tables3SerialServiceBundle {
    private Tables3SerialServiceBundle() {}

    /** the record fields a statement group converts, in order: "XXDATEW.<from> = REC.<FIELD>" */
    public static List<String> converted(ScreenBundle screens, String function, String into) {
        Ast.Function f = screens.function(function, Tables3Egl.PKG);
        if (f == null) throw new IllegalStateException("function " + function + " not found");
        Set<String> out = new LinkedHashSet<>();
        for (Ast.Stmt s : f.body()) {
            if (s instanceof Ast.Assign a && last(a.target()).equals(into) && a.value() instanceof Ast.Name n) out.add(Tables3SerialService.json(last(n)));
        }
        if (out.isEmpty()) throw new IllegalStateException(function + " converts no dates");
        return List.copyOf(out);
    }

    /** the VHCF50IW-DATE fields the old VHCF50I shows in a widget (DATE-TRK-REMOVE is shown as stored) */
    public static List<String> boundDates(ScreenBundle screens, String screen) {
        Set<String> out = new LinkedHashSet<>();
        for (JsonNode c : screens.screen(screen).path("connections")) {
            JsonNode a = c.path("a");
            if (a.path(0).path("id").asText().equals("VHCF50IW-DATE") && a.path(2).path("id").asText().startsWith("screen.")) {
                out.add(Tables3SerialService.json(a.path(1).asText().replace(" data", "")));
            }
        }
        return List.copyOf(out);
    }

    private static String last(Ast.Name n) {
        return n.segments().get(n.segments().size() - 1).name();
    }
}
