# Removing the EGL engine from the middleware: status

Goal: every clean API runs plain Java (Spring Boot services + `com.bart.maris.rules`) that calls the old backend programs
through the legacy layer. Nothing in `domain/` should need the EGL screen bundle (`egl-screens`) or the interpreter
(`engine/`) at run time.

How a screen is converted, and how it is proved: see `maris-middleware/src/main/java/com/bart/maris/rules/package-info.java`.
In short: the engine version is kept in the tests as the oracle, the Java rules replace it, and a `*DifferentialTest` runs
both against the same randomized backend (every program call, every record sent and every answer must match). A
deliberate break of a rule must make that test fail.

Real repo check 2026-11-30 14:30: 1,294 tests, only the 2 known CleanApiCoverageTest failures (uncommitted UI work).

**2026-12-02: all 31 engine screens of part A are rewritten in Java.** From VHCF01I onwards the user chose lighter testing: fixed
scenarios against the oracle, plus about 20 random seeds for screens that write data, and no deliberate breaks.

**2026-12-02 (later): parts A, B and C are done. The shipped application no longer contains the old screen logic.**
- The shop admin map clicks (VHYT10I/VHYT95I) are Java (`ShopAdminRules`, 17/17 against the oracle).
- The main menu MRS00I (CHK_ACCESS, MAIN_GUI, the Common Security Part AFCX6I with program AFCX6A) is Java
  (`MainMenuRules`, `GET /api/v1/auth/main-menu`, 50/50 against the oracle). The UI's menus and side bar use it.
- Every value once read from the old screen bundle is a generated Java constant (`*Data`, `*ScreenData`, `EglTextsData`),
  checked against the bundle by a test (`*DataTest`).
- The engine package (`engine/**`), the live endpoint `/api/v1/ui` (LiveScreenController, EngineConfig) and the bundle
  (`egl-screens`, 21 MB) moved from `src/main` to `src/test`. They stay only as the reference the tests compare against.
- The UI no longer has the live-engine page (`LiveScreenPage`, `live.ts`). A screen opens as its clean page, or as its
  layout with the Java screen actions (menus, maps, small windows).
- Guard: `NoOldScreenLogicInMainTest` fails the build if the engine, the bundle or the live endpoint comes back into
  `src/main` or `target/classes`. `RulesPortabilityTest` and `ScreenDataMainCodeTest` still hold.
- Left: part D (a business decision), and a server-side menu check for direct links (new behaviour, see the end).

Inventory taken 2026-11-30 from `maris-middleware/src/main/java/.../domain`.

## A. Old screen logic still run by the engine (must be rewritten)

| Module | Screens | Service(s) | Engine runner | Status |
|---|---|---|---|---|
| yardtracking | VHYT31I, VHYT23I, VHYT22I | YardTrackingShopActivityService | - | **done** (ShopActivityRules) |
| yardtracking | VHYT52I, VHYT54I | YardTrackingTrainsService | - | **done** (PseudoCorrectionRules, ForceClearRules) |
| consist | VHCY01I | ConsistCarLocationService | - | **done** (ChangeYardRules) |
| yardqueries | VHYT26I | YardQueriesYardLocationService | YardQueriesReportLogic | **done** (YardLocationRules) |
| yardqueries | VHYT32I | YardQueriesOutOfServiceService | YardQueriesReportLogic | **done** (OutOfServiceRules) |
| vehiclequeries | VHDVS1I | VehicleQueriesDailyStatusService | VehicleQueriesScreenLogic | **done** (DailyStatusRules) |
| config | VHCF21I | ConfigQueriesComponentAddService | ConfigQueriesRuleRunner | **done** (ComponentAddRules) |
| config | VHCF35I, VHCF37I | ConfigQueriesTruckService | ConfigQueriesRuleRunner | **done** (TruckRules) |
| config | VHCF06I | ConfigQueriesAxleService | ConfigQueriesRuleRunner | **done** (AxleRules) |
| config | VHCF01I | ConfigTrackingCarService | ConfigQueriesRuleRunner (moved to src/test) | **done** (CarConfigRules + 8 group classes) |
| yardtracking | VHYT12I | YardTrackingMoveService, YardTrackingConsistVerifyService (+Logic) | YardTrackingConsistVerifyLogic / MoveScreenLogic | **done** (ConsistVerifyRules) |
| yardtracking | VHYT13I | YardTrackingOrientationService | YardTrackingMoveScreenLogic | **done** (OrientationRules) |
| yardtracking | VHYT14I | YardTrackingTrackFixOrderService | YardTrackingTrackScreenLogic | **done** (FixOrderRules) |
| yardtracking | VHYT24I | YardTrackingYardPrintService | YardTrackingMoveScreenLogic | **done** (YardPrintRules) |
| yardtracking | VHYT34I | YardTrackingOverridesService | YardTrackingTrackScreenLogic | **done** (OverridesRules) |
| yardtracking | VHYT03I, VHYT10I, VHYT95I | YardTrackingShopMoveService, YardTrackingShopAdminService | YardTrackingTrackScreenLogic (moved to src/test) | **done** (ShopMoveRules, ShopAdminRules) |
| auth | MRS00I (+ AFCX6I) | MainMenuService | engine run in tests only (MainMenuEngineRun) | **done** (MainMenuRules) |
| yardtracking | VHYT08I | YardTrackingTrackService | YardTrackingTrackScreenLogic | **done** (TrackRules, TrackWindow) |
| yardtracking | VHYT11I | YardTrackingHaywardService, YardTrackingMoveService | YardTrackingMoveScreenLogic (moved to src/test) | **done** (MoveRules, HaywardRules; Hayward map wiring still read from the bundle) |
| incidents | VHCI02I | IncidentsTrackingChangeService | IncidentsScreenLogic | **done** (rules/incidents: TrackingChangeRules + 5 group classes) |
| consist | VHTS01I | ConsistMaintenanceService (swap) | ConsistRuleRunner | **done** (SwapRules) |
| consist | VHMT01I, VHCC01I, VHCT01I, VHSC01I, VHCM01I | ConsistMaintenanceService | ConsistRuleRunner (moved to src/test) | **done** (MakeTrainRules, ChangeConsistRules, ClearTrainRules, SplitRules, CombineTrainRules) |
| consist | VHTR01I | ConsistReconfigureService | ConsistScreenLogic (moved to src/test) | **done** (ReconfigureRules) |
| consist | VHLT01I | ConsistLayUpService | ConsistScreenLogic (moved to src/test) | **done** (LayUpRules, LayUpCore) |

