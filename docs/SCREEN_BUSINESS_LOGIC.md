# Old screen business logic: what it does, where it was, where it is now

This guide lists, screen by screen, the business logic the old MARIS screens held, what each old file contains, and the
Java that replaces it in the middleware. Status as of 2 Dec 2026: all 31 screens are rewritten, plus the shop administration maps and the main menu.
The shipped application no longer contains the old screen code; it is kept under `src/test` only, as the reference.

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

## Main menu and sign-on

### MRS00I Main menu (with the Common Security Part AFCX6I)

- **Used for**: after sign-on, showing which applications the group may open, and opening the group's own menu.
- **Business logic**: the Common Security Part looks up the group's access (program AFCX6A) for the main menu's GUI
  name; MRS00IS-CHK_ACCESS enables, disables or hides each application button from that answer; MRS00IS-MAIN_GUI opens
  the menu the group's menu type names and, for some menu types, disables the whole main menu so only that menu is
  left. It also passes down to the menus whether Change Incident, PM Scheduling and Change Yard are on. When the
  lookup fails, the message box shows the code as the old window built it.
- **Backend programs**: AFCX6A (access of the group).
- **Old files**: `MRSMainMenu/MRS00I.egl` (246) + `MRS00IConnections.egl` (1,266); `MRSCommonCode/AFCX6I.egl` +
  Connections; RUIFunctions (MRS00IS-CHK_ACCESS, MRS00IS-MAIN_GUI).
- **New files**: `rules/mainmenu/MainMenuRules.java` (348); `domain/auth/MainMenuService.java` (91);
  `api/auth/MainMenuController.java` (`GET /api/v1/auth/main-menu`); test `MainMenuDifferentialTest.java` (50 scenarios,
  all match). The UI's side bar, menus and search now take access from this API, not from a fixed role list.

### MRS02I Sign-on

- **Used for**: signing on with a user group and password.
- **Business logic** (MRS02IS-CHECK_ID): calls MRS02A; URC 0 or 4 means the lookup worked; the group must exist
  (else WS00I003) and the password must match (else WS00I002), each with the group as the insert; any other answer
  shows the program's own message.
- **New files**: `domain/auth/SignonService.java` (already Java before this work; nothing of the old screen runs).
- **Differences from the old window, for a decision**: upper-casing is the same (the old fields had caseRule "upper").
  Different: the new service also trims spaces around the group; the old window's terminal id field is not asked (the
  terminal id is the setting `maris.engine.terminal-id`); the API returns the group's menu name and the UI opens the
  main menu, instead of the window starting AFC01I, WS01I or MRS00I itself; a failed program call becomes an error
  answer of the API rather than a message box.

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

### VHYT10I / VHYT95I Shop administration maps (Hayward and Richmond shops)

- **Used for**: seeing the shop's cars on its tracks and spots, and moving a car with two clicks: the first click picks
  the car, the second the place it goes to; then the shop car move (VHYT03I) opens.
