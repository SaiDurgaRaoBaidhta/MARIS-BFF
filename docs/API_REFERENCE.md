# MARIS APIs: React → middleware → old backend

Every API the new React screens use to talk to the MARIS middleware, and through it to the existing MARIS backend. For each API: the screen that uses it, what it sends, which old backend program(s) it runs, and what comes back.

- **342 APIs** in **31 groups**, used by **176 rebuilt screens**.
- Generated from the code (the middleware's OpenAPI description and the React sources), so the names, inputs and answers are the real ones.

## How a request flows

```text
React screen (maris-ui)             e.g. Car Hours screen (old VHCHR1I): user types car 1234 and dates, presses List
   │  GET /api/v1/vehicle-queries/car-hours?car=1234&from=2026-11-01&to=2026-11-17
   ▼
MARIS middleware (Spring Boot)      checks the session, checks the inputs like the old screen did
   │  calls the old programs in order: VHINC6A, AFCXVLD (checks), VHCHR1A (reads the hours)
   ▼
Existing MARIS backend (EGL REST services on Tomcat) → Oracle database
   │  the old programs answer in their fixed-width records
   ▼
Middleware turns the answer into clean JSON → React shows it
   { "car": "1234", "fromDate": "2026-11-01", "toDate": "2026-11-17", "hours": 312, "minutes": 40, ... }
```

The middleware never reads the database itself: everything goes through the existing backend programs, so the old business rules stay in charge.

## Rules every API follows

| Topic | How it works |
|---|---|
| Address | All APIs start with `/api/v1`. In development the React app reaches them through the Vite proxy, in production through nginx. |
| Sign-on first | `GET /api/v1/auth/csrf`, then `POST /api/v1/auth/signon` with the MARIS group ID and password (old program MRS02A). The session lives in a cookie; every other API needs it. |
| Protection (CSRF) | Every POST / PUT / DELETE sends the `X-XSRF-TOKEN` header with the value of the `XSRF-TOKEN` cookie. The React client (`shared/api/client.ts`) does this automatically. |
| Inputs | GET APIs take their inputs in the URL (path or `?query`). POST APIs take a JSON body. Dates are `yyyy-MM-dd` unless an API says otherwise. |
| Answers | JSON. Most answers carry a `message` field with the old screen's message text, shown as the old screen would. |
| Errors | A problem detail (RFC 9457): `{ status, title, detail, code, requestId }`. `detail` is the old screen's error message, ready to show. `401 NOT_SIGNED_ON` sends the user back to sign-on. `502/503/504`: the old backend is not answering. |
| Read vs change | GET never changes anything. APIs marked **Changes data in MARIS** run old programs that write (add / update / delete). |
| Screens without a clean API | They still run through the screen engine (`/api/v1/ui/...`, last group), which runs the old screen's own logic and calls the same backend programs. |

## Groups

| Group | APIs | What it covers |
|---|---:|---|
| [Sign-on](#sign-on) | 4 | Signing on and off with the MARIS group ID and password; keeps the user's session. |
| [Car bright](#car-bright) | 6 | Car bright: thorough cleanings, cleaning and overdue reports. |
| [Car wash](#car-wash) | 8 | Car wash: recording washes for cars or a whole consist, wash and overdue reports. |
| [Configuration tracking](#configuration-tracking) | 5 | Configuration tracking of car equipment. |
| [Configuration tracking queries](#configuration-tracking-queries) | 10 | Configuration tracking queries and reports. |
| [Consist maintenance](#consist-maintenance) | 13 | Consists: make, split, combine, change and clear trains. |
| [Consist: lay-up and reconfigure](#consist-lay-up-and-reconfigure) | 8 | Consist lay-up and reconfiguration. |
| [ICS reports](#ics-reports) | 3 | The ICS / MARIS messages report of a revenue date. |
| [Incident events](#incident-events) | 19 | The incident / event log and the event worksheet of a revenue date. |
| [Incidents](#incidents) | 22 | Creating and changing incidents: car, revenue, train and never-go incidents, and the incident narrative windows. |
| [Preventive maintenance](#preventive-maintenance) | 6 | PM reports and scheduling / rescheduling a car's PM. |
| [Repair](#repair) | 13 | Repairs of an incident: the repair documents, their components and narratives. |
| [Secondary repair](#secondary-repair) | 30 | Secondary repair jobs: new jobs, splits, labor, comments, out-the-door, repair detail, stock inquiry, reprints. |
| [Table maintenance 2](#table-maintenance-2) | 11 | Code table maintenance (second group of tables). |
| [Table maintenance 3](#table-maintenance-3) | 8 | Code table maintenance (third group of tables). |
| [Vehicle maintenance](#vehicle-maintenance) | 36 | The vehicle table (add / change cars), tracking events, incident status history, narratives, consist status and history, car test hours, reports. |
| [Vehicle queries](#vehicle-queries) | 68 | Reports about cars (read-only, except car status change): status history, car hours, fleet and repeater reports, home yard / yard status reports, daily vehicle status, consist log and tracking, batch print reports, car status change. |
| [Wayside](#wayside) | 4 | Wayside narratives (repair, incident and PM narratives). |
| [Yard queries: make / break overrides](#yard-queries-make--break-overrides) | 4 | Make / break overrides of a yard for a revenue date. |
| [Yard reports](#yard-reports) | 9 | Yard maps (Berryessa, Millbrae, Daly City, Concord, Richmond), the system-wide map, pseudo consist configuration. |
| [Yard tracking car moves](#yard-tracking-car-moves) | 6 | Moving cars, orientation, yard print. |
| [Yard tracking maps](#yard-tracking-maps) | 4 | The yard tracking maps (Dublin, Pittsburg, Hayward shop), printers, maintenance access. |
| [Yard tracking pseudo trains](#yard-tracking-pseudo-trains) | 8 | Pseudo trains on the yard map. |
| [Yard tracking queries](#yard-tracking-queries) | 7 | Yard tracking queries. |
| [Yard tracking: Hayward yard map (update)](#yard-tracking-hayward-yard-map-update) | 2 | The Hayward yard update map. |
| [Yard tracking: shop activity and trains](#yard-tracking-shop-activity-and-trains) | 8 | Shop activity, force clear, pseudo corrections. |
| [Yard tracking: shop administration maps and car move](#yard-tracking-shop-administration-maps-and-car-move) | 4 | Shop administration maps and shop car moves. |
| [Yard tracking: track](#yard-tracking-track) | 8 | One track's cars, move reasons, fixing the order of cars on a track. |
| [Yard tracking](#yard-tracking) | 1 | Yard tracking. |
| [Screens](#screens) | 2 | Generic push buttons on screens that have not got their own API. |
| [Live screens](#live-screens) | 5 | The screen engine: runs any old screen live, for the screens without a clean page. |

## All APIs at a glance

| # | Method | API | Old screen(s) | Old backend program(s) | Kind |
|---:|---|---|---|---|---|
| 1 | GET | [`/api/v1/auth/csrf`](#api-1) | Sign-on screen (old MRS02I), before signing on | — | Reads |
| 2 | GET | [`/api/v1/auth/me`](#api-2) | Whole app: restores the session after a browser reload | — | Reads |
| 3 | POST | [`/api/v1/auth/signoff`](#api-3) | Every screen: Sign off | — | Changes data in MARIS |
| 4 | POST | [`/api/v1/auth/signon`](#api-4) | Sign-on screen (old MRS02I) | MRS02A | Changes data in MARIS |
| 5 | GET | [`/api/v1/car-bright/cleaning`](#api-5) | VHCBR1I | VHCBR1X, VHCBR1A | Reads |
| 6 | POST | [`/api/v1/car-bright/cleaning/print`](#api-6) | VHCBR2I | VHCBR02 | Prints / submits a report |
| 7 | GET | [`/api/v1/car-bright/home-yards`](#api-7) | VHCBR1I | — | Reads |
| 8 | GET | [`/api/v1/car-bright/printers`](#api-8) | VHCBR2I | WS70A01 | Reads |
| 9 | POST | [`/api/v1/car-bright/thorough-cleanings`](#api-9) | VHCBP1I | VHCBR2C, VHCBP1A | Changes data in MARIS |
| 10 | GET | [`/api/v1/car-bright/thorough-cleanings/defaults`](#api-10) | VHCBP1I | VHIE01B | Reads |
| 11 | POST | [`/api/v1/car-wash/car-washes`](#api-11) | VHCWA3I | VHINVB, VHCWA3A, VHCWA3B, VHCWA3D | Changes data in MARIS |
| 12 | GET | [`/api/v1/car-wash/car-washes/start`](#api-12) | VHCWA3I | VHIE01B | Reads |
| 13 | GET | [`/api/v1/car-wash/car-washes/time`](#api-13) | VHCWA3I | — | Reads |
| 14 | POST | [`/api/v1/car-wash/consist-washes`](#api-14) | VHCWA2I | VHCWA6 | Changes data in MARIS |
| 15 | GET | [`/api/v1/car-wash/consist-washes/consist`](#api-15) | VHCWA2I | VHCWA5, VHCWA3 | Reads |
| 16 | GET | [`/api/v1/car-wash/consist-washes/start`](#api-16) | VHCWA2I | VHIE01B | Reads |
| 17 | GET | [`/api/v1/car-wash/overdue`](#api-17) | VHCWR2I | VHCWR2A | Reads |
| 18 | GET | [`/api/v1/car-wash/washes`](#api-18) | VHCWR1I | VHCWR1A | Reads |
| 19 | GET | [`/api/v1/config-tracking/cars/options`](#api-19) | VHCF01I | — | Reads |
| 20 | GET | [`/api/v1/config-tracking/cars/{car}`](#api-20) | VHCF01I | VHCF01A, VHCF01B | Reads |
| 21 | POST | [`/api/v1/config-tracking/cars/{car}`](#api-21) | VHCF01I | TRUCK1, AXLE1, DISC1, TM1 | Changes data in MARIS |
| 22 | POST | [`/api/v1/config-tracking/cars/{car}/print`](#api-22) | VFCF05I | VHCF05A | Prints / submits a report |
| 23 | GET | [`/api/v1/config-tracking/printers`](#api-23) | VFCF05I | WS70A01 | Reads |
| 24 | GET | [`/api/v1/config-queries/axles`](#api-24) | VHCF06I | VHCF06A | Reads |
| 25 | POST | [`/api/v1/config-queries/axles/update`](#api-25) | VHCF06I | VHCF06C, VHCF01J, VHCF01P | Changes data in MARIS |
| 26 | GET | [`/api/v1/config-queries/component-options`](#api-26) | VHCF16I | VHCF16B | Reads |
| 27 | GET | [`/api/v1/config-queries/components`](#api-27) | VHCF16I | VHCF16A | Reads |
| 28 | POST | [`/api/v1/config-queries/serial-add`](#api-28) | VHCF21I | VHCF21C, VHCF21E, VHCF21D | Changes data in MARIS |
| 29 | GET | [`/api/v1/config-queries/serial-add/options`](#api-29) | VHCF21I | VHCF21A | Reads |
| 30 | GET | [`/api/v1/config-queries/serial-add/stocks`](#api-30) | VHCF21I | VHCF21B | Reads |
| 31 | GET | [`/api/v1/config-queries/trucks`](#api-31) | VHCF35I, VHCF37I | VHCF35D, VHCF35B, VHCF37F | Reads |
| 32 | POST | [`/api/v1/config-queries/trucks/build`](#api-32) | VHCF35I, VHCF37I | VHCF35D, VHCF35G, VHCF35H | Changes data in MARIS |
| 33 | GET | [`/api/v1/config-queries/trucks/options`](#api-33) | VHCF35I, VHCF37I | VHCF35C | Reads |
| 34 | GET | [`/api/v1/consist/car-location/{car}`](#api-34) | VHCY01I | VHCY1A4 | Reads |
| 35 | POST | [`/api/v1/consist/car-location/{car}/move`](#api-35) | VHCY01I | VHCY1A1, VHVM1A2, VHCY1A3 | Changes data in MARIS |
| 36 | POST | [`/api/v1/consist/change`](#api-36) | VHCC01I | VHCC011 | Changes data in MARIS |
| 37 | POST | [`/api/v1/consist/change/list`](#api-37) | VHCC01I | VHCC01IS | Changes data in MARIS |
| 38 | GET | [`/api/v1/consist/clear-train`](#api-38) | VHCT01I | VHCT01IS | Reads |
| 39 | POST | [`/api/v1/consist/clear-train`](#api-39) | VHCT01I | VHCT011, VHCT01A | Changes data in MARIS |
| 40 | POST | [`/api/v1/consist/combine`](#api-40) | VHCM01I | VHCM011 | Changes data in MARIS |
| 41 | POST | [`/api/v1/consist/combine/list`](#api-41) | VHCM01I | VHC01IS, VHCM01IS | Changes data in MARIS |
| 42 | POST | [`/api/v1/consist/make-train`](#api-42) | VHMT01I | VHMT011 | Changes data in MARIS |
| 43 | POST | [`/api/v1/consist/make-train/check`](#api-43) | VHMT01I | VHMT01IS | Changes data in MARIS |
| 44 | POST | [`/api/v1/consist/split`](#api-44) | VHSC01I | — | Changes data in MARIS |
| 45 | POST | [`/api/v1/consist/split/list`](#api-45) | VHSC01I | VHSC01IS | Changes data in MARIS |
| 46 | POST | [`/api/v1/consist/swap`](#api-46) | VHTS01I | — | Changes data in MARIS |
| 47 | POST | [`/api/v1/consist/lay-up`](#api-47) | VHLT01I | — | Changes data in MARIS |
| 48 | GET | [`/api/v1/consist/lay-up/options`](#api-48) | VHLT01I | — | Reads |
| 49 | GET | [`/api/v1/consist/lay-up/tracks`](#api-49) | VHLT01I | — | Reads |
| 50 | GET | [`/api/v1/consist/lay-up/trains/{consist}`](#api-50) | VHLT01I | — | Reads |
| 51 | POST | [`/api/v1/consist/reconfigure`](#api-51) | VHTR01I | — | Changes data in MARIS |
| 52 | GET | [`/api/v1/consist/reconfigure/options`](#api-52) | VHTR01I | — | Reads |
| 53 | POST | [`/api/v1/consist/reconfigure/state`](#api-53) | VHTR01I | — | Reads (sent as POST) |
| 54 | GET | [`/api/v1/consist/reconfigure/tracks`](#api-54) | VHTR01I | — | Reads |
| 55 | GET | [`/api/v1/ics/messages`](#api-55) | VHIC31I | VHIC31A | Reads |
| 56 | POST | [`/api/v1/ics/messages/print`](#api-56) | VHIC30I | VHIC30E | Prints / submits a report |
| 57 | GET | [`/api/v1/ics/options`](#api-57) | VHIC30I | WS70A01, VHIC30A, VHRT04A, VHIC30B, VHIC30C | Reads |
| 58 | GET | [`/api/v1/incident-events/cars/{car}/consist`](#api-58) | VHIE06I | VHIE03H | Reads |
| 59 | GET | [`/api/v1/incident-events/consists/{consist}/cars`](#api-59) | VHIE06I | VHIE06A | Reads |
| 60 | GET | [`/api/v1/incident-events/incidents`](#api-60) | VHIE01I | VHIE01A | Reads |
| 61 | POST | [`/api/v1/incident-events/incidents/print`](#api-61) | VHIE02I | VHIE02A | Prints / submits a report |
| 62 | GET | [`/api/v1/incident-events/printers`](#api-62) | VHIE02I | WS70A01 | Reads |
| 63 | GET | [`/api/v1/incident-events/revenue-date`](#api-63) | VHIE01I | VHIE01B | Reads |
| 64 | GET | [`/api/v1/incident-events/worksheet/cars/{car}/consist`](#api-64) | VHIE03I | VHIE03H | Reads |
| 65 | POST | [`/api/v1/incident-events/worksheet/consist-cars`](#api-65) | VHIE03I | VHIE03G | Changes data in MARIS |
| 66 | GET | [`/api/v1/incident-events/worksheet/events`](#api-66) | VHIE03I | VHIE03A | Reads |
| 67 | POST | [`/api/v1/incident-events/worksheet/events`](#api-67) | VHIE03I | VHINC6A, VHIE03E, VHIE04A | Changes data in MARIS |
| 68 | POST | [`/api/v1/incident-events/worksheet/events/{date}/{number}`](#api-68) | VHIE03I, VHIE04I | — | Changes data in MARIS |
| 69 | PUT | [`/api/v1/incident-events/worksheet/events/{date}/{number}`](#api-69) | — | VHIE04B | Changes data in MARIS |
| 70 | DELETE | [`/api/v1/incident-events/worksheet/events/{date}/{number}`](#api-70) | — | VHIE04B | Changes data in MARIS |
| 71 | GET | [`/api/v1/incident-events/worksheet/events/{date}/{number}/corrective-action`](#api-71) | VHIE03I, VHIE04I | VHIE04C | Reads |
| 72 | POST | [`/api/v1/incident-events/worksheet/events/{date}/{number}/delete`](#api-72) | VHIE03I, VHIE04I | — | Changes data in MARIS |
| 73 | POST | [`/api/v1/incident-events/worksheet/events/{date}/{number}/incident`](#api-73) | VHIE03I, VHIE04I | VHEVLX, VHEVLY, VHEVL1F, VHINC1X, VHIE04B, VHINC3A | Reads (sent as POST) |
| 74 | GET | [`/api/v1/incident-events/worksheet/options`](#api-74) | VHIE03I, VHIE04I | VHIE01B, VHIE04D, VHIE03B, VH01A02 | Reads |
| 75 | GET | [`/api/v1/incident-events/worksheet/symptom-history/{symptom}`](#api-75) | VHIE07I | VHIE07C, VHIE07A, VHIE07B | Reads |
| 76 | GET | [`/api/v1/incident-events/worksheet/symptoms/{symptom}`](#api-76) | — | VHIE04D | Reads |
| 77 | POST | [`/api/v1/incidents/car-incident`](#api-77) | VHINC03I | VHINC6A, VHINC1A, AFCXVLD, VHINVB, VHINCZ, VHINC3A | Changes data in MARIS |
| 78 | GET | [`/api/v1/incidents/car-incident/options`](#api-78) | VHINC03I | VHCI02G | Reads |
| 79 | GET | [`/api/v1/incidents/car-incident/symptoms/{symptom}/narrative`](#api-79) | VHINC03I | VHINC3B | Reads |
| 80 | POST | [`/api/v1/incidents/revenue`](#api-80) | VHINC06I | VH01A02, VHINC6A, VHINC1A, AFCXVLD, VHXREVC, VHINVC, VHINCX, VHINC3C | Changes data in MARIS |
| 81 | GET | [`/api/v1/incidents/revenue/defaults`](#api-81) | VHINC06I | — | Reads |
| 82 | POST | [`/api/v1/incidents/tracking-change/changes`](#api-82) | VHCI02I | VHINVB, VHCI01E, VHCI02D, VHINXD | Changes data in MARIS |
| 83 | POST | [`/api/v1/incidents/tracking-change/incidents`](#api-83) | VHCI02I | VHINC6A, VHCI01B, VHCI01D, VHCI01A, VHINXA | Changes data in MARIS |
| 84 | POST | [`/api/v1/incidents/tracking-change/never-go`](#api-84) | VHCI03I | VHCI01B, AFCXVLD, VHINVB, VHINVA, VHCIV, VHINXA, VHCI01E, VHINXD | Changes data in MARIS |
| 85 | GET | [`/api/v1/incidents/tracking-change/never-go/options`](#api-85) | VHCI03I | VHCI02G, VHCI03E, VHCI02B | Reads |
| 86 | GET | [`/api/v1/incidents/tracking-change/options`](#api-86) | VHCI02I | VHCI02G, VHCI02B | Reads |
| 87 | POST | [`/api/v1/incidents/train`](#api-87) | VHINC01I | VH01A02, VHINC1A, VHINC1B, VHINVC, VHINC1F | Changes data in MARIS |
| 88 | GET | [`/api/v1/incidents/train/defaults`](#api-88) | VHINC01I | VHINCD, VHCI02G | Reads |
| 89 | GET | [`/api/v1/incidents/train/{incidentNo}`](#api-89) | VHINC01I | VHINC1D | Reads |
| 90 | POST | [`/api/v1/incidents/train/{incidentNo}`](#api-90) | VHINC01I | VH01A02, VHINC1A, VHINC1C | Changes data in MARIS |
| 91 | POST | [`/api/v1/incidents/vehicle-incident`](#api-91) | VHINC08I | VHINXA, VHINVB, VHINC3A | Changes data in MARIS |
| 92 | GET | [`/api/v1/incidents/vehicle-incident/options`](#api-92) | VHINC08I | VHCI02G | Reads |
| 93 | GET | [`/api/v1/incidents/vehicle-incident/{incident}/narratives`](#api-93) | — | VHINC1D | Reads |
| 94 | GET | [`/api/v1/incidents/vehicle-maintenance/options`](#api-94) | VHINC09I, VHINC10I | VH01A01, VHXREVA | Reads |
| 95 | GET | [`/api/v1/incidents/vehicle-maintenance/{incident}`](#api-95) | VHINC09I, VHINC10I | VHINC1D, VHINC9A | Reads |
| 96 | POST | [`/api/v1/incidents/vehicle-maintenance/{incident}`](#api-96) | VHINC09I, VHINC10I | — | Changes data in MARIS |
| 97 | GET | [`/api/v1/incidents/vehicle-update/{incident}`](#api-97) | VHINC09I, VHINC10I | VHINC1D, VHINC9A | Reads |
| 98 | POST | [`/api/v1/incidents/vehicle-update/{incident}`](#api-98) | VHINC09I, VHINC10I | VHINC1A, VHINC1C | Changes data in MARIS |
| 99 | GET | [`/api/v1/preventive-maintenance/options`](#api-99) | VHHPM1I | VHHPMA3, VHHPMA2, WS70A01 | Reads |
| 100 | GET | [`/api/v1/preventive-maintenance/reports/{report}`](#api-100) | VHHPD1I, VHHPD2I, VHHPM2I, VHHPR1I, VHPMR1I | VHHPRA1, VHHPMA1, VHPMRA1, VHHPDA1, VHHPD2A | Reads |
| 101 | POST | [`/api/v1/preventive-maintenance/reports/{report}/print`](#api-101) | VHHPM1I | VHHPM01 | Prints / submits a report |
| 102 | POST | [`/api/v1/preventive-maintenance/schedule`](#api-102) | VHPMS01I | VHPMSA3, VHXREVA, VHPMS | Changes data in MARIS |
| 103 | GET | [`/api/v1/preventive-maintenance/schedule/description`](#api-103) | VHPMS01I | VHPMSA2, VHPMSA1 | Reads |
| 104 | GET | [`/api/v1/preventive-maintenance/schedule/options`](#api-104) | VHPMS01I | — | Reads |
| 105 | POST | [`/api/v1/repair/events/{incident}/close`](#api-105) | VHRV01I, VHRV03I, VHRV04I | VHRV03A | Changes data in MARIS |
| 106 | POST | [`/api/v1/repair/events/{incident}/repairs`](#api-106) | VHRV01I, VHRV03I, VHRV04I | AFCXVLD, VHRV03A | Changes data in MARIS |
| 107 | GET | [`/api/v1/repair/incidents/{incident}`](#api-107) | VHRV01I, VHRV03I, VHRV04I | VHINC2D, VHRV01A | Reads |
| 108 | POST | [`/api/v1/repair/incidents/{incident}/close`](#api-108) | VHRV01I, VHRV03I, VHRV04I | VHRV01B | Changes data in MARIS |
| 109 | POST | [`/api/v1/repair/incidents/{incident}/repairs`](#api-109) | VHRV01I, VHRV03I, VHRV04I | VHRV01E, AFCXVLD, VHRV01B | Changes data in MARIS |
| 110 | GET | [`/api/v1/repair/incidents/{incident}/repairs/{document}`](#api-110) | VHRV01I, VHRV03I, VHRV04I | VHRV01A, VHRV01F | Reads |
| 111 | POST | [`/api/v1/repair/incidents/{incident}/repairs/{document}`](#api-111) | VHRV01I, VHRV03I, VHRV04I | VHRV4A1, VHRV4A2 | Changes data in MARIS |
| 112 | GET | [`/api/v1/repair/incidents/{incident}/repairs/{document}/components`](#api-112) | VHRV02I | VHRV02A | Reads |
| 113 | POST | [`/api/v1/repair/incidents/{incident}/repairs/{document}/components`](#api-113) | VHRV02I | VHRV02F, VHRV02E, VHRV02B | Changes data in MARIS |
| 114 | POST | [`/api/v1/repair/incidents/{incident}/repairs/{document}/components/{component}`](#api-114) | VHRV02I | VHRV02F, VHRV02E, VHRV02C | Changes data in MARIS |
| 115 | POST | [`/api/v1/repair/incidents/{incident}/repairs/{document}/components/{component}/delete`](#api-115) | VHRV02I | VHRV02D | Changes data in MARIS |
| 116 | POST | [`/api/v1/repair/incidents/{incident}/repairs/{document}/delete`](#api-116) | VHRV01I, VHRV03I, VHRV04I | VHRV4A1, VHRV4A2 | Changes data in MARIS |
| 117 | GET | [`/api/v1/repair/options`](#api-117) | VHRV01I, VHRV02I, VHRV03I, VHRV04I | VHRV01C, VHRV01D | Reads |
| 118 | GET | [`/api/v1/secondary-repair/comments`](#api-118) | VHSR02I | VHSR02E, VHSR02F | Reads |
| 119 | POST | [`/api/v1/secondary-repair/comments`](#api-119) | VHSR02I | VHSR02A, VHSR02D | Changes data in MARIS |
| 120 | GET | [`/api/v1/secondary-repair/comments/kinds`](#api-120) | VHSR02I | — | Reads |
| 121 | GET | [`/api/v1/secondary-repair/comments/{number}`](#api-121) | VHSR02I | VHSR02C | Reads |
| 122 | PUT | [`/api/v1/secondary-repair/comments/{number}`](#api-122) | — | VHSR02B | Changes data in MARIS |
| 123 | GET | [`/api/v1/secondary-repair/departments/{dept}/equipment-types`](#api-123) | VHSR01I | VHSR01B | Reads |
| 124 | GET | [`/api/v1/secondary-repair/departments/{dept}/equipment/{equipId}`](#api-124) | VHSR01I | VHSR01C | Reads |
| 125 | GET | [`/api/v1/secondary-repair/in-door/options`](#api-125) | VHSR01I | VHSRWT, VHSRRA, VHSRUD | Reads |
| 126 | GET | [`/api/v1/secondary-repair/job-split/options`](#api-126) | VHSR08I | VHSRWT, VHSRRA | Reads |
| 127 | GET | [`/api/v1/secondary-repair/job-split/{jobNo}`](#api-127) | VHSR08I | VHSR08A | Reads |
| 128 | POST | [`/api/v1/secondary-repair/job-split/{jobNo}/sub-jobs`](#api-128) | VHSR08I | VHSR08C | Reads (sent as POST) |
| 129 | GET | [`/api/v1/secondary-repair/job-split/{jobNo}/sub-jobs/{doc}`](#api-129) | VHSR08I | VHSR08B | Reads |
| 130 | POST | [`/api/v1/secondary-repair/jobs`](#api-130) | VHSR01I | VHSR01E | Reads (sent as POST) |
| 131 | GET | [`/api/v1/secondary-repair/jobs/{jobNo}`](#api-131) | VHSR11I | VHSR11A | Reads |
| 132 | GET | [`/api/v1/secondary-repair/jobs/{jobNo}/history`](#api-132) | VHSR10I | VHSR11A | Reads |
| 133 | POST | [`/api/v1/secondary-repair/jobs/{jobNo}/reprint`](#api-133) | VHSR15I | VHSR15A, VHSR15B | Prints / submits a report |
| 134 | GET | [`/api/v1/secondary-repair/jobs/{jobNo}/sub-jobs/{doc}`](#api-134) | VHSR10I, VHSR11I | VHSRJNX, VHSRJRN, VHSR09A, VHSR10A | Reads |
| 135 | GET | [`/api/v1/secondary-repair/kits/{kitNo}`](#api-135) | VHSR09I | VHSR09C | Reads |
| 136 | GET | [`/api/v1/secondary-repair/labor`](#api-136) | VHSR03I | VHSR03A, VHSR09A, VHSR03B | Reads |
| 137 | POST | [`/api/v1/secondary-repair/labor`](#api-137) | VHSR03I | VHSR03D | Changes data in MARIS |
| 138 | POST | [`/api/v1/secondary-repair/labor/close`](#api-138) | VHSR03I | VHSR03E | Changes data in MARIS |
| 139 | POST | [`/api/v1/secondary-repair/out-the-door`](#api-139) | VHSR04I | AFCXVLD, VHSR04B | Changes data in MARIS |
| 140 | GET | [`/api/v1/secondary-repair/out-the-door/options`](#api-140) | VHSR04I | VHSRWT, VHSR04A | Reads |
| 141 | GET | [`/api/v1/secondary-repair/out-the-door/sub-job`](#api-141) | VHSR04I | VHSR02E | Reads |
| 142 | GET | [`/api/v1/secondary-repair/repair-detail`](#api-142) | VHSR09I | VHSR09B, VHSR09A | Reads |
| 143 | POST | [`/api/v1/secondary-repair/repair-detail`](#api-143) | VHSR09I | VHSR09D | Changes data in MARIS |
| 144 | GET | [`/api/v1/secondary-repair/reprint/options`](#api-144) | VHSR15I | VHSR15C | Reads |
| 145 | GET | [`/api/v1/secondary-repair/stock-inquiry`](#api-145) | VHSR05I | VHSR05B, VHSR05A | Reads |
| 146 | GET | [`/api/v1/secondary-repair/stock-inquiry/options`](#api-146) | VHSR05I | VHSR05C | Reads |
| 147 | GET | [`/api/v1/secondary-repair/stock/{stockNo}/short-description`](#api-147) | VHSR09I | VHSR09H | Reads |
| 148 | GET | [`/api/v1/tables-2/messages/cars`](#api-148) | VHCCS06I | VHCCS6A, VHCCS6E | Reads |
| 149 | POST | [`/api/v1/tables-2/messages/cars/delete`](#api-149) | VHCCS06I | VHCCS6D | Changes data in MARIS |
| 150 | POST | [`/api/v1/tables-2/messages/cars/update`](#api-150) | VHCCS06I | AFCXVLD, VHCCS6C | Changes data in MARIS |
| 151 | GET | [`/api/v1/tables-2/messages/errors`](#api-151) | VHCCS07I | VHCCS7A | Reads |
| 152 | POST | [`/api/v1/tables-2/messages/errors/delete`](#api-152) | VHCCS07I | VHCCS7D | Changes data in MARIS |
| 153 | POST | [`/api/v1/tables-2/messages/errors/update`](#api-153) | VHCCS07I | VHCCS7C | Changes data in MARIS |
| 154 | POST | [`/api/v1/tables-2/messages/list`](#api-154) | VHCCS04I | AFCXVLD, VHCCS4A, VHCCS4H | Reads (sent as POST) |
| 155 | GET | [`/api/v1/tables-2/messages/options`](#api-155) | VHCCS04I, VHCCS05I | VHCCS4E | Reads |
| 156 | POST | [`/api/v1/tables-2/messages/print`](#api-156) | VHCCS18I | — | Prints / submits a report |
| 157 | GET | [`/api/v1/tables-2/messages/print-options`](#api-157) | VHCCS18I | WS70A01 | Reads |
| 158 | POST | [`/api/v1/tables-2/messages/update`](#api-158) | VHCCS05I | VHCCS5N, VHCCS5M, VHCCS5C | Changes data in MARIS |
| 159 | GET | [`/api/v1/tables-3/component-serials`](#api-159) | VHCF49I | VHCF49E, VHCF49A | Reads |
| 160 | POST | [`/api/v1/tables-3/component-serials/form`](#api-160) | VHCF50I | VHCF50B | Reads (sent as POST) |
| 161 | GET | [`/api/v1/tables-3/component-serials/options`](#api-161) | VHCF49I | VHCF49B | Reads |
| 162 | POST | [`/api/v1/tables-3/component-serials/update`](#api-162) | VHCF50I | VHCF50D, VHCF50A | Changes data in MARIS |
| 163 | GET | [`/api/v1/tables-3/serial-geo-data`](#api-163) | VHCF52I | VHCF52C, VHCF52A | Reads |
| 164 | POST | [`/api/v1/tables-3/serial-geo-data/update`](#api-164) | VHCF52I | AFCXVLD, VHCF52B | Changes data in MARIS |
| 165 | GET | [`/api/v1/tables-3/serial-hours`](#api-165) | VHCF51I | VHCF51A | Reads |
| 166 | POST | [`/api/v1/tables-3/serial-hours/update`](#api-166) | VHCF51I | AFCXVLD, VHCF51B | Changes data in MARIS |
| 167 | GET | [`/api/v1/vehicle-maintenance/car-hours/{car}`](#api-167) | VHVM08I | VHVM1A5 | Reads |
| 168 | POST | [`/api/v1/vehicle-maintenance/car-hours/{car}/test-hours`](#api-168) | VHVM08I | VHVM1A5, VHVM8A1 | Changes data in MARIS |
| 169 | POST | [`/api/v1/vehicle-maintenance/cars`](#api-169) | VHVM02I | VHVM1AA, VHVM1A3 | Changes data in MARIS |
| 170 | GET | [`/api/v1/vehicle-maintenance/cars/options`](#api-170) | VHVM02I, VHVM03I | VHVM1A6, VHVM1A7, VHCY1A1, VHVM1A9 | Reads |
| 171 | GET | [`/api/v1/vehicle-maintenance/cars/{car}`](#api-171) | VHVM03I | VHVM1A5 | Reads |
| 172 | POST | [`/api/v1/vehicle-maintenance/cars/{car}/changes`](#api-172) | VHVM03I | VHVM1A4 | Changes data in MARIS |
| 173 | GET | [`/api/v1/vehicle-maintenance/consist-history`](#api-173) | VHVM19I | VHVM19A | Reads |
| 174 | GET | [`/api/v1/vehicle-maintenance/consist-history/options`](#api-174) | VHVM19I | VHYT34A | Reads |
| 175 | POST | [`/api/v1/vehicle-maintenance/consist-history/update`](#api-175) | VHVM19I | VHVM19B | Changes data in MARIS |
| 176 | GET | [`/api/v1/vehicle-maintenance/consist-status`](#api-176) | VHVM10I | VHVM10A | Reads |
| 177 | GET | [`/api/v1/vehicle-maintenance/consist-status/options`](#api-177) | VHVM10I | — | Reads |
| 178 | POST | [`/api/v1/vehicle-maintenance/consist-status/update`](#api-178) | VHVM10I | VHVM10C | Changes data in MARIS |
| 179 | GET | [`/api/v1/vehicle-maintenance/incidents/{incident}/narrative`](#api-179) | VHNAR02I | VHNARX | Reads |
| 180 | POST | [`/api/v1/vehicle-maintenance/narratives`](#api-180) | VHNAR01I | VHXNR2A, VHXNR6A, VHXNR3A, VHXNR4A | Changes data in MARIS |
| 181 | GET | [`/api/v1/vehicle-maintenance/narratives/opening`](#api-181) | VHNAR01I | — | Reads |
| 182 | GET | [`/api/v1/vehicle-maintenance/narratives/step`](#api-182) | VHNAR01I | VHXNR1A, VHXNR5A | Reads |
| 183 | POST | [`/api/v1/vehicle-maintenance/narratives/update`](#api-183) | VHNAR01I | VHXNR7A, VHXNR8A | Changes data in MARIS |
| 184 | POST | [`/api/v1/vehicle-maintenance/reports/car-events/print`](#api-184) | VHVM13I | VHVM13A | Prints / submits a report |
| 185 | POST | [`/api/v1/vehicle-maintenance/reports/events/print`](#api-185) | VHVM12I | VHVM12A | Prints / submits a report |
| 186 | GET | [`/api/v1/vehicle-maintenance/reports/options`](#api-186) | VHVM12I, VHVM13I | WS70A01, VHVM13B | Reads |
| 187 | GET | [`/api/v1/vehicle-maintenance/status-history/options`](#api-187) | VHVM06I | VH01A01, VHYT15A | Reads |
| 188 | GET | [`/api/v1/vehicle-maintenance/status-history/sub-locations`](#api-188) | VHVM06I | VHVM6A6 | Reads |
| 189 | GET | [`/api/v1/vehicle-maintenance/status-history/{incident}`](#api-189) | VHVM06I | VHVM6A1 | Reads |
| 190 | POST | [`/api/v1/vehicle-maintenance/status-history/{incident}`](#api-190) | VHVM06I | VHVM6A2 | Changes data in MARIS |
| 191 | POST | [`/api/v1/vehicle-maintenance/status-history/{incident}/changes`](#api-191) | VHVM06I | VHVM6A3 | Changes data in MARIS |
| 192 | POST | [`/api/v1/vehicle-maintenance/status-history/{incident}/delete`](#api-192) | VHVM06I | VHVM6A4 | Changes data in MARIS |
| 193 | POST | [`/api/v1/vehicle-maintenance/tracking-events`](#api-193) | VHVM11I | VHVM11B | Changes data in MARIS |
| 194 | GET | [`/api/v1/vehicle-maintenance/tracking-events/cars/{car}/check`](#api-194) | VHVM11I | VHVM1A5 | Reads |
| 195 | POST | [`/api/v1/vehicle-maintenance/tracking-events/close`](#api-195) | VHVM11I (Vehicle parts status / mod tracking): Close | VHVM11C, VHVM11J | Changes data in MARIS |
| 196 | POST | [`/api/v1/vehicle-maintenance/tracking-events/linked`](#api-196) | VHVM11I | VHVM11A | Reads (sent as POST) |
| 197 | GET | [`/api/v1/vehicle-maintenance/tracking-events/options`](#api-197) | VHVM11I | VHVMDTA, VHVM11E, VHVM11F, VHVM11G | Reads |
| 198 | POST | [`/api/v1/vehicle-maintenance/tracking-events/remove`](#api-198) | VHVM11I | VHVM11C | Changes data in MARIS |
| 199 | POST | [`/api/v1/vehicle-maintenance/tracking-events/search`](#api-199) | VHVM11I | VHVM11A | Reads (sent as POST) |
| 200 | POST | [`/api/v1/vehicle-maintenance/tracking-events/selection`](#api-200) | VHVM11I | VHVM11H | Reads (sent as POST) |
| 201 | POST | [`/api/v1/vehicle-maintenance/tracking-events/update`](#api-201) | VHVM11I | VHVM11C, VHVM11J | Changes data in MARIS |
| 202 | POST | [`/api/v1/vehicle-maintenance/tracking-events/work-assign`](#api-202) | VHVM11I | VHVM11K, VHVM11C | Changes data in MARIS |
| 203 | GET | [`/api/v1/vehicle-queries/batch-reports`](#api-203) | — | — | Reads |
| 204 | GET | [`/api/v1/vehicle-queries/batch-reports/{report}/options`](#api-204) | — | WS70A01 | Reads |
| 205 | POST | [`/api/v1/vehicle-queries/batch-reports/{report}/print`](#api-205) | — | — | Prints / submits a report |
| 206 | GET | [`/api/v1/vehicle-queries/car-hours`](#api-206) | VHCHR1I | VHINC6A, AFCXVLD, VHCHR1A | Reads |
| 207 | POST | [`/api/v1/vehicle-queries/car-hours/print`](#api-207) | VHCHR1I | VHCHR01 | Prints / submits a report |
| 208 | GET | [`/api/v1/vehicle-queries/car-inquiry/incidents/{incident}`](#api-208) | VHSV06I | VHSV06N | Reads |
| 209 | GET | [`/api/v1/vehicle-queries/car-inquiry/incidents/{incident}/repairs`](#api-209) | VHSV06I | VHSV06C | Reads |
| 210 | GET | [`/api/v1/vehicle-queries/car-inquiry/incidents/{incident}/repairs/{document}`](#api-210) | VHSV06I | VHSV06D | Reads |
| 211 | GET | [`/api/v1/vehicle-queries/car-inquiry/{car}`](#api-211) | VHSV07I | VHSV06F, VHSV06A, VHSV06B | Reads |
| 212 | GET | [`/api/v1/vehicle-queries/car-status-change/cars/{car}`](#api-212) | VHCHG1I | VHVM1A2 | Reads |
| 213 | POST | [`/api/v1/vehicle-queries/car-status-change/cars/{car}`](#api-213) | VHCHG1I | VHVM1A2, VHVM1A1 | Changes data in MARIS |
| 214 | GET | [`/api/v1/vehicle-queries/car-status-change/options`](#api-214) | VHCHG1I | — | Reads |
| 215 | GET | [`/api/v1/vehicle-queries/car-status-history`](#api-215) | VHCSH1I | VHINC6A, AFCXVLD, VHCSH1A | Reads |
| 216 | POST | [`/api/v1/vehicle-queries/car-status-history/print`](#api-216) | VHCSH2I | VHCSH2A | Prints / submits a report |
| 217 | GET | [`/api/v1/vehicle-queries/consist-log`](#api-217) | VHCL01I | VHCL01E, VHCL02B, VHCL02C | Reads |
| 218 | GET | [`/api/v1/vehicle-queries/consist-log/options`](#api-218) | VHCL01I | — | Reads |
| 219 | POST | [`/api/v1/vehicle-queries/consist-log/print`](#api-219) | VHCL01I | VHCL011 | Prints / submits a report |
| 220 | GET | [`/api/v1/vehicle-queries/consist-orientation/options`](#api-220) | VHCO01I | VHSV011, VHHPMA3, WS70A01 | Reads |
| 221 | POST | [`/api/v1/vehicle-queries/consist-orientation/print`](#api-221) | VHCO01I | VHCO011 | Prints / submits a report |
| 222 | GET | [`/api/v1/vehicle-queries/consist-tracking/car-details`](#api-222) | VHST05I | VHST4A2, VHST04A, VHST04B | Reads |
| 223 | GET | [`/api/v1/vehicle-queries/consist-tracking/options`](#api-223) | VHST01I, VHST05I | — | Reads |
| 224 | POST | [`/api/v1/vehicle-queries/consist-tracking/print`](#api-224) | VHST05I | VHST011 | Prints / submits a report |
| 225 | GET | [`/api/v1/vehicle-queries/consist-tracking/status-trains`](#api-225) | VHST05I | VHST2A1 | Reads |
| 226 | GET | [`/api/v1/vehicle-queries/consist-tracking/symptoms`](#api-226) | VHST01I | VHST3A3, VHST3A4, VHST3A1 | Reads |
| 227 | POST | [`/api/v1/vehicle-queries/consist-tracking/symptoms/print`](#api-227) | VHST01I | VHST011 | Prints / submits a report |
| 228 | GET | [`/api/v1/vehicle-queries/daily-status`](#api-228) | VHDVS1I | — | Reads |
| 229 | POST | [`/api/v1/vehicle-queries/daily-status/print`](#api-229) | VHDVS4I | VHDVS04 | Prints / submits a report |
| 230 | GET | [`/api/v1/vehicle-queries/daily-status/printers`](#api-230) | VHDVS4I | WS70A01 | Reads |
| 231 | GET | [`/api/v1/vehicle-queries/dnc-sheet/options`](#api-231) | VHDC01I | VHDC011 | Reads |
| 232 | POST | [`/api/v1/vehicle-queries/dnc-sheet/print`](#api-232) | VHDC01I | VHDC013, VHDC012 | Prints / submits a report |
| 233 | GET | [`/api/v1/vehicle-queries/fleet-report`](#api-233) | VHFR01I | VHFR01A | Reads |
| 234 | POST | [`/api/v1/vehicle-queries/fleet-report/print`](#api-234) | VHFR01I | VHFR01C | Prints / submits a report |
| 235 | GET | [`/api/v1/vehicle-queries/home-yard-fleet`](#api-235) | VHHF01I | VHHF01A, VHHF01B | Reads |
| 236 | POST | [`/api/v1/vehicle-queries/home-yard-fleet/print`](#api-236) | VHHF02I | VHHF02A | Prints / submits a report |
| 237 | GET | [`/api/v1/vehicle-queries/home-yard-status/cars`](#api-237) | VHYS01I, VHYS06I | VHYS02A | Reads |
| 238 | GET | [`/api/v1/vehicle-queries/home-yard-status/cars/{car}/incidents`](#api-238) | VHYS02I, VHYS07I | VHYS02A | Reads |
| 239 | GET | [`/api/v1/vehicle-queries/home-yard-status/check`](#api-239) | VHYS01I | — | Reads |
| 240 | GET | [`/api/v1/vehicle-queries/home-yard-status/narrative`](#api-240) | VHYS02I, VHYS03I, VHYS07I, VHYS08I | VHYS02B | Reads |
| 241 | GET | [`/api/v1/vehicle-queries/home-yard-status/nogo`](#api-241) | VHYS01I, VHYS06I | VHYS03A, VHYS03B | Reads |
| 242 | GET | [`/api/v1/vehicle-queries/home-yard-status/options`](#api-242) | VHYS01I, VHYS06I | — | Reads |
| 243 | POST | [`/api/v1/vehicle-queries/home-yard-status/print`](#api-243) | VHYS01I, VHYS06I | VHYS01C | Prints / submits a report |
| 244 | GET | [`/api/v1/vehicle-queries/home-yard-status/summary`](#api-244) | VHYS01I, VHYS06I | VHYS04A | Reads |
| 245 | GET | [`/api/v1/vehicle-queries/home-yard-status/type-summary`](#api-245) | VHYS05I, VHYS10I | VHYS05A | Reads |
| 246 | GET | [`/api/v1/vehicle-queries/printers`](#api-246) | VHCHR1I, VHCSH2I, VHFR01I, VHHF02I | WS70A01 | Reads |
| 247 | GET | [`/api/v1/vehicle-queries/repeater-cars`](#api-247) | VHRC01I, VHRC02I | VHCI01B, VHRC02A | Reads |
| 248 | GET | [`/api/v1/vehicle-queries/repeater-cars/options`](#api-248) | VHRC01I | VHYS01A, WS70A01 | Reads |
| 249 | POST | [`/api/v1/vehicle-queries/repeater-cars/print`](#api-249) | VHRC01I | VHRC011 | Prints / submits a report |
| 250 | GET | [`/api/v1/vehicle-queries/scram`](#api-250) | VHSCM1I | VHSCM1B | Reads |
| 251 | GET | [`/api/v1/vehicle-queries/scram/options`](#api-251) | VHSCM1I | VHXREVA, VHSCM1A | Reads |
| 252 | GET | [`/api/v1/vehicle-queries/vehicle-history`](#api-252) | VHSV04I | VHINC6A, AFCXVLD, VHSV05A | Reads |
| 253 | GET | [`/api/v1/vehicle-queries/vehicle-history/incidents/{incident}/narrative`](#api-253) | VHSV05I | VHSV05F | Reads |
| 254 | GET | [`/api/v1/vehicle-queries/vehicle-history/incidents/{incident}/repairs`](#api-254) | VHSV05I | VHSV05C | Reads |
| 255 | GET | [`/api/v1/vehicle-queries/vehicle-history/incidents/{incident}/repairs/{document}`](#api-255) | VHSV05I | VHSV05D | Reads |
| 256 | POST | [`/api/v1/vehicle-queries/vehicle-history/print`](#api-256) | VHSV04I | VHSV012 | Prints / submits a report |
| 257 | GET | [`/api/v1/vehicle-queries/vehicle-status`](#api-257) | VHSV01I | VHINC6A, AFCXVLD, VHSV02A | Reads |
| 258 | GET | [`/api/v1/vehicle-queries/vehicle-status/consist`](#api-258) | VHSV02I | VHSV02C | Reads |
| 259 | GET | [`/api/v1/vehicle-queries/vehicle-status/incidents/{incident}/narrative`](#api-259) | VHSV02I | VHNARX | Reads |
| 260 | GET | [`/api/v1/vehicle-queries/vehicle-status/options`](#api-260) | VHSV01I, VHSV04I | — | Reads |
| 261 | POST | [`/api/v1/vehicle-queries/vehicle-status/print`](#api-261) | VHSV01I | VHSV012 | Prints / submits a report |
| 262 | GET | [`/api/v1/vehicle-queries/yard-status/cars`](#api-262) | VHYS01I, VHYS06I | VHYS07A | Reads |
| 263 | GET | [`/api/v1/vehicle-queries/yard-status/cars/{car}/incidents`](#api-263) | VHYS02I, VHYS07I | VHYS07A | Reads |
| 264 | GET | [`/api/v1/vehicle-queries/yard-status/check`](#api-264) | VHYS06I | — | Reads |
| 265 | GET | [`/api/v1/vehicle-queries/yard-status/narrative`](#api-265) | VHYS02I, VHYS03I, VHYS07I, VHYS08I | VHYS07B | Reads |
| 266 | GET | [`/api/v1/vehicle-queries/yard-status/nogo`](#api-266) | VHYS01I, VHYS06I | VHYS08A, VHYS08B | Reads |
| 267 | GET | [`/api/v1/vehicle-queries/yard-status/options`](#api-267) | VHYS01I, VHYS06I | — | Reads |
| 268 | POST | [`/api/v1/vehicle-queries/yard-status/print`](#api-268) | VHYS01I, VHYS06I | VHYS06C | Prints / submits a report |
| 269 | GET | [`/api/v1/vehicle-queries/yard-status/summary`](#api-269) | VHYS01I, VHYS06I | VHYS09A | Reads |
| 270 | GET | [`/api/v1/vehicle-queries/yard-status/type-summary`](#api-270) | VHYS05I, VHYS10I | VHYS10A | Reads |
| 271 | POST | [`/api/v1/wayside/narratives`](#api-271) | WS13I | WS13A07, WS13A04, WS13A05 | Changes data in MARIS |
| 272 | GET | [`/api/v1/wayside/narratives/latest`](#api-272) | WS13I | WS13A08, WSX2A01, WSX3A | Reads |
| 273 | GET | [`/api/v1/wayside/narratives/step`](#api-273) | WS13I | WS13A06, WS13A02, WS13A01 | Reads |
| 274 | GET | [`/api/v1/wayside/stock-numbers`](#api-274) | WS17I | WS17A05 | Reads |
| 275 | POST | [`/api/v1/yard-queries/make-break-overrides`](#api-275) | VHYT34I | VHYT34F | Changes data in MARIS |
| 276 | POST | [`/api/v1/yard-queries/make-break-overrides/single-train`](#api-276) | VHYT34I | VHYT34G | Reads (sent as POST) |
| 277 | POST | [`/api/v1/yard-queries/make-break-overrides/train`](#api-277) | VHYT34I | VHYT34J, VHYT34K, VHYT34L, VHYT34M | Changes data in MARIS |
| 278 | POST | [`/api/v1/yard-queries/make-break-overrides/window`](#api-278) | VHYT34I | — | Changes data in MARIS |
| 279 | GET | [`/api/v1/yard-reports/maps/{map}`](#api-279) | VHIC01, VHIC02, VHY105I, VHY106I, VHYT100I, VHYT101I +9 | VHIC01A, VHYT80A, VHYTX5A, VHYT70A, VHYT90A, VHYTX0A, VHYT60A | Reads |
| 280 | GET | [`/api/v1/yard-reports/pseudo-config/{yard}`](#api-280) | VHYT53I | VHYT53D, VHYT53B, VHYT53C | Reads |
| 281 | POST | [`/api/v1/yard-reports/pseudo-config/{yard}/car-moves`](#api-281) | VHYT53I | VHYT53H | Changes data in MARIS |
| 282 | GET | [`/api/v1/yard-reports/pseudo-config/{yard}/cars`](#api-282) | VHYT53I | VHYT53E, VHYT53M | Reads |
| 283 | POST | [`/api/v1/yard-reports/pseudo-config/{yard}/consists`](#api-283) | VHYT53I | VHYT53F, VHYT53G, VHYT53L | Changes data in MARIS |
| 284 | POST | [`/api/v1/yard-reports/pseudo-config/{yard}/resets`](#api-284) | VHYT53I | VHYT53K | Changes data in MARIS |
| 285 | POST | [`/api/v1/yard-reports/pseudo-train-move`](#api-285) | VHIC03I | VHIC03A | Changes data in MARIS |
| 286 | GET | [`/api/v1/yard-reports/pseudo-train-move/yards`](#api-286) | VHIC03I | VHYT09A | Reads |
| 287 | GET | [`/api/v1/yard-reports/system-wide`](#api-287) | VHSW01I | VHSW01A | Reads |
| 288 | GET | [`/api/v1/yard-tracking/car-moves`](#api-288) | VHYT11I | VHYT08B, VHYT08C, VHYT08A, VHYT11A, VH01A02 | Reads |
| 289 | POST | [`/api/v1/yard-tracking/car-moves/actions`](#api-289) | VHYT11I | VHYT11C, VHYT11B, VHYT11F | Changes data in MARIS |
| 290 | GET | [`/api/v1/yard-tracking/orientation`](#api-290) | VHYT13I | VHYT13A, VHYT13B | Reads |
| 291 | POST | [`/api/v1/yard-tracking/orientation`](#api-291) | VHYT13I | VHYT13E, VHYT13C, VHYT13D | Changes data in MARIS |
| 292 | GET | [`/api/v1/yard-tracking/yard-print`](#api-292) | VHYT24I | WS70A01 | Reads |
| 293 | POST | [`/api/v1/yard-tracking/yard-print`](#api-293) | VHYT24I | VHYT24A, VHYT24B, VHYT02C | Prints / submits a report |
| 294 | GET | [`/api/v1/yard-tracking/maps/concord-shop`](#api-294) | VHYT60I | VHYT60A | Reads |
| 295 | GET | [`/api/v1/yard-tracking/maps/richmond-shop`](#api-295) | VHYT96I | VHYT95A | Reads |
| 296 | GET | [`/api/v1/yard-tracking/maps/{map}`](#api-296) | VHYT04I, VHYT40I, VHYT41I, VHYT50I, VHYT51I, VHYT60I +1 | VHYT40A, VHYT50A, VHYT04A | Reads |
| 297 | GET | [`/api/v1/yard-tracking/maps/{map}/maintenance-access`](#api-297) | VHYT04I, VHYT40I, VHYT41I, VHYT50I, VHYT51I, VHYT60I +1 | VH01A02 | Reads |
| 298 | POST | [`/api/v1/yard-tracking/consist-verify/open`](#api-298) | VHYT12I | VHYT12A, VHYT12C | Reads (sent as POST) |
| 299 | POST | [`/api/v1/yard-tracking/consist-verify/reset`](#api-299) | VHYT12I | VHYT12E | Changes data in MARIS |
| 300 | POST | [`/api/v1/yard-tracking/consist-verify/verify`](#api-300) | VHYT12I | VHYT12B, VHYT12D | Changes data in MARIS |
| 301 | GET | [`/api/v1/yard-tracking/hayward-yard-map`](#api-301) | VHYT07I | VHYT07A | Reads |
| 302 | GET | [`/api/v1/yard-tracking/pseudo-trains`](#api-302) | VHYT09I | VHYT09B, VHYT09C | Reads |
| 303 | GET | [`/api/v1/yard-tracking/pseudo-trains/options`](#api-303) | VHYT09I | VHYT09A | Reads |
| 304 | POST | [`/api/v1/yard-tracking/pseudo-trains/print`](#api-304) | VHYT01I | VHYT01A | Prints / submits a report |
| 305 | GET | [`/api/v1/yard-tracking/pseudo-trains/printers`](#api-305) | VHYT01I | WS70A01 | Reads |
| 306 | GET | [`/api/v1/yard-queries/car-history`](#api-306) | VHYT29I, VHYT33I | VHYT29A | Reads |
| 307 | GET | [`/api/v1/yard-queries/out-of-service`](#api-307) | VHYT32I | VHYT32A, VHYT32B, VHYT32C, VHYT32D | Reads |
| 308 | GET | [`/api/v1/yard-queries/report-options`](#api-308) | VHYT27I | WS70A01, VHYT27B, VHRT04A | Reads |
| 309 | POST | [`/api/v1/yard-queries/reports/print`](#api-309) | VHYT27I | VHYT27A | Prints / submits a report |
| 310 | GET | [`/api/v1/yard-queries/shop-status/{yard}`](#api-310) | VHYT25I | VHYT25A, VHYT30A | Reads |
| 311 | GET | [`/api/v1/yard-queries/status-history`](#api-311) | VHYT29I, VHYT33I | VHYT33A | Reads |
| 312 | GET | [`/api/v1/yard-queries/yard-location`](#api-312) | VHYT26I | VHYT26A, VHYT30A, VHYT26C | Reads |
| 313 | GET | [`/api/v1/yard-tracking/hayward-yard`](#api-313) | VHYT05I | — | Reads |
| 314 | POST | [`/api/v1/yard-tracking/hayward-yard/selection`](#api-314) | VHYT05I | — | Reads (sent as POST) |
| 315 | POST | [`/api/v1/yard-tracking/car-history/print`](#api-315) | VHYT22I | VHYT22A, WS70A01 | Prints / submits a report |
| 316 | POST | [`/api/v1/yard-tracking/force-clear`](#api-316) | VHYT54I | VHYT54A, VHYT54B, VHYT54C | Changes data in MARIS |
| 317 | GET | [`/api/v1/yard-tracking/printers`](#api-317) | VHYT22I, VHYT23I, VHYT31I | WS70A01 | Reads |
| 318 | GET | [`/api/v1/yard-tracking/pseudo-correction`](#api-318) | VHYT52I | VHYT52A | Reads |
| 319 | POST | [`/api/v1/yard-tracking/pseudo-correction/retrieve`](#api-319) | VHYT52I | VHYT52B | Reads (sent as POST) |
| 320 | POST | [`/api/v1/yard-tracking/shop-activity/list`](#api-320) | VHYT31I | VHYT31E, VHYT31B | Changes data in MARIS |
| 321 | GET | [`/api/v1/yard-tracking/shop-activity/options`](#api-321) | VHYT31I | VHYT31A, VHYT31H | Reads |
| 322 | POST | [`/api/v1/yard-tracking/shop-activity/print`](#api-322) | VHYT23I | VHYT23A, WS70A01 | Prints / submits a report |
| 323 | GET | [`/api/v1/yard-tracking/shop-admin/{map}`](#api-323) | VHYT10I, VHYT95I | — | Reads |
| 324 | POST | [`/api/v1/yard-tracking/shop-admin/{map}/selection`](#api-324) | VHYT10I, VHYT95I | — | Changes data in MARIS |
| 325 | POST | [`/api/v1/yard-tracking/shop-move`](#api-325) | VHYT03I | — | Reads (sent as POST) |
| 326 | POST | [`/api/v1/yard-tracking/shop-move/update`](#api-326) | VHYT03I | VHYT03G, VHYT03H | Changes data in MARIS |
| 327 | GET | [`/api/v1/yard-tracking/fix-order`](#api-327) | VHYT14I | VHYT14A | Reads |
| 328 | POST | [`/api/v1/yard-tracking/fix-order`](#api-328) | VHYT14I | VHYT14B, VHYT14F, VHYT14D, VHYT14C, VHYT14E | Changes data in MARIS |
| 329 | GET | [`/api/v1/yard-tracking/move-reasons/car`](#api-329) | VHYT06I | VHYT06A, VHYT06B | Reads |
| 330 | POST | [`/api/v1/yard-tracking/move-reasons/change`](#api-330) | VHYT06I | VHYT06C, VHYT06D, VHYT06E | Changes data in MARIS |
| 331 | GET | [`/api/v1/yard-tracking/track`](#api-331) | VHYT08I | VHYT08D, VHYT08B, VHYT08F, VHYT08H, VHYT08C, VHYT08A, VH01A02 | Reads |
| 332 | GET | [`/api/v1/yard-tracking/track-report/options`](#api-332) | VHYT02I | WS70A01, VHYT02B | Reads |
| 333 | POST | [`/api/v1/yard-tracking/track-report/print`](#api-333) | VHYT02I | VHYT02A | Prints / submits a report |
| 334 | POST | [`/api/v1/yard-tracking/track/actions`](#api-334) | VHYT08I | VHYT08G | Changes data in MARIS |
| 335 | GET | [`/api/v1/fleet`](#api-335) | Home page, inventory page and every yard / shop map (cars and their places) | VHSW01A | Reads |
| 336 | GET | [`/api/v1/screens/actions`](#api-336) | Older generic screen pages: push buttons not given their own API | — | Reads |
| 337 | POST | [`/api/v1/screens/{screen}/actions/{control}`](#api-337) | Older generic screen pages: push buttons not given their own API | — | Reads (sent as POST) |
| 338 | POST | [`/api/v1/ui/dialogs/{dialog}`](#api-338) | Any old screen that has no clean page yet (run live by the screen engine) | — | Changes data in MARIS |
| 339 | POST | [`/api/v1/ui/open`](#api-339) | Any old screen that has no clean page yet (run live by the screen engine) | — | Reads (sent as POST) |
| 340 | GET | [`/api/v1/ui/screens`](#api-340) | Any old screen that has no clean page yet (run live by the screen engine) | — | Reads |
| 341 | GET | [`/api/v1/ui/state`](#api-341) | Any old screen that has no clean page yet (run live by the screen engine) | — | Reads |
| 342 | POST | [`/api/v1/ui/windows/{window}/events`](#api-342) | Any old screen that has no clean page yet (run live by the screen engine) | — | Changes data in MARIS |

## API details

## Sign-on

Signing on and off with the MARIS group ID and password; keeps the user's session.

<a id="api-1"></a>
### 1. `GET /api/v1/auth/csrf`

**What it does:** Get the CSRF token (also set as the XSRF-TOKEN cookie). Call once before signing on.  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | Sign-on screen (old MRS02I), before signing on |
| Called from (React) | Not called by the React app today (kept for other clients / the old screen's behaviour) |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs:** none.

**Response**

- `200`: { `headerName` (text), `token` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-2"></a>
### 2. `GET /api/v1/auth/me`

**What it does:** The signed-on user group (lets the UI restore its session after a page reload)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | Whole app: restores the session after a browser reload |
| React page(s) | — (in shared/lib/app-state.tsx) |
| Called from (React) | currentSession() — features/auth/api.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs:** none.

**Response**

- `200`: { `user` (text), `role` (text), `group` (text), `update` (yes/no), `signedAt` (text), `menu` (text), `yard` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-3"></a>
### 3. `POST /api/v1/auth/signoff`

**What it does:** Sign off and end the session  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | Every screen: Sign off |
| React page(s) | — (in shared/lib/app-state.tsx) |
| Called from (React) | signOff() — features/auth/api.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs:** none.

**Response**

- `200`: nothing (empty answer)
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-4"></a>
### 4. `POST /api/v1/auth/signon`

**What it does:** Sign on with MARIS group ID and password (legacy program MRS02A). Returns the UI session.  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | Sign-on screen (old MRS02I) |
| React page(s) | — (in features/auth/LoginPage.tsx) |
| Called from (React) | signOn() — features/auth/api.ts |
| Old backend program(s) | MRS02A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| groupId | body (JSON) | text | yes |
| password | body (JSON) | text | yes |

**Response**

- `200`: object
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Car bright

Car bright: thorough cleanings, cleaning and overdue reports.

<a id="api-5"></a>
### 5. `GET /api/v1/car-bright/cleaning`

**What it does:** Cars by last thorough cleaning or cleaning over due (programs VHCBR1X, VHCBR1A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCBR1I (Car Thorough Cleaning Report) |
| React page(s) | CarCleaningPage (in features/carbright/CarCleaningPage.tsx) |
| Called from (React) | listCleaning() — features/carbright/api.ts |
| Old backend program(s) | VHCBR1X, VHCBR1A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| homeYard | query | text |  |
| option | query | text |  |

**Response**

- `200`: { `homeYard` (text), `option` (text), `cleaningDate` (text), `overdueDate` (text), `count` (number), `cars` (list of Car) { `car` (text), `location` (text), `status` (text), `trainIncident` (text), `lastThoroughClean` (text) }, `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-6"></a>
### 6. `POST /api/v1/car-bright/cleaning/print`

**What it does:** Print the report (program VHCBR02)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHCBR2I (Printer Selection Screen) |
| React page(s) | CleaningPrintPage (in features/carbright/CarCleaningPage.tsx) |
| Called from (React) | printCleaning() — features/carbright/api.ts |
| Old backend program(s) | VHCBR02 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| homeYard | body (JSON) | text |  |
| option | body (JSON) | text |  |
| printer | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-7"></a>
### 7. `GET /api/v1/car-bright/home-yards`

**What it does:** The home yards the report accepts (the old screen's list)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCBR1I (Car Thorough Cleaning Report) |
| React page(s) | CarCleaningPage (in features/carbright/CarCleaningPage.tsx) |
| Called from (React) | homeYards() — features/carbright/api.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs:** none.

**Response**

- `200`: list of text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-8"></a>
### 8. `GET /api/v1/car-bright/printers`

**What it does:** Printers (program WS70A01)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCBR2I (Printer Selection Screen) |
| React page(s) | CleaningPrintPage (in features/carbright/CarCleaningPage.tsx) |
| Called from (React) | printers() — features/carbright/api.ts |
| Old backend program(s) | WS70A01 |

**Inputs:** none.

**Response**

- `200`: a list; each item is { `description` (text), `vtam` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-9"></a>
### 9. `POST /api/v1/car-bright/thorough-cleanings`

**What it does:** Add a thorough cleaning for up to 20 cars: checks (VHCBR2C per car), then the update (VHCBP1A)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHCBP1I (Car Thorough Clean Processing Screen) |
| React page(s) | ThoroughCleanPage (in features/carbright/ThoroughCleanPage.tsx) |
| Called from (React) | addCleaning() — features/carbright/api.ts |
| Old backend program(s) | VHCBR2C, VHCBP1A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | body (JSON) | text |  |
| date | body (JSON) | text |  |
| time | body (JSON) | text |  |
| cars | body (JSON) | list of text |  |

**Response**

- `200`: { `message` (text), `cars` (number) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-10"></a>
### 10. `GET /api/v1/car-bright/thorough-cleanings/defaults`

**What it does:** Yards, the default yard, today's revenue date (MM-DD-YYYY) and the time (VHIE01B), for adding cleanings  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCBP1I (Car Thorough Clean Processing Screen) |
| React page(s) | ThoroughCleanPage (in features/carbright/ThoroughCleanPage.tsx) |
| Called from (React) | cleaningDefaults() — features/carbright/api.ts |
| Old backend program(s) | VHIE01B |

**Inputs:** none.

**Response**

- `200`: { `yards` (list of text), `yard` (text), `date` (text), `time` (text), `maxCars` (number) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Car wash

Car wash: recording washes for cars or a whole consist, wash and overdue reports.

<a id="api-11"></a>
### 11. `POST /api/v1/car-wash/car-washes`

**What it does:** Record the wash of up to 10 cars (VHINVB, VHCWA3A, VHCWA3B, then VHCWA3D, which writes)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHCWA3I (Dummy Consist Wash - Add) |
| React page(s) | CarsWashPage (in features/carwash/CarWashUpdatePages.tsx) |
| Called from (React) | washCars() — features/carwash/updateApi.ts |
| Old backend program(s) | VHINVB, VHCWA3A, VHCWA3B, VHCWA3D |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | body (JSON) | text |  |
| date | body (JSON) | text |  |
| time | body (JSON) | text |  |
| consist | body (JSON) | text |  |
| cars | body (JSON) | list of text |  |

**Response**

- `200`: { `message` (text), `cars` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-12"></a>
### 12. `GET /api/v1/car-wash/car-washes/start`

**What it does:** What the single car wash screen starts with: the revenue date (VHIE01B), the dummy consist, the yards  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCWA3I (Dummy Consist Wash - Add) |
| React page(s) | CarsWashPage (in features/carwash/CarWashUpdatePages.tsx) |
| Called from (React) | carsStart() — features/carwash/updateApi.ts |
| Old backend program(s) | VHIE01B |

**Inputs:** none.

**Response**

- `200`: { `washDate` (text), `consist` (text), `yards` (list of text), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-13"></a>
### 13. `GET /api/v1/car-wash/car-washes/time`

**What it does:** The old screen's time check: the HH:MM:SS it stores and its message  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCWA3I (Dummy Consist Wash - Add) |
| React page(s) | CarsWashPage (in features/carwash/CarWashUpdatePages.tsx) |
| Called from (React) | checkTime() — features/carwash/updateApi.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| time | query | text |  |

**Response**

- `200`: { `time` (text), `valid` (yes/no), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-14"></a>
### 14. `POST /api/v1/car-wash/consist-washes`

**What it does:** Record the wash of every car of a consist (VHCWA6, writes)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHCWA2I (Consist Wash - Add) |
| React page(s) | ConsistWashPage (in features/carwash/CarWashUpdatePages.tsx) |
| Called from (React) | washConsist() — features/carwash/updateApi.ts |
| Old backend program(s) | VHCWA6 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| consist | body (JSON) | text |  |
| date | body (JSON) | text |  |
| time | body (JSON) | text |  |
| yard | body (JSON) | text |  |

**Response**

- `200`: { `message` (text), `consist` (Consist) { `consist` (text), `date` (text), `dashNo` (number), `cars` (list of text), `found` (yes/no), `alreadyWashed` (yes/no), `message` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-15"></a>
### 15. `GET /api/v1/car-wash/consist-washes/consist`

**What it does:** The cars of a consist in service on a revenue date, yyyy-MM-dd (VHCWA5, VHCWA3)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCWA2I (Consist Wash - Add) |
| React page(s) | ConsistWashPage (in features/carwash/CarWashUpdatePages.tsx) |
| Called from (React) | findConsist() — features/carwash/updateApi.ts |
| Old backend program(s) | VHCWA5, VHCWA3 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| consist | query | text |  |
| date | query | text |  |

**Response**

- `200`: { `consist` (text), `date` (text), `dashNo` (number), `cars` (list of text), `found` (yes/no), `alreadyWashed` (yes/no), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-16"></a>
### 16. `GET /api/v1/car-wash/consist-washes/start`

**What it does:** What the consist wash screen starts with: the revenue date (VHIE01B), the yards, the first message  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCWA2I (Consist Wash - Add) |
| React page(s) | ConsistWashPage (in features/carwash/CarWashUpdatePages.tsx) |
| Called from (React) | consistStart() — features/carwash/updateApi.ts |
| Old backend program(s) | VHIE01B |

**Inputs:** none.

**Response**

- `200`: { `washDate` (text), `yards` (list of text), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-17"></a>
### 17. `GET /api/v1/car-wash/overdue`

**What it does:** Cars of a home yard whose wash is over due (program VHCWR2A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCWR2I (Car Wash Overdue for Home Yard Report) |
| React page(s) | CarWashOverduePage (in features/carwash/CarWashPages.tsx) |
| Called from (React) | listOverdue() — features/carwash/api.ts |
| Old backend program(s) | VHCWR2A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| homeYard | query | text |  |

**Response**

- `200`: { `homeYard` (text), `count` (number), `maxRowsReached` (yes/no), `note` (text), `cars` (list of OverdueCar) { `car` (text), `lastWashDate` (text), `lastWashTime` (text), `location` (text), `daysOverdue` (number), `totalWashes` (number) }, `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-18"></a>
### 18. `GET /api/v1/car-wash/washes`

**What it does:** Cars washed in a yard between two dates, yyyy-MM-dd (program VHCWR1A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCWR1I (Cars Washed at Yard Report) |
| React page(s) | CarWashesPage (in features/carwash/CarWashPages.tsx) |
| Called from (React) | listWashes() — features/carwash/api.ts |
| Old backend program(s) | VHCWR1A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | query | text |  |
| from | query | text |  |
| to | query | text |  |

**Response**

- `200`: { `yard` (text), `from` (text), `to` (text), `count` (number), `maxRowsReached` (yes/no), `note` (text), `washes` (list of Wash) { `car` (text), `date` (text), `time` (text) }, `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Configuration tracking

Configuration tracking of car equipment.

<a id="api-19"></a>
### 19. `GET /api/v1/config-tracking/cars/options`

**What it does:** The actions, trucks (X / Y) and locations of the car configuration screen (old VHCF01I)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCF01I (Vehicle Component / Configuration Tracking Inventory - 02-20-2006) |
| React page(s) | CarConfigurationPage (in features/configtracking/CarConfigurationPage.tsx) |
| Called from (React) | fetchCarOptions() — features/configtracking/api.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs:** none.

**Response**

- `200`: { `actions` (list of text), `trucks` (list of text), `locations` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-20"></a>
### 20. `GET /api/v1/config-tracking/cars/{car}`

**What it does:** A car's trucks and parts; action as the old list (NO ACTION SELECTED, LIST DATA, ... SERIAL OFF, ... SERIAL ON, GEOMETRY DATA), truck X or Y (old VHCF01I List / Refresh; VHCF01A, VHCF01B ...)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCF01I (Vehicle Component / Configuration Tracking Inventory - 02-20-2006) |
| React page(s) | CarConfigurationPage (in features/configtracking/CarConfigurationPage.tsx) |
| Called from (React) | fetchCar() — features/configtracking/api.ts |
| Old backend program(s) | VHCF01A, VHCF01B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | in the URL | text | yes |
| action | query | text |  |
| truck | query | text |  |

**Response**

- `200`: { `message` (text), `homeYard` (text), `values` (map of text → text), `highlighted` (map of text → text), `updatable` (yes/no), `notices` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-21"></a>
### 21. `POST /api/v1/config-tracking/cars/{car}`

**What it does:** Update: values by the old field name (AXLE-SERIAL-01, X-TRUCK-SERIAL, FLANGE-1 ...), parts to highlight (TRUCK1, AXLE1, DISC1, TM1 ...), employee and location (old VHCF01I Update)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHCF01I (Vehicle Component / Configuration Tracking Inventory - 02-20-2006) |
| React page(s) | CarConfigurationPage (in features/configtracking/CarConfigurationPage.tsx) |
| Called from (React) | updateCar() — features/configtracking/api.ts |
| Old backend program(s) | TRUCK1, AXLE1, DISC1, TM1 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | in the URL | text | yes |
| action | body (JSON) | text |  |
| truck | body (JSON) | text |  |
| values | body (JSON) | map of text → text |  |
| highlight | body (JSON) | list of text |  |
| employee | body (JSON) | text |  |
| location | body (JSON) | text |  |

**Response**

- `200`: { `message` (text), `homeYard` (text), `values` (map of text → text), `highlighted` (map of text → text), `updatable` (yes/no), `notices` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-22"></a>
### 22. `POST /api/v1/config-tracking/cars/{car}/print`

**What it does:** Print the car configuration report on a printer (VTAM name) (old VFCF05I Hard Copy; VHCF05A)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VFCF05I (Print) |
| React page(s) | CarConfigurationPrintPage (in features/configtracking/CarConfigurationPage.tsx) |
| Called from (React) | printCar() — features/configtracking/api.ts |
| Old backend program(s) | VHCF05A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | in the URL | text | yes |
| printer | body (JSON) | text |  |

**Response**

- `200`: nothing (empty answer)
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-23"></a>
### 23. `GET /api/v1/config-tracking/printers`

**What it does:** The printers for the car configuration report (old VFCF05I; WS70A01)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VFCF05I (Print) |
| React page(s) | CarConfigurationPrintPage (in features/configtracking/CarConfigurationPage.tsx) |
| Called from (React) | fetchPrinters() — features/configtracking/api.ts |
| Old backend program(s) | WS70A01 |

**Inputs:** none.

**Response**

- `200`: { `printers` (list of Printer) { `description` (text), `vtamName` (text) }, `warnings` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Configuration tracking queries

Configuration tracking queries and reports.

<a id="api-24"></a>
### 24. `GET /api/v1/config-queries/axles`

**What it does:** An axle (kind=axle) or gear box (kind=gearbox) and its parts (old VHCF06I List; VHCF06A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCF06I (Secondary Repair - Axle Configuration) |
| React page(s) | AxlePage (in features/configqueries/ConfigUpdatePages.tsx) |
| Called from (React) | fetchAxle() — features/configqueries/updatesApi.ts |
| Old backend program(s) | VHCF06A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| kind | query | text |  |
| serial | query | text |  |

**Response**

- `200`: { `message` (text), `values` (map of text → text), `checkable` (list of text), `updatable` (yes/no), `notices` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-25"></a>
### 25. `POST /api/v1/config-queries/axles/update`

**What it does:** Axle / gear box Update: the values typed and the boxes checked (old VHCF06I Update; VHCF06C..M, VHCF01J, VHCF01P)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHCF06I (Secondary Repair - Axle Configuration) |
| React page(s) | AxlePage (in features/configqueries/ConfigUpdatePages.tsx) |
| Called from (React) | updateAxle() — features/configqueries/updatesApi.ts |
| Old backend program(s) | VHCF06C, VHCF01J, VHCF01P |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| kind | body (JSON) | text |  |
| serial | body (JSON) | text |  |
| values | body (JSON) | map of text → text |  |
| checks | body (JSON) | list of text |  |

**Response**

- `200`: { `message` (text), `values` (map of text → text), `checkable` (list of text), `updatable` (yes/no), `notices` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-26"></a>
### 26. `GET /api/v1/config-queries/component-options`

**What it does:** Equipment types, stock numbers, serial statuses and home yards to search components by (old VHCF16I; VHCF16B, C, D)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCF16I (Config Component Inquiry) |
| React page(s) | ComponentsPage (in features/configqueries/ComponentsPage.tsx) |
| Called from (React) | fetchComponentOptions() — features/configqueries/api.ts |
| Old backend program(s) | VHCF16B |

**Inputs:** none.

**Response**

- `200`: { `equipmentTypes` (list of text), `stocks` (list of Stock) { `stock` (text), `description` (text) }, `serialStatuses` (list of text), `homeYards` (list of text), `warnings` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-27"></a>
### 27. `GET /api/v1/config-queries/components`

**What it does:** Components by stock (12-34-56789), serial, status, home yard, equipment type; sort 1 or 2 (old VHCF16I; VHCF16A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCF16I (Config Component Inquiry) |
| React page(s) | ComponentsPage (in features/configqueries/ComponentsPage.tsx) |
| Called from (React) | fetchComponents() — features/configqueries/api.ts |
| Old backend program(s) | VHCF16A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| stock | query | text |  |
| serial | query | text |  |
| status | query | text |  |
| homeYard | query | text |  |
| equipmentType | query | text |  |
| sort | query | text |  |

**Response**

- `200`: { `limitReached` (yes/no), `message` (text), `rows` (list of Component) { `car` (text), `homeYard` (text), `equipmentType` (text), `serial` (text), `trackingCode` (text), `dateRebuilt` (text), `employee` (text), `lastRemovedBy` (text), `manufacturerSerial` (text), `parentEquipmentType` (text), `parentPosition` (text), `parentSerial` (text), `parentStock` (text), `position` (text), `purchaseOrder` (text), `configured` (text), `status` (text), `shopLocation` (text), `stock` (text), `hours` (number) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-28"></a>
### 28. `POST /api/v1/config-queries/serial-add`

**What it does:** Add a serial to stock: date MM-DD-YYYY (old VHCF21I Update; VHCF21C, VHCF21E, VHCF21D)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHCF21I (ADD/SCRAP COMPONENT) |
| React page(s) | SerialAddPage (in features/configqueries/ConfigUpdatePages.tsx) |
| Called from (React) | addSerial() — features/configqueries/updatesApi.ts |
| Old backend program(s) | VHCF21C, VHCF21E, VHCF21D |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| componentType | body (JSON) | text |  |
| stock | body (JSON) | text |  |
| serial | body (JSON) | text |  |
| date | body (JSON) | text |  |

**Response**

- `200`: { `added` (yes/no), `message` (text), `notices` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-29"></a>
### 29. `GET /api/v1/config-queries/serial-add/options`

**What it does:** Component types and the proposed date (old VHCF21I; VHCF21A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCF21I (ADD/SCRAP COMPONENT) |
| React page(s) | SerialAddPage (in features/configqueries/ConfigUpdatePages.tsx) |
| Called from (React) | fetchSerialAddOptions() — features/configqueries/updatesApi.ts |
| Old backend program(s) | VHCF21A |

**Inputs:** none.

**Response**

- `200`: { `componentTypes` (list of text), `actions` (list of text), `date` (text), `notices` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-30"></a>
### 30. `GET /api/v1/config-queries/serial-add/stocks`

**What it does:** A component type's stock numbers (old VHCF21I; VHCF21B)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCF21I (ADD/SCRAP COMPONENT) |
| React page(s) | SerialAddPage (in features/configqueries/ConfigUpdatePages.tsx) |
| Called from (React) | fetchSerialAddStocks() — features/configqueries/updatesApi.ts |
| Old backend program(s) | VHCF21B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| componentType | query | text | yes |

**Response**

- `200`: { `stocks` (list of text), `notices` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-31"></a>
### 31. `GET /api/v1/config-queries/trucks`

**What it does:** A truck and its components; forBuild=true as the build screen shows it, Update enabled or not (old VHCF37I / VHCF35I Retrieve; VHCF35D, VHCF35B, VHCF37F)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCF35I (Truck Build GUI V1 08-29-2008 CGJ); VHCF37I (Truck Rebuilt View GUI) |
| React page(s) | TruckPage (in features/configqueries/ConfigUpdatePages.tsx) |
| Called from (React) | fetchTruck() — features/configqueries/updatesApi.ts |
| Old backend program(s) | VHCF35D, VHCF35B, VHCF37F |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| stock | query | text | yes |
| serial | query | text | yes |
| forBuild | query | yes/no |  |

**Response**

- `200`: { `message` (text), `car` (text), `dateRebuilt` (text), `status` (text), `location` (text), `comments` (text), `components` (list of Component) { `key` (text), `name` (text), `serial` (text), `highlighted` (yes/no) }, `axleParts` (list of AxlePart) { `key` (text), `name` (text), `serial` (text) }, `updatable` (yes/no), `notices` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-32"></a>
### 32. `POST /api/v1/config-queries/trucks/build`

**What it does:** Truck build Update: new serials per part (axle1, axle2, tractionMotor1/2, brakeDisc1/2) are checked and added, or the parts in takeOff come off the truck (old VHCF35I; VHCF35D, VHCF35G, VHCF35H)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHCF35I (Truck Build GUI V1 08-29-2008 CGJ); VHCF37I (Truck Rebuilt View GUI) |
| React page(s) | TruckPage (in features/configqueries/ConfigUpdatePages.tsx) |
| Called from (React) | buildTruck() — features/configqueries/updatesApi.ts |
| Old backend program(s) | VHCF35D, VHCF35G, VHCF35H |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| stock | body (JSON) | text |  |
| serial | body (JSON) | text |  |
| components | body (JSON) | map of text → text |  |
| takeOff | body (JSON) | list of text |  |
| axleParts | body (JSON) | map of text → text |  |
| status | body (JSON) | text |  |
| location | body (JSON) | text |  |
| comments | body (JSON) | text |  |

**Response**

- `200`: { `message` (text), `car` (text), `dateRebuilt` (text), `status` (text), `location` (text), `comments` (text), `components` (list of Component) { `key` (text), `name` (text), `serial` (text), `highlighted` (yes/no) }, `axleParts` (list of AxlePart) { `key` (text), `name` (text), `serial` (text) }, `updatable` (yes/no), `notices` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-33"></a>
### 33. `GET /api/v1/config-queries/trucks/options`

**What it does:** Truck stock numbers, statuses and locations (old VHCF35I / VHCF37I; VHCF35C)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCF35I (Truck Build GUI V1 08-29-2008 CGJ); VHCF37I (Truck Rebuilt View GUI) |
| React page(s) | TruckPage (in features/configqueries/ConfigUpdatePages.tsx) |
| Called from (React) | fetchTruckOptions() — features/configqueries/updatesApi.ts |
| Old backend program(s) | VHCF35C |

**Inputs:** none.

**Response**

- `200`: { `stocks` (list of Stock) { `stock` (text), `description` (text) }, `statuses` (list of text), `locations` (list of text), `notices` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Consist maintenance

Consists: make, split, combine, change and clear trains.

<a id="api-34"></a>
### 34. `GET /api/v1/consist/car-location/{car}`

**What it does:** Move a car: where it is (old VHCY01I; VHCY1A4)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCY01I (Change Yard) |
| React page(s) | CarLocationPage (in features/consist/ConsistMaintenancePages.tsx) |
| Called from (React) | carLocation() — features/consist/maintenanceApi.ts |
| Old backend program(s) | VHCY1A4 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | in the URL | text | yes |

**Response**

- `200`: { `car` (text), `currentLocation` (text), `track` (text), `position` (text), `movable` (yes/no), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-35"></a>
### 35. `POST /api/v1/consist/car-location/{car}/move`

**What it does:** Move a car to a new location (old VHCY01I; VHCY1A1/2, VHVM1A2, VHCY1A3)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHCY01I (Change Yard) |
| React page(s) | CarLocationPage, ConsistMaintenancePage, SplitConsistPage, TrainSwapPage (in features/consist/ConsistMaintenancePages.tsx) |
| Called from (React) | consistPost() — features/consist/maintenanceApi.ts; moveCar() — features/consist/maintenanceApi.ts |
| Old backend program(s) | VHCY1A1, VHVM1A2, VHCY1A3 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | in the URL | text | yes |
| location | body (JSON) | text |  |

**Response**

- `200`: { `message` (text), `notices` (list of text), `moved` (yes/no) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-36"></a>
### 36. `POST /api/v1/consist/change`

**What it does:** Change consist: Update with new cars (old VHCC01I; VHCC011..017)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHCC01I (Change Consist) |
| React page(s) | ConsistMaintenancePage, SplitConsistPage, TrainSwapPage (in features/consist/ConsistMaintenancePages.tsx) |
| Called from (React) | consistPost() — features/consist/maintenanceApi.ts |
| Old backend program(s) | VHCC011 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| consist | body (JSON) | text |  |
| newCars | body (JSON) | list of text |  |
| answers | body (JSON) | map of text → yes/no |  |

**Response**

- `200`: { `message` (text), `notices` (list of text), `question` (Question) { `name` (text), `text` (text) }, `fields` (map of text → text), `cars` (list of map of text → text), `swaps` (list of map of text → text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-37"></a>
### 37. `POST /api/v1/consist/change/list`

**What it does:** Change consist: the consist's cars (VHCC01IS-TEXT)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHCC01I (Change Consist) |
| React page(s) | ConsistMaintenancePage, SplitConsistPage, TrainSwapPage (in features/consist/ConsistMaintenancePages.tsx) |
| Called from (React) | consistPost() — features/consist/maintenanceApi.ts |
| Old backend program(s) | VHCC01IS |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| consist | body (JSON) | text |  |

**Response**

- `200`: { `message` (text), `notices` (list of text), `question` (Question) { `name` (text), `text` (text) }, `fields` (map of text → text), `cars` (list of map of text → text), `swaps` (list of map of text → text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-38"></a>
### 38. `GET /api/v1/consist/clear-train`

**What it does:** Clear train: the screen as it opens (VHCT01IS-INIT)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCT01I (Clear Train) |
| React page(s) | ConsistMaintenancePage (in features/consist/ConsistMaintenancePages.tsx) |
| Called from (React) | clearTrainStart() — features/consist/maintenanceApi.ts |
| Old backend program(s) | VHCT01IS |

**Inputs:** none.

**Response**

- `200`: { `message` (text), `notices` (list of text), `question` (Question) { `name` (text), `text` (text) }, `fields` (map of text → text), `cars` (list of map of text → text), `swaps` (list of map of text → text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-39"></a>
### 39. `POST /api/v1/consist/clear-train`

**What it does:** Clear train: Clear Train (old VHCT01I; VHCT011..019, VHCT01A)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHCT01I (Clear Train) |
| React page(s) | ConsistMaintenancePage, SplitConsistPage, TrainSwapPage (in features/consist/ConsistMaintenancePages.tsx) |
| Called from (React) | consistPost() — features/consist/maintenanceApi.ts |
| Old backend program(s) | VHCT011, VHCT01A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| consist | body (JSON) | text |  |
| time | body (JSON) | text |  |
| yard | body (JSON) | text |  |
| madeInError | body (JSON) | text |  |
| answers | body (JSON) | map of text → yes/no |  |

**Response**

- `200`: { `message` (text), `notices` (list of text), `question` (Question) { `name` (text), `text` (text) }, `fields` (map of text → text), `cars` (list of map of text → text), `swaps` (list of map of text → text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-40"></a>
### 40. `POST /api/v1/consist/combine`

**What it does:** Combine trains: Combine (old VHCM01I; VHCM011..018)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHCM01I (Combine Train) |
| React page(s) | ConsistMaintenancePage, SplitConsistPage, TrainSwapPage (in features/consist/ConsistMaintenancePages.tsx) |
| Called from (React) | consistPost() — features/consist/maintenanceApi.ts |
| Old backend program(s) | VHCM011 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| combineTrain | body (JSON) | text |  |
| train | body (JSON) | text |  |
| beforeAfter | body (JSON) | text |  |
| newTrain | body (JSON) | text |  |
| time | body (JSON) | text |  |
| location | body (JSON) | text |  |
| answers | body (JSON) | map of text → yes/no |  |

**Response**

- `200`: { `message` (text), `notices` (list of text), `question` (Question) { `name` (text), `text` (text) }, `fields` (map of text → text), `cars` (list of map of text → text), `swaps` (list of map of text → text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-41"></a>
### 41. `POST /api/v1/consist/combine/list`

**What it does:** Combine trains: the two trains' cars (VHC01IS-COM-TRAIN, VHCM01IS-LIST)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHCM01I (Combine Train) |
| React page(s) | ConsistMaintenancePage, SplitConsistPage, TrainSwapPage (in features/consist/ConsistMaintenancePages.tsx) |
| Called from (React) | consistPost() — features/consist/maintenanceApi.ts |
| Old backend program(s) | VHC01IS, VHCM01IS |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| combineTrain | body (JSON) | text |  |
| train | body (JSON) | text |  |
| beforeAfter | body (JSON) | text |  |
| newTrain | body (JSON) | text |  |
| time | body (JSON) | text |  |
| location | body (JSON) | text |  |
| answers | body (JSON) | map of text → yes/no |  |

**Response**

- `200`: { `message` (text), `notices` (list of text), `question` (Question) { `name` (text), `text` (text) }, `fields` (map of text → text), `cars` (list of map of text → text), `swaps` (list of map of text → text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-42"></a>
### 42. `POST /api/v1/consist/make-train`

**What it does:** Make train: Create (old VHMT01I; VHMT011..016)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHMT01I (Make Train) |
| React page(s) | ConsistMaintenancePage, SplitConsistPage, TrainSwapPage (in features/consist/ConsistMaintenancePages.tsx) |
| Called from (React) | consistPost() — features/consist/maintenanceApi.ts |
| Old backend program(s) | VHMT011 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| consist | body (JSON) | text |  |
| date | body (JSON) | text |  |
| time | body (JSON) | text |  |
| cars | body (JSON) | list of text |  |
| answers | body (JSON) | map of text → yes/no |  |

**Response**

- `200`: { `message` (text), `notices` (list of text), `question` (Question) { `name` (text), `text` (text) }, `fields` (map of text → text), `cars` (list of map of text → text), `swaps` (list of map of text → text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-43"></a>
### 43. `POST /api/v1/consist/make-train/check`

**What it does:** Make train: the consist typed (VHMT01IS-YT-CON)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHMT01I (Make Train) |
| React page(s) | ConsistMaintenancePage, SplitConsistPage, TrainSwapPage (in features/consist/ConsistMaintenancePages.tsx) |
| Called from (React) | consistPost() — features/consist/maintenanceApi.ts |
| Old backend program(s) | VHMT01IS |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| consist | body (JSON) | text |  |

**Response**

- `200`: { `message` (text), `notices` (list of text), `question` (Question) { `name` (text), `text` (text) }, `fields` (map of text → text), `cars` (list of map of text → text), `swaps` (list of map of text → text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-44"></a>
### 44. `POST /api/v1/consist/split`

**What it does:** Split consist: Update at the chosen car (old VHSC01I)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHSC01I (Split Consist) |
| React page(s) | ConsistMaintenancePage, SplitConsistPage, TrainSwapPage (in features/consist/ConsistMaintenancePages.tsx) |
| Called from (React) | consistPost() — features/consist/maintenanceApi.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| consist | body (JSON) | text |  |
| atCar | body (JSON) | number |  |
| leftConsist | body (JSON) | text |  |
| rightConsist | body (JSON) | text |  |
| splitTime | body (JSON) | text |  |
| splitLocation | body (JSON) | text |  |
| answers | body (JSON) | map of text → yes/no |  |

**Response**

- `200`: { `message` (text), `notices` (list of text), `question` (Question) { `name` (text), `text` (text) }, `fields` (map of text → text), `cars` (list of map of text → text), `swaps` (list of map of text → text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-45"></a>
### 45. `POST /api/v1/consist/split/list`

**What it does:** Split consist: the consist's cars (VHSC01IS-ORG-CON)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHSC01I (Split Consist) |
| React page(s) | ConsistMaintenancePage, SplitConsistPage, TrainSwapPage (in features/consist/ConsistMaintenancePages.tsx) |
| Called from (React) | consistPost() — features/consist/maintenanceApi.ts |
| Old backend program(s) | VHSC01IS |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| consist | body (JSON) | text |  |

**Response**

- `200`: { `message` (text), `notices` (list of text), `question` (Question) { `name` (text), `text` (text) }, `fields` (map of text → text), `cars` (list of map of text → text), `swaps` (list of map of text → text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-46"></a>
### 46. `POST /api/v1/consist/swap`

**What it does:** Train swap: pairs added to the swap list, then (update=true) Update (old VHTS01I)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHTS01I (Train Swap) |
| React page(s) | ConsistMaintenancePage, SplitConsistPage, TrainSwapPage (in features/consist/ConsistMaintenancePages.tsx) |
| Called from (React) | consistPost() — features/consist/maintenanceApi.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| pairs | body (JSON) | list of list of text |  |
| update | body (JSON) | yes/no |  |
| answers | body (JSON) | map of text → yes/no |  |

**Response**

- `200`: { `message` (text), `notices` (list of text), `question` (Question) { `name` (text), `text` (text) }, `fields` (map of text → text), `cars` (list of map of text → text), `swaps` (list of map of text → text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Consist: lay-up and reconfigure

Consist lay-up and reconfiguration.

<a id="api-47"></a>
### 47. `POST /api/v1/consist/lay-up`

**What it does:** VHLT01I Lay-up Train (writes)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHLT01I (Pseudo Train Lay-up Screen) |
| React page(s) | ConsistMaintenancePage, LayUpPage, SplitConsistPage, TrainSwapPage (in features/consist/ConsistMaintenancePages.tsx, features/consist/TrainPages.tsx) |
| Called from (React) | consistPost() — features/consist/maintenanceApi.ts; layUpTrain() — features/consist/trainsApi.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | body (JSON) | text |  |
| track | body (JSON) | text |  |
| consist | body (JSON) | text |  |
| time | body (JSON) | text |  |

**Response**

- `200`: { `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-48"></a>
### 48. `GET /api/v1/consist/lay-up/options`

**What it does:** VHLT01I opening: the yards, the user group's yard and the time  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHLT01I (Pseudo Train Lay-up Screen) |
| React page(s) | LayUpPage (in features/consist/TrainPages.tsx) |
| Called from (React) | fetchLayUpOptions() — features/consist/trainsApi.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs:** none.

**Response**

- `200`: { `yards` (list of text), `yard` (text), `time` (text), `revenueDate` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-49"></a>
### 49. `GET /api/v1/consist/lay-up/tracks`

**What it does:** VHLT01I: a yard's transfer / storage tracks  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHLT01I (Pseudo Train Lay-up Screen) |
| React page(s) | LayUpPage (in features/consist/TrainPages.tsx) |
| Called from (React) | fetchLayUpTracks() — features/consist/trainsApi.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | query | text | yes |

**Response**

- `200`: list of text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-50"></a>
### 50. `GET /api/v1/consist/lay-up/trains/{consist}`

**What it does:** VHLT01I train check: may the train be laid up  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHLT01I (Pseudo Train Lay-up Screen) |
| React page(s) | LayUpPage (in features/consist/TrainPages.tsx) |
| Called from (React) | checkLayUpTrain() — features/consist/trainsApi.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| consist | in the URL | text | yes |

**Response**

- `200`: { `consist` (text), `layUp` (yes/no), `pseudoConsist` (text), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-51"></a>
### 51. `POST /api/v1/consist/reconfigure`

**What it does:** VHTR01I Reconfigure (writes once confirmed; unconfirmed it returns VHTR02I's question)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHTR01I (Pseudo Train Reconfigure) |
| React page(s) | ConsistMaintenancePage, ReconfigurePage, SplitConsistPage, TrainSwapPage (in features/consist/ConsistMaintenancePages.tsx, features/consist/TrainPages.tsx) |
| Called from (React) | consistPost() — features/consist/maintenanceApi.ts; reconfigureTrain() — features/consist/trainsApi.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| steps | body (JSON) | Steps { `action` (number), `consist` (text), `leftConsist` (text), `rightConsist` (text), `pseudo` (text), `splits` (list of number) } |  |
| yard | body (JSON) | text |  |
| track | body (JSON) | text |  |
| time | body (JSON) | text |  |
| confirmed | body (JSON) | yes/no |  |

**Response**

- `200`: { `message` (text), `question` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-52"></a>
### 52. `GET /api/v1/consist/reconfigure/options`

**What it does:** VHTR01I opening: the yards, the time and the split buttons' car positions  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHTR01I (Pseudo Train Reconfigure) |
| React page(s) | ReconfigurePage (in features/consist/TrainPages.tsx) |
| Called from (React) | fetchReconfigureOptions() — features/consist/trainsApi.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs:** none.

**Response**

- `200`: { `yards` (list of text), `time` (text), `splitPositions` (list of number) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-53"></a>
### 53. `POST /api/v1/consist/reconfigure/state`

**What it does:** VHTR01I after the user's steps: the trains, the message and the enabled buttons  
**Kind:** Reads (sent as POST)

| | |
|---|---|
| Old screen(s) | VHTR01I (Pseudo Train Reconfigure) |
| React page(s) | ConsistMaintenancePage, ReconfigurePage, SplitConsistPage, TrainSwapPage (in features/consist/ConsistMaintenancePages.tsx, features/consist/TrainPages.tsx) |
| Called from (React) | consistPost() — features/consist/maintenanceApi.ts; reconfigureState() — features/consist/trainsApi.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| action | body (JSON) | number |  |
| consist | body (JSON) | text |  |
| leftConsist | body (JSON) | text |  |
| rightConsist | body (JSON) | text |  |
| pseudo | body (JSON) | text |  |
| splits | body (JSON) | list of number |  |

**Response**

- `200`: { `cars` (list of text), `left` (Consist) { `consist` (text), `cars` (list of text) }, `right` (Consist) { `consist` (text), `cars` (list of text) }, `newPseudo` (text), `reconfigure` (yes/no), `split` (yes/no), `pseudoEnabled` (yes/no), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-54"></a>
### 54. `GET /api/v1/consist/reconfigure/tracks`

**What it does:** VHTR01I: a yard's transfer / storage tracks  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHTR01I (Pseudo Train Reconfigure) |
| React page(s) | ReconfigurePage (in features/consist/TrainPages.tsx) |
| Called from (React) | fetchReconfigureTracks() — features/consist/trainsApi.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | query | text | yes |

**Response**

- `200`: list of text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## ICS reports

The ICS / MARIS messages report of a revenue date.

<a id="api-55"></a>
### 55. `GET /api/v1/ics/messages`

**What it does:** ICS / MARIS messages received on a revenue date (program VHIC31A, at most 150 rows)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHIC31I (ICS / MARIS Message Received Report V.July .03.01) |
| React page(s) | IcsReportPage (in features/ics/IcsReportPage.tsx) |
| Called from (React) | fetchMessages() — features/ics/api.ts |
| Old backend program(s) | VHIC31A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| revenueDate | query | text |  |
| order | query | text |  |
| groupBy | query | text |  |
| yard | query | text |  |
| location | query | text |  |
| messageCode | query | text |  |

**Response**

- `200`: { `revenueDate` (text), `count` (number), `maxRowsReached` (yes/no), `messages` (list of Message) { `received` (text), `type` (text), `consist` (text), `consistTo` (text), `size` (number), `location` (text), `icsLocation` (text), `direction` (text), `inZone` (text), `created` (text), `icsCreated` (text), `sequence` (number), `processed` (text), `function` (text), `completed` (text), `revenueDate` (text), `cars` (list of text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-56"></a>
### 56. `POST /api/v1/ics/messages/print`

**What it does:** Print the report on a MARIS printer (program VHIC30E)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHIC30I (ICS Reports Criteria Selection Window) |
| React page(s) | IcsCriteriaPage (in features/ics/IcsReportPage.tsx) |
| Called from (React) | printReport() — features/ics/api.ts |
| Old backend program(s) | VHIC30E |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| revenueDate | body (JSON) | text |  |
| order | body (JSON) | text |  |
| groupBy | body (JSON) | text |  |
| yard | body (JSON) | text |  |
| location | body (JSON) | text |  |
| messageCode | body (JSON) | text |  |
| printer | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-57"></a>
### 57. `GET /api/v1/ics/options`

**What it does:** Printers, revenue date and the yard / location / message code lists (programs WS70A01, VHIC30A, VHRT04A, VHIC30B, VHIC30C)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHIC30I (ICS Reports Criteria Selection Window) |
| React page(s) | IcsCriteriaPage (in features/ics/IcsReportPage.tsx) |
| Called from (React) | fetchOptions() — features/ics/api.ts |
| Old backend program(s) | WS70A01, VHIC30A, VHRT04A, VHIC30B, VHIC30C |

**Inputs:** none.

**Response**

- `200`: { `revenueDate` (text), `printers` (list of Printer) { `description` (text), `vtam` (text), `name` (text), `server` (text) }, `yards` (list of Code) { `code` (text), `description` (text) }, `locations` (list of Code) { `code` (text), `description` (text) }, `messageCodes` (list of Code) { `code` (text), `description` (text) }, `warnings` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Incident events

The incident / event log and the event worksheet of a revenue date.

<a id="api-58"></a>
### 58. `GET /api/v1/incident-events/cars/{car}/consist`

**What it does:** The consist a car is in (program VHIE03H)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHIE06I (Train or Car Look Up) |
| React page(s) | ConsistLookupPage (in features/incidentevents/IncidentEventsPages.tsx) |
| Called from (React) | consistOfCar() — features/incidentevents/api.ts |
| Old backend program(s) | VHIE03H |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | in the URL | text | yes |

**Response**

- `200`: { `car` (text), `consist` (text), `con` (text), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-59"></a>
### 59. `GET /api/v1/incident-events/consists/{consist}/cars`

**What it does:** The cars of a consist, in train order (program VHIE06A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHIE06I (Train or Car Look Up) |
| React page(s) | ConsistLookupPage (in features/incidentevents/IncidentEventsPages.tsx) |
| Called from (React) | consistCars() — features/incidentevents/api.ts |
| Old backend program(s) | VHIE06A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| consist | in the URL | text | yes |

**Response**

- `200`: { `consist` (text), `cars` (list of text), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-60"></a>
### 60. `GET /api/v1/incident-events/incidents`

**What it does:** Incidents between two revenue dates, yyyy-MM-dd (program VHIE01A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHIE01I (Revenue Incident Log) |
| React page(s) | IncidentLogPage (in features/incidentevents/IncidentEventsPages.tsx) |
| Called from (React) | listIncidents() — features/incidentevents/api.ts |
| Old backend program(s) | VHIE01A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| from | query | text |  |
| to | query | text |  |

**Response**

- `200`: { `from` (text), `to` (text), `count` (number), `incidents` (list of Incident) { `revenueDate` (text), `incident` (text), `car` (text), `status` (text), `symptom` (text), `time` (text), `speed` (text), `direction` (text), `location` (text), `consist` (text), `narrative` (text) }, `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-61"></a>
### 61. `POST /api/v1/incident-events/incidents/print`

**What it does:** Print the log (program VHIE02A)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHIE02I (Reports Criteria Selection Window) |
| React page(s) | ReportPrinterPage (in features/incidentevents/IncidentEventsPages.tsx) |
| Called from (React) | printIncidents() — features/incidentevents/api.ts |
| Old backend program(s) | VHIE02A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| from | body (JSON) | text |  |
| to | body (JSON) | text |  |
| printer | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-62"></a>
### 62. `GET /api/v1/incident-events/printers`

**What it does:** Printers (program WS70A01)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHIE02I (Reports Criteria Selection Window) |
| React page(s) | ReportPrinterPage (in features/incidentevents/IncidentEventsPages.tsx) |
| Called from (React) | printers() — features/incidentevents/api.ts |
| Old backend program(s) | WS70A01 |

**Inputs:** none.

**Response**

- `200`: a list; each item is { `description` (text), `vtam` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-63"></a>
### 63. `GET /api/v1/incident-events/revenue-date`

**What it does:** The revenue date the log starts with (program VHIE01B)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHIE01I (Revenue Incident Log) |
| React page(s) | IncidentLogPage (in features/incidentevents/IncidentEventsPages.tsx) |
| Called from (React) | revenueDate() — features/incidentevents/api.ts |
| Old backend program(s) | VHIE01B |

**Inputs:** none.

**Response**

- `200`: { `revenueDate` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-64"></a>
### 64. `GET /api/v1/incident-events/worksheet/cars/{car}/consist`

**What it does:** The consist a car runs in (program VHIE03H)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHIE03I (Revenue Event Log) |
| React page(s) | WorksheetPage (in features/incidentevents/WorksheetPages.tsx) |
| Called from (React) | worksheetConsistOfCar() — features/incidentevents/api.ts |
| Old backend program(s) | VHIE03H |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | in the URL | text | yes |

**Response**

- `200`: { `consist` (text), `cars` (list of text), `inService` (InService) { `binDash` (number), `timeInService` (text), `dateInServiceRev` (text), `dateInService` (text) }, `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-65"></a>
### 65. `POST /api/v1/incident-events/worksheet/consist-cars`

**What it does:** The cars of a consist on a date, or as an event recorded it (program VHIE03G)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHIE03I (Revenue Event Log) |
| React page(s) | WorksheetPage (in features/incidentevents/WorksheetPages.tsx) |
| Called from (React) | worksheetConsistCars() — features/incidentevents/api.ts |
| Old backend program(s) | VHIE03G |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| consist | body (JSON) | text |  |
| date | body (JSON) | text |  |
| inService | body (JSON) | InService { `binDash` (number), `timeInService` (text), `dateInServiceRev` (text), `dateInService` (text) } |  |

**Response**

- `200`: { `consist` (text), `cars` (list of text), `inService` (InService) { `binDash` (number), `timeInService` (text), `dateInServiceRev` (text), `dateInService` (text) }, `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-66"></a>
### 66. `GET /api/v1/incident-events/worksheet/events`

**What it does:** The events of a revenue date, yyyy-MM-dd (program VHIE03A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHIE03I (Revenue Event Log) |
| React page(s) | WorksheetPage (in features/incidentevents/WorksheetPages.tsx) |
| Called from (React) | worksheetEvents() — features/incidentevents/api.ts |
| Old backend program(s) | VHIE03A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| date | query | text | yes |

**Response**

- `200`: { `date` (text), `events` (list of Event) { `number` (number), `eventId` (text), `hasIncident` (yes/no), `consist` (text), `location` (text), `direction` (text), `speed` (text), `time` (text), `symptom` (text), `car` (text), `technician` (text), `narrative` (text), `trackingCode` (text), `actionCode` (text), `actionText` (text), `incident` (text), `dateInServiceRev` (text), `dateInService` (text), `timeInService` (text), `binDash` (number), `userGroup` (text) }, `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-67"></a>
### 67. `POST /api/v1/incident-events/worksheet/events`

**What it does:** Add an event to the current revenue date (programs VHINC6A, VHIE03E, VHIE04A)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHIE03I (Revenue Event Log) |
| React page(s) | WorksheetPage (in features/incidentevents/WorksheetPages.tsx) |
| Called from (React) | addEvent() — features/incidentevents/api.ts |
| Old backend program(s) | VHINC6A, VHIE03E, VHIE04A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | body (JSON) | text |  |
| consist | body (JSON) | text |  |
| location | body (JSON) | text |  |
| direction | body (JSON) | text |  |
| speed | body (JSON) | text |  |
| time | body (JSON) | text |  |
| symptom | body (JSON) | text |  |
| narrative | body (JSON) | text |  |
| technician | body (JSON) | text |  |
| trackingCode | body (JSON) | text |  |
| actionCode | body (JSON) | text |  |
| incident | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-68"></a>
### 68. `POST /api/v1/incident-events/worksheet/events/{date}/{number}`

**What it does:** Save an event's changes (the same as PUT, for clients that send only GET and POST)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHIE03I (Revenue Event Log); VHIE04I (Event Log Detail) |
| React page(s) | EventDetailPage, WorksheetPage (in features/incidentevents/WorksheetPages.tsx) |
| Called from (React) | updateEvent() — features/incidentevents/api.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| date | in the URL | text | yes |
| number | in the URL | number | yes |
| car | body (JSON) | text |  |
| consist | body (JSON) | text |  |
| location | body (JSON) | text |  |
| direction | body (JSON) | text |  |
| speed | body (JSON) | text |  |
| time | body (JSON) | text |  |
| symptom | body (JSON) | text |  |
| narrative | body (JSON) | text |  |
| technician | body (JSON) | text |  |
| trackingCode | body (JSON) | text |  |
| actionCode | body (JSON) | text |  |
| incident | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-69"></a>
### 69. `PUT /api/v1/incident-events/worksheet/events/{date}/{number}`

**What it does:** Save an event's changes (program VHIE04B)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | — |
| Called from (React) | Not called by the React app today (kept for other clients / the old screen's behaviour) |
| Old backend program(s) | VHIE04B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| date | in the URL | text | yes |
| number | in the URL | number | yes |
| car | body (JSON) | text |  |
| consist | body (JSON) | text |  |
| location | body (JSON) | text |  |
| direction | body (JSON) | text |  |
| speed | body (JSON) | text |  |
| time | body (JSON) | text |  |
| symptom | body (JSON) | text |  |
| narrative | body (JSON) | text |  |
| technician | body (JSON) | text |  |
| trackingCode | body (JSON) | text |  |
| actionCode | body (JSON) | text |  |
| incident | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-70"></a>
### 70. `DELETE /api/v1/incident-events/worksheet/events/{date}/{number}`

**What it does:** Delete an event (program VHIE04B with the delete flag); the body is the event as shown  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | — |
| Called from (React) | Not called by the React app today (kept for other clients / the old screen's behaviour) |
| Old backend program(s) | VHIE04B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| date | in the URL | text | yes |
| number | in the URL | number | yes |
| car | body (JSON) | text |  |
| consist | body (JSON) | text |  |
| location | body (JSON) | text |  |
| direction | body (JSON) | text |  |
| speed | body (JSON) | text |  |
| time | body (JSON) | text |  |
| symptom | body (JSON) | text |  |
| narrative | body (JSON) | text |  |
| technician | body (JSON) | text |  |
| trackingCode | body (JSON) | text |  |
| actionCode | body (JSON) | text |  |
| incident | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-71"></a>
### 71. `GET /api/v1/incident-events/worksheet/events/{date}/{number}/corrective-action`

**What it does:** An event's narrative and corrective action (program VHIE04C)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHIE03I (Revenue Event Log); VHIE04I (Event Log Detail) |
| React page(s) | EventDetailPage, WorksheetPage (in features/incidentevents/WorksheetPages.tsx) |
| Called from (React) | correctiveAction() — features/incidentevents/api.ts |
| Old backend program(s) | VHIE04C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| date | in the URL | text | yes |
| number | in the URL | number | yes |

**Response**

- `200`: { `hasCorrectiveAction` (yes/no), `correctiveAction` (text), `narrative` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-72"></a>
### 72. `POST /api/v1/incident-events/worksheet/events/{date}/{number}/delete`

**What it does:** Delete an event (the same as DELETE, for clients that send only GET and POST)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHIE03I (Revenue Event Log); VHIE04I (Event Log Detail) |
| React page(s) | EventDetailPage, WorksheetPage (in features/incidentevents/WorksheetPages.tsx) |
| Called from (React) | deleteEvent() — features/incidentevents/api.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| date | in the URL | text | yes |
| number | in the URL | number | yes |
| car | body (JSON) | text |  |
| consist | body (JSON) | text |  |
| location | body (JSON) | text |  |
| direction | body (JSON) | text |  |
| speed | body (JSON) | text |  |
| time | body (JSON) | text |  |
| symptom | body (JSON) | text |  |
| narrative | body (JSON) | text |  |
| technician | body (JSON) | text |  |
| trackingCode | body (JSON) | text |  |
| actionCode | body (JSON) | text |  |
| incident | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-73"></a>
### 73. `POST /api/v1/incident-events/worksheet/events/{date}/{number}/incident`

**What it does:** File an incident for an event (VHEVLX / VHEVLY / VHEVL1F / VHINC1X, then VHIE04B and VHINC3A)  
**Kind:** Reads (sent as POST)

| | |
|---|---|
| Old screen(s) | VHIE03I (Revenue Event Log); VHIE04I (Event Log Detail) |
| React page(s) | EventDetailPage, WorksheetPage (in features/incidentevents/WorksheetPages.tsx) |
| Called from (React) | fileIncident() — features/incidentevents/api.ts |
| Old backend program(s) | VHEVLX, VHEVLY, VHEVL1F, VHINC1X, VHIE04B, VHINC3A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| date | in the URL | text | yes |
| number | in the URL | number | yes |
| car | body (JSON) | text |  |
| consist | body (JSON) | text |  |
| location | body (JSON) | text |  |
| direction | body (JSON) | text |  |
| speed | body (JSON) | text |  |
| time | body (JSON) | text |  |
| symptom | body (JSON) | text |  |
| narrative | body (JSON) | text |  |
| technician | body (JSON) | text |  |
| trackingCode | body (JSON) | text |  |
| actionCode | body (JSON) | text |  |
| incident | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-74"></a>
### 74. `GET /api/v1/incident-events/worksheet/options`

**What it does:** Revenue date, code lists and create-incident access (programs VHIE01B, VHIE04D, VHIE03B/C/D, VH01A02)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHIE03I (Revenue Event Log); VHIE04I (Event Log Detail) |
| React page(s) | EventDetailPage, WorksheetPage (in features/incidentevents/WorksheetPages.tsx) |
| Called from (React) | worksheetOptions() — features/incidentevents/api.ts |
| Old backend program(s) | VHIE01B, VHIE04D, VHIE03B, VH01A02 |

**Inputs:** none.

**Response**

- `200`: { `revenueDate` (text), `today` (text), `symptoms` (list of Code) { `code` (text), `description` (text) }, `technicians` (list of Code) { `code` (text), `description` (text) }, `actions` (list of Code) { `code` (text), `description` (text) }, `trackingCodes` (list of Code) { `code` (text), `description` (text) }, `createAllowed` (yes/no), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-75"></a>
### 75. `GET /api/v1/incident-events/worksheet/symptom-history/{symptom}`

**What it does:** Events and incidents of a symptom code over the last N days (programs VHIE07C, VHIE07A, VHIE07B)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHIE07I (Search Event and Incident Data) |
| React page(s) | SymptomHistoryPage (in features/incidentevents/WorksheetPages.tsx) |
| Called from (React) | symptomHistory() — features/incidentevents/api.ts |
| Old backend program(s) | VHIE07C, VHIE07A, VHIE07B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| symptom | in the URL | text | yes |
| days | query | number |  |

**Response**

- `200`: { `symptom` (text), `days` (number), `from` (text), `to` (text), `events` (number), `incidents` (number), `rows` (list of IncidentEventsSymptomHistoryService.Row) { `type` (text), `car` (text), `symptom` (text), `dateInService` (text), `timeInService` (text), `consist` (text), `incident` (text), `cars` (list of text), `narrative` (text) }, `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-76"></a>
### 76. `GET /api/v1/incident-events/worksheet/symptoms/{symptom}`

**What it does:** A symptom code's text (program VHIE04D)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | — |
| Called from (React) | Not called by the React app today (kept for other clients / the old screen's behaviour) |
| Old backend program(s) | VHIE04D |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| symptom | in the URL | text | yes |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Incidents

Creating and changing incidents: car, revenue, train and never-go incidents, and the incident narrative windows.

<a id="api-77"></a>
### 77. `POST /api/v1/incidents/car-incident`

**What it does:** Create an event / shop / miscellaneous incident of a car (VHINC6A, VHINC1A, VHINCXA, AFCXVLD checks; VHINVB, VHINCZ, form VHINC3A)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHINC03I (Vehicle Tracking) |
| React page(s) | CarIncidentPage (in features/incidents/IncidentEntryPages.tsx) |
| Called from (React) | createCar() — features/incidents/api.ts |
| Old backend program(s) | VHINC6A, VHINC1A, AFCXVLD, VHINVB, VHINCZ, VHINC3A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| type | body (JSON) | text |  |
| carNo | body (JSON) | text |  |
| symptom | body (JSON) | text |  |
| discovery | body (JSON) | text |  |
| date | body (JSON) | text |  |
| time | body (JSON) | text |  |
| location | body (JSON) | text |  |
| narrative | body (JSON) | text |  |

**Response**

- `200`: { `message` (text), `incidentNo` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-78"></a>
### 78. `GET /api/v1/incidents/car-incident/options`

**What it does:** A new event (EVT), shop (SHN) or miscellaneous (MSC) incident: title, today's date (VHCI02G), discovered durations (VHINCXA)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHINC03I (Vehicle Tracking) |
| React page(s) | CarIncidentPage (in features/incidents/IncidentEntryPages.tsx) |
| Called from (React) | carOptions() — features/incidents/api.ts |
| Old backend program(s) | VHCI02G |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| type | query | text | yes |

**Response**

- `200`: { `type` (text), `title` (text), `date` (text), `discoveries` (list of Discovery) { `code` (text), `description` (text) }, `fixedDiscovery` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-79"></a>
### 79. `GET /api/v1/incidents/car-incident/symptoms/{symptom}/narrative`

**What it does:** A symptom's standard narrative (VHINC3B)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHINC03I (Vehicle Tracking) |
| React page(s) | CarIncidentPage (in features/incidents/IncidentEntryPages.tsx) |
| Called from (React) | symptomNarrative() — features/incidents/api.ts |
| Old backend program(s) | VHINC3B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| symptom | in the URL | text | yes |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-80"></a>
### 80. `POST /api/v1/incidents/revenue`

**What it does:** Create a revenue incident of a car (VH01A02 access; VHINC6A, VHINC1A, AFCXVLD, VHXREVC checks; VHINVC, VHINCX, form VHINC3C)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHINC06I (Vehicle Tracking (Incident Veh - Revenue)) |
| React page(s) | RevenueIncidentPage (in features/incidents/IncidentEntryPages.tsx) |
| Called from (React) | createRevenue() — features/incidents/api.ts |
| Old backend program(s) | VH01A02, VHINC6A, VHINC1A, AFCXVLD, VHXREVC, VHINVC, VHINCX, VHINC3C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| carNo | body (JSON) | text |  |
| symptom | body (JSON) | text |  |
| date | body (JSON) | text |  |
| time | body (JSON) | text |  |
| speed | body (JSON) | text |  |
| direction | body (JSON) | text |  |
| location | body (JSON) | text |  |
| narrative | body (JSON) | text |  |

**Response**

- `200`: { `message` (text), `incidentNo` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-81"></a>
### 81. `GET /api/v1/incidents/revenue/defaults`

**What it does:** A new revenue incident's date (the revenue date)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHINC06I (Vehicle Tracking (Incident Veh - Revenue)) |
| React page(s) | RevenueIncidentPage (in features/incidents/IncidentEntryPages.tsx) |
| Called from (React) | revenueDefaults() — features/incidents/api.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs:** none.

**Response**

- `200`: { `date` (text), `time` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-82"></a>
### 82. `POST /api/v1/incidents/tracking-change/changes`

**What it does:** VHCI02I Change: apply the action to the marked incidents (VHCIP..VHCIZ, VHCIW, VHINVB, VHCI01E, VHCI02D, VHINXD ...)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHCI02I (Vehicle Tracking Change Incident) |
| React page(s) | TrackingChangePage (in features/incidents/TrackingChangePage.tsx) |
| Called from (React) | applyChange() — features/incidents/trackingChangeListApi.ts |
| Old backend program(s) | VHINVB, VHCI01E, VHCI02D, VHINXD |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| action | body (JSON) | number |  |
| status | body (JSON) | text |  |
| car | body (JSON) | text |  |
| changes | body (JSON) | map of text → text |  |
| date | body (JSON) | text |  |
| time | body (JSON) | text |  |
| narrative | body (JSON) | text |  |
| pmLocation | body (JSON) | text |  |
| pmTeam | body (JSON) | text |  |
| selected | body (JSON) | text |  |

**Response**

- `200`: { `message` (text), `currentStatus` (text), `listing` (Listing) { `message` (text), `currentStatus` (text), `heading` (text), `rows` (list of IncidentsTrackingChangeService.Row) { `incident` (text), `eventType` (text), `eventSubType` (text), `status` (text), `type` (text), `date` (text), `symptom` (text), `change` (text) }, `changeEnabled` (yes/no) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-83"></a>
### 83. `POST /api/v1/incidents/tracking-change/incidents`

**What it does:** VHCI02I List Incds: a car's incidents for an action (VHINC6A, VHCI01B, VHCI01D or VHCI01A; DI/UD/ERR/DF also reset a pseudo consist through VHINXA/VHINXB)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHCI02I (Vehicle Tracking Change Incident) |
| React page(s) | TrackingChangePage (in features/incidents/TrackingChangePage.tsx) |
| Called from (React) | listIncidents() — features/incidents/trackingChangeListApi.ts |
| Old backend program(s) | VHINC6A, VHCI01B, VHCI01D, VHCI01A, VHINXA |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| action | body (JSON) | number |  |
| status | body (JSON) | text |  |
| car | body (JSON) | text |  |

**Response**

- `200`: { `message` (text), `currentStatus` (text), `heading` (text), `rows` (list of IncidentsTrackingChangeService.Row) { `incident` (text), `eventType` (text), `eventSubType` (text), `status` (text), `type` (text), `date` (text), `symptom` (text), `change` (text) }, `changeEnabled` (yes/no) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-84"></a>
### 84. `POST /api/v1/incidents/tracking-change/never-go`

**What it does:** Change a car to a never-go status and open its incident (VHCI01B, AFCXVLD, VHINVB, VHINVA, VHCIV, VHINXA/B, VHCI01E, VHINXD)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHCI03I (Vehicle Tracking Change Incident Never GO) |
| React page(s) | NeverGoPage (in features/incidents/NeverGoPage.tsx) |
| Called from (React) | neverGo() — features/incidents/trackingChangeApi.ts |
| Old backend program(s) | VHCI01B, AFCXVLD, VHINVB, VHINVA, VHCIV, VHINXA, VHCI01E, VHINXD |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | body (JSON) | text |  |
| status | body (JSON) | text |  |
| date | body (JSON) | text |  |
| time | body (JSON) | text |  |
| narrative | body (JSON) | text |  |
| yard | body (JSON) | text |  |

**Response**

- `200`: { `message` (text), `incident` (text), `status` (text), `statusDescription` (text), `maintenance` (Maintenance) { `from` (text), `car` (text), `incident` (text), `status` (text), `eventType` (text), `dateInitialized` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-85"></a>
### 85. `GET /api/v1/incidents/tracking-change/never-go/options`

**What it does:** The backend's date and time, the never-go statuses, and whether the group may change locations (VHCI02G, VHCI03E, VHCI02B)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCI03I (Vehicle Tracking Change Incident Never GO) |
| React page(s) | NeverGoPage (in features/incidents/NeverGoPage.tsx) |
| Called from (React) | neverGoOptions() — features/incidents/trackingChangeApi.ts |
| Old backend program(s) | VHCI02G, VHCI03E, VHCI02B |

**Inputs:** none.

**Response**

- `200`: { `date` (text), `time` (text), `statuses` (list of text), `canChangeLocation` (yes/no) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-86"></a>
### 86. `GET /api/v1/incidents/tracking-change/options`

**What it does:** VHCI02I: the backend's date and time, the actions and statuses, the status picked for the group, and the location right (VHCI02G, VHCI02B)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCI02I (Vehicle Tracking Change Incident) |
| React page(s) | TrackingChangePage (in features/incidents/TrackingChangePage.tsx) |
| Called from (React) | trackingChangeOptions() — features/incidents/trackingChangeListApi.ts |
| Old backend program(s) | VHCI02G, VHCI02B |

**Inputs:** none.

**Response**

- `200`: { `date` (text), `time` (text), `actions` (list of text), `statuses` (list of text), `defaultStatus` (text), `canChangeLocation` (yes/no), `maintenanceFrom` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-87"></a>
### 87. `POST /api/v1/incidents/train`

**What it does:** Create a train incident (VH01A02 access, VHINC1A, VHINC1B checks, VHINVC, VHINC1F)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHINC01I (Vehicle Tracking (Incident Train)) |
| React page(s) | TrainIncidentPage (in features/incidents/IncidentEntryPages.tsx) |
| Called from (React) | createTrain() — features/incidents/api.ts |
| Old backend program(s) | VH01A02, VHINC1A, VHINC1B, VHINVC, VHINC1F |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| consistNo | body (JSON) | text |  |
| symptom | body (JSON) | text |  |
| date | body (JSON) | text |  |
| time | body (JSON) | text |  |
| speed | body (JSON) | text |  |
| direction | body (JSON) | text |  |
| location | body (JSON) | text |  |
| narrative | body (JSON) | text |  |

**Response**

- `200`: { `message` (text), `incidentNo` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-88"></a>
### 88. `GET /api/v1/incidents/train/defaults`

**What it does:** A new train incident's date (revenue date: VHINCD / VHCI02G) and time (now)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHINC01I (Vehicle Tracking (Incident Train)) |
| React page(s) | TrainIncidentPage (in features/incidents/IncidentEntryPages.tsx) |
| Called from (React) | trainDefaults() — features/incidents/api.ts |
| Old backend program(s) | VHINCD, VHCI02G |

**Inputs:** none.

**Response**

- `200`: { `date` (text), `time` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-89"></a>
### 89. `GET /api/v1/incidents/train/{incidentNo}`

**What it does:** A train incident and its narratives (VHINC1D)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHINC01I (Vehicle Tracking (Incident Train)) |
| React page(s) | TrainIncidentPage (in features/incidents/IncidentEntryPages.tsx) |
| Called from (React) | trainIncident() — features/incidents/api.ts |
| Old backend program(s) | VHINC1D |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incidentNo | in the URL | text | yes |

**Response**

- `200`: { `incidentNo` (text), `consistNo` (text), `dashNo` (text), `symptom` (text), `discovery` (text), `date` (text), `time` (text), `speed` (text), `direction` (text), `location` (text), `narratives` (list of NarrativeRow) { `narrNo` (number), `userGrp` (text), `dateNarr` (text), `timeNarr` (text), `narr` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-90"></a>
### 90. `POST /api/v1/incidents/train/{incidentNo}`

**What it does:** Change a train incident's symptom, speed, direction and location (VH01A02 access, VHINC1A, VHINC1C)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHINC01I (Vehicle Tracking (Incident Train)) |
| React page(s) | TrainIncidentPage (in features/incidents/IncidentEntryPages.tsx) |
| Called from (React) | changeTrain() — features/incidents/api.ts |
| Old backend program(s) | VH01A02, VHINC1A, VHINC1C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incidentNo | in the URL | text | yes |
| symptom | body (JSON) | text |  |
| speed | body (JSON) | text |  |
| direction | body (JSON) | text |  |
| location | body (JSON) | text |  |
| narrativeIndex | body (JSON) | number |  |

**Response**

- `200`: { `message` (text), `incidentNo` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-91"></a>
### 91. `POST /api/v1/incidents/vehicle-incident`

**What it does:** File a vehicle incident (VHINC08I Create: checks, VHINXA/VHINXB, VHINVB, VHINCY, VHINXC, VHINC3A)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHINC08I (Vehicle Tracking) |
| React page(s) | VehicleIncidentPage (in features/incidents/VehicleIncidentPages.tsx) |
| Called from (React) | fileIncident() — features/incidents/vehicleApi.ts |
| Old backend program(s) | VHINXA, VHINVB, VHINC3A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| type | body (JSON) | text |  |
| car | body (JSON) | text |  |
| symptom | body (JSON) | text |  |
| duration | body (JSON) | text |  |
| date | body (JSON) | text |  |
| time | body (JSON) | text |  |
| location | body (JSON) | text |  |
| narrative | body (JSON) | text |  |
| narrativeDate | body (JSON) | text |  |
| narrativeTime | body (JSON) | text |  |

**Response**

- `200`: { `incident` (text), `message` (text), `warnings` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-92"></a>
### 92. `GET /api/v1/incidents/vehicle-incident/options`

**What it does:** VHINC08I as it opens for a type (YRD, SHP, REV): title, date (VHCI02G), discovered durations (VHINCXA)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHINC08I (Vehicle Tracking) |
| React page(s) | VehicleIncidentPage (in features/incidents/VehicleIncidentPages.tsx) |
| Called from (React) | createOptions() — features/incidents/vehicleApi.ts |
| Old backend program(s) | VHCI02G |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| type | query | text | yes |

**Response**

- `200`: { `type` (text), `title` (text), `date` (text), `durations` (list of Duration) { `code` (text), `description` (text) }, `duration` (text), `narrativeDate` (text), `narrativeTime` (text), `userGroup` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-93"></a>
### 93. `GET /api/v1/incidents/vehicle-incident/{incident}/narratives`

**What it does:** An incident's narratives (VHINC1D NARR), read again after the narrative window closes  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | — |
| Called from (React) | narratives() — features/incidents/vehicleApi.ts |
| Old backend program(s) | VHINC1D |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |

**Response**

- `200`: a list; each item is { `number` (number), `userGroup` (text), `date` (text), `time` (text), `text` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-94"></a>
### 94. `GET /api/v1/incidents/vehicle-maintenance/options`

**What it does:** VHINC10I as it opens: the incident statuses (VH01A01), discovered durations, revenue date (VHXREVA)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHINC09I (Vehicle Tracking (Incident Veh - Update)); VHINC10I (Vehicle Tracking (Incident Veh - Update) V1 MARCH 01.01) |
| React page(s) | VehicleIncidentMaintenancePage, VehicleIncidentUpdatePage (in features/incidents/VehicleIncidentPages.tsx) |
| Called from (React) | maintainOptions() — features/incidents/vehicleApi.ts |
| Old backend program(s) | VH01A01, VHXREVA |

**Inputs:** none.

**Response**

- `200`: { `statuses` (list of Status) { `code` (text), `description` (text) }, `durations` (list of text), `revenueDate` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-95"></a>
### 95. `GET /api/v1/incidents/vehicle-maintenance/{incident}`

**What it does:** VHINC10I List (VHINC1D BOTH, VHINC9A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHINC09I (Vehicle Tracking (Incident Veh - Update)); VHINC10I (Vehicle Tracking (Incident Veh - Update) V1 MARCH 01.01) |
| React page(s) | VehicleIncidentMaintenancePage, VehicleIncidentUpdatePage (in features/incidents/VehicleIncidentPages.tsx) |
| Called from (React) | maintained() — features/incidents/vehicleApi.ts |
| Old backend program(s) | VHINC1D, VHINC9A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |

**Response**

- `200`: { `incident` (text), `car` (text), `consist` (text), `type` (text), `status` (text), `symptom` (text), `duration` (text), `date` (text), `time` (text), `speed` (text), `direction` (text), `location` (text), `deferredPriority` (text), `cumulativeHours` (number), `cumulativeMinutes` (number), `lastUpdate` (Update) { `date` (text), `time` (text), `terminal` (text) }, `maintenanceUpdate` (Update) { `date` (text), `time` (text), `terminal` (text) }, `carsInConsist` (text), `narratives` (list of Narrative) { `number` (number), `userGroup` (text), `date` (text), `time` (text), `text` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-96"></a>
### 96. `POST /api/v1/incidents/vehicle-maintenance/{incident}`

**What it does:** VHINC10I Update (VHINCXC)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHINC09I (Vehicle Tracking (Incident Veh - Update)); VHINC10I (Vehicle Tracking (Incident Veh - Update) V1 MARCH 01.01) |
| React page(s) | VehicleIncidentMaintenancePage, VehicleIncidentUpdatePage (in features/incidents/VehicleIncidentPages.tsx) |
| Called from (React) | maintainIncident() — features/incidents/vehicleApi.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |
| status | body (JSON) | text |  |
| type | body (JSON) | text |  |
| symptom | body (JSON) | text |  |
| duration | body (JSON) | text |  |
| speed | body (JSON) | text |  |
| direction | body (JSON) | text |  |
| location | body (JSON) | text |  |
| deferredPriority | body (JSON) | text |  |
| cumulativeHours | body (JSON) | number |  |
| cumulativeMinutes | body (JSON) | number |  |
| narrative | body (JSON) | text |  |
| narrativeIndex | body (JSON) | number |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-97"></a>
### 97. `GET /api/v1/incidents/vehicle-update/{incident}`

**What it does:** VHINC09I List: the incident and what may change (VHINC1D BOTH, VHINC9A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHINC09I (Vehicle Tracking (Incident Veh - Update)); VHINC10I (Vehicle Tracking (Incident Veh - Update) V1 MARCH 01.01) |
| React page(s) | VehicleIncidentMaintenancePage, VehicleIncidentUpdatePage (in features/incidents/VehicleIncidentPages.tsx) |
| Called from (React) | updatable() — features/incidents/vehicleApi.ts |
| Old backend program(s) | VHINC1D, VHINC9A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |

**Response**

- `200`: { `incident` (Details) { `incident` (text), `car` (text), `consist` (text), `type` (text), `status` (text), `symptom` (text), `duration` (text), `date` (text), `time` (text), `speed` (text), `direction` (text), `location` (text), `deferredPriority` (text), `cumulativeHours` (number), `cumulativeMinutes` (number), `lastUpdate` (Update) { `date` (text), `time` (text), `terminal` (text) }, `maintenanceUpdate` (Update) { `date` (text), `time` (text), `terminal` (text) }, `carsInConsist` (text), `narratives` (list of Narrative) { `number` (number), `userGroup` (text), `date` (text), `time` (text), `text` (text) } }, `editing` (Editing) { `details` (yes/no), `speedAndDirection` (yes/no), `deferredPriority` (yes/no), `narratives` (yes/no) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-98"></a>
### 98. `POST /api/v1/incidents/vehicle-update/{incident}`

**What it does:** VHINC09I Update (VHINC1A, VHINC1C)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHINC09I (Vehicle Tracking (Incident Veh - Update)); VHINC10I (Vehicle Tracking (Incident Veh - Update) V1 MARCH 01.01) |
| React page(s) | VehicleIncidentMaintenancePage, VehicleIncidentUpdatePage (in features/incidents/VehicleIncidentPages.tsx) |
| Called from (React) | changeIncident() — features/incidents/vehicleApi.ts |
| Old backend program(s) | VHINC1A, VHINC1C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |
| symptom | body (JSON) | text |  |
| speed | body (JSON) | text |  |
| direction | body (JSON) | text |  |
| location | body (JSON) | text |  |
| narrative | body (JSON) | text |  |
| narrativeIndex | body (JSON) | number |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Preventive maintenance

PM reports and scheduling / rescheduling a car's PM.

<a id="api-99"></a>
### 99. `GET /api/v1/preventive-maintenance/options`

**What it does:** Revenue date, report start date, the reports, yards, locations, PM types and printers (VHHPMA3, VHHPMA2, WS70A01)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHHPM1I (Home Yard Vehicle PM Status - Criteria) |
| React page(s) | PrevMaintPage (in features/prevmaint/PrevMaintPage.tsx) |
| Called from (React) | fetchOptions() — features/prevmaint/api.ts |
| Old backend program(s) | VHHPMA3, VHHPMA2, WS70A01 |

**Inputs:** none.

**Response**

- `200`: { `revenueDate` (text), `fromDate` (text), `reports` (list of text), `homeYards` (list of text), `locations` (list of text), `pmTypes` (list of text), `printers` (list of Printer) { `description` (text), `vtam` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-100"></a>
### 100. `GET /api/v1/preventive-maintenance/reports/{report}`

**What it does:** One report: hours-by-yard (VHHPRA1), mtbi (VHHPMA1), by-pm-type (VHPMRA1), hours-descending (VHHPDA1), hours-to-next (VHHPD2A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHHPD1I (Home Yard Vehicle PM Status); VHHPD2I (HPD Report - Cars that are not in the Shop); VHHPM2I (Home Yard Vehicle PM Status); VHHPR1I (Home Yard Vehicle PM Status); VHPMR1I (Home Yard Vehicle PM Status) |
| React page(s) | ByPmTypePage, HoursByYardPage, HoursDescendingPage, HoursToNextPage, MtbiPage (in features/prevmaint/PrevMaintPage.tsx) |
| Called from (React) | fetchReport() — features/prevmaint/api.ts |
| Old backend program(s) | VHHPRA1, VHHPMA1, VHPMRA1, VHHPDA1, VHHPD2A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| report | in the URL | text | yes |
| homeYard | query | text |  |
| location | query | text |  |
| pmType | query | text |  |
| carFrom | query | text |  |
| carTo | query | text |  |
| hoursFrom | query | number |  |
| hoursTo | query | number |  |

**Response**

- `200`: { `report` (text), `name` (text), `revenueDate` (text), `fromDate` (text), `count` (number), `cars` (list of PmCar) { `car` (text), `status` (text), `location` (text), `homeYard` (text), `hoursSinceLastPm` (number), `nextPm` (text), `trainIncident` (text), `mtbi` (number), `mtbiHours` (number), `mtbiIncidents` (number), `hoursToNextPm` (number), `lastPm` (text), `hoursAtLastPm` (number), `lastPmLocation` (text), `cumulativeHours` (number), `cumulativeMinutes` (number), `due` (text) }, `mtbi` (list of Mtbi) { `shop` (text), `hours` (number), `incidents` (number), `cars` (number), `average` (number) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-101"></a>
### 101. `POST /api/v1/preventive-maintenance/reports/{report}/print`

**What it does:** Print a report on a MARIS printer (program VHHPM01)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHHPM1I (Home Yard Vehicle PM Status - Criteria) |
| React page(s) | PrevMaintPage (in features/prevmaint/PrevMaintPage.tsx) |
| Called from (React) | printReport() — features/prevmaint/api.ts |
| Old backend program(s) | VHHPM01 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| report | in the URL | text | yes |
| homeYard | body (JSON) | text |  |
| location | body (JSON) | text |  |
| pmType | body (JSON) | text |  |
| carFrom | body (JSON) | text |  |
| carTo | body (JSON) | text |  |
| hoursFrom | body (JSON) | number |  |
| hoursTo | body (JSON) | number |  |
| printer | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-102"></a>
### 102. `POST /api/v1/preventive-maintenance/schedule`

**What it does:** Schedule (1) or reschedule (2) the PM: checks (VHPMSA3), revenue date (VHXREVA), update (VHPMS)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHPMS01I (PM Scheduling / Rescheduling) |
| React page(s) | PmSchedulePage (in features/prevmaint/PmSchedulePage.tsx) |
| Called from (React) | savePmSchedule() — features/prevmaint/api.ts |
| Old backend program(s) | VHPMSA3, VHXREVA, VHPMS |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | body (JSON) | text |  |
| pmType | body (JSON) | text |  |
| option | body (JSON) | number |  |

**Response**

- `200`: { `message` (text), `incident` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-103"></a>
### 103. `GET /api/v1/preventive-maintenance/schedule/description`

**What it does:** The PM type's description for the car's type and home yard (VHPMSA2, VHPMSA1)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHPMS01I (PM Scheduling / Rescheduling) |
| React page(s) | PmSchedulePage (in features/prevmaint/PmSchedulePage.tsx) |
| Called from (React) | fetchPmDescription() — features/prevmaint/api.ts |
| Old backend program(s) | VHPMSA2, VHPMSA1 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | query | text |  |
| pmType | query | text |  |

**Response**

- `200`: { `pmType` (text), `description` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-104"></a>
### 104. `GET /api/v1/preventive-maintenance/schedule/options`

**What it does:** The two choices (schedule, reschedule) and the PM types the screen accepts  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHPMS01I (PM Scheduling / Rescheduling) |
| React page(s) | PmSchedulePage (in features/prevmaint/PmSchedulePage.tsx) |
| Called from (React) | fetchScheduleOptions() — features/prevmaint/api.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs:** none.

**Response**

- `200`: { `options` (list of Option) { `option` (number), `label` (text), `button` (text) }, `pmTypes` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Repair

Repairs of an incident: the repair documents, their components and narratives.

<a id="api-105"></a>
### 105. `POST /api/v1/repair/events/{incident}/close`

**What it does:** Close the event (VHRV03I Close Incds: VHRV03A)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHRV01I (Vehicle Repair Tracking); VHRV03I (Vehicle Repair Tracking (RVE)); VHRV04I (Vehicle Repair Tracking Maintenance) |
| React page(s) | RepairPage (in features/repair/RepairPages.tsx) |
| Called from (React) | closeEvent() — features/repair/api.ts |
| Old backend program(s) | VHRV03A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |

**Response**

- `200`: { `done` (yes/no), `message` (text), `partControl` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-106"></a>
### 106. `POST /api/v1/repair/events/{incident}/repairs`

**What it does:** Add a repair to an event (VHRV03I Add Repr: AFCXVLD, VHRV03A)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHRV01I (Vehicle Repair Tracking); VHRV03I (Vehicle Repair Tracking (RVE)); VHRV04I (Vehicle Repair Tracking Maintenance) |
| React page(s) | RepairPage (in features/repair/RepairPages.tsx) |
| Called from (React) | addEventRepair() — features/repair/api.ts |
| Old backend program(s) | AFCXVLD, VHRV03A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |
| date | body (JSON) | text |  |
| time | body (JSON) | text |  |
| narrative | body (JSON) | text |  |

**Response**

- `200`: { `done` (yes/no), `message` (text), `partControl` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-107"></a>
### 107. `GET /api/v1/repair/incidents/{incident}`

**What it does:** An incident and its repairs (VHINC2D, VHRV01A); screen VHRV01I, VHRV03I (events) or VHRV04I (maintenance) applies its checks  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHRV01I (Vehicle Repair Tracking); VHRV03I (Vehicle Repair Tracking (RVE)); VHRV04I (Vehicle Repair Tracking Maintenance) |
| React page(s) | RepairPage (in features/repair/RepairPages.tsx) |
| Called from (React) | incident() — features/repair/api.ts; repair() — features/repair/api.ts |
| Old backend program(s) | VHINC2D, VHRV01A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |
| screen | query | text |  |

**Response**

- `200`: { `incident` (text), `car` (text), `status` (text), `type` (text), `consist` (text), `nextDocument` (number), `repairs` (list of PreviousRepair) { `document` (number), `date` (text), `time` (text), `location` (text), `narrative` (text) }, `defaults` (Defaults) { `location` (text), `date` (text), `time` (text), `employee` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-108"></a>
### 108. `POST /api/v1/repair/incidents/{incident}/close`

**What it does:** Close the incident (VHRV01I Close Incds: VHRV01B)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHRV01I (Vehicle Repair Tracking); VHRV03I (Vehicle Repair Tracking (RVE)); VHRV04I (Vehicle Repair Tracking Maintenance) |
| React page(s) | RepairPage (in features/repair/RepairPages.tsx) |
| Called from (React) | closeIncident() — features/repair/api.ts |
| Old backend program(s) | VHRV01B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |

**Response**

- `200`: { `done` (yes/no), `message` (text), `partControl` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-109"></a>
### 109. `POST /api/v1/repair/incidents/{incident}/repairs`

**What it does:** Add a repair (VHRV01I Add Repr: VHRV01E, AFCXVLD, VHRV01B)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHRV01I (Vehicle Repair Tracking); VHRV03I (Vehicle Repair Tracking (RVE)); VHRV04I (Vehicle Repair Tracking Maintenance) |
| React page(s) | RepairPage (in features/repair/RepairPages.tsx) |
| Called from (React) | addRepair() — features/repair/api.ts |
| Old backend program(s) | VHRV01E, AFCXVLD, VHRV01B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |
| cause | body (JSON) | text |  |
| system | body (JSON) | text |  |
| subSystem | body (JSON) | text |  |
| disposition | body (JSON) | text |  |
| date | body (JSON) | text |  |
| time | body (JSON) | text |  |
| location | body (JSON) | text |  |
| employee | body (JSON) | text |  |
| warranty | body (JSON) | text |  |
| laborHours | body (JSON) | number |  |
| partControl | body (JSON) | text |  |
| serialOn | body (JSON) | text |  |
| serialOff | body (JSON) | text |  |
| narrative | body (JSON) | text |  |

**Response**

- `200`: { `done` (yes/no), `message` (text), `partControl` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-110"></a>
### 110. `GET /api/v1/repair/incidents/{incident}/repairs/{document}`

**What it does:** One repair and its narratives (VHRV01A, VHRV01F)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHRV01I (Vehicle Repair Tracking); VHRV03I (Vehicle Repair Tracking (RVE)); VHRV04I (Vehicle Repair Tracking Maintenance) |
| React page(s) | RepairPage (in features/repair/RepairPages.tsx) |
| Called from (React) | incident() — features/repair/api.ts; repair() — features/repair/api.ts |
| Old backend program(s) | VHRV01A, VHRV01F |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |
| document | in the URL | number | yes |

**Response**

- `200`: { `document` (number), `cause` (text), `serialOn` (text), `serialOff` (text), `deleted` (text), `partControl` (text), `system` (text), `subSystem` (text), `disposition` (text), `warranty` (text), `laborHours` (number), `employee` (text), `location` (text), `date` (text), `time` (text), `narratives` (list of Narrative) { `number` (number), `userGroup` (text), `date` (text), `time` (text), `text` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-111"></a>
### 111. `POST /api/v1/repair/incidents/{incident}/repairs/{document}`

**What it does:** Change a repair (VHRV04I: VHRV4A1, and VHRV4A2 when the system changes)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHRV01I (Vehicle Repair Tracking); VHRV03I (Vehicle Repair Tracking (RVE)); VHRV04I (Vehicle Repair Tracking Maintenance) |
| React page(s) | RepairPage (in features/repair/RepairPages.tsx) |
| Called from (React) | changeRepair() — features/repair/api.ts |
| Old backend program(s) | VHRV4A1, VHRV4A2 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |
| document | in the URL | number | yes |
| cause | body (JSON) | text |  |
| system | body (JSON) | text |  |
| subSystem | body (JSON) | text |  |
| disposition | body (JSON) | text |  |
| date | body (JSON) | text |  |
| time | body (JSON) | text |  |
| location | body (JSON) | text |  |
| employee | body (JSON) | text |  |
| warranty | body (JSON) | text |  |
| laborHours | body (JSON) | number |  |
| partControl | body (JSON) | text |  |
| serialOn | body (JSON) | text |  |
| serialOff | body (JSON) | text |  |
| narrative | body (JSON) | text |  |

**Response**

- `200`: { `done` (yes/no), `message` (text), `partControl` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-112"></a>
### 112. `GET /api/v1/repair/incidents/{incident}/repairs/{document}/components`

**What it does:** A repair's components (VHRV02A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHRV02I (Vehicle Tracking - Repair Component Screen) |
| React page(s) | ComponentsPage (in features/repair/RepairPages.tsx) |
| Called from (React) | components() — features/repair/api.ts |
| Old backend program(s) | VHRV02A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |
| document | in the URL | number | yes |
| maintenance | query | yes/no |  |

**Response**

- `200`: { `title` (text), `components` (list of Component) { `document` (number), `component` (text), `type` (text), `fault` (text), `disposition` (text), `serialOn` (text), `serialOff` (text), `date` (text) }, `nextDocument` (number), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-113"></a>
### 113. `POST /api/v1/repair/incidents/{incident}/repairs/{document}/components`

**What it does:** Add a component (VHRV02I Add: VHRV02F, VHRV02E, VHRV02B)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHRV02I (Vehicle Tracking - Repair Component Screen) |
| React page(s) | ComponentsPage (in features/repair/RepairPages.tsx) |
| Called from (React) | addComponent() — features/repair/api.ts |
| Old backend program(s) | VHRV02F, VHRV02E, VHRV02B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |
| document | in the URL | number | yes |
| maintenance | query | yes/no |  |
| component | body (JSON) | text |  |
| type | body (JSON) | text |  |
| fault | body (JSON) | text |  |
| disposition | body (JSON) | text |  |
| serialOn | body (JSON) | text |  |
| serialOff | body (JSON) | text |  |

**Response**

- `200`: { `title` (text), `components` (list of Component) { `document` (number), `component` (text), `type` (text), `fault` (text), `disposition` (text), `serialOn` (text), `serialOff` (text), `date` (text) }, `nextDocument` (number), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-114"></a>
### 114. `POST /api/v1/repair/incidents/{incident}/repairs/{document}/components/{component}`

**What it does:** Update a component (VHRV02I Update: VHRV02F, VHRV02E, VHRV02C)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHRV02I (Vehicle Tracking - Repair Component Screen) |
| React page(s) | ComponentsPage (in features/repair/RepairPages.tsx) |
| Called from (React) | updateComponent() — features/repair/api.ts |
| Old backend program(s) | VHRV02F, VHRV02E, VHRV02C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |
| document | in the URL | number | yes |
| component | in the URL | number | yes |
| maintenance | query | yes/no |  |
| component | body (JSON) | text |  |
| type | body (JSON) | text |  |
| fault | body (JSON) | text |  |
| disposition | body (JSON) | text |  |
| serialOn | body (JSON) | text |  |
| serialOff | body (JSON) | text |  |

**Response**

- `200`: { `title` (text), `components` (list of Component) { `document` (number), `component` (text), `type` (text), `fault` (text), `disposition` (text), `serialOn` (text), `serialOff` (text), `date` (text) }, `nextDocument` (number), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-115"></a>
### 115. `POST /api/v1/repair/incidents/{incident}/repairs/{document}/components/{component}/delete`

**What it does:** Delete a component (VHRV02I Delete, opened from VHRV04I: VHRV02D)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHRV02I (Vehicle Tracking - Repair Component Screen) |
| React page(s) | ComponentsPage (in features/repair/RepairPages.tsx) |
| Called from (React) | deleteComponent() — features/repair/api.ts; updateComponent() — features/repair/api.ts |
| Old backend program(s) | VHRV02D |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |
| document | in the URL | number | yes |
| component | in the URL | number | yes |
| maintenance | query | yes/no |  |

**Response**

- `200`: { `title` (text), `components` (list of Component) { `document` (number), `component` (text), `type` (text), `fault` (text), `disposition` (text), `serialOn` (text), `serialOff` (text), `date` (text) }, `nextDocument` (number), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-116"></a>
### 116. `POST /api/v1/repair/incidents/{incident}/repairs/{document}/delete`

**What it does:** Delete a repair (VHRV04I: VHRV4A1 with the delete mark, then VHRV4A2)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHRV01I (Vehicle Repair Tracking); VHRV03I (Vehicle Repair Tracking (RVE)); VHRV04I (Vehicle Repair Tracking Maintenance) |
| React page(s) | RepairPage (in features/repair/RepairPages.tsx) |
| Called from (React) | deleteRepair() — features/repair/api.ts |
| Old backend program(s) | VHRV4A1, VHRV4A2 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |
| document | in the URL | number | yes |

**Response**

- `200`: { `done` (yes/no), `message` (text), `partControl` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-117"></a>
### 117. `GET /api/v1/repair/options`

**What it does:** Repair cause and disposition codes (VHRV01C, VHRV01D), the repair yards and the screens' questions  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHRV01I (Vehicle Repair Tracking); VHRV02I (Vehicle Tracking - Repair Component Screen); VHRV03I (Vehicle Repair Tracking (RVE)); VHRV04I (Vehicle Repair Tracking Maintenance) |
| React page(s) | ComponentsPage, RepairPage (in features/repair/RepairPages.tsx) |
| Called from (React) | options() — features/repair/api.ts |
| Old backend program(s) | VHRV01C, VHRV01D |

**Inputs:** none.

**Response**

- `200`: { `causes` (list of Code) { `code` (text), `description` (text) }, `dispositions` (list of Code) { `code` (text), `description` (text) }, `yards` (list of text), `systemChangePrompt` (text), `deletePrompt` (text), `componentDeletePrompt` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Secondary repair

Secondary repair jobs: new jobs, splits, labor, comments, out-the-door, repair detail, stock inquiry, reprints.

<a id="api-118"></a>
### 118. `GET /api/v1/secondary-repair/comments`

**What it does:** A sub job's comments of one kind: how many, and the first (VHSR02E, VHSR02F)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSR02I (Secondary Repair - COMMENTS MAINTENANCE) |
| React page(s) | CommentsPage (in features/secondaryrepair/SecondaryRepairJobPages.tsx) |
| Called from (React) | listComments() — features/secondaryrepair/jobsApi.ts |
| Old backend program(s) | VHSR02E, VHSR02F |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| jobNo | query | text |  |
| doc | query | number |  |
| kind | query | text |  |

**Response**

- `200`: { `job` (text), `doc` (number), `kind` (text), `count` (number), `comment` (Comment) { `number` (number), `text` (text), `userGroup` (text), `date` (text), `time` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-119"></a>
### 119. `POST /api/v1/secondary-repair/comments`

**What it does:** Add a comment as the next number (VHSR02A), then read it back (VHSR02D)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHSR02I (Secondary Repair - COMMENTS MAINTENANCE) |
| React page(s) | CommentsPage (in features/secondaryrepair/SecondaryRepairJobPages.tsx) |
| Called from (React) | addComment() — features/secondaryrepair/jobsApi.ts |
| Old backend program(s) | VHSR02A, VHSR02D |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| jobNo | body (JSON) | text |  |
| doc | body (JSON) | number |  |
| kind | body (JSON) | text |  |
| text | body (JSON) | text |  |

**Response**

- `200`: { `message` (text), `comments` (Comments) { `job` (text), `doc` (number), `kind` (text), `count` (number), `comment` (Comment) { `number` (number), `text` (text), `userGroup` (text), `date` (text), `time` (text) } } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-120"></a>
### 120. `GET /api/v1/secondary-repair/comments/kinds`

**What it does:** The comment kinds the old screen selects between (JOB, REPAIR)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSR02I (Secondary Repair - COMMENTS MAINTENANCE) |
| React page(s) | CommentsPage (in features/secondaryrepair/SecondaryRepairJobPages.tsx) |
| Called from (React) | commentKinds() — features/secondaryrepair/jobsApi.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs:** none.

**Response**

- `200`: list of text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-121"></a>
### 121. `GET /api/v1/secondary-repair/comments/{number}`

**What it does:** One comment by its number (VHSR02C)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSR02I (Secondary Repair - COMMENTS MAINTENANCE) |
| React page(s) | CommentsPage (in features/secondaryrepair/SecondaryRepairJobPages.tsx) |
| Called from (React) | comment() — features/secondaryrepair/jobsApi.ts |
| Old backend program(s) | VHSR02C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| number | in the URL | number | yes |
| jobNo | query | text | yes |
| doc | query | number | yes |
| kind | query | text | yes |

**Response**

- `200`: { `number` (number), `text` (text), `userGroup` (text), `date` (text), `time` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-122"></a>
### 122. `PUT /api/v1/secondary-repair/comments/{number}`

**What it does:** Change a comment's text (VHSR02B); PUT, or POST for clients that only post  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | — |
| Called from (React) | Not called by the React app today (kept for other clients / the old screen's behaviour) |
| Old backend program(s) | VHSR02B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| number | in the URL | number | yes |
| jobNo | body (JSON) | text |  |
| doc | body (JSON) | number |  |
| kind | body (JSON) | text |  |
| text | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-123"></a>
### 123. `GET /api/v1/secondary-repair/departments/{dept}/equipment-types`

**What it does:** A department's equipment types (VHSR01B)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSR01I (Secondary Repair - IN THE DOOR) |
| React page(s) | InDoorPage (in features/secondaryrepair/SecondaryRepairJobPages.tsx) |
| Called from (React) | equipmentTypes() — features/secondaryrepair/jobsApi.ts |
| Old backend program(s) | VHSR01B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| dept | in the URL | text | yes |

**Response**

- `200`: list of any
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-124"></a>
### 124. `GET /api/v1/secondary-repair/departments/{dept}/equipment/{equipId}`

**What it does:** A piece of equipment's type and location (VHSR01C); 404 when it does not exist  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSR01I (Secondary Repair - IN THE DOOR) |
| React page(s) | InDoorPage (in features/secondaryrepair/SecondaryRepairJobPages.tsx) |
| Called from (React) | equipment() — features/secondaryrepair/jobsApi.ts |
| Old backend program(s) | VHSR01C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| dept | in the URL | text | yes |
| equipId | in the URL | text | yes |

**Response**

- `200`: { `type` (text), `location` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-125"></a>
### 125. `GET /api/v1/secondary-repair/in-door/options`

**What it does:** Work types (VHSRWT), repair areas (VHSRRA) and the user group's departments (VHSRUD)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSR01I (Secondary Repair - IN THE DOOR) |
| React page(s) | InDoorPage (in features/secondaryrepair/SecondaryRepairJobPages.tsx) |
| Called from (React) | inDoorOptions() — features/secondaryrepair/jobsApi.ts |
| Old backend program(s) | VHSRWT, VHSRRA, VHSRUD |

**Inputs:** none.

**Response**

- `200`: { `workTypes` (list of Code) { `code` (text), `description` (text) }, `repairAreas` (list of Code) { `code` (text), `description` (text) }, `departments` (list of text), `workType` (text), `equipmentIdDepartments` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-126"></a>
### 126. `GET /api/v1/secondary-repair/job-split/options`

**What it does:** Work types (VHSRWT) and repair areas (VHSRRA)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSR08I (Secondary Repair - JOB SPLIT) |
| React page(s) | JobSplitPage (in features/secondaryrepair/SecondaryRepairJobPages.tsx) |
| Called from (React) | splitOptions() — features/secondaryrepair/jobsApi.ts |
| Old backend program(s) | VHSRWT, VHSRRA |

**Inputs:** none.

**Response**

- `200`: { `workTypes` (list of Code) { `code` (text), `description` (text) }, `repairAreas` (list of Code) { `code` (text), `description` (text) }, `workType` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-127"></a>
### 127. `GET /api/v1/secondary-repair/job-split/{jobNo}`

**What it does:** A job open for splitting and its sub jobs (VHSR08A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSR08I (Secondary Repair - JOB SPLIT) |
| React page(s) | JobSplitPage (in features/secondaryrepair/SecondaryRepairJobPages.tsx) |
| Called from (React) | splitJob() — features/secondaryrepair/jobsApi.ts |
| Old backend program(s) | VHSR08A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| jobNo | in the URL | text | yes |

**Response**

- `200`: { `job` (text), `status` (text), `car` (text), `dept` (text), `equipmentType` (text), `equipmentLocation` (text), `equipmentId` (text), `incident` (text), `printControlNo` (text), `sentFrom` (text), `nextDoc` (number), `repairArea` (text), `subJobs` (list of SubJob) { `doc` (number), `repairArea` (text), `comment` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-128"></a>
### 128. `POST /api/v1/secondary-repair/job-split/{jobNo}/sub-jobs`

**What it does:** A new sub job as the next number, after the old checks (VHSR08C)  
**Kind:** Reads (sent as POST)

| | |
|---|---|
| Old screen(s) | VHSR08I (Secondary Repair - JOB SPLIT) |
| React page(s) | JobSplitPage (in features/secondaryrepair/SecondaryRepairJobPages.tsx) |
| Called from (React) | createSubJob() — features/secondaryrepair/jobsApi.ts |
| Old backend program(s) | VHSR08C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| jobNo | in the URL | text | yes |
| workType | body (JSON) | text |  |
| dateIn | body (JSON) | text |  |
| repairArea | body (JSON) | text |  |
| stockNo | body (JSON) | text |  |
| serialNo | body (JSON) | text |  |
| quantity | body (JSON) | number |  |
| comment | body (JSON) | text |  |

**Response**

- `200`: { `doc` (number), `message` (text), `overThreshold` (yes/no), `job` (Job) { `job` (text), `status` (text), `car` (text), `dept` (text), `equipmentType` (text), `equipmentLocation` (text), `equipmentId` (text), `incident` (text), `printControlNo` (text), `sentFrom` (text), `nextDoc` (number), `repairArea` (text), `subJobs` (list of SubJob) { `doc` (number), `repairArea` (text), `comment` (text) } } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-129"></a>
### 129. `GET /api/v1/secondary-repair/job-split/{jobNo}/sub-jobs/{doc}`

**What it does:** One sub job and its job comments (VHSR08B)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSR08I (Secondary Repair - JOB SPLIT) |
| React page(s) | JobSplitPage (in features/secondaryrepair/SecondaryRepairJobPages.tsx) |
| Called from (React) | splitSubJob() — features/secondaryrepair/jobsApi.ts |
| Old backend program(s) | VHSR08B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| jobNo | in the URL | text | yes |
| doc | in the URL | number | yes |

**Response**

- `200`: { `job` (text), `doc` (number), `status` (text), `workType` (text), `repairArea` (text), `dateIn` (text), `stockNo` (text), `serialNo` (text), `quantity` (number), `comments` (list of Comment) { `number` (number), `text` (text), `date` (text), `time` (text), `userGroup` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-130"></a>
### 130. `POST /api/v1/secondary-repair/jobs`

**What it does:** A new job after the old checks (VHSR01E numbers it)  
**Kind:** Reads (sent as POST)

| | |
|---|---|
| Old screen(s) | VHSR01I (Secondary Repair - IN THE DOOR) |
| React page(s) | InDoorPage (in features/secondaryrepair/SecondaryRepairJobPages.tsx) |
| Called from (React) | createJob() — features/secondaryrepair/jobsApi.ts |
| Old backend program(s) | VHSR01E |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| workType | body (JSON) | text |  |
| dateIn | body (JSON) | text |  |
| repairArea | body (JSON) | text |  |
| car | body (JSON) | text |  |
| dept | body (JSON) | text |  |
| equipmentType | body (JSON) | text |  |
| equipmentId | body (JSON) | text |  |
| incident | body (JSON) | text |  |
| printControlNo | body (JSON) | text |  |
| sentFrom | body (JSON) | text |  |
| stockNo | body (JSON) | text |  |
| serialNo | body (JSON) | text |  |
| quantity | body (JSON) | number |  |
| comment | body (JSON) | text |  |

**Response**

- `200`: { `job` (text), `message` (text), `overThreshold` (yes/no) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-131"></a>
### 131. `GET /api/v1/secondary-repair/jobs/{jobNo}`

**What it does:** An open job and its sub jobs (VHSR11A; closed jobs are not listed)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSR11I (Secondary Repair - STATUS JOB) |
| React page(s) | JobStatusPage (in features/secondaryrepair/SecondaryRepairPages.tsx) |
| Called from (React) | openJob() — features/secondaryrepair/api.ts |
| Old backend program(s) | VHSR11A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| jobNo | in the URL | text | yes |

**Response**

- `200`: { `job` (text), `status` (text), `car` (text), `dept` (text), `equipmentType` (text), `equipmentLocation` (text), `equipmentId` (text), `incident` (text), `printControlNo` (text), `openDocs` (number), `count` (number), `subJobs` (list of SubJob) { `doc` (number), `stockNo` (text), `serialNo` (text), `faultCode` (text), `quantityIn` (number), `quantityOut` (number), `quantityScrapped` (number), `dateIn` (text), `dateOut` (text), `area` (text), `workType` (text), `diagnosticWorkType` (text), `status` (text), `qaInspector` (text), `dateToVendor` (text), `vendor` (text), `warrantyTime` (text), `longTermStorage` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-132"></a>
### 132. `GET /api/v1/secondary-repair/jobs/{jobNo}/history`

**What it does:** Any job and its sub jobs, closed ones too (VHSR11A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSR10I (Secondary Repair - HISTORY JOB) |
| React page(s) | JobHistoryPage (in features/secondaryrepair/SecondaryRepairPages.tsx) |
| Called from (React) | jobHistory() — features/secondaryrepair/api.ts |
| Old backend program(s) | VHSR11A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| jobNo | in the URL | text | yes |

**Response**

- `200`: { `job` (text), `status` (text), `car` (text), `dept` (text), `equipmentType` (text), `equipmentLocation` (text), `equipmentId` (text), `incident` (text), `printControlNo` (text), `openDocs` (number), `count` (number), `subJobs` (list of SubJob) { `doc` (number), `stockNo` (text), `serialNo` (text), `faultCode` (text), `quantityIn` (number), `quantityOut` (number), `quantityScrapped` (number), `dateIn` (text), `dateOut` (text), `area` (text), `workType` (text), `diagnosticWorkType` (text), `status` (text), `qaInspector` (text), `dateToVendor` (text), `vendor` (text), `warrantyTime` (text), `longTermStorage` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-133"></a>
### 133. `POST /api/v1/secondary-repair/jobs/{jobNo}/reprint`

**What it does:** Reprint a job form (VHSR15A, VHSR15B)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHSR15I (Secondary Repair - REPRINT JOB FORM) |
| React page(s) | ReprintPage (in features/secondaryrepair/SecondaryRepairPages.tsx) |
| Called from (React) | reprint() — features/secondaryrepair/api.ts |
| Old backend program(s) | VHSR15A, VHSR15B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| jobNo | in the URL | text | yes |
| doc | body (JSON) | number |  |
| printer | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-134"></a>
### 134. `GET /api/v1/secondary-repair/jobs/{jobNo}/sub-jobs/{doc}`

**What it does:** A sub job's narrative, repair narrative, repairs and labor (VHSRJNX, VHSRJRN, VHSR09A, VHSR10A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSR10I (Secondary Repair - HISTORY JOB); VHSR11I (Secondary Repair - STATUS JOB) |
| React page(s) | JobHistoryPage, JobStatusPage (in features/secondaryrepair/SecondaryRepairPages.tsx) |
| Called from (React) | subJob() — features/secondaryrepair/api.ts |
| Old backend program(s) | VHSRJNX, VHSRJRN, VHSR09A, VHSR10A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| jobNo | in the URL | text | yes |
| doc | in the URL | number | yes |

**Response**

- `200`: { `job` (text), `doc` (number), `narrative` (list of text), `repairNarrative` (list of text), `repairs` (list of Repair) { `doc` (number), `component` (text), `faultCode` (text), `count` (number), `serialNo` (text), `stockNo` (text) }, `labor` (list of Labor) { `doc` (number), `date` (text), `employee` (text), `position` (text), `hours` (number), `shift` (text), `workElement` (text), `workFunction` (text), `workOrder` (text), `functionCode` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-135"></a>
### 135. `GET /api/v1/secondary-repair/kits/{kitNo}`

**What it does:** A kit, which must be defined and have details (VHSR09C)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSR09I (Secondary Repair - REPAIR DETAIL) |
| React page(s) | RepairDetailPage (in features/secondaryrepair/SecondaryRepairJobPages.tsx) |
| Called from (React) | kit() — features/secondaryrepair/jobsApi.ts |
| Old backend program(s) | VHSR09C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| kitNo | in the URL | text | yes |

**Response**

- `200`: { `kitNo` (text), `description` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-136"></a>
### 136. `GET /api/v1/secondary-repair/labor`

**What it does:** A sub job out the door: its labor (VHSR03A), whether it can close (VHSR09A), its repair comments (VHSR03B)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSR03I (Secondary Repair - LABOR DETAIL) |
| React page(s) | LaborPage (in features/secondaryrepair/SecondaryRepairJobPages.tsx) |
| Called from (React) | laborDetails() — features/secondaryrepair/jobsApi.ts |
| Old backend program(s) | VHSR03A, VHSR09A, VHSR03B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| jobNo | query | text |  |
| doc | query | number |  |

**Response**

- `200`: { `job` (text), `doc` (number), `status` (text), `dateIn` (text), `dateOut` (text), `labor` (list of Labor) { `date` (text), `employee` (text), `hours` (number) }, `canClose` (yes/no), `note` (text), `comments` (list of Comment) { `number` (number), `text` (text), `userGroup` (text), `date` (text), `time` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-137"></a>
### 137. `POST /api/v1/secondary-repair/labor`

**What it does:** Add labor lines (VHSR03D), with the first repair comment when there is none  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHSR03I (Secondary Repair - LABOR DETAIL) |
| React page(s) | LaborPage (in features/secondaryrepair/SecondaryRepairJobPages.tsx) |
| Called from (React) | addLabor() — features/secondaryrepair/jobsApi.ts |
| Old backend program(s) | VHSR03D |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| jobNo | body (JSON) | text |  |
| doc | body (JSON) | number |  |
| lines | body (JSON) | list of LaborLine { `date` (text), `employee` (text), `hours` (number) } |  |
| comment | body (JSON) | text |  |

**Response**

- `200`: { `message` (text), `details` (LaborDetails) { `job` (text), `doc` (number), `status` (text), `dateIn` (text), `dateOut` (text), `labor` (list of Labor) { `date` (text), `employee` (text), `hours` (number) }, `canClose` (yes/no), `note` (text), `comments` (list of Comment) { `number` (number), `text` (text), `userGroup` (text), `date` (text), `time` (text) } } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-138"></a>
### 138. `POST /api/v1/secondary-repair/labor/close`

**What it does:** Close a sub job that has repair details (VHSR03E)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHSR03I (Secondary Repair - LABOR DETAIL) |
| React page(s) | LaborPage (in features/secondaryrepair/SecondaryRepairJobPages.tsx) |
| Called from (React) | closeSubJob() — features/secondaryrepair/jobsApi.ts |
| Old backend program(s) | VHSR03E |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| jobNo | body (JSON) | text |  |
| doc | body (JSON) | number |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-139"></a>
### 139. `POST /api/v1/secondary-repair/out-the-door`

**What it does:** Log the sub job out the door (AFCXVLD, then VHSR04B, which writes)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHSR04I (Secondary Repair - OUT THE DOOR) |
| React page(s) | OutTheDoorPage (in features/secondaryrepair/OutTheDoorPage.tsx) |
| Called from (React) | goOut() — features/secondaryrepair/outTheDoorApi.ts |
| Old backend program(s) | AFCXVLD, VHSR04B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| jobNo | body (JSON) | text |  |
| doc | body (JSON) | number |  |
| dateOut | body (JSON) | text |  |
| qtyOut | body (JSON) | number |  |
| qtyScrapped | body (JSON) | number |  |
| faultCode | body (JSON) | text |  |
| workType | body (JSON) | text |  |
| inspector | body (JSON) | text |  |
| disposition | body (JSON) | text |  |
| vendorId | body (JSON) | text |  |

**Response**

- `200`: { `message` (text), `status` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-140"></a>
### 140. `GET /api/v1/secondary-repair/out-the-door/options`

**What it does:** The diagnostic work types (VHSRWT) and fault codes (VHSR04A), and the doc number the screen starts with  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSR04I (Secondary Repair - OUT THE DOOR) |
| React page(s) | OutTheDoorPage (in features/secondaryrepair/OutTheDoorPage.tsx) |
| Called from (React) | outOptions() — features/secondaryrepair/outTheDoorApi.ts |
| Old backend program(s) | VHSRWT, VHSR04A |

**Inputs:** none.

**Response**

- `200`: { `doc` (number), `faultCodes` (list of text), `workTypes` (list of WorkType) { `code` (text), `description` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-141"></a>
### 141. `GET /api/v1/secondary-repair/out-the-door/sub-job`

**What it does:** A sub job by job and doc number (VHSR02E); only an open one can go out  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSR04I (Secondary Repair - OUT THE DOOR) |
| React page(s) | OutTheDoorPage (in features/secondaryrepair/OutTheDoorPage.tsx) |
| Called from (React) | findSubJob() — features/secondaryrepair/outTheDoorApi.ts |
| Old backend program(s) | VHSR02E |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| jobNo | query | text |  |
| doc | query | number |  |

**Response**

- `200`: { `jobNo` (text), `doc` (number), `status` (text), `canGoOut` (yes/no), `message` (text), `dateIn` (text), `qtyIn` (number), `dateOut` (text), `qtyOut` (number), `qtyScrapped` (number) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-142"></a>
### 142. `GET /api/v1/secondary-repair/repair-detail`

**What it does:** A sub job out the door and its repairs (VHSR09B, VHSR09A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSR09I (Secondary Repair - REPAIR DETAIL) |
| React page(s) | RepairDetailPage (in features/secondaryrepair/SecondaryRepairJobPages.tsx) |
| Called from (React) | repairDetail() — features/secondaryrepair/jobsApi.ts |
| Old backend program(s) | VHSR09B, VHSR09A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| jobNo | query | text |  |
| doc | query | number |  |

**Response**

- `200`: { `job` (text), `doc` (number), `status` (text), `repairs` (list of Repair) { `stockNo` (text), `serialNo` (text), `component` (text), `faultCode` (text), `quantity` (number) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-143"></a>
### 143. `POST /api/v1/secondary-repair/repair-detail`

**What it does:** Add repairs, typed and / or from a kit, or the no-repair kit (VHSR09D)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHSR09I (Secondary Repair - REPAIR DETAIL) |
| React page(s) | RepairDetailPage (in features/secondaryrepair/SecondaryRepairJobPages.tsx) |
| Called from (React) | addRepairs() — features/secondaryrepair/jobsApi.ts |
| Old backend program(s) | VHSR09D |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| jobNo | body (JSON) | text |  |
| doc | body (JSON) | number |  |
| kitNo | body (JSON) | text |  |
| noRepair | body (JSON) | yes/no |  |
| lines | body (JSON) | list of RepairLine { `stockNo` (text), `serialNo` (text), `component` (text), `faultCode` (text), `quantity` (number) } |  |

**Response**

- `200`: { `message` (text), `detail` (RepairDetail) { `job` (text), `doc` (number), `status` (text), `repairs` (list of Repair) { `stockNo` (text), `serialNo` (text), `component` (text), `faultCode` (text), `quantity` (number) } } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-144"></a>
### 144. `GET /api/v1/secondary-repair/reprint/options`

**What it does:** Printers and the user group's default printer (VHSR15C)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSR15I (Secondary Repair - REPRINT JOB FORM) |
| React page(s) | ReprintPage (in features/secondaryrepair/SecondaryRepairPages.tsx) |
| Called from (React) | reprintOptions() — features/secondaryrepair/api.ts |
| Old backend program(s) | VHSR15C |

**Inputs:** none.

**Response**

- `200`: { `printers` (list of Printer) { `description` (text), `vtam` (text) }, `defaultPrinter` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-145"></a>
### 145. `GET /api/v1/secondary-repair/stock-inquiry`

**What it does:** Jobs of a stock number (VHSR05B, VHSR05A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSR05I (Secondary Repair - INQUIRY STOCK) |
| React page(s) | StockInquiryPage (in features/secondaryrepair/SecondaryRepairPages.tsx) |
| Called from (React) | stockInquiry() — features/secondaryrepair/api.ts |
| Old backend program(s) | VHSR05B, VHSR05A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| stockNo | query | text |  |
| serialNo | query | text |  |
| status | query | text |  |
| longTermStorage | query | text |  |

**Response**

- `200`: { `stockNo` (text), `description` (text), `count` (number), `totalQuantityIn` (number), `jobs` (list of StockJob) { `job` (text), `doc` (number), `serialNo` (text), `quantityIn` (number), `from` (text), `workType` (text), `dateIn` (text), `carOrEquipment` (text), `area` (text), `status` (text), `dateOut` (text) }, `note` (text), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-146"></a>
### 146. `GET /api/v1/secondary-repair/stock-inquiry/options`

**What it does:** Sub job statuses (VHSR05C) and long term storage choices  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSR05I (Secondary Repair - INQUIRY STOCK) |
| React page(s) | StockInquiryPage (in features/secondaryrepair/SecondaryRepairPages.tsx) |
| Called from (React) | stockOptions() — features/secondaryrepair/api.ts |
| Old backend program(s) | VHSR05C |

**Inputs:** none.

**Response**

- `200`: { `statuses` (list of Code) { `code` (text), `description` (text) }, `longTermStorage` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-147"></a>
### 147. `GET /api/v1/secondary-repair/stock/{stockNo}/short-description`

**What it does:** A stock number's short description (VHSR09H)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSR09I (Secondary Repair - REPAIR DETAIL) |
| React page(s) | RepairDetailPage (in features/secondaryrepair/SecondaryRepairJobPages.tsx) |
| Called from (React) | stockDescription() — features/secondaryrepair/jobsApi.ts |
| Old backend program(s) | VHSR09H |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| stockNo | in the URL | text | yes |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Table maintenance 2

Code table maintenance (second group of tables).

<a id="api-148"></a>
### 148. `GET /api/v1/tables-2/messages/cars`

**What it does:** A message's cars, or those of the List's time-stamp window (old VHCCS06I; VHCCS6A, VHCCS6E)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCCS06I (VHCCS06I) |
| React page(s) | MessageCarsPage (in features/tables2/MessagesPage.tsx) |
| Called from (React) | fetchCars() — features/tables2/api.ts |
| Old backend program(s) | VHCCS6A, VHCCS6E |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| timestamp | query | text |  |
| from | query | text |  |
| to | query | text |  |

**Response**

- `200`: { `cars` (list of Car) { `timestamp` (text), `carNo` (text), `carOrder` (number), `conNo` (text), `dashNo` (number), `dateInService` (text), `orientation` (text), `orientationDirection` (text) }, `orientations` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-149"></a>
### 149. `POST /api/v1/tables-2/messages/cars/delete`

**What it does:** Delete a message's car (old VHCCS06I Delete; VHCCS6D)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHCCS06I (VHCCS06I) |
| React page(s) | MessageCarsPage (in features/tables2/MessagesPage.tsx) |
| Called from (React) | deleteCar() — features/tables2/api.ts |
| Old backend program(s) | VHCCS6D |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| timestamp | body (JSON) | text |  |
| carNo | body (JSON) | text |  |
| carOrder | body (JSON) | number |  |
| conNo | body (JSON) | text |  |
| dashNo | body (JSON) | number |  |
| dateInService | body (JSON) | text |  |
| orientation | body (JSON) | text |  |
| orientationDirection | body (JSON) | text |  |

**Response**

- `200`: { `ok` (yes/no), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-150"></a>
### 150. `POST /api/v1/tables-2/messages/cars/update`

**What it does:** Update a message's car (old VHCCS06I Update; AFCXVLD, VHCCS6C)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHCCS06I (VHCCS06I) |
| React page(s) | MessageCarsPage (in features/tables2/MessagesPage.tsx) |
| Called from (React) | saveCar() — features/tables2/api.ts |
| Old backend program(s) | AFCXVLD, VHCCS6C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| timestamp | body (JSON) | text |  |
| carNo | body (JSON) | text |  |
| carOrder | body (JSON) | number |  |
| conNo | body (JSON) | text |  |
| dashNo | body (JSON) | number |  |
| dateInService | body (JSON) | text |  |
| orientation | body (JSON) | text |  |
| orientationDirection | body (JSON) | text |  |

**Response**

- `200`: { `ok` (yes/no), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-151"></a>
### 151. `GET /api/v1/tables-2/messages/errors`

**What it does:** A message's errors, or those of the List's time-stamp window (old VHCCS07I; VHCCS7A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCCS07I (Msgs Rcv Errors Jan. 03.) |
| React page(s) | MessageErrorsPage (in features/tables2/MessagesPage.tsx) |
| Called from (React) | fetchErrors() — features/tables2/api.ts |
| Old backend program(s) | VHCCS7A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| timestamp | query | text |  |
| from | query | text |  |
| to | query | text |  |

**Response**

- `200`: a list; each item is { `timestamp` (text), `count` (number), `dateLastUpdated` (text), `fieldName` (text), `function` (text), `description` (text), `type` (text), `terminal` (text), `timeLastUpdated` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-152"></a>
### 152. `POST /api/v1/tables-2/messages/errors/delete`

**What it does:** Delete a message's error (old VHCCS07I Delete; VHCCS7D)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHCCS07I (Msgs Rcv Errors Jan. 03.) |
| React page(s) | MessageErrorsPage (in features/tables2/MessagesPage.tsx) |
| Called from (React) | deleteError() — features/tables2/api.ts |
| Old backend program(s) | VHCCS7D |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| timestamp | body (JSON) | text |  |
| count | body (JSON) | number |  |
| dateLastUpdated | body (JSON) | text |  |
| fieldName | body (JSON) | text |  |
| function | body (JSON) | text |  |
| description | body (JSON) | text |  |
| type | body (JSON) | text |  |
| terminal | body (JSON) | text |  |
| timeLastUpdated | body (JSON) | text |  |

**Response**

- `200`: { `ok` (yes/no), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-153"></a>
### 153. `POST /api/v1/tables-2/messages/errors/update`

**What it does:** Update a message's error (old VHCCS07I Update; VHCCS7C)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHCCS07I (Msgs Rcv Errors Jan. 03.) |
| React page(s) | MessageErrorsPage (in features/tables2/MessagesPage.tsx) |
| Called from (React) | saveError() — features/tables2/api.ts |
| Old backend program(s) | VHCCS7C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| timestamp | body (JSON) | text |  |
| count | body (JSON) | number |  |
| dateLastUpdated | body (JSON) | text |  |
| fieldName | body (JSON) | text |  |
| function | body (JSON) | text |  |
| description | body (JSON) | text |  |
| type | body (JSON) | text |  |
| terminal | body (JSON) | text |  |
| timeLastUpdated | body (JSON) | text |  |

**Response**

- `200`: { `ok` (yes/no), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-154"></a>
### 154. `POST /api/v1/tables-2/messages/list`

**What it does:** List the messages received for the criteria (old VHCCS04I List; AFCXVLD, VHYTIME, VHCCS4A, VHCCS4H)  
**Kind:** Reads (sent as POST)

| | |
|---|---|
| Old screen(s) | VHCCS04I (MRS Messages Received V October 04.01) |
| React page(s) | MessagesPage (in features/tables2/MessagesPage.tsx) |
| Called from (React) | listMessages() — features/tables2/api.ts |
| Old backend program(s) | AFCXVLD, VHCCS4A, VHCCS4H |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| fromDate | body (JSON) | text |  |
| fromTime | body (JSON) | text |  |
| toTime | body (JSON) | text |  |
| tranCode | body (JSON) | text |  |
| conNo | body (JSON) | text |  |
| yard | body (JSON) | text |  |
| location | body (JSON) | text |  |
| scanner | body (JSON) | text |  |
| processed | body (JSON) | text |  |

**Response**

- `200`: { `messages` (list of map of text → any), `message` (text), `compareFrom` (text), `compareTo` (text), `threshold` (number), `toBeProcessed` (number) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-155"></a>
### 155. `GET /api/v1/tables-2/messages/options`

**What it does:** Criteria lists and proposed date / times (old VHCCS04I; VHCCS4E, 4F, 4G, 4H, 4I)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCCS04I (MRS Messages Received V October 04.01); VHCCS05I (VHCCS05I) |
| React page(s) | MessageDetailPage, MessagesPage (in features/tables2/MessagesPage.tsx) |
| Called from (React) | fetchOptions() — features/tables2/api.ts |
| Old backend program(s) | VHCCS4E |

**Inputs:** none.

**Response**

- `200`: { `yards` (list of text), `tranCodes` (list of text), `locations` (list of text), `scanners` (list of Scanner) { `id` (text), `scannerId` (text), `location` (text), `direction` (text) }, `processedCodes` (list of text), `fromDate` (text), `fromTime` (text), `toTime` (text), `warnings` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-156"></a>
### 156. `POST /api/v1/tables-2/messages/print`

**What it does:** Print the messages received on a MARIS printer (old VHCCS18I Hard Copy; VHCCSHA)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHCCS18I (Vhccs18i) |
| React page(s) | MessagesPrintPage (in features/tables2/MessagesPage.tsx) |
| Called from (React) | printMessages() — features/tables2/api.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| printer | body (JSON) | text |  |
| fromDate | body (JSON) | text |  |
| fromTime | body (JSON) | text |  |
| toTime | body (JSON) | text |  |
| tranCode | body (JSON) | text |  |
| conNo | body (JSON) | text |  |
| yard | body (JSON) | text |  |
| location | body (JSON) | text |  |
| scanner | body (JSON) | text |  |
| sort | body (JSON) | number |  |

**Response**

- `200`: map of text → yes/no
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-157"></a>
### 157. `GET /api/v1/tables-2/messages/print-options`

**What it does:** The hard copy window's printers and lists (old VHCCS18I; WS70A01, VHCCSHC / B / D / E / F)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCCS18I (Vhccs18i) |
| React page(s) | MessagesPrintPage (in features/tables2/MessagesPage.tsx) |
| Called from (React) | fetchPrintOptions() — features/tables2/api.ts |
| Old backend program(s) | WS70A01 |

**Inputs:** none.

**Response**

- `200`: { `printers` (list of Printer) { `name` (text), `vtam` (text) }, `tranCodes` (list of text), `yards` (list of text), `locations` (list of text), `scanners` (list of text), `processedCodes` (list of text), `sorts` (list of text), `warnings` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-158"></a>
### 158. `POST /api/v1/tables-2/messages/update`

**What it does:** Save a message's detail (old VHCCS05I Save in UPDATE mode; VHCCS5N, VHCCS5M, VHCCS5C)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHCCS05I (VHCCS05I) |
| React page(s) | MessageDetailPage (in features/tables2/MessagesPage.tsx) |
| Called from (React) | saveMessage() — features/tables2/api.ts |
| Old backend program(s) | VHCCS5N, VHCCS5M, VHCCS5C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| (body) | body (JSON) | map of text → any | yes |

**Response**

- `200`: { `ok` (yes/no), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Table maintenance 3

Code table maintenance (third group of tables).

<a id="api-159"></a>
### 159. `GET /api/v1/tables-3/component-serials`

**What it does:** Component serials by car, stock (ALL or blank: every) and serial (old VHCF49I List; VHCF49E, VHCF49A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCF49I (MRS_Serial_No Feb 2005) |
| React page(s) | ComponentSerialsPage (in features/tables3/ComponentSerialsPage.tsx) |
| Called from (React) | fetchSerials() — features/tables3/api.ts |
| Old backend program(s) | VHCF49E, VHCF49A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | query | text |  |
| stock | query | text |  |
| serial | query | text |  |

**Response**

- `200`: { `rows` (list of map of text → any), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-160"></a>
### 160. `POST /api/v1/tables-3/component-serials/form`

**What it does:** One listed serial as the old detail form shows it, its comments and lists (old VHCF50I; VHCF50B..M, VHCF50I)  
**Kind:** Reads (sent as POST)

| | |
|---|---|
| Old screen(s) | VHCF50I (MRS_Serial_No - Detail view Feb. 2005) |
| React page(s) | SerialDetailPage (in features/tables3/ComponentSerialsPage.tsx) |
| Called from (React) | fetchForm() — features/tables3/api.ts |
| Old backend program(s) | VHCF50B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| (body) | body (JSON) | map of text → any | yes |

**Response**

- `200`: { `form` (map of text → any), `comments` (text), `lists` (map of text → list of Choice) { `code` (text), `text` (text) }, `warnings` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-161"></a>
### 161. `GET /api/v1/tables-3/component-serials/options`

**What it does:** Stock numbers to list component serials by (old VHCF49I; VHCF49B)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCF49I (MRS_Serial_No Feb 2005) |
| React page(s) | ComponentSerialsPage (in features/tables3/ComponentSerialsPage.tsx) |
| Called from (React) | fetchOptions() — features/tables3/api.ts |
| Old backend program(s) | VHCF49B |

**Inputs:** none.

**Response**

- `200`: { `stocks` (list of Stock) { `stock` (text), `description` (text), `text` (text) }, `warning` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-162"></a>
### 162. `POST /api/v1/tables-3/component-serials/update`

**What it does:** Update a component serial (old VHCF50I Update; VHCF50D per changed date, VHCF50A)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHCF50I (MRS_Serial_No - Detail view Feb. 2005) |
| React page(s) | SerialDetailPage (in features/tables3/ComponentSerialsPage.tsx) |
| Called from (React) | saveSerial() — features/tables3/api.ts |
| Old backend program(s) | VHCF50D, VHCF50A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| original | body (JSON) | map of text → any |  |
| form | body (JSON) | map of text → any |  |
| comments | body (JSON) | text |  |

**Response**

- `200`: object
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-163"></a>
### 163. `GET /api/v1/tables-3/serial-geo-data`

**What it does:** A serial's geo data and the locations; no stock and serial: every serial (old VHCF52I; VHCF52C, VHCF52A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCF52I (MRS_Serial_Geo_Dat 05-05) |
| React page(s) | SerialGeoPage (in features/tables3/ComponentSerialsPage.tsx) |
| Called from (React) | fetchGeo() — features/tables3/api.ts |
| Old backend program(s) | VHCF52C, VHCF52A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| stock | query | text |  |
| serial | query | text |  |

**Response**

- `200`: map of text → any
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-164"></a>
### 164. `POST /api/v1/tables-3/serial-geo-data/update`

**What it does:** Update a serial's geo data (old VHCF52I Update; AFCXVLD, VHCF52B)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHCF52I (MRS_Serial_Geo_Dat 05-05) |
| React page(s) | SerialGeoPage (in features/tables3/ComponentSerialsPage.tsx) |
| Called from (React) | saveGeo() — features/tables3/api.ts |
| Old backend program(s) | AFCXVLD, VHCF52B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| stock | body (JSON) | text |  |
| serial | body (JSON) | text |  |
| geoDataName | body (JSON) | text |  |
| dateMeasured | body (JSON) | text |  |
| timeMeasured | body (JSON) | text |  |
| measurement | body (JSON) | text |  |
| measuredBy | body (JSON) | text |  |
| inspector | body (JSON) | text |  |
| location | body (JSON) | text |  |
| position | body (JSON) | text |  |
| car | body (JSON) | text |  |

**Response**

- `200`: object
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-165"></a>
### 165. `GET /api/v1/tables-3/serial-hours`

**What it does:** A serial's hours; no stock and serial: every serial (old VHCF51I; VHCF51A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCF51I (MRS_Serial_No_Hrs 4-05) |
| React page(s) | SerialHoursPage (in features/tables3/ComponentSerialsPage.tsx) |
| Called from (React) | fetchHours() — features/tables3/api.ts |
| Old backend program(s) | VHCF51A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| stock | query | text |  |
| serial | query | text |  |

**Response**

- `200`: { `rows` (list of map of text → any), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-166"></a>
### 166. `POST /api/v1/tables-3/serial-hours/update`

**What it does:** Update a serial's hours (old VHCF51I Update; AFCXVLD, VHCF51B)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHCF51I (MRS_Serial_No_Hrs 4-05) |
| React page(s) | SerialHoursPage (in features/tables3/ComponentSerialsPage.tsx) |
| Called from (React) | saveHours() — features/tables3/api.ts |
| Old backend program(s) | AFCXVLD, VHCF51B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| stock | body (JSON) | text |  |
| serial | body (JSON) | text |  |
| cumulativeHours | body (JSON) | number |  |
| cumulativeMinutes | body (JSON) | number |  |
| datePosted | body (JSON) | text |  |

**Response**

- `200`: object
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Vehicle maintenance

The vehicle table (add / change cars), tracking events, incident status history, narratives, consist status and history, car test hours, reports.

<a id="api-167"></a>
### 167. `GET /api/v1/vehicle-maintenance/car-hours/{car}`

**What it does:** A car's hours (program VHVM1A5)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHVM08I (Test Hours Update) |
| React page(s) | CarHoursTestPage (in features/vehiclemaint/VehicleMaintUpdatePages.tsx) |
| Called from (React) | carHours() — features/vehiclemaint/updatesApi.ts |
| Old backend program(s) | VHVM1A5 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | in the URL | text | yes |

**Response**

- `200`: { `car` (text), `location` (text), `cumulativeHours` (number), `hoursToNextPm` (number), `hoursFromLastPm` (number), `whereIsCar` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-168"></a>
### 168. `POST /api/v1/vehicle-maintenance/car-hours/{car}/test-hours`

**What it does:** Add test hours to a car's PM hours (programs VHVM1A5, VHVM8A1)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHVM08I (Test Hours Update) |
| React page(s) | CarHoursTestPage (in features/vehiclemaint/VehicleMaintUpdatePages.tsx) |
| Called from (React) | addTestHours() — features/vehiclemaint/updatesApi.ts |
| Old backend program(s) | VHVM1A5, VHVM8A1 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | in the URL | text | yes |
| testHours | body (JSON) | text |  |

**Response**

- `200`: { `message` (text), `hours` (Hours) { `cumulativeHours` (number), `hoursToNextPm` (number), `hoursFromLastPm` (number) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-169"></a>
### 169. `POST /api/v1/vehicle-maintenance/cars`

**What it does:** Add a car to the vehicle table (VHVM1AA, VHVM1A3); fields by their record names  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHVM02I (Vehicle Maintenance - Add) |
| React page(s) | AddCarPage (in features/vehiclemaint/CarPages.tsx) |
| Called from (React) | addCar() — features/vehiclemaint/carApi.ts |
| Old backend program(s) | VHVM1AA, VHVM1A3 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| (body) | body (JSON) | map of text → any | yes |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-170"></a>
### 170. `GET /api/v1/vehicle-maintenance/cars/options`

**What it does:** Choices of the add and change car screens (VHVM1A6, VHVM1A7, VHCY1A1, VHVM1A9)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHVM02I (Vehicle Maintenance - Add); VHVM03I (Vehicle Maintenance - Edit Vehicle) |
| React page(s) | AddCarPage, ChangeCarPage (in features/vehiclemaint/CarPages.tsx) |
| Called from (React) | carOptions() — features/vehiclemaint/carApi.ts |
| Old backend program(s) | VHVM1A6, VHVM1A7, VHCY1A1, VHVM1A9 |

**Inputs:** none.

**Response**

- `200`: { `carTypes` (list of text), `addCarTypes` (list of text), `statuses` (list of text), `previousStatuses` (list of text), `homeYards` (list of text), `yesNo` (list of text), `batteryLocations` (list of text), `lastPmLocations` (list of text), `whereIsCar` (list of text), `locations` (list of text), `cameras` (list of Camera) { `code` (text), `description` (text) }, `orientations` (map of text → list of text), `schedulePms` (list of text), `configStatuses` (list of text), `configTypes` (list of text), `addDefaults` (map of text → any) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-171"></a>
### 171. `GET /api/v1/vehicle-maintenance/cars/{car}`

**What it does:** A car of the vehicle table (VHVM1A5) and the fields this user group may change  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHVM03I (Vehicle Maintenance - Edit Vehicle) |
| React page(s) | ChangeCarPage (in features/vehiclemaint/CarPages.tsx) |
| Called from (React) | findCar() — features/vehiclemaint/carApi.ts |
| Old backend program(s) | VHVM1A5 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | in the URL | text | yes |

**Response**

- `200`: { `fields` (map of text → any), `editable` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-172"></a>
### 172. `POST /api/v1/vehicle-maintenance/cars/{car}/changes`

**What it does:** Change a car (VHVM1A4); only the changed fields are sent  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHVM03I (Vehicle Maintenance - Edit Vehicle) |
| React page(s) | ChangeCarPage (in features/vehiclemaint/CarPages.tsx) |
| Called from (React) | changeCar() — features/vehiclemaint/carApi.ts |
| Old backend program(s) | VHVM1A4 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | in the URL | text | yes |
| (body) | body (JSON) | map of text → any | yes |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-173"></a>
### 173. `GET /api/v1/vehicle-maintenance/consist-history`

**What it does:** Consist history in a number range on a revenue date, MM-DD-YYYY (program VHVM19A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHVM19I (Consist History Table Maintenance) |
| React page(s) | ConsistHistoryPage (in features/vehiclemaint/VehicleMaintUpdatePages.tsx) |
| Called from (React) | consistHistory() — features/vehiclemaint/updatesApi.ts |
| Old backend program(s) | VHVM19A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| from | query | text |  |
| to | query | text |  |
| revDate | query | text |  |

**Response**

- `200`: { `rows` (list of map of text → any), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-174"></a>
### 174. `GET /api/v1/vehicle-maintenance/consist-history/options`

**What it does:** The current revenue date (program VHYT34A), the consist statuses and the table columns  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHVM19I (Consist History Table Maintenance) |
| React page(s) | ConsistHistoryPage (in features/vehiclemaint/VehicleMaintUpdatePages.tsx) |
| Called from (React) | consistHistoryOptions() — features/vehiclemaint/updatesApi.ts |
| Old backend program(s) | VHYT34A |

**Inputs:** none.

**Response**

- `200`: { `revDate` (text), `statuses` (list of text), `columns` (list of Column) { `heading` (text), `field` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-175"></a>
### 175. `POST /api/v1/vehicle-maintenance/consist-history/update`

**What it does:** Change a consist history record's status and ICS details (program VHVM19B)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHVM19I (Consist History Table Maintenance) |
| React page(s) | ConsistHistoryPage (in features/vehiclemaint/VehicleMaintUpdatePages.tsx) |
| Called from (React) | updateConsistHistory() — features/vehiclemaint/updatesApi.ts |
| Old backend program(s) | VHVM19B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| conNo | body (JSON) | text |  |
| dashNo | body (JSON) | number |  |
| dateInsrv | body (JSON) | text |  |
| timeInsrv | body (JSON) | text |  |
| dateInsrvRev | body (JSON) | text |  |
| status | body (JSON) | text |  |
| dateInsrvIcs | body (JSON) | text |  |
| timeInsrvIcs | body (JSON) | text |  |
| noCarsInd | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-176"></a>
### 176. `GET /api/v1/vehicle-maintenance/consist-status`

**What it does:** Consists in a number range (program VHVM10A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHVM10I (Consist Table Maintenance) |
| React page(s) | ConsistStatusPage (in features/vehiclemaint/VehicleMaintUpdatePages.tsx) |
| Called from (React) | consistStatus() — features/vehiclemaint/updatesApi.ts |
| Old backend program(s) | VHVM10A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| from | query | text |  |
| to | query | text |  |

**Response**

- `200`: { `rows` (list of map of text → any), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-177"></a>
### 177. `GET /api/v1/vehicle-maintenance/consist-status/options`

**What it does:** The consist statuses and the table columns  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHVM10I (Consist Table Maintenance) |
| React page(s) | ConsistStatusPage (in features/vehiclemaint/VehicleMaintUpdatePages.tsx) |
| Called from (React) | consistStatusOptions() — features/vehiclemaint/updatesApi.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs:** none.

**Response**

- `200`: { `statuses` (list of text), `columns` (list of Column) { `heading` (text), `field` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-178"></a>
### 178. `POST /api/v1/vehicle-maintenance/consist-status/update`

**What it does:** Change a consist's status and ICS details (program VHVM10C)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHVM10I (Consist Table Maintenance) |
| React page(s) | ConsistStatusPage (in features/vehiclemaint/VehicleMaintUpdatePages.tsx) |
| Called from (React) | updateConsistStatus() — features/vehiclemaint/updatesApi.ts |
| Old backend program(s) | VHVM10C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| conNo | body (JSON) | text |  |
| status | body (JSON) | text |  |
| dateInsrvIcs | body (JSON) | text |  |
| timeInsrvIcs | body (JSON) | text |  |
| noCarsInd | body (JSON) | text |  |
| dateOutsrv | body (JSON) | text |  |
| dateInsrvRev | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-179"></a>
### 179. `GET /api/v1/vehicle-maintenance/incidents/{incident}/narrative`

**What it does:** An incident's narrative (program VHNARX)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHNAR02I (Incident Narrative Display Screen) |
| React page(s) | IncidentNarrativePage (in features/vehiclemaint/VehicleMaintPages.tsx) |
| Called from (React) | narrative() — features/vehiclemaint/api.ts |
| Old backend program(s) | VHNARX |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |

**Response**

- `200`: { `incident` (text), `lines` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-180"></a>
### 180. `POST /api/v1/vehicle-maintenance/narratives`

**What it does:** Add a narrative after the last one (VHXNR2A + VHXNR6A, repair VHXNR3A + VHXNR4A)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHNAR01I (Narrative Maintenance Screen) |
| React page(s) | NarrativePage (in features/vehiclemaint/NarrativePage.tsx) |
| Called from (React) | addNarrative() — features/vehiclemaint/narrativeApi.ts |
| Old backend program(s) | VHXNR2A, VHXNR6A, VHXNR3A, VHXNR4A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incdNo | body (JSON) | text |  |
| reprDocNo | body (JSON) | number |  |
| maxRows | body (JSON) | number |  |
| narrative | body (JSON) | text |  |

**Response**

- `200`: { `message` (text), `narrative` (Narrative) { `incdNo` (text), `reprDocNo` (number), `currentRow` (number), `maxRows` (number), `userGrp` (text), `dateNarr` (text), `timeNarr` (text), `narr` (text), `ciPart` (text), `canPrev` (yes/no), `canNext` (yes/no) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-181"></a>
### 181. `GET /api/v1/vehicle-maintenance/narratives/opening`

**What it does:** The narrative the parent passed, as the window opens with it (CI / ACTION part apart; no backend call)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHNAR01I (Narrative Maintenance Screen) |
| React page(s) | NarrativePage (in features/vehiclemaint/NarrativePage.tsx) |
| Called from (React) | opening() — features/vehiclemaint/narrativeApi.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incdNo | query | text |  |
| reprDocNo | query | number |  |
| currentRow | query | number |  |
| maxRows | query | number |  |
| userGrp | query | text |  |
| dateNarr | query | text |  |
| timeNarr | query | text |  |
| narr | query | text |  |

**Response**

- `200`: { `incdNo` (text), `reprDocNo` (number), `currentRow` (number), `maxRows` (number), `userGrp` (text), `dateNarr` (text), `timeNarr` (text), `narr` (text), `ciPart` (text), `canPrev` (yes/no), `canNext` (yes/no) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-182"></a>
### 182. `GET /api/v1/vehicle-maintenance/narratives/step`

**What it does:** The previous or next narrative (VHXNR1A, repair VHXNR5A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHNAR01I (Narrative Maintenance Screen) |
| React page(s) | NarrativePage (in features/vehiclemaint/NarrativePage.tsx) |
| Called from (React) | step() — features/vehiclemaint/narrativeApi.ts |
| Old backend program(s) | VHXNR1A, VHXNR5A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incdNo | query | text |  |
| reprDocNo | query | number |  |
| currentRow | query | number |  |
| maxRows | query | number |  |
| direction | query | text | yes |

**Response**

- `200`: { `incdNo` (text), `reprDocNo` (number), `currentRow` (number), `maxRows` (number), `userGrp` (text), `dateNarr` (text), `timeNarr` (text), `narr` (text), `ciPart` (text), `canPrev` (yes/no), `canNext` (yes/no) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-183"></a>
### 183. `POST /api/v1/vehicle-maintenance/narratives/update`

**What it does:** Rewrite the narrative shown, keeping its CI / ACTION part (VHXNR7A, repair VHXNR8A)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHNAR01I (Narrative Maintenance Screen) |
| React page(s) | NarrativePage (in features/vehiclemaint/NarrativePage.tsx) |
| Called from (React) | updateNarrative() — features/vehiclemaint/narrativeApi.ts |
| Old backend program(s) | VHXNR7A, VHXNR8A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incdNo | body (JSON) | text |  |
| reprDocNo | body (JSON) | number |  |
| currentRow | body (JSON) | number |  |
| narrative | body (JSON) | text |  |
| ciPart | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-184"></a>
### 184. `POST /api/v1/vehicle-maintenance/reports/car-events/print`

**What it does:** Print the car event report (program VHVM13A)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHVM13I (Add Mods) |
| React page(s) | CarEventReportPage (in features/vehiclemaint/VehicleMaintPages.tsx) |
| Called from (React) | printCarEvents() — features/vehiclemaint/api.ts |
| Old backend program(s) | VHVM13A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| carType | body (JSON) | text |  |
| date | body (JSON) | text |  |
| eventType | body (JSON) | text |  |
| eventStatus | body (JSON) | text |  |
| trackingRefNo | body (JSON) | text |  |
| comments | body (JSON) | text |  |
| homeYard | body (JSON) | text |  |
| printer | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-185"></a>
### 185. `POST /api/v1/vehicle-maintenance/reports/events/print`

**What it does:** Print the vehicle event report (program VHVM12A)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHVM12I (Printer Selection Gui for Reports) |
| React page(s) | VehicleEventReportPage (in features/vehiclemaint/VehicleMaintPages.tsx) |
| Called from (React) | printEvents() — features/vehiclemaint/api.ts |
| Old backend program(s) | VHVM12A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| dateFrom | body (JSON) | text |  |
| dateTo | body (JSON) | text |  |
| car | body (JSON) | text |  |
| carType | body (JSON) | text |  |
| homeYard | body (JSON) | text |  |
| eventType | body (JSON) | text |  |
| eventSubType | body (JSON) | text |  |
| eventStatus | body (JSON) | text |  |
| location | body (JSON) | text |  |
| trackingRefNo | body (JSON) | text |  |
| sortOrder | body (JSON) | text |  |
| printer | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-186"></a>
### 186. `GET /api/v1/vehicle-maintenance/reports/options`

**What it does:** Printers, car types, home yards and event types for the reports (WS70A01, VHVM13B)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHVM12I (Printer Selection Gui for Reports); VHVM13I (Add Mods) |
| React page(s) | CarEventReportPage, VehicleEventReportPage (in features/vehiclemaint/VehicleMaintPages.tsx) |
| Called from (React) | reportOptions() — features/vehiclemaint/api.ts |
| Old backend program(s) | WS70A01, VHVM13B |

**Inputs:** none.

**Response**

- `200`: { `printers` (list of Printer) { `description` (text), `vtam` (text) }, `carTypes` (list of text), `homeYards` (list of text), `eventTypes` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-187"></a>
### 187. `GET /api/v1/vehicle-maintenance/status-history/options`

**What it does:** Yards and incident statuses (VH01A01) and move reasons (VHYT15A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHVM06I (Vehicle Incident Status History Maintenance) |
| React page(s) | StatusHistoryPage (in features/vehiclemaint/CarPages.tsx) |
| Called from (React) | historyOptions() — features/vehiclemaint/carApi.ts |
| Old backend program(s) | VH01A01, VHYT15A |

**Inputs:** none.

**Response**

- `200`: { `yards` (list of text), `statuses` (list of text), `moveReasons` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-188"></a>
### 188. `GET /api/v1/vehicle-maintenance/status-history/sub-locations`

**What it does:** A yard's sub-locations (VHVM6A6)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHVM06I (Vehicle Incident Status History Maintenance) |
| React page(s) | StatusHistoryPage (in features/vehiclemaint/CarPages.tsx) |
| Called from (React) | subLocations() — features/vehiclemaint/carApi.ts |
| Old backend program(s) | VHVM6A6 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | query | text | yes |

**Response**

- `200`: list of text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-189"></a>
### 189. `GET /api/v1/vehicle-maintenance/status-history/{incident}`

**What it does:** An incident's status changes (VHVM6A1)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHVM06I (Vehicle Incident Status History Maintenance) |
| React page(s) | StatusHistoryPage (in features/vehiclemaint/CarPages.tsx) |
| Called from (React) | entries() — features/vehiclemaint/carApi.ts |
| Old backend program(s) | VHVM6A1 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |

**Response**

- `200`: a list; each item is { `incident` (text), `timestamp` (text), `date` (text), `time` (text), `previousStatus` (text), `newStatus` (text), `yard` (text), `subLocation` (text), `pseudoConsist` (text), `moveReason` (text), `homeYard` (text), `function` (text), `action` (text), `userGroup` (text), `dateLastUpdated` (text), `terminalLastUpdated` (text), `timeLastUpdated` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-190"></a>
### 190. `POST /api/v1/vehicle-maintenance/status-history/{incident}`

**What it does:** Add a status change (VHVM6A2)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHVM06I (Vehicle Incident Status History Maintenance) |
| React page(s) | StatusHistoryPage (in features/vehiclemaint/CarPages.tsx) |
| Called from (React) | addEntry() — features/vehiclemaint/carApi.ts |
| Old backend program(s) | VHVM6A2 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |
| timestamp | body (JSON) | text |  |
| date | body (JSON) | text |  |
| time | body (JSON) | text |  |
| previousStatus | body (JSON) | text |  |
| newStatus | body (JSON) | text |  |
| yard | body (JSON) | text |  |
| subLocation | body (JSON) | text |  |
| pseudoConsist | body (JSON) | text |  |
| moveReason | body (JSON) | text |  |
| homeYard | body (JSON) | text |  |

**Response**

- `200`: { `message` (text), `entries` (list of Entry) { `incident` (text), `timestamp` (text), `date` (text), `time` (text), `previousStatus` (text), `newStatus` (text), `yard` (text), `subLocation` (text), `pseudoConsist` (text), `moveReason` (text), `homeYard` (text), `function` (text), `action` (text), `userGroup` (text), `dateLastUpdated` (text), `terminalLastUpdated` (text), `timeLastUpdated` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-191"></a>
### 191. `POST /api/v1/vehicle-maintenance/status-history/{incident}/changes`

**What it does:** Change a status change, found by its timestamp (VHVM6A3)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHVM06I (Vehicle Incident Status History Maintenance) |
| React page(s) | StatusHistoryPage (in features/vehiclemaint/CarPages.tsx) |
| Called from (React) | changeEntry() — features/vehiclemaint/carApi.ts |
| Old backend program(s) | VHVM6A3 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |
| timestamp | body (JSON) | text |  |
| date | body (JSON) | text |  |
| time | body (JSON) | text |  |
| previousStatus | body (JSON) | text |  |
| newStatus | body (JSON) | text |  |
| yard | body (JSON) | text |  |
| subLocation | body (JSON) | text |  |
| pseudoConsist | body (JSON) | text |  |
| moveReason | body (JSON) | text |  |
| homeYard | body (JSON) | text |  |

**Response**

- `200`: { `message` (text), `entries` (list of Entry) { `incident` (text), `timestamp` (text), `date` (text), `time` (text), `previousStatus` (text), `newStatus` (text), `yard` (text), `subLocation` (text), `pseudoConsist` (text), `moveReason` (text), `homeYard` (text), `function` (text), `action` (text), `userGroup` (text), `dateLastUpdated` (text), `terminalLastUpdated` (text), `timeLastUpdated` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-192"></a>
### 192. `POST /api/v1/vehicle-maintenance/status-history/{incident}/delete`

**What it does:** Delete a status change, found by its timestamp (VHVM6A4)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHVM06I (Vehicle Incident Status History Maintenance) |
| React page(s) | StatusHistoryPage (in features/vehiclemaint/CarPages.tsx) |
| Called from (React) | deleteEntry() — features/vehiclemaint/carApi.ts |
| Old backend program(s) | VHVM6A4 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |
| timestamp | body (JSON) | text |  |

**Response**

- `200`: { `message` (text), `entries` (list of Entry) { `incident` (text), `timestamp` (text), `date` (text), `time` (text), `previousStatus` (text), `newStatus` (text), `yard` (text), `subLocation` (text), `pseudoConsist` (text), `moveReason` (text), `homeYard` (text), `function` (text), `action` (text), `userGroup` (text), `dateLastUpdated` (text), `terminalLastUpdated` (text), `timeLastUpdated` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-193"></a>
### 193. `POST /api/v1/vehicle-maintenance/tracking-events`

**What it does:** Add an event (VHVM11B)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHVM11I (Vehicle Parts Status / Mod Tracking) |
| React page(s) | TrackingPage (in features/vehiclemaint/TrackingPage.tsx) |
| Called from (React) | addEvent() — features/vehiclemaint/trackingApi.ts |
| Old backend program(s) | VHVM11B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | body (JSON) | text |  |
| status | body (JSON) | text |  |
| eventType | body (JSON) | text |  |
| eventSubType | body (JSON) | text |  |
| trackingRefNo | body (JSON) | text |  |
| dateInitialized | body (JSON) | text |  |
| dateClosed | body (JSON) | text |  |
| incident | body (JSON) | text |  |
| comment | body (JSON) | text |  |

**Response**

- `200`: { `message` (text), `question` (text), `incident` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-194"></a>
### 194. `GET /api/v1/vehicle-maintenance/tracking-events/cars/{car}/check`

**What it does:** The car number is known (VHVM1A5)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHVM11I (Vehicle Parts Status / Mod Tracking) |
| React page(s) | TrackingPage (in features/vehiclemaint/TrackingPage.tsx) |
| Called from (React) | checkCar() — features/vehiclemaint/trackingApi.ts |
| Old backend program(s) | VHVM1A5 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | in the URL | text | yes |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-195"></a>
### 195. `POST /api/v1/vehicle-maintenance/tracking-events/close`

**What it does:** The Close button (VHVM11C, battery VHVM11J)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHVM11I (Vehicle parts status / mod tracking): Close |
| Called from (React) | closeEvent() — features/vehiclemaint/trackingApi.ts |
| Old backend program(s) | VHVM11C, VHVM11J |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| event | body (JSON) | Event { `car` (text), `eventType` (text), `eventSubType` (text), `status` (text), `dateInitialized` (text), `timeInitialized` (text), `trackingRefNo` (text), `dateClosed` (text), `timeClosed` (text), `vehicleStatus` (text), `dateLastUpdated` (text), `homeYard` (text), `incident` (text), `comment` (text), `location` (text), `locationCompleted` (text), `active` (text) } |  |
| status | body (JSON) | text |  |
| dateInitialized | body (JSON) | text |  |
| trackingRefNo | body (JSON) | text |  |
| dateClosed | body (JSON) | text |  |
| car | body (JSON) | text |  |
| incident | body (JSON) | text |  |
| comment | body (JSON) | text |  |
| location | body (JSON) | text |  |
| entryEventType | body (JSON) | text |  |
| entryEventSubType | body (JSON) | text |  |
| answer | body (JSON) | yes/no |  |

**Response**

- `200`: { `message` (text), `question` (text), `incident` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-196"></a>
### 196. `POST /api/v1/vehicle-maintenance/tracking-events/linked`

**What it does:** The events VHCI02I / VHCI03I open the screen on, with the form they fill (VHVM11A)  
**Kind:** Reads (sent as POST)

| | |
|---|---|
| Old screen(s) | VHVM11I (Vehicle Parts Status / Mod Tracking) |
| React page(s) | TrackingPage (in features/vehiclemaint/TrackingPage.tsx) |
| Called from (React) | linkedEvents() — features/vehiclemaint/trackingApi.ts |
| Old backend program(s) | VHVM11A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| dateFrom | query | text |  |
| from | body (JSON) | text |  |
| car | body (JSON) | text |  |
| incident | body (JSON) | text |  |
| status | body (JSON) | text |  |
| eventType | body (JSON) | text |  |
| dateInitialized | body (JSON) | text |  |

**Response**

- `200`: { `events` (list of Event) { `car` (text), `eventType` (text), `eventSubType` (text), `status` (text), `dateInitialized` (text), `timeInitialized` (text), `trackingRefNo` (text), `dateClosed` (text), `timeClosed` (text), `vehicleStatus` (text), `dateLastUpdated` (text), `homeYard` (text), `incident` (text), `comment` (text), `location` (text), `locationCompleted` (text), `active` (text) }, `message` (text), `form` (Form) { `car` (text), `eventType` (text), `eventSubType` (text), `status` (text), `dateInitialized` (text), `timeInitialized` (text), `trackingRefNo` (text), `dateClosed` (text), `incident` (text), `comment` (text), `location` (text), `homeYard` (text), `dateLastUpdated` (text), `locationCompleted` (text) }, `editing` (yes/no) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-197"></a>
### 197. `GET /api/v1/vehicle-maintenance/tracking-events/options`

**What it does:** Dates, event types, statuses, locations and fixed choices (VHVMDTA, VHVM11E, VHVM11F, VHVM11G)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHVM11I (Vehicle Parts Status / Mod Tracking) |
| React page(s) | TrackingPage (in features/vehiclemaint/TrackingPage.tsx) |
| Called from (React) | trackingOptions() — features/vehiclemaint/trackingApi.ts |
| Old backend program(s) | VHVMDTA, VHVM11E, VHVM11F, VHVM11G |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| from | query | text |  |

**Response**

- `200`: { `runDate` (text), `dateFrom` (text), `dateTo` (text), `searchEvents` (list of EventChoice) { `type` (text), `subType` (text), `label` (text) }, `entryEvents` (list of EventChoice) { `type` (text), `subType` (text), `label` (text) }, `statuses` (list of text), `entryStatuses` (list of text), `locations` (list of text), `carTypes` (list of text), `homeYards` (list of text), `batteryLocations` (list of text), `sortOrders` (list of text), `defaultSortOrder` (text), `queryOnly` (yes/no), `questions` (map of text → text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-198"></a>
### 198. `POST /api/v1/vehicle-maintenance/tracking-events/remove`

**What it does:** Remove an event (VHVM11C)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHVM11I (Vehicle Parts Status / Mod Tracking) |
| React page(s) | TrackingPage (in features/vehiclemaint/TrackingPage.tsx) |
| Called from (React) | removeEvent() — features/vehiclemaint/trackingApi.ts |
| Old backend program(s) | VHVM11C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| event | body (JSON) | Event { `car` (text), `eventType` (text), `eventSubType` (text), `status` (text), `dateInitialized` (text), `timeInitialized` (text), `trackingRefNo` (text), `dateClosed` (text), `timeClosed` (text), `vehicleStatus` (text), `dateLastUpdated` (text), `homeYard` (text), `incident` (text), `comment` (text), `location` (text), `locationCompleted` (text), `active` (text) } |  |
| status | body (JSON) | text |  |
| dateInitialized | body (JSON) | text |  |
| trackingRefNo | body (JSON) | text |  |
| dateClosed | body (JSON) | text |  |
| car | body (JSON) | text |  |
| incident | body (JSON) | text |  |
| comment | body (JSON) | text |  |
| location | body (JSON) | text |  |
| entryEventType | body (JSON) | text |  |
| entryEventSubType | body (JSON) | text |  |
| answer | body (JSON) | yes/no |  |

**Response**

- `200`: { `message` (text), `question` (text), `incident` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-199"></a>
### 199. `POST /api/v1/vehicle-maintenance/tracking-events/search`

**What it does:** The events matching the criteria (VHVM11A)  
**Kind:** Reads (sent as POST)

| | |
|---|---|
| Old screen(s) | VHVM11I (Vehicle Parts Status / Mod Tracking) |
| React page(s) | TrackingPage (in features/vehiclemaint/TrackingPage.tsx) |
| Called from (React) | searchEvents() — features/vehiclemaint/trackingApi.ts |
| Old backend program(s) | VHVM11A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| dateFrom | body (JSON) | text |  |
| dateTo | body (JSON) | text |  |
| car | body (JSON) | text |  |
| carType | body (JSON) | text |  |
| homeYard | body (JSON) | text |  |
| eventType | body (JSON) | text |  |
| eventSubType | body (JSON) | text |  |
| status | body (JSON) | text |  |
| location | body (JSON) | text |  |
| trackingRefNo | body (JSON) | text |  |
| sortOrder | body (JSON) | text |  |

**Response**

- `200`: { `events` (list of Event) { `car` (text), `eventType` (text), `eventSubType` (text), `status` (text), `dateInitialized` (text), `timeInitialized` (text), `trackingRefNo` (text), `dateClosed` (text), `timeClosed` (text), `vehicleStatus` (text), `dateLastUpdated` (text), `homeYard` (text), `incident` (text), `comment` (text), `location` (text), `locationCompleted` (text), `active` (text) }, `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-200"></a>
### 200. `POST /api/v1/vehicle-maintenance/tracking-events/selection`

**What it does:** What the screen shows for a selected event (VHVM11H)  
**Kind:** Reads (sent as POST)

| | |
|---|---|
| Old screen(s) | VHVM11I (Vehicle Parts Status / Mod Tracking) |
| React page(s) | TrackingPage (in features/vehiclemaint/TrackingPage.tsx) |
| Called from (React) | selectEvent() — features/vehiclemaint/trackingApi.ts |
| Old backend program(s) | VHVM11H |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | body (JSON) | text |  |
| eventType | body (JSON) | text |  |
| eventSubType | body (JSON) | text |  |
| status | body (JSON) | text |  |
| dateInitialized | body (JSON) | text |  |
| timeInitialized | body (JSON) | text |  |
| trackingRefNo | body (JSON) | text |  |
| dateClosed | body (JSON) | text |  |
| timeClosed | body (JSON) | text |  |
| vehicleStatus | body (JSON) | text |  |
| dateLastUpdated | body (JSON) | text |  |
| homeYard | body (JSON) | text |  |
| incident | body (JSON) | text |  |
| comment | body (JSON) | text |  |
| location | body (JSON) | text |  |
| locationCompleted | body (JSON) | text |  |
| active | body (JSON) | text |  |

**Response**

- `200`: { `carType` (text), `batteryReplaced` (text), `status` (text), `location` (text), `entryEventType` (text), `entryEventSubType` (text), `canWorkAssign` (yes/no), `battery` (yes/no) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-201"></a>
### 201. `POST /api/v1/vehicle-maintenance/tracking-events/update`

**What it does:** The Update button: update an open event, close a closed one (VHVM11C, battery VHVM11J)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHVM11I (Vehicle Parts Status / Mod Tracking) |
| React page(s) | TrackingPage (in features/vehiclemaint/TrackingPage.tsx) |
| Called from (React) | updateEvent() — features/vehiclemaint/trackingApi.ts |
| Old backend program(s) | VHVM11C, VHVM11J |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| event | body (JSON) | Event { `car` (text), `eventType` (text), `eventSubType` (text), `status` (text), `dateInitialized` (text), `timeInitialized` (text), `trackingRefNo` (text), `dateClosed` (text), `timeClosed` (text), `vehicleStatus` (text), `dateLastUpdated` (text), `homeYard` (text), `incident` (text), `comment` (text), `location` (text), `locationCompleted` (text), `active` (text) } |  |
| status | body (JSON) | text |  |
| dateInitialized | body (JSON) | text |  |
| trackingRefNo | body (JSON) | text |  |
| dateClosed | body (JSON) | text |  |
| car | body (JSON) | text |  |
| incident | body (JSON) | text |  |
| comment | body (JSON) | text |  |
| location | body (JSON) | text |  |
| entryEventType | body (JSON) | text |  |
| entryEventSubType | body (JSON) | text |  |
| answer | body (JSON) | yes/no |  |

**Response**

- `200`: { `message` (text), `question` (text), `incident` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-202"></a>
### 202. `POST /api/v1/vehicle-maintenance/tracking-events/work-assign`

**What it does:** Create a TRK incident for the event and record it on the event (VHVM11K, VHVM11C)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHVM11I (Vehicle Parts Status / Mod Tracking) |
| React page(s) | TrackingPage (in features/vehiclemaint/TrackingPage.tsx) |
| Called from (React) | workAssign() — features/vehiclemaint/trackingApi.ts |
| Old backend program(s) | VHVM11K, VHVM11C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| event | body (JSON) | Event { `car` (text), `eventType` (text), `eventSubType` (text), `status` (text), `dateInitialized` (text), `timeInitialized` (text), `trackingRefNo` (text), `dateClosed` (text), `timeClosed` (text), `vehicleStatus` (text), `dateLastUpdated` (text), `homeYard` (text), `incident` (text), `comment` (text), `location` (text), `locationCompleted` (text), `active` (text) } |  |
| status | body (JSON) | text |  |
| dateInitialized | body (JSON) | text |  |
| trackingRefNo | body (JSON) | text |  |
| dateClosed | body (JSON) | text |  |
| car | body (JSON) | text |  |
| incident | body (JSON) | text |  |
| comment | body (JSON) | text |  |
| location | body (JSON) | text |  |
| entryEventType | body (JSON) | text |  |
| entryEventSubType | body (JSON) | text |  |
| answer | body (JSON) | yes/no |  |

**Response**

- `200`: { `message` (text), `question` (text), `incident` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Vehicle queries

Reports about cars (read-only, except car status change): status history, car hours, fleet and repeater reports, home yard / yard status reports, daily vehicle status, consist log and tracking, batch print reports, car status change.

<a id="api-203"></a>
### 203. `GET /api/v1/vehicle-queries/batch-reports`

**What it does:** The batch print reports: key and old screen  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | — |
| Called from (React) | Not called by the React app today (kept for other clients / the old screen's behaviour) |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs:** none.

**Response**

- `200`: list of map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-204"></a>
### 204. `GET /api/v1/vehicle-queries/batch-reports/{report}/options`

**What it does:** A report's start dates, yards, minutes and printers (programs A, B, C and WS70A01)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | — |
| React page(s) | BatchReportPage (in features/vehiclequeries/BatchReportPage.tsx) |
| Called from (React) | reportOptions() — features/vehiclequeries/api.ts |
| Old backend program(s) | WS70A01 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| report | in the URL | text | yes |

**Response**

- `200`: { `report` (text), `screen` (text), `title` (text), `button` (text), `dates` (yes/no), `fromDate` (text), `toDate` (text), `yards` (list of Yard) { `code` (text), `label` (text) }, `yardRequired` (yes/no), `minutes` (number), `printers` (list of Printer) { `description` (text), `vtam` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-205"></a>
### 205. `POST /api/v1/vehicle-queries/batch-reports/{report}/print`

**What it does:** Check the criteria like the old Hard Copy and submit the report program  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | — |
| React page(s) | BatchReportPage (in features/vehiclequeries/BatchReportPage.tsx) |
| Called from (React) | printReport() — features/vehiclequeries/api.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| report | in the URL | text | yes |
| fromDate | body (JSON) | text |  |
| toDate | body (JSON) | text |  |
| yard | body (JSON) | text |  |
| minutes | body (JSON) | number |  |
| printer | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-206"></a>
### 206. `GET /api/v1/vehicle-queries/car-hours`

**What it does:** A car's revenue hours between two dates (VHCHR1I List: VHINC6A, AFCXVLD, VHCHR1A); dates yyyy-MM-dd  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCHR1I (Car Hours Report) |
| React page(s) | CarHoursPage (in features/vehiclequeries/CarHoursPage.tsx) |
| Called from (React) | carHours() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHINC6A, AFCXVLD, VHCHR1A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | query | text | yes |
| from | query | text | yes |
| to | query | text | yes |

**Response**

- `200`: { `car` (text), `fromDate` (text), `toDate` (text), `actualFrom` (text), `actualTo` (text), `hours` (number), `minutes` (number), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-207"></a>
### 207. `POST /api/v1/vehicle-queries/car-hours/print`

**What it does:** Print a car's hours (VHCHR1I Hard Copy: VHCHR01)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHCHR1I (Car Hours Report) |
| React page(s) | CarHoursPage (in features/vehiclequeries/CarHoursPage.tsx) |
| Called from (React) | printCarHours() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHCHR01 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | body (JSON) | text |  |
| fromDate | body (JSON) | text |  |
| toDate | body (JSON) | text |  |
| printer | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-208"></a>
### 208. `GET /api/v1/vehicle-queries/car-inquiry/incidents/{incident}`

**What it does:** An incident's narrative and consist (VHSV06I: VHSV06N)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSV06I (Status / History Vehicle - Inquiry V1.OCT/2001.1.0) |
| React page(s) | CarInquiryReportPage (in features/vehiclequeries/CarInquiryPage.tsx) |
| Called from (React) | carInquiryIncident() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHSV06N |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |

**Response**

- `200`: { `narrative` (list of text), `consist` (text), `cars` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-209"></a>
### 209. `GET /api/v1/vehicle-queries/car-inquiry/incidents/{incident}/repairs`

**What it does:** An incident's repairs (VHSV06I: VHSV06C)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSV06I (Status / History Vehicle - Inquiry V1.OCT/2001.1.0) |
| React page(s) | CarInquiryReportPage (in features/vehiclequeries/CarInquiryPage.tsx) |
| Called from (React) | carInquiryRepairs() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHSV06C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |

**Response**

- `200`: a list; each item is { `document` (number), `system` (text), `subSystem` (text), `disposition` (text), `serialOn` (text), `serialOff` (text), `partControl` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-210"></a>
### 210. `GET /api/v1/vehicle-queries/car-inquiry/incidents/{incident}/repairs/{document}`

**What it does:** A repair's narrative and components (VHSV06I: VHNARY, VHSV06D)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSV06I (Status / History Vehicle - Inquiry V1.OCT/2001.1.0) |
| React page(s) | CarInquiryReportPage (in features/vehiclequeries/CarInquiryPage.tsx) |
| Called from (React) | carInquiryRepair() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHSV06D |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |
| document | in the URL | number | yes |

**Response**

- `200`: { `narrative` (list of text), `components` (list of Component) { `document` (number), `component` (text), `serialOff` (text), `disposition` (text), `fault` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-211"></a>
### 211. `GET /api/v1/vehicle-queries/car-inquiry/{car}`

**What it does:** A car's status / history inquiry (VHSV07I Display, VHSV06I: VHSV06F, VHSV06A, VHSV06B)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSV07I (History / Vehicle Report Oct. 02 v.1.0) |
| React page(s) | CarInquiryPage (in features/vehiclequeries/CarInquiryPage.tsx) |
| Called from (React) | carInquiry() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHSV06F, VHSV06A, VHSV06B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | in the URL | text | yes |

**Response**

- `200`: { `title` (text), `car` (CarDetails) { `car` (text), `carShown` (text), `status` (text), `location` (text), `homeYard` (text), `ato` (text), `mtbi` (number), `warranty` (text), `hoursFromLastPm` (number), `cumulativeHours` (number) }, `incidents` (list of Incident) { `incident` (text), `date` (text), `time` (text), `symptom` (text), `location` (text), `status` (text), `direction` (text), `hours` (number), `deferredPriority` (text) }, `moveReason` (MoveReason) { `subLocation` (text), `code` (text), `description` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-212"></a>
### 212. `GET /api/v1/vehicle-queries/car-status-change/cars/{car}`

**What it does:** A car's current and previous vehicle status (VHCHG1I: VHVM1A2)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCHG1I (Change Car Status Maint Function) |
| React page(s) | CarStatusChangePage (in features/vehiclequeries/MiscPages.tsx) |
| Called from (React) | carStatus() — features/vehiclequeries/miscApi.ts |
| Old backend program(s) | VHVM1A2 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | in the URL | text | yes |

**Response**

- `200`: { `car` (text), `status` (text), `previousStatus` (text), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-213"></a>
### 213. `POST /api/v1/vehicle-queries/car-status-change/cars/{car}`

**What it does:** Change a car's vehicle status (VHCHG1I Update, Yes: VHVM1A2, VHVM1A1)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHCHG1I (Change Car Status Maint Function) |
| React page(s) | CarStatusChangePage (in features/vehiclequeries/MiscPages.tsx) |
| Called from (React) | changeCarStatus() — features/vehiclequeries/miscApi.ts |
| Old backend program(s) | VHVM1A2, VHVM1A1 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | in the URL | text | yes |
| status | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-214"></a>
### 214. `GET /api/v1/vehicle-queries/car-status-change/options`

**What it does:** Statuses a car can be changed to and the screen's prompts (VHCHG1I)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCHG1I (Change Car Status Maint Function) |
| React page(s) | CarStatusChangePage (in features/vehiclequeries/MiscPages.tsx) |
| Called from (React) | statusChangeOptions() — features/vehiclequeries/miscApi.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs:** none.

**Response**

- `200`: { `title` (text), `statuses` (list of text), `message` (text), `question` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-215"></a>
### 215. `GET /api/v1/vehicle-queries/car-status-history`

**What it does:** A car's status changes in a date range (VHCSH1I List: VHINC6A, AFCXVLD, VHCSH1A); dates yyyy-MM-dd  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCSH1I (Car Status History Report) |
| React page(s) | CarStatusHistoryPage (in features/vehiclequeries/CarStatusHistoryPage.tsx) |
| Called from (React) | carStatusHistory() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHINC6A, AFCXVLD, VHCSH1A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | query | text | yes |
| from | query | text | yes |
| to | query | text | yes |

**Response**

- `200`: { `car` (text), `homeYard` (text), `fromDate` (text), `toDate` (text), `changes` (list of StatusChange) { `location` (text), `date` (text), `time` (text), `hours` (number), `minutes` (number), `statusNew` (text), `statusPrevious` (text), `incident` (text), `symptom` (text), `action` (text), `dvsImpact` (text), `lastUpdateDate` (text), `lastUpdateTime` (text), `lastUpdateTerminal` (text), `maintUpdateDate` (text), `maintUpdateTime` (text), `maintUpdateTerminal` (text), `function` (text) }, `footer` (text), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-216"></a>
### 216. `POST /api/v1/vehicle-queries/car-status-history/print`

**What it does:** Print a car's status history (VHCSH1I Print, VHCSH2I Hard Copy: VHCSH2A)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHCSH2I (Printer Selection Screen) |
| React page(s) | CarStatusHistoryPrintPage (in features/vehiclequeries/CarStatusHistoryPage.tsx) |
| Called from (React) | printCarStatusHistory() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHCSH2A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | body (JSON) | text |  |
| fromDate | body (JSON) | text |  |
| toDate | body (JSON) | text |  |
| printer | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-217"></a>
### 217. `GET /api/v1/vehicle-queries/consist-log`

**What it does:** The consists and their cars (VHCL01I Display, VHCL02I: VHCL01E, VHCL02B, VHCL02C); from may be ALL; revenueDate yyyy-MM-dd  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCL01I (Consist Log - Criteria) |
| React page(s) | ConsistLogPage (in features/vehiclequeries/ConsistLogPage.tsx) |
| Called from (React) | consistLog() — features/vehiclequeries/consistLogApi.ts |
| Old backend program(s) | VHCL01E, VHCL02B, VHCL02C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| from | query | text |  |
| to | query | text |  |
| revenueDate | query | text |  |

**Response**

- `200`: { `criteria` (Criteria) { `from` (text), `to` (text), `revenueDate` (text), `revenueDateDb2` (text) }, `consists` (list of Consist) { `consist` (text), `origin` (text), `outOfServiceLocation` (text), `timeIn` (text), `timeOut` (text), `runTime` (text), `swap` (text), `split` (text), `washed` (text), `carCount` (number), `warning` (yes/no), `cars` (list of Car) { `car` (text), `shown` (text), `homeYard` (text), `warning` (yes/no) } }, `consistCount` (number), `carCount` (number), `pages` (number), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-218"></a>
### 218. `GET /api/v1/vehicle-queries/consist-log/options`

**What it does:** Today's revenue date and the printers of the consist log (VHCL01I)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCL01I (Consist Log - Criteria) |
| React page(s) | ConsistLogPage (in features/vehiclequeries/ConsistLogPage.tsx) |
| Called from (React) | consistLogOptions() — features/vehiclequeries/consistLogApi.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs:** none.

**Response**

- `200`: { `revenueDate` (text), `printers` (list of Printer) { `name` (text), `vtamName` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-219"></a>
### 219. `POST /api/v1/vehicle-queries/consist-log/print`

**What it does:** Print the consist log (VHCL01I Print: program VHCL011)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHCL01I (Consist Log - Criteria) |
| React page(s) | ConsistLogPage (in features/vehiclequeries/ConsistLogPage.tsx) |
| Called from (React) | printConsistLog() — features/vehiclequeries/consistLogApi.ts |
| Old backend program(s) | VHCL011 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| from | body (JSON) | text |  |
| to | body (JSON) | text |  |
| revenueDate | body (JSON) | text |  |
| printer | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-220"></a>
### 220. `GET /api/v1/vehicle-queries/consist-orientation/options`

**What it does:** Start dates and printers of the consist orientation report (VHCO01I: VHSV011, VHHPMA3, WS70A01); dates yyyy-MM-dd  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCO01I (Consist Orientation Criteria) |
| React page(s) | ConsistOrientationPage (in features/vehiclequeries/MiscPages.tsx) |
| Called from (React) | orientationOptions() — features/vehiclequeries/miscApi.ts |
| Old backend program(s) | VHSV011, VHHPMA3, WS70A01 |

**Inputs:** none.

**Response**

- `200`: { `title` (text), `fromDate` (text), `toDate` (text), `all` (text), `printers` (list of Printer) { `description` (text), `vtam` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-221"></a>
### 221. `POST /api/v1/vehicle-queries/consist-orientation/print`

**What it does:** Print the consist orientation report (VHCO01I Print: VHCO011); 'from' may be the word for every consist  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHCO01I (Consist Orientation Criteria) |
| React page(s) | ConsistOrientationPage (in features/vehiclequeries/MiscPages.tsx) |
| Called from (React) | printOrientation() — features/vehiclequeries/miscApi.ts |
| Old backend program(s) | VHCO011 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| from | body (JSON) | text |  |
| to | body (JSON) | text |  |
| fromDate | body (JSON) | text |  |
| toDate | body (JSON) | text |  |
| printer | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-222"></a>
### 222. `GET /api/v1/vehicle-queries/consist-tracking/car-details`

**What it does:** Consists in a range with each car's PM, wash and cleaning (VHST05I Display, report 2: VHST04I, VHST4A2, VHST04A, VHST04B)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHST05I (Consist Tracking - Status Train Criteria) |
| React page(s) | StatusTrainPage (in features/vehiclequeries/ConsistTrackingPage.tsx) |
| Called from (React) | carDetails() — features/vehiclequeries/consistApi.ts |
| Old backend program(s) | VHST4A2, VHST04A, VHST04B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| from | query | text |  |
| to | query | text |  |

**Response**

- `200`: { `from` (text), `to` (text), `trains` (list of DetailTrain) { `consist` (text), `origin` (text), `dateInService` (text), `timeInService` (text), `cars` (list of DetailCar) { `car` (text), `homeYard` (text), `pm` (text), `washDays` (number), `clean` (text) } } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-223"></a>
### 223. `GET /api/v1/vehicle-queries/consist-tracking/options`

**What it does:** Report types and printers of the status train criteria (VHST05I)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHST01I (Consist Tracking - Status Train Symptom Criteria); VHST05I (Consist Tracking - Status Train Criteria) |
| React page(s) | ConsistSymptomPage, StatusTrainPage (in features/vehiclequeries/ConsistTrackingPage.tsx) |
| Called from (React) | consistOptions() — features/vehiclequeries/consistApi.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs:** none.

**Response**

- `200`: { `reports` (list of text), `printers` (list of Printer) { `description` (text), `vtam` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-224"></a>
### 224. `POST /api/v1/vehicle-queries/consist-tracking/print`

**What it does:** Print report 1 or 2 for a consist range (VHST05I Print: VHST011)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHST05I (Consist Tracking - Status Train Criteria) |
| React page(s) | StatusTrainPage (in features/vehiclequeries/ConsistTrackingPage.tsx) |
| Called from (React) | printConsists() — features/vehiclequeries/consistApi.ts |
| Old backend program(s) | VHST011 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| report | body (JSON) | number |  |
| from | body (JSON) | text |  |
| to | body (JSON) | text |  |
| printer | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-225"></a>
### 225. `GET /api/v1/vehicle-queries/consist-tracking/status-trains`

**What it does:** Consists in a range with their cars (VHST05I Display, report 1: VHST02I, VHST2A1); from may be ALL  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHST05I (Consist Tracking - Status Train Criteria) |
| React page(s) | StatusTrainPage (in features/vehiclequeries/ConsistTrackingPage.tsx) |
| Called from (React) | statusTrains() — features/vehiclequeries/consistApi.ts |
| Old backend program(s) | VHST2A1 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| from | query | text |  |
| to | query | text |  |

**Response**

- `200`: { `from` (text), `to` (text), `trains` (list of Train) { `consist` (text), `origin` (text), `dateInService` (text), `timeInService` (text), `mark` (text), `orderLocation` (text), `orientation` (text), `warning` (yes/no), `cars` (list of TrainCar) { `car` (text), `leftMark` (text), `rightMark` (text), `homeYard` (text), `status` (text), `alert` (yes/no), `usable` (yes/no), `warning` (yes/no) } } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-226"></a>
### 226. `GET /api/v1/vehicle-queries/consist-tracking/symptoms`

**What it does:** A consist's cars with a symptom's counts (VHST01I Display, VHST03I: VHST3A3, VHST3A4, VHST3A1)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHST01I (Consist Tracking - Status Train Symptom Criteria) |
| React page(s) | ConsistSymptomPage (in features/vehiclequeries/ConsistTrackingPage.tsx) |
| Called from (React) | consistSymptoms() — features/vehiclequeries/consistApi.ts |
| Old backend program(s) | VHST3A3, VHST3A4, VHST3A1 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| consist | query | text |  |
| symptom | query | text |  |

**Response**

- `200`: { `consist` (text), `symptom` (text), `dateFrom` (text), `dateTo` (text), `trains` (list of SymptomTrain) { `consist` (text), `origin` (text), `dateInService` (text), `timeInService` (text), `mark` (text), `cars` (list of SymptomCar) { `car` (text), `leftMark` (text), `rightMark` (text), `software` (yes/no), `symptomCount` (number), `homeYard` (text), `alert` (yes/no), `usable` (yes/no) } } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-227"></a>
### 227. `POST /api/v1/vehicle-queries/consist-tracking/symptoms/print`

**What it does:** Print the symptom report (VHST01I Print: VHST011 report 3)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHST01I (Consist Tracking - Status Train Symptom Criteria) |
| React page(s) | ConsistSymptomPage (in features/vehiclequeries/ConsistTrackingPage.tsx) |
| Called from (React) | printConsistSymptoms() — features/vehiclequeries/consistApi.ts |
| Old backend program(s) | VHST011 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| consist | body (JSON) | text |  |
| symptom | body (JSON) | text |  |
| printer | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-228"></a>
### 228. `GET /api/v1/vehicle-queries/daily-status`

**What it does:** The daily vehicle status tables (VHDVS1I, VHDVS2I, VHDVS3I); revenueDate yyyy-MM-dd = Retrieve Data for that day, none = today  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHDVS1I (Daily Vehicle Status) |
| React page(s) | DailyStatusPage (in features/vehiclequeries/DailyStatusPage.tsx) |
| Called from (React) | dailyStatus() — features/vehiclequeries/consistLogApi.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| revenueDate | query | text |  |

**Response**

- `200`: { `revenueDate` (text), `validAsOf` (text), `tables` (list of Table) { `screen` (text), `title` (text), `columns` (list of Column) { `field` (text), `heading` (text) }, `rows` (list of map of text → any) }, `gains` (Gains) { `concord` (number), `dalyCity` (number), `hayward` (number), `richmond` (number), `total` (number) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-229"></a>
### 229. `POST /api/v1/vehicle-queries/daily-status/print`

**What it does:** Print the daily vehicle status (VHDVS4I Hard Copy: program VHDVS04)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHDVS4I (Printer Selection Screen) |
| React page(s) | DailyStatusPrintPage (in features/vehiclequeries/DailyStatusPage.tsx) |
| Called from (React) | printDailyStatus() — features/vehiclequeries/consistLogApi.ts |
| Old backend program(s) | VHDVS04 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| revenueDate | body (JSON) | text |  |
| printer | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-230"></a>
### 230. `GET /api/v1/vehicle-queries/daily-status/printers`

**What it does:** The printers of the daily vehicle status (VHDVS4I: WS70A01)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHDVS4I (Printer Selection Screen) |
| React page(s) | DailyStatusPrintPage (in features/vehiclequeries/DailyStatusPage.tsx) |
| Called from (React) | dailyStatusPrinters() — features/vehiclequeries/consistLogApi.ts |
| Old backend program(s) | WS70A01 |

**Inputs:** none.

**Response**

- `200`: a list; each item is { `name` (text), `vtamName` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-231"></a>
### 231. `GET /api/v1/vehicle-queries/dnc-sheet/options`

**What it does:** Printers of the D and C sheet reprint (VHDC01I: VHDC011)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHDC01I (Reprint D & C Sheet) |
| React page(s) | DncSheetPage (in features/vehiclequeries/MiscPages.tsx) |
| Called from (React) | dncOptions() — features/vehiclequeries/miscApi.ts |
| Old backend program(s) | VHDC011 |

**Inputs:** none.

**Response**

- `200`: { `title` (text), `yes` (text), `no` (text), `printers` (list of Printer) { `location` (text), `vtam` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-232"></a>
### 232. `POST /api/v1/vehicle-queries/dnc-sheet/print`

**What it does:** Print a blank D and C sheet or a car's / incident's sheet (VHDC01I OK: VHDC013, printDnC / printBlankDnC, VHDC012)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHDC01I (Reprint D & C Sheet) |
| React page(s) | DncSheetPage (in features/vehiclequeries/MiscPages.tsx) |
| Called from (React) | printDnc() — features/vehiclequeries/miscApi.ts |
| Old backend program(s) | VHDC013, VHDC012 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| blankForm | body (JSON) | text |  |
| car | body (JSON) | text |  |
| incident | body (JSON) | text |  |
| printer | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-233"></a>
### 233. `GET /api/v1/vehicle-queries/fleet-report`

**What it does:** The fleet report: all cars by type and state, and the available GO cars by yard (VHFR01I: VHFR01A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHFR01I (Fleet Report) |
| React page(s) | FleetReportPage (in features/vehiclequeries/FleetReportPage.tsx) |
| Called from (React) | fleetReport() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHFR01A |

**Inputs:** none.

**Response**

- `200`: { `types` (list of text), `headings` (list of text), `rows` (list of VehicleQueriesFleetReportService.Row) { `row` (number), `name` (text), `cells` (Cells) { `byType` (list of number), `total` (number) } }, `goCarsByYard` (list of YardRow) { `yard` (text), `cells` (Cells) { `byType` (list of number), `total` (number) } }, `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-234"></a>
### 234. `POST /api/v1/vehicle-queries/fleet-report/print`

**What it does:** Print the fleet report (VHFR01I Hard Copy: VHFR01C)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHFR01I (Fleet Report) |
| React page(s) | FleetReportPage (in features/vehiclequeries/FleetReportPage.tsx) |
| Called from (React) | printFleetReport() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHFR01C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| printer | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-235"></a>
### 235. `GET /api/v1/vehicle-queries/home-yard-fleet`

**What it does:** The home yard fleet summary: cars by type and state per home yard (VHHF01I: VHHF01A, VHHF01B)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHHF01I (Home Yard Fleet Report) |
| React page(s) | HomeYardFleetPage (in features/vehiclequeries/HomeYardFleetPage.tsx) |
| Called from (React) | homeYardFleet() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHHF01A, VHHF01B |

**Inputs:** none.

**Response**

- `200`: { `yards` (list of text), `types` (list of text), `headings` (list of text), `rows` (list of VehicleQueriesHomeYardFleetService.Row) { `row` (number), `name` (text), `yards` (map of text → Cells) { `byType` (list of number), `total` (number) } }, `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-236"></a>
### 236. `POST /api/v1/vehicle-queries/home-yard-fleet/print`

**What it does:** Print the home yard fleet summary (VHHF02I Hard Copy: VHHF02A)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHHF02I (Printer Selection Screen) |
| React page(s) | HomeYardFleetPrintPage (in features/vehiclequeries/HomeYardFleetPage.tsx) |
| Called from (React) | printHomeYardFleet() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHHF02A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| printer | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-237"></a>
### 237. `GET /api/v1/vehicle-queries/home-yard-status/cars`

**What it does:** The cars of the Base / Status report (VHYS02I: VHYS02A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYS01I (Home Yard Status Report Option); VHYS06I (Yard Status Report Options) |
| React page(s) | HomeYardStatusPage, YardStatusPage (in features/vehiclequeries/StatusReportPage.tsx) |
| Called from (React) | statusCars() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHYS02A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| option | query | text |  |
| yard | query | text |  |
| status | query | text |  |
| narr | query | text |  |
| carFrom | query | text |  |
| carTo | query | text |  |

**Response**

- `200`: { `criteria` (Checked) { `option` (text), `yard` (text), `status` (text), `narr` (text), `carFrom` (text), `carTo` (text), `title` (text) }, `cars` (list of Car) { `car` (text), `status` (text), `vehicleStatus` (text), `incidentIndicator` (text), `location` (text), `ato` (text), `hours` (number), `minutes` (number), `mtbi` (number), `homeYard` (text) }, `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-238"></a>
### 238. `GET /api/v1/vehicle-queries/home-yard-status/cars/{car}/incidents`

**What it does:** A car's incidents in the Base / Status report (VHYS02I: VHYS02A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYS02I (Home Yard Status); VHYS07I (Yard Status) |
| React page(s) | StatusCarsPage (in features/vehiclequeries/StatusReportPage.tsx) |
| Called from (React) | statusIncidents() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHYS02A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| option | query | text |  |
| yard | query | text |  |
| status | query | text |  |
| narr | query | text |  |
| carFrom | query | text |  |
| carTo | query | text |  |
| car | in the URL | text | yes |

**Response**

- `200`: { `car` (text), `incidents` (list of Incident) { `incident` (text), `symptom` (text), `location` (text), `date` (text), `time` (text), `status` (text), `direction` (text) }, `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-239"></a>
### 239. `GET /api/v1/vehicle-queries/home-yard-status/check`

**What it does:** Check the criteria like VHYS01I Display; option base|status|nogo|summary  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYS01I (Home Yard Status Report Option) |
| Called from (React) | Not called by the React app today (kept for other clients / the old screen's behaviour) |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| option | query | text |  |
| yard | query | text |  |
| status | query | text |  |
| narr | query | text |  |
| carFrom | query | text |  |
| carTo | query | text |  |

**Response**

- `200`: { `option` (text), `yard` (text), `status` (text), `narr` (text), `carFrom` (text), `carTo` (text), `title` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-240"></a>
### 240. `GET /api/v1/vehicle-queries/home-yard-status/narrative`

**What it does:** An incident's narrative lines (VHYS02B); homeYard is the car's home yard  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYS02I (Home Yard Status); VHYS03I (Home Yard Status - NOGO); VHYS07I (Yard Status); VHYS08I (Yard Status - NOGO) |
| React page(s) | StatusCarsPage, StatusNogoPage (in features/vehiclequeries/StatusReportPage.tsx) |
| Called from (React) | statusNarrative() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHYS02B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | query | text | yes |
| incident | query | text | yes |
| homeYard | query | text | yes |

**Response**

- `200`: list of text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-241"></a>
### 241. `GET /api/v1/vehicle-queries/home-yard-status/nogo`

**What it does:** The NOGO report: NOGO cars and their incidents (VHYS03I: VHYS03A, VHYS03B)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYS01I (Home Yard Status Report Option); VHYS06I (Yard Status Report Options) |
| React page(s) | HomeYardStatusPage, YardStatusPage (in features/vehiclequeries/StatusReportPage.tsx) |
| Called from (React) | statusNogo() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHYS03A, VHYS03B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| option | query | text |  |
| yard | query | text |  |
| status | query | text |  |
| narr | query | text |  |
| carFrom | query | text |  |
| carTo | query | text |  |

**Response**

- `200`: { `criteria` (Checked) { `option` (text), `yard` (text), `status` (text), `narr` (text), `carFrom` (text), `carTo` (text), `title` (text) }, `cars` (number), `incidents` (list of NogoIncident) { `car` (text), `incidentCar` (text), `status` (text), `location` (text), `incident` (text), `incidentLocation` (text), `date` (text), `time` (text), `direction` (text) }, `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-242"></a>
### 242. `GET /api/v1/vehicle-queries/home-yard-status/options`

**What it does:** Yards, statuses, narrative choices, car range and printers of the home yard status report (VHYS01I)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYS01I (Home Yard Status Report Option); VHYS06I (Yard Status Report Options) |
| React page(s) | HomeYardStatusPage, YardStatusPage (in features/vehiclequeries/StatusReportPage.tsx) |
| Called from (React) | statusOptions() — features/vehiclequeries/api.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs:** none.

**Response**

- `200`: { `yards` (list of text), `statuses` (list of Status) { `status` (text), `description` (text) }, `narrChoices` (list of text), `narr` (text), `carFrom` (text), `carTo` (text), `titles` (list of text), `printers` (list of Printer) { `description` (text), `vtam` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-243"></a>
### 243. `POST /api/v1/vehicle-queries/home-yard-status/print`

**What it does:** Print the home yard status report (VHYS01I Print: VHYS01C)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHYS01I (Home Yard Status Report Option); VHYS06I (Yard Status Report Options) |
| React page(s) | HomeYardStatusPage, YardStatusPage (in features/vehiclequeries/StatusReportPage.tsx) |
| Called from (React) | printStatus() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHYS01C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| option | body (JSON) | text |  |
| yard | body (JSON) | text |  |
| status | body (JSON) | text |  |
| narr | body (JSON) | text |  |
| carFrom | body (JSON) | text |  |
| carTo | body (JSON) | text |  |
| printer | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-244"></a>
### 244. `GET /api/v1/vehicle-queries/home-yard-status/summary`

**What it does:** The Summary report: the yard's cars (VHYS04I: VHYS04A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYS01I (Home Yard Status Report Option); VHYS06I (Yard Status Report Options) |
| React page(s) | HomeYardStatusPage, YardStatusPage (in features/vehiclequeries/StatusReportPage.tsx) |
| Called from (React) | statusSummary() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHYS04A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| option | query | text |  |
| yard | query | text |  |
| status | query | text |  |
| narr | query | text |  |
| carFrom | query | text |  |
| carTo | query | text |  |

**Response**

- `200`: { `criteria` (Checked) { `option` (text), `yard` (text), `status` (text), `narr` (text), `carFrom` (text), `carTo` (text), `title` (text) }, `header` (text), `cars` (list of SummaryCar) { `car` (text), `atoMissing` (yes/no), `status` (text), `location` (text), `homeYard` (text) }, `footer` (text), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-245"></a>
### 245. `GET /api/v1/vehicle-queries/home-yard-status/type-summary`

**What it does:** The yard's cars counted by type and state (VHYS05I: VHYS05A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYS05I (Home Yard Summary Report); VHYS10I (Yard Summary Report) |
| React page(s) | StatusTypeSummaryPage (in features/vehiclequeries/StatusReportPage.tsx) |
| Called from (React) | statusTypeSummary() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHYS05A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | query | text | yes |

**Response**

- `200`: { `yard` (text), `header` (text), `types` (list of text), `headings` (list of text), `rows` (list of TypeRow) { `row` (number), `name` (text), `byType` (list of number), `total` (number) }, `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-246"></a>
### 246. `GET /api/v1/vehicle-queries/printers`

**What it does:** The printers of the printer windows (WS70A01)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHCHR1I (Car Hours Report); VHCSH2I (Printer Selection Screen); VHFR01I (Fleet Report); VHHF02I (Printer Selection Screen) |
| React page(s) | CarHoursPage, CarStatusHistoryPrintPage, FleetReportPage, HomeYardFleetPrintPage (in features/vehiclequeries/CarHoursPage.tsx, features/vehiclequeries/CarStatusHistoryPage.tsx, features/vehiclequeries/FleetReportPage.tsx, features/vehiclequeries/HomeYardFleetPage.tsx) |
| Called from (React) | printers() — features/vehiclequeries/api.ts |
| Old backend program(s) | WS70A01 |

**Inputs:** none.

**Response**

- `200`: a list; each item is { `description` (text), `vtam` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-247"></a>
### 247. `GET /api/v1/vehicle-queries/repeater-cars`

**What it does:** A car's or a home yard's repeated incidents (VHRC01I Display, VHRC02I: VHCI01B, VHRC02A); car blank for all  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHRC01I (Repeater Cars Report Selection Criteria); VHRC02I (Repeater Car Summary Report) |
| React page(s) | RepeaterCarsPage, RepeaterIncidentsPage (in features/vehiclequeries/RepeaterCarsPage.tsx) |
| Called from (React) | repeaterCars() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHCI01B, VHRC02A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| homeYard | query | text | yes |
| car | query | text |  |

**Response**

- `200`: { `homeYard` (text), `car` (text), `total` (number), `incidents` (list of Incident) { `car` (text), `location` (text), `status` (text), `vehicleStatus` (text), `incidentIndicator` (text), `incident` (text), `date` (text), `time` (text), `hoursBetween` (number), `hoursFromLast` (number), `symptom` (text) }, `footer` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-248"></a>
### 248. `GET /api/v1/vehicle-queries/repeater-cars/options`

**What it does:** The home yards and printers of the repeater cars report (VHRC01I: VHYS01A, WS70A01)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHRC01I (Repeater Cars Report Selection Criteria) |
| React page(s) | RepeaterCarsPage (in features/vehiclequeries/RepeaterCarsPage.tsx) |
| Called from (React) | repeaterOptions() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHYS01A, WS70A01 |

**Inputs:** none.

**Response**

- `200`: { `homeYards` (list of text), `homeYard` (text), `printers` (list of Printer) { `description` (text), `vtam` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-249"></a>
### 249. `POST /api/v1/vehicle-queries/repeater-cars/print`

**What it does:** Print the repeater cars report (VHRC01I Hard Copy: VHRC011)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHRC01I (Repeater Cars Report Selection Criteria) |
| React page(s) | RepeaterCarsPage (in features/vehiclequeries/RepeaterCarsPage.tsx) |
| Called from (React) | printRepeaterCars() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHRC011 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| homeYard | body (JSON) | text |  |
| car | body (JSON) | text |  |
| printer | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-250"></a>
### 250. `GET /api/v1/vehicle-queries/scram`

**What it does:** Cars each home yard provides for the yards, for a schedule day and time (VHSCM1I List Details, Prv / Nxt: VHSCM1B)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSCM1I (SCRAM Report) |
| React page(s) | ScramPage (in features/vehiclequeries/MiscPages.tsx) |
| Called from (React) | scramReport() — features/vehiclequeries/miscApi.ts |
| Old backend program(s) | VHSCM1B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| day | query | text |  |
| time | query | text |  |

**Response**

- `200`: { `day` (text), `time` (text), `yards` (list of Yard) { `homeYard` (text), `rows` (list of VehicleQueriesScramService.Row) { `homeYard` (text), `cells` (list of number) }, `totals` (list of Total) { `scheduled` (number), `actual` (number), `difference` (number) }, `message` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-251"></a>
### 251. `GET /api/v1/vehicle-queries/scram/options`

**What it does:** The SCRAM report's start day and time, codes, home yards and headings (VHSCM1I: VHXREVA, VHSCM1A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSCM1I (SCRAM Report) |
| React page(s) | ScramPage (in features/vehiclequeries/MiscPages.tsx) |
| Called from (React) | scramOptions() — features/vehiclequeries/miscApi.ts |
| Old backend program(s) | VHXREVA, VHSCM1A |

**Inputs:** none.

**Response**

- `200`: { `title` (text), `day` (text), `time` (text), `days` (list of text), `times` (list of text), `homeYards` (list of text), `homeYardHeading` (text), `groups` (list of text), `columns` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-252"></a>
### 252. `GET /api/v1/vehicle-queries/vehicle-history`

**What it does:** A car's incident history (VHSV04I Display, VHSV05I: VHINC6A, AFCXVLD, VHSV05A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSV04I (History Vehicle Report Criteria) |
| React page(s) | VehicleHistoryPage (in features/vehiclequeries/VehiclePages.tsx) |
| Called from (React) | vehicleHistory() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHINC6A, AFCXVLD, VHSV05A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| report | query | number |  |
| car | query | text |  |
| fromDate | query | text |  |
| toDate | query | text |  |
| sympFrom | query | text |  |
| sympTo | query | text |  |
| deferredItems | query | text |  |

**Response**

- `200`: { `criteria` (Checked) { `report` (number), `car` (text), `fromDate` (text), `toDate` (text), `sympFrom` (text), `sympTo` (text), `deferredItems` (text) }, `title` (text), `car` (CarDetails) { `car` (text), `status` (text), `location` (text), `homeYard` (text), `ato` (text), `mtbi` (number), `warranty` (text), `currentPm` (text), `nextPm` (text), `hoursFromLastPm` (number), `timesWashed` (number), `washOverdueDays` (number), `camera` (text), `cumulativeHours` (number), `lastWash` (text), `softwareMarked` (yes/no) }, `incidents` (list of HistoryIncident) { `incident` (text), `date` (text), `time` (text), `symptom` (text), `location` (text), `status` (text), `direction` (text), `deferredPriority` (text), `hours` (number), `pmTeam` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-253"></a>
### 253. `GET /api/v1/vehicle-queries/vehicle-history/incidents/{incident}/narrative`

**What it does:** An incident's narrative lines (VHSV05I: VHSV05F)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSV05I (History Vehicle Report for the date range 01-01-2000 to 01-23-2000) |
| React page(s) | VehicleHistoryReportPage (in features/vehiclequeries/VehiclePages.tsx) |
| Called from (React) | vehicleHistoryNarrative() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHSV05F |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |

**Response**

- `200`: list of text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-254"></a>
### 254. `GET /api/v1/vehicle-queries/vehicle-history/incidents/{incident}/repairs`

**What it does:** An incident's repairs (VHSV05I: VHSV05C)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSV05I (History Vehicle Report for the date range 01-01-2000 to 01-23-2000) |
| React page(s) | VehicleHistoryReportPage (in features/vehiclequeries/VehiclePages.tsx) |
| Called from (React) | vehicleHistoryRepairs() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHSV05C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |

**Response**

- `200`: a list; each item is { `document` (number), `system` (text), `subSystem` (text), `disposition` (text), `serialOn` (text), `serialOff` (text), `partControl` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-255"></a>
### 255. `GET /api/v1/vehicle-queries/vehicle-history/incidents/{incident}/repairs/{document}`

**What it does:** A repair's narrative and components (VHSV05I: VHNARY, VHSV05D)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSV05I (History Vehicle Report for the date range 01-01-2000 to 01-23-2000) |
| React page(s) | VehicleHistoryReportPage (in features/vehiclequeries/VehiclePages.tsx) |
| Called from (React) | vehicleHistoryRepair() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHSV05D |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |
| document | in the URL | number | yes |

**Response**

- `200`: { `narrative` (list of text), `components` (list of Component) { `document` (number), `component` (text), `serialOff` (text), `disposition` (text), `fault` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-256"></a>
### 256. `POST /api/v1/vehicle-queries/vehicle-history/print`

**What it does:** Print a car's incident history (VHSV04I Print: VHSV012)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHSV04I (History Vehicle Report Criteria) |
| React page(s) | VehicleHistoryPage (in features/vehiclequeries/VehiclePages.tsx) |
| Called from (React) | printVehicleHistory() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHSV012 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| report | body (JSON) | number |  |
| car | body (JSON) | text |  |
| fromDate | body (JSON) | text |  |
| toDate | body (JSON) | text |  |
| sympFrom | body (JSON) | text |  |
| sympTo | body (JSON) | text |  |
| deferredItems | body (JSON) | text |  |
| printer | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-257"></a>
### 257. `GET /api/v1/vehicle-queries/vehicle-status`

**What it does:** A car's open incidents (VHSV01I Display, VHSV02I: VHINC6A, AFCXVLD, VHSV02A); report 1 repaired, 2 deferred  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSV01I (Status Vehicle Report Criteria) |
| React page(s) | VehicleStatusPage (in features/vehiclequeries/VehiclePages.tsx) |
| Called from (React) | vehicleStatus() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHINC6A, AFCXVLD, VHSV02A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| report | query | number |  |
| car | query | text |  |
| fromDate | query | text |  |
| toDate | query | text |  |
| sympFrom | query | text |  |
| sympTo | query | text |  |
| deferredItems | query | text |  |

**Response**

- `200`: { `criteria` (Checked) { `report` (number), `car` (text), `fromDate` (text), `toDate` (text), `sympFrom` (text), `sympTo` (text), `deferredItems` (text) }, `title` (text), `car` (CarDetails) { `car` (text), `status` (text), `location` (text), `homeYard` (text), `ato` (text), `mtbi` (number), `warranty` (text), `currentPm` (text), `nextPm` (text), `hoursFromLastPm` (number), `timesWashed` (number), `washOverdueDays` (number), `camera` (text), `cumulativeHours` (number), `lastWash` (text), `softwareMarked` (yes/no) }, `incidents` (list of Incident) { `incident` (text), `date` (text), `time` (text), `symptom` (text), `location` (text), `direction` (text), `status` (text), `hours` (number), `deferredPriority` (text), `consist` (text), `dash` (number), `dateInServiceRev` (text), `dateInService` (text), `timeInService` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-258"></a>
### 258. `GET /api/v1/vehicle-queries/vehicle-status/consist`

**What it does:** The consist an incident's car ran in, cars with orientation (VHSV02I: VHSV02C)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSV02I (Vehicle Status - Details Report from 03-01-1999 to 04-01-1999) |
| React page(s) | VehicleStatusReportPage (in features/vehiclequeries/VehiclePages.tsx) |
| Called from (React) | vehicleStatusConsist() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHSV02C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| consist | query | text | yes |
| dash | query | number | yes |
| dateInServiceRev | query | text |  |
| dateInService | query | text |  |
| timeInService | query | text |  |

**Response**

- `200`: { `consist` (text), `cars` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-259"></a>
### 259. `GET /api/v1/vehicle-queries/vehicle-status/incidents/{incident}/narrative`

**What it does:** An incident's narrative lines (VHSV02I: VHNARX)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSV02I (Vehicle Status - Details Report from 03-01-1999 to 04-01-1999) |
| React page(s) | VehicleStatusReportPage (in features/vehiclequeries/VehiclePages.tsx) |
| Called from (React) | vehicleStatusNarrative() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHNARX |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | in the URL | text | yes |

**Response**

- `200`: list of text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-260"></a>
### 260. `GET /api/v1/vehicle-queries/vehicle-status/options`

**What it does:** Report kinds, deferred items, start dates and printers of the vehicle status report (VHSV01I)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSV01I (Status Vehicle Report Criteria); VHSV04I (History Vehicle Report Criteria) |
| React page(s) | VehicleHistoryPage, VehicleStatusPage (in features/vehiclequeries/VehiclePages.tsx) |
| Called from (React) | vehicleStatusOptions() — features/vehiclequeries/api.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs:** none.

**Response**

- `200`: { `reports` (list of text), `deferredItems` (list of text), `fromDate` (text), `toDate` (text), `printers` (list of Printer) { `description` (text), `vtam` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-261"></a>
### 261. `POST /api/v1/vehicle-queries/vehicle-status/print`

**What it does:** Print the vehicle status report (VHSV01I Print: VHSV012)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHSV01I (Status Vehicle Report Criteria) |
| React page(s) | VehicleStatusPage (in features/vehiclequeries/VehiclePages.tsx) |
| Called from (React) | printVehicleStatus() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHSV012 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| report | body (JSON) | number |  |
| car | body (JSON) | text |  |
| fromDate | body (JSON) | text |  |
| toDate | body (JSON) | text |  |
| sympFrom | body (JSON) | text |  |
| sympTo | body (JSON) | text |  |
| deferredItems | body (JSON) | text |  |
| printer | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-262"></a>
### 262. `GET /api/v1/vehicle-queries/yard-status/cars`

**What it does:** The cars of the Base / Status report (VHYS07I: VHYS07A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYS01I (Home Yard Status Report Option); VHYS06I (Yard Status Report Options) |
| React page(s) | HomeYardStatusPage, YardStatusPage (in features/vehiclequeries/StatusReportPage.tsx) |
| Called from (React) | statusCars() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHYS07A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| option | query | text |  |
| yard | query | text |  |
| status | query | text |  |
| narr | query | text |  |
| carFrom | query | text |  |
| carTo | query | text |  |

**Response**

- `200`: { `criteria` (Checked) { `option` (text), `yard` (text), `status` (text), `narr` (text), `carFrom` (text), `carTo` (text), `title` (text) }, `cars` (list of Car) { `car` (text), `status` (text), `location` (text), `ato` (text), `hours` (number), `minutes` (number), `mtbi` (number), `homeYard` (text), `narrativeYard` (text) }, `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-263"></a>
### 263. `GET /api/v1/vehicle-queries/yard-status/cars/{car}/incidents`

**What it does:** A car's incidents in the Base / Status report (VHYS07I: VHYS07A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYS02I (Home Yard Status); VHYS07I (Yard Status) |
| React page(s) | StatusCarsPage (in features/vehiclequeries/StatusReportPage.tsx) |
| Called from (React) | statusIncidents() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHYS07A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| option | query | text |  |
| yard | query | text |  |
| status | query | text |  |
| narr | query | text |  |
| carFrom | query | text |  |
| carTo | query | text |  |
| car | in the URL | text | yes |

**Response**

- `200`: { `car` (text), `incidents` (list of Incident) { `incident` (text), `symptom` (text), `location` (text), `date` (text), `time` (text), `status` (text), `direction` (text) }, `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-264"></a>
### 264. `GET /api/v1/vehicle-queries/yard-status/check`

**What it does:** Check the criteria like VHYS06I Display; option base|status|nogo|summary  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYS06I (Yard Status Report Options) |
| Called from (React) | Not called by the React app today (kept for other clients / the old screen's behaviour) |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| option | query | text |  |
| yard | query | text |  |
| status | query | text |  |
| narr | query | text |  |
| carFrom | query | text |  |
| carTo | query | text |  |

**Response**

- `200`: { `option` (text), `yard` (text), `status` (text), `narr` (text), `carFrom` (text), `carTo` (text), `title` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-265"></a>
### 265. `GET /api/v1/vehicle-queries/yard-status/narrative`

**What it does:** An incident's narrative lines (VHYS07B); yard: the car's narrativeYard, or the NOGO criteria yard  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYS02I (Home Yard Status); VHYS03I (Home Yard Status - NOGO); VHYS07I (Yard Status); VHYS08I (Yard Status - NOGO) |
| React page(s) | StatusCarsPage, StatusNogoPage (in features/vehiclequeries/StatusReportPage.tsx) |
| Called from (React) | statusNarrative() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHYS07B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | query | text | yes |
| incident | query | text | yes |
| yard | query | text | yes |

**Response**

- `200`: list of text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-266"></a>
### 266. `GET /api/v1/vehicle-queries/yard-status/nogo`

**What it does:** The NOGO report: NOGO cars and their incidents (VHYS08I: VHYS08A, VHYS08B)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYS01I (Home Yard Status Report Option); VHYS06I (Yard Status Report Options) |
| React page(s) | HomeYardStatusPage, YardStatusPage (in features/vehiclequeries/StatusReportPage.tsx) |
| Called from (React) | statusNogo() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHYS08A, VHYS08B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| option | query | text |  |
| yard | query | text |  |
| status | query | text |  |
| narr | query | text |  |
| carFrom | query | text |  |
| carTo | query | text |  |

**Response**

- `200`: { `criteria` (Checked) { `option` (text), `yard` (text), `status` (text), `narr` (text), `carFrom` (text), `carTo` (text), `title` (text) }, `cars` (number), `incidents` (list of NogoIncident) { `car` (text), `incidentCar` (text), `status` (text), `homeYard` (text), `incident` (text), `incidentLocation` (text), `date` (text), `time` (text), `direction` (text) }, `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-267"></a>
### 267. `GET /api/v1/vehicle-queries/yard-status/options`

**What it does:** Yards, statuses, narrative choices, car range and printers of the yard status report (VHYS06I)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYS01I (Home Yard Status Report Option); VHYS06I (Yard Status Report Options) |
| React page(s) | HomeYardStatusPage, YardStatusPage (in features/vehiclequeries/StatusReportPage.tsx) |
| Called from (React) | statusOptions() — features/vehiclequeries/api.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs:** none.

**Response**

- `200`: { `yards` (list of text), `statuses` (list of Status) { `status` (text), `description` (text) }, `narrChoices` (list of text), `narr` (text), `carFrom` (text), `carTo` (text), `titles` (list of text), `printers` (list of Printer) { `description` (text), `vtam` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-268"></a>
### 268. `POST /api/v1/vehicle-queries/yard-status/print`

**What it does:** Print the yard status report (VHYS06I Print: VHYS06C)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHYS01I (Home Yard Status Report Option); VHYS06I (Yard Status Report Options) |
| React page(s) | HomeYardStatusPage, YardStatusPage (in features/vehiclequeries/StatusReportPage.tsx) |
| Called from (React) | printStatus() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHYS06C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| option | body (JSON) | text |  |
| yard | body (JSON) | text |  |
| status | body (JSON) | text |  |
| narr | body (JSON) | text |  |
| carFrom | body (JSON) | text |  |
| carTo | body (JSON) | text |  |
| printer | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-269"></a>
### 269. `GET /api/v1/vehicle-queries/yard-status/summary`

**What it does:** The Summary report: the yard's cars (VHYS09I: VHYS09A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYS01I (Home Yard Status Report Option); VHYS06I (Yard Status Report Options) |
| React page(s) | HomeYardStatusPage, YardStatusPage (in features/vehiclequeries/StatusReportPage.tsx) |
| Called from (React) | statusSummary() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHYS09A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| option | query | text |  |
| yard | query | text |  |
| status | query | text |  |
| narr | query | text |  |
| carFrom | query | text |  |
| carTo | query | text |  |

**Response**

- `200`: { `criteria` (Checked) { `option` (text), `yard` (text), `status` (text), `narr` (text), `carFrom` (text), `carTo` (text), `title` (text) }, `header` (text), `cars` (list of SummaryCar) { `car` (text), `atoMissing` (yes/no), `status` (text), `mtbi` (number), `homeYard` (text) }, `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-270"></a>
### 270. `GET /api/v1/vehicle-queries/yard-status/type-summary`

**What it does:** The yard's cars counted by type and state (VHYS10I: VHYS10A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYS05I (Home Yard Summary Report); VHYS10I (Yard Summary Report) |
| React page(s) | StatusTypeSummaryPage (in features/vehiclequeries/StatusReportPage.tsx) |
| Called from (React) | statusTypeSummary() — features/vehiclequeries/api.ts |
| Old backend program(s) | VHYS10A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | query | text | yes |

**Response**

- `200`: { `yard` (text), `header` (text), `types` (list of text), `headings` (list of text), `rows` (list of TypeRow) { `row` (number), `name` (text), `byType` (list of number), `total` (number) }, `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Wayside

Wayside narratives (repair, incident and PM narratives).

<a id="api-271"></a>
### 271. `POST /api/v1/wayside/narratives`

**What it does:** Add the next narrative (WS13A07 repair, WS13A04 incident, WS13A05 PM), answer the latest  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | WS13I (Add Narrative) |
| React page(s) | NarrativePage (in features/wayside/NarrativePage.tsx) |
| Called from (React) | addNarrative() — features/wayside/api.ts |
| Old backend program(s) | WS13A07, WS13A04, WS13A05 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | body (JSON) | text |  |
| repairDoc | body (JSON) | number |  |
| pmDept | body (JSON) | text |  |
| pmEquipment | body (JSON) | text |  |
| pmLocation | body (JSON) | text |  |
| pmCycle | body (JSON) | text |  |
| pmScheduled | body (JSON) | text |  |
| text | body (JSON) | text |  |

**Response**

- `200`: { `text` (text), `date` (text), `time` (text), `userGroup` (text), `row` (number), `maxRows` (number), `hasPrev` (yes/no), `hasNext` (yes/no) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-272"></a>
### 272. `GET /api/v1/wayside/narratives/latest`

**What it does:** The latest narrative of a repair (WS13A08), an incident (WSX2A01) or a PM (WSX3A) (old WS13I)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | WS13I (Add Narrative) |
| React page(s) | NarrativePage (in features/wayside/NarrativePage.tsx) |
| Called from (React) | latestNarrative() — features/wayside/api.ts |
| Old backend program(s) | WS13A08, WSX2A01, WSX3A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| incident | query | text |  |
| repairDoc | query | number |  |
| pmDept | query | text |  |
| pmEquipment | query | text |  |
| pmLocation | query | text |  |
| pmCycle | query | text |  |
| pmScheduled | query | text |  |

**Response**

- `200`: { `text` (text), `date` (text), `time` (text), `userGroup` (text), `row` (number), `maxRows` (number), `hasPrev` (yes/no), `hasNext` (yes/no) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-273"></a>
### 273. `GET /api/v1/wayside/narratives/step`

**What it does:** Prv / Nxt from the row shown (WS13A06 repair, WS13A02 incident, WS13A01 PM)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | WS13I (Add Narrative) |
| React page(s) | NarrativePage (in features/wayside/NarrativePage.tsx) |
| Called from (React) | stepNarrative() — features/wayside/api.ts |
| Old backend program(s) | WS13A06, WS13A02, WS13A01 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| direction | query | text | yes |
| row | query | number | yes |
| maxRows | query | number | yes |
| incident | query | text |  |
| repairDoc | query | number |  |
| pmDept | query | text |  |
| pmEquipment | query | text |  |
| pmLocation | query | text |  |
| pmCycle | query | text |  |
| pmScheduled | query | text |  |

**Response**

- `200`: { `text` (text), `date` (text), `time` (text), `userGroup` (text), `row` (number), `maxRows` (number), `hasPrev` (yes/no), `hasNext` (yes/no) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-274"></a>
### 274. `GET /api/v1/wayside/stock-numbers`

**What it does:** Search stock numbers by description (up to 10 characters) and department (old WS17I, program WS17A05)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | WS17I (Search Stock No Table) |
| React page(s) | StockSearchPage (in features/wayside/StockSearchPage.tsx) |
| Called from (React) | searchStock() — features/wayside/api.ts |
| Old backend program(s) | WS17A05 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| description | query | text |  |
| dept | query | text |  |

**Response**

- `200`: { `count` (number), `stockNumbers` (list of StockNumber) { `dept` (text), `stockNo` (text), `description` (text) }, `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Yard queries: make / break overrides

Make / break overrides of a yard for a revenue date.

<a id="api-275"></a>
### 275. `POST /api/v1/yard-queries/make-break-overrides`

**What it does:** Make/Break Overrides: cancel or re-activate makes and breaks (VHYT34F)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHYT34I (Make/Break Overrides) |
| React page(s) | OverridesPage (in features/yardqueries/OverridesPage.tsx) |
| Called from (React) | saveOverrides() — features/yardqueries/overridesApi.ts |
| Old backend program(s) | VHYT34F |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | body (JSON) | text |  |
| date | body (JSON) | text |  |
| overrides | body (JSON) | Overrides { `times` (map of text → text), `boxes` (map of text → yes/no) } |  |

**Response**

- `200`: { `yard` (text), `revenueDate` (text), `schedule` (text), `message` (text), `times` (map of text → list of text), `statuses` (map of text → text), `trains` (list of text), `singleTrains` (list of SingleTrain) { `train` (text), `arrival` (text), `breakScheduled` (text), `breakCancelled` (text), `makeScheduled` (text), `makeCancelled` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-276"></a>
### 276. `POST /api/v1/yard-queries/make-break-overrides/single-train`

**What it does:** Single Train Override for a train's arrival (VHYT34G)  
**Kind:** Reads (sent as POST)

| | |
|---|---|
| Old screen(s) | VHYT34I (Make/Break Overrides) |
| React page(s) | OverridesPage (in features/yardqueries/OverridesPage.tsx) |
| Called from (React) | saveSingle() — features/yardqueries/overridesApi.ts |
| Old backend program(s) | VHYT34G |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | body (JSON) | text |  |
| date | body (JSON) | text |  |
| override | body (JSON) | SingleOverride { `train` (text), `arrival` (text), `breakCancel` (yes/no), `makeCancel` (yes/no), `breakScheduled` (yes/no), `makeScheduled` (yes/no) } |  |

**Response**

- `200`: { `yard` (text), `revenueDate` (text), `schedule` (text), `message` (text), `times` (map of text → list of text), `statuses` (map of text → text), `trains` (list of text), `singleTrains` (list of SingleTrain) { `train` (text), `arrival` (text), `breakScheduled` (text), `breakCancelled` (text), `makeScheduled` (text), `makeCancelled` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-277"></a>
### 277. `POST /api/v1/yard-queries/make-break-overrides/train`

**What it does:** A train's arrival times (VHYT34J) and what an arrival is scheduled for (VHYT34K, VHYT34L, VHYT34M)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHYT34I (Make/Break Overrides) |
| React page(s) | OverridesPage (in features/yardqueries/OverridesPage.tsx) |
| Called from (React) | trainTimes() — features/yardqueries/overridesApi.ts |
| Old backend program(s) | VHYT34J, VHYT34K, VHYT34L, VHYT34M |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | body (JSON) | text |  |
| date | body (JSON) | text |  |
| train | body (JSON) | text |  |
| arrival | body (JSON) | text |  |

**Response**

- `200`: { `train` (text), `arrivals` (list of text), `scheduledFor` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-278"></a>
### 278. `POST /api/v1/yard-queries/make-break-overrides/window`

**What it does:** The window as it opens: revenue date, schedule, make / break times, trains, single-train overrides  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHYT34I (Make/Break Overrides) |
| React page(s) | OverridesPage (in features/yardqueries/OverridesPage.tsx) |
| Called from (React) | openOverrides() — features/yardqueries/overridesApi.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | body (JSON) | text |  |
| date | body (JSON) | text |  |

**Response**

- `200`: { `yard` (text), `revenueDate` (text), `schedule` (text), `message` (text), `times` (map of text → list of text), `statuses` (map of text → text), `trains` (list of text), `singleTrains` (list of SingleTrain) { `train` (text), `arrival` (text), `breakScheduled` (text), `breakCancelled` (text), `makeScheduled` (text), `makeCancelled` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Yard reports

Yard maps (Berryessa, Millbrae, Daly City, Concord, Richmond), the system-wide map, pseudo consist configuration.

<a id="api-279"></a>
### 279. `GET /api/v1/yard-reports/maps/{map}`

**What it does:** The cars on a yard map's tracks (berryessa VHIC01A, millbrae VHYT80A, daly-city-yard VHYTX5A, concord-yard VHYT70A, richmond-yard VHYT90A, daly-city-shop VHYTX0A, concord-shop VHYT60A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHIC01 (Berryessa Station(inquiry)); VHIC02 (Berryessa Station (Update)); VHY105I (Daly City Yard Map(Inquiry)); VHY106I (Daly City Yard Map (Update)); VHYT100I (Daly City Shop Map(Inquiry)); VHYT101I (Daly City Shop Update); VHYT105I (Daly City Yard Map(Inquiry)); VHYT106I (Daily City Yard Map (Update)); VHYT61I (Concord Shop Map(Update)); VHYT70I (Concord Yard Map (Inquiry)); VHYT71I (Concord yard Map(Update)); VHYT80I (Millbrae W-Line Storage); VHYT81I (Millbrae Storage Update Map); VHYT90I (Richmond Yard Map (Inquiry)); VHYT91I (Richmond Yard Map (Update)) |
| React page(s) | YardMapPage, YardMapPage (yard-maps) (in features/yard-maps/YardMapPage.tsx, features/yardreports/YardMapPage.tsx) |
| Called from (React) | fetchLabels() via MAP_APIS — features/yard-tracking/api.ts (orientation labels for the yard / shop map viewer); fetchMap() — features/yardreports/api.ts |
| Old backend program(s) | VHIC01A, VHYT80A, VHYTX5A, VHYT70A, VHYT90A, VHYTX0A, VHYT60A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| map | in the URL | text | yes |

**Response**

- `200`: { `map` (text), `yard` (text), `tracks` (list of Track) { `track` (text), `spots` (list of number) }, `cars` (list of Car) { `track` (text), `position` (number), `car` (text), `consist` (text), `orientation` (text), `label` (text), `status` (text), `condition` (text), `moveReason` (text), `homeYard` (text), `colour` (text), `background` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-280"></a>
### 280. `GET /api/v1/yard-reports/pseudo-config/{yard}`

**What it does:** A yard's tracks, consists and their cars, to build a pseudo consist from (old VHYT53I; VHYT53D, VHYT53B, VHYT53C)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT53I (Configure Pseudo(s) 08-23-04) |
| React page(s) | PseudoConfigPage (in features/yardreports/PseudoConfigPage.tsx) |
| Called from (React) | fetchPseudoConfig() — features/yardreports/api.ts |
| Old backend program(s) | VHYT53D, VHYT53B, VHYT53C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | in the URL | text | yes |

**Response**

- `200`: { `yard` (text), `tracks` (list of Track) { `track` (text), `description` (text) }, `consists` (list of Consist) { `consist` (text), `dash` (number), `display` (text), `track` (text), `indicator` (text), `resettable` (yes/no), `cars` (list of Car) { `car` (text), `leftEnd` (text), `rightEnd` (text), `type` (text), `ato` (yes/no), `incident` (yes/no), `status` (text), `homeYard` (text), `serviceable` (yes/no) } }, `message` (text), `warnings` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-281"></a>
### 281. `POST /api/v1/yard-reports/pseudo-config/{yard}/car-moves`

**What it does:** Move a car of the new consist out to a track (VHYT53H); writes  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHYT53I (Configure Pseudo(s) 08-23-04) |
| React page(s) | PseudoConfigPage (in features/yardreports/PseudoConfigPage.tsx) |
| Called from (React) | movePseudoCar() — features/yardreports/api.ts |
| Old backend program(s) | VHYT53H |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | in the URL | text | yes |
| car | body (JSON) | text |  |
| track | body (JSON) | text |  |

**Response**

- `200`: { `moved` (yes/no), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-282"></a>
### 282. `GET /api/v1/yard-reports/pseudo-config/{yard}/cars`

**What it does:** The cars on a track (or ALL) to add (VHYT53E) or insert (list=insert, VHYT53M) into a new pseudo consist  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT53I (Configure Pseudo(s) 08-23-04) |
| React page(s) | PseudoConfigPage (in features/yardreports/PseudoConfigPage.tsx) |
| Called from (React) | fetchPseudoTrackCars() — features/yardreports/api.ts |
| Old backend program(s) | VHYT53E, VHYT53M |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | in the URL | text | yes |
| track | query | text | yes |
| list | query | text |  |

**Response**

- `200`: a list; each item is { `car` (text), `leftEnd` (text), `rightEnd` (text), `type` (text), `ato` (yes/no), `incident` (yes/no), `status` (text), `homeYard` (text), `serviceable` (yes/no) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-283"></a>
### 283. `POST /api/v1/yard-reports/pseudo-config/{yard}/consists`

**What it does:** Create a pseudo consist (VHYT53F) or a partial one (VHYT53G) after the old checks (VHYT53L); writes  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHYT53I (Configure Pseudo(s) 08-23-04) |
| React page(s) | PseudoConfigPage (in features/yardreports/PseudoConfigPage.tsx) |
| Called from (React) | createPseudo() — features/yardreports/api.ts |
| Old backend program(s) | VHYT53F, VHYT53G, VHYT53L |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | in the URL | text | yes |
| consist | body (JSON) | text |  |
| partial | body (JSON) | yes/no |  |
| cars | body (JSON) | list of NewCar { `car` (text), `leftEnd` (text), `rightEnd` (text), `type` (text), `ato` (yes/no), `incident` (yes/no), `status` (text) } |  |

**Response**

- `200`: { `done` (yes/no), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-284"></a>
### 284. `POST /api/v1/yard-reports/pseudo-config/{yard}/resets`

**What it does:** Reset a consist marked C or D (VHYT53K); writes  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHYT53I (Configure Pseudo(s) 08-23-04) |
| React page(s) | PseudoConfigPage (in features/yardreports/PseudoConfigPage.tsx) |
| Called from (React) | resetPseudo() — features/yardreports/api.ts |
| Old backend program(s) | VHYT53K |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | in the URL | text | yes |
| consist | body (JSON) | text |  |
| track | body (JSON) | text |  |
| indicator | body (JSON) | text |  |

**Response**

- `200`: { `done` (yes/no), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-285"></a>
### 285. `POST /api/v1/yard-reports/pseudo-train-move`

**What it does:** Move a pseudo train's cars to another yard (old screen VHIC03I, program VHIC03A, writes)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHIC03I (Move Pseudo Train to another Yard) |
| React page(s) | PseudoTrainMovePage (in features/yardreports/PseudoTrainMovePage.tsx) |
| Called from (React) | movePseudoTrain() — features/yardreports/api.ts |
| Old backend program(s) | VHIC03A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| fromYard | body (JSON) | text |  |
| fromPosition | body (JSON) | number |  |
| toPosition | body (JSON) | number |  |
| toYard | body (JSON) | text |  |

**Response**

- `200`: { `moved` (yes/no), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-286"></a>
### 286. `GET /api/v1/yard-reports/pseudo-train-move/yards`

**What it does:** The yards a pseudo train's cars can move to (old screen VHIC03I, program VHYT09A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHIC03I (Move Pseudo Train to another Yard) |
| React page(s) | PseudoTrainMovePage (in features/yardreports/PseudoTrainMovePage.tsx) |
| Called from (React) | fetchMoveYards() — features/yardreports/api.ts |
| Old backend program(s) | VHYT09A |

**Inputs:** none.

**Response**

- `200`: list of text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-287"></a>
### 287. `GET /api/v1/yard-reports/system-wide`

**What it does:** The BART system-wide map: the places it marks and the cars at each (program VHSW01A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHSW01I (BART System Wide Map) |
| React page(s) | SystemWidePage (in features/yardreports/SystemWidePage.tsx) |
| Called from (React) | fetchSystemWide() — features/yardreports/api.ts |
| Old backend program(s) | VHSW01A |

**Inputs:** none.

**Response**

- `200`: { `yard` (text), `locations` (list of Location) { `location` (text), `cars` (list of text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Yard tracking car moves

Moving cars, orientation, yard print.

<a id="api-288"></a>
### 288. `GET /api/v1/yard-tracking/car-moves`

**What it does:** A track's cars to move (VHYT11I: VHYT08B, VHYT08C, VHYT08A, VHYT11A, VH01A02), page 1.. of 30 positions  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT11I (Yard Detail Update) |
| React page(s) | CarMovePage (in features/yardtracking/MovePages.tsx) |
| Called from (React) | fetchMoveTrack() — features/yardtracking/moveApi.ts |
| Old backend program(s) | VHYT08B, VHYT08C, VHYT08A, VHYT11A, VH01A02 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | query | text |  |
| subLocation | query | text |  |
| toSubLocation | query | text |  |
| page | query | number |  |

**Response**

- `200`: { `yard` (text), `yardDescription` (text), `subLocation` (text), `subLocationDescription` (text), `toSubLocation` (text), `pseudoCaption` (text), `page` (number), `previous` (yes/no), `next` (yes/no), `positions` (list of Position) { `slot` (number), `position` (number), `carShown` (text), `car` (text), `pseudoTrain` (text), `status` (text), `previousStatus` (text), `homeYard` (text), `color` (text), `statusColor` (text), `enabled` (yes/no) }, `moveTo` (list of Location) { `code` (text), `description` (text) }, `canPseudoTrain` (yes/no), `canMoveYard` (yes/no), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-289"></a>
### 289. `POST /api/v1/yard-tracking/car-moves/actions`

**What it does:** Positions clicked then a button: move (VHYT11C, VHYT11B writes), pseudo-train, reverse (VHYT11F writes), fix-order, orientation, move-yard, print  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHYT11I (Yard Detail Update) |
| React page(s) | CarMovePage (in features/yardtracking/MovePages.tsx) |
| Called from (React) | moveAction() — features/yardtracking/moveApi.ts |
| Old backend program(s) | VHYT11C, VHYT11B, VHYT11F |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | body (JSON) | text |  |
| subLocation | body (JSON) | text |  |
| toSubLocation | body (JSON) | text |  |
| page | body (JSON) | number |  |
| slots | body (JSON) | list of number |  |
| action | body (JSON) | text |  |
| confirm | body (JSON) | yes/no |  |

**Response**

- `200`: { `message` (text), `question` (text), `opens` (text), `with` (map of text → any), `track` (Track) { `yard` (text), `yardDescription` (text), `subLocation` (text), `subLocationDescription` (text), `toSubLocation` (text), `pseudoCaption` (text), `page` (number), `previous` (yes/no), `next` (yes/no), `positions` (list of Position) { `slot` (number), `position` (number), `carShown` (text), `car` (text), `pseudoTrain` (text), `status` (text), `previousStatus` (text), `homeYard` (text), `color` (text), `statusColor` (text), `enabled` (yes/no) }, `moveTo` (list of Location) { `code` (text), `description` (text) }, `canPseudoTrain` (yes/no), `canMoveYard` (yes/no), `message` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-290"></a>
### 290. `GET /api/v1/yard-tracking/orientation`

**What it does:** A track's cars and a car's orientation marks (VHYT13I: VHYT13A, VHYT13B)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT13I (Change Orientation) |
| React page(s) | OrientationPage (in features/yardtracking/MovePages.tsx) |
| Called from (React) | fetchOrientation() — features/yardtracking/moveApi.ts |
| Old backend program(s) | VHYT13A, VHYT13B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | query | text |  |
| subLocation | query | text |  |
| carNo | query | text |  |

**Response**

- `200`: { `yard` (text), `subLocation` (text), `cars` (list of text), `car` (text), `orientations` (list of text), `current` (text), `canChange` (yes/no), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-291"></a>
### 291. `POST /api/v1/yard-tracking/orientation`

**What it does:** Change a car's orientation (VHYT13E checks, VHYT13C and VHYT13D write)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHYT13I (Change Orientation) |
| React page(s) | OrientationPage (in features/yardtracking/MovePages.tsx) |
| Called from (React) | changeOrientation() — features/yardtracking/moveApi.ts |
| Old backend program(s) | VHYT13E, VHYT13C, VHYT13D |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | body (JSON) | text |  |
| subLocation | body (JSON) | text |  |
| carNo | body (JSON) | text |  |
| orientation | body (JSON) | text |  |

**Response**

- `200`: { `yard` (text), `subLocation` (text), `cars` (list of text), `car` (text), `orientations` (list of text), `current` (text), `canChange` (yes/no), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-292"></a>
### 292. `GET /api/v1/yard-tracking/yard-print`

**What it does:** The yard car list hard copy's printers (VHYT24I: WS70A01)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT24I (Yard Tracking Inventory Report) |
| React page(s) | YardPrintPage (in features/yardtracking/MovePages.tsx) |
| Called from (React) | fetchYardPrint() — features/yardtracking/moveApi.ts |
| Old backend program(s) | WS70A01 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | query | text |  |

**Response**

- `200`: { `yard` (text), `printers` (list of Printer) { `location` (text), `name` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-293"></a>
### 293. `POST /api/v1/yard-tracking/yard-print`

**What it does:** Print a yard's car list (VHYT24A, VHYT24B..E, VHYT02C/E/F/G by yard)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHYT24I (Yard Tracking Inventory Report) |
| React page(s) | YardPrintPage (in features/yardtracking/MovePages.tsx) |
| Called from (React) | printYard() — features/yardtracking/moveApi.ts |
| Old backend program(s) | VHYT24A, VHYT24B, VHYT02C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | body (JSON) | text |  |
| printer | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Yard tracking maps

The yard tracking maps (Dublin, Pittsburg, Hayward shop), printers, maintenance access.

<a id="api-294"></a>
### 294. `GET /api/v1/yard-tracking/maps/concord-shop`

**What it does:** The cars on the Concord shop map (old VHYT60I, program VHYT60A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT60I (Concord Shop Map(Inquiry)) |
| Called from (React) | Not called by the React app today (kept for other clients / the old screen's behaviour) |
| Old backend program(s) | VHYT60A |

**Inputs:** none.

**Response**

- `200`: { `map` (text), `screen` (text), `yard` (text), `pseudoTrack` (text), `shopReport` (ShopReport) { `whichReport` (text), `yard` (text) }, `tracks` (list of Track) { `track` (text), `spots` (list of number) }, `cars` (list of Car) { `track` (text), `position` (number), `car` (text), `consist` (text), `orientation` (text), `label` (text), `status` (text), `condition` (text), `moveReason` (text), `homeYard` (text), `colour` (text), `background` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-295"></a>
### 295. `GET /api/v1/yard-tracking/maps/richmond-shop`

**What it does:** The cars on the Richmond shop map (old VHYT96I, program VHYT95A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT96I (Richmond Shop Map(Inquiry)) |
| React page(s) | YardMapPage (yard-maps) (in features/yard-maps/YardMapPage.tsx) |
| Called from (React) | fetchLabels() via MAP_APIS — features/yard-tracking/api.ts (orientation labels for the yard / shop map viewer) |
| Old backend program(s) | VHYT95A |

**Inputs:** none.

**Response**

- `200`: { `map` (text), `screen` (text), `yard` (text), `pseudoTrack` (text), `shopReport` (ShopReport) { `whichReport` (text), `yard` (text) }, `tracks` (list of Track) { `track` (text), `spots` (list of number) }, `cars` (list of Car) { `track` (text), `position` (number), `car` (text), `consist` (text), `orientation` (text), `label` (text), `status` (text), `condition` (text), `moveReason` (text), `homeYard` (text), `colour` (text), `background` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-296"></a>
### 296. `GET /api/v1/yard-tracking/maps/{map}`

**What it does:** The cars on a yard tracking map (dublin / dublin-update VHYT40A, pittsburg / pittsburg-update VHYT50A, hayward-shop VHYT04A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT04I (Hayward Shop Map - Inquiry); VHYT40I (Dublin Pleasanton Map); VHYT41I (Dublin Pleasanton Map (Update)); VHYT50I (Pittsburg / Baypoint Map); VHYT51I (Pittsburg / Baypoint Map (Update)); VHYT60I (Concord Shop Map(Inquiry)); VHYT96I (Richmond Shop Map(Inquiry)) |
| React page(s) | TrackingMapPage, YardMapPage (yard-maps) (in features/yard-maps/YardMapPage.tsx, features/yardtracking/TrackingMapPage.tsx) |
| Called from (React) | fetchLabels() via MAP_APIS — features/yard-tracking/api.ts (orientation labels for the yard / shop map viewer); fetchTrackingMap() — features/yardtracking/mapsApi.ts |
| Old backend program(s) | VHYT40A, VHYT50A, VHYT04A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| map | in the URL | text | yes |

**Response**

- `200`: { `map` (text), `screen` (text), `yard` (text), `pseudoTrack` (text), `shopReport` (ShopReport) { `whichReport` (text), `yard` (text) }, `tracks` (list of Track) { `track` (text), `spots` (list of number) }, `cars` (list of Car) { `track` (text), `position` (number), `car` (text), `consist` (text), `orientation` (text), `label` (text), `status` (text), `condition` (text), `moveReason` (text), `homeYard` (text), `colour` (text), `background` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-297"></a>
### 297. `GET /api/v1/yard-tracking/maps/{map}/maintenance-access`

**What it does:** May the signed-on user group open the update map's maintenance menu (VHYTM6I)? (access list VH01A02)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT04I (Hayward Shop Map - Inquiry); VHYT40I (Dublin Pleasanton Map); VHYT41I (Dublin Pleasanton Map (Update)); VHYT50I (Pittsburg / Baypoint Map); VHYT51I (Pittsburg / Baypoint Map (Update)); VHYT60I (Concord Shop Map(Inquiry)); VHYT96I (Richmond Shop Map(Inquiry)) |
| React page(s) | TrackingMapPage (in features/yardtracking/TrackingMapPage.tsx) |
| Called from (React) | maintenanceAccess() — features/yardtracking/mapsApi.ts; maintenanceAllowed() — features/yard-maps/actions/actions.ts |
| Old backend program(s) | VH01A02 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| map | in the URL | text | yes |

**Response**

- `200`: map of text → yes/no
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Yard tracking pseudo trains

Pseudo trains on the yard map.

<a id="api-298"></a>
### 298. `POST /api/v1/yard-tracking/consist-verify/open`

**What it does:** VHYT12I opening: the cars picked (VHYT12A, VHYT12C) and their checks; answers: carsInConsist  
**Kind:** Reads (sent as POST)

| | |
|---|---|
| Old screen(s) | VHYT12I (PSEUDO MAKE TRAIN) |
| React page(s) | ConsistVerifyPage (in features/yardtracking/PseudoTrainPages.tsx) |
| Called from (React) | openVerify() — features/yardtracking/pseudoApi.ts |
| Old backend program(s) | VHYT12A, VHYT12C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | body (JSON) | text |  |
| track | body (JSON) | text |  |
| fromPosition | body (JSON) | number |  |
| toPosition | body (JSON) | number |  |
| consist | body (JSON) | text |  |
| answers | body (JSON) | map of text → text |  |

**Response**

- `200`: { `cars` (list of Car) { `position` (number), `car` (text), `colour` (text), `consist` (text), `consistColour` (text), `location` (text), `homeYard` (text) }, `consist` (text), `message` (text), `verifyEnabled` (yes/no), `resetEnabled` (yes/no), `question` (Question) { `key` (text), `title` (text), `text` (text) }, `notice` (text), `closed` (yes/no) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-299"></a>
### 299. `POST /api/v1/yard-tracking/consist-verify/reset`

**What it does:** VHYT12I Reset: take the cars off their train (VHYT12E); answers: carsInConsist  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHYT12I (PSEUDO MAKE TRAIN) |
| React page(s) | ConsistVerifyPage (in features/yardtracking/PseudoTrainPages.tsx) |
| Called from (React) | resetConsist() — features/yardtracking/pseudoApi.ts |
| Old backend program(s) | VHYT12E |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | body (JSON) | text |  |
| track | body (JSON) | text |  |
| fromPosition | body (JSON) | number |  |
| toPosition | body (JSON) | number |  |
| consist | body (JSON) | text |  |
| answers | body (JSON) | map of text → text |  |

**Response**

- `200`: { `cars` (list of Car) { `position` (number), `car` (text), `colour` (text), `consist` (text), `consistColour` (text), `location` (text), `homeYard` (text) }, `consist` (text), `message` (text), `verifyEnabled` (yes/no), `resetEnabled` (yes/no), `question` (Question) { `key` (text), `title` (text), `text` (text) }, `notice` (text), `closed` (yes/no) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-300"></a>
### 300. `POST /api/v1/yard-tracking/consist-verify/verify`

**What it does:** VHYT12I Verify: check the train number (VHYT12B) and write the train (VHYT12D); answers: carsInConsist, override  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHYT12I (PSEUDO MAKE TRAIN) |
| React page(s) | ConsistVerifyPage (in features/yardtracking/PseudoTrainPages.tsx) |
| Called from (React) | verifyConsist() — features/yardtracking/pseudoApi.ts |
| Old backend program(s) | VHYT12B, VHYT12D |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | body (JSON) | text |  |
| track | body (JSON) | text |  |
| fromPosition | body (JSON) | number |  |
| toPosition | body (JSON) | number |  |
| consist | body (JSON) | text |  |
| answers | body (JSON) | map of text → text |  |

**Response**

- `200`: { `cars` (list of Car) { `position` (number), `car` (text), `colour` (text), `consist` (text), `consistColour` (text), `location` (text), `homeYard` (text) }, `consist` (text), `message` (text), `verifyEnabled` (yes/no), `resetEnabled` (yes/no), `question` (Question) { `key` (text), `title` (text), `text` (text) }, `notice` (text), `closed` (yes/no) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-301"></a>
### 301. `GET /api/v1/yard-tracking/hayward-yard-map`

**What it does:** Vhyt07i: the cars on the Hayward yard map (VHYT07A) and what its buttons open  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT07I (Hayward Yard Map - Inquiry) |
| React page(s) | HaywardYardMapPage, YardMapPage (yard-maps) (in features/yard-maps/YardMapPage.tsx, features/yardtracking/PseudoTrainPages.tsx) |
| Called from (React) | fetchLabels() via MAP_APIS — features/yard-tracking/api.ts (orientation labels for the yard / shop map viewer); haywardYardMap() — features/yardtracking/pseudoApi.ts |
| Old backend program(s) | VHYT07A |

**Inputs:** none.

**Response**

- `200`: { `screen` (text), `yard` (text), `tracks` (list of Track) { `track` (text), `spots` (list of number) }, `cars` (list of Car) { `track` (text), `position` (number), `car` (text), `consist` (text), `orientation` (text), `label` (text), `status` (text), `condition` (text), `moveReason` (text), `homeYard` (text), `colour` (text), `background` (text) }, `spots` (list of Spot) { `caption` (text), `track` (text) }, `pseudoTrainYard` (text), `printYard` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-302"></a>
### 302. `GET /api/v1/yard-tracking/pseudo-trains`

**What it does:** VHYT09I List: the yard's pseudo trains with their cars (VHYT09B, VHYT09C)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT09I (PSEUDO STATUS TRAIN VER - FEB-2002 - 1.0) |
| React page(s) | PseudoTrainPage (in features/yardtracking/PseudoTrainPages.tsx) |
| Called from (React) | pseudoTrains() — features/yardtracking/pseudoApi.ts |
| Old backend program(s) | VHYT09B, VHYT09C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | query | text | yes |

**Response**

- `200`: { `yard` (text), `consists` (list of Consist) { `consist` (text), `track` (text), `yard` (text), `dateLastUpdated` (text), `timeLastUpdated` (text), `cars` (list of Car) { `position` (number), `car` (text), `homeYard` (text), `colour` (text) } }, `message` (text), `printable` (yes/no) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-303"></a>
### 303. `GET /api/v1/yard-tracking/pseudo-trains/options`

**What it does:** VHYT09I opening: the yards (VHYT09A plus ALL), the yard shown first and the message  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT09I (PSEUDO STATUS TRAIN VER - FEB-2002 - 1.0) |
| React page(s) | PseudoTrainPage (in features/yardtracking/PseudoTrainPages.tsx) |
| Called from (React) | pseudoOptions() — features/yardtracking/pseudoApi.ts |
| Old backend program(s) | VHYT09A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | query | text |  |

**Response**

- `200`: { `yards` (list of text), `yard` (text), `message` (text), `pageSize` (number) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-304"></a>
### 304. `POST /api/v1/yard-tracking/pseudo-trains/print`

**What it does:** VHYT01I Hard Copy: print the yard's pseudo status trains (VHYT01A)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHYT01I (Pseudo Status Train Report) |
| React page(s) | PseudoPrintPage (in features/yardtracking/PseudoTrainPages.tsx) |
| Called from (React) | printPseudoTrains() — features/yardtracking/pseudoApi.ts |
| Old backend program(s) | VHYT01A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | body (JSON) | text |  |
| printer | body (JSON) | text |  |

**Response**

- `200`: map of text → yes/no
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-305"></a>
### 305. `GET /api/v1/yard-tracking/pseudo-trains/printers`

**What it does:** VHYT01I: the printers (WS70A01)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT01I (Pseudo Status Train Report) |
| React page(s) | PseudoPrintPage (in features/yardtracking/PseudoTrainPages.tsx) |
| Called from (React) | pseudoPrinters() — features/yardtracking/pseudoApi.ts |
| Old backend program(s) | WS70A01 |

**Inputs:** none.

**Response**

- `200`: a list; each item is { `description` (text), `vtam` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Yard tracking queries

Yard tracking queries.

<a id="api-306"></a>
### 306. `GET /api/v1/yard-queries/car-history`

**What it does:** Car location history for a yard, dates (yyyy-MM-dd) and car range (old VHYT29I, program VHYT29A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT29I (Car Location History Report); VHYT33I (Yard Vehicle Status History Report) |
| React page(s) | HistoryPage (in features/yardqueries/HistoryPage.tsx) |
| Called from (React) | fetchCarHistory() — features/yardqueries/api.ts |
| Old backend program(s) | VHYT29A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | query | text |  |
| from | query | text |  |
| to | query | text |  |
| fromCar | query | text |  |
| toCar | query | text |  |

**Response**

- `200`: { `yard` (text), `from` (text), `to` (text), `fromCar` (text), `toCar` (text), `maxRowsReached` (yes/no), `rows` (list of Move) { `car` (text), `track` (text), `position` (number), `status` (text), `orientation` (text), `dateMoved` (text), `timeMoved` (text), `previousTrack` (text), `previousPosition` (number), `reason` (text), `reasonCode` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-307"></a>
### 307. `GET /api/v1/yard-queries/out-of-service`

**What it does:** Reason out of service report, detail or summary, for a yard and dates yyyy-MM-dd (old VHYT32I; VHYT32A, VHYT32B, VHYT32C, VHYT32D)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT32I (REASON OUT OF SERVICE - DETAIL or SUMMARY) |
| React page(s) | OutOfServicePage (in features/yardqueries/OutOfServicePage.tsx) |
| Called from (React) | fetchOutOfService() — features/yardqueries/reportsApi.ts |
| Old backend program(s) | VHYT32A, VHYT32B, VHYT32C, VHYT32D |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | query | text |  |
| from | query | text |  |
| to | query | text |  |
| summary | query | yes/no |  |

**Response**

- `200`: { `heading` (text), `shop` (text), `from` (text), `to` (text), `runTime` (text), `daysCaption` (text), `totalDays` (text), `timeCaption` (text), `totalTime` (text), `detailGroups` (list of text), `detail` (Table) { `headings` (list of text), `rows` (list of list of text) }, `summaryNote` (text), `summary` (Table) { `headings` (list of text), `rows` (list of list of text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-308"></a>
### 308. `GET /api/v1/yard-queries/report-options`

**What it does:** The reports criteria window's printers, yards and proposed dates (old VHYT27I; WS70A01, VHYT27B, VHRT04A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT27I (Reports Criteria Selection Window) |
| React page(s) | ReportsPage (in features/yardqueries/ReportsPage.tsx) |
| Called from (React) | fetchReportOptions() — features/yardqueries/api.ts |
| Old backend program(s) | WS70A01, VHYT27B, VHRT04A |

**Inputs:** none.

**Response**

- `200`: { `printers` (list of Printer) { `description` (text), `vtam` (text) }, `yards` (list of Code) { `code` (text), `description` (text) }, `from` (text), `to` (text), `warnings` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-309"></a>
### 309. `POST /api/v1/yard-queries/reports/print`

**What it does:** Print a yard report on a MARIS printer (old VHYT27I Hard Copy; VHYT27A / F / C / D / E / G)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHYT27I (Reports Criteria Selection Window) |
| React page(s) | ReportsPage (in features/yardqueries/ReportsPage.tsx) |
| Called from (React) | printReport() — features/yardqueries/api.ts |
| Old backend program(s) | VHYT27A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| report | body (JSON) | text |  |
| yard | body (JSON) | text |  |
| printer | body (JSON) | text |  |
| from | body (JSON) | text |  |
| to | body (JSON) | text |  |
| fromCar | body (JSON) | text |  |
| toCar | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-310"></a>
### 310. `GET /api/v1/yard-queries/shop-status/{yard}`

**What it does:** A yard's shop status: cars in the shop and their time there, cars out of the yard (old VHYT25I; VHYT25A, VHYT30A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT25I (VHYT25I) |
| React page(s) | ShopStatusPage (in features/yardqueries/ShopStatusPage.tsx) |
| Called from (React) | fetchShopStatus() — features/yardqueries/api.ts |
| Old backend program(s) | VHYT25A, VHYT30A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | in the URL | text | yes |

**Response**

- `200`: { `yard` (text), `shop` (text), `runTime` (text), `cars` (list of Car) { `track` (text), `position` (number), `car` (text), `leftEnd` (text), `rightEnd` (text), `status` (text), `incident` (yes/no), `dateIn` (text), `timeIn` (text), `reason` (text), `elapsedDays` (number), `elapsedHours` (number) }, `averageDays` (number), `averageHours` (number), `totalCars` (number), `outOfYard` (OutOfYard) { `transferTrack` (text), `cars` (list of OutCar) { `origin` (text), `track` (text), `position` (number), `car` (text), `leftEnd` (text), `rightEnd` (text), `status` (text), `incident` (yes/no), `dateIn` (text), `timeIn` (text), `reason` (text), `elapsedDays` (number), `elapsedHours` (number), `elapsedMinutes` (number) }, `averageDays` (number), `averageHours` (number), `totalCars` (number) }, `grandTotal` (number) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-311"></a>
### 311. `GET /api/v1/yard-queries/status-history`

**What it does:** Yard vehicle status history for a yard and dates (yyyy-MM-dd) (old VHYT33I, program VHYT33A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT29I (Car Location History Report); VHYT33I (Yard Vehicle Status History Report) |
| React page(s) | HistoryPage (in features/yardqueries/HistoryPage.tsx) |
| Called from (React) | fetchStatusHistory() — features/yardqueries/api.ts |
| Old backend program(s) | VHYT33A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | query | text |  |
| from | query | text |  |
| to | query | text |  |

**Response**

- `200`: { `yard` (text), `from` (text), `to` (text), `maxRowsReached` (yes/no), `rows` (list of StatusChange) { `car` (text), `dateChanged` (text), `timeChanged` (text), `track` (text), `newStatus` (text), `previousStatus` (text), `reason` (text), `reasonCode` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-312"></a>
### 312. `GET /api/v1/yard-queries/yard-location`

**What it does:** Yard location status report for a yard (old VHYT26I; VHYT26A, VHYT30A, VHYT26C)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT26I (VHYT26I) |
| React page(s) | YardLocationPage (in features/yardqueries/YardLocationPage.tsx) |
| Called from (React) | fetchYardLocation() — features/yardqueries/reportsApi.ts |
| Old backend program(s) | VHYT26A, VHYT30A, VHYT26C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | query | text |  |

**Response**

- `200`: { `title` (text), `yardName` (text), `runDate` (text), `runTime` (text), `totalCaption` (text), `totalCars` (text), `testTracksNote` (text), `cars` (Table) { `headings` (list of text), `rows` (list of list of text) }, `reasons` (Table) { `headings` (list of text), `rows` (list of list of text) }, `homeYards` (Table) { `headings` (list of text), `rows` (list of list of text) }, `exchangeTitle` (text), `exchange` (Table) { `headings` (list of text), `rows` (list of list of text) }, `homeYardsButton` (text), `reasonsButton` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Yard tracking: Hayward yard map (update)

The Hayward yard update map.

<a id="api-313"></a>
### 313. `GET /api/v1/yard-tracking/hayward-yard`

**What it does:** VHYT05I: the cars on the Hayward yard's tracks and whether Maint is allowed  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT05I (Hayward Yard Map(Update)) |
| React page(s) | HaywardYardPage (in features/yardtracking/HaywardYardPage.tsx) |
| Called from (React) | fetchHaywardMap() — features/yardtracking/haywardApi.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs:** none.

**Response**

- `200`: { `yard` (text), `pseudoTrack` (text), `maintenance` (yes/no), `tracks` (list of Track) { `track` (text), `spots` (list of number) }, `trackButtons` (list of TrackButton) { `label` (text), `code` (text) }, `cars` (list of Car) { `track` (text), `position` (number), `code` (text), `car` (text), `consist` (text), `orientation` (text), `label` (text), `status` (text), `condition` (text), `moveReason` (text), `homeYard` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-314"></a>
### 314. `POST /api/v1/yard-tracking/hayward-yard/selection`

**What it does:** VHYT05I clicks: the window they open (VHYT11I) and what the map passes to it  
**Kind:** Reads (sent as POST)

| | |
|---|---|
| Old screen(s) | VHYT05I (Hayward Yard Map(Update)) |
| React page(s) | HaywardYardPage (in features/yardtracking/HaywardYardPage.tsx) |
| Called from (React) | selectOnHaywardMap() — features/yardtracking/haywardApi.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| clicks | body (JSON) | list of Click { `spot` (text), `track` (text), `pseudo` (yes/no) } |  |

**Response**

- `200`: { `open` (text), `params` (map of text → any) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Yard tracking: shop activity and trains

Shop activity, force clear, pseudo corrections.

<a id="api-315"></a>
### 315. `POST /api/v1/yard-tracking/car-history/print`

**What it does:** Print a car's history report (old VHYT22I, VHYT22A) on a printer (its WS70A01 row)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHYT22I (Yard Tracking SVHV Report) |
| React page(s) | CarHistoryPrintPage (in features/yardtracking/YardTrackingMiscPages.tsx) |
| Called from (React) | printCarHistory() — features/yardtracking/miscApi.ts |
| Old backend program(s) | VHYT22A, WS70A01 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| car | body (JSON) | text |  |
| printer | body (JSON) | number |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-316"></a>
### 316. `POST /api/v1/yard-tracking/force-clear`

**What it does:** Force clear an in-service train to a location (old VHYT54I: VHYT54A, VHYT54B, VHYT54C)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHYT54I (Force Clear 08-04) |
| React page(s) | ForceClearPage (in features/yardtracking/YardTrackingMiscPages.tsx) |
| Called from (React) | forceClear() — features/yardtracking/miscApi.ts |
| Old backend program(s) | VHYT54A, VHYT54B, VHYT54C |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| train | body (JSON) | text |  |
| location | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-317"></a>
### 317. `GET /api/v1/yard-tracking/printers`

**What it does:** The printers the yard tracking print windows list (WS70A01)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT22I (Yard Tracking SVHV Report); VHYT23I (Shop Activity Report); VHYT31I (SHOP ACTIVITY) |
| React page(s) | CarHistoryPrintPage, ShopActivityPage, ShopActivityPrintPage (in features/yardtracking/YardTrackingMiscPages.tsx) |
| Called from (React) | printers() — features/yardtracking/miscApi.ts |
| Old backend program(s) | WS70A01 |

**Inputs:** none.

**Response**

- `200`: a list; each item is { `index` (number), `name` (text), `description` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-318"></a>
### 318. `GET /api/v1/yard-tracking/pseudo-correction`

**What it does:** In-service trains of a dispatch location (old VHYT52I, VHYT52A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT52I (Pseudo Correction) |
| React page(s) | PseudoCorrectionPage (in features/yardtracking/YardTrackingMiscPages.tsx) |
| Called from (React) | pseudoTrains() — features/yardtracking/miscApi.ts |
| Old backend program(s) | VHYT52A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | query | text |  |
| whichGui | query | text |  |
| location | query | text |  |

**Response**

- `200`: { `yard` (text), `yardChoosable` (yes/no), `trains` (list of Train) { `consist` (text), `cars` (list of text), `status` (text), `noCars` (text) }, `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-319"></a>
### 319. `POST /api/v1/yard-tracking/pseudo-correction/retrieve`

**What it does:** Request a listed train's cars back into the pseudo track (old VHYT52I Retrieve Consist, VHYT52B)  
**Kind:** Reads (sent as POST)

| | |
|---|---|
| Old screen(s) | VHYT52I (Pseudo Correction) |
| React page(s) | PseudoCorrectionPage (in features/yardtracking/YardTrackingMiscPages.tsx) |
| Called from (React) | retrieveTrain() — features/yardtracking/miscApi.ts |
| Old backend program(s) | VHYT52B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | body (JSON) | text |  |
| whichGui | body (JSON) | text |  |
| location | body (JSON) | text |  |
| row | body (JSON) | number |  |

**Response**

- `200`: { `message` (text), `trains` (list of Train) { `consist` (text), `cars` (list of text), `status` (text), `noCars` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-320"></a>
### 320. `POST /api/v1/yard-tracking/shop-activity/list`

**What it does:** Shop activity of a yard for a date: the cars and counts (VHYT31E, VHYT31B; these programs write)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHYT31I (SHOP ACTIVITY) |
| React page(s) | ShopActivityPage (in features/yardtracking/YardTrackingMiscPages.tsx) |
| Called from (React) | activityList() — features/yardtracking/miscApi.ts |
| Old backend program(s) | VHYT31E, VHYT31B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | body (JSON) | text |  |
| date | body (JSON) | text |  |

**Response**

- `200`: { `yard` (text), `date` (text), `cars` (list of Car) { `car` (text), `availabilityDate` (text), `availabilityTime` (text), `status` (text), `track` (text), `position` (number), `inShopDate` (text), `inShopTime` (text), `outShopDate` (text), `outShopTime` (text), `moveReason` (text) }, `totals` (Totals) { `arrivals` (number), `departures` (number), `releases` (number), `remaining` (number), `production` (number), `productionGainLoss` (number), `availabilityGainLoss` (number), `available0400` (number), `remaining3` (number) }, `message` (text), `printable` (yes/no) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-321"></a>
### 321. `GET /api/v1/yard-tracking/shop-activity/options`

**What it does:** Shop activity: the yards (VHYT31A), the yard chosen and its name (VHYT31H), today's date (old VHYT31I opening)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT31I (SHOP ACTIVITY) |
| React page(s) | ShopActivityPage (in features/yardtracking/YardTrackingMiscPages.tsx) |
| Called from (React) | activityOptions() — features/yardtracking/miscApi.ts |
| Old backend program(s) | VHYT31A, VHYT31H |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | query | text |  |

**Response**

- `200`: { `yards` (list of Yard) { `code` (text), `name` (text) }, `yard` (text), `yardName` (text), `date` (text), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-322"></a>
### 322. `POST /api/v1/yard-tracking/shop-activity/print`

**What it does:** Print the shop activity report (old VHYT23I, VHYT23A) on a printer (its WS70A01 row)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHYT23I (Shop Activity Report) |
| React page(s) | ShopActivityPrintPage (in features/yardtracking/YardTrackingMiscPages.tsx) |
| Called from (React) | printActivity() — features/yardtracking/miscApi.ts |
| Old backend program(s) | VHYT23A, WS70A01 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | body (JSON) | text |  |
| date | body (JSON) | text |  |
| printer | body (JSON) | number |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Yard tracking: shop administration maps and car move

Shop administration maps and shop car moves.

<a id="api-323"></a>
### 323. `GET /api/v1/yard-tracking/shop-admin/{map}`

**What it does:** VHYT10I (hayward) / VHYT95I (richmond): the cars on the shop's tracks and spots  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT10I (Hayward Shop Map - Update); VHYT95I (Richmond Shop Map(Update)) |
| React page(s) | ShopAdminMapPage (in features/yardtracking/ShopAdminPages.tsx) |
| Called from (React) | fetchShopMap() — features/yardtracking/shopAdminApi.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| map | in the URL | text | yes |

**Response**

- `200`: { `map` (text), `screen` (text), `yard` (text), `report` (Report) { `whichReport` (text), `yard` (text) }, `spots` (list of Spot) { `track` (text), `position` (number), `clickable` (yes/no) }, `cars` (list of Car) { `track` (text), `position` (number), `car` (text), `consist` (text), `orientation` (text), `label` (text), `status` (text), `moveReason` (text), `homeYard` (text), `colour` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-324"></a>
### 324. `POST /api/v1/yard-tracking/shop-admin/{map}/selection`

**What it does:** The map's spot clicks ("track/position"): whether they open the car move VHYT03I, and with what  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHYT10I (Hayward Shop Map - Update); VHYT95I (Richmond Shop Map(Update)) |
| React page(s) | ShopAdminMapPage (in features/yardtracking/ShopAdminPages.tsx) |
| Called from (React) | selectSpots() — features/yardtracking/shopAdminApi.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| map | in the URL | text | yes |
| spots | body (JSON) | list of text |  |

**Response**

- `200`: { `open` (text), `message` (text), `params` (map of text → any) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-325"></a>
### 325. `POST /api/v1/yard-tracking/shop-move`

**What it does:** VHYT03I opens: the car, its current reason, the reason codes and the shop's locations  
**Kind:** Reads (sent as POST)

| | |
|---|---|
| Old screen(s) | VHYT03I (Vehicle Shop Location Change) |
| React page(s) | ShopMovePage (in features/yardtracking/ShopAdminPages.tsx) |
| Called from (React) | openMove() — features/yardtracking/shopAdminApi.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| context | body (JSON) | Context { `carNo` (text), `yrdTrkgYrd` (text), `yrdSubLoc` (text), `newYrdLoc` (text), `carNo2` (text), `posnNoFrom` (number), `posnNoTo` (number), `whichGui` (text) } |  |
| carNo | body (JSON) | text |  |

**Response**

- `200`: { `carNo` (text), `orientation` (text), `status` (text), `location` (text), `yard` (text), `currentReason` (text), `reasons` (list of Choice) { `code` (text), `text` (text) }, `selectedReason` (text), `locations` (list of Choice) { `code` (text), `text` (text) }, `selectedLocation` (text), `compressAsked` (yes/no), `insertLabel` (list of text), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-326"></a>
### 326. `POST /api/v1/yard-tracking/shop-move/update`

**What it does:** VHYT03I Update (VHYT03G reason only, VHYT03H move); VHYT42I's question when the reason did not change  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHYT03I (Vehicle Shop Location Change) |
| React page(s) | ShopMovePage (in features/yardtracking/ShopAdminPages.tsx) |
| Called from (React) | updateMove() — features/yardtracking/shopAdminApi.ts |
| Old backend program(s) | VHYT03G, VHYT03H |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| context | body (JSON) | Context { `carNo` (text), `yrdTrkgYrd` (text), `yrdSubLoc` (text), `newYrdLoc` (text), `carNo2` (text), `posnNoFrom` (number), `posnNoTo` (number), `whichGui` (text) } |  |
| carNo | body (JSON) | text |  |
| reason | body (JSON) | text |  |
| location | body (JSON) | text |  |
| compress | body (JSON) | text |  |
| reasonUnchanged | body (JSON) | yes/no |  |

**Response**

- `200`: { `message` (text), `question` (Question) { `title` (text), `text` (text), `keepButton` (text), `changeButton` (text), `reason` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Yard tracking: track

One track's cars, move reasons, fixing the order of cars on a track.

<a id="api-327"></a>
### 327. `GET /api/v1/yard-tracking/fix-order`

**What it does:** A track's cars for fixing their order (old VHYT14I; VHYT14A)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT14I (Fix Order for Cars) |
| React page(s) | FixOrderPage (in features/yardtracking/TrackPages.tsx) |
| Called from (React) | fetchFixOrder() — features/yardtracking/trackApi.ts |
| Old backend program(s) | VHYT14A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | query | text |  |
| subLocation | query | text |  |
| position | query | number |  |

**Response**

- `200`: { `cars` (list of Car) { `index` (number), `car` (text), `position` (number), `pseudoTrain` (text), `partial` (yes/no) }, `selected` (number), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-328"></a>
### 328. `POST /api/v1/yard-tracking/fix-order`

**What it does:** Insert a car before / after another (old VHYT14I Fix Order; VHYT14B, then VHYT14F, VHYT14D, VHYT14C, VHYT14E write)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHYT14I (Fix Order for Cars) |
| React page(s) | FixOrderPage (in features/yardtracking/TrackPages.tsx) |
| Called from (React) | fixOrder() — features/yardtracking/trackApi.ts |
| Old backend program(s) | VHYT14B, VHYT14F, VHYT14D, VHYT14C, VHYT14E |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | body (JSON) | text |  |
| subLocation | body (JSON) | text |  |
| position | body (JSON) | number |  |
| carIndex | body (JSON) | number |  |
| relativeIndex | body (JSON) | number |  |
| after | body (JSON) | yes/no |  |
| confirm | body (JSON) | yes/no |  |

**Response**

- `200`: { `message` (text), `question` (text), `moved` (yes/no), `track` (View) { `cars` (list of Car) { `index` (number), `car` (text), `position` (number), `pseudoTrain` (text), `partial` (yes/no) }, `selected` (number), `message` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-329"></a>
### 329. `GET /api/v1/yard-tracking/move-reasons/car`

**What it does:** The move reasons and a car's current one (old VHYT06I; VHYT06A, VHYT06B)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT06I (Change Reason Code VER - FEB-02 01) |
| React page(s) | MoveReasonPage (in features/yardtracking/TrackPages.tsx) |
| Called from (React) | fetchReason() — features/yardtracking/trackApi.ts |
| Old backend program(s) | VHYT06A, VHYT06B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | query | text |  |
| subLocation | query | text |  |
| car | query | text |  |
| position | query | number |  |

**Response**

- `200`: { `reasons` (list of Reason) { `code` (text), `description` (text) }, `car` (Car) { `car` (text), `position` (number), `orientation` (text), `status` (text), `yard` (text), `subLocation` (text), `reasonCode` (text), `reasonDescription` (text) }, `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-330"></a>
### 330. `POST /api/v1/yard-tracking/move-reasons/change`

**What it does:** Change a car's move reason (old VHYT06I Update; VHYT06C, VHYT06D and VHYT06E write)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHYT06I (Change Reason Code VER - FEB-02 01) |
| React page(s) | MoveReasonPage (in features/yardtracking/TrackPages.tsx) |
| Called from (React) | changeReason() — features/yardtracking/trackApi.ts |
| Old backend program(s) | VHYT06C, VHYT06D, VHYT06E |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | body (JSON) | text |  |
| subLocation | body (JSON) | text |  |
| car | body (JSON) | text |  |
| position | body (JSON) | number |  |
| reasonCode | body (JSON) | text |  |

**Response**

- `200`: { `message` (text), `updated` (yes/no), `car` (Car) { `car` (text), `position` (number), `orientation` (text), `status` (text), `yard` (text), `subLocation` (text), `reasonCode` (text), `reasonDescription` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-331"></a>
### 331. `GET /api/v1/yard-tracking/track`

**What it does:** A track's cars, 30 positions a page (old VHYT08I; VHYT08D, VHYT08B, VHYT08F, VHYT08H, VHYT08C, VHYT08A, VH01A02)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT08I (Yard Detail Inquiry) |
| React page(s) | TrackPage (in features/yardtracking/TrackPages.tsx) |
| Called from (React) | fetchTrack() — features/yardtracking/trackApi.ts |
| Old backend program(s) | VHYT08D, VHYT08B, VHYT08F, VHYT08H, VHYT08C, VHYT08A, VH01A02 |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | query | text |  |
| subLocation | query | text |  |
| page | query | number |  |

**Response**

- `200`: { `yard` (text), `yardDescription` (text), `subLocation` (text), `subLocationDescription` (text), `pseudoCaption` (text), `page` (number), `previous` (yes/no), `next` (yes/no), `positions` (list of Position) { `slot` (number), `position` (number), `carShown` (text), `car` (text), `pseudoTrain` (text), `status` (text), `previousStatus` (text), `homeYard` (text), `usable` (yes/no), `alert` (yes/no) }, `locations` (list of Location) { `code` (text), `description` (text) }, `userMayChange` (yes/no), `canMoveCar` (yes/no), `canMoveYard` (yes/no), `canFixOrder` (yes/no), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-332"></a>
### 332. `GET /api/v1/yard-tracking/track-report/options`

**What it does:** The report printer window's printers, yards and tracks (old VHYT02I; WS70A01, VHYT02B)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | VHYT02I (Yard Detail Report) |
| React page(s) | TrackReportPage (in features/yardtracking/TrackPages.tsx) |
| Called from (React) | fetchReportOptions() — features/yardtracking/trackApi.ts |
| Old backend program(s) | WS70A01, VHYT02B |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | query | text |  |

**Response**

- `200`: { `printers` (list of Printer) { `description` (text), `vtam` (text) }, `yards` (list of text), `yard` (text), `subLocations` (list of text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-333"></a>
### 333. `POST /api/v1/yard-tracking/track-report/print`

**What it does:** Print the yard tracking report (old VHYT02I Hard Copy; VHYT02A)  
**Kind:** Prints / submits a report

| | |
|---|---|
| Old screen(s) | VHYT02I (Yard Detail Report) |
| React page(s) | TrackReportPage (in features/yardtracking/TrackPages.tsx) |
| Called from (React) | printTrackReport() — features/yardtracking/trackApi.ts |
| Old backend program(s) | VHYT02A |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | body (JSON) | text |  |
| subLocation | body (JSON) | text |  |
| printer | body (JSON) | text |  |

**Response**

- `200`: map of text → text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-334"></a>
### 334. `POST /api/v1/yard-tracking/track/actions`

**What it does:** Positions clicked, then Change Reason / Fix Order / Move Car (VHYT08G, writes) / Move Yrd (old VHYT08I)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | VHYT08I (Yard Detail Inquiry) |
| React page(s) | TrackPage (in features/yardtracking/TrackPages.tsx) |
| Called from (React) | trackAction() — features/yardtracking/trackApi.ts |
| Old backend program(s) | VHYT08G |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| yard | body (JSON) | text |  |
| subLocation | body (JSON) | text |  |
| page | body (JSON) | number |  |
| slots | body (JSON) | list of number |  |
| action | body (JSON) | text |  |
| toLocation | body (JSON) | text |  |

**Response**

- `200`: { `message` (text), `opens` (text), `with` (map of text → any), `track` (Track) { `yard` (text), `yardDescription` (text), `subLocation` (text), `subLocationDescription` (text), `pseudoCaption` (text), `page` (number), `previous` (yes/no), `next` (yes/no), `positions` (list of Position) { `slot` (number), `position` (number), `carShown` (text), `car` (text), `pseudoTrain` (text), `status` (text), `previousStatus` (text), `homeYard` (text), `usable` (yes/no), `alert` (yes/no) }, `locations` (list of Location) { `code` (text), `description` (text) }, `userMayChange` (yes/no), `canMoveCar` (yes/no), `canMoveYard` (yes/no), `canFixOrder` (yes/no), `message` (text) } }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Yard tracking

Yard tracking.

<a id="api-335"></a>
### 335. `GET /api/v1/fleet`

**What it does:** Every yard with its tracks and the cars on them (legacy program VHSW01A, read-only)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | Home page, inventory page and every yard / shop map (cars and their places) |
| React page(s) | — (in app/shell/GlobalSearch.tsx, features/home/HomePage.tsx, features/yard-maps/YardMapPage.tsx, features/yard-tracking/InventoryPage.tsx) |
| Called from (React) | fetchFleet() — features/yard-tracking/api.ts |
| Old backend program(s) | VHSW01A |

**Inputs:** none.

**Response**

- `200`: { `yards` (map of text → Yard) { `code` (text), `name` (text), `city` (text), `pseudo` (text), `shop` (yes/no) }, `mapYards` (list of text), `fleet` (map of text → list of Track) { `id` (text), `cap` (number), `cars` (list of Car) { `car` (text), `home` (text), `stat` (text), `from` (text), `reason` (text), `consist` (text) } }, `capacityKnown` (yes/no) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Screens

Generic push buttons on screens that have not got their own API.

<a id="api-336"></a>
### 336. `GET /api/v1/screens/actions`

**What it does:** Buttons that are connected to the MARIS backend (SCREEN/control)  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | Older generic screen pages: push buttons not given their own API |
| Called from (React) | Not called by the React app today (kept for other clients / the old screen's behaviour) |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs:** none.

**Response**

- `200`: list of text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-337"></a>
### 337. `POST /api/v1/screens/{screen}/actions/{control}`

**What it does:** Press a push button on a MARIS screen. Buttons not translated yet answer 501 NOT_MIGRATED.  
**Kind:** Reads (sent as POST)

| | |
|---|---|
| Old screen(s) | Older generic screen pages: push buttons not given their own API |
| React page(s) | — (in features/screens/ScreenPage.tsx) |
| Called from (React) | runAction() — features/screens/api.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| screen | in the URL | text | yes |
| control | in the URL | text | yes |
| screen | body (JSON) | text |  |
| control | body (JSON) | text |  |
| caption | body (JSON) | text |  |
| programs | body (JSON) | list of text |  |
| fields | body (JSON) | map of text → text |  |

**Response**

- `200`: { `control` (Control) { `URC` (number), `UMSGCODE` (text), `UMSGINS` (text), `UUP` (text), `UDOWN` (text) }, `fields` (map of text → text), `rows` (map of text → list of list of text), `message` (text) }
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

## Live screens

The screen engine: runs any old screen live, for the screens without a clean page.

<a id="api-338"></a>
### 338. `POST /api/v1/ui/dialogs/{dialog}`

**What it does:** Answer the open prompt (OK, Yes, No, Cancel ...)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | Any old screen that has no clean page yet (run live by the screen engine) |
| React page(s) | — (in features/screens/LiveScreenPage.tsx) |
| Called from (React) | answerDialog() — features/screens/live.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| dialog | in the URL | number | yes |
| button | body (JSON) | text |  |

**Response**

- `200`: map of text → any
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-339"></a>
### 339. `POST /api/v1/ui/open`

**What it does:** Open a screen (fresh, as from the menu). Runs its open logic, including backend calls.  
**Kind:** Reads (sent as POST)

| | |
|---|---|
| Old screen(s) | Any old screen that has no clean page yet (run live by the screen engine) |
| React page(s) | — (in features/screens/LiveScreenPage.tsx) |
| Called from (React) | openLive() — features/screens/live.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| screen | body (JSON) | text |  |

**Response**

- `200`: map of text → any
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-340"></a>
### 340. `GET /api/v1/ui/screens`

**What it does:** The screens the engine can run  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | Any old screen that has no clean page yet (run live by the screen engine) |
| React page(s) | — (in features/screens/ScreenPage.tsx) |
| Called from (React) | liveScreens() — features/screens/live.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs:** none.

**Response**

- `200`: list of text
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-341"></a>
### 341. `GET /api/v1/ui/state`

**What it does:** The open windows and prompt  
**Kind:** Reads

| | |
|---|---|
| Old screen(s) | Any old screen that has no clean page yet (run live by the screen engine) |
| Called from (React) | Not called by the React app today (kept for other clients / the old screen's behaviour) |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs:** none.

**Response**

- `200`: map of text → any
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

<a id="api-342"></a>
### 342. `POST /api/v1/ui/windows/{window}/events`

**What it does:** What the user did on a window: field changes, then one event (clicked, select, losingFocus ...)  
**Kind:** Changes data in MARIS

| | |
|---|---|
| Old screen(s) | Any old screen that has no clean page yet (run live by the screen engine) |
| React page(s) | — (in features/screens/LiveScreenPage.tsx) |
| Called from (React) | sendEvent() — features/screens/live.ts |
| Old backend program(s) | none (answers from the middleware itself) |

**Inputs**

| Name | Sent as | Type | Always needed |
|---|---|---|---|
| window | in the URL | text | yes |
| changes | body (JSON) | list of Change { `widget` (text), `attr` (text), `value` (any) } |  |
| widget | body (JSON) | text |  |
| event | body (JSON) | text |  |
| value | body (JSON) | any |  |

**Response**

- `200`: map of text → any
- Errors: problem detail `{ status, title, detail, code, requestId }` (see *Rules every API follows*).

