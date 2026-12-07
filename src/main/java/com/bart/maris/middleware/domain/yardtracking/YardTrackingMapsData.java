package com.bart.maris.middleware.domain.yardtracking;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * The old screens' fixed values this module's services use (texts, map layouts, colours, links), as Java constants.
 * Generated from the old screen bundle (src/test YardTrackingEglValues) by work/partb-tools/partb2-gen.sh;
 * YardTrackingDataTest checks every value against the bundle. Maps and sets keep the old screens' order.
 */
@SuppressWarnings("unused")
public final class YardTrackingMapsData {
    private YardTrackingMapsData() {}

    public static final Map<String, String> YARDS =
            map(
                "dublin", "DPX",
                "dublin-update", "DPX",
                "pittsburg", "PBX",
                "pittsburg-update", "PBX",
                "hayward-shop", null);

    public static final Map<String, String> PSEUDO_TRACKS =
            map(
                "dublin", "T-95",
                "dublin-update", "T-95",
                "pittsburg", "T-95",
                "pittsburg-update", "T-95",
                "hayward-shop", null);

    public static final Map<String, Map<String, Set<Integer>>> TRACKS =
            map(
                "dublin", tracks(
                    "L1:1,2,3,4,5,6,7,8,9,10;L2:1,2,3,4,5,6,7,8,9,10;LTM1:1,2,3,4,5,6,7,8,9,10;"
                    + "LTM2:1,2,3,4,5,6,7,8,9,10;LB1:1,2,3,4,5,6;LB2:1,2,3,4,5,6;"
                    + "LSTOR1:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22;"
                    + "LSTOR2:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22"),
                "dublin-update", tracks(
                    "L1:1,2,3,4,5,6,7,8,9,10;L2:1,2,3,4,5,6,7,8,9,10;LTM1:1,2,3,4,5,6,7,8,9,10;"
                    + "LTM2:1,2,3,4,5,6,7,8,9,10;LB1:1,2,3,4,5,6;LB2:1,2,3,4,5,6;"
                    + "LSTOR1:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22;"
                    + "LSTOR2:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22"),
                "pittsburg", tracks(
                    "C1:1,2,3,4,5,6,7,8,9,10;C2:1,2,3,4,5,6,7,8,9,10;CTM1:1,2,3,4,5,6,7,8,9,10;"
                    + "CTM2:1,2,3,4,5,6,7,8,9,10;C88-3:1,2,3,4,5,6,7,8,9,10;"
                    + "C75-ST2:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20;"
                    + "C75-ST1:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20;"
                    + "CSTOR2:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20;CSTOR3:1,2,3,4,5,6,7,8,9,10"),
                "pittsburg-update", tracks(
                    "C1:1,2,3,4,5,6,7,8,9,10;C2:1,2,3,4,5,6,7,8,9,10;CTM1:1,2,3,4,5,6,7,8,9,10;"
                    + "CTM2:1,2,3,4,5,6,7,8,9,10;C88-3:1,2,3,4,5,6,7,8,9,10;"
                    + "CSTOR2:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20;CSTOR3:1,2,3,4,5,6,7,8,9,10;"
                    + "C75-ST1:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20;"
                    + "C75-ST2:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20"),
                "hayward-shop", tracks(
                    "B-PIT-01:1;B-PIT-02:1;B-PIT-03:1;B-PIT-04:1;B-PIT-05:1;B-PIT-06:1;B-PIT-07:1;B-PIT-08:1;"
                    + "B-PIT-09:1;B-PIT-10:1;B-PIT-11:1;B-PIT-12:1;B-PIT-13:1;B-PIT-14:1;B-PIT-15:1;B-PIT-16:1;"
                    + "B-PIT-17:1;B-PIT-18:1;B-PIT-19:1;B-PIT-20:1;B-PIT-21:1;B-PIT-22:1;B-PIT-23:1;B-PIT-24:1;"
                    + "TT:1,2,3,4,5,6,7,8,9,10;TT-1:1,2,3,4,5,6,7,8;1N-1:1;1N-2:1;ES-1:1;ES-2:1;ES1-N:1;ES2-N:1;"
                    + "ES1-S:1;ES2-S:1;2N-1:;2N-2:;3N-1:;3N-2:;3N-3:;T-24:1,2,3,4,5;WT-N:1;WT-S:1;TC-A:1;TC-B:1;"
                    + "SI-1A:1;SI-1B:1;SI-1C:1;SI-1D:1;SI-1E:1;ST-A:1;ST-B:1;ST-C:1;ST-D:1;1A:1;1B:1;1C:1;2A:1;"
                    + "2B:1;2C:1;3A:1;3B:1;3C:1;1S-1:1;1S-2:1;2S-1:1;3S-1:1;S-25:1,2,3,4,5,6,7,8,9,10;T-23A:1,2,3"));

    public static final Map<String, Map<String, List<String>>> COLOURS =
            map(
                "dublin", map(
                    "HY", List.of("GREEN", "GREY80"),
                    "RY", List.of("BROWN", "GREY80"),
                    "CY", List.of("BLUE", "GREY80"),
                    "DY", List.of("RED", "GREY80"),
                    "*", List.of("BLACK", "GREY80")),
                "dublin-update", null,
                "pittsburg", map(
                    "HY", List.of("GREEN", "GREY80"),
                    "RY", List.of("BROWN", "GREY80"),
                    "CY", List.of("BLUE", "GREY80"),
                    "DY", List.of("RED", "GREY80"),
                    "*", List.of("BLACK", "GREY80")),
                "pittsburg-update", null,
                "hayward-shop", map(
                    "HY", List.of("GREEN"),
                    "RY", List.of("BROWN"),
                    "CY", List.of("BLUE"),
                    "DY", List.of("RED"),
                    "*", List.of("BLACK")));

    public static final Map<String, String> GUI_NAMES =
            map(
                "dublin-update", "VHYT41",
                "pittsburg-update", "VHYT50");

    public static final String MAINT_PART =
            "pbtMaint";

    public static final YardTrackingMap.ShopReport SHOP_REPORT =
            new YardTrackingMap.ShopReport("SHOPSTAT", "HY");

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
