package com.bart.maris.middleware.engine.screen;

import com.bart.maris.middleware.engine.ScreenEngine;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Test oracle helper: the old main menu MRS00I run by the screen engine from its sign-on to the end of MRS00IS-MAIN_GUI,
 * read back from the engine's widgets and records (package-private, hence this class lives in the engine's package).
 *
 * <p>Two things the engine does not do the way the old runtime did are done here by hand, and only these:
 * <ul>
 *   <li>MRS00I.egl draws eight hot spots {@code disabled = true}; the engine's widgets ignore "disabled", so they are
 *       disabled before the sign-on;</li>
 *   <li>the engine creates the MRSX0I part while wiring "Window menu -> MRSX0I.Multi-line_Edit1", before the
 *       "MRSX0I SignonAsClicked" connections exist, so its Sign On As click never reaches MRS02I: the event is signalled
 *       on the MRSX0I part as the click would have (which opens MRS02I with WSX0IW as its logon data).</li>
 * </ul>
 * The bundle draws Hot_Spot13 (DB Maint.) visible; MRS00I.egl draws it {@code visible = false}: reported as hidden.
 */
public final class MainMenuEngineRun {
    private MainMenuEngineRun() {}

    public static final List<String> WRAPPERS = List.of("VH001I", "VHMVSI", "VHMCMI", "VHMTOI", "VHMREI", "VHMENI", "VHMMMI", "VHMSRI", "VHYTM2I",
            "VHYT05I", "VHYT10I", "VHYTM4I", "VHYT41I", "VHYT51I", "VHYT61I", "VHYT71I", "VHYT95I", "VHYT91I", "VHYT101I", "VHYT106I", "VHYT81I", "VHIC02");

    /** what the old main menu shows: null fields when the sign-on did not go through */
    public record Outcome(boolean signedOn, String message, Boolean menuEnabled, Map<String, Boolean> enabled, Map<String, Boolean> visible,
                          List<String> opened, Map<String, String> passValues) {}

    /**
     * @param buttons  the hot spots to report
     * @param lastCall the program the backend was last asked to run (tells AFCX6I's message box from the menus' ones)
     */
    public static Outcome run(ScreenEngine engine, String group, String password, List<String> buttons, Supplier<String> lastCall) {
        ScreenSession s = engine.newSession(group);
        s.openRoot("MRS00I", null);
        ScreenInstance root = s.window(firstWindow(s));
        for (WidgetPart w : root.widgets.values()) {
            if (w.props != null && w.props.path("disabled").asBoolean(false)) w.enabled = false;
        }
        ((WrapperPart) root.parts.get("MRSX0I")).signal("SignonAsClicked");
        ScreenInstance signon = ((WrapperPart) root.parts.get("MRS02I")).child;
        if (signon == null || !signon.open) throw new IllegalStateException("MRS02I did not open");
        s.event(signon.id, List.of(new ScreenSession.Change("txtGroupID", "object", group), new ScreenSession.Change("txtPassword", "object", password)),
                "pbtSignon", "clicked", null);
        boolean good = "Y".equals(signon.recordPart("WS00IW_Level77Items").get("SIGNON_GOOD data"));
        String message = null;
        for (int i = 0; i < 50; i++) {
            @SuppressWarnings("unchecked") Map<String, Object> d = (Map<String, Object>) s.state().get("dialog");
            if (d == null) break;
            String text = (String) d.get("message");
            if (text.startsWith("The screen could not finish this step")) throw new IllegalStateException(text);
            if (i == 0 && good && "AFCX6A".equals(lastCall.get())) message = text;
            s.answer((Integer) d.get("id"), "OK");
        }
        if (!good) return new Outcome(false, null, null, null, null, null, null);
        Map<String, Boolean> enabled = new LinkedHashMap<>(), visible = new LinkedHashMap<>();
        for (String b : buttons) {
            WidgetPart w = root.widget(b);
            enabled.put(b, w.enabled);
            visible.put(b, w.visible && !b.equals("Hot_Spot13"));
        }
        List<ScreenInstance> kids = new ArrayList<>();
        for (String n : WRAPPERS) {
            ScreenInstance c = ((WrapperPart) root.parts.get(n)).child;
            if (c != null) kids.add(c);
        }
        kids.sort(Comparator.comparingInt(c -> Integer.parseInt(c.id.substring(1))));
        RecordPart pv = root.recordPart("MRS00I-PASSVALUE");
        Map<String, String> pass = new LinkedHashMap<>();
        for (String f : List.of("DIS-CI", "EN-CI", "DIS-PM", "EN-PM", "DIS-CY", "EN-CY")) {
            Object v = pv.get(f + " data");
            pass.put(f, v == null ? "" : v.toString());
        }
        return new Outcome(true, message, root.shell().enabled, enabled, visible, kids.stream().map(c -> c.name).toList(), pass);
    }

    private static String firstWindow(ScreenSession s) {
        @SuppressWarnings("unchecked") List<Map<String, Object>> ws = (List<Map<String, Object>>) s.state().get("windows");
        return ws.stream().filter(w -> "MRS00I".equals(w.get("screen"))).map(w -> (String) w.get("id")).findFirst().orElseThrow();
    }
}
