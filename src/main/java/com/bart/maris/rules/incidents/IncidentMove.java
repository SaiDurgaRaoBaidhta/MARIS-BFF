package com.bart.maris.rules.incidents;

import static com.bart.maris.rules.incidents.Fields.chars;
import static com.bart.maris.rules.incidents.Fields.eq;
import static com.bart.maris.rules.incidents.Fields.num;
import static com.bart.maris.rules.incidents.Fields.raw;

import java.util.List;

/**
 * Change for action 7, VHCI01IS-MOVE: each listed incident whose CHANGE (the car to move it to) differs from the list's
 * (VHCI01IW-STORE-MI) moves. Every target car is looked up (VHCI01B): not the car itself, not in a consist, and of
 * type A, B, C, D, E, K, L or M. From car 0095 every incident, otherwise every revenue (REV) incident, must stay in the
 * same consist (VHCI01C, CAR-ROW-COUNT 1; target 0099 is not checked). Then VHCIX moves them.
 *
 * <p>Kept as the old screen did it: an incident is found in the list by its number, so a blank row past the program's
 * rows matches a blank list row; the target of a consist check is read back from VHCI01C_CRIT for the message.
 */
final class IncidentMove {
    private static final List<String> MOVABLE_TYPES = List.of("A", "B", "C", "D", "E", "K", "L", "M");

    private final TrackingChangeRules s;

    IncidentMove(TrackingChangeRules s) {
        this.s = s;
    }

    private String storeIncdNo(long i) {
        return i >= 1 && i <= TrackingChangeRules.STORE_ROWS ? s.storeIncdNo[(int) i - 1] : "";
    }

    private String storeChange(long i) {
        return i >= 1 && i <= TrackingChangeRules.STORE_ROWS ? s.storeChange[(int) i - 1] : "";
    }

    /** VHCI01IS-MOVE */
    void move() {
        s.startChange();
        s.sameCarNo = "N";
        s.storeIncdsCount = s.moveIncdsCount;
        s.errorMessage = TrackingChangeRules.blank(56);
        long steps = 0;
        while (s.storeIndex <= s.storeIncdsCount) {
            s.loopIndex = 1;
            while (s.loopIndex <= s.moveIncdsCount) {
                steps = TrackingChangeRules.step(steps);
                if (eq(s.aRow(s.loopIndex, "incdNo", 8), storeIncdNo(s.storeIndex))) {
                    if (!eq(s.aRow(s.loopIndex, "change", 4), storeChange(s.storeIndex))) {
                        s.tempIndex = num(s.tempIndex + 1, 3);
                        s.copyRow(s.tempIndex, s.aData, s.loopIndex, TrackingChangeRules.A_ROWS, true);
                    }
                    s.loopIndex = s.moveIncdsCount;
                }
                s.loopIndex = num(s.loopIndex + 1, 3);
            }
            s.storeIndex = num(s.storeIndex + 1, 3);
        }
        s.loopIndex = 1;
        while (s.loopIndex <= s.tempIndex) {
            steps = TrackingChangeRules.step(steps);
            if (eq(s.carNo, s.tempChange(s.loopIndex))) {
                s.sameCarNo = "Y";
                s.message("Illogical Move");
                s.loopIndex = s.tempIndex;
            }
            s.loopIndex = num(s.loopIndex + 1, 3);
        }
        if (!eq(s.sameCarNo, "N")) return;
        s.carError = "N";
        s.loopIndex = 1;
        while (s.loopIndex <= s.tempIndex) {
            steps = TrackingChangeRules.step(steps);
            targetCar();
            s.loopIndex = num(s.loopIndex + 1, 3);
        }
        if (eq(s.carError, "N") && eq(s.carNo, "0095")) {
            s.loopIndex = 1;
            while (s.loopIndex <= s.tempIndex) {
                steps = TrackingChangeRules.step(steps);
                s.cCrit.set("carRowCount", 0);
                s.cCrit.set("incdNo", s.tempIncdNo(s.loopIndex));
                s.cCrit.set("carNo", s.tempChange(s.loopIndex));
                sameConsist();
                s.loopIndex = num(s.loopIndex + 1, 3);
            }
        } else if (eq(s.carError, "N")) {
            s.loopIndex = 1;
            while (s.loopIndex <= s.tempIndex) {
                steps = TrackingChangeRules.step(steps);
                s.cCrit.set("carRowCount", 0);
                if (eq(s.tempIncdType(s.loopIndex), "REV")) {
                    s.cCrit.set("incdNo", s.tempIncdNo(s.loopIndex));
                    s.cCrit.set("carNo", s.tempChange(s.loopIndex));
                    sameConsist();
                }
                s.loopIndex = num(s.loopIndex + 1, 3);
            }
        }
        if (!eq(s.carError, "N")) return;
        s.tempIndex = num(s.tempIndex + 1, 3);
        s.closingRow(s.tempIndex);
        s.statusChangeTime();
        s.tempMi.set("rowCount", s.tempIndex);
        s.incidentDate();
        s.tempMi.set("userGrp", s.userGrp);
        s.tempMi.set("termLastUpd", s.termLastUpd);
        s.call("VHCIX", s.tempMi);
        if (!s.changed()) {
            s.changeFailed();
            return;
        }
        s.storeErrMsg[0] = chars(CarStatusChanges.CHANGED, 75);
        if (s.tempFlag("statusUpd")) {
            s.ciMessage();
            s.showNewStatus();
            s.statusChanged();
        }
        s.errorMessages();
        s.clearAfterChange();
    }

