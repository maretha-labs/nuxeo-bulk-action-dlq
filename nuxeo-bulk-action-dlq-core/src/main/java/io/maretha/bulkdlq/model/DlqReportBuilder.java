/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.model;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;
import org.nuxeo.ecm.core.api.Blob;
import org.nuxeo.ecm.core.api.Blobs;
import org.nuxeo.ecm.core.bulk.message.BulkCommand;
import org.nuxeo.ecm.core.bulk.message.BulkStatus;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import io.maretha.bulkdlq.classifier.FailureClassification;

/**
 * Generates human-readable text summaries, per-bucket error logs, the primary {@code file:content}
 * diagnostic {@code .log} blob, and an optional machine-readable {@code .json} report blob.
 */
public final class DlqReportBuilder {

    private static final ObjectMapper MAPPER = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    private DlqReportBuilder() {
        // Utility
    }

    public static String buildMetricsSummaryText(BulkStatus status, BulkCommand command, DlqMetricsCalculator metrics,
            String dlqState, FailureClassification classification, String nodeId, int maxBytes) {
        StringBuilder sb = new StringBuilder(2048);
        sb.append("=== BULK ACTION DLQ SUMMARY ===\n");
        sb.append("Command ID      : ").append(status.getId()).append('\n');
        sb.append("Action          : ").append(StringUtils.defaultString(status.getAction(), "unknown")).append('\n');
        sb.append("Failure State   : ").append(dlqState).append(" (raw=").append(status.getState()).append(")\n");
        sb.append("Category        : ").append(classification.failureCategory()).append('\n');
        sb.append("Severity        : ").append(classification.severity()).append('\n');
        sb.append("User            : ").append(StringUtils.defaultString(status.getUsername(), "system")).append('\n');
        sb.append("Repository      : ").append(command != null ? StringUtils.defaultString(command.getRepository(), "default") : "unknown").append('\n');
        sb.append("Node ID         : ").append(StringUtils.defaultString(nodeId, "unknown")).append('\n');
        sb.append('\n');
        sb.append("=== COUNTS & RATES ===\n");
        sb.append("Total Scrolled  : ").append(metrics.getTotal()).append('\n');
        sb.append("Processed       : ").append(metrics.getProcessed()).append('\n');
        sb.append("Succeeded       : ").append(metrics.getSucceededCount()).append('\n');
        sb.append("Errors          : ").append(metrics.getErrorCount())
          .append(" (").append(metrics.getErrorRatePercent()).append("%)\n");
        sb.append("Skipped         : ").append(metrics.getSkipCount()).append('\n');
        sb.append("Error Code      : ").append(status.getErrorCode()).append('\n');
        sb.append("Query Limit Hit : ").append(status.isQueryLimitReached()).append('\n');
        sb.append('\n');
        sb.append("=== TIMINGS & THROUGHPUT ===\n");
        sb.append("Submit Time     : ").append(fmtInstant(status.getSubmitTime())).append('\n');
        sb.append("Scroll Start    : ").append(fmtInstant(status.getScrollStartTime())).append('\n');
        sb.append("Scroll End      : ").append(fmtInstant(status.getScrollEndTime())).append('\n');
        sb.append("Proc Start      : ").append(fmtInstant(status.getProcessingStartTime())).append('\n');
        sb.append("Proc End        : ").append(fmtInstant(status.getProcessingEndTime())).append('\n');
        sb.append("Completed Time  : ").append(fmtInstant(status.getCompletedTime())).append('\n');
        sb.append("Queue Wait      : ").append(fmtDuration(metrics.getQueueWaitMillis())).append('\n');
        sb.append("Scroll Duration : ").append(fmtDuration(metrics.getScrollDurationMillis())).append('\n');
        sb.append("Wall Processing : ").append(fmtDuration(metrics.getWallClockProcessingMillis())).append('\n');
        sb.append("Worker CPU Time : ").append(fmtDuration(metrics.getProcessingDurationMillis())).append('\n');
        sb.append("Total Duration  : ").append(fmtDuration(metrics.getTotalDurationMillis())).append('\n');
        sb.append("Throughput      : ").append(metrics.getThroughputDocsPerSec()).append(" docs/s\n");
        sb.append("Concurrency     : ").append(metrics.getEffectiveConcurrency()).append("x\n");
        if (StringUtils.isNotBlank(status.getErrorMessage())) {
            sb.append('\n');
            sb.append("=== PRIMARY ERROR ===\n");
            sb.append(status.getErrorMessage()).append('\n');
        }
        return truncateUtf8(sb.toString(), maxBytes, "\n... [truncated — see file:content for full report]");
    }

