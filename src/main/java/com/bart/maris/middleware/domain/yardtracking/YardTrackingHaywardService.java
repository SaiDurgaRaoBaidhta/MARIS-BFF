package com.bart.maris.middleware.domain.yardtracking;

import static com.bart.maris.middleware.domain.common.Programs.number;
import static com.bart.maris.middleware.domain.common.Programs.rows;
import static com.bart.maris.middleware.domain.common.Programs.text;

import com.bart.maris.middleware.domain.InvalidRequestException;
import com.bart.maris.middleware.domain.common.Programs;
import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.middleware.legacy.ProgramResult;
import com.bart.maris.middleware.legacy.control.MessageResolver;
import com.bart.maris.rules.yardtracking.HaywardRules;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The Hayward yard update map (old VHYT05I): the cars VHYT07A returns on the tracks and spots of VHYT05IS-LOAD-X, each
 * with the label and colour its per-track group gives (a left orientation first, "$" when SOFTVER is set, GiveAColor's
 * condition), the Maint button's access check (VH01A02), and the old three-click move selection (VHYT05IS-CLICK and its
 * VHYT05IS-CLK-.. groups, {@link HaywardRules}) that opens the car move detail VHYT11I.
 *
 * <p>The spots' click codes (TRAK-POS, e.g. "T-1001") and the track buttons' codes (TRACK-NO) are the screen's own wiring
 * (a spot's group writes VHYT07IW-xx.BUTTON-n, a button shows that field, and its click sends a constant), kept in
 * {@link YardTrackingHaywardData}.
 */
public final class YardTrackingHaywardService {
    static final String SCREEN = "VHYT05I";
    private static final String PKG = YardTrackingMapsService.PKG;

    private final Programs programs;
    private final String yard, guiName, maintPart, pseudoTrack, left;
    private final Map<String, Set<Integer>> tracks;
    /** "track/position" -> the spot's click code; the track buttons: their label and TRACK-NO */
    private final Map<String, String> spotCodes;
    private final List<TrackButton> trackButtons;

    public YardTrackingHaywardService(LegacyProgramService legacy, MessageResolver messages) {
        this.programs = new Programs(legacy, messages);
        this.yard = YardTrackingHaywardData.YARD;
        this.guiName = YardTrackingHaywardData.GUI_NAME;
        this.pseudoTrack = YardTrackingHaywardData.PSEUDO_TRACK;
        this.maintPart = YardTrackingHaywardData.MAINT_PART;
        this.tracks = YardTrackingHaywardData.TRACKS;
        this.left = YardTrackingHaywardData.LEFT;
        this.spotCodes = YardTrackingHaywardData.SPOT_CODES;
        this.trackButtons = YardTrackingHaywardData.TRACK_BUTTONS;
    }

    public record TrackButton(String label, String code) {}

    /** a car on a spot: what the old button shows and its colour rule, and the code its click sends */
    public record Car(String track, int position, String code, String car, String consist, String orientation, String label,
                      String status, String condition, String moveReason, String homeYard) {}

    public record Track(String track, List<Integer> spots) {}

    public record HaywardMap(String yard, String pseudoTrack, boolean maintenance, List<Track> tracks, List<TrackButton> trackButtons,
                             List<Car> cars) {}

    /** one click on the map: a car spot (its code), a track button (its code), or the pseudo track */
    public record Click(String spot, String track, boolean pseudo) {}

    /** the window the clicks open (null while the selection is not complete) and what the old map passes to it */
    public record Selection(String open, Map<String, Object> params) {}

    /** VHYT05IS-INIT-X + -LOAD-X, and VHYTIS-GRP-ACCES for the Maint button */
    public HaywardMap map(String userGroup) {
        ProgramResult r = programs.run("VHYT07A", Map.of("VHYT07A_CRIT", Map.of()));
        Map<String, Car> spots = new LinkedHashMap<>();
        if (r.control().returnCode() != 100) {
            int count = r.control().rowCount();
            List<Map<String, Object>> list = rows(r, "VHYT07A_DATA", "dataRow");
            for (int i = 0; i < Math.min(count, list.size()); i++) {
                Map<String, Object> row = list.get(i);
                String track = text(row, "yrdSubLoc");
                int position = (int) number(row, "posnNo");
                Set<Integer> known = tracks.get(track);
                if (known == null || (!known.isEmpty() && !known.contains(position))) continue;
                spots.put(track + "/" + position, car(row, track, position));                // a later row on a spot replaces an earlier one
            }
        }
        List<Track> t = new ArrayList<>();
        tracks.forEach((k, v) -> t.add(new Track(k, List.copyOf(v))));
        return new HaywardMap(yard, pseudoTrack, maintenanceAllowed(userGroup), t, List.copyOf(trackButtons), new ArrayList<>(spots.values()));
    }

    private Car car(Map<String, Object> row, String track, int position) {
        String car = text(row, "carNo"), orientation = text(row, "vagenOrientation");
        String label = !orientation.isEmpty() && left.contains(orientation) ? orientation + car : car + orientation;
        if (!text(row, "softver").isEmpty()) label = "$" + label;                         // strLib.characterLen(strLib.clip(SOFTVER)) > 0
        return new Car(track, position, spotCodes.get(track + "/" + position), car, text(row, "conNo"), orientation, label, text(row, "vehStat"),
                YardTrackingMapsService.condition(text(row, "vehStat"), text(row, "trainIncdInd"), number(row, "hpmhrs")),
                text(row, "moveReasonCd"), text(row, "homeYrd"));
    }

    /** VHYT01IS-INIT-Y + VHYTIS-GRP-ACCES: the access list denies Maint only when it lists the button with ACCESS-ALLOW "N" */
    public boolean maintenanceAllowed(String userGroup) {
        Map<String, Object> crit = new LinkedHashMap<>();
        crit.put("userGrp", userGroup == null ? "" : userGroup);
        crit.put("guiName", guiName);
        ProgramResult r = programs.run("VH01A02", Map.of("VH01A02_CRIT", crit));
        Object list = r.record("VH01A02_DATA") == null ? null : r.record("VH01A02_DATA").get("userGroupAccess");
        if (list instanceof List<?> rowsList) {
            for (Object o : rowsList) {
                if (o instanceof Map<?, ?> row && maintPart.equals(String.valueOf(row.get("partName") == null ? "" : row.get("partName")).strip())) {
                    return !"N".equals(String.valueOf(row.get("accessAllow") == null ? "" : row.get("accessAllow")).strip());
                }
            }
        }
        return true;
    }

    /**
     * the old map's clicks, replayed on its own groups: a car spot runs VHYT05IS-CLICK (from car, to position, to track; the
     * third click opens VHYT11I), a track button VHYT05IS-TRACK and the pseudo spot VHYT05IS-PSEUDO (each opens VHYT11I)
     */
    public Selection select(List<Click> clicks) {
        if (clicks == null || clicks.isEmpty()) throw new InvalidRequestException("Choose a car or a track on the map.");
        HaywardRules s = new HaywardRules();
        String open = null;
        for (Click c : clicks) {
            if (c.pseudo()) {
                s.pseudo();
                open = "VHYT11I";
            } else if (c.track() != null && !c.track().isBlank()) {
                if (trackButtons.stream().noneMatch(b -> b.code().equals(c.track().strip()))) throw new InvalidRequestException("There is no track " + c.track() + " on the map.");
                s.track(c.track().strip());
                open = "VHYT11I";
            } else {
                String code = c.spot() == null ? "" : c.spot().strip();
                if (!spotCodes.containsValue(code)) throw new InvalidRequestException("There is no spot " + code + " on the map.");
                if (s.click(code)) open = "VHYT11I";
            }
            if (open != null) break;
        }
        if (open == null) return new Selection(null, Map.of());
        // VHYT11I's attributes are bound to VHYT05IW-PASSVALUE (old wiring); its FROM-YRD-SUB-LOC and YRD-SUB-LOC both to FROM-YRD-TRKG-YRD
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("yrdTrkgYrd", s.text("YRD-TRKG-YRD"));
        p.put("fromYrdSubLoc", s.text("FROM-YRD-TRKG-YRD"));
        p.put("positionNoFrom", s.number("FROM-CAR-POSITION"));
        p.put("positionNoTo", s.number("TO-CAR-POSITION"));
        p.put("toYrdSubLoc", s.text("TO-YRD-TRKG-YRD"));
        p.put("yrdSubLoc", s.text("FROM-YRD-TRKG-YRD"));
        return new Selection(open, p);
    }
}
