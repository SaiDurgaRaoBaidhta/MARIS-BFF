package com.bart.maris.rules.config;

import com.bart.maris.rules.Backend;
import com.bart.maris.rules.BackendException;
import com.bart.maris.rules.config.CarLayout.Field;
import com.bart.maris.rules.config.CarLayout.Path;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The old car configuration screen (VHCF01I) as it ran: its record variables (as their bytes, {@link CarMem}), which
 * widgets are enabled, and how its statement groups were wired together. The groups themselves are hand-written in the
 * subclasses ({@link CarListGroups} .. {@link CarConfigRules}); this class only keeps the screen's runtime rules:
 *
 * <ul>
 * <li>a statement group run by an event (a button, a field event, the group before it) is a "run": the fields it writes
 * are noted, and when it returns each field written fires its "data" event once, in the order the fields were first
 * written (a whole record written, by "set empty" or by being handed to a program, counts as every one of its fields;
 * a group field as itself and the fields inside it); a field written outside a run fires at once;</li>
 * <li>a field event can run another group, enable or disable a widget, or click a button (a disabled button ignores the
 * click); a group that was run by an ExecutablePart then tells it ran ("hasExecuted"), which can run the next one;</li>
 * <li>a program is called with XDCONTROL and the records; when the call does not go through every record keeps its
 * values and sysVar.errorCode is "SVCFAIL".</li>
 * </ul>
 */
public abstract class CarScreen {
    private static final Map<String, CarLayout> LAYOUTS = new ConcurrentHashMap<>();
    /** what a field event, button or "hasExecuted" does */
    private record Act(String kind, String target, String field, Object constant) {
        static Act run(String group) { return new Act("run", group, null, null); }
        static Act click(String widget) { return new Act("click", widget, null, null); }
        static Act enable(String widget) { return new Act("enable", widget, null, null); }
        static Act disable(String widget) { return new Act("disable", widget, null, null); }
        static Act set(String var, String field, Object constant) { return new Act("set", var, field, constant); }
    }

    /** the screen's connections: "VAR.FIELD data", "screen.WIDGET.event" or "GROUP.hasExecuted" -> what it does, in order */
    private static final Map<String, List<Act>> EVENTS = new HashMap<>();

    private static void wire(String event, Act a) {
        EVENTS.computeIfAbsent(event.toUpperCase(Locale.ROOT), k -> new ArrayList<>()).add(a);
    }

