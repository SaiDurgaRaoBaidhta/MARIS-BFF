package com.bart.maris.rules.yardtracking;

import com.bart.maris.rules.Backend;
import com.bart.maris.rules.Egl;
import com.bart.maris.rules.Programs;
import com.bart.maris.rules.Rec;
import java.util.ArrayList;
import java.util.List;

/**
 * Pseudo correction (old VHYT52I): the in-service trains of a dispatch location (VHYT52A) and the request to retrieve a
 * train's cars into the pseudo track (VHYT52B, message 3R). Translated from VHYT52A_INIT, VHYT52A_LIST,
 * VHYT52-MOVE-CARS, VHYT52A-CARS, VHYT52IS-CLEAR, VHYT52-CLEAR, VHYT52IS-SEL-ITEM, VHYT52A-RETRIEVE and VHYT52A_NOGO.
 *
 * <p>One instance is one opened screen. Like the old screen, a train is one row of VHYT52A-CONSIST (up to 100), built
 * from VHYT52A's car rows: consist "CON-DASH" (CON-NO-D, 6 characters) and up to 10 cars with their orientation marks.
 */
public final class PseudoCorrectionRules {
    public static final String NO_TRAINS = " No Inservice trains present for your location";
    public static final String TRAIN_INCIDENT = "Invalid Selection. Train has Train Incident.";
    public static final String NO_CARS = "Cannot Retrieve Cars For Train With 'NO CARS'. Please Make Another Selection";
    public static final String NO_GO = " Invalid selction. Train has 'NO GO' cars. Please call Central. Cars:";
    public static final String STARTED = "Process started  Cars will be placed in your pseudo track";
    public static final String ALREADY = "Retrieve request already present for train";
    public static final String UPDATE_FAILED = " Update Failed - Please Refresh";
    public static final String SELECT_ONE = "Please select one row from container to identify train whose cars are to be returned";
    /** the orientation marks for which the car's left orientation code is shown (else the right one) */
    private static final List<String> LEFT_MARKS = List.of("<", "(", "O", "{", "v", "b", "l", "m");
    private static final int TRAINS = 100, DATA_ROWS = 484, CARS = 10, MAX_STEPS = 1_000_000;

    private final Programs programs;
    private final Rec aCrit = new Rec("VHYT52A_CRIT"), aData = new Rec("VHYT52A_DATA");

    /** one row of VHYT52A-CONSIST */
    private static final class Row {
        String conNoD = "", dateInsrvRev = "", dateInsrv = "", conStat = "", timeInsrv = "", noCarsInd = "";
        final String[] cars = new String[CARS];

        Row() {
            java.util.Arrays.fill(cars, "");
        }
    }

    private Row[] consist = blankConsist();
    // VHYT52A-PASSVALUE
    private String yrd = "", yrdL = "", userGrp = "", whichGui = "", conNoOld = "", selectTimes = "", errcar = "";
    private long cnt, cnt1, cnt2, lastRow;
    private final String[] lftOrient = new String[CARS], carNum = new String[CARS], rhtOrient = new String[CARS];
    // VHYT52A-TRIGGER
    private String firstSw = "", enableRetrieve = "", disableRetrieve = "", enableYrd = "", disableYrd = "", clearSw = "";
    // VHYT52A-SELECTION_Level77Items
    private long selectionIdx, selectionIdxOld;
    /** VHYT52A_MESSAGE.MESG1, char(105) */
    private String mesg1 = "";

    public PseudoCorrectionRules(Backend backend) {
        this.programs = new Programs(backend);
        clearPassCars();
    }

    public record Train(String consist, List<String> cars, String status, String noCars) {}

    /** what the opening screen passes: its yard, the screen it came from (VH001I lets the location be chosen) and the user group */
    public void passed(String yard, String fromScreen, String group) {
        yrd = Egl.fit(yard, 4);
        whichGui = Egl.fit(fromScreen, 8);
        userGrp = Egl.fit(group, 8);
    }

