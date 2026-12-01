package com.bart.maris.rules.yardtracking;

import com.bart.maris.rules.Backend;
import com.bart.maris.rules.Egl;
import com.bart.maris.rules.Programs;
import com.bart.maris.rules.Rec;

/**
 * Force clear a train to a location (old VHYT54I), translated from VHYT54-FORCE: the train must be 100..999 and in
 * service (VHYT54A), the location must be one trains can be cleared to (VHYT54B), then the force-clear message is
 * written (VHYT54C, transaction 3F) for the background job to act on.
 */
public final class ForceClearRules {
    private final Programs programs;
    /** VH01A01_DATA: the signed-on user group (char 8) and terminal (char 15) */
    private final String userGroup, terminal;

    public ForceClearRules(Backend backend, String userGroup, String terminal) {
        this.programs = new Programs(backend);
        this.userGroup = Egl.fit(userGroup, 8);
        this.terminal = Egl.fit(terminal, 15);
    }

    /** VHYT54-FORCE for the train and location as typed; answers VHYT54A_MESSAGE.MESG1 (char 94) */
    public String force(String train, String location) {
        String conNo = Egl.fit(train, 3);                       // VHYT54I-PASSVALUE.CON-NO, char(3)
        String yrd = Egl.fit(location, 3);                      // VHYT54I-PASSVALUE.YRD, char(3)
        if (Egl.compare(conNo, "100") < 0 || Egl.compare(conNo, "999") > 0) return trainError(conNo, " is not a valid train number.");

        Rec aCrit = new Rec("VHYT54A_CRIT").set("conNo", conNo), aData = new Rec("VHYT54A_DATA");
        programs.call("VHYT54A", aCrit, aData);
        if (!programs.done()) return trainError(conNo, " is not in service.");

        Rec bCrit = new Rec("VHYT54B_CRIT").set("yrd", yrd), bData = new Rec("VHYT54B_DATA");
        programs.call("VHYT54B", bCrit, bData);
        if (!programs.done()) return locationError(yrd);

        Rec c = new Rec("VHYT54C_DATA");
        c.set("conCurrYrd", yrd);
        c.set("conNo", conNo);
        c.set("msgProcessedCd", "N");
        c.set("msgTranCd", "3F");
        c.set("msgLength", 126);
        c.set("dashNo", aData.num("dataRow[1].dashNo"));          // VHYT54A_DATA.DASH-NO: the first row
        c.set("dateInsrvRev", aData.text("dataRow[1].dateInsrvRev"));
        c.set("userGrpMsgCmplt", userGroup);
        c.set("termLastUpd", terminal);
        programs.call("VHYT54C", c);
        if (!programs.done()) return locationError(yrd);
        // VHYT54I-ERR-MSG.PRO-MSG: PRO-MSG-1 (23), PRO-CON-NO (3), PRO-MSG-2 (20), PRO-YRD (4)
        return mesg1(Egl.pad("Process started. Train ", 23) + Egl.pad(conNo, 3) + Egl.pad(" will be cleared to ", 20) + Egl.pad(yrd, 4));
    }

    /** VHYT54I-ERR-MSG.ERROR-CON: ERR1-MSG (6), ERR-CON-NO (3), ERR1-MSG-2 (28) */
    private static String trainError(String conNo, String why) {
        return mesg1(Egl.pad("Train ", 6) + Egl.pad(conNo, 3) + Egl.pad(why, 28));
    }

    /** VHYT54I-ERR-MSG.ERROR-YRD: ERR2-MSG (18), ERR-YRD (4), ERR2-MSG-2 (64) */
    private static String locationError(String yrd) {
        return mesg1(Egl.pad("Clear-To-Location  ", 18) + Egl.pad(yrd, 4) + Egl.pad(" is not a valid location to clear trains.", 64));
    }

    /** the text as VHYT54A_MESSAGE.MESG1 (char 94) shows it */
    private static String mesg1(String s) {
        return Egl.fit(s, 94);
    }
}