    /** the target car of the moving incident LOOP-INDEX looked up (VHCI01B): free, and of a type an incident can move to */
    private void targetCar() {
        s.bData.set("carNo", s.tempChange(s.loopIndex));
        s.call("VHCI01B", s.bData);
        if (s.programs.done()) {
            if (eq(raw(s.bData, "whereIsCar", 3), "CON")) {
                s.carError = "Y";
                s.loopIndex = s.tempIndex;
                s.dispErrMsg = Fields.part(s.dispErrMsg, 0, 25, "Invalid - Car ");
                s.dispErrMsg = Fields.part(s.dispErrMsg, 25, 8, raw(s.bData, "carNo", 4));
                s.dispErrMsg = Fields.part(s.dispErrMsg, 33, 31, " In Use");
                s.finalErrorMessage = chars(s.dispErrMsg, 150);
            } else if (!TrackingChangeRules.any(raw(s.bData, "carType.carType1", 1), MOVABLE_TYPES)) {
                wrongCar("Invalid car type for Car No ", " with Incd No. ");
            }
        } else if (s.programs.urc() == 100) {
            wrongCar("Invalid Car no ", " for Incd No. ");
        } else {
            s.loopIndex = s.tempIndex;
            s.carError = "Y";
            s.messageFromControl();
        }
    }

    /** ERROR-MESSAGE: the text, the target car, the second text and the incident; the loop ends */
    private void wrongCar(String text, String incidentText) {
        s.errorMessage = Fields.part(s.errorMessage, 0, 28, text);
        s.errorMessage = Fields.part(s.errorMessage, 28, 4, s.tempChange(s.loopIndex));
        s.errorMessage = Fields.part(s.errorMessage, 32, 16, incidentText);
        s.errorMessage = Fields.part(s.errorMessage, 48, 8, s.tempIncdNo(s.loopIndex));
        s.finalErrorMessage = chars(s.errorMessage, 150);
        s.carError = "Y";
        s.invalidChange = "Y";
        s.loopIndex = s.tempIndex;
    }

    /** VHCI01C: the target car must be in the incident's consist (CAR-ROW-COUNT 1); target 0099 is not checked */
    private void sameConsist() {
        if (eq(raw(s.cCrit, "carNo", 4), "0099")) return;
        s.call("VHCI01C", s.cCrit);
        if (!s.programs.done() || s.cCrit.num("carRowCount") == 1) return;
        s.dispErrMsg = Fields.part(s.dispErrMsg, 0, 25, "Car no");
        s.dispErrMsg = Fields.part(s.dispErrMsg, 25, 8, raw(s.cCrit, "carNo", 4));
        s.dispErrMsg = Fields.part(s.dispErrMsg, 33, 31, " Invalid - Not same consist");
        s.finalErrorMessage = chars(s.dispErrMsg, 150);
        s.carError = "Y";
        s.loopIndex = s.tempIndex;
    }
}
