package com.bart.maris.middleware.domain.yardreports;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * The old screens' fixed values this module's services use (texts, map layouts, colours, links), as Java constants.
 * Generated from the old screen bundle (src/test YardReportsEglValues) by work/partb-tools/partb2-gen.sh;
 * YardReportsDataTest checks every value against the bundle. Maps and sets keep the old screens' order.
 */
@SuppressWarnings("unused")
public final class YardReportsData {
    private YardReportsData() {}

    public static final String OTHER_YARD =
            "*";

    public static final Map<String, String> MAP_YARDS =
            map(
                "berryessa", "SVB",
                "millbrae", "MBX",
                "daly-city-yard", "DY",
                "concord-yard", "CY",
                "daly-city-shop", null,
                "concord-shop", null,
                "richmond-yard", "RY");

    public static final Map<String, Map<String, Set<Integer>>> MAP_TRACKS =
            map(
                "berryessa", tracks(
                    "S-1:1,2,3,4,5,6,7,8,9,10;S-2:1,2,3,4,5,6,7,8,9,10;TM4:1,2,3,4,5,6,7,8,9,10;"
                    + "TM3:1,2,3,4,5,6,7,8,9,10;SSTOR1:1,2,3,4,5,6,7,8,9,10;SSTOR2:1,2,3,4,5,6,7,8,9,10;"
                    + "SSTOR3:1,2,3,4,5,6,7,8,9,10"),
                "millbrae", tracks(
                    "TM5:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18;"
                    + "TM7:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18;TM4:1,2,3,4,5,6,7,8,9,10;"
                    + "TM6:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17;W-3:1,2,3,4,5,6,7,8,9,10;"
                    + "W-1:1,2,3,4,5,6,7,8,9,10;W-2:1,2,3,4,5,6,7,8,9,10;Y-3:1,2,3,4,5,6,7,8,9,10;"
                    + "Y-1:1,2,3,4,5,6,7,8,9,10;Y-2:1,2,3,4,5,6,7,8,9,10"),
                "daly-city-yard", tracks(
                    "DTF-01:1,2,3,4,5,6,7,8,9,10;DTF-02:1,2,3,4,5,6,7,8,9,10,11,12,13,14;"
                    + "DTF-03:1,2,3,4,5,6,7,8,9,10,11,12,13;DTF-04:1,2,3,4,5,6,7,8,9,10;RR-1A:1,2;SS-06:1,2;"
                    + "RT-1:1,2,3,4,5,6,7;RT-2:1,2,3,4;YT:1;ST-03:1,2,3,4;ST-04:1,2,3,4,5,6,7,8;"
                    + "ST-05:1,2,3,4,5,6,7,8,9,10;ST-06:1,2,3,4,5,6,7,8,9,10,11,12,13;"
                    + "ST-07:1,2,3,4,5,6,7,8,9,10,11,12,13;ST-08:1,2,3,4,5,6,7,8,9,10,11,12,13;"
                    + "ST-09:1,2,3,4,5,6,7,8,9,10,11,12;ST-10:1,2,3,4,5,6,7,8,9,10,11,12;"
                    + "ST-11:1,2,3,4,5,6,7,8,9,10,11,12,13,14;ST-12:1,2,3,4,5,6,7,8,9,10,11,12,13;"
                    + "ST-13:1,2,3,4,5,6,7,8"),
                "concord-yard", tracks(
                    "TF-01:1,2,3,4,5,6,7,8,9,10;TF-02:1,2,3,4,5,6,7,8,9,10;TF-03:1,2,3,4,5,6,7,8,9,10;"
                    + "TF-04:1,2,3,4,5,6,7,8,9,10;TF-05:1,2,3,4,5,6,7,8,9,10;TF-06:1,2,3,4,5,6,7,8,9,10;"
                    + "TF-07:1,2,3,4,5,6,7,8,9,10;RR-01:1,2,3,4,5,6;RR-02:1,2,3,4,5,6,7;RR-03:1,2,3,4;"
                    + "R-90:1,2,3,4,5,6,7,8,9,10;R-91:1,2,3,4,5,6,7,8,9,10;R-92:1,2,3;R-93:1;ST-07:1,2,3,4,5;"
                    + "ST-08:1,2,3,4,5,6,7;ST-09:1,2,3,4,5,6,7,8,9;ST-10:1,2,3,4,5,6,7,8,9,10,11;"
                    + "ST-11:1,2,3,4,5,6,7,8,9,10,11,12;ST-12:1,2,3,4,5,6,7,8,9,10,11,12,13;"
                    + "ST-13:1,2,3,4,5,6,7,8,9,10,11,12,13,14;ST-14:1,2,3,4,5,6,7,8,9,10,11,12;YT:1;"
                    + "ST-15:1,2,3,4,5,6,7,8,9,10,11,12;ST-16:1,2,3,4,5,6,7,8,9,10;ST-17:1,2,3,4,5,6,7,8,9;"
                    + "ST-18:1,2,3,4,5,6,7;ST-19:1,2,3,4,5,6,7,8;ST-20:1,2,3,4,5,6,7,8,9,10;"
                    + "ST-21:1,2,3,4,5,6,7,8,9,10;ST-22:1,2,3,4,5,6,7,8;ST-23:1,2;"
                    + "ST-24:1,2,3,4,5,6,7,8,9,10,11,12;ST-25:1,2,3,4,5,6,7,8,9,10,11,12,13,14;"
                    + "ST-26:1,2,3,4,5,6,7,8,9,10,11,12,13,14"),
                "daly-city-shop", tracks(
                    "B-PIT-01:1;B-PIT-02:1;B-PIT-03:1;B-PIT-04:1;B-PIT-05:1;B-PIT-06:1;ST-13:1,2,3,4,5,6,7,8;"
                    + "RR-1BP:1;RR-2BP:1;S-1A:1;S-1B:1;S-1WP:1;S-2A:1;S-2B:1;S-2WP:1;S-3A:1;S-3B:1;S-3N:1;"
                    + "SS-2A:1;SS-2B:1;SS-4A:1;SS-4B:1;SS-3A:1;SS-3B:1;SS-5A:1;SS-5B:1;SS-5C:1;SS-5D:1;WT-3A:1;"
                    + "WT-3B:1;WT-3C:1;WT-1:1;RR-1A:1,2;RR-1B:1;SS-06:1,2;RR-2A:1;RR-2B:1;RR-3A:1;RR-3B:1"),
                "concord-shop", tracks(
                    "B-PIT-01:1;B-PIT-02:1;B-PIT-03:1;B-PIT-04:1;B-PIT-05:1;B-PIT-06:1;RR-01:1,2,3,4,5,6;"
                    + "RR-02:1,2,3,4,5,6,7;RR-03:1,2,3,4;RRBP-2:1;RRBP-3:1;RRBP-2B:1;RRBP-3B:1;1A:1;1B:1;2A:1;"
                    + "2B:1;2C:1;2D:1;3A:1;3B:1;3C:1;3D:1;S7-1:1;S7-2:1;S7-3:1;S7-4:1;S6-1:1;S6-2:1;S6-3:1;"
                    + "S6-4:1;S6-5:1;S6-6:1;S5-1:1;S5-2:1;S5-3:1;S5-4:1;S5-5:1;S5-6:1;MT-1:1;MT-2:1;MT-3:1;"
                    + "MT-4:1;S8-1:1;S8-2:1;S1-N:1;S2-N:1;RM-1:1;RM-2:1;RM-3:1;RM-4:1;SN-TF:1,2,3,4,5,6,7,8,9,10"),
                "richmond-yard", tracks(
                    "RR-01:1,2,3,4,5;RR-02:1,2,3,4,5;RR-03:1,2,3,4,5,6,7,8;RT-91:1,2;RT-92:1,2,3,4;"
                    + "ST-06:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16;ST-07:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15;"
                    + "ST-08:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16;"
                    + "ST-09:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19;ST-10:1,2,3,4,5,6,7,8,9,10;"
                    + "ST-11:1,2,3,4,5,6,7,8,9,10,11;ST-12:1,2,3,4,5,6,7,8,9,10,11,12;"
                    + "ST-13:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15;ST-14:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17;"
                    + "ST-15:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17;"
                    + "ST-16:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17;"
                    + "ST-17:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18;ST-18:1,2,3,4,5,6,7,8,9,10;"
                    + "TF-01:1,2,3,4,5,6,7,8,9,10;TF-02:1,2,3,4,5,6,7,8,9,10;TF-03:1,2,3,4,5,6,7,8,9,10;"
                    + "TF-04:1,2,3,4,5,6,7,8,9,10;TF-05:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16;TR-1:1,2,3,4;"
                    + "S-1:1,2;S-2:1,2;S-3:1,2;YT:1"));

