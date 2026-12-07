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
public final class YardTrackingShopAdminData {
    private YardTrackingShopAdminData() {}

    public static final Map<String, List<String>> COLOURS =
            map(
                "HY", List.of("GREEN"),
                "RY", List.of("BROWN"),
                "CY", List.of("BLUE"),
                "DY", List.of("RED"),
                "*", List.of("BLACK"));

    public static final Map<String, String> YARDS =
            map(
                "hayward", "HY",
                "richmond", "RY");

    public static final Map<String, Map<String, Set<Integer>>> TRACKS =
            map(
                "hayward", tracks(
                    "B-PIT-01:1;B-PIT-02:1;B-PIT-03:1;B-PIT-04:1;B-PIT-05:1;B-PIT-06:1;B-PIT-07:1;B-PIT-08:1;"
                    + "B-PIT-09:1;B-PIT-10:1;B-PIT-11:1;B-PIT-12:1;B-PIT-13:1;B-PIT-14:1;B-PIT-15:1;B-PIT-16:1;"
                    + "B-PIT-17:1;B-PIT-18:1;B-PIT-19:1;B-PIT-20:1;B-PIT-21:1;B-PIT-22:1;B-PIT-23:1;B-PIT-24:1;"
                    + "TT-1:1,2,3,4,5,6,7,8;TT:1,2,3,4,5,6,7,8,9,10;1N-1:1;1N-2:1;ES-1:1;ES-2:1;ES1-N:1;ES2-N:1;"
                    + "ES1-S:1;ES2-S:1;1-N:1;2N-1:1;2N-2:1;3N-1:1;3N-2:1;3N-3:1;3N-4:1;T-24:1,2,3,4,5;"
                    + "T-23A:1,2,3;WT-N:1;WT-S:1;TC-A:1;TC-B:1;FOA:1;SI-1A:1;SI-1B:1;SI-1C:1;SI-1D:1;SI-1E:1;"
                    + "ST-1:1,2,3,4,5,6,7,8,9,10;1A:1;1B:1;1C:1;2A:1;2B:1;2C:1;3A:1;3B:1;3C:1;1S-1:1;1S-2:1;"
                    + "2S-1:1;3S-1:1;S-25:1,2,3,4,5,6,7,8,9,10;ST-A:1;ST-B:1;ST-C:1;ST-D:1"),
                "richmond", tracks(
                    "B-PIT-01:1;B-PIT-02:1;B-PIT-03:1;B-PIT-04:1;B-PIT-05:1;B-PIT-06:1;RR-01:1,2,3,4,5;"
                    + "RR-02:1,2,3,4,5;RR-03:1,2,3,4,5,6,7,8;1A:1;1B:1;1C:1;1D:1;2A:1;2B:1;2C:1;2D:1;3A:1;3B:1;"
                    + "3C:1;3D:1;BP-1A:1;BP-1B:1;BP-2A:1;RRP-2A:1;RRP-2B:1;RRP-2C:1;RRP-3A:1;RRP-3B:1;RRP-3C:1;"
                    + "RRP-3D:1;RT-91A:1;RT-91B:1;S8-BP:1;TR-1A:1;BP-1C:1;RT-92:1,2,3,4;TA-1:1;TA-2:1;TA-3:1;"
                    + "TR1-A:1;TR1-B:1;TR1-C:1;TR1-D:1;WT-1:1;S-1:1,2;S-2:1,2;S-3:1,2;TR-1:1,2,3,4;WT-0:1;"
                    + "BP-0A:1;TA-4:1;TA-5:1;TA-6:1"));

    public static final Map<String, YardTrackingShopAdminService.Report> REPORTS =
            map(
                "hayward", new YardTrackingShopAdminService.Report("SHOPSTAT", "HY"),
                "richmond", new YardTrackingShopAdminService.Report("SHOPSTAT", "RY"));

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
