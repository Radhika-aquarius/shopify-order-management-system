package com.oms.analytics.controller;

import com.oms.analytics.report.ReportRequest;
import com.oms.analytics.report.ReportResult;
import com.oms.analytics.service.ReportService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/sales")
    public ResponseEntity<String> sales(
            @RequestParam(defaultValue = "JSON") ReportRequest.Format format) {
        ReportResult result = reportService.sales(
                ReportRequest.builder().format(format).build());
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=" + result.name())
                .contentType(MediaType.parseMediaType(result.contentType()))
                .body(result.body());
    }
}