    static {
        wire("screen.Push_Button1.clicked", Act.run("VHCF01IS-LIST"));
        wire("screen.Push_Button321.clicked", Act.run("VHCF01IS-UPDATE"));
        wire("screen.Push_Button3.clicked", Act.run("VHCF01IS-CLEAR"));
        wire("VHCF01IW-FLAG.DISABLE-UPDATE data", Act.disable("Push_Button321"));
        wire("VHCF01IW-FLAG.ENABLE-UPDATE data", Act.enable("Push_Button321"));
        wire("screen.Push_Button33.clicked", Act.run("VHCF01IS-PRINT"));
        wire("screen.VHCF01.openedWidget", Act.run("VHCF01IS-INIT"));
        wire("VHCF01IW-FLAG.EXE-LIST data", Act.run("VHCF01IS-LIST"));
        wire("VHCF01IW-FLAG.X-IS-NOT-SELECT data", Act.disable("Group_Box51"));
        wire("VHCF01IW-FLAG.X-IS-SELECT data", Act.enable("Group_Box51"));
        wire("VHCF01IW-FLAG.Y-IS-NOT-SELECT data", Act.disable("Group_Box5"));
        wire("VHCF01IW-FLAG.Y-IS-SELECT data", Act.enable("Group_Box5"));
        wire("screen.AxleSer1.clicked", Act.set("VHCF01IW-PARM", "SER-PARM", "AXLE1"));
        wire("VHCF01IW-PARM.SER-PARM data", Act.run("VHCF01IS-CLICK"));
        wire("VHCF01IW-FLAG.DISABLE-AXLE-01 data", Act.disable("AxleSer1"));
        wire("VHCF01IW-FLAG.DISABLE-AXLE-02 data", Act.disable("AxleSer2"));
        wire("VHCF01IW-FLAG.DISABLE-AXLE-03 data", Act.click("Push_Button21"));
        wire("VHCF01IW-FLAG.DISABLE-AXLE-04 data", Act.disable("AxleSer4"));
        wire("VHCF01IW-FLAG.DISABLE-DISC-02 data", Act.click("Push_Button2"));
        wire("VHCF01IW-FLAG.DISABLE-DISC-03 data", Act.disable("discSer3"));
        wire("VHCF01IW-FLAG.DISABLE-DISC-04 data", Act.click("Push_Button22"));
        wire("VHCF01IW-FLAG.DISABLE-TM-01 data", Act.disable("TmSer1"));
        wire("VHCF01IW-FLAG.DISABLE-TM-02 data", Act.disable("TmSer2"));
        wire("VHCF01IW-FLAG.DISABLE-TM-03 data", Act.disable("TmSer3"));
        wire("VHCF01IW-FLAG.DISABLE-TM-04 data", Act.click("Push_Button23"));
        wire("VHCF01IW-FLAG.ENABLE-AXLE-01 data", Act.enable("AxleSer1"));
        wire("VHCF01IW-FLAG.ENABLE-AXLE-02 data", Act.enable("AxleSer2"));
        wire("VHCF01IW-FLAG.ENABLE-AXLE-03 data", Act.enable("AxleSer3"));
        wire("VHCF01IW-FLAG.ENABLE-AXLE-04 data", Act.enable("AxleSer4"));
        wire("VHCF01IW-FLAG.ENABLE-DISC-02 data", Act.enable("discSer2"));
        wire("VHCF01IW-FLAG.ENABLE-DISC-03 data", Act.enable("discSer3"));
        wire("VHCF01IW-FLAG.ENABLE-DISC-04 data", Act.enable("discSer4"));
        wire("VHCF01IW-FLAG.ENABLE-TM-01 data", Act.enable("TmSer1"));
        wire("VHCF01IW-FLAG.ENABLE-TM-02 data", Act.enable("TmSer2"));
        wire("VHCF01IW-FLAG.ENABLE-TM-03 data", Act.enable("TmSer3"));
        wire("VHCF01IW-FLAG.ENABLE-TM-04 data", Act.enable("TmSer4"));
        wire("VHCF01IW-FLAG.ENABLE-DISC-01 data", Act.enable("discSer31"));
        wire("VHCF01IW-FLAG.DISABLE-DISC-01 data", Act.click("Push_Button4"));
        wire("screen.Push_Button2.clicked", Act.disable("discSer2"));
        wire("screen.Push_Button4.clicked", Act.disable("discSer31"));
        wire("screen.Push_Button21.clicked", Act.disable("AxleSer3"));
        wire("screen.Push_Button22.clicked", Act.disable("discSer4"));
        wire("screen.Push_Button23.clicked", Act.disable("TmSer4"));
        wire("screen.AxleSer2.clicked", Act.set("VHCF01IW-PARM", "SER-PARM", "AXLE2"));
        wire("screen.discSer31.clicked", Act.set("VHCF01IW-PARM", "SER-PARM", "DISC1"));
        wire("screen.discSer2.clicked", Act.set("VHCF01IW-PARM", "SER-PARM", "DISC2"));
        wire("screen.TmSer1.clicked", Act.set("VHCF01IW-PARM", "SER-PARM", "TM1"));
        wire("screen.TmSer2.clicked", Act.set("VHCF01IW-PARM", "SER-PARM", "TM2"));
        wire("VHCF01IW-FLAG.DISABLE-TRUCK-X data", Act.disable("TruckSerX"));
        wire("VHCF01IW-FLAG.DISABLE-TRUCK-Y data", Act.disable("TruckSerY"));
        wire("screen.AxleSer3.clicked", Act.set("VHCF01IW-PARM", "SER-PARM", "AXLE3"));
        wire("screen.AxleSer4.clicked", Act.set("VHCF01IW-PARM", "SER-PARM", "AXLE4"));
        wire("screen.discSer3.clicked", Act.set("VHCF01IW-PARM", "SER-PARM", "DISC3"));
        wire("screen.discSer4.clicked", Act.set("VHCF01IW-PARM", "SER-PARM", "DISC4"));
        wire("screen.TmSer3.clicked", Act.set("VHCF01IW-PARM", "SER-PARM", "TM3"));
        wire("screen.TmSer4.clicked", Act.set("VHCF01IW-PARM", "SER-PARM", "TM4"));
        wire("VHCF01IW-FLAG.TM1-GEO-EDIT data", Act.enable("Text33313111"));
        wire("VHCF01IW-FLAG.TM1-GEO-EDIT data", Act.enable("Text333111111"));
        wire("VHCF01IW-FLAG.TM1-GEO-EDIT data", Act.enable("Text333121111"));
        wire("VHCF01IW-FLAG.TM2-GEO-EDIT data", Act.enable("Text332213111"));
        wire("VHCF01IW-FLAG.TM2-GEO-EDIT data", Act.enable("Text3322111111"));
        wire("VHCF01IW-FLAG.TM2-GEO-EDIT data", Act.enable("Text3322121111"));
        wire("VHCF01IW-FLAG.TM3-GEO-EDIT data", Act.enable("Text3331311"));
        wire("VHCF01IW-FLAG.TM3-GEO-EDIT data", Act.enable("Text33311111"));
        wire("VHCF01IW-FLAG.TM3-GEO-EDIT data", Act.enable("Text33312111"));
        wire("VHCF01IW-FLAG.TM4-GEO-EDIT data", Act.enable("Text33221311"));
        wire("VHCF01IW-FLAG.TM4-GEO-EDIT data", Act.enable("Text332211111"));
        wire("VHCF01IW-FLAG.TM4-GEO-EDIT data", Act.enable("Text332212111"));
        wire("VHCF01IW-FLAG.WHEEL12-EDIT data", Act.enable("Text551"));
        wire("VHCF01IW-FLAG.WHEEL12-EDIT data", Act.enable("Text5411"));
        wire("VHCF01IW-FLAG.WHEEL12-EDIT data", Act.enable("Text5121"));
        wire("VHCF01IW-FLAG.WHEEL12-EDIT data", Act.enable("Text51111"));
        wire("VHCF01IW-FLAG.WHEEL34-EDIT data", Act.enable("Text5221"));
        wire("VHCF01IW-FLAG.WHEEL34-EDIT data", Act.enable("Text52111"));
        wire("VHCF01IW-FLAG.WHEEL34-EDIT data", Act.enable("Text5321"));
        wire("VHCF01IW-FLAG.WHEEL34-EDIT data", Act.enable("Text53111"));
        wire("VHCF01IW-FLAG.WHEEL56-EDIT data", Act.enable("Text55"));
        wire("VHCF01IW-FLAG.WHEEL56-EDIT data", Act.enable("Text541"));
        wire("VHCF01IW-FLAG.WHEEL56-EDIT data", Act.enable("Text512"));
        wire("VHCF01IW-FLAG.WHEEL56-EDIT data", Act.enable("Text5111"));
        wire("VHCF01IW-FLAG.WHEEL78-EDIT data", Act.enable("Text522"));
        wire("VHCF01IW-FLAG.WHEEL78-EDIT data", Act.enable("Text53112"));
        wire("VHCF01IW-FLAG.WHEEL78-EDIT data", Act.enable("Text532"));
        wire("VHCF01IW-FLAG.WHEEL78-EDIT data", Act.enable("Text5311"));
        wire("VHCF01IW-FLAG.TM1-GEO-UNEDIT data", Act.disable("Text33313111"));
        wire("VHCF01IW-FLAG.TM1-GEO-UNEDIT data", Act.disable("Text333111111"));
        wire("VHCF01IW-FLAG.TM1-GEO-UNEDIT data", Act.disable("Text333121111"));
        wire("VHCF01IW-FLAG.TM2-GEO-UNEDIT data", Act.disable("Text332213111"));
        wire("VHCF01IW-FLAG.TM2-GEO-UNEDIT data", Act.disable("Text3322111111"));
        wire("VHCF01IW-FLAG.TM2-GEO-UNEDIT data", Act.disable("Text3322121111"));
        wire("VHCF01IW-FLAG.TM3-GEO-UNEDIT data", Act.disable("Text3331311"));
        wire("VHCF01IW-FLAG.TM3-GEO-UNEDIT data", Act.disable("Text33311111"));
        wire("VHCF01IW-FLAG.TM3-GEO-UNEDIT data", Act.disable("Text33312111"));
        wire("VHCF01IW-FLAG.TM4-GEO-UNEDIT data", Act.disable("Text33221311"));
        wire("VHCF01IW-FLAG.TM4-GEO-UNEDIT data", Act.disable("Text332211111"));
        wire("VHCF01IW-FLAG.TM4-GEO-UNEDIT data", Act.disable("Text332212111"));
        wire("VHCF01IW-FLAG.WHEEL12-UNEDIT data", Act.disable("Text551"));
        wire("VHCF01IW-FLAG.WHEEL12-UNEDIT data", Act.disable("Text5411"));
        wire("VHCF01IW-FLAG.WHEEL12-UNEDIT data", Act.disable("Text5121"));
        wire("VHCF01IW-FLAG.WHEEL12-UNEDIT data", Act.disable("Text51111"));
        wire("VHCF01IW-FLAG.WHEEL34-UNEDIT data", Act.disable("Text5221"));
        wire("VHCF01IW-FLAG.WHEEL34-UNEDIT data", Act.disable("Text52111"));
        wire("VHCF01IW-FLAG.WHEEL34-UNEDIT data", Act.disable("Text5321"));
        wire("VHCF01IW-FLAG.WHEEL34-UNEDIT data", Act.disable("Text53111"));
        wire("VHCF01IW-FLAG.WHEEL56-UNEDIT data", Act.disable("Text55"));
        wire("VHCF01IW-FLAG.WHEEL56-UNEDIT data", Act.disable("Text541"));
        wire("VHCF01IW-FLAG.WHEEL56-UNEDIT data", Act.disable("Text512"));
        wire("VHCF01IW-FLAG.WHEEL56-UNEDIT data", Act.disable("Text5111"));
        wire("VHCF01IW-FLAG.WHEEL78-UNEDIT data", Act.disable("Text522"));
        wire("VHCF01IW-FLAG.WHEEL78-UNEDIT data", Act.disable("Text53112"));
        wire("VHCF01IW-FLAG.WHEEL78-UNEDIT data", Act.disable("Text532"));
        wire("VHCF01IW-FLAG.WHEEL78-UNEDIT data", Act.disable("Text5311"));
        wire("VHCF01IW-FLAG.AXLE1-EDIT data", Act.enable("Text321"));
        wire("VHCF01IW-FLAG.AXLE1-UNEDIT data", Act.disable("Text321"));
        wire("VHCF01IW-FLAG.AXLE2-EDIT data", Act.enable("Text3111"));
        wire("VHCF01IW-FLAG.AXLE2-UNEDIT data", Act.disable("Text3111"));
        wire("VHCF01IW-FLAG.AXLE3-EDIT data", Act.enable("Text32"));
        wire("VHCF01IW-FLAG.AXLE3-UNEDIT data", Act.disable("Text32"));
        wire("VHCF01IW-FLAG.AXLE4-EDIT data", Act.enable("Text311"));
        wire("VHCF01IW-FLAG.AXLE4-UNEDIT data", Act.disable("Text311"));
        wire("VHCF01IW-FLAG.DISC2-UNEDIT data", Act.disable("Text33211"));
        wire("VHCF01IW-FLAG.DISC3-EDIT data", Act.enable("Text331"));
        wire("VHCF01IW-FLAG.DISC3-UNEDIT data", Act.disable("Text331"));
        wire("VHCF01IW-FLAG.DISC4-EDIT data", Act.enable("Text3321"));
        wire("VHCF01IW-FLAG.DISC4-UNEDIT data", Act.disable("Text3321"));
        wire("VHCF01IW-FLAG.TM1-EDIT data", Act.enable("Text3332111"));
        wire("VHCF01IW-FLAG.TM1-UNEDIT data", Act.disable("Text3332111"));
        wire("VHCF01IW-FLAG.TM2-EDIT data", Act.enable("Text33222111"));
        wire("VHCF01IW-FLAG.TM2-UNEDIT data", Act.disable("Text33222111"));
        wire("VHCF01IW-FLAG.TM3-EDIT data", Act.enable("Text333211"));
        wire("VHCF01IW-FLAG.TM3-UNEDIT data", Act.disable("Text333211"));
        wire("VHCF01IW-FLAG.TM4-EDIT data", Act.enable("Text3322211"));
        wire("VHCF01IW-FLAG.TM4-UNEDIT data", Act.disable("Text3322211"));
        wire("VHCF01IW-FLAG.TRK-X-EDIT data", Act.enable("Text211"));
        wire("VHCF01IW-FLAG.TRK-X-UNEDIT data", Act.disable("Text211"));
        wire("VHCF01IW-FLAG.TRK-Y-EDIT data", Act.enable("Text21"));
        wire("VHCF01IW-FLAG.TRK-Y-UNEDIT data", Act.disable("Text21"));
        wire("screen.Push_Button32.clicked", Act.run("VHCF01IS-CLEAR"));
        wire("screen.VHCF01.aboutToOpenWidget", Act.click("Push_Button3"));
        wire("screen.Push_Button3.clicked", Act.enable("Push_Button1"));
        wire("VHCF01IW-FLAG2.LIST-DISABLE data", Act.disable("Push_Button1"));
        wire("VHCF01IW-FLAG2.LIST-ENABLE data", Act.enable("Push_Button1"));
        wire("screen.Push_Button3.clicked", Act.disable("Push_Button321"));
        wire("screen.Push_Button1.clicked", Act.disable("Drop-down_List1"));
        wire("screen.Push_Button1.clicked", Act.disable("Text1"));
        wire("screen.Push_Button3.clicked", Act.enable("Drop-down_List1"));
        wire("screen.Push_Button3.clicked", Act.enable("Text1"));
        wire("screen.Drop-down_List1.selectedItem", Act.run("VHCF01IS-INIT3"));
        wire("VHCF01IW-FLAG.DISC1-UNEDIT data", Act.disable("Text2"));
        wire("VHCF01IW-FLAG.DISC1-EDIT data", Act.enable("Text2"));
        wire("VHCF01IW-FLAG.DISC2-EDIT data", Act.enable("Text33211"));
        wire("screen.Push_Button3.clicked", Act.enable("Radio_Button_Set1"));
        wire("screen.Push_Button1.clicked", Act.disable("Radio_Button_Set1"));
        wire("VHCF01IW-FLAG.EMP-NO-EDIT data", Act.enable("Text34"));
        wire("VHCF01IW-FLAG.EMP-NOUNEDIT data", Act.disable("Text34"));
        wire("VHCF01IW-FLAG.SHOP-LOC-EDIT data", Act.enable("Drop-down_List3"));
        wire("VHCF01IW-FLAG.SHOP-LOC-UNEDIT data", Act.disable("Drop-down_List3"));
        wire("VHCF01IS-CLEAR.hasExecuted", Act.run("VHCF01IS-INIT4"));
        wire("VHCF01IW-FLAG.TM1-GEO-EDIT data", Act.enable("Text333131111"));
        wire("VHCF01IW-FLAG.TM1-GEO-UNEDIT data", Act.disable("Text333131111"));
        wire("VHCF01IW-FLAG.TM1-GEO-EDIT data", Act.enable("Text333131113"));
        wire("VHCF01IW-FLAG.TM1-GEO-UNEDIT data", Act.disable("Text333131113"));
        wire("VHCF01IW-FLAG.TM1-GEO-EDIT data", Act.enable("Text333131115"));
        wire("VHCF01IW-FLAG.TM1-GEO-UNEDIT data", Act.disable("Text333131115"));
        wire("VHCF01IW-FLAG.TM2-GEO-EDIT data", Act.enable("Text333131112"));
        wire("VHCF01IW-FLAG.TM2-GEO-UNEDIT data", Act.disable("Text333131112"));
        wire("VHCF01IW-FLAG.TM2-GEO-EDIT data", Act.enable("Text333131114"));
        wire("VHCF01IW-FLAG.TM2-GEO-UNEDIT data", Act.disable("Text333131114"));
        wire("VHCF01IW-FLAG.TM2-GEO-EDIT data", Act.enable("Text333131116"));
        wire("VHCF01IW-FLAG.TM2-GEO-UNEDIT data", Act.disable("Text333131116"));
        wire("VHCF01IW-FLAG.TM3-GEO-EDIT data", Act.enable("Text3322131112"));
        wire("VHCF01IW-FLAG.TM3-GEO-UNEDIT data", Act.disable("Text3322131112"));
        wire("VHCF01IW-FLAG.TM3-GEO-EDIT data", Act.enable("Text3322131113"));
        wire("VHCF01IW-FLAG.TM3-GEO-UNEDIT data", Act.disable("Text3322131113"));
        wire("VHCF01IW-FLAG.TM3-GEO-EDIT data", Act.enable("Text3322131115"));
        wire("VHCF01IW-FLAG.TM3-GEO-UNEDIT data", Act.disable("Text3322131115"));
        wire("VHCF01IW-FLAG.TM4-GEO-EDIT data", Act.enable("Text3322131111"));
        wire("VHCF01IW-FLAG.TM4-GEO-UNEDIT data", Act.disable("Text3322131111"));
        wire("VHCF01IW-FLAG.TM4-GEO-EDIT data", Act.enable("Text3322131114"));
        wire("VHCF01IW-FLAG.TM4-GEO-UNEDIT data", Act.disable("Text3322131114"));
        wire("VHCF01IW-FLAG.TM4-GEO-EDIT data", Act.enable("Text3322131116"));
        wire("VHCF01IW-FLAG.TM4-GEO-UNEDIT data", Act.disable("Text3322131116"));
        wire("VHCF01IS-INIT.hasExecuted", Act.run("VHCF01IS-INIT-X"));
        wire("VHCF01IS-INIT-X.hasExecuted", Act.run("VHCF01IS-GRP-ACCES"));
        wire("VHCF01IW-FLAG.DISC1-GEO-EDIT data", Act.enable("Text312211"));
        wire("VHCF01IW-FLAG.DISC1-GEO-UNEDIT data", Act.disable("Text312211"));
        wire("VHCF01IW-FLAG.DISC1-GEO-EDIT data", Act.enable("Text312212"));
        wire("VHCF01IW-FLAG.DISC1-GEO-UNEDIT data", Act.disable("Text312212"));
        wire("VHCF01IW-FLAG.DISC2-GEO-EDIT data", Act.enable("Text3123111"));
        wire("VHCF01IW-FLAG.DISC2-GEO-UNEDIT data", Act.disable("Text3123111"));
        wire("VHCF01IW-FLAG.DISC2-GEO-EDIT data", Act.enable("Text3123112"));
        wire("VHCF01IW-FLAG.DISC1-GEO-UNEDIT data", Act.disable("Text3123112"));
        wire("VHCF01IW-FLAG.DISC3-GEO-EDIT data", Act.enable("Text31222"));
        wire("VHCF01IW-FLAG.DISC3-GEO-UNEDIT data", Act.disable("Text31222"));
        wire("VHCF01IW-FLAG.DISC3-GEO-EDIT data", Act.enable("Text31223"));
        wire("VHCF01IW-FLAG.DISC3-GEO-UNEDIT data", Act.disable("Text31223"));
        wire("VHCF01IW-FLAG.DISC4-GEO-EDIT data", Act.enable("Text312312"));
        wire("VHCF01IW-FLAG.DISC4-GEO-UNEDIT data", Act.disable("Text312312"));
        wire("VHCF01IW-FLAG.DISC4-GEO-EDIT data", Act.enable("Text312313"));
        wire("VHCF01IW-FLAG.DISC4-GEO-UNEDIT data", Act.disable("Text312313"));
        wire("VHCF01IW-FLAG.DISABLE-TRUCK-X data", Act.disable("TruckSerX"));
        wire("VHCF01IW-FLAG.ENABLE-TRUCK-X data", Act.enable("TruckSerX"));
        wire("VHCF01IW-FLAG.DISABLE-TRUCK-Y data", Act.disable("TruckSerY"));
        wire("VHCF01IW-FLAG.ENABLE-TRUCK-Y data", Act.enable("TruckSerY"));
        wire("VHCF01IW-FLAG.DISABLE-TRUCK-Y data", Act.click("Push_Button21"));
        wire("screen.TruckSerX.clicked", Act.set("VHCF01IW-PARM", "SER-PARM", "TRUCK1"));
        wire("screen.TruckSerY.clicked", Act.set("VHCF01IW-PARM", "SER-PARM", "TRUCK2"));
        wire("VHCF01IW-FLAG.ENABLE-TRUCK-Y data", Act.enable("TruckSerY"));
        wire("screen.Text211.losingFocus", Act.set("VHCF01IW-PARM", "TRUCK", "X"));
        wire("screen.Text21.losingFocus", Act.set("VHCF01IW-PARM", "TRUCK", "Y"));
        wire("VHCF01IW-PARM.TRUCK data", Act.run("VHCF01IS-TRUCK"));
    }