    /** VHYT52A_INIT, then (when it turned ENABLE-YRD on) VHYT52-CLEAR, which the screen ran on that field's change */
    public void init() {
        if (!Egl.eq(whichGui, "VH001I")) {                                     // VHYT52IS-CLEAR
            consist = blankConsist();
            mesg1 = "";
            selectTimes = "N";
        }
        mesg1 = "";
        firstSw = "Y";
        disableRetrieve = "Y";
        errcar = "N";
        aCrit.set("yrdTrkgYrd", yrd);
        programs.call("VHYT52A", aCrit, aData);
        if (programs.done()) {
            moveCars();
        } else {
            mesg1 = NO_TRAINS;
        }
        if (Egl.eq(whichGui, "VH001I")) {
            enableYrd = "Y";
            consist = blankConsist();                                         // VHYT52-CLEAR (on ENABLE-YRD)
        } else {
            disableYrd = "Y";
        }
    }

    /** VHYT52A_LIST for a chosen dispatch location */
    public void list(String location) {
        yrdL = Egl.fit(location, 4);
        mesg1 = "";
        firstSw = "Y";
        disableRetrieve = "Y";
        errcar = "N";
        aCrit.set("yrdTrkgYrd", yrdL);
        programs.call("VHYT52A", aCrit, aData);
        if (programs.done()) {
            moveCars();
        } else {
            mesg1 = NO_TRAINS;
            clearSw = "Y";
            consist = blankConsist();
            yrd = yrdL = userGrp = whichGui = conNoOld = selectTimes = errcar = "";   // set VHYT52A-PASSVALUE empty
            cnt = cnt1 = cnt2 = lastRow = 0;
            clearPassCars();
            aData.clear();
        }
    }

    /** VHYT52-MOVE-CARS: VHYT52A's car rows into one row per train */
    private void moveCars() {
        consist = blankConsist();
        cnt = 1;
        cnt1 = 1;
        conNoOld = "";
        lastRow = 1;
        int steps = 0;
        while (cnt <= programs.rowCount()) {
            if (++steps > MAX_STEPS) throw new IllegalStateException("the screen logic did not finish (loop)");
            String c = dataConsist(cnt);
            if (!Egl.eq(c, conNoOld)) {
                if (Egl.eq(firstSw, "Y")) {
                    lastRow = 1;
                } else {
                    lastRow = Egl.num(lastRow + 1, 3);
                }
                firstSw = "N";
                cnt1 = 1;
                conNoOld = Egl.fit(c, 6);
                // CONSIST-NUMB: CON-NUM (3), HYPHEN (1), DASH-NO (char 3, the NUM's digits); CON-NO-D keeps its first 6
                String numb = Egl.pad(dataText(cnt, "consist.conNo"), 3) + Egl.pad(dataText(cnt, "consist.conHyphen"), 1)
                        + Egl.pad(dataInRange(cnt) ? Egl.zoned(aData.num(dataPath(cnt, "consist.dashNo")), 2) : "", 3);
                Row r = row(lastRow);
                if (r != null) r.conNoD = Egl.fit(numb, 6);
                setPassCar(cnt1, dataText(cnt, "carNo"));
                orient();
                cars();
                if (r != null) {
                    r.dateInsrvRev = Egl.fit(dataText(cnt, "dateInsrvRev"), 10);
                    r.dateInsrv = Egl.fit(dataText(cnt, "dateInsrv"), 10);
                    r.conStat = Egl.fit(dataText(cnt, "conStat"), 3);
                    r.timeInsrv = Egl.fit(dataText(cnt, "timeInsrv"), 8);
                    r.noCarsInd = Egl.fit(dataText(cnt, "noCarsInd"), 1);
                }
            } else {
                cnt1 = Egl.num(cnt1 + 1, 2);
                setPassCar(cnt1, dataText(cnt, "carNo"));
                orient();
                cars();
            }
            cnt = Egl.num(cnt + 1, 2);
        }
    }

    /** the car's orientation mark decides which orientation code goes with it */
    private void orient() {
        if (cnt1 < 1 || cnt1 > CARS) return;
        int i = (int) cnt1 - 1;
        String mark = dataText(cnt, "vagenOrientation");
        if (LEFT_MARKS.stream().anyMatch(m -> Egl.eq(mark, m))) {
            lftOrient[i] = Egl.fit(dataText(cnt, "lftOrientationCd"), 1);
            rhtOrient[i] = "";
        } else {
            rhtOrient[i] = Egl.fit(dataText(cnt, "rgtOrientationCd"), 1);
            lftOrient[i] = "";
        }
    }

