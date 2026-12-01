package com.bart.maris.rules.yardtracking;

import com.bart.maris.rules.Egl;
import com.bart.maris.rules.Programs;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The yard tracking screens' XXMESSAGE (the message box a program error opens) and MRSCommonCode.XXA0IS-CHECK_EXT, which
 * every program call is followed by: a call that did not go through sets XXEXT_CALL.URC 99 and the message "EXT CALL
 * ERROR" (inserts: the screen, the program, sysVar.errorCode); a program's own error copies XDCONTROL's message.
 */
public final class ScreenMessage {
    /** XXMESSAGE.UMSGCODE (char 20) and UMSGINS[1..3] (char 25) */
    private String code = "";
    private final String[] inserts = {"", "", ""};
    /** the program last called and XDCONTROL as it was when the message was set */
    private String program = "";
    private Map<String, Object> control = Map.of();

    /** XXA0IS-CHECK_EXT after a call: true (URC 0) when the call went through */
    public boolean checkExt(Programs p, String screen, String program) {
        if (Egl.eq(p.errorCode, Programs.OK) || Egl.blank(p.errorCode)) return true;
        set("EXT CALL ERROR", Egl.fit(screen, 8), Egl.fit(program, 7), p.errorCode);
        return false;
    }

    /** XXMESSAGE = XDCONTROL's UMSGCODE and UMSGINS */
    public void fromControl(Programs p) {
        set(p.xd.text("umsgcode"), p.xd.text("umsgins[1]"), p.xd.text("umsgins[2]"), p.xd.text("umsgins[3]"));
    }

    private void set(String c, String i1, String i2, String i3) {
        code = Egl.fit(c, 20);
        inserts[0] = Egl.fit(i1, 25);
        inserts[1] = Egl.fit(i2, 25);
        inserts[2] = Egl.fit(i3, 25);
    }

    /** remembers the call the message belongs to (the program last called and XDCONTROL now) */
    public void after(String calledProgram, Programs p) {
        program = calledProgram;
        control = new LinkedHashMap<>(p.xd.values());
    }

    public boolean shown() {
        return !Egl.blank(code);
    }

    public String code() {
        return Egl.rtrim(code);
    }

    public List<String> inserts() {
        List<String> out = new ArrayList<>();
        for (String i : inserts) out.add(Egl.rtrim(i));
        return out;
    }

    public String program() {
        return program;
    }

    /** XDCONTROL's values as the last call left them */
    public Map<String, Object> control() {
        return control;
    }
}
