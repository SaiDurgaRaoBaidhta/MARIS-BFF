package com.bart.maris.rules.queries;

/** MRSCommonCode's XXDATES-CONVERT on an XXDATEW record */
public final class Dates {
    private Dates() {}

    /** "YMD" turns DATE-MM-DD-YYYY round into DATE-YYYY-MM-DD, "MDY" the other way, when the year is digits (else copies it) */
    public static void convert(Mem dates) {
        if (Mem.eq(dates.at("VAGen_FUNCTION"), "YMD")) {
            if (numeric(dates.text("YEAR-MM-DD-YYYY"))) {
                dates.at("MONTH-YYYY-MM-DD").set(dates.at("MONTH-MM-DD-YYYY"));
                dates.set("SEP1-YYYY-MM-DD", "-");
                dates.at("DAY-YYYY-MM-DD").set(dates.at("DAY-MM-DD-YYYY"));
                dates.set("SEP2-YYYY-MM-DD", "-");
                dates.at("YEAR-YYYY-MM-DD").set(dates.at("YEAR-MM-DD-YYYY"));
            } else {
                dates.at("DATE-YYYY-MM-DD").set(dates.at("DATE-MM-DD-YYYY"));
            }
        } else if (Mem.eq(dates.at("VAGen_FUNCTION"), "MDY")) {
            if (numeric(dates.text("YEAR-YYYY-MM-DD"))) {
                dates.at("MONTH-MM-DD-YYYY").set(dates.at("MONTH-YYYY-MM-DD"));
                dates.set("SEP1-MM-DD-YYYY", "-");
                dates.at("DAY-MM-DD-YYYY").set(dates.at("DAY-YYYY-MM-DD"));
                dates.set("SEP2-MM-DD-YYYY", "-");
                dates.at("YEAR-MM-DD-YYYY").set(dates.at("YEAR-YYYY-MM-DD"));
            } else {
                dates.at("DATE-MM-DD-YYYY").set(dates.at("DATE-YYYY-MM-DD"));
            }
        }
    }

    /** EGL "is numeric" on a text field: not blank, and digits only */
    public static boolean numeric(String trimmed) {
        return !trimmed.isEmpty() && trimmed.chars().allMatch(Character::isDigit);
    }
}