- **Business logic**: the opening step and the map load (car label: "$" when SOFTVER is longer than one character,
  the orientation first when it is the row's own left end; colour by home yard); each spot's click group (which spots
  can be clicked, what the first and second click remember and pass on); Print passes the report name and yard.
- **Backend programs**: VHYT08C (Hayward car types), VHYT04A (Hayward cars), VHYT95A (Richmond cars).
- **Old files**: `MRSYardTracking/VHYT10I.egl` (1,232) + Connections (2,082); `VHYT95I.egl` (1,002) + Connections (1,546).
- **New files**: `rules/yardtracking/ShopAdminRules.java` (683); `domain/yardtracking/YardTrackingShopAdminService.java`
  (160); `YardTrackingShopAdminData.java` (tracks, spots, colours and texts as constants); test
  `YardTrackingShopAdminDifferentialTest.java` (17 scenarios, all match).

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

### VHYT08I Yard detail inquiry

- **Used for**: looking at one yard track: up to 30 car positions per page, each car with its train, orientation and
  status colour; from there the user marks cars and changes a car's reason, fixes the order, moves cars or moves a
  train to another yard.
- **Business logic**:
  - Opening: reads the yard and track names, the move-to locations, the tracks whose order can be fixed, each car
    type's left / right orientation marks, the cars on the track, the user group's yard, and which of Move Yard, Move
    Car and Fix Order the group may use.
  - The page shows positions 1 to 30 with their numbers; Next shows the next 30. Long T-95 tracks are paged from row 1.
  - Clicking a position marks the car (yellow) or unmarks it.
  - Change Reason: takes the car marked last and opens the reason screen (VHYT06I).
  - Fix Order: takes the car marked last and its position and opens VHYT14I.
  - Move Car: checks the cars marked (from car, to car) and moves them.
  - Move Yard: the same checks, then only trains on T-95 may move to another yard (opens VHIC03I).
- **Backend programs**: VHYT08B (yard and track names), VHYT08F (move-to locations), VHYT08H (tracks whose order can
  be fixed), VHYT08C (orientation marks), VHYT08A (cars on the track), VHYT08D (the user group's yard), VH01A02
  (button access), VHYT08G (moves the cars).
- **Kept as it was**: Change Reason on position 27 takes the car of position 2 (copy-paste slip); a GO / USABLE car with
  an open train incident is shown red; on a long track that is not T-95 the first page starts at row 0 (shown empty);
  two look-ups and the move are not checked for a failed call; the move checks read a click count this screen never
  sets.
- **Old files**: `MRSYardTracking/Vhyt08i.egl` (2,139) + `Vhyt08iConnections.egl` (2,226); RUIFunctions (~12,777).
- **New files**: `rules/yardtracking/TrackWindow.java` (429, shared with VHYT11I), `TrackRules.java` (468), helpers
  `rules/yardtracking/{Mem, Layout, TrackLayouts, Calls}.java`; `domain/yardtracking/YardTrackingTrackService.java` (227);
  test `YardTrackingTrackDifferentialTest.java` (167).

### VHYT11I Yard detail update / car move (with VHYT05I Hayward map clicks)

- **Used for**: moving cars on and between yard tracks, opened from the yard maps with a yard, a track and the
  positions clicked there; also reversing cars, making a pseudo train, fixing order and changing orientation.
- **Business logic**:
  - Opening: as VHYT08I (yard, track, orientation marks, cars, button access), plus the "Move to" tracks; positions
    past the track's maximum car count are disabled.
  - Clicking positions marks / unmarks cars; Next pages on.
  - Move: takes the marked range of cars; checks whether they belong to more than one train and which pseudo trains the
    move would split; trains kept whole are moved straight away; for split ones the user is asked whether to un-make
    the pseudo train(s): Yes moves, No clears.
  - Reverse: checks the range of cars and reverses them.
  - Pseudo MT: 2 to 10 cars open the pseudo train screen (VHYT12I).
  - Fix Order and Orientation: the car marked last opens VHYT14I / VHYT13I.
  - Mve Yrd: only trains on T-95 may move to another yard (opens VHIC03I).
  - Hayward map (VHYT05I): three clicks on car spots (from car, to car, to track), or one click on a track button or the
    pseudo track, decide which track and cars the car move window opens on.
- **Backend programs**: VHYT08B, VHYT08C, VHYT08A, VH01A02 (as VHYT08I), VHYT11A ("Move to" tracks), VHYT11C (pseudo
  trains the move would split), VHYT11B (moves the cars), VHYT11F (reverses the cars). The Hayward map's cars come from
  VHYT07A; the click groups call nothing.
- **Kept as it was**: Move calls the pseudo train check whatever the earlier checks found; unmarking position 14 checks
  and repaints position 13; some positions read the wrong car's marks (position 16 on T-95 ignores D and E cars' right
  marks, position 19's colour check reads car 1); a short track is loaded twice; Orientation sends the button number,
  not the position number; Move Yard passes a train number that is never filled; from 100 "Move to" tracks on the old
  screen never finishes (the Java stops with an error). Hayward: track "T-2A" resets track T23's click instead of its
  own.
- **Old files**: `MRSYardTracking/VHYT11I.egl` (2,246) + `VHYT11IConnections.egl` (2,308); RUIFunctions (~12,693);
  VHYT05I's click groups in RUIFunctions (~1,384; the map screen is `VHYT05I.egl` (5,348) + Connections (5,914)).
- **New files**: `rules/yardtracking/MoveRules.java` (688), `HaywardRules.java` (99), shared `TrackWindow.java` (429);
  `domain/yardtracking/YardTrackingMoveService.java` (248), `YardTrackingHaywardService.java` (263); tests
  `YardTrackingMoveDifferentialTest.java` (192), `YardTrackingHaywardDifferentialTest.java` (109).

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

### VHCF01I Car configuration

- **Used for**: a car's configuration: its two trucks (X and Y) and, on each, the axles, traction motors, brake discs,
  bearings, gear boxes and wheels, with their serial numbers and measurements. The user lists a car, chooses an action
  and presses Update to add trucks to a bare car, take parts off, put parts on, or record new geometry readings.
- **Business logic**:
  - Opening and Clear: reads which parts of the screen the user group may use; Clear empties the screen.
  - Choosing an action decides which boxes can be edited (e.g. SERIAL ON opens the empty positions).
  - List: checks the car; reads its trucks and, per truck, the axles, motors, discs, wheels and their measurements;
    "No data found" when the car has none. Typing a truck serial reads that truck and its axles; clicking a part's
    serial button highlights it.
  - Update first needs the employee number and the shop location. Then:
    - a car without trucks (ADD): nothing may be blank; disc, motor and wheel readings must be within the ranges from
      the measurement table; every truck, axle, disc, motor, gear box, bearing and wheel serial is checked (not
      scrapped, not already on another car or truck, already noted as an exception); then the trucks are built and the
      car is listed again;
    - SERIAL OFF: the highlighted parts come off (with nothing highlighted it only says so);
    - SERIAL ON: the typed serials are checked the same way and put on (a typed truck serial puts the whole truck on);
    - GEOMETRY DATA: each reading that changed since List is checked against its range (flanges must also end in .0 or
      .5); if all are fine, one update per changed reading, then "BUILT/ADDED".
  - Errors are collected into up to 10 message lines; serials found elsewhere can be written as exception rows.
- **Backend programs**: VH01A02 (screen access), VHCF01A (car check), VHCF01B (trucks and parts), VHCF01C (part
  details), VHCF01W / VHCF01X (a typed truck and its axles), VHCF01D (where a serial is now), VHCF01H / VHCF01J (wheels),
  VHCF01K / VHCF01L (gear boxes), VHCF01M / VHCF01N (bearings), VHCF01P (measurement ranges), VHCF01Q (exception rows),
  VHCF01F (builds the trucks for ADD), VHCF01S (takes parts off), VHCF01T (puts parts on), VHCF01Y (puts a truck on),
  VHCF01U (writes a geometry reading), VHCF01G (yard list, read but never shown).
- **Kept as it was** (many small ones, all listed in the class comments; the main ones):
  - a disc piston reading out of range is checked against the piston range but the message shows the anvil range;
  - the motor and wheel readings are only checked when no earlier error was found; the discs always;
  - an action the screen does not offer ("AXLE, MOTOR, DISC - SERIAL ON") is tested in several checks, so those checks
    never run (or always run);
  - geometry keeps only 36 changed readings though up to 48 can change, and every reading sent gets the equipment type
    of the last one;
  - several copy-paste slips between the copies for axles / motors / discs 1 to 4 (e.g. axle 4's exception sets axle
    3's flag, axle 3 is compared with axle 2's saved serial, motor 2 is marked "SURV" where the others are "INCP").
- **Old files**: `MRSConfigureTracking/VHCF01I.egl` (2,325) + `VHCF01IConnections.egl` (2,090); RUIFunctions (~11,410,
  131 statement groups).
- **New files** (`rules/config/`): `CarConfigRules.java` (141, the screen as a whole), `CarScreen.java` (544, the
  records and how the groups were wired), `CarListGroups.java` (619, open, Clear, action, List), `CarClickGroups.java`
  (259, serial buttons, a truck typed), `CarCommonGroups.java` (198, shared steps and SERIAL OFF),
  `CarAxleCheckGroups.java` (502, axle and disc checks), `CarPartCheckGroups.java` (487, motor, gear box, bearing, wheel
  checks), `CarAddGroups.java` (470, Update and ADD), `CarOnGroups.java` (552, SERIAL ON), `CarGeometryGroups.java` (227,
  GEOMETRY DATA), `CarMem.java` (576), `CarLayout.java` (98), `CarLayouts.java` (209); service
  `domain/configtracking/ConfigTrackingCarService.java` (117); tests (`domain/configtracking/`)
  `ConfigTrackingCarDifferentialTest.java` (127, List), `ConfigTrackingCarAddDifferentialTest.java` (74),
  `ConfigTrackingCarOffDifferentialTest.java` (33), `ConfigTrackingCarOnDifferentialTest.java` (160),
  `ConfigTrackingCarGeometryDifferentialTest.java` (127).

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

### VHSC01I Split consist

- **Used for**: splitting a train in service into two trains (left and right) at a chosen car.
- **Business logic**:
  - Opening: works out the revenue date (before 03:00 the one VHMT016 gives, else today); Update is off.
  - Consist typed: looks the consist up; if it can be split, lists its cars with their orientation marks, gets its
    highest dash number, and switches on the split buttons between the cars.
  - Split button: checks the two cars either side of the split; the cars after it become the right train (a second
    click puts them back). Each half is turned round, car by car, when the backend says that train runs reversed.
  - Update: checks the user's access; the left and right train numbers must exist and not be in service (unless one is
    the train being split); checks the split time and location; marks a half "CAR" when one of its cars is NO GO; then
    splits the train and clears the screen, or says why it did not split.
- **Backend programs**: VHMT016 (revenue date), VHXCONB (the consist and its cars), VHTS1A9 (highest dash number),
  VHTS2A3 (orientation codes), VHSC2A1 (the cars either side of the split), VHSC2A2 (is each half reversed?), VHTS2A2
  (a car's type, for turning it round), VHSCY (left / right train exists, in service?), VHCI01B (car NO GO?), VHSCX
  (the split), VH01A02 (access).
- **Kept as it was**: a 3-car half turns its middle car last (train swap turns it second); a 5-car left half's middle
  car gets car 1's marks; car 10's right mark is checked with car 1's orientation; the screen clears after Update
  whether the split went through or not; the dash box keeps what it last showed and the next look-up uses it.
- **Old files**: `MRSVehicleConsist/VHSC01I.egl` (712) + `VHSC01IConnections.egl` (614); RUIFunctions (~2,883).
- **New files**: `rules/consist/SplitRules.java` (941), `Revenue.java` (60, revenue date and turning a car, shared with
  VHTS01I), `Screen.java` (218, the boxes and field events, shared by the consist screens); the old records' layouts in
  `ConsistLayouts.java` (3,320, shared); `domain/consist/ConsistMaintenanceService.java` (308, split part); test
  `SplitConsistDifferentialTest.java` (179).

### VHCC01I Change consist

- **Used for**: changing the cars of a train in service.
- **Business logic**:
  - Opening: gets the revenue date and today's date.
  - Consist typed: the consist must be numeric and in service; its cars are listed in order with the in-service date
    and time, and the ten new-car boxes are opened.
  - Update: checks access; re-reads the consist; the new train needs a first car and at least two cars; each new car
    must exist, be numeric, not duplicated, not NO GO, be at the same location and not in another train; the first car
    must be A2/C1/C2/D1/L1, the last A1/A2/C1/C2/D1/L1 (C1/C2/D1/L1 with ATO), the middle ones B1/B2/C1/C2/D1/E1/K1/
    K2/L1/M1; then the consist is checked again for changes, changed, and logged ("configuration changed").
  - Messages are built per car and per consist in one message box.
- **Backend programs**: VHXREVC (revenue date), VHCC011 (the consist and its cars), VHCC016 (re-reads the consist),
  VHMT014 (the new cars' type, state, location), VHCC015 (re-check that the consist has not changed), VHCC013 (changes
  the consist), VHCC014 (also when the train has an ICS in-service date), VHCC017 (log), VH01A02 (access).
- **Kept as it was**: a car in another train is reported as "Loc Not Same", and that and "Not Serviceable" carry the
  first new car's number; a wrong-type middle car 5 raises car 1's type error; the first car is not checked for
  duplicates; car 10's "must be numeric" reads "Car 1  Must Be Numeric"; a non-numeric consist gets "CONSIST NUMBER
  CANNOT BE BLANK"; VHCC014 is sent VHCC016's consist number; some failed re-checks stop Update with no message.
- **Old files**: `MRSVehicleConsist/VHCC01I.egl` (1,092) + `VHCC01IConnections.egl` (1,317); RUIFunctions (~3,446).
- **New files**: `rules/consist/ChangeConsistRules.java` (911); `domain/consist/ConsistMaintenanceService.java` (change
  part); test `ChangeConsistDifferentialTest.java` (204).

### VHCT01I Clear train

- **Used for**: taking a train out of service at a yard, station or storage track at the time typed.
- **Business logic**:
  - Clear Train checks access, then: the time (hours 00-23, minutes 00-59; HHMM or HH.MM.SS), the yard (a yard,
    else a station, else a storage track from the vehicle menu's tables), the made-in-error flag (Y / N), and the
    consist (must be in service).
  - Out of service must not be before in service (hours 00-02 count as 24-26).
  - A train with open trouble (status CAR / CON) or open train incidents asks whether to go on; open car incidents
    ask too.
  - Works out the run time and, per car, the run time, split hours, break-in hours, cumulative hours and hours since the
    last PM; updates the cars' states (a car in ERROR goes back to its previous state), incidents and defects.
  - Clears the train with its cars, history and states, then tells the CICS side once per NO GO car; the success
    message gives the train, the yard and the run time.
- **Backend programs**: VH01A01 (menu tables), VH01A02 (access), VHXREVC (revenue date), VHCT011 (the consist),
  VHCT014 (train incidents), VHCT015 (the cars and their service history), VHCT013 (open car incidents), VHCT016 /
  VHCT017 (a car's open incident, its update), VHCT019 / VHCT018 (a car's defects, their update), VHCT012 (clears the
  train), VHCT01A (message to the CICS side).
- **Kept as it was**: when the train has open car incidents the old screen loops for ever (the Java stops with an
  error), so the "car has open incident" question is almost never reached; the "dates not same" message never shows;
  car 4's warranty check reads car 1's flag; a time typed as HH:MM:SS is "not numeric"; "no room on the pseudo track"
  is never shown; the success message cuts the yard to 3 characters.
- **Old files**: `MRSVehicleConsist/VHCT01I.egl` (423) + `VHCT01IConnections.egl` (748); RUIFunctions (~3,339).
- **New files**: `rules/consist/ClearTrainRules.java` (1,186); `domain/consist/ConsistMaintenanceService.java` (clear
  part); test `ClearTrainDifferentialTest.java` (255).

### VHMT01I Make train

- **Used for**: putting a train in service: a consist number, the in-service date and time, and up to 10 cars.
- **Business logic**:
  - Opening: the revenue date as the in-service date, the time 15 minutes on.
  - Consist typed: if it is a pseudo train in the yard, its cars and orientations are filled in.
  - Create checks access; the consist must be 100-999; the time must be numeric and valid; the cars must exist, be
    numeric, not duplicated, not NO GO; the first car A2/C1/C2/D1/L1, the last the same (A1 also allowed for car 9 or
    10), the middle ones B1/B2/C1/C2/D1/E1/K1/K2/L1/M1 (cab cars C1/C2/D1/L1 need ATO); cars 2-10 must have the first
    car's software version and location.
  - Then: a consist out of service or swapped is put back in service, a new one is added (next dash number).
- **Backend programs**: VHMT016 (revenue date), VHMT015 (pseudo train's cars), VHMT011 (the consist's status), VHMT014
  (the cars' type, state, location, version), VHMT013 (back in service), VHMT012 (new consist), VH01A02 (access).
- **Kept as it was**: a time typed with a colon ("10:30") is "TIME INSERVICE SHOULD BE NUMERIC"; a car in another
  train is reported as "Loc Not Same"; "Loc Not Same", "Not Serviceable" and "Soft_ver Not Same" carry the first car's
  number; the first car is not checked for duplicates, version or location; car 10's "must be numeric" reads "Car 1";
  some failed look-ups show nothing.
- **Old files**: `MRSVehicleConsist/VHMT01I.egl` (1,056) + `VHMT01IConnections.egl` (1,309); RUIFunctions (~4,067).
- **New files**: `rules/consist/MakeTrainRules.java` (934); `domain/consist/ConsistMaintenanceService.java` (make
  part); test `MakeTrainDifferentialTest.java` (176).

### VHCM01I Combine trains

- **Used for**: joining two trains into one: the train to add goes before (B) or after (A) the combine train.
- **Business logic**:
  - Opening and Clear: the time and revenue date; Combine is off.
  - Listing: the combine train must be in service; the train to add is 100-999 and not the same train, in service or
    a pseudo train in the yard; a train with open incidents is reported; "A" or "B" only; at most 10 cars in all.
  - Combine checks access; reads both trains again ("Train Configuration has been changed, Updates NOT made" if they
    changed); checks the new train number, the out-of-service time against each train's in-service time, and the
    combine location (one of VHCM017's); no A1/A2 car in the middle; cab cars need ATO; no car with a train incident.
  - Works out each car's hours (run time, split hours, break-in, cumulative, since last PM) and combines the trains.
- **Backend programs**: VHCM017 (combine locations), VHCM011 (a train's status), VHCM012 (train incidents), VHCM013
  (cars and service history), VHCM014 (a yard train's cars), VHCM018 (both trains re-read), VHCM016 (yard train still
  there?), VHCM015 (the combine), VH01A02 (access).
- **Kept as it was**: after one train with incidents the screen stops before the second train until it is closed; a
  train not found says "-CONSIST MUST BE > 99"; a new train that is CAR / CON or not found gets no message; "No room on
  the Pseudo Track" is never shown; car 4's warranty check reads car 1's flag; cars 2-9 are only fully checked when they
  are an end car; with the train in front, car 10's history is not copied.
- **Old files**: `MRSVehicleConsist/VHCM01I.egl` (807) + `VHCM01IConnections.egl` (698); RUIFunctions (~11,100).
- **New files**: `rules/consist/CombineTrainRules.java` (2,012); `domain/consist/ConsistMaintenanceService.java`
  (combine part); test `CombineTrainDifferentialTest.java` (187).

### VHLT01I Lay up a train

- **Used for**: laying up a train in service on a yard's transfer / storage track (making it a pseudo train).
- **Business logic**:
  - Opening: the yards the user group may use and its default yard; a yard's storage tracks; the revenue date and the
    current time as the time out of service.
  - Train typed: only a train in service, without NO GO or USABLE cars and not already a pseudo train ("Cannot create
    pseudo train NO GO cars present", "Pseudo Train ... already exists at: ...").
  - Lay-up: checks the time, the yard and the track; the consist (100-999, in service); then takes the train out of
    service as Clear Train does (train incidents, cars, car incidents, hours per car, incidents and defects updated),
    writes it, and tells the CICS side. Message: "TRAIN ... SUCCESSFULLY LAYUP TO ... RUN TIME hh:mm".
- **Backend programs**: VHLT010 (yards), VHLT020 (default yard), VHLT011 (tracks), VHXREVC (revenue date), VHTR012
  (current time), VHLT009 / VHLT021 / VHLT022 (train check, NO GO cars, already a pseudo train), VHLT014 (train
  incidents), VHLT015 (cars and history), VHLT013 (car incidents), VHLT016 / VHLT017 (car incident, update), VHLT019 /
  VHLT018 (defects, update), VHLT012 (writes the lay-up), VHLT01A (message to the CICS side).
- **Kept as it was**: a train with incidents is not refused and nothing is asked; with car incidents the old screen
  loops for ever (the Java stops with an error); car 4's warranty check reads car 1's flag; "No room on the Pseudo
  Track" is never shown; the yard in the success message is cut to 3 characters.
- **Old files**: `MRSVehicleConsist/VHLT01I.egl` (198) + `VHLT01IConnections.egl` (496); RUIFunctions (~3,326).
- **New files**: `rules/consist/LayUpRules.java` (388), `LayUpCore.java` (933, the steps shared with VHTR01I),
  `Logic.java` (139, how the screen ran its groups, shared); `domain/consist/ConsistLayUpService.java` (106); test
  `LayUpDifferentialTest.java` (160).

### VHTR01I Reconfigure a train (with VHTR02I confirmation)

- **Used for**: changing a train in service: Build-Up joins it with a pseudo train; Service Reduction splits cars off.
- **Business logic**:
  - Opening: as lay-up (yards, tracks, revenue date, time); choose Build-Up or Service Reduction.
  - Train typed (100-999): an in-service train, or one with a car incident, has its cars listed with orientation; a
    train with a train incident "CANNOT BE RECONFIGURED".
  - Build-Up: the pseudo train must exist and be at the same yard.
  - Service Reduction: the split buttons check the two cars either side; each new train needs at least 2 cars; the left
    and right numbers must be 100-999, and a number other than the train's must not already be a pseudo train.
  - Reconfigure: checks the time, yard and track, and each new train's cars (no NO GO); then asks for confirmation
    (VHTR02I). Yes takes the train out of service as lay-up does and writes the new trains.
- **Backend programs**: VHTR011 (the train), VHTS2A3 (orientation codes), VHTR014 (the pseudo train), VHSC2A1 (the
  cars either side of a split), VHTR013 (number already a pseudo train?), VHTR015 (new trains' cars), VHTR016 (writes
  the reconfiguration), VHLT010 / VHLT011 / VHLT013 to VHLT019, VHXREVC, VHTR012 (shared with lay-up), VHTR01A (message
  to the CICS side).
- **Kept as it was**: the train incident message comes back each time the messages are shown; a split past the train's
  end passes the "at least 2 cars" check; at car positions 3 and 4 the left train's states end up in the right one;
  the Build-Up messages show "xxx" instead of the number; the pseudo train's yard is compared with the yard chosen in
  the drop-down only; the lay-up oddities above.
- **Decision for BART / the team**: a Service Reduction split through the API always stops at "Left consist not
  numeric", because the screen never fills the left consist field that is checked (LEFT-CON-NO-X). The old screen does
  the same, so it was kept.
- **Old files**: `MRSVehicleConsist/VHTR01I.egl` (898) + `VHTR01IConnections.egl` (810); `VHTR02I.egl` (68) +
  Connections (56); RUIFunctions (~5,401).
- **New files**: `rules/consist/ReconfigureRules.java` (765), shared `LayUpCore.java` (933) and `Logic.java` (139);
  `domain/consist/ConsistReconfigureService.java` (147); test `ReconfigureDifferentialTest.java` (262).

---

All 31 screens now run on Java rules. Each is checked against the old screen code (kept as a test reference) by its
`*DifferentialTest`. From VHCF01I onwards the testing is lighter: fixed scenarios against the old screen, about 20
random runs for the screens that write data, and no deliberate breaks (a few were still run on VHCF01I, VHYT08I /
VHYT11I and VHSC01I).

The full status is in `docs/ENGINE_REMOVAL_STATUS.md`. A guard test (`NoOldScreenLogicInMainTest`) fails the build if
the old screen engine or its screen files come back into the application.
