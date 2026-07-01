package com.oms.analytics.service;

import com.oms.analytics.report.ReportRequest;
import com.oms.analytics.report.ReportResult;
import com.oms.analytics.report.SalesReportGenerator;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;

/**
 * Builds reports off the request thread. When several independent reports are requested they
 * are produced in parallel on a bounded executor and joined -- demonstrating the
 * CompletableFuture/ExecutorService fan-out the design calls for. An S3 upload step would slot
 * in after generation (left as a TODO to avoid an AWS dependency in the scaffold).
 */
@Service
public class ReportService {

    private final SalesReportGenerator salesReport;
    private final ExecutorService executor;

    public ReportService(SalesReportGenerator salesReport, ExecutorService reportExecutor) {
        this.salesReport = salesReport;
        this.executor = reportExecutor;
    }

    public ReportResult sales(ReportRequest request) {
        return salesReport.generate(request);
    }

    /** Generate several reports concurrently and join. */
    public List<ReportResult> batch(List<ReportRequest> requests) {
        List<CompletableFuture<ReportResult>> futures = requests.stream()
                .map(req -> CompletableFuture.supplyAsync(() -> salesReport.generate(req), executor))
                .toList();
        return futures.stream().map(CompletableFuture::join).toList();
        // TODO: upload each ReportResult to S3 (s3Client.putObject(...)) and return signed URLs.
    }
}