    public static String buildErrorDetailsText(BulkStatus status, List<CapturedErrorDelta> deltas, int maxBytes) {
        StringBuilder sb = new StringBuilder();
        if (deltas != null && !deltas.isEmpty()) {
            sb.append("Captured ").append(deltas.size()).append(" error delta(s) from bulk/status:\n\n");
            int idx = 1;
            for (CapturedErrorDelta d : deltas) {
                sb.append('#').append(idx++).append(" [")
                  .append(Instant.ofEpochMilli(d.getTimestampMillis()))
                  .append("] code=").append(d.getErrorCode())
                  .append(" errors=").append(d.getErrorCount())
                  .append(" processed=").append(d.getProcessed())
                  .append(" skipped=").append(d.getSkipCount())
                  .append("\n   ").append(StringUtils.defaultString(d.getErrorMessage(), "(no error message)"))
                  .append('\n');
            }
        } else if (StringUtils.isNotBlank(status.getErrorMessage())) {
            sb.append("Primary BulkStatus error [code=").append(status.getErrorCode())
              .append(", count=").append(status.getErrorCount()).append("]:\n")
              .append(status.getErrorMessage()).append('\n');
        } else {
            sb.append("No individual error deltas recorded (state=").append(status.getState()).append(").\n");
        }
        return truncateUtf8(sb.toString(), maxBytes, "\n... [truncated — see file:content for all error deltas]");
    }

    public static Blob buildDiagnosticLogBlob(BulkStatus status, BulkCommand command, DlqMetricsCalculator metrics,
            String dlqState, FailureClassification classification, String redactedParamsJson, String redactedResultJson,
            List<CapturedErrorDelta> deltas, String logExcerpt, String streamHealthJson, String nodeId,
            long maxBlobSizeBytes) {
        StringBuilder sb = new StringBuilder(8192);
        sb.append(buildMetricsSummaryText(status, command, metrics, dlqState, classification, nodeId,
                Integer.MAX_VALUE));
        sb.append("\n=== RECOMMENDED NEXT STEPS ===\n");
        sb.append(classification.recommendedNextSteps()).append('\n');

        sb.append("\n=== COMMAND CONFIGURATION ===\n");
        if (command != null) {
            sb.append("Scroller        : ").append(StringUtils.defaultString(command.getScroller(), "(default)")).append('\n');
            sb.append("Generic Scroller: ").append(command.useGenericScroller()).append('\n');
            sb.append("External Scroll : ").append(command.useExternalScroller()).append('\n');
            sb.append("Bucket Size     : ").append(command.getBucketSize()).append('\n');
            sb.append("Batch Size      : ").append(command.getBatchSize()).append('\n');
            sb.append("Batch Timeout   : ").append(command.getBatchTransactionTimeout().toSeconds()).append("s\n");
            sb.append("Query Limit     : ").append(command.getQueryLimit()).append('\n');
            sb.append("Seq Scroll      : ").append(command.getSequentialScroll()).append('\n');
            sb.append("Seq Processing  : ").append(command.getSequentialProcessing()).append('\n');
            sb.append("Exclusive       : ").append(command.getExclusive()).append('\n');
            sb.append("Query           : ").append(StringUtils.defaultString(command.getQuery(), "(null)")).append('\n');
        } else {
            sb.append("(BulkCommand unavailable — expired or purged before capture)\n");
        }
        sb.append("Parameters JSON :\n").append(StringUtils.defaultIfBlank(redactedParamsJson, "{}")).append('\n');
        sb.append("\n=== BULK STATUS RESULT MAP ===\n");
        sb.append(StringUtils.defaultIfBlank(redactedResultJson, "{}")).append('\n');

        sb.append("\n=== CAPTURED ERROR DELTAS ===\n");
        sb.append(buildErrorDetailsText(status, deltas, Integer.MAX_VALUE));

        if (StringUtils.isNotBlank(logExcerpt)) {
            sb.append("\n=== CORRELATED SERVER LOG EXCERPT ===\n");
            sb.append(logExcerpt).append('\n');
        }
        if (StringUtils.isNotBlank(streamHealthJson)) {
            sb.append("\n=== CLUSTER STREAM HEALTH SNAPSHOT ===\n");
            sb.append(streamHealthJson).append('\n');
        }

        int cap = (int) Math.min(Integer.MAX_VALUE, Math.max(4096L, maxBlobSizeBytes));
        String content = truncateUtf8(sb.toString(), cap, "\n... [report capped at maxBlobSizeBytes]\n");
        String safeAction = sanitizeFilename(StringUtils.defaultIfBlank(status.getAction(), "bulk"));
        String filename = "bulk-dlq-" + safeAction + "-" + sanitizeFilename(status.getId()) + ".log";
        Blob blob = Blobs.createBlob(content, "text/plain", UTF_8.name(), filename);
        blob.setFilename(filename);
        return blob;
    }

