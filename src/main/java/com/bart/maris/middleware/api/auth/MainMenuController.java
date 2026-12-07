package com.bart.maris.middleware.api.auth;

import com.bart.maris.middleware.domain.auth.MainMenuService;
import com.bart.maris.middleware.security.MarisUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Sign-on")
public class MainMenuController {
    private final MainMenuService service;

    public MainMenuController(MainMenuService service) {
        this.service = service;
    }

    @GetMapping("/main-menu")
    @Operation(summary = "The MARIS main menu (old MRS00I) for the signed-on group: which applications are enabled, disabled "
            + "or hidden (legacy program AFCX6A and the old window's rules), and which menu the group's menu type opens")
    public MainMenuService.MainMenu mainMenu(@AuthenticationPrincipal MarisUser user) {
        return service.mainMenu(user);
    }
}