    private final Map<String, CarMem> vars = new LinkedHashMap<>();

    protected final CarMem XXMESSAGE_77 = rec("XXMESSAGE_Level77Items");
    protected final CarMem XXEXT_CALL = rec("XXEXT_CALL_Level77Items");
    protected final CarMem IW_01 = rec("VHCF01IW-01");
    protected final CarMem XXMESSAGE = rec("XXMESSAGE");
    protected final CarMem XXDATEW = rec("XXDATEW");
    protected final CarMem XDCONTROL = rec("XDCONTROL");
    protected final CarMem XXREQUEST = rec("XXREQUEST");
    protected final CarMem XXCODES_DATA = rec("XXCODES_DATA");
    protected final CarMem IW_MSG = rec("VHCF01IW-MSG");
    protected final CarMem IW_FLAG = rec("VHCF01IW-FLAG");
    protected final CarMem IW = rec("VHCF01IW");
    protected final CarMem IW_CNT = rec("VHCF01IW-CNT");
    protected final CarMem IW_TRIGGER = rec("VHCF01IW-TRIGGER");
    protected final CarMem G_DATA = rec("VHCF01G_DATA");
    protected final CarMem G_CRIT = rec("VHCF01G_CRIT");
    protected final CarMem A_CRIT = rec("VHCF01A_CRIT");
    protected final CarMem A_DATA = rec("VHCF01A_DATA");
    protected final CarMem B_DATA = rec("VHCF01B_DATA");
    protected final CarMem B_CRIT = rec("VHCF01B_CRIT");
    protected final CarMem C_DATA = rec("VHCF01C_DATA");
    protected final CarMem C_CRIT = rec("VHCF01C_CRIT");
    protected final CarMem IW_PASSVALUE = rec("VHCF01IW-PASSVALUE");
    protected final CarMem F_CRIT = rec("VHCF01F_CRIT");
    protected final CarMem F_DATA = rec("VHCF01F_DATA");
    protected final CarMem IW_SAVE = rec("VHCF01IW-SAVE");
    protected final CarMem D_CRIT = rec("VHCF01D_CRIT");
    protected final CarMem D_DATA = rec("VHCF01D_DATA");
    protected final CarMem H_DATA = rec("VHCF01H_DATA");
    protected final CarMem H_CRIT = rec("VHCF01H_CRIT");
    protected final CarMem J_CRIT = rec("VHCF01J_CRIT");
    protected final CarMem J_DATA = rec("VHCF01J_DATA");
    protected final CarMem K_CRIT = rec("VHCF01K_CRIT");
    protected final CarMem K_DATA = rec("VHCF01K_DATA");
    protected final CarMem L_DATA = rec("VHCF01L_DATA");
    protected final CarMem L_CRIT = rec("VHCF01L_CRIT");
    protected final CarMem M_DATA = rec("VHCF01M_DATA");
    protected final CarMem M_CRIT = rec("VHCF01M_CRIT");
    protected final CarMem N_CRIT = rec("VHCF01N_CRIT");
    protected final CarMem N_DATA = rec("VHCF01N_DATA");
    protected final CarMem P_CRIT = rec("VHCF01P_CRIT");
    protected final CarMem P_DATA = rec("VHCF01P_DATA");
    protected final CarMem Q_DATA = rec("VHCF01Q_DATA");
    protected final CarMem Q_CRIT = rec("VHCF01Q_CRIT");
    protected final CarMem IW_PARM = rec("VHCF01IW-PARM");
    protected final CarMem S_DATA = rec("VHCF01S_DATA");
    protected final CarMem S_CRIT = rec("VHCF01S_CRIT");
    protected final CarMem IW_03 = rec("VHCF01IW-03");
    protected final CarMem IW_CLICK = rec("VHCF01IW-CLICK");
    protected final CarMem IW_COLOR = rec("VHCF01IW-COLOR");
    protected final CarMem T_DATA = rec("VHCF01T_DATA");
    protected final CarMem T_CRIT = rec("VHCF01T_CRIT");
    protected final CarMem IW_SV2 = rec("VHCF01IW-SV2");
    protected final CarMem IW_SV3 = rec("VHCF01IW-SV3");
    protected final CarMem U_DATA = rec("VHCF01U_DATA");
    protected final CarMem U_CRIT = rec("VHCF01U_CRIT");
    protected final CarMem V_CRIT = rec("VHCF01V_CRIT");
    protected final CarMem V_DATA = rec("VHCF01V_DATA");
    protected final CarMem IW_FLAG2 = rec("VHCF01IW-FLAG2");
    protected final CarMem IW05_PASSVALUE = rec("VHCF05IW-PASSVALUE");
    protected final CarMem IW_FLAG3 = rec("VHCF01IW-FLAG3");
    protected final CarMem F_CRIT_Y = rec("VHCF01F_CRIT_Y");
    protected final CarMem F_CRIT_X = rec("VHCF01F_CRIT_X");
    protected final CarMem T_CRIT_X = rec("VHCF01T_CRIT_X");
    protected final CarMem T_DATA_1 = rec("VHCF01T_DATA_1");
    protected final CarMem S_DATA_1 = rec("VHCF01S_DATA_1");
    protected final CarMem F_DATA_1 = rec("VHCF01F_DATA_1");
    protected final CarMem IW_SAVEX = rec("VHCF01IW-SAVEX");
    protected final CarMem VH01A01_DATA = rec("VH01A01_DATA");
    protected final CarMem VH01A02_DATA = rec("VH01A02_DATA");
    protected final CarMem VH01A02_CRIT = rec("VH01A02_CRIT");
    protected final CarMem W_CRIT = rec("VHCF01W_CRIT");
    protected final CarMem W_DATA = rec("VHCF01W_DATA");
    protected final CarMem X_CRIT = rec("VHCF01X_CRIT");
    protected final CarMem X_DATA = rec("VHCF01X_DATA");

