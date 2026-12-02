/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.model;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Result of re-triggering a failed Bulk Action from a {@code BulkActionDLQ} document.
 */
public record RerunResult(
        String dlqDocId,
        String newCommandId,
        String action,
        String mode,
        String initialState,
        int retryCount) {

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("dlqDocId", dlqDocId);
        m.put("commandId", newCommandId);
        m.put("action", action);
        m.put("mode", mode);
        m.put("state", initialState);
        m.put("retryCount", retryCount);
        return m;
    }
}
