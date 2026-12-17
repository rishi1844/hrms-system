ALTER TABLE employee ADD COLUMN resignation_date DATE NULL;
ALTER TABLE employee ADD COLUMN last_working_date DATE NULL;
ALTER TABLE employee ADD COLUMN exited_at DATETIME(6) NULL;

CREATE TABLE IF NOT EXISTS employee_employment_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    employee_id BIGINT NOT NULL,
    event VARCHAR(24) NOT NULL,
    recorded_at DATETIME(6) NOT NULL,
    recorded_by_user_id BIGINT NOT NULL,
    status VARCHAR(16) NOT NULL,
    employee_code VARCHAR(20) NOT NULL,
    department_id BIGINT NOT NULL,
    department_name VARCHAR(100) NOT NULL,
    designation VARCHAR(50) NOT NULL,
    manager_id BIGINT,
    manager_name VARCHAR(100),
    join_date DATE NOT NULL,
    resignation_date DATE,
    last_working_date DATE,
    PRIMARY KEY (id),
    KEY ix_employment_history_employee_id (employee_id, id),
    CONSTRAINT fk_employment_history_employee FOREIGN KEY (employee_id) REFERENCES employee (id)
) ENGINE=InnoDB;
