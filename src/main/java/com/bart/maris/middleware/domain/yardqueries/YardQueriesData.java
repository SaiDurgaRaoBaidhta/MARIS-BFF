package com.bart.maris.middleware.domain.yardqueries;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * The old screens' fixed values this module's services use (texts, map layouts, colours, links), as Java constants.
 * Generated from the old screen bundle (src/test YardQueriesEglValues) by work/partb-tools/partb2-gen.sh;
 * YardQueriesDataTest checks every value against the bundle. Maps and sets keep the old screens' order.
 */
@SuppressWarnings("unused")
public final class YardQueriesData {
    private YardQueriesData() {}

    public static final Map<String, String> SHOPS =
            map(
                "HY", "HAYWARD SHOP",
                "CY", "CONCORD SHOP",
                "RY", "RICHMOND SHOP",
                "DY", "DALY CITY SHOP",
                "DPX", "DUBLIN/PLEASANTON",
                "PBX", "PITTSBURG/BAYPOINT",
                "MBX", "MILLBRAE STORAGE",
                "SVB", "BERRYESSA STORAGE");

    public static final String DEFAULT_SHOP =
            "HAYWARD SHOP";

    public static final String TRANSFER_TRACK =
            "T-24 T-23A";

    public static final List<String> REPORTS =
            List.of("SHOPSTAT", "YARD-LOC", "CAR-HIST", "YARDHIST", "0400-RPT", "OSDETAIL", "OOSSUM", "04XX-RPT");

    public static final String BAD_RANGE =
            "You Have Entered an Invalid Date Range";

    public static final String SUBMITTED =
            "The Report You Requested Has Been Submitted, You Make Pick It Up at your Selected printer";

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
