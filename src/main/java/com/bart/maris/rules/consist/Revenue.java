package com.bart.maris.rules.consist;

import com.bart.maris.rules.Egl;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Two statement groups the consist screens each had their own identical copy of: the revenue date the screen opens
 * with (VHTS01IS-REV-TIME, VHSC01IS-REV-TIME), and a car's orientation mark turned round when its consist is reversed
 * (VHTS01IS-REV-TRN4, VHSC01IS-REV-TRN5).
 */
final class Revenue {
    private Revenue() {}

    /** REV-TIME: the revenue date (VHMT016's before 03:00, else today) into VHXREVC_DATA and VHXREVA_DATA */
    static void revTime(Calls calls, Clock clock, Mem mt016, Mem revc, Mem reva, Mem dates) {
        calls.call("VHMT016", mt016);
        revc.at("DB-REVENUE-DATE").set(mt016.at("REVENUE-DATE"));
        revc.set("END-TIME-DAY", "24.00.00");
        revc.set("TIME-REV-START", "03.00.00");
        revc.set("TIME-REV-END", "02.59.59");
        LocalDateTime now = LocalDateTime.now(clock);
        revc.set("SYSTEM-TIME", Egl.formattedTime(now));
        revc.set("SYSTEM-DATE", Egl.formattedDate(now));
        revc.set("SYS-MINUTES", revc.num("SYSTEM-TIME-HR-NUM").multiply(BigDecimal.valueOf(60)).add(revc.num("SYSTEM-TIME-MIN-NUM")));
        if (Mem.compare(revc.at("SYS-MINUTES"), 180) < 0) {
            dates.at("DATE-YYYY-MM-DD").set(revc.at("DB-REVENUE-DATE"));
            dates.set("VAGen_FUNCTION", "MDY");
            Dates.convert(dates);
            revc.at("REVENUE-DATE").set(dates.at("DATE-MM-DD-YYYY"));
        } else {
            revc.at("REVENUE-DATE").set(revc.at("SYSTEM-DATE"));
        }
        reva.at("REVENUE-DATE").set(revc.at("REVENUE-DATE"));
    }

    /**
     * the car's orientation mark (the PASSVALUE record's CAR-ORIENT) turned round by its type (VHTS2A2_DATA.CAR-TYPE):
     * the mark facing right becomes the left one, anything else the right one; RIGHT- / LEFT-ORIENTATION get the new mark
     * on its side (both blank when the type has no marks or the car none)
     */
    static void turn(Mem pass, Mem a2Data) {
        pass.set("RIGHT-ORIENTATION", " ");
        pass.set("LEFT-ORIENTATION", " ");
        String[][] marks = {{"C1", ")", "("}, {"C2", ")", "("}, {"A2", ">", "<"}, {"B2", "o", "O"}, {"D1", "V", "v"}, {"E1", "}", "{"},
                {"L1", "L", "l"}, {"M1", "M", "m"}, {"K1", "B", "b"}, {"K2", "B", "b"}};
        for (String[] m : marks) {
            if (!Mem.eq(a2Data.at("CAR-TYPE"), m[0]) || Mem.eq(pass.at("CAR-ORIENT"), " ")) continue;
            if (Mem.eq(pass.at("CAR-ORIENT"), m[1])) {
                pass.set("CAR-ORIENT", m[2]);
                pass.set("LEFT-ORIENTATION", m[2]);
            } else {
                pass.set("CAR-ORIENT", m[1]);
                pass.set("RIGHT-ORIENTATION", m[1]);
            }
            break;
        }
    }
}