    public static final Map<String, Map<String, List<String>>> MAP_COLOURS =
            map(
                "berryessa", map(
                    "HY", List.of("GREEN", "GREY55"),
                    "RY", List.of("DARK ORANGE", "LIGHT YELLOW"),
                    "CY", List.of("YELLOW", "GREY55"),
                    "DY", List.of("RED", "LIGHT YELLOW"),
                    "*", List.of("BLACK", "GREY80")),
                "millbrae", map(
                    "HY", List.of("GREEN", "GREY55"),
                    "RY", List.of("DARK ORANGE", "LIGHT YELLOW"),
                    "CY", List.of("YELLOW", "GREY55"),
                    "DY", List.of("RED", "LIGHT YELLOW"),
                    "*", List.of("BLACK", "GREY80")),
                "daly-city-yard", map(
                    "HY", List.of("GREEN", "GREY90"),
                    "RY", List.of("BROWN", "GREY90"),
                    "CY", List.of("BLUE", "GREY90"),
                    "DY", List.of("RED", "GREY90"),
                    "*", List.of("BLACK", "GREY90")),
                "concord-yard", map(
                    "HY", List.of("GREEN", "GREY80"),
                    "RY", List.of("BROWN", "GREY80"),
                    "CY", List.of("BLUE", "GREY80"),
                    "DY", List.of("RED", "GREY80"),
                    "*", List.of("BLACK", "GREY80")),
                "daly-city-shop", map(
                    "HY", List.of("GREEN"),
                    "RY", List.of("BROWN"),
                    "CY", List.of("BLUE"),
                    "DY", List.of("RED"),
                    "*", List.of("BLACK")),
                "concord-shop", map(
                    "HY", List.of("GREEN"),
                    "RY", List.of("BROWN"),
                    "CY", List.of("BLUE"),
                    "DY", List.of("RED"),
                    "*", List.of("BLACK")),
                "richmond-yard", map(
                    "HY", List.of("GREEN", "GREY80"),
                    "RY", List.of("BROWN", "GREY80"),
                    "CY", List.of("BLUE", "GREY80"),
                    "DY", List.of("RED", "GREY80"),
                    "*", List.of("BLACK", "GREY80")));

