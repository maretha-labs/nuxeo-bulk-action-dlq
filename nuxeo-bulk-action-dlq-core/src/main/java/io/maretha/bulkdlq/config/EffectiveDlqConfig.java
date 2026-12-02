/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.config;

import static io.maretha.bulkdlq.config.BulkDlqConfigDefaults.*;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.maretha.bulkdlq.BulkActionDlqConstants;

/**
 * Immutable snapshot of the resolved BulkActionDLQ configuration across nuxeo.conf,
 * the hidden BulkActionDLQConfig document, and built-in defaults.
 */
public final class EffectiveDlqConfig {

    private final ConfigPrecedence precedence;
    private final String configDocId;
    private final String configDocPath;
    private final Map<String, ResolvedConfigField<?>> fields;

    public EffectiveDlqConfig(ConfigPrecedence precedence, String configDocId, String configDocPath,
            Map<String, ResolvedConfigField<?>> fields) {
        this.precedence = precedence;
        this.configDocId = configDocId;
        this.configDocPath = configDocPath;
        this.fields = Collections.unmodifiableMap(new LinkedHashMap<>(fields));
    }

    public ConfigPrecedence getPrecedence() {
        return precedence;
    }

    public String getConfigDocId() {
        return configDocId;
    }

    public String getConfigDocPath() {
        return configDocPath;
    }

    public Map<String, ResolvedConfigField<?>> getFields() {
        return fields;
    }

    @SuppressWarnings("unchecked")
    public <T> ResolvedConfigField<T> getField(String key) {
        return (ResolvedConfigField<T>) fields.get(key);
    }

    private boolean boolVal(String key, boolean fallback) {
        ResolvedConfigField<Boolean> f = getField(key);
        return f != null && f.getEffectiveValue() != null ? f.getEffectiveValue() : fallback;
    }

    private int intVal(String key, int fallback) {
        ResolvedConfigField<Integer> f = getField(key);
        return f != null && f.getEffectiveValue() != null ? f.getEffectiveValue() : fallback;
    }

    private long longVal(String key, long fallback) {
        ResolvedConfigField<Long> f = getField(key);
        return f != null && f.getEffectiveValue() != null ? f.getEffectiveValue() : fallback;
    }

    private String strVal(String key, String fallback) {
        ResolvedConfigField<String> f = getField(key);
        return f != null && f.getEffectiveValue() != null ? f.getEffectiveValue() : fallback;
    }

    private List<String> listVal(String key, List<String> fallback) {
        ResolvedConfigField<List<String>> f = getField(key);
        return f != null && f.getEffectiveValue() != null ? f.getEffectiveValue() : fallback;
    }

    public boolean isEnabled() {
        return boolVal(KEY_ENABLED, DEFAULT_ENABLED);
    }

    public boolean isCaptureAborted() {
        return boolVal(KEY_CAPTURE_ABORTED, DEFAULT_CAPTURE_ABORTED);
    }

    public boolean isCaptureStalled() {
        return boolVal(KEY_CAPTURE_STALLED, DEFAULT_CAPTURE_STALLED);
    }

    public int getStallThresholdMinutes() {
        return Math.max(1, intVal(KEY_STALL_THRESHOLD_MINUTES, DEFAULT_STALL_THRESHOLD_MINUTES));
    }

    public boolean isCaptureQueryLimitReached() {
        return boolVal(KEY_CAPTURE_QUERY_LIMIT_REACHED, DEFAULT_CAPTURE_QUERY_LIMIT_REACHED);
    }

    public String getStorageMode() {
        String mode = strVal(KEY_STORAGE_MODE, DEFAULT_STORAGE_MODE);
        if (BulkActionDlqConstants.STORAGE_BLOB.equalsIgnoreCase(mode)) {
            return BulkActionDlqConstants.STORAGE_BLOB;
        }
        if (BulkActionDlqConstants.STORAGE_TEXT.equalsIgnoreCase(mode)) {
            return BulkActionDlqConstants.STORAGE_TEXT;
        }
        return BulkActionDlqConstants.STORAGE_BOTH;
    }

    public boolean isAttachJsonReport() {
        return boolVal(KEY_ATTACH_JSON_REPORT, DEFAULT_ATTACH_JSON_REPORT);
    }

    public List<String> getExcludedActions() {
        return listVal(KEY_EXCLUDED_ACTIONS, DEFAULT_EXCLUDED_ACTIONS);
    }

    public List<String> getDestructiveActions() {
        return listVal(KEY_DESTRUCTIVE_ACTIONS, DEFAULT_DESTRUCTIVE_ACTIONS);
    }

    public int getMaxErrorDeltasPerCommand() {
        return Math.max(1, intVal(KEY_MAX_ERROR_DELTAS, DEFAULT_MAX_ERROR_DELTAS));
    }

    public int getMaxInlineTextBytes() {
        return Math.max(1024, intVal(KEY_MAX_INLINE_TEXT_BYTES, DEFAULT_MAX_INLINE_TEXT_BYTES));
    }

    public long getMaxBlobSizeBytes() {
        return Math.max(4096L, longVal(KEY_MAX_BLOB_SIZE_BYTES, DEFAULT_MAX_BLOB_SIZE_BYTES));
    }

    public int getKvTtlDays() {
        return Math.max(1, intVal(KEY_KV_TTL_DAYS, DEFAULT_KV_TTL_DAYS));
    }

    public int getRateLimitMaxPerActionPerHour() {
        return Math.max(0, intVal(KEY_RATE_LIMIT_PER_HOUR, DEFAULT_RATE_LIMIT_PER_HOUR));
    }

    public int getDedupWindowMinutes() {
        return Math.max(0, intVal(KEY_DEDUP_WINDOW_MINUTES, DEFAULT_DEDUP_WINDOW_MINUTES));
    }

    public int getRetentionResolvedDays() {
        return Math.max(0, intVal(KEY_RETENTION_RESOLVED_DAYS, DEFAULT_RETENTION_RESOLVED_DAYS));
    }

    public int getRetentionOpenDays() {
        return Math.max(0, intVal(KEY_RETENTION_OPEN_DAYS, DEFAULT_RETENTION_OPEN_DAYS));
    }

    public String getRedactKeyPatterns() {
        return strVal(KEY_REDACT_KEY_PATTERNS, DEFAULT_REDACT_KEY_PATTERNS);
    }

    public boolean isLogCollectorEnabled() {
        return boolVal(KEY_LOG_COLLECTOR_ENABLED, DEFAULT_LOG_COLLECTOR_ENABLED);
    }

    public String getWebhookUrl() {
        return strVal(KEY_WEBHOOK_URL, DEFAULT_WEBHOOK_URL);
    }

    public String getWebhookMinSeverity() {
        return strVal(KEY_WEBHOOK_MIN_SEVERITY, DEFAULT_WEBHOOK_MIN_SEVERITY);
    }

    public Map<String, Object> toApiMap() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("precedence", precedence.getValue());
        out.put("precedenceConfKey", CONF_PRECEDENCE);
        out.put("configDocId", configDocId);
        out.put("configDocPath", configDocPath);
        long conflictCount = fields.values().stream().filter(ResolvedConfigField::hasConflict).count();
        out.put("conflictCount", conflictCount);
        Map<String, Object> fieldsMap = new LinkedHashMap<>();
        for (Map.Entry<String, ResolvedConfigField<?>> entry : fields.entrySet()) {
            fieldsMap.put(entry.getKey(), entry.getValue().toMap());
        }
        out.put("fields", fieldsMap);
        return out;
    }
}
