-- Optional local example data. This script selects the dedicated demo database.
USE hrms_demo;

START TRANSACTION;

SET @now_ist = UTC_TIMESTAMP(6) + INTERVAL 330 MINUTE;
SET @today_ist = DATE(@now_ist);
SET @join_date = @today_ist - INTERVAL 1 YEAR;
SET @attendance_day = @today_ist - INTERVAL 1 DAY;
SET @period_start = DATE_SUB(@today_ist, INTERVAL (DAYOFMONTH(@today_ist) - 1) DAY);
SET @holiday_date = @today_ist + INTERVAL 3 DAY;
-- Shared password for the fictional demo accounts only.
SET @demo_hash = '$2a$10$stowMruX4LjX.1bTvVx50.VGkYsXKKELWNRDRaPmj6/Y80vLG/fmu';

INSERT INTO users (name, email, password_hash, role, approval_status, enabled, created_at, updated_at)
SELECT demo.name, demo.email, @demo_hash, demo.role, 'APPROVED', 1, @now_ist, @now_ist
FROM (
    SELECT 'Demo HR' AS name, 'hr@hrms.example' AS email, 'HR' AS role
    UNION ALL SELECT 'Demo Admin', 'admin@hrms.example', 'ADMIN'
    UNION ALL SELECT 'Demo Manager', 'manager@hrms.example', 'MANAGER'
    UNION ALL SELECT 'Anita Demo', 'anita@hrms.example', 'EMPLOYEE'
    UNION ALL SELECT 'Ravi Demo', 'ravi@hrms.example', 'EMPLOYEE'
) demo
WHERE NOT EXISTS (SELECT 1 FROM users u WHERE u.email = demo.email);

INSERT INTO department (name, description, enabled, created_at, updated_at)
SELECT 'Demo Engineering', 'Sample workspace department', 1, @now_ist, @now_ist
WHERE NOT EXISTS (SELECT 1 FROM department WHERE name = 'Demo Engineering');
SET @department_id = (SELECT id FROM department WHERE name = 'Demo Engineering');

INSERT INTO employee (user_id, department_id, employee_code, designation, join_date, phone_number, address, created_at, updated_at)
SELECT u.id, @department_id, 'DEMO-MGR', 'Engineering Manager', @join_date, '0000000000', 'Demo address', @now_ist, @now_ist
FROM users u
WHERE u.email = 'manager@hrms.example' AND NOT EXISTS (SELECT 1 FROM employee e WHERE e.user_id = u.id);
SET @manager_id = (SELECT e.id FROM employee e JOIN users u ON u.id = e.user_id WHERE u.email = 'manager@hrms.example');
SET @hr_id = (SELECT id FROM users WHERE email = 'hr@hrms.example');

INSERT INTO employee (user_id, department_id, manager_id, employee_code, designation, join_date, phone_number, address, created_at, updated_at)
SELECT u.id, @department_id, @manager_id, demo.code, 'Software Engineer', @join_date, '0000000000', 'Demo address', @now_ist, @now_ist
FROM (
    SELECT 'anita@hrms.example' AS email, 'DEMO-001' AS code
    UNION ALL SELECT 'ravi@hrms.example', 'DEMO-002'
) demo JOIN users u ON u.email = demo.email
WHERE NOT EXISTS (SELECT 1 FROM employee e WHERE e.user_id = u.id);

INSERT INTO work_policy (leave_year, exclude_holidays, exclude_weekly_offs, version, created_date, updated_date)
SELECT YEAR(@today_ist), 1, 1, 0, @now_ist, @now_ist
WHERE NOT EXISTS (SELECT 1 FROM work_policy WHERE leave_year = YEAR(@today_ist));
INSERT INTO work_policy_weekly_offs (work_policy_id, weekly_off_day)
SELECT p.id, day_names.day_name
FROM work_policy p
CROSS JOIN (SELECT 'SATURDAY' AS day_name UNION ALL SELECT 'SUNDAY') day_names
WHERE p.leave_year = YEAR(@today_ist)
  AND NOT EXISTS (SELECT 1 FROM work_policy_weekly_offs w WHERE w.work_policy_id = p.id AND w.weekly_off_day = day_names.day_name);

