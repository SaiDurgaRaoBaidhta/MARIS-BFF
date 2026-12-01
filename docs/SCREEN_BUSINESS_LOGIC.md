# Old screen business logic: what it does, where it was, where it is now

This guide lists, screen by screen, the business logic the old MARIS screens held, what each old file contains, and the
Java that replaces it in the middleware. Status as of 1 Dec 2026: 21 of the 31 screens are rewritten; the other 10 are at
the end.

## Where things live

| | Path |
|---|---|
| Old screen code (read-only, translated, never edited) | `~/Desktop/MARIS/MARIS-UI/Maris-UI/Maris-UI/webapp/MARIS_RUI/EGLSource/<package>/` |
| Old backend programs (unchanged, still called) | `~/Desktop/MARIS/MARIS-UI/Maris-UI/Maris-UI/webapp/MARIS_Server/EGLSource/<package>/` |
| New Java rules | `maris-middleware/src/main/java/com/bart/maris/rules/<module>/` |
| New Spring services (the REST APIs use these) | `maris-middleware/src/main/java/com/bart/maris/middleware/domain/<module>/` |
| Proof that old and new behave the same | `maris-middleware/src/test/java/.../domain/<module>/Engine*Service.java` (old, kept as reference) and `*DifferentialTest.java` |

## What each old file contains

Every old screen is three pieces:

| Old file | What it contains | What happens to it |
|---|---|---|
| `<SCREEN>.egl` | The window: its boxes, lists, buttons, and which record field each box is bound to. | The React page replaces the window; the Java keeps the record fields the boxes fed. |
| `<SCREEN>Connections.egl` | The wiring: "button clicked runs this statement group", "this field written enables that button / opens that question / runs the next group". This is where the screen flow and navigation live. | Rewritten as the order of steps in the rules class and the service's methods. |
| `RUIFunctions.egl` (one per package, shared by all its screens) | The statement groups: the business rules. Input checks, which backend program to call and in what order, what to do with each answer, messages, counts and totals, date arithmetic. | Rewritten as Java methods, one per group, in the rules class. |

The old backend programs (`MARIS_Server`) are not part of this rewrite. They keep their own data rules (what makes a write
valid in the database, multi-table updates, position renumbering, history rows) and the new Java calls them exactly as
the old screens did.

## How to read the entries below

- **Used for**: what the screen does for the business.
- **Business logic**: the rules the old screen code held, now in the Java.
- **Backend programs**: the old programs the logic calls (they do the reading and writing).
- **Old files** / **New files**: line counts in brackets. "RUIFunctions" lines are only that screen's statement groups.
- **Kept as it was**: old behaviour that looks odd but is kept so nothing changes for users; each is also noted in the
  Java class's comments. Decide with BART before changing any of them.

---

## Yard tracking

### VHYT31I Shop activity (with VHYT23I activity report and VHYT22I car history print)

- **Used for**: seeing what happened in a shop on a day: arrivals, departures, releases, cars remaining, production,
  gains and losses; printing the day's report or a car's history.
- **Business logic**:
  - Opening: lists the yards; uses the yard the opening screen passed, or the first one; shows today's date.
  - List: accepts the date as MM-DD-YYYY or YYYY-MM-DD and turns it round; "ALL" yards means print only, no list
    ("All yards selected. Print report only."); gets the working date, then the cars and their counts.
  - Totals: arrivals, departures, releases, production, gain/loss, cars available at 04:00, cars remaining (rows plus
    cars still in).
  - No data: Print is switched off and "Report has no data for this selection." is shown.
  - Print: picks a printer from the printer list and submits the report for that yard and date, or a car's history.
- **Backend programs**: VHYT31A (yards), VHYT31H (yard name), VHYT31E (working date), VHYT31B (cars and counts),
  WS70A01 (printers), VHYT23A (activity report), VHYT22A (car history report).
- **Old files**: `MRSYardTracking/VHYT31I.egl` (524) + `VHYT31IConnections.egl` (259); `VHYT23I.egl` (99) +
  Connections (135); `VHYT22I.egl` (150) + Connections (146); RUIFunctions (~891).
- **New files**: `rules/yardtracking/ShopActivityRules.java` (273); `domain/yardtracking/YardTrackingShopActivityService.java` (100).

### VHYT52I Pseudo correction

