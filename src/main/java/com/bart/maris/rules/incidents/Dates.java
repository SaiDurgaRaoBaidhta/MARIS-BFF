package com.bart.maris.rules.incidents;

import static com.bart.maris.rules.incidents.Fields.chars;
import static com.bart.maris.rules.incidents.Fields.num;
import static com.bart.maris.rules.incidents.Fields.readZoned;

import com.bart.maris.rules.Rec;
import java.util.Map;

/** The common date groups VHCI02I calls: XXDATES-CONVERT and XDATECON-GREG2JUL, and VHXREVA_DATA's revenue date. */
final class Dates {
    private Dates() {}

    /** the days before each month (XDATECON-LOAD-TBL's WS-MO-TBL-JUL-DY) */
    private static final int[] DAYS_BEFORE = {0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334};

    /**
     * XXDATES-CONVERT "YMD": MM-DD-YYYY to YYYY-MM-DD when the year part is numeric (digits, trailing blanks allowed),
     * otherwise the 10 characters unchanged
     */
    static String ymd(String mdy) {
        String d = chars(mdy, 10);
        if (Fields.numeric(d.substring(6, 10))) return d.substring(6, 10) + "-" + d.substring(0, 2) + "-" + d.substring(3, 5);
        return d;
    }

    /** XXDATES-CONVERT "MDY": YYYY-MM-DD to MM-DD-YYYY when the year part is numeric, otherwise unchanged */
    static String mdy(String ymd) {
        String d = chars(ymd, 10);
        if (Fields.numeric(d.substring(0, 4))) return d.substring(5, 7) + "-" + d.substring(8, 10) + "-" + d.substring(0, 4);
        return d;
    }

    /**
     * XDATECON-GREG2JUL with WS-GREG-IN-FLAG "R" (an MM-DD-CCYY date): WS-DATES-CYDDD, CCYYDDD. Each part is read as a
     * NUM(2) from the date's characters; the day of the year is the month table's days before the month (0 for a month
     * outside 1..12, and for every month when the table was never loaded) plus the day, one more after February when
     * CCYY divides by 4.
     */
    static long greg2jul(String date, boolean tableLoaded) {
        String d = chars(date, 10);
        long mo = num(readZoned(d.substring(0, 2)), 2), dy = num(readZoned(d.substring(3, 5)), 2);
        long cc = num(readZoned(d.substring(6, 8)), 2), yr = num(readZoned(d.substring(8, 10)), 2);
        long ddd = num(tableLoaded && mo >= 1 && mo <= 12 ? DAYS_BEFORE[(int) mo - 1] : 0, 3);
        ddd = num(ddd + dy, 3);
        long days1 = num(cc * 100 + yr, 7);                                             // WS-DATES-DAYS-1 = WS-DATES-CYDDD-CY
        boolean whole = days1 % 4 == 0;                                                 // WS-DATES-DAYS-3: the decimals of DAYS-1 / 4
        if (whole && mo > 2) ddd = num(ddd + 1, 3);
        return (cc * 100 + yr) * 1000 + ddd;
    }

    /**
     * VHXREVA_DATA.REVENUE-DATE as the record's characters: MON, "-", DAY, "-", YR, each a text part over a NUM (a blank
     * record reads "00 00 0000"); VHCI02IS-REV-TIME stores it whole as text
     */
    static String revenueDate(Rec xreva) {
        Object v = xreva.get("revenueDate");
        if (v instanceof Map<?, ?> m) {
            return numPart(m.get("revenueDateMon"), "revenueDateMonNum", 2) + chars(text(m.get("revenueDateFiller1")), 1)
                    + numPart(m.get("revenueDateDay"), "revenueDateDayNum", 2) + chars(text(m.get("revenueDateFiller2")), 1)
                    + numPart(m.get("revenueDateYr"), "revenueDateYrNum", 4);
        }
        if (v == null) return "00 00 0000";
        return chars(v.toString(), 10);
    }

    private static String numPart(Object part, String numField, int len) {
        if (part instanceof Map<?, ?> m) return Fields.zoned(Fields.number(m.get(numField)), len);
        if (part == null) return Fields.zoned(0, len);
        return chars(part.toString(), len);
    }

    private static String text(Object v) {
        return v == null ? "" : v.toString();
    }
}