INSERT INTO leave_policy (leave_type, leave_year, annual_allocation, carry_forward_allowed, max_carry_forward, version, created_date, updated_date)
SELECT 'CASUAL', YEAR(@today_ist), 12, 0, 0, 0, @now_ist, @now_ist
WHERE NOT EXISTS (SELECT 1 FROM leave_policy WHERE leave_type = 'CASUAL' AND leave_year = YEAR(@today_ist));
INSERT INTO leave_balance (employee_id, leave_type, leave_year, total_leaves, used_leaves, pending_leaves, version, created_date, updated_date)
SELECT e.id, 'CASUAL', YEAR(@today_ist), 12, 0, 0, 0, @now_ist, @now_ist
FROM employee e JOIN users u ON u.id = e.user_id
WHERE u.email IN ('manager@hrms.example', 'anita@hrms.example', 'ravi@hrms.example')
  AND NOT EXISTS (SELECT 1 FROM leave_balance b WHERE b.employee_id = e.id AND b.leave_type = 'CASUAL' AND b.leave_year = YEAR(@today_ist));

INSERT INTO attendance_policies (name, active, late_grace_minutes, minimum_full_day_minutes, minimum_half_day_minutes,
                                 minimum_overtime_minutes, overtime_allowed, version, created_date, updated_date)
SELECT 'Demo Attendance Policy', 1, 15, 480, 240, 0, 0, 0, @now_ist, @now_ist
WHERE NOT EXISTS (SELECT 1 FROM attendance_policies WHERE name = 'Demo Attendance Policy');
INSERT INTO shifts (name, active, start_time, end_time, break_minutes, attendance_policy_id, version, created_date, updated_date)
SELECT 'Demo Day Shift', 1, '09:00:00', '18:00:00', 60, p.id, 0, @now_ist, @now_ist
FROM attendance_policies p
WHERE p.name = 'Demo Attendance Policy' AND NOT EXISTS (SELECT 1 FROM shifts WHERE name = 'Demo Day Shift');
SET @shift_id = (SELECT id FROM shifts WHERE name = 'Demo Day Shift');

INSERT INTO employee_shifts (employee_id, shift_id, assigned_by, effective_from, version, created_date, updated_date)
SELECT e.id, @shift_id, @hr_id, e.join_date, 0, @now_ist, @now_ist
FROM employee e JOIN users u ON u.id = e.user_id
WHERE u.email IN ('manager@hrms.example', 'anita@hrms.example', 'ravi@hrms.example')
  AND NOT EXISTS (SELECT 1 FROM employee_shifts s WHERE s.employee_id = e.id);

INSERT INTO holiday (name, description, holiday_date, type, created_date, updated_date)
SELECT 'Demo Company Holiday', 'Sample calendar entry', @holiday_date, 'COMPANY', @now_ist, @now_ist
WHERE NOT EXISTS (SELECT 1 FROM holiday WHERE holiday_date = @holiday_date);

INSERT INTO attendances (employee_id, employee_shift_id, attendance_date, check_in, check_out, status, day_type,
                         record_source, working_minutes, late_minutes, late_arrival, version, created_at, updated_at)
SELECT e.id, s.id, @attendance_day, TIMESTAMP(@attendance_day, '09:00:00'), TIMESTAMP(@attendance_day, '18:00:00'),
       'PRESENT', IF(WEEKDAY(@attendance_day) >= 5, 'WEEKLY_OFF', 'WORKING_DAY'),
       'MANUAL_CHECK_IN', 480, 0, 0, 0, @now_ist, @now_ist
FROM employee e JOIN users u ON u.id = e.user_id
JOIN employee_shifts s ON s.employee_id = e.id AND s.shift_id = @shift_id AND s.effective_from <= @attendance_day
    AND (s.effective_to IS NULL OR s.effective_to >= @attendance_day)
WHERE u.email = 'anita@hrms.example'
  AND NOT EXISTS (SELECT 1 FROM attendances a WHERE a.employee_id = e.id AND a.attendance_date = @attendance_day);

INSERT INTO payroll_records (employee_id, period_start, currency, base_salary, additional_earnings, deductions, gross_earnings,
                             net_payable, status, approved_by, approved_at, finalized_by, finalized_at,
                             payslip_employee_name, payslip_employee_code, payslip_department, payslip_designation, created_at, version)
SELECT e.id, @period_start, 'INR', 50000.00, 2500.00, 1500.00, 52500.00, 51000.00, 'FINALIZED', @hr_id, @now_ist,
       @hr_id, @now_ist, u.name, e.employee_code, d.name, e.designation, @now_ist, 0
FROM employee e JOIN users u ON u.id = e.user_id JOIN department d ON d.id = e.department_id
WHERE u.email = 'anita@hrms.example'
  AND NOT EXISTS (SELECT 1 FROM payroll_records p WHERE p.employee_id = e.id AND p.period_start = @period_start);

SET @demo_hash = NULL;
COMMIT;
