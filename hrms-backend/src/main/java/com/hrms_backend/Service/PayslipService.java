package com.hrms_backend.Service;

import com.hrms_backend.DTO.PayslipRes;
import com.hrms_backend.Entity.PayrollEmployeeSnapshot;
import com.hrms_backend.Entity.PayrollRecord;
import com.hrms_backend.Entity.PayrollStatus;
import com.hrms_backend.Exception.ResourceNotFoundException;
import com.hrms_backend.Repository.EmployeeRepo;
import com.hrms_backend.Repository.PayrollRepo;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;

@Service
@Transactional(readOnly = true)
public class PayslipService {

    private final PayrollRepo payrollRepo;
    private final EmployeeRepo employeeRepo;
    private final PayrollService payrollService;
    private final PayslipPdfRenderer pdfRenderer;

    public PayslipService(PayrollRepo payrollRepo, EmployeeRepo employeeRepo, PayrollService payrollService,
                          PayslipPdfRenderer pdfRenderer) {
        this.payrollRepo = payrollRepo;
        this.employeeRepo = employeeRepo;
        this.payrollService = payrollService;
        this.pdfRenderer = pdfRenderer;
    }

    public Page<PayslipRes> getHistory(String email, int page, int size) {
        return payrollService.getMine(email, page, size).map(record -> new PayslipRes(record.id(), record.year(),
                record.month(), record.amounts().currency(), record.amounts().netPayable(), record.paymentStatus(),
                record.finalizedAt(), "/payslips/my/" + record.id() + "/download"));
    }

    public Download getOwnPdf(String email, Long payrollId) {
        Long employeeId = employeeRepo.findIdByUserEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Employee profile not found"));
        PayrollRecord record = payrollRepo.findByIdAndEmployee_IdAndStatus(payrollId, employeeId, PayrollStatus.FINALIZED)
                .orElseThrow(() -> new ResourceNotFoundException("Payslip not found"));
        return render(record);
    }

    public Download getHrPdf(Long payrollId) {
        PayrollRecord record = payrollRepo.findByIdAndStatus(payrollId, PayrollStatus.FINALIZED)
                .orElseThrow(() -> new ResourceNotFoundException("Payslip not found"));
        return render(record);
    }

    private Download render(PayrollRecord record) {
        PayrollEmployeeSnapshot employee = record.getEmployeeSnapshot();
        boolean legacy = employee == null || employee.name() == null;
        if (legacy) {
            employee = PayrollEmployeeSnapshot.from(record.getEmployee());
        }
        String filename = "payslip-" + YearMonth.from(record.getPeriodStart()) + "-" + record.getId() + ".pdf";
        return new Download(filename, pdfRenderer.render(record, employee, legacy));
    }

    public record Download(String filename, byte[] content) {
    }
}