    /** VHYT52A-CARS: CAR-NUMBER[CNT1] (left mark, car, right mark) into CAR-01..CAR-10 of the train's row */
    private void cars() {
        Row r = row(lastRow);
        if (r == null || cnt1 < 1 || cnt1 > CARS) return;
        int i = (int) cnt1 - 1;
        r.cars[i] = Egl.fit(Egl.pad(lftOrient[i], 1) + Egl.pad(carNum[i], 4) + Egl.pad(rhtOrient[i], 1), 6);
    }

    private void setPassCar(long idx, String car) {
        if (idx >= 1 && idx <= CARS) carNum[(int) idx - 1] = Egl.fit(car, 4);
    }

    private void clearPassCars() {
        java.util.Arrays.fill(lftOrient, "");
        java.util.Arrays.fill(carNum, "");
        java.util.Arrays.fill(rhtOrient, "");
    }

    /** VHYT52A_DATA.CONSIST[i] as text: CON-NO (3), CON-HYPHEN (1), DASH-NO (NUM 2, as digits) */
    private String dataConsist(long i) {
        if (!dataInRange(i)) return "";
        return Egl.pad(dataText(i, "consist.conNo"), 3) + Egl.pad(dataText(i, "consist.conHyphen"), 1) + Egl.zoned(aData.num(dataPath(i, "consist.dashNo")), 2);
    }

    private static boolean dataInRange(long i) {
        return i >= 1 && i <= DATA_ROWS;
    }

    private static String dataPath(long i, String field) {
        return "dataRow[" + i + "]." + field;
    }

    private String dataText(long i, String field) {
        return dataInRange(i) ? aData.text(dataPath(i, field)) : "";
    }

    private Row row(long i) {
        return i >= 1 && i <= TRAINS ? consist[(int) i - 1] : null;
    }

    private static Row[] blankConsist() {
        Row[] rows = new Row[TRAINS];
        for (int i = 0; i < TRAINS; i++) rows[i] = new Row();
        return rows;
    }

    /** the trains as the screen's table shows them (rows without a consist left out) */
    public List<Train> trains() {
        List<Train> out = new ArrayList<>();
        for (Row r : consist) {
            String c = r.conNoD.strip();
            if (c.isEmpty()) continue;
            List<String> cars = new ArrayList<>();
            for (String car : r.cars) if (!car.isBlank()) cars.add(car.strip());
            out.add(new Train(c, cars, r.conStat.strip(), r.noCarsInd.strip()));
        }
        return out;
    }

    /** VHYT52A_MESSAGE.MESG1 */
    public String message() {
        return mesg1;
    }

    /** ENABLE-YRD: the dispatch location can be chosen (opened from VH001I) */
    public boolean locationChoosable() {
        return !Egl.blank(enableYrd);
    }

    /** VHYT52IS-SEL-ITEM: a click on the train's row (1-based) */
    public void select(int row) {
        selectionIdx = Egl.num(row, 3);
        if (!Egl.eq(errcar, "Y")) {
            if (Egl.eq(selectTimes, "Y") && selectionIdx == selectionIdxOld) {
                mesg1 = SELECT_ONE;
                disableRetrieve = "Y";
                selectTimes = "N";
            } else if (selectionIdx > 0) {
                enableRetrieve = "Y";
                selectTimes = "Y";
                mesg1 = "";
                selectionIdxOld = selectionIdx;
            } else {
                disableRetrieve = "Y";
                selectTimes = "N";
            }
        }
        if (Egl.eq(errcar, "Y")) {
            enableRetrieve = "Y";
            selectTimes = "Y";
            selectionIdxOld = selectionIdx;
            errcar = "N";
        }
    }

