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
public final class YardTrackingTrackData {
    private YardTrackingTrackData() {}

    public static final String REASON_NO_REASONS =
            " ";

    public static final String REASON_SELECT_NEW =
            "Please select new reason code to change.";

    public static final String REASON_NOT_CHANGED =
            "Reason not changed - Update is not  performed";

    public static final String REASON_DB_CHANGED =
            "Data base has changed - Reason not same.  Update is not processed.";

    public static final List<String> REASON_CHANGED =
            List.of("Reason code ", " for car ", " has been changed to  ");

    public static final String REPORT_NO_YARD =
            " ";

    public static final String REPORT_ALL =
            "ALL";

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
