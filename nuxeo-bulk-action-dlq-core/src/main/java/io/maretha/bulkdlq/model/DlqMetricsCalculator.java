/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.model;

import java.time.Instant;

import org.nuxeo.ecm.core.bulk.message.BulkStatus;

/**
 * Derives operational KPIs (succeeded count, error rate %, queue/scroll/processing/total durations,
 * effective concurrency, and throughput docs/s) from a Nuxeo {@link BulkStatus}.
 */
public final class DlqMetricsCalculator {

    private final long total;
    private final long processed;
    private final long errorCount;
    private final long skipCount;
    private final long succeededCount;
    private final double errorRatePercent;
    private final long queueWaitMillis;
    private final long scrollDurationMillis;
    private final long wallClockProcessingMillis;
    private final long processingDurationMillis;
    private final long totalDurationMillis;
    private final double throughputDocsPerSec;
    private final double effectiveConcurrency;

    private DlqMetricsCalculator(long total, long processed, long errorCount, long skipCount, long succeededCount,
            double errorRatePercent, long queueWaitMillis, long scrollDurationMillis, long wallClockProcessingMillis,
            long processingDurationMillis, long totalDurationMillis, double throughputDocsPerSec,
            double effectiveConcurrency) {
        this.total = total;
        this.processed = processed;
        this.errorCount = errorCount;
        this.skipCount = skipCount;
        this.succeededCount = succeededCount;
        this.errorRatePercent = errorRatePercent;
        this.queueWaitMillis = queueWaitMillis;
        this.scrollDurationMillis = scrollDurationMillis;
        this.wallClockProcessingMillis = wallClockProcessingMillis;
        this.processingDurationMillis = processingDurationMillis;
        this.totalDurationMillis = totalDurationMillis;
        this.throughputDocsPerSec = throughputDocsPerSec;
        this.effectiveConcurrency = effectiveConcurrency;
    }

    public static DlqMetricsCalculator from(BulkStatus status, Instant fallbackCompletedTime) {
        long total = Math.max(0L, status.getTotal());
        long processed = Math.max(0L, status.getProcessed());
        long errors = Math.max(0L, status.getErrorCount());
        long skipped = Math.max(0L, status.getSkipCount());
        long succeeded = Math.max(0L, processed - errors - skipped);
        long denom = processed > 0 ? processed : (total > 0 ? total : (errors > 0 ? errors : 0));
        double errorRate = denom > 0 ? Math.min(100.0, Math.round((errors * 10000.0) / denom) / 100.0) : 0.0;

        Instant submit = status.getSubmitTime();
        Instant scrollStart = status.getScrollStartTime();
        Instant scrollEnd = status.getScrollEndTime();
        Instant procStart = status.getProcessingStartTime();
        Instant procEnd = status.getProcessingEndTime();
        Instant completed = status.getCompletedTime() != null ? status.getCompletedTime() : fallbackCompletedTime;

        long queueWait = diffMillis(submit, scrollStart);
        long scrollDur = diffMillis(scrollStart, scrollEnd);
        long wallProc = diffMillis(procStart, procEnd != null ? procEnd : completed);
        long accProc = Math.max(0L, status.getProcessingDurationMillis());
        long totalDur = diffMillis(submit, completed);

        double throughput = (totalDur > 0 && processed > 0)
                ? Math.round((processed * 100000.0) / totalDur) / 100.0
                : 0.0;
        double concurrency = (wallProc > 0 && accProc > 0)
                ? Math.round((accProc * 100.0) / wallProc) / 100.0
                : (accProc > 0 ? 1.0 : 0.0);

        return new DlqMetricsCalculator(total, processed, errors, skipped, succeeded, errorRate, queueWait, scrollDur,
                wallProc, accProc, totalDur, throughput, concurrency);
    }

    private static long diffMillis(Instant start, Instant end) {
        if (start == null || end == null) {
            return 0L;
        }
        return Math.max(0L, end.toEpochMilli() - start.toEpochMilli());
    }

    public long getTotal() {
        return total;
    }

    public long getProcessed() {
        return processed;
    }

    public long getErrorCount() {
        return errorCount;
    }

    public long getSkipCount() {
        return skipCount;
    }

    public long getSucceededCount() {
        return succeededCount;
    }

    public double getErrorRatePercent() {
        return errorRatePercent;
    }

    public long getQueueWaitMillis() {
        return queueWaitMillis;
    }

    public long getScrollDurationMillis() {
        return scrollDurationMillis;
    }

    public long getWallClockProcessingMillis() {
        return wallClockProcessingMillis;
    }

    public long getProcessingDurationMillis() {
        return processingDurationMillis;
    }

    public long getTotalDurationMillis() {
        return totalDurationMillis;
    }

    public double getThroughputDocsPerSec() {
        return throughputDocsPerSec;
    }

    public double getEffectiveConcurrency() {
        return effectiveConcurrency;
    }
}
