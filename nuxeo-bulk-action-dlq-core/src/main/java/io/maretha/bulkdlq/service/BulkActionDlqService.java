/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.service;

import java.util.Map;

import org.nuxeo.ecm.core.api.CoreSession;
import org.nuxeo.ecm.core.api.DocumentModel;
import org.nuxeo.ecm.core.bulk.message.BulkStatus;

import io.maretha.bulkdlq.model.RerunPreview;
import io.maretha.bulkdlq.model.RerunRequest;
import io.maretha.bulkdlq.model.RerunResult;

/**
 * Core service for capturing Bulk Action failures as {@code BulkActionDLQ} documents,
 * triaging them, safely re-triggering bulk actions with linked lineage, and reporting stats.
 */
public interface BulkActionDlqService {

    /**
     * Captures a failed/aborted/stalled bulk action status as a durable {@code BulkActionDLQ} document.
     *
     * @param status final or stalled {@link BulkStatus}
     * @param dlqState normalized DLQ state ({@code COMPLETED_WITH_ERRORS}, {@code ABORTED}, {@code STALLED}, {@code QUERY_LIMIT_REACHED})
     * @param parentDlqId optional UUID of parent {@code BulkActionDLQ} when this failure came from a retry
     * @return created or deduplicated {@code BulkActionDLQ} document ID, or {@code null} if skipped/rate-limited
     */
    String captureFailure(BulkStatus status, String dlqState, String parentDlqId);

    /**
     * Auto-resolves a parent {@code BulkActionDLQ} document when its tracked retry completes cleanly.
     */
    void recordRetrySuccess(String parentDlqId, BulkStatus retryStatus);

    /**
     * Performs a dry-run preview (count estimate, sample docs, destructive/exclusive/replayable warnings).
     */
    RerunPreview previewRerun(CoreSession session, String dlqDocId, RerunRequest request);

    /**
     * Re-triggers a bulk action from the given {@code BulkActionDLQ} document with full security & audit checks.
     */
    RerunResult rerun(CoreSession session, String dlqDocId, RerunRequest request);

    /**
     * Updates triage status, assignee, severity, and resolution notes on a {@code BulkActionDLQ} document.
     */
    DocumentModel triage(CoreSession session, String dlqDocId, String triageStatus, String assignedTo, String severity,
            String resolutionNotes);

    /**
     * Queries live {@link BulkStatus} for the document's {@code dlq:lastRetryCommandId} and syncs state.
     */
    Map<String, Object> refreshRetryStatus(CoreSession session, String dlqDocId);

    /**
     * Computes aggregate KPI stats for the Administration dashboard.
     */
    Map<String, Object> getStats(CoreSession session);

    /**
     * Purges expired {@code BulkActionDLQ} documents per configured retention TTLs.
     */
    long purgeExpired(CoreSession session);
}
