# Backend audit

## Dummy payroll implementation

- This checkout includes employee, user approval, attendance, shift, holiday and leave APIs. It has no existing salary, payroll, payslip or payment gateway implementation.
- JWT authentication and the existing `/hr/**` security rule can protect payroll administration. Employee profiles link the authenticated user's email to an employee ID for self-service history.
- The baseline `mvn test` failed to compile because leave submission referenced an undeclared `leave` variable when locking the employee and checking attendance. The implementation fixes the build blocker in the leave application method.
- The project uses Java 21, Spring Boot 4.1.1 and MySQL with Hibernate schema updates. Both local MySQL services reported stopped. Payroll integration tests use an isolated in-memory database.
- This audit covers the dummy payroll change and its dependencies.

## Employee Profile and Self-Service

- Employee and User already store employment, contact and account data. The HR employee API already handles onboarding, basic employment edits and account activation. The shift module already resolves effective assignments by date.
- The revised scope adds the missing optional personal profile, emergency contacts, masked demo banking, approval requests, private documents and work directory. Existing employee records supply the fields those features already have.
- The pre-change Maven suite passed all five existing tests on H2. The revised suite passed 14 tests, including nine Module 1 integration tests. The new tests use the isolated test profile and a temporary file directory.
- The additive Module 1 SQL migration was initially exercised against H2 in MySQL compatibility mode. Module 10 also verified it on MySQL 8.0.46.
- The checkout has no Git metadata, so Git could not report existing uncommitted changes. The implementation leaves the payroll source and API contracts in place.

## Final Backend Review

- `mvn package` ran 52 tests successfully and produced the executable JAR. Tests cover JWT signature and expiry handling, the HTTP access rules, employee ownership, CORS, Swagger, attendance and leave, payroll, document access, reports and audit logs.
- The packaged app ran on a new, isolated MySQL 8.0.46 instance. Real HTTP calls verified employee and manager scoping, `403` when an employee requested the HR audit log, PDF access for the owner, and `404` for another employee. They also verified monthly attendance, payroll CSV, simulated payment, exactly two payroll audit entries after a retry, and reading the payslip notification.
- Leave approval returned `409` over HTTP when an employee checked in after applying. The integration test also verified that the pending leave balance remained reserved after the rejection of the approval attempt.
- All six migrations ran in order on a separate schema with representative legacy tables and fixture rows. The earlier employee and payroll data remained in place, and Hibernate started in `validate` mode. Demo data loaded twice with stable counts of five accounts, three employee records, one attendance row and one payslip fixture.
- Connection settings and the JWT signing key come from the environment. The `local` profile enables Swagger and Vite CORS on loopback. [Setup guide](README.md) · [API documentation](API_DOCUMENTATION.md#module-10--final-backend-review)
