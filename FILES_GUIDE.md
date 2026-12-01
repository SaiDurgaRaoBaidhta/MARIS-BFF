# Files in `maris-middleware`

Every file of the middleware, folder by folder, with what it contains and what it is for. In brief.

*Path shortcuts:* `main/…/` = `src/main/java/com/bart/maris/middleware/`, `test/…/` = `src/test/java/com/bart/maris/middleware/`.

*Test kinds:* **API test** = calls the API with a pretend backend; **parity test** = runs the old screen and the new API side by side with the same data; **live test** = calls the real local backend, read-only.

*Generated from the files' own header comments; build output (`target/`) is not listed.*

## `.`

The middleware project itself: build, packaging and documentation files.

| File | What it contains / is for |
|---|---|
| `.dockerignore` | Files left out when packing the server image. |
| `.gitignore` | Files git should not save (build output). |
| `Dockerfile` | Instructions to pack the middleware as a server image. |
| `README.md` | Short introduction to the middleware and how to run it. |
| `pom.xml` | The build file: the libraries the middleware needs and how to build and test it. |

## `main/…`

The program's start point.

| File | What it contains / is for |
|---|---|
| `MarisMiddlewareApplication.java` | The "on switch" that starts the middleware. |

## `main/…/api/auth`

Front doors for: Sign-on.

| File | What it contains / is for |
|---|---|
| `AuthController.java` | **Front door.** |
| `UiSession.java` | The session as the UI expects it (maris-ui src/api/openapi.yaml, schema Session). |
| `package-info.java` | Notes on what this folder (package) holds. |

## `main/…/api/carbright`

Front doors for: Car Bright (car cleaning).

| File | What it contains / is for |
|---|---|
| `CarBrightController.java` | **Front door.** Car thorough cleaning (old screens VHCBR1I, VHCBR2I; adding cleanings VHCBP1I). |

## `main/…/api/carwash`

Front doors for: Car Wash.

| File | What it contains / is for |
|---|---|
| `CarWashController.java` | **Front door.** Car wash reports (old screens VHCWR1I, VHCWR2I). |
| `CarWashUpdateController.java` | **Front door.** Car wash updates: a whole consist (old VHCWA2I) and single cars (old VHCWA3I). |

## `main/…/api/common`

Front doors for: Shared helpers.

| File | What it contains / is for |
|---|---|
| `ApiResponse.java` | Envelope for successful responses: the payload plus optional metadata (legacy control info, timing). |
| `package-info.java` | Notes on what this folder (package) holds. |

## `main/…/api/configqueries`

Front doors for: Configuration tracking queries.

| File | What it contains / is for |
|---|---|
| `ConfigQueriesController.java` | **Front door.** Configuration tracking queries (old screen VHCF16I config component inquiry). |
| `ConfigQueriesUpdatesController.java` | **Front door.** Configuration tracking query screens that write: old VHCF21I add a component serial to stock, VHCF37I truck inquiry / VHCF35I truck build, VHCF06I axle and gear box maintenance. |

## `main/…/api/configtracking`

Front doors for: Configuration tracking (car components).

| File | What it contains / is for |
|---|---|
| `ConfigTrackingController.java` | **Front door.** Configuration tracking: a car's configuration (old VHCF01I) and its report's printer window (VFCF05I). |

## `main/…/api/consist`

Front doors for: Consists (making, splitting, clearing trains).

| File | What it contains / is for |
|---|---|
| `ConsistMaintenanceController.java` | **Front door.** Consist maintenance (old VHMT01I make train, VHCM01I combine, VHCT01I clear train, VHCC01I change consist, VHTS01I train swap, VHSC01I split, VHCY01I move a car). |
| `ConsistTrainsController.java` | **Front door.** Lay up a train (old VHLT01I) and reconfigure a train (old VHTR01I with its confirmation VHTR02I). |

## `main/…/api/dev`

Front doors for: Developer tools.

| File | What it contains / is for |
|---|---|
| `DevProgramController.java` | **Front door.** Developer endpoints: look up any legacy program's records and run it with JSON. Used to build and test the business endpoints and the React screens. |

## `main/…/api/error`

Front doors for: Error answers.

| File | What it contains / is for |
|---|---|
| `GlobalExceptionHandler.java` | Every error leaves as an RFC 9457 problem detail with a stable code and the requestId. |
| `package-info.java` | Notes on what this folder (package) holds. |

## `main/…/api/fleet`

Front doors for: Fleet (all cars per yard, for the maps).

| File | What it contains / is for |
|---|---|
| `FleetController.java` | **Front door.** |

## `main/…/api/ics`

Front doors for: ICS reports.

| File | What it contains / is for |
|---|---|
| `IcsController.java` | **Front door.** ICS reports (old screens VHIC30I criteria and VHIC31I report). |

## `main/…/api/incidentevents`

Front doors for: Incident events (vehicle desk work sheet).

