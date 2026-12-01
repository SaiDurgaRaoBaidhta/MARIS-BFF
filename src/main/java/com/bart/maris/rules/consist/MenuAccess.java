package com.bart.maris.rules.consist;

/**
 * The vehicle menu's access check that the consist screens' Update / Combine / Create buttons run first
 * (MRSVehicleMenu VH001IS-INIT-Y, then the button's VH001IS-ACCE-xx): VH01A02 lists, for the signed-on group, the screen
 * parts it may use, and a part listed with ACCESS-ALLOW "N" is "Function not curently available." (sic).
 */
public final class MenuAccess {
    public static final String NOT_AVAILABLE = "Function not curently available.";

    /** VH01A02_CRIT: USER-GRP (8), GUI-NAME (6) */
    final Mem crit = ConsistLayouts.record("MRSVehicleMenu.VH01A02_CRIT");
    /** VH01A02_DATA: USER-GROUP, USER-PASSWORD, MENU-GUI-NAME, TERM-ID, USER-GROUP-ACCESS[30] (USER-GRP-X, GUI-NAME, PART-NAME, ACCESS-ALLOW) */
    final Mem data = ConsistLayouts.record("MRSVehicleMenu.VH01A02_DATA");
    /** VH01A01_DATA.USER-GROUP (8): the group the menu signed on with */
    private final String userGroup;

    /**
     * the records as the screen opens: the sign-on puts the group (and the terminal id) in every record field that holds
     * them; {@code menuOnly}: the menu handed down only VH01A01_DATA, so the VH01A02 records start blank
     */
    public MenuAccess(String group, String terminal, boolean menuOnly) {
        this.userGroup = Mem.rtrim(fit(group, 8));
        if (!menuOnly) {
            crit.set("USER-GRP", group);
            data.set("USER-GROUP", group);
            data.set("TERM-ID", terminal);
        }
    }

    private static String fit(String s, int len) {
        String v = s == null ? "" : s;
        return v.length() > len ? v.substring(0, len) : v;
    }

    /** VH001IS-INIT-Y: VH01A02 for the menu (GUI-NAME VH001I) and the signed-on group */
    public void initY(Calls calls) {
        crit.set("USER-GRP", userGroup);
        crit.set("GUI-NAME", "VH001I");
        calls.call("VH01A02", crit, data);
        // a URC other than 0 / 4 / 100 only fills XXMESSAGE, which these screens do not show
    }

    /**
     * {@code if (part in VH01A02_DATA.PART-NAME)}: the row of the first PART-NAME equal to the part (0 when none), as
     * sysVar.arrayIndex
     */
    public int row(String part) {
        for (int i = 1; i <= 30; i++) if (Mem.eq(data.at("PART-NAME", i), part)) return i;
        return 0;
    }

    /** VH001IS-ACCE-xx: false when the part is listed for the group with ACCESS-ALLOW "N" */
    public boolean allowed(String part) {
        int i = row(part);
        return i == 0 || !Mem.eq(data.at("ACCESS-ALLOW", i), "N");
    }
}
