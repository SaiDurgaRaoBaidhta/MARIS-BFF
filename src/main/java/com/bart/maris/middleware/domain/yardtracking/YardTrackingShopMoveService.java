package com.bart.maris.middleware.domain.yardtracking;

import com.bart.maris.middleware.domain.InvalidRequestException;
import com.bart.maris.middleware.domain.common.LegacyBackend;
import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.rules.Backend;
import com.bart.maris.rules.yardtracking.ShopMoveRules;
import java.util.List;
import java.util.Locale;

/**
 * The shop car move (old VHYT03I, opened by the shop administration maps VHYT10I / VHYT95I after their second click) and
 * its reason check window (old VHYT42I). The car's details and current reason (VHYT03D, VHYT03E), the reason codes
 * (VHYT03A) and the shop's locations (VHYT03B), the "new location occupied" check (VHYT03J), and Update, which writes
 * a reason change only (VHYT03G) or a move (VHYT03H). The rules are in {@link ShopMoveRules}.
 */
public final class YardTrackingShopMoveService {
    /** VHYT42I: its window title, question and buttons */
    private static final Question QUESTION = new Question("Reason Code Change Verification Window",
            "Reason code was not changed. Please verify current reason is still valid", "Reason Is Not Changing", "Change Reason", null);

    private final Backend backend;
    private final String terminal;

    public YardTrackingShopMoveService(LegacyProgramService legacy, String terminal) {
        this.backend = new LegacyBackend(legacy);
        this.terminal = terminal == null ? "" : terminal;
    }

    /** what the opening map passes (VHYT10IW-PASSVALUE and VHYT03IW-PASSVALUE's positions) */
    public record Context(String carNo, String yrdTrkgYrd, String yrdSubLoc, String newYrdLoc, String carNo2, Integer posnNoFrom,
                          Integer posnNoTo, String whichGui) {}

    public record Choice(String code, String text) {}

    /** the window's content after it opens (or after a car is typed) */
    public record View(String carNo, String orientation, String status, String location, String yard, String currentReason,
                       List<Choice> reasons, String selectedReason, List<Choice> locations, String selectedLocation,
                       boolean compressAsked, List<String> insertLabel, String message) {}

    /** VHYT42I: the old window's title, question and its two buttons; reason = the current reason it shows */
    public record Question(String title, String text, String keepButton, String changeButton, String reason) {}

    /** Update's outcome: the old message, or the reason check's question when the reason did not change */
    public record Outcome(String message, Question question) {}

    /** VHYT03IS-INIT (+ INIT-S) for the car the map passes; carNo (optional) is a car typed in the car box afterwards */
    public View open(Context c, String userGroup, String carNo) {
        ShopMoveRules r = opened(c, userGroup);
        typeCar(r, carNo);
        return view(r);
    }

    /**
     * Update: the reason chosen (its code), the new location (its code; blank keeps the car where it is), the compress
     * direction (NORTH / SOUTH, asked when the location inserts at the end of a track) and the answer to the reason
     * check (true = "Reason Is Not Changing").
     */
    public Outcome update(Context c, String userGroup, String carNo, String reason, String location, String compress, boolean reasonUnchanged) {
        ShopMoveRules r = opened(c, userGroup);
        typeCar(r, carNo);
        if (reason != null && !reason.isBlank()) {
            int k = index(r.reasons(), reason);
            if (k == 0) throw new InvalidRequestException("Unknown reason code " + reason.strip() + ".");
            if (k != r.reasonRow()) r.chooseReason(k);
        }
        if (location != null && !location.isBlank()) {
            int k = index(r.locations(), location);
            if (k == 0) throw new InvalidRequestException("Unknown shop location " + location.strip() + ".");
            if (k != r.locationRow()) r.chooseLocation(k);
        }
        if (compress != null && !compress.isBlank()) {
            String d = compress.strip().toUpperCase(Locale.ROOT);
            r.chooseCompress(d.startsWith("N") ? 1 : d.startsWith("S") ? 2 : 0);
        }
        if (r.update()) {
            if (!reasonUnchanged) {
                return new Outcome(r.message(), new Question(QUESTION.title(), QUESTION.text(), QUESTION.keepButton(), QUESTION.changeButton(),
                        r.currentReason()));
            }
            r.keepReason();
        }
        return new Outcome(r.message(), null);
    }

    private ShopMoveRules opened(Context c, String userGroup) {
        if (c == null) throw new InvalidRequestException("The shop map's move values are missing.");
        ShopMoveRules r = new ShopMoveRules(backend, userGroup == null ? "" : userGroup, terminal, nz(c.carNo()), nz(c.yrdTrkgYrd()),
                nz(c.yrdSubLoc()), nz(c.newYrdLoc()), nz(c.carNo2()), nz(c.whichGui()), c.posnNoFrom() == null ? 0 : c.posnNoFrom(),
                c.posnNoTo() == null ? 0 : c.posnNoTo());
        r.open();
        return r;
    }

    /** the car box: Text1 writes CAR-DAX.CAR-NO and losingFocus runs VHYT03IS-CHECK-CAR */
    private static void typeCar(ShopMoveRules r, String carNo) {
        if (carNo == null || carNo.isBlank() || carNo.strip().equals(r.typedCar())) return;
        r.typeCar(carNo.strip());
    }

    private static View view(ShopMoveRules r) {
        List<Choice> reasons = r.reasons().stream().map(c -> new Choice(c.code(), c.text())).toList();
        List<Choice> locations = r.locations().stream().map(c -> new Choice(c.code(), c.text())).toList();
        int rr = (int) r.reasonRow(), l = (int) r.locationRow();
        return new View(r.carNo(), r.orientation(), r.status(), r.location(), r.yard(), r.currentReason(),
                reasons, rr > 0 && rr <= reasons.size() ? reasons.get(rr - 1).code() : null,
                locations, l > 0 && l <= locations.size() ? locations.get(l - 1).code() : null,
                r.compressAsked(), r.label(), r.message());
    }

    private static int index(List<ShopMoveRules.Choice> list, String code) {
        for (int k = 0; k < list.size(); k++) if (list.get(k).code().equalsIgnoreCase(code.strip())) return k + 1;
        return 0;
    }

    private static String nz(String v) {
        return v == null ? "" : v;
    }
}
