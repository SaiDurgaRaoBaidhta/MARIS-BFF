package com.bart.maris.rules.config;

import com.bart.maris.rules.Backend;
import com.bart.maris.rules.Egl;
import com.bart.maris.rules.Programs;
import com.bart.maris.rules.Rec;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Axle / gear box maintenance (old VHCF06I). Translated from VHCF06IS-CLEAR (with CLEAR-X and AXLE), VHCF06IS-SELECTION
 * (with GEAR), VHCF06IS-LIST, LISTX, VALIDATE, M-DATA, GEO-DATA / GEO-DATX (VHCF06A, VHCF06K, VHCF06L), DATA-SAVE,
 * SET-ON-OF, BUTTONS, and Update: VHCF06IS-UPDATE, PRE-UPD, VALD-AXLE / VALD-GEAR with V-GEAR, V-BEAR, V-NEAR (VHCF06C),
 * V-GEAR2, V-BEAR2, V-NEAR2, V-GEAR-1Y / 6Y (VHCF06D), V-WHEEL, V-WHEEX (VHCF01P), UPD-AXLE with UPD-AXLED (VHCF06I),
 * UPD-ONLY (VHCF06J), OFF (VHCF06F), ON (VHCF06H, G-WHEEL: VHCF01J; G-BEAR), ITEMCOUNT (VHCF06M), and UPD-GEAR (VHCF06G).
 *
 * <p>Which boxes the user may check and whether Update is on are the screen's VHCF06IW-TRIGGER connections: each statement
 * group's trigger writes take effect when it returns, in the order the fields were first written in that group.
 *
 * <p>Kept as the screen did it: the opening Clear leaves AXLE-SELECTION 0, so an axle is listed even with a blank serial;
 * wheel 2's "On" uses wheel 1's stock number and the flange check for wheel 2 is "&lt; 0" (wheel 1: "&lt;= 0"); the wheel
 * serial put on is whatever VHCF01J hands back (its criteria are never filled); the 1- and 6-year date checks keep
 * VHCF06D's INVALID-DATE from the call before when the call does not go through; VHCF06C's INVALID-CMPNT likewise; the "On"
 * and "Update" steps set VHCF06F_CRIT.SUB-JOB-DOC-NO (not their own record's).
 */
public final class AxleRules {
    private static final DateTimeFormatter YYYYMMDD = DateTimeFormatter.ofPattern("yyyyMMdd");

    /** VHCF06IW-TRIGGER field -> the widgets its "data" event enables (true) or disables (false), in connection order */
    private static final Map<String, List<Map.Entry<String, Boolean>>> EVENTS = new HashMap<>();
    static {
        pair("B-OFF", "Toggle_Button12");
        pair("B-ON", "Toggle_Button111");
        pair("GEAR-OFF", "Toggle_Button1", "Toggle_Button3");
        pair("GEAR-ON", "Toggle_Button11");
        pair("N-OFF", "Toggle_Button13");
        pair("N-ON", "Toggle_Button112");
        pair("WHEEL-01-OFF", "Toggle_Button14", "Toggle_Button2");
        pair("WHEEL-01-ON", "Toggle_Button113");
        pair("WHEEL-02-OFF", "Toggle_Button15", "Toggle_Button4");
        pair("WHEEL-02-ON", "Toggle_Button114");
        pair("HUB-DATE", "Text3", "Toggle_Button5");
        pair("AXLE-RECON-DATE", "Text22", "Toggle_Button6");
        EVENTS.put("ENABLE-GEAR-MOD", List.of(Map.entry("Push_Button7", true), Map.entry("Toggle_Button3", true)));
        EVENTS.put("DISABLE-GEAR-MOD", List.of(Map.entry("Push_Button7", false)));
        EVENTS.put("ENABLE-UPDATE", List.of(Map.entry("Push_Button2", true)));
        EVENTS.put("DISABLE-UPDATE", List.of(Map.entry("Push_Button2", false)));
        EVENTS.put("LIST-DISABLE", List.of(Map.entry("Push_Button1", false)));
    }

    private static void pair(String prefix, String... widgets) {
        EVENTS.put(prefix + "-ENABLE", java.util.Arrays.stream(widgets).map(w -> Map.entry(w, true)).toList());
        EVENTS.put(prefix + "-DISABLE", java.util.Arrays.stream(widgets).map(w -> Map.entry(w, false)).toList());
    }

    /** the CHAR fields of VHCF06IW this screen uses, with their lengths */
    private static final Map<String, Integer> IW = new LinkedHashMap<>();
    static {
        for (Object[] f : new Object[][] {{"AXLE-SERIAL-NO", 12}, {"GEAR-SERIAL-NO", 12}, {"SELECTION-ERROR", 1}, {"AXLE-REBUILT-DATE", 10},
                {"AXLE-HUB-COUP-REPL-DATE", 10}, {"GEAR-BOX-SERIAL-NO", 12}, {"GEAR-DATE-REBUILT", 10}, {"GEAR-DATE-REBUILT-UPDATE", 1}, {"B-SERIAL-NO", 12},
                {"BEAR-B-DATE-REBUILT", 10}, {"N-SERIAL-NO", 12}, {"BEAR-N-DATE-REBUILT", 10}, {"AXLE-DATE-LAST-UPD", 10}, {"AXLE-TIME-LAST-UPD", 8},
                {"AXLE-TERM-LAST-UPD", 15}, {"GEAR-DATE-LAST-UPD", 10}, {"GEAR-TIME-LAST-UPD", 8}, {"GEAR-TERM-LAST-UPD", 15}, {"BEAR-B-DATE-LAST-UPD", 10},
                {"BEAR-B-TIME-LAST-UPD", 8}, {"BEAR-N-DATE-LAST-UPD", 10}, {"BEAR-N-TIME-LAST-UPD", 8}, {"BEAR-B-TERM-LAST-UPD", 15},
                {"BEAR-N-TERM-LAST-UPD", 15}, {"WHEEL-01-DATE-LAST-UPD", 10}, {"WHEEL-01-TIME-LAST-UPD", 8}, {"WHEEL-01-TERM-LAST-UPD", 15},
                {"WHEEL-02-DATE-LAST-UPD", 10}, {"WHEEL-02-TIME-LAST-UPD", 8}, {"WHEEL-02-TERM-LAST-UPD", 15}, {"B-CHECK-OFF", 1}, {"B-CHECK-ON", 1},
                {"N-CHECK-OFF", 1}, {"N-CHECK-ON", 1}, {"WHEEL-01-SERIAL-NO", 12}, {"WHEEL-02-SERIAL-NO", 12}, {"WHEEL-01-CHECK-OFF", 1},
                {"WHEEL-01-CHECK-ON", 1}, {"WHEEL-02-CHECK-OFF", 1}, {"WHEEL-02-CHECK-ON", 1}, {"WHEEL-01-CHECK-UPDATE", 1}, {"WHEEL-02-CHECK-UPDATE", 1},
                {"GEAR-CHECK-ON", 1}, {"GEAR-CHECK-OFF", 1}, {"GEAR-CHECK-UPDATE", 1}, {"HUB-DATE-CHECK-UPDATE", 1}, {"AXLE-DATE-CHECK-UPDATE", 1},
                {"DATE-REMOVED", 10}, {"CAR-NO", 4}, {"HOME-YRD", 3}, {"AXLE-STOCK-NO", 9}, {"GEAR-BOX-STOCK-NO", 9}, {"B-STOCK-NO", 9},
                {"N-STOCK-NO", 9}, {"WHEEL-01-STOCK-NO", 9}, {"WHEEL-02-STOCK-NO", 9}, {"GEAR-POSN-CD", 1}, {"B-POSN-CD", 1}, {"N-POSN-CD", 1},
                {"WHEEL-01-POSN-CD", 1}, {"WHEEL-02-POSN-CD", 1}, {"AXLE-POSN-CD", 1}, {"AXLE-SERIAL-STAT", 3}}) IW.put((String) f[0], (Integer) f[1]);
    }
    /** the DECIMAL(9,3) measurement fields of VHCF06IW */
    private static final List<String> MEASUREMENTS = List.of("FLANGE-01-MEASUREMENT", "DIAMETER-01-MEASUREMENT", "FLANGE-02-MEASUREMENT", "DIAMETER-02-MEASUREMENT");

    private final Programs programs;
    private final Clock clock;
    /** VH01A01_DATA.TERM-ID, handed down on sign-on (char 15) */
    private final String terminal;

    private final Map<String, String> iw = new HashMap<>();
    private final Map<String, BigDecimal> measure = new HashMap<>();
    private long axleSelection;
    /** VHCF06IW-SAVE */
    private final Map<String, String> save = new HashMap<>();
    // VHCF06IW-PASSVALUE
    private String parentStock = "", parentSerial = "", jobNo = "", bearSerialDate = "", testingDate = "";
    private final Map<String, String> parentPosn = new HashMap<>();
    private long subJobDocNo;
    /** VHCF06IW-MESSAGE: FINAL-MESSAGE (120) and the parts of MESSAGE-A2 .. A8 */
    private String finalMessage = "";
    private final Map<String, String> msg = new HashMap<>();
    private BigDecimal a66 = BigDecimal.ZERO, a68 = BigDecimal.ZERO;
    private String errorFlag = "", okayToRun = "";
    /** the widgets' enabled state (a widget not listed is enabled) */
    private final Map<String, Boolean> enabled = new HashMap<>();
    /** the trigger fields written by the statement group running now, in first-write order */
    private Set<String> written = new LinkedHashSet<>();

    private final Rec aCrit = new Rec("VHCF06A_CRIT"), aData = new Rec("VHCF06A_DATA");
    private final Rec cCrit = new Rec("VHCF06C_CRIT"), cData = new Rec("VHCF06C_DATA");
    private final Rec dCrit = new Rec("VHCF06D_CRIT"), dData = new Rec("VHCF06D_DATA");
    private final Rec fCrit = new Rec("VHCF06F_CRIT"), fData = new Rec("VHCF06F_DATA"), fData1 = new Rec("VHCF06F_DATA_1");
    private final Rec hCrit = new Rec("VHCF06H_CRIT"), hData = new Rec("VHCF06H_DATA"), hData1 = new Rec("VHCF06H_DATA_1");
    private final Rec iCrit = new Rec("VHCF06I_CRIT"), iData = new Rec("VHCF06I_DATA"), iData1 = new Rec("VHCF06I_DATA_1");
    private final Rec jCrit = new Rec("VHCF06J_CRIT"), jData = new Rec("VHCF06J_DATA");
    private final Rec gCrit = new Rec("VHCF06G_CRIT"), gData = new Rec("VHCF06G_DATA");
    private final Rec pCrit = new Rec("VHCF01P_CRIT"), pData = new Rec("VHCF01P_DATA");
    private final Rec wCrit = new Rec("VHCF01J_CRIT"), wData = new Rec("VHCF01J_DATA");

    public AxleRules(Backend backend, Clock clock, String terminal) {
        this.programs = new Programs(backend);
        this.clock = clock;
        this.terminal = Egl.fit(terminal, 15);
        clearIw();
        for (String k : List.of("GEAR", "BEAR-B", "BEAR-N", "WHEEL-01", "WHEEL-02")) parentPosn.put(k, "");
        for (String k : List.of("AXLE-REBUILT-DATE", "AXLE-HUB-COUP-REPL-DATE", "GEAR-DATE-REBUILT", "GEAR-BOX-SERIAL-NO", "B-SERIAL-NO", "N-SERIAL-NO")) save.put(k, "");
    }

    // ---- VHCF06IW access -------------------------------------------------------------------------------------

    private String iw(String f) {
        return iw.getOrDefault(f, "");
    }

    private void iw(String f, String v) {
        iw.put(f, Egl.fit(v, IW.get(f)));
    }

    private void clearIw() {
        for (String f : IW.keySet()) iw.put(f, "");
        for (String f : MEASUREMENTS) measure.put(f, BigDecimal.ZERO.setScale(3));
        axleSelection = 0;
    }

    /** a value stored in a DECIMAL(9,3) field: 3 places (cut), 9 digits kept, sign kept */
    static BigDecimal dec93(BigDecimal v) {
        BigDecimal n = v.setScale(3, RoundingMode.DOWN);
        BigInteger u = n.unscaledValue(), kept = u.abs().mod(BigInteger.TEN.pow(9));
        return new BigDecimal(u.signum() < 0 ? kept.negate() : kept, 3);
    }

    /** text typed into a decimal box: the number it reads as (0 when it is not one) */
    static BigDecimal number(String s) {
        String t = s == null ? "" : s.strip();
        if (t.isEmpty()) return BigDecimal.ZERO;
        try {
            return new BigDecimal(t.startsWith("+") ? t.substring(1) : t);
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    private static BigDecimal decimal(Rec r, String path) {
        Object v = r.get(path);
        if (v instanceof BigDecimal b) return b;
        if (v instanceof Number n) return new BigDecimal(n.toString());
        return number(v == null ? "" : v.toString());
    }

    /** a NUM(len, decimals) field's characters: its digits (sign dropped, high-order digits cut) */
    static String zoned(BigDecimal v, int len, int decimals) {
        BigInteger u = v.setScale(decimals, RoundingMode.DOWN).unscaledValue().abs().mod(BigInteger.TEN.pow(len));
        return Egl.zoned(u.longValue(), len);
    }

    // ---- statement groups and their trigger events -------------------------------------------------------------

    private void trig(String field) {
        written.add(field);
    }

    /** a statement group returned: its trigger fields' events, in first-write order */
    private void signal() {
        for (String f : written) {
            for (Map.Entry<String, Boolean> e : EVENTS.getOrDefault(f, List.of())) enabled.put(e.getKey(), e.getValue());
        }
        written = new LinkedHashSet<>();
    }

    public boolean enabled(String widget) {
        return enabled.getOrDefault(widget, true);
    }

    // ---- opening, choosing, List -------------------------------------------------------------------------------

    /** the window opens: VHCF06IS-CLEAR, then Clear clicked (CLEAR again, the List button enabled) */
    public void open() {
        clear();
        signal();
        clear();
        signal();
        enabled.put("Push_Button1", true);
    }

    /** VHCF06IS-CLEAR */
    private void clear() {
        clearIw();
        msg.clear();
        finalMessage = "";
        clearX();
        axleTriggers();
        for (String t : List.of("DISABLE-AXLE-MOD", "DISABLE-GEAR-MOD", "DISABLE-BBEAR-MOD", "DISABLE-NBEAR-MOD")) trig(t);
    }

    /** VHCF06IS-CLEAR-X */
    private void clearX() {
        for (String t : List.of("GEAR-ON-DISABLE", "GEAR-OFF-DISABLE", "B-ON-DISABLE", "B-OFF-DISABLE", "N-ON-DISABLE", "N-OFF-DISABLE",
                "WHEEL-01-OFF-DISABLE", "WHEEL-01-ON-DISABLE", "WHEEL-02-OFF-DISABLE", "WHEEL-02-ON-DISABLE")) trig(t);
    }

    /** VHCF06IS-AXLE */
    private void axleTriggers() {
        trig("AXLE-CONFIGURATION-ENABLE");
        trig("AXLE-RECON-DATE-ENABLE");
        trig("HUB-DATE-ENABLE");
        trig("DATE-REBUILT-ENABLE");
        trig(Egl.blank(iw("GEAR-BOX-SERIAL-NO")) ? "GEAR-SERIAL-ENABLE" : "GEAR-SERIAL-DISABLE");
        trig(!Egl.blank(iw("B-SERIAL-NO")) ? "B-SERIAL-DISABLE" : "B-SERIAL-ENABLE");
        trig("B-DATE-REBUILT-ENABLE");
        trig(!Egl.blank(iw("N-SERIAL-NO")) ? "N-SERIAL-DISABLE" : "N-SERIAL-ENABLE");
        for (String t : List.of("N-DATE-REBUILT-ENABLE", "FLANGE-01-ENABLE", "FLANGE-02-ENABLE", "DIAMETER-01-ENABLE", "DIAMETER-02-ENABLE")) trig(t);
    }

    /** "Gearbox Serial No:" chosen: AXLE-SELECTION 2, then VHCF06IS-SELECTION */
    public void chooseGearBox() {
        axleSelection = 2;
        trig("GEAR-SERIAL-CURSOR");
        trig("AXLE-SERIAL-DISABLE");
        trig("GEARBOX-SERIAL-ENABLE");
        iw("GEAR-SERIAL-NO", "");
        for (String t : List.of("AXLE-CONFIGURATION-DISABLE", "AXLE-RECON-DATE-DISABLE", "HUB-DATE-DISABLE", "DATE-REBUILT-DISABLE", "B-SERIAL-DISABLE",
                "B-DATE-REBUILT-DISABLE", "N-SERIAL-DISABLE", "N-DATE-REBUILT-DISABLE", "FLANGE-01-DISABLE", "FLANGE-02-DISABLE", "DIAMETER-01-DISABLE",
                "DIAMETER-02-DISABLE", "GEAR-OFF-DISABLE", "GEAR-ON-DISABLE", "B-OFF-DISABLE", "B-ON-DISABLE", "N-OFF-DISABLE", "N-ON-DISABLE",
                "WHEEL-01-OFF-DISABLE", "WHEEL-01-ON-DISABLE", "WHEEL-02-OFF-DISABLE", "WHEEL-02-ON-DISABLE", "GEAR-SERIAL-DISABLE")) trig(t);
        signal();
    }

    /** the serial typed into the axle (or gear box) selection box */
    public void typeSerial(boolean gear, String serial) {
        iw(gear ? "GEAR-SERIAL-NO" : "AXLE-SERIAL-NO", serial);
    }

    /** List clicked (nothing happens while it is disabled): VHCF06IS-LIST */
    public void list() {
        if (!enabled("Push_Button1")) return;
        msg.clear();
        finalMessage = "";
        iw("SELECTION-ERROR", "");
        if (axleSelection == 1 && Egl.blank(iw("AXLE-SERIAL-NO"))) {
            iw("SELECTION-ERROR", "Y");
            trig("AXLE-SERIAL-CURSOR");
            trig("SELECT-CRIT-ENABLE");
            finalMessage = "Please enter Axle Serial No. in the selection box";
        }
        if (axleSelection == 2 && Egl.blank(iw("GEAR-SERIAL-NO"))) {
            iw("SELECTION-ERROR", "Y");
            trig("GEAR-SERIAL-CURSOR");
            trig("SELECT-CRIT-ENABLE");
            finalMessage = "Please enter Gear Serial No. in the selection box";
        }
        if (Egl.blank(iw("SELECTION-ERROR"))) {
            trig("SELECT-CRIT-DISABLE");
            listX();
        }
        signal();
    }

    /** VHCF06IS-LISTX: VHCF06A, then VALIDATE and BUTTONS */
    private void listX() {
        aData.clear();
        aCrit.set("axleSerialNo", iw("AXLE-SERIAL-NO"));
        aCrit.set("gearSerialNo", iw("GEAR-SERIAL-NO"));
        programs.call("VHCF06A", aCrit, aData);
        long urc = programs.urc();
        if (urc != 0 && urc != 4 && urc != 100) return;
        validate();
        if (!Egl.blank(iw("AXLE-SERIAL-NO"))) trig("ENABLE-AXLE-MOD");
        if (!Egl.blank(iw("GEAR-BOX-SERIAL-NO"))) trig("ENABLE-GEAR-MOD");
        if (!Egl.blank(iw("B-SERIAL-NO"))) trig("ENABLE-BBEAR-MOD");
        if (!Egl.blank(iw("N-SERIAL-NO"))) trig("ENABLE-NBEAR-MOD");
    }

    private String a(int row, String field) {
        return row >= 1 && row <= 100 ? aData.text("dataRow[" + row + "]." + field) : "";
    }

    /** VHCF06IS-VALIDATE */
    private void validate() {
        if (Egl.eq(aCrit.text("axleNotFound"), "Y")) {
            listError("Component does not exist, please use add comonent GUI to add it");
        } else if (Egl.eq(a(1, "serialStat"), "SRP")) {
            listError("Component does not exist");
        } else if (Egl.eq(a(1, "serialStat"), "CAR")) {
            msg.put("A1-1", Egl.fit("Update not allowed.  Component still on car", 45));
            msg.put("A7-1", Egl.fit("SEC REPR: Axle ", 20));
            msg.put("A7-2", Egl.fit(iw("AXLE-SERIAL-NO"), 11));
            msg.put("A7-3", Egl.fit(" Is On Car No", 15));
            msg.put("A7-4", Egl.fit(a(1, "carNo"), 11));
            exception();
            listError(a7());
        } else if (!Egl.blank(iw("GEAR-SERIAL-NO")) && Egl.blank(a(1, "cmpntSerialNo"))) {
            listError("Gear Box Serial No Not Exist");
        } else {
            trig("ENABLE-UPDATE");
            trig("SELECT-CRIT-DISABLE");
            moveData();
            setOnOff();
        }
    }

    private void listError(String text) {
        finalMessage = Egl.fit(text, 120);
        trig("SELECT-CRIT-ENABLE");
        trig("DISABLE-UPDATE");
        trig("ERROR-FLAG");
        errorFlag = "Y";
        clearX();
    }

    /** VHCF06IS-UPEXCP: the "on car" exception written (VHCF06L) */
    private void exception() {
        Rec l = new Rec("VHCF06L_DATA");
        l.set("termLastUpd", terminal);
        l.set("carNo", a(1, "carNo"));
        l.set("homeYrd", a(1, "homeYrd"));
        l.set("cmpntEquipType", "AXLE");
        l.set("cmpntSerialNo", a(1, "cmpntSerialNo"));
        l.set("stockNo", a(1, "stockNox"));
        l.set("posnCd", a(1, "posnCd"));
        l.set("serialStat", a(1, "serialStat"));
        l.set("exceptText", a7());
        programs.call("VHCF06L", l);
    }

    private String part(String key, int len) {
        return Egl.pad(msg.getOrDefault(key, ""), len);
    }

    /** VHCF06IW-MESSAGE.MESSAGE-A7: A7-1 (20), A7-2 (11), A7-3 (15), A7-4 (11), A7-5 (6) */
    private String a7() {
        return part("A7-1", 20) + part("A7-2", 11) + part("A7-3", 15) + part("A7-4", 11) + part("A7-5", 6);
    }

    /** VHCF06IS-M-DATA: the listed components into the screen's fields, then DATA-SAVE */
    private void moveData() {
        iw("DATE-REMOVED", a(1, "dateLastRemoved"));
        iw("CAR-NO", a(1, "carNo"));
        iw("HOME-YRD", a(1, "homeYrd"));
        jobNo = Egl.fit(a(1, "jobNo"), 6);
        subJobDocNo = Egl.smallint(aData.num("dataRow[1].subJobDocNo"));
        iw("AXLE-SERIAL-STAT", a(1, "serialStat"));
        long count = aCrit.num("listCounter");
        long c = 1;
        int steps = 0;
        while (c <= count) {
            if (++steps > 100_000) throw new IllegalStateException("the screen logic did not finish (loop)");
            int i = (int) c;
            String type = a(i, "cmpntEquipType"), posn = a(i, "posnCd");
            if (Egl.eq(type, "AXLE")) {
                iw("AXLE-REBUILT-DATE", a(i, "dateBuyRebuilt"));
                iw("AXLE-HUB-COUP-REPL-DATE", a(i, "dateHubCoupRepl"));
                iw("AXLE-DATE-LAST-UPD", a(i, "dateLastUpd"));
                iw("AXLE-TIME-LAST-UPD", a(i, "timeLastUpd"));
                iw("AXLE-TERM-LAST-UPD", a(i, "termLastUpd"));
                iw("AXLE-STOCK-NO", a(i, "stockNox"));
                iw("AXLE-POSN-CD", posn);
            } else if (Egl.eq(type, "GEAR BOX")) {
                iw("GEAR-BOX-SERIAL-NO", a(i, "cmpntSerialNo"));
                iw("GEAR-DATE-REBUILT", a(i, "dateBuyRebuilt"));
                iw("GEAR-DATE-LAST-UPD", a(i, "dateLastUpd"));
                iw("GEAR-TIME-LAST-UPD", a(i, "timeLastUpd"));
                iw("GEAR-TERM-LAST-UPD", a(i, "termLastUpd"));
                iw("GEAR-BOX-STOCK-NO", a(i, "stockNox"));
                parent(i, "GEAR");
                iw("GEAR-POSN-CD", posn);
            } else if (Egl.eq(type, "BEARING")) {
                if (Egl.eq(posn, "B")) {
                    iw("B-SERIAL-NO", a(i, "cmpntSerialNo"));
                    iw("BEAR-B-DATE-LAST-UPD", a(i, "dateLastUpd"));
                    iw("BEAR-B-TIME-LAST-UPD", a(i, "timeLastUpd"));
                    iw("BEAR-B-TERM-LAST-UPD", a(i, "termLastUpd"));
                    iw("BEAR-B-DATE-REBUILT", a(i, "dateBuyRebuilt"));
                    iw("B-STOCK-NO", a(i, "stockNox"));
                    parent(i, "BEAR-B");
                    iw("B-POSN-CD", posn);
                } else if (Egl.eq(posn, "N")) {
                    iw("N-SERIAL-NO", a(i, "cmpntSerialNo"));
                    iw("BEAR-N-DATE-LAST-UPD", a(i, "dateLastUpd"));
                    iw("BEAR-N-TIME-LAST-UPD", a(i, "timeLastUpd"));
                    iw("BEAR-N-TERM-LAST-UPD", a(i, "termLastUpd"));
                    iw("BEAR-N-DATE-REBUILT", a(i, "dateBuyRebuilt"));
                    iw("N-STOCK-NO", a(i, "stockNox"));
                    parent(i, "BEAR-N");
                    iw("N-POSN-CD", posn);
                }
            } else if (Egl.eq(type, "WHEEL")) {
                String w = Egl.eq(posn, "B") ? "01" : Egl.eq(posn, "N") ? "02" : null;
                if (w != null) {
                    iw("WHEEL-" + w + "-SERIAL-NO", a(i, "cmpntSerialNo"));
                    iw("WHEEL-" + w + "-DATE-LAST-UPD", a(i, "dateLastUpd"));
                    iw("WHEEL-" + w + "-TIME-LAST-UPD", a(i, "timeLastUpd"));
                    iw("WHEEL-" + w + "-TERM-LAST-UPD", a(i, "termLastUpd"));
                    iw("WHEEL-" + w + "-STOCK-NO", a(i, "stockNox"));
                    parent(i, "WHEEL-" + w);
                    iw("WHEEL-" + w + "-POSN-CD", posn);
                    measurements(w);
                }
            }
            c = Egl.num(c + 1, 3);
        }
        for (String k : save.keySet()) save.put(k, iw(k));                // VHCF06IS-DATA-SAVE
    }

    private void parent(int i, String which) {
        parentStock = Egl.fit(a(i, "parentStockNo"), 9);
        parentSerial = Egl.fit(a(i, "parentSerialNo"), 12);
        parentPosn.put(which, Egl.fit(a(i, "parentPosnCd"), 2));
    }

    /** VHCF06IS-GEO-DATA / GEO-DATX: the wheel's flange and diameter (VHCF06K) */
    private void measurements(String w) {
        Rec kCrit = new Rec("VHCF06K_CRIT"), kData = new Rec("VHCF06K_DATA");
        kCrit.set("stockNo", iw("WHEEL-" + w + "-STOCK-NO"));
        kCrit.set("cmpntSerialNo", iw("WHEEL-" + w + "-SERIAL-NO"));
        programs.call("VHCF06K", kCrit, kData);
        long urc = programs.urc();
        if (urc == 0 || urc == 4 || urc == 100) {
            measure.put("FLANGE-" + w + "-MEASUREMENT", dec93(decimal(kData, "measurementFlange")));
            measure.put("DIAMETER-" + w + "-MEASUREMENT", dec93(decimal(kData, "measurementDiameter")));
        }
    }

    /** VHCF06IS-SET-ON-OF */
    private void setOnOff() {
        if (!Egl.blank(iw("AXLE-SERIAL-NO")) && Egl.blank(iw("GEAR-SERIAL-NO"))) {
            onOff("GEAR", "GEAR-BOX-SERIAL-NO");
            onOff("B", "B-SERIAL-NO");
            onOff("N", "N-SERIAL-NO");
            onOff("WHEEL-01", "WHEEL-01-SERIAL-NO");
            onOff("WHEEL-02", "WHEEL-02-SERIAL-NO");
            trig(Egl.blank(iw("GEAR-BOX-SERIAL-NO")) ? "GEAR-SERIAL-ENABLE" : "GEAR-SERIAL-DISABLE");
            trig(!Egl.blank(iw("B-SERIAL-NO")) ? "B-SERIAL-DISABLE" : "B-SERIAL-ENABLE");
            trig("B-DATE-REBUILT-ENABLE");
            trig(!Egl.blank(iw("N-SERIAL-NO")) ? "N-SERIAL-DISABLE" : "N-SERIAL-ENABLE");
        }
        if (!Egl.blank(iw("GEAR-SERIAL-NO")) && Egl.blank(iw("AXLE-SERIAL-NO"))) {
            for (String t : List.of("B-ON-DISABLE", "B-OFF-DISABLE", "N-ON-DISABLE", "N-OFF-DISABLE", "WHEEL-01-ON-DISABLE", "WHEEL-01-OFF-DISABLE",
                    "WHEEL-02-ON-DISABLE", "WHEEL-02-OFF-DISABLE", "DATE-REBUILT-ENABLE")) trig(t);
            if (!Egl.blank(iw("GEAR-BOX-SERIAL-NO"))) trig("GEAR-SERIAL-DISABLE");
        }
    }

    /** a part on the axle can come off, not on; a missing one can go on, not off */
    private void onOff(String p, String serialField) {
        if (!Egl.blank(iw(serialField))) {
            trig(p + "-ON-DISABLE");
            trig(p + "-OFF-ENABLE");
        } else {
            trig(p + "-ON-ENABLE");
            trig(p + "-OFF-DISABLE");
        }
    }

    // ---- the user's changes ----------------------------------------------------------------------------------

    /** a value typed into one of the screen's boxes (a measurement box reads it as a number) */
    public void type(String field, String value) {
        if (MEASUREMENTS.contains(field)) measure.put(field, dec93(number(value)));
        else iw(field, value == null ? "" : value);
    }

    /** a box checked: its field gets "1" */
    public void check(String field) {
        iw(field, "1");
    }

    private boolean checked(String f) {
        return Egl.eq(iw(f), "1");
    }

    // ---- Update ------------------------------------------------------------------------------------------------

    /** Update clicked (nothing happens while it is disabled): VHCF06IS-UPDATE */
    public void update() {
        if (!enabled("Push_Button2")) return;
        msg.clear();
        finalMessage = "";
        okayToRun = "Y";
        boolean any = List.of("GEAR-CHECK-OFF", "GEAR-CHECK-ON", "AXLE-DATE-CHECK-UPDATE", "B-CHECK-OFF", "N-CHECK-OFF", "B-CHECK-ON", "N-CHECK-ON",
                "WHEEL-01-CHECK-OFF", "WHEEL-02-CHECK-OFF", "WHEEL-01-CHECK-ON", "WHEEL-02-CHECK-ON", "WHEEL-01-CHECK-UPDATE", "WHEEL-02-CHECK-UPDATE",
                "HUB-DATE-CHECK-UPDATE", "GEAR-DATE-REBUILT-UPDATE").stream().anyMatch(this::checked);
        if (any) {
            for (String w : List.of("01", "02")) {
                if (checked("WHEEL-" + w + "-CHECK-OFF") && checked("WHEEL-" + w + "-CHECK-UPDATE")) {
                    okayToRun = "N";
                    finalMessage = "YOU HAVE UPDATE AND OFF BOX BOTH CHECKED, PLEASE ONLY CHECK UPDATE OR OFF";
                }
            }
            if (Egl.eq(okayToRun, "Y")) {
                msg.clear();                                                // VHCF06IS-PRE-UPD
                finalMessage = "";
                errorFlag = "";
                trig("ERROR-FLAG");
                if (!Egl.blank(iw("AXLE-SERIAL-NO"))) {
                    validateAxle();
                    if (!Egl.eq(errorFlag, "Y")) updateAxle();
                } else if (!Egl.blank(iw("GEAR-SERIAL-NO"))) {
                    validateGear();
                    if (!Egl.eq(errorFlag, "Y")) updateGear();
                }
            }
        } else {
            finalMessage = "PLEASE CHECK AT LEAST ONE BOX, NO BOXES WERE CHECKED";
            okayToRun = "N";
        }
        if (Egl.eq(okayToRun, "Y") && !Egl.eq(errorFlag, "Y")) {
            trig("DISABLE-UPDATE");
            trig("LIST-DISABLE");
        }
        signal();
    }

    private void error(String text) {
        finalMessage = Egl.fit(text, 120);
        errorFlag = "Y";
        trig("ERROR-FLAG");
    }

    /** the gear box checks shared by VALD-AXLE and VALD-GEAR (date rebuilt required; serial required for "On") */
    private void gearChecks() {
        if (!Egl.blank(iw("GEAR-BOX-SERIAL-NO")) && Egl.blank(iw("GEAR-DATE-REBUILT"))) {
            msg.put("A2-1", "Date Rebuilt required for Component");
            msg.put("A2-2", "Gear Box");
            msg.put("A2-3", " Serial No ");
            msg.put("A2-4", iw("GEAR-BOX-SERIAL-NO"));
            error(part("A2-1", 36) + part("A2-2", 8) + part("A2-3", 11) + part("A2-4", 12));
        }
        if (checked("GEAR-CHECK-ON") && Egl.blank(iw("GEAR-BOX-SERIAL-NO"))) onRequired("Gear Box");
    }

    private void onRequired(String what) {
        msg.put("A3-1", "Serial Number for Component ");
        msg.put("A3-2", what);
        msg.put("A3-3", " is required for the 'On' action.");
        error(part("A3-1", 28) + part("A3-2", 8) + part("A3-3", 33));
    }

    /** VHCF06IS-VALD-AXLE */
    private void validateAxle() {
        gearChecks();
        if (checked("B-CHECK-ON") && Egl.blank(iw("B-SERIAL-NO"))) onRequired("Bearing");
        if (checked("N-CHECK-ON") && Egl.blank(iw("N-SERIAL-NO"))) onRequired("Bearing");
        if (checked("WHEEL-01-CHECK-ON") && !Egl.blank(iw("WHEEL-01-SERIAL-NO"))
                && (measure.get("FLANGE-01-MEASUREMENT").signum() <= 0 || measure.get("DIAMETER-01-MEASUREMENT").signum() <= 0)) {
            error("Flange or Diameter input required for Wheel 'On' Processing");
        }
        if (Egl.blank(iw("AXLE-REBUILT-DATE"))) error("Please enter axle rebuilt date");
        if (Egl.blank(iw("AXLE-HUB-COUP-REPL-DATE"))) error("Please enter axle hub coupling repl date");
        if (checked("WHEEL-02-CHECK-ON") && !Egl.blank(iw("WHEEL-02-SERIAL-NO"))
                && (measure.get("FLANGE-02-MEASUREMENT").signum() < 0 || measure.get("DIAMETER-02-MEASUREMENT").signum() <= 0)) {
            error("Flange or Diameter input required for Wheel 'On' Processing");
        }
        if (!Egl.eq(save.get("GEAR-BOX-SERIAL-NO"), iw("GEAR-BOX-SERIAL-NO"))) {
            checkComponent(iw("GEAR-BOX-SERIAL-NO"), "GEAR BOX");
            if (Egl.eq(cCrit.text("invalidCmpnt"), "Y")) error("Gear Box Serial No invalid");
            else componentPlace("GEAR");
        }
        if (!Egl.eq(save.get("B-SERIAL-NO"), iw("B-SERIAL-NO"))) {
            checkComponent(iw("B-SERIAL-NO"), "BEARING");
            if (Egl.eq(cCrit.text("invalidCmpnt"), "Y")) error("B- Bearing Serial No invalid");
            else componentPlace("B");
        }
        if (!Egl.eq(save.get("N-SERIAL-NO"), iw("N-SERIAL-NO"))) {
            checkComponent(iw("N-SERIAL-NO"), "BEARING");
            if (Egl.eq(cCrit.text("invalidCmpnt"), "Y")) error("N-Bearing Serial No invalid");
            else componentPlace("N");
        }
        dateCheck("GEAR-DATE-REBUILT", false, "Gear Box Date Rebuilt", false);
        dateCheck("AXLE-REBUILT-DATE", false, "Axle Date Rebuilt", false);
        dateCheck("AXLE-HUB-COUP-REPL-DATE", checked("HUB-DATE-CHECK-UPDATE"), "Axle Hub Coup Repl Date", false);
        boolean w1 = checked("WHEEL-01-CHECK-ON") || checked("WHEEL-01-CHECK-OFF") || checked("WHEEL-01-CHECK-UPDATE");
        boolean w2 = checked("WHEEL-02-CHECK-ON") || checked("WHEEL-02-CHECK-OFF") || checked("WHEEL-02-CHECK-UPDATE");
        if (w1 || w2) {
            programs.call("VHCF01P", pCrit, pData);
            if (w1) wheelChecks("01");
            if (w2) wheelChecks("02");
        }
    }

    /** VHCF06IS-VALD-GEAR */
    private void validateGear() {
        gearChecks();
        dateCheck("GEAR-DATE-REBUILT", false, "Gear Box Date Rebuilt", true);
    }

    /** VHCF06IS-V-GEAR / V-BEAR / V-NEAR: VHCF06C for a serial */
    private void checkComponent(String serial, String type) {
        cCrit.set("cmpntSerialNo", serial);
        cCrit.set("cmpntEquipType", type);
        programs.call("VHCF06C", cCrit, cData);
    }

    /** VHCF06IS-V-GEAR2 / V-BEAR2 / V-NEAR2: where VHCF06C found the component */
    private void componentPlace(String which) {
        String stat = cData.text("serialStat"), serial = cCrit.text("cmpntSerialNo");
        if (Egl.eq(stat, "SRP")) {
            error("Component does not exist");
        } else if (Egl.eq(stat, "CAR")) {
            String[] t = switch (which) {
                case "GEAR" -> new String[] {" ON CAR: Gear Box ", " Is On CAR No "};
                case "B" -> new String[] {" ON CAR: B Bearing ", " Is On Car No   "};
                default -> new String[] {"SEC REPR: N Bearing ", " Is On Car No"};
            };
            a7(t[0], serial, t[1], cData.text("carNo"));
        } else if (!Egl.blank(cData.text("parentSerialNo")) && !Egl.blank(cData.text("parentEquipType"))) {
            if (which.equals("GEAR")) {
                msg.put("A4-1", "Gear Box");
                msg.put("A4-2", "Serial # ");
                msg.put("A4-3", Egl.fit(cData.text("cmpntSerialNo"), 12));
                msg.put("A4-4", "cannot be added.  ON  Axle, ");
                msg.put("A4-5", iw("AXLE-SERIAL-NO"));
                error(part("A4-1", 10) + part("A4-2", 9) + part("A4-3", 12) + part("A4-4", 30) + part("A4-5", 12));
            }
            String[] t = switch (which) {
                case "GEAR" -> new String[] {" ON AXLE: Gear Box ", " Is On AXLE No "};
                case "B" -> new String[] {" ON AXLE: B Bearing ", " Is On AXLE No  "};
                default -> new String[] {" ON AXLE: N Bearing ", " Is On AXLE No "};
            };
            a7(t[0], serial, t[1], cData.text("parentSerialNo"));
        }
    }

    private void a7(String p1, String p2, String p3, String p4) {
        msg.put("A7-1", Egl.fit(p1, 20));
        msg.put("A7-2", Egl.fit(p2, 11));
        msg.put("A7-3", Egl.fit(p3, 15));
        msg.put("A7-4", Egl.fit(p4, 11));
        error(a7());
    }

    /**
     * a changed date checked against VHCF06D's window: 6 years when it was blank before (historical), 1 year otherwise
     * ({@code force}: checked even if unchanged, as the hub date is when its box is checked); {@code gearScreen}: VALD-GEAR
     * also sets VHCF06C_CRIT.DATE-REBUILT for a historical date
     */
    private void dateCheck(String field, boolean force, String what, boolean gearScreen) {
        String now = iw(field), before = save.get(field);
        if (!(force || !Egl.eq(now, before)) || Egl.blank(now)) return;
        boolean historical = Egl.blank(before);
        if (historical && gearScreen) cCrit.set("dateRebuilt", now);
        String ymd = ComponentAddRules.ymd(now);
        dCrit.set("dateRebuilt", ymd);
        String d = Egl.pad(ymd, 10);
        testingDate = d.substring(0, 4) + d.substring(5, 7) + d.substring(8, 10);
        dCrit.set("wsParm", historical ? "6" : "1");
        programs.call("VHCF06D", dCrit, dData);
        long urc = programs.urc();
        if (urc == 0 || urc == 4 || urc == 100) {
            String system = LocalDateTime.now(clock).format(YYYYMMDD);
            if (Egl.compare(testingDate, system) <= 0 && Egl.compare(testingDate, finalDates()) >= 0) dCrit.set("invalidDate", "");
        }
        if (Egl.eq(dCrit.text("invalidDate"), "Y")) {
            error((historical ? "Historical " : "Updated ") + what + " invalid, must be within " + (historical ? "6" : "1") + " years of CURRENT_DATE");
        }
    }

    /** VHCF06D_CRIT.FINAL-DATES as text: FINAL-DATE-YYYY (4), -MM (2), -DD (2) */
    private String finalDates() {
        return Egl.pad(dCrit.text("finalDates.finalDateYyyy"), 4) + Egl.pad(dCrit.text("finalDates.finalDateMm"), 2) + Egl.pad(dCrit.text("finalDates.finalDateDd"), 2);
    }

    /** the flange and diameter checks of a wheel (VHCF06IS-V-WHEEL, V-WHEEX) */
    private void wheelChecks(String w) {
        String serial = iw("WHEEL-" + w + "-SERIAL-NO");
        BigDecimal flange = measure.get("FLANGE-" + w + "-MEASUREMENT"), diameter = measure.get("DIAMETER-" + w + "-MEASUREMENT");
        msg.put("A6-4", serial);
        msg.put("A6-2", "Flange " + w);
        msg.put("A8-4", serial);
        msg.put("A8-2", "Flange " + w);
        BigDecimal from = dec93(decimal(pData, "flangeValidFrom")), to = dec93(decimal(pData, "flangeValidTo"));
        if (flange.compareTo(from) < 0 || flange.compareTo(to) > 0) rangeError(" for Wheel ", from, to);
        String hold = zoned(flange, 9, 1);                                  // VHCF06IW.WHEEL-HOLD NUM(9,1): its last digit
        String remain = hold.substring(8, 9);
        if (!remain.equals("0") && !remain.equals("5")) {
            msg.put("A8-1", "Invalid ");
            msg.put("A8-3", " for Wheel ");
            msg.put("A8-5", "ENDING VALUE MUST 0 or 5");
            error(part("A8-1", 8) + part("A8-2", 12) + part("A8-3", 11) + part("A8-4", 12) + part("A8-5", 25));
        }
        msg.put("A6-4", serial);
        msg.put("A6-2", "Diameter " + w);
        BigDecimal dFrom = dec93(decimal(pData, "diameterValidFrom")), dTo = dec93(decimal(pData, "diameterValidTo"));
        if (diameter.compareTo(dFrom) < 0 || diameter.compareTo(dTo) > 0) rangeError(" for Wheel  ", dFrom, dTo);
    }

    private void rangeError(String forWheel, BigDecimal from, BigDecimal to) {
        msg.put("A6-1", "Invalid ");
        msg.put("A6-3", forWheel);
        msg.put("A6-5", "Must be within ");
        a66 = from;
        msg.put("A6-7", " and ");
        a68 = to;
        error(part("A6-1", 8) + part("A6-2", 12) + part("A6-3", 11) + part("A6-4", 12) + part("A6-5", 15) + zoned(a66, 9, 3) + part("A6-7", 5)
                + zoned(a68, 9, 3));
    }

    private String ymd(String mdy) {
        return ComponentAddRules.ymd(mdy);
    }

    /** VHCF06IS-G-BEAR: the bearing date follows the axle date (the typed one when its box is checked, else as listed) */
    private String bearingDate() {
        bearSerialDate = Egl.fit(ymd(checked("AXLE-DATE-CHECK-UPDATE") ? iw("AXLE-REBUILT-DATE") : save.get("AXLE-REBUILT-DATE")), 10);
        return bearSerialDate;
    }

    /** VHCF06IS-UPD-AXLE */
    private void updateAxle() {
        if (checked("AXLE-DATE-CHECK-UPDATE")) updateAxleDate();
        if (checked("WHEEL-01-CHECK-UPDATE") || checked("WHEEL-02-CHECK-UPDATE") || checked("HUB-DATE-CHECK-UPDATE") || checked("GEAR-DATE-REBUILT-UPDATE")) {
            updateOnly();
        }
        if (checked("GEAR-CHECK-OFF") || checked("B-CHECK-OFF") || checked("N-CHECK-OFF") || checked("WHEEL-01-CHECK-OFF") || checked("WHEEL-02-CHECK-OFF")) {
            partsOff();
        }
        if (checked("GEAR-CHECK-ON") || checked("B-CHECK-ON") || checked("N-CHECK-ON") || checked("WHEEL-01-CHECK-ON") || checked("WHEEL-02-CHECK-ON")) {
            partsOn();
        }
        itemCount();
    }

    private static String row(int i, String f) {
        return "dataRow[" + i + "]." + f;
    }

    private boolean ok(boolean with100) {
        long u = programs.urc();
        return u == 0 || u == 4 || with100 && u == 100;
    }

    /** VHCF06IS-UPD-AXLED: the axle's (and its bearings') date rebuilt (VHCF06I) */
    private void updateAxleDate() {
        iData.clear();
        iCrit.set("axleSerialNo", iw("AXLE-SERIAL-NO"));
        long finalCounter = 0;
        if (!Egl.eq(iw("AXLE-REBUILT-DATE"), save.get("AXLE-REBUILT-DATE"))) {
            int n = 1;
            iData.set(row(n, "cmpntEquipType"), "AXLE");
            iData.set(row(n, "cmpntSerialNo"), iw("AXLE-SERIAL-NO"));
            iData.set(row(n, "stockNo"), iw("AXLE-STOCK-NO"));
            iCrit.set("termLastUpd", terminal);
            iData.set(row(n, "dateBuyRebuilt"), ymd(iw("AXLE-REBUILT-DATE")));
            iData.set(row(n, "posnCd"), iw("AXLE-POSN-CD"));
            for (String b : List.of("B", "N")) {
                if (Egl.blank(iw(b + "-SERIAL-NO"))) continue;
                n++;
                iData.set(row(n, "cmpntEquipType"), "BEARING");
                iData.set(row(n, "cmpntSerialNo"), iw(b + "-SERIAL-NO"));
                iData.set(row(n, "stockNo"), iw(b + "-STOCK-NO"));
                iData.set(row(n, "parentStockNo"), parentStock);
                iData.set(row(n, "parentSerialNo"), parentSerial);
                iw("BEAR-" + b + "-DATE-REBUILT", iw("AXLE-REBUILT-DATE"));
                iData.set(row(n, "dateBuyRebuilt"), bearingDate());
                iData.set(row(n, "posnCd"), b);
            }
            finalCounter = n;
        }
        iData.set("sRecCnt", finalCounter);
        iCrit.set("jobNo", jobNo);
        fCrit.set("subJobDocNo", subJobDocNo);
        iCrit.set("carNo", iw("CAR-NO"));
        iCrit.set("homeYrd", iw("HOME-YRD"));
        if (finalCounter > 0) {
            programs.call("VHCF06I", iCrit, iData, iData1);
            if (!ok(false)) return;
            finalMessage = "COMPONENT(S)  ARE UPDATED";
        }
        if (Egl.eq(iCrit.text("databaseSw"), "Y")) finalMessage = "Database error, no Componet are changed";
    }

    /** VHCF06IS-UPD-ONLY: gear box date, hub date and wheel measurements (VHCF06J) */
    private void updateOnly() {
        jData.clear();
        int n = 1;
        long finalCounter = 0;
        if (checked("GEAR-DATE-REBUILT-UPDATE")) {
            jData.set(row(n, "cmpntEquipType"), "GEAR BOX");
            jData.set(row(n, "cmpntSerialNo"), iw("GEAR-BOX-SERIAL-NO"));
            jData.set(row(n, "stockNo"), iw("GEAR-BOX-STOCK-NO"));
            jData.set(row(n, "parentSerialNo"), iw("AXLE-SERIAL-NO"));
            jData.set(row(n, "parentStockNo"), iw("AXLE-STOCK-NO"));
            jData.set(row(n, "serialStat"), iw("AXLE-SERIAL-STAT"));
            jCrit.set("termLastUpd", terminal);
            jData.set(row(n, "dateBuyRebuilt"), ymd(iw("GEAR-DATE-REBUILT")));
            jData.set(row(n, "posnCd"), iw("GEAR-POSN-CD"));
            finalCounter = n++;
        }
        if (checked("HUB-DATE-CHECK-UPDATE")) {
            jData.set(row(n, "cmpntEquipType"), "AXLE");
            jData.set(row(n, "cmpntSerialNo"), iw("AXLE-SERIAL-NO"));
            jData.set(row(n, "stockNo"), iw("AXLE-STOCK-NO"));
            jData.set(row(n, "serialStat"), iw("AXLE-SERIAL-STAT"));
            jCrit.set("termLastUpd", terminal);
            jData.set(row(n, "dateHubCoupRepl"), ymd(iw("AXLE-HUB-COUP-REPL-DATE")));
            jData.set(row(n, "posnCd"), iw("AXLE-POSN-CD"));
            finalCounter = n++;
        }
        for (String w : List.of("01", "02")) {
            if (!checked("WHEEL-" + w + "-CHECK-UPDATE")) continue;
            jData.set(row(n, "cmpntEquipType"), "WHEEL");
            jData.set(row(n, "cmpntSerialNo"), iw("WHEEL-" + w + "-SERIAL-NO"));
            jData.set(row(n, "stockNo"), iw("WHEEL-" + w + "-STOCK-NO"));
            jCrit.set("termLastUpd", terminal);
            jData.set(row(n, "parentSerialNo"), iw("AXLE-SERIAL-NO"));
            jData.set(row(n, "parentStockNo"), iw("AXLE-STOCK-NO"));
            jData.set(row(n, "posnCd"), w.equals("01") ? "B" : "N");
            wheelMeasurements(jData, n, w);
            finalCounter = n++;
        }
        jData.set("sRecCnt", finalCounter);
        jCrit.set("jobNo", jobNo);
        fCrit.set("subJobDocNo", subJobDocNo);
        jCrit.set("carNo", iw("CAR-NO"));
        jCrit.set("homeYrd", iw("HOME-YRD"));
        if (finalCounter > 0) {
            programs.call("VHCF06J", jCrit, jData);
            if (!ok(false)) return;
            finalMessage = "COMPONENT(S)  ARE UPDATED";
        }
        if (Egl.eq(jCrit.text("databaseSw"), "Y")) finalMessage = "Database error, no Componet are changed";
    }

    private void wheelMeasurements(Rec data, int n, String w) {
        data.set(row(n, "measurement1"), measure.get("FLANGE-" + w + "-MEASUREMENT"));
        data.set(row(n, "geoDataName1"), "WHEEL FLNG FNGR");
        data.set(row(n, "measurement2"), measure.get("DIAMETER-" + w + "-MEASUREMENT"));
        data.set(row(n, "geoDataName2"), "WHEEL DIAMETER");
    }

    /** VHCF06IS-OFF: the checked parts taken off the axle (VHCF06F), one per row in gear, B, N, wheel 1, wheel 2 order */
    private void partsOff() {
        long finalCounter = 0;
        int row = 0;
        for (String p : List.of("GEAR", "B", "N", "WHEEL-01", "WHEEL-02")) {
            String check = p.equals("GEAR") ? "GEAR-CHECK-OFF" : p + "-CHECK-OFF";
            if (!checked(check)) continue;
            row++;
            boolean wheel = p.startsWith("WHEEL");
            String serialField = p.equals("GEAR") ? "GEAR-BOX-SERIAL-NO" : p + "-SERIAL-NO";
            String stockField = p.equals("GEAR") ? "GEAR-BOX-STOCK-NO" : p + "-STOCK-NO";
            fData.set(row(row, "cmpntEquipType"), p.equals("GEAR") ? "GEAR BOX" : wheel ? "WHEEL" : "BEARING");
            fData.set(row(row, "cmpntSerialNo"), iw(serialField));
            fData.set(row(row, "stockNo"), iw(stockField));
            fData.set(row(row, "parentStockNo"), parentStock);
            fData.set(row(row, "parentSerialNo"), parentSerial);
            fData.set(row(row, "parentPosnCd"), parentPosn.get(p.equals("GEAR") ? "GEAR" : wheel ? p : "BEAR-" + p));
            fCrit.set("termLastUpd", terminal);
            if (!wheel) {
                String date = p.equals("GEAR") ? "GEAR-DATE-REBUILT" : "BEAR-" + p + "-DATE-REBUILT";
                fData.set(row(row, "dateBuyRebuilt"), ymd(iw(date)));
            }
            if (p.equals("B") || p.equals("N")) fData.set(row(row, "posnCd"), p);
            finalCounter = row;
        }
        fData.set("sRecCnt", finalCounter);
        fCrit.set("jobNo", jobNo);
        fCrit.set("subJobDocNo", subJobDocNo);
        fCrit.set("carNo", iw("CAR-NO"));
        fCrit.set("homeYrd", iw("HOME-YRD"));
        if (finalCounter > 0) {
            programs.call("VHCF06F", fCrit, fData, fData1);
            if (!ok(true)) return;
            finalMessage = "COMPONENT(S) SELECTED ARE REMOVED";
        }
        if (Egl.eq(fCrit.text("databaseSw"), "Y")) finalMessage = "Database error, no Componet are removed";
    }

    /** VHCF06IS-ON: the checked parts put on the axle (VHCF06H) */
    private void partsOn() {
        hCrit.set("axleSerialNo", iw("AXLE-SERIAL-NO"));
        parentSerial = iw("AXLE-SERIAL-NO");
        parentStock = iw("AXLE-STOCK-NO");
        long finalCounter = 0;
        int row = 0;
        for (String p : List.of("GEAR", "B", "N", "WHEEL-01", "WHEEL-02")) {
            String check = p.equals("GEAR") ? "GEAR-CHECK-ON" : p + "-CHECK-ON";
            if (!checked(check)) continue;
            row++;
            switch (p) {
                case "GEAR" -> {
                    hData.set(row(row, "cmpntEquipType"), "GEAR BOX");
                    hData.set(row(row, "cmpntSerialNo"), iw("GEAR-BOX-SERIAL-NO"));
                    hData.set(row(row, "stockNo"), iw("GEAR-BOX-STOCK-NO"));
                    hData.set(row(row, "parentStockNo"), iw("AXLE-STOCK-NO"));
                    hData.set(row(row, "parentSerialNo"), iw("AXLE-SERIAL-NO"));
                    hCrit.set("termLastUpd", terminal);
                    hData.set(row(row, "dateBuyRebuilt"), ymd(iw("GEAR-DATE-REBUILT")));
                    hData.set(row(row, "posnCd"), iw("GEAR-POSN-CD"));
                }
                case "B", "N" -> {
                    hData.set(row(row, "cmpntEquipType"), "BEARING");
                    hData.set(row(row, "cmpntSerialNo"), iw(p + "-SERIAL-NO"));
                    hData.set(row(row, "stockNo"), iw(p + "-STOCK-NO"));
                    hCrit.set("termLastUpd", terminal);
                    hData.set(row(row, "parentSerialNo"), iw("AXLE-SERIAL-NO"));
                    hData.set(row(row, "parentStockNo"), iw("AXLE-STOCK-NO"));
                    hData.set(row(row, "dateBuyRebuilt"), bearingDate());
                    hData.set(row(row, "posnCd"), p);
                }
                default -> {
                    String w = p.substring(6);
                    hData.set(row(row, "cmpntEquipType"), "WHEEL");
                    programs.call("VHCF01J", wCrit, wData);                // VHCF06IS-G-WHEEL
                    hData.set(row(row, "cmpntSerialNo"), wheelSerial());
                    hData.set(row(row, "stockNo"), iw("WHEEL-01-STOCK-NO"));
                    hCrit.set("termLastUpd", terminal);
                    hData.set(row(row, "parentStockNo"), parentStock);
                    hData.set(row(row, "parentSerialNo"), parentSerial);
                    hData.set(row(row, "posnCd"), w.equals("01") ? "B" : "N");
                    wheelMeasurements(hData, row, w);
                }
            }
            finalCounter = row;
        }
        hData.set("sRecCnt", finalCounter);
        hCrit.set("jobNo", jobNo);
        fCrit.set("subJobDocNo", subJobDocNo);
        hCrit.set("carNo", iw("CAR-NO"));
        hCrit.set("homeYrd", iw("HOME-YRD"));
        if (finalCounter > 0) {
            programs.call("VHCF06H", hCrit, hData, hData1);
            if (!ok(false)) return;
            finalMessage = "COMPONENT(S) SELECTED ARE ADDED";
        }
        if (Egl.eq(hCrit.text("databaseSw"), "Y")) finalMessage = "Database error, no Componet are Added";
    }

    /** VHCF01J_DATA.WHEEL-SERIAL-NO as text: WHEEL-SER-1ST (1), WHEEL-SERIAL-CNT (NUMC 6, digits), WHEEL-SER-8TH (1) */
    private String wheelSerial() {
        return Egl.pad(wData.text("wheelSerialNo.wheelSer1st"), 1) + Egl.zoned(wData.num("wheelSerialNo.wheelSerialCnt"), 6)
                + Egl.pad(wData.text("wheelSerialNo.wheelSer8th"), 1);
    }

    /** VHCF06IS-ITEMCOUNT: the axle's history (VHCF06M) */
    private void itemCount() {
        Rec mCrit = new Rec("VHCF06M_CRIT"), mData = new Rec("VHCF06M_DATA");
        mData.set("cmpntEquipType", "AXLE");
        mData.set("cmpntSerialNo", iw("AXLE-SERIAL-NO"));
        mData.set("stockNo", iw("AXLE-STOCK-NO"));
        mCrit.set("termLastUpd", terminal);
        mData.set("histActionCd", "AXL");
        mData.set("carNo", iw("CAR-NO"));
        programs.call("VHCF06M", mCrit, mData);
        if (!ok(false)) return;
        finalMessage = "COMPONENT(S)  ARE UPDATED";
        if (Egl.eq(iCrit.text("databaseSw"), "Y")) finalMessage = "Database error, no Componet are changed";
    }

    /** VHCF06IS-UPD-GEAR (VHCF06G) */
    private void updateGear() {
        gCrit.set("jobNo", jobNo);
        gCrit.set("subJobDocNo", subJobDocNo);
        gCrit.set("carNo", iw("CAR-NO"));
        gData.set("homeYrd", iw("HOME-YRD"));
        gCrit.set("termLastUpd", terminal);
        gData.set("dateBuyRebuilt", ymd(iw("GEAR-DATE-REBUILT")));
        gData.set("cmpntEquipType", "GEAR BOX");
        gData.set("cmpntSerialNo", iw("GEAR-BOX-SERIAL-NO"));
        gData.set("stockNo", iw("GEAR-BOX-STOCK-NO"));
        gData.set("parentStockNo", parentStock);
        gData.set("parentSerialNo", parentSerial);
        gData.set("posnCd", iw("GEAR-POSN-CD"));
        programs.call("VHCF06G", gCrit, gData);
        if (ok(false)) finalMessage = "GEAR BOX IS UPDATED";
    }

    // ---- what the window shows ---------------------------------------------------------------------------------

    public String message() {
        return Egl.rtrim(finalMessage).strip();
    }

    /** a VHCF06IW field as the screen shows it (a measurement with its 3 places) */
    public String value(String field) {
        if (MEASUREMENTS.contains(field)) return measure.get(field).toPlainString();
        return iw(field).strip();
    }
}
