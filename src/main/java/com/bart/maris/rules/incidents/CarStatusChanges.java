package com.bart.maris.rules.incidents;

import static com.bart.maris.rules.incidents.Fields.chars;
import static com.bart.maris.rules.incidents.Fields.num;
import static com.bart.maris.rules.incidents.Fields.raw;
import static com.bart.maris.rules.incidents.Fields.readZoned;

import java.util.List;

/**
 * Change for action 1, the car's status: VHCI01IS-GO-STATU2 (GO, VHCIY), VHCI01IS-PM-STATU2 (PM, VHCIZ),
 * VHCI01IS-US-STATUS (USABLE, VHCIW, with the revenue date of VHCI02IS-REV-TIME) and VHCI01IS-NO-STATU2 (NO GO, VHCIQ).
 * Each takes the incidents marked Y / YES (every mark must be Y, YES, N, NO or blank), adds a closing row with the car,
 * the status change's date and time and the narrative, and hands VHCI01IW-TEMP-MI to its program.
 *
 * <p>Kept as the old screen did it: only GO sets TOTAL-INCD, so only GO updates the incidents' tracking (VHCI02D); PM
 * and NO GO reset the pseudo consist again when the status changed, and do not say whether open incidents remain;
 * nothing at all happens when no incident is marked.
 */
final class CarStatusChanges {
    static final List<String> YES_NO = List.of("YES", "Y", "NO", "N", " ");
    static final List<String> YES = List.of("Y", "YES");
    static final String CHANGED = "Incidents changed, !", MODIFY = "Modify counts as needed for DVS Report. Incidents changed, !";

    private final TrackingChangeRules s;

    CarStatusChanges(TrackingChangeRules s) {
        this.s = s;
    }

    /** the marked incidents into VHCI01IW-TEMP-MI and its closing row; false when none is marked or a mark is wrong */
    private boolean marked(boolean go) {
        s.checkResponses(s.carStatusCount, YES_NO);
        if (!Fields.eq(s.carError, "N")) return false;
        s.pickRows(s.carStatusCount, YES);
        if (go) s.totalIncd = Fields.smallint(s.tempIndex);
        s.tempIndex = num(s.tempIndex + 1, 3);
        if (s.tempIndex <= 1) return false;
        s.closingRow(s.tempIndex);
        s.statusChangeTime();
        return true;
    }

    /** VHCI01IS-GO-STATU2 */
    void go() {
        s.startChange();
        if (!marked(true)) return;
        s.storeNarrative("GO ", s.narr);
        s.tempMi.set("rowCount", s.tempIndex);
        s.incidentDate();
        s.tempMi.set("yrdTrkgYrd", chars(s.yrdTrkYrd, 3));
        s.yCrit.set("pmTeam", s.pmTeam);
        s.call("VHCIY", s.tempMi, s.yCrit);
        if (!s.changed()) {
            s.changeFailed();
            return;
        }
        s.storeErrMsg[0] = chars(s.tempFlag("dispMoveMsg") ? MODIFY : CHANGED, 75);
        if (s.tempFlag("statusUpd")) {
            s.ciMessage();
            s.showNewStatus();
            s.statusChanged();
            s.d02Crit.set("updateFlag", "GO");
            s.updateTracking();
            if (s.tempFlag("intoShopUpd")) s.intoShop();
        }
        s.openIncidents();
        s.errorMessages();
        s.clearAfterChange();
    }

    /** VHCI01IS-PM-STATU2 */
    void pm() {
        s.startChange();
        if (!marked(false)) return;
        s.storeNarrative("PM ", s.narr);
        s.tempMi.set("pmLoc", s.pmLoc);
        s.zCrit.set("pmTeam", s.pmTeam);
        s.tempMi.set("rowCount", s.tempIndex);
        s.incidentDate();
        s.call("VHCIZ", s.tempMi, s.zCrit);
        if (!s.changed()) {
            s.changeFailed();
            return;
        }
        s.storeErrMsg[0] = chars(CHANGED, 75);
        if (s.tempFlag("statusUpd")) {
            s.pseudo();
            s.ciMessage();
            s.showNewStatus();
            s.storeErrMsg[1] = chars("Status changed to !", 75);
            s.statusChanged();
            if (s.tempFlag("intoShopUpd")) s.intoShop();
        }
        s.errorMessages();
        s.clearAfterChange();
    }

    /** VHCI01IS-US-STATUS */
    void usable() {
        s.startChange();
        s.dispAreaMsg = TrackingChangeRules.blank(100);
        if (!marked(false)) return;
        s.storeNarrative("US ", s.narr);
        s.tempMi.set("rowCount", s.tempIndex);
        s.xrevaCrit.set("systemDate", raw(s.tempMi, "dateStatChg", 10));
        s.xrevaCrit.set("systemTime", raw(s.tempMi, "timeStatChg", 8));
        revenueTime();
        s.revenueDateIntoChange();
        s.tempMi.set("yrdTrkgYrd", chars(s.yrdTrkYrd, 3));
        s.call("VHCIW", s.tempMi);
        if (!s.changed()) {
            s.changeFailed();
            return;
        }
        s.storeErrMsg[0] = chars(CHANGED, 75);
        if (s.tempFlag("statusUpd")) {
            s.ciMessage();
            s.showNewStatus();
            s.statusChanged();
            if (s.tempFlag("intoShopUpd")) s.intoShop();
        }
        s.openIncidents();
        s.errorMessages();
        s.clearAfterChange();
    }

    /**
     * VHCI02IS-REV-TIME: the revenue date (VHINCD's, as MM-DD-YYYY) before 03:00, otherwise today, into
     * VHXREVA_DATA.REVENUE-DATE (through VHXREVC_DATA)
     */
    private void revenueTime() {
        s.call("VHINCD", s.incdData);
        String dbRevenueDate = raw(s.incdData, "revenueDate", 10);
        String systemTime = chars(s.timeNow(), 8), systemDate = chars(s.today(), 10);
        long minutes = num(readZoned(systemTime.substring(0, 2)) * 60 + readZoned(systemTime.substring(3, 5)), 5);
        String revenueDate = minutes < 180 ? Dates.mdy(dbRevenueDate) : systemDate;
        s.xrevaData.set("revenueDate", revenueDate);                                   // the group's characters
    }

    /** VHCI01IS-NO-STATU2 */
    void noGo() {
        s.startChange();
        if (!marked(false)) return;
        s.storeNarrative("NO ", s.narr);
        s.tempMi.set("rowCount", s.tempIndex);
        s.incidentDate();
        s.tempMi.set("yrdTrkgYrd", chars(s.yrdTrkYrd, 3));
        s.qCrit.set("pmTeam", s.pmTeam);
        s.call("VHCIQ", s.tempMi, s.qCrit);
        if (!s.changed()) {
            s.changeFailed();
            return;
        }
        s.storeErrMsg[0] = chars(CHANGED, 75);
        if (s.tempFlag("statusUpd")) {
            s.pseudo();
            s.ciMessage();
            s.showNewStatus();
            s.statusChanged();
            if (s.tempFlag("intoShopUpd")) s.intoShop();
        }
        s.errorMessages();
        s.clearAfterChange();
    }
}