    private final Backend backend;
    private final Clock clock;
    private final Map<String, Boolean> enabled = new HashMap<>();
    private final Deque<List<Object[]>> frames = new ArrayDeque<>();
    /** the statement groups, by their old names */
    private final Map<String, Runnable> groups = new HashMap<>();
    /** sysVar.errorCode after the last program call */
    protected String errorCode = "00000000";
    /** sysVar.arrayIndex */
    protected int arrayIndex;

    protected CarScreen(Backend backend, Clock clock) {
        this.backend = backend;
        this.clock = clock;
        for (CarMem m : vars.values()) m.listen(this::written);
        enabled.put("TEXT341", false);
        enabled.put("TEXT3411", false);
    }

    private CarMem rec(String var) {
        String type = CarLayouts.TYPES.get(var);
        CarLayout l = LAYOUTS.computeIfAbsent(type, t -> new CarLayout(t.substring(t.lastIndexOf('.') + 1), CarLayouts.SPECS.get(t)));
        CarMem m = new CarMem(var, l);
        vars.put(var.toUpperCase(Locale.ROOT), m);
        return m;
    }

    /** a record variable by its old name */
    protected CarMem var(String name) {
        CarMem m = vars.get(name.toUpperCase(Locale.ROOT));
        if (m == null) throw new IllegalArgumentException("no record " + name);
        return m;
    }

