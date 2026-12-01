package com.bart.maris.rules.config;

import com.bart.maris.rules.Backend;
import com.bart.maris.rules.Egl;
import com.bart.maris.rules.Programs;
import com.bart.maris.rules.Rec;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Truck build (old VHCF35I) and truck inquiry (VHCF37I), which share their statement groups. Translated from
 * VHCF35IS-INITIAL (truck stock numbers, VHCF35C), VHCF35IS-CLEAR, VHCF35IS-TRUCK-SEL (the parts' names),
 * VHCF35IS-VALID-TR / VHCF37IS-VALID-TR (the truck, VHCF35D), VHCF35IS-TRUCK and VHCF35IS-MOVE (its components,
 * VHCF35B), VHCF37IS-OLD-AXLE1/2 (each axle's wheels, bearings and gear boxes, VHCF37F), VHCF35IS-CLICK (highlight a part),
 * VHCF35IS-PRE-VALID, VHCF35IS-SER-OFF (VHCF35H), VHCF35IS-AXLE1/2, VHCF35IS-PRE-AXLE2, VHCF35IS-VAL-AXLE,
 * VHCF35IS-VALIDATE, VHCF35IS-VALID-SER (VHCF35D per new part), VHCF35IS-FND-TRUCK and VHCF35IS-ADD (VHCF35G), wired
 * as VHCF35I's connections wired them: Clear on opening, Update only while enabled (ENABLE-UPDATE / DISABLE-UPDATE),
 * RUN-ADD runs ADD after VALIDATE, RUN-RETRIEVE runs VALID-TR again after SER-OFF. VHCF37I has none of those
 * connections: it only opens, chooses a stock and retrieves.
 *
 * <p>Kept as the screens did it: the "all parts blank" check tests BRAKE-DISC-1 twice and never BRAKE-DISC-2; VHCF35IS-AXLE1
 * and VHCF37IS-OLD-AXLE1 keep VHCF35F_CRIT (and the axle part count) from the call before; a typed serial for a part the
 * truck already had stays "not new", so it is not checked; VHCF35IS-VALID-SER failing to go through counts as valid; both
 * axle 1 and axle 2 missing parts show the axle 1 message.
 */
public final class TruckRules {
    public static final String BUILD = "VHCF35I", INQUIRY = "VHCF37I";
    /** the status and location lists' fixed items (Drop-down_List2, Drop-down_List3) */
    public static final List<String> STATUSES = List.of("REPAIR", "REBUILT", "WHEELSCUT"), LOCATIONS = List.of("CY", "DY", "HY", "RY");
    static final String ON_CAR = "THE TRUCK SERIAL NUMBER YOU ENTERED IS CURRENTLY ON CAR ";
    static final String NO_AXLE_PARTS = "NO COMPONENTS ARE CURRENTLY ASSOCIATED WITH THAT AXLE SERIAL NUMBER";
    private static final List<String> FIRST_TRUCKS = List.of("17-35-88520", "19-35-88603", "20-35-88610");
    private static final List<String> Y_TRUCKS = List.of("17-35-88515", "17-35-88525", "19-35-88618", "20-35-88611");
    private static final List<String> TM_173 = List.of("17-35-88515", "17-35-88520", "17-35-88525");
    private static final int MAX_STEPS = 100_000;

    /** a truck position (VHCF35IW-HOLD-TRCK): serial (12), stock (9), the -NEW mark; colour and click count (VHCF35IW-COLOR / -CLICK) */
    private static final class Part {
        final String parm, equip, label;
        String serial = "", stock = "", isNew = "", color = "";
        long click;

        Part(String parm, String equip, String label) {
            this.parm = parm;
            this.equip = equip;
            this.label = label;
        }
    }

    private final String screen;
    private final Programs programs;
    /** VH01A01_DATA.TERM-ID and VHCF35IW-TERM-ID.TERM-ID: the terminal handed down on sign-on (char 15) */
    private final String terminal;
    private final Rec cCrit = new Rec("VHCF35C_CRIT"), cData = new Rec("VHCF35C_DATA"), cData2 = new Rec("VHCF35C_DATA2");
    private final Rec dCrit = new Rec("VHCF35D_CRIT"), dData = new Rec("VHCF35D_DATA");
    private final Rec bCrit = new Rec("VHCF35B_CRIT"), bData = new Rec("VHCF35B_DATA");
    private final Rec fCrit = new Rec("VHCF35F_CRIT"), fData = new Rec("VHCF35F_DATA");
    private final Rec hCrit = new Rec("VHCF35H_CRIT"), hData = new Rec("VHCF35H_DATA");

    private final Part axle1 = new Part("AXLE1", "AXLE", "AXLE 1"), axle2 = new Part("AXLE2", "AXLE", "AXLE 2"),
            tm1 = new Part("TM1", "TRACTION MOTOR", "TRACTION MOTOR 1"), tm2 = new Part("TM2", "TRACTION MOTOR", "TRACTION MOTOR 2"),
            disc1 = new Part("DISC1", "BRAKE DISC", "BRAKE DISC 1"), disc2 = new Part("DISC2", "BRAKE DISC", "BRAKE DISC 2");
    /** in VHCF35IS-SER-OFF's (and the API's) order */
    private final List<Part> parts = List.of(axle1, axle2, tm1, tm2, disc1, disc2);
    /** VHCF35IW-HOLD-AXLE, by API key (char 12 each) */
    private final Map<String, String> axleParts = new LinkedHashMap<>();
    /** VHCF35IW-HOLD-TRCK: COMMENTS (1000), TRUCK-STAT (9), LOC (4) */
    private String comments = "", truckStat = "", loc = "";
    /** VHCF35IW */
    private String stockDisplay = "", cmpntSerial = "", truckSerial = "", truckStock = "", validTruck = "", validSerials = "", foundCmpnts = "";
    private String foundAxle1 = "", foundAxle2 = "", foundAxle1Posn = "", foundAxle2Posn = "", foundTm1 = "", foundTm2 = "", foundDisc1 = "", foundDisc2 = "";
    private long truckCmpCount, axleCmpCount;
    /** VHCF35IW-PASSVALUE: the parts' names (AXLE-1-NAME ...) */
    private final Map<String, String> names = new LinkedHashMap<>();
    /** VHCF35IW-SAVE.AXLE-2-SAVE */
    private String axle2Save = "";
    /** VHCF35IW-MSG: MSG-1A (60) + MSG-1B (20) */
    private String msg1a = "", msg1b = "";
    /** Push_Button1 (Update), VHCF35I only */
    private boolean updateEnabled = true;

    public TruckRules(Backend backend, String screen, String terminal) {
        this.programs = new Programs(backend);
        this.screen = screen;
        this.terminal = Egl.fit(terminal, 15);
        for (String k : List.of("wheel1", "wheel2", "wheel3", "wheel4", "bBearing1", "bBearing2", "nBearing1", "nBearing2", "gearBox1", "gearBox2")) axleParts.put(k, "");
        for (String k : List.of("AXLE-1-NAME", "AXLE-2-NAME", "TM-1-NAME", "TM-2-NAME", "BD-1-NAME", "BD-2-NAME", "WHEEL-1-NAME", "WHEEL-2-NAME",
                "WHEEL-3-NAME", "WHEEL-4-NAME")) names.put(k, "");
    }

    private boolean build() {
        return screen.equals(BUILD);
    }

    // ---- opening ---------------------------------------------------------------------------------------------------

    /** the window opens: VHCF35IS-INITIAL; VHCF35I then clicks Clear (VHCF35IS-CLEAR) and disables Update */
    public void open() {
        for (Part p : parts) p.color = "WHITE";
        cData.clear();
        cData2.clear();
        programs.call("VHCF35C", cCrit, cData, cData2);
        if (!build()) return;
        // VHCF35IS-CLEAR
        bCrit.clear();
        bData.clear();
        fCrit.clear();
        fData.clear();
        setMsg("");
        clearHoldAxle();
        clearHoldTruck();
        cmpntSerial = "";
        updateEnabled = false;                                           // DISABLE-UPDATE
        for (Part p : parts) p.color = "WHITE";
        updateEnabled = false;                                           // Window opened: Push_Button1 disabled
    }

    public record Stock(String stock, String description) {}

    /** the truck stock numbers VHCF35C listed: STOCK-NO-L and SHORT-STOCK-DESC of the rows that have a stock number */
    public List<Stock> stocks() {
        List<Stock> out = new ArrayList<>();
        for (int i = 1; i <= lastRow(cData, 200); i++) {
            String no = cData.text(row(i, "stockDisplay.stockNoL")).strip();
            if (!no.isEmpty()) out.add(new Stock(no, cData.text(row(i, "stockDisplay.shortStockDesc")).strip()));
        }
        return out;
    }

    /** the stock list item ("12-34-56789 DESC") a stock number stands for, as listed; the text as typed when not listed */
    public String display(String stock) {
        if (stock.isEmpty()) return "";
        for (int i = 1; i <= lastRow(cData, 200); i++) {
            if (cData.text(row(i, "stockDisplay.stockNoL")).strip().equals(stock)) return Egl.rtrim(stockDisplayText(cData, i));
        }
        return stock;
    }

    private static String stockDisplayText(Rec data, int i) {
        return Egl.pad(data.text(row(i, "stockDisplay.stockNoL")), 11) + Egl.pad(data.text(row(i, "stockDisplay.vagenSpace")), 1)
                + Egl.pad(data.text(row(i, "stockDisplay.shortStockDesc")), 20);
    }

    /** the number of a list's rows up to its last row with something in it (the old list ends there) */
    private static int lastRow(Rec data, int occurs) {
        int last = 0;
        for (int i = 1; i <= occurs; i++) {
            Object r = data.get("dataRow[" + i + "]");
            if (r instanceof Map<?, ?> m && !blankRow(m)) last = i;
        }
        return last;
    }

    private static boolean blankRow(Map<?, ?> m) {
        for (Object v : m.values()) {
            if (v instanceof Map<?, ?> g) { if (!blankRow(g)) return false; }
            else if (v instanceof Number n) { if (n.doubleValue() != 0) return false; }
            else if (v != null && !v.toString().strip().isEmpty() && !v.toString().strip().matches("0+")) return false;
        }
        return true;
    }

    /** a stock chosen in the list: VHCF35IW.STOCK-DISPLAY, then (selectionIndex -> Push_Button8) VHCF35IS-TRUCK-SEL */
    public void chooseStock(String display) {
        stockDisplay = Egl.fit(display, 32);
        boolean first = FIRST_TRUCKS.stream().anyMatch(s -> Egl.eq(stockNoL2(), s));
        names.put("AXLE-1-NAME", Egl.fit(first ? "AXLE1" : "AXLE3", 6));
        names.put("AXLE-2-NAME", Egl.fit(first ? "AXLE2" : "AXLE4", 6));
        names.put("TM-1-NAME", Egl.fit(first ? "Traction Motor 1" : "Traction Motor 3", 16));
        names.put("TM-2-NAME", Egl.fit(first ? "Traction Motor 2" : "Traction Motor 4", 16));
        names.put("BD-1-NAME", Egl.fit(first ? "Brake Disc 1" : "Brake Disc 3", 12));
        names.put("BD-2-NAME", Egl.fit(first ? "Brake Disc 2" : "Brake Disc 4", 12));
        for (int w = 1; w <= 4; w++) names.put("WHEEL-" + w + "-NAME", Egl.fit("Wheel " + (first ? w : w + 4), 7));
    }

    /** VHCF35IW.STOCK-NO-L2: the stock item's first 11 characters */
    private String stockNoL2() {
        return Egl.fit(Egl.pad(stockDisplay, 32).substring(0, 11), 11);
    }

    /** the truck serial typed (VHCF35IW.CMPNT-SERIAL-NO) */
    public void typeSerial(String serial) {
        cmpntSerial = Egl.fit(serial, 12);
    }

    // ---- Retrieve ----------------------------------------------------------------------------------------------

    /** Retrieve: VHCF35IS-VALID-TR (VHCF35I) or VHCF37IS-VALID-TR (VHCF37I) */
    public void retrieve() {
        validTruck = "N";
        setMsg("");
        dCrit.clear();
        dData.clear();
        clearHoldAxle();
        clearHoldTruck();
        for (Part p : parts) p.color = "WHITE";
        dCrit.set("stockNo", stockNo(stockNoL2()));
        dCrit.set("cmpntSerialNo", cmpntSerial);
        dCrit.set("axle", "N");
        programs.call("VHCF35D", dCrit, dData);
        if (urcOk()) {
            if (!build() || Egl.blank(dData.text("carNo"))) {
                validTruck = "Y";
                truckSerial = Egl.fit(dData.text("cmpntSerialNo"), 12);
                truckStock = Egl.fit(dCrit.text("stockNo"), 9);
                comments = Egl.fit(dData.text("comments"), 1000);
                truckStat = Egl.fit(dData.text("truckStat"), 9);
                loc = Egl.fit(dData.text("shopLoc"), 4);
            } else {
                msg1a = Egl.fit(ON_CAR, 60);
                msg1b = Egl.fit(dData.text("carNo"), 20);
            }
        } else {
            setMsg(build() ? "THE TRUCK SERIAL NUMBER YOU ENTERED IS CURRENTLY ON CAR OR NOT VALID" : "THE TRUCK SERIAL NUMBER YOU ENTERED IS NOT VALID");
        }
        if (Egl.eq(validTruck, "Y")) {
            truck();
            if (build()) updateEnabled = true;
        } else if (build()) {
            updateEnabled = false;
        }
    }

    /** VHCF14IS-STK-DASH ("S"): "AA-BB-CCCCC" as "AABBCCCCC" */
    static String stockNo(String full) {
        String f = Egl.pad(full, 11);
        return Egl.fit(f.substring(0, 2) + f.substring(3, 5) + f.substring(6, 11), 9);
    }

    /** VHCF35IS-TRUCK: the truck's components (VHCF35B) */
    private void truck() {
        setMsg("");
        foundCmpnts = "N";
        for (Part p : parts) p.isNew = "Y";
        bCrit.clear();
        bData.clear();
        bCrit.set("stockNo", dCrit.text("stockNo"));
        bCrit.set("cmpntSerialNo", dCrit.text("cmpntSerialNo"));
        programs.call("VHCF35B", bCrit, bData);
        if (urcOk()) {
            truckCmpCount = Egl.num(programs.rowCount(), 3);
            if (programs.rowCount() > 1) foundCmpnts = "Y";
        } else {
            setMsg("NO COMPONENTS ARE CURRENTLY ASSOCIATED WITH THAT TRUCK SERIAL NUMBER");
        }
        if (Egl.eq(foundCmpnts, "Y")) move();
        if (Egl.eq(foundAxle1Posn, "Y") && Egl.eq(foundAxle2Posn, "Y") && Egl.eq(foundTm1, "Y") && Egl.eq(foundTm2, "Y")
                && Egl.eq(foundDisc1, "Y") && Egl.eq(foundDisc2, "Y")) msg1a = Egl.fit("THIS TRUCK ALREADY BUILT ", 60);
    }

    /** VHCF35IS-MOVE: the components into their truck positions, then each axle's parts (VHCF37IS-OLD-AXLE1/2) */
    private void move() {
        foundAxle1 = foundAxle2 = foundTm1 = foundTm2 = foundDisc1 = foundDisc2 = foundAxle1Posn = foundAxle2Posn = "N";
        long x = 1;
        int steps = 0;
        while (x <= truckCmpCount) {
            if (++steps > MAX_STEPS) throw new IllegalStateException("the screen logic did not finish (loop)");
            String type = text(bData, x, "cmpntEquipType"), posn = text(bData, x, "posnCd");
            boolean first = Egl.eq(posn, "1") || Egl.eq(posn, "3"), second = Egl.eq(posn, "2") || Egl.eq(posn, "4");
            boolean posnGiven = !Egl.blank(posn);
            if (Egl.eq(type, "AXLE")) {
                if (first) {
                    place(axle1, x);
                    foundAxle1 = "Y";
                    if (posnGiven) foundAxle1Posn = "Y";
                }
                if (second) {
                    place(axle2, x);
                    axle2Save = Egl.fit(text(bData, x, "cmpntSerialNo"), 12);
                    foundAxle2 = "Y";
                    if (posnGiven) foundAxle2Posn = "Y";
                }
            }
            if (Egl.eq(type, "TRACTION MOTOR")) {
                if (first) {
                    place(tm1, x);
                    if (posnGiven) foundTm1 = "Y";
                }
                if (second) {
                    place(tm2, x);
                    if (posnGiven) foundTm2 = "Y";
                }
            }
            if (Egl.eq(type, "BRAKE DISC")) {
                if (first) {
                    place(disc1, x);
                    if (posnGiven) foundDisc1 = "Y";
                }
                if (second) {
                    place(disc2, x);
                    if (posnGiven) foundDisc2 = "Y";
                }
            }
            x = Egl.num(x + 1, 3);
        }
        if (Egl.eq(foundAxle1, "Y")) axleParts(1, true, false);
        if (Egl.eq(foundAxle2, "Y")) axleParts(2, true, false);
    }

    private void place(Part p, long row) {
        p.serial = Egl.fit(text(bData, row, "cmpntSerialNo"), 12);
        p.stock = Egl.fit(text(bData, row, "stockNo"), 9);
        p.isNew = "N";
    }

    /**
     * an axle's wheels, bearings and gear box (VHCF37F): {@code old} VHCF37IS-OLD-AXLE1/2 (the parts as on this truck, by
     * POSN-CD), otherwise VHCF35IS-AXLE1/2 (a new axle, by PREV-POSN-CD) or, with {@code inquiry}, VHCF37IS-AXLE1/2.
     * Axle 2 starts from empty VHCF37F records; axle 1 keeps them from the call before.
     */
    private void axleParts(int axle, boolean old, boolean inquiry) {
        Part p = axle == 1 ? axle1 : axle2;
        if (Egl.blank(p.serial)) return;
        if (axle == 2) {
            fCrit.clear();
            fData.clear();
        }
        setMsg("");
        foundCmpnts = "N";
        fCrit.set("cmpntSerialNo", p.serial);
        if (old) fCrit.set("truckSerialNo", cmpntSerial);
        fCrit.set("axleNewOld", old ? "OLD" : "NEW");
        programs.call("VHCF37F", fCrit, fData);
        if (urcOk()) {
            if (old) {
                axleCmpCount = Egl.num(programs.rowCount(), 3);
            } else {
                checkAxle();
                if (!Egl.eq(fCrit.text("axleOnCar"), "Y") && !Egl.eq(fCrit.text("invalidAxle"), "Y")) axleCmpCount = Egl.num(programs.rowCount(), 3);
            }
        } else {
            setMsg(NO_AXLE_PARTS);
        }
        boolean byPosn = old || inquiry;                                    // VHCF37IS: POSN-CD 1/5 2/6 (3/7 4/8); VHCF35IS: PREV-POSN-CD 1/3 2/4 (5/7 6/8)
        String[] b = axle == 1 ? (byPosn ? new String[] {"1", "5"} : new String[] {"1", "3"}) : (byPosn ? new String[] {"3", "7"} : new String[] {"5", "7"});
        String[] n = axle == 1 ? (byPosn ? new String[] {"2", "6"} : new String[] {"2", "4"}) : (byPosn ? new String[] {"4", "8"} : new String[] {"6", "8"});
        String wheelB = axle == 1 ? "wheel1" : "wheel3", wheelN = axle == 1 ? "wheel2" : "wheel4";
        String bearingB = axle == 1 ? "bBearing1" : "bBearing2", bearingN = axle == 1 ? "nBearing1" : "nBearing2", gear = axle == 1 ? "gearBox1" : "gearBox2";
        long y = 1;
        int steps = 0;
        while (y <= axleCmpCount) {
            if (++steps > MAX_STEPS) throw new IllegalStateException("the screen logic did not finish (loop)");
            String type = text(fData, y, "cmpntEquipType"), code = text(fData, y, byPosn ? "posnCd" : "prevPosnCd"), posn = text(fData, y, "posnCd");
            boolean bSide = Egl.eq(code, b[0]) || Egl.eq(code, b[1]) || Egl.eq(posn, "B");
            boolean nSide = Egl.eq(code, n[0]) || Egl.eq(code, n[1]) || Egl.eq(posn, "N");
            String serial = Egl.fit(text(fData, y, "cmpntSerialNo"), 12);
            if (Egl.eq(type, "WHEEL")) {
                if (bSide) axleParts.put(wheelB, serial);
                if (nSide) axleParts.put(wheelN, serial);
            }
            if (Egl.eq(type, "BEARING")) {
                if (bSide) axleParts.put(bearingB, serial);
                if (nSide) axleParts.put(bearingN, serial);
            }
            if (Egl.eq(type, "GEAR BOX")) axleParts.put(gear, serial);
            y = Egl.num(y + 1, 3);
        }
    }

    /** VHCF35IS-VAL-AXLE */
    private void checkAxle() {
        if (Egl.eq(fCrit.text("axleOnCar"), "Y")) {
            setMsg("AXLE on Car, please use serial off to remove it");
            validSerials = "N";
        }
        if (Egl.eq(fCrit.text("invalidAxle"), "Y")) {
            setMsg("invalid axle serial no");
            validSerials = "N";
        }
    }

    // ---- VHCF35I: changes and Update ---------------------------------------------------------------------------

    /** a part's serial typed into its box (VHCF35IW-HOLD-TRCK) */
    public void typePart(String key, String serial) {
        part(key).serial = Egl.fit(serial, 12);
    }

    /** an N-bearing serial typed into its box (VHCF35IW-HOLD-AXLE.N-BEARING1/2) */
    public void typeAxlePart(String key, String serial) {
        axleParts.put(key, Egl.fit(serial, 12));
    }

    public void typeStatus(String s) {
        truckStat = Egl.fit(s, 9);
    }

    public void typeLocation(String s) {
        loc = Egl.fit(s, 4);
    }

    public void typeComments(String s) {
        comments = Egl.fit(s, 1000);
    }

    /** a part's highlight button: VHCF35IW-PARM.SER-PARM, then VHCF35IS-CLICK */
    public void toggle(String key) {
        Part p = part(key);
        if (Egl.blank(p.serial)) return;
        if (p.click == 1) {
            p.click = 2;
            p.color = "WHITE";
        } else {
            p.click = 1;
            p.color = "YELLOW";
        }
    }

    /** the API keys of the parts, in order */
    public static final List<String> PART_KEYS = List.of("axle1", "axle2", "tractionMotor1", "tractionMotor2", "brakeDisc1", "brakeDisc2");

    private Part part(String key) {
        int i = PART_KEYS.indexOf(key);
        if (i < 0) throw new IllegalArgumentException(key);
        return parts.get(i);
    }

    /** Update (Push_Button1 -> Push_Button7): VHCF35IS-PRE-VALID, then what its triggers run */
    public void update() {
        if (!updateEnabled) return;
        if (parts.stream().anyMatch(p -> Egl.eq(p.color, "YELLOW"))) {
            serialsOff();
            retrieve();                                                     // RUN-RETRIEVE
            return;
        }
        if (Egl.blank(axle1.serial) && Egl.blank(axle2.serial) && Egl.blank(tm1.serial) && Egl.blank(tm2.serial) && Egl.blank(disc1.serial)) {
            setMsg("Please enter serial no. on the parts");
            return;
        }
        axleParts(1, false, false);
        if (!Egl.eq(axle2.serial, axle2Save)) axle2Save = axle2.serial;    // VHCF35IS-PRE-AXLE2
        axleParts(2, false, false);
        if (!Egl.eq(validSerials, "N") && validate()) add();             // RUN-ADD
    }

    /** VHCF35IS-SER-OFF: each highlighted part taken off the truck (VHCF35H) */
    private void serialsOff() {
        hCrit.set("termLastUpd", terminal);
        for (Part p : List.of(axle1, axle2, tm1, tm2, disc1, disc2)) {
            if (!Egl.eq(p.color, "YELLOW")) continue;
            hCrit.set("cmpntSerialNo", p.serial);
            programs.call("VHCF35H", hCrit, hData);
            if (urcOk()) setMsg("THE HIGH LIGHTED SERIAL NUMBER IS SUCCESSFULLY OFF FROM TRUCK");
        }
    }

    /** VHCF35IS-VALIDATE: each new part checked (VHCF35D); true when it set RUN-ADD */
    private boolean validate() {
        validSerials = "Y";
        for (Part p : parts) {
            if (Egl.blank(p.serial) || !Egl.eq(p.isNew, "Y")) continue;
            dData.clear();
            dCrit.clear();
            msg1b = Egl.fit(p.label, 20);
            dCrit.set("cmpntSerialNo", p.serial);
            dCrit.set("cmpntEquipType", p.equip);
            if (p == tm1 || p == tm2) dCrit.set("stockNo", TM_173.stream().anyMatch(s -> Egl.eq(stockNoL2(), s)) ? "173155448" : "183155300");
            validSerial();
            if (Egl.eq(validSerials, "N")) return false;
            p.stock = Egl.fit(dData.text("stockNo"), 9);
            if (p == axle1) axleParts(1, false, false);
            if (p == axle2) axleParts(2, false, false);
        }
        setMsg("");
        return true;
    }

    /** VHCF35IS-VALID-SER: VHCF35D for one part */
    private void validSerial() {
        dCrit.set("axle", "Y");
        programs.call("VHCF35D", dCrit, dData);
        if (!wentThrough()) return;
        if (urcOk()) {
            msg1b = "";
        } else {
            msg1a = Egl.fit("THE SERIAL NUMBER  ENTERED IS NOT VALID FOR THIS COMPONENT: ", 60);
            validSerials = "N";
        }
    }

    /** VHCF35IS-ADD with VHCF35IS-FND-TRUCK: the truck's parts added (VHCF35G) */
    private void add() {
        String prevPos = dData.text("prevTrkPosCd");
        if (Egl.blank(prevPos)) {
            if (Y_TRUCKS.stream().anyMatch(s -> Egl.eq(stockNoL2(), s))) prevPos = "Y";
            else if (FIRST_TRUCKS.stream().anyMatch(s -> Egl.eq(stockNoL2(), s))) prevPos = "X";
            dData.set("prevTrkPosCd", prevPos);
        }
        Rec gCrit = new Rec("VHCF35G_CRIT"), gData = new Rec("VHCF35G_DATA");
        gCrit.set("parentStockNo", truckStock);
        gCrit.set("parentSerialNo", truckSerial);
        gCrit.set("parentPosnCd", "");
        gCrit.set("parentEquipType", "TRUCK");
        gCrit.set("histActionCd", "ADD");
        int y = 0;
        for (Part p : parts) {
            if (Egl.blank(p.serial)) continue;
            y++;
            gData.set(gRow(y, "stockNo"), p.stock);
            gData.set(gRow(y, "cmpntSerialNo"), p.serial);
            gData.set(gRow(y, "cmpntEquipType"), p.equip);
            boolean firstSide = p == axle1 || p == tm1 || p == disc1;
            if (Egl.eq(prevPos, "X")) gData.set(gRow(y, "posnCd"), firstSide ? "1" : "2");
            else if (Egl.eq(prevPos, "Y")) gData.set(gRow(y, "posnCd"), firstSide ? "3" : "4");
        }
        gData.set("comments", comments);
        gData.set("truckStat", truckStat);
        gCrit.set("shopLoc", Egl.fit(loc, 3));
        gCrit.set("itemCount", y);
        setMsg("");
        gCrit.set("termLastUpd", terminal);
        programs.call("VHCF35G", gCrit, gData);
        if (urcOk()) {
            setMsg("ALL COMPONENTS WERE ADDED CORRECTLY");
            updateEnabled = false;
        } else {
            setMsg("THERE WAS A PROBLEM ADDING COMPONENTS TO SERIAL HIST OR SERIAL NUMBER TABLES");
        }
    }

    private static String gRow(int i, String field) {
        return "dataRow[" + i + "]." + field;
    }

    // ---- helpers -----------------------------------------------------------------------------------------------

    private void clearHoldAxle() {
        axleParts.replaceAll((k, v) -> "");
    }

    private void clearHoldTruck() {
        for (Part p : parts) {
            p.serial = "";
            p.stock = "";
            p.isNew = "";
        }
        comments = truckStat = loc = "";
    }

    private void setMsg(String m) {
        String all = Egl.pad(m, 80);
        msg1a = Egl.fit(all.substring(0, 60), 60);
        msg1b = Egl.fit(all.substring(60, 80), 20);
    }

    private boolean urcOk() {
        long u = programs.urc();
        return u == 0 || u == 4;
    }

    /** XXA0IS-CHECK_EXT */
    private boolean wentThrough() {
        return Egl.eq(programs.errorCode, Programs.OK) || Egl.blank(programs.errorCode);
    }

    private static String row(int i, String field) {
        return "dataRow[" + i + "]." + field;
    }

    private static String text(Rec data, long i, String field) {
        return i >= 1 && i <= 100 ? data.text("dataRow[" + i + "]." + field) : "";
    }

    // ---- what the window shows ---------------------------------------------------------------------------------

    public record Component(String key, String name, String serial, boolean highlighted) {}

    public record AxlePart(String key, String name, String serial) {}

    private static final String[] NAME_FIELDS = {"AXLE-1-NAME", "AXLE-2-NAME", "TM-1-NAME", "TM-2-NAME", "BD-1-NAME", "BD-2-NAME"};

    public List<Component> components() {
        List<Component> out = new ArrayList<>();
        for (int i = 0; i < parts.size(); i++) {
            Part p = parts.get(i);
            out.add(new Component(PART_KEYS.get(i), names.get(NAME_FIELDS[i]).strip(), p.serial.strip(), Egl.eq(p.color, "YELLOW")));
        }
        return out;
    }

    public List<AxlePart> axleParts() {
        List<AxlePart> out = new ArrayList<>();
        int w = 0;
        for (Map.Entry<String, String> e : axleParts.entrySet()) {
            String name = e.getKey().startsWith("wheel") ? names.get("WHEEL-" + (++w) + "-NAME").strip() : "";
            out.add(new AxlePart(e.getKey(), name, e.getValue().strip()));
        }
        return out;
    }

    public String message() {
        return Egl.rtrim(Egl.pad(msg1a, 60) + Egl.pad(msg1b, 20)).strip();
    }

    public String car() {
        return dData.text("carNo").strip();
    }

    public String dateRebuilt() {
        return dData.text("dateBuyRebuilt").strip();
    }

    public String status() {
        return truckStat.strip();
    }

    public String location() {
        return loc.strip();
    }

    public String comments() {
        return comments.strip();
    }

    public boolean updatable() {
        return build() && updateEnabled;
    }
}
