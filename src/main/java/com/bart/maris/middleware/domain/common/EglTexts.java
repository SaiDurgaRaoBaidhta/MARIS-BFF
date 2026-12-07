package com.bart.maris.middleware.domain.common;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * The old screens' own fixed texts and choices (messages of statement groups and message boxes, captions, list items,
 * column headings, ...). They are Java constants now ({@link EglTextsData}, generated from the old screen bundle and
 * checked against it by EglTextsDataTest); nothing here reads the bundle at run time. A text that is not in the
 * table stops the service from starting, as the old bundle lookup did.
 */
public final class EglTexts {
    private final Map<String, String> data;

    public EglTexts() {
        this(EglTextsData.DATA);
    }

    /**
     * @deprecated the texts are Java constants now; the argument (formerly the old screen bundle) is ignored. Use
     * {@link #EglTexts()}.
     */
    @Deprecated
    public EglTexts(Object ignoredBundle) {
        this();
    }

    EglTexts(Map<String, String> data) {
        this.data = data;
    }

    private JsonNode get(String method, Object... args) {
        return ScreenData.get(data, "EglTexts." + method, args);
    }

    private String text(String method, Object... args) {
        return get(method, args).asText();
    }

    private List<String> texts(String method, Object... args) {
        return ScreenData.texts(get(method, args));
    }

    /** the message of a screen's message box (MessagePrompter messageString) */
    public String prompt(String screen, String prompter) {
        return text("prompt", screen, prompter);
    }

    /**
     * the text a statement group assigns to a field, e.g. FINAL-MESSAGE = "Please enter a valid home yard.".
     * When the function assigns several texts to that field, {@code containing} picks the one meant (case-insensitive).
     */
    public String assigned(String function, String pkg, String field, String containing) {
        return text("assigned", function, pkg, field, containing);
    }

    /**
     * the message of the message box a trigger field opens, e.g. VHCWR1I's INVALID-YARD opens msgInvalidYard
     * (the connection "TRIGGERS.FIELD data" -> prompter "prompt")
     */
    public String triggeredPrompt(String screen, String triggerField) {
        return text("triggeredPrompt", screen, triggerField);
    }

    /** the values a statement group compares a field with, in order, e.g. YARD != "CY" && YARD != "DY" ... -> CY, DY */
    public List<String> compared(String function, String pkg, String field) {
        return texts("compared", function, pkg, field);
    }

    /**
     * for every if whose condition reads {@code conditionField}, in source order: the first text its "then" assigns to
     * the field, or "" when it assigns none. Empty when there is no such if.
     */
    public List<String> assignedUnder(String function, String pkg, String field, String conditionField) {
        return texts("assignedUnder", function, pkg, field, conditionField);
    }

    /** the first number a statement group assigns to a field, e.g. VHNG01IW.MINUTES = 10 */
    public BigDecimal assignedNumber(String function, String pkg, String field) {
        return new BigDecimal(text("assignedNumber", function, pkg, field));
    }

    /** one assignment {@code RECORD.TARGET = SOURCE-RECORD.SOURCE-FIELD} */
    public record Copy(String target, String sourceRecord, String sourceField) {}

    /** the fields a statement group copies into a record (anywhere in it), e.g. VHMC01D_CRIT.RPT = VHMC01IW.RPT */
    public List<Copy> copiedInto(String function, String pkg, String record) {
        List<Copy> out = new ArrayList<>();
        for (JsonNode c : get("copiedInto", function, pkg, record)) out.add(new Copy(c.path(0).asText(), c.path(1).asText(), c.path(2).asText()));
        return out;
    }

    /**
     * a working field's value before any statement sets it, as text moved into a character field: a number field
     * gives its zeros ("0" for NUM(1)), a character field nothing
     */
    public String startText(String record, String pkg, String field) {
        return text("startText", record, pkg, field);
    }

    /** the text of the button whose click runs a statement group, e.g. VHMC01I's "Make Train - Print" for VHMC01IS-SUBMIT-M */
    public String buttonFor(String screen, String function) {
        return text("buttonFor", screen, function);
    }

    /** the title of a screen's window, e.g. "VHMR01I - Reason Used by Shop Report Dec. 2002 V. 1.0" */
    public String windowTitle(String screen) {
        return text("windowTitle", screen);
    }

    /** one table column of an old screen: its heading and the record field it shows */
    public record Column(String widget, String heading, String field) {}