    /** registers a statement group under its old name (the connections run it by that name) */
    protected void group(String name, Runnable body) {
        groups.put(name.toUpperCase(Locale.ROOT), body);
    }

    // ---- the runtime ---------------------------------------------------------------------------------------------

    private void written(CarMem rec, Path path) {
        if (frames.isEmpty()) signal(List.<Object[]>of(new Object[]{rec, path}));
        else frames.peek().add(new Object[]{rec, path});
    }

    /** runs one statement group as an event runs it: its field events fire after it returns */
    protected void run(String group) {
        Runnable body = groups.get(group.toUpperCase(Locale.ROOT));
        if (body == null) throw new IllegalStateException("no statement group " + group);
        frames.push(new ArrayList<>());
        List<Object[]> mine;
        try {
            body.run();
        } finally {
            mine = frames.pop();
        }
        signal(mine);
    }

    private void signal(List<Object[]> written) {
        Set<String> seen = new LinkedHashSet<>();
        for (Object[] w : written) {
            CarMem r = (CarMem) w[0];
            Path p = (Path) w[1];
            List<String> fields = new ArrayList<>();
            if (p == null) names(r.layout.fields, fields);
            else {
                fields.add(p.field().name());
                names(p.field().children(), fields);
            }
            for (String f : fields) {
                if (!seen.add((r.name + "." + f).toUpperCase(Locale.ROOT))) continue;
                act(r.name, f + " data");
            }
        }
    }

