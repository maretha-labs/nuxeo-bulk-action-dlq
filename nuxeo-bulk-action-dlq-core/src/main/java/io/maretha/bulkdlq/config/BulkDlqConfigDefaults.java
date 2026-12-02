/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.config;

import java.util.List;

import io.maretha.bulkdlq.BulkActionDlqConstants;

/**
 * Property keys, document xpaths, and Layer-3 built-in defaults for BulkActionDLQ configuration.
 */
public final class BulkDlqConfigDefaults {

    // Precedence switch (nuxeo.conf ONLY - never writable from document)
    public static final String CONF_PRECEDENCE = "nuxeo.bulk.dlq.config.precedence";

    // Optional webhook bearer/secret token (nuxeo.conf ONLY - never stored in repo)
    public static final String CONF_WEBHOOK_SECRET = "nuxeo.bulk.dlq.webhook.secret";

    // Configurable setting keys (canonical API field names)
    public static final String KEY_ENABLED = "enabled";
    public static final String KEY_CAPTURE_ABORTED = "captureAborted";
    public static final String KEY_CAPTURE_STALLED = "captureStalled";
    public static final String KEY_STALL_THRESHOLD_MINUTES = "stallThresholdMinutes";
    public static final String KEY_CAPTURE_QUERY_LIMIT_REACHED = "captureQueryLimitReached";
    public static final String KEY_STORAGE_MODE = "storageMode";
    public static final String KEY_ATTACH_JSON_REPORT = "attachJsonReport";
    public static final String KEY_EXCLUDED_ACTIONS = "excludedActions";
    public static final String KEY_DESTRUCTIVE_ACTIONS = "destructiveActions";
    public static final String KEY_MAX_ERROR_DELTAS = "maxErrorDeltasPerCommand";
    public static final String KEY_MAX_INLINE_TEXT_BYTES = "maxInlineTextBytes";
    public static final String KEY_MAX_BLOB_SIZE_BYTES = "maxBlobSizeBytes";
    public static final String KEY_KV_TTL_DAYS = "kvTtlDays";
    public static final String KEY_RATE_LIMIT_PER_HOUR = "rateLimitMaxPerActionPerHour";
    public static final String KEY_DEDUP_WINDOW_MINUTES = "dedupWindowMinutes";
    public static final String KEY_RETENTION_RESOLVED_DAYS = "retentionResolvedDays";
    public static final String KEY_RETENTION_OPEN_DAYS = "retentionOpenDays";
    public static final String KEY_REDACT_KEY_PATTERNS = "redactKeyPatterns";
    public static final String KEY_LOG_COLLECTOR_ENABLED = "logCollectorEnabled";
    public static final String KEY_WEBHOOK_URL = "webhookUrl";
    public static final String KEY_WEBHOOK_MIN_SEVERITY = "webhookMinSeverity";

    // nuxeo.conf property keys
    public static final String CONF_ENABLED = "nuxeo.bulk.dlq.enabled";
    public static final String CONF_CAPTURE_ABORTED = "nuxeo.bulk.dlq.captureAborted";
    public static final String CONF_CAPTURE_STALLED = "nuxeo.bulk.dlq.captureStalled";
    public static final String CONF_STALL_THRESHOLD_MINUTES = "nuxeo.bulk.dlq.stallThresholdMinutes";
    public static final String CONF_CAPTURE_QUERY_LIMIT_REACHED = "nuxeo.bulk.dlq.captureQueryLimitReached";
    public static final String CONF_STORAGE_MODE = "nuxeo.bulk.dlq.storageMode";
    public static final String CONF_ATTACH_JSON_REPORT = "nuxeo.bulk.dlq.attachJsonReport";
    public static final String CONF_EXCLUDED_ACTIONS = "nuxeo.bulk.dlq.excludedActions";
    public static final String CONF_DESTRUCTIVE_ACTIONS = "nuxeo.bulk.dlq.destructiveActions";
    public static final String CONF_MAX_ERROR_DELTAS = "nuxeo.bulk.dlq.maxErrorDeltasPerCommand";
    public static final String CONF_MAX_INLINE_TEXT_BYTES = "nuxeo.bulk.dlq.maxInlineTextBytes";
    public static final String CONF_MAX_BLOB_SIZE_BYTES = "nuxeo.bulk.dlq.maxBlobSizeBytes";
    public static final String CONF_KV_TTL_DAYS = "nuxeo.bulk.dlq.kvTtlDays";
    public static final String CONF_RATE_LIMIT_PER_HOUR = "nuxeo.bulk.dlq.rateLimitMaxPerActionPerHour";
    public static final String CONF_DEDUP_WINDOW_MINUTES = "nuxeo.bulk.dlq.dedupWindowMinutes";
    public static final String CONF_RETENTION_RESOLVED_DAYS = "nuxeo.bulk.dlq.retention.resolvedDays";
    public static final String CONF_RETENTION_OPEN_DAYS = "nuxeo.bulk.dlq.retention.openDays";
    public static final String CONF_REDACT_KEY_PATTERNS = "nuxeo.bulk.dlq.redactKeyPatterns";
    public static final String CONF_LOG_COLLECTOR_ENABLED = "nuxeo.bulk.dlq.logCollector.enabled";
    public static final String CONF_WEBHOOK_URL = "nuxeo.bulk.dlq.webhook.url";
    public static final String CONF_WEBHOOK_MIN_SEVERITY = "nuxeo.bulk.dlq.webhook.minSeverity";

