# Removing the EGL engine from the middleware: status

Goal: every clean API runs plain Java (Spring Boot services + `com.bart.maris.rules`) that calls the old backend programs
through the legacy layer. Nothing in `domain/` should need the EGL screen bundle (`egl-screens`) or the interpreter
(`engine/`) at run time.

How a screen is converted, and how it is proved: see `maris-middleware/src/main/java/com/bart/maris/rules/package-info.java`.
In short: the engine version is kept in the tests as the oracle, the Java rules replace it, and a `*DifferentialTest` runs
both against the same randomized backend (every program call, every record sent and every answer must match). A
deliberate break of a rule must make that test fail.

Real repo check 2026-11-30 14:30: 1,294 tests, only the 2 known CleanApiCoverageTest failures (uncommitted UI work).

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
| config | VHCF01I | ConfigTrackingCarService | ConfigQueriesRuleRunner | pending |
| yardtracking | VHYT12I | YardTrackingMoveService, YardTrackingConsistVerifyService (+Logic) | YardTrackingConsistVerifyLogic / MoveScreenLogic | **done** (ConsistVerifyRules) |
| yardtracking | VHYT13I | YardTrackingOrientationService | YardTrackingMoveScreenLogic | **done** (OrientationRules) |
| yardtracking | VHYT14I | YardTrackingTrackFixOrderService | YardTrackingTrackScreenLogic | **done** (FixOrderRules) |
| yardtracking | VHYT24I | YardTrackingYardPrintService | YardTrackingMoveScreenLogic | **done** (YardPrintRules) |
| yardtracking | VHYT34I | YardTrackingOverridesService | YardTrackingTrackScreenLogic | **done** (OverridesRules) |
| yardtracking | VHYT03I | YardTrackingShopMoveService (done); YardTrackingShopAdminService map clicks (VHYT10I/VHYT95I) still engine | YardTrackingTrackScreenLogic | **done** (ShopMoveRules); shop admin pending |
| yardtracking | VHYT08I | YardTrackingTrackService | YardTrackingTrackScreenLogic | pending |
| yardtracking | VHYT11I | YardTrackingHaywardService, YardTrackingMoveService | YardTrackingTrackScreenLogic / MoveScreenLogic | pending |
| incidents | VHCI02I | IncidentsTrackingChangeService | IncidentsScreenLogic | **done** (rules/incidents: TrackingChangeRules + 5 group classes) |
| consist | VHTS01I | ConsistMaintenanceService (swap) | ConsistRuleRunner | **done** (SwapRules) |
| consist | VHMT01I, VHCC01I, VHCT01I, VHSC01I, VHCM01I | ConsistMaintenanceService | ConsistRuleRunner | pending |
| consist | VHTR01I | ConsistReconfigureService | ConsistScreenLogic | pending |
| consist | VHLT01I | ConsistLayUpService | ConsistScreenLogic | pending |

When a module's last screen is done, its runner (`*ScreenLogic`, `*RuleRunner`, `*ReportLogic`, `*RuleScreens`) moves to
the tests (it is the oracle) and leaves `src/main`.

## B. Old screen definitions read at run time (texts, layouts, connections; no logic run)

These services call the old backend directly, but read message texts, record widths or screen connections from the
EGL bundle when they start. Each must get those values as Java constants (checked against the bundle by a test, so a
wrong copy is caught).

| Helper / service | What it reads |
|---|---|
| common/EglTexts | texts assigned in statement groups, screen captions |
| configqueries/ConfigQueriesEgl, incidentevents/IncidentEventsEgl, tables2/Tables2Egl, tables3/Tables3Egl, vehiclemaint/VehicleMaintEgl, yardqueries/YardQueriesEgl, yardtracking/YardTrackingMoveEgl, YardTrackingPseudoEgl, YardTrackingTrackEgl | message texts from statement groups |
| incidents/IncidentScreens, IncidentsVehicleSupport | record layouts, texts |
| secondaryrepair/SecondaryRepairOutTheDoorService | VHSR04IW field widths |
| vehiclemaint/VehicleMaintCarService, VehicleMaintScreenFields, VehicleMaintTrackingService | record layouts, screen connections |
| vehiclequeries/VehicleQueriesProgramArguments, VehicleQueriesConsistTrackingService | arguments / texts from statement groups |
| yardreports/YardReportsLayout, yardtracking/YardTrackingMapsLayout, YardTrackingMapsService, YardTrackingHaywardMapService | screen layouts (map boxes) |
| yardtracking/YardTrackingConsistVerifyService, consist/ConsistReconfigureService, tables2/Tables2MessagesService, tables3/Tables3SerialService | screen definitions / connections |

## C. The live screen engine (`/api/v1/ui`, LiveScreenController, ScreenActionController)

Runs any old screen as it was. Only AFCX6I (security application) has no React page, so it is the only screen that still
needs it. When AFCX6I gets a small direct API (AFCX6A) or is dropped, the live engine can be switched off in production
(kept for tests as the oracle).

## D. Old programs the new APIs do not call (business decision needed)

See `ENGINE_AND_GAPS.md` section 3: AFC5304, VHINCXB (data no longer written), VHCCS4B, VHCCS5D, VHCCS6B, VHCCS7B,
VHCF49D, VHIE03F, VHIE02B/C, VHCWA3E, VHVM11L.
