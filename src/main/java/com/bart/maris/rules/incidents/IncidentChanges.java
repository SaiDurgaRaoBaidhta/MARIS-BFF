package com.bart.maris.rules.incidents;

import static com.bart.maris.rules.incidents.Fields.chars;
import static com.bart.maris.rules.incidents.Fields.num;

import java.util.List;

/**
 * Change for actions 2 to 6: VHCI01IS-DF (defer, VHCIR: the marks are the priorities A to E), VHCI01IS-DI (delete,
 * VHCIU), VHCI01IS-ERR (error NO GO, VHCIS: the car alone), VHCI01IS-UD (undelete, VHCIT) and VHCI01IS-FC (force close,
 * VHCIP). Each hands VHCI01IW-TEMP-MI, with the status change's revenue date (VHXREVA), to its program.
 *
 * <p>Kept as the old screen did it: delete runs VHCI02IS-UPD-TRK, which calls nothing (TOTAL-INCD is only set for a
 * GO); delete sends a blank narrative; a successful error NO GO leaves STORE-ERR-MSG 1 blank, so its message is empty.
 */
final class IncidentChanges {
    static final List<String> PRIORITIES = List.of("A", "B", "C", "D", "E");
    private static final List<String> PRIORITY_OR_BLANK = List.of("A", "B", "C", "D", "E", " ");

    private final TrackingChangeRules s;

    IncidentChanges(TrackingChangeRules s) {
        this.s = s;
    }

    /** the incidents marked with one of {@code chosen} (every mark one of {@code allowed}) and the closing row; false when none */
    private boolean marked(List<String> allowed, List<String> chosen) {
        s.checkResponses(s.ciCount, allowed);
        if (!Fields.eq(s.carError, "N")) return false;
        s.pickRows(s.ciCount, chosen);
        s.tempIndex = num(s.tempIndex + 1, 3);
        if (s.tempIndex <= 1) return false;
        s.closingRow(s.tempIndex);
        s.statusChangeTime();
        return true;
    }

    /**
     * the program's answer: on success the messages put together and the screen cleared; else Change disabled.
     * {@code firstMessage} null: the "Modify counts" message when the program raised DISP-MOVE-MSG.
     */
    private void finish(String firstMessage, boolean delete) {
        if (!s.changed()) {
            s.changeFailed();
            return;
        }
        s.storeErrMsg[0] = chars(firstMessage != null ? firstMessage : s.tempFlag("dispMoveMsg") ? CarStatusChanges.MODIFY : CarStatusChanges.CHANGED, 75);
        if (s.tempFlag("statusUpd")) {
            s.ciMessage();
            s.showNewStatus();
            s.statusChanged();
        }
        if (delete) {
            s.d02Crit.set("updateFlag", "DI");
            s.updateTracking();
        }
        s.openIncidents();
        s.errorMessages();
        s.clearAfterChange();
    }

    /** VHCI01IS-DF */
    void defer() {
        s.startChange();
        s.dispAreaMsg = TrackingChangeRules.blank(100);
        if (!marked(PRIORITY_OR_BLANK, PRIORITIES)) return;
        s.storeNarrative("DF ", s.narr);
        s.tempMi.set("rowCount", s.tempIndex);
        s.revenueDate();
        s.call("VHCIR", s.tempMi);
        finish(CarStatusChanges.CHANGED, false);
    }

    /** VHCI01IS-DI */
    void delete() {
        s.startChange();
        if (!marked(CarStatusChanges.YES_NO, CarStatusChanges.YES)) return;
        s.storeNarrative("DI ", " ");
        s.tempMi.set("rowCount", s.tempIndex);
        s.revenueDate();
        s.call("VHCIU", s.tempMi);
        finish(null, true);
    }

    /** VHCI01IS-ERR: the car alone (one row: the car, no incident) */
    void errorNoGo() {
        s.startChange();
        s.tempIndex = 1;
        s.closingRow(1);
        s.statusChangeTime();
        s.storeNarrative("ER ", s.narr);
        s.tempMi.set("pmLoc", "");
        s.tempMi.set("carStatus", s.status);
        s.tempMi.set("rowCount", s.tempIndex);
        s.revenueDate();
        s.call("VHCIS", s.tempMi);
        finish(" ", false);
    }

    /** VHCI01IS-UD */
    void undelete() {
        s.startChange();
        if (!marked(CarStatusChanges.YES_NO, CarStatusChanges.YES)) return;
        s.storeNarrative("UD ", s.narr);
        s.tempMi.set("rowCount", s.tempIndex);
        s.revenueDate();
        s.call("VHCIT", s.tempMi);
        finish(null, false);
    }

    /** VHCI01IS-FC */
    void forceClose() {
        s.startChange();
        if (!marked(CarStatusChanges.YES_NO, CarStatusChanges.YES)) return;
        s.storeNarrative("FC ", s.narr);
        s.tempMi.set("rowCount", s.tempIndex);
        s.revenueDate();
        s.call("VHCIP", s.tempMi);
        finish(CarStatusChanges.CHANGED, false);
    }
}
