package com.hrms_backend.DTO;

import com.hrms_backend.Entity.PayrollStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PayrollRes(
        Long id,
        Long employeeId,
        int year,
        int month,
        Amounts amounts,
        PayrollStatus status,
        PaymentStatus paymentStatus,
        String paymentReference,
        LocalDateTime finalizedAt,
        LocalDateTime simulatedAt
) {
    public record Amounts(
            String currency,
            BigDecimal baseSalary,
            BigDecimal additionalEarnings,
            BigDecimal deductions,
            BigDecimal grossEarnings,
            BigDecimal netPayable
    ) {
    }

    public enum PaymentStatus {
        UNPAID,
        SIMULATED_PAID
    }
}
