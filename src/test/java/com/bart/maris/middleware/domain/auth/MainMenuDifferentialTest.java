package com.bart.maris.middleware.domain.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.domain.common.LegacyBackend;
import com.bart.maris.middleware.engine.screen.MainMenuEngineRun;
import com.bart.maris.middleware.support.Differential;
import com.bart.maris.middleware.support.TestCatalog;
import com.bart.maris.rules.mainmenu.MainMenuRules;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The main menu's Java rules (sign-on through {@link SignonService}, then {@link MainMenuRules}) against the old MRS00I
 * run by the screen engine (sign-on window MRS02I, Common Security Part AFCX6I, MRS00IS-CHK_ACCESS, MRS00IS-MAIN_GUI), on
 * the same scripted backends: the programs called with every record sent, and the buttons, the window, the menus
 * opened, the values passed down and the message box must all match.
 */
class MainMenuDifferentialTest {
    static final int SEEDS = 10, RANDOM_SEEDS = 20;
    static final String PW = "TESTPW"; // scripted backends only: a placeholder, not a real login (USER_PASSWORD is CHAR 6)
    static final List<String> POOL = Differential.literals("MRSMainMenu.RUIFunctions.egl", "MRS00IS",
            "Y", "N", "SHOPSUPR", "TRBLDESK", "VEHSHOPS", "MRS01I", "HSTOWER", "hstower", "WS00I003", "ZZZZ");
    static final String[] PARTS = {"hsAfcmenu", "hsWaysidemenu", "hsDbmaint", "hsVhshop", "hsTdesk", "hsVsuper", "hsTower", "hsCentral", "hsTmgt",
            "hsVme", "pbtChangeIncident", "pbtPmSchedule", "pbtChangeYard"};

    static MainMenuEngineRun.Outcome oldSide(Differential d, String group) {
        return EngineMainMenuService.signOn(d, group, PW);
    }

    static MainMenuEngineRun.Outcome newSide(Differential d, String group) {
        SignonResult s;
        try {
            s = new SignonService(d.legacy(), d.messages()).signon(group, PW);
        } catch (RuntimeException e) {
            return new MainMenuEngineRun.Outcome(false, null, null, null, null, null, null);
        }
        if (s.status() != SignonResult.Status.VALID) return new MainMenuEngineRun.Outcome(false, null, null, null, null, null, null);
        MainMenuRules.Result r = new MainMenuRules(new LegacyBackend(d.legacy())).signedOn(s.groupId(), s.menu(), s.userType(), s.yard());
        Map<String, Boolean> enabled = new LinkedHashMap<>(), visible = new LinkedHashMap<>();
        for (MainMenuRules.Button b : r.buttons()) {
            enabled.put(b.widget(), b.enabled());
            visible.put(b.widget(), b.visible());
        }
        Map<String, String> pass = new LinkedHashMap<>();
        pass.put("DIS-CI", "DISABLED".equals(r.changeIncident()) ? "Y" : "");
        pass.put("EN-CI", "ENABLED".equals(r.changeIncident()) ? "Y" : "");
        pass.put("DIS-PM", "DISABLED".equals(r.pmSchedule()) ? "Y" : "");
        pass.put("EN-PM", "ENABLED".equals(r.pmSchedule()) ? "Y" : "");
        pass.put("DIS-CY", "DISABLED".equals(r.changeYard()) ? "Y" : "");
        pass.put("EN-CY", "ENABLED".equals(r.changeYard()) ? "Y" : "");
        return new MainMenuEngineRun.Outcome(true, MainMenuService.text(TestCatalog.get(), d.messages(), r.messageCode()), r.menuEnabled(),
                enabled, visible, r.opened(), pass);
    }

