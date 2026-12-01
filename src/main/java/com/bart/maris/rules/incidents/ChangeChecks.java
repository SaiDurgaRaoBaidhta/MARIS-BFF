package com.bart.maris.rules.incidents;

import static com.bart.maris.rules.incidents.Fields.chars;
import static com.bart.maris.rules.incidents.Fields.eq;
import static com.bart.maris.rules.incidents.Fields.num;
import static com.bart.maris.rules.incidents.Fields.raw;
import static com.bart.maris.rules.incidents.Fields.readZoned;

import java.util.List;

/**
 * What Change checks before it changes anything: VHCI02IS-VALIDAT2 (the PM team, VHCI02IS-PMTEAM / VHCI02I-PM-TEAM /
 * VHCI02I-PM-TEAMX), VHCI02IS-VALIDAT3 (date through AFCXVLD-VALIDATE, time, PM location, narrative; the message from
 * VHCI01IS-BLD-MSG), then the action's change: {@link CarStatusChanges}, {@link IncidentChanges} or {@link IncidentMove}.
 *
 * <p>Kept as the old screen did it: the date's year, month and day are compared as NUM parts read from whatever was
 * typed, then the whole date as text against VHCI02G's date (MM-DD-YYYY, so a later month of an earlier year counts as
 * future); JULIAN-DATE-DIFF is a NUM(7), so a date after today by the julian count reads as a positive difference; and
 * the julian dates are CCYYDDD numbers subtracted as such, so any date of an earlier year is "more than 1 year ago"
 * (2026001 - 2025365 = 636).
 */
final class ChangeChecks {
    private static final List<String> DIGITS = List.of("0", "1", "2", "3", "4", "5", "6", "7", "8", "9");
    private static final List<String> TEAMS = List.of("A", "B", "C", "D", "E", "F", "S", "G", "N");
    private static final List<String> PM_LOCATIONS = List.of("CY", "DY", "HY", "RY");

    private final TrackingChangeRules s;
    private final CarStatusChanges carStatus;
    private final IncidentChanges incidents;
    private final IncidentMove move;

    ChangeChecks(TrackingChangeRules s) {
        this.s = s;
        this.carStatus = new CarStatusChanges(s);
        this.incidents = new IncidentChanges(s);
        this.move = new IncidentMove(s);
    }

    /** VHCI02IS-VALIDAT2 */
    void validate() {
        pmTeam();
        if (eq(s.pmTeamErr, "Y")) s.message("Invalid PM TEAM");
        else validate3();
    }

    /**
     * VHCI02IS-PMTEAM: a GO for an incident whose number starts with "H" (the selected row's, VHCI02I-PASSVALUE) needs a
     * PM team letter; otherwise the team may be left blank
     */
    private void pmTeam() {
        String incident = s.dRow(s.selectionIndex, "incdNo", 8);
        s.pmTeamErr = "N";
        String first = incident.isEmpty() ? "" : incident.substring(0, 1);
        if (eq(first, "H") && eq(s.status, "GO")) {
            teamLetter();                                                                // VHCI02I-PM-TEAM
        } else if (!eq(s.pmTeam, " ")) {
            teamLetter();                                                                // VHCI02I-PM-TEAMX
        }
    }

    private void teamLetter() {
        if (any(s.pmTeam, DIGITS)) {
            s.errorInd = "Y";
            s.pmTeamErr = "Y";
        } else if (!any(s.pmTeam, TEAMS)) {
            s.errorInd = "Y";
            s.pmTeamErr = "Y";
        }
    }

    private static boolean any(String v, List<String> values) {
        for (String x : values) if (eq(v, x)) return true;
        return false;
    }

    private enum DateCheck { NONE, NO_ERROR, SQL_ERROR, INCORRECT_DATE }

