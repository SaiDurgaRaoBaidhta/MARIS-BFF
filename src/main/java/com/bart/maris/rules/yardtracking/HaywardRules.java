package com.bart.maris.rules.yardtracking;

/**
 * The Hayward yard map's car move selection (old VHYT05I, module MRSYardTracking), translated from VHYT05IS-CLICK and its
 * per-track groups VHYT05IS-CLK-T10-1 .. -CLK-YT (and VYT05IS-CLK-R92), VHYT05IS-TRACK and VHYT05IS-PSEUDO: three clicks on
 * car spots (from car, to car, to track) or one on a track button or the pseudo track choose what the car move window
 * (VHYT11I) opens on. The records are kept as the old bytes ({@link Mem}).
 *
 * <p>Every per-track group is the same block on its own CLICK-x flag and track name; the window opens (OPEN-DETAIL) on the
 * third click.
 *
 * <p>Kept as the screen did it: VHYT05IS-CLK-T23A (track button code "T-2A") resets CLICK-T23, not its own CLICK-T23A, after
 * the third click; a second click on another track than the first only sets that track's flag (no to position is kept);
 * a third click after that opens the window without resetting the clicks.
 */
public final class HaywardRules {
    /** VHYT05IW-PARM.TRACK-NO the map sends -&gt; the group's CLICK flag and the track it names */
    private static final String[][] TRACKS = {
            {"T-10", "T10", "T-10"}, {"T-11", "T11", "T-11"}, {"T-12", "T12", "T-12"}, {"T-13", "T13", "T-13"}, {"T-14", "T14", "T-14"},
            {"T-15", "T15", "T-15"}, {"T-16", "T16", "T-16"}, {"T-17", "T17", "T-17"}, {"T-18", "T18", "T-18"}, {"T-19", "T19", "T-19"},
            {"T-20", "T20", "T-20"}, {"T-21", "T21", "T-21"}, {"T-22", "T22", "T-22"}, {"T-23", "T23", "T-23"}, {"T-2A", "T23A", "T-23A"},
            {"T-24", "T24", "T-24"}, {"T-25", "T25", "T-25"}, {"TF01", "TF01", "TF01"}, {"TF02", "TF02", "TF02"}, {"TF03", "TF03", "TF03"},
            {"TF04", "TF04", "TF04"}, {"TF05", "TF05", "TF05"}, {"TF06", "TF06", "TF06"}, {"TF07", "TF07", "TF07"}, {"TF08", "TF08", "TF08"},
            {"R-91", "R91", "R91"}, {"R-92", "R92", "R92"}, {"R-93", "R93", "R93"}, {"TT", "TT", "TT"}, {"TT-1", "TT1", "TT-1"},
            {"S-25", "S25", "S-25"}, {"YT", "YT", "YT"}};

    final Mem pass = TrackLayouts.record("MRSYardTracking.VHYT05IW-PASSVALUE"), trigger = TrackLayouts.record("MRSYardTracking.VHYT05IW-TRIGGER"),
            parm = TrackLayouts.record("MRSYardTracking.VHYT05IW-PARM"), track = TrackLayouts.record("MRSYardTracking.VHYT05IW-TRACK");
    /** whether a group wrote OPEN-DETAIL (the window opens VHYT11I) */
    private boolean opened;

    /** a car spot clicked (its code, VHYT05IW-PARM.TRAK-POS): VHYT05IS-CLICK; true when it opens VHYT11I */
    public boolean click(String trakPos) {
        parm.set("TRAK-POS", trakPos);
        opened = false;
        pass.set("YRD-TRKG-YRD", "HY");
        for (String[] t : TRACKS) if (Mem.eq(parm.at("TRACK-NO").read(), t[0])) clk(t[1], t[2], t[1].equals("T23A") ? "T23" : t[1]);
        return opened;
    }

    /** VHYT05IS-CLK-x: one click on a car spot of a track */
    private void clk(String flag, String name, String reset) {
        String f = "CLICK-" + flag;
        if (blank(trigger, "CLICK-ONE")) {
            trigger.set("CLICK-ONE", "Y");
            pass.set(f, "Y");
            pass.at("FROM-CAR-POSITION").set(parm.at("VAGen_POSITION"));
            pass.set("FROM-YRD-TRKG-YRD", name);
        } else if (blank(trigger, "CLICK-TWO")) {
            trigger.set("CLICK-TWO", "Y");
            if (blank(pass, f)) pass.set(f, "Y");
            else pass.at("TO-CAR-POSITION").set(parm.at("VAGen_POSITION"));
        } else if (blank(trigger, "CLICK-THREE")) {
            trigger.set("CLICK-THREE", "Y");
            boolean first = blank(pass, f);
            pass.set("TO-YRD-TRKG-YRD", name);
            trigger.set("OPEN-DETAIL", "Y");
            opened = true;
            if (!first) {
                pass.set("CLICK-" + reset, " ");
                trigger.set("CLICK-ONE", " ");
                trigger.set("CLICK-TWO", " ");
                trigger.set("CLICK-THREE", " ");
            }
        }
    }

    /** a track button (its code, VHYT05IW-TRACK.TRACK-NO): VHYT05IS-TRACK */
    public void track(String trackNo) {
        track.set("TRACK-NO", trackNo);
        pass.clear();
        pass.at("FROM-YRD-TRKG-YRD").set(track.at("TRACK-NO"));
        pass.set("YRD-TRKG-YRD", "HY");
        trigger.set("CLICK-ONE", " ");
        trigger.set("CLICK-TWO", " ");
        trigger.set("CLICK-THREE", " ");
    }

    /** the pseudo track: VHYT05IS-PSEUDO */
    public void pseudo() {
        pass.clear();
        pass.set("FROM-YRD-TRKG-YRD", "T-95");
        pass.set("YRD-TRKG-YRD", "HY");
    }

    private static boolean blank(Mem m, String field) {
        return Mem.eq(m.at(field).read(), " ");
    }

    /** a VHYT05IW-PASSVALUE field as text */
    public String text(String field) {
        return pass.text(field);
    }

    /** a VHYT05IW-PASSVALUE field as a number */
    public long number(String field) {
        return pass.n(field);
    }
}
