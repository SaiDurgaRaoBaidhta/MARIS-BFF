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
public final class YardTrackingShopMapsData {
    private YardTrackingShopMapsData() {}

    public static final Map<String, List<String>> COLOURS =
            map(
                "HY", List.of("GREEN"),
                "RY", List.of("BROWN"),
                "CY", List.of("BLUE"),
                "DY", List.of("RED"),
                "*", List.of("BLACK"));

    public static final Map<String, Map<String, Set<Integer>>> TRACKS =
            map(
                "concord-shop", tracks(
                    "B-PIT-01:1;B-PIT-02:1;B-PIT-03:1;B-PIT-04:1;B-PIT-05:1;B-PIT-06:1;RR-01:1,2,3,4,5,6;"
                    + "RR-02:1,2,3,4,5,6,7;RR-03:1,2,3,4;1A:1;1B:1;2A:1;2B:1;2C:1;2D:1;3A:1;3B:1;3C:1;3D:1;"
                    + "S7-1:1;S7-2:1;S7-3:1;S7-4:1;S6-1:1;S6-2:1;S6-3:1;S6-4:1;S6-5:1;S6-6:1;S5-1:1;S5-2:1;"
                    + "S5-3:1;S5-4:1;S5-5:1;S5-6:1;MT-1:1;MT-2:1;MT-3:1;MT-4:1;RRBP-2:1;RRBP-3:1;S8-1:1;S8-2:1;"
                    + "S1-N:1;S2-N:1;RRBP-2B:1;RRBP-3B:1;RM-1:1;RM-2:1;RM-3:1;RM-4:1;SN-TF:1,2,3,4,5,6,7,8,9,10"),
                "richmond-shop", tracks(
                    "B-PIT-01:1;B-PIT-02:1;B-PIT-03:1;B-PIT-04:1;B-PIT-05:1;B-PIT-06:1;RR-01:1,2,3,4,5;"
                    + "RR-02:1,2,3,4,5;RR-03:1,2,3,4,5,6,7,8;1A:1;1B:1;1C:1;1D:1;2A:1;2B:1;2C:1;2D:1;3A:1;3B:1;"
                    + "3C:1;3D:1;BP-1A:1;BP-1B:1;BP-2A:1;RRP-2A:1;RRP-2B:1;RRP-2C:1;RRP-3A:1;RRP-3B:1;RRP-3C:1;"
                    + "RRP-3D:1;RT-91A:1;RT-91B:1;S8-BP:1;TR-1A:1;BP-1C:1;RT-92:1,2,3,4;TA-1:1;TA-2:1;TA-3:1;"
                    + "TR1-A:1;TR1-B:1;TR1-C:1;TR1-D:1;WT-1:1;S-1:1,2;S-2:1,2;S-3:1,2;TR-1:1,2,3,4;WT-0:1;"
                    + "BP-0A:1;TA-4:1;TA-5:1;TA-6:1"));

    public static final Map<String, YardTrackingMap.ShopReport> REPORTS =
            map(
                "concord-shop", new YardTrackingMap.ShopReport("SHOPSTAT", "CY"),
                "richmond-shop", new YardTrackingMap.ShopReport("SHOPSTAT", "RY"));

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
