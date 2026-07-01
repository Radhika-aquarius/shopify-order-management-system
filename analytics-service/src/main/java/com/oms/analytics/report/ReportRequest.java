package com.oms.analytics.report;

import java.time.Instant;

/** Builder pattern for assembling a report request. */
public class ReportRequest {

    private final Instant from;
    private final Instant to;
    private final Format format;

    public enum Format { CSV, JSON }

    private ReportRequest(Builder b) {
        this.from = b.from;
        this.to = b.to;
        this.format = b.format;
    }

    public Instant from() { return from; }
    public Instant to() { return to; }
    public Format format() { return format; }

    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private Instant from = Instant.now().minusSeconds(30L * 24 * 3600);
        private Instant to = Instant.now();
        private Format format = Format.JSON;

        public Builder from(Instant from) { this.from = from; return this; }
        public Builder to(Instant to) { this.to = to; return this; }
        public Builder format(Format format) { this.format = format; return this; }
        public ReportRequest build() { return new ReportRequest(this); }
    }
}
