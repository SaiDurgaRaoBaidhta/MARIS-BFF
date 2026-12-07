package com.bart.maris.middleware.api.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.support.ApiTestBase;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

/**
 * GET /api/v1/auth/main-menu: the old main menu MRS00I for the signed-on group (BRIGHTCO, menu type MRS01I). Rules from
 * MRSMainMenu.RUIFunctions.egl (MRS00IS-CHK_ACCESS, MRS00IS-MAIN_GUI) and AFCX6IS-GET_ACCESS (program AFCX6A).
 */
class MainMenuApiTest extends ApiTestBase {
    private final AtomicReference<Map<String, Object>> crit = new AtomicReference<>();

    private void access(int urc, int rows, String msg, List<Map<String, Object>> parts) {
        backend().on("AFCX6A", in -> {
            crit.set(in.get("AFCX6A_CRIT"));
            Map<String, Map<String, Object>> m = new LinkedHashMap<>();
            m.put("AFCX6A_DATA", Map.of("dataRow", parts));
            m.put("XDCONTROL", Map.of("urc", urc, "urowcnt", rows, "umsgcode", msg));
            return new com.bart.maris.middleware.support.FakeLegacyBackend.Reply(m, "00000000");
        });
    }

    private static JsonNode button(JsonNode menu, String label) {
        for (JsonNode b : menu.get("buttons")) if (b.get("label").asText().equals(label)) return b;
        throw new AssertionError("no button " + label);
    }

    @Test
    void theGroupsAccessRowsAndItsMenuTypeDecideTheButtons() throws Exception {
        access(0, 3, "", List.of(Map.of("partName", "hsTower", "accessAllowed", "N"), Map.of("partName", "hsVme", "accessAllowed", "N"),
                Map.of("partName", "pbtChangeIncident", "accessAllowed", "N")));
        Answer a = get("/api/v1/auth/main-menu", null);
        assertThat(a.status()).isEqualTo(200);
        assertThat(called()).containsExactly("AFCX6A");
        assertThat(crit.get()).containsEntry("guiName", "MRS00I").containsEntry("userGrp", "BRIGHTCO");
        JsonNode m = a.body();
        assertThat(m.get("menuEnabled").asBoolean()).isTrue();
        assertThat(m.get("buttons")).hasSize(20);
        assertThat(button(m, "Towers").get("state").asText()).isEqualTo("ENABLED");               // MRS01I's EN-TOWER acts last
        assertThat(button(m, "Vehicle Maint. Engin.").get("state").asText()).isEqualTo("DISABLED"); // hsVme N; MRS01I has no EN-VME
        assertThat(button(m, "Vehicle Maint. Engin.").get("usable").asBoolean()).isFalse();
        assertThat(button(m, "Vehicle Shops").get("usable").asBoolean()).isTrue();
        assertThat(button(m, "DB Maint.").get("state").asText()).isEqualTo("HIDDEN");
        assertThat(button(m, "DB Maint.").get("usable").asBoolean()).isFalse();
        assertThat(button(m, "AFC Entry").get("usable").asBoolean()).isFalse();                  // opens nothing in the web build
        assertThat(m.get("start")).isEmpty();
        assertThat(m.at("/passDown/changeIncident").asText()).isEqualTo("DISABLED");
        assertThat(m.at("/passDown/pmSchedule").isNull() || m.at("/passDown/pmSchedule").isMissingNode()).isTrue();
        assertThat(m.path("message").isNull() || m.path("message").isMissingNode()).isTrue();
    }

    @Test
    void aFailedSecurityLookupShowsItsMessageAndLeavesTheButtonsAsDrawnOrByMenuType() throws Exception {
        access(8, 2, "WS00I003", List.of(Map.of("partName", "hsTower", "accessAllowed", "N")));
        JsonNode m = get("/api/v1/auth/main-menu", null).body();
        assertThat(m.get("messageCode").asText()).isEqualTo("WS00I003");
        assertThat(m.get("message").asText()).startsWith("User Group ~1");                      // the inserts arrive after the box is built
        assertThat(button(m, "Towers").get("state").asText()).isEqualTo("ENABLED");
    }

    @Test
    void signedOffThereIsNoMainMenu() throws Exception {
        post("/api/v1/auth/signoff", null);
        assertThat(get("/api/v1/auth/main-menu", null).status()).isEqualTo(401);
    }
}
