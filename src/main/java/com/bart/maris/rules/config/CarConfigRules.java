package com.bart.maris.rules.config;

import com.bart.maris.rules.Backend;
import com.bart.maris.rules.config.CarLayout.Field;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A car's configuration (old screen VHCF01I) as the user worked it: the window opens for the user's group, a car is typed
 * and an action chosen, List shows the car's trucks and parts, values are typed, parts highlighted, and Update writes
 * them. The statement groups are hand-written in {@link CarListGroups} (open, Clear, an action chosen, List),
 * {@link CarClickGroups} (a serial button clicked, a truck serial typed), {@link CarCommonGroups}, {@link CarAxleCheckGroups}, {@link CarPartCheckGroups}
 * (a part's checks), {@link CarAddGroups} (Update: a car without trucks, SERIAL OFF), {@link CarOnGroups} (SERIAL ON)
 * and {@link CarGeometryGroups} (GEOMETRY DATA); {@link CarScreen} keeps the screen's records and how its groups were
 * wired together.
 */
public final class CarConfigRules extends CarGeometryGroups {
    /** the action list (Drop-down_List1), the truck choice (Radio_Button_Set1) and the shop locations (Drop-down_List3) */
    public static final List<String> ACTIONS = List.of(NO_ACTION, "LIST DATA", SERIAL_OFF, SERIAL_ON, GEOMETRY),
            TRUCKS = List.of("Truck X", "Truck Y"), LOCATIONS = List.of("CY", "DY", "HY", "RY");

    /** the screen opened for a user group (the old menus passed the group and terminal id down) */
    public CarConfigRules(Backend backend, Clock clock, String userGroup, String terminal) {
        super(backend, clock);
        signOn(userGroup, terminal);
        opened();
    }

    /** VHCF01IW-01.ACTION-IDX (the action list's selected index, 1-based) */
    public int actionIndex() {
        return n(IW_01.at("ACTION-IDX")).intValue();
    }

    /** the action list shows an item: its selectedItem binding writes it into ACTION-DATA */
    public void showAction(String action) {
        IW_01.set("ACTION-DATA", action);
    }

    /** an action chosen from the list (index 1-based): ACTION-DATA and ACTION-IDX, then VHCF01IS-INIT3 */
    public void chooseAction(String action, int index) {
        IW_01.set("ACTION-DATA", action);
        IW_01.set("ACTION-IDX", index);
        fire("Drop-down_List1", "selectedItem");
    }

    /** the car typed (Text1: VHCF01IW-01 and VHCF01IW-PASSVALUE CAR-NO) */
    public void typeCar(String car) {
        IW_01.set("CAR-NO", car);
        IW_PASSVALUE.set("CAR-NO", car);
    }

    /** truck Y chosen (Radio_Button_Set1 item 2: VHCF01IW-01.OPTION-XY) */
    public void chooseTruckY() {
        IW_01.set("OPTION-XY", 2);
    }

    /** the List button */
    public void pressList() {
        fire("Push_Button1", "clicked");
    }

    /** the Update button (does nothing while disabled) */
    public void pressUpdate() {
        fire("Push_Button321", "clicked");
    }

    /** a value typed into the box of a VHCF01IW field (each box feeds one field) */
    public void typeWorking(String field, String value) {
        IW.set(field, value);
    }

    /** the truck X (true) or Y serial box left: VHCF01IS-TRUCK */
    public void leaveTruckSerial(boolean x) {
        fire(x ? "Text211" : "Text21", "losingFocus");
    }

    /** the employee typed (Text34: VHCF01IW.EMPL-NO) */
    public void typeEmployee(String employee) {
        IW.set("EMPL-NO", employee);
    }

    /** the shop location chosen (VHCF01IW.LOC and LOC-IDX) */
    public void location(String loc, int index) {
        IW.set("LOC", loc);
        IW.set("LOC-IDX", index);
    }

    /** a serial button clicked (TruckSerX, AxleSer1, discSer31, TmSer1 ...); a disabled one does nothing */
    public void clickSerial(String button) {
        fire(button, "clicked");
    }

    // ---- what the screen shows ------------------------------------------------------------------------------------

    /** every VHCF01IW field (not the arrays or fillers), by old name, trimmed */
    public Map<String, String> working() {
        Map<String, String> out = new LinkedHashMap<>();
        for (String f : leaves(IW)) out.put(f, IW.text(f).strip());
        return out;
    }

    /** the parts highlighted: VHCF01IW-COLOR fields that are not blank */
    public Map<String, String> highlighted() {
        Map<String, String> out = new LinkedHashMap<>();
        for (String f : leaves(IW_COLOR)) {
            String c = IW_COLOR.text(f).strip();
            if (!c.isEmpty()) out.put(f, c);
        }
        return out;
    }

    public String finalMessage() {
        return IW_MSG.text("FINAL-MESSAGE").strip();
    }

    public String homeYard() {
        return A_DATA.text("HOME-YRD").strip();
    }

    public boolean updatable() {
        return enabled("Push_Button321");
    }

    private static List<String> leaves(CarMem m) {
        List<String> out = new ArrayList<>();
        leaves(m.layout.fields, false, out);
        return out;
    }

    private static void leaves(List<Field> fields, boolean inArray, List<String> out) {
        for (Field f : fields) {
            if (f.filler()) continue;
            boolean array = inArray || f.occurs() > 1;
            if (f.children().isEmpty()) { if (!array) out.add(f.name()); }
            else leaves(f.children(), array, out);
        }
    }
}