    private static List<Column> columns(JsonNode n) {
        List<Column> out = new ArrayList<>();
        for (JsonNode c : n) out.add(new Column(c.path(0).asText(), c.path(1).asText(), c.path(2).asText()));
        return out;
    }

    /** a screen's table columns in their order, e.g. VHHF01I: ("Car Type", CAR-TYPE-DATA), ("A", CAR-CYA-DATA), ... */
    public List<Column> columns(String screen) {
        return columns(get("columns", screen));
    }

    /** a table's columns in the order the table lists them (a column it lists twice comes twice, as the old screen shows it) */
    public List<Column> tableColumns(String screen, String table) {
        return columns(get("tableColumns", screen, table));
    }

    /** the texts a statement group assigns to the occurrences of an array field, by index, e.g. CAR-TYPE-DATA[1] = "Cars Assigned" */
    public SortedMap<Integer, String> indexed(String function, String pkg, String field) {
        SortedMap<Integer, String> out = new TreeMap<>();
        get("indexed", function, pkg, field).fields().forEachRemaining(e -> out.put(Integer.parseInt(e.getKey()), e.getValue().asText()));
        return out;
    }

    /**
     * every non-blank text a statement group assigns to a field, in source order (all branches), stripped. For screens
     * whose messages differ only slightly per branch, e.g. VHYS01IS-CHK-SEL: "You Have Entered an Invalid Yard" and "...Yard."
     */
    public List<String> assignedAll(String function, String pkg, String field) {
        return texts("assignedAll", function, pkg, field);
    }

    /** like {@link #assignedAll} but every text exactly as written (spaces kept), e.g. SQL pieces " WHERE T1.CAR_NO = '" */
    public List<String> assignedRaw(String function, String pkg, String field) {
        return texts("assignedRaw", function, pkg, field);
    }

    /** the first text argument of a call in a statement group, e.g. "<O({vblm" in strLib.indexOf("<O({vblm", ...) */
    public String callText(String function, String pkg, String call) {
        return text("callText", function, pkg, call);
    }

    /** one "if (F[r] == "c" || ...)  TARGET = SOURCE[n];" of a statement group: the tests (row, character), the target, the source row */
    public record OrRule(String target, int sourceRow, List<Map.Entry<Integer, String>> tests) {}

    /**
     * the if-statements of a statement group that copy one array element when any of their "field[row] == text"
     * tests holds, e.g. VHSV06IS-MOVE-CON: if (CAR-ORIENTATION[1] == "(" || ...) CAR-1-LFT-OR = CAR-ORIENTATION[1]
     */
    public List<OrRule> orRules(String function, String pkg, String field) {
        List<OrRule> out = new ArrayList<>();
        for (JsonNode r : get("orRules", function, pkg, field)) {
            List<Map.Entry<Integer, String>> tests = new ArrayList<>();
            for (JsonNode t : r.path(2)) tests.add(Map.entry(t.path(0).asInt(), t.path(1).asText()));
            out.add(new OrRule(r.path(0).asText(), r.path(1).asInt(), tests));
        }
        return out;
    }

    /** the value a screen puts into a widget when it opens (openedWidget -> widget, constant parameter), e.g. Narr "N" */
    public String openingValue(String screen, String widget) {
        return text("openingValue", screen, widget);
    }

    /**
     * one cell assignment {@code FIELD[row] = expression} of a statement group, e.g. CAR-L-DATA[1] = TOTAL-YARD-M. The
     * expression is kept as the sum of its terms, each a sign and then a whole number ("+3"), another cell
     * ("-CAR-A-DATA[2]") or a named counter ("+TOTAL-YARD-M"); parts that are not +, -, numbers or names count 0.
     */
    public record Cell(String field, int row, List<String> terms) {}

    /** a statement group's cell assignments to array fields starting with {@code prefix}, in source order (texts left out) */
    public List<Cell> cells(String function, String pkg, String prefix) {
        List<Cell> out = new ArrayList<>();
        for (JsonNode c : get("cells", function, pkg, prefix)) out.add(new Cell(c.path(0).asText(), c.path(1).asInt(), ScreenData.texts(c.path(2))));
        return out;
    }

    /** a label's text, e.g. VHCWR1I lblFooter "(First 500 rows displayed)" */
    public String label(String screen, String widget) {
        return text("label", screen, widget);
    }

    /** the fixed items of a screen's list widget (drop-down / radio set), e.g. the home yards CY, DY, HY, RY, ALL */
    public List<String> items(String screen, String widget) {
        return texts("items", screen, widget);
    }
}
