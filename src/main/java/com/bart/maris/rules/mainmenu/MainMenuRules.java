package com.bart.maris.rules.mainmenu;

import com.bart.maris.rules.Backend;
import com.bart.maris.rules.Egl;
import com.bart.maris.rules.Programs;
import com.bart.maris.rules.Rec;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The MARIS main menu (old MRS00I, MRSMainMenu) after a group signed on: which of its buttons the group may use.
 *
 * <p>Translated from what the window runs when MRS02I reports a good sign-on (MRS00IConnections): the hidden Common
 * Security Part AFCX6I gets GUI-NAME "MRS00I" and the signed-on USER_GRP and runs AFCX6IS-GET_ACCESS (program AFCX6A,
 * then MRSCommonCode XXA0IS-CHECK_EXT); its end hands AFCX6A_DATA to the window and runs MRS00IS-CHK_ACCESS, whose end
 * runs MRS00IS-MAIN_GUI (MRSMainMenu.RUIFunctions.egl). Each of the two groups sets trigger fields to "Y"
 * (MRS00IW-TRIGGERS, MRS00I-PASSVALUE); when a group has ended, every field it set reaches the connections listening to
 * it, in the order the group first set them, and a connection enables, disables or clicks a button
 * ({@link #CONNECTIONS}). Buttons start as MRS00I.egl draws them ({@link #BUTTONS}).
 *
 * <p>Old behaviour kept as it is:
 * <ul>
 *   <li>AFCX6IS-GET_ACCESS asks AFCX6A for GUI-NAME "VHMVSI" for groups VEHSHOPS and SHOPSUPR and "VH001I" for TRBLDESK
 *       and SHOPSUPR (SHOPSUPR ends with VH001I), not for "MRS00I";</li>
 *   <li>AFCX6A's answer counts when URC is 0 or 4 <em>or</em> UROWCNT is 0: a failed AFCX6A with no row count keeps the
 *       rows it handed back; otherwise AFCX6A_DATA is blanked and XDCONTROL's message is shown;</li>
 *   <li>a part listed twice counts by its first row ({@code in} stops at the first match); a part the program does not
 *       list leaves its button as it is;</li>
 *   <li>hsTdesk and hsVsuper both set DIS-/EN-VEH-TROUBLE, hsTower, hsCentral and hsTmgt all set DIS-/EN-TOWER: both
 *       triggers can be "Y", and the one set first acts first (so the later one wins); a trigger set again by MAIN_GUI
 *       acts again, one set only by CHK_ACCESS does not;</li>
 *   <li>DIS-VHSHOP disables nothing: the window listens to "DIS-VEHSHOP", which nothing sets, so Vehicle Shops is never
 *       disabled; EN-VHSHOP also enables the hidden Vehicle Maint. Admin. button (Hot_Spot12);</li>
 *   <li>DIS-DBMAINT also disables Way Side (hsWaysidemenu); DIS-VME also disables Vehicle Maint. Admin.;</li>
 *   <li>DIS-/EN-SR (Second Repair) and DIS-/EN-AFC-WORKER (Shop Scheduler, hsDbmaint) are listened to but never set;</li>
 *   <li>Central Control (Hot_Spot6), Trans. Mgmt (Hot_Spot15), Main Line Techs (Hot_Spot9), AFC Mgmt (Hot_Spot1) and
 *       EXIT have no trigger: they stay as drawn;</li>
 *   <li>eight buttons are drawn hidden and disabled (Shop Scheduler, Mgmt Reports, General User, Way Side, Table Maint.,
 *       DB Maint., Vehicle Maint. Admin., Reliab. Engin.); nothing shows them, so they stay hidden even when enabled;</li>
 *   <li>MAIN_GUI's CLICK-x "clicks" a button even when it is disabled; AFC Entry, AFC Mgmt, Mgmt Reports, General User,
 *       Way Side, Table Maint. and Shop Scheduler open nothing in the web build (their menus were not moved), the power
 *       and communication menus (WS04I, WS05I, WS06I) only show the busy cursor;</li>
 *   <li>MAIN_GUI's menu types compare the 6-character MENU_GUI_NAME with "AFC01I", "WS01I" ...; the yard tracking menu
 *       types (VHYT05 ... VHIC02) count only for user types SHOP, YARD and ALL with a tracked yard HY, DPX, PBX, CY, RY,
 *       DY, MBX, SVB or ALL;</li>
 *   <li>DIS-MENU disables the whole main menu window: only the menu the group's type opened is left to use;</li>
 *   <li>DIS-/EN-CI, -PM and -CY (pbtChangeIncident, pbtPmSchedule, pbtChangeYard) are passed down to the menus the
 *       window opens (VHMVSI: Change Incident, PM Scheduling, Change Yard; VH001I: the two Change Incident functions and
 *       Vehicle Maintenance), see {@link Result}.</li>
 * </ul>
 */
public final class MainMenuRules {
    /** a button of the main menu: its widget, the caption painted on the menu picture, the menu it opens (null: none) */
    public record Button(String widget, String label, String opens, boolean visible, boolean enabled) {}

    /** MRS00I.egl's hot spots, as drawn (visible / disabled), top row, right column, left column, bottom row */
    public static final List<Button> BUTTONS = List.of(
            new Button("hsAfcmenu", "AFC Entry", null, true, true),
            new Button("Hot_Spot1", "AFC Mgmt", null, true, true),
            new Button("hsDbmaint", "Shop Scheduler", null, false, false),
            new Button("hsManagementMenu", "Mgmt Reports", null, false, false),
            new Button("Hot_Spot2", "General User", null, false, false),
            new Button("hsWaysidemenu", "Way Side", null, false, false),
            new Button("Hot_Spot3", "Table Maint.", null, false, false),
            new Button("Hot_Spot13", "DB Maint.", "VHMMMI", false, false),
            new Button("Hot_Spot12", "Vehicle Maint. Admin.", "VHMENI", false, false),
            new Button("Hot_Spot8", "Reliab. Engin.", "VHMREI", false, false),
            new Button("Hot_Spot11", "Second Repair", "VHMSRI", true, true),
            new Button("Hot_Spot10", "Vehicle Shop Supr", "VH001I", true, true),
            new Button("Hot_Spot9", "Main Line Techs", "VHYTM4I", true, true),
            new Button("Hot_Spot6", "Central Control", "VHMTOI", true, true),
            new Button("Hot_Spot4", "Vehicle Trouble Desk", "VH001I", true, true),
            new Button("Hot_Spot5", "Vehicle Shops", "VHMVSI", true, true),
            new Button("Hot_Spot7", "Towers", "VHMTOI", true, true),
            new Button("Hot_Spot15", "Trans. Mgmt", "VHMTOI", true, true),
            new Button("Hot_Spot14", "Vehicle Maint. Engin.", "VHMENI", true, true),
            new Button("hsExit", "EXIT", null, true, true));

    /** the main menu window itself (DIS-MENU disables it) */
    static final String WINDOW = "Window";

    /**
     * MRS00IConnections: trigger field -> what it does, in the order the connections were made. "disable:W", "enable:W",
     * "click:W" act on a button; "open:S" opens a window directly; "busy" only shows the busy cursor.
     */
    static final Map<String, List<String>> CONNECTIONS = new LinkedHashMap<>();

    static {
        on("DIS-AFCMENU", "disable:hsAfcmenu", "disable:hsAfcmenu");
        on("EN-AFCMENU", "enable:hsAfcmenu", "enable:hsAfcmenu");
        on("DIS-WAYSIDE", "disable:hsWaysidemenu");
        on("EN-WAYSIDE", "enable:hsWaysidemenu", "enable:hsWaysidemenu");
        on("CLICK-PILOT", "click:hsWaysidemenu");
        on("CLICK-AFC", "click:hsAfcmenu");
        on("CLICK-MNGTMENU", "click:hsManagementMenu");
        on("CLICK-AFCMGNT", "click:Hot_Spot1");
        on("CLICK-GENERAL", "click:Hot_Spot2");
        on("CLICK-TBLMAINT", "click:Hot_Spot3");
        on("DIS-VEH-TROUBLE", "disable:Hot_Spot4", "disable:Hot_Spot10", "disable:Hot_Spot4");
        on("EN-VEH-TROUBLE", "enable:Hot_Spot4", "enable:Hot_Spot10", "enable:Hot_Spot4");
        on("CLICK-VEH-TROUBLE", "click:Hot_Spot4");
        on("DIS-VEHSHOP", "disable:Hot_Spot5", "disable:Hot_Spot5");             // old code: DIS-VHSHOP is the field set
        on("EN-VHSHOP", "enable:Hot_Spot5", "enable:Hot_Spot12", "enable:Hot_Spot5");
        on("CLICK-VH-SHOP", "click:Hot_Spot5");
        on("DIS-TOWER", "disable:Hot_Spot7", "disable:Hot_Spot7");
        on("EN-TOWER", "enable:Hot_Spot7", "enable:Hot_Spot7");
        on("CLICK-TOWER", "click:Hot_Spot7");
        on("DIS-VME", "disable:Hot_Spot14", "disable:Hot_Spot12");
        on("EN-VME", "enable:Hot_Spot14");
        on("CLICK-VME", "click:Hot_Spot14");
        on("DIS-DBMAINT", "disable:Hot_Spot3", "disable:Hot_Spot13", "disable:hsWaysidemenu");
        on("EN-DBMAINT", "enable:Hot_Spot3", "enable:Hot_Spot13");
        on("DIS-AFC-WORKER", "disable:hsDbmaint");
        on("EN-AFC-WORKER", "enable:hsDbmaint");
        on("DIS-MENU", "disable:" + WINDOW);
        on("CLICK-SR", "click:Hot_Spot11");
        on("DIS-SR", "disable:Hot_Spot11");
        on("EN-SR", "enable:Hot_Spot11");
        on("CLICK-YRD-TRK", "open:VHYT05I");
        on("CLICK-SHOP-TRK", "open:VHYT10I");
        on("CLICK-DUBLIN", "open:VHYT41I");
        on("CLICK-PITTSBURG", "open:VHYT51I");
        on("CLICK-CONCORD-SHP", "open:VHYT61I");
        on("CLICK-CONCORD-YRD", "open:VHYT71I");
        on("CLICK-PWR-MECH", "busy");
        on("CLICK-PWR-WAY", "busy");
        on("CLICK-COM-FACIL", "busy");
        on("CLICK-RICHMOND-SHP", "open:VHYT95I");
        on("CLICK-RICHMOND-YRD", "open:VHYT91I");
        on("CLICK-DALYCITY-SHP", "open:VHYT101I");
        on("CLICK-DALYCITY-YRD", "open:VHYT106I");
        on("CLICK-MILLBRAE", "open:VHYT81I");
        on("CLICK-FREMONT-STA", "open:VHIC02");
        on("CLICK-SHOP-SCH", "click:hsDbmaint");
    }

    private static void on(String trigger, String... actions) {
        CONNECTIONS.put(trigger, List.of(actions));
    }

    /** the yard tracking user types and yards MRS00IS-MAIN_GUI accepts for the yard menu types */
    private static final Set<String> YT_USER_TYPES = Set.of("SHOP", "YARD", "ALL");
    private static final Set<String> YT_YARDS = Set.of("HY", "DPX", "PBX", "CY", "RY", "DY", "MBX", "SVB", "ALL");

    /** the yard tracking menu types, in MAIN_GUI's order, and the CLICK trigger each sets */
    private static final String[][] YARD_MENUS = {
            {"VHYT05", "CLICK-YRD-TRK"}, {"VHYT10", "CLICK-SHOP-TRK"}, {"VHYT41", "CLICK-DUBLIN"}, {"VHYT51", "CLICK-PITTSBURG"},
            {"VHYT71", "CLICK-CONCORD-YRD"}, {"VHYT61", "CLICK-CONCORD-SHP"}, {"VHYT91", "CLICK-RICHMOND-YRD"},
            {"VHYT95", "CLICK-RICHMOND-SHP"}, {"VHY101", "CLICK-DALYCITY-SHP"}, {"VHY106", "CLICK-DALYCITY-YRD"},
            {"VHYT81", "CLICK-MILLBRAE"}, {"VHIC02", "CLICK-FREMONT-STA"}};

    static final String TRIGGERS = "MRS00IW-TRIGGERS", PASSVALUE = "MRS00I-PASSVALUE";

    /** the parts MRS00IS-CHK_ACCESS looks for, in its order: part, record, DIS field, EN field */
    private static final String[][] PARTS = {
            {"hsAfcmenu", TRIGGERS, "DIS-AFCMENU", "EN-AFCMENU"},
            {"hsWaysidemenu", TRIGGERS, "DIS-WAYSIDE", "EN-WAYSIDE"},
            {"hsDbmaint", TRIGGERS, "DIS-DBMAINT", "EN-DBMAINT"},
            {"hsVhshop", TRIGGERS, "DIS-VHSHOP", "EN-VHSHOP"},
            {"hsTdesk", TRIGGERS, "DIS-VEH-TROUBLE", "EN-VEH-TROUBLE"},
            {"hsVsuper", TRIGGERS, "DIS-VEH-TROUBLE", "EN-VEH-TROUBLE"},
            {"hsTower", TRIGGERS, "DIS-TOWER", "EN-TOWER"},
            {"hsCentral", TRIGGERS, "DIS-TOWER", "EN-TOWER"},
            {"hsTmgt", TRIGGERS, "DIS-TOWER", "EN-TOWER"},
            {"hsVme", TRIGGERS, "DIS-VME", "EN-VME"},
            {"pbtChangeIncident", PASSVALUE, "DIS-CI", "EN-CI"},
            {"pbtPmSchedule", PASSVALUE, "DIS-PM", "EN-PM"},
            {"pbtChangeYard", PASSVALUE, "DIS-CY", "EN-CY"}};


    /** XXEXT_CALL's UEXTNAM (char 8) and UAPPLNAM (char 7) while AFCX6I calls AFCX6A */
    private static final String EXT_SCREEN = "AFCX6I", EXT_PROGRAM = "AFCX6A";

    /**
     * What the main menu shows after the sign-on.
     *
     * @param menuEnabled   false when DIS-MENU disabled the whole window
     * @param buttons       every button of {@link #BUTTONS} with its state now
     * @param opened        the windows MAIN_GUI's CLICK triggers opened (the group's own menu), in order
     * @param clicked       the buttons those CLICK triggers clicked to open them (a yard menu type opens its window
     *                      without a button)
     * @param changeIncident "DISABLED" (DIS-CI), "ENABLED" (EN-CI) or null (pbtChangeIncident not listed); likewise
     *                      {@code pmSchedule} (pbtPmSchedule) and {@code changeYard} (pbtChangeYard)
     * @param messageCode   the message the Common Security Part showed (blank: none), with its inserts
     */
    public record Result(boolean menuEnabled, List<Button> buttons, List<String> opened, List<String> clicked, String changeIncident,
                         String pmSchedule, String changeYard, String messageCode, List<String> messageInserts) {}

    private final Programs programs;
    /** AFCX6A_CRIT: GUI-NAME (6), USER-GRP (8) */
    final Rec crit = new Rec("AFCX6A_CRIT");
    /** AFCX6A_DATA: NO_OF_ROWS, DATA_ROW[25] (ACCESS-ALLOWED, PART-NAME) */
    final Rec data = new Rec("AFCX6A_DATA");
    /** the trigger records' fields set to "Y" (MRS00IW-TRIGGERS, MRS00I-PASSVALUE) */
    private final Set<String> setY = new LinkedHashSet<>();
    /** the fields one statement group set, by record in the order first set, as they reach the connections afterwards */
    private final Map<String, LinkedHashSet<String>> written = new LinkedHashMap<>();
    private final Map<String, Boolean> enabled = new LinkedHashMap<>();
    private final List<String> opened = new ArrayList<>(), clicked = new ArrayList<>();
    private String msgCode = "";
    private final String[] msgIns = {"", "", ""};

    public MainMenuRules(Backend backend) {
        this.programs = new Programs(backend);
        for (Button b : BUTTONS) enabled.put(b.widget(), b.enabled());
        enabled.put(WINDOW, true);
    }

    /**
     * The sign-on was good: MRS02I's MRS02A answered for {@code group} with the group's menu type
     * ({@code MENU_GUI_NAME}), user type and tracked yard.
     */
    public Result signedOn(String group, String menuGuiName, String userType, String trackedYard) {
        crit.set("guiName", "MRS00I");                                       // signonGood -> AFCX6I guiname "MRS00I"
        crit.set("userGrp", Egl.fit(group, 8));                              // WSX0IW.USER_GRP -> AFCX6I usergroup
        getAccess();
        run(this::checkAccess);
        run(() -> mainGui(Egl.fit(menuGuiName, 6), Egl.fit(userType, 8), Egl.fit(trackedYard, 4)));
        List<Button> buttons = new ArrayList<>();
        for (Button b : BUTTONS) buttons.add(new Button(b.widget(), b.label(), b.opens(), b.visible(), enabled.get(b.widget())));
        return new Result(enabled.get(WINDOW), buttons, List.copyOf(opened), List.copyOf(clicked), pass("CI"), pass("PM"), pass("CY"), Egl.rtrim(msgCode),
                List.of(Egl.rtrim(msgIns[0]), Egl.rtrim(msgIns[1]), Egl.rtrim(msgIns[2])));
    }

    private String pass(String what) {
        if (setY.contains(PASSVALUE + ".DIS-" + what)) return "DISABLED";
        if (setY.contains(PASSVALUE + ".EN-" + what)) return "ENABLED";
        return null;
    }

    // ---- AFCX6I: AFCX6IS-GET_ACCESS ------------------------------------------------------------------------------

    private void getAccess() {
        String grp = crit.text("userGrp");
        if (Egl.eq(grp, "VEHSHOPS") || Egl.eq(grp, "SHOPSUPR")) crit.set("guiName", "VHMVSI");
        if (Egl.eq(grp, "TRBLDESK") || Egl.eq(grp, "SHOPSUPR")) crit.set("guiName", "VH001I");
        programs.call("AFCX6A", crit, data);
        if (!(Egl.eq(programs.errorCode, Programs.OK) || Egl.blank(programs.errorCode))) {   // XXA0IS-CHECK_EXT: URC 99
            message("EXT CALL ERROR", EXT_SCREEN, EXT_PROGRAM, programs.errorCode);
            return;
        }
        if (programs.done() || programs.rowCount() == 0) {
            data.set("noOfRows", Egl.num(programs.rowCount(), 2));            // SECURITY-RETRIEVED = 1
        } else {
            data.clear();
            message(programs.xd.text("umsgcode"), programs.xd.text("umsgins[1]"), programs.xd.text("umsgins[2]"), programs.xd.text("umsgins[3]"));
        }
    }

    /** XXMESSAGE.UMSGCODE (char 20) and UMSGINS[1..3] (char 25); the message box shows when the code is not blank */
    private void message(String code, String i1, String i2, String i3) {
        msgCode = Egl.fit(code, 20);
        msgIns[0] = Egl.fit(i1, 25);
        msgIns[1] = Egl.fit(i2, 25);
        msgIns[2] = Egl.fit(i3, 25);
    }

    // ---- MRS00IS-CHK_ACCESS -------------------------------------------------------------------------------------

    private void checkAccess() {
        // set XXREQUEST empty: nothing listens to it
        for (String[] p : PARTS) {
            int i = row(p[0]);
            if (i == 0) continue;
            if (Egl.eq(data.text("dataRow[" + i + "].accessAllowed"), "N")) y(p[1], p[2]);
            else y(p[1], p[3]);
        }
    }

    /** {@code part in AFCX6A_DATA.PART-NAME}: the first of the 25 rows whose PART-NAME is the part, 0 when none */
    int row(String part) {
        for (int i = 1; i <= 25; i++) if (Egl.eq(data.text("dataRow[" + i + "].partName"), part)) return i;
        return 0;
    }

    // ---- MRS00IS-MAIN_GUI ---------------------------------------------------------------------------------------

    private void mainGui(String gui, String userType, String yard) {
        if (Egl.eq(gui, "AFC01I")) t("CLICK-AFC", "DIS-AFCMENU", "DIS-DBMAINT", "DIS-VEH-TROUBLE", "DIS-VHSHOP", "DIS-TOWER", "DIS-MENU");
        if (Egl.eq(gui, "WS01I")) t("CLICK-PILOT", "DIS-AFCMENU", "DIS-DBMAINT", "DIS-VEH-TROUBLE", "DIS-VHSHOP", "DIS-TOWER", "DIS-MENU");
        if (Egl.eq(gui, "AFC03I")) t("CLICK-MNGTMENU", "DIS-MENU");
        if (Egl.eq(gui, "AFC02I")) t("CLICK-AFCMGNT", "DIS-MENU");
        if (Egl.eq(gui, "AFC06I")) t("CLICK-GENERAL", "DIS-MENU");
        if (Egl.eq(gui, "MRS10I")) t("CLICK-TBLMAINT", "DIS-MENU");
        if (Egl.eq(gui, "VHMVSI")) t("CLICK-VH-SHOP", "DIS-WAYSIDE", "DIS-AFCMENU", "DIS-DBMAINT", "DIS-VEH-TROUBLE", "DIS-TOWER", "DIS-MENU");
        if (Egl.eq(gui, "VHMTOI")) t("CLICK-TOWER", "DIS-DBMAINT", "DIS-WAYSIDE", "DIS-AFCMENU", "DIS-DBMAINT", "DIS-VEH-TROUBLE", "DIS-VHSHOP", "DIS-MENU");
        if (Egl.eq(gui, "VHMSHI")) t("CLICK-SHOP-SCH", "DIS-WAYSIDE", "DIS-AFCMENU", "DIS-DBMAINT", "DIS-VEH-TROUBLE", "DIS-TOWER", "DIS-MENU");
        if (Egl.eq(gui, "VH001I")) t("CLICK-VEH-TROUBLE", "DIS-WAYSIDE", "DIS-AFCMENU", "DIS-DBMAINT", "DIS-VHSHOP", "DIS-TOWER", "DIS-MENU");
        if (Egl.eq(gui, "WS04I")) t("CLICK-PWR-MECH", "DIS-WAYSIDE", "DIS-AFCMENU", "DIS-DBMAINT", "DIS-VHSHOP", "DIS-TOWER", "DIS-VEH-TROUBLE", "DIS-VHSHOP", "DIS-MENU");
        if (Egl.eq(gui, "WS05I")) t("CLICK-PWR-WAY", "DIS-WAYSIDE", "DIS-AFCMENU", "DIS-DBMAINT", "DIS-VHSHOP", "DIS-TOWER", "DIS-VEH-TROUBLE", "DIS-VHSHOP", "DIS-MENU");
        if (Egl.eq(gui, "WS06I")) t("CLICK-COM-FACIL", "DIS-WAYSIDE", "DIS-AFCMENU", "DIS-DBMAINT", "DIS-VHSHOP", "DIS-TOWER", "DIS-VEH-TROUBLE", "DIS-VHSHOP", "DIS-MENU");
        if (Egl.eq(gui, "VHMENI")) t("CLICK-VME", "DIS-MENU");
        if (Egl.eq(gui, "MRS01I")) t("EN-WAYSIDE", "EN-AFCMENU", "EN-DBMAINT", "EN-VEH-TROUBLE", "EN-VHSHOP", "EN-TOWER");
        if (Egl.eq(gui, "VHMSRI")) t("CLICK-SR", "DIS-AFCMENU", "DIS-DBMAINT", "DIS-VEH-TROUBLE", "DIS-VHSHOP", "DIS-TOWER", "DIS-MENU");
        if (YT_USER_TYPES.contains(Egl.rtrim(userType)) && YT_YARDS.contains(Egl.rtrim(yard))) {
            for (String[] m : YARD_MENUS) {                                    // the nested if / else chain: the first match
                if (Egl.eq(gui, m[0])) {
                    t(m[1], "DIS-AFCMENU", "DIS-DBMAINT", "DIS-VEH-TROUBLE", "DIS-VHSHOP", "DIS-TOWER", "DIS-MENU");
                    break;
                }
            }
        }
    }

    /** MRS00IW-TRIGGERS fields set to "Y", in order */
    private void t(String... fields) {
        for (String f : fields) y(TRIGGERS, f);
    }

    private void y(String record, String field) {
        setY.add(record + "." + field);
        written.computeIfAbsent(record, k -> new LinkedHashSet<>()).add(field);
    }

    // ---- the connections ----------------------------------------------------------------------------------------

    /** runs a statement group; then every field it set reaches its connections (by record, in the order first set) */
    private void run(Runnable group) {
        written.clear();
        group.run();
        for (Map.Entry<String, LinkedHashSet<String>> e : written.entrySet()) {
            if (!e.getKey().equals(TRIGGERS)) continue;                          // MRS00I-PASSVALUE only passes values down
            for (String f : e.getValue()) for (String a : CONNECTIONS.getOrDefault(f, List.of())) act(a);
        }
    }

    private void act(String action) {
        int c = action.indexOf(':');
        String verb = c < 0 ? action : action.substring(0, c), target = c < 0 ? "" : action.substring(c + 1);
        switch (verb) {
            case "enable" -> enabled.put(target, true);
            case "disable" -> enabled.put(target, false);
            case "open" -> { if (!opened.contains(target)) opened.add(target); }
            case "click" -> {                                                    // the button's clicked connections
                for (Button b : BUTTONS) {
                    if (!b.widget().equals(target) || b.opens() == null) continue;
                    if (!opened.contains(b.opens())) opened.add(b.opens());
                    clicked.add(b.widget());
                }
            }
            default -> { }                                                       // the busy cursor
        }
    }
}