    private static void names(List<Field> fields, List<String> out) {
        for (Field f : fields) {
            if (!f.filler()) out.add(f.name());
            names(f.children(), out);
        }
    }

    private void act(String source, String event) {
        List<Act> list = EVENTS.get((source + "." + event).toUpperCase(Locale.ROOT));
        if (list == null) return;
        for (Act a : list) {
            switch (a.kind()) {
                case "set" -> var(a.target()).set(a.field(), a.constant());
                case "run" -> {
                    run(a.target());
                    act(a.target(), "hasExecuted");
                }
                case "click" -> { if (enabled(a.target())) act("screen." + a.target(), "clicked"); }
                case "enable", "disable" -> enabled.put(a.target().toUpperCase(Locale.ROOT), a.kind().equals("enable"));
                default -> throw new IllegalStateException(a.kind());
            }
        }
    }

    /** a widget event, e.g. ("Push_Button321", "clicked"); a disabled button does nothing */
    protected void fire(String widget, String event) {
        if (event.equals("clicked") && !enabled(widget)) return;
        act("screen." + widget, event);
    }

    /** whether a widget is enabled now */
    public boolean enabled(String widget) {
        return enabled.getOrDefault(widget.toUpperCase(Locale.ROOT), true);
    }

    /** the old menus passed the user group and terminal id down: every record field the screens use for them gets them */
    protected void signOn(String group, String terminal) {
        for (CarMem r : List.copyOf(vars.values())) {
            if (r.name.equalsIgnoreCase("XDCONTROL")) continue;
            for (String f : List.of("USER-GRP", "USER-GROUP", "USER_GRP", "USERGRP", "STORE-USER-GRP")) {
                if (r.layout.has(f) && r.layout.path(f).dims().isEmpty()) r.set(f, group);
            }
            for (String f : List.of("TERM-ID", "TERM_ID")) {
                if (r.layout.has(f) && r.layout.path(f).dims().isEmpty()) r.set(f, terminal);
            }
        }
    }

