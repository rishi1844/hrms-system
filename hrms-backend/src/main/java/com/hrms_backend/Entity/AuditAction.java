package com.hrms_backend.Entity;

public enum AuditAction {
    USER_APPROVED(EntityType.USER, "Approved a user account."),
    USER_REJECTED(EntityType.USER, "Rejected a user account."),
    EMPLOYEE_CREATED(EntityType.EMPLOYEE, "Created an employee record."),
    EMPLOYEE_UPDATED(EntityType.EMPLOYEE, "Updated an employee record."),
    EMPLOYEE_ACTIVATED(EntityType.EMPLOYEE, "Activated an employee account."),
    EMPLOYEE_DEACTIVATED(EntityType.EMPLOYEE, "Deactivated an employee account."),
    EMPLOYEE_RESIGNATION_RECORDED(EntityType.EMPLOYEE, "Recorded an employee resignation."),
    EMPLOYEE_RESIGNATION_WITHDRAWN(EntityType.EMPLOYEE, "Withdrew an employee resignation."),
    EMPLOYEE_EXIT_COMPLETED(EntityType.EMPLOYEE, "Completed an employee exit."),
    EMPLOYEE_PROFILE_UPDATED(EntityType.EMPLOYEE, "Updated an employee profile."),
    LEAVE_APPROVED(EntityType.LEAVE, "Approved a leave request."),
    LEAVE_REJECTED(EntityType.LEAVE, "Rejected a leave request."),
    LEAVE_BALANCE_ADJUSTED(EntityType.LEAVE_BALANCE, "Adjusted a leave balance."),
    ATTENDANCE_REGULARIZATION_SUBMITTED(EntityType.ATTENDANCE_REGULARIZATION, "Submitted an attendance correction."),
    ATTENDANCE_REGULARIZATION_APPROVED(EntityType.ATTENDANCE_REGULARIZATION, "Approved an attendance correction."),
    ATTENDANCE_REGULARIZATION_REJECTED(EntityType.ATTENDANCE_REGULARIZATION, "Rejected an attendance correction."),
    ATTENDANCE_REGULARIZATION_CANCELLED(EntityType.ATTENDANCE_REGULARIZATION, "Cancelled an attendance correction."),
    PROFILE_UPDATE_APPROVED(EntityType.PROFILE_CHANGE_REQUEST, "Approved a profile change request."),
    PROFILE_UPDATE_REJECTED(EntityType.PROFILE_CHANGE_REQUEST, "Rejected a profile change request."),
    PAYROLL_APPROVED(EntityType.PAYROLL, "Approved a payroll record."),
    PAYROLL_FINALIZED(EntityType.PAYROLL, "Finalized a payroll record.");

    public enum EntityType {
        USER, EMPLOYEE, LEAVE, LEAVE_BALANCE, ATTENDANCE_REGULARIZATION, PROFILE_CHANGE_REQUEST, PAYROLL
    }

    private final EntityType entityType;
    private final String description;

    AuditAction(EntityType entityType, String description) {
        this.entityType = entityType;
        this.description = description;
    }

    public EntityType entityType() {
        return entityType;
    }

    public String description() {
        return description;
    }
}