- **Used for**: listing the in-service trains of a dispatch location and asking for a train's cars to be put back into
  the yard's pseudo track.
- **Business logic**:
  - Builds one row per train from the car rows: train number "CON-DASH" and up to 10 cars with their orientation
    marks (left or right code depending on the car's orientation mark).
  - From the vehicle menu the location can be chosen; from other screens it is the user's yard.
  - Retrieve refuses: a train with a train incident ("Invalid Selection. Train has Train Incident."), a train with
    NO GO cars (lists them, "Please call Central"), a train marked "no cars".
  - Otherwise writes the retrieve request and a 3R message; says if a request is already there.
- **Backend programs**: VHYT52A (trains of the location), VHYT52B (retrieve request + message).
- **Old files**: `MRSYardTracking/VHYT52I.egl` (154) + `VHYT52IConnections.egl` (247); RUIFunctions (~330).
- **New files**: `rules/yardtracking/PseudoCorrectionRules.java` (359); `domain/yardtracking/YardTrackingTrainsService.java` (86).

### VHYT54I Force clear

- **Used for**: forcing a train to be cleared to a location.
- **Business logic**: train number must be 100 to 999 ("is not a valid train number"); the train must be in service;
  the location must be one trains can be cleared to; then writes a 3F force-clear message for the background job and
  says "Process started. Train ... will be cleared to ...".
- **Backend programs**: VHYT54A (train in service?), VHYT54B (valid clear-to location?), VHYT54C (writes the message).
- **Old files**: `MRSYardTracking/VHYT54I.egl` (114) + Connections (147); RUIFunctions (~98).
- **New files**: `rules/yardtracking/ForceClearRules.java` (68); same service as VHYT52I.

### VHYT24I Yard car list hard copy

- **Used for**: printing a yard's car list.
- **Business logic**: lists the printers; Hard Copy submits the right report program for the yard (HY, DPX, PBX, CY,
  RY, DY, MBX, SVB, SW each have their own); any other yard prints nothing.
- **Backend programs**: WS70A01 (printers), VHYT24A-E and VHYT02C/E/F/G (the yard reports).
- **Kept as it was**: a "no rows" answer (URC 100) counts as submitted; error boxes name VHYT01I for some yards.
- **Old files**: `MRSYardTracking/VHYT24I.egl` (130) + Connections (191); RUIFunctions (~859).
- **New files**: `rules/yardtracking/YardPrintRules.java` (83); `domain/yardtracking/YardTrackingYardPrintService.java` (63).

### VHYT13I Change orientation

- **Used for**: changing which way a car faces on a track.
- **Business logic**: loads the track's cars, finds the chosen car and its orientation, checks the change is allowed
  (end cars, position rules), updates the orientation and reloads the track.
- **Backend programs**: VHYT13A, VHYT13B (track and car), VHYT13E (update).
- **Kept as it was**: some calls are not checked for failure; VHYT13E's return code is ignored.
- **Old files**: `MRSYardTracking/VHYT13I.egl` (100) + Connections (196); RUIFunctions (~291).
- **New files**: `rules/yardtracking/OrientationRules.java` (269); `domain/yardtracking/YardTrackingOrientationService.java` (64).

### VHYT14I Fix order of cars

- **Used for**: correcting the order of cars on a track (move a car before or after another).
- **Business logic**: loads the track; checks the cars and the consist they belong to; re-orders positions; checks
  locations; updates the positions (before / after variants); adds a history row; resets the consist; reloads.
- **Backend programs**: VHYT14A-B and the update / history programs the groups call.
- **Kept as it was**: calls not checked for failure; a VHYT14B error other than "no rows" lets the fix go on.
- **Old files**: `MRSYardTracking/VHYT14I.egl` (105) + Connections (230); RUIFunctions (~750).
- **New files**: `rules/yardtracking/FixOrderRules.java` (407); `domain/yardtracking/YardTrackingTrackFixOrderService.java` (76).

### VHYT12I Verify / reset pseudo train

- **Used for**: checking up to ten cars picked on a track as a pseudo train before it is made, or resetting it.
- **Business logic**: loads the cars; checks each car is numeric, exists and is valid; checks orientation (end and
  middle cars); checks the consist; Verify compares cars and moves the consist; Reset clears it; orientation errors
  open the orientation step.
- **Backend programs**: VHYT12A-E.
- **Kept as it was**: a non-numeric car is reported with the previous car's number; Verify shows old error lines again.
- **Old files**: `MRSYardTracking/VHYT12I.egl` (918) + Connections (542); RUIFunctions (~1,500).
- **New files**: `rules/yardtracking/ConsistVerifyRules.java` (639); `domain/yardtracking/YardTrackingConsistVerifyService.java` (150).

### VHYT03I Shop car move (with VHYT42I reason check)

- **Used for**: moving a car within or into a shop, with a move reason.
- **Business logic**: checks the car and its current location; finds the move reason (reason cannot be blank) and the
  car's other end; validates the new location (occupied? valid?); updates only the move, or both car and location;
  checks the reason codes (VHYT42I).
- **Backend programs**: VHYT03 programs (car, location, update: VHYT03G move only, VHYT03H both), VHYT42 (reasons).
- **Kept as it was**: choosing a new location once never runs the "location occupied" check (VHYT03J); the "car has
  moved" check always runs.
- **Old files**: `MRSYardTracking/VHYT03I.egl` (344) + Connections (469); RUIFunctions (~743).
- **New files**: `rules/yardtracking/ShopMoveRules.java` (507); `domain/yardtracking/YardTrackingShopMoveService.java` (119).
- **Still on the old engine**: the shop map clicks that open this screen (`YardTrackingShopAdminService`, VHYT10I / VHYT95I).

### VHYT34I Make / break overrides

- **Used for**: overriding the scheduled making and breaking of a yard's trains (AM / PM) for a revenue date, for all
  trains or one train.
- **Business logic**: loads the revenue date and the schedule times; changing the date re-reads trains and times;
  validates the override times; builds the override rows with time stamps; applies make / break / cancel for the
  schedule or a single train; lists single-train overrides.
- **Backend programs**: VHYT34A-N (dates, times, schedules, overrides, single-train list).
- **Kept as it was**: a copy-paste slip that would set the AM make status from the PM flag (it can never run); the
  single-train list can show 0 rows after an override; changing the date keeps re-running the train look-ups.
- **Old files**: `MrsYardTrackingQueries/VHYT34I.egl` (740) + `VHYT34IConnections.egl` (815); RUIFunctions (21 groups).
- **New files**: `rules/yardtracking/OverridesRules.java` (1,008); `domain/yardtracking/YardTrackingOverridesService.java` (158).

## Yard queries

### VHYT26I Yard location status report

- **Used for**: a yard's status report: every car, how long it has been out of service, totals by reason and by home
  yard, the shop / yard exchange, and a grand total.
- **Business logic**: reads the yard's cars; puts each car in a report row with elapsed time; counts by home yard and
  car type; totals by out-of-service reason (sorted); adds the shop / yard exchange; grand total; a test tracks note
  for Hayward.
- **Backend programs**: VHYT26A (cars), VHYT26C (sort, writes MARIS's report work table), VHYT30A (exchange).
- **Kept as it was**: a Concord M car is counted under E.
- **Old files**: `MrsYardTrackingQueries/VHYT26I.egl` (486) + Connections (334); RUIFunctions (~1,121).
- **New files**: `rules/yardqueries/YardLocationRules.java` (501); `domain/yardqueries/YardQueriesYardLocationService.java` (54);
  helpers `rules/queries/{Mem, Layout, QueriesLayouts, Dates}.java`.

### VHYT32I Reason out of service report (detail and summary)

- **Used for**: how long cars were out of service and why, over a date range; per car (detail) or per reason (summary).
- **Business logic**: reads the reason changes in the range; turns them into out-of-service periods; times each period;
  totals per car and for the report; the summary totals and sorts by reason.
- **Backend programs**: VHYT32A (changes), VHYT32B (times, records the run), VHYT32C (totals by reason), VHYT32D (sort).
- **Kept as it was**: the sort always sends user group "TEST".
- **Old files**: `MrsYardTrackingQueries/VHYT32I.egl` (407) + Connections (345); RUIFunctions (~819).
- **New files**: `rules/yardqueries/OutOfServiceRules.java` (529); `domain/yardqueries/YardQueriesOutOfServiceService.java` (67).

## Vehicle queries

### VHDVS1I Daily vehicle status (with pages VHDVS2I and VHDVS3I)

- **Used for**: the daily fleet status: for each yard (CY, DY, HY, RY) and car type, how many cars are required for
  service, failed, returned, out of service, available at 04:00, and fleet totals.
- **Business logic**: works out the day (Julian / Gregorian date arithmetic, any day can be retrieved); reads the
  day's data; adds each row's count into the right table cell for its yard and car type (A2 = A, B2 = B, C1/C2 = C,
  D1 = D, E1 = E, L1 = L, M1 = M, K1/K2 = CB); totals the operating fleet.
- **Backend programs**: the VHDVS1x programs that return the day's counts.
- **Kept as it was**: several old counting slips, e.g. Hayward K cars counted under E, the fleet total counting K cars
  twice and leaving out M cars, a row label spelled "Modicications".
- **Old files**: `MRSVehicleQueries/VHDVS1I.egl` (1,491), `VHDVS2I.egl` (966), `VHDVS3I.egl` (2,172) + Connections (608);
  RUIFunctions (~1,952).
- **New files**: `rules/vehiclequeries/DailyStatusRules.java` (503); `domain/vehiclequeries/VehicleQueriesDailyStatusService.java` (124).

## Configuration (components)

### VHCF21I Add component serial

- **Used for**: adding a component serial number to stock.
- **Business logic**: lists component types and their stock numbers; checks the date; checks whether the serial
  already exists; if new, gets the tracking code and adds it as in stock.
- **Backend programs**: VHCF21A (types), VHCF21B (stock numbers), VHCF21C (exists?), VHCF21E (tracking code), VHCF21D (add).
- **Kept as it was**: the bearing year check never runs; if the "exists?" call fails the serial is added anyway.
- **Old files**: `MRSConfigurTrackQuery/VHCF21I.egl` (177) + Connections (185); RUIFunctions (~327).
- **New files**: `rules/config/ComponentAddRules.java` (215); `domain/configqueries/ConfigQueriesComponentAddService.java` (70).

### VHCF35I Truck build and VHCF37I Truck inquiry

- **Used for**: building a truck from its parts (wheels, bearings, gear boxes, brake discs per axle) and looking a truck up.
- **Business logic**: lists truck stock numbers; checks the truck; loads its components and each axle's parts; takes
  parts off; checks each new part's serial; checks both axles are complete; adds the truck.
- **Backend programs**: VHCF35B-H, VHCF37F.
- **Kept as it was**: the "all parts blank" check tests brake disc 1 twice and never brake disc 2.
- **Old files**: `MRSConfigurTrackQuery/VHCF35I.egl` (752), `VHCF37I.egl` (641) + Connections (995); RUIFunctions (~1,692).
- **New files**: `rules/config/TruckRules.java` (620); `domain/configqueries/ConfigQueriesTruckService.java` (110).

### VHCF06I Axle / gear box

- **Used for**: maintaining an axle's wheels, bearings and gear box: take off, put on, update.
- **Business logic**: lists and selects axles; checks gear, bearing and wheel serials; date windows of 1 and 6 years;
  wheel measurement checks (flange, diameter, ending in 0 or 5); updates the axle, takes parts off, puts parts on,
  counts items, updates the gear box.
- **Backend programs**: VHCF06A-M, VHCF01J, VHCF01P.
- **Kept as it was**: wheel 2 uses wheel 1's stock number; the flange checks differ between wheel 1 and wheel 2.
- **Old files**: `MRSConfigureTracking/VHCF06I.egl` (1,067) + Connections (848); RUIFunctions (~2,204).
- **New files**: `rules/config/AxleRules.java` (999); `domain/configqueries/ConfigQueriesAxleService.java` (120).

## Incidents

### VHCI02I Vehicle tracking change incident

- **Used for**: changing a car's incidents. Seven actions: 1 car status (GO / PM / USABLE / NO GO), 2 defer, 3 delete,
  4 error NO GO, 5 undelete, 6 force close, 7 move to another car.
- **Business logic**: lists the car's incidents for the chosen action; the user marks the ones to change; Change first
  checks dates (not more than a year back, not in the future), car status and the incidents; then applies the action,
  updates the car's tracking status, resets the pseudo consist when needed, and builds the result message (e.g. "Open
  Incidents remain").
- **Backend programs**: 27 programs, including VHCI01A-E, VHCI02B-G, VHCIR, VHINXB, VHINXD.
- **Kept as it was**: the result message stops at its first blank part, so "Open Incidents remain" only shows after a
  status change; a date in an earlier year always counts as "more than 1 year ago".
- **Old files**: `MRSVehicleIncident/VHCI02I.egl` (546) + Connections (795); RUIFunctions (~3,611).
- **New files** (`rules/incidents/`): `TrackingChangeRules.java` (811, the screen and shared steps), `IncidentLists.java`
  (226, the seven lists), `ChangeChecks.java` (231, checks before Change), `CarStatusChanges.java` (166, action 1),
  `IncidentChanges.java` (121, actions 2-6), `IncidentMove.java` (170, action 7), `Fields.java` (113), `Dates.java` (76);
  service `domain/incidents/IncidentsTrackingChangeService.java` (150).

## Consist

### VHCY01I Change yard (move a car not in a consist)

- **Used for**: moving a car that is not in a train to another yard or location.
- **Business logic**: looks the car up; refuses car types D, T, M ("Car type is not A,B,C"), cars in the shop ("call
  Shop Foreworker") or in the yard ("call TOWER Foreworker"), and cars in service or in the shop; checks the new
  location is in the locations list, is not the same location, is not a same-yard move ("Must use Yard Tracking"),
  and the pseudo track has room; then moves the car and reports "CAR ... CHANGED FROM ... TO ...".
- **Backend programs**: VHCY1A1 (locations), VHCY1A4 and VHVM1A2 (car), VHCY1A2 (same yard? track full?), VHCY1A3 (the move).
- **Kept as it was**: the move records the terminal from the car look-up, not the user's terminal.
- **Old files**: `MRSVehicleConsist/VHCY01I.egl` (225) + Connections (251); RUIFunctions (~592).
- **New files**: `rules/consist/ChangeYardRules.java` (334); `domain/consist/ConsistCarLocationService.java` (58).

### VHTS01I Train swap

- **Used for**: swapping trains (from / to consist pairs), e.g. when a train takes another's run.
- **Business logic**: adds from / to pairs to a swap list (up to 20); checks each consist and its cars (incidents, in
  service); checks the user's access; reverses trains where the reverse flag is set (car by car, orientation marks);
  then swaps them.
- **Backend programs**: VHTS2A2, VHTS2A3, VHTS1A9, VHINC1B, VHMT016, VHTSX (the swap), VH01A02 (access).
- **Kept as it was**: the reversal order of the middle car depends on train size; the chain check always answers "NO".
- **Old files**: `MRSVehicleConsist/VHTS01I.egl` (378) + Connections (320); RUIFunctions (~1,922).
- **New files**: `rules/consist/SwapRules.java` (690); `domain/consist/ConsistMaintenanceService.java` (swap part);
  helpers `rules/consist/{Mem, Layout, ConsistLayouts, Calls, MenuAccess, Dates}.java`.

---

## Still to rewrite (10 screens)

These still run their old statement groups inside the middleware through the EGL engine.

| Screen | Used for | Old files (in `MARIS_RUI/EGLSource/`) |
|---|---|---|
| VHCF01I | Car configuration: the components on a car, list and update (about 10,500 lines) | `MRSConfigureTracking/VHCF01I.egl` + Connections + RUIFunctions |
| VHYT08I | Yard detail inquiry: a yard track of 30 car positions and its actions (about 12,700 lines) | `MRSYardTracking/VHYT08I.egl` + Connections + RUIFunctions |
| VHYT11I | Yard detail update / car move (about 12,700 lines) | `MRSYardTracking/VHYT11I.egl` + Connections + RUIFunctions |
| VHSC01I | Split a train into two | `MRSVehicleConsist/VHSC01I.egl` + Connections + RUIFunctions |
| VHCC01I | Change a consist's cars | `MRSVehicleConsist/VHCC01I.egl` + ... |
| VHCT01I | Clear a train | `MRSVehicleConsist/VHCT01I.egl` + ... |
| VHMT01I | Make a train | `MRSVehicleConsist/VHMT01I.egl` + ... |
| VHLT01I | Pseudo train lay-up | `MRSVehicleConsist/VHLT01I.egl` + ... |
| VHTR01I | Pseudo train reconfigure | `MRSVehicleConsist/VHTR01I.egl` + ... |
| VHCM01I | Combine trains (the largest) | `MRSVehicleConsist/VHCM01I.egl` + ... |

The full status, including the other old-code dependencies still to remove, is in `docs/ENGINE_REMOVAL_STATUS.md`.
