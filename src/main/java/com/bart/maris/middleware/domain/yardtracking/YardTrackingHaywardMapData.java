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
public final class YardTrackingHaywardMapData {
    private YardTrackingHaywardMapData() {}

    public static final String YARD =
            "HY";

    public static final String PSEUDO_YARD =
            "HY";

    public static final String PRINT_YARD =
            "HY";

    public static final Map<String, Set<Integer>> LAYOUT =
            tracks(
                "T-10:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21;"
                + "T-11:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18;"
                + "T-12:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15;T-13:1,2,3,4,5,6,7,8,9,10,11,12;"
                + "T-14:1,2,3,4,5,6,7,8,9,10,11,12;T-15:1,2,3,4,5,6,7,8,9,10,11,12;"
                + "T-16:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20;"
                + "T-17:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20;"
                + "T-18:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20;"
                + "T-19:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16;T-20:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16;"
                + "T-21:1,2,3,4,5,6,7,8,9,10,11,12,13;T-22:1,2,3,4,5,6,7,8,9,10,11,12,13;"
                + "T-23:1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21;YT:1;T-24:1,2,3,4,5;"
                + "S-25:1,2,3,4,5,6,7,8,9,10;TF01:1,2,3,4,5,6,7,8,9,10;TF02:1,2,3,4,5,6,7,8,9,10;"
                + "TF03:1,2,3,4,5,6,7,8,9,10;TF04:1,2,3,4,5,6,7,8,9,10;TF05:1,2,3,4,5,6,7,8,9,10;"
                + "TF06:1,2,3,4,5,6,7,8,9,10;TF07:1,2,3,4,5,6,7,8,9,10;TF08:1,2,3,4,5,6,7,8,9,10;"
                + "R91:1,2,3,4,5,6,7,8;R92:1,2,3,4;R93:1,2,3;TT:1,2,3,4,5,6,7,8,9,10;TT-1:1,2,3,4,5,6,7,8;"
                + "T-23A:1,2,3");

    public static final Map<String, List<String>> COLOURS =
            map(
                "HY", List.of("GREEN", "GREY90"),
                "RY", List.of("BROWN", "GREY90"),
                "CY", List.of("BLUE", "GREY90"),
                "DY", List.of("RED", "GREY90"),
                "*", List.of("BLACK", "GREY90"));

    public static final List<YardTrackingHaywardMapService.Spot> SPOTS =
            List.of(
                new YardTrackingHaywardMapService.Spot("T-10", "T-10"),
                new YardTrackingHaywardMapService.Spot("T-11", "T-11"),
                new YardTrackingHaywardMapService.Spot("T-12", "T-12"),
                new YardTrackingHaywardMapService.Spot("T-13", "T-13"),
                new YardTrackingHaywardMapService.Spot("T-14", "T-14"),
                new YardTrackingHaywardMapService.Spot("T-15", "T-15"),
                new YardTrackingHaywardMapService.Spot("T-16", "T-16"),
                new YardTrackingHaywardMapService.Spot("T-17", "T-17"),
                new YardTrackingHaywardMapService.Spot("T-18", "T-18"),
                new YardTrackingHaywardMapService.Spot("T-19", "T-19"),
                new YardTrackingHaywardMapService.Spot("T-20", "T-20"),
                new YardTrackingHaywardMapService.Spot("T-21", "T-21"),
                new YardTrackingHaywardMapService.Spot("T-22", "T-22"),
                new YardTrackingHaywardMapService.Spot("T-23", "T-23"),
                new YardTrackingHaywardMapService.Spot("T-24", "T-24"),
                new YardTrackingHaywardMapService.Spot("TF-01", "TF01"),
                new YardTrackingHaywardMapService.Spot("TF-02", "TF02"),
                new YardTrackingHaywardMapService.Spot("TF03", "TF03"),
                new YardTrackingHaywardMapService.Spot("TF04", "TF04"),
                new YardTrackingHaywardMapService.Spot("TF05", "TF05"),
                new YardTrackingHaywardMapService.Spot("TF06", "TF06"),
                new YardTrackingHaywardMapService.Spot("TF07", "TF07"),
                new YardTrackingHaywardMapService.Spot("TF08", "TF08"),
                new YardTrackingHaywardMapService.Spot("TT", "TT"),
                new YardTrackingHaywardMapService.Spot("R91", "R91"),
                new YardTrackingHaywardMapService.Spot("R92", "R92"),
                new YardTrackingHaywardMapService.Spot("R93", "R93"),
                new YardTrackingHaywardMapService.Spot("PSEUDO TRACK", "T-95"),
                new YardTrackingHaywardMapService.Spot("TT-1", "TT-1"),
                new YardTrackingHaywardMapService.Spot("S-25", "S-25"),
                new YardTrackingHaywardMapService.Spot("TURN", "YT"),
                new YardTrackingHaywardMapService.Spot("T-23A", "T-23A"));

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