    // Document xpaths (bulk_action_dlq_config schema, prefix dlqcfg)
    public static final String XPATH_ENABLED = "dlqcfg:enabled";
    public static final String XPATH_CAPTURE_ABORTED = "dlqcfg:captureAborted";
    public static final String XPATH_CAPTURE_STALLED = "dlqcfg:captureStalled";
    public static final String XPATH_STALL_THRESHOLD_MINUTES = "dlqcfg:stallThresholdMinutes";
    public static final String XPATH_CAPTURE_QUERY_LIMIT_REACHED = "dlqcfg:captureQueryLimitReached";
    public static final String XPATH_STORAGE_MODE = "dlqcfg:storageMode";
    public static final String XPATH_ATTACH_JSON_REPORT = "dlqcfg:attachJsonReport";
    public static final String XPATH_EXCLUDED_ACTIONS = "dlqcfg:excludedActions";
    public static final String XPATH_DESTRUCTIVE_ACTIONS = "dlqcfg:destructiveActions";
    public static final String XPATH_MAX_ERROR_DELTAS = "dlqcfg:maxErrorDeltasPerCommand";
    public static final String XPATH_MAX_INLINE_TEXT_BYTES = "dlqcfg:maxInlineTextBytes";
    public static final String XPATH_MAX_BLOB_SIZE_BYTES = "dlqcfg:maxBlobSizeBytes";
    public static final String XPATH_KV_TTL_DAYS = "dlqcfg:kvTtlDays";
    public static final String XPATH_RATE_LIMIT_PER_HOUR = "dlqcfg:rateLimitMaxPerActionPerHour";
    public static final String XPATH_DEDUP_WINDOW_MINUTES = "dlqcfg:dedupWindowMinutes";
    public static final String XPATH_RETENTION_RESOLVED_DAYS = "dlqcfg:retentionResolvedDays";
    public static final String XPATH_RETENTION_OPEN_DAYS = "dlqcfg:retentionOpenDays";
    public static final String XPATH_REDACT_KEY_PATTERNS = "dlqcfg:redactKeyPatterns";
    public static final String XPATH_LOG_COLLECTOR_ENABLED = "dlqcfg:logCollectorEnabled";
    public static final String XPATH_WEBHOOK_URL = "dlqcfg:webhookUrl";
    public static final String XPATH_WEBHOOK_MIN_SEVERITY = "dlqcfg:webhookMinSeverity";

    // Built-in safe Layer-3 defaults
    public static final boolean DEFAULT_ENABLED = true;
    public static final boolean DEFAULT_CAPTURE_ABORTED = true;
    public static final boolean DEFAULT_CAPTURE_STALLED = true;
    public static final int DEFAULT_STALL_THRESHOLD_MINUTES = 30;
    public static final boolean DEFAULT_CAPTURE_QUERY_LIMIT_REACHED = false;
    public static final String DEFAULT_STORAGE_MODE = BulkActionDlqConstants.STORAGE_BOTH;
    public static final boolean DEFAULT_ATTACH_JSON_REPORT = true;
    public static final List<String> DEFAULT_EXCLUDED_ACTIONS = List.of("idle");
    public static final List<String> DEFAULT_DESTRUCTIVE_ACTIONS = List.of("trash", "removeProxy", "delete");
    public static final int DEFAULT_MAX_ERROR_DELTAS = 500;
    public static final int DEFAULT_MAX_INLINE_TEXT_BYTES = 65_536;
    public static final long DEFAULT_MAX_BLOB_SIZE_BYTES = 10_485_760L;
    public static final int DEFAULT_KV_TTL_DAYS = 7;
    public static final int DEFAULT_RATE_LIMIT_PER_HOUR = 100;
    public static final int DEFAULT_DEDUP_WINDOW_MINUTES = 0;
    public static final int DEFAULT_RETENTION_RESOLVED_DAYS = 90;
    public static final int DEFAULT_RETENTION_OPEN_DAYS = 365;
    public static final String DEFAULT_REDACT_KEY_PATTERNS = "(?i).*(pass|secret|token|apikey|auth|credential).*";
    public static final boolean DEFAULT_LOG_COLLECTOR_ENABLED = true;
    public static final String DEFAULT_WEBHOOK_URL = "";
    public static final String DEFAULT_WEBHOOK_MIN_SEVERITY = BulkActionDlqConstants.SEVERITY_HIGH;

    private BulkDlqConfigDefaults() {
        // Constants only
    }
}
