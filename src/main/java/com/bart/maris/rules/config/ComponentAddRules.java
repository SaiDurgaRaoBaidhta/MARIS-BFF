package com.bart.maris.rules.config;

import com.bart.maris.rules.Backend;
import com.bart.maris.rules.Egl;
import com.bart.maris.rules.Programs;
import com.bart.maris.rules.Rec;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Add a component serial to stock (old VHCF21I). Translated from VHCF21I-INITIAL (component types, VHCF21A),
 * VHCF21I-CLEAR, VHCF21I-GET-STOCK (the type's stock numbers, VHCF21B), VHCF21I-VALID-DATE, VHCF21I-UPDATE (VHCF21C:
 * is the serial there already?), VHCF21I-ADD with VHCF21-TRACK-CD (VHCF21E tracking code, VHCF21D insert as STO / INV),
 * VHCF14IS-STK-DASH and XXDATES-CONVERT, wired as the screen wired them: opening runs INITIAL then CLEAR, choosing a type
 * runs GET-STOCK, Update runs VALID-DATE, whose RUN-UPDATE trigger runs UPDATE, whose RUN-ADD trigger runs ADD.
 *
 * <p>Kept as the screen did it: VHCF21I-VBEARING is never run, so a BEARING serial is never checked for its year prefix;
 * when VHCF21C does not go through, the serial counts as new and is added; {@code VHCF21D_DATA.SERIAL-STAT = "STO"}
 * has no subscript, so every row of VHCF21D_DATA is sent with SERIAL-STAT STO; and the date checks read the typed date's
 * characters as digits the way the old runtime did (a character's code mod 16).
 */
public final class ComponentAddRules {
    /** the action list's only item (Drop-down_List3) */
    public static final List<String> ACTIONS = List.of("ADD");
    public static final String SUCCESS = "THE COMPONENT ACTION WAS SUCCESSFULLY PERFORMED";
    public static final String PROBLEM = "THERE WAS A PROBLEM PERFORMING THE ACTION YOU REQUESTED";
    public static final String EXISTS = "YOU CANNOT ADD THIS SERIAL NUMBER, IT ALREADY EXIST FOR THAT COMPONENT TYPE";
    static final int D_ROWS = 5;

    private final Programs programs;
    private final Clock clock;
    /** VHCF21I-PASS-VALUE.TERM-ID (char 15), handed down on sign-on */
    private final String terminal;
    private final Rec aCrit = new Rec("VHCF21A_CRIT"), aData = new Rec("VHCF21A_DATA");
    private final Rec bData = new Rec("VHCF21B_DATA");

    // VHCF21IW
    private String type = "", serial = "", stockL = "", dateBuy = "";
    /** VHCF20IW-DATE.HOLD-DATE (char 10): the date box also feeds it */
    private String holdDate = "";
    /** VHCF21IW-MSG.MSG (char 80) */
    private String msg = "";

    public ComponentAddRules(Backend backend, Clock clock, String terminal) {
        this.programs = new Programs(backend);
        this.clock = clock;
        this.terminal = Egl.fit(terminal, 15);
    }

    /** the window opens: VHCF21I-INITIAL (VHCF21A), then VHCF21I-CLEAR (Push_Button2 clicked on opening) */
    public void open() {
        aData.clear();
        programs.call("VHCF21A", aCrit, aData);
        // VHCF21I-CLEAR
        type = serial = stockL = "";
        msg = "";
        dateBuy = today();
    }

    private String today() {
        return Egl.formattedDate(LocalDateTime.now(clock));
    }

    /** the component types VHCF21A listed (blanks left out) */
    public List<String> types() {
        return column(aData, "cmpntEquipType");
    }

    /** the date box (VHCF21IW.DATE-BUY-REBUILT) */
    public String date() {
        return Egl.rtrim(dateBuy);
    }

    /** a component type chosen in its list: VHCF21IW.CMPNT-EQUIP-TYPE, then VHCF21I-GET-STOCK */
    public void chooseType(String t) {
        type = Egl.fit(t, 20);
        bData.clear();
        Rec bCrit = new Rec("VHCF21B_CRIT").set("cmpntEquipType", type);
        programs.call("VHCF21B", bCrit, bData);
    }

    /** the stock numbers VHCF21B listed (blanks left out) */
    public List<String> stocks() {
        return column(bData, "stockNoL");
    }

    /** the stock chosen, the serial and the date typed (the date box feeds VHCF21IW and VHCF20IW-DATE) */
    public void enter(String stock, String serialNo, String date) {
        stockL = Egl.fit(stock, 12);
        serial = Egl.fit(serialNo, 12);
        dateBuy = Egl.fit(date, 10);
        holdDate = Egl.fit(date, 10);
    }

    /** Update clicked: VHCF21I-VALID-DATE, then (RUN-UPDATE) VHCF21I-UPDATE, then (RUN-ADD) VHCF21I-ADD */
    public void update() {
        boolean valid = true;
        msg = "";
        String current = LocalDateTime.now(clock).format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"));   // VGVar.currentGregorianDate
        // VHCF20IW-DATE.COMPARE-DATE: COMPARE-YEAR (4), COMPARE-MONTH (2), COMPARE-DAY (2) from HOLD-DATE's parts
        String hold = Egl.pad(holdDate, 10);
        String year = hold.substring(6, 10), month = hold.substring(0, 2), day = hold.substring(3, 5);
        if (Egl.compare(year + month + day, current) > 0) {
            msg = "INVALID DATE, FUTURE DATES ARE NOT ALLOWED";
            valid = false;
        }
        if (Egl.readZoned(year) < 1990) {
            msg = "INVALID DATE, YEAR CANNOT BE EARLIER THAN 1990";
            valid = false;
        }
        long mm = Egl.readZoned(month), dd = Egl.readZoned(day);
        if (mm < 1 || mm > 12 || dd < 1 || dd > 31) {
            msg = "INVALID DATE";
            valid = false;
        }
        if (Egl.blank(serial)) {
            msg = "MISSING DATA SERIAL NUMBER";
            valid = false;
        }
        if (Egl.blank(stockL)) {
            msg = "MISSING DATA, STOCK NUMBER NOT SELECTED";
            valid = false;
        }
        if (Egl.blank(type)) {
            msg = "MISSING DATA EQUIPMENT TYPE";
            valid = false;
        }
        if (valid && isNew()) add();
    }

    /** VHCF21I-UPDATE: false when VHCF21C finds the serial (VAGen_EXISTS "Y") */
    private boolean isNew() {
        Rec cCrit = new Rec("VHCF21C_CRIT"), cData = new Rec("VHCF21C_DATA");
        cCrit.set("stockNo", stockNo());
        cCrit.set("cmpntEquipType", type);
        cCrit.set("cmpntSerialNo", serial);
        programs.call("VHCF21C", cCrit, cData);
        if (wentThrough() && (programs.urc() == 0 || programs.urc() == 4)) {
            msg = EXISTS;
            return false;
        }
        return true;
    }

    /** VHCF14IS-STK-DASH with WHICH "S": the list's "AA-BB-CCCCC" (VHCF21IW.STOCK-NO-L cut to 11) as "AABBCCCCC" */
    private String stockNo() {
        String full = Egl.pad(stockL, 11);
        return Egl.fit(full.substring(0, 2) + full.substring(3, 5) + full.substring(6, 11), 9);
    }

    /** VHCF21I-ADD (BAD-BEARING-YEAR is set to "N" for a BEARING, so the add always runs) */
    private void add() {
        Rec dCrit = new Rec("VHCF21D_CRIT"), dData = new Rec("VHCF21D_DATA");
        String stock = stockNo();
        for (int i = 1; i <= D_ROWS; i++) dData.set(row(i, "serialStat"), "STO");
        dData.set(row(1, "dateBuyRebuilt"), ymd(dateBuy));
        dData.set(row(1, "stockNo"), stock);
        dData.set(row(1, "cmpntStockNo"), stock);
        dData.set(row(1, "cmpntSerialNo"), serial);
        dData.set(row(1, "cmpntEquipType"), type);
        dData.set(row(1, "serialConfigdInd"), "N");
        dData.set(row(1, "histActionCd"), "INV");
        dData.set(row(1, "termLastUpd"), terminal);
        dCrit.set("termLastUpd", terminal);
        // VHCF21-TRACK-CD
        Rec eCrit = new Rec("VHCF21E_CRIT"), eData = new Rec("VHCF21E_DATA");
        eCrit.set("stockNo", stock);
        eCrit.set("cmpntEquipType", type);
        programs.call("VHCF21E", eCrit, eData);
        if (wentThrough() && (programs.urc() == 0 || programs.urc() == 4)) {
            if (Egl.eq(eData.text("cmpntTrackingCd"), "T")) dData.set(row(1, "cmpntTrackingCd"), "TIM");
            if (Egl.eq(eData.text("cmpntTrackingCd"), "W")) dData.set(row(1, "cmpntTrackingCd"), "WAR");
        }
        programs.call("VHCF21D", dCrit, dData);
        if (!wentThrough()) return;
        msg = programs.urc() == 0 || programs.urc() == 4 ? SUCCESS : PROBLEM;
    }

    private static String row(int i, String field) {
        return "dataRow[" + i + "]." + field;
    }

    /** XXDATES-CONVERT "YMD": MM-DD-YYYY as YYYY-MM-DD when the year part is numeric, otherwise the text as it is */
    static String ymd(String mdy) {
        String d = Egl.pad(mdy, 10);
        String year = Egl.rtrim(d.substring(6, 10));
        if (year.isEmpty() || !year.chars().allMatch(Character::isDigit)) return Egl.fit(mdy, 10);
        return Egl.fit(d.substring(6, 10) + "-" + d.substring(0, 2) + "-" + d.substring(3, 5), 10);
    }

    /** XXA0IS-CHECK_EXT */
    private boolean wentThrough() {
        return Egl.eq(programs.errorCode, Programs.OK) || Egl.blank(programs.errorCode);
    }

    /** the message line (VHCF21IW-MSG.MSG) */
    public String message() {
        return Egl.rtrim(msg);
    }

    /** a list's items: one field of a program's rows, stripped, blanks left out */
    static List<String> column(Rec data, String field) {
        List<String> out = new ArrayList<>();
        for (Object r : data.rows("dataRow")) {
            if (!(r instanceof Map<?, ?> m)) continue;
            Object v = m.get(field);
            String s = v == null ? "" : v instanceof Number n ? Egl.plain(n) : v.toString().strip();
            if (!s.isEmpty()) out.add(s);
        }
        return out;
    }
}