    /** MRS02A: the group exists, the password is right, the group's menu type, user type and tracked yard */
    static Map<String, Map<String, Object>> signon(String group, String menu, String userType, String yard) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("userGrpExists", "Y");
        data.put("signonIsValid", "Y");
        if (menu != null) data.put("menuGuiName", menu);
        if (userType != null) data.put("userType", userType);
        if (yard != null) data.put("yrdTrkgYrd", yard);
        return Map.of("XDCONTROL", Map.of("urc", 0), "MRS02A_CRIT", Map.of("userGrp", group, "userPassword", PW), "MRS02A_DATA", data);
    }

    /** AFCX6A: URC, row count, message, and the parts listed (part=Y|N) */
    static Map<String, Map<String, Object>> access(int urc, int rows, String msg, String... parts) {
        List<Object> list = new ArrayList<>();
        for (String p : parts) {
            String[] kv = p.split("=");
            list.add(Map.of("partName", kv[0], "accessAllowed", kv.length > 1 ? kv[1] : ""));
        }
        Map<String, Object> xd = new LinkedHashMap<>();
        xd.put("urc", urc);
        xd.put("urowcnt", rows);
        xd.put("umsgcode", msg);
        xd.put("umsgins", List.of("INS1", "", ""));
        return Map.of("XDCONTROL", xd, "AFCX6A_DATA", Map.of("dataRow", list));
    }

    static Map<String, Map<String, Map<String, Object>>> fixed(Map<String, Map<String, Object>> mrs02a, Map<String, Map<String, Object>> afcx6a) {
        Map<String, Map<String, Map<String, Object>>> f = new LinkedHashMap<>();
        if (mrs02a != null) f.put("MRS02A", mrs02a);
        if (afcx6a != null) f.put("AFCX6A", afcx6a);
        return f;
    }

    static String[] all(String yn) {
        String[] out = new String[PARTS.length];
        for (int i = 0; i < PARTS.length; i++) out[i] = PARTS[i] + "=" + yn;
        return out;
    }

    static final String[] SOME_DENIED = {"hsTower=Y", "hsCentral=N", "hsTmgt=Y", "hsTdesk=N", "hsVsuper=Y", "hsVme=N", "hsDbmaint=N",
            "hsAfcmenu=N", "hsAfcmenu=Y", "pbtChangeIncident=N", "pbtPmSchedule=Y", "hsVhshop=N", "hsWaysidemenu=Y"};

    static void same(String group, Map<String, Map<String, Map<String, Object>>> fixed, int seeds) {
        assertThat(Differential.compare(seeds, POOL, fixed, d -> oldSide(d, group), d -> newSide(d, group))).isEmpty();
    }

    // ---- fixed scenarios ----------------------------------------------------------------------------------------

    @Test
    void everyPartAllowed() {
        same("DBMAINT", fixed(signon("DBMAINT", "MRS01I", "ALL", "HY"), access(0, 13, "", all("Y"))), SEEDS);
    }

    @Test
    void everyPartDenied() {
        same("DBMAINT", fixed(signon("DBMAINT", "MRS01I", "ALL", "HY"), access(0, 13, "", all("N"))), SEEDS);
    }

    @Test
    void somePartsDenied() {
        same("TEST", fixed(signon("TEST", "MRS01I", "ALL", ""), access(4, 13, "", SOME_DENIED)), SEEDS);
    }

    @Test
    void nothingListed() {
        same("CLARK", fixed(signon("CLARK", "MRS01I", "ALL", ""), access(100, 0, "", new String[0])), SEEDS);
    }

    @ParameterizedTest
    @ValueSource(strings = {"WS00I003", "ZZZZ", ""})
    void securityLookupFailsWithRows(String msg) {
        same("TEST", fixed(signon("TEST", "MRS01I", "ALL", ""), access(8, 3, msg, SOME_DENIED)), SEEDS);
    }

    @Test
    void securityLookupFailsWithoutRowsKeepsTheRows() {
        same("TEST", fixed(signon("TEST", "VHMVSI", "SHOP", ""), access(8, 0, "WS00I003", SOME_DENIED)), SEEDS);
    }

    /** seeds where MRS02A goes through and AFCX6A (the second call) does not (Differential: 1 in 25 calls is SVCFAIL) */
    @Test
    void securityLookupDoesNotGoThrough() {
        List<Long> seeds = new ArrayList<>();
        for (long s = 1; seeds.size() < 5; s++) {
            boolean signonFails = new Random(s * 1_000_003L + "MRS02A".hashCode()).nextInt(25) == 0;
            boolean accessFails = new Random(s * 1_000_003L + 7919L + "AFCX6A".hashCode()).nextInt(25) == 0;
            if (!signonFails && accessFails) seeds.add(s);
        }
        Map<String, Map<String, Map<String, Object>>> f = fixed(signon("TEST", "MRS01I", "ALL", ""), access(0, 13, "", SOME_DENIED));
        assertThat(Differential.compare(seeds, POOL, f, d -> oldSide(d, "TEST"), d -> newSide(d, "TEST"))).isEmpty();
        List<MainMenuEngineRun.Outcome> seen = new ArrayList<>();
        Differential.compare(List.of(seeds.get(0)), POOL, f, d -> null, d -> { seen.add(newSide(d, "TEST")); return null; });
        assertThat(seen.get(0).signedOn()).isTrue();
        assertThat(seen.get(0).message()).startsWith("Error occurred calling an external module.");
        assertThat(seen.get(0).enabled()).containsEntry("Hot_Spot7", true);             // no rows: Towers stays as drawn
    }

    @ParameterizedTest
    @CsvSource(value = {"AFC01I|ALL|HY", "WS01I|ALL|HY", "AFC03I|ALL|HY", "AFC02I|ALL|HY", "AFC06I|ALL|HY", "MRS10I|ALL|HY", "VHMVSI|SHOP|HY",
            "VHMTOI|TRANS|", "VHMSHI|SHOP|", "VH001I|VTD|", "WS04I|ALL|", "WS05I|ALL|", "WS06I|ALL|", "VHMENI|ALL|", "MRS01I|ALL|", "VHMSRI|SHOP|",
            "XXXXXX|ALL|HY", "|ALL|HY", "VHYT05|YARD|HY", "VHYT10|SHOP|HY", "VHYT41|ALL|DPX", "VHYT51|YARD|PBX", "VHYT71|YARD|CY", "VHYT61|SHOP|CY",
            "VHYT91|YARD|RY", "VHYT95|SHOP|RY", "VHY101|SHOP|DY", "VHY106|YARD|DY", "VHYT81|YARD|MBX", "VHIC02|ALL|SVB", "VHYT05|ALL|ALL",
            "VHYT05|TRANS|HY", "VHYT05|YARD|XX", "VHIC02|SHOP|"}, delimiter = '|')
    void eachMenuType(String menu, String userType, String yard) {
        same("GRP1", fixed(signon("GRP1", menu == null ? "" : menu, userType, yard == null ? "" : yard), access(0, 13, "", SOME_DENIED)), SEEDS);
        same("GRP1", fixed(signon("GRP1", menu == null ? "" : menu, userType, yard == null ? "" : yard), access(0, 13, "", all("Y"))), 3);
    }

    @ParameterizedTest
    @ValueSource(strings = {"SHOPSUPR", "VEHSHOPS", "TRBLDESK"})
    void groupsAskedForAnotherGuiName(String group) {
        same(group, fixed(signon(group, "VH001I", "SHOP", "HY"), access(0, 13, "", SOME_DENIED)), SEEDS);
    }

    // ---- random backends ----------------------------------------------------------------------------------------

    @ParameterizedTest
    @ValueSource(strings = {"TEST", "SHOPSUPR", "TRBLDESK"})
    void randomAnswersAfterAGoodSignon(String group) {
        Map<String, Map<String, Object>> m = new LinkedHashMap<>(signon(group, null, null, null));
        same(group, fixed(m, null), RANDOM_SEEDS);
    }

    @Test
    void randomAnswersFromTheSignonOn() {
        same("TEST", Map.of("MRS02A", Map.of("MRS02A_CRIT", Map.of("userGrp", "TEST", "userPassword", PW))), RANDOM_SEEDS);
    }
}
