package com.hrms_backend.Controller;

import com.hrms_backend.DTO.PayrollRes;
import com.hrms_backend.Service.PayrollService;
import org.springframework.data.web.PagedModel;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

@RestController
@RequestMapping("/payroll")
public class PayrollController {

    private final PayrollService payrollService;

    public PayrollController(PayrollService payrollService) {
        this.payrollService = payrollService;
    }

    @GetMapping("/my")
    public PagedModel<PayrollRes> getMine(Principal principal,
                                        @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "20") int size) {
        return new PagedModel<>(payrollService.getMine(principal.getName(), page, size));
    }
}
