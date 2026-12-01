package com.bart.maris.rules.incidents;

import static com.bart.maris.rules.incidents.Fields.chars;
import static com.bart.maris.rules.incidents.Fields.eq;
import static com.bart.maris.rules.incidents.Fields.num;
import static com.bart.maris.rules.incidents.Fields.raw;

/**
 * The lists of VHCI02I's actions, each raised by VHCI01IS-LIST: VHCI02IS-ACT-STAT (1, car status), VHCI01IS-ACT-DF (2),
 * -ACT-DI (3), -ACT-ERR (4), -ACT-UD (5), -ACT-FC (6) and -ACT-MOVE (7). Each first looks the car up (VHCI01B): a car in a
 * consist, a dummy car and car 0095 of type T are refused; then lists the car's incidents (VHCI01D with the action's
 * status, or VHCI01A for a move) and copies the rows into VHCI01IW-STORE-MI. The defer, delete, undelete and force
 * close lists also reset the car's pseudo consist (VHCI02IS-PSEUDO). ACT-ERR lists nothing: it only checks the car is
 * NO GO.
 */
final class IncidentLists {
    private final TrackingChangeRules s;

    IncidentLists(TrackingChangeRules s) {
        this.s = s;
    }

    /** the list of action 1..7 */
    void run(int action) {
        switch (action) {
            case 1 -> carStatus();
            case 2 -> incidents("DF", false, true, false);
            case 3 -> incidents("DI", true, true, false);
            case 4 -> errorNoGo();
            case 5 -> incidents("UD", true, true, false);
            case 6 -> incidents("FC", true, false, true);
            case 7 -> move();
            default -> { }
        }
    }

    private String vehStat() {
        return raw(s.bData, "dispVehStat.vehStat", 6);
    }

    /**
     * the car looked up (VHCI01B) and refused when in a consist, a dummy car, or car 0095 of type T (but for a move);
     * {@code otherwise} runs the action's own checks for any other car. With {@code disableOnError} a refused car also
     * disables Change (the groups that end the lookup that way).
     */
    private void checkCar(Runnable otherwise, boolean disableOnError) {
        s.bData.set("carNo", s.carNo);
        s.call("VHCI01B", s.bData);
        if (s.programs.done()) {
            s.scrDispVehStat = raw(s.bData, "dispVehStat.vehStat", 6) + raw(s.bData, "dispVehStat.vehStatFiller", 3)
                    + raw(s.bData, "dispVehStat.vehStatDesc", 30);                    // DISP-VEH-STAT moved whole
            s.conNo = raw(s.bData, "conNo", 3);
            String type1 = raw(s.bData, "carType.carType1", 1);
            if (eq(raw(s.bData, "whereIsCar", 3), "CON")) {
                s.errorMsg = "Y";
                s.disableChange = "Y";
                s.message("Car In Use.");
            } else if (eq(type1, "D")) {
                s.errorMsg = "Y";
                s.disableChange = "Y";
                s.message("Not valid for Dummy cars.");
            } else if (eq(s.carNo, "0095") && eq(type1, "T") && s.actionOpt != 7) {
                s.message("Invalid Action for Car.");
                s.errorMsg = "Y";
                s.disableChange = "Y";
            } else if (otherwise != null) {
                otherwise.run();
            }
            if (disableOnError && eq(s.errorMsg, "Y")) s.disableChange = "Y";
        } else if (s.programs.urc() == 100) {
            s.errorMsg = "Y";
            s.disableChange = "Y";
            s.message("Car not found in the database.");
        } else {
            s.errorMsg = "Y";
            s.messageFromControl();
        }
    }

    /** VHCI02IS-ACT-STAT: the car's status must allow the status chosen; then its incidents (VHCI01D with that status) */
    private void carStatus() {
        s.errorMsg = "N";
        s.tempMi.clear();
        s.dData.clear();
        s.carStatusCount = 0;
        s.message(" ");
        s.dispErrMsg = TrackingChangeRules.blank(64);
        checkCar(this::statusAllowed, true);
        if (!eq(s.errorMsg, "N")) return;
        if (s.actionOpt == 1 && eq(s.status, "GO")) s.dCrit.set("carStatus", "GO");
        else if (s.actionOpt == 1 && eq(s.status, "PM")) s.dCrit.set("carStatus", "PM");
        else if (s.actionOpt == 1 && eq(s.status, "USABLE")) s.dCrit.set("carStatus", "USABLE");
        else if (s.actionOpt == 1 && eq(s.status, "NO GO")) s.dCrit.set("carStatus", "NO GO");
        s.colHeading = chars("Change - Yes/No", 30);
        s.dCrit.set("carNo", s.carNo);
        s.call("VHCI01D", s.dCrit, s.dData);
        if (s.programs.done()) {
            s.carStatusCount = num(s.programs.rowCount(), 3);
            s.enableChange = "Y";
        } else if (s.programs.urc() == 100) {
            s.dData.clear();
            s.message("No Incidents on file for this vehicle.");
        } else {
            s.messageFromControl();
        }
        s.storeRows(s.dData, TrackingChangeRules.D_ROWS);
    }

