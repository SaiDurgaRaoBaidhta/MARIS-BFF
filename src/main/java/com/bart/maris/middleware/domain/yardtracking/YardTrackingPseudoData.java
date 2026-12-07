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
public final class YardTrackingPseudoData {
    private YardTrackingPseudoData() {}

    public static final String ALL =
            "ALL";

    public static final String OPENING =
            "Please select the Yard you want to display. ";

    public static final String ALL_FROM =
            "AAA";

    public static final String ALL_TO =
            "ZZZ";

    public static final String SELECTED =
            " Yard is selected.";

    public static final String NO_CONSIST =
            " Yard has no consist";

    public static final String CHANGED =
            "Database has been changed.  Please re-select Yard.";

    public static final String RED =
            "RED";

    public static final String BLACK =
            "BLACK";

    public static final List<String> SERVICEABLE =
            List.of("GO", "USABLE");

    public static final int PAGE_SIZE =
            4;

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