    /** VHCI02IS-VALIDAT3 */
    private void validate3() {
        s.eCrit.set("sendResetMsg", "N");
        s.message(" ");
        for (int i = 0; i < 5; i++) s.storeErrMsg[i] = TrackingChangeRules.blank(75);
        s.dispErrMsg = TrackingChangeRules.blank(64);
        s.invalidDate = s.invalidTime = s.invalidNarr = s.invalidDateFuture = s.invalidTimeFuture = s.invalidDateOld = s.invalidPmloc = "N";
        s.errorInd = "N";
        if (eq(s.dateStatChg, " ")) {
            s.errorInd = "Y";
            s.invalidDate = "Y";
        } else {
            s.afcCrit.set("formDate", s.dateStatChg);
            DateCheck d = validateDate();
            if (d == DateCheck.INCORRECT_DATE) {
                s.errorInd = "Y";
                s.invalidDate = "Y";
            } else if (d == DateCheck.SQL_ERROR) {
                s.errorInd = "Y";
                s.messageFromControl();
            } else if (d == DateCheck.NO_ERROR) {
                s.systemDate = chars(s.today(), 10);
                long year = part(s.dateStatChg, 6, 10), mon = part(s.dateStatChg, 0, 2), day = part(s.dateStatChg, 3, 5);
                long sysYear = part(s.systemDate, 6, 10), sysMon = part(s.systemDate, 0, 2), sysDay = part(s.systemDate, 3, 5);
                if (year > sysYear || (year == sysYear && mon > sysMon) || (year == sysYear && mon == sysMon && day > sysDay)) {
                    s.errorInd = "Y";
                    s.invalidDateFuture = "Y";
                } else if (Fields.rtrim(s.dateStatChg).compareTo(Fields.rtrim(raw(s.g02Crit, "currentDate", 10))) > 0) {
                    s.errorInd = "Y";
                    s.invalidDateFuture = "Y";
                } else {
                    s.julianDate1 = num(s.julianToday(), 7);
                    s.julianDate2 = num(Dates.greg2jul(s.dateStatChg, s.monthTableLoaded), 7);
                    s.julianDateDiff = num(s.julianDate1 - s.julianDate2, 7);
                    if (s.julianDateDiff > 365) {
                        s.errorInd = "Y";
                        s.invalidDateOld = "Y";
                    }
                }
            }
        }
        if (eq(s.errorInd, "N")) checkTime();
        if (eq(s.errorInd, "N") && eq(s.status, "PM")) {
            if (eq(s.pmLoc, " ")) {
                s.errorInd = "Y";
                s.invalidPmloc = "Y";
            } else if (!any(s.pmLoc, PM_LOCATIONS)) {
                s.errorInd = "Y";
                s.invalidPmloc = "Y";
            } else if (eq(s.narr, " ") && s.actionOpt == 1) {
                s.errorInd = "Y";
                s.invalidNarr = "Y";
            }
        }
        if (eq(s.errorInd, "Y")) {
            buildMessage();
            return;
        }
        if (s.actionOpt == 1) {
            if (eq(s.status, "GO")) {
                config();
                if (!eq(raw(s.fCrit, "validSw", 1), "N")) carStatus.go();
                else configIncomplete();
            } else if (eq(s.status, "PM")) {
                carStatus.pm();
            } else if (eq(s.status, "USABLE")) {
                config();
                if (!eq(raw(s.fCrit, "validSw", 1), "N")) carStatus.usable();
                else configIncomplete();
            } else if (eq(s.status, "NO GO")) {
                carStatus.noGo();
            }
        } else if (s.actionOpt == 2) {
            incidents.defer();
        } else if (s.actionOpt == 3) {
            incidents.delete();
        } else if (s.actionOpt == 4) {
            incidents.errorNoGo();
        } else if (s.actionOpt == 5) {
            incidents.undelete();
        } else if (s.actionOpt == 6) {
            incidents.forceClose();
        } else if (s.actionOpt == 7) {
            move.move();
        }
    }

    /** a NUM part of a date or time read from its characters */
    private static long part(String text, int from, int to) {
        return readZoned(text.substring(from, to));
    }

    /**
     * AFCXVLD-VALIDATE: the date (as YYYY-MM-DD, XXDATES-CONVERT) checked by AFCXVLD; its DATE-ERROR and OTHER-SQL-ERROR
     * answer: "Y"/"N" an incorrect date, "N"/"Y" a database error, anything else no error
     */
    private DateCheck validateDate() {
        s.afcCrit.set("dateError", "N");
        s.afcCrit.set("otherSqlError", "N");
        String formDate = raw(s.afcCrit, "formDate", 10);
        if (eq(formDate, " ")) return DateCheck.NONE;
        s.afcCrit.set("formDate", Dates.ymd(formDate));
        s.call("AFCXVLD", s.afcCrit);
        String dateError = raw(s.afcCrit, "dateError", 1), sqlError = raw(s.afcCrit, "otherSqlError", 1);
        if (eq(dateError, "Y") && eq(sqlError, "N")) return DateCheck.INCORRECT_DATE;
        if (eq(dateError, "N") && eq(sqlError, "Y")) return DateCheck.SQL_ERROR;
        return DateCheck.NO_ERROR;
    }

    /** the time typed (HHMM): numeric, a real time (00:00 and past 24:00 refused), and not later today than now */
    private void checkTime() {
        String t = s.dispTimeStatChg;
        if (eq(t, " ") || !Fields.numeric(t)) {
            s.errorInd = "Y";
            s.invalidTime = "Y";
            return;
        }
        long hr = part(t, 0, 2), min = part(t, 2, 4);
        if (hr > 24 || (hr == 24 && min > 0) || (hr == 0 && min == 0) || min > 59) {
            s.errorInd = "Y";
            s.invalidTime = "Y";
        } else if (eq(s.dateStatChg, s.systemDate)) {
            s.systemTime = chars(s.timeNow(), 8);
            long sysHr = part(s.systemTime, 0, 2), sysMin = part(s.systemTime, 3, 5);
            if (hr > sysHr || (hr == sysHr && min > sysMin)) {
                s.errorInd = "Y";
                s.invalidTimeFuture = "Y";
            }
        }
    }

    /** VHCI01IS-BLD-MSG: the first check that failed, as the message */
    private void buildMessage() {
        if (eq(s.invalidDate, "Y")) s.message("Invalid Date");
        else if (eq(s.invalidDateFuture, "Y")) s.message("Future Date not allowed.");
        else if (eq(s.invalidDateOld, "Y")) s.message("Date more than 1 year ago.");
        else if (eq(s.invalidTime, "Y")) s.message("Invalid Time.");
        else if (eq(s.invalidTimeFuture, "Y")) s.message("Future Time not allowed.");
        else if (eq(s.invalidPmloc, "Y")) s.message("Invalid Location.");
        else if (eq(s.invalidNarr, "Y")) s.message("Narrative required.");
    }

    /** VHCI01IS-CONFIG: whether the car's configuration is complete (VHCI01F) */
    private void config() {
        s.fCrit.set("carNo", s.carNo);
        s.call("VHCI01F", s.fCrit, s.fData);
    }

    /** a GO / USABLE refused for an incomplete configuration: ERROR-CONF-MSG, the missing component type in CONF-MSG-2 */
    private void configIncomplete() {
        s.errorConfMsg = chars("GO/Usable action not allowed.  Car configuration is incomplete - missing ", 74) + raw(s.fData, "configCmpntType", 20);
        s.finalErrorMessage = chars(s.errorConfMsg, 150);
    }
}
