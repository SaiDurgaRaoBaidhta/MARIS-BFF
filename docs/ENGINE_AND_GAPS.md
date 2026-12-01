# Why some old programs are called "through the engine", and what we can do about it

This explains three numbers from `OLD_BACKEND_COVERAGE.md` and the options for each.

| Old programs | Count | Short reason |
|---|---:|---|
| Called through the engine | **188** | Their screens have thousands of lines of rules. We run those rules as they are instead of retyping them in Java. |
| Reached only through a screen not rebuilt | **1** | AFCX6I (security check) has no new page. Nothing in the app opens it on its own. |
| Not called at all | **22** | 11 are lookups the new pages don't need. 11 are actions the new pages don't offer yet (decision needed). |

---

## 1. The 188: "through the engine"

### First, an important point: these screens DO have proper APIs

All the screens involved are rebuilt and have **their own clean REST APIs**, and React calls them like any other. Examples: `POST /api/v1/consist/combine`, `POST /api/v1/consist/lay-up`, `POST /api/v1/yard-tracking/car-moves/actions`. They're listed in `API_REFERENCE.md`.

The difference is only **inside the middleware**: in how the API decides which old programs to call, in what order, and with what data.

```text
                         ┌──────────── inside the middleware ─────────────┐
React ──► clean API ──►  │ "direct":  hand-written Java rules              │ ──► old backend program (Tomcat EGL REST) ──► Oracle
                         │ "engine":  the old screen's own EGL rules, run  │ ──► the SAME old backend program, the SAME way
                         └─────────────────────────────────────────────────┘
```

**In both cases the old backend programs are called the same way:** through the middleware's legacy layer, as REST calls to the existing Tomcat EGL services. The engine never talks to the database and never skips the backend. "Through the engine" only means **the decisions between the calls** are made by the old screen's rule code, run as-is, instead of by Java we wrote by hand.

### Why we did it this way for these screens

Most screens are simple: "check the input, call one or two programs, show the answer". For those we wrote the rules by hand in Java. That's the 427 "direct" programs.

About 30 screens are different. Their logic is long chains of checks, record moves and arithmetic, written field by field in the old EGL. The middleware's own source comments give the sizes:

- **Vehicle tracking change incident (VHCI02I):** seven actions over about **2,700 lines** of checks and record moves.
- **Pseudo train lay-up (VHLT01I) and reconfigure (VHTR01I):** about **1,700 lines** each.
- **Daily vehicle status (VHDVS1I):** adds 50 rows of counts into 9 tables over about **1,700 lines**.
- **Yard location status (VHYT26I):** about **600 lines** of counting.
- **Consist screens** (make, combine, clear, swap, split, change train) and **yard track screens** (30 car positions, move, fix order, orientation): long chains of checks wired together button by button.

Retyping these by hand in Java has three problems:

1. **Risk of changing behaviour.** One missed condition among thousands of lines and a train is made, split or laid up differently than before. These screens **write** to MARIS (consists, car locations, incidents), so a mistake changes live data.
2. **Proof.** With the engine, the rules are the old ones, so the new API behaves like the old screen by construction. The parity tests (e.g. `ConsistMaintenanceParityTest`, `ConsistLayUpParityTest`, `ConsistReconfigureParityTest`) confirm it.
3. **Time.** Retyping and proving these screens would have taken weeks. The engine already existed, because it runs every old screen live.

### Which screens, and how many old programs each reaches through the engine

Some programs are used by more than one screen, so this column adds up to more than 188.

