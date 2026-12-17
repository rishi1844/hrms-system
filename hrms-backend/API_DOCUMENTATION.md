# HRMS API

Follow the [local setup guide](README.md) to start MySQL with demo data and get a JWT. In the `local` profile, open `/swagger-ui.html` for interactive requests or import `/v3/api-docs` into Postman. The module walkthroughs below describe the business rules and include request examples.

## Dummy payroll API

The backend calculates monthly payroll from INR amounts entered by HR or Admin. Gross earnings equal base salary plus additional earnings. Net payable equals gross earnings minus deductions. Bonus, reimbursement, loss-of-pay, and tax amounts can be supplied as part of the earnings or deductions totals for a demo. The backend applies no attendance, salary-policy, or statutory formulas. Simulating payment updates the local payroll record. It uses no gateway, credentials, or bank details and transfers no money.

All endpoints require `Authorization: Bearer <token>`. HR and Admin can manage payroll. Any approved, enabled account with an employee profile can view its own finalized records.

| Method | Path | Behavior |
| --- | --- | --- |
| `POST` | `/hr/payroll/preview` | Return the calculated amounts without saving a record. |
| `POST` | `/hr/payroll` | Create a monthly record in `CALCULATED` status. Returns `201 Created` with a `Location` header. |
| `GET` | `/hr/payroll?year=2026&month=12` | List all records for the specified month, including those in progress. |
| `GET` | `/hr/payroll/{id}` | Get a payroll record by ID. |
| `PUT` | `/hr/payroll/{id}/amounts` | Replace the amount fields and reset an open record to `CALCULATED`. |
| `POST` | `/hr/payroll/{id}/review` | Advance from `CALCULATED` to `REVIEWED`. |
| `POST` | `/hr/payroll/{id}/approve` | Advance from `REVIEWED` to `APPROVED`. |
| `POST` | `/hr/payroll/{id}/finalize` | Advance from `APPROVED` to `FINALIZED` and lock the amounts. |
| `POST` | `/hr/payroll/{id}/simulate-payment` | Keep the record `FINALIZED` and set `paymentStatus` to `SIMULATED_PAID`. A repeat returns the original reference and timestamp. |
| `GET` | `/payroll/my` | List the authenticated employee's finalized records, newest first. |

Both list endpoints accept zero-based `page` and a `size` from 1 to 100. They default to `page=0&size=20` and return a `content` array and `page` metadata.

Use this request body for preview and creation. Replace `42` with the ID of an approved employee whose employment overlaps the requested month. Payroll can be processed for active employees and for eligible historical months after a completed exit. For amount updates, send only the object inside `amounts` as the body. Base salary is required. Additional earnings and deductions default to zero. Each input amount accepts up to 12 integer digits and two decimal places and must be non-negative. Deductions must be less than or equal to gross earnings.

```json
{
  "employeeId": 42,
  "year": 2026,
  "month": 12,
  "amounts": {
    "baseSalary": 50000.00,
    "additionalEarnings": 2500.00,
    "deductions": 1500.00
  }
}
```

For record `17`, send `POST` requests with empty bodies to `/hr/payroll/17/review`, `/hr/payroll/17/approve`, `/hr/payroll/17/finalize`, then `/hr/payroll/17/simulate-payment`. The simulation returns a response like the following. Preview returns the `amounts` object by itself.

```json
{
  "id": 17,
  "employeeId": 42,
  "year": 2026,
  "month": 12,
  "amounts": {
    "currency": "INR",
    "baseSalary": 50000.00,
    "additionalEarnings": 2500.00,
    "deductions": 1500.00,
    "grossEarnings": 52500.00,
    "netPayable": 51000.00
  },
  "status": "FINALIZED",
  "paymentStatus": "SIMULATED_PAID",
  "paymentReference": "SIM-PAYROLL-17",
  "finalizedAt": "2026-12-14T14:20:00",
  "simulatedAt": "2026-12-14T14:21:00"
}
```

Timestamps use Asia/Kolkata. Until simulation, `paymentStatus` is `UNPAID` and the reference and simulation timestamp are null. The backend records who approved, finalized, and simulated payment using the authenticated operator's user ID.

Validation errors return `400`. An unauthenticated call returns `401`, and an authenticated account outside HR/Admin receives `403` on HR routes. A missing record or employee profile returns `404`. Duplicate employee-month records, skipped workflow steps, edits after finalization, and conflicting concurrent updates return `409`. If concurrent payment simulations conflict, retrying returns the recorded simulation.

## Database and tests

Apply [the additive MySQL migration](database/migrations/001_create_payroll_records.sql) to an existing HRMS schema before deployment when schema changes are managed manually. For a fresh local database, follow the [setup guide](README.md) to create the tables. The migration creates `payroll_records`, references the existing `employee` table, and enforces one record per employee per month. Approval, finalization, and simulation metadata live on that record. The finalized calculation remains available even if employee or attendance data changes later.

Run `mvn test` for the smoke test and payroll integration tests. Tests use an in-memory database and a test-only JWT key.

# Module 1 · Employee Profile and Self-Service

Use a JWT from `POST /auth/login` as a Bearer token. Self-service routes resolve the employee from the JWT and work for signed-in users who have an employee profile. For admin operations use an HR or Admin token. The directory requires a signed-in account and returns work-profile information.

