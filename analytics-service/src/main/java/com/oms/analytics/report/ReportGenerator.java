package com.oms.analytics.report;

/**
 * Template Method: fixes the report-generation skeleton (fetch -> aggregate -> render) and
 * lets each concrete report fill in the steps. New report types subclass without touching
 * the orchestration.
 */
public abstract class ReportGenerator<T> {

    public final ReportResult generate(ReportRequest request) {
        T data = fetch(request);
        Object aggregated = aggregate(data);
        return switch (request.format()) {
            case CSV -> new ReportResult(name() + ".csv", "text/csv", renderCsv(aggregated));
            case JSON -> new ReportResult(name() + ".json", "application/json", renderJson(aggregated));
        };
    }

    protected abstract String name();
    protected abstract T fetch(ReportRequest request);
    protected abstract Object aggregate(T data);
    protected abstract String renderCsv(Object aggregated);
    protected abstract String renderJson(Object aggregated);
}