| File | What it contains / is for |
|---|---|
| `IncidentEventsController.java` | **Front door.** Event and incident log (old screens VHIE01I, VHIE02I, VHIE06I). |
| `IncidentEventsWorksheetController.java` | **Front door.** The vehicle desk work sheet (old VHIE03I, with VHIE04I's event detail) and the symptom history (old VHIE07I). |

## `main/…/api/incidents`

Front doors for: Incidents.

| File | What it contains / is for |
|---|---|
| `IncidentsController.java` | **Front door.** Incidents: train incidents (old VHINC01I), revenue incidents of a car (VHINC06I), event / shop / miscellaneous incidents of a car (VHINC03I). |
| `IncidentsTrackingChangeController.java` | **Front door.** Vehicle tracking change incident (old screens VHCI02I and VHCI03I "never go"). |
| `IncidentsVehicleController.java` | **Front door.** Vehicle incidents of one car: filing one (old VHINC08I), changing one (VHINC09I) and maintaining any incident (VHINC10I). |

## `main/…/api/prevmaint`

Front doors for: Preventive maintenance.

| File | What it contains / is for |
|---|---|
| `PrevMaintController.java` | **Front door.** Preventive maintenance reports (old screens VHHPM1I, VHHPR1I, VHHPM2I, VHPMR1I, VHHPD1I, VHHPD2I). |
| `PrevMaintScheduleController.java` | **Front door.** Schedule or reschedule a car's PM (old screen VHPMS01I). |

## `main/…/api/repair`

Front doors for: Repairs.

| File | What it contains / is for |
|---|---|
| `RepairController.java` | **Front door.** Vehicle repair (old screens VHRV01I, VHRV02I, VHRV03I, VHRV04I). |

## `main/…/api/screens`

Front doors for: Older per-button screen actions.

| File | What it contains / is for |
|---|---|
| `ScreenActionController.java` | **Front door.** |

## `main/…/api/secondaryrepair`

Front doors for: Secondary repair (shop jobs).

| File | What it contains / is for |
|---|---|
| `SecondaryRepairController.java` | **Front door.** Secondary repair, read-only (old screens VHSR05I, VHSR10I, VHSR11I, VHSR15I). |
| `SecondaryRepairJobsController.java` | **Front door.** Secondary repair updates of jobs and sub jobs: in the door (old VHSR01I), job split (VHSR08I), comments (VHSR02I), repair detail (VHSR09I), labor detail and close (VHSR03I). |
| `SecondaryRepairOutTheDoorController.java` | **Front door.** A secondary repair sub job logged out the door (old VHSR04I). |

## `main/…/api/tables2`

Front doors for: Table maintenance 2 (MRS messages).

| File | What it contains / is for |
|---|---|
| `Tables2Controller.java` | **Front door.** Table maintenance 2: MRS messages received (old VHCCS04I list, VHCCS05I detail, VHCCS06I cars, VHCCS07I errors, VHCCS18I hard copy). |

## `main/…/api/tables3`

Front doors for: Table maintenance 3 (component serials).

| File | What it contains / is for |
|---|---|
| `Tables3Controller.java` | **Front door.** Table maintenance (app 3): component serials (old VHCF49I list, VHCF50I detail, VHCF51I hours, VHCF52I geo data). |

## `main/…/api/ui`

Front doors for: Screen engine web API.

| File | What it contains / is for |
|---|---|
| `LiveScreenController.java` | **Front door.** The old MARIS screens, live: the middleware runs each screen's own logic (its EGL statement groups and connections) and calls the existing backend services exactly when the old screen did. |

## `main/…/api/vehiclemaint`

Front doors for: Vehicle maintenance.

| File | What it contains / is for |
|---|---|
| `VehicleMaintCarController.java` | **Front door.** Vehicle maintenance updates: the vehicle table (old VHVM02I add, VHVM03I change) and an incident's status history (VHVM06I). |
| `VehicleMaintController.java` | **Front door.** Vehicle maintenance, read-only (old screens VHNAR02I, VHVM12I, VHVM13i). |
| `VehicleMaintNarrativeController.java` | **Front door.** The narrative window (old VHNAR01I) of an incident or of an incident's repair document. |
| `VehicleMaintTrackingController.java` | **Front door.** Vehicle parts status / mod tracking (old screen VHVM11I). |
| `VehicleMaintUpdatesController.java` | **Front door.** Vehicle maintenance updates: car hours after a test (old VHVM08I), consist status (VHVM10I), consist history (VHVM19I). |

## `main/…/api/vehiclequeries`

Front doors for: Vehicle queries (status reports).

| File | What it contains / is for |
|---|---|
| `VehicleQueriesConsistLogController.java` | **Front door.** Vehicle queries: the consist log (old VHCL01I with VHCL02I) and the daily vehicle status (VHDVS1I with VHDVS2I .. VHDVS4I). |
| `VehicleQueriesConsistTrackingController.java` | **Front door.** Consist tracking, read-only: the status train criteria (old VHST05I) with its summary list (VHST02I) and car details (VHST04I), and the symptom criteria (VHST01I) with its consist view (VHST03I). |
| `VehicleQueriesController.java` | **Front door.** Vehicle queries, read-only: the batch print reports (old VHCP01I, VHDP01I, VHFO01I, VHMC01I, VHMR01-03I, VHNG01I, VHOT01I, VHPS01I, VHRC03I, VHPT01I, VHYTOTI), car status history (VHCSH1I with its printer window VHCSH2I) and the h… |
| `VehicleQueriesMiscController.java` | **Front door.** Vehicle queries: the consist orientation report (old VHCO01I), the D and C sheet reprint (VHDC01I), the SCRAM report (VHSCM1I) and the car status change (VHCHG1I, an update). |

## `main/…/api/wayside`

Front doors for: Wayside maintenance.

| File | What it contains / is for |
|---|---|
| `WaysideController.java` | **Front door.** Wayside maintenance (old screens WS13I, WS17I). |

## `main/…/api/yardqueries`

Front doors for: Yard tracking queries.

| File | What it contains / is for |
|---|---|
| `YardQueriesController.java` | **Front door.** Yard tracking queries (old screens VHYT27I reports criteria, VHYT25I shop status, VHYT29I car history, VHYT33I status history). |
| `YardQueriesOverridesController.java` | **Front door.** Make / break overrides (old VHYT34I). |
| `YardQueriesYardLocationController.java` | **Front door.** The yard location status report (old VHYT26I) and the reason out of service report (old VHYT32I), opened from VHYT27I. |

## `main/…/api/yardreports`

Front doors for: Yard tracking reports and maps.

| File | What it contains / is for |
|---|---|
| `YardReportsController.java` | **Front door.** Yard maps, configuring pseudo trains and moving them (old screens VHYT53I, VHIC03I, VHIC01 / VHIC02 Berryessa, VHYT80I / 81I Millbrae, VHYT105I / 106I, 70I / 71I, 90I / 91I, VHSW01I). |

## `main/…/api/yardtracking`

Front doors for: Yard tracking (track windows, car moves, maps).

| File | What it contains / is for |
|---|---|
| `YardTrackingHaywardController.java` | **Front door.** The Hayward yard update map (old VHYT05I). |
| `YardTrackingMapsController.java` | **Front door.** Yard tracking maps: VHYT40I / VHYT41I Dublin-Pleasanton, VHYT50I / VHYT51I Pittsburg-Bay Point, VHYT04I Hayward shop. |
| `YardTrackingMiscController.java` | **Front door.** Yard tracking: shop activity (old VHYT31I) and its prints (VHYT23I, VHYT22I), pseudo correction of in-service trains (VHYT52I) and force clear of a train (VHYT54I). |
| `YardTrackingMoveController.java` | **Front door.** Car moves on a track (old VHYT11I), a car's orientation (VHYT13I) and the yard car list hard copy (VHYT24I). |
| `YardTrackingPseudoController.java` | **Front door.** Pseudo trains: the pseudo status train (old VHYT09I) and its printer window (VHYT01I), the Hayward yard map (Vhyt07i), verify / reset a pseudo train (VHYT12I). |
| `YardTrackingShopAdminController.java` | **Front door.** The shop administration maps (old VHYT10I Hayward, VHYT95I Richmond) and the shop car move (VHYT03I, VHYT42I). |
| `YardTrackingShopMapsController.java` | **Front door.** The Concord (VHYT60I) and Richmond (VHYT96I) shop maps. |
| `YardTrackingTrackController.java` | **Front door.** One track's cars and the windows it opens (old VHYT08I track, VHYT02I print, VHYT06I move reason, VHYT14I fix order). |

## `main/…/config`

Settings that tie everything together.

| File | What it contains / is for |
|---|---|
| `ClockConfig.java` | "Today" for screen checks, in the server's time zone like the EGL programs (VGVar.currentGregorianDate). |
| `EngineConfig.java` | The screen engine: the old screens' logic, run against the existing backend services. |
| `LegacyConfig.java` | Wires the legacy layer: catalog, HTTP client, program service, health check. |
| `MarisProperties.java` | All settings under maris.*. Every environment-specific value comes from here. |
| `OpenApiConfig.java` | Sets up the API description page (OpenAPI / Swagger) that lists every web address. |
| `RequestIdFilter.java` | Gives every request an id (from X-Request-Id or new), puts it in the logs and echoes it back. |
| `package-info.java` | Notes on what this folder (package) holds. |

## `main/…/domain`

The work behind each front door: the old screens' rules, which old programs to call, and the shape of the answer.

| File | What it contains / is for |
|---|---|
| `InvalidRequestException.java` | The request breaks one of the old screen's input rules; the message is the old screen's text. |
| `LegacyBusinessException.java` | A legacy program reported an error in XDCONTROL (URC other than 0 or 4). |

## `main/…/domain/auth`

The work (rules and old program calls) for: Sign-on.

| File | What it contains / is for |
|---|---|
| `SignonResult.java` | Outcome of MRS02A. messageText is the old screen's message for a failed sign-on. |
| `SignonService.java` | Sign-on through legacy program MRS02A, following the old screen MRS02I (RUIFunctions.egl, MRS02IS-CHECK_ID): group and password are upper-cased; URC 0 or 4 means the lookup worked; then USER_GRP_EXISTS and SIGNON_IS_VALID decide; … |
| `UiRoles.java` | The new UI groups users into five roles (VTD, TRANS, TOWER, SHOP, ADMIN). |
| `package-info.java` | Notes on what this folder (package) holds. |

## `main/…/domain/carbright`

The work (rules and old program calls) for: Car Bright (car cleaning).

| File | What it contains / is for |
|---|---|
| `CarBrightConfig.java` | **Setup.** The car bright module's beans. |
| `CarBrightService.java` | Car thorough cleaning report (old screens VHCBR1I and its printer selection VHCBR2I). |
| `CarBrightThoroughCleanService.java` | Add car thorough cleanings (old VHCBP1I). |

## `main/…/domain/carwash`

The work (rules and old program calls) for: Car Wash.

| File | What it contains / is for |
|---|---|
| `CarWashCarsWashService.java` | Wash of single cars outside a consist (old VHCWA3I, MRSVehicleCarWash RUIFunctions): up to 10 cars washed in a yard at a date and time, recorded under the dummy consist the screen offers. |
| `CarWashConfig.java` | **Setup.** The car wash module's beans. |
| `CarWashConsistWashService.java` | Wash of a whole consist (old VHCWA2I, MRSVehicleCarWash RUIFunctions): the consist's cars on a revenue date (VHCWA2I-GET-CARS: VHCWA5, then VHCWA3), and the wash record (VHCWA2IS-UPDATE: VHCWA6, which writes). |
| `CarWashLegacy.java` | What the car wash update screens share: the revenue date (VHIE01B) and their error answers. |
| `CarWashService.java` | Car wash reports (old screens VHCWR1I washes in a date range, VHCWR2I wash over due). |
| `CarWashTime.java` | The car wash screens' time rule (VHCWAIS-VAL-TIME of VHCWA2I, VHCWA3IS-A-TIME of VHCWA3I): the typed text, 8 characters read right to left as POS8..POS1, becomes HH:MM:SS. A "." or ":" in the third place separates hours from minut… |

## `main/…/domain/common`

The work (rules and old program calls) for: Shared helpers.

| File | What it contains / is for |
|---|---|
| `EglTexts.java` | The old screens' own fixed texts and choices, read from the screen bundle (the EGL source) so the clean services never carry a typed copy. |
| `Programs.java` | How the clean services call MARIS programs, with the old screens' common rules: XDCONTROL URC 0 or 4 = done, 100 = no rows, anything else = the program's message (XXM0IT1 text). |

## `main/…/domain/configqueries`

The work (rules and old program calls) for: Configuration tracking queries.

| File | What it contains / is for |
|---|---|
| `ConfigQueriesAxleService.java` | Axle / gear box maintenance (old screen VHCF06I, opened by the truck build's "Axle Gui"), run with the screen's own rules by ConfigQueriesRuleRunner: List (VHCF06IS-LIST: the axle or gear box, VHCF06A, and its parts) and Update (V… |
| `ConfigQueriesComponentAddService.java` | Add a component serial to stock (old screen VHCF21I), run with the screen's own rules by ConfigQueriesRuleRunner: VHCF21I-INITIAL (component types, VHCF21A; today's date), VHCF21I-GET-STOCK (the type's stock numbers, VHCF21B), Upd… |
| `ConfigQueriesComponents.java` | Config component inquiry (old screen VHCF16I). |
| `ConfigQueriesComponentsService.java` | Config component inquiry (old screen VHCF16I). |
| `ConfigQueriesConfig.java` | **Setup.** The configuration tracking queries module's beans. |
| `ConfigQueriesEgl.java` | Reads the old screens' texts from the screen bundle (EGL) when a service starts, so nothing is copied into Java. |
| `ConfigQueriesRuleRunner.java` | Runs an old configuration tracking screen's own rules on its records, without drawing it (a copy of the consist module's rule runner, ConsistRuleRunner, kept in this module per docs/API_WORK_SPLIT.md "helpers start in the module")… |
| `ConfigQueriesRuleScreens.java` | Runs one configuration tracking screen's rules for a clean API call: the screen opens for the signed-on group, then the steps the user would take (values typed into its fields, buttons pressed) run in order, and what the screen wo… |
| `ConfigQueriesTruckService.java` | Truck build (old VHCF35I) and truck inquiry (VHCF37I), both run with the screens' own rules by ConfigQueriesRuleRunner. |
| `ConfigQueriesUpdatesConfig.java` | **Setup.** The configuration tracking queries module's update screens (VHCF21I, VHCF06I, VHCF35I, VHCF37I). |

## `main/…/domain/configtracking`

The work (rules and old program calls) for: Configuration tracking (car components).

| File | What it contains / is for |
|---|---|
| `ConfigTrackingCarService.java` | A car's configuration (old screen VHCF01I): its trucks and their axles, traction motors, brake discs, bearings and gear boxes with the wheel and brake-disc measurements, run with the screen's own rules by the configuration modules… |
| `ConfigTrackingConfig.java` | **Setup.** The configuration tracking module's beans (VHCF01I car configuration, VFCF05I its report printer window). |
| `ConfigTrackingReportService.java` | The car configuration report's printer window (old screen VFCF05I, opened by VHCF01I's Print with the car): the printers (VHYS01IS-INIT-X, WS70A01) and Hard Copy (VHCF05IS-SUBMIT, VHCF05A with the chosen printer's VTAM name and th… |

## `main/…/domain/consist`

The work (rules and old program calls) for: Consists (making, splitting, clearing trains).

| File | What it contains / is for |
|---|---|
| `ConsistCarLocationService.java` | Move a car that is not in a consist to another location (old VHCY01I): the car is looked up when it is typed (VHCY01IS-GET-CAR: VHCY1A4), and Update checks the new location against the locations list (VHCY1A1), the pseudo track ro… |
| `ConsistLayUpService.java` | Lay up a train (old VHLT01I): the yards the user group may use (VHLT010) and the default one (VHLT020), a yard's storage tracks (VHLT011), the train check when the consist is typed (VHLT009, VHLT021, VHLT022), and the lay-up itsel… |
| `ConsistMaintenanceConfig.java` | **Setup.** The consist maintenance screens' beans (make train, combine, clear, change, swap, split, move a car). |
| `ConsistMaintenanceService.java` | The consist maintenance screens, each run with its own rules by ConsistRuleRunner: make train (old VHMT01I): the consist checked when it is typed (VHMT01IS-YT-CON), Create (VHMT011..016); combine trains (VHCM01I): the trains liste… |
| `ConsistReconfigureService.java` | Reconfigure a train (old VHTR01I, with its confirmation window VHTR02I): Build-Up joins an in-service train and a pseudo train, Service Reduction splits cars off an in-service train (the split buttons between its cars). |
| `ConsistRuleRunner.java` | Runs an old consist screen's own rules on its records, without drawing it. |
| `ConsistRuleScreens.java` | Runs one consist screen's rules for a clean API call: the screen opens for the signed-on group, then the steps the user would take (values typed into its fields, buttons pressed) run in order, and what the screen would show comes … |
| `ConsistScreenLogic.java` | Runs an old screen's own statement groups on its records, without a window: for screens whose rules are long chains of checks and record moves written out in the EGL (old VHLT01I's lay-up and VHTR01I's reconfigure, some 1,700 line… |
| `ConsistTrainsConfig.java` | **Setup.** Lay-up (old VHLT01I) and reconfigure (old VHTR01I / VHTR02I) beans; the terminal id the old screens record is maris.engine.terminal-id. |

## `main/…/domain/fleet`

The work (rules and old program calls) for: Fleet (all cars per yard, for the maps).

| File | What it contains / is for |
|---|---|
| `Fleet.java` | The fleet as the UI expects it (maris-ui src/api/openapi.yaml, schema Fleet). |
| `FleetService.java` | Every configured yard with its tracks and the cars on them, from legacy program VHSW01A (System Wide Map: MRS_YRD_TRKG joined to MRS_VEH, ordered by track and position). |

## `main/…/domain/ics`

The work (rules and old program calls) for: ICS reports.

| File | What it contains / is for |
|---|---|
| `IcsConfig.java` | **Setup.** The ICS module's beans. |
| `IcsCriteria.java` | What the ICS report is for (old screen VHIC30I). |
| `IcsOptions.java` | Everything the ICS criteria screen offers; each list ends with ALL, as the old drop-downs do. |
| `IcsReport.java` | The ICS / MARIS messages received on one revenue date (old screen VHIC31I). |
| `IcsReportService.java` | ICS reports. The rules are the old screens' (MARIS_RUI/EGLSource/MRSVehicleIcsReports/RUIFunctions.egl): VHIC30IS-BEGIN (the lists), VHIC30IS-SELECT and -RPT-TYPE (the criteria), VHIC31IS-GET-DATA (the report), VHIC30IS-SUBMIT (ha… |

## `main/…/domain/incidentevents`

The work (rules and old program calls) for: Incident events (vehicle desk work sheet).

| File | What it contains / is for |
|---|---|
| `IncidentEventsConfig.java` | **Setup.** The incident events module's beans. |
| `IncidentEventsDates.java` | MRSCommonCode.XXDATES-CONVERT as the incident event screens use it: "MDY" turns YYYY-MM-DD into MM-DD-YYYY and "YMD" the other way; when the year part is not numeric the text is copied unchanged (blank stays blank). |
| `IncidentEventsEgl.java` | Texts of the incident event screens that EglTexts does not reach: the text an "x" in ARRAY test looks for. |
| `IncidentEventsIncidentFiling.java` | The texts and limits of the work sheet's "CreMaint" button (old VHIE03IS-WHICH-ONE, VHIE04IS-CK-DATA / -CK-DATA-F / -CK-DATA-T, VHIE03IS-CK-DATA-Y / -X, VHIE03IS-BLD-MSG, VHIE03IS-MOVE-MSG, the VHIE04IS-STORE* groups), all read fr… |
| `IncidentEventsService.java` | Event and incident log (old screens VHIE01I log, VHIE02I its printer selection, VHIE06I consist look-up). |
| `IncidentEventsSymptomHistoryService.java` | Events and incidents of one symptom code over the last N days (old screen VHIE07I, opened by VHIE03I's Search). |
| `IncidentEventsWorksheetService.java` | The vehicle desk work sheet (old screen VHIE03I, "Revenue Event Log"): the events logged for a revenue date, adding an event, updating or deleting one. |

## `main/…/domain/incidents`

The work (rules and old program calls) for: Incidents.

| File | What it contains / is for |
|---|---|
| `IncidentCalls.java` | The checks the incident entry screens share: the user group's access (VH01A02), the symptom code (VHINC1A), the speed. |
| `IncidentScreens.java` | What the incident screens share, read from their EGL: field lengths of their working records (messages are built by moving texts into fixed-length parts), the access check part names, and the way they join error texts. |
| `IncidentsCarService.java` | Vehicle incidents of one car (old VHINC03I), opened for one incident type: event (EVT), shop (SHN) or miscellaneous (MSC). |
| `IncidentsConfig.java` | **Setup.** The incidents module's beans; updates are recorded with the terminal id the screens use. |
| `IncidentsNeverGoService.java` | Vehicle tracking change incident "never go" (old VHCI03I): a car's status changed to a never-go status with a narrative. |
| `IncidentsRevenueService.java` | Revenue incidents of one car (old VHINC06I): every check of the old screen (car VHINC6A, symptom VHINC1A, date AFCXVLD against the revenue date VHXREVC, time), then VHINVC, VHINCX and the incident form VHINC3C. |
| `IncidentsScreenLogic.java` | Runs an old screen's own statement groups on its records, without a window: for screens whose rules are long chains of checks and record moves written out in the EGL (old VHCI02I's seven actions over some 2,700 lines). |
| `IncidentsTrackingChangeConfig.java` | **Setup.** Beans of the vehicle tracking change incident screens VHCI02I and VHCI03I (they record the terminal id the screens use). |
| `IncidentsTrackingChangeService.java` | Vehicle tracking change incident (old VHCI02I): list a car's incidents for one of seven actions (car status GO / NO GO / PM / USABLE, defer, delete, error NO GO, undelete, force close, move to another car), mark the incidents to c… |
| `IncidentsTrackingChangeSupport.java` | The rules VHCI02I and VHCI03I (vehicle tracking change incident) share: the backend's date and time (VHCI02G), the status-change date / time / narrative checks (AFCXVLD and VHCI01IS-BLD-MSG's texts), the pseudo-consist reset (VHIN… |
| `IncidentsTrainService.java` | Train incidents (old VHINC01I): an incident of a whole consist, recorded on the train's pseudo car. |
| `IncidentsVehicleConfig.java` | **Setup.** The vehicle incident screens' beans (VHINC08I, VHINC09I, VHINC10I); updates record the engine's terminal id. |
| `IncidentsVehicleCreateService.java` | Filing a vehicle incident for one car (old VHINC08I, opened from the vehicle menus as Incident Yard, Incident Shop - NOGO or the revenue problem fix). |
| `IncidentsVehicleMaintainService.java` | Vehicle incident maintenance (old VHINC10I, "Vehicle Incd Maint"): any incident can be listed (VHINC1D "BOTH") and every field rewritten, status, type, discovered duration and cumulative hours included (VHINCXC). |
| `IncidentsVehicleSupport.java` | What the vehicle incident screens VHINC08I, VHINC09I and VHINC10I share: their message line (the old *-MOVE-MSG loop), texts built from fixed-width message fields, an incident's narratives (VHINC1D) and the EGL lookups behind them… |
| `IncidentsVehicleUpdateService.java` | Changing a vehicle incident (old VHINC09I, "Change Incident - Service"): List reads it (VHINC1D "BOTH"); yard, shop, event, misc and revenue incidents can change their symptom, location (and for revenue incidents speed and directi… |

## `main/…/domain/prevmaint`

The work (rules and old program calls) for: Preventive maintenance.

| File | What it contains / is for |
|---|---|
| `PrevMaintConfig.java` | **Setup.** The preventive maintenance module's beans. |
| `PrevMaintRecordText.java` | A program field read back as the text the old screen sees. |
| `PrevMaintScheduleService.java` | Schedule or reschedule a car's PM (old VHPMS01I). |
| `PrevMaintService.java` | Preventive maintenance reports (old criteria screen VHHPM1I and its five reports VHHPR1I, VHHPM2I, VHPMR1I, VHHPD1I, VHHPD2I). |

## `main/…/domain/repair`

The work (rules and old program calls) for: Repairs.

| File | What it contains / is for |
|---|---|
| `RepairConfig.java` | **Setup.** The repair module's beans. |
| `RepairMessages.java` | Small rules the repair screens share, written once here. |
| `RepairService.java` | Vehicle repair (MARIS_RUI/EGLSource/MRSVehicleRepair): VHRV01I repairs of an incident, VHRV03I repairs of an event (EVT) incident, VHRV04I changing or deleting a repair, VHRV02I a repair's components. |

## `main/…/domain/screens`

The work (rules and old program calls) for: Older per-button screen actions.

| File | What it contains / is for |
|---|---|
| `ActionNotMigratedException.java` | The button exists on the screen, but its logic has not been translated into the middleware yet. |
| `ActionResult.java` | What a screen button returns, as the UI expects it (maris-ui src/api/openapi.yaml, schema ActionResult). |
| `ScreenAction.java` | One push button of one MARIS screen, translated from the old screen's EGL logic (MARIS_RUI/EGLSource/&lt;module&gt;/RUIFunctions.egl and &lt;SCREEN&gt;Connections.egl). |
| `ScreenActionRegistry.java` | Runs a screen button. Only buttons with a translated ScreenAction reach the MARIS backend: the old screens call their programs conditionally and many of them write data, so the middleware never runs a button's program list blindly… |

## `main/…/domain/screens/incident`

The work (rules and old program calls) for: Older per-button screen actions.

| File | What it contains / is for |
|---|---|
| `RevenueIncidentLogList.java` | VHIE01I Revenue Incident Log, button "List" (Push_Button3). |

## `main/…/domain/secondaryrepair`

The work (rules and old program calls) for: Secondary repair (shop jobs).

| File | What it contains / is for |
|---|---|
| `SecondaryRepairCommentsService.java` | Job and repair comments of a sub job (old VHSR02I, opened from the menu, the job split VHSR08I and the labor detail VHSR03I): list the latest comment (VHSR02E, VHSR02F), page through them (VHSR02C), add one (VHSR02A, then VHSR02D … |
| `SecondaryRepairConfig.java` | **Setup.** The secondary repair module's beans. |
| `SecondaryRepairForms.java` | What the secondary repair update screens share: their error list joined the way every *-MOVE-MSG does, the screen's MM-DD-YYYY dates, the AFCXVLD date check (MRSCommonCode.AFCXVLD-VALIDATE) and the 548-day check (*-DATE-CHK). |
| `SecondaryRepairInDoorService.java` | In the door (old VHSR01I, from the menu): a new job for a car or for wayside equipment, after the checks of VHSR01IS-CREATE (the ones it shares with the job split, plus the car VHINC6A, the department's equipment VHSR01B / VHSR01C… |
| `SecondaryRepairJobChecks.java` | The checks a new job (VHSR01IS-CREATE) and a new sub job (VHSR08IS-CREATE) share, in the old order: work type (VHSRWT), date in (AFCXVLD, then not in the future and not older than the screen's limit), repair area (VHSRRA), stock n… |
| `SecondaryRepairJobSplitService.java` | Job split (old VHSR08I, from the menu and after a new job in VHSR01I): a job's sub jobs (VHSR08A), one sub job with its comments (VHSR08B), and a new sub job (VHSR08C) after the checks VHSR08IS-CREATE shares with VHSR01I. Its Comm… |
| `SecondaryRepairLaborService.java` | Labor detail of a sub job that is out the door, and closing it (old VHSR03I, opened from the repair detail VHSR09I): the sub job's state (VHSR03F), its labor (VHSR03A), whether it has repairs (VHSR09A), its repair comments (VHSR03… |
| `SecondaryRepairOutTheDoorConfig.java` | **Setup.** The bean of the secondary repair "out the door" update (old VHSR04I). |
| `SecondaryRepairOutTheDoorService.java` | A sub job logged out the door (old VHSR04I, MRSSecondaryRepair RUIFunctions): the drop-down lists (VHSR04IS-INIT: VHSRWT, VHSR04A), the sub job looked up by job and doc number (VHSR04IS-RET-DATA: VHSR02E; only an open one can go o… |
| `SecondaryRepairRepairDetailService.java` | Repair detail of a sub job that is out the door (old VHSR09I, from the menu): its repairs (VHSR09B, VHSR09A), a kit's check (VHSR09C), a stock's short description (VHSR09H), and adding repairs, typed and / or from a kit (VHSR09F, … |
| `SecondaryRepairService.java` | Secondary repair, read-only screens: stock inquiry (VHSR05I), job status (VHSR11I), job history (VHSR10I) and reprint of the job form (VHSR15I). |

## `main/…/domain/tables2`

The work (rules and old program calls) for: Table maintenance 2 (MRS messages).

| File | What it contains / is for |
|---|---|
| `Tables2Config.java` | **Setup.** The table maintenance 2 module's beans (MRS messages received: VHCCS04I, 05I, 06I, 07I, 18I). |
| `Tables2Egl.java` | Reads the table maintenance 2 screens' texts from the screen bundle (EGL) when a service starts, so nothing is copied into Java. |
| `Tables2MessageDetailsService.java` | A received message's cars (old VHCCS06I: VHCCS6A, VHCCS6E; Update VHCCS6C, Delete VHCCS6D) and errors (old VHCCS07I: VHCCS7A; Update VHCCS7C, Delete VHCCS7D). |
| `Tables2Messages.java` | Request and response types of the MRS messages received screens (old VHCCS04I, VHCCS05I, VHCCS18I, VHCCS06I, VHCCS07I). |
| `Tables2MessagesService.java` | MRS messages received (old VHCCS04I): its criteria lists and proposed date / times (VHCCS04I_INIT: VHCCS4E, 4F, 4G, 4H, 4I), List (VHCCS04I_LIST: AFCXVLD, VHYTIME for both times, VHCCS4A, each row's scanner direction from VHCCS4H)… |

## `main/…/domain/tables3`

The work (rules and old program calls) for: Table maintenance 3 (component serials).

| File | What it contains / is for |
|---|---|
| `Tables3Config.java` | **Setup.** The table maintenance (app 3) module's beans: component serials (old VHCF49I, VHCF50I, VHCF51I, VHCF52I). |
| `Tables3Egl.java` | Reads the old table maintenance screens' texts and rules from the screen bundle (EGL) when a service starts, so nothing is copied into Java. |
| `Tables3SerialDataService.java` | A component serial's hours (old VHCF51I) and geo data (VHCF52I), both opened from VHCF49I for the selected row or for every serial. |
| `Tables3SerialService.java` | Component serial maintenance: the list (old VHCF49I) and one serial's detail and update (VHCF50I). |
| `Tables3Serials.java` | Request and response types of the component serial maintenance screens (old VHCF49I list, VHCF50I detail, VHCF51I serial hours, VHCF52I serial geo data). |

## `main/…/domain/vehiclemaint`

The work (rules and old program calls) for: Vehicle maintenance.

| File | What it contains / is for |
|---|---|
| `VehicleMaintCarHoursService.java` | Car hours after a test run (old VHVM08I): a car's hours (VHVM1A5), and adding test hours to them (VHVM8A1). |
| `VehicleMaintCarService.java` | The vehicle table: add a car (old VHVM02I, program VHVM1A3) and change a car (old VHVM03I, VHVM1A5 reads it and VHVM1A4 saves it). |
| `VehicleMaintConfig.java` | **Setup.** The vehicle maintenance module's beans. |
| `VehicleMaintConsistHistoryService.java` | Consist history maintenance (old VHVM19I): the consists in a number range on a revenue date (VHVM19A) and a change of one history record's status and ICS details (VHVM19B). |
| `VehicleMaintConsistStatusService.java` | Consist status maintenance (old VHVM10I): the consists in a number range (VHVM10A) and a change of one consist's status and ICS details (VHVM10C). |
| `VehicleMaintConsistTable.java` | What the consist status (VHVM10I) and consist history (VHVM19I) screens share: their table and their date conversions. |
| `VehicleMaintEgl.java` | Field lists read from an old statement group's conditions (the module's own helper, next to EglTexts). |
| `VehicleMaintNarrativeConfig.java` | **Setup.** The narrative window's bean (old VHNAR01I); narratives are recorded with the terminal id the screens use. |
| `VehicleMaintNarrativeService.java` | The narrative window (old VHNAR01I) that incident and repair screens open: it shows one narrative of an incident (or of an incident's repair document), steps to the previous / next one (VHXNR1A, repair VHXNR5A), adds a narrative (… |
| `VehicleMaintReportsService.java` | Vehicle maintenance, read-only screens: an incident's narrative (old VHNAR02I), the vehicle event report (VHVM12I) and the car event report (VHVM13i). |
| `VehicleMaintScreenFields.java` | What an old screen's wiring says about a record: which widget shows which field (connections "screen.Widget object / selectedItem" to "RECORD FIELD data") and which widgets a trigger disables. |
| `VehicleMaintStatusHistoryService.java` | An incident's status history (old VHVM06I): the entries (VHVM6A1), add one (VHVM6A2), change one (VHVM6A3) and delete one (VHVM6A4), with VHVM06IS-VDATE's date and time checks and VHVM06IS-MOD-DATA's required fields. |
| `VehicleMaintTrackingConfig.java` | **Setup.** Bean of the vehicle parts status / mod tracking screen VHVM11I (it records the terminal id the screens record). |
| `VehicleMaintTrackingService.java` | Vehicle parts status / mod tracking (old VHVM11I): the tracking events of cars (awaiting parts, battery, mods ...), listed by criteria (VHVM11A), added (VHVM11B), updated, closed and removed (VHVM11C, a battery close also updates … |
| `VehicleMaintUpdatesConfig.java` | **Setup.** Beans of the vehicle maintenance update screens VHVM08I, VHVM10I and VHVM19I (they record the terminal id the screens record). |

## `main/…/domain/vehiclequeries`

The work (rules and old program calls) for: Vehicle queries (status reports).

| File | What it contains / is for |
|---|---|
| `VehicleQueriesBatchReportService.java` | The vehicle queries' batch print reports: one old screen each, all built from the same template (a from / to date that two programs fill in, an optional yard list, a printer, and Hard Copy that checks the dates and submits the rep… |
| `VehicleQueriesCarHoursService.java` | Car hours (old VHCHR1I): a car's total revenue hours between two dates (List, program VHCHR1A) and its print (Hard Copy, program VHCHR01). |
| `VehicleQueriesCarInquiryService.java` | Status / history inquiry of one car (old VHSV07I asks for the car, VHSV06I shows it): the car, its incidents in the date range VHSV06F gives, an incident's narrative and consist (VHSV06N), its repairs (VHSV06C) with their narrativ… |
| `VehicleQueriesCarStatusChangeService.java` | Change a car's vehicle status (old VHCHG1I): read the car's status (VHVM1A2), then record the new one (VHVM1A1, an update). |
| `VehicleQueriesCarStatusService.java` | Car status history (old VHCSH1I) and its print (VHCSH1I Print, then the printer window VHCSH2I). |
| `VehicleQueriesConfig.java` | **Setup.** |
| `VehicleQueriesConsistLogConfig.java` | **Setup.** beans of the consist log (VHCL01I, VHCL02I) and the daily vehicle status (VHDVS1I .. VHDVS4I) |
| `VehicleQueriesConsistLogService.java` | Consist log (old VHCL01I asks for the consist range and revenue date, VHCL02I shows the consists with their cars): the checks of VHCL01IS-VALIDX (the date checked by program VHCL01E), the consists (VHCL02B) and their cars (VHCL02C… |
| `VehicleQueriesConsistOrientationService.java` | Consist orientation report (old VHCO01I): a consist range and a revenue date range printed by program VHCO011. |
| `VehicleQueriesConsistTrackingConfig.java` | **Setup.** Consist tracking (old VHST01I .. VHST05I) |
| `VehicleQueriesConsistTrackingService.java` | Consist tracking (status trains). |
| `VehicleQueriesDailyStatusService.java` | Daily vehicle status (old VHDVS1I, with its Next pages VHDVS2I and VHDVS3I and its printer window VHDVS4I). |
| `VehicleQueriesDncSheetService.java` | Reprint of the discrepancy and correction (D and C) sheet (old VHDC01I): a blank form, or the sheet of a car and/or incident. |
| `VehicleQueriesFleetReportService.java` | Fleet report (old VHFR01I): every car (program VHFR01A) counted by car type into 17 rows, and the available GO cars by the yard they are in; Hard Copy prints it (VHFR01C). |
| `VehicleQueriesHomeYardFleetService.java` | Home yard fleet summary (old VHHF01I) and its print (printer window VHHF02I). |
| `VehicleQueriesHomeYardStatusService.java` | Home yard status (old VHYS01I criteria with its four report options) and the Base / Status report it opens (VHYS02I: cars, a car's incidents, an incident's narrative). |
| `VehicleQueriesMiscConfig.java` | **Setup.** Vehicle queries: consist orientation (VHCO01I), D and C sheet reprint (VHDC01I), SCRAM (VHSCM1I), car status change (VHCHG1I). |
| `VehicleQueriesOldJulian.java` | VHST04IS-CL-WASH's date arithmetic, step for step as the old screen does it: MRSCommonCode XDATECON-GREG2JUL (a mm-dd-yyyy date to the number CCYYDDD, with the month table XDATECON-LOAD-TBL) and XJULIAN-FIX-S (days between two suc… |
| `VehicleQueriesProgramArguments.java` | The fixed texts a statement group passes to a program, e.g. |
| `VehicleQueriesRawText.java` | A field of a program record as the old screens see it: its characters at full width. |
| `VehicleQueriesRepeaterCarsService.java` | Repeater cars (old VHRC01I criteria, VHRC02I incidents list): the home yards, the checks before Display, the incidents of a car or a yard (VHRC02A), and Hard Copy (VHRC011). |
| `VehicleQueriesScramService.java` | SCRAM report (old VHSCM1I): for a schedule day and time, the cars each home yard provides for the four yards (scheduled, actual, difference), from program VHSCM1B, one home yard at a time as the old Prv / Nxt buttons page. |
| `VehicleQueriesScreenLogic.java` | Runs an old screen's own statement groups on its records, without a window: for screens whose result is a long calculation written out field by field in the EGL (old VHDVS1I adds up 50 rows of counts into 9 tables over some 1,700 … |
| `VehicleQueriesStatusCriteria.java` | The criteria screens of the home yard status (VHYS01I) and yard status (VHYS06I) reports: their choices, the checks of Display (statement groups CHK-SEL then MOVE-VAL) and of Print (CHK-SEL-X then SUBMIT). |
| `VehicleQueriesTypeSummary.java` | The 17-row car summary by car type that VHYS05I and VHYS10I build. |
| `VehicleQueriesVehicleStatusService.java` | Vehicle status (old VHSV01I criteria, VHSV02I incident report). |
| `VehicleQueriesYardStatusService.java` | Yard status (old VHYS06I criteria) and its reports: Base / Status (VHYS07I), NOGO (VHYS08I), Summary (VHYS09I) and the summary by car type (VHYS10I). |

## `main/…/domain/wayside`

The work (rules and old program calls) for: Wayside maintenance.

| File | What it contains / is for |
|---|---|
| `WaysideConfig.java` | **Setup.** The wayside module's beans. |
| `WaysideNarrativeService.java` | The narratives of a wayside incident, repair or PM (old WS13I). |
| `WaysideStockService.java` | Wayside stock number search (old screen WS17I, a look-up other wayside screens open). |

## `main/…/domain/yardqueries`

The work (rules and old program calls) for: Yard tracking queries.

| File | What it contains / is for |
|---|---|
| `YardQueriesConfig.java` | **Setup.** The yard tracking queries module's beans. |
| `YardQueriesEgl.java` | Reads the old screens' rules and texts from the screen bundle (EGL) when a service starts, so nothing is copied into Java. |
| `YardQueriesHistory.java` | The yard history reports opened from VHYT27I: car location history (VHYT29I) and vehicle status history (VHYT33I). |
| `YardQueriesHistoryService.java` | The history reports VHYT27I opens: car location history (VHYT29I: VHYT29IS-GET-DATA / -REFORMAT / -CHECK, program VHYT29A) and yard vehicle status history (VHYT33I: VHYT33IS-..., VHYT33A). |
| `YardQueriesOutOfService.java` | The reason out of service report (old VHYT32I), detail or summary, as its window showed it. |
| `YardQueriesOutOfServiceService.java` | The reason out of service report (old VHYT32I, opened by VHYT27I's Display for report 6, detail, or 7, summary): the reason changes in the date range (VHYT32A), their out of service times (VHYT32B, which records the run in MARIS's… |
| `YardQueriesReportLogic.java` | Runs an old report screen's own statement groups on its records, without a window: for the yard reports whose rules are long runs of field-by-field arithmetic in the EGL (old VHYT26I yard location status, VHYT32I reason out of ser… |
| `YardQueriesReports.java` | The reports criteria window (old screen VHYT27I). |
| `YardQueriesReportsService.java` | The reports criteria window (old screen VHYT27I): VHYT27IS-BEGIN (printers WS70A01, dates VHYT27B, yards VHRT04A) and Hard Copy (VHYT27IS-TEST-DATE, VHYT27IS-SUBMIT). |
| `YardQueriesShopStatus.java` | The shop status report (old screen VHYT25I) for one yard: the cars in the shop with how long they have been there, and the cars out of the yard (its second list, VHYT30). |
| `YardQueriesShopStatusService.java` | The shop status report (old screen VHYT25I). |
| `YardQueriesYardLocation.java` | The yard location status report (old VHYT26I) as its window showed it. |
| `YardQueriesYardLocationConfig.java` | **Setup.** Beans of the yard location (old VHYT26I) and reason out of service (VHYT32I) reports; terminal id = maris.engine.terminal-id. |
| `YardQueriesYardLocationService.java` | The yard location status report (old VHYT26I, opened by VHYT27I's Display for report 2): the yard's cars (VHYT26A), the shop / yard exchange (VHYT30A), the summary by out of service reason (sorted by VHYT26C, which writes MARIS's … |

## `main/…/domain/yardreports`

The work (rules and old program calls) for: Yard tracking reports and maps.

| File | What it contains / is for |
|---|---|
| `YardReportsConfig.java` | **Setup.** The yard reports module's beans. |
| `YardReportsLayout.java` | A yard map's tracks and spots, read from the old screen's LOAD statement group when the service starts: if (DATA.YRD-SUB-LOC[COUNTER] == "S-1") VHIC01IS-S1(); names a track and the function placing its cars, whose if (DATA.POSN-NO… |
| `YardReportsMap.java` | One yard map (old screens VHIC01 / VHIC02, ...): the map's tracks and spots (old LOAD order) and the cars on them. |
| `YardReportsMove.java` | The outcome of moving a pseudo train's cars to another yard (old screen VHIC03I): moved, or not (no room), with the old message. |
| `YardReportsMoveService.java` | Move a pseudo train's cars to another yard (old screen VHIC03I, opened from VHYT11I with the cars' yard and positions). |
| `YardReportsPseudo.java` | Configure pseudo trains (old screen VHYT53I): what the yard offers to build a new pseudo consist from. |
| `YardReportsPseudoService.java` | Configure pseudo trains (old screen VHYT53I). |
| `YardReportsService.java` | Yard maps. The rules are the old screens' (MARIS_RUI/EGLSource/MRSYardTrackingReport/RUIFunctions.egl): &lt;screen&gt;IS-INIT (the yard asked for), -LOAD and the per-track functions (which spots show which car, the label), GiveACo… |
| `YardReportsSystemWide.java` | The BART system-wide map (old screen VHSW01I): the places it marks and the cars at each (none = not marked). |

## `main/…/domain/yardtracking`

The work (rules and old program calls) for: Yard tracking (track windows, car moves, maps).

| File | What it contains / is for |
|---|---|
| `YardTrackingConsistVerifyLogic.java` | Runs an old screen's own statement groups on its records, without a window: for screens whose rules are long chains of checks and record moves written out in the EGL (old VHYT12I's verify / reset of a pseudo train: ten car groups … |
| `YardTrackingConsistVerifyService.java` | Verify / reset a pseudo train (MARIS_RUI/EGLSource/MRSYardTracking, old VHYT12I, opened from the car move window with the track and positions of the cars picked). |
| `YardTrackingHaywardConfig.java` | **Setup.** The Hayward yard update map (old VHYT05I). |
| `YardTrackingHaywardMapService.java` | The Hayward yard map (MARIS_RUI/EGLSource/MRSYardTracking, old screen Vhyt07i): VHYT07IS-INIT reads the yard's cars (VHYT07A), VHYT07IS-LOAD and its per-track groups put each car on its spot, labelled like the other maps (a left o… |
| `YardTrackingHaywardService.java` | The Hayward yard update map (old VHYT05I): the cars VHYT07A returns on the tracks and spots of VHYT05IS-LOAD-X, each with the label and colour its per-track group gives (a left orientation first, "$" when SOFTVER is set, GiveAColo… |
| `YardTrackingMap.java` | One yard tracking map (old screens VHYT40I / VHYT41I Dublin-Pleasanton, VHYT50I / VHYT51I Pittsburg-Bay Point, VHYT04I Hayward shop): the map's tracks and spots (old LOAD order) and the cars on them, in the same shape as the yard … |
| `YardTrackingMapsConfig.java` | **Setup.** The yard tracking maps' beans (VHYT40I, VHYT41I, VHYT50I, VHYT51I, VHYT04I). |
| `YardTrackingMapsLayout.java` | A yard tracking map's tracks and spots, read from the old screen's LOAD when the service starts. |
| `YardTrackingMapsService.java` | Yard tracking maps (MARIS_RUI/EGLSource/MRSYardTracking): VHYT40I / VHYT41I (Dublin-Pleasanton, program VHYT40A), VHYT50I / VHYT51I (Pittsburg-Bay Point, VHYT50A) and VHYT04I (Hayward shop, VHYT04A). |
| `YardTrackingMiscConfig.java` | **Setup.** Beans for old VHYT22I, VHYT23I, VHYT31I (shop activity and its prints), VHYT52I, VHYT54I (in-service trains) and VHYT34I (make / break overrides, module MrsYardTrackingQueries; it runs on this package's screen logic runner). |
| `YardTrackingMove.java` | Moving cars on a track (old VHYT11I "Car Move"), changing a car's orientation (VHYT13I) and the yard car list hard copy (VHYT24I). |
| `YardTrackingMoveConfig.java` | **Setup.** The car move windows' beans (old VHYT11I, VHYT13I, VHYT24I); the terminal id is maris.engine.terminal-id. |
| `YardTrackingMoveEgl.java` | Reads the track windows' texts from the screen bundle (EGL) when a service starts, so nothing is copied into Java. |
| `YardTrackingMoveScreenLogic.java` | Runs an old screen's own statement groups on its records, without a window: for screens whose rules are long chains of checks and record moves written out in the EGL (old VHYT11I car move on a track; copied from the track feature … |
| `YardTrackingMoveService.java` | Moving cars on a track (old VHYT11I "Car Move", opened from the yard maps with a yard, a track and the positions clicked there): the yard and track (VHYT08B), the car types' marks (VHYT08C), the cars (VHYT08A), the "Move to" track… |
| `YardTrackingOrientationService.java` | Changing a car's orientation (old VHYT13I, opened from the car move window with the yard, track and car): the cars on the track (VHYT13A), the chosen car's two orientation marks (VHYT13B), then Change: VHYT13E checks the car did n… |
| `YardTrackingOverridesService.java` | Make / break overrides of a yard's trains for a revenue date (old VHYT34I, module MrsYardTrackingQueries): the date and schedule (VHYT34A, VHYT34B), the make / break times (VHYT34C/D), the trains (VHYT34H) and their arrival times … |
| `YardTrackingPseudoConfig.java` | **Setup.** The pseudo train feature's beans: pseudo status train and its printer window (old VHYT09I, VHYT01I), the Hayward yard map (Vhyt07i), verify / reset a pseudo train (VHYT12I; the terminal id is maris.engine.terminal-id). |
| `YardTrackingPseudoEgl.java` | Reads the pseudo train windows' texts and numbers from the screen bundle (EGL) when a service starts, so nothing is copied into Java (old VHYT09I, VHYT01I, VHYT07I, VHYT12I). |
| `YardTrackingPseudoTrain.java` | The pseudo status train window (old VHYT09I) and its printer window (VHYT01I). |
| `YardTrackingPseudoTrainService.java` | The pseudo status train (MARIS_RUI/EGLSource/MRSYardTracking, old VHYT09I) and its printer window (VHYT01I). |
| `YardTrackingShopActivityService.java` | Shop activity for a day (old VHYT31I: yards VHYT31A, yard name VHYT31H, the working date VHYT31E, the cars and counts VHYT31B) and the prints that go with it: VHYT23I (the shop activity report, VHYT23A, opened by VHYT31I's Print) … |
| `YardTrackingShopAdminConfig.java` | **Setup.** The shop administration maps (VHYT10I, VHYT95I) and the shop car move (VHYT03I with its reason check VHYT42I). |
| `YardTrackingShopAdminService.java` | The shop administration maps (MARIS_RUI/EGLSource/MRSYardTracking): old VHYT10I (Hayward shop, programs VHYT08C and VHYT04A) and VHYT95I (Richmond shop, VHYT95A). |
| `YardTrackingShopMapsConfig.java` | **Setup.** The Concord and Richmond shop maps' beans (VHYT60I, VHYT96I). |
| `YardTrackingShopMapsService.java` | The shop maps that work like the Hayward shop (VHYT04I): old VHYT60I (Concord shop, program VHYT60A, VHYT60IS-LOAD2) and VHYT96I (Richmond shop, VHYT95A, VHYT96IS-LOAD). |
| `YardTrackingShopMoveService.java` | The shop car move (old VHYT03I, opened by the shop administration maps VHYT10I / VHYT95I after their second click) and its reason check window (old VHYT42I). |
| `YardTrackingTrack.java` | One track's cars (old VHYT08I "Yard Detail Inquiry"): 30 car positions a page, and what can be done with them. |
| `YardTrackingTrackConfig.java` | **Setup.** The track windows' beans (old VHYT08I, VHYT02I, VHYT06I, VHYT14I); the terminal id is maris.engine.terminal-id. |
| `YardTrackingTrackEgl.java` | Reads the track windows' texts from the screen bundle (EGL) when a service starts, so nothing is copied into Java. |
| `YardTrackingTrackFixOrderService.java` | Fix the order of cars on a track (old VHYT14I, opened by Fix Order on the track windows): the track's cars (VHYT14A); Fix Order inserts one car before or after another after checking the track did not change (VHYT14B), asks first … |
| `YardTrackingTrackReasonService.java` | A car's move reason on a track (old VHYT06I, opened by Change Reason on the track windows): the reasons (VHYT06A) and the car (VHYT06B) when it opens; Update checks the car still has its reason (VHYT06C), writes the new one (VHYT0… |
| `YardTrackingTrackReportService.java` | The yard tracking report printer window (old VHYT02I, Print on the track windows): the printers (WS70A01), the yards and a yard's tracks (VHYT02B, plus "ALL"), and Hard Copy (VHYT02A, a print program: never run by live tests). |
| `YardTrackingTrackScreenLogic.java` | Runs an old screen's own statement groups on its records, without a window: for screens whose rules are long chains of checks and record moves written out in the EGL (old VHYT08I's track of 30 car positions, VHYT14I's fix order). |
| `YardTrackingTrackService.java` | One track's cars (old VHYT08I "Yard Detail Inquiry"): the yard and track descriptions (VHYT08B), the move-to locations and the tracks whose order can be fixed (VHYT08F, VHYT08H), the car types' orientation marks (VHYT08C), the car… |
| `YardTrackingTrainsService.java` | In-service trains: old VHYT52I (pseudo correction: the in-service trains of a dispatch location, VHYT52A, and the request to retrieve a train's cars into the pseudo track, VHYT52B) and VHYT54I (force clear a train to a location: V… |
| `YardTrackingYardPrintService.java` | The yard car list hard copy (old VHYT24I, opened from the yard maps with the yard): the printers (WS70A01), then Hard Copy submits the yard's report program, which VHYT24IS-SUB chooses by yard (VHYT24A Hayward, VHYT02E/VHYT02C Dub… |

## `main/…/engine`

The screen engine: runs any of the 215 original screens as they were written.

| File | What it contains / is for |
|---|---|
| `ScreenBundle.java` | The old screens, as generated from the EGL source by tools/egl-catalog-generator (ScreenBundleGenerator): record layouts, data tables, statement groups and per-screen connections and widgets. |
| `ScreenEngine.java` | Runs the old screens' logic on the server. |

## `main/…/engine/egl`

Reads the old screens' EGL code (turns text into a structure the engine can run).

| File | What it contains / is for |
|---|---|
| `Ast.java` | The part of the EGL language the old screens' statement groups use. |
| `Lexer.java` | Tokens of EGL statement groups (comments are already removed by the bundle generator). |
| `Parser.java` | Parses a function file (RUIFunctions.egl / CommonFunctions.egl) into functions. |

## `main/…/engine/runtime`

Runs the old EGL statements on the screens' records.

| File | What it contains / is for |
|---|---|
| `Conv.java` | EGL value semantics on record bytes: what an assignment stores and what a reference reads. |
| `EngineException.java` | The old screen logic could not be run (unknown name, bad index ...). |
| `Interp.java` | Runs EGL statement groups against a screen's records. |
| `Rec.java` | One record variable of a screen: its layout and its bytes. |

## `main/…/engine/screen`

The old screens' parts at run time: widgets, records and the wiring between them.

| File | What it contains / is for |
|---|---|
| `Args.java` | action arguments with their parameter names (createConstantParameter / createAttributeParameter names) |
| `ArrayFieldPart.java` | A record field as an object (gt2 HptArrayField / HptField), e.g. |
| `ConnPart.java` | An event-to-action connection as a part: "result" / "normalResult" hold the action's last return value. |
| `ExecPart.java` | ExecutablePart { callFunction = FN }: "execute" runs the statement group, then its queued field events, then "hasExecuted". |
| `Part.java` | Anything a connection can point at: a record, a function part, a variable, a widget, a child screen, a connection. |
| `RecordPart.java` | A record as a connectable part (gt2 HptRecordPart). |
| `ScreenInstance.java` | One running old screen: its records, function parts, widgets, child screens and connections, built from the bundle's description of its Connections handler, and an interpreter for its statement groups. |
| `ScreenPart.java` | The "screen" variable of a Connections handler: its promoted attributes, actions and events. |
| `ScreenSession.java` | The old screens one user has open: their windows, the event queue that a prompt pauses, and the open prompt. |
| `VariablePart.java` | VariablePart: holds a value (often a record's array field, or a list of selection indices). |
| `WidgetPart.java` | A widget of a screen (VAST emulation): its value, list items, selection, colours, enabled / visible state. |
| `WrapperPart.java` | A ViewWrapper: a child screen of this screen (e.g. |

## `main/…/legacy`

The phone line to the old system: calls the old MARIS programs.

| File | What it contains / is for |
|---|---|
| `LegacyProgramService.java` | Runs a legacy program by name with JSON-style inputs and returns decoded JSON-style outputs. |
| `ProgramResult.java` | Decoded output of one legacy call. |
| `UnknownProgramException.java` | The error raised when asked to call an old program the catalog does not know. |

## `main/…/legacy/client`

Sends the call over the network to the old backend and checks it is reachable.

| File | What it contains / is for |
|---|---|
| `LegacyBackendHealthIndicator.java` | UP when the EGL web application answers HTTP at all (any status: its root page is a 404 by design). |
| `LegacyProgramFailedException.java` | The service ran but the EGL call failed: PROGRAM_RETURN_REC.errorCode is not 00000000. |
| `LegacyProtocolException.java` | The EGL backend answered, but not with a valid JSON-RPC result (HTTP error page, malformed body). |
| `LegacyServiceClient.java` | Speaks the EGL REST services' protocol exactly as the old browser UI does: POST {baseUrl}/restservices/{Service} {"method": "MRS02A", "params": [{"contents": "%xx-escaped record bytes"}, ..., {"errorCode": "", ...}]} -> {"result":… |
| `LegacyUnavailableException.java` | The EGL backend could not be reached in time (connection refused, timeout, circuit breaker open). |
| `package-info.java` | Notes on what this folder (package) holds. |

## `main/…/legacy/codec`

Packs and unpacks data into the old fixed-width byte format.

| File | What it contains / is for |
|---|---|
| `CodecException.java` | A value does not fit the record layout (too long, too many digits, wrong type) or wire data is malformed. |
| `FieldCodec.java` | Reads and writes single field values exactly like the gt2 browser layer does (ITFNonNumericDataItem, ITFNumericDataItem, ITFPackDataItem, ITFPacfDataItem, ITFBinDataItem). |
| `RecordCodec.java` | Converts between JSON-style maps and a record's fixed byte layout. |
| `WireEncodingGuard.java` | The EGL backend answers in the encoding it received. |
| `WireEscaping.java` | The %xx escaping the gt2 browser layer applies to record bytes (syncEncodeString_ / syncDecodeString_ in sync-gt2-vast-support.layer.js): bytes below 32, above 126, and the characters % " \} are written as % plus two lower-case he… |
| `package-info.java` | Notes on what this folder (package) holds. |

## `main/…/legacy/control`

The old control block (return codes, row counts) and the old message texts.

| File | What it contains / is for |
|---|---|
| `MessageResolver.java` | Turns a MARIS message code plus inserts into the text the old screens show (XXM0IT1 table, ~1..~3 markers). |
| `XdControl.java` | The common control record every MARIS program receives and returns (MRSCommonCode.XDCONTROL). |
| `package-info.java` | Notes on what this folder (package) holds. |

## `main/…/legacy/layout`

Knows every old program and the exact layout of its records (from the catalog).

| File | What it contains / is for |
|---|---|
| `FieldLayout.java` | One field of a fixed-layout record, as generated from the EGL source. |
| `FieldType.java` | EGL primitive types used by MARIS records, plus GROUP for an untyped substructure. |
| `LegacyCatalog.java` | The generated description of the legacy backend: services, record layouts and message texts. |
| `MessageDefinition.java` | One entry of the XXM0IT1 message table: type I/W/E and text with ~1..~3 insert markers. |
| `RecordLayout.java` | Fixed byte layout of one EGL basicRecord. |
| `ServiceDefinition.java` | One REST service of MARIS_RUI_Services_Web and the JSON-RPC method it exposes. |
| `package-info.java` | Notes on what this folder (package) holds. |

## `main/…/security`

Sign-on checks: who is logged in and what they may do.

| File | What it contains / is for |
|---|---|
| `MarisUser.java` | The signed-on MARIS user group, kept in the HTTP session. |
| `ProblemWriter.java` | Writes RFC 9457 problem details from security filters, where @RestControllerAdvice does not apply. |
| `SecurityConfig.java` | Session-based security for the browser UI. Sign-on goes through MRS02A (see AuthController); every other API call needs a signed-on session. |
| `SpaCsrfTokenRequestHandler.java` | CSRF for a single-page app: the token is in the XSRF-TOKEN cookie and the UI echoes it in the X-XSRF-TOKEN header (the pattern from the Spring Security reference for SPAs). |
| `package-info.java` | Notes on what this folder (package) holds. |

## `src/main/resources`

Settings for each place the middleware runs.

| File | What it contains / is for |
|---|---|
| `application-local.yml` | Settings for a developer's computer (local old backend on port 8080). |
| `application-prod.yml` | Settings for the real server (addresses come from the environment). |
| `application.yml` | Main settings: old backend address, timeouts, session length, the list of yards. |

## `src/main/resources/egl-screens`

A copy of the 215 original screens for the screen engine (generated by tools/egl-catalog-generator).

| File | What it contains / is for |
|---|---|
| `REPORT.md` | Report of how the screen copy was generated. |
| `records.json` | The records the old screens use, field by field. |
| `screens.json` | Every old screen: its widgets, buttons and wiring. |
| `tables.json` | The old screens' fixed tables (lookup lists). |

## `src/main/resources/egl-screens/functions`

The old screens' logic (statement groups), one file per old EGL module, copied read-only.

| File | What it contains / is for |
|---|---|
| `MRSCommonCode.CommonFunctions.egl` | The old screens' logic for EGL module MRSCommonCode (read-only copy). |
| `MRSConfigurTrackQuery.CommonFunctions.egl` | The old screens' logic for EGL module MRSConfigurTrackQuery (read-only copy). |
| `MRSConfigurTrackQuery.RUIFunctions.egl` | The old screens' logic for EGL module MRSConfigurTrackQuery (read-only copy). |
| `MRSConfigureTracking.RUIFunctions.egl` | The old screens' logic for EGL module MRSConfigureTracking (read-only copy). |
| `MRSMainMenu.RUIFunctions.egl` | The old screens' logic for EGL module MRSMainMenu (read-only copy). |
| `MRSSecondaryRepair.RUIFunctions.egl` | The old screens' logic for EGL module MRSSecondaryRepair (read-only copy). |
| `MRSTableMaintenanceApp2.RUIFunctions.egl` | The old screens' logic for EGL module MRSTableMaintenanceApp2 (read-only copy). |
| `MRSTableMaintenanceApp3.RUIFunctions.egl` | The old screens' logic for EGL module MRSTableMaintenanceApp3 (read-only copy). |
| `MRSVehicleCarBright.RUIFunctions.egl` | The old screens' logic for EGL module MRSVehicleCarBright (read-only copy). |
| `MRSVehicleCarWash.RUIFunctions.egl` | The old screens' logic for EGL module MRSVehicleCarWash (read-only copy). |
| `MRSVehicleConsist.RUIFunctions.egl` | The old screens' logic for EGL module MRSVehicleConsist (read-only copy). |
| `MRSVehicleIcsReports.RUIFunctions.egl` | The old screens' logic for EGL module MRSVehicleIcsReports (read-only copy). |
| `MRSVehicleIncdEvent.RUIFunctions.egl` | The old screens' logic for EGL module MRSVehicleIncdEvent (read-only copy). |
| `MRSVehicleIncident.RUIFunctions.egl` | The old screens' logic for EGL module MRSVehicleIncident (read-only copy). |
| `MRSVehicleMaintenance.RUIFunctions.egl` | The old screens' logic for EGL module MRSVehicleMaintenance (read-only copy). |
| `MRSVehicleMenu.RUIFunctions.egl` | The old screens' logic for EGL module MRSVehicleMenu (read-only copy). |
| `MRSVehiclePrevMaint.RUIFunctions.egl` | The old screens' logic for EGL module MRSVehiclePrevMaint (read-only copy). |
| `MRSVehicleQueries.RUIFunctions.egl` | The old screens' logic for EGL module MRSVehicleQueries (read-only copy). |
| `MRSVehicleRepair.RUIFunctions.egl` | The old screens' logic for EGL module MRSVehicleRepair (read-only copy). |
| `MRSWaysideMaintenance.RUIFunctions.egl` | The old screens' logic for EGL module MRSWaysideMaintenance (read-only copy). |
| `MRSWaysideQueries.RUIFunctions.egl` | The old screens' logic for EGL module MRSWaysideQueries (read-only copy). |
| `MRSYardTracking.RUIFunctions.egl` | The old screens' logic for EGL module MRSYardTracking (read-only copy). |
| `MRSYardTrackingReport.RUIFunctions.egl` | The old screens' logic for EGL module MRSYardTrackingReport (read-only copy). |
| `MrsYardTrackingQueries.RUIFunctions.egl` | The old screens' logic for EGL module MrsYardTrackingQueries (read-only copy). |

## `src/main/resources/legacy-catalog`

Directory of every old program and the byte layout of its records (generated by tools/egl-catalog-generator).

| File | What it contains / is for |
|---|---|
| `README.md` | How the program catalog is made and used. |
| `REPORT.md` | Report of how the catalog was generated. |
| `messages.json` | The old MARIS message texts, by message code. |
| `records.json` | The byte layout of every record the old programs send and receive. |
| `services.json` | Every old program: which backend service runs it and its parameters. |

## `test/…/api`

| File | What it contains / is for |
|---|---|
| `MiddlewareApiTest.java` | **API test.** The running middleware over real HTTP (session cookie + CSRF like a browser), against a fake EGL backend. |

## `test/…/api/carbright`

Tests for: Car Bright (car cleaning).

| File | What it contains / is for |
|---|---|
| `CarBrightApiTest.java` | **API test.** Car thorough cleaning report (old screens VHCBR1I list, VHCBR2I printer selection). |
| `CarBrightParityTest.java` | **Parity test.** Car thorough cleaning against the old VHCBR1I / VHCBR2I run by the engine. |
| `CarBrightThoroughCleanApiTest.java` | **API test.** Adding car thorough cleanings (old VHCBP1I) over HTTP: the opening values, the checks with the old messages, what VHCBP1A gets. |
| `CarBrightThoroughCleanParityTest.java` | **Parity test.** Adding car thorough cleanings (old VHCBP1I) against the old screen run by the engine: the messages and what VHCBP1A gets. |

## `test/…/api/carwash`

Tests for: Car Wash.

| File | What it contains / is for |
|---|---|
| `CarWashApiTest.java` | **API test.** Car wash reports (old screens VHCWR1I washes by date range, VHCWR2I wash over due). |
| `CarWashCarsWashParityTest.java` | **Parity test.** Wash of single cars (old VHCWA3I) against the old screen run by the engine. |
| `CarWashConsistWashParityTest.java` | **Parity test.** Consist wash (old VHCWA2I) against the old screen run by the engine: same backend, same records sent, same messages. |
| `CarWashParityTest.java` | **Parity test.** Car wash reports against the old VHCWR1I / VHCWR2I run by the engine. |
| `CarWashUpdateApiTest.java` | **API test.** Car wash updates: a consist (old VHCWA2I) and single cars (old VHCWA3I), against a fake backend. |

## `test/…/api/configqueries`

Tests for: Configuration tracking queries.

| File | What it contains / is for |
|---|---|
| `ConfigQueriesAxleParityTest.java` | **Parity test.** Axle / gear box maintenance (VHCF06I): the clean API against the old screen run by the engine, same scripted backend. |
| `ConfigQueriesComponentAddParityTest.java` | **Parity test.** Add a component serial (VHCF21I): the clean API against the old screen run by the engine, same scripted backend. |
| `ConfigQueriesComponentsApiTest.java` | **API test.** Config component inquiry (old screen VHCF16I): the clean API. Rules from MRSConfigurTrackQuery/RUIFunctions.egl VHCF16IS-INITIAL (lists: VHCF16B, VHCF16C, VHCF16D), VHCF16I-GET-DATA (VHCF16A), CommonFunctions VHCF14IS-STK-DASH. |
| `ConfigQueriesComponentsParityTest.java` | **Parity test.** Config component inquiry: the clean API against the old VHCF16I run by the engine (its lists, and a search). |
| `ConfigQueriesTruckParityTest.java` | **Parity test.** Truck inquiry (VHCF37I) and truck build (VHCF35I): the clean API against the old screens run by the engine, same scripted backend. |
| `ConfigQueriesUpdatesApiTest.java` | **API test.** Configuration tracking query screens that write, through HTTP with a fake backend: VHCF21I add a serial to stock. |

## `test/…/api/configtracking`

Tests for: Configuration tracking (car components).

| File | What it contains / is for |
|---|---|
| `ConfigTrackingApiTest.java` | **API test.** Configuration tracking through HTTP with a fake backend: VHCF01I car configuration, VFCF05I its report printers. |
| `ConfigTrackingParityTest.java` | **Parity test.** Car configuration (VHCF01I) and its report printer window (VFCF05I): the clean API against the old screens run by the engine, same scripted backend. |

## `test/…/api/consist`

Tests for: Consists (making, splitting, clearing trains).

| File | What it contains / is for |
|---|---|
| `ConsistCarLocationParityTest.java` | **Parity test.** Move a car to another location: the clean API against the old VHCY01I run by the engine, same backend, same steps. |
| `ConsistLayUpParityTest.java` | **Parity test.** Laying up a train: the clean API against the old VHLT01I run by the engine, both against the same scripted backend. |
| `ConsistMaintenanceApiTest.java` | **API test.** The consist maintenance API (old VHMT01I, VHCM01I, VHCT01I, VHCC01I, VHTS01I, VHSC01I, VHCY01I) over HTTP. |
| `ConsistMaintenanceParityTest.java` | **Parity test.** The consist maintenance screens (VHMT01I, VHCM01I, VHCT01I, VHCC01I, VHTS01I, VHSC01I): the clean API against the old screen run by the engine, the same steps, the same scripted backend. |
| `ConsistReconfigureParityTest.java` | **Parity test.** Reconfiguring a train: the clean API against the old VHTR01I (and its confirmation window VHTR02I) run by the engine, both against the same scripted backend. |
| `ConsistRulesOld.java` | Parity helpers for the consist screens run by ConsistRuleScreens: the old screen run by the engine with the same steps, its widgets read back, and the records each side sent compared program by program. |
| `ConsistTrainsApiTest.java` | **API test.** Lay-up (old VHLT01I) and reconfigure (old VHTR01I / VHTR02I) over HTTP against the fake backend. |
| `ConsistWritersParityTest.java` | **Parity test.** The consist maintenance writers, each reached on a success path and stopped on a refusal path, old screen (engine) against the clean API with the same scripted backend: make train VHMT012 (new consist) / VHMT013 (existing), combin… |

## `test/…/api/ics`

Tests for: ICS reports.

| File | What it contains / is for |
|---|---|
| `IcsApiTest.java` | **API test.** ICS reports (old screens VHIC30I criteria, VHIC31I report): the clean API. Rules come from MRSVehicleIcsReports/RUIFunctions.egl: VHIC30IS-BEGIN, -SELECT, -RPT-TYPE, -SUBMIT, VHIC31IS-GET-DATA. |
| `IcsMenuParityTest.java` | **Parity test.** VHIC32I is the ICS reports menu: no program, one button that opens the ICS report criteria VHIC30I. The new UI routes it straight to the ICS report page; this pins down that the old button does nothing else. |
| `IcsParityTest.java` | **Parity test.** The ICS clean API against the old VHIC30I / VHIC31I screens run by the engine: same backend, same requests, same rows. |

## `test/…/api/incidentevents`

Tests for: Incident events (vehicle desk work sheet).

| File | What it contains / is for |
|---|---|
| `IncidentEventsApiTest.java` | **API test.** The event and incident log over HTTP. |
| `IncidentEventsParityTest.java` | **Parity test.** The incident log, its print and the consist look-up against the old VHIE01I / VHIE02I / VHIE06I. |
| `IncidentEventsSymptomHistoryParityTest.java` | **Parity test.** The symptom history (old VHIE07I, opened by VHIE03I's Search) against the old screens run by the engine. |
| `IncidentEventsWorksheetApiTest.java` | **API test.** The vehicle desk work sheet (old VHIE03I / VHIE04I) and the symptom history (VHIE07I) over HTTP. |
| `IncidentEventsWorksheetParityTest.java` | **Parity test.** The vehicle desk work sheet (old VHIE03I) and its event detail (VHIE04I) against the old screens run by the engine. |

## `test/…/api/incidents`

Tests for: Incidents.

| File | What it contains / is for |
|---|---|
| `IncidentsCarApiTest.java` | **API test.** Revenue incidents (VHINC06I) and event / shop / miscellaneous incidents (VHINC03I) of a car, over HTTP. |
| `IncidentsCarParityTest.java` | **Parity test.** Event / shop / miscellaneous incidents of a car (VHINC03I) against the old screen run by the engine: opened with the incident type and terminal id its menus pass, then Clear (which runs its set-up for that type). |
| `IncidentsNeverGoApiTest.java` | **API test.** Vehicle tracking change incident "never go" (VHCI03I) over HTTP. |
| `IncidentsNeverGoParityTest.java` | **Parity test.** Vehicle tracking change incident "never go" (VHCI03I) against the old screen run by the engine. |
| `IncidentsRevenueParityTest.java` | **Parity test.** Revenue incidents of a car (VHINC06I) against the old screen run by the engine (menu VHMOTDI), same scripted backend. |
| `IncidentsTrackingChangeApiTest.java` | **API test.** Vehicle tracking change incident (VHCI02I) over HTTP: options, List Incds and Change. |
| `IncidentsTrackingChangeParityTest.java` | **Parity test.** Vehicle tracking change incident (VHCI02I) against the old screen run by the engine: the same choices (action, status, car), List Incds, the same incidents marked in the list, then Change. |
| `IncidentsTrainApiTest.java` | **API test.** Train incidents (VHINC01I) over HTTP. |
| `IncidentsTrainParityTest.java` | **Parity test.** Train incidents (VHINC01I) against the old screen run by the engine, opened the old way (menu VHMOTDI), both sides on the same scripted backend: the records sent to every program and the messages shown. |
| `IncidentsVehicleApiTest.java` | **API test.** The vehicle incident screens over HTTP: filing (VHINC08I), changing (VHINC09I) and maintaining (VHINC10I). |
| `IncidentsVehicleChangeParityTest.java` | **Parity test.** Changing an incident: VHINC09I (from the VHMVSI menu) and VHINC10I (from VHMMMI) against the old screens run by the engine. |
| `IncidentsVehicleCreateParityTest.java` | **Parity test.** Filing a vehicle incident (old VHINC08I, opened from the VHMVSI menu) against the old screen run by the engine: the same typed values must send the same records to every program, and give the same message line. |

## `test/…/api/prevmaint`

Tests for: Preventive maintenance.

| File | What it contains / is for |
|---|---|
| `PrevMaintApiTest.java` | **API test.** Preventive maintenance reports over HTTP: inputs, the old messages, the computed totals, printing. |
| `PrevMaintParityTest.java` | **Parity test.** The five PM reports and the hard copy against the old VHHPM1I and its child reports, run by the engine. |
| `PrevMaintScheduleApiTest.java` | **API test.** PM scheduling (old VHPMS01I) over HTTP: the lookups, the checks with the old messages, and what the update sends. |
| `PrevMaintScheduleParityTest.java` | **Parity test.** PM scheduling (old VHPMS01I) against the old screen run by the engine: the records sent to VHPMSA3 / VHPMS, and the messages. |

## `test/…/api/repair`

Tests for: Repairs.

| File | What it contains / is for |
|---|---|
| `RepairApiTest.java` | **API test.** Repair over HTTP: what the UI gets and what the middleware sends to MARIS. |
| `RepairParityTest.java` | **Parity test.** Repair (VHRV01I, VHRV02I, VHRV03I, VHRV04I): the old screens, run by the engine, and the clean API against the same scripted backend. |

## `test/…/api/secondaryrepair`

Tests for: Secondary repair (shop jobs).

| File | What it contains / is for |
|---|---|
| `SecondaryRepairApiTest.java` | **API test.** Secondary repair read-only screens over HTTP: the old checks and messages, the lists, the reprint. |
| `SecondaryRepairCommentsParityTest.java` | **Parity test.** Job / repair comments (VHSR02I, opened from the secondary repair menu VHMSRI) against the old screen run by the engine: the records sent to the writing programs VHSR02A and VHSR02B and the messages. |
| `SecondaryRepairJobsApiTest.java` | **API test.** Secondary repair job updates over HTTP (comments VHSR02I): the old checks, what is written, the messages. |
| `SecondaryRepairLaborParityTest.java` | **Parity test.** Labor detail and job close (VHSR03I, opened from the repair detail VHSR09I as the users did) against the old screens run by the engine: what is written (VHSR03D, VHSR03E) and the messages. |
| `SecondaryRepairNewJobsParityTest.java` | **Parity test.** New jobs (VHSR01I, in the door) and new sub jobs (VHSR08I, job split), opened from the menu VHMSRI, against the old screens run by the engine: the records written (VHSR01E, VHSR08C) and the messages of the shared checks. |
| `SecondaryRepairOutTheDoorApiTest.java` | **API test.** A secondary repair sub job logged out the door (old VHSR04I), against a fake backend. |
| `SecondaryRepairOutTheDoorParityTest.java` | **Parity test.** Sub job out the door (old VHSR04I) against the old screen run by the engine. |
| `SecondaryRepairParityTest.java` | **Parity test.** Secondary repair read-only screens against the old VHSR05I / VHSR11I / VHSR15I run by the engine. |
| `SecondaryRepairRepairDetailParityTest.java` | **Parity test.** Repair detail (VHSR09I, opened from the menu VHMSRI) against the old screen run by the engine: what is written (VHSR09D) for typed lines, a kit and "No Repair", and the messages. |

## `test/…/api/tables2`

Tests for: Table maintenance 2 (MRS messages).

| File | What it contains / is for |
|---|---|
| `Tables2ApiTest.java` | **API test.** MRS messages received (old VHCCS04I, 05I, 06I, 07I, 18I) through the HTTP API against a fake backend. |
| `Tables2MessagesParityTest.java` | **Parity test.** MRS messages received (old VHCCS04I and the windows it opens: VHCCS05I detail, VHCCS06I cars, VHCCS07I errors, VHCCS18I hard copy) run by the engine, against the clean API on the same scripted backend: the records each sends to ev… |

## `test/…/api/tables3`

Tests for: Table maintenance 3 (component serials).

| File | What it contains / is for |
|---|---|
| `Tables3SerialsApiTest.java` | **API test.** Component serials (old VHCF49I list, VHCF50I detail, VHCF51I hours, VHCF52I geo data): the clean API over HTTP with a fake backend. |
| `Tables3SerialsParityTest.java` | **Parity test.** Component serials: the clean API against the old VHCF49I (list), VHCF50I (detail, update), VHCF51I (hours) and VHCF52I (geo data) run by the engine, same scripted backend, same inputs. |

## `test/…/api/vehiclemaint`

Tests for: Vehicle maintenance.

| File | What it contains / is for |
|---|---|
| `VehicleMaintApiTest.java` | **API test.** Vehicle maintenance read-only screens over HTTP. |
| `VehicleMaintCarApiTest.java` | **API test.** Vehicle table (VHVM02I, VHVM03I) and incident status history (VHVM06I) over HTTP, signed on as an ordinary group. |
| `VehicleMaintCarParityTest.java` | **Parity test.** Add a car (VHVM02I) and change a car (VHVM03I) against the old screens run by the engine. |
| `VehicleMaintNarrativeApiTest.java` | **API test.** The narrative window (VHNAR01I) over HTTP. |
| `VehicleMaintNarrativeParityTest.java` | **Parity test.** The narrative window VHNAR01I against the old screen run by the engine, opened the old way: menu VHMMMI, incident maintenance VHINC10I, List, Add Narrative. |
| `VehicleMaintParityTest.java` | **Parity test.** The vehicle event report (VHVM12I) and the car event report (VHVM13i) against the old screens run by the engine. |
| `VehicleMaintStatusHistoryParityTest.java` | **Parity test.** An incident's status history (VHVM06I) against the old screen run by the engine. |
| `VehicleMaintTrackingApiTest.java` | **API test.** Vehicle parts status / mod tracking (VHVM11I) over HTTP. |
| `VehicleMaintTrackingParityTest.java` | **Parity test.** Vehicle parts status / mod tracking (VHVM11I) against the old screen run by the engine, on the same scripted backend. |
| `VehicleMaintUpdatesApiTest.java` | **API test.** The vehicle maintenance update screens over HTTP: car hours (VHVM08I), consist status (VHVM10I), consist history (VHVM19I). |
| `VehicleMaintUpdatesParityTest.java` | **Parity test.** The vehicle maintenance update screens (VHVM08I car hours, VHVM10I consist status, VHVM19I consist history) against the old screens run by the engine: the records each side sends to the writing programs, and the messages. |

## `test/…/api/vehiclequeries`

Tests for: Vehicle queries (status reports).

| File | What it contains / is for |
|---|---|
| `VehicleQueriesApiTest.java` | **API test.** Vehicle queries over HTTP: the batch print reports. |
| `VehicleQueriesBatchParityTest.java` | **Parity test.** Every batch print report against its old screen run by the engine: the same scripted backend, the same input, the same record sent to the report program, or the same message. |
| `VehicleQueriesCarHoursParityTest.java` | **Parity test.** Car hours (VHCHR1I) against the old screen run by the engine. |
| `VehicleQueriesCarInquiryParityTest.java` | **Parity test.** Car inquiry (VHSV07I asks for the car, VHSV06I shows it) against the old screens run by the engine. |
| `VehicleQueriesCarStatusParityTest.java` | **Parity test.** Car status history (VHCSH1I) and its print (VHCSH2I) against the old screens run by the engine. |
| `VehicleQueriesConsistLogApiTest.java` | **API test.** Vehicle queries over HTTP: the consist log (VHCL01I, VHCL02I) and the daily vehicle status (VHDVS1I .. VHDVS4I). |
| `VehicleQueriesConsistLogParityTest.java` | **Parity test.** Consist log (VHCL01I criteria, VHCL02I display) against the old screens run by the engine. |
| `VehicleQueriesConsistTrackingApiTest.java` | **API test.** Consist tracking over HTTP (old VHST01I .. VHST05I). |
| `VehicleQueriesConsistTrackingParityTest.java` | **Parity test.** Consist tracking (VHST05I with VHST02I / VHST04I, VHST01I with VHST03I) against the old screens run by the engine. |
| `VehicleQueriesDailyStatusParityTest.java` | **Parity test.** Daily vehicle status (VHDVS1I, its pages VHDVS2I and VHDVS3I, its printer window VHDVS4I) against the old screens. |
| `VehicleQueriesFleetReportParityTest.java` | **Parity test.** Fleet report (VHFR01I) against the old screen run by the engine. |
| `VehicleQueriesHomeYardFleetParityTest.java` | **Parity test.** Home yard fleet summary (VHHF01I) and its print (VHHF02I) against the old screens run by the engine. |
| `VehicleQueriesHomeYardStatusParityTest.java` | **Parity test.** Home yard status (VHYS01I) and its Base / Status report (VHYS02I) against the old screens run by the engine. |
| `VehicleQueriesMiscApiTest.java` | **API test.** Consist orientation (VHCO01I), D and C sheet (VHDC01I), SCRAM (VHSCM1I) and car status change (VHCHG1I) over HTTP. |
| `VehicleQueriesMiscParityTest.java` | **Parity test.** Consist orientation (VHCO01I), D and C sheet reprint (VHDC01I), SCRAM (VHSCM1I) and car status change (VHCHG1I) against the old screens run by the engine, on the same scripted backend. |
| `VehicleQueriesRepeaterCarsParityTest.java` | **Parity test.** Repeater cars (VHRC01I criteria, VHRC02I list) against the old screens run by the engine. |
| `VehicleQueriesVehicleStatusParityTest.java` | **Parity test.** Vehicle status (VHSV01I criteria, VHSV02I report) against the old screens run by the engine. |
| `VehicleQueriesYardStatusParityTest.java` | **Parity test.** Yard status (VHYS06I) and its reports (VHYS07I .. VHYS10I) against the old screens run by the engine. |

## `test/…/api/wayside`

Tests for: Wayside maintenance.

| File | What it contains / is for |
|---|---|
| `WaysideApiTest.java` | **API test.** Wayside: stock number search (old screen WS17I). |
| `WaysideNarrativeApiTest.java` | **API test.** Wayside narratives (old WS13I) over HTTP: latest, Prv / Nxt, and adding the next narrative. |
| `WaysideNarrativeParityTest.java` | **Parity test.** Wayside narratives (old WS13I, opened with an incident, a repair or a PM) against the old screen run by the engine: the records sent to the adding programs (WS13A07 repair, WS13A04 incident, WS13A05 PM), to the latest-narrative pr… |
| `WaysideParityTest.java` | **Parity test.** The stock number search against the old WS17I run by the engine: same backend, same request, same rows. |

## `test/…/api/yardqueries`

Tests for: Yard tracking queries.

| File | What it contains / is for |
|---|---|
| `YardQueriesHistoryApiTest.java` | **API test.** Car location history (old VHYT29I, VHYT29A) and yard vehicle status history (old VHYT33I, VHYT33A): the clean API. Rules from MrsYardTrackingQueries/RUIFunctions.egl VHYT29IS-GET-DATA / -REFORMAT / -CHECK, VHYT33IS-GET-DATA / -REF… |
| `YardQueriesHistoryParityTest.java` | **Parity test.** The history reports: the clean API against the old VHYT29I / VHYT33I run by the engine, reached through VHYT27I (report 3 or 4, the dates and car range typed, Display). |
| `YardQueriesOutOfServiceParityTest.java` | **Parity test.** The reason out of service report: the clean API against the old VHYT32I run by the engine, reached from VHYT27I's Display for report 6 (detail) and 7 (summary, which the window presses Show Summary for itself). |
| `YardQueriesReportsApiTest.java` | **API test.** The reports criteria window (old screen VHYT27I): its options (VHYT27IS-BEGIN: WS70A01, VHYT27B, VHRT04A) and Hard Copy (VHYT27IS-TEST-DATE, VHYT27IS-SUBMIT: VHYT27A / F / C / D / E / G by report). |
| `YardQueriesReportsParityTest.java` | **Parity test.** The reports criteria window: the clean API against the old VHYT27I run by the engine (opening it, and Hard Copy per report). |
| `YardQueriesShopStatusApiTest.java` | **API test.** Shop status report (old screen VHYT25I): the clean API. Rules from MrsYardTrackingQueries/RUIFunctions.egl VHYT25IS-INITIAL / -GET-DATA / -REFORMAT (VHYT25A), VHYT30IS-GET-DATA / -REFORMAT (VHYT30A), VHYT25IS-FINALCT. |
| `YardQueriesShopStatusParityTest.java` | **Parity test.** The shop status report: the clean API against the old VHYT25I run by the engine, reached as users reach it: VHYT27I (opened by the menu for the shop status report, REPORT-INDEX 1), a yard chosen, Display. |
| `YardQueriesYardLocationApiTest.java` | **API test.** The yard location report (old VHYT26I) and the reason out of service report (old VHYT32I) over HTTP, on a fake backend. |
| `YardQueriesYardLocationParityTest.java` | **Parity test.** The yard location status report: the clean API against the old VHYT26I run by the engine, reached as users reach it: VHYT27I for report 2 (the yard location report), a yard chosen, Display. |

## `test/…/api/yardreports`

Tests for: Yard tracking reports and maps.

| File | What it contains / is for |
|---|---|
| `YardReportsApiTest.java` | **API test.** Yard maps (old screens VHIC01 / VHIC02 Berryessa, ...): the clean API. Rules come from MRSYardTrackingReport/RUIFunctions.egl: VHIC01IS-INIT / -LOAD / -S1.. (placement and label), GiveAColor (the car's condition on the update maps… |
| `YardReportsLayoutTest.java` | **Test.** The tracks and spots of each yard map, read from the old screens' LOAD statement groups. |
| `YardReportsMoveApiTest.java` | **API test.** Move a pseudo train to another yard (old screen VHIC03I): the clean API. It writes (program VHIC03A). |
| `YardReportsMoveParityTest.java` | **Parity test.** Moving a pseudo train: the clean API against the old VHIC03I run by the engine, both against the same scripted backend. |
| `YardReportsParityTest.java` | **Parity test.** The yard map clean API against the old map screens run by the engine: same backend, same request, same cars shown. |
| `YardReportsPseudoApiTest.java` | **API test.** Configure pseudo trains (old screen VHYT53I): the clean API. Rules from MRSYardTrackingReport/RUIFunctions.egl VHYT53IS-INIT / -INIT2 / -GET-DATA / -GET-CARS / -MOVE-DATA (reading), -INIT3 / -INIT4 (a track's cars), -CREATE-C / -V… |
| `YardReportsPseudoParityTest.java` | **Parity test.** Configure pseudo trains: the clean API against the old VHYT53I run by the engine, both against the same scripted backend. |

## `test/…/api/yardtracking`

Tests for: Yard tracking (track windows, car moves, maps).

| File | What it contains / is for |
|---|---|
| `YardTrackingConsistVerifyParityTest.java` | **Parity test.** Verify / reset a pseudo train (old VHYT12I) against the old screen run by the engine: same backend, same train number typed, same answers to the prompts; both must show the same cars, message and prompts, and send the same records… |
| `YardTrackingHaywardApiTest.java` | **API test.** The Hayward yard update map (old VHYT05I) over HTTP against the fake backend. |
| `YardTrackingHaywardMapParityTest.java` | **Parity test.** The Hayward yard map's clean API against the old map screen (Vhyt07i) run by the engine: same backend, same criteria, the same car label and colours on every spot, the same track each button opens. |
| `YardTrackingHaywardParityTest.java` | **Parity test.** The Hayward yard update map (old VHYT05I): the clean API against the old screen run by the engine, same scripted backend. |
| `YardTrackingMapsApiTest.java` | **API test.** Yard tracking maps (old screens VHYT40I / VHYT41I Dublin-Pleasanton, VHYT50I / VHYT51I Pittsburg-Bay Point, VHYT04I Hayward shop): the clean API. Rules from MRSYardTracking/RUIFunctions.egl: the maps' INIT / LOAD / per-track funct… |
| `YardTrackingMapsParityTest.java` | **Parity test.** The yard tracking maps' clean API against the old map screens run by the engine (VHYT40I / 41I, VHYT50I / 51I, VHYT04I): same backend, same request, same cars shown. |
| `YardTrackingMiscApiTest.java` | **API test.** Over HTTP, on a fake backend: the Concord / Richmond shop maps (old VHYT60I, VHYT96I), force clear (VHYT54I), pseudo correction (VHYT52I), shop activity (VHYT31I) and its prints (VHYT23I, VHYT22I), make / break overrides (VHYT34I)… |
| `YardTrackingMiscParityTest.java` | **Parity test.** Old VHYT54I (force clear), VHYT52I (pseudo correction), VHYT31I (shop activity), VHYT23I and VHYT22I (prints) run by the engine against the clean API, on the same scripted backend: the records every program gets (writers included)… |
| `YardTrackingMoveApiTest.java` | **API test.** The car move windows' endpoints (old VHYT11I, VHYT13I, VHYT24I) over HTTP, against a fake backend. |
| `YardTrackingMoveBackend.java` | A scripted backend for the car move window (old VHYT11I), the orientation window (VHYT13I) and the yard print (VHYT24I). |
| `YardTrackingMoveParityTest.java` | **Parity test.** The car move window (old VHYT11I), the orientation window it opens (VHYT13I) and the yard car list hard copy (VHYT24I), against the old screens run by the engine with the same scripted backend. |
| `YardTrackingOverridesParityTest.java` | **Parity test.** Old VHYT34I (make / break overrides) run by the engine against the clean API on the same scripted backend: the window as it opens (programs called, records sent, time lists, trains, statuses), Make/Break Overrides (VHYT34F) and Si… |
| `YardTrackingPseudoApiTest.java` | **API test.** Pseudo trains (old VHYT09I + VHYT01I, Vhyt07i, VHYT12I): the clean API. Rules from MRSYardTracking/RUIFunctions.egl: VHYT09IS-INIT / -GET-DATA / -MOVE-DATA / -COLOR, VHYT01IS-SUBMIT, VHYT07IS-INIT / -LOAD / -COLOR, VHYT12IS-*. |
| `YardTrackingPseudoTrainParityTest.java` | **Parity test.** The pseudo status train (old VHYT09I) and its printer window (VHYT01I) against the old screens run by the engine: same backend, same yard chosen, same consists, cars, colours and message on every page, same records sent. |
| `YardTrackingShopAdminApiTest.java` | **API test.** The shop administration maps (VHYT10I, VHYT95I) and the shop car move (VHYT03I / VHYT42I) over HTTP against the fake backend. |
| `YardTrackingShopAdminParityTest.java` | **Parity test.** The shop administration maps (old VHYT10I Hayward, VHYT95I Richmond) and the shop car move they open (VHYT03I with its reason check VHYT42I): the clean API against the old screens run by the engine, same scripted backend. |
| `YardTrackingShopMapsParityTest.java` | **Parity test.** The Concord (VHYT60I) and Richmond (VHYT96I) shop maps' clean API against the old screens run by the engine: same backend, same criteria, same cars shown (label and colour on each spot), the same Print report and yard. |
| `YardTrackingTrackApiTest.java` | **API test.** The track windows' endpoints (old VHYT08I, VHYT02I, VHYT06I, VHYT14I) over HTTP, against a fake backend. |
| `YardTrackingTrackBackend.java` | A scripted backend for the track window (old VHYT08I) and the windows it opens (VHYT02I, VHYT06I, VHYT14I). |
| `YardTrackingTrackFixOrderParityTest.java` | **Parity test.** Fix the order of cars (old VHYT14I), opened by Fix Order on the track window, against the old screens run by the engine. |
| `YardTrackingTrackParityTest.java` | **Parity test.** The track window (old VHYT08I) against the old screen run by the engine: opened from the system-wide window (VHSW01I) on a track, as in the old application, then positions clicked and a button pressed. |
| `YardTrackingTrackReasonParityTest.java` | **Parity test.** A car's move reason (old VHYT06I), opened by Change Reason on the track window, against the old screens run by the engine. |
| `YardTrackingTrackReportParityTest.java` | **Parity test.** The report printer window (old VHYT02I), opened by Print on the track window, against the old screens run by the engine. |

## `test/…/domain/auth`

| File | What it contains / is for |
|---|---|
| `UiRolesTest.java` | **Test.** Real MRS_USER_GROUP rows from the local database (USER_TYPE, MENU_GUI_NAME). |

## `test/…/engine`

Checks of the screen engine.

| File | What it contains / is for |
|---|---|
| `EngineFlowTest.java` | **Test.** The old ICS report screens run by the engine: criteria screen -> Display -> report window with the backend's rows. |
| `OpenEveryScreenTest.java` | **Test.** Every old screen opens: its connections wire, its open logic runs (against a backend that answers "no rows"). |
| `ParseAllFunctionsTest.java` | **Test.** Every statement group of every old screen parses. |

## `test/…/legacy/client`

| File | What it contains / is for |
|---|---|
| `LegacyServiceClientTest.java` | **Test.** |

## `test/…/legacy/codec`

| File | What it contains / is for |
|---|---|
| `Gt2GoldenVectorsTest.java` | **Test.** Golden vectors produced by running the browser's own gt2 functions in Node (tools/golden-vectors/extract-gt2-vectors.mjs). |
| `RecordCodecTest.java` | **Test.** |
| `WireEncodingGuardTest.java` | **Test.** |

## `test/…/legacy/layout`

| File | What it contains / is for |
|---|---|
| `LegacyCatalogTest.java` | **Test.** |

## `test/…/live`

Live checks against the real local backend: read-only, never run by the pipeline.

| File | What it contains / is for |
|---|---|
| `CarBrightLiveTest.java` | **Live test.** Car bright, read-only, against the real backend: the cleaning list equals the old VHCBR1I's. |
| `CarWashLiveTest.java` | **Live test.** Car wash, read-only, against the real backend: both reports equal the old screens'. |
| `CarWashUpdatesLiveTest.java` | **Live test.** Car wash updates against the real backend, read-only parts only: the revenue date (VHIE01B) and a consist's cars (VHCWA5, VHCWA3). |
| `ConfigQueriesLiveTest.java` | **Live test.** Configuration tracking queries module, read-only, against the real backend. |
| `ConfigQueriesUpdatesLiveTest.java` | **Live test.** Configuration tracking query screens that write (VHCF21I, VHCF37I / VHCF35I, VHCF06I), against the real backend, read paths only: their lists, a truck retrieved, an axle listed. |
| `ConfigTrackingLiveTest.java` | **Live test.** Configuration tracking (VHCF01I car configuration, VFCF05I its printers), against the real backend, read paths only: the printers and a real car listed (VHCF01G, VH01A02, VHCF01A, VHCF01B, VHCF01C). |
| `ConsistLiveTest.java` | **Live test.** Consist maintenance, read-only, against the real backend: only the lookups (a car's location VHCY1A1/VHCY1A4, a consist's cars for make train VHMT016/VHMT015, change VHXREVC/VHCC011, split VHMT016/VHXCONB/VHTS1A9). |
| `ConsistTrainsLiveTest.java` | **Live test.** Lay-up (VHLT01I) and reconfigure (VHTR01I) against the real backend, read-only: the openings, the tracks, the train check and the reconfigure window's train check (VHLT010, VHLT020, VHXREVC, VHTR012, VHLT011, VHLT009, VHLT021, VHL… |
| `IcsLiveTest.java` | **Live test.** ICS module, read-only, against the real backend. |
| `IncidentEventsLiveTest.java` | **Live test.** Incident events, read-only, against the real backend: the log and the consist look-up equal the old screens'. |
| `IncidentEventsWorksheetLiveTest.java` | **Live test.** The vehicle desk work sheet (VHIE03I) and the symptom history (VHIE07I), read-only, against the real backend: the clean API equals the old screens run by the engine. |
| `IncidentsLiveTest.java` | **Live test.** Incident entry (VHINC01I, VHINC03I, VHINC06I) against the real backend: the look-ups only (revenue date, today, discovered durations). |
| `IncidentsTrackingChangeListLiveTest.java` | **Live test.** Vehicle tracking change incident (VHCI02I) against the real backend, read-only: its choices and the car-status and move lists (VHINC6A, VHCI01B, VHCI01D, VHCI01A only). |
| `IncidentsTrackingChangeLiveTest.java` | **Live test.** Vehicle tracking change incident (VHCI03I) against the real backend, read-only: its choices. |
| `IncidentsVehicleLiveTest.java` | **Live test.** The vehicle incident screens, read-only, against the real backend: what VHINC08I, VHINC09I and VHINC10I show when they open and after List equals what the old screens show. |
| `LiveBackendTest.java` | **Test.** End-to-end against the REAL local EGL backend (Tomcat :8080 + Oracle), read-only programs only. |
| `PrevMaintLiveTest.java` | **Live test.** Preventive maintenance, read-only, against the real backend: every report lists the same cars as the old screens. |
| `RepairLiveTest.java` | **Live test.** Repair, read-only, against the real backend: the codes, an incident's repairs (VHRV04I lists open and closed incidents alike), one repair and its components equal what the old screens show. |
| `SecondaryRepairLiveTest.java` | **Live test.** Secondary repair, read-only, against the real backend: the status lists and a stock inquiry equal the old screens'. |
| `SecondaryRepairOutTheDoorLiveTest.java` | **Live test.** Sub job out the door (old VHSR04I) against the real backend, read-only parts only: the drop-downs (VHSRWT, VHSR04A) and the sub job lookup (VHSR02E). |
| `Tables2LiveTest.java` | **Live test.** Table maintenance 2 (MRS messages received), read-only, against the real backend. |
| `Tables3LiveTest.java` | **Live test.** Table maintenance 3 (component serials), read-only, against the real backend: the stock list, a listing of every serial, then one listed serial's detail form, hours and geo data. |
| `VehicleMaintCarLiveTest.java` | **Live test.** Vehicle table (VHVM02I/VHVM03I) and incident status history (VHVM06I), read-only, against the real backend. |
| `VehicleMaintLiveTest.java` | **Live test.** Vehicle maintenance, read-only, against the real backend. |
| `VehicleMaintNarrativeLiveTest.java` | **Live test.** The narrative window (VHNAR01I) against the real backend: reading only (VHXNR1A). |
| `VehicleMaintTrackingLiveTest.java` | **Live test.** Vehicle parts status / mod tracking (VHVM11I) against the real backend, read-only: the choices, a search and a selected event. |
| `VehicleMaintUpdatesLiveTest.java` | **Live test.** The vehicle maintenance update screens' READ side against the real backend: a car's hours (VHVM1A5), the consist list (VHVM10A), the revenue date (VHYT34A) and the consist history (VHVM19A) equal the old screens'. The writing prog… |
| `VehicleQueriesConsistLogLiveTest.java` | **Live test.** Consist log (VHCL01I/VHCL02I) and daily vehicle status (VHDVS1I .. VHDVS4I) against the real backend: only what reads. |
| `VehicleQueriesConsistTrackingLiveTest.java` | **Live test.** Consist tracking, read-only, against the real backend: the clean API's first page of consists equals what the old VHST05I / VHST02I / VHST04I and VHST01I / VHST03I show. |
| `VehicleQueriesLiveTest.java` | **Live test.** Vehicle queries, read-only, against the real backend: every batch report's start values equal what its old screen shows when it opens. |
| `VehicleQueriesMiscLiveTest.java` | **Live test.** Consist orientation (VHCO01I), D and C sheet (VHDC01I), SCRAM (VHSCM1I) and car status change (VHCHG1I) against the real backend, read-only: start values, printers, the SCRAM table and a car's status. |
| `WaysideLiveTest.java` | **Live test.** Wayside, read-only, against the real backend: the stock number search equals the old WS17I's. |
| `YardQueriesLiveTest.java` | **Live test.** Yard tracking queries module, read-only, against the real backend. |
| `YardQueriesReportsLiveTest.java` | **Live test.** The yard location (old VHYT26I) and reason out of service (old VHYT32I) reports on the real backend, read-only. |
| `YardReportsLiveTest.java` | **Live test.** Yard reports module, read-only, against the real backend: every car the old inquiry map (run by the engine) shows is in the clean API's answer. |
| `YardTrackingHaywardLiveTest.java` | **Live test.** The Hayward yard update map (VHYT05I) on real data, read-only (VHYT07A, VH01A02). |
| `YardTrackingMapsLiveTest.java` | **Live test.** Yard tracking maps, read-only, against the real backend (VHYT40A, VHYT50A, VHYT04A, VH01A02 only read): every car the old map (run by the engine) shows is in the clean API's answer. |
| `YardTrackingMiscLiveTest.java` | **Live test.** Read-only, against the real backend: the Concord and Richmond shop maps (VHYT60A, VHYT95A) against the old screens run by the engine, the shop activity yards (VHYT31A, VHYT31H) and the in-service trains (VHYT52A). |
| `YardTrackingMoveLiveTest.java` | **Live test.** The car move windows (old VHYT11I, VHYT13I, VHYT24I), read-only, against the real backend. |
| `YardTrackingPseudoLiveTest.java` | **Live test.** Pseudo trains, read-only, against the real backend: the yards and pseudo trains (VHYT09A, VHYT09B, VHYT09C), the printers (WS70A01), the Hayward yard map (VHYT07A) and the verify window's opening (VHYT12A, VHYT12C). |
| `YardTrackingShopAdminLiveTest.java` | **Live test.** The shop administration maps (VHYT10I, VHYT95I) and the shop car move (VHYT03I) on real data, read-only: the maps (VHYT08C, VHYT04A, VHYT95A), a selection (reads only) and the move window opening (VHYT03A/B/D/E/F). |
| `YardTrackingTrackLiveTest.java` | **Live test.** The track windows (old VHYT08I, VHYT06I, VHYT14I, VHYT02I), read-only, against the real backend. |

## `test/…/support`

Shared helpers for writing tests (pretend backend, side-by-side comparer, live sign-on).

| File | What it contains / is for |
|---|---|
| `ApiTestBase.java` | Base for the clean-API tests of every module: the real middleware over HTTP (session cookie + CSRF, like the UI), against one fake EGL backend shared by all test classes (so Spring starts once). |
| `FakeLegacyBackend.java` | A stand-in for MARIS_RUI_Services_Web that speaks the same JSON-RPC protocol, for tests that must not depend on the real backend. |
| `LiveTestBase.java` | Base for the read-only tests against the REAL local backend (Tomcat :8080, Oracle). |
| `Parity.java` | Parity between a clean API and the old screen it replaces: both run against the SAME scripted backend, and the test compares what each sent to MARIS (and what each shows). |
| `TestCatalog.java` | The real generated catalog, loaded once for unit tests. |

## `src/test/resources/clean-apis`

One list per area: which old screens are rebuilt and which API and tests belong to each.

| File | What it contains / is for |
|---|---|
| `carbright.json` | Rebuilt screens of carbright: each screen with its API, API test, parity test and UI test. |
| `carwash.json` | Rebuilt screens of carwash: each screen with its API, API test, parity test and UI test. |
| `configqueries.json` | Rebuilt screens of configqueries: each screen with its API, API test, parity test and UI test. |
| `configtracking.json` | Rebuilt screens of configtracking: each screen with its API, API test, parity test and UI test. |
| `consist-trains.json` | Rebuilt screens of consist-trains: each screen with its API, API test, parity test and UI test. |
| `consist.json` | Rebuilt screens of consist: each screen with its API, API test, parity test and UI test. |
| `ics.json` | Rebuilt screens of ics: each screen with its API, API test, parity test and UI test. |
| `incidentevents.json` | Rebuilt screens of incidentevents: each screen with its API, API test, parity test and UI test. |
| `incidents-vehicle.json` | Rebuilt screens of incidents-vehicle: each screen with its API, API test, parity test and UI test. |
| `incidents.json` | Rebuilt screens of incidents: each screen with its API, API test, parity test and UI test. |
| `prevmaint.json` | Rebuilt screens of prevmaint: each screen with its API, API test, parity test and UI test. |
| `repair.json` | Rebuilt screens of repair: each screen with its API, API test, parity test and UI test. |
| `secondaryrepair.json` | Rebuilt screens of secondaryrepair: each screen with its API, API test, parity test and UI test. |
| `tables2.json` | Rebuilt screens of tables2: each screen with its API, API test, parity test and UI test. |
| `tables3.json` | Rebuilt screens of tables3: each screen with its API, API test, parity test and UI test. |
| `vehiclemaint.json` | Rebuilt screens of vehiclemaint: each screen with its API, API test, parity test and UI test. |
| `vehiclequeries-consistlog.json` | Rebuilt screens of vehiclequeries-consistlog: each screen with its API, API test, parity test and UI test. |
| `vehiclequeries.json` | Rebuilt screens of vehiclequeries: each screen with its API, API test, parity test and UI test. |
| `wayside.json` | Rebuilt screens of wayside: each screen with its API, API test, parity test and UI test. |
| `yardqueries-overrides.json` | Rebuilt screens of yardqueries-overrides: each screen with its API, API test, parity test and UI test. |
| `yardqueries.json` | Rebuilt screens of yardqueries: each screen with its API, API test, parity test and UI test. |
| `yardreports.json` | Rebuilt screens of yardreports: each screen with its API, API test, parity test and UI test. |
| `yardtracking-hayward.json` | Rebuilt screens of yardtracking-hayward: each screen with its API, API test, parity test and UI test. |
| `yardtracking-maps.json` | Rebuilt screens of yardtracking-maps: each screen with its API, API test, parity test and UI test. |
| `yardtracking-misc.json` | Rebuilt screens of yardtracking-misc: each screen with its API, API test, parity test and UI test. |
| `yardtracking-moves.json` | Rebuilt screens of yardtracking-moves: each screen with its API, API test, parity test and UI test. |
| `yardtracking-pseudo.json` | Rebuilt screens of yardtracking-pseudo: each screen with its API, API test, parity test and UI test. |
| `yardtracking-shopadmin.json` | Rebuilt screens of yardtracking-shopadmin: each screen with its API, API test, parity test and UI test. |
| `yardtracking-track.json` | Rebuilt screens of yardtracking-track: each screen with its API, API test, parity test and UI test. |

## `src/test/resources/golden`

Known-correct packing results captured from the old system.

| File | What it contains / is for |
|---|---|
| `gt2-field-vectors.json` | Inputs and the exact packed bytes the old system produced, to check our packing. |

## `tools/egl-catalog-generator`

Developer tool: reads the original EGL source and generates the catalog and screen copy above. Not part of the running app.

| File | What it contains / is for |
|---|---|
| `README.md` | How to run the generator. |
| `cp.txt` | Leftover list of local library paths from one computer; not used (safe to delete). |
| `pom.xml` | Build file of the generator. |

## `tools/egl-catalog-generator/src/main/java/com/bart/maris/tools`

| File | What it contains / is for |
|---|---|
| `EglCatalogGenerator.java` | Reads the MARIS EGL source (read-only) and writes the middleware's legacy catalog: services.json (service -> method -> ordered record parameters) and records.json (fixed byte layouts). |
| `EglText.java` | Small text helpers for EGL source: comment removal and statement splitting. |
| `EglValue.java` | Parses the small literal language of EGL part declarations and connection calls into plain JSON values: strings stay strings, numbers become Long/Double, booleans stay booleans, identifiers become {"id": "a.b"}, arrays become list… |
| `Field.java` | One field of a fixed-layout EGL record. |
| `RecordDef.java` | A parsed EGL basicRecord with a fixed byte layout. |
| `RecordParser.java` | Parses the basicRecord definitions of one EGL source file. |
| `ScreenBundleGenerator.java` | Reads the old screens' EGL source (read-only) and writes the bundle the middleware's screen engine runs: records.json - every basicRecord (working storage, triggers, pass values, program records) with its byte layout screens.json … |
| `ServiceDef.java` | One REST service of MARIS_RUI_Services_Web: service name, JSON-RPC method and its ordered parameters. |
| `ServiceParser.java` | Parses a MARIS_RUI_Services *Service.egl wrapper. |

## `tools/egl-catalog-generator/src/test/java/com/bart/maris/tools`

| File | What it contains / is for |
|---|---|
| `RecordParserTest.java` | **Test.** |

## `tools/golden-vectors`

Developer script that captured the golden packing results.

| File | What it contains / is for |
|---|---|
| `extract-gt2-vectors.mjs` | Runs the old web page's own packing code on samples and saves the results as golden data. |
