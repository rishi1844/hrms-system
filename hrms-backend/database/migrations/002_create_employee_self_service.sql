CREATE TABLE IF NOT EXISTS employee_profiles (
    employee_id BIGINT NOT NULL,
    personal_email VARCHAR(150),
    date_of_birth DATE,
    gender VARCHAR(40),
    permanent_address VARCHAR(200),
    photo_key VARCHAR(36),
    photo_content_type VARCHAR(15),
    PRIMARY KEY (employee_id),
    CONSTRAINT fk_employee_profile_employee FOREIGN KEY (employee_id) REFERENCES employee (id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS employee_bank_details (
    employee_id BIGINT NOT NULL,
    account_holder_name VARCHAR(100) NOT NULL,
    bank_name VARCHAR(100) NOT NULL,
    account_last_four VARCHAR(4) NOT NULL,
    ifsc_code VARCHAR(11) NOT NULL,
    PRIMARY KEY (employee_id),
    CONSTRAINT fk_employee_bank_employee FOREIGN KEY (employee_id) REFERENCES employee (id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS employee_emergency_contacts (
    id BIGINT NOT NULL AUTO_INCREMENT,
    employee_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    relationship VARCHAR(50) NOT NULL,
    phone_number VARCHAR(15) NOT NULL,
    primary_contact BIT NOT NULL,
    PRIMARY KEY (id),
    KEY ix_contact_employee (employee_id),
    CONSTRAINT fk_employee_contact_employee FOREIGN KEY (employee_id) REFERENCES employee (id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS employee_profile_requests (
    id BIGINT NOT NULL AUTO_INCREMENT,
    employee_id BIGINT NOT NULL,
    profile_field ENUM('NAME', 'DATE_OF_BIRTH') NOT NULL,
    previous_value VARCHAR(100),
    proposed_value VARCHAR(100) NOT NULL,
    status ENUM('APPROVED', 'REJECTED', 'PENDING') NOT NULL,
    submitted_at DATETIME(6) NOT NULL,
    decided_at DATETIME(6),
    decided_by BIGINT,
    rejection_reason VARCHAR(500),
    PRIMARY KEY (id),
    KEY ix_profile_request_employee (employee_id, id),
    KEY ix_profile_request_status (status, id),
    CONSTRAINT fk_profile_request_employee FOREIGN KEY (employee_id) REFERENCES employee (id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS employee_documents (
    id BIGINT NOT NULL AUTO_INCREMENT,
    employee_id BIGINT NOT NULL,
    document_type ENUM('RESUME', 'IDENTITY_PROOF', 'EDUCATIONAL_CERTIFICATE', 'EXPERIENCE_LETTER', 'OTHER') NOT NULL,
    file_name VARCHAR(200) NOT NULL,
    content_type VARCHAR(20) NOT NULL,
    size_bytes BIGINT NOT NULL,
    storage_key VARCHAR(36) NOT NULL,
    status ENUM('PENDING', 'VERIFIED', 'REJECTED') NOT NULL,
    uploaded_at DATETIME(6) NOT NULL,
    reviewed_at DATETIME(6),
    reviewed_by BIGINT,
    rejection_reason VARCHAR(500),
    PRIMARY KEY (id),
    UNIQUE KEY uk_employee_document_storage_key (storage_key),
    KEY ix_document_employee (employee_id, id),
    KEY ix_document_status (status, id),
    CONSTRAINT fk_employee_document_employee FOREIGN KEY (employee_id) REFERENCES employee (id)
) ENGINE=InnoDB;
