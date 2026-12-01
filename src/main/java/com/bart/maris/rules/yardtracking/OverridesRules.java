package com.bart.maris.rules.yardtracking;

import com.bart.maris.rules.Backend;
import com.bart.maris.rules.Egl;
import com.bart.maris.rules.Programs;
import com.bart.maris.rules.Rec;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Make / break overrides of a yard's trains for a revenue date (old VHYT34I, module MrsYardTrackingQueries). Translated
 * from the statement groups VHYT34I-INITIAL, -REV-DATE, -TIMES, -SCHED-ADJ, -TRAIN-DROP, -LISTSINGLE, -DATE-CHGED,
 * -AFTER-DATE, -OVERRIDES (with -VALID-TIME, -ADD-ROW, -TIMESTAMPS and -RESET), -TRAIN-SEL, -SCHED-FOR and -SINGLEOVER,
 * plus MRSCommonCode.XXDATES-CONVERT and XXA0IS-CHECK_EXT. VHYT34I-CLEAR, -CHECK-SKD, -FLIP-FLOP, -MIN-MAX (VHYT34P) and
 * -EN-OVER belong to buttons this API does not offer and are not translated.
 *
 * <p>Like the old window, a statement group's trigger fields act after the group returns: the window's connections run
 * VHYT34I-LISTSINGLE on REFRESH-ST, and the date change chain RUN-AFTER-DATE -&gt; -AFTER-DATE, RUN-TIMES -&gt; -TIMES,
 * RUN-SCHED-ADJ -&gt; -SCHED-ADJ, RUN-TRAIN-DROP -&gt; -TRAIN-DROP, RUN-LISTSINGLE -&gt; -LISTSINGLE, each once per group in the
 * order the fields were first written ({@link #run}). The other triggers only enabled / disabled the window's buttons.
 *
 * <p>Kept as the screen had it (odd as some of it is):
 * <ul>
 *   <li>VHYT34I-SCHED-ADJ sets AM-MAKE-STAT "Scheduled" when the PM make cancel flag is "N" (copy-paste slip). Since it
 *   first sets VHYT34IW-PROCESS empty, the CAN-*-FLAGs are blank, not "N", so none of its "N" branches runs and ALL-STAT
 *   is never set "Scheduled" there.</li>
 *   <li>VHYT34I-SCHED-ADJ empties VHYT34IW-PROCESS, SINGLE-TRAIN-CNT included: after Make/Break Overrides without a
 *   re-activate the single train list counts 0 rows (unless REFRESH-ST or the date chain runs VHYT34I-LISTSINGLE).</li>
 *   <li>once the revenue date was changed RUN-WITH-NEW-DATE-FLAG stays "Y", so VHYT34I-SCHED-ADJ and -TRAIN-DROP called
 *   inside Make/Break Overrides run VHYT34H / VHYT34N again after it returns.</li>
 *   <li>VHYT34I-SCHED-FOR clears VHYT34K_DATA before VHYT34L and VHYT34M, never VHYT34L_DATA / VHYT34M_DATA; its VHYT34M
 *   check reads VHYT34L_DATA's first CANCEL-AM-BRK-IND; VHYT34L / VHYT34M's row counts are what the programs hand back in
 *   their CRIT records unless the call answered URC 0/4; VHYT34L_CRIT.ARRIVAL-YRD / CON-NO are never set.</li>
 *   <li>VHYT34I-SINGLEOVER sends SCHED-FOR only for MAKE, BREAK or "CANCEL" (never what VHYT34I-SCHED-FOR sets,
 *   "CANCELLED"); an override without an arrival time reads row 0 of VHYT34J_DATA (blank date, size 0).</li>
 *   <li>VHYT34I-TIMESTAMPS sets AMM/AMB/PMM/PMB-DASH1 twice and never DASH2 (the "to" time stamps go with a blank dash);
 *   a TO index of 0 reads a blank date.</li>
 *   <li>VHYT34I-AFTER-DATE calls VHYT34B as "VHIE01I" with VHYT34B_CRIT kept from the opening; VHYT34I-REV-DATE calls
 *   VHYT34A with an empty VHYT34A_CRIT and VHYT34B with only USER-GRP (from the sign-on).</li>
 *   <li>the time lists' COUNT can be larger than the 100 rows (blank times) or negative (no times).</li>
 * </ul>
 */
public final class OverridesRules {
    public static final String ENTER = "Enter Make / Break OR Enter Single Car Override Request";
    public static final String NEW_DATE = "Program Will Determine  Schedule & Times  For Your New Date Request";
    public static final String BAD_RANGE = "FROM TIME Cannot Be Less Than TO TIME";
    public static final String ADDED = "The Make/Break Overrides You Requested Were Added";
    public static final String REACTIVATED = "The Make/Break Re-Activates were Done, Single Train Overrides were Removed";
    public static final String SINGLE_ADDED = "The Scheduled Action Was Added Successfully";
    static final String SCHEDULED = "Scheduled", CANCELLED = "Cancelled";

    /** a make / break time list and its VHYT34D record and VHYT34D_CRIT count */
    public enum TimeList { AM_MAKE, AM_BREAK, PM_MAKE, PM_BREAK }

    /** the Make/Break Overrides check boxes */
    public enum Box { ALL_CANCEL, ALL_REACTIVATE, AM_MAKE_CANCEL, AM_MAKE_REACTIVATE, AM_BREAK_CANCEL, AM_BREAK_REACTIVATE,
        PM_MAKE_CANCEL, PM_MAKE_REACTIVATE, PM_BREAK_CANCEL, PM_BREAK_REACTIVATE }

    public record SingleTrain(String train, String arrival, String breakScheduled, String breakCancelled, String makeScheduled, String makeCancelled) {}

    private final Programs programs;
    private final ScreenMessage xxMessage = new ScreenMessage();
    private final Rec aCrit = new Rec("VHYT34A_CRIT"), aData = new Rec("VHYT34A_DATA");
    private final Rec bCrit = new Rec("VHYT34B_CRIT"), bData = new Rec("VHYT34B_DATA");
    private final Rec cCrit = new Rec("VHYT34C_CRIT"), cData = new Rec("VHYT34C_DATA");
    private final Rec dCrit = new Rec("VHYT34D_CRIT"), dData = new Rec("VHYT34D_DATA"), dBaData = new Rec("VHYT34D_BA_DATA"),
            dMpData = new Rec("VHYT34D_MP_DATA"), dBpData = new Rec("VHYT34D_BP_DATA");
    private final Rec eCrit = new Rec("VHYT34E_CRIT"), eData = new Rec("VHYT34E_DATA");
    private final Rec fCrit = new Rec("VHYT34F_CRIT"), fData = new Rec("VHYT34F_DATA");
    private final Rec gData = new Rec("VHYT34G_DATA");
    private final Rec hCrit = new Rec("VHYT34H_CRIT"), hData = new Rec("VHYT34H_DATA");
    private final Rec jCrit = new Rec("VHYT34J_CRIT"), jData = new Rec("VHYT34J_DATA");
    private final Rec kCrit = new Rec("VHYT34K_CRIT"), kData = new Rec("VHYT34K_DATA");
    private final Rec lCrit = new Rec("VHYT34L_CRIT"), lData = new Rec("VHYT34L_DATA");
    private final Rec mCrit = new Rec("VHYT34M_CRIT"), mData = new Rec("VHYT34M_DATA");
    private final Rec nCrit = new Rec("VHYT34N_CRIT"), nData = new Rec("VHYT34N_DATA");

    // VHYT34I-PASSVALUE: YRD-TRK-YRD (3), USER-GROUP (8), TERM-ID (15)
    private final String yard, userGroup, termId;

    // VHYT34IW (text fields kept right-trimmed and cut to their length)
    private String revDate = "", revDateMmddyyyy = "", schedCd = "";
    private String allCancel = "", allReActivate = "";
    private String amMakeCancel = "", amMakeCancelFlag = "", amMakeRe = "", amBreakCancel = "", amBreakCancelFlag = "", amBreakRe = "";
    private String pmMakeCancel = "", pmMakeCancelFlag = "", pmMakeRe = "", pmBreakCancel = "", pmBreakCancelFlag = "", pmBreakRe = "";
    private String allStat = "", amMakeStat = "", amBreakStat = "", pmMakeStat = "", pmBreakStat = "";
    private String conNo = "", scheduledFor = "", timeOfArrival = "";
    private long conSize;
    private String amMakeFromTime = "", amMakeToTime = "", amBreakFromTime = "", amBreakToTime = "";
    private String pmMakeFromTime = "", pmMakeToTime = "", pmBreakFromTime = "", pmBreakToTime = "";
    private String flag1 = "", flag2 = "", fromTime = "", toTime = "";
    private String stBreakSched = "", stMakeSched = "", stBreakCancel = "", stMakeCancel = "";
    private String runWithNewDateFlag = "";
    /** VHYT34IW-DATES.NEW-REV-DATE-MMDDYYYY (10) */
    private String newRevDateMmddyyyy = "";
    /** VHYT34I-MESSAGE.MESSAGE (80) */
    private String message = "";

    /** VHYT34IW-PROCESS ("set empty" makes a new one) */
    private static final class Process {
        long schedAdjRows, cnt, conCnt, arrivalTimeCnt, singleTrainCnt;          // NUM(3)
        String canAllFlag = "", canAmMakeFlag = "", canAmBreakFlag = "", canPmMakeFlag = "", canPmBreakFlag = "";
        String amMakeFromTime = "", amMakeToTime = "", amBreakFromTime = "", amBreakToTime = "";
        String pmMakeFromTime = "", pmMakeToTime = "", pmBreakFromTime = "", pmBreakToTime = "";
    }

    private Process process = new Process();

    // VHYT34I-TIME-INDEX: NUM(2) each
    private long amMakeFromIdx, amMakeToIdx, amBreakFromIdx, amBreakToIdx, pmMakeFromIdx, pmMakeToIdx, pmBreakFromIdx, pmBreakToIdx, timeOfArrivalIdx;

    /** VHYT34IW-TRIGGERS: what each was last set to (the button ones only enabled / disabled the window's buttons) */
    private final Map<String, String> triggers = new LinkedHashMap<>();
    /** the trigger fields the window connected to a statement group */
    private final Map<String, Runnable> connected = new LinkedHashMap<>();
    /** per running statement group: the connected trigger fields it wrote, in first-write order */
    private final Deque<Set<String>> written = new ArrayDeque<>();

    /**
     * the window opened from the menu for a yard: the sign-on puts the user group in VHYT34B_CRIT.USER-GRP and
     * VHYT34I-PASSVALUE, the terminal in VHYT34I-PASSVALUE.TERM-ID
     */
    public OverridesRules(Backend backend, String yard, String userGroup, String terminal) {
        this.programs = new Programs(backend);
        this.yard = Egl.fit(yard, 3);
        this.userGroup = Egl.fit(userGroup, 8);
        this.termId = Egl.fit(terminal, 15);
        bCrit.set("userGrp", this.userGroup);
        connected.put("REFRESH-ST", this::listSingle);
        connected.put("RUN-AFTER-DATE", this::afterDate);
        connected.put("RUN-TIMES", this::times);
        connected.put("RUN-SCHED-ADJ", this::schedAdj);
        connected.put("RUN-TRAIN-DROP", this::trainDrop);
        connected.put("RUN-LISTSINGLE", this::listSingle);
    }

    // ---- the requests ------------------------------------------------------------------------------------------

    /** the window's opening groups, each run on its own: INITIAL, REV-DATE, TIMES, SCHED-ADJ, TRAIN-DROP, LISTSINGLE */
    public void open() {
        run(this::initial);
        run(this::revDateGroup);
        run(this::times);
        run(this::schedAdj);
        run(this::trainDrop);
        run(this::listSingle);
    }

    /** a new revenue date typed in (Text5) and the field left: VHYT34I-DATE-CHGED (and the chain it starts) */
    public void changeDate(String mmddyyyy) {
        newRevDateMmddyyyy = Egl.fit(mmddyyyy, 10);
        run(this::dateChanged);
    }

    /** a time chosen in one of the time drop-downs: the time and its 1-based index in the list */
    public void chooseTime(TimeList list, boolean to, String time, long index) {
        String t = Egl.fit(time, 8);
        long i = Egl.num(index, 2);
        switch (list) {
            case AM_MAKE -> { if (to) { amMakeToTime = t; amMakeToIdx = i; } else { amMakeFromTime = t; amMakeFromIdx = i; } }
            case AM_BREAK -> { if (to) { amBreakToTime = t; amBreakToIdx = i; } else { amBreakFromTime = t; amBreakFromIdx = i; } }
            case PM_MAKE -> { if (to) { pmMakeToTime = t; pmMakeToIdx = i; } else { pmMakeFromTime = t; pmMakeFromIdx = i; } }
            case PM_BREAK -> { if (to) { pmBreakToTime = t; pmBreakToIdx = i; } else { pmBreakFromTime = t; pmBreakFromIdx = i; } }
        }
    }

    /** a Make/Break Overrides check box ("1" checked, "0" not) */
    public void check(Box box, boolean checked) {
        String v = checked ? "1" : "0";
        switch (box) {
            case ALL_CANCEL -> allCancel = v;
            case ALL_REACTIVATE -> allReActivate = v;
            case AM_MAKE_CANCEL -> amMakeCancel = v;
            case AM_MAKE_REACTIVATE -> amMakeRe = v;
            case AM_BREAK_CANCEL -> amBreakCancel = v;
            case AM_BREAK_REACTIVATE -> amBreakRe = v;
            case PM_MAKE_CANCEL -> pmMakeCancel = v;
            case PM_MAKE_REACTIVATE -> pmMakeRe = v;
            case PM_BREAK_CANCEL -> pmBreakCancel = v;
            case PM_BREAK_REACTIVATE -> pmBreakRe = v;
        }
    }

    /** the Make/Break Overrides button: VHYT34I-OVERRIDES */
    public void makeBreakOverrides() {
        run(this::overrides);
    }

    /** a train chosen in the train list: VHYT34IW.CON-NO and VHYT34J_CRIT.CON-NO, then VHYT34I-TRAIN-SEL */
    public void selectTrain(String train) {
        conNo = Egl.fit(train, 3);
        jCrit.set("conNo", Egl.fit(train, 3));
        run(this::trainSel);
    }

    /** an arrival time chosen (its 1-based index in the list): VHYT34I-SCHED-FOR */
    public void chooseArrival(String time, long index) {
        timeOfArrival = Egl.fit(time, 8);
        timeOfArrivalIdx = Egl.num(index, 2);
        run(this::schedFor);
    }

    /** the Single Train Override boxes, then its button: VHYT34I-SINGLEOVER */
    public void singleOverride(boolean breakCancel, boolean makeCancel, boolean breakScheduled, boolean makeScheduled) {
        stBreakCancel = breakCancel ? "1" : "0";
        stMakeCancel = makeCancel ? "1" : "0";
        stBreakSched = breakScheduled ? "1" : "0";
        stMakeSched = makeScheduled ? "1" : "0";
        run(this::singleOver);
    }

    // ---- what the window shows ---------------------------------------------------------------------------------

    public String yard() { return yard; }

    public String revenueDate() { return revDateMmddyyyy; }

    public String schedule() { return schedCd; }

    public String message() { return message; }

    public String train() { return conNo; }

    public String scheduledFor() { return scheduledFor; }

    /** ALL, AM make, AM break, PM make, PM break status texts */
    public List<String> statuses() {
        return List.of(allStat, amMakeStat, amBreakStat, pmMakeStat, pmBreakStat);
    }

    /** a time list as the drop-down loads it (LOAD-TIMES): the record's first COUNT times */
    public List<String> times(TimeList list) {
        Rec data = switch (list) { case AM_MAKE -> dData; case AM_BREAK -> dBaData; case PM_MAKE -> dMpData; case PM_BREAK -> dBpData; };
        long n = dCrit.num(switch (list) { case AM_MAKE -> "maCnt"; case AM_BREAK -> "baCnt"; case PM_MAKE -> "mpCnt"; case PM_BREAK -> "bpCnt"; });
        List<String> out = new ArrayList<>();
        for (long i = 1; i <= n; i++) out.add(row(data, i, "timeOfArrival").strip());
        return out;
    }

    /** the trains of the train list (VHYT34H_DATA's CON-NOs that are not blank) */
    public List<String> trains() {
        return nonBlank(hData, "conNo");
    }

    /** the arrival times of the chosen train (VHYT34J_DATA's TIME-OF-ARRIVALs that are not blank) */
    public List<String> arrivals() {
        return nonBlank(jData, "timeOfArrival");
    }

    /** the single train overrides list: VHYT34N_DATA's first SINGLE-TRAIN-CNT rows (up to its last row that is not blank) */
    public List<SingleTrain> singleTrains() {
        List<Object> rows = nData.rows("dataRow");
        int last = rows.size();
        while (last > 0 && blankRow(rows.get(last - 1))) last--;
        List<SingleTrain> out = new ArrayList<>();
        for (int i = 1; i <= Math.min(process.singleTrainCnt, last); i++) {
            out.add(new SingleTrain(row(nData, i, "conNoFrom").strip(), row(nData, i, "timeOfArrivalFr").strip(), row(nData, i, "breakSched").strip(),
                    row(nData, i, "breakCancel").strip(), row(nData, i, "makeSched").strip(), row(nData, i, "makeCancel").strip()));
        }
        return out;
    }

    private static List<String> nonBlank(Rec r, String field) {
        List<String> out = new ArrayList<>();
        for (int i = 1; i <= r.rows("dataRow").size(); i++) {
            String v = row(r, i, field).strip();
            if (!v.isEmpty()) out.add(v);
        }
        return out;
    }

    private static boolean blankRow(Object row) {
        if (!(row instanceof Map<?, ?> m)) return true;
        for (Object v : m.values()) {
            if (v instanceof Number n ? n.doubleValue() != 0 : v != null && !v.toString().isBlank()) return false;
        }
        return true;
    }

    /** DATA_ROW[i].field of a record ("" outside the rows, as the old runtime read a subscript out of range) */
    private static String row(Rec r, long i, String field) {
        return r.text("dataRow[" + i + "]." + field);
    }

    // ---- connections -------------------------------------------------------------------------------------------

    /** runs a statement group, then the groups connected to the trigger fields it wrote (each once, first write first) */
    private void run(Runnable group) {
        written.push(new LinkedHashSet<>());
        Set<String> fired;
        try {
            group.run();
        } finally {
            fired = written.pop();
        }
        for (String t : fired) run(connected.get(t));
    }

    /** VHYT34IW-TRIGGERS.name = "Y" */
    private void trigger(String name) {
        triggers.put(name, "Y");
        if (connected.containsKey(name) && !written.isEmpty()) written.peek().add(name);
    }

    // ---- program calls -----------------------------------------------------------------------------------------

    /**
     * after a call: MRSCommonCode.XXA0IS-CHECK_EXT (XXEXT_CALL URC 0 when it went through), then true for XDCONTROL URC 0
     * or 4; otherwise ({@code zeroRows}: XDCONTROL.UROWCNT = 0) a URC other than 100 copies XDCONTROL's message to
     * XXMESSAGE
     */
    private boolean answered(String program, String appl, boolean zeroRows) {
        if (!xxMessage.checkExt(programs, program, appl)) return false;
        if (programs.done()) return true;
        if (zeroRows) programs.xd.set("urowcnt", 0);
        if (programs.urc() != 100) xxMessage.fromControl(programs);
        return false;
    }

    /** MRSCommonCode.XXDATES-CONVERT "MDY": yyyy-mm-dd to mm-dd-yyyy when the year is numeric, else the text as is */
    static String mdy(String yyyyMmDd) {
        String d = Egl.pad(yyyyMmDd, 10);
        String year = d.substring(0, 4);
        return Egl.rtrim(numeric(year) ? d.substring(5, 7) + "-" + d.substring(8, 10) + "-" + year : d);
    }

    /** MRSCommonCode.XXDATES-CONVERT "YMD": mm-dd-yyyy to yyyy-mm-dd when the year is numeric, else the text as is */
    static String ymd(String mmDdYyyy) {
        String d = Egl.pad(mmDdYyyy, 10);
        String year = d.substring(6, 10);
        return Egl.rtrim(numeric(year) ? year + "-" + d.substring(0, 2) + "-" + d.substring(3, 5) : d);
    }

    /** "is numeric" on a CHAR field: not blank and all digits once trailing blanks are dropped */
    private static boolean numeric(String s) {
        String t = Egl.rtrim(s);
        return !t.isEmpty() && t.chars().allMatch(Character::isDigit);
    }

    // ---- the statement groups ----------------------------------------------------------------------------------

    /** VHYT34I-INITIAL */
    private void initial() {
        process = new Process();
        runWithNewDateFlag = "N";
        message = ENTER;
        process.canAmMakeFlag = "N";
        process.canPmMakeFlag = "N";
        process.canAmBreakFlag = "N";
        process.canPmBreakFlag = "N";
        process.canAllFlag = "N";
        for (String t : List.of("ST-DISABLE-C-BREAK", "ST-DISABLE-C-MAKE", "DISABLE-ALL-MAKE-BREAK-RE", "DISABLE-R-AM-MAKE", "DISABLE-R-AM-BREAK",
                "DISABLE-R-PM-MAKE", "DISABLE-R-PM-BREAK", "ENABLE-ALL-MAKE-BREAK-CANCEL", "ENABLE-C-AM-MAKE", "ENABLE-C-AM-BREAK", "ENABLE-C-PM-MAKE",
                "ENABLE-C-PM-BREAK", "DISABLE-OVERRIDES", "DISABLE-SINGLE-TRAIN")) trigger(t);
        uncheckBoxes();
        allScheduled();
    }

    /** ALL-RE-ACTIVATE, ALL-CANCEL and the AM / PM make / break boxes = "0" */
    private void uncheckBoxes() {
        allReActivate = "0";
        allCancel = "0";
        pmBreakCancel = "0";
        pmBreakRe = "0";
        amBreakCancel = "0";
        amBreakRe = "0";
        pmMakeCancel = "0";
        pmMakeRe = "0";
        amMakeCancel = "0";
        amMakeRe = "0";
    }

    /** PM break, AM break, PM make, AM make status = "Scheduled" */
    private void allScheduled() {
        pmBreakStat = SCHEDULED;
        amBreakStat = SCHEDULED;
        pmMakeStat = SCHEDULED;
        amMakeStat = SCHEDULED;
    }

    /** VHYT34I-REV-DATE: the revenue date (VHYT34A), its day of the week (VHYT34B) and schedule (VHYT34C) */
    private void revDateGroup() {
        revDate = "";
        revDateMmddyyyy = "";
        aData.clear();
        newRevDateMmddyyyy = "";                                  // set VHYT34IW-DATES empty
        programs.call("VHYT34A", aCrit, aData);
        answered("VHYT34A", "VHIE01I", false);
        revDate = Egl.fit(Egl.compare(aData.text("currentTime"), aData.text("timeRevEnd")) > 0 ? aData.text("currentDate") : aData.text("yesterday"), 10);
        revDateMmddyyyy = Egl.fit(mdy(revDate), 10);
        bData.clear();
        programs.call("VHYT34B", bCrit, bData);
        answered("VHYT34B", "VHIE01I", false);
        scheduleOfDay();
        scheduleOfDate();
    }

    /** VHYT34B_DATA.CNT-DAY-OF-WEEK: 0 "SU", 6 "SA", 1-5 "WK" */
    private void scheduleOfDay() {
        long day = bData.num("cntDayOfWeek");
        if (day == 0) schedCd = "SU";
        if (day == 6) schedCd = "SA";
        if (day == 1 || day == 2 || day == 3 || day == 4 || day == 5) schedCd = "WK";
    }

    /** VHYT34C: the schedule of the revenue date */
    private void scheduleOfDate() {
        cData.clear();
        cCrit.set("dateSchedRev", revDate);
        programs.call("VHYT34C", cCrit, cData);
        if (answered("VHYT34C", "VHIE01I", false)) schedCd = Egl.fit(cData.text("schedCd"), 2);
    }

    /** VHYT34I-TIMES: the four make / break time lists (VHYT34D) */
    private void times() {
        dCrit.set("schedCd", schedCd);
        dCrit.set("arrivalYrd", yard);
        dData.clear();
        dBaData.clear();
        dMpData.clear();
        dBpData.clear();
        programs.call("VHYT34D", dCrit, dData, dBaData, dMpData, dBpData);
        answered("VHYT34D", "VHYT34I", true);
        trigger("LOAD-TIMES");
        if (dCrit.num("bpCnt") == 0) pmBreakStat = "";
        if (dCrit.num("baCnt") == 0) amBreakStat = "";
        if (dCrit.num("mpCnt") == 0) pmMakeStat = "";
        if (dCrit.num("maCnt") == 0) amMakeStat = "";             // "  "
        process.amMakeFromTime = Egl.fit(row(dData, 1, "timeOfArrival"), 8);
        long ma = dCrit.num("maCnt");
        process.amMakeToTime = Egl.fit(row(dData, ma > 0 ? ma : 1, "timeOfArrival"), 8);
        if (Egl.eq(runWithNewDateFlag, "Y")) trigger("RUN-SCHED-ADJ");
    }

    /** VHYT34I-SCHED-ADJ: the overrides already made for the date (VHYT34E) and the statuses they give */
    private void schedAdj() {
        process = new Process();
        eData.clear();
        eCrit.clear();
        eCrit.set("dateSchedRev", revDate);
        eCrit.set("schedCd", schedCd);
        eCrit.set("yrdReqst", yard);
        eData.clear();
        programs.call("VHYT34E", eCrit, eData);
        if (answered("VHYT34E", "VHYT34I", true)) process.schedAdjRows = Egl.num(programs.rowCount(), 3);
        if (process.schedAdjRows > 0) {
            process.cnt = 1;
            int steps = 0;
            while (process.cnt <= process.schedAdjRows) {
                if (++steps > 100_000) throw new IllegalStateException("the screen logic did not finish (loop)");
                long c = process.cnt;
                if (Egl.eq(row(eData, c, "cancelAllInd"), "Y")) process.canAllFlag = "Y";
                if (Egl.eq(row(eData, c, "cancelAmBrkInd"), "Y")) {
                    process.canAmBreakFlag = "Y";
                    process.amBreakFromTime = Egl.fit(row(eData, c, "timeOfArrivalFr"), 8);
                    process.amBreakToTime = Egl.fit(row(eData, c, "timeOfArrivalTo"), 8);
                }
                if (Egl.eq(row(eData, c, "cancelPmBrkInd"), "Y")) {
                    process.canPmBreakFlag = "Y";
                    process.pmBreakFromTime = Egl.fit(row(eData, c, "timeOfArrivalFr"), 8);
                    process.pmBreakToTime = Egl.fit(row(eData, c, "timeOfArrivalTo"), 8);
                }
                if (Egl.eq(row(eData, c, "cancelAmMkInd"), "Y")) {
                    process.canAmMakeFlag = "Y";
                    process.amMakeFromTime = Egl.fit(row(eData, c, "timeOfArrivalFr"), 8);
                    process.amMakeToTime = Egl.fit(row(eData, c, "timeOfArrivalTo"), 8);
                }
                if (Egl.eq(row(eData, c, "cancelPmMkInd"), "Y")) {
                    process.canPmMakeFlag = "Y";
                    process.pmMakeFromTime = Egl.fit(row(eData, c, "timeOfArrivalFr"), 8);
                    process.pmMakeToTime = Egl.fit(row(eData, c, "timeOfArrivalTo"), 8);
                }
                process.cnt = Egl.num(process.cnt + 1, 3);
            }
            if (Egl.eq(process.canAmBreakFlag, "Y")) {
                trigger("DISABLE-C-AM-BREAK");
                trigger("ENABLE-R-AM-BREAK");
                amBreakStat = CANCELLED;
            } else {
                trigger("ENABLE-C-AM-BREAK");
                trigger("DISABLE-R-AM-BREAK");
            }
            if (Egl.eq(process.canAmMakeFlag, "Y")) {
                trigger("DISABLE-C-AM-MAKE");
                trigger("ENABLE-R-AM-MAKE");
                amMakeStat = CANCELLED;
            } else {
                trigger("ENABLE-C-AM-MAKE");
                trigger("DISABLE-R-AM-MAKE");
            }
            if (Egl.eq(process.canPmBreakFlag, "Y")) {
                trigger("DISABLE-C-PM-BREAK");
                trigger("ENABLE-R-PM-BREAK");
                pmBreakStat = CANCELLED;
            } else {
                trigger("ENABLE-C-PM-BREAK");
                trigger("DISABLE-R-PM-BREAK");
            }
            if (Egl.eq(process.canPmMakeFlag, "Y")) {
                trigger("DISABLE-C-PM-MAKE");
                trigger("ENABLE-R-PM-MAKE");
                pmMakeStat = CANCELLED;
            } else {
                trigger("ENABLE-C-PM-MAKE");
                trigger("DISABLE-R-PM-MAKE");
            }
            if (Egl.eq(process.canAllFlag, "Y")) {
                for (String t : List.of("DISABLE-ALL-MAKE-BREAK-CANCEL", "ENABLE-ALL-MAKE-BREAK-RE", "DISABLE-C-AM-MAKE", "DISABLE-C-AM-BREAK",
                        "DISABLE-C-PM-MAKE", "DISABLE-C-PM-BREAK")) trigger(t);
                allStat = CANCELLED;
                pmBreakStat = CANCELLED;
                amBreakStat = CANCELLED;
                pmMakeStat = CANCELLED;
                amMakeStat = CANCELLED;
            }
            if (Egl.eq(process.canAmBreakFlag, "N")) {
                trigger("DISABLE-R-AM-BREAK");
                amBreakStat = SCHEDULED;
            }
            if (Egl.eq(process.canAmMakeFlag, "N")) {
                trigger("DISABLE-R-AM-MAKE");
                amMakeStat = SCHEDULED;
            }
            if (Egl.eq(process.canPmBreakFlag, "N")) {
                trigger("DISABLE-R-PM-BREAK");
                pmBreakStat = SCHEDULED;
            }
            if (Egl.eq(process.canPmMakeFlag, "N")) {
                trigger("DISABLE-R-PM-MAKE");
                amMakeStat = SCHEDULED;                                  // sic: the AM status
            }
            if (Egl.eq(process.canAllFlag, "N")) {
                for (String t : List.of("DISABLE-ALL-MAKE-BREAK-RE", "DISABLE-R-AM-MAKE", "DISABLE-R-AM-BREAK", "DISABLE-R-PM-MAKE", "DISABLE-R-PM-BREAK")) trigger(t);
                allStat = SCHEDULED;
            }
        } else {
            for (String t : List.of("DISABLE-ALL-MAKE-BREAK-RE", "DISABLE-R-AM-MAKE", "DISABLE-R-AM-BREAK", "DISABLE-R-PM-MAKE", "DISABLE-R-PM-BREAK",
                    "ENABLE-ALL-MAKE-BREAK-CANCEL", "ENABLE-C-AM-MAKE", "ENABLE-C-AM-BREAK", "ENABLE-C-PM-MAKE", "ENABLE-C-PM-BREAK")) trigger(t);
        }
        if (Egl.eq(runWithNewDateFlag, "Y")) trigger("RUN-TRAIN-DROP");
    }

    /** VHYT34I-TRAIN-DROP: the trains of the yard's schedule (VHYT34H) */
    private void trainDrop() {
        hCrit.set("schedCd", schedCd);
        hCrit.set("arrivalYrd", yard);
        hData.clear();
        programs.call("VHYT34H", hCrit, hData);
        if (answered("VHYT34H", "VHYT34I", true)) process.conCnt = Egl.num(programs.rowCount(), 3);
        trigger("LOAD-CONS");
        message = ENTER;
        if (Egl.eq(runWithNewDateFlag, "Y")) trigger("RUN-LISTSINGLE");
    }

    /** VHYT34I-LISTSINGLE: the single train overrides of the date (VHYT34N) */
    private void listSingle() {
        process.singleTrainCnt = 0;
        nCrit.set("dateSchedRev", revDate);
        nCrit.set("schedCd", schedCd);
        nCrit.set("yrdReqst", yard);
        nData.clear();
        programs.call("VHYT34N", nCrit, nData);
        if (answered("VHYT34N", "VHYT34I", true)) process.singleTrainCnt = Egl.num(programs.rowCount(), 3);
        trigger("LOAD-SINGLE-TRAINS");
    }

    /** VHYT34I-DATE-CHGED */
    private void dateChanged() {
        if (!Egl.eq(revDateMmddyyyy, newRevDateMmddyyyy)) {
            revDate = Egl.fit(ymd(newRevDateMmddyyyy), 10);
            message = NEW_DATE;
            runWithNewDateFlag = "Y";
            trigger("RUN-AFTER-DATE");
        }
    }

    /** VHYT34I-AFTER-DATE: the new date's day of the week (VHYT34B, as a new date) and schedule (VHYT34C) */
    private void afterDate() {
        runWithNewDateFlag = "Y";
        revDateMmddyyyy = Egl.fit(mdy(revDate), 10);
        trigger("DISABLE-OVERRIDES");
        trigger("DISABLE-SINGLE-TRAIN");
        uncheckBoxes();
        allScheduled();
        allStat = "";
        bData.clear();
        bCrit.set("marisSubsys", "VEHICLE");
        bCrit.set("userTermId", "VHYT34B");
        bCrit.set("userGrp", userGroup);
        bCrit.set("newDateFlag", "Y");
        bCrit.set("revDate", revDate);
        programs.call("VHYT34B", bCrit, bData);
        answered("VHYT34B", "VHIE01I", false);
        scheduleOfDay();
        scheduleOfDate();
        if (Egl.eq(runWithNewDateFlag, "Y")) trigger("RUN-TIMES");
    }

    /** VHYT34I-OVERRIDES: cancels (VHYT34G, one row each) and re-activates (VHYT34F) */
    private void overrides() {
        message = "";
        amMakeCancelFlag = "N";
        pmMakeCancelFlag = "N";
        amBreakCancelFlag = "N";
        pmBreakCancelFlag = "N";
        validTime();
        if (!Egl.blank(message)) return;
        if (Egl.eq(allCancel, "1")) {
            addRow();
            allCancel = "0";
        }
        if (Egl.eq(amMakeCancel, "1")) {
            if (!Egl.blank(amMakeFromTime)) fromTime = amMakeFromTime;
            else fromTime = amMakeFromTime = Egl.fit(row(dData, 1, "timeOfArrival"), 8);
            if (!Egl.blank(amMakeToTime)) toTime = amMakeToTime;
            else toTime = amMakeToTime = Egl.fit(row(dData, dCrit.num("maCnt"), "timeOfArrival"), 8);
            conSize = 0;
            amMakeCancelFlag = "Y";
            addRow();
            amMakeCancel = "0";
            amMakeCancelFlag = "N";
        }
        if (Egl.eq(amBreakCancel, "1")) {
            if (!Egl.blank(amBreakFromTime)) fromTime = amBreakFromTime;
            else fromTime = amBreakFromTime = Egl.fit(row(dBaData, 1, "timeOfArrival"), 8);
            if (!Egl.blank(amBreakToTime)) toTime = amBreakToTime;
            else toTime = amBreakToTime = Egl.fit(row(dBaData, dCrit.num("baCnt"), "timeOfArrival"), 8);
            conSize = 0;
            amBreakCancelFlag = "Y";
            addRow();
            amBreakCancel = "0";
            conSize = 0;
            amBreakCancelFlag = "N";
        }
        if (Egl.eq(pmMakeCancel, "1")) {
            if (!Egl.blank(pmMakeFromTime)) fromTime = pmMakeFromTime;
            else fromTime = pmMakeFromTime = Egl.fit(row(dMpData, 1, "timeOfArrival"), 8);
            if (!Egl.blank(pmMakeToTime)) toTime = pmMakeToTime;
            else toTime = pmMakeToTime = Egl.fit(row(dMpData, dCrit.num("mpCnt"), "timeOfArrival"), 8);
            conSize = 0;
            pmMakeCancelFlag = "Y";
            addRow();
            pmMakeCancel = "0";
            pmMakeCancelFlag = "N";
        }
        if (Egl.eq(pmBreakCancel, "1")) {
            if (!Egl.blank(pmBreakFromTime)) fromTime = pmBreakFromTime;
            else fromTime = pmBreakFromTime = Egl.fit(row(dBpData, 1, "timeOfArrival"), 8);
            if (!Egl.blank(pmBreakToTime)) toTime = pmBreakToTime;
            else toTime = pmBreakToTime = Egl.fit(row(dBpData, dCrit.num("bpCnt"), "timeOfArrival"), 8);
            conSize = 0;
            pmBreakCancelFlag = "Y";
            addRow();
            pmBreakCancel = "0";
            pmBreakCancelFlag = "N";
        }
        fCrit.clear();
        fData.clear();
        if (Egl.eq(allReActivate, "1")) {
            fCrit.set("timeFrom", "00.00.01");
            fCrit.set("timeTo", "23.59.59");
            fCrit.set("cancelAll", "Y");
        }
        if (Egl.eq(amMakeRe, "1")) fCrit.set("cancelAmMk", "Y");
        if (Egl.eq(amBreakRe, "1")) fCrit.set("cancelAmBrk", "Y");
        if (Egl.eq(pmMakeRe, "1")) fCrit.set("cancelPmMk", "Y");
        if (Egl.eq(pmBreakRe, "1")) fCrit.set("cancelPmBrk", "Y");
        if (Egl.eq(amBreakRe, "1") || Egl.eq(pmBreakRe, "1") || Egl.eq(allReActivate, "1") || Egl.eq(amMakeRe, "1") || Egl.eq(pmMakeRe, "1")) {
            kCrit.clear();
            fCrit.set("dateSchedRev", revDate);
            fCrit.set("schedCd", schedCd);
            fCrit.set("yrdReqst", yard);
            fCrit.set("termLastUpd", termId);
            timestamps();
            kData.clear();
            programs.call("VHYT34F", fCrit, fData);
            if (answered("VHYT34F", "VHYT34I", true)) {
                message = REACTIVATED;
                trigger("REFRESH-ST");
                if (Egl.eq(allReActivate, "1")) {
                    allStat = "";
                    amMakeStat = SCHEDULED;
                    pmMakeStat = SCHEDULED;
                    amBreakStat = SCHEDULED;
                    pmBreakStat = SCHEDULED;
                    trigger("DISABLE-ALL-MAKE-BREAK-RE");
                    trigger("ENABLE-ALL-MAKE-BREAK-CANCEL");
                }
                if (Egl.eq(amMakeRe, "1")) {
                    trigger("DISABLE-R-AM-MAKE");
                    trigger("ENABLE-C-AM-MAKE");
                    amMakeStat = SCHEDULED;
                }
                if (Egl.eq(amBreakRe, "1")) {
                    trigger("DISABLE-R-AM-BREAK");
                    trigger("ENABLE-C-AM-BREAK");
                    amBreakStat = SCHEDULED;
                }
                if (Egl.eq(pmMakeRe, "1")) {
                    trigger("DISABLE-R-PM-MAKE");
                    trigger("ENABLE-C-PM-MAKE");
                    pmMakeStat = SCHEDULED;
                }
                if (Egl.eq(pmBreakRe, "1")) {
                    trigger("DISABLE-R-PM-BREAK");
                    trigger("ENABLE-C-PM-BREAK");
                    pmBreakStat = SCHEDULED;
                }
            }
        }
        trigger("DISABLE-OVERRIDES");
        schedAdj();
        if (Egl.eq(amBreakRe, "1") || Egl.eq(pmBreakRe, "1") || Egl.eq(amMakeRe, "1") || Egl.eq(pmMakeRe, "1")) {
            trainDrop();
            listSingle();
            amBreakRe = "0";
            pmBreakRe = "0";
            amMakeRe = "0";
            pmMakeRe = "0";
        }
        if (Egl.eq(allReActivate, "1")) {
            reset();
            trainDrop();
            listSingle();
            allReActivate = "0";
        }
    }

    /** VHYT34I-VALID-TIME: each chosen range must not end before it starts */
    private void validTime() {
        validRange(amMakeFromTime, amMakeToTime, dData, amMakeFromIdx, amMakeToIdx);
        validRange(amBreakFromTime, amBreakToTime, dBaData, amBreakFromIdx, amBreakToIdx);
        validRange(pmMakeFromTime, pmMakeToTime, dMpData, pmMakeFromIdx, pmMakeToIdx);
        validRange(pmBreakFromTime, pmBreakToTime, dBpData, pmBreakFromIdx, pmBreakToIdx);
    }

    /**
     * one VALID-TIME block: FLAG1 "Y" unless both arrival dates are the same and FROM &lt;= TO; FLAG2 "Y" unless the
     * FROM date is before the TO date and FROM &gt; TO; both "Y" is the error (the PM break block also sets FLAG1 "N" in the
     * good case, which it already was)
     */
    private void validRange(String from, String to, Rec data, long fromIdx, long toIdx) {
        flag1 = "N";
        flag2 = "N";
        if (!Egl.blank(from)) {
            String fromDate = row(data, fromIdx, "dateArrivalWork"), toDate = row(data, toIdx, "dateArrivalWork");
            if (!(Egl.eq(fromDate, toDate) && Egl.compare(from, to) <= 0)) flag1 = "Y";
            if (!(Egl.compare(fromDate, toDate) < 0 && Egl.compare(from, to) > 0)) flag2 = "Y";
        }
        if (Egl.eq(flag1, "Y") && Egl.eq(flag2, "Y")) message = BAD_RANGE;
    }

    /** VHYT34I-ADD-ROW: one cancel row (VHYT34G) */
    private void addRow() {
        gData.clear();
        gData.set("dateSchedRev", revDate);
        gData.set("conNoFrom", " ");
        gData.set("conNoTo", " ");
        if (Egl.eq(allCancel, "1")) {
            gData.set("timeOfArrivalFr", "00.00.01");
            gData.set("timeOfArrivalTo", "23.59.59");
            gData.set("dateArrivalFrom", revDate);
            gData.set("dateArrivalTo", revDate);
            gData.set("dateSchedRev", revDate);
            gData.set("cancelAllInd", "Y");
            gData.set("conSize", 0);
        } else {
            gData.set("timeOfArrivalFr", fromTime);
            gData.set("timeOfArrivalTo", toTime);
            gData.set("dateArrivalFrom", gData.text("dateSchedRev"));
            gData.set("dateArrivalTo", gData.text("dateSchedRev"));
            gData.set("cancelAllInd", "N");
            gData.set("conSize", 0);
        }
        gData.set("schedCd", schedCd);
        gData.set("actvInd", "Y");
        gData.set("endRunInd", "N");
        for (String f : List.of("cancelAmBrkInd", "cancelPmBrkInd", "cancelAmMkInd", "cancelPmMkInd", "schedAmBrkInd", "schedAmMkInd",
                "schedPmBrkInd", "schedPmMkInd")) gData.set(f, "N");
        if (Egl.eq(amBreakCancelFlag, "Y")) {
            gData.set("cancelAmBrkInd", "Y");
            amBreakStat = CANCELLED;
            trigger("DISABLE-C-AM-BREAK");
            trigger("ENABLE-R-AM-BREAK");
        }
        if (Egl.eq(pmBreakCancelFlag, "Y")) {
            gData.set("cancelPmBrkInd", "Y");
            pmBreakStat = CANCELLED;
            trigger("DISABLE-C-PM-BREAK");
            trigger("ENABLE-R-PM-BREAK");
        }
        if (Egl.eq(amMakeCancelFlag, "Y")) {
            gData.set("cancelAmMkInd", "Y");
            amMakeStat = CANCELLED;
            trigger("DISABLE-C-AM-MAKE");
            trigger("ENABLE-R-AM-MAKE");
        }
        if (Egl.eq(pmMakeCancelFlag, "Y")) {
            gData.set("cancelPmMkInd", "Y");
            pmMakeStat = CANCELLED;
            trigger("DISABLE-C-PM-MAKE");
            trigger("ENABLE-R-PM-MAKE");
        }
        if (Egl.eq(allCancel, "1")) {
            allStat = CANCELLED;
            amBreakStat = CANCELLED;
            amMakeStat = CANCELLED;
            pmBreakStat = CANCELLED;
            pmMakeStat = CANCELLED;
            for (String t : List.of("DISABLE-ALL-MAKE-BREAK-CANCEL", "ENABLE-ALL-MAKE-BREAK-RE", "DISABLE-R-AM-MAKE", "DISABLE-R-AM-BREAK",
                    "DISABLE-R-PM-MAKE", "DISABLE-R-PM-BREAK")) trigger(t);
        }
        gData.set("userGrpReqst", userGroup);
        gData.set("termOfReqst", termId);
        gData.set("schedCd", schedCd);
        gData.set("yrdReqst", yard);
        programs.call("VHYT34G", gData);
        if (answered("VHYT34G", "VHYT34I", true)) {
            process.schedAdjRows = Egl.num(programs.rowCount(), 3);
            message = ADDED;
        }
    }

    /** VHYT34I-TIMESTAMPS: the chosen ranges as time stamps (date of the chosen row, "-", time, ".000000") */
    private void timestamps() {
        if (amMakeFromIdx > 0) stamps("amm", dData, amMakeFromIdx, amMakeToIdx, amMakeFromTime, amMakeToTime);
        if (amBreakFromIdx > 0) stamps("amb", dBaData, amBreakFromIdx, amBreakToIdx, amBreakFromTime, amBreakToTime);
        if (pmMakeFromIdx > 0) stamps("pmm", dMpData, pmMakeFromIdx, pmMakeToIdx, pmMakeFromTime, pmMakeToTime);
        if (pmBreakFromIdx > 0) stamps("pmb", dBpData, pmBreakFromIdx, pmBreakToIdx, pmBreakFromTime, pmBreakToTime);
    }

    /** one TIMESTAMPS block (p = AMM, AMB, PMM or PMB); DASH1 is set twice and DASH2 never, as written */
    private void stamps(String p, Rec data, long fromIdx, long toIdx, String from, String to) {
        String sf = p + "TimeStampFrom.", st = p + "TimeStampTo.";
        fCrit.set(sf + p + "DateFrom", row(data, fromIdx, "dateArrivalWork"));
        fCrit.set(sf + p + "Dash1", "-");
        fCrit.set(sf + p + "TimeFrom", from);
        fCrit.set(sf + p + "RestFrom", ".000000");
        fCrit.set(st + p + "DateTo", row(data, toIdx, "dateArrivalWork"));
        fCrit.set(sf + p + "Dash1", "-");
        fCrit.set(st + p + "TimeTo", to);
        fCrit.set(st + p + "RestTo", ".000000");
    }

    /** VHYT34I-RESET (after an all re-activate) */
    private void reset() {
        message = ENTER;
        process.canAmMakeFlag = "N";
        process.canPmMakeFlag = "N";
        process.canAmBreakFlag = "N";
        process.canPmBreakFlag = "N";
        process.canAllFlag = "N";
        for (String t : List.of("ST-DISABLE-C-BREAK", "ST-DISABLE-C-MAKE", "DISABLE-R-AM-MAKE", "DISABLE-R-AM-BREAK", "DISABLE-R-PM-MAKE",
                "DISABLE-R-PM-BREAK", "ENABLE-C-AM-MAKE", "ENABLE-C-AM-BREAK", "ENABLE-C-PM-MAKE", "ENABLE-C-PM-BREAK", "DISABLE-OVERRIDES",
                "DISABLE-SINGLE-TRAIN")) trigger(t);
        uncheckBoxes();
        allScheduled();
        if (dCrit.num("bpCnt") == 0) pmBreakStat = "";
        if (dCrit.num("baCnt") == 0) amBreakStat = "";
        if (dCrit.num("mpCnt") == 0) pmMakeStat = "";
        if (dCrit.num("maCnt") == 0) amMakeStat = "";             // "  "
    }

    /** VHYT34I-TRAIN-SEL: the chosen train's arrival times (VHYT34J) */
    private void trainSel() {
        scheduledFor = "";
        stMakeCancel = "0";
        stBreakCancel = "0";
        stMakeSched = "0";
        stBreakSched = "0";
        jCrit.set("schedCd", schedCd);
        jCrit.set("arrivalYrd", yard);
        jData.clear();
        programs.call("VHYT34J", jCrit, jData);
        if (answered("VHYT34J", "VHYT34I", true)) {
            process.arrivalTimeCnt = Egl.num(programs.rowCount(), 3);
            trigger("LOAD-ARRIVAL-TIMES");
            message = "";
            trigger("DISABLE-SINGLE-TRAIN");
        }
    }

    /** VHYT34I-SCHED-FOR: what the chosen arrival is scheduled for (VHYT34K), cancelled (VHYT34L, VHYT34M) or overridden to (VHYT34M) */
    private void schedFor() {
        if (timeOfArrivalIdx <= 0) return;
        kCrit.clear();
        kCrit.set("dateSchedRev", revDate);
        kCrit.set("schedCd", schedCd);
        kCrit.set("arrivalYrd", yard);
        kCrit.set("conNo", conNo);
        kCrit.set("timeOfArrival", timeOfArrival);
        kData.clear();
        programs.call("VHYT34K", kCrit, kData);
        answered("VHYT34K", "VHYT34I", true);
        scheduledFor = "NONE";
        String bld = kData.text("bldUpReductnCd");
        if (Egl.eq(bld, "MA") || Egl.eq(bld, "MP")) scheduledFor = "MAKE";
        if (Egl.eq(bld, "BA") || Egl.eq(bld, "BP")) scheduledFor = "BREAK";

        lCrit.clear();
        lCrit.set("dateSchedRev", revDate);
        lCrit.set("schedCd", schedCd);
        lCrit.set("yrdReqst", yard);
        lCrit.set("timeOfArrival", timeOfArrival);
        lCrit.set("numOfRows", 0);
        lCrit.set("timeStampFrom.dateFrom", row(jData, timeOfArrivalIdx, "dateArrivalWork"));
        lCrit.set("timeStampFrom.dash1", "-");
        lCrit.set("timeStampFrom.timeFrom", timeOfArrival);
        lCrit.set("timeStampFrom.restFrom", ".000000");
        kData.clear();                                                    // sic: not VHYT34L_DATA
        programs.call("VHYT34L", lCrit, lData);
        if (answered("VHYT34L", "VHYT34I", true)) lCrit.set("numOfRows", Egl.num(programs.rowCount(), 3));
        if (lCrit.num("numOfRows") > 0) {
            if (Egl.eq(lData.text("dataRow[1].cancelAmBrkInd"), "Y") || Egl.eq(lData.text("dataRow[1].cancelPmBrkInd"), "Y")
                    || Egl.eq(lData.text("dataRow[1].cancelAmMkInd"), "Y") || Egl.eq(lData.text("dataRow[1].cancelPmMkInd"), "Y")
                    || Egl.eq(lData.text("dataRow[1].cancelAllInd"), "Y")) scheduledFor = "CANCELLED";
        }

        mCrit.clear();
        mCrit.set("dateSchedRev", revDate);
        mCrit.set("schedCd", schedCd);
        mCrit.set("yrdReqst", yard);
        mCrit.set("timeOfArrival", timeOfArrival);
        mCrit.set("numOfRows", 0);
        kData.clear();                                                    // sic: not VHYT34M_DATA
        programs.call("VHYT34M", mCrit, mData);
        if (answered("VHYT34M", "VHYT34I", true)) mCrit.set("numOfRows", Egl.num(programs.rowCount(), 3));
        if (mCrit.num("numOfRows") > 0) {
            if (Egl.eq(lData.text("dataRow[1].cancelAmBrkInd"), "Y")           // sic: VHYT34L_DATA's
                    || Egl.eq(mData.text("cancelPmBrkInd"), "Y") || Egl.eq(mData.text("cancelAmMkInd"), "Y")
                    || Egl.eq(mData.text("cancelPmMkInd"), "Y")) scheduledFor = "CANCELLED";
            if (Egl.eq(mData.text("schedAmBrkInd"), "Y") || Egl.eq(mData.text("schedPmBrkInd"), "Y")) scheduledFor = "BREAK";
            if (Egl.eq(mData.text("schedAmMkInd"), "Y") || Egl.eq(mData.text("schedPmMkInd"), "Y")) scheduledFor = "MAKE";
        }

        // the single train boxes
        if (Egl.eq(scheduledFor, "BREAK")) { trigger("ST-DISABLE-S-BREAK"); trigger("ST-ENABLE-C-BREAK"); }
        if (Egl.eq(scheduledFor, "CANCELLED")) { trigger("ST-DISABLE-C-BREAK"); trigger("ST-ENABLE-S-BREAK"); }
        if (Egl.eq(scheduledFor, "MAKE")) { trigger("ST-DISABLE-C-BREAK"); trigger("ST-DISABLE-S-BREAK"); }
        if (Egl.eq(scheduledFor, "NONE") || Egl.blank(scheduledFor)) { trigger("ST-DISABLE-C-BREAK"); trigger("ST-ENABLE-S-BREAK"); }
        if (Egl.eq(scheduledFor, "BREAK")) { trigger("ST-DISABLE-S-MAKE"); trigger("ST-DISABLE-C-MAKE"); }
        if (Egl.eq(scheduledFor, "CANCELLED")) { trigger("ST-DISABLE-C-MAKE"); trigger("ST-ENABLE-S-MAKE"); }
        if (Egl.eq(scheduledFor, "MAKE")) { trigger("ST-ENABLE-C-MAKE"); trigger("ST-DISABLE-S-MAKE"); }
        if (Egl.eq(scheduledFor, "NONE") || Egl.blank(scheduledFor)) { trigger("ST-DISABLE-C-MAKE"); trigger("ST-ENABLE-S-MAKE"); }
    }

    /** VHYT34I-SINGLEOVER: one train's override (VHYT34G) */
    private void singleOver() {
        long i = timeOfArrivalIdx;
        String bld = row(jData, i, "bldUpReductnCd");
        gData.clear();
        gData.set("conSize", Egl.smallint(jData.num("dataRow[" + i + "].conSize")));
        gData.set("dateSchedRev", revDate);
        gData.set("conNoFrom", conNo);
        gData.set("conNoTo", conNo);
        gData.set("timeOfArrivalFr", timeOfArrival);
        gData.set("timeOfArrivalTo", timeOfArrival);
        gData.set("dateArrivalFrom", row(jData, i, "dateArrivalWork"));
        gData.set("dateArrivalTo", row(jData, i, "dateArrivalWork"));
        gData.set("cancelAllInd", "N");
        gData.set("schedCd", schedCd);
        gData.set("actvInd", "Y");
        gData.set("endRunInd", "N");
        gData.set("userGrpReqst", userGroup);
        gData.set("termOfReqst", termId);
        gData.set("schedCd", schedCd);
        gData.set("yrdReqst", yard);
        gData.set("schedPmBrkInd", "N");
        gData.set("schedAmBrkInd", "N");
        gData.set("schedPmMkInd", "N");
        gData.set("schedAmMkInd", "N");
        boolean pm = Egl.compare(timeOfArrival, "12.00.00") >= 0;
        if (Egl.eq(stBreakSched, "1")) {
            if (pm && Egl.blank(bld)) gData.set("schedPmBrkInd", "Y");
            if (!pm && Egl.blank(bld)) gData.set("schedAmBrkInd", "Y");
        }
        if (Egl.eq(stMakeSched, "1")) {
            if (pm && Egl.blank(bld)) gData.set("schedPmMkInd", "Y");
            if (!pm && Egl.blank(bld)) gData.set("schedAmMkInd", "Y");
        }
        gData.set("cancelAmBrkInd", "N");
        gData.set("cancelPmBrkInd", "N");
        gData.set("cancelAmMkInd", "N");
        gData.set("cancelPmMkInd", "N");
        if (Egl.eq(stBreakCancel, "1")) {
            if (Egl.eq(bld, "BA")) gData.set("cancelAmBrkInd", "Y");
            if (Egl.eq(bld, "BP")) gData.set("cancelPmBrkInd", "Y");
        }
        if (Egl.eq(stMakeCancel, "1")) {
            if (Egl.eq(bld, "MA")) gData.set("cancelAmMkInd", "Y");
            if (Egl.eq(bld, "MP")) gData.set("cancelPmMkInd", "Y");
        }
        if (Egl.eq(scheduledFor, "MAKE") || Egl.eq(scheduledFor, "BREAK") || Egl.eq(scheduledFor, "CANCEL")) gData.set("schedFor", scheduledFor);
        else gData.set("schedFor", " ");
        programs.call("VHYT34G", gData);
        if (answered("VHYT34G", "VHYT34I", true)) {
            message = SINGLE_ADDED;
            trigger("REFRESH-ST");
            trigger("DISABLE-SINGLE-TRAIN");
        }
    }
}
