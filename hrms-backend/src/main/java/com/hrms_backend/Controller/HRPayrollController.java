package com.hrms_backend.Controller;

import com.hrms_backend.DTO.PayrollAmountsReq;
import com.hrms_backend.DTO.PayrollReq;
import com.hrms_backend.DTO.PayrollRes;
import com.hrms_backend.Entity.PayrollStatus;
import com.hrms_backend.Service.PayrollService;
import jakarta.validation.Valid;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.security.Principal;

@RestController
@RequestMapping("/hr/payroll")
public class HRPayrollController {

    private final PayrollService payrollService;

    public HRPayrollController(PayrollService payrollService) {
        this.payrollService = payrollService;
    }

    @PostMapping("/preview")
    public PayrollRes.Amounts preview(@Valid @RequestBody PayrollReq request) {
        return payrollService.preview(request);
    }

    @PostMapping
    public ResponseEntity<PayrollRes> create(@Valid @RequestBody PayrollReq request) {
        PayrollRes payroll = payrollService.create(request);
        return ResponseEntity.created(URI.create("/hr/payroll/" + payroll.id())).body(payroll);
    }

    @GetMapping
    public PagedModel<PayrollRes> list(@RequestParam int year, @RequestParam int month,
                                       @RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "20") int size) {
        return new PagedModel<>(payrollService.list(year, month, page, size));
    }

    @GetMapping("/{id}")
    public PayrollRes get(@PathVariable Long id) {
        return payrollService.get(id);
    }

    @PutMapping("/{id}/amounts")
    public PayrollRes updateAmounts(@PathVariable Long id, @Valid @RequestBody PayrollAmountsReq request) {
        return payrollService.updateAmounts(id, request);
    }

    @PostMapping("/{id}/review")
    public PayrollRes review(@PathVariable Long id, Principal principal) {
        return payrollService.advance(id, PayrollStatus.REVIEWED, principal.getName());
    }

    @PostMapping("/{id}/approve")
    public PayrollRes approve(@PathVariable Long id, Principal principal) {
        return payrollService.advance(id, PayrollStatus.APPROVED, principal.getName());
    }

    @PostMapping("/{id}/finalize")
    public PayrollRes finalizePayroll(@PathVariable Long id, Principal principal) {
        return payrollService.advance(id, PayrollStatus.FINALIZED, principal.getName());
    }

    @PostMapping("/{id}/simulate-payment")
    public PayrollRes simulatePayment(@PathVariable Long id, Principal principal) {
        return payrollService.simulatePayment(id, principal.getName());
    }
}
