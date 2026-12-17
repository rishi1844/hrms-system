package com.hrms_backend.Entity;

public enum NotificationType {
    USER_APPROVED("Account approved", "Your HRMS account has been approved."),
    USER_REJECTED("Account rejected", "Your HRMS account was not approved."),
    LEAVE_APPROVED("Leave approved", "Your leave application has been approved."),
    LEAVE_REJECTED("Leave rejected", "Your leave application was rejected."),
    ATTENDANCE_REGULARIZATION_APPROVED("Attendance correction approved", "Your attendance correction has been approved."),
    ATTENDANCE_REGULARIZATION_REJECTED("Attendance correction rejected", "Your attendance correction was rejected."),
    PROFILE_UPDATE_APPROVED("Profile update approved", "Your profile change has been approved."),
    PROFILE_UPDATE_REJECTED("Profile update rejected", "Your profile change was rejected."),
    DOCUMENT_VERIFIED("Document verified", "An employee document you submitted has been verified."),
    DOCUMENT_REJECTED("Document rejected", "An employee document you submitted was rejected."),
    UPCOMING_HOLIDAY("Holiday reminder", "A holiday is coming up on the company calendar."),
    PAYSLIP_AVAILABLE("Payslip available", "Your finalized payslip is available to download.");

    private final String title;
    private final String message;

    NotificationType(String title, String message) {
        this.title = title;
        this.message = message;
    }

    public String title() {
        return title;
    }

    public String message() {
        return message;
    }
}