    public static Blob buildJsonReportBlob(BulkStatus status, BulkCommand command, DlqMetricsCalculator metrics,
            String dlqState, FailureClassification classification, Map<String, Object> redactedParams,
            Map<String, Object> redactedResult, List<CapturedErrorDelta> deltas, String logExcerpt, String nodeId) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("commandId", status.getId());
        root.put("action", status.getAction());
        root.put("dlqState", dlqState);
        root.put("rawState", status.getState() != null ? status.getState().name() : null);
        root.put("username", status.getUsername());
        root.put("nodeId", nodeId);
        root.put("classification", Map.of(
                "category", classification.failureCategory(),
                "severity", classification.severity(),
                "errorSignature", classification.errorSignature(),
                "recommendedNextSteps", classification.recommendedNextSteps()));

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("total", metrics.getTotal());
        m.put("processed", metrics.getProcessed());
        m.put("succeeded", metrics.getSucceededCount());
        m.put("errorCount", metrics.getErrorCount());
        m.put("errorCode", status.getErrorCode());
        m.put("errorMessage", status.getErrorMessage());
        m.put("skipCount", metrics.getSkipCount());
        m.put("errorRatePercent", metrics.getErrorRatePercent());
        m.put("queryLimitReached", status.isQueryLimitReached());
        m.put("submitTime", fmtInstant(status.getSubmitTime()));
        m.put("scrollStartTime", fmtInstant(status.getScrollStartTime()));
        m.put("scrollEndTime", fmtInstant(status.getScrollEndTime()));
        m.put("processingStartTime", fmtInstant(status.getProcessingStartTime()));
        m.put("processingEndTime", fmtInstant(status.getProcessingEndTime()));
        m.put("completedTime", fmtInstant(status.getCompletedTime()));
        m.put("queueWaitMillis", metrics.getQueueWaitMillis());
        m.put("scrollDurationMillis", metrics.getScrollDurationMillis());
        m.put("wallClockProcessingMillis", metrics.getWallClockProcessingMillis());
        m.put("processingDurationMillis", metrics.getProcessingDurationMillis());
        m.put("totalDurationMillis", metrics.getTotalDurationMillis());
        m.put("throughputDocsPerSec", metrics.getThroughputDocsPerSec());
        m.put("effectiveConcurrency", metrics.getEffectiveConcurrency());
        root.put("metrics", m);

        if (command != null) {
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("repository", command.getRepository());
            c.put("query", command.getQuery());
            c.put("queryLimit", command.getQueryLimit());
            c.put("scroller", command.getScroller());
            c.put("genericScroller", command.useGenericScroller());
            c.put("externalScroller", command.useExternalScroller());
            c.put("bucketSize", command.getBucketSize());
            c.put("batchSize", command.getBatchSize());
            c.put("batchTransactionTimeoutSeconds", command.getBatchTransactionTimeout().toSeconds());
            c.put("sequentialScroll", command.getSequentialScroll());
            c.put("sequentialProcessing", command.getSequentialProcessing());
            c.put("exclusive", command.getExclusive());
            c.put("params", redactedParams);
            root.put("command", c);
        }
        root.put("result", redactedResult);
        root.put("errorDeltas", deltas != null ? deltas : List.of());
        if (StringUtils.isNotBlank(logExcerpt)) {
            root.put("logExcerpt", logExcerpt);
        }

        String json;
        try {
            json = MAPPER.writeValueAsString(root);
        } catch (JsonProcessingException e) {
            json = "{\"error\":\"Failed to serialize DLQ JSON report\"}";
        }
        String safeAction = sanitizeFilename(StringUtils.defaultIfBlank(status.getAction(), "bulk"));
        String filename = "bulk-dlq-" + safeAction + "-" + sanitizeFilename(status.getId()) + ".json";
        Blob blob = Blobs.createBlob(json, "application/json", UTF_8.name(), filename);
        blob.setFilename(filename);
        return blob;
    }

    public static String truncateUtf8(String text, int maxBytes, String suffix) {
        if (text == null) {
            return null;
        }
        byte[] bytes = text.getBytes(UTF_8);
        if (bytes.length <= maxBytes) {
            return text;
        }
        String sfx = suffix == null ? "" : suffix;
        int targetLen = Math.max(0, maxBytes - sfx.getBytes(UTF_8).length);
        // Safe char-boundary truncation
        int end = Math.min(text.length(), targetLen);
        while (end > 0 && text.substring(0, end).getBytes(UTF_8).length > targetLen) {
            end -= Math.max(1, (text.substring(0, end).getBytes(UTF_8).length - targetLen) / 2);
        }
        return text.substring(0, Math.max(0, end)) + sfx;
    }

    private static String fmtInstant(Instant instant) {
        return instant == null ? "n/a" : instant.toString();
    }

    private static String fmtDuration(long millis) {
        if (millis < 1000) {
            return millis + " ms";
        }
        double sec = millis / 1000.0;
        if (sec < 60.0) {
            return String.format("%.2f s (%d ms)", sec, millis);
        }
        long mins = millis / 60_000;
        double remSec = (millis % 60_000) / 1000.0;
        return String.format("%dm %.1fs (%d ms)", mins, remSec, millis);
    }

    private static String sanitizeFilename(String raw) {
        if (raw == null) {
            return "unknown";
        }
        return raw.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}