## Employee APIs

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/employees/me/profile` | Get the full profile, reporting manager and current shift. |
| PUT | `/employees/me/profile/personal` | Replace editable personal details. |
| PUT / GET | `/employees/me/profile/photo` | Upload or read the current photo. Upload part is `file`. |
| POST / GET | `/employees/me/profile/change-requests` | Submit a legal name or date-of-birth change and see request history. |
| POST / GET | `/employees/me/emergency-contacts` | Create or list contacts. |
| PUT / DELETE | `/employees/me/emergency-contacts/{id}` | Edit or delete your contact. |
| PUT | `/employees/me/emergency-contacts/{id}/primary` | Make this contact primary. Send an empty body. |
| PUT / GET | `/employees/me/bank-details` | Save demo details or read back a masked account number. |
| POST / GET | `/employees/me/documents` | Upload or list documents. Upload parts are `type` and `file`. |
| GET / DELETE | `/employees/me/documents/{id}` | Read metadata or remove a pending or rejected document. |
| GET | `/employees/me/documents/{id}/download` | Download an owned document as an attachment. |
| GET | `/employees/directory` | Search names or employee codes and apply work filters. |

`GET /employees/me/profile` includes `employeeId`, `employeeCode`, `name`, `officialEmail`, `personalEmail`, `phoneNumber`, `dateOfBirth`, `gender`, `photoUrl`, both addresses, `department`, `designation`, `reportingManager`, `joiningDate`, `employmentStatus`, `resignationDate`, `lastWorkingDate` and `assignedShift`. Optional fields are null when missing. The existing user email provides the official email. The existing employee address provides the current address. The profile's employment status follows the lifecycle rules in Module 5. The directory continues to group accounts as active or inactive. The current shift is resolved for today's date in Asia/Kolkata using the existing shift assignments. Fetch `photoUrl` with the Bearer token and display the response bytes in React.

Directory example:

```http
GET /employees/directory?search=EMP-01&departmentId=2&designation=Developer&status=ACTIVE&page=0&size=10
```

`search` matches part of the employee name or code. `designation` is an exact, case-insensitive filter. Omit any filter to include all values for that filter. Directory rows contain ID, name, code, department, designation and employment status. Paginated endpoints return `content` and `page`, default to page 0 with 20 entries, and cap page size at 100.

## HR and Admin APIs

| Method | Path | Purpose |
| --- | --- | --- |
| GET / PUT | `/hr/employee-profiles/{employeeId}` | View or replace personal profile information directly, including name and birth date. |
| GET / PUT | `/hr/employee-profiles/{employeeId}/photo` | Read or replace the employee's photo. |
| GET | `/hr/employee-profiles/{employeeId}/emergency-contacts` | View the employee's contacts. |
| GET / PUT | `/hr/employee-profiles/{employeeId}/bank-details` | View masked details or replace demo bank information. |
| GET | `/hr/employee-profiles/change-requests?status=PENDING` | View profile change requests by status. |
| POST | `/hr/employee-profiles/change-requests/{id}/decision` | Approve or reject a profile change request. |
| GET | `/hr/employee-profiles/documents?status=PENDING` | View the document review queue by status. |
| GET | `/hr/employee-profiles/{employeeId}/documents` | List the documents for a specific employee. |
| GET / DELETE | `/hr/employee-profiles/{employeeId}/documents/{id}` | Read metadata or remove a pending or rejected document. |
| GET | `/hr/employee-profiles/{employeeId}/documents/{id}/download` | Download a private document. |
| POST | `/hr/employee-profiles/{employeeId}/documents/{id}/decision` | Verify or reject a pending document. |

Employment fields such as department, designation, manager and employment status are handled by the existing HR employee APIs. Profile update bodies allow only the DTO fields shown below.

## Request examples and Postman walkthrough

Set `baseUrl` to your running backend URL. Sign in with the employee and HR accounts separately and set **Authorization → Bearer Token** on each request. Use **Body → raw → JSON** for these requests.

1. Call `GET {{baseUrl}}/employees/me/profile` as the employee. Update permitted details with `PUT /employees/me/profile/personal`:

   ```json
   {
     "phoneNumber": "9876543210",
     "personalEmail": "alex.personal@example.test",
     "gender": "Woman",
     "currentAddress": "24 Demo Road, Pune",
     "permanentAddress": "12 Sample Lane, Nashik"
   }
   ```

   Phone number and current address are required. Supply optional personal fields on the PUT when keeping their current value. To replace the profile directly as HR, use `PUT /hr/employee-profiles/{employeeId}` with `name`, `dateOfBirth`, and the object above under `personal`.

2. Submit `{"field":"DATE_OF_BIRTH","newValue":"1998-04-02"}` to `POST /employees/me/profile/change-requests`. An alternative is `{"field":"NAME","newValue":"Alex Rao"}`. Copy the returned ID. As HR, send `{"status":"APPROVED"}` to the decision route and reload the employee profile. For rejection send `{"status":"REJECTED","reason":"Please confirm the correct value"}`. One request can be pending per field. If HR has since changed that field, reject the stale request and submit a new one if needed.

3. Add a contact with `POST /employees/me/emergency-contacts` using `{"name":"Sam Rao","relationship":"Sibling","phoneNumber":"+919123456789"}`. The first contact becomes primary. Use the primary endpoint to select another contact. When a primary contact is deleted, the oldest remaining contact becomes primary.

4. Send sample bank details to `PUT /employees/me/bank-details`:

   ```json
   {
     "accountHolderName": "Alex Rao",
     "bankName": "Demo Bank",
     "accountNumber": "123456789012",
     "ifscCode": "DEMO0000001"
   }
   ```

   The response contains `"maskedAccountNumber":"****9012"`. Only the last four digits are stored. Keep using dummy account numbers for local demos.

5. For a document, use **Body → form-data**, set `type` to a **Text** value such as `RESUME`, and attach a sample PDF under `file` as **File**. Other types are `IDENTITY_PROOF`, `EDUCATIONAL_CERTIFICATE`, `EXPERIENCE_LETTER` and `OTHER`. For a photo, use the same file field on the photo PUT and omit `type`. Documents accept PDF, PNG or JPEG up to 5 MB. Photos accept PNG or JPEG up to 2 MB. The server checks the PDF signature or decodes the image and checks its dimensions. Upload responses contain metadata and a document ID. To test file access, download with the owner token, then repeat with a different employee token and expect `404`.

6. As HR, verify a pending document using `{"status":"VERIFIED"}` or reject it using `{"status":"REJECTED","reason":"Please upload a clearer copy"}`. The employee can see the outcome and reason in document metadata. Verified documents are retained. For a rejected document, the employee can upload a new copy.

Invalid input returns `400`. The multipart server limit can return `413`. Authentication failures return `401` or `403`; a missing or unowned private record returns `404`. An invalid state transition or a duplicate pending request returns `409`. Creation returns `201` and deletion returns `204`.

## Relationships, storage and verification

- The profile and bank details are optional one-to-one records sharing the employee's ID with `@MapsId`. Users whose profiles predate this module can open them immediately. Contacts, change requests and documents each use a many-to-one employee foreign key.
- A request goes through the JWT filter, a controller and a service, then through a repository to the database. Controllers use `@Valid` and request DTOs to allow only designated fields. Services apply ownership and business rules. The existing Spring Security rule restricts `/hr/**` to HR or Admin.
- `@Transactional` groups profile approvals and contact changes. A write lock on the employee row serializes changes that need a single primary contact or a single pending request for a field. File deletion runs after the database commit, and new uploads are removed if their transaction rolls back.
- Uploaded files are private and use UUID storage names. The default folder is `<user.home>/.hrms/private-files`. Set `HRMS_PROFILE_STORAGE_DIR` to a private writable directory when running locally. Files are served by authorized endpoints and document downloads use attachment headers.
- The [Module 1 migration](database/migrations/002_create_employee_self_service.sql) adds five tables to the existing schema. Module 1 used H2 and a temporary file directory for its integration tests. Module 10 also applies the script as part of the MySQL migration check.

## Module 1 source files

| Layer | Files added or updated |
| --- | --- |
| Controllers | Added `EmployeeProfileController`, `HREmployeeProfileController` and `EmployeeFileResponses`. |
| DTOs | Added `EmployeeProfileDto`, `EmployeeDocumentDto` and `EmployeeDirectoryRes`. |
| Services | Added `EmployeeProfileService`, `EmergencyContactService`, `EmployeeDocumentService` and `EmployeeFileStorage`. Updated `EmployeeService` to use the same employee row lock for HR edits. |
| Entities | Added `EmployeeProfile`, `EmergencyContact`, `EmployeeBankDetails`, `ProfileChangeRequest` and `EmployeeDocument`. Updated `User` to write only modified fields during profile and account updates. |
| Repositories | Added one repository for each new entity. Updated `EmployeeRepo` with the directory projection and the self-service identity lookup. |
| Infrastructure and tests | Updated `GlobalExceptionHandler` and `application.properties`. Added the SQL migration and `EmployeeProfileIntegrationTests`. |

## Interview practice

- How does a JWT establish employee identity, and why should a private endpoint still check record ownership?
- Why use `@MapsId` for bank details and a many-to-one association for emergency contacts?
- How does locking the parent employee prevent two requests from creating two primary contacts?
- How would you preserve consistency when a database transaction succeeds but filesystem cleanup fails?

# Module 2 · Employee Dashboard

Send `GET /employees/me/dashboard` with `Authorization: Bearer <token>`. The dashboard uses the employee linked to the signed-in account. There are no request parameters. The API returns `401` for an unauthenticated request and `404` if the account has no employee profile.

| Field | What it contains |
| --- | --- |
| `date` | The current date in Asia/Kolkata, used for the entire request. |
| `employee` | Name, code, protected photo URL, department, designation and reporting manager. |
| `assignedShift` | The shift effective on the dashboard date, or null when unassigned. |
| `todayAttendance` | The stored status, day type, check-in and check-out. With no attendance row, the status is `NOT_MARKED` and the other fields are null. |
| `monthlyAttendance` | The current month's attendance counts, working minutes and decimal working hours rounded to two places. Present, late and half-day are separate counts, as in the monthly attendance API. |
| `leave` | Current-year balances by leave type, the total number of pending applications, and separate previews of up to five recent requests overall and five recent pending requests. |
| `upcomingHolidays` | The next five recorded holidays from today onward, in date order. |
| `upcomingWeeklyOffs` | Off dates within 30 calendar days, including today, based on each date's yearly work policy. Dates without a work policy contribute no entries. |
| `attendanceRegularizations` | Total pending attendance corrections and up to five of the most recent pending requests. |
| `latestFinalizedPayroll` | The newest finalized payroll by payroll month, with gross, net, currency and payment status. It is null until a payroll record is finalized. |
| `recentNotifications` | The five newest inbox items, including both read and unread items. |

The dashboard serves existing records. For a new employee, counts are zero and lists are empty where there is no data.

## Postman

Sign in with `POST {{baseUrl}}/auth/login`, set **Authorization → Bearer Token**, and send `GET {{baseUrl}}/employees/me/dashboard` with an empty body. In a demo account, a check-in, new leave request, or finalized dummy payroll will appear in the relevant section when you call the dashboard again. A protected photo URL can be fetched using the same token.

Example response excerpt:

```json
{
  "date": "2026-12-14",
  "todayAttendance": {
    "status": "IN_PROGRESS",
    "dayType": "WORKING_DAY",
    "checkIn": "2026-12-14T09:00:00",
    "checkOut": null
  },
  "monthlyAttendance": {
    "year": 2026,
    "month": 12,
    "totalAttendanceRecords": 9,
    "presentDays": 5,
    "absentDays": 1,
    "lateDays": 1,
    "halfDays": 1,
    "leaveDays": 0,
    "totalWorkingMinutes": 2985,
    "totalWorkingHours": 49.75
  },
  "upcomingWeeklyOffs": ["2026-12-20", "2026-12-27", "2027-01-03"],
  "latestFinalizedPayroll": null,
  "recentNotifications": []
}
```

## Implementation and interview practice

- `EmployeeDashboardController` reads the JWT principal and chooses the business date. `EmployeeDashboardService` composes the response from the existing profile, attendance, leave, holiday, regularization and payroll services. `EmployeeDashboardRes` exposes the subset React needs.
- `@Transactional(readOnly = true)` scopes the dashboard reads to one transaction. Attendance summary fetches related leave data with an entity graph, and the work-policy query fetches its configured days for the whole calendar window. Preview queries are bounded, and pending totals count matching database rows even if the preview is shorter.
- The dashboard uses existing employee foreign keys and the employee-and-date attendance constraint. It introduces no database tables or migrations.
- Tests cover authenticated ownership, an empty dashboard, attendance calculations, bounded previews, finalized payroll selection and yearly work-policy boundaries.

The module adds `EmployeeDashboardController`, `EmployeeDashboardService`, `EmployeeDashboardRes` and `EmployeeDashboardIntegrationTests`. Supporting changes in the profile, holiday, leave and regularization services expose existing reads to the dashboard. Repository changes cover bounded leave reads and fetching attendance and work-policy data in batches. Payroll history is read through the existing `PayrollService`.

Practice explaining why a missing attendance row cannot be counted as an absence, how a January weekly-off can use a different policy from December, and how you would keep the dashboard fast as request history grows.

# Module 3 · HR and Admin Dashboard

Use `GET /hr/dashboard` with an HR or Admin Bearer token. The request has no parameters. The dashboard uses the current date and time in Asia/Kolkata. Unauthenticated requests return `401`; other signed-in roles receive `403`.

| Response field | Contents |
| --- | --- |
| `employees` | Total employees, active and inactive employees, total departments, employee counts by department, recent joiners, and this month's joining count. Department counts include departments with zero employees. The recent list contains up to five employees who joined in the last 30 calendar days. This month's count includes scheduled joining dates through month-end. |
| `todayAttendance` | Calendar day type, work-policy availability, eligible employees, present, absent, late, on leave, open check-ins, recorded missing check-outs, and attendance not yet marked. |
| `pendingActions` | Pending user approvals, leave applications, attendance corrections, profile changes and document verifications. |
| `charts` | Attendance counts by stored status for the last seven calendar days and the current month to date, all-time leave status distribution, and six monthly joining totals through the current month. The department distribution in `employees` can feed a department chart. |
| `upcomingHolidays` | The first five holidays from today onward, ordered by date. |
| `recentEmployeeActivities` | Up to eight recorded employee profile creations, check-ins and check-outs, newest first. |
| `currentMonthPayroll` | Current-month dummy payroll records by workflow status, simulated payment count, finalized unpaid count, and finalized gross/net totals in INR. |

## Attendance and payroll rules

- Employee totals use the existing enabled flag. Today's attendance population uses enabled employees who have reached their joining date. Historical charts count saved attendance records, including records for employees who later became inactive. Each chart bucket includes all attendance statuses with zero counts where appropriate.
- The live present count includes `PRESENT`, `LATE`, `HALF_DAY`, `IN_PROGRESS` and `MISSING_CHECK_OUT`. Late arrivals and open check-ins can overlap with other metrics. Late counts come from saved late status or flags. Open check-ins require an `IN_PROGRESS` row with a check-in and no check-out.
- Absences and missing check-outs come from their stored statuses. On working days, `notMarked` counts eligible employees who have neither a saved attendance row nor chargeable approved leave. On holidays and weekly offs it is zero. Where a work policy is missing, `workPolicyConfigured` is false and the dashboard uses saved leave attendance only. Optional holidays stay visible in the calendar and follow the normal working-day rules.
- On-leave totals combine stored `ON_LEAVE` attendance and approved, chargeable leave for eligible employees whose daily attendance has yet to be recorded. The dashboard uses the same holiday and weekly-off exclusions as the attendance resolver.
- Monthly payroll amounts come from finalized records for that payroll period. Draft, reviewed and approved records contribute to workflow counts. A simulated payment contributes to `simulatedPaid` instead of `finalizedUnpaid`.

## Postman

Sign in as HR or Admin with `POST {{baseUrl}}/auth/login`. Copy the JWT into **Authorization → Bearer Token** and send `GET {{baseUrl}}/hr/dashboard`. To verify role enforcement, repeat with an employee or manager token and expect `403`.

Example response excerpt:

```json
{
  "date": "2026-12-14",
  "todayAttendance": {
    "dayType": "WORKING_DAY",
    "workPolicyConfigured": true,
    "eligibleEmployees": 12,
    "present": 7,
    "absent": 0,
    "late": 2,
    "onLeave": 1,
    "currentlyCheckedIn": 3,
    "missingCheckOut": 0,
    "notMarked": 4
  },
  "pendingActions": {
    "userApprovals": 1,
    "leaveApplications": 2,
    "attendanceRegularizations": 1,
    "profileChanges": 0,
    "documentVerifications": 1
  }
}
```

## Source files and interview practice

- `HRDashboardController` takes the current business date and time from the server. The existing `/hr/**` security rule enforces the role before the controller runs.
- `HRDashboardService` builds the sections in `HRDashboardRes`. The service uses a read-only repeatable-read transaction so related counts can share the same database snapshot.
- The employee, department, attendance, leave, payroll and approval repositories return grouped counts or bounded projections. Spring Data maps query aliases to projection getters, so the dashboard can aggregate without loading all employee, payroll and attendance entities. Employee attendance references use the existing employee foreign key and employee-date uniqueness constraint.
- The attendance resolver shares its existing calendar rules with the dashboard. The module reads existing tables and requires no database migration. `mvn test` passed all 20 tests, including three HR dashboard integration tests. These tests use a separate H2 database from the employee dashboard and payroll fixtures.

Practice explaining how a left join preserves empty departments, why an unmarked employee should not be counted as absent, how approved leave is counted once when attendance already exists, and why monthly payroll totals use finalized snapshots.

# Module 4 · Manager Dashboard and Team Management

Use a Bearer token for an active, approved `MANAGER` account with an employee profile. The server resolves the manager from the signed-in account and uses the reporting relationships currently saved on employee records. A manager sees direct reports. Managers further up the hierarchy do not inherit those records through these endpoints.

| Method and path | Filters and response |
| --- | --- |
| `GET /manager/dashboard` | Team size, active and inactive members, five reporting employees, today's attendance totals, up to five employees on leave today, and up to five upcoming leaves. |
| `GET /manager/team` | Paginated direct reports with employee code, name, department, designation and employment status. |
| `GET /manager/team/attendance` | Stored team attendance with status, check-in/out and working minutes. Supports `employeeId`, `status`, `from` and `to`. Defaults to today. |
| `GET /manager/team/leaves` | Team leave requests with dates and approval status. Supports `employeeId`, `status`, `from` and `to`. Defaults to the last 30 calendar days, including today. |
| `GET /manager/team/leaves/today` | Paginated employees on leave today, using the same rules as the dashboard count. |
| `GET /manager/team/leaves/upcoming` | Approved leaves starting in the next 30 calendar days, from tomorrow. Supports optional `employeeId`. |

Team lists default to `page=0&size=20` and accept sizes from 1 to 100. List responses contain `content` and `page`. Use `YYYY-MM-DD` for inclusive date ranges of up to 366 days. With `from` alone, the end date defaults to today. With `to` alone, the default window ends on that date. Leave history includes requests whose dates overlap the selected window, and accepts future dates for scheduling. Attendance history accepts dates through today.

The dashboard uses Asia/Kolkata. The team roster includes current direct reports who are inactive. Today's attendance counts enabled direct reports who have reached their joining date, using the same status definitions as the HR dashboard. Explicitly saved `ON_LEAVE` attendance and unmarked employees on chargeable approved leave each contribute to the on-leave count. Upcoming leaves include enabled team members who will have reached their joining date by the leave start. Reassignment changes which manager can access a team member's records.

Managers see work-profile and scheduling information. Leave history exposes the request status and date range. HR/Admin continue to approve and reject leave through the existing `/hr/leaves` endpoints.

Requests return `401` without authentication, `403` for a role outside `MANAGER`, and `404` for a manager account without an employee profile or for an unknown or out-of-team `employeeId`. Invalid date ranges, status filters and page sizes return `400`. A manager with no direct reports gets zero counts and empty lists.

## Postman

Use a demo `MANAGER` account that already has an employee profile, with at least one reporting employee assigned by HR. Sign in using `POST {{baseUrl}}/auth/login`, copy the JWT into **Authorization → Bearer Token**, then try:

```http
GET {{baseUrl}}/manager/dashboard
GET {{baseUrl}}/manager/team?size=5
GET {{baseUrl}}/manager/team/attendance?from=2026-12-01&to=2026-12-14&status=PRESENT
GET {{baseUrl}}/manager/team/leaves?status=APPROVED
GET {{baseUrl}}/manager/team/leaves/upcoming
```

Use dates that match the demo records. To test team scope, send `GET /manager/team/attendance?employeeId=<other-team-employee-id>` with the manager token and verify the response is `404`.

Example dashboard excerpt:

```json
{
  "date": "2026-12-14",
  "team": {
    "totalMembers": 5,
    "activeMembers": 4,
    "inactiveMembers": 1
  },
  "todayAttendance": {
    "dayType": "WORKING_DAY",
    "workPolicyConfigured": true,
    "eligibleEmployees": 4,
    "present": 2,
    "absent": 0,
    "late": 1,
    "onLeave": 1,
    "currentlyCheckedIn": 1,
    "missingCheckOut": 0,
    "notMarked": 1
  }
}
```

## Source files and interview practice

- `ManagerDashboardController` takes the identity from the authenticated principal. `SecurityConfig` restricts `/manager/**` to the manager role.
- `ManagerDashboardService` resolves the manager's employee ID and returns `ManagerDashboardRes` or paginated team data. The queries in `EmployeeRepo`, `AttendenceRepo` and `LeaveRepo` constrain the database rows using the existing `employee.manager_id` relationship. Projection types select the work fields used by each read.
- `AttendanceOverviewService` applies the same attendance and holiday rules to the HR and Manager dashboards. `AttendanceOverviewRes` keeps the existing HR response fields and is reused by the Manager response. The dashboard and history reads use a read-only repeatable-read transaction. The module requires no new tables or migrations.
- `mvn test` passed all 24 tests on H2. Four manager integration tests cover roles, reporting scope, pagination and history filters, approved leave, calendar exclusions and reassignment. The HR dashboard tests also verify the shared attendance calculation.

Practice explaining why a manager role check alone cannot secure team records, how pagination stays scoped to the manager, and what the application should return when an employee transfers to another team.

# Module 5 · Employee Lifecycle Management

The lifecycle endpoints are under `/hr/employee` and require an HR or Admin Bearer token. Existing onboarding, employee edit, activation and deactivation endpoints also record employment history.

| Method and path | Behavior |
| --- | --- |
| `POST /hr/employee` | Onboard an approved, enabled user and record the initial employment details. A future joining date produces `ONBOARDING`. |
| `GET /hr/employee/{id}` | Return employment status, joining date, resignation date, last working date, exit timestamp and account state. |
| `PUT /hr/employee/{id}` | Update the employee using the existing request body. Changes to the code, department, designation, reporting manager or joining date create a history entry. |
| `PATCH /hr/employee/{id}/deactivate` | Disable the employee's account and log the change. |
| `PATCH /hr/employee/{id}/reactivate` | Re-enable an approved account in an active department before its employment ends. |
| `PUT /hr/employee/{id}/resignation` | Record or revise a resignation and last working date. Repeating the same dates returns the current record. |
| `DELETE /hr/employee/{id}/resignation` | Withdraw the current resignation before exit. Earlier history entries are retained. |
| `POST /hr/employee/{id}/exit` | Complete exit after the recorded last working day, disable login and record the exit. Repeating the request returns the existing exit. |
| `GET /hr/employee/{id}/employment-history?page=0&size=20` | Read saved employment events and snapshots, newest first. The page size is capped at 100. |

## Lifecycle and eligibility

- An enabled employee progresses from `ONBOARDING` before the joining date to `ACTIVE` on the joining date. A recorded resignation sets `NOTICE_PERIOD` through the last working date, inclusive. After that day, the status is `EXIT_PENDING` until HR completes exit. Disabling an account produces `INACTIVE` while the employee is within the configured lifecycle window. A completed exit produces `EXITED`. Dates use Asia/Kolkata.
- Resignation date must be between the joining date and today. The last working date must be on or after the resignation date. HR can revise or withdraw the resignation before exit. Employment changes and reactivation are blocked after exit. Moving a joining date forward cannot exclude already stored attendance, leave or payroll.
- Check-in, check-out and attendance corrections must be within the employment period. Attendance generation skips dates before joining and after the last working day. It skips manually disabled accounts and can still process eligible historical dates after a formal exit.
- New leave requests and HR approval must cover dates within the employment period. Existing approved and pending records are retained when dates change. HR can reject an outstanding pending request that no longer fits the window. Today's HR and Manager attendance counts exclude employees past their last working date. The Manager upcoming leave list includes approved dates within an employee's working period.
- Payroll uses month overlap. Payroll for the joining month and the final working month is eligible even when employment covers part of the month. Completed exits allow HR to process eligible historical months. An existing finalized payroll remains available for history and payment simulation. A draft outside the updated employment window cannot proceed through the workflow.
- History captures the actor, timestamp, event and a snapshot of the employment fields. For a pre-existing employee, the first recorded change saves a baseline of the preceding values. That baseline is timestamped when captured. Employment exit preserves the employee record and its existing relationships.

Invalid dates return `400`. A request that conflicts with an employee's lifecycle, existing records or reporting hierarchy returns `409`. A missing employee returns `404`.

## Postman walkthrough

Use an HR/Admin JWT to create an employee or look up the employee ID. For a transfer, send the existing `PUT /hr/employee/{id}` body with the new `departmentId`, `designation`, or `managerId`; then compare the latest two employment history entries.

For a resignation, send `PUT /hr/employee/{id}/resignation` with dates that fit your test employee's timeline:

```json
{
  "resignationDate": "2026-12-14",
  "lastWorkingDate": "2026-12-31"
}
```

During notice, check `GET /hr/employee/{id}` for `NOTICE_PERIOD`. On the next day after the last working date, the record shows `EXIT_PENDING`. Send `POST /hr/employee/{id}/exit` with an empty body to see `EXITED`. To demo this immediately, record a last working date before today's date on a separate test employee. Reuse that employee's JWT against a protected self-service endpoint to confirm exit disabled the account. The final-month payroll can still be viewed or processed by HR.

## Implementation and interview practice

- `EmployeeController` passes the authenticated HR/Admin identity into `EmployeeService`. The service validates employment transitions, locks the employee row and writes the change and its history snapshot in one transaction.
- `Employee` holds the current dates and derives the lifecycle status. `EmploymentHistory` stores snapshots through the existing employee foreign key. History responses use DTOs and expose employment information only.
- The attendance, leave and dummy payroll services apply the employment window to their existing write paths. HR and Manager dashboards use calendar eligibility for the live attendance population.
- The [additive SQL migration](database/migrations/003_add_employee_lifecycle.sql) adds nullable dates and exit metadata to existing employees, plus a history table. Existing employee dates require no backfill. Use the migration once if you manage schema changes manually. The migration SQL was verified in H2's MySQL compatibility mode with a pre-existing employee row.
- `mvn test` passed all 28 tests. Four lifecycle integration tests cover onboarding and transfers, notice and leave approval, exit and payroll history, and attendance generation across the employment boundaries.

Practice explaining how an inclusive last working date differs from the exit timestamp, why history is written in the same transaction as the employment change, and how payroll can remain eligible for a final month after login is disabled.

# Module 6 · Payslip Management

Payslips are generated on demand from finalized dummy payroll. The salary amounts and currency come directly from the payroll record. The PDF shows the employee and company details, pay month, base salary, additional earnings, gross earnings, deductions, net payable and payment status. Simulated payments are labeled in the PDF.

| Method and path | Access and response |
| --- | --- |
| `GET /payslips/my?page=0&size=20` | Signed-in employee's finalized payroll history, newest payroll month first. Returns payroll ID, period, currency, net payable, payment status, finalization time and download URL. |
| `GET /payslips/my/{payrollId}/download` | Employee PDF download for a finalized payroll owned by the signed-in employee. |
| `GET /hr/payslips/{payrollId}/download` | HR/Admin PDF download for any finalized payroll. |

Both download endpoints return `application/pdf` as an attachment named `payslip-YYYY-MM-<payrollId>.pdf` with `Cache-Control: no-store`. The history list accepts page sizes from 1 to 100. Requests without authentication return `401`. The HR route returns `403` for other roles. A missing payroll, non-finalized payroll or a payroll belonging to a different employee returns `404` on the relevant download route.

Payroll finalized after this module captures the employee's name, code, department and designation at finalization. A later transfer or profile edit leaves those fields on the payslip as captured. Older finalized records lacked those fields, so their payslips use the current employee details with a PDF note disclosing the fallback. On any payslip, payment status reflects the latest value saved on the finalized record.

## Postman walkthrough

Use a demo HR/Admin token to finalize an existing payroll using the review, approval and finalization endpoints. Then use the employee token to call `GET {{baseUrl}}/payslips/my`, copy the `downloadUrl`, and use **Send and Download** with the same token. HR/Admin can also paste the payroll ID into `GET {{baseUrl}}/hr/payslips/{payrollId}/download`. After a simulated payment, download again to see **Simulated payment recorded** with the no-transfer notice.

Example history item:

```json
{
  "payrollId": 17,
  "year": 2026,
  "month": 12,
  "currency": "INR",
  "netPayable": 51000.00,
  "paymentStatus": "SIMULATED_PAID",
  "finalizedAt": "2026-12-14T14:20:00",
  "downloadUrl": "/payslips/my/17/download"
}
```

## Branding and local setup

| Environment variable | Purpose |
| --- | --- |
| `HRMS_PAYSLIP_COMPANY_NAME` | Sets the displayed company name. Defaults to `HRMS`. |
| `HRMS_PAYSLIP_LOGO_PATH` | Optional local path to a PNG or JPEG logo of up to 2 MB. |
| `HRMS_PAYSLIP_FONT_PATH` | Optional local path to a TrueType font covering the employee text you need. The bundled Noto font supports Latin and Devanagari. |

Configure assets on the backend host and restart the app after changing them. The default font is the upstream Full build of Noto Sans Devanagari. [Noto font project](https://notofonts.github.io/devanagari/) · [Bundled Open Font License](src/main/resources/payslip/Noto-LICENSE.txt)

The [snapshot migration](database/migrations/004_add_payroll_payslip_snapshot.sql) adds four nullable columns to the existing payroll table. Run it once when managing schema manually. Existing finalized payroll amounts are preserved. The app generates PDFs in memory, and no additional payslip table or file storage is required.

## Implementation and interview practice

- `PayslipController` reads the signed-in principal and sends the PDF attachment. `PayslipService` reuses payroll history for the employee list and queries a finalized record with the employee ID for the owner download.
- `PayrollEmployeeSnapshot` is an `@Embeddable` stored on the payroll row. Finalization captures the employee fields in the same transaction as the status change.
- `PayslipPdfRenderer` formats the finalized data as a one-page PDF. Tests parse the generated PDF, verify mixed Latin and Devanagari text, and render a logo and long employee values. [Apache PDFBox Maven documentation](https://pdfbox.apache.org/3.0/getting-started.html)
- `mvn test` passed all 32 tests, including four payslip cases. The finalized PDF layouts were also rendered and checked visually. The migration was exercised in H2's MySQL compatibility mode with an existing payroll row.

Practice explaining why a downloadable document needs its own ownership check, which payslip fields should be captured at finalization, and how on-demand rendering avoids storing another copy of salary data.

# Module 7 · Notification Management

The inbox stores account, leave, attendance correction and profile update decisions. It also shows document verification and rejection, upcoming holidays and payslip availability. A payslip notice appears on payroll finalization, when its PDF becomes available.

| Method and path | Response |
| --- | --- |
| `GET /notifications/me?page=0&size=20` | Paginated inbox, newest first. |
| `GET /notifications/me/unread?page=0&size=20` | Paginated unread items, newest first. |
| `GET /notifications/me/unread-count` | `{"unreadCount":2}` for the signed-in account. |
| `PATCH /notifications/me/{id}/read` | Updated item. Repeating the request preserves its original `readAt`. |
| `PATCH /notifications/me/read-all` | `{"markedCount":2}` for the rows changed by the request. |

Send `Authorization: Bearer <token>`. Both lists accept a zero-based page number and size from 1 to 100. Requests without a valid token and requests from disabled accounts return `401`. Marking an unknown ID or an item outside the caller's inbox returns `404`. Enabled pending or rejected applicants can use these routes for their own account decisions. The existing approval gate protects the rest of the app.

## Postman walkthrough

1. Use an HR/Admin token to finalize a demo payroll with `POST {{baseUrl}}/hr/payroll/{payrollId}/finalize`.
2. Switch to the payroll owner's token and call `GET {{baseUrl}}/notifications/me/unread`. Find the `PAYSLIP_AVAILABLE` item. Its `referenceId` is the payroll ID.
3. Call `PATCH {{baseUrl}}/notifications/me/{id}/read` with the notification's `id` and an empty body. Call `GET {{baseUrl}}/notifications/me/unread-count` again to check the badge count.
4. Call `PATCH {{baseUrl}}/notifications/me/read-all` to mark the rest. The full inbox still shows the read items and the dashboard includes up to five recent items.

Example inbox item after marking it as read

```json
{
  "id": 24,
  "type": "PAYSLIP_AVAILABLE",
  "title": "Payslip available",
  "message": "Your finalized payslip is available to download.",
  "referenceId": 17,
  "createdAt": "2026-12-14T14:20:00",
  "readAt": "2026-12-14T14:25:00",
  "read": true
}
```

## Holiday reminders and database setup

The reminder job runs every day at 09:00 Asia/Kolkata. It checks today through the next three calendar days, inclusive. An enabled, approved employee receives a reminder if their employment covers the holiday and their exit has not been completed. Optional holidays are labeled in the message. Each recipient receives one reminder per holiday and date. Override `hrms.notifications.holiday-reminder-cron` to change the schedule or set it to `-` to disable the job.

The recipient can have many notifications. The pair of `type` and `referenceId` identifies the source record, such as a leave request, account, holiday or payroll. The inbox starts recording decisions and payroll finalizations from deployment. The migration adds `in_app_notifications` with a foreign key to `users.id`. Apply the script once when managing the MySQL schema manually. [Notification migration](database/migrations/005_create_in_app_notifications.sql)

## Source files and interview practice

- [NotificationController](src/main/java/com/hrms_backend/Controller/NotificationController.java) takes the caller from the JWT principal. [NotificationService](src/main/java/com/hrms_backend/Service/NotificationService.java) validates pagination, resolves the recipient and maps rows to [NotificationRes](src/main/java/com/hrms_backend/DTO/NotificationRes.java). [NotificationRepo](src/main/java/com/hrms_backend/Repository/NotificationRepo.java) scopes reads, counts and updates to that recipient.
- [InAppNotification](src/main/java/com/hrms_backend/Entity/InAppNotification.java) maps the recipient as a lazy `@ManyToOne`. The unique recipient and event key constraint enforces one notification per event. The table indexes support inbox ordering and unread queries.
- `UserService`, `LeaveService`, `AttendanceRegularizationService`, `EmployeeProfileService`, `EmployeeDocumentService` and `PayrollService` call `NotificationService.record()` from their existing decision methods. `@Transactional(propagation = MANDATORY)` requires an active transaction, so a rollback reverses both writes. `@Modifying` lets the repository mark unread rows in one update while preserving earlier read timestamps.
- [JwtAuthenticationFilter](src/main/java/com/hrms_backend/Security/JwtAuthenticationFilter.java) allows the five specific inbox routes for a valid JWT from an enabled applicant. It grants no role authorities to that restricted principal. [Spring Security path matcher API](https://docs.spring.io/spring-security/reference/api/java/org/springframework/security/web/servlet/util/matcher/PathPatternRequestMatcher.html)
- [HolidayReminderScheduler](src/main/java/com/hrms_backend/Scheduler/HolidayReminderScheduler.java) uses `@Scheduled`. The reminder transaction locks holiday rows in ID order, so overlapping sweeps can see which reminders a previous sweep committed before adding more. [EmployeeDashboardService](src/main/java/com/hrms_backend/Service/EmployeeDashboardService.java) reuses the inbox for the recent items preview.
- `mvn test` passed all 37 tests. Five notification tests cover workflow events, rollback, inbox access, read retries and overlapping holiday runs. The migration was verified separately in H2's MySQL compatibility mode with a pre-existing user row. [Notification integration tests](src/test/java/com/hrms_backend/NotificationIntegrationTests.java)

Practice explaining why the transaction should store the outcome and notice together, how recipient scoping protects reads and updates, and how the scheduler and unique constraint work together during a retry.

# Module 8 · Reports and Analytics

Use an enabled HR or Admin account and send `Authorization: Bearer <token>`. Reports read the existing HRMS records and return `content` and `page` metadata. Employee-linked reports accept `employeeId` and `departmentId`. The departments report accepts `departmentId`. Department filters and report labels use the employee's current department. The payroll PDF continues to use the existing finalization snapshot.

| Method and path | Filters and result |
| --- | --- |
| `GET /hr/reports/employees` | Optional `from` and `to` filter the join date. `status=ENABLED` or `DISABLED` filters the account. Returns work identity, dates and account state. |
| `GET /hr/reports/departments` | Optional `status=ENABLED` or `DISABLED` filters the department itself. Returns total employee profiles and enabled accounts, including zero for empty departments. |
| `GET /hr/reports/daily-attendance` | Optional inclusive `from` and `to` and an attendance `status`. Defaults to today's records. Pass the same date twice to select a specific day. |
| `GET /hr/reports/monthly-attendance` | Optional `year` and `month`. Returns one aggregate per employee with attendance rows in that month. Counts each stored status and sums working minutes. |
| `GET /hr/reports/late-arrivals` | Optional inclusive `from` and `to` and an attendance `status`. Defaults to this month through today. Includes the late arrival flag or stored `LATE` status, which can include a late `HALF_DAY`. |
| `GET /hr/reports/absences` | Optional inclusive `from` and `to`. Defaults to this month through today and returns stored `ABSENT` rows. Days without a record are omitted. |
| `GET /hr/reports/leave-balances` | Optional `year`. Returns the current allocation, usage, pending days and available balance for that year by employee and leave type. |
| `GET /hr/reports/leave-history` | Optional inclusive `from` and `to` and a leave `status`. Defaults to this calendar month. Includes requests whose leave dates overlap the range. |
| `GET /hr/reports/payroll` | Optional `year` and `month` and a payroll `status` such as `FINALIZED`. Returns stored amounts, currency, workflow status and `UNPAID` or `SIMULATED_PAID`. |

Dates use `YYYY-MM-DD`. Supply both dates when filtering by range or both `year` and `month` when filtering a monthly report. Defaults use Asia/Kolkata. Monthly reports default to the current month and leave balances to the current year. Employee and department reports include enabled and disabled records by default. In monthly attendance, `lateDays` counts the `LATE` status and `lateArrivals` counts the late arrival flag or that status.

## Pagination, sorting and CSV

JSON lists use zero-based `page` and `size` from 1 to 100. Defaults are `page=0&size=20`. Pass `sort=field,asc` or `sort=field,desc`. The row ID or employee ID provides a stable tie-breaker.

| Report | Sort fields | Default |
| --- | --- | --- |
| Employees | `id`, `employeeName`, `employeeCode`, `joinDate`, `departmentName` | `employeeName,asc` |
| Departments | `id`, `name` | `name,asc` |
| Daily attendance, late arrivals and absences | `id`, `date`, `employeeName`, `workingMinutes`, `lateMinutes`, `checkIn`, `status` | `date,desc` |
| Monthly attendance | `employeeId`, `employeeCode`, `employeeName`, `departmentName` | `employeeName,asc` |
| Leave balances | `id`, `employeeName`, `leaveType`, `totalLeaves` | `employeeName,asc` |
| Leave history | `id`, `employeeName`, `startDate`, `endDate`, `status` | `startDate,desc` |
| Payroll | `id`, `employeeName`, `netPayable`, `grossEarnings`, `status` | `employeeName,asc` |

Append `/export` to any report route for a UTF-8 `text/csv` attachment with a header row. Export uses the same filters and order and exports all matching rows up to 10,000. A larger match returns `400` so the caller can narrow the filters. `page` and `size` apply to JSON lists only. The UTF-8 BOM helps spreadsheet apps display names in Unicode. Both response formats use `Cache-Control: no-store`.

## Postman walkthrough

1. Sign in as HR or Admin with `POST {{baseUrl}}/auth/login`. Use the returned `jwtToken` as the Bearer token.
2. Send `GET {{baseUrl}}/hr/reports/monthly-attendance?year=2026&month=12&departmentId=1&size=10&sort=employeeName,asc`. Substitute a department and month with attendance records.
3. Send `GET {{baseUrl}}/hr/reports/monthly-attendance/export?year=2026&month=12&departmentId=1&sort=employeeName,asc` using **Send and Download**. Open the CSV to see the same matching rows.
4. For payroll use `GET {{baseUrl}}/hr/reports/payroll/export?year=2026&month=12&status=FINALIZED`. Check the `status` and `paymentStatus` columns independently.

## Source files and interview practice

- [HRReportController](src/main/java/com/hrms_backend/Controller/HRReportController.java) binds URL parameters to [ReportQuery](src/main/java/com/hrms_backend/DTO/ReportQuery.java) and returns a `PagedModel` or a CSV attachment. The existing Spring Security rules protect the `/hr/**` routes.
- [ReportService](src/main/java/com/hrms_backend/Service/ReportService.java) validates filters and maps supported sort names to query properties inside a read-only transaction. CSV uses the JDK and the same query as the JSON endpoint. The CSV writer quotes text, doubles embedded quotes and prefixes text that starts like a spreadsheet formula. [OWASP CSV guidance](https://owasp.org/www-community/attacks/CSV_Injection)
- [ReportRepo](src/main/java/com/hrms_backend/Repository/ReportRepo.java) joins an employee to their user and department. Attendance, leave balance, leave history and payroll rows each link back to the employee. JPQL `@Query` constructors select [ReportRows](src/main/java/com/hrms_backend/DTO/ReportRows.java) directly. Grouped reports use explicit count queries so pagination counts departments or employees. The module uses the existing tables.
- `mvn package` built the application and passed all 42 tests on H2. Five report integration tests cover permissions, filters, grouped pagination, amounts and CSV output. [ReportIntegrationTests](src/test/java/com/hrms_backend/ReportIntegrationTests.java)

## Interview questions

- **Why group before paginating?** Each monthly result represents one employee. Paging raw attendance first could split one employee's records across pages and return partial totals.
- **How do you find leave that crosses a month boundary?** A request overlaps the report window when its start is on or before the window end and its end is on or after the window start.
- **Why bind filters but allowlist the sort fields?** IDs, dates and status are query values. A sort field chooses a query property, so the service maps it from a fixed set before giving it to Spring Data.

# Module 9 · Basic Audit Logs

Send `GET /hr/audit-logs` with an enabled HR or Admin account's Bearer token. The read-only endpoint returns `content` and `page` metadata, newest first by `occurredAt` and then by ID. It defaults to `page=0&size=20` and accepts sizes from 1 to 100.

Invalid filters return `400`. Requests without valid authentication return `401`, and other signed-in roles receive `403`. An unsupported method on the endpoint returns `405`.

| Optional filter | How it is applied |
| --- | --- |
| `action` | Exact action such as `PAYROLL_FINALIZED` or `LEAVE_APPROVED`. |
| `entityType` | Business record type listed below. |
| `entityId` | ID of the affected record. Combine with `entityType` because IDs can repeat across tables. |
| `actorUserId` | ID of the user who performed the action. |
| `from`, `to` | Inclusive dates in `YYYY-MM-DD` and Asia/Kolkata. Either bound can be used on its own. |

| Entity type | Events recorded |
| --- | --- |
| `USER` | Account approval and rejection. |
| `EMPLOYEE` | Onboarding, employee edits, HR profile updates, activation, deactivation, resignation changes and completed exit. |
| `LEAVE` | Approval and rejection. |
| `LEAVE_BALANCE` | Manual adjustments. |
| `ATTENDANCE_REGULARIZATION` | Submission, approval, rejection and cancellation. |
| `PROFILE_CHANGE_REQUEST` | Approval and rejection. |
| `PAYROLL` | Approval and finalization. |

Each row stores the action, record type and ID, actor ID, local timestamp and a fixed description. The actor ID comes from the signed-in principal or from the same authenticated reviewer used by the workflow. Fixed descriptions keep credentials, request notes, bank details, document contents and profile values out of the audit snapshot. Audit starts with actions performed after deployment.

## Postman walkthrough

1. Sign in with `POST {{baseUrl}}/auth/login` and use the HR or Admin `jwtToken` as the Bearer token.
2. Review a demo payroll using its existing review API, then send `POST {{baseUrl}}/hr/payroll/{payrollId}/approve` and `POST {{baseUrl}}/hr/payroll/{payrollId}/finalize`.
3. Before and after retrying the finalize call, send `GET {{baseUrl}}/hr/audit-logs?entityType=PAYROLL&entityId={payrollId}`. A successful retry that returns the existing finalized record keeps the same two audit entries.

Example audit entry

```json
{
  "id": 25,
  "action": "PAYROLL_FINALIZED",
  "entityType": "PAYROLL",
  "entityId": 17,
  "actorUserId": 3,
  "occurredAt": "2026-12-15T11:30:00.123456",
  "description": "Finalized a payroll record."
}
```

## Database and code flow

- The migration adds one `audit_logs` table. The actor is a lazy `@ManyToOne` linked to `users.id`. The affected record is referenced by `entityType` and `entityId`, so the same table works across workflows. Apply the migration when managing the MySQL schema manually. [Migration](database/migrations/006_create_audit_logs.sql) · [AuditLog](src/main/java/com/hrms_backend/Entity/AuditLog.java)
- The workflow service validates and applies the change, then calls the audit service inside the existing transaction. `@Transactional(propagation = MANDATORY)` requires that transaction. A failure rolls back the business change and any audit and notification rows together. `@Immutable` and a repository with insert and query methods keep the application audit records append-only. [AuditLogService](src/main/java/com/hrms_backend/Service/AuditLogService.java) · [AuditAction](src/main/java/com/hrms_backend/Entity/AuditAction.java)
- The audit controller binds query parameters to `AuditLogQuery`. The service validates them and the repository selects an `AuditLogRes` DTO directly. The DTO contains only the actor's ID. Spring Security applies the existing HR and Admin rule for `/hr/**`, and responses use `Cache-Control: no-store`. [HRAuditLogController](src/main/java/com/hrms_backend/Controller/HRAuditLogController.java) · [AuditLogRepo](src/main/java/com/hrms_backend/Repository/AuditLogRepo.java)
- Employee, account, leave, attendance, profile and payroll services add entries where they already process a successful action. For example, employment updates reuse the actor from employment history, and payroll approvals reuse the actor already stored on the payroll record. [EmployeeService](src/main/java/com/hrms_backend/Service/EmployeeService.java) · [PayrollService](src/main/java/com/hrms_backend/Service/PayrollService.java)
- `mvn package` succeeded with 46 tests on H2. The audit and notification tests cover role access, actor attribution, date filters, rollback, retries and fixed descriptions. The migration was also exercised in H2's MySQL compatibility mode with a pre-existing user row. [AuditLogIntegrationTests](src/test/java/com/hrms_backend/AuditLogIntegrationTests.java) · [NotificationIntegrationTests](src/test/java/com/hrms_backend/NotificationIntegrationTests.java)

## Interview questions

- **Why use the same transaction for the audit entry?** An audit row describes a committed business change. Keeping both writes in one transaction means neither can commit alone.
- **Why keep both entity type and ID?** A leave request and a payroll record can have the same numeric ID. The type specifies which table the ID refers to.
- **Why derive the actor from authentication?** A client can submit any ID in a request. The authenticated principal connects the action to the account that actually made it.

# Module 10 · Final Backend Review

Login failures return `401` with a generic message. Registration validates the database limits on names and email addresses. The app verifies the JWT signature and expiry before using its subject, and account status is loaded on each authenticated request. Invalid credentials, account approval, account disablement and role checks are covered by the integration tests. Servlet error dispatch preserves the original `403` response for a signed-in user who lacks the required role. [Spring Security dispatcher types](https://docs.spring.io/spring-security/reference/servlet/authorization/authorize-http-requests.html)

Leave approval checks for actual attendance again under the employee lock. If the employee checked in after applying, approval returns `409` and the request and reserved balance stay pending. For a past approved leave day, attendance generation creates an `ON_LEAVE` row linked to the approved request.

The `local` profile serves Swagger UI and OpenAPI with a Bearer JWT security scheme. It allows React's local Vite origins and exposes download filenames through `Content-Disposition`. Database credentials and the Base64 JWT signing key come from the environment. Hibernate validates the schema by default. [Local setup and demo accounts](README.md) · [Springdoc compatibility](https://springdoc.org/faq.html) · [Spring Security CORS](https://docs.spring.io/spring-security/reference/servlet/integrations/cors.html)

## Integration checklist

1. Log in via `POST /auth/login`. Use `jwtToken` on the authenticated routes and the returned role to choose the React dashboard.
2. Check `GET /users/me` and then the matching employee, manager or HR dashboard. The server resolves the signed-in employee or team from the JWT and its current database relationships.
3. Send the employee token when opening protected file and payslip URLs. Download responses carry the file content type and an attachment filename where applicable.
4. In an HR session, review and finalize a demo payroll. Check the employee's inbox, the payroll report, the audit log and the payslip with the appropriate tokens.

The final `mvn package` build passed 52 tests, including six new tests for JWT validation, authorization over HTTP, Swagger, CORS and attendance/leave integration. All six SQL migrations also ran against a representative legacy schema on an isolated MySQL 8.0.46 instance. The app started in schema validation mode with the original employee and payroll rows intact. [Final integration tests](src/test/java/com/hrms_backend/FinalBackendIntegrationTests.java) · [JWT tests](src/test/java/com/hrms_backend/Service/JwtServiceTests.java)
