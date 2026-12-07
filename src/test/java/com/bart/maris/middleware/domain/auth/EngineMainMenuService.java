package com.bart.maris.middleware.domain.auth;

import com.bart.maris.middleware.engine.ScreenEngine;
import com.bart.maris.middleware.engine.screen.MainMenuEngineRun;
import com.bart.maris.middleware.support.Differential;
import com.bart.maris.middleware.support.Parity;
import com.bart.maris.middleware.support.TestCatalog;
import com.bart.maris.rules.mainmenu.MainMenuRules;
import java.util.List;
import java.util.Set;

/**
 * The engine-run original, kept as the test oracle for {@link MainMenuRules}: the old main menu MRS00I opened in the
 * screen engine, signed on through its MRS02I window (program MRS02A), then the Common Security Part AFCX6I (program
 * AFCX6A), MRS00IS-CHK_ACCESS and MRS00IS-MAIN_GUI as the old connections run them. Only MRS02A and AFCX6A may reach the
 * backend: the menus MAIN_GUI opens are left without their own programs (their calls are blocked), so the comparison is
 * the main menu's.
 */
public final class EngineMainMenuService {
    static final List<String> BUTTONS = MainMenuRules.BUTTONS.stream().map(MainMenuRules.Button::widget).toList();

    private EngineMainMenuService() {}

    public static MainMenuEngineRun.Outcome signOn(Differential d, String group, String password) {
        ScreenEngine engine = new ScreenEngine(Parity.bundle(), TestCatalog.get(), d.client(), d.clock, Set.of(), Set.of("MRS02A", "AFCX6A"));
        return MainMenuEngineRun.run(engine, group, password, BUTTONS, () -> d.sent.isEmpty() ? "" : d.sent.get(d.sent.size() - 1).split(" ", 2)[0]);
    }
}
