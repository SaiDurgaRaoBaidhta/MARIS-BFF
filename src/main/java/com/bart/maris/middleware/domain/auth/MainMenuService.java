package com.bart.maris.middleware.domain.auth;

import com.bart.maris.middleware.domain.common.LegacyBackend;
import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.middleware.legacy.control.MessageResolver;
import com.bart.maris.middleware.legacy.layout.LegacyCatalog;
import com.bart.maris.middleware.legacy.layout.MessageDefinition;
import com.bart.maris.middleware.security.MarisUser;
import com.bart.maris.rules.mainmenu.MainMenuRules;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * The MARIS main menu (old MRS00I) for the signed-on group: the old window's own access rules
 * ({@link MainMenuRules}: the Common Security Part's program AFCX6A, MRS00IS-CHK_ACCESS and MRS00IS-MAIN_GUI) decide
 * which buttons are enabled, disabled or hidden, which menu the group's menu type opens, and what the menus it opens
 * are told about Change Incident, PM Scheduling and Change Yard.
 */
@Service
public class MainMenuService {
    private final LegacyProgramService legacy;
    private final LegacyCatalog catalog;
    private final MessageResolver messages;

    public MainMenuService(LegacyProgramService legacy, LegacyCatalog catalog, MessageResolver messages) {
        this.legacy = legacy;
        this.catalog = catalog;
        this.messages = messages;
    }

    /**
     * A main-menu button. {@code state}: HIDDEN (drawn hidden: nothing shows it), DISABLED or ENABLED.
     * {@code usable}: the group can open it from the main menu (shown, enabled, and the whole menu not disabled), or the
     * group's menu type opened it at sign-on.
     */
    public record Button(String id, String label, String opens, String state, boolean usable) {}

    /** a menu or window the group's menu type opened at sign-on; {@code button}/{@code label}: the button it clicked, if any */
    public record Start(String screen, String button, String label) {}

    /** what the old window passed down to the menus it opens: DISABLED, ENABLED or null (left to the menu) */
    public record PassDown(String changeIncident, String pmSchedule, String changeYard) {}

    /**
     * @param menuEnabled false when the group's menu type disabled the whole main menu (only its own menu is left)
     * @param message     the message box the old window showed (the security lookup failed), or null; its
     *                    {@code messageCode} and {@code messageInserts} as the window set them
     */
    public record MainMenu(String group, String menuType, boolean menuEnabled, List<Button> buttons, List<Start> start,
                           PassDown passDown, String message, String messageCode, List<String> messageInserts) {}

    public MainMenu mainMenu(MarisUser user) {
        MainMenuRules.Result r = new MainMenuRules(new LegacyBackend(legacy))
                .signedOn(user.groupId(), user.menu(), user.userType(), user.yard());
        List<Start> start = new ArrayList<>();
        for (int i = 0; i < r.opened().size(); i++) {
            String screen = r.opened().get(i);
            MainMenuRules.Button b = r.clicked().stream().map(MainMenuService::button).filter(x -> screen.equals(x.opens())).findFirst().orElse(null);
            start.add(new Start(screen, b == null ? null : b.widget(), b == null ? null : b.label()));
        }
        List<Button> buttons = new ArrayList<>();
        for (MainMenuRules.Button b : r.buttons()) {
            String state = !b.visible() ? "HIDDEN" : b.enabled() ? "ENABLED" : "DISABLED";
            boolean started = start.stream().anyMatch(s -> b.widget().equals(s.button()));
            boolean usable = b.visible() && b.opens() != null && (started || r.menuEnabled() && b.enabled());
            buttons.add(new Button(b.widget(), b.label(), b.opens(), state, usable));
        }
        return new MainMenu(user.groupId(), user.menu(), r.menuEnabled(), buttons, start,
                new PassDown(r.changeIncident(), r.pmSchedule(), r.changeYard()), text(catalog, messages, r.messageCode()),
                r.messageCode().isBlank() ? null : r.messageCode(), r.messageCode().isBlank() ? List.of() : r.messageInserts());
    }

    private static MainMenuRules.Button button(String widget) {
        return MainMenuRules.BUTTONS.stream().filter(b -> b.widget().equals(widget)).findFirst().orElseThrow();
    }

    /**
     * The message box text, as MRSCommonCode XXM0IS-BUILD_MSG builds it for the Common Security Part. Old behaviour
     * kept: XXMESSAGE's code reaches the message box (and builds it) before its inserts do, so a code of the message
     * table shows its text with ~1..~3 unfilled; a code the table does not have shows "NRF MSG CODE" with the code as
     * its only insert. Nothing for a blank code.
     */
    public static String text(LegacyCatalog catalog, MessageResolver messages, String code) {
        if (code == null || code.isBlank()) return null;
        MessageDefinition m = catalog.message(code).orElse(null);
        if (m != null && m.text() != null) return m.text().stripTrailing();
        MessageResolver.Message n = messages.resolve("NRF MSG CODE", List.of(code.strip(), "", ""));
        return n == null || n.text() == null ? code.strip() : n.text();
    }
}
