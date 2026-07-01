package com.oms.analytics.report;

import com.oms.analytics.entity.SalesRecord;
import com.oms.analytics.repository.SalesRecordRepository;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class SalesReportGenerator extends ReportGenerator<List<SalesRecord>> {

    private final SalesRecordRepository repo;

    public SalesReportGenerator(SalesRecordRepository repo) { this.repo = repo; }

    @Override protected String name() { return "sales-report"; }

    @Override
    protected List<SalesRecord> fetch(ReportRequest request) {
        return repo.findByOccurredAtBetween(request.from(), request.to());
    }

    @Override
    protected Object aggregate(List<SalesRecord> data) {
        BigDecimal total = data.stream()
                .map(SalesRecord::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Summary(data.size(), total, data);
    }

    @Override
    protected String renderCsv(Object aggregated) {
        Summary s = (Summary) aggregated;
        StringBuilder sb = new StringBuilder("order_number,amount,currency,occurred_at\n");
        for (SalesRecord r : s.records()) {
            sb.append(r.getOrderNumber()).append(',')
              .append(r.getAmount()).append(',')
              .append(r.getCurrency()).append(',')
              .append(r.getOccurredAt()).append('\n');
        }
        sb.append("TOTAL,").append(s.total()).append(",,\n");
        return sb.toString();
    }

    @Override
    protected String renderJson(Object aggregated) {
        Summary s = (Summary) aggregated;
        return "{\"orderCount\":" + s.count() + ",\"totalRevenue\":" + s.total() + "}";
    }

    public record Summary(long count, BigDecimal total, List<SalesRecord> records) {}
}