    /** ACT-STAT's checks of the car's status (VEH-STAT) against the one chosen */
    private void statusAllowed() {
        String vs = vehStat();
        if (eq(vs, "ERROR") && (eq(s.status, "GO") || eq(s.status, "NO GO"))) {
            s.errorMsg = "Y";
            s.dispErrMsg = chars("Invalid Action - Error NO GO", 64);
        } else if (eq(vs, "NO GO") && eq(s.status, "NO GO")) {
            s.errorMsg = "Y";
            s.dispErrMsg = chars("Invalid Action for car", 64);
        } else if (eq(vs, "GO") && eq(s.status, "GO")) {
            s.errorMsg = "Y";
            s.dispErrMsg = chars("Invalid Action for Car", 64);
        } else if (eq(s.status, "USABLE") && (eq(vs, "GO") || eq(vs, "USABLE"))) {
            s.errorMsg = "Y";
            s.dispErrMsg = chars("Invalid Action for car", 64);
        } else if (eq(s.status, "PM")) {
            if (s.bData.num("worstCaseRank") < 80) {
                if (eq(raw(s.bData, "trainIncdInd", 1), "N")) {
                    if (eq(s.status, "PM") && Fields.eqNumber(raw(s.bData, "currSchdPmNo", 2), 0)) {
                        s.errorMsg = "Y";
                        s.dispErrMsg = chars("Not Scheduled", 64);
                    }
                } else {
                    s.errorMsg = "Y";
                    s.dispErrMsg = chars("Invalid Action - train incd", 64);
                }
            } else {
                s.errorMsg = "Y";
                s.dispErrMsg = chars("Invalid Action for Car", 64);
            }
        }
        s.finalErrorMessage = chars(s.dispErrMsg, 150);                              // DISP-ERR-MSG moved whole
    }

    /**
     * VHCI01IS-ACT-DF / -DI / -UD / -FC: the car's incidents with that status (VHCI01D), and its pseudo consist reset.
     * DF keeps the column heading VHCI01IS-CAR-STAT set; FC does not disable Change again after a refused car.
     */
    private void incidents(String carStatus, boolean heading, boolean disableOnError, boolean fc) {
        s.errorMsg = "N";
        s.tempMi.clear();
        s.dData.clear();
        s.ciCount = 0;
        s.message(" ");
        s.dispErrMsg = TrackingChangeRules.blank(64);
        checkCar(null, disableOnError && !fc);
        if (!eq(s.errorMsg, "N")) return;
        s.dCrit.set("carStatus", carStatus);
        if (heading) s.colHeading = chars("Change - Yes/No", 30);
        s.dCrit.set("carNo", s.carNo);
        s.call("VHCI01D", s.dCrit, s.dData);
        if (s.programs.done()) {
            s.ciCount = num(s.programs.rowCount(), 3);
            s.enableChange = "Y";
            s.pseudo();
        } else if (s.programs.urc() == 100) {
            s.dData.clear();
            s.message("No Incidents on file for this vehicle.");
        } else {
            s.messageFromControl();
        }
        s.storeRows(s.dData, TrackingChangeRules.D_ROWS);
    }

    /** VHCI01IS-ACT-ERR: an error NO GO is allowed only for a car that is NO GO (not GO, USABLE or ERROR); nothing listed */
    private void errorNoGo() {
        s.errorMsg = "N";
        s.tempMi.clear();
        s.dData.clear();
        s.ciCount = 0;
        s.moveIncdsCount = 0;
        s.carStatusCount = 0;
        s.message(" ");
        s.dispErrMsg = TrackingChangeRules.blank(64);
        checkCar(() -> {
            String vs = vehStat();
            if (eq(vs, "GO") || eq(vs, "USABLE")) {
                s.errorMsg = "Y";
                s.dispErrMsg = chars("Car not No Go", 64);
            } else if (eq(vs, "ERROR")) {
                s.dispErrMsg = chars("Invalid Action for Car", 64);
                s.errorMsg = "Y";
            }
            if (eq(s.errorMsg, "Y")) {
                s.finalErrorMessage = chars(s.dispErrMsg, 150);
                s.disableChange = "Y";
            } else {
                s.enableChange = "Y";
            }
        }, false);
    }

    /** VHCI01IS-ACT-MOVE: the car's incidents that can move (VHCI01A) */
    private void move() {
        s.errorMsg = "N";
        s.tempMi.clear();
        s.aData.clear();
        s.message(" ");
        s.dispErrMsg = TrackingChangeRules.blank(64);
        s.moveIncdsCount = 0;
        checkCar(null, false);
        if (!eq(s.errorMsg, "N") || s.actionOpt != 7) return;
        s.colHeading = chars("Move to Car No", 30);
        s.aCrit.set("carNo", s.carNo);
        s.call("VHCI01A", s.aCrit, s.aData);
        if (s.programs.done()) {
            s.moveIncdsCount = num(s.programs.rowCount(), 3);
            s.enableChange = "Y";
        } else if (s.programs.urc() == 100) {
            s.aData.clear();
            if (eq(vehStat(), "USABLE")) s.message("No Unsent Incidents on file for this vehicle.");
            else s.message("No Incidents on file for this vehicle.");
        } else {
            s.messageFromControl();
        }
        s.storeRows(s.aData, TrackingChangeRules.A_ROWS);
    }
}
