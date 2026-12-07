package com.bart.maris.middleware.domain.yardtracking;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.support.Differential;
import com.bart.maris.middleware.support.Parity;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The Java rules of the Hayward map's car move selection (old VHYT05I's VHYT05IS-CLICK, -CLK-.., -TRACK, -PSEUDO, which open
 * VHYT11I) against the engine-run original: every spot and track of the map, in random click sequences; and the map itself.
 */
class YardTrackingHaywardDifferentialTest {
    static final List<String> POOL = Differential.literals("MRSYardTracking.RUIFunctions.egl", "VHYT05", "T-10", "T-11", "TF01", "R91", "HY");
    static List<String> spots, tracks;

    @BeforeAll
    @SuppressWarnings("unchecked")
    static void codes() throws ReflectiveOperationException {
        YardTrackingHaywardService s = new YardTrackingHaywardService(null, null);
        Field f = YardTrackingHaywardService.class.getDeclaredField("spotCodes");
        f.setAccessible(true);
        spots = new ArrayList<>(((Map<String, String>) f.get(s)).values());
        Field t = YardTrackingHaywardService.class.getDeclaredField("trackButtons");
        t.setAccessible(true);
        tracks = new ArrayList<>();
        for (YardTrackingHaywardService.TrackButton b : (List<YardTrackingHaywardService.TrackButton>) t.get(s)) tracks.add(b.code());
    }

    static EngineYardTrackingHaywardService oldApi(Differential d) {
        return new EngineYardTrackingHaywardService(d.legacy(), d.messages(), Parity.bundle(), d.clock);
    }

    static YardTrackingHaywardService newApi(Differential d) {
        return new YardTrackingHaywardService(d.legacy(), d.messages());
    }

    static void same(int seeds, Function<Differential, Object> o, Function<Differential, Object> n) {
        assertThat(Differential.compare(seeds, POOL, Map.of(), o, n)).isEmpty();
    }

    /** "spot:CODE", "track:CODE", "pseudo" */
    static void clicks(List<String> list) {
        List<EngineYardTrackingHaywardService.Click> a = new ArrayList<>();
        List<YardTrackingHaywardService.Click> b = new ArrayList<>();
        for (String c : list) {
            if (c.equals("pseudo")) {
                a.add(new EngineYardTrackingHaywardService.Click(null, null, true));
                b.add(new YardTrackingHaywardService.Click(null, null, true));
            } else if (c.startsWith("track:")) {
                a.add(new EngineYardTrackingHaywardService.Click(null, c.substring(6), false));
                b.add(new YardTrackingHaywardService.Click(null, c.substring(6), false));
            } else {
                a.add(new EngineYardTrackingHaywardService.Click(c.substring(5), null, false));
                b.add(new YardTrackingHaywardService.Click(c.substring(5), null, false));
            }
        }
        same(1, d -> oldApi(d).select(a), d -> newApi(d).select(b));
    }

    @ParameterizedTest
    @CsvSource(value = {"spot:T-1001;spot:T-1002;spot:T-1101", "spot:T-1001;spot:T-1101;spot:T-1103", "spot:T-1001;spot:T-1002", "track:T-10", "pseudo",
            "spot:TF0101;spot:R-9102;spot:R-9102", "spot:T-2A01;spot:T-2A02;spot:T-2A03;spot:T-2A01;spot:T-2A02;spot:T-2A03",
            "spot:T-2301;spot:T-2A02;spot:T-2A03", "spot:XX99", "track:NOPE", "spot:T-1001;track:T-11", "spot:T-1001;pseudo"}, delimiter = '|')
    void fixedClicks(String list) {
        clicks(list == null ? List.of() : List.of(list.split(";")));
    }

    /** every spot as the first, second and third click, with spots of the same track and of others */
    @Test
    void everySpot() {
        Random r = new Random(7);
        for (String s : spots) {
            String sameTrack = spots.stream().filter(x -> x.substring(0, 4).equals(s.substring(0, 4))).skip(r.nextInt(2)).findFirst().orElse(s);
            String other = spots.get(r.nextInt(spots.size()));
            clicks(List.of("spot:" + s, "spot:" + sameTrack, "spot:" + other));
            clicks(List.of("spot:" + other, "spot:" + s, "spot:" + s));
            clicks(List.of("spot:" + s, "spot:" + s, "spot:" + s, "spot:" + other));
        }
        for (String t : tracks) clicks(List.of("track:" + t));
    }

    @Test
    void randomClicks() {
        for (int k = 0; k < 300; k++) {
            Random r = new Random(k);
            List<String> list = new ArrayList<>();
            for (int i = 1 + r.nextInt(7); i > 0; i--) {
                int what = r.nextInt(20);
                list.add(what == 0 ? "pseudo" : what == 1 ? "track:" + tracks.get(r.nextInt(tracks.size())) : "spot:" + spots.get(r.nextInt(spots.size())));
            }
            clicks(list);
        }
    }

    @Test
    void theMap() {
        same(60, d -> oldApi(d).map("G1"), d -> newApi(d).map("G1"));
    }
}
