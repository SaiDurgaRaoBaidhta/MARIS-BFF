# Old EGL backend APIs: are they all covered by the new middleware?

Checked on 2026-11-18 from the source we were given (`MarisProd-1`, read-only) and the current middleware code.

## The short answer

| | Count |
|---|---:|
| APIs in the old EGL backend (REST service methods in `MARIS_RUI_Services`) | **640** |
| ↳ each runs one server program; distinct programs | 638 |
| ↳ service methods that run no program (VHDC01I D & C sheet print) | 2 |
| Old programs called directly by the new middleware APIs | **427** |
| Old programs called through the engine (old screen logic run inside a rebuilt screen's API) | **188** |
| Old programs reached only by an old screen not rebuilt yet (runs live through the engine) | **1** |
| **Old programs the new system does not call at all** | **22** |

So **616 of 638** old programs (96%) are still used by the new system, and **22** are not. Every one of the 638 programs was used by at least one old screen, so none of them is dead code in the old system.

## Why the new system has 342 APIs and the old one 640

They are counted differently, so the two numbers should not be compared one to one:

- **Old backend: one API per program.** Every program (a database read, a check, an update) was its own REST service, and the old screen called them one after another (for Car Hours: VHINC6A, then AFCXVLD, then VHCHR1A).
- **New middleware: one API per thing the user does on a screen.** One new API runs all the old programs that step needs, in the old order (the new `GET /vehicle-queries/car-hours` runs those same three programs).
- So one new API usually stands for 2–6 old ones. The question that matters is not "342 vs 640" but "is every old program still called where the old screen called it?" — that is what this file checks.

The middleware never talks to the database itself. Everything still goes through these old programs, so their business rules stay in charge.

## How it was checked

1. **Old APIs:** the middleware's catalog of the old services (`maris-middleware/src/main/resources/legacy-catalog/services.json`, generated from the EGL source): 640 methods, 638 programs.
2. **Who called each one in the old system:** every `call "PROGRAM"(...)` (and external call) in the old screen code (`MARIS_RUI`, plus the shared functions in `MARIS_Common`), followed from each of the 215 old screens through the functions it runs.
3. **Called directly by the new middleware:** the program name appears in the middleware's Java code.
4. **Called through the engine:** the program belongs to a rebuilt screen whose new API runs that old screen's own logic in the engine (44 screens: the consist, yard tracking, configuration queries, incidents and similar "big" screens). The engine then calls the program exactly where the old screen did. This is decided per screen, so it is an approximation: a program counted here belongs to such a screen, but a particular button of that screen could still be one the new page does not offer.
5. **Not rebuilt:** screens with no new React page still run live through the screen engine (`/api/v1/ui`), which calls their programs as the old screen did.

## The 22 old programs the new system does not call

All of them belong to screens that **were rebuilt**; the new page does that step another way, or does not offer it. Reason checked per program:

- **AFC5304** — Add data to mrs_incd_stat_hst (old screen VHVM10I; its source has SQL insert / update / delete). VHVM10I (consist status) wrote an incident status history row (mrs_incd_stat_hst) when a consist was modified. The new consist status update (`POST /vehicle-maintenance/consist-status/update`, VHVM10C) does not write this history row. **Gap — needs a decision.**
- **VHCCS4B** — Delete data from mrs_msgs_rcv (old screen VHCCS04I; its source has SQL insert / update / delete). Delete a received ICS message (mrs_msgs_rcv) on VHCCS04I. The new messages page does not offer Delete. **Gap if deleting is needed.**
- **VHCCS5B** — Retrieve data from mrs_yrd (old screen VHCCS05I). VHCCS05I start-up: yard list (mrs_yrd). The new page gets its choices elsewhere (VHCCS5C / options API).
- **VHCCS5D** — Add data to mrs_msgs_rcv (old screen VHCCS05I; its source has SQL insert / update / delete). VHCCS05I Save in ADD mode: add a received ICS message (mrs_msgs_rcv). The new `POST /tables-2/messages/update` does Save in UPDATE mode only. **Gap if adding is needed.**
- **VHCCS5E** — Retrieve data from mrs_scanner_id (old screen VHCCS05I). VHCCS05I start-up: scanner IDs (mrs_scanner_id) for its drop-down. Not used by the new page.
- **VHCCS6B** — Add data to mrs_msgs_rcv_cars (old screen VHCCS06I; its source has SQL insert / update / delete). VHCCS06I Add: add a car to a received ICS message (mrs_msgs_rcv_cars). The new APIs only update / delete cars. **Gap if adding is needed.**
- **VHCCS7B** — Add data to mrs_msgs_rcv_errs (old screen VHCCS07I; its source has SQL insert / update / delete). VHCCS07I Add: add an error to a received ICS message (mrs_msgs_rcv_errs). The new APIs only update / delete errors. **Gap if adding is needed.**
- **VHCF49D** — Delete data from mrs_serial_no (old screen VHCF49I; its source has SQL insert / update / delete). VHCF49I Delete: delete a serial number (mrs_serial_no). The new serial number page does not offer Delete. **Gap if deleting is needed.**
- **VHCWA2** — con_hist_cars select (old screen VHCWA2I). VHCWA2I consist wash, validation step (consist history cars). The new consist wash API checks the consist with VHCWA5 / VHCWA3 instead.
- **VHCWA3E** — Get the days difference (old screen VHCWA3I; its source has SQL insert / update / delete). VHCWA3I date check (days between the wash date and today). The new car wash API (`POST /car-wash/car-washes`) does not call it; it checks the date with VHCWA3A / VHCWA3B. **Check that the same dates are refused.**
- **VHIE02B** — create application for internal rdr job (old screen VHIE02I). VHIE02I Submit: builds the batch (internal reader) job for the incident log report. The new print API uses VHIE02A. **Check that printing produces the same report.**
- **VHIE02C** — create application for internal rdr job (old screen VHIE02I). Same as VHIE02B (second job step of the incident log report).
- **VHIE03F** — create application for internal rdr job (old screen VHIE03I). VHIE03I Run Report: builds the batch job for the worksheet report. Not offered by the new worksheet page. **Gap if that report is needed.**
- **VHINCXB** — Update record in mrs_con (old screen VHINC10I; its source has SQL insert / update / delete). VHINC10I store: updates the consist record (mrs_con) when a vehicle incident is maintained. The new incident maintenance API does not do this update. **Gap — needs a decision.**
- **VHSR03C** — select shift from table (old screen VHSR03I; its source has SQL insert / update / delete). VHSR03I start-up: the shift list. The new labor page does not use it.
- **VHSRWEL** — Ret all data from mrs_work_elem_cd (old screen VHSR03I; its source has SQL insert / update / delete). VHSR03I start-up: work element codes (mrs_work_elem_cd). The new labor page does not use it.
- **VHSV07A** — Retrieve date & time from mrs_sys_parm (old screen VHSV07I). VHSV07I start-up: date and time from mrs_sys_parm, shown on the screen. The new car inquiry (`GET /vehicle-queries/car-inquiry/{car}`) does not call it. No data is lost (read-only).
- **VHSV07B** — Retrieve date & time from mrs_sys_parm (old screen VHSV07I). Same as VHSV07A.
- **VHSV07C** — Retrieve date & time from mrs_sys_parm (old screen VHSV07I). VHSV07I Submit: date and time from mrs_sys_parm. Not called by the new inquiry (read-only, no data lost).
- **VHVM11L** — vehicle tracking (old screen VHVM11I; its source has SQL insert / update / delete). VHVM11I stock step: vehicle tracking clean-up (deletes). Not called by the new tracking events API. **Check whether that clean-up is still needed.**
- **VHVM13C** — Retrieve data from mrs_veh_trkg_evt (old screen VHVM13I). VHVM13I start-up: tracking events (mrs_veh_trkg_evt) for the car event report's choices. The new report options use VHVM13B.
- **WS15A15** — retrieve stock no (old screen WS17I). WS17I Retrieve: stock number lookup. The new wayside stock API does not use it.

**In short:** of these 22, about half are start-up look-ups or checks the new pages do another way (no loss). The ones marked **Gap** / **Check** (11: AFC5304, VHCCS4B, VHCCS5D, VHCCS6B, VHCCS7B, VHCF49D, VHCWA3E, VHIE02B, VHIE03F, VHINCXB, VHVM11L) are actions the new pages do not offer, or data the new APIs no longer write; they need a decision before the old screens are switched off.

## The 1 old program(s) reached only through a screen not rebuilt

- **AFCX6A** — Security Application (old screen AFCX6I): runs live through the screen engine.

## By module

| Old module (EGL package) | Old APIs | Direct | Through engine | Not rebuilt (live) | Not called |
|---|---:|---:|---:|---:|---:|
| MRSAFCMaintenance | 1 | 0 | 0 | 0 | 1 |
| MRSCommonCode | 17 | 14 | 2 | 1 | 0 |
| MRSConfigurTrackQuery | 15 | 4 | 11 | 0 | 0 |
| MRSConfigureTracking | 34 | 2 | 32 | 0 | 0 |
| MRSMainMenu | 1 | 1 | 0 | 0 | 0 |
| MRSSecondaryRepair | 45 | 43 | 0 | 0 | 2 |
| MRSTableMaintenance | 3 | 3 | 0 | 0 | 0 |
| MRSTableMaintenanceApp2 | 28 | 22 | 0 | 0 | 6 |
| MRSTableMaintenanceApp3 | 22 | 21 | 0 | 0 | 1 |
| MRSVehicleCarBright | 5 | 5 | 0 | 0 | 0 |
| MRSVehicleCarWash | 4 | 3 | 0 | 0 | 1 |
| MRSVehicleConsist | 65 | 2 | 63 | 0 | 0 |
| MRSVehicleIcsReports | 5 | 5 | 0 | 0 | 0 |
| MRSVehicleIncdEvent | 21 | 18 | 0 | 0 | 3 |
| MRSVehicleIncident | 52 | 48 | 3 | 0 | 1 |
| MRSVehicleMaintenance | 36 | 34 | 0 | 0 | 2 |
| MRSVehicleMenu | 2 | 2 | 0 | 0 | 0 |
| MRSVehiclePrevMaint | 11 | 11 | 0 | 0 | 0 |
| MRSVehicleQueries | 124 | 115 | 3 | 0 | 4 |
| MRSVehicleRepair | 15 | 15 | 0 | 0 | 0 |
| MRSWaysideIncident | 7 | 7 | 0 | 0 | 0 |
| MRSWaysideMaintenance | 1 | 1 | 0 | 0 | 0 |
| MRSWaysideRepair | 1 | 0 | 0 | 0 | 1 |
| MRSYardTracking | 75 | 21 | 54 | 0 | 0 |
| MRSYardTrackingReport | 18 | 18 | 0 | 0 | 0 |
| MrsYardTrackingQueries | 32 | 12 | 20 | 0 | 0 |
| **Total** | **640** | **427** | **188** | **1** | **22** |

## All 640 old APIs

Status: **Direct** = called by the new middleware APIs; **Engine** = called through the old screen logic run inside a rebuilt screen's API; **Live** = only through a screen not rebuilt yet; **Not called** = see above.

| # | Old API (service.method) | Program | What it does (old program title) | Old screen(s) that used it | Status | New API(s) naming it |
|---:|---|---|---|---|---|---|
| 1 | AFC5304Service.AFC5304 | AFC5304 | Add data to mrs_incd_stat_hst | VHVM10I | **Not called** | — |
| 2 | AFCX6AService.AFCX6A | AFCX6A | Security Application | AFCX6I | Live | — |
| 3 | AFCXVLDService.AFCXVLD | AFCXVLD |  | VHCCS04I, VHCCS06I, VHCF51I, VHCF52I, VHCHR1I +28 | Direct | `GET /api/v1/vehicle-queries/car-hours`; `GET /api/v1/vehicle-queries/car-status-history`; `GET /api/v1/vehicle-queries/vehicle-history` +11 |
| 4 | VHXCONAService.VHXCONA | VHXCONA | Verify consist in service | VHTS01I | Engine | — |
| 5 | VHXCONBService.VHXCONB | VHXCONB | Verify consist in service | VHSC01I, VHTS01I | Engine | — |
| 6 | VHXNR1AService.VHXNR1A | VHXNR1A | Incd Narr | VHNAR01I | Direct | `GET /api/v1/vehicle-maintenance/narratives/step` |
| 7 | VHXNR2AService.VHXNR2A | VHXNR2A | add incident narrative | VHNAR01I | Direct | `POST /api/v1/vehicle-maintenance/narratives` |
| 8 | VHXNR3AService.VHXNR3A | VHXNR3A | add pm narr to the table | VHNAR01I | Direct | `POST /api/v1/vehicle-maintenance/narratives` |
| 9 | VHXNR4AService.VHXNR4A | VHXNR4A | Incd Narr | VHNAR01I | Direct | `POST /api/v1/vehicle-maintenance/narratives` |
| 10 | VHXNR5AService.VHXNR5A | VHXNR5A | Incd Narr | VHNAR01I | Direct | `GET /api/v1/vehicle-maintenance/narratives/step` |
| 11 | VHXNR6AService.VHXNR6A | VHXNR6A | Incd Narr | VHNAR01I | Direct | `POST /api/v1/vehicle-maintenance/narratives` |
| 12 | VHXNR7AService.VHXNR7A | VHXNR7A | Update  incd narrative | VHNAR01I | Direct | `POST /api/v1/vehicle-maintenance/narratives/update` |
| 13 | VHXNR8AService.VHXNR8A | VHXNR8A | Update  repr narrative | VHNAR01I | Direct | `POST /api/v1/vehicle-maintenance/narratives/update` |
| 14 | VHXREVAService.VHXREVA | VHXREVA | Retrieve date & time from mrs_sys_parm | VHCI02I, VHCI03I, VHCL01I, VHINC01I, VHINC03I +6 | Direct | `GET /api/v1/incidents/vehicle-maintenance/options`; `GET /api/v1/vehicle-queries/scram/options`; `POST /api/v1/preventive-maintenance/schedule` |
| 15 | VHXREVCService.VHXREVC | VHXREVC | Retrieve date & time from mrs_sys_parm | VHCC01I, VHCT01I, VHCWA3I, VHIE03I, VHIE04I +3 | Direct | `POST /api/v1/incidents/revenue` |
| 16 | WS70A01Service.WS70A01 | WS70A01 | select vtam printer address | VFCF05I, VHCBR2I, VHCCS18I, VHCHR1I, VHCL01I +37 | Direct | `GET /api/v1/car-bright/printers`; `GET /api/v1/config-tracking/printers`; `GET /api/v1/ics/options` +16 |
| 17 | WSX2A01Service.WSX2A01 | WSX2A01 | Incd Narr | WS13I | Direct | `GET /api/v1/wayside/narratives/latest` |
| 18 | WSX3AService.WSX3A | WSX3A | select previous  repair  data | WS13I | Direct | `GET /api/v1/wayside/narratives/latest` |
| 19 | VHCF16AService.VHCF16A | VHCF16A | Mrs Serial No | VHCF16I | Direct | `GET /api/v1/config-queries/components` |
| 20 | VHCF16BService.VHCF16B | VHCF16B | Components | VHCF16I | Direct | `GET /api/v1/config-queries/component-options` |
| 21 | VHCF16CService.VHCF16C | VHCF16C | Stock Numbers | VHCF16I | Direct | — |
| 22 | VHCF16DService.VHCF16D | VHCF16D | Components | VHCF16I | Direct | — |
| 23 | VHCF21AService.VHCF21A | VHCF21A | list except status | VHCF21I | Engine | `GET /api/v1/config-queries/serial-add/options` |
| 24 | VHCF21BService.VHCF21B | VHCF21B | list except status | VHCF21I | Engine | `GET /api/v1/config-queries/serial-add/stocks` |
| 25 | VHCF21CService.VHCF21C | VHCF21C | create application for internal rdr job | VHCF21I | Engine | `POST /api/v1/config-queries/serial-add` |
| 26 | VHCF21DService.VHCF21D | VHCF21D | serial no insert | VHCF21I | Engine | `POST /api/v1/config-queries/serial-add` |
| 27 | VHCF21EService.VHCF21E | VHCF21E | create application for internal rdr job | VHCF21I | Engine | `POST /api/v1/config-queries/serial-add` |
| 28 | VHCF35BService.VHCF35B | VHCF35B | mrs serial no select | VHCF35I, VHCF37I | Engine | `GET /api/v1/config-queries/trucks` |
| 29 | VHCF35CService.VHCF35C | VHCF35C | Stock Numbers | VHCF35I, VHCF37I | Engine | `GET /api/v1/config-queries/trucks/options` |
| 30 | VHCF35DService.VHCF35D | VHCF35D | serial number | VHCF35I, VHCF37I | Engine | `GET /api/v1/config-queries/trucks`; `POST /api/v1/config-queries/trucks/build` |
| 31 | VHCF35GService.VHCF35G | VHCF35G | serial hist add | VHCF35I, VHCF37I | Engine | `POST /api/v1/config-queries/trucks/build` |
| 32 | VHCF35HService.VHCF35H | VHCF35H | serial hist add | VHCF35I, VHCF37I | Engine | `POST /api/v1/config-queries/trucks/build` |
| 33 | VHCF37FService.VHCF37F | VHCF37F | mrs serial no select | VHCF35I, VHCF37I | Engine | `GET /api/v1/config-queries/trucks` |
| 34 | VHCF01AService.VHCF01A | VHCF01A | ck car exists in mrs_yrd_trkg | VHCF01I, VHCF06I | Engine | `GET /api/v1/config-tracking/cars/{car}` |
| 35 | VHCF01BService.VHCF01B | VHCF01B | Retrieve data from mrs_sub_loc | VHCF01I, VHCF06I | Engine | `GET /api/v1/config-tracking/cars/{car}` |
| 36 | VHCF01CService.VHCF01C | VHCF01C | Retrieve data from mrs_sub_loc | VHCF01I, VHCF06I | Engine | — |
| 37 | VHCF01DService.VHCF01D | VHCF01D | ck car exists in mrs_yrd_trkg | VHCF01I | Engine | — |
| 38 | VHCF01FService.VHCF01F | VHCF01F | Retrieve data from mrs_sub_loc | VHCF01I | Engine | — |
| 39 | VHCF01GService.VHCF01G | VHCF01G | Retrieve data from mrs_sub_loc | VHCF01I | Engine | — |
| 40 | VHCF01HService.VHCF01H | VHCF01H | ck car exists in mrs_yrd_trkg | VHCF01I | Engine | — |
| 41 | VHCF01JService.VHCF01J | VHCF01J | ck car exists in mrs_yrd_trkg | VHCF01I, VHCF06I | Engine | `POST /api/v1/config-queries/axles/update` |
| 42 | VHCF01KService.VHCF01K | VHCF01K | ck car exists in mrs_yrd_trkg | VHCF01I | Engine | — |
| 43 | VHCF01LService.VHCF01L | VHCF01L | ck car exists in mrs_yrd_trkg | VHCF01I | Engine | — |
| 44 | VHCF01MService.VHCF01M | VHCF01M | Retrieve data from mrs_sub_loc | VHCF01I | Engine | — |
| 45 | VHCF01NService.VHCF01N | VHCF01N | Retrieve data from mrs_sub_loc | VHCF01I | Engine | — |
| 46 | VHCF01PService.VHCF01P | VHCF01P | Retrieve data from mrs_sub_loc | VHCF01I, VHCF06I | Engine | `POST /api/v1/config-queries/axles/update` |
| 47 | VHCF01QService.VHCF01Q | VHCF01Q | Retrieve data from mrs_sub_loc | VHCF01I | Engine | — |
| 48 | VHCF01SService.VHCF01S | VHCF01S | Retrieve data from mrs_sub_loc | VHCF01I | Engine | — |
| 49 | VHCF01TService.VHCF01T | VHCF01T | Retrieve data from mrs_sub_loc | VHCF01I | Engine | — |
| 50 | VHCF01UService.VHCF01U | VHCF01U | Retrieve data from mrs_sub_loc | VHCF01I | Engine | — |
| 51 | VHCF01VService.VHCF01V | VHCF01V | ck car exists in mrs_yrd_trkg | VHCF01I | Engine | — |
| 52 | VHCF01WService.VHCF01W | VHCF01W | Retrieve data from mrs_sub_loc | VHCF01I | Engine | — |
| 53 | VHCF01XService.VHCF01X | VHCF01X | mrs serial no select | VHCF01I | Engine | — |
| 54 | VHCF01YService.VHCF01Y | VHCF01Y | Retrieve data from mrs_sub_loc | VHCF01I | Engine | — |
| 55 | VHCF05AService.VHCF05A | VHCF05A | create application for internal rdr job | VFCF05I | Direct | `POST /api/v1/config-tracking/cars/{car}/print` |
| 56 | VHCF06AService.VHCF06A | VHCF06A | ck car exists in mrs_yrd_trkg | VHCF06I | Engine | `GET /api/v1/config-queries/axles` |
| 57 | VHCF06CService.VHCF06C | VHCF06C | ck car exists in mrs_yrd_trkg | VHCF06I | Engine | `POST /api/v1/config-queries/axles/update` |
| 58 | VHCF06DService.VHCF06D | VHCF06D | ck car exists in mrs_yrd_trkg | VHCF06I | Engine | — |
| 59 | VHCF06EService.VHCF06E | VHCF06E | ck car exists in mrs_yrd_trkg | VHCF06I | Engine | — |
| 60 | VHCF06FService.VHCF06F | VHCF06F | Retrieve data from mrs_sub_loc | VHCF06I | Engine | — |
| 61 | VHCF06GService.VHCF06G | VHCF06G | Retrieve data from mrs_sub_loc | VHCF06I | Engine | — |
| 62 | VHCF06HService.VHCF06H | VHCF06H | Retrieve data from mrs_sub_loc | VHCF06I | Engine | — |
| 63 | VHCF06IService.VHCF06I | VHCF06I | Retrieve data from mrs_sub_loc | VHCF06I | Direct | `GET /api/v1/config-queries/axles`; `POST /api/v1/config-queries/axles/update` |
| 64 | VHCF06JService.VHCF06J | VHCF06J | Retrieve data from mrs_sub_loc | VHCF06I | Engine | — |
| 65 | VHCF06KService.VHCF06K | VHCF06K | serial geo data single select | VHCF06I | Engine | — |
| 66 | VHCF06LService.VHCF06L | VHCF06L | and error | VHCF06I | Engine | — |
| 67 | VHCF06MService.VHCF06M | VHCF06M | Retrieve data from mrs_sub_loc | VHCF06I | Engine | — |
| 68 | MRS02AService.MRS02A | MRS02A | Retrieve Equipment Types | MRS02I | Direct | `POST /api/v1/auth/signon` |
| 69 | VHSR01AService.VHSR01A | VHSR01A | Get sum cnt_cmpnts_in from sub job | VHSR01I, VHSR08I | Direct | — |
| 70 | VHSR01BService.VHSR01B | VHSR01B | Get eqp type from mrs_equip_type for dep | VHSR01I | Direct | `GET /api/v1/secondary-repair/departments/{dept}/equipment-types` |
| 71 | VHSR01CService.VHSR01C | VHSR01C | Chk equip id for dept in mrs_incd_equip | VHSR01I | Direct | `GET /api/v1/secondary-repair/departments/{dept}/equipment/{equipId}` |
| 72 | VHSR01DService.VHSR01D | VHSR01D | Get row count from mrs_sub_job for stock | VHSR01I, VHSR08I | Direct | — |
| 73 | VHSR01EService.VHSR01E | VHSR01E | Add data to job/sub job/job narr | VHSR01I | Direct | `POST /api/v1/secondary-repair/jobs` |
| 74 | VHSR02AService.VHSR02A | VHSR02A | Add row to mrs_job_narr | VHSR02I | Direct | `POST /api/v1/secondary-repair/comments` |
| 75 | VHSR02BService.VHSR02B | VHSR02B | Update row in mrs_job_narr | VHSR02I | Direct | `PUT /api/v1/secondary-repair/comments/{number}` |
| 76 | VHSR02CService.VHSR02C | VHSR02C | Retrieve narr from mrs_job_narr | VHSR02I | Direct | `GET /api/v1/secondary-repair/comments/{number}` |
| 77 | VHSR02DService.VHSR02D | VHSR02D | Incd Narr | VHSR02I | Direct | `POST /api/v1/secondary-repair/comments` |
| 78 | VHSR02EService.VHSR02E | VHSR02E | Ret data from mrs_sub_job | VHSR02I, VHSR04I | Direct | `GET /api/v1/secondary-repair/comments`; `GET /api/v1/secondary-repair/out-the-door/sub-job` |
| 79 | VHSR02FService.VHSR02F | VHSR02F | Ret data from mrs_job_narr/mrs_job_repr_ | VHSR02I | Direct | `GET /api/v1/secondary-repair/comments` |
| 80 | VHSR03AService.VHSR03A | VHSR03A | Ret data from mrs_job_labor_dtl | VHSR03I | Direct | `GET /api/v1/secondary-repair/labor` |
| 81 | VHSR03BService.VHSR03B | VHSR03B | Ret data from mrs_job_repr_narr | VHSR03I | Direct | `GET /api/v1/secondary-repair/labor` |
| 82 | VHSR03CService.VHSR03C | VHSR03C | select shift from table | VHSR03I | **Not called** | — |
| 83 | VHSR03DService.VHSR03D | VHSR03D | Add rows to mrs_job_labor_dtl | VHSR03I | Direct | `POST /api/v1/secondary-repair/labor` |
| 84 | VHSR03EService.VHSR03E | VHSR03E | Update row in mrs_sub_job | VHSR03I | Direct | `POST /api/v1/secondary-repair/labor/close` |
| 85 | VHSR03FService.VHSR03F | VHSR03F | Chk data in mrs_sub_job for job/subjob | VHSR03I | Direct | — |
| 86 | VHSR04AService.VHSR04A | VHSR04A | Ret data from mrs_cmpnt_fault_cd | VHSR04I | Direct | `GET /api/v1/secondary-repair/out-the-door/options` |
| 87 | VHSR04BService.VHSR04B | VHSR04B | Update row in mrs_sub_job | VHSR04I | Direct | `POST /api/v1/secondary-repair/out-the-door` |
| 88 | VHSR05AService.VHSR05A | VHSR05A | Secondary Repair Stock Inquiry | VHSR05I | Direct | `GET /api/v1/secondary-repair/stock-inquiry` |
| 89 | VHSR05BService.VHSR05B | VHSR05B | Display Stock Description | VHSR05I | Direct | `GET /api/v1/secondary-repair/stock-inquiry` |
| 90 | VHSR05CService.VHSR05C | VHSR05C | Sub Job Stat Drop List | VHSR05I | Direct | `GET /api/v1/secondary-repair/stock-inquiry/options` |
| 91 | VHSR08AService.VHSR08A | VHSR08A | Get all docs for job from mrs_sub_job | VHSR08I | Direct | `GET /api/v1/secondary-repair/job-split/{jobNo}` |
| 92 | VHSR08BService.VHSR08B | VHSR08B | Ret all narrs from mrs_job_narr | VHSR08I | Direct | `GET /api/v1/secondary-repair/job-split/{jobNo}/sub-jobs/{doc}` |
| 93 | VHSR08CService.VHSR08C | VHSR08C | Add data to mrs_sub_job | VHSR08I | Direct | `POST /api/v1/secondary-repair/job-split/{jobNo}/sub-jobs` |
| 94 | VHSR09AService.VHSR09A | VHSR09A | Ret data from mrs_job_repr | VHSR03I, VHSR09I, VHSR10I | Direct | `GET /api/v1/secondary-repair/jobs/{jobNo}/sub-jobs/{doc}`; `GET /api/v1/secondary-repair/labor`; `GET /api/v1/secondary-repair/repair-detail` |
| 95 | VHSR09BService.VHSR09B | VHSR09B | Chk data in mrs_sub_job for job/subjob | VHSR09I | Direct | `GET /api/v1/secondary-repair/repair-detail` |
| 96 | VHSR09CService.VHSR09C | VHSR09C | Chk data in mrs_kit for kit | VHSR09I | Direct | `GET /api/v1/secondary-repair/kits/{kitNo}` |
| 97 | VHSR09DService.VHSR09D | VHSR09D | Add records to mrs_job_repr | VHSR09I | Direct | `POST /api/v1/secondary-repair/repair-detail` |
| 98 | VHSR09EService.VHSR09E | VHSR09E | Ret data from mrs_kit_detl for a kit no | VHSR09I | Direct | — |
| 99 | VHSR09FService.VHSR09F | VHSR09F | Ret data from mrs_repr_cmpnt_cd | VHSR09I | Direct | — |
| 100 | VHSR09GService.VHSR09G | VHSR09G | Ret data from mrs_cmpnt_fault_cd | VHSR09I | Direct | — |
| 101 | VHSR09HService.VHSR09H | VHSR09H | Ret data from mrs_veh_stock | VHSR09I | Direct | `GET /api/v1/secondary-repair/stock/{stockNo}/short-description` |
| 102 | VHSR10AService.VHSR10A | VHSR10A | Ret data from mrs_job_labor_dtl | VHSR10I | Direct | `GET /api/v1/secondary-repair/jobs/{jobNo}/sub-jobs/{doc}` |
| 103 | VHSR11AService.VHSR11A | VHSR11A | Ret data for job from mrs_sub_job | VHSR10I, VHSR11I | Direct | `GET /api/v1/secondary-repair/jobs/{jobNo}`; `GET /api/v1/secondary-repair/jobs/{jobNo}/history` |
| 104 | VHSR15AService.VHSR15A | VHSR15A | reprint form - validate job | VHSR15I | Direct | `POST /api/v1/secondary-repair/jobs/{jobNo}/reprint` |
| 105 | VHSR15BService.VHSR15B | VHSR15B | create application for internal rdr job | VHSR15I | Direct | `POST /api/v1/secondary-repair/jobs/{jobNo}/reprint` |
| 106 | VHSR15CService.VHSR15C | VHSR15C | select vtam printer address | VHSR15I | Direct | `GET /api/v1/secondary-repair/reprint/options` |
| 107 | VHSRJNXService.VHSRJNX | VHSRJNX | Ret data from mrs_veh_incd_narr for incd | VHSR10I, VHSR11I | Direct | `GET /api/v1/secondary-repair/jobs/{jobNo}/sub-jobs/{doc}` |
| 108 | VHSRJRNService.VHSRJRN | VHSRJRN | Ret data from mrs_veh_incd_narr for incd | VHSR10I | Direct | `GET /api/v1/secondary-repair/jobs/{jobNo}/sub-jobs/{doc}` |
| 109 | VHSRRAService.VHSRRA | VHSRRA | Ret all data from mrs_repr_area | VHSR01I, VHSR08I | Direct | `GET /api/v1/secondary-repair/in-door/options`; `GET /api/v1/secondary-repair/job-split/options` |
| 110 | VHSRUDService.VHSRUD | VHSRUD | Ret data from mrs_user_dept on user gp | VHSR01I | Direct | `GET /api/v1/secondary-repair/in-door/options` |
| 111 | VHSRVSService.VHSRVS | VHSRVS | Ret all data from mrs_veh_stock | VHSR01I, VHSR08I | Direct | — |
| 112 | VHSRWELService.VHSRWEL | VHSRWEL | Ret all data from mrs_work_elem_cd | VHSR03I | **Not called** | — |
| 113 | VHSRWTService.VHSRWT | VHSRWT | Ret all data from mrs_work_type | VHSR01I, VHSR04I, VHSR08I | Direct | `GET /api/v1/secondary-repair/in-door/options`; `GET /api/v1/secondary-repair/job-split/options`; `GET /api/v1/secondary-repair/out-the-door/options` |
| 114 | VHRT04AService.VHRT04A | VHRT04A | Retrieve data from mrs_yrd | VHIC30I, VHYT27I | Direct | `GET /api/v1/ics/options`; `GET /api/v1/yard-queries/report-options` |
| 115 | VHYT15AService.VHYT15A | VHYT15A | Retrieve data from mrs_move_reason | VHVM06I | Direct | `GET /api/v1/vehicle-maintenance/status-history/options` |
| 116 | VHYTIMEService.VHYTIME | VHYTIME | Add data to sys-parm | VHCCS04I | Direct | `POST /api/v1/tables-2/messages/list` |
| 117 | VHCCS4AService.VHCCS4A | VHCCS4A | Retrieve data from mrs_msgs_rcv | VHCCS04I | Direct | `POST /api/v1/tables-2/messages/list` |
| 118 | VHCCS4BService.VHCCS4B | VHCCS4B | Delete data from mrs_msgs_rcv | VHCCS04I | **Not called** | — |
| 119 | VHCCS4EService.VHCCS4E | VHCCS4E | Retrieve data from mrs_yrd | VHCCS04I | Direct | `GET /api/v1/tables-2/messages/options` |
| 120 | VHCCS4FService.VHCCS4F | VHCCS4F | Retrieve data from mrs_tran_cd | VHCCS04I | Direct | — |
| 121 | VHCCS4GService.VHCCS4G | VHCCS4G | Retrieve data from mrs_msg_loc | VHCCS04I | Direct | — |
| 122 | VHCCS4HService.VHCCS4H | VHCCS4H | Retrieve data from mrs_scanner_id | VHCCS04I | Direct | `POST /api/v1/tables-2/messages/list` |
| 123 | VHCCS4IService.VHCCS4I | VHCCS4I | Retrieve data from mrs_process_cd | VHCCS04I | Direct | — |
| 124 | VHCCS5BService.VHCCS5B | VHCCS5B | Retrieve data from mrs_yrd | VHCCS05I | **Not called** | — |
| 125 | VHCCS5CService.VHCCS5C | VHCCS5C | Update data in mrs_msgs_rcv | VHCCS05I | Direct | `POST /api/v1/tables-2/messages/update` |
| 126 | VHCCS5DService.VHCCS5D | VHCCS5D | Add data to mrs_msgs_rcv | VHCCS05I | **Not called** | — |
| 127 | VHCCS5EService.VHCCS5E | VHCCS5E | Retrieve data from mrs_scanner_id | VHCCS05I | **Not called** | — |
| 128 | VHCCS5MService.VHCCS5M | VHCCS5M | Update data in mrs_msgs_sys_parm | VHCCS05I | Direct | `POST /api/v1/tables-2/messages/update` |
| 129 | VHCCS5NService.VHCCS5N | VHCCS5N | Add data to sys-parm | VHCCS05I | Direct | `POST /api/v1/tables-2/messages/update` |
| 130 | VHCCS6AService.VHCCS6A | VHCCS6A | Retrieve data from mrs_msgs_rcv_cars | VHCCS06I | Direct | `GET /api/v1/tables-2/messages/cars` |
| 131 | VHCCS6BService.VHCCS6B | VHCCS6B | Add data to mrs_msgs_rcv_cars | VHCCS06I | **Not called** | — |
| 132 | VHCCS6CService.VHCCS6C | VHCCS6C | Update data in mrs_msgs_rcv_cars | VHCCS06I | Direct | `POST /api/v1/tables-2/messages/cars/update` |
| 133 | VHCCS6DService.VHCCS6D | VHCCS6D | Delete data from mrs_msgs_rcv_cars | VHCCS06I | Direct | `POST /api/v1/tables-2/messages/cars/delete` |
| 134 | VHCCS6EService.VHCCS6E | VHCCS6E | Retrieve data from mrs_veh | VHCCS06I | Direct | `GET /api/v1/tables-2/messages/cars` |
| 135 | VHCCS7AService.VHCCS7A | VHCCS7A | Retrieve data from mrs_msgs_rcv_errs | VHCCS07I | Direct | `GET /api/v1/tables-2/messages/errors` |
| 136 | VHCCS7BService.VHCCS7B | VHCCS7B | Add data to mrs_msgs_rcv_errs | VHCCS07I | **Not called** | — |
| 137 | VHCCS7CService.VHCCS7C | VHCCS7C | Update data in mrs_msgs_rcv_errs | VHCCS07I | Direct | `POST /api/v1/tables-2/messages/errors/update` |
| 138 | VHCCS7DService.VHCCS7D | VHCCS7D | Delete data from mrs_msgs_rcv_errs | VHCCS07I | Direct | `POST /api/v1/tables-2/messages/errors/delete` |
| 139 | VHCCSHAService.VHCCSHA | VHCCSHA | Retrieve data from mrs_veh_req_parm | VHCCS18I | Direct | `POST /api/v1/tables-2/messages/print` |
| 140 | VHCCSHBService.VHCCSHB | VHCCSHB | Retrieve data from mrs_tran_cd | VHCCS18I | Direct | — |
| 141 | VHCCSHCService.VHCCSHC | VHCCSHC | Retrieve data from mrs_yrd | VHCCS18I | Direct | `GET /api/v1/tables-2/messages/print-options` |
| 142 | VHCCSHDService.VHCCSHD | VHCCSHD | Retrieve data from mrs_msg_loc | VHCCS18I | Direct | — |
| 143 | VHCCSHEService.VHCCSHE | VHCCSHE | Retrieve data from mrs_scanner_id | VHCCS18I | Direct | — |
| 144 | VHCCSHFService.VHCCSHF | VHCCSHF | Retrieve data from mrs_process_cd | VHCCS18I | Direct | — |
| 145 | VHCF49AService.VHCF49A | VHCF49A | Retrieve data from mrs_serial_no | VHCF49I | Direct | `GET /api/v1/tables-3/component-serials` |
| 146 | VHCF49BService.VHCF49B | VHCF49B | Retrieve data from mrs_cmpnt_stk | VHCF49I | Direct | `GET /api/v1/tables-3/component-serials/options` |
| 147 | VHCF49DService.VHCF49D | VHCF49D | Delete data from mrs_serial_no | VHCF49I | **Not called** | — |
| 148 | VHCF49EService.VHCF49E | VHCF49E | Retrieve data from mrs_veh | VHCF49I | Direct | `GET /api/v1/tables-3/component-serials` |
| 149 | VHCF50AService.VHCF50A | VHCF50A | Update data in mrs_serial_no | VHCF50I | Direct | `POST /api/v1/tables-3/component-serials/update` |
| 150 | VHCF50BService.VHCF50B | VHCF50B | Retrieve data from mrs_yrd | VHCF50I | Direct | `POST /api/v1/tables-3/component-serials/form` |
| 151 | VHCF50CService.VHCF50C | VHCF50C | Retrieve data from mrs_yrd | VHCF50I | Direct | — |
| 152 | VHCF50DService.VHCF50D | VHCF50D | Add data to sys-parm | VHCF50I | Direct | `POST /api/v1/tables-3/component-serials/update` |
| 153 | VHCF50EService.VHCF50E | VHCF50E | Retrieve data from mrs_c_stat | VHCF50I | Direct | — |
| 154 | VHCF50FService.VHCF50F | VHCF50F | Retrieve data from mrs_serial_stat | VHCF50I | Direct | — |
| 155 | VHCF50GService.VHCF50G | VHCF50G | Retrieve data from mrs_cmpnt_equ_type | VHCF50I | Direct | — |
| 156 | VHCF50HService.VHCF50H | VHCF50H | Retrieve data from mrs_cmpnt_equ_type | VHCF50I | Direct | — |
| 157 | VHCF50IService.VHCF50I | VHCF50I | Retrieve date & time from mrs_veh_req_pa | VHCF50I | Direct | `POST /api/v1/tables-3/component-serials/form`; `POST /api/v1/tables-3/component-serials/update` |
| 158 | VHCF50JService.VHCF50J | VHCF50J | Retrieve data from mrs_posn_cd | VHCF50I | Direct | — |
| 159 | VHCF50KService.VHCF50K | VHCF50K | Retrieve data from mrs_posn_cd | VHCF50I | Direct | — |
| 160 | VHCF50LService.VHCF50L | VHCF50L | Retrieve data from mrs_cmpnt_track_cd | VHCF50I | Direct | — |
| 161 | VHCF50MService.VHCF50M | VHCF50M | Retrieve data from mrs_veh_cmpnt_stk | VHCF50I | Direct | — |
| 162 | VHCF51AService.VHCF51A | VHCF51A | Retrieve data from mrs_serial_no_hrs | VHCF51I | Direct | `GET /api/v1/tables-3/serial-hours` |
| 163 | VHCF51BService.VHCF51B | VHCF51B | Update data in mrs_serial_no_hrs | VHCF51I | Direct | `POST /api/v1/tables-3/serial-hours/update` |
| 164 | VHCF52AService.VHCF52A | VHCF52A | Retrieve data from mrs_serial_geo_dat | VHCF52I | Direct | `GET /api/v1/tables-3/serial-geo-data` |
| 165 | VHCF52BService.VHCF52B | VHCF52B | Update data in mrs_serial_geo_dat | VHCF52I | Direct | `POST /api/v1/tables-3/serial-geo-data/update` |
| 166 | VHCF52CService.VHCF52C | VHCF52C | Retrieve data from mrs_yrd | VHCF52I | Direct | `GET /api/v1/tables-3/serial-geo-data` |
| 167 | VHCBP1AService.VHCBP1A | VHCBP1A | Add data to mrs_car_brit_hist | VHCBP1I | Direct | `POST /api/v1/car-bright/thorough-cleanings` |
| 168 | VHCBR02Service.VHCBR02 | VHCBR02 | create application for internal rdr job | VHCBR2I | Direct | `POST /api/v1/car-bright/cleaning/print` |
| 169 | VHCBR1AService.VHCBR1A | VHCBR1A | Ret data from mrs_veh and mrs_car_brit_h | VHCBR1I | Direct | `GET /api/v1/car-bright/cleaning` |
| 170 | VHCBR1XService.VHCBR1X | VHCBR1X | Retrieve date & time from mrs_sys_parm | VHCBR1I | Direct | `GET /api/v1/car-bright/cleaning` |
| 171 | VHCBR2CService.VHCBR2C | VHCBR2C | Ret data from mrs_veh | VHCBP1I | Direct | `POST /api/v1/car-bright/thorough-cleanings` |
| 172 | VHCWA3AService.VHCWA3A | VHCWA3A | x | VHCWA3I | Direct | `POST /api/v1/car-wash/car-washes` |
| 173 | VHCWA3BService.VHCWA3B | VHCWA3B | x | VHCWA3I | Direct | `POST /api/v1/car-wash/car-washes` |
| 174 | VHCWA3DService.VHCWA3D | VHCWA3D | add tyo car wash | VHCWA3I | Direct | `POST /api/v1/car-wash/car-washes` |
| 175 | VHCWA3EService.VHCWA3E | VHCWA3E | Get the days difference | VHCWA3I | **Not called** | — |
| 176 | VHCC011Service.VHCC011 | VHCC011 | Add Incident | VHCC01I | Engine | `POST /api/v1/consist/change` |
| 177 | VHCC013Service.VHCC013 | VHCC013 | Add Incident | VHCC01I | Engine | — |
| 178 | VHCC014Service.VHCC014 | VHCC014 | create application for internal rdr job | VHCC01I | Engine | — |
| 179 | VHCC015Service.VHCC015 | VHCC015 | Add Incident | VHCC01I | Engine | — |
| 180 | VHCC016Service.VHCC016 | VHCC016 | Add Incident | VHCC01I | Engine | — |
| 181 | VHCC017Service.VHCC017 | VHCC017 | Add data to processing log | VHCC01I | Engine | — |
| 182 | VHCM011Service.VHCM011 | VHCM011 | Add Incident | VHCM01I | Engine | `POST /api/v1/consist/combine` |
| 183 | VHCM012Service.VHCM012 | VHCM012 | Add Incident | VHCM01I | Engine | — |
| 184 | VHCM013Service.VHCM013 | VHCM013 | Add Incident | VHCM01I | Engine | — |
| 185 | VHCM014Service.VHCM014 | VHCM014 | Retrieve data from mrs_yrd_trkg | VHCM01I | Engine | — |
| 186 | VHCM015Service.VHCM015 | VHCM015 | Add Incident | VHCM01I | Engine | — |
| 187 | VHCM016Service.VHCM016 | VHCM016 | Retrieve data from mrs_yrd_trkg | VHCM01I | Engine | — |
| 188 | VHCM017Service.VHCM017 | VHCM017 | Add Incident | VHCM01I | Engine | — |
| 189 | VHCM018Service.VHCM018 | VHCM018 | Add Incident | VHCM01I | Engine | — |
| 190 | VHCT011Service.VHCT011 | VHCT011 | Add Incident | VHCT01I | Engine | `POST /api/v1/consist/clear-train` |
| 191 | VHCT012Service.VHCT012 | VHCT012 | Add Incident | VHCM01I, VHCT01I | Engine | — |
| 192 | VHCT013Service.VHCT013 | VHCT013 | Add Incident | VHCM01I, VHCT01I | Engine | — |
| 193 | VHCT014Service.VHCT014 | VHCT014 | Add Incident | VHCM01I, VHCT01I | Engine | — |
| 194 | VHCT015Service.VHCT015 | VHCT015 | Add Incident | VHCM01I, VHCT01I | Engine | — |
| 195 | VHCT016Service.VHCT016 | VHCT016 | Add Incident | VHCM01I, VHCT01I | Engine | — |
| 196 | VHCT017Service.VHCT017 | VHCT017 | update | VHCM01I, VHCT01I | Engine | — |
| 197 | VHCT018Service.VHCT018 | VHCT018 | Add Incident | VHCM01I, VHCT01I | Engine | — |
| 198 | VHCT019Service.VHCT019 | VHCT019 | Add Incident | VHCM01I, VHCT01I | Engine | — |
| 199 | VHCT01AService.VHCT01A | VHCT01A | create application for internal rdr job | VHCM01I, VHCT01I | Engine | `POST /api/v1/consist/clear-train` |
| 200 | VHCY1A1Service.VHCY1A1 | VHCY1A1 | Valid locations for moving train | VHCHG1I, VHCY01I, VHVM03I | Direct | `GET /api/v1/vehicle-maintenance/cars/options`; `POST /api/v1/consist/car-location/{car}/move` |
| 201 | VHCY1A2Service.VHCY1A2 | VHCY1A2 | ck car exists in mrs_yrd_trkg | VHCY01I | Engine | — |
| 202 | VHCY1A3Service.VHCY1A3 | VHCY1A3 | Update MRS_VEH | VHCY01I | Direct | `POST /api/v1/consist/car-location/{car}/move` |
| 203 | VHCY1A4Service.VHCY1A4 | VHCY1A4 | Select From MRS_VEH | VHCY01I | Engine | `GET /api/v1/consist/car-location/{car}` |
| 204 | VHLT009Service.VHLT009 | VHLT009 | Add Incident | VHLT01I | Engine | — |
| 205 | VHLT010Service.VHLT010 | VHLT010 | Retrieve data from mrs_yrd | VHLT01I, VHTR01I | Engine | — |
| 206 | VHLT011Service.VHLT011 | VHLT011 | Retrieve data from mrs_yrd | VHLT01I, VHTR01I | Engine | — |
| 207 | VHLT012Service.VHLT012 | VHLT012 | Add Incident | VHLT01I, VHTR01I | Engine | — |
| 208 | VHLT013Service.VHLT013 | VHLT013 | Add Incident | VHLT01I, VHTR01I | Engine | — |
| 209 | VHLT014Service.VHLT014 | VHLT014 | Add Incident | VHLT01I, VHTR01I | Engine | — |
| 210 | VHLT015Service.VHLT015 | VHLT015 | Add Incident | VHLT01I, VHTR01I | Engine | — |
| 211 | VHLT016Service.VHLT016 | VHLT016 | Add Incident | VHLT01I, VHTR01I | Engine | — |
| 212 | VHLT017Service.VHLT017 | VHLT017 | update | VHLT01I, VHTR01I | Engine | — |
| 213 | VHLT018Service.VHLT018 | VHLT018 | Add Incident | VHLT01I, VHTR01I | Engine | — |
| 214 | VHLT019Service.VHLT019 | VHLT019 | Add Incident | VHLT01I, VHTR01I | Engine | — |
| 215 | VHLT01AService.VHLT01A | VHLT01A | create application for internal rdr job | VHLT01I, VHTR01I | Engine | — |
| 216 | VHLT020Service.VHLT020 | VHLT020 | Add Incident | VHLT01I | Engine | — |
| 217 | VHLT021Service.VHLT021 | VHLT021 | Add Incident | VHLT01I | Engine | — |
| 218 | VHLT022Service.VHLT022 | VHLT022 | Add Incident | VHLT01I | Engine | — |
| 219 | VHMT011Service.VHMT011 | VHMT011 | Add Incident | VHMT01I | Engine | `POST /api/v1/consist/make-train` |
| 220 | VHMT012Service.VHMT012 | VHMT012 | Add Incident | VHMT01I | Engine | — |
| 221 | VHMT013Service.VHMT013 | VHMT013 | Add Incident | VHMT01I | Engine | — |
| 222 | VHMT014Service.VHMT014 | VHMT014 | Add Incident | VHCC01I, VHMT01I | Engine | — |
| 223 | VHMT015Service.VHMT015 | VHMT015 | Retrieve data from mrs_yrd_trkg | VHMT01I | Engine | — |
| 224 | VHMT016Service.VHMT016 | VHMT016 | Retrieve date & time from mrs_sys_parm | VHCM01I, VHMT01I, VHSC01I, VHTS01I | Engine | — |
| 225 | VHSC2A1Service.VHSC2A1 | VHSC2A1 | Select mrs_veh | VHSC01I, VHTR01I | Engine | — |
| 226 | VHSC2A2Service.VHSC2A2 | VHSC2A2 | Add Incident | VHSC01I | Engine | — |
| 227 | VHSCXService.VHSCX | VHSCX | update mrs_con_hist | VHSC01I | Engine | — |
| 228 | VHSCYService.VHSCY | VHSCY | Ret data from MRS_CON | VHSC01I | Engine | — |
| 229 | VHTR011Service.VHTR011 | VHTR011 | Add Incident | VHTR01I | Engine | — |
| 230 | VHTR012Service.VHTR012 | VHTR012 | Add Incident | VHLT01I, VHTR01I | Engine | — |
| 231 | VHTR013Service.VHTR013 | VHTR013 | Add Incident | VHTR01I | Engine | — |
| 232 | VHTR014Service.VHTR014 | VHTR014 | Add Incident | VHTR01I | Engine | — |
| 233 | VHTR015Service.VHTR015 | VHTR015 | Add Incident | VHTR01I | Engine | — |
| 234 | VHTR016Service.VHTR016 | VHTR016 | Add Incident | VHTR01I | Engine | — |
| 235 | VHTR01AService.VHTR01A | VHTR01A | create application for internal rdr job | VHTR01I | Engine | — |
| 236 | VHTS1A9Service.VHTS1A9 | VHTS1A9 | Verify consist in service | VHSC01I, VHTS01I | Engine | — |
| 237 | VHTS2A1Service.VHTS2A1 | VHTS2A1 | Add Incident | VHTS01I | Engine | — |
| 238 | VHTS2A2Service.VHTS2A2 | VHTS2A2 | Retrieve data from mrs_veh | VHSC01I, VHTS01I | Engine | — |
| 239 | VHTS2A3Service.VHTS2A3 | VHTS2A3 | Retrieve data from mrs_car_type | VHSC01I, VHTR01I, VHTS01I | Engine | — |
| 240 | VHTSXService.VHTSX | VHTSX | Add rows ro Mrs_Con_Hist_Cars | VHTS01I | Engine | — |
| 241 | VHIC30AService.VHIC30A | VHIC30A | Appl. used to find date difference | VHIC30I | Direct | `GET /api/v1/ics/options` |
| 242 | VHIC30BService.VHIC30B | VHIC30B | Retrieve data from mrs_yrd | VHIC30I | Direct | `GET /api/v1/ics/options` |
| 243 | VHIC30CService.VHIC30C | VHIC30C | Retrieve data from mrs_yrd | VHIC30I | Direct | `GET /api/v1/ics/options` |
| 244 | VHIC30EService.VHIC30E | VHIC30E | create application for internal rdr job | VHIC30I | Direct | `POST /api/v1/ics/messages/print` |
| 245 | VHIC31AService.VHIC31A | VHIC31A | msg | VHIC31I | Direct | `GET /api/v1/ics/messages` |
| 246 | VHIE01AService.VHIE01A | VHIE01A | RETRIEVE vEHICLE iNCIDENTS | VHIE01I | Direct | `GET /api/v1/incident-events/incidents` |
| 247 | VHIE01BService.VHIE01B | VHIE01B | REV TIME | VHCBP1I, VHCWA2I, VHCWA3I, VHIE01I, VHIE03I | Direct | `GET /api/v1/car-bright/thorough-cleanings/defaults`; `GET /api/v1/car-wash/car-washes/start`; `GET /api/v1/car-wash/consist-washes/start` +2 |
| 248 | VHIE02AService.VHIE02A | VHIE02A | create application for internal rdr job | VHIE02I | Direct | `POST /api/v1/incident-events/incidents/print` |
| 249 | VHIE02BService.VHIE02B | VHIE02B | create application for internal rdr job | VHIE02I | **Not called** | — |
| 250 | VHIE02CService.VHIE02C | VHIE02C | create application for internal rdr job | VHIE02I | **Not called** | — |
| 251 | VHIE03AService.VHIE03A | VHIE03A | MRS EVENT LOG | VHIE03I | Direct | `GET /api/v1/incident-events/worksheet/events` |
| 252 | VHIE03BService.VHIE03B | VHIE03B | VEHICLE TECH ID | VHIE03I, VHIE04I | Direct | `GET /api/v1/incident-events/worksheet/options` |
| 253 | VHIE03CService.VHIE03C | VHIE03C | TRACKING CODE | VHIE03I, VHIE04I | Direct | — |
| 254 | VHIE03DService.VHIE03D | VHIE03D | ACTION CODE | VHIE03I, VHIE04I | Direct | — |
| 255 | VHIE03EService.VHIE03E | VHIE03E | Add record to mrs_con | VHIE03I | Direct | `POST /api/v1/incident-events/worksheet/events` |
| 256 | VHIE03FService.VHIE03F | VHIE03F | create application for internal rdr job | VHIE03I | **Not called** | — |
| 257 | VHIE03GService.VHIE03G | VHIE03G | con hist cars | VHIE03I | Direct | `POST /api/v1/incident-events/worksheet/consist-cars` |
| 258 | VHIE03HService.VHIE03H | VHIE03H | Add record to mrs_con | VHIE03I, VHIE06I | Direct | `GET /api/v1/incident-events/cars/{car}/consist`; `GET /api/v1/incident-events/worksheet/cars/{car}/consist` |
| 259 | VHIE04AService.VHIE04A | VHIE04A | EVENT LOG ADD | VHIE03I | Direct | `POST /api/v1/incident-events/worksheet/events` |
| 260 | VHIE04BService.VHIE04B | VHIE04B | EVENT LOG UPDATE | VHIE03I, VHIE04I | Direct | `DELETE /api/v1/incident-events/worksheet/events/{date}/{number}`; `POST /api/v1/incident-events/worksheet/events/{date}/{number}/incident`; `PUT /api/v1/incident-events/worksheet/events/{date}/{number}` |
| 261 | VHIE04CService.VHIE04C | VHIE04C | MRS EVENT LOG | VHIE03I, VHIE04I | Direct | `GET /api/v1/incident-events/worksheet/events/{date}/{number}/corrective-action` |
| 262 | VHIE04DService.VHIE04D | VHIE04D | Retireve symp code by dept and eq type | VHIE03I | Direct | `GET /api/v1/incident-events/worksheet/options`; `GET /api/v1/incident-events/worksheet/symptoms/{symptom}` |
| 263 | VHIE06AService.VHIE06A | VHIE06A | con hist cars | VHIE06I | Direct | `GET /api/v1/incident-events/consists/{consist}/cars` |
| 264 | VHIE07AService.VHIE07A | VHIE07A | event log | VHIE07I | Direct | `GET /api/v1/incident-events/worksheet/symptom-history/{symptom}` |
| 265 | VHIE07BService.VHIE07B | VHIE07B | event log | VHIE07I | Direct | `GET /api/v1/incident-events/worksheet/symptom-history/{symptom}` |
| 266 | VHIE07CService.VHIE07C | VHIE07C | Get the days difference | VHIE07I | Direct | `GET /api/v1/incident-events/worksheet/symptom-history/{symptom}` |
| 267 | VHCI01AService.VHCI01A | VHCI01A | Retrieve data from mrs_veh_incd_vw | VHCI02I | Engine | `POST /api/v1/incidents/tracking-change/incidents` |
| 268 | VHCI01BService.VHCI01B | VHCI01B | Retrieve data from mrs_veh | VHCI02I, VHCI03I, VHRC01I, VHSC01I | Direct | `GET /api/v1/vehicle-queries/repeater-cars`; `POST /api/v1/incidents/tracking-change/incidents`; `POST /api/v1/incidents/tracking-change/never-go` |
| 269 | VHCI01CService.VHCI01C | VHCI01C | Retrieve data from mrs_veh_incd | VHCI02I | Engine | — |
| 270 | VHCI01DService.VHCI01D | VHCI01D | Retrieve data from mrs_veh_incd_vw | VHCI02I | Engine | `POST /api/v1/incidents/tracking-change/incidents` |
| 271 | VHCI01EService.VHCI01E | VHCI01E | create application for internal rdr job | VHCI02I, VHCI03I | Direct | `POST /api/v1/incidents/tracking-change/changes`; `POST /api/v1/incidents/tracking-change/never-go` |
| 272 | VHCI01FService.VHCI01F | VHCI01F | create application for internal rdr job | VHCI02I | Direct | — |
| 273 | VHCI02BService.VHCI02B | VHCI02B | Retrieve data from mrs_USER_GROUP | VHCI02I, VHCI03I | Direct | `GET /api/v1/incidents/tracking-change/never-go/options`; `GET /api/v1/incidents/tracking-change/options` |
| 274 | VHCI02DService.VHCI02D | VHCI02D | UpDate vehicle tracking | VHCI02I | Direct | `POST /api/v1/incidents/tracking-change/changes` |
| 275 | VHCI02GService.VHCI02G | VHCI02G | Ret data from mrs_veh | VHCI02I, VHCI03I, VHINC01I, VHINC03I, VHINC06I +1 | Direct | `GET /api/v1/incidents/car-incident/options`; `GET /api/v1/incidents/tracking-change/never-go/options`; `GET /api/v1/incidents/tracking-change/options` +2 |
| 276 | VHCI03EService.VHCI03E | VHCI03E | Get eqp type from mrs_equip_type for dep | VHCI03I | Direct | `GET /api/v1/incidents/tracking-change/never-go/options` |
| 277 | VHCIPService.VHCIP | VHCIP | Worst Case rank application | VHCI02I | Direct | `POST /api/v1/incidents/tracking-change/changes` |
| 278 | VHCIQService.VHCIQ | VHCIQ | Worst Case rank application | VHCI02I | Direct | — |
| 279 | VHCIRService.VHCIR | VHCIR | Worst Case rank application | VHCI02I | Direct | — |
| 280 | VHCISService.VHCIS | VHCIS | Worst Case rank application | VHCI02I | Direct | — |
| 281 | VHCITService.VHCIT | VHCIT | Worst Case rank application | VHCI02I | Direct | — |
| 282 | VHCIUService.VHCIU | VHCIU | Worst Case rank application | VHCI02I | Direct | — |
| 283 | VHCIVService.VHCIV | VHCIV | Worst Case rank application | VHCI03I | Direct | `POST /api/v1/incidents/tracking-change/never-go` |
| 284 | VHCIWService.VHCIW | VHCIW | Worst Case rank application | VHCI02I | Direct | `POST /api/v1/incidents/tracking-change/changes` |
| 285 | VHCIXService.VHCIX | VHCIX | Worst Case rank application | VHCI02I | Direct | — |
| 286 | VHCIYService.VHCIY | VHCIY | Worst Case rank application | VHCI02I | Direct | — |
| 287 | VHCIZService.VHCIZ | VHCIZ | Worst Case rank application | VHCI02I | Direct | `POST /api/v1/incidents/tracking-change/changes` |
| 288 | VHEVL1FService.VHEVL1F | VHEVL1F | Add Incident | VHIE03I, VHIE04I | Direct | `POST /api/v1/incident-events/worksheet/events/{date}/{number}/incident` |
| 289 | VHEVLXService.VHEVLX | VHEVLX | Add Incident | VHIE03I, VHIE04I | Direct | `POST /api/v1/incident-events/worksheet/events/{date}/{number}/incident` |
| 290 | VHEVLYService.VHEVLY | VHEVLY | Add Incident | VHIE03I, VHIE04I | Direct | `POST /api/v1/incident-events/worksheet/events/{date}/{number}/incident` |
| 291 | VHINC1AService.VHINC1A | VHINC1A | Retrieve date & time from mrs_sys_parm | VHIE03I, VHIE04I, VHINC01I, VHINC03I, VHINC06I +2 | Direct | `POST /api/v1/incidents/car-incident`; `POST /api/v1/incidents/revenue`; `POST /api/v1/incidents/train` +2 |
| 292 | VHINC1BService.VHINC1B | VHINC1B | Add record to mrs_con | VHIE03I, VHIE04I, VHINC01I, VHTS01I | Direct | `POST /api/v1/incidents/train` |
| 293 | VHINC1CService.VHINC1C | VHINC1C | Update record in mrs_con | VHINC01I, VHINC09I | Direct | `POST /api/v1/incidents/train/{incidentNo}`; `POST /api/v1/incidents/vehicle-update/{incident}` |
| 294 | VHINC1DService.VHINC1D | VHINC1D | Ret data from veh incd & veh incd narr | VHINC01I, VHINC03I, VHINC06I, VHINC08I, VHINC09I +1 | Direct | `GET /api/v1/incidents/train/{incidentNo}`; `GET /api/v1/incidents/vehicle-incident/{incident}/narratives`; `GET /api/v1/incidents/vehicle-maintenance/{incident}` +1 |
| 295 | VHINC1FService.VHINC1F | VHINC1F | Add Incident | VHINC01I | Direct | `POST /api/v1/incidents/train` |
| 296 | VHINC1XService.VHINC1X | VHINC1X | Add Incident | VHIE03I | Direct | `POST /api/v1/incident-events/worksheet/events/{date}/{number}/incident` |
| 297 | VHINC2DService.VHINC2D | VHINC2D | Ret data from veh incd & veh incd narr | VHRV01I, VHRV03I, VHRV04I | Direct | `GET /api/v1/repair/incidents/{incident}` |
| 298 | VHINC3AService.VHINC3A | VHINC3A | create application for internal rdr job | VHIE03I, VHIE04I, VHINC03I, VHINC06I, VHINC08I | Direct | `POST /api/v1/incident-events/worksheet/events/{date}/{number}/incident`; `POST /api/v1/incidents/car-incident`; `POST /api/v1/incidents/vehicle-incident` |
| 299 | VHINC3BService.VHINC3B | VHINC3B | Retrieve date & time from mrs_sys_parm | VHINC03I | Direct | `GET /api/v1/incidents/car-incident/symptoms/{symptom}/narrative` |
| 300 | VHINC3CService.VHINC3C | VHINC3C | Retrieve date & time from mrs_sys_parm | VHINC06I | Direct | `POST /api/v1/incidents/revenue` |
| 301 | VHINC6AService.VHINC6A | VHINC6A | Ret data from mrs_veh | VHCHR1I, VHCI02I, VHCSH1I, VHIE03I, VHIE04I +6 | Direct | `GET /api/v1/vehicle-queries/car-hours`; `GET /api/v1/vehicle-queries/car-status-history`; `GET /api/v1/vehicle-queries/vehicle-history` +5 |
| 302 | VHINC8EService.VHINC8E | VHINC8E | Get the days difference | VHIE03I, VHIE04I, VHINC08I | Direct | — |
| 303 | VHINC9AService.VHINC9A | VHINC9A | Ret data from mrs_con_cars_vw | VHINC09I, VHINC10I | Direct | `GET /api/v1/incidents/vehicle-maintenance/{incident}`; `GET /api/v1/incidents/vehicle-update/{incident}` |
| 304 | VHINCDService.VHINCD | VHINCD | Retrieve date & time from mrs_sys_parm | VHCI02I, VHINC01I, VHINC03I, VHINC06I | Direct | `GET /api/v1/incidents/train/defaults` |
| 305 | VHINCEService.VHINCE | VHINCE | Retrieve date & time from mrs_sys_parm | VHIE03I, VHIE04I, VHINC01I, VHINC06I | Direct | — |
| 306 | VHINCXService.VHINCX | VHINCX | Add Incident | VHINC06I | Direct | `POST /api/v1/incidents/revenue` |
| 307 | VHINCXAService.VHINCXA | VHINCXA | Ret data from mrs_incd_discv | VHIE03I, VHIE04I, VHINC03I, VHINC08I | Direct | `GET /api/v1/incidents/car-incident/options`; `GET /api/v1/incidents/vehicle-incident/options`; `POST /api/v1/incidents/car-incident` |
| 308 | VHINCXBService.VHINCXB | VHINCXB | Update record in mrs_con | VHINC10I | **Not called** | — |
| 309 | VHINCXCService.VHINCXC | VHINCXC | Update record in mrs_con | VHINC10I | Direct | `POST /api/v1/incidents/vehicle-maintenance/{incident}` |
| 310 | VHINCYService.VHINCY | VHINCY | Add Incident | VHINC08I | Direct | `POST /api/v1/incidents/vehicle-incident` |
| 311 | VHINCZService.VHINCZ | VHINCZ | Add Incident | VHINC03I | Direct | `POST /api/v1/incidents/car-incident` |
| 312 | VHINVAService.VHINVA | VHINVA | Retrieve date & time from mrs_sys_parm | VHCI02I, VHCI03I | Direct | `POST /api/v1/incidents/tracking-change/never-go` |
| 313 | VHINVBService.VHINVB | VHINVB | Retrieve date & time from mrs_sys_parm | VHCI02I, VHCI03I, VHCWA3I, VHIE03I, VHIE04I +2 | Direct | `POST /api/v1/car-wash/car-washes`; `POST /api/v1/incidents/car-incident`; `POST /api/v1/incidents/tracking-change/changes` +2 |
| 314 | VHINVCService.VHINVC | VHINVC | Retrieve date & time from mrs_sys_parm | VHINC01I, VHINC06I | Direct | `POST /api/v1/incidents/revenue`; `POST /api/v1/incidents/train` |
| 315 | VHINXAService.VHINXA | VHINXA | Retrieve data from mrs_yrd_trkg | VHCI02I, VHCI03I, VHIE03I, VHIE04I, VHINC08I | Direct | `POST /api/v1/incidents/tracking-change/incidents`; `POST /api/v1/incidents/tracking-change/never-go`; `POST /api/v1/incidents/vehicle-incident` |
| 316 | VHINXBService.VHINXB | VHINXB | Update record in mrs_yrd_trkg | VHCI02I, VHCI03I, VHIE03I, VHIE04I, VHINC08I | Direct | `POST /api/v1/incidents/tracking-change/incidents`; `POST /api/v1/incidents/vehicle-incident` |
| 317 | VHINXCService.VHINXC | VHINXC | Update record in mrs_yrd_trkg | VHIE03I, VHIE04I, VHINC08I | Direct | `POST /api/v1/incidents/vehicle-incident` |
| 318 | VHINXDService.VHINXD | VHINXD | Update record in mrs_yrd_trkg | VHCI02I, VHCI03I | Direct | `POST /api/v1/incidents/tracking-change/changes`; `POST /api/v1/incidents/tracking-change/never-go` |
| 319 | VHNARXService.VHNARX | VHNARX | Ret data from mrs_veh_incd_narr for incd | VHNAR02I, VHSV02I | Direct | `GET /api/v1/vehicle-maintenance/incidents/{incident}/narrative`; `GET /api/v1/vehicle-queries/vehicle-status/incidents/{incident}/narrative` |
| 320 | VHNARYService.VHNARY | VHNARY | Ret data from MRS_VEH_REPR_NARR for | VHSV05I, VHSV06I | Direct | `GET /api/v1/vehicle-queries/car-inquiry/incidents/{incident}/repairs/{document}`; `GET /api/v1/vehicle-queries/vehicle-history/incidents/{incident}/repairs/{document}` |
| 321 | VHVM10AService.VHVM10A | VHVM10A | Con Select | VHVM10I | Direct | `GET /api/v1/vehicle-maintenance/consist-status` |
| 322 | VHVM10CService.VHVM10C | VHVM10C | Update data to mrs_incd_stat_hst | VHVM10I | Direct | `POST /api/v1/vehicle-maintenance/consist-status/update` |
| 323 | VHVM11AService.VHVM11A | VHVM11A | vhvm11a | VHVM11I | Direct | `POST /api/v1/vehicle-maintenance/tracking-events/linked`; `POST /api/v1/vehicle-maintenance/tracking-events/search` |
| 324 | VHVM11BService.VHVM11B | VHVM11B | Add to vehicle tracking | VHVM11I | Direct | `POST /api/v1/vehicle-maintenance/tracking-events` |
| 325 | VHVM11CService.VHVM11C | VHVM11C | Update vehicle tracking | VHVM11I | Direct | `POST /api/v1/vehicle-maintenance/tracking-events/close`; `POST /api/v1/vehicle-maintenance/tracking-events/remove`; `POST /api/v1/vehicle-maintenance/tracking-events/update` +1 |
| 326 | VHVM11EService.VHVM11E | VHVM11E | select trkg evt | VHVM11I, VHVM13I | Direct | `GET /api/v1/vehicle-maintenance/tracking-events/options` |
| 327 | VHVM11FService.VHVM11F | VHVM11F | select trkg stat | VHVM11I | Direct | `GET /api/v1/vehicle-maintenance/tracking-events/options` |
| 328 | VHVM11GService.VHVM11G | VHVM11G | select trkg stat | VHVM11I | Direct | `GET /api/v1/vehicle-maintenance/tracking-events/options` |
| 329 | VHVM11HService.VHVM11H | VHVM11H | vehicle tracking | VHVM11I | Direct | `POST /api/v1/vehicle-maintenance/tracking-events/selection` |
| 330 | VHVM11JService.VHVM11J | VHVM11J | update | VHVM11I | Direct | `POST /api/v1/vehicle-maintenance/tracking-events/close`; `POST /api/v1/vehicle-maintenance/tracking-events/update` |
| 331 | VHVM11KService.VHVM11K | VHVM11K | Add Incident | VHVM11I | Direct | `POST /api/v1/vehicle-maintenance/tracking-events/work-assign` |
| 332 | VHVM11LService.VHVM11L | VHVM11L | vehicle tracking | VHVM11I | **Not called** | — |
| 333 | VHVM12AService.VHVM12A | VHVM12A | create application for internal rdr job | VHVM12I | Direct | `POST /api/v1/vehicle-maintenance/reports/events/print` |
| 334 | VHVM13AService.VHVM13A | VHVM13A | create application for internal rdr job | VHVM13I | Direct | `POST /api/v1/vehicle-maintenance/reports/car-events/print` |
| 335 | VHVM13BService.VHVM13B | VHVM13B | select trkg stat | VHVM13I | Direct | `GET /api/v1/vehicle-maintenance/reports/options` |
| 336 | VHVM13CService.VHVM13C | VHVM13C | Retrieve data from mrs_veh_trkg_evt | VHVM13I | **Not called** | — |
| 337 | VHVM19AService.VHVM19A | VHVM19A | x | VHVM19I | Direct | `GET /api/v1/vehicle-maintenance/consist-history` |
| 338 | VHVM19BService.VHVM19B | VHVM19B | x | VHVM19I | Direct | `POST /api/v1/vehicle-maintenance/consist-history/update` |
| 339 | VHVM1A1Service.VHVM1A1 | VHVM1A1 | Update MRS_VEH | VHCHG1I, VHCY01I | Direct | `POST /api/v1/vehicle-queries/car-status-change/cars/{car}` |
| 340 | VHVM1A2Service.VHVM1A2 | VHVM1A2 | Select From MRS_VEH | VHCHG1I, VHCY01I | Direct | `GET /api/v1/vehicle-queries/car-status-change/cars/{car}`; `POST /api/v1/consist/car-location/{car}/move`; `POST /api/v1/vehicle-queries/car-status-change/cars/{car}` |
| 341 | VHVM1A3Service.VHVM1A3 | VHVM1A3 | add veh | VHVM02I | Direct | `POST /api/v1/vehicle-maintenance/cars` |
| 342 | VHVM1A4Service.VHVM1A4 | VHVM1A4 | update veh | VHVM03I | Direct | `POST /api/v1/vehicle-maintenance/cars/{car}/changes` |
| 343 | VHVM1A5Service.VHVM1A5 | VHVM1A5 | select all veh | VHVM03I, VHVM08I, VHVM11I | Direct | `GET /api/v1/vehicle-maintenance/car-hours/{car}`; `GET /api/v1/vehicle-maintenance/cars/{car}`; `GET /api/v1/vehicle-maintenance/tracking-events/cars/{car}/check` +1 |
| 344 | VHVM1A6Service.VHVM1A6 | VHVM1A6 | parts | VHVM02I, VHVM03I | Direct | `GET /api/v1/vehicle-maintenance/cars/options` |
| 345 | VHVM1A7Service.VHVM1A7 | VHVM1A7 | parts | VHVM02I, VHVM03I | Direct | `GET /api/v1/vehicle-maintenance/cars/options` |
| 346 | VHVM1A9Service.VHVM1A9 | VHVM1A9 | parts | VHVM03I | Direct | `GET /api/v1/vehicle-maintenance/cars/options` |
| 347 | VHVM1AAService.VHVM1AA | VHVM1AA | car type | VHVM02I | Direct | `POST /api/v1/vehicle-maintenance/cars` |
| 348 | VHVM6A1Service.VHVM6A1 | VHVM6A1 | VHVM6A1 | VHVM06I | Direct | `GET /api/v1/vehicle-maintenance/status-history/{incident}` |
| 349 | VHVM6A2Service.VHVM6A2 | VHVM6A2 | vehicle incident status hist add | VHVM06I | Direct | `POST /api/v1/vehicle-maintenance/status-history/{incident}` |
| 350 | VHVM6A3Service.VHVM6A3 | VHVM6A3 | update v h satus hist | VHVM06I | Direct | `POST /api/v1/vehicle-maintenance/status-history/{incident}/changes` |
| 351 | VHVM6A4Service.VHVM6A4 | VHVM6A4 | delete vehicle incident status hist | VHVM06I | Direct | `POST /api/v1/vehicle-maintenance/status-history/{incident}/delete` |
| 352 | VHVM6A6Service.VHVM6A6 | VHVM6A6 | Retrieve data from mrs_yrd_sub_loc | VHVM06I | Direct | `GET /api/v1/vehicle-maintenance/status-history/sub-locations` |
| 353 | VHVM8A1Service.VHVM8A1 | VHVM8A1 | Update MRS_VEH | VHVM08I | Direct | `POST /api/v1/vehicle-maintenance/car-hours/{car}/test-hours` |
| 354 | VHVMDTAService.VHVMDTA | VHVMDTA | Ret data from mrs_veh | VHVM11I | Direct | `GET /api/v1/vehicle-maintenance/tracking-events/options` |
| 355 | VH01A01Service.VH01A01 | VH01A01 | Retrieve Foreworkers | VH001I, VHINC10I, VHMCMI, VHMENI, VHMMMI +6 | Direct | `GET /api/v1/incidents/vehicle-maintenance/options`; `GET /api/v1/vehicle-maintenance/status-history/options` |
| 356 | VH01A02Service.VH01A02 | VH01A02 | Retrieve Foreworkers | VH001I, VHCC01I, VHCF01I, VHCM01I, VHCT01I +22 | Direct | `GET /api/v1/incident-events/worksheet/options`; `GET /api/v1/yard-tracking/car-moves`; `GET /api/v1/yard-tracking/maps/{map}/maintenance-access` +4 |
| 357 | VHHPD2AService.VHHPD2A | VHHPD2A | home yard vehicle pm status | VHHPD2I | Direct | `GET /api/v1/preventive-maintenance/reports/{report}` |
| 358 | VHHPDA1Service.VHHPDA1 | VHHPDA1 | home yard vehicle pm status | VHHPD1I | Direct | `GET /api/v1/preventive-maintenance/reports/{report}` |
| 359 | VHHPMA1Service.VHHPMA1 | VHHPMA1 | home yard vehicle pm status | VHHPM2I | Direct | `GET /api/v1/preventive-maintenance/reports/{report}` |
| 360 | VHHPMA2Service.VHHPMA2 | VHHPMA2 | Retrieve date & time from mrs_sys_parm | VHHPM1I | Direct | `GET /api/v1/preventive-maintenance/options` |
| 361 | VHHPMA3Service.VHHPMA3 | VHHPMA3 | REV TIME | VHCO01I, VHHPM1I, VHPMS01I | Direct | `GET /api/v1/preventive-maintenance/options`; `GET /api/v1/vehicle-queries/consist-orientation/options` |
| 362 | VHHPRA1Service.VHHPRA1 | VHHPRA1 | home yard vehicle pm status | VHHPR1I | Direct | `GET /api/v1/preventive-maintenance/reports/{report}` |
| 363 | VHPMRA1Service.VHPMRA1 | VHPMRA1 | home yard vehicle pm status | VHPMR1I | Direct | `GET /api/v1/preventive-maintenance/reports/{report}` |
| 364 | VHPMSService.VHPMS | VHPMS | Worst Case rank application | VHPMS01I | Direct | `POST /api/v1/preventive-maintenance/schedule` |
| 365 | VHPMSA1Service.VHPMSA1 | VHPMSA1 | home yard vehicle pm status | VHPMS01I | Direct | `GET /api/v1/preventive-maintenance/schedule/description` |
| 366 | VHPMSA2Service.VHPMSA2 | VHPMSA2 | Retrieve data from mrs_veh | VHPMS01I | Direct | `GET /api/v1/preventive-maintenance/schedule/description` |
| 367 | VHPMSA3Service.VHPMSA3 | VHPMSA3 | Retrieve data from mrs_veh | VHPMS01I | Direct | `POST /api/v1/preventive-maintenance/schedule` |
| 368 | VHCHR01Service.VHCHR01 | VHCHR01 | create application for internal rdr job | VHCHR1I | Direct | `POST /api/v1/vehicle-queries/car-hours/print` |
| 369 | VHCHR1AService.VHCHR1A | VHCHR1A | Get data from mrs_veh_srvc_hist | VHCHR1I | Direct | `GET /api/v1/vehicle-queries/car-hours` |
| 370 | VHCL011Service.VHCL011 | VHCL011 | create application for internal rdr job | VHCL01I | Direct | `POST /api/v1/vehicle-queries/consist-log/print` |
| 371 | VHCL01EService.VHCL01E | VHCL01E | Get the days difference | VHCL01I | Direct | `GET /api/v1/vehicle-queries/consist-log` |
| 372 | VHCL02BService.VHCL02B | VHCL02B | Retrieve data from mrs_yrd_trkg | VHCL02I | Direct | `GET /api/v1/vehicle-queries/consist-log` |
| 373 | VHCL02CService.VHCL02C | VHCL02C | Retrieve data from mrs_yrd_trkg | VHCL02I | Direct | `GET /api/v1/vehicle-queries/consist-log` |
| 374 | VHCO011Service.VHCO011 | VHCO011 | create application for internal rdr job | VHCO01I | Direct | `POST /api/v1/vehicle-queries/consist-orientation/print` |
| 375 | VHCP01AService.VHCP01A | VHCP01A | Retrieve date & time from mrs_sys_parm | VHCP01I | Direct | — |
| 376 | VHCP01BService.VHCP01B | VHCP01B | Retrieve date & time from mrs_sys_parm | VHCP01I | Direct | — |
| 377 | VHCP01CService.VHCP01C | VHCP01C | Retrieve data from mrs_yrd | VHCP01I | Direct | — |
| 378 | VHCP01DService.VHCP01D | VHCP01D | Retrieve date & time from mrs_sys_parm | VHCP01I | Direct | — |
| 379 | VHCSH1AService.VHCSH1A | VHCSH1A | Get data from mrs_veh mrs_car_wash_hist | VHCSH1I | Direct | `GET /api/v1/vehicle-queries/car-status-history` |
| 380 | VHCSH2AService.VHCSH2A | VHCSH2A | create application for internal rdr job | VHCSH2I | Direct | `POST /api/v1/vehicle-queries/car-status-history/print` |
| 381 | VHCWA2Service.VHCWA2 | VHCWA2 | con_hist_cars select | VHCWA2I | **Not called** | — |
| 382 | VHCWA3Service.VHCWA3 | VHCWA3 | con_hist_cars select | VHCWA2I | Direct | `GET /api/v1/car-wash/consist-washes/consist` |
| 383 | VHCWA5Service.VHCWA5 | VHCWA5 | Verify consist in service | VHCWA2I | Direct | `GET /api/v1/car-wash/consist-washes/consist` |
| 384 | VHCWA6Service.VHCWA6 | VHCWA6 | add tyo car wash | VHCWA2I | Direct | `POST /api/v1/car-wash/consist-washes` |
| 385 | VHCWR1AService.VHCWR1A | VHCWR1A | Get data from mrs_veh mrs_car_wash_hist | VHCWR1I | Direct | `GET /api/v1/car-wash/washes` |
| 386 | VHCWR2AService.VHCWR2A | VHCWR2A | Get data from mrs_veh mrs_car_wash_hist | VHCWR2I | Direct | `GET /api/v1/car-wash/overdue` |
| 387 | VHDC011Service.VHDC011 | VHDC011 | select vtam printer address | VHDC01I | Direct | `GET /api/v1/vehicle-queries/dnc-sheet/options` |
| 388 | VHDC012Service.VHDC012 | VHDC012 | create application for internal rdr job | VHDC01I | Direct | `POST /api/v1/vehicle-queries/dnc-sheet/print` |
| 389 | VHDC013Service.VHDC013 | VHDC013 | Add Incident | VHDC01I | Direct | `POST /api/v1/vehicle-queries/dnc-sheet/print` |
| 390 | VHDP01AService.VHDP01A | VHDP01A | Retrieve date & time from mrs_sys_parm | VHDP01I | Direct | — |
| 391 | VHDP01BService.VHDP01B | VHDP01B | Retrieve date & time from mrs_sys_parm | VHDP01I | Direct | — |
| 392 | VHDP01CService.VHDP01C | VHDP01C | Retrieve date & time from mrs_sys_parm | VHDP01I | Direct | — |
| 393 | VHDVS01Service.VHDVS01 | VHDVS01 | Retrieve Daily Counts | VHDVS1I | Engine | — |
| 394 | VHDVS03Service.VHDVS03 | VHDVS03 | home yard requirements | VHDVS1I | Engine | — |
| 395 | VHDVS04Service.VHDVS04 | VHDVS04 | create application for internal rdr job | VHDVS4I | Direct | `POST /api/v1/vehicle-queries/daily-status/print` |
| 396 | VHDVS11Service.VHDVS11 | VHDVS11 | Retrieve date & time from mrs_sys_parm | VHDVS1I | Engine | — |
| 397 | VHFO01AService.VHFO01A | VHFO01A | Retrieve date & time from mrs_sys_parm | VHFO01I | Direct | — |
| 398 | VHFO01BService.VHFO01B | VHFO01B | Retrieve date & time from mrs_sys_parm | VHFO01I | Direct | — |
| 399 | VHFO01EService.VHFO01E | VHFO01E | Retrieve date & time from mrs_sys_parm | VHFO01I | Direct | — |
| 400 | VHFR01AService.VHFR01A | VHFR01A | Retrieve data from mrs_cars_vw | VHFR01I | Direct | `GET /api/v1/vehicle-queries/fleet-report` |
| 401 | VHFR01CService.VHFR01C | VHFR01C | create application for internal rdr job | VHFR01I | Direct | `POST /api/v1/vehicle-queries/fleet-report/print` |
| 402 | VHHF01AService.VHHF01A | VHHF01A | Retrieve data from mrs_cars_vw | VHHF01I | Direct | `GET /api/v1/vehicle-queries/home-yard-fleet` |
| 403 | VHHF01BService.VHHF01B | VHHF01B | Retrieve data from mrs_home_yrd_rqmts | VHHF01I | Direct | `GET /api/v1/vehicle-queries/home-yard-fleet` |
| 404 | VHHF02AService.VHHF02A | VHHF02A | create application for internal rdr job | VHHF02I | Direct | `POST /api/v1/vehicle-queries/home-yard-fleet/print` |
| 405 | VHHPM01Service.VHHPM01 | VHHPM01 | create application for internal rdr job | VHHPM1I | Direct | `POST /api/v1/preventive-maintenance/reports/{report}/print` |
| 406 | VHMC01AService.VHMC01A | VHMC01A | Retrieve date & time from mrs_sys_parm | VHMC01I | Direct | — |
| 407 | VHMC01BService.VHMC01B | VHMC01B | Retrieve date & time from mrs_sys_parm | VHMC01I | Direct | — |
| 408 | VHMC01CService.VHMC01C | VHMC01C | Retrieve data from mrs_yrd | VHMC01I | Direct | — |
| 409 | VHMC01DService.VHMC01D | VHMC01D | Retrieve date & time from mrs_sys_parm | VHMC01I | Direct | — |
| 410 | VHMC01EService.VHMC01E | VHMC01E | Retrieve date & time from mrs_sys_parm | VHMC01I | Direct | — |
| 411 | VHMR01AService.VHMR01A | VHMR01A | Retrieve date & time from mrs_sys_parm | VHMR01I | Direct | — |
| 412 | VHMR01BService.VHMR01B | VHMR01B | Retrieve date & time from mrs_sys_parm | VHMR01I | Direct | — |
| 413 | VHMR01CService.VHMR01C | VHMR01C | Retrieve data from mrs_yrd | VHMR01I | Direct | — |
| 414 | VHMR01DService.VHMR01D | VHMR01D | Retrieve date & time from mrs_sys_parm | VHMR01I | Direct | — |
| 415 | VHMR02AService.VHMR02A | VHMR02A | Retrieve date & time from mrs_sys_parm | VHMR02I | Direct | — |
| 416 | VHMR02BService.VHMR02B | VHMR02B | Retrieve date & time from mrs_sys_parm | VHMR02I | Direct | — |
| 417 | VHMR02CService.VHMR02C | VHMR02C | Retrieve data from mrs_yrd | VHMR02I | Direct | — |
| 418 | VHMR02DService.VHMR02D | VHMR02D | Retrieve date & time from mrs_sys_parm | VHMR02I | Direct | — |
| 419 | VHMR03AService.VHMR03A | VHMR03A | Retrieve date & time from mrs_sys_parm | VHMR03I | Direct | — |
| 420 | VHMR03BService.VHMR03B | VHMR03B | Retrieve date & time from mrs_sys_parm | VHMR03I | Direct | — |
| 421 | VHMR03CService.VHMR03C | VHMR03C | Retrieve data from mrs_yrd | VHMR03I | Direct | — |
| 422 | VHMR03DService.VHMR03D | VHMR03D | Retrieve date & time from mrs_sys_parm | VHMR03I | Direct | — |
| 423 | VHNG01AService.VHNG01A | VHNG01A | Retrieve date & time from mrs_sys_parm | VHNG01I | Direct | — |
| 424 | VHNG01BService.VHNG01B | VHNG01B | Retrieve date & time from mrs_sys_parm | VHNG01I | Direct | — |
| 425 | VHNG01CService.VHNG01C | VHNG01C | Retrieve data from mrs_yrd | VHNG01I | Direct | — |
| 426 | VHNG01DService.VHNG01D | VHNG01D | Retrieve date & time from mrs_sys_parm | VHNG01I | Direct | — |
| 427 | VHOT01AService.VHOT01A | VHOT01A | Retrieve date & time from mrs_sys_parm | VHOT01I | Direct | — |
| 428 | VHOT01BService.VHOT01B | VHOT01B | Retrieve date & time from mrs_sys_parm | VHOT01I | Direct | — |
| 429 | VHOT01CService.VHOT01C | VHOT01C | Retrieve date & time from mrs_sys_parm | VHOT01I | Direct | — |
| 430 | VHPS01AService.VHPS01A | VHPS01A | Retrieve date & time from mrs_sys_parm | VHPS01I | Direct | — |
| 431 | VHPS01BService.VHPS01B | VHPS01B | Retrieve date & time from mrs_sys_parm | VHPS01I | Direct | — |
| 432 | VHPS01CService.VHPS01C | VHPS01C | Retrieve data from mrs_yrd | VHPS01I | Direct | — |
| 433 | VHPS01EService.VHPS01E | VHPS01E | Retrieve date & time from mrs_sys_parm | VHPS01I | Direct | — |
| 434 | VHPT01AService.VHPT01A | VHPT01A | Retrieve date & time from mrs_sys_parm | VHPT01I | Direct | — |
| 435 | VHPT01BService.VHPT01B | VHPT01B | Retrieve date & time from mrs_sys_parm | VHPT01I | Direct | — |
| 436 | VHPT01CService.VHPT01C | VHPT01C | Retrieve data from mrs_yrd | VHPT01I | Direct | — |
| 437 | VHPT01EService.VHPT01E | VHPT01E | Retrieve date & time from mrs_sys_parm | VHPT01I | Direct | — |
| 438 | VHRC011Service.VHRC011 | VHRC011 | create application for internal rdr job | VHRC01I | Direct | `POST /api/v1/vehicle-queries/repeater-cars/print` |
| 439 | VHRC02AService.VHRC02A | VHRC02A | Retrieve data from mrs_veh_incd | VHRC02I | Direct | `GET /api/v1/vehicle-queries/repeater-cars` |
| 440 | VHRC03AService.VHRC03A | VHRC03A | Retrieve date & time from mrs_sys_parm | VHRC03I | Direct | — |
| 441 | VHRC03BService.VHRC03B | VHRC03B | Retrieve date & time from mrs_sys_parm | VHRC03I | Direct | — |
| 442 | VHRC03CService.VHRC03C | VHRC03C | Retrieve date & time from mrs_sys_parm | VHRC03I | Direct | — |
| 443 | VHSCM1AService.VHSCM1A | VHSCM1A | Appl. used to find date difference | VHSCM1I | Direct | `GET /api/v1/vehicle-queries/scram/options` |
| 444 | VHSCM1BService.VHSCM1B | VHSCM1B | Get data from mrs_veh | VHSCM1I | Direct | `GET /api/v1/vehicle-queries/scram` |
| 445 | VHST011Service.VHST011 | VHST011 | create application for internal rdr job | VHST01I, VHST05I | Direct | `POST /api/v1/vehicle-queries/consist-tracking/print`; `POST /api/v1/vehicle-queries/consist-tracking/symptoms/print` |
| 446 | VHST04AService.VHST04A | VHST04A | Veh Car wash brit clean | VHST04I | Direct | `GET /api/v1/vehicle-queries/consist-tracking/car-details` |
| 447 | VHST04BService.VHST04B | VHST04B | Veh Car wash brit clean | VHST04I | Direct | `GET /api/v1/vehicle-queries/consist-tracking/car-details` |
| 448 | VHST2A1Service.VHST2A1 | VHST2A1 | Veh Car wash brit clean | VHST02I | Direct | `GET /api/v1/vehicle-queries/consist-tracking/status-trains` |
| 449 | VHST3A1Service.VHST3A1 | VHST3A1 | Veh Car wash brit clean | VHST03I | Direct | `GET /api/v1/vehicle-queries/consist-tracking/symptoms` |
| 450 | VHST3A3Service.VHST3A3 | VHST3A3 | Retrieve date & time from mrs_sys_parm | VHST03I | Direct | `GET /api/v1/vehicle-queries/consist-tracking/symptoms` |
| 451 | VHST3A4Service.VHST3A4 | VHST3A4 | Retrieve date & time from mrs_sys_parm | VHST03I | Direct | `GET /api/v1/vehicle-queries/consist-tracking/symptoms` |
| 452 | VHST4A2Service.VHST4A2 | VHST4A2 | car type table | VHST04I | Direct | `GET /api/v1/vehicle-queries/consist-tracking/car-details` |
| 453 | VHSV011Service.VHSV011 | VHSV011 | Retrieve date & time from mrs_sys_parm | VHCL01I, VHCO01I, VHSV01I, VHSV04I | Direct | `GET /api/v1/vehicle-queries/consist-orientation/options` |
| 454 | VHSV012Service.VHSV012 | VHSV012 | create application for internal rdr job | VHSV01I, VHSV04I | Direct | `POST /api/v1/vehicle-queries/vehicle-history/print`; `POST /api/v1/vehicle-queries/vehicle-status/print` |
| 455 | VHSV02AService.VHSV02A | VHSV02A | Ret data from mrs_veh_stat_hist | VHSV02I | Direct | `GET /api/v1/vehicle-queries/vehicle-status` |
| 456 | VHSV02CService.VHSV02C | VHSV02C | Ret data from mrs_con_hist_cars for incd | VHSV02I | Direct | `GET /api/v1/vehicle-queries/vehicle-status/consist` |
| 457 | VHSV05AService.VHSV05A | VHSV05A | Ret data from mrs_veh_stat_hist | VHSV05I | Direct | `GET /api/v1/vehicle-queries/vehicle-history` |
| 458 | VHSV05CService.VHSV05C | VHSV05C | Ret data from mrs_veh_repr | VHSV05I | Direct | `GET /api/v1/vehicle-queries/vehicle-history/incidents/{incident}/repairs` |
| 459 | VHSV05DService.VHSV05D | VHSV05D | Ret data from mrs_veh_repr_cmpnt | VHSV05I | Direct | `GET /api/v1/vehicle-queries/vehicle-history/incidents/{incident}/repairs/{document}` |
| 460 | VHSV05FService.VHSV05F | VHSV05F | Ret data from mrs_veh_incd_narr for incd | VHSV05I | Direct | `GET /api/v1/vehicle-queries/vehicle-history/incidents/{incident}/narrative` |
| 461 | VHSV06AService.VHSV06A | VHSV06A | Ret data from mrs_veh_stat_hist | VHSV06I | Direct | `GET /api/v1/vehicle-queries/car-inquiry/{car}` |
| 462 | VHSV06BService.VHSV06B | VHSV06B | Retrieve date & time from mrs_sys_parm | VHSV06I | Direct | `GET /api/v1/vehicle-queries/car-inquiry/{car}` |
| 463 | VHSV06CService.VHSV06C | VHSV06C | Ret data from mrs_veh_repr | VHSV06I | Direct | `GET /api/v1/vehicle-queries/car-inquiry/incidents/{incident}/repairs` |
| 464 | VHSV06DService.VHSV06D | VHSV06D | Ret data from mrs_veh_repr_cmpnt | VHSV06I | Direct | `GET /api/v1/vehicle-queries/car-inquiry/incidents/{incident}/repairs/{document}` |
| 465 | VHSV06FService.VHSV06F | VHSV06F | Retrieve date & time from mrs_sys_parm | VHSV06I | Direct | `GET /api/v1/vehicle-queries/car-inquiry/{car}` |
| 466 | VHSV06NService.VHSV06N | VHSV06N | Ret data from mrs_veh_incd_narr for incd | VHSV06I | Direct | `GET /api/v1/vehicle-queries/car-inquiry/incidents/{incident}` |
| 467 | VHSV07AService.VHSV07A | VHSV07A | Retrieve date & time from mrs_sys_parm | VHSV07I | **Not called** | — |
| 468 | VHSV07BService.VHSV07B | VHSV07B | Retrieve date & time from mrs_sys_parm | VHSV07I | **Not called** | — |
| 469 | VHSV07CService.VHSV07C | VHSV07C | Retrieve date & time from mrs_sys_parm | VHSV07I | **Not called** | — |
| 470 | VHYS01AService.VHYS01A | VHYS01A | Retrieve data from mrs_home_yrd_vw | VHRC01I, VHYS01I | Direct | `GET /api/v1/vehicle-queries/repeater-cars/options` |
| 471 | VHYS01BService.VHYS01B | VHYS01B | Retrieve data from mrs_veh_stat | VHYS01I | Direct | — |
| 472 | VHYS01CService.VHYS01C | VHYS01C | create application for internal rdr job | VHYS01I | Direct | `POST /api/v1/vehicle-queries/home-yard-status/print` |
| 473 | VHYS02AService.VHYS02A | VHYS02A | Retrieve data from mrs_cars_vw | VHYS02I | Direct | `GET /api/v1/vehicle-queries/home-yard-status/cars`; `GET /api/v1/vehicle-queries/home-yard-status/cars/{car}/incidents` |
| 474 | VHYS02BService.VHYS02B | VHYS02B | Retrieve data from mrs_cars_vw | VHYS02I, VHYS03I | Direct | `GET /api/v1/vehicle-queries/home-yard-status/narrative` |
| 475 | VHYS03AService.VHYS03A | VHYS03A | Retrieve data from mrs_veh_incd_vw | VHYS03I | Direct | `GET /api/v1/vehicle-queries/home-yard-status/nogo` |
| 476 | VHYS03BService.VHYS03B | VHYS03B | Retrieve data from mrs_veh_incd_vw | VHYS03I | Direct | `GET /api/v1/vehicle-queries/home-yard-status/nogo` |
| 477 | VHYS04AService.VHYS04A | VHYS04A | Retrieve data from mrs_veh | VHYS04I | Direct | `GET /api/v1/vehicle-queries/home-yard-status/summary` |
| 478 | VHYS05AService.VHYS05A | VHYS05A | Retrieve data from mrs_cars_vw | VHYS05I | Direct | `GET /api/v1/vehicle-queries/home-yard-status/type-summary` |
| 479 | VHYS06AService.VHYS06A | VHYS06A | Retrieve data from mrs_home_yrd_vw | VHYS06I | Direct | — |
| 480 | VHYS06BService.VHYS06B | VHYS06B | Retrieve data from mrs_veh_stat | VHYS06I | Direct | — |
| 481 | VHYS06CService.VHYS06C | VHYS06C | create application for internal rdr job | VHYS06I | Direct | `POST /api/v1/vehicle-queries/yard-status/print` |
| 482 | VHYS07AService.VHYS07A | VHYS07A | Retrieve data from mrs_cars_vw | VHYS07I | Direct | `GET /api/v1/vehicle-queries/yard-status/cars`; `GET /api/v1/vehicle-queries/yard-status/cars/{car}/incidents` |
| 483 | VHYS07BService.VHYS07B | VHYS07B | Retrieve data from mrs_cars_vw | VHYS07I, VHYS08I | Direct | `GET /api/v1/vehicle-queries/yard-status/narrative` |
| 484 | VHYS08AService.VHYS08A | VHYS08A | Retrieve data from mrs_veh_incd_vw | VHYS08I | Direct | `GET /api/v1/vehicle-queries/yard-status/nogo` |
| 485 | VHYS08BService.VHYS08B | VHYS08B | Retrieve data from mrs_veh_incd_vw | VHYS08I | Direct | `GET /api/v1/vehicle-queries/yard-status/nogo` |
| 486 | VHYS09AService.VHYS09A | VHYS09A | Retrieve data from mrs_veh | VHYS09I | Direct | `GET /api/v1/vehicle-queries/yard-status/summary` |
| 487 | VHYS10AService.VHYS10A | VHYS10A | Retrieve data from mrs_cars_vw | VHYS10I | Direct | `GET /api/v1/vehicle-queries/yard-status/type-summary` |
| 488 | VHYTOTAService.VHYTOTA | VHYTOTA | Retrieve data from mrs_yrd | VHYTOTI | Direct | — |
| 489 | VHYTOTBService.VHYTOTB | VHYTOTB | Retrieve date & time from mrs_sys_parm | VHYTOTI | Direct | — |
| 490 | VHDC01IService.printBlankDnC | — | D & C sheet print (no program) | VHDC01I | No program | — |
| 491 | VHDC01IService.printDnC | — | D & C sheet print (no program) | VHDC01I | No program | — |
| 492 | VHRV01AService.VHRV01A | VHRV01A | Ret data from veh incd & veh incd narr | VHRV01I, VHRV03I, VHRV04I | Direct | `GET /api/v1/repair/incidents/{incident}`; `GET /api/v1/repair/incidents/{incident}/repairs/{document}` |
| 493 | VHRV01BService.VHRV01B | VHRV01B | Add Incident | VHRV01I, VHRV04I | Direct | `POST /api/v1/repair/incidents/{incident}/close`; `POST /api/v1/repair/incidents/{incident}/repairs` |
| 494 | VHRV01CService.VHRV01C | VHRV01C | Retrieve data from mrs_repr_cause_cd | VHRV01I, VHRV04I | Direct | `GET /api/v1/repair/options` |
| 495 | VHRV01DService.VHRV01D | VHRV01D | Retrieve data from mrs_repr_disp | VHRV01I, VHRV04I | Direct | `GET /api/v1/repair/options` |
| 496 | VHRV01EService.VHRV01E | VHRV01E | Retrieve data from mrs_sys_sub | VHRV01I, VHRV04I | Direct | `POST /api/v1/repair/incidents/{incident}/repairs` |
| 497 | VHRV01FService.VHRV01F | VHRV01F | Retrieve data from mrs_veh_repr_narr | VHRV01I, VHRV03I, VHRV04I | Direct | `GET /api/v1/repair/incidents/{incident}/repairs/{document}` |
| 498 | VHRV02AService.VHRV02A | VHRV02A | Ret data from mrs_veh_repr_cmpnt | VHRV02I | Direct | `GET /api/v1/repair/incidents/{incident}/repairs/{document}/components` |
| 499 | VHRV02BService.VHRV02B | VHRV02B | Add data to mrs_veh_repr_cmpnt | VHRV02I | Direct | `POST /api/v1/repair/incidents/{incident}/repairs/{document}/components` |
| 500 | VHRV02CService.VHRV02C | VHRV02C | Update data to mrs_veh_repr_cmpnt | VHRV02I | Direct | `POST /api/v1/repair/incidents/{incident}/repairs/{document}/components/{component}` |
| 501 | VHRV02DService.VHRV02D | VHRV02D | Delete data from mrs_veh_repr_cmpnt | VHRV02I | Direct | `POST /api/v1/repair/incidents/{incident}/repairs/{document}/components/{component}/delete` |
| 502 | VHRV02EService.VHRV02E | VHRV02E | Ret data from mrs_cmpnt_fault_cd | VHRV02I | Direct | `POST /api/v1/repair/incidents/{incident}/repairs/{document}/components`; `POST /api/v1/repair/incidents/{incident}/repairs/{document}/components/{component}` |
| 503 | VHRV02FService.VHRV02F | VHRV02F | Ret data from mrs_repr_cmpnt_cd | VHRV02I | Direct | `POST /api/v1/repair/incidents/{incident}/repairs/{document}/components`; `POST /api/v1/repair/incidents/{incident}/repairs/{document}/components/{component}` |
| 504 | VHRV03AService.VHRV03A | VHRV03A | Add Incident | VHRV03I | Direct | `POST /api/v1/repair/events/{incident}/close`; `POST /api/v1/repair/events/{incident}/repairs` |
| 505 | VHRV4A1Service.VHRV4A1 | VHRV4A1 | Update data to mrs_veh_repr | VHRV04I | Direct | `POST /api/v1/repair/incidents/{incident}/repairs/{document}`; `POST /api/v1/repair/incidents/{incident}/repairs/{document}/delete` |
| 506 | VHRV4A2Service.VHRV4A2 | VHRV4A2 | Update data to mrs_veh_repr | VHRV04I | Direct | `POST /api/v1/repair/incidents/{incident}/repairs/{document}`; `POST /api/v1/repair/incidents/{incident}/repairs/{document}/delete` |
| 507 | WS13A01Service.WS13A01 | WS13A01 | Incd Narr | WS13I | Direct | `GET /api/v1/wayside/narratives/step` |
| 508 | WS13A02Service.WS13A02 | WS13A02 | Incd Narr | WS13I | Direct | `GET /api/v1/wayside/narratives/step` |
| 509 | WS13A04Service.WS13A04 | WS13A04 | add incident narrative | WS13I | Direct | `POST /api/v1/wayside/narratives` |
| 510 | WS13A05Service.WS13A05 | WS13A05 | add pm narr to the table | WS13I | Direct | `POST /api/v1/wayside/narratives` |
| 511 | WS13A06Service.WS13A06 | WS13A06 | Incd Narr | WS13I | Direct | `GET /api/v1/wayside/narratives/step` |
| 512 | WS13A07Service.WS13A07 | WS13A07 | add pm narr to the table | WS13I | Direct | `POST /api/v1/wayside/narratives` |
| 513 | WS13A08Service.WS13A08 | WS13A08 | Incd Narr | WS13I | Direct | `GET /api/v1/wayside/narratives/latest` |
| 514 | WS17A05Service.WS17A05 | WS17A05 | retrive stock no from table | WS17I | Direct | `GET /api/v1/wayside/stock-numbers` |
| 515 | WS15A15Service.WS15A15 | WS15A15 | retrieve stock no | WS17I | **Not called** | — |
| 516 | VHYT01AService.VHYT01A | VHYT01A | create application for internal rdr job | VHYT01I | Direct | `POST /api/v1/yard-tracking/pseudo-trains/print` |
| 517 | VHYT02AService.VHYT02A | VHYT02A | create application for internal rdr job | VHYT02I | Direct | `POST /api/v1/yard-tracking/track-report/print` |
| 518 | VHYT02BService.VHYT02B | VHYT02B | Retrieve data from mrs_yrd | VHYT02I | Direct | `GET /api/v1/yard-tracking/track-report/options` |
| 519 | VHYT02CService.VHYT02C | VHYT02C | create application for internal rdr job | VHYT24I | Engine | `POST /api/v1/yard-tracking/yard-print` |
| 520 | VHYT02EService.VHYT02E | VHYT02E | create application for internal rdr job | VHYT24I | Engine | — |
| 521 | VHYT02FService.VHYT02F | VHYT02F | create application for internal rdr job | VHYT24I | Engine | — |
| 522 | VHYT02GService.VHYT02G | VHYT02G | create application for internal rdr job | VHYT24I | Engine | — |
| 523 | VHYT03AService.VHYT03A | VHYT03A | Retrieve data from mrs_move_reason | VHYT03I | Engine | — |
| 524 | VHYT03BService.VHYT03B | VHYT03B | Retrieve data from mrs_yrd_sub_loc | VHYT03I | Engine | — |
| 525 | VHYT03DService.VHYT03D | VHYT03D | validate car no from yrd table | VHYT03I | Engine | — |
| 526 | VHYT03EService.VHYT03E | VHYT03E | select car inforation | VHYT03I | Engine | — |
| 527 | VHYT03FService.VHYT03F | VHYT03F | select yrd description | VHYT03I | Engine | — |
| 528 | VHYT03GService.VHYT03G | VHYT03G | Add data to mrs_YRD_trkg_hist | VHYT03I | Engine | `POST /api/v1/yard-tracking/shop-move/update` |
| 529 | VHYT03HService.VHYT03H | VHYT03H | Add data to mrs_YRD_trkg_hist | VHYT03I | Engine | `POST /api/v1/yard-tracking/shop-move/update` |
| 530 | VHYT03JService.VHYT03J | VHYT03J | Retrieve data from mrs_yrd_yrd_trkg | VHYT03I | Engine | — |
| 531 | VHYT04AService.VHYT04A | VHYT04A | Retrieve data from mrs_yrd_trkg | VHYT04I, VHYT10I, VHYT60I | Direct | `GET /api/v1/yard-tracking/maps/{map}` |
| 532 | VHYT06AService.VHYT06A | VHYT06A | Retrieve data from mrs_move_reason | VHYT06I | Direct | `GET /api/v1/yard-tracking/move-reasons/car` |
| 533 | VHYT06BService.VHYT06B | VHYT06B | Retrieve mrs_move_reason_cd | VHYT06I | Direct | `GET /api/v1/yard-tracking/move-reasons/car` |
| 534 | VHYT06CService.VHYT06C | VHYT06C | ck move reason exists | VHYT06I | Direct | `POST /api/v1/yard-tracking/move-reasons/change` |
| 535 | VHYT06DService.VHYT06D | VHYT06D | Update record in mrs_yrd_trkg | VHYT06I | Direct | `POST /api/v1/yard-tracking/move-reasons/change` |
| 536 | VHYT06EService.VHYT06E | VHYT06E | insert record in mrs_yrd_trkg_hist | VHYT06I | Direct | `POST /api/v1/yard-tracking/move-reasons/change` |
| 537 | VHYT07AService.VHYT07A | VHYT07A | Retrieve data from mrs_yrd_trkg | VHYT04I, VHYT05I, VHYT07I | Direct | `GET /api/v1/yard-tracking/hayward-yard-map` |
| 538 | VHYT08AService.VHYT08A | VHYT08A | Retrieve data from mrs_yrd_trkg | VHYT08I, VHYT11I | Engine | `GET /api/v1/yard-tracking/car-moves`; `GET /api/v1/yard-tracking/track` |
| 539 | VHYT08BService.VHYT08B | VHYT08B | Retrieve mrs_yrd | VHYT08I, VHYT11I | Engine | `GET /api/v1/yard-tracking/car-moves`; `GET /api/v1/yard-tracking/track` |
| 540 | VHYT08CService.VHYT08C | VHYT08C | Retrieve data from mrs_car_type | VHYT08I, VHYT10I, VHYT11I | Direct | `GET /api/v1/yard-tracking/car-moves`; `GET /api/v1/yard-tracking/track` |
| 541 | VHYT08DService.VHYT08D | VHYT08D | ck user-group | VHYT08I | Engine | `GET /api/v1/yard-tracking/track` |
| 542 | VHYT08EService.VHYT08E | VHYT08E | ck user-group | VHYT08I | Engine | — |
| 543 | VHYT08FService.VHYT08F | VHYT08F | Retrieve data from mrs_sub_loc | VHYT08I, VHYT11I | Engine | `GET /api/v1/yard-tracking/track` |
| 544 | VHYT08GService.VHYT08G | VHYT08G | Update record in mrs_yrd_trkg | VHYT08I | Engine | `POST /api/v1/yard-tracking/track/actions` |
| 545 | VHYT08HService.VHYT08H | VHYT08H | Retrieve data from mrs_sub_loc | VHYT08I, VHYT11I | Engine | `GET /api/v1/yard-tracking/track` |
| 546 | VHYT09AService.VHYT09A | VHYT09A | Retrieve data from mrs_yrd | VHIC03I, VHYT09I | Direct | `GET /api/v1/yard-reports/pseudo-train-move/yards`; `GET /api/v1/yard-tracking/pseudo-trains/options` |
| 547 | VHYT09BService.VHYT09B | VHYT09B | Retrieve data from mrs_yrd_trkg | VHYT09I | Direct | `GET /api/v1/yard-tracking/pseudo-trains` |
| 548 | VHYT09CService.VHYT09C | VHYT09C | Retrieve data from mrs_yrd_trkg | VHYT09I | Direct | `GET /api/v1/yard-tracking/pseudo-trains` |
| 549 | VHYT11AService.VHYT11A | VHYT11A | Retrieve data from mrs_sub_loc | VHYT11I | Engine | `GET /api/v1/yard-tracking/car-moves` |
| 550 | VHYT11BService.VHYT11B | VHYT11B | Add data from mrs_yrd_trkg | VHYT11I | Engine | `POST /api/v1/yard-tracking/car-moves/actions` |
| 551 | VHYT11CService.VHYT11C | VHYT11C | Add data from mrs_yrd_trkg | VHYT11I | Engine | `POST /api/v1/yard-tracking/car-moves/actions` |
| 552 | VHYT11FService.VHYT11F | VHYT11F | Retrieve data from mrs_sub_loc | VHYT11I | Engine | `POST /api/v1/yard-tracking/car-moves/actions` |
| 553 | VHYT12AService.VHYT12A | VHYT12A | Retrieve data from mrs_yrd_trkg | VHYT12I | Engine | `POST /api/v1/yard-tracking/consist-verify/open` |
| 554 | VHYT12BService.VHYT12B | VHYT12B | ck car exists in mrs_yrd_trkg | VHYT12I | Engine | `POST /api/v1/yard-tracking/consist-verify/verify` |
| 555 | VHYT12CService.VHYT12C | VHYT12C | ck car exists in con  of mrs_yrd_trkg | VHYT12I | Engine | `POST /api/v1/yard-tracking/consist-verify/open` |
| 556 | VHYT12DService.VHYT12D | VHYT12D | Update record in mrs_yrd_trkg | VHYT12I | Direct | `POST /api/v1/yard-tracking/consist-verify/verify` |
| 557 | VHYT12EService.VHYT12E | VHYT12E | Update record in mrs_yrd_trkg | VHYT12I | Direct | `POST /api/v1/yard-tracking/consist-verify/reset` |
| 558 | VHYT13AService.VHYT13A | VHYT13A | Retrieve data from mrs_yrd_trkg | VHYT13I | Engine | `GET /api/v1/yard-tracking/orientation` |
| 559 | VHYT13BService.VHYT13B | VHYT13B | get car type for car | VHYT13I | Engine | `GET /api/v1/yard-tracking/orientation` |
| 560 | VHYT13CService.VHYT13C | VHYT13C | Update record in mrs_yrd_trkg | VHYT13I | Engine | `POST /api/v1/yard-tracking/orientation` |
| 561 | VHYT13DService.VHYT13D | VHYT13D | Update orientation mrs_veh | VHYT13I | Engine | `POST /api/v1/yard-tracking/orientation` |
| 562 | VHYT13EService.VHYT13E | VHYT13E | check if car orientation moved | VHYT13I | Engine | `POST /api/v1/yard-tracking/orientation` |
| 563 | VHYT13FService.VHYT13F | VHYT13F | Update record in mrs_yrd_trkg | VHYT13I | Engine | — |
| 564 | VHYT13GService.VHYT13G | VHYT13G | Retrieve data from mrs_yrd_trkg | VHYT13I | Engine | — |
| 565 | VHYT14AService.VHYT14A | VHYT14A | Retrieve data from mrs_yrd_trkg | VHYT14I | Engine | `GET /api/v1/yard-tracking/fix-order` |
| 566 | VHYT14BService.VHYT14B | VHYT14B | Retrieve data from mrs_yrd_trkg | VHYT14I | Engine | `POST /api/v1/yard-tracking/fix-order` |
| 567 | VHYT14CService.VHYT14C | VHYT14C | Update record in mrs_yrd_trkg | VHYT14I | Engine | `POST /api/v1/yard-tracking/fix-order` |
| 568 | VHYT14DService.VHYT14D | VHYT14D | Update record in mrs_yrd_trkg | VHYT14I | Direct | `POST /api/v1/yard-tracking/fix-order` |
| 569 | VHYT14EService.VHYT14E | VHYT14E | insert record in mrs_yrd_trkg_hist | VHYT14I | Engine | `POST /api/v1/yard-tracking/fix-order` |
| 570 | VHYT14FService.VHYT14F | VHYT14F | Update record in mrs_yrd_trkg | VHYT14I | Engine | `POST /api/v1/yard-tracking/fix-order` |
| 571 | VHYT22AService.VHYT22A | VHYT22A | create application for internal rdr job | VHYT22I | Engine | `POST /api/v1/yard-tracking/car-history/print` |
| 572 | VHYT23AService.VHYT23A | VHYT23A | create application for internal rdr job | VHYT23I | Engine | `POST /api/v1/yard-tracking/shop-activity/print` |
| 573 | VHYT24AService.VHYT24A | VHYT24A | create application for internal rdr job | VHYT24I | Engine | `POST /api/v1/yard-tracking/yard-print` |
| 574 | VHYT24BService.VHYT24B | VHYT24B | create application for internal rdr job | VHYT24I | Engine | `POST /api/v1/yard-tracking/yard-print` |
| 575 | VHYT24CService.VHYT24C | VHYT24C | create application for internal rdr job | VHYT24I | Engine | — |
| 576 | VHYT24DService.VHYT24D | VHYT24D | create application for internal rdr job | VHYT24I | Engine | — |
| 577 | VHYT24EService.VHYT24E | VHYT24E | create application for internal rdr job | VHYT24I | Engine | — |
| 578 | VHYT31AService.VHYT31A | VHYT31A | Retrieve data from mrs_yrd | VHYT31I | Engine | `GET /api/v1/yard-tracking/shop-activity/options` |
| 579 | VHYT31BService.VHYT31B | VHYT31B | Retrieve data from mrs_yrd_trkg | VHYT31I | Engine | `POST /api/v1/yard-tracking/shop-activity/list` |
| 580 | VHYT31EService.VHYT31E | VHYT31E | Get the days difference | VHYT31I | Engine | `POST /api/v1/yard-tracking/shop-activity/list` |
| 581 | VHYT31HService.VHYT31H | VHYT31H | GET YRD DESC | VHYT31I | Engine | `GET /api/v1/yard-tracking/shop-activity/options` |
| 582 | VHYT40AService.VHYT40A | VHYT40A | Retrieve data from mrs_yrd_trkg | VHYT40I, VHYT41I | Direct | `GET /api/v1/yard-tracking/maps/{map}` |
| 583 | VHYT50AService.VHYT50A | VHYT50A | Retrieve data from mrs_yrd_trkg | VHYT50I, VHYT51I | Direct | `GET /api/v1/yard-tracking/maps/{map}` |
| 584 | VHYT52AService.VHYT52A | VHYT52A | Veh Car wash brit clean | VHYT52I | Engine | `GET /api/v1/yard-tracking/pseudo-correction` |
| 585 | VHYT52BService.VHYT52B | VHYT52B | Add data to mrs_notify_msg | VHYT52I | Engine | `POST /api/v1/yard-tracking/pseudo-correction/retrieve` |
| 586 | VHYT54AService.VHYT54A | VHYT54A | Retrieve data from mrs_con | VHYT54I | Engine | `POST /api/v1/yard-tracking/force-clear` |
| 587 | VHYT54BService.VHYT54B | VHYT54B | Retrieve data from mrs_yrd | VHYT54I | Engine | `POST /api/v1/yard-tracking/force-clear` |
| 588 | VHYT54CService.VHYT54C | VHYT54C | Add data to mrs_msgs_rcv | VHYT54I | Engine | `POST /api/v1/yard-tracking/force-clear` |
| 589 | VHYT60AService.VHYT60A | VHYT60A | Retrieve data from mrs_yrd_trkg | VHYT60I, VHYT61I | Direct | `GET /api/v1/yard-reports/maps/{map}`; `GET /api/v1/yard-tracking/maps/concord-shop` |
| 590 | VHYT95AService.VHYT95A | VHYT95A | Retrieve data from mrs_yrd_trkg | VHYT95I, VHYT96I | Direct | `GET /api/v1/yard-tracking/maps/richmond-shop` |
| 591 | VHIC01AService.VHIC01A | VHIC01A | Retrieve data from mrs_yrd_trkg | VHIC01, VHIC02 | Direct | `GET /api/v1/yard-reports/maps/{map}` |
| 592 | VHIC03AService.VHIC03A | VHIC03A | Retrieve data from mrs_yrd_trkg | VHIC03I | Direct | `POST /api/v1/yard-reports/pseudo-train-move` |
| 593 | VHSW01AService.VHSW01A | VHSW01A | Retrieve data from mrs_yrd_trkg | VHSW01I | Direct | `GET /api/v1/fleet`; `GET /api/v1/yard-reports/system-wide` |
| 594 | VHYT53BService.VHYT53B | VHYT53B | Retrieve data from mrs_yrd_trkg | VHYT53I | Direct | `GET /api/v1/yard-reports/pseudo-config/{yard}` |
| 595 | VHYT53CService.VHYT53C | VHYT53C | Retrieve data from mrs_yrd_trkg | VHYT53I | Direct | `GET /api/v1/yard-reports/pseudo-config/{yard}` |
| 596 | VHYT53DService.VHYT53D | VHYT53D | Retrieve data from mrs_sub_loc | VHYT53I | Direct | `GET /api/v1/yard-reports/pseudo-config/{yard}` |
| 597 | VHYT53EService.VHYT53E | VHYT53E | Retrieve data from mrs_yrd_trkg | VHYT53I | Direct | `GET /api/v1/yard-reports/pseudo-config/{yard}/cars` |
| 598 | VHYT53FService.VHYT53F | VHYT53F | Update record in mrs_yrd_trkg | VHYT53I | Direct | `POST /api/v1/yard-reports/pseudo-config/{yard}/consists` |
| 599 | VHYT53GService.VHYT53G | VHYT53G | Update record in mrs_yrd_trkg | VHYT53I | Direct | `POST /api/v1/yard-reports/pseudo-config/{yard}/consists` |
| 600 | VHYT53HService.VHYT53H | VHYT53H | Update record in mrs_yrd_trkg | VHYT53I | Direct | `POST /api/v1/yard-reports/pseudo-config/{yard}/car-moves` |
| 601 | VHYT53KService.VHYT53K | VHYT53K | Update record in mrs_yrd_trkg | VHYT53I | Direct | `POST /api/v1/yard-reports/pseudo-config/{yard}/resets` |
| 602 | VHYT53LService.VHYT53L | VHYT53L | Update record in mrs_yrd_trkg | VHYT53I | Direct | `POST /api/v1/yard-reports/pseudo-config/{yard}/consists` |
| 603 | VHYT53MService.VHYT53M | VHYT53M | Retrieve data from mrs_yrd_trkg | VHYT53I | Direct | `GET /api/v1/yard-reports/pseudo-config/{yard}/cars` |
| 604 | VHYT70AService.VHYT70A | VHYT70A | Retrieve data from mrs_yrd_trkg | VHYT70I, VHYT71I | Direct | `GET /api/v1/yard-reports/maps/{map}` |
| 605 | VHYT80AService.VHYT80A | VHYT80A | Retrieve data from mrs_yrd_trkg | VHYT80I, VHYT81I | Direct | `GET /api/v1/yard-reports/maps/{map}` |
| 606 | VHYT90AService.VHYT90A | VHYT90A | Retrieve data from mrs_yrd_trkg | VHYT90I, VHYT91I | Direct | `GET /api/v1/yard-reports/maps/{map}` |
| 607 | VHYTX0AService.VHYTX0A | VHYTX0A | Retrieve data from mrs_yrd_trkg | VHYT100I, VHYT101I | Direct | `GET /api/v1/yard-reports/maps/{map}` |
| 608 | VHYTX5AService.VHYTX5A | VHYTX5A | Retrieve data from mrs_yrd_trkg | VHSW01I, VHYT105I, VHYT106I, VHYT81I | Direct | `GET /api/v1/yard-reports/maps/{map}` |
| 609 | VHYT25AService.VHYT25A | VHYT25A | Show Open Incidents | VHYT25I | Direct | `GET /api/v1/yard-queries/shop-status/{yard}` |
| 610 | VHYT26AService.VHYT26A | VHYT26A | Show Open Incidents | VHYT26I | Engine | `GET /api/v1/yard-queries/yard-location` |
| 611 | VHYT26BService.VHYT26B | VHYT26B | Show Open Incidents | VHYT26I | Engine | — |
| 612 | VHYT26CService.VHYT26C | VHYT26C | Report Work Table | VHYT26I | Engine | `GET /api/v1/yard-queries/yard-location` |
| 613 | VHYT27AService.VHYT27A | VHYT27A | create application for internal rdr job | VHYT27I | Direct | `POST /api/v1/yard-queries/reports/print` |
| 614 | VHYT27BService.VHYT27B | VHYT27B | Appl. used to find date difference | VHYT27I | Direct | `GET /api/v1/yard-queries/report-options` |
| 615 | VHYT27CService.VHYT27C | VHYT27C | create application for internal rdr job | VHYT27I | Direct | — |
| 616 | VHYT27DService.VHYT27D | VHYT27D | create application for internal rdr job | VHYT27I | Direct | — |
| 617 | VHYT27EService.VHYT27E | VHYT27E | create application for internal rdr job | VHYT27I | Direct | — |
| 618 | VHYT27FService.VHYT27F | VHYT27F | create application for internal rdr job | VHYT27I | Direct | — |
| 619 | VHYT27GService.VHYT27G | VHYT27G | create application for internal rdr job | VHYT27I | Direct | — |
| 620 | VHYT29AService.VHYT29A | VHYT29A | VHYT29A | VHYT29I | Direct | `GET /api/v1/yard-queries/car-history` |
| 621 | VHYT30AService.VHYT30A | VHYT30A | Show Open Incidents | VHYT25I, VHYT26I | Direct | `GET /api/v1/yard-queries/shop-status/{yard}`; `GET /api/v1/yard-queries/yard-location` |
| 622 | VHYT32AService.VHYT32A | VHYT32A | Show Open Incidents | VHYT32I | Engine | `GET /api/v1/yard-queries/out-of-service` |
| 623 | VHYT32BService.VHYT32B | VHYT32B | Get the days difference | VHYT32I | Engine | `GET /api/v1/yard-queries/out-of-service` |
| 624 | VHYT32CService.VHYT32C | VHYT32C | Show Open Incidents | VHYT32I | Engine | `GET /api/v1/yard-queries/out-of-service` |
| 625 | VHYT32DService.VHYT32D | VHYT32D | Report Work Table | VHYT32I | Engine | `GET /api/v1/yard-queries/out-of-service` |
| 626 | VHYT33AService.VHYT33A | VHYT33A | vhyt33a | VHYT33I | Direct | `GET /api/v1/yard-queries/status-history` |
| 627 | VHYT34AService.VHYT34A | VHYT34A | REV TIME | VHVM19I, VHYT34I | Direct | `GET /api/v1/vehicle-maintenance/consist-history/options` |
| 628 | VHYT34BService.VHYT34B | VHYT34B | REV TIME | VHYT34I | Engine | — |
| 629 | VHYT34CService.VHYT34C | VHYT34C | REV TIME | VHYT34I | Engine | — |
| 630 | VHYT34DService.VHYT34D | VHYT34D | x | VHYT34I | Engine | — |
| 631 | VHYT34EService.VHYT34E | VHYT34E | X | VHYT34I | Engine | — |
| 632 | VHYT34FService.VHYT34F | VHYT34F | x | VHYT34I | Engine | `POST /api/v1/yard-queries/make-break-overrides` |
| 633 | VHYT34GService.VHYT34G | VHYT34G | x | VHYT34I | Engine | `POST /api/v1/yard-queries/make-break-overrides/single-train` |
| 634 | VHYT34HService.VHYT34H | VHYT34H | x | VHYT34I | Engine | — |
| 635 | VHYT34JService.VHYT34J | VHYT34J | x | VHYT34I | Engine | `POST /api/v1/yard-queries/make-break-overrides/train` |
| 636 | VHYT34KService.VHYT34K | VHYT34K | x | VHYT34I | Engine | `POST /api/v1/yard-queries/make-break-overrides/train` |
| 637 | VHYT34LService.VHYT34L | VHYT34L | x | VHYT34I | Engine | `POST /api/v1/yard-queries/make-break-overrides/train` |
| 638 | VHYT34MService.VHYT34M | VHYT34M | x | VHYT34I | Engine | `POST /api/v1/yard-queries/make-break-overrides/train` |
| 639 | VHYT34NService.VHYT34N | VHYT34N | x | VHYT34I | Engine | — |
| 640 | VHYT34PService.VHYT34P | VHYT34P | x | VHYT34I | Engine | — |