    /** the window opens: its aboutToOpenWidget actions, then its openedWidget actions */
    protected void opened() {
        for (String ev : List.of("aboutToOpenWidget", "openedWidget")) act("screen.VHCF01", ev);
    }

    // ---- what the statement groups use ---------------------------------------------------------------------------

    /**
     * {@code try call "PROGRAM"(records); end}: the records go by their names (the programs' parameter names); when the
     * call does not go through they keep their values and errorCode is "SVCFAIL". Either way each record handed over
     * counts as written whole.
     */
    protected void call(String program, CarMem... records) {
        Map<String, Map<String, Object>> in = new LinkedHashMap<>();
        for (CarMem r : records) in.put(r.name, r.values());
        try {
            Map<String, Map<String, Object>> out = backend.call(program, in);
            for (CarMem r : records) {
                Map<String, Object> back = out.get(r.name);
                if (back != null) r.load(back);
            }
            errorCode = "00000000";
        } catch (BackendException e) {
            errorCode = "SVCFAIL";
        }
        for (CarMem r : records) r.touched();
    }

    /** EGL comparison (==): numbers numerically, text blank padded, text against a number numerically when it is one */
    protected static boolean eq(Object a, Object b) {
        return CarMem.compare(a, b) == 0;
    }

    protected static boolean ne(Object a, Object b) {
        return CarMem.compare(a, b) != 0;
    }

    protected static int cmp(Object a, Object b) {
        return CarMem.compare(a, b);
    }

    /** a field's value as an expression reads it (text untrimmed, numbers as BigDecimal) */
    protected static Object v(CarMem.Ref r) {
        return r.read();
    }

    /** a value as text, as EGL's concatenation takes it (a field's characters untrimmed) */
    protected static String s(Object o) {
        return CarMem.string(o instanceof CarMem.Ref r ? r.read() : o);
    }

    /** a value as a number (text that is not one counts as 0) */
    protected static BigDecimal n(Object o) {
        return CarMem.number(o instanceof CarMem.Ref r ? r.read() : o);
    }

    /** {@code value in ARRAY}: whether an element equals it (sysVar.arrayIndex is its index, or 0) */
    protected boolean in(Object value, CarMem rec, String arrayField) {
        Path p = rec.layout.path(arrayField);
        int occurs = p.dims().get(0).occurs();
        for (int i = 1; i <= occurs; i++) {
            if (eq(rec.at(arrayField, i).read(), value)) { arrayIndex = i; return true; }
        }
        arrayIndex = 0;
        return false;
    }

    /** the screen's clock (sysVar dates) */
    protected LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
