package com.hrms_backend.DTO;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PayslipRes(Long payrollId, int year, int month, String currency, BigDecimal netPayable,
                         PayrollRes.PaymentStatus paymentStatus, LocalDateTime finalizedAt, String downloadUrl) {
}
