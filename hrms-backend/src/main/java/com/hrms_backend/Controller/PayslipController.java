package com.hrms_backend.Controller;

import com.hrms_backend.DTO.PayslipRes;
import com.hrms_backend.Service.PayslipService;
import com.hrms_backend.Service.PayslipService.Download;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.data.web.PagedModel;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

@RestController
public class PayslipController {

    private final PayslipService payslipService;

    public PayslipController(PayslipService payslipService) {
        this.payslipService = payslipService;
    }

    @GetMapping("/payslips/my")
    public PagedModel<PayslipRes> history(Principal principal,
                                         @RequestParam(defaultValue = "0") int page,
                                         @RequestParam(defaultValue = "20") int size) {
        return new PagedModel<>(payslipService.getHistory(principal.getName(), page, size));
    }

    @GetMapping("/payslips/my/{payrollId}/download")
    @ApiResponse(responseCode = "200", description = "Employee payslip attachment",
            content = @Content(mediaType = MediaType.APPLICATION_PDF_VALUE, schema = @Schema(type = "string", format = "binary")))
    public ResponseEntity<byte[]> employeeDownload(Principal principal, @PathVariable Long payrollId) {
        return download(payslipService.getOwnPdf(principal.getName(), payrollId));
    }

    @GetMapping("/hr/payslips/{payrollId}/download")
    @ApiResponse(responseCode = "200", description = "Payslip attachment for HR or Admin",
            content = @Content(mediaType = MediaType.APPLICATION_PDF_VALUE, schema = @Schema(type = "string", format = "binary")))
    public ResponseEntity<byte[]> hrDownload(@PathVariable Long payrollId) {
        return download(payslipService.getHrPdf(payrollId));
    }

    private ResponseEntity<byte[]> download(Download file) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentType(MediaType.APPLICATION_PDF)
                .contentLength(file.content().length)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.filename()).build().toString())
                .body(file.content());
    }
}
