package com.hrms_backend.DTO;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record PayrollAmountsReq(
        @NotNull @PositiveOrZero @Digits(integer = 12, fraction = 2) BigDecimal baseSalary,
        @PositiveOrZero @Digits(integer = 12, fraction = 2) BigDecimal additionalEarnings,
        @PositiveOrZero @Digits(integer = 12, fraction = 2) BigDecimal deductions
) {
}
