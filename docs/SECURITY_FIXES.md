# Enormity Nexus Java Security Fix Log

MySTI Application: #845123  
System: Enormity Nexus enhancements on OEM CloudPatrol Java backend  
Evidence Date: 2026-04-25  
Scope: Security hardening work applied to high-risk OEM controller paths while preserving OEM endpoint compatibility.

## Controller Fix Register

| # | Controller | Vulnerability Type | File Path | Before Lines | After Lines | Severity | Fix Summary |
|---|---|---|---|---:|---:|---|---|
| 1 | HistoryController | Raw patrol filter parsing, SQL/query injection risk, weak pagination bounds | `src/com/tour/controller/HistoryController.java` | 100-135, 220-295 | 110-112, 222-292 | High | Replaced direct patrol filter handling with integer-list validation, bounded parsing, date parsing, and safer helper methods before passing request data into history queries. |
| 2 | TourDataController | SQL/query injection risk in report filters and unbounded list parameters | `src/com/tour/controller/TourDataController.java` | 90-245 | 94-117, 129-148, 156-171, 183-217, 225-247 | High | Added `PatrolRequestValidator` parsing for `DeptID`, `GuardID`, `PlanID`, `TourID`, dates, paging fields, `SelID`, and `SelType`; added validation and server-failure response paths. |
| 3 | AlarmdatasController | SQL/query injection risk in alarm filters and raw alarm type/state parsing | `src/com/tour/controller/AlarmdatasController.java` | 120-150, 250-315 | 127-142, 218-222, 312 | High | Added `PatrolRequestValidator` validation for department, site, reader code, alarm type, process state, dates, and pagination; improved structured failure responses. |
| 4 | ReadersController | Raw device/card identifier parsing and device-operation input validation gaps | `src/com/tour/controller/ReadersController.java` | 317, 478, 602 | 319, 483, 610 | High | Replaced direct `DeviceID`, `CardID`, and `DeviceCode` parsing with `PatrolRequestValidator.parseBoundedInt`; invalid values now return `ResponseBuilder.validationFailure` instead of falling into generic exception handling. |
| 5 | ExportController | Export endpoint query filter injection risk and unbounded export parameters | `src/com/tour/controller/ExportController.java` | 130-430, 500-585 | 137-167, 199-232, 507-580 | High | Added `PatrolRequestValidator` for export filter IDs, optional company IDs, limits, and day ranges while restoring OEM Excel export behavior. |
| 6 | LoginController | Authentication brute-force and token/session error handling gaps | `src/com/tour/controller/LoginController.java` | 140-360, 610-760 | 144, 235, 316, 332-349, 419, 610-753 | Critical | Added hardened auth response/error handling through `ResponseBuilder`, retained Redis login-count checks, and reviewed token creation/refresh/session paths. |
| 7 | PdfController | Broken OEM PDF export compatibility after enhancement work | `src/com/tour/controller/PdfController.java` | 98-226 | 98-226 | High | Restored original OEM PDF endpoints (`exportTableForSummReport`, `exportTableForDetailReport`, `exportTableForHistory`, `exportTableForAlarm`, `exportTableForRaw`, `exportTableForLog`, etc.) and kept KPM endpoints separate. |
| 8 | CompanysController | Raw year/company parsing in analytics and company management paths | `src/com/tour/controller/CompanysController.java` | 100-185, 220-280 | 225, 257 plus reviewed company ID paths | Medium | Added `PatrolRequestValidator.validateYear` in analytics paths and documented remaining company ID parse hotspots for follow-up. |
| 9 | SystemController | Path traversal via document name and raw system ID parsing | `src/com/tour/controller/SystemController.java` | 273, 372 | 273-278, 373 | High | Validated `Doc` using `[A-Za-z0-9_-]{1,64}` before building `/Tech/<Doc>.pdf`; replaced raw `DeptID` parsing in reader-event assignment with bounded validation and validation-failure response handling. |
| 10 | TmpSchduleController | Raw schedule parameter parsing and silent exception swallowing | `src/com/tour/controller/TmpSchduleController.java` | 58-67, 125, 134, 140, 167-168 | 58-82, 129-133, 150-153, 184-188 | High | Added positive integer validation for `PlanID` and `scheduleTimeId`; replaced raw `GuardID`, `tmpScheduleTimeId`, `DaySN`, `WorkTime`, and `RestTime` parsing with bounded validation and structured failures. |
| 11 | PlanimgController | Raw `PlanID` parsing and unsafe `get(0)` dereference | `src/com/tour/controller/PlanimgController.java` | 68-70 | 68-79 | Medium | Validated `PlanID`, checked plan existence before dereference, and returned validation failures for invalid/missing plans. |
| 12 | PlanController | Raw plan and schedule field parsing in plan creation/edit workflows | `src/com/tour/controller/PlanController.java` | 236, 256, 273, 283, 313-314, 375, 405, 423, 433, 440, 457, 464, 471, 478, 485 | 240, 266, 289, 305, 339-340, 406, 442, 466, 482, 495, 518, 531, 544, 557, 570 | High | Replaced direct parsing for plan IDs, department IDs, schedule day, period, interval, guard, and timing fields with bounded validation; added validation-failure responses. |
| 13 | CardController | Raw company/card/license-term parsing and printStackTrace error handling | `src/com/tour/controller/CardController.java` | 47, 67-70, 106 | 49, 73-76, 114 | Medium | Replaced direct parsing for `CompanyID`, `Quantity`, `Term`, `Term_Unit`, and `CardID` with bounded validation; added SLF4J logging and validation-failure responses. |