| Old screen | What it is | Programs through the engine | Programs called directly |
|---|---|---:|---:|
| VHCF01I | Vehicle Component / Configuration Tracking Inventory - 02-20-2006 | 21 | 1 |
| VHTR01I | Pseudo Train Reconfigure | 20 | 1 |
| VHCM01I | Combine Train | 18 | 1 |
| VHLT01I | Pseudo Train Lay-up Screen | 16 | 1 |
| VHCF06I | Secondary Repair - Axle Configuration | 16 | 1 |
| VHYT34I | Make/Break Overrides | 13 | 1 |
| VHCT01I | Clear Train | 10 | 2 |
| VHSC01I | Split Consist | 9 | 3 |
| VHYT24I | Yard Tracking Inventory Report | 9 | 1 |
| VHTS01I | Train Swap | 8 | 3 |
| VHYT03I | Vehicle Shop Location Change | 8 | 0 |
| VHYT11I | Yard Detail Update | 8 | 2 |
| VHCC01I | Change Consist | 7 | 2 |
| VHYT13I | Change Orientation | 7 | 0 |
| VHYT08I | Yard Detail Inquiry | 7 | 2 |
| VHMT01I | Make Train | 6 | 1 |
| VHCF35I | Truck Build GUI V1 08-29-2008 CGJ | 6 | 0 |
| VHCF37I | Truck Rebuilt View GUI | 6 | 0 |
| VHCF21I | ADD/SCRAP COMPONENT | 5 | 0 |
| VHYT14I | Fix Order for Cars | 5 | 1 |
| VHYT31I | SHOP ACTIVITY | 4 | 0 |
| VHYT32I | REASON OUT OF SERVICE - DETAIL or SUMMARY | 4 | 0 |
| VHCI02I | Vehicle Tracking Change Incident | 3 | 25 |
| VHYT12I | PSEUDO MAKE TRAIN | 3 | 2 |
| VHYT54I | Force Clear 08-04 | 3 | 0 |
| VHYT26I | VHYT26I | 3 | 1 |
| VHDVS1I | Daily Vehicle Status | 3 | 0 |
| VHCY01I | Change Yard | 2 | 4 |
| VHYT52I | Pseudo Correction | 2 | 0 |
| VHYT23I | Shop Activity Report | 1 | 1 |
| VHYT22I | Yard Tracking SVHV Report | 1 | 1 |
### Can we write direct APIs for these instead?

**Yes, it can be done.** Each of these screens would get hand-written Java rules, like the other screens. The React pages and the API addresses would not change at all; only the inside of the middleware changes.

| | Keep the engine (today) | Rewrite as direct Java |
|---|---|---|
| Old backend programs called | The same ones, the same way | The same ones, the same way |
| Behaviour matches the old screen | Yes, by construction (it is the old code) | Only as good as the translation, so every screen needs parity tests against the old one |
| Readability / later changes | Rules stay in EGL form; changing a rule means understanding the EGL | Plain Java; easier for a Java developer to read and change |
| Needs the old screen definitions at run time | Yes (`egl-screens` resources bundled in the middleware) | No |
| Speed | The rules are interpreted, but the time goes almost entirely into the backend calls, so no visible difference | About the same |
| Effort | Done | Several weeks for the ~30 screens (the largest five: combine train, yard detail update, yard detail inquiry, car configuration, pseudo train reconfigure) |
| Risk | Low (proven by parity tests) | Medium: these screens write consists, locations and incidents |

**My recommendation: keep the engine for now.** It doesn't stop the old backend being called directly, and it's the safest way to keep the old behaviour. Rewrite a screen as direct Java only when there's a reason to:
- the business wants to change that screen's rules;
- the old EGL screen definitions are to be removed from the middleware;
- or the team wants that module fully in Java.

If you do want it, the safe order is smallest first (VHYT22I, VHYT23I, VHYT52I, VHYT54I, VHCY01I, VHDVS1I, ...) and the big consist / yard track screens last. Each screen keeps its current parity test, and the rewrite is done only when that test still passes.

---

## 2. The 1: AFCX6A (security check, old screen AFCX6I)

- **What it is:** AFCX6I is the old "Security Application" screen. It reads a user group's access (program AFCX6A, function AFCX6IS-GET_ACCESS).
- **Why it isn't called:** we didn't rebuild AFCX6I as a page; it's one of the screens that still runs live through the engine. The new APIs check access another way: each rebuilt screen asks **VH01A02**, the access list program, the same way the old screens did when they opened.
- **Can we write a direct API?** Yes, easily. It's one read-only program: `GET /api/v1/security/access?group=...` calling AFCX6A, plus a simple page if the old screen is needed. About half a day, with an API test and a parity test.

---

## 3. The 22 not called at all

All 22 belong to screens we **did** rebuild. The new page either does that step another way or doesn't offer that action.

### 11 that need no API (no loss)

These are start-up lookups or checks whose result the new page doesn't use. Adding APIs for them would add calls nobody reads.

