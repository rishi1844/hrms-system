# HRMS Backend

Java 21 and Spring Boot 4.1 with MySQL, JPA and JWT. The REST API covers employee self-service, HR and manager dashboards, attendance, leave, dummy payroll, PDF payslips, notifications, CSV reports and audit logs.

## Run a local demo

Install Java 21, Maven 3.9 or the included Maven Wrapper, and MySQL 8.0. Start MySQL and connect as a database administrator. Create a dedicated schema and account for the demo.

```sql
CREATE DATABASE hrms_demo CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'hrms_local'@'localhost' IDENTIFIED BY RANDOM PASSWORD;
GRANT ALL PRIVILEGES ON hrms_demo.* TO 'hrms_local'@'localhost';
```

MySQL prints the generated account password. Keep it in your terminal session. From the project directory in PowerShell, set the connection details and a random Base64 JWT key.

```powershell
$env:HRMS_DB_URL = 'jdbc:mysql://localhost:3306/hrms_demo'
$env:HRMS_DB_USERNAME = 'hrms_local'
$enteredPassword = Read-Host 'MySQL demo account password' -AsSecureString
$env:HRMS_DB_PASSWORD = [Net.NetworkCredential]::new('', $enteredPassword).Password
$jwtKeyBytes = New-Object byte[] 32
$jwtRandom = [Security.Cryptography.RandomNumberGenerator]::Create()
try { $jwtRandom.GetBytes($jwtKeyBytes) } finally { $jwtRandom.Dispose() }
$env:HRMS_JWT_SECRET = [Convert]::ToBase64String($jwtKeyBytes)
$env:SPRING_PROFILES_ACTIVE = 'local'
$env:SPRING_JPA_HIBERNATE_DDL_AUTO = 'update'
mvn spring-boot:run
```

Use `update` for the first boot against the empty demo schema. When the app starts, press **Ctrl+C**, then run `Remove-Item Env:SPRING_JPA_HIBERNATE_DDL_AUTO` to restore the default `validate` mode. For an existing database, apply only the pending [additive migrations](database/migrations) in order before starting the app. The migrations assume the base HRMS tables already exist.

To load the demo fixtures, start the MySQL client from the project directory and run the seed explicitly.

```powershell
mysql -h localhost -u hrms_local -p hrms_demo
```

```sql
SOURCE database/demo/seed.sql;
EXIT;
```

Run `mvn spring-boot:run` again. The demo creates fictional accounts, a team and shifts, current-year leave balances, attendance and a finalized payslip. It can be reapplied to the demo schema without replacing existing fixture records.

| Account | Email |
| --- | --- |
| HR | `hr@hrms.example` |
| Admin | `admin@hrms.example` |
| Manager | `manager@hrms.example` |
| Employee with a payslip | `anita@hrms.example` |
| Second employee | `ravi@hrms.example` |

The shared demo login password is `HrmsDemo-2026!`. Open [Swagger UI](http://localhost:8080/swagger-ui.html) or import the [OpenAPI JSON](http://localhost:8080/v3/api-docs) into Postman. Sign in through `POST /auth/login`, then paste the returned `jwtToken` into **Authorize** or use it as a Bearer token. With Anita's token, `GET /employees/me/dashboard` and `GET /payslips/my` are ready to try.

## React integration

The `local` profile listens on loopback and allows the Vite origins `http://localhost:5173` and `http://127.0.0.1:5173`. Set `HRMS_CORS_ALLOWED_ORIGINS` to a comma-separated list of allowed origins if your frontend uses a different port or host. The API exposes the `Content-Disposition` header so React can use the suggested filename for a PDF or CSV download. Swagger and OpenAPI are enabled by the `local` profile.

Set `HRMS_PROFILE_STORAGE_DIR` if you want a dedicated local directory for protected file uploads. Keep the JWT key stable between runs to keep previously issued tokens valid.

## Build and test

```powershell
mvn package
```

The test profile uses separate in-memory H2 databases. The packaged JAR is written to `target/hrms-backend-0.0.1-SNAPSHOT.jar`. See the [API walkthrough](API_DOCUMENTATION.md) and [module roadmap](BACKEND_ROADMAP.md).