    public static final Map<String, String> MAP_BACKGROUNDS =
            map(
                "berryessa", null,
                "millbrae", null,
                "daly-city-yard", null,
                "concord-yard", null,
                "daly-city-shop", "GREY80",
                "concord-shop", null,
                "richmond-yard", null);

    public static final String SYSTEM_WIDE_YARD =
            "SW";

    public static final List<String> SYSTEM_WIDE_PLACES =
            List.of("MACART", "BAYFAIR", "M90", "OKS");

    public static final String MOVE_SAME_YARD =
            "Cars or consists can not be moved from the same yard.";

    public static final String MOVE_NO_YARD =
            "Please select yard for the car to move";

    public static final String MOVE_NO_ROOM =
            "No room for the cars move to the new yard T-95";

    public static final String MOVE_MOVED_FROM =
            "Cars are successfully moved from ";

    public static final String MOVE_MOVED_TO =
            ",  to  ";

    public static final String PSEUDO_ALL =
            "ALL";

    public static final String PSEUDO_DB_CHANGED =
            "Database has been changed.  Please re-select Yard.";

    public static final String PSEUDO_YARD_SELECTED =
            " Yard is selected. Please enter new Pseudo ";

    public static final String PSEUDO_NO_CONSIST =
            " Yard has no consist.  Please select car from track";

