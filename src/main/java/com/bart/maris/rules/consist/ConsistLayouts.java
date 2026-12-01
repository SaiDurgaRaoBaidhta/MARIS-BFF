package com.bart.maris.rules.consist;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The layouts of the old records the consist rules keep (copied from the EGL record definitions; the test
 * ConsistLayoutsTest checks each one against them, field by field). One entry per record, in the {@link Layout} format.
 */
public final class ConsistLayouts {
    private ConsistLayouts() {}

    private static final Map<String, Layout> PARSED = new ConcurrentHashMap<>();

    /** a record's layout by its qualified name, e.g. MRSVehicleConsist.VHTS01W_DATA */
    public static Layout of(String qualified) {
        return PARSED.computeIfAbsent(qualified, q -> {
            String spec = SPECS.get(q);
            if (spec == null) throw new IllegalArgumentException("no layout " + q);
            return new Layout(q.substring(q.lastIndexOf('.') + 1), spec);
        });
    }

    /** a new record (all fields empty) of a layout, named as the old screen's variable of that type */
    public static Mem record(String qualified) {
        Layout l = of(qualified);
        return new Mem(l.name, l);
    }

    public static java.util.Set<String> names() {
        return SPECS.keySet();
    }

    static final Map<String, String> SPECS = Map.ofEntries(
        Map.entry("MRSCommonCode.VHXCONB_CRIT", "16;0|CON-NO|conNo|CHAR|3|0|3|0|1|0;0|DASH-NO|dashNo|NUM|2|0|2|3|1|0;0|DATE-INSRV-REV|dateInsrvRev|CHAR|10|0|10|5|1|0;0|USE-DASH-NO|useDashNo|CHAR|1|0|"
                + "1|15|1|0"),
        Map.entry("MRSCommonCode.VHXCONB_DATA", "750;0|DATA_ROW|dataRow|CHAR|75|0|75|0|10|0;1|DATE-INSRV-REV|dateInsrvRev|CHAR|10|0|10|0|1|0;1|DATE-INSRV|dateInsrv|CHAR|10|0|10|10|1|0;1|CON-NO|conNo|"
                + "CHAR|3|0|3|20|1|0;1|CON-STAT|conStat|CHAR|3|0|3|23|1|0;1|DASH-NO|dashNo|SMALLINT|4|0|2|26|1|0;1|TIME-INSRV|timeInsrv|CHAR|8|0|8|28|1|0;1|CON-SIZE|conS"
                + "ize|SMALLINT|4|0|2|36|1|0;1|ORIGIN-LOC|originLoc|CHAR|4|0|4|38|1|0;1|ORIGIN-LOC-SWAP|originLocSwap|CHAR|4|0|4|42|1|0;1|CON-NO-SPLIT|conNoSplit|CHAR|3|"
                + "0|3|46|1|0;1|DASH-NO-SPLIT|dashNoSplit|SMALLINT|4|0|2|49|1|0;1|RUN-TIME-SPLIT-HRS|runTimeSplitHrs|SMALLINT|4|0|2|51|1|0;1|RUN-TIME-SPLIT-MIN|runTimeSp"
                + "litMin|SMALLINT|4|0|2|53|1|0;1|OUTSRV-LOC|outsrvLoc|CHAR|4|0|4|55|1|0;1|CAR-NO|carNo|CHAR|4|0|4|59|1|0;1|CAR-ORDER|carOrder|NUM|3|0|3|63|1|0;1|CAR-ORI"
                + "ENTATION|carOrientation|CHAR|1|0|1|66|1|0;1|TIME-INSRV-ICS|timeInsrvIcs|CHAR|8|0|8|67|1|0"),
        Map.entry("MRSCommonCode.VHXREVA_DATA", "60;0|TIME-REV-START|timeRevStart|CHAR|8|0|8|0|1|0;0|TIME-REV-END|timeRevEnd|CHAR|8|0|8|8|1|0;0|SYSTEM-DATE|systemDate|CHAR|10|0|10|16|1|0;1|SYSTEM-DAT"
                + "E-MO-CHAR|systemDateMoChar|CHAR|2|0|2|0|1|0;2|SYSTEM-DATE-MO-NUM|systemDateMoNum|NUM|2|0|2|0|1|0;1|SYSTEM-DATE-FILLER-1|systemDateFiller1|CHAR|1|0|1|2"
                + "|1|0;1|SYSTEM-DATE-DY-CHAR|systemDateDyChar|CHAR|2|0|2|3|1|0;2|SYSTEM-DATE-DY-NUM|systemDateDyNum|NUM|2|0|2|0|1|0;1|SYSTEM-DATE-FILLER-2|systemDateFil"
                + "ler2|CHAR|1|0|1|5|1|0;1|SYSTEM-DATE-YR-CHAR|systemDateYrChar|CHAR|4|0|4|6|1|0;2|SYSTEM-DATE-YR-NUM|systemDateYrNum|NUM|4|0|4|0|1|0;0|SYSTEM-TIME|syste"
                + "mTime|CHAR|8|0|8|26|1|0;1|SYSTEM-TIME-HR-CHAR|systemTimeHrChar|CHAR|2|0|2|0|1|0;2|SYSTEM-TIME-HR-NUM|systemTimeHrNum|NUM|2|0|2|0|1|0;1|SYSTEM-TIME-FIL"
                + "LER-1|systemTimeFiller1|CHAR|1|0|1|2|1|0;1|SYSTEM-TIME-MIN-CHAR|systemTimeMinChar|CHAR|2|0|2|3|1|0;2|SYSTEM-TIME-MIN-NUM|systemTimeMinNum|NUM|2|0|2|0|"
                + "1|0;1|SYSTEM-TIME-FILLER-2|systemTimeFiller2|CHAR|1|0|1|5|1|0;1|SYSTEM-TIME-SEC-CHAR|systemTimeSecChar|CHAR|2|0|2|6|1|0;2|SYSTEM-TIME-SEC-NUM|systemTi"
                + "meSecNum|NUM|2|0|2|0|1|0;0|REVENUE-DATE|revenueDate|CHAR|10|0|10|34|1|0;1|REVENUE-DATE-MON|revenueDateMon|CHAR|2|0|2|0|1|0;2|REVENUE-DATE-MON-NUM|reve"
                + "nueDateMonNum|NUM|2|0|2|0|1|0;1|REVENUE-DATE-FILLER-1|revenueDateFiller1|CHAR|1|0|1|2|1|0;1|REVENUE-DATE-DAY|revenueDateDay|CHAR|2|0|2|3|1|0;2|REVENUE"
                + "-DATE-DAY-NUM|revenueDateDayNum|NUM|2|0|2|0|1|0;1|REVENUE-DATE-FILLER-2|revenueDateFiller2|CHAR|1|0|1|5|1|0;1|REVENUE-DATE-YR|revenueDateYr|CHAR|4|0|4"
                + "|6|1|0;2|REVENUE-DATE-YR-NUM|revenueDateYrNum|NUM|4|0|4|0|1|0;0|END-TIME-DAY|endTimeDay|CHAR|8|0|8|44|1|0;0|BEGIN-TIME-DAY|beginTimeDay|CHAR|8|0|8|52|"
                + "1|0"),
        Map.entry("MRSCommonCode.VHXREVC_DATA", "93;0|TIME-REV-START|timeRevStart|CHAR|8|0|8|0|1|0;0|TIME-REV-END|timeRevEnd|CHAR|8|0|8|8|1|0;0|SYSTEM-DATE|systemDate|CHAR|10|0|10|16|1|0;1|SYSTEM-DAT"
                + "E-MO-CHAR|systemDateMoChar|CHAR|2|0|2|0|1|0;2|SYSTEM-DATE-MO-NUM|systemDateMoNum|NUM|2|0|2|0|1|0;1|SYSTEM-DATE-FILLER-1|systemDateFiller1|CHAR|1|0|1|2"
                + "|1|0;1|SYSTEM-DATE-DY-CHAR|systemDateDyChar|CHAR|2|0|2|3|1|0;2|SYSTEM-DATE-DY-NUM|systemDateDyNum|NUM|2|0|2|0|1|0;1|SYSTEM-DATE-FILLER-2|systemDateFil"
                + "ler2|CHAR|1|0|1|5|1|0;1|SYSTEM-DATE-YR-CHAR|systemDateYrChar|CHAR|4|0|4|6|1|0;2|SYSTEM-DATE-YR-NUM|systemDateYrNum|NUM|4|0|4|0|1|0;0|SYSTEM-TIME|syste"
                + "mTime|CHAR|8|0|8|26|1|0;1|SYSTEM-TIME-HR-CHAR|systemTimeHrChar|CHAR|2|0|2|0|1|0;2|SYSTEM-TIME-HR-NUM|systemTimeHrNum|NUM|2|0|2|0|1|0;1|SYSTEM-TIME-FIL"
                + "LER-1|systemTimeFiller1|CHAR|1|0|1|2|1|0;1|SYSTEM-TIME-MIN-CHAR|systemTimeMinChar|CHAR|2|0|2|3|1|0;2|SYSTEM-TIME-MIN-NUM|systemTimeMinNum|NUM|2|0|2|0|"
                + "1|0;1|SYSTEM-TIME-FILLER-2|systemTimeFiller2|CHAR|1|0|1|5|1|0;1|SYSTEM-TIME-SEC-CHAR|systemTimeSecChar|CHAR|2|0|2|6|1|0;2|SYSTEM-TIME-SEC-NUM|systemTi"
                + "meSecNum|NUM|2|0|2|0|1|0;0|REVENUE-DATE|revenueDate|CHAR|10|0|10|34|1|0;1|REVENUE-DATE-MON|revenueDateMon|CHAR|2|0|2|0|1|0;2|REVENUE-DATE-MON-NUM|reve"
                + "nueDateMonNum|NUM|2|0|2|0|1|0;1|REVENUE-DATE-FILLER-1|revenueDateFiller1|CHAR|1|0|1|2|1|0;1|REVENUE-DATE-DAY|revenueDateDay|CHAR|2|0|2|3|1|0;2|REVENUE"
                + "-DATE-DAY-NUM|revenueDateDayNum|NUM|2|0|2|0|1|0;1|REVENUE-DATE-FILLER-2|revenueDateFiller2|CHAR|1|0|1|5|1|0;1|REVENUE-DATE-YR|revenueDateYr|CHAR|4|0|4"
                + "|6|1|0;2|REVENUE-DATE-YR-NUM|revenueDateYrNum|NUM|4|0|4|0|1|0;0|END-TIME-DAY|endTimeDay|CHAR|8|0|8|44|1|0;0|BEGIN-TIME-DAY|beginTimeDay|CHAR|8|0|8|52|"
                + "1|0;0|CURRENT-DATE|currentDate|CHAR|10|0|10|60|1|0;0|CURRENT-TIME|currentTime|CHAR|8|0|8|70|1|0;0|SYS-MINUTES|sysMinutes|NUM|5|0|5|78|1|0;0|DB-REVENUE"
                + "-DATE|dbRevenueDate|CHAR|10|0|10|83|1|0"),
        Map.entry("MRSCommonCode.XDCONTROL", "122;0|UMSGCODE|umsgcode|CHAR|20|0|20|0|1|0;0|UMSGINS|umsgins|CHAR|25|0|25|20|3|0;0|URC|urc|NUM|3|0|3|95|1|0;0|UROWCNT|urowcnt|SMALLINT|4|0|2|98|1|0;0|"
                + "UUP|uup|CHAR|1|0|1|100|1|0;0|UDOWN|udown|CHAR|1|0|1|101|1|0;0|UDIR|udir|CHAR|1|0|1|102|1|0;0|UCONVERT|uconvert|CHAR|1|0|1|103|1|0;0|UUSERID|uuserid|CH"
                + "AR|8|0|8|104|1|0;0|UFUNCTION|ufunction|CHAR|10|0|10|112|1|0"),
        Map.entry("MRSCommonCode.XXDATEW", "28;0|VAGen_FUNCTION|vagenFunction|CHAR|8|0|8|0|1|0;0|DATE-MM-DD-YYYY|dateMmDdYyyy|CHAR|10|0|10|8|1|0;1|MONTH-MM-DD-YYYY|monthMmDdYyyy|CHAR|2|0|2|0|1|0"
                + ";1|SEP1-MM-DD-YYYY|sep1MmDdYyyy|CHAR|1|0|1|2|1|0;1|DAY-MM-DD-YYYY|dayMmDdYyyy|CHAR|2|0|2|3|1|0;1|SEP2-MM-DD-YYYY|sep2MmDdYyyy|CHAR|1|0|1|5|1|0;1|YEAR-"
                + "MM-DD-YYYY|yearMmDdYyyy|CHAR|4|0|4|6|1|0;0|DATE-YYYY-MM-DD|dateYyyyMmDd|CHAR|10|0|10|18|1|0;1|YEAR-YYYY-MM-DD|yearYyyyMmDd|CHAR|4|0|4|0|1|0;1|SEP1-YYY"
                + "Y-MM-DD|sep1YyyyMmDd|CHAR|1|0|1|4|1|0;1|MONTH-YYYY-MM-DD|monthYyyyMmDd|CHAR|2|0|2|5|1|0;1|SEP2-YYYY-MM-DD|sep2YyyyMmDd|CHAR|1|0|1|7|1|0;1|DAY-YYYY-MM-"
                + "DD|dayYyyyMmDd|CHAR|2|0|2|8|1|0"),
        Map.entry("MRSCommonCode.XXEXT_CALL_Level77Items", "18;0|URC|urc|NUM|3|0|3|0|1|0;0|UAPPLNAM|uapplnam|CHAR|7|0|7|3|1|0;0|UEXTNAM|uextnam|CHAR|8|0|8|10|1|0"),
        Map.entry("MRSCommonCode.XXMESSAGE", "95;0|UMSGINS|umsgins|CHAR|25|0|25|0|3|0;0|UMSGCODE|umsgcode|CHAR|20|0|20|75|1|0"),
        Map.entry("MRSVehicleConsist.VHMT016_DATA", "10;0|REVENUE-DATE|revenueDate|CHAR|10|0|10|0|1|0"),
        Map.entry("MRSVehicleConsist.VHTS01IW", "110;0|DATE-INSRV|dateInsrv|CHAR|10|0|10|0|1|0;0|ERROR-MESSAGE|errorMessage|CHAR|100|0|100|10|1|0;1|ERROR-MESSAGE-1|errorMessage1|CHAR|30|0|30|0|1|0;1|"
                + "ERROR-MESSAGE-2|errorMessage2|CHAR|3|0|3|30|1|0;1|ERROR-MESSAGE-3|errorMessage3|CHAR|67|0|67|33|1|0"),
        Map.entry("MRSVehicleConsist.VHTS01IW-CHK-SAME", "72;0|CON-FROM-1|conFrom1|CHAR|3|0|3|0|1|0;0|CON-FROM-2|conFrom2|CHAR|3|0|3|3|1|0;0|CON-FROM-3|conFrom3|CHAR|3|0|3|6|1|0;0|CON-FROM-4|conFrom4|CHAR|3|0"
                + "|3|9|1|0;0|CON-FROM-5|conFrom5|CHAR|3|0|3|12|1|0;0|CON-FROM-6|conFrom6|CHAR|3|0|3|15|1|0;0|CON-FROM-7|conFrom7|CHAR|3|0|3|18|1|0;0|CON-FROM-8|conFrom8"
                + "|CHAR|3|0|3|21|1|0;0|CON-FROM-9|conFrom9|CHAR|3|0|3|24|1|0;0|CON-FROM-10|conFrom10|CHAR|3|0|3|27|1|0;0|CON-TO-1|conTo1|CHAR|3|0|3|30|1|0;0|CON-TO-2|co"
                + "nTo2|CHAR|3|0|3|33|1|0;0|CON-TO-3|conTo3|CHAR|3|0|3|36|1|0;0|CON-TO-4|conTo4|CHAR|3|0|3|39|1|0;0|CON-TO-5|conTo5|CHAR|3|0|3|42|1|0;0|CON-TO-6|conTo6|C"
                + "HAR|3|0|3|45|1|0;0|CON-TO-7|conTo7|CHAR|3|0|3|48|1|0;0|CON-TO-8|conTo8|CHAR|3|0|3|51|1|0;0|CON-TO-9|conTo9|CHAR|3|0|3|54|1|0;0|CON-TO-10|conTo10|CHAR|"
                + "3|0|3|57|1|0;0|COUNTER|counter|NUM|3|0|3|60|1|0;0|COUNTER-FROM|counterFrom|NUM|3|0|3|63|1|0;0|CON-TO-SAVE|conToSave|CHAR|3|0|3|66|1|0;0|CON-FROM-SAVE|"
                + "conFromSave|CHAR|3|0|3|69|1|0"),
        Map.entry("MRSVehicleConsist.VHTS01IW-CLEARSCR", "6;0|CON-FROM|conFrom|CHAR|3|0|3|0|1|0;0|CON-TO|conTo|CHAR|3|0|3|3|1|0"),
        Map.entry("MRSVehicleConsist.VHTS01IW-CON-LIST", "3583;0|CON-INDEX|conIndex|NUM|3|0|3|0|1|0;0|DATA-RECORD|dataRecord|CHAR|179|0|179|3|20|0;1|CON-FROM|conFrom|CHAR|6|0|6|0|1|0;2|FROM-CON-NO|fromConNo|C"
                + "HAR|3|0|3|0|1|0;2|FROM-DASH|fromDash|CHAR|1|0|1|3|1|0;2|FROM-CON-DASH|fromConDash|CHAR|2|0|2|4|1|0;3|FROM-CON-DASH-N|fromConDashN|NUM|2|0|2|0|1|0;1|CO"
                + "N-TO|conTo|CHAR|6|0|6|6|1|0;2|TO-CON-NO|toConNo|CHAR|3|0|3|0|1|0;2|TO-DASH|toDash|CHAR|1|0|1|3|1|0;2|TO-CON-DASH|toConDash|CHAR|2|0|2|4|1|0;3|TO-CON-D"
                + "ASH-N|toConDashN|NUM|2|0|2|0|1|0;1|CAR-NO1|carNo1|CHAR|6|0|6|12|1|0;2|CAR-LEFT-ORIENT-1|carLeftOrient1|CHAR|1|0|1|0|1|0;2|CAR-NO-1|carNo1|CHAR|4|0|4|1"
                + "|1|0;2|CAR-RIGHT-ORIENT-1|carRightOrient1|CHAR|1|0|1|5|1|0;1|CAR-ORDER1|carOrder1|SMALLINT|4|0|2|18|1|0;1|CAR-ORIENT1|carOrient1|CHAR|1|0|1|20|1|0;1|C"
                + "AR-REV-IND-1|carRevInd1|CHAR|1|0|1|21|1|0;1|CAR-NO2|carNo2|CHAR|6|0|6|22|1|0;2|CAR-LEFT-ORIENT-2|carLeftOrient2|CHAR|1|0|1|0|1|0;2|CAR-NO-2|carNo2|CHA"
                + "R|4|0|4|1|1|0;2|CAR-RIGHT-ORIENT-2|carRightOrient2|CHAR|1|0|1|5|1|0;1|CAR-ORDER2|carOrder2|SMALLINT|4|0|2|28|1|0;1|CAR-ORIENT2|carOrient2|CHAR|1|0|1|3"
                + "0|1|0;1|CAR-REV-IND-2|carRevInd2|CHAR|1|0|1|31|1|0;1|CAR-NO3|carNo3|CHAR|6|0|6|32|1|0;2|CAR-LEFT-ORIENT-3|carLeftOrient3|CHAR|1|0|1|0|1|0;2|CAR-NO-3|c"
                + "arNo3|CHAR|4|0|4|1|1|0;2|CAR-RIGHT-ORIENT-3|carRightOrient3|CHAR|1|0|1|5|1|0;1|CAR-ORDER3|carOrder3|SMALLINT|4|0|2|38|1|0;1|CAR-ORIENT3|carOrient3|CHA"
                + "R|1|0|1|40|1|0;1|CAR-REV-IND-3|carRevInd3|CHAR|1|0|1|41|1|0;1|CAR-NO4|carNo4|CHAR|6|0|6|42|1|0;2|CAR-LEFT-ORIENT-4|carLeftOrient4|CHAR|1|0|1|0|1|0;2|C"
                + "AR-NO-4|carNo4|CHAR|4|0|4|1|1|0;2|CAR-RIGHT-ORIENT-4|carRightOrient4|CHAR|1|0|1|5|1|0;1|CAR-ORDER4|carOrder4|SMALLINT|4|0|2|48|1|0;1|CAR-ORIENT4|carOr"
                + "ient4|CHAR|1|0|1|50|1|0;1|CAR-REV-IND-4|carRevInd4|CHAR|1|0|1|51|1|0;1|CAR-NO5|carNo5|CHAR|6|0|6|52|1|0;2|CAR-LEFT-ORIENT-5|carLeftOrient5|CHAR|1|0|1|"
                + "0|1|0;2|CAR-NO-5|carNo5|CHAR|4|0|4|1|1|0;2|CAR-RIGHT-ORIENT-5|carRightOrient5|CHAR|1|0|1|5|1|0;1|CAR-ORDER5|carOrder5|SMALLINT|4|0|2|58|1|0;1|CAR-ORIE"
                + "NT5|carOrient5|CHAR|1|0|1|60|1|0;1|CAR-REV-IND-5|carRevInd5|CHAR|1|0|1|61|1|0;1|CAR-NO6|carNo6|CHAR|6|0|6|62|1|0;2|CAR-LEFT-ORIENT-6|carLeftOrient6|CH"
                + "AR|1|0|1|0|1|0;2|CAR-NO-6|carNo6|CHAR|4|0|4|1|1|0;2|CAR-RIGHT-ORIENT-6|carRightOrient6|CHAR|1|0|1|5|1|0;1|CAR-ORDER6|carOrder6|SMALLINT|4|0|2|68|1|0;1"
                + "|CAR-ORIENT6|carOrient6|CHAR|1|0|1|70|1|0;1|CAR-REV-IND-6|carRevInd6|CHAR|1|0|1|71|1|0;1|CAR-NO7|carNo7|CHAR|6|0|6|72|1|0;2|CAR-LEFT-ORIENT-7|carLeftO"
                + "rient7|CHAR|1|0|1|0|1|0;2|CAR-NO-7|carNo7|CHAR|4|0|4|1|1|0;2|CAR-RIGHT-ORIENT-7|carRightOrient7|CHAR|1|0|1|5|1|0;1|CAR-ORDER7|carOrder7|SMALLINT|4|0|2"
                + "|78|1|0;1|CAR-ORIENT7|carOrient7|CHAR|1|0|1|80|1|0;1|CAR-REV-IND-7|carRevInd7|CHAR|1|0|1|81|1|0;1|CAR-NO8|carNo8|CHAR|6|0|6|82|1|0;2|CAR-LEFT-ORIENT-8"
                + "|carLeftOrient8|CHAR|1|0|1|0|1|0;2|CAR-NO-8|carNo8|CHAR|4|0|4|1|1|0;2|CAR-RIGHT-ORIENT-8|carRightOrient8|CHAR|1|0|1|5|1|0;1|CAR-ORDER8|carOrder8|SMALL"
                + "INT|4|0|2|88|1|0;1|CAR-ORIENT8|carOrient8|CHAR|1|0|1|90|1|0;1|CAR-REV-IND-8|carRevInd8|CHAR|1|0|1|91|1|0;1|CAR-NO9|carNo9|CHAR|6|0|6|92|1|0;2|CAR-LEFT"
                + "-ORIENT-9|carLeftOrient9|CHAR|1|0|1|0|1|0;2|CAR-NO-9|carNo9|CHAR|4|0|4|1|1|0;2|CAR-RIGHT-ORIENT-9|carRightOrient9|CHAR|1|0|1|5|1|0;1|CAR-ORDER9|carOrd"
                + "er9|SMALLINT|4|0|2|98|1|0;1|CAR-ORIENT9|carOrient9|CHAR|1|0|1|100|1|0;1|CAR-REV-IND-9|carRevInd9|CHAR|1|0|1|101|1|0;1|CAR-NO10|carNo10|CHAR|6|0|6|102|"
                + "1|0;2|CAR-LEFT-ORIENT-10|carLeftOrient10|CHAR|1|0|1|0|1|0;2|CAR-NO-10|carNo10|CHAR|4|0|4|1|1|0;2|CAR-RIGHT-ORIENT-10|carRightOrient10|CHAR|1|0|1|5|1|0"
                + ";1|CAR-ORDER10|carOrder10|SMALLINT|4|0|2|108|1|0;1|CAR-ORIENT10|carOrient10|CHAR|1|0|1|110|1|0;1|CAR-REV-IND-10|carRevInd10|CHAR|1|0|1|111|1|0;1|DATE-"
                + "INSRV-REV|dateInsrvRev|CHAR|10|0|10|112|1|0;1|DATE-INSRV|dateInsrv|CHAR|10|0|10|122|1|0;1|TIME-INSRV-ICS|timeInsrvIcs|CHAR|8|0|8|132|1|0;1|CON-STAT|co"
                + "nStat|CHAR|3|0|3|140|1|0;1|DASH-NO|dashNo|SMALLINT|4|0|2|143|1|0;1|TIME-INSRV|timeInsrv|CHAR|8|0|8|145|1|0;1|CON-SIZE|conSize|SMALLINT|4|0|2|153|1|0;1"
                + "|ORIGIN-LOC|originLoc|CHAR|4|0|4|155|1|0;1|ORIGIN-LOC-SWAP|originLocSwap|CHAR|4|0|4|159|1|0;1|CON-NO-SPLIT|conNoSplit|CHAR|3|0|3|163|1|0;1|DASH-NO-SPL"
                + "IT|dashNoSplit|SMALLINT|4|0|2|166|1|0;1|RUN-TIME-SPLIT-HRS|runTimeSplitHrs|SMALLINT|4|0|2|168|1|0;1|RUN-TIME-SPLIT-MIN|runTimeSplitMin|SMALLINT|4|0|2|"
                + "170|1|0;1|OUTSRV-LOC|outsrvLoc|CHAR|4|0|4|172|1|0;1|REV-TRAIN-PLAN|revTrainPlan|CHAR|3|0|3|176|1|0"),
        Map.entry("MRSVehicleConsist.VHTS01IW-MSG", "187;0|MSG|msg|CHAR|100|0|100|0|1|0;0|MSG2|msg2|CHAR|15|0|15|100|1|0;0|MSG3|msg3|CHAR|70|0|70|115|1|0;0|CAR-POS|carPos|NUM|2|0|2|185|1|0"),
        Map.entry("MRSVehicleConsist.VHTS01IW-PASSVALUE", "23;0|TERM-LAST-UPD|termLastUpd|CHAR|15|0|15|0|1|0;0|CAR-ORDER|carOrder|NUM|2|0|2|15|1|0;0|CAR-ORIENT|carOrient|CHAR|1|0|1|17|1|0;0|RIGHT-ORIENTATION|r"
                + "ightOrientation|CHAR|1|0|1|18|1|0;0|LEFT-ORIENTATION|leftOrientation|CHAR|1|0|1|19|1|0;0|IND|ind|NUM|3|0|3|20|1|0"),
        Map.entry("MRSVehicleConsist.VHTS01IW-TRIGGER", "19;0|ENABLE-UPDATE|enableUpdate|CHAR|1|0|1|0|1|0;0|DISABLE-UPDATE|disableUpdate|CHAR|1|0|1|1|1|0;0|CON-TO-ERROR|conToError|CHAR|1|0|1|2|1|0;0|SAME|sam"
                + "e|CHAR|3|0|3|3|1|0;0|CON-DUP|conDup|CHAR|1|0|1|6|1|0;0|TO-ERROR|toError|CHAR|1|0|1|7|1|0;0|TOCON-SETFOCUS|toconSetfocus|CHAR|1|0|1|8|1|0;0|ENABLE-SWAP"
                + "|enableSwap|CHAR|1|0|1|9|1|0;0|DISABLE-SWAP|disableSwap|CHAR|1|0|1|10|1|0;0|UPDATE-SETFOCUS|updateSetfocus|CHAR|1|0|1|11|1|0;0|FROMCON-SETFOCUS|fromco"
                + "nSetfocus|CHAR|3|0|3|12|1|0;0|ENABLE-FROMCON|enableFromcon|CHAR|1|0|1|15|1|0;0|DISABLE-FROMCON|disableFromcon|CHAR|1|0|1|16|1|0;0|ENABLE-TOCON|enableT"
                + "ocon|CHAR|1|0|1|17|1|0;0|DISABLE-TOCON|disableTocon|CHAR|1|0|1|18|1|0"),
        Map.entry("MRSVehicleConsist.VHTS01W_DATA", "91;0|NUM-CONS|numCons|NUM|2|0|2|0|1|0;0|IND|ind|NUM|2|0|2|2|1|0;0|INDX|indx|NUM|2|0|2|4|1|0;0|XIND|xind|NUM|2|0|2|6|1|0;0|VAGen_EXISTS|vagenExists|CHA"
                + "R|1|0|1|8|1|0;0|REVERSE-IND|reverseInd|CHAR|1|0|1|9|1|0;0|REVERSE-INDC|reverseIndc|CHAR|1|0|1|10|1|0;0|CON-FROM|conFrom|CHAR|3|0|3|11|1|0;1|CON-FROM-N"
                + "|conFromN|NUM|3|0|3|0|1|0;0|CON-TO|conTo|CHAR|3|0|3|14|1|0;1|CON-TO-N|conToN|NUM|3|0|3|0|1|0;0|REVENUE-DATE-DB2|revenueDateDb2|CHAR|10|0|10|17|1|0;0|I"
                + "NVALID-FROM|invalidFrom|CHAR|1|0|1|27|1|0;0|INVALID-TO|invalidTo|CHAR|1|0|1|28|1|0;0|SWAP-OK|swapOk|CHAR|1|0|1|29|1|0;0|IND-TO|indTo|NUM|3|0|3|30|1|0;"
                + "0|IND-FROM|indFrom|NUM|3|0|3|33|1|0;0|FOUND-CON|foundCon|CHAR|1|0|1|36|1|0;0|X|x|NUM|2|0|2|37|1|0;0|Z|z|NUM|2|0|2|39|1|0;0|TERM-LAST-UPD|termLastUpd|C"
                + "HAR|15|0|15|41|1|0;0|TIME-INSRV|timeInsrv|CHAR|8|0|8|56|1|0;0|ERR-IND|errInd|CHAR|1|0|1|64|1|0;0|ERR-CHANGE|errChange|CHAR|20|0|20|65|1|0;0|ERR-CON-NO"
                + "|errConNo|CHAR|3|0|3|85|1|0;0|VAGen_COUNT|vagenCount|SMALLINT|4|0|2|88|1|0;0|LAST-EQ-FIRST|lastEqFirst|CHAR|1|0|1|90|1|0"),
        Map.entry("MRSVehicleConsist.VHTS1A2_CRIT", "42;0|CON-NO|conNo|CHAR|3|0|3|0|1|0;0|DASH-NO|dashNo|SMALLINT|4|0|2|3|1|0;0|DATE-INSRV-REV|dateInsrvRev|CHAR|10|0|10|5|1|0;0|DATE-INSRV|dateInsrv|CHAR|"
                + "10|0|10|15|1|0;0|TIME-INSRV|timeInsrv|CHAR|8|0|8|25|1|0;0|VAGen_FIRST|vagenFirst|CHAR|1|0|1|33|1|0;0|UPDATE-MRS-CON|updateMrsCon|CHAR|1|0|1|34|1|0;0|C"
                + "ON-IS-SAME|conIsSame|CHAR|1|0|1|35|1|0;0|CALLED-GUI|calledGui|CHAR|6|0|6|36|1|0"),
        Map.entry("MRSVehicleConsist.VHTS1A9_CRIT", "13;0|CON-NO|conNo|CHAR|3|0|3|0|1|0;0|DATE-INSRV-REV|dateInsrvRev|CHAR|10|0|10|3|1|0"),
        Map.entry("MRSVehicleConsist.VHTS1A9_DATA", "19;0|DATE-INSRV-REV|dateInsrvRev|CHAR|10|0|10|0|1|0;0|CON-NO|conNo|CHAR|3|0|3|10|1|0;0|CON-STAT|conStat|CHAR|3|0|3|13|1|0;0|MAX-DASH-NO|maxDashNo|SMAL"
                + "LINT|4|0|2|16|1|0;0|VAGen_FOUND|vagenFound|CHAR|1|0|1|18|1|0"),
        Map.entry("MRSVehicleConsist.VHTS2A1_CRIT", "13;0|ORIGIN-LOC-SWAP|originLocSwap|CHAR|4|0|4|0|1|0;0|CON-NO-FROM|conNoFrom|CHAR|3|0|3|4|1|0;0|CON-NO-TO|conNoTo|CHAR|3|0|3|7|1|0;0|REV-TRAIN-PLAN|rev"
                + "TrainPlan|CHAR|3|0|3|10|1|0"),
        Map.entry("MRSVehicleConsist.VHTS2A1_DATA", "4;0|REVERSE-TRAIN-PLAN|reverseTrainPlan|CHAR|3|0|3|0|1|0;0|REVERSE-IND|reverseInd|CHAR|1|0|1|3|1|0"),
        Map.entry("MRSVehicleConsist.VHTS2A2_CRIT", "4;0|CAR-NO|carNo|CHAR|4|0|4|0|1|0"),
        Map.entry("MRSVehicleConsist.VHTS2A2_DATA", "6;0|CAR-TYPE|carType|CHAR|4|0|4|0|1|0;0|RGT-ORIENTATION-CD|rgtOrientationCd|CHAR|1|0|1|4|1|0;0|LFT-ORIENTATION-CD|lftOrientationCd|CHAR|1|0|1|5|1|0"),
        Map.entry("MRSVehicleConsist.VHTS2A3_CRIT", "46;0|CAR-TYPE|carType|CHAR|4|0|4|0|1|0;0|CON-SIZE|conSize|SMALLINT|4|0|2|4|1|0;0|CAR-NO-1|carNo1|CHAR|4|0|4|6|1|0;0|CAR-NO-2|carNo2|CHAR|4|0|4|10|1|0;"
                + "0|CAR-NO-3|carNo3|CHAR|4|0|4|14|1|0;0|CAR-NO-4|carNo4|CHAR|4|0|4|18|1|0;0|CAR-NO-5|carNo5|CHAR|4|0|4|22|1|0;0|CAR-NO-6|carNo6|CHAR|4|0|4|26|1|0;0|CAR-"
                + "NO-7|carNo7|CHAR|4|0|4|30|1|0;0|CAR-NO-8|carNo8|CHAR|4|0|4|34|1|0;0|CAR-NO-9|carNo9|CHAR|4|0|4|38|1|0;0|CAR-NO-10|carNo10|CHAR|4|0|4|42|1|0"),
        Map.entry("MRSVehicleConsist.VHTS2A3_DATA", "1200;0|DATA_ROW|dataRow|CHAR|6|0|6|0|200|0;1|LFT-ORIENTATION-CD|lftOrientationCd|CHAR|1|0|1|0|1|0;1|RGT-ORIENTATION-CD|rgtOrientationCd|CHAR|1|0|1|1|1"
                + "|0;1|CAR-TYPE|carType|CHAR|4|0|4|2|1|0"),
        Map.entry("MRSVehicleConsist.VHXCONA_CRIT", "3;0|CON-NO|conNo|CHAR|3|0|3|0|1|0"),
        Map.entry("MRSVehicleConsist.VHXCONA_DATA", "16;0|DATE-INSRV-REV|dateInsrvRev|CHAR|10|0|10|0|1|0;0|CON-NO|conNo|CHAR|3|0|3|10|1|0;0|CON-STAT|conStat|CHAR|3|0|3|13|1|0"),
        Map.entry("MRSVehicleIncident.VHINC1B_DATA", "9;0|CON-NO|conNo|CHAR|3|0|3|0|1|0;0|IN-USE-IND|inUseInd|CHAR|1|0|1|3|1|0;0|SWAPPED-IND|swappedInd|CHAR|1|0|1|4|1|0;0|CON-STAT|conStat|CHAR|3|0|3|5|1|0"
                + ";0|NO-CARS-IND|noCarsInd|CHAR|1|0|1|8|1|0"),
        Map.entry("MRSVehicleMenu.VH001IW-BUTTOM", "80;0|BUTTOM-VALUE|buttomValue|CHAR|32|0|32|0|1|0;0|ENABLE-MAKE-TRAIN|enableMakeTrain|CHAR|1|0|1|32|1|0;0|DISABLE-MAKE-TRAIN|disableMakeTrain|CHAR|1|0|"
                + "1|33|1|0;0|ENABLE-CLEAR-TRAIN|enableClearTrain|CHAR|1|0|1|34|1|0;0|DISABLE-CLEAR-TRAIN|disableClearTrain|CHAR|1|0|1|35|1|0;0|ENABLE-TRAIN-SWAP|enableT"
                + "rainSwap|CHAR|1|0|1|36|1|0;0|DISABLE-TRAIN-SWAP|disableTrainSwap|CHAR|1|0|1|37|1|0;0|ENABLE-CHANGE-CONSIST|enableChangeConsist|CHAR|1|0|1|38|1|0;0|DIS"
                + "ABLE-CHANGE-CONSIST|disableChangeConsist|CHAR|1|0|1|39|1|0;0|ENABLE-COMBINE-TRAIN|enableCombineTrain|CHAR|1|0|1|40|1|0;0|DISABLE-COMBINE-TRAIN|disable"
                + "CombineTrain|CHAR|1|0|1|41|1|0;0|ENABLE-SPLIT-CONSIST|enableSplitConsist|CHAR|1|0|1|42|1|0;0|DISABLE-SPLIT-CONSIST|disableSplitConsist|CHAR|1|0|1|43|1"
                + "|0;0|ENABLE-TRAIN-INCIDENT|enableTrainIncident|CHAR|1|0|1|44|1|0;0|DISABLE-TRAIN-INCIDENT|disableTrainIncident|CHAR|1|0|1|45|1|0;0|ENABLE-EVENT-LOG|en"
                + "ableEventLog|CHAR|1|0|1|46|1|0;0|DISABLE-EVENT-LOG|disableEventLog|CHAR|1|0|1|47|1|0;0|ENABLE-REV-INCIDENT|enableRevIncident|CHAR|1|0|1|48|1|0;0|DISAB"
                + "LE-REV-INCIDENT|disableRevIncident|CHAR|1|0|1|49|1|0;0|ENABLE-REV-FIX-INCIDENT|enableRevFixIncident|CHAR|1|0|1|50|1|0;0|DISABLE-REV-FIX-INCIDENT|disab"
                + "leRevFixIncident|CHAR|1|0|1|51|1|0;0|ENABLE-FORCE-CLOSE|enableForceClose|CHAR|1|0|1|52|1|0;0|DISABLE-FORCE-CLOSE|disableForceClose|CHAR|1|0|1|53|1|0;0"
                + "|ENABLE-CORRECTION|enableCorrection|CHAR|1|0|1|54|1|0;0|DISABLE-CORRECTION|disableCorrection|CHAR|1|0|1|55|1|0;0|OPEN-MAKE-TRAIN|openMakeTrain|CHAR|1|"
                + "0|1|56|1|0;0|OPEN-CLEAR-TRAIN|openClearTrain|CHAR|1|0|1|57|1|0;0|OPEN-TRAIN-SWAP|openTrainSwap|CHAR|1|0|1|58|1|0;0|OPEN-CHANGE-CONSIST|openChangeConsi"
                + "st|CHAR|1|0|1|59|1|0;0|OPEN-COMBINE-TRAIN|openCombineTrain|CHAR|1|0|1|60|1|0;0|OPEN-SPLIT-CONSIST|openSplitConsist|CHAR|1|0|1|61|1|0;0|OPEN-TRAIN-INCI"
                + "DENT|openTrainIncident|CHAR|1|0|1|62|1|0;0|OPEN-EVENT-LOG|openEventLog|CHAR|1|0|1|63|1|0;0|OPEN-REV-INCIDENT|openRevIncident|CHAR|1|0|1|64|1|0;0|OPEN-"
                + "REV-FIX-INCIDENT|openRevFixIncident|CHAR|1|0|1|65|1|0;0|OPEN-FORCE-CLOSE|openForceClose|CHAR|1|0|1|66|1|0;0|OPEN-CORRECTION|openCorrection|CHAR|1|0|1|"
                + "67|1|0;0|CLICK-MAKE-TRAIN|clickMakeTrain|CHAR|1|0|1|68|1|0;0|CLICK-CLEAR-TRAIN|clickClearTrain|CHAR|1|0|1|69|1|0;0|CLICK-COMBINE-TRAIN|clickCombineTra"
                + "in|CHAR|1|0|1|70|1|0;0|CLICK-CONSIST-CHANGE|clickConsistChange|CHAR|1|0|1|71|1|0;0|CLICK-TRAIN-SPLIT|clickTrainSplit|CHAR|1|0|1|72|1|0;0|CLICK-TRAIN-S"
                + "WAP|clickTrainSwap|CHAR|1|0|1|73|1|0;0|CLICK-EVENT-LOG|clickEventLog|CHAR|1|0|1|74|1|0;0|CLICK-REVENUE-INCD|clickRevenueIncd|CHAR|1|0|1|75|1|0;0|CLICK"
                + "-REV-FIX-INCD|clickRevFixIncd|CHAR|1|0|1|76|1|0;0|CLICK-TRAIN-INCD|clickTrainIncd|CHAR|1|0|1|77|1|0;0|CLICK-FORCE-CLOSE|clickForceClose|CHAR|1|0|1|78|"
                + "1|0;0|CLICK-CORRECTION|clickCorrection|CHAR|1|0|1|79|1|0"),
        Map.entry("MRSVehicleMenu.VH001IW-MESSAGE", "160;0|ERROR-MESSAGE|errorMessage|CHAR|80|0|80|0|1|0;0|ERROR-MESSAGEX|errorMessagex|CHAR|80|0|80|80|1|0"),
        Map.entry("MRSVehicleMenu.VH01A01_DATA", "7747;0|USER-GROUP|userGroup|CHAR|8|0|8|0|1|0;0|USER-PASSWORD|userPassword|CHAR|6|0|6|8|1|0;0|MENU-GUI-NAME|menuGuiName|CHAR|6|0|6|14|1|0;0|TERM-ID|ter"
                + "mId|CHAR|15|0|15|20|1|0;0|NUM-CAR-TYPE|numCarType|NUM|2|0|2|35|1|0;0|CAR_TYPE_ROW|carTypeRow|CHAR|43|0|43|37|20|0;1|CAR-TYPE|carType|CHAR|4|0|4|0|1|0;"
                + "1|CAR-TYPE-DESC|carTypeDesc|CHAR|20|0|20|4|1|0;1|CAR-NO-FROM|carNoFrom|SMALLINT|4|0|2|24|1|0;1|CAR-NO-TO|carNoTo|SMALLINT|4|0|2|26|1|0;1|HRS-TO-NEXT-P"
                + "M|hrsToNextPm|SMALLINT|4|0|2|28|1|0;1|MAX-SCHD-PM-NO|maxSchdPmNo|SMALLINT|4|0|2|30|1|0;1|CNT-DAYS-NXT-WASH|cntDaysNxtWash|SMALLINT|4|0|2|32|1|0;1|CNT-"
                + "DAYS-BIWK-OD|cntDaysBiwkOd|SMALLINT|4|0|2|34|1|0;1|CNT-DAYS-SHAMPO-OD|cntDaysShampoOd|SMALLINT|4|0|2|36|1|0;1|CNT-DAYS-THORO-OD|cntDaysThoroOd|SMALLIN"
                + "T|4|0|2|38|1|0;1|BRK-IN-HRS|brkInHrs|SMALLINT|4|0|2|40|1|0;1|REV-CAR-IND|revCarInd|CHAR|1|0|1|42|1|0;0|NUM-YRD|numYrd|NUM|2|0|2|897|1|0;0|YARD_ROW|yar"
                + "dRow|CHAR|28|0|28|899|25|0;1|YRD|yrd|CHAR|3|0|3|0|1|0;1|YRD-LOC|yrdLoc|CHAR|4|0|4|3|1|0;1|HOME-YRD-IND|homeYrdInd|CHAR|1|0|1|7|1|0;1|YRD-DESC|yrdDesc|"
                + "CHAR|20|0|20|8|1|0;0|NUM-VEH-STN|numVehStn|NUM|2|0|2|1599|1|0;0|VEH_STN_ROW|vehStnRow|CHAR|27|0|27|1601|30|0;1|VEH-LOC|vehLoc|CHAR|4|0|4|0|1|0;1|VEH-L"
                + "OC-DESC|vehLocDesc|CHAR|20|0|20|4|1|0;1|REV-TRAIN-PLAN|revTrainPlan|CHAR|3|0|3|24|1|0;0|NUM-STOR-TRK|numStorTrk|NUM|2|0|2|2411|1|0;0|STOR_TRK_ROW|stor"
                + "TrkRow|CHAR|40|0|40|2413|70|0;1|STOR-TRK-LOC|storTrkLoc|CHAR|4|0|4|0|1|0;1|STOR-TRK-AREA|storTrkArea|CHAR|3|0|3|4|1|0;1|STOR-TRK-TOWER|storTrkTower|CH"
                + "AR|4|0|4|7|1|0;1|STOR-CAPACITY|storCapacity|SMALLINT|4|0|2|11|1|0;1|STOR-LOC|storLoc|CHAR|4|0|4|13|1|0;1|STOR-TRK-DESC|storTrkDesc|CHAR|20|0|20|17|1|0"
                + ";1|REV-TRAIN-PLAN-STOR|revTrainPlanStor|CHAR|3|0|3|37|1|0;0|NUM-VEH-STAT|numVehStat|NUM|2|0|2|5213|1|0;0|VEH_STAT_ROW|vehStatRow|CHAR|42|0|42|5215|25|"
                + "0;1|VEH-STAT|vehStat|CHAR|6|0|6|0|1|0;1|VEH-STAT-DESC|vehStatDesc|CHAR|30|0|30|6|1|0;1|WORST-CASE-RANK|worstCaseRank|SMALLINT|4|0|2|36|1|0;1|NEVER-GO-"
                + "IND|neverGoInd|CHAR|1|0|1|38|1|0;1|VALID-FOR-EVENT|validForEvent|CHAR|1|0|1|39|1|0;1|VALID-FOR-ADD|validForAdd|CHAR|1|0|1|40|1|0;1|VALID-FOR-CHG|valid"
                + "ForChg|CHAR|1|0|1|41|1|0;0|NUM-CON-STAT|numConStat|NUM|2|0|2|6265|1|0;0|CON_STAT_ROW|conStatRow|CHAR|27|0|27|6267|10|0;1|CON-STAT|conStat|CHAR|3|0|3|0"
                + "|1|0;1|IN-USE-IND|inUseInd|CHAR|1|0|1|3|1|0;1|SWAPPED-IND|swappedInd|CHAR|1|0|1|4|1|0;1|WORST-CASE-RANK-CON|worstCaseRankCon|SMALLINT|4|0|2|5|1|0;1|CO"
                + "N-STAT-DESC|conStatDesc|CHAR|20|0|20|7|1|0;0|NUM-WHERE-IS-CAR|numWhereIsCar|NUM|2|0|2|6537|1|0;0|WHERE_IS_CAR_ROW|whereIsCarRow|CHAR|23|0|23|6539|10|0"
                + ";1|WHERE-IS-CAR|whereIsCar|CHAR|3|0|3|0|1|0;1|WHERE-IS-CAR-DESC|whereIsCarDesc|CHAR|20|0|20|3|1|0;0|NUM-VEH-INCD-STAT|numVehIncdStat|NUM|2|0|2|6769|1|"
                + "0;0|VEH_INCD_STAT_ROW|vehIncdStatRow|CHAR|26|0|26|6771|30|0;1|VEH-INCD-STAT|vehIncdStat|CHAR|3|0|3|0|1|0;1|VEH-INCD-STAT-DESC|vehIncdStatDesc|CHAR|20|"
                + "0|20|3|1|0;1|WORST-CASE-RANK-INCD|worstCaseRankIncd|SMALLINT|4|0|2|23|1|0;1|CNT-OPEN-IND|cntOpenInd|CHAR|1|0|1|25|1|0;0|NUM-TOWER|numTower|NUM|2|0|2|7"
                + "551|1|0;0|TOWER_ROW|towerRow|CHAR|24|0|24|7553|4|0;1|TOWER-LOC|towerLoc|CHAR|4|0|4|0|1|0;1|TOWER-DESC|towerDesc|CHAR|20|0|20|4|1|0;0|NUM-SHOP|numShop|"
                + "NUM|2|0|2|7649|1|0;0|SHOP_ROW|shopRow|CHAR|24|0|24|7651|4|0;1|SHOP-LOC|shopLoc|CHAR|4|0|4|0|1|0;1|SHOP-DESC|shopDesc|CHAR|20|0|20|4|1|0"),
        Map.entry("MRSVehicleMenu.VH01A02_CRIT", "14;0|USER-GRP|userGrp|CHAR|8|0|8|0|1|0;0|GUI-NAME|guiName|CHAR|6|0|6|8|1|0"),
        Map.entry("MRSVehicleMenu.VH01A02_DATA", "1445;0|USER-GROUP|userGroup|CHAR|8|0|8|0|1|0;0|USER-PASSWORD|userPassword|CHAR|6|0|6|8|1|0;0|MENU-GUI-NAME|menuGuiName|CHAR|6|0|6|14|1|0;0|TERM-ID|ter"
                + "mId|CHAR|15|0|15|20|1|0;0|USER-GROUP-ACCESS|userGroupAccess|CHAR|47|0|47|35|30|0;1|USER-GRP-X|userGrpX|CHAR|8|0|8|0|1|0;1|GUI-NAME|guiName|CHAR|6|0|6|"
                + "8|1|0;1|PART-NAME|partName|CHAR|32|0|32|14|1|0;1|ACCESS-ALLOW|accessAllow|CHAR|1|0|1|46|1|0")
    );
}