| Program | Old screen | What it did | Why not needed |
|---|---|---|---|
| VHSV07A, VHSV07B, VHSV07C | VHSV07I car status inquiry | Read the system date / time to show on the screen | Display only; the new page doesn't show it |
| VHSR03C | VHSR03I labor detail | Shift list | The new labor page doesn't ask for a shift |
| VHSRWEL | VHSR03I labor detail | Work element codes | Not used by the new labor page |
| VHCCS5B | VHCCS05I message detail | Yard list | The new page gets its lists from VHCCS5C (options API) |
| VHCCS5E | VHCCS05I message detail | Scanner ID list | The new page has no scanner drop-down (it would come back with the Add action, VHCCS5D below) |
| VHCWA2 | VHCWA2I consist wash | Consist history cars, as a check | The new API checks the consist with VHCWA5 / VHCWA3 |
| VHVM13C | VHVM13I car event report | Tracking events for the choices | The new report options use VHVM13B |
| WS15A15 | WS17I wayside stock | Stock number lookup | The new stock search uses WS17A05 |

If these lookups need to come back, they can each be added to the existing API in an hour or two.

### 11 that need a decision, and an API to be written if the answer is "yes"

| Program | Old screen | What is missing | Writes data? | API to add if needed |
|---|---|---|---|---|
| **AFC5304** | VHVM10I consist status | The incident status history row (mrs_incd_stat_hst) written when a consist is modified | Yes | Add the AFC5304 call to `POST /vehicle-maintenance/consist-status/update`, after VHVM10C, as the old screen did |
| **VHINCXB** | VHINC10I vehicle incident maintenance | The update of the consist record (mrs_con) when an incident is stored | Yes | Add the VHINCXB call to the incident maintenance API, where VHINC10IS-STORE-DB called it |
| **VHCCS4B** | VHCCS04I messages received | Delete a received ICS message | Yes | `POST /tables-2/messages/delete` |
| **VHCCS5D** | VHCCS05I message detail | Add a received ICS message (Save in ADD mode) | Yes | `POST /tables-2/messages` (with VHCCS5E for the scanner list) |
| **VHCCS6B** | VHCCS06I message cars | Add a car to a message | Yes | `POST /tables-2/messages/cars` |
| **VHCCS7B** | VHCCS07I message errors | Add an error to a message | Yes | `POST /tables-2/messages/errors` |
| **VHCF49D** | VHCF49I component serials | Delete a serial number | Yes | `POST /tables-3/component-serials/delete` |
| **VHIE03F** | VHIE03I event worksheet | Run Report: the batch job for the worksheet report | Submits a job | `POST /incident-events/worksheet/report` |
| **VHIE02B, VHIE02C** | VHIE02I incident log | The two job steps of the incident log report (the new print uses VHIE02A only) | Submits a job | Check the printed report matches; if not, add both calls to `POST /incident-events/incidents/print` |
| **VHCWA3E** | VHCWA3I car wash | The "days difference" date check | Its source has an UPDATE | Check the new API refuses the same dates; if not, add the call to `POST /car-wash/car-washes` |
| **VHVM11L** | VHVM11I tracking events | A clean-up step (deletes) | Yes | Check whether it's still needed; if so, add it to the tracking events API |

**Effort if all are wanted:** each is one or two old programs added to an existing module, with an API test, a parity test against the old screen, and the button on the React page. That's about 1–2 days per group (ICS messages, serials, worksheet report, the incident/consist writers), so **roughly a week for all 11**. The two that change data silently today (**AFC5304, VHINCXB**) matter most: if the business needs that history and consist update, the new screens are currently not writing it.

---

## What I suggest

1. **188 through the engine:** keep as they are. They already call the old backend through the middleware, the same way the direct ones do. Rewrite individual screens in Java only if there's a reason to.
2. **1 (AFCX6A):** add a small direct API only if the security screen is wanted in the new app.
3. **22 not called:**
   - Leave the 11 lookups as they are.
   - Ask the business about the 11 actions, starting with **AFC5304** and **VHINCXB** (data no longer written), then the ICS message and serial add / delete actions.
   - Write the APIs for the ones they confirm.

Nothing has been changed in the code for this document. The old source (`MarisProd-1`) was only read.