    public static final String PSEUDO_NO_CON_NO =
            " Please Enter new CON NO before create a Pseudo";

    public static final String PSEUDO_NO_CON_NO_PARTIAL =
            " Please Enter new CON NO before create a partial Pseudo";

    public static final String PSEUDO_CREATED =
            " pseudo consist is created";

    public static final String PSEUDO_CREATED_PARTIAL =
            " partial pseudo consist is created";

    public static final String PSEUDO_LESS_THAN_TWO =
            "Pseudo has less than 2 Car.  Please Add more car";

    public static final String PSEUDO_NO_CAR =
            "Pseudo has no Car.  Please Add more car";

    public static final String PSEUDO_OUT_OF_RANGE =
            "-Con No out of range.";

    public static final String PSEUDO_NOT_NUMERIC =
            "-Con No is not numeric.";

    public static final String PSEUDO_TRAIN_IS =
            "  Train ";

    public static final String PSEUDO_ALREADY_IN =
            " already exists in ";

    public static final String PSEUDO_YARD_DOT =
            " yard.";

    public static final String PSEUDO_ENTER_ANOTHER =
            "Please enter another train number.";

    public static final String PSEUDO_BAD_MID =
            "-Invalid car type.";

    public static final String PSEUDO_MID_INCIDENT =
            "-Train Incident.";

    public static final String PSEUDO_MID_RED =
            "-Not servicable.";

    public static final String PSEUDO_BAD_END =
            "-Invalid type for end car.";

    public static final String PSEUDO_END_INCIDENT =
            "-Train Incident.";

    public static final String PSEUDO_END_RED =
            "-Not servicable.";

    public static final String PSEUDO_NO_ORIENTATION =
            "-Invalid orientation.";

    public static final String PSEUDO_MOVED_BACK =
            " car is moved back to the track it was in before.";

    public static final String PSEUDO_MOVED =
            " car is moved. ";

    public static final String PSEUDO_NO_CAR_OR_TRACK =
            "No car/track selected.  Please select a car/track before press MOVE button";

    public static final String PSEUDO_TRACK_FULL =
            " Car can not be moved. Please select another track. No room on Track ";

    public static final Set<String> PSEUDO_MID_TYPES =
            set("B1", "B2", "C1", "C2", "D1", "E1", "L1", "M1", "K1", "K2");

    public static final Set<String> PSEUDO_END_TYPES =
            set("A1", "A2", "C1", "C2", "D1", "L1");

    public static final Set<String> PSEUDO_END_TYPES_NEEDING_ATO =
            set("C1", "C2", "D1", "L1");

    @SafeVarargs
    private static <T> Set<T> set(T... items) {
        return Collections.unmodifiableSet(new LinkedHashSet<>(List.of(items)));
    }

    /** key, value, key, value ... (values may be null), in order */
    @SuppressWarnings("unchecked")
    private static <K, V> Map<K, V> map(Object... kv) {
        Map<K, V> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((K) kv[i], (V) kv[i + 1]);
        return Collections.unmodifiableMap(m);
    }

    /** a map layout: "TRACK:spot,spot;TRACK:;..." (no spots: a one-spot track), track order kept, spots ascending */
    private static Map<String, Set<Integer>> tracks(String table) {
        Map<String, Set<Integer>> m = new LinkedHashMap<>();
        for (String entry : table.split(";")) {
            int c = entry.lastIndexOf(':');
            Set<Integer> spots = new TreeSet<>();
            for (String s : entry.substring(c + 1).split(",")) if (!s.isEmpty()) spots.add(Integer.parseInt(s));
            m.put(entry.substring(0, c), Collections.unmodifiableSet(spots));
        }
        return Collections.unmodifiableMap(m);
    }
}
