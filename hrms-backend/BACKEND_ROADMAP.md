# HRMS portfolio roadmap

This project uses Java 21, Spring Boot, JWT, MySQL and React to demonstrate an end-to-end HRMS with straightforward business rules.

## Existing backend

- Implemented APIs cover authentication, account approval, departments, attendance, shifts, holidays and leave.
- Basic HR employee management supports creating and editing employees, activating and deactivating accounts, assigning managers and listing teams.
- Dummy payroll supports preview, monthly records, review, approval, finalization, simulated payment and employee history. It meets the current payroll scope.

## Module order

| Order | Module | Status |
| --- | --- | --- |
| 1 | Employee Profile and Self-Service | Implemented and approved to proceed |
| 2 | Employee Dashboard | Implemented and approved to proceed |
| 3 | HR and Admin Dashboard | Implemented and approved to proceed |
| 4 | Manager Dashboard and Team Management | Implemented and approved to proceed |
| 5 | Employee Lifecycle Management | Implemented and approved to proceed |
| 6 | Payslip Management | Implemented and approved to proceed |
| 7 | Notification Management | Implemented and approved to proceed |
| 8 | Reports and Analytics | Implemented and approved to proceed |
| 9 | Basic Audit Logs | Implemented and approved to proceed |
| 10 | Final Backend Review | Complete. Maven suite and isolated MySQL verification passed |

Complete and verify one module at a time, then review it before starting the next.

Module 1 includes the consolidated profile, personal updates, approvals, emergency contacts, masked demo banking, private document management and the filtered directory. See the [API and Postman walkthrough](API_DOCUMENTATION.md#module-1--employee-profile-and-self-service).

Module 2 provides `GET /employees/me/dashboard` for the signed-in employee. It combines profile, shift, attendance, leave, calendar, correction requests, the latest finalized dummy payroll and recent notifications. See the [dashboard API and Postman walkthrough](API_DOCUMENTATION.md#module-2--employee-dashboard).

Module 3 provides `GET /hr/dashboard` for HR and Admin. It combines organization-wide workforce and attendance statistics, pending actions, chart data, recent activity, upcoming holidays and the current month's dummy payroll summary. See the [HR dashboard API and Postman walkthrough](API_DOCUMENTATION.md#module-3--hr-and-admin-dashboard).

Module 4 provides `GET /manager/dashboard` and paginated roster, attendance and leave views for the signed-in manager's current direct reports. See the [manager API and Postman walkthrough](API_DOCUMENTATION.md#module-4--manager-dashboard-and-team-management).

Module 5 extends HR onboarding, transfers and account activation with resignation, exit and employment history. Attendance, leave and payroll use the same employment window. See the [lifecycle API and Postman walkthrough](API_DOCUMENTATION.md#module-5--employee-lifecycle-management).

Module 6 provides employee payslip history and private PDF downloads for employees and HR/Admin. Payslips use finalized payroll amounts and show the current dummy payment status. See the [payslip API and Postman walkthrough](API_DOCUMENTATION.md#module-6--payslip-management).

Module 7 adds a private in-app inbox, unread badge count, read actions and scheduled holiday reminders. Approval, review and payslip workflows write notifications in their existing transactions. See the [notification API and Postman walkthrough](API_DOCUMENTATION.md#module-7--notification-management).

Module 8 adds nine read-only reports under `/hr/reports`, with filters, pagination, sorting and CSV downloads for HR and Admin. See the [report APIs and Postman walkthrough](API_DOCUMENTATION.md#module-8--reports-and-analytics).

Module 9 records audited actions in the same transaction that changes the underlying HR record. HR and Admin can review the log with `GET /hr/audit-logs`. See the [audit API and Postman walkthrough](API_DOCUMENTATION.md#module-9--basic-audit-logs).

Module 10 completes the backend review with Swagger, React CORS configuration, demo data and a local setup guide. Validation covered 52 Maven tests and the main REST workflows on MySQL 8.0.46, including all six migrations. See the [setup guide](README.md) and [final verification](BACKEND_AUDIT.md#final-backend-review).