    /** VHYT52A-RETRIEVE for the selected row */
    public void retrieve() {
        if (Egl.eq(errcar, "N")) mesg1 = "";
        Row r = row(selectionIdx);
        Row sel = r == null ? new Row() : r;
        if (Egl.eq(sel.conStat, "CON")) {
            mesg1 = TRAIN_INCIDENT;
        } else if (Egl.eq(sel.conStat, "CAR")) {
            mesg1 = Egl.fit(noGo(), 105);
        } else if (Egl.eq(sel.noCarsInd, "Y")) {
            mesg1 = NO_CARS;
        } else {
            // VHYT52A-SELECTION.CONSIST = CON-NO-D: CON-NO is its first 3 characters, DASH-NO (NUM 2) its 5th and 6th
            String chosen = Egl.pad(sel.conNoD, 6);
            String selConNo = Egl.fit(chosen.substring(0, 3), 3);
            long selDash = Egl.readZoned(chosen.substring(4, 6));
            boolean chooseYard = Egl.eq(enableYrd, "Y");
            String yard = Egl.fit(chooseYard ? yrdL : yrd, 3);
            Rec data = new Rec("VHYT52B_DATA");
            data.set("retrieveReqstCd", "RQST");
            data.set("conNo", selConNo);
            data.set("dashNo", Egl.smallint(selDash));
            data.set("dateInsrvRev", sel.dateInsrvRev);
            data.set("dateInsrv", sel.dateInsrv);
            data.set("timeInsrv", sel.timeInsrv);
            data.set("currConNo", "");
            data.set("userGrpReqst", userGrp);
            Rec msg = new Rec("VHYT52B_MSGRCV");
            msg.set("dataRow.msgProcessedCd", "N");
            msg.set("dataRow.msgTranCd", "3R");
            msg.set("dataRow.msgLength", 126);
            msg.set("dataRow.conNo", selConNo);
            msg.set("dataRow.dashNo", Egl.smallint(selDash));
            msg.set("dataRow.dateInsrvRev", sel.dateInsrvRev);
            msg.set("dataRow.conCurrYrd", yard);
            data.set("yrdReqst", yard);
            Rec crit = new Rec("VHYT52B_CRIT"), reqst = new Rec("VHYT52BR_DATA");
            programs.call("VHYT52B", reqst, crit, msg, data);
            if (programs.done()) {
                mesg1 = Egl.eq(crit.text("yesRequest"), "Y") ? Egl.fit(Egl.pad(ALREADY, 43) + Egl.pad(selConNo, 3), 105) : STARTED;
            } else {
                mesg1 = UPDATE_FAILED;
                return;
            }
        }
        disableRetrieve = "Y";
        selectionIdx = 0;
        selectTimes = "N";
    }

    /** VHYT52A_NOGO: VHYT52A_MESSAGE.MESG5, the NO GO cars of the first six car rows (one per train) */
    private String noGo() {
        String[] msgCar = new String[6], comma = new String[6];
        java.util.Arrays.fill(msgCar, "");
        java.util.Arrays.fill(comma, "");
        cnt = 1;
        cnt1 = 1;
        cnt2 = 6;
        firstSw = "Y";
        conNoOld = "";
        selectTimes = "N";
        int steps = 0;
        while (cnt <= cnt2) {
            if (++steps > MAX_STEPS) throw new IllegalStateException("the screen logic did not finish (loop)");
            String c = dataConsist(cnt);
            if (!Egl.eq(c, conNoOld)) {
                if (Egl.eq(firstSw, "Y")) cnt1 = 1;
                firstSw = "N";
                conNoOld = Egl.fit(c, 6);
                if (Egl.eq(dataText(cnt, "vehStat"), "NO GO")) {
                    if (cnt1 >= 1 && cnt1 <= 6) {
                        msgCar[(int) cnt1 - 1] = Egl.fit(dataText(cnt, "carNo"), 4);
                        comma[(int) cnt1 - 1] = ",";
                    }
                    cnt1 = Egl.num(cnt1 + 1, 2);
                    errcar = "Y";
                } else {
                    cnt = Egl.num(cnt + 1, 2);
                }
            } else {
                cnt = Egl.num(cnt + 1, 2);
            }
        }
        StringBuilder mesg5 = new StringBuilder(Egl.pad(NO_GO, 69));
        for (int i = 0; i < 6; i++) mesg5.append(Egl.pad(msgCar[i], 4)).append(Egl.pad(comma[i], 1));
        return mesg5.toString();
    }
}
