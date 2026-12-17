package com.hrms_backend.Controller;

import com.hrms_backend.DTO.ReportQuery;
import com.hrms_backend.DTO.ReportRows.Row;
import com.hrms_backend.Service.ReportService;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.web.PagedModel;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/hr/reports")
public class HRReportController {

    private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final ReportService reports;

    public HRReportController(ReportService reports) {
        this.reports = reports;
    }

    @GetMapping("/{report}")
    public ResponseEntity<PagedModel<? extends Row>> report(@PathVariable String report,
                                                            @ParameterObject @ModelAttribute ReportQuery query) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new PagedModel<>(reports.getReport(report, query)));
    }

    @GetMapping("/{report}/export")
    @ApiResponse(responseCode = "200", description = "UTF-8 CSV report attachment",
            content = @Content(mediaType = "text/csv", schema = @Schema(type = "string", format = "binary")))
    public ResponseEntity<byte[]> export(@PathVariable String report,
                                         @ParameterObject @ModelAttribute ReportQuery query) {
        byte[] csv = reports.exportCsv(report, query);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(report + ".csv").build().toString())
                .body(csv);
    }
}