When a module's last screen is done, its runner (`*ScreenLogic`, `*RuleRunner`, `*ReportLogic`, `*RuleScreens`) moves to
the tests (it is the oracle) and leaves `src/main`.

## B. Old screen definitions read at run time (texts, layouts, connections; no logic run): **done 2026-12-02**

All of these now use generated Java constants; the readers listed moved to `src/test`, where the `*DataTest` classes
use them to check the constants. Generators: `MARIS-UI/Docs/work/partb-tools` (`gen-screen-data.sh`, `partb2-gen.sh`).

These services call the old backend directly, but read message texts, record widths or screen connections from the
EGL bundle when they start. Each must get those values as Java constants (checked against the bundle by a test, so a
wrong copy is caught).

| Helper / service | What it reads |
|---|---|
| common/EglTexts | texts assigned in statement groups, screen captions |
| configqueries/ConfigQueriesEgl, incidentevents/IncidentEventsEgl, tables2/Tables2Egl, tables3/Tables3Egl, vehiclemaint/VehicleMaintEgl, yardqueries/YardQueriesEgl, yardtracking/YardTrackingPseudoEgl, YardTrackingTrackEgl | message texts from statement groups |
| incidents/IncidentScreens, IncidentsVehicleSupport | record layouts, texts |
| secondaryrepair/SecondaryRepairOutTheDoorService | VHSR04IW field widths |
| vehiclemaint/VehicleMaintCarService, VehicleMaintScreenFields, VehicleMaintTrackingService | record layouts, screen connections |
| vehiclequeries/VehicleQueriesProgramArguments, VehicleQueriesConsistTrackingService | arguments / texts from statement groups |
| yardreports/YardReportsLayout, yardtracking/YardTrackingMapsLayout, YardTrackingMapsService, YardTrackingHaywardMapService | screen layouts (map boxes) |
| consist/ConsistRuleScreens (message texts for ConsistMaintenanceService; keeps ConsistRuleRunner in src/main) | message texts |
| yardtracking/YardTrackingHaywardService | Hayward map wiring (read once at start) |
| yardtracking/YardTrackingConsistVerifyService, tables2/Tables2MessagesService, tables3/Tables3SerialService | screen definitions / connections |

## C. The live screen engine (`/api/v1/ui`, LiveScreenController): **removed from the application 2026-12-02**

AFCX6I's access lookup (AFCX6A) is part of the Java main menu. LiveScreenController, EngineConfig, the `engine/` package
and `egl-screens` are under `src/test` only. ScreenActionController (`/api/v1/screens`) stays: it is plain Java
(ScreenActionRegistry) and runs no old screen code.

## D. Old programs the new APIs do not call (business decision needed)

See `ENGINE_AND_GAPS.md` section 3: AFC5304, VHINCXB (data no longer written), VHCCS4B, VHCCS5D, VHCCS6B, VHCCS7B,
VHCF49D, VHIE03F, VHIE02B/C, VHCWA3E, VHVM11L.

## E. Not in the old system: a server-side check of direct links

The old MARIS let a group reach a screen only through its menus, so it never checked access per call. The new UI shows the
same menus (from `/api/v1/auth/main-menu`), but a signed-on user who types an API address directly is not stopped by the
server. Adding that check means mapping every API to the screens and menus that reach it. It is new behaviour, and a
wrong mapping would block real users, so it is left for a decision.