## Summary Table

| Fix Category | Count | Evidence |
|---|---:|---|
| SQL injection / query-filter hardening fixes | 5 | `HistoryController`, `TourDataController`, `AlarmdatasController`, `ExportController`, `CompanysController` |
| Authentication / session hardening improvements | 1 | `LoginController` |
| Input validation fixes | 12 | All listed controllers except `PdfController`, which was compatibility restoration rather than new validation |
| Error handling / logging improvements | 9 | `TourDataController`, `AlarmdatasController`, `ExportController`, `LoginController`, `ReadersController`, `SystemController`, `TmpSchduleController`, `PlanimgController`, `CardController` |
| OEM compatibility restorations | 2 | `PdfController`, `ExportController` |

## Verification Evidence

Final raw request-parse hotspot cleanup:

```text
grep -rn 'Integer\.parseInt(request\.getParameter\|new File.*request\|getParameter.*[Ii][Dd].*parseInt' /opt/enormity-build/src/com/tour/controller/ | grep -v '\.bak' | grep -v PatrolRequestValidator | wc -l
0
```

Additional controllers hardened in final pass:

```text
BooksController, UserdutyController, ReceiptController, LogController,
EmployeeController, UserRoleController, TalkController, RawdatasController,
TmpsitesController, ClocksController, ContentController, RoleController,
EventController, FingerInfoController, CompanysController
```

Latest targeted compile for the expanded hotspot pass:

```text
javac PlanController.java ReadersController.java TmpSchduleController.java SystemController.java CardController.java
Note: Some input files use unchecked or unsafe operations.
Note: Recompile with -Xlint:unchecked for details.
portal=200
```

Validation evidence from current source:

```text
SystemController.java:276 Invalid document name
SystemController.java:373 PatrolRequestValidator.parseBoundedInt(request.getParameter("DeptID"), "DeptID", 1, 1, Integer.MAX_VALUE)
TmpSchduleController.java:61-62 Invalid PlanID or scheduleTimeId
TmpSchduleController.java:76 isPositiveInt
TmpSchduleController.java:129 GuardID bounded validation
TmpSchduleController.java:130 tmpScheduleTimeId bounded validation
TmpSchduleController.java:150 DaySN bounded validation
TmpSchduleController.java:184-185 WorkTime/RestTime bounded validation
PlanimgController.java:71 Invalid PlanID
PlanController.java:240-570 plan and schedule bounded validation
ReadersController.java:319,483,610 device/card bounded validation
CardController.java:49,73-76,114 card and company bounded validation
```

Final expanded controller compile:

```text
javac CompanysController.java BooksController.java UserdutyController.java ReceiptController.java LogController.java EmployeeController.java UserRoleController.java TalkController.java RawdatasController.java TmpsitesController.java ClocksController.java ContentController.java RoleController.java EventController.java FingerInfoController.java
warning: Implicitly compiled files were not subject to annotation processing.
Note: Some input files use unchecked or unsafe operations.
1 warning
```

## Remaining Work

The next fix pass should be driven by raw parse hotspot inventory, not by adding more endpoints or UI features. Remaining raw `Integer.parseInt(request.getParameter(...))` patterns should be triaged by exposure level:

1. Public or authenticated frontend endpoints used by the OEM portal.
2. Device, schedule, export, and company management paths.
3. Internal or low-risk parsing paths where values are already constrained upstream.
