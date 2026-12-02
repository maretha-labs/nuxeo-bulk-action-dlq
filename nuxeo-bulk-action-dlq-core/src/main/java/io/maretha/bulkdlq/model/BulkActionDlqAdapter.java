/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.model;

import static io.maretha.bulkdlq.BulkActionDlqConstants.*;

import java.io.Serializable;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Map;

import org.nuxeo.ecm.core.api.Blob;
import org.nuxeo.ecm.core.api.DocumentModel;

/**
 * Strongly-typed DocumentModel adapter for {@code BulkActionDLQ} documents.
 */
public class BulkActionDlqAdapter {

    private final DocumentModel doc;

    public BulkActionDlqAdapter(DocumentModel doc) {
        this.doc = doc;
    }

    public DocumentModel getDocument() {
        return doc;
    }

    public String getId() {
        return doc.getId();
    }

    public String getTitle() {
        return str("dc:title");
    }

    public void setTitle(String title) {
        doc.setPropertyValue("dc:title", title);
    }

    public String getCommandId() { return str(PROP_COMMAND_ID); }
    public void setCommandId(String v) { doc.setPropertyValue(PROP_COMMAND_ID, v); }

    public String getAction() { return str(PROP_ACTION); }
    public void setAction(String v) { doc.setPropertyValue(PROP_ACTION, v); }

    public String getUsername() { return str(PROP_USERNAME); }
    public void setUsername(String v) { doc.setPropertyValue(PROP_USERNAME, v); }

    public String getRepository() { return str(PROP_REPOSITORY); }
    public void setRepository(String v) { doc.setPropertyValue(PROP_REPOSITORY, v); }

    public String getQuery() { return str(PROP_QUERY); }
    public void setQuery(String v) { doc.setPropertyValue(PROP_QUERY, v); }

    public Long getQueryLimit() { return longObj(PROP_QUERY_LIMIT); }
    public void setQueryLimit(Long v) { doc.setPropertyValue(PROP_QUERY_LIMIT, v); }

    public String getScroller() { return str(PROP_SCROLLER); }
    public void setScroller(String v) { doc.setPropertyValue(PROP_SCROLLER, v); }

    public String getScrollerType() { return str(PROP_SCROLLER_TYPE); }
    public void setScrollerType(String v) { doc.setPropertyValue(PROP_SCROLLER_TYPE, v); }

    public int getBucketSize() { return (int) longVal(PROP_BUCKET_SIZE); }
    public void setBucketSize(int v) { doc.setPropertyValue(PROP_BUCKET_SIZE, (long) v); }

    public int getBatchSize() { return (int) longVal(PROP_BATCH_SIZE); }
    public void setBatchSize(int v) { doc.setPropertyValue(PROP_BATCH_SIZE, (long) v); }

    public long getBatchTransactionTimeout() { return longVal(PROP_BATCH_TX_TIMEOUT); }
    public void setBatchTransactionTimeout(long v) { doc.setPropertyValue(PROP_BATCH_TX_TIMEOUT, v); }

    public Boolean getSequentialScroll() { return boolObj(PROP_SEQ_SCROLL); }
    public void setSequentialScroll(Boolean v) { doc.setPropertyValue(PROP_SEQ_SCROLL, v); }

    public Boolean getSequentialProcessing() { return boolObj(PROP_SEQ_PROCESSING); }
    public void setSequentialProcessing(Boolean v) { doc.setPropertyValue(PROP_SEQ_PROCESSING, v); }

    public Boolean getExclusive() { return boolObj(PROP_EXCLUSIVE); }
    public void setExclusive(Boolean v) { doc.setPropertyValue(PROP_EXCLUSIVE, v); }

    public String getParamsJson() { return str(PROP_PARAMS_JSON); }
    public void setParamsJson(String v) { doc.setPropertyValue(PROP_PARAMS_JSON, v); }

    public String getRawCommandAvro() { return str(PROP_RAW_COMMAND_AVRO); }
    public void setRawCommandAvro(String v) { doc.setPropertyValue(PROP_RAW_COMMAND_AVRO, v); }

    public boolean isReplayable() { return boolVal(PROP_REPLAYABLE, true); }
    public void setReplayable(boolean v) { doc.setPropertyValue(PROP_REPLAYABLE, v); }

    public String getNonReplayableReason() { return str(PROP_NON_REPLAYABLE_REASON); }
    public void setNonReplayableReason(String v) { doc.setPropertyValue(PROP_NON_REPLAYABLE_REASON, v); }

    public String getState() { return str(PROP_STATE); }
    public void setState(String v) { doc.setPropertyValue(PROP_STATE, v); }

    public String getRawState() { return str(PROP_RAW_STATE); }
    public void setRawState(String v) { doc.setPropertyValue(PROP_RAW_STATE, v); }

    public boolean hasError() { return boolVal(PROP_HAS_ERROR, false); }
    public void setHasError(boolean v) { doc.setPropertyValue(PROP_HAS_ERROR, v); }

    public long getErrorCount() { return longVal(PROP_ERROR_COUNT); }
    public void setErrorCount(long v) { doc.setPropertyValue(PROP_ERROR_COUNT, v); }

    public int getErrorCode() { return (int) longVal(PROP_ERROR_CODE); }
    public void setErrorCode(int v) { doc.setPropertyValue(PROP_ERROR_CODE, (long) v); }

    public String getErrorMessage() { return str(PROP_ERROR_MESSAGE); }
    public void setErrorMessage(String v) { doc.setPropertyValue(PROP_ERROR_MESSAGE, v); }

    public long getTotal() { return longVal(PROP_TOTAL); }
    public void setTotal(long v) { doc.setPropertyValue(PROP_TOTAL, v); }

    public long getProcessed() { return longVal(PROP_PROCESSED); }
    public void setProcessed(long v) { doc.setPropertyValue(PROP_PROCESSED, v); }

    public long getSkipCount() { return longVal(PROP_SKIP_COUNT); }
    public void setSkipCount(long v) { doc.setPropertyValue(PROP_SKIP_COUNT, v); }

    public long getSucceededCount() { return longVal(PROP_SUCCEEDED_COUNT); }
    public void setSucceededCount(long v) { doc.setPropertyValue(PROP_SUCCEEDED_COUNT, v); }

    public double getErrorRatePercent() { return doubleVal(PROP_ERROR_RATE_PERCENT); }
    public void setErrorRatePercent(double v) { doc.setPropertyValue(PROP_ERROR_RATE_PERCENT, v); }

    public boolean isQueryLimitReached() { return boolVal(PROP_QUERY_LIMIT_REACHED, false); }
    public void setQueryLimitReached(boolean v) { doc.setPropertyValue(PROP_QUERY_LIMIT_REACHED, v); }

    public Instant getSubmitTime() { return instant(PROP_SUBMIT_TIME); }
    public void setSubmitTime(Instant v) { doc.setPropertyValue(PROP_SUBMIT_TIME, RetryHistoryEntry.toCalendar(v)); }

    public Instant getScrollStartTime() { return instant(PROP_SCROLL_START_TIME); }
    public void setScrollStartTime(Instant v) { doc.setPropertyValue(PROP_SCROLL_START_TIME, RetryHistoryEntry.toCalendar(v)); }

    public Instant getScrollEndTime() { return instant(PROP_SCROLL_END_TIME); }
    public void setScrollEndTime(Instant v) { doc.setPropertyValue(PROP_SCROLL_END_TIME, RetryHistoryEntry.toCalendar(v)); }

    public Instant getProcessingStartTime() { return instant(PROP_PROCESSING_START_TIME); }
    public void setProcessingStartTime(Instant v) { doc.setPropertyValue(PROP_PROCESSING_START_TIME, RetryHistoryEntry.toCalendar(v)); }

    public Instant getProcessingEndTime() { return instant(PROP_PROCESSING_END_TIME); }
    public void setProcessingEndTime(Instant v) { doc.setPropertyValue(PROP_PROCESSING_END_TIME, RetryHistoryEntry.toCalendar(v)); }

    public Instant getCompletedTime() { return instant(PROP_COMPLETED_TIME); }
    public void setCompletedTime(Instant v) { doc.setPropertyValue(PROP_COMPLETED_TIME, RetryHistoryEntry.toCalendar(v)); }

    public long getQueueWaitMillis() { return longVal(PROP_QUEUE_WAIT_MILLIS); }
    public void setQueueWaitMillis(long v) { doc.setPropertyValue(PROP_QUEUE_WAIT_MILLIS, v); }

    public long getScrollDurationMillis() { return longVal(PROP_SCROLL_DURATION_MILLIS); }
    public void setScrollDurationMillis(long v) { doc.setPropertyValue(PROP_SCROLL_DURATION_MILLIS, v); }

    public long getWallClockProcessingMillis() { return longVal(PROP_WALL_CLOCK_MILLIS); }
    public void setWallClockProcessingMillis(long v) { doc.setPropertyValue(PROP_WALL_CLOCK_MILLIS, v); }

    public long getProcessingDurationMillis() { return longVal(PROP_PROCESSING_DURATION_MILLIS); }
    public void setProcessingDurationMillis(long v) { doc.setPropertyValue(PROP_PROCESSING_DURATION_MILLIS, v); }

    public long getTotalDurationMillis() { return longVal(PROP_TOTAL_DURATION_MILLIS); }
    public void setTotalDurationMillis(long v) { doc.setPropertyValue(PROP_TOTAL_DURATION_MILLIS, v); }

    public double getThroughputDocsPerSec() { return doubleVal(PROP_THROUGHPUT_DOCS_PER_SEC); }
    public void setThroughputDocsPerSec(double v) { doc.setPropertyValue(PROP_THROUGHPUT_DOCS_PER_SEC, v); }

    public String getResultJson() { return str(PROP_RESULT_JSON); }
    public void setResultJson(String v) { doc.setPropertyValue(PROP_RESULT_JSON, v); }

    public String getMetricsSummaryText() { return str(PROP_METRICS_SUMMARY_TEXT); }
    public void setMetricsSummaryText(String v) { doc.setPropertyValue(PROP_METRICS_SUMMARY_TEXT, v); }

    public String getErrorDetailsText() { return str(PROP_ERROR_DETAILS_TEXT); }
    public void setErrorDetailsText(String v) { doc.setPropertyValue(PROP_ERROR_DETAILS_TEXT, v); }

    public long getCapturedErrorDeltaCount() { return longVal(PROP_CAPTURED_ERROR_DELTA_COUNT); }
    public void setCapturedErrorDeltaCount(long v) { doc.setPropertyValue(PROP_CAPTURED_ERROR_DELTA_COUNT, v); }

    public String getLogExcerptText() { return str(PROP_LOG_EXCERPT_TEXT); }
    public void setLogExcerptText(String v) { doc.setPropertyValue(PROP_LOG_EXCERPT_TEXT, v); }

    public String getStreamHealthSnapshotJson() { return str(PROP_STREAM_HEALTH_JSON); }
    public void setStreamHealthSnapshotJson(String v) { doc.setPropertyValue(PROP_STREAM_HEALTH_JSON, v); }

    public String getTriageStatus() { return str(PROP_TRIAGE_STATUS); }
    public void setTriageStatus(String v) { doc.setPropertyValue(PROP_TRIAGE_STATUS, v); }

    public String getSeverity() { return str(PROP_SEVERITY); }
    public void setSeverity(String v) { doc.setPropertyValue(PROP_SEVERITY, v); }

    public String getFailureCategory() { return str(PROP_FAILURE_CATEGORY); }
    public void setFailureCategory(String v) { doc.setPropertyValue(PROP_FAILURE_CATEGORY, v); }

    public String getRecommendedNextSteps() { return str(PROP_RECOMMENDED_NEXT_STEPS); }
    public void setRecommendedNextSteps(String v) { doc.setPropertyValue(PROP_RECOMMENDED_NEXT_STEPS, v); }

    public String getAssignedTo() { return str(PROP_ASSIGNED_TO); }
    public void setAssignedTo(String v) { doc.setPropertyValue(PROP_ASSIGNED_TO, v); }

    public String getResolutionNotes() { return str(PROP_RESOLUTION_NOTES); }
    public void setResolutionNotes(String v) { doc.setPropertyValue(PROP_RESOLUTION_NOTES, v); }

    public String getResolvedBy() { return str(PROP_RESOLVED_BY); }
    public void setResolvedBy(String v) { doc.setPropertyValue(PROP_RESOLVED_BY, v); }

    public Instant getResolvedAt() { return instant(PROP_RESOLVED_AT); }
    public void setResolvedAt(Instant v) { doc.setPropertyValue(PROP_RESOLVED_AT, RetryHistoryEntry.toCalendar(v)); }

    public String getNodeId() { return str(PROP_NODE_ID); }
    public void setNodeId(String v) { doc.setPropertyValue(PROP_NODE_ID, v); }

    public String getErrorSignature() { return str(PROP_ERROR_SIGNATURE); }
    public void setErrorSignature(String v) { doc.setPropertyValue(PROP_ERROR_SIGNATURE, v); }

    public long getOccurrenceCount() { return Math.max(1L, longVal(PROP_OCCURRENCE_COUNT)); }
    public void setOccurrenceCount(long v) { doc.setPropertyValue(PROP_OCCURRENCE_COUNT, v); }

    public int getRetryCount() { return (int) longVal(PROP_RETRY_COUNT); }
    public void setRetryCount(int v) { doc.setPropertyValue(PROP_RETRY_COUNT, (long) v); }

    public int getAttemptNumber() { return Math.max(1, (int) longVal(PROP_ATTEMPT_NUMBER)); }
    public void setAttemptNumber(int v) { doc.setPropertyValue(PROP_ATTEMPT_NUMBER, (long) v); }

    public String getParentDlqId() { return str(PROP_PARENT_DLQ_ID); }
    public void setParentDlqId(String v) { doc.setPropertyValue(PROP_PARENT_DLQ_ID, v); }

    public String getLastRetryCommandId() { return str(PROP_LAST_RETRY_COMMAND_ID); }
    public void setLastRetryCommandId(String v) { doc.setPropertyValue(PROP_LAST_RETRY_COMMAND_ID, v); }

    public String getLastRetryState() { return str(PROP_LAST_RETRY_STATE); }
    public void setLastRetryState(String v) { doc.setPropertyValue(PROP_LAST_RETRY_STATE, v); }

    public Blob getLogBlob() {
        Serializable val = doc.getPropertyValue("file:content");
        return val instanceof Blob b ? b : null;
    }

    public void setLogBlob(Blob blob) {
        doc.setPropertyValue("file:content", (Serializable) blob);
    }

    @SuppressWarnings("unchecked")
    public List<RetryHistoryEntry> getRetryHistory() {
        Serializable val = doc.getPropertyValue(PROP_RETRY_HISTORY);
        List<RetryHistoryEntry> list = new ArrayList<>();
        if (val instanceof List<?> rawList) {
            for (Object item : rawList) {
                if (item instanceof Map<?, ?> map) {
                    list.add(RetryHistoryEntry.fromMap((Map<String, Serializable>) map));
                }
            }
        }
        return list;
    }

    public void setRetryHistory(List<RetryHistoryEntry> entries) {
        ArrayList<Map<String, Serializable>> serialized = new ArrayList<>();
        if (entries != null) {
            for (RetryHistoryEntry e : entries) {
                serialized.add(e.toMap());
            }
        }
        doc.setPropertyValue(PROP_RETRY_HISTORY, serialized);
    }

    public void addRetryHistoryEntry(RetryHistoryEntry entry) {
        List<RetryHistoryEntry> history = getRetryHistory();
        history.add(entry);
        setRetryHistory(history);
    }

    private String str(String xpath) {
        Serializable v = doc.getPropertyValue(xpath);
        return v == null ? null : v.toString();
    }

    private long longVal(String xpath) {
        Serializable v = doc.getPropertyValue(xpath);
        return v instanceof Number n ? n.longValue() : 0L;
    }

    private Long longObj(String xpath) {
        Serializable v = doc.getPropertyValue(xpath);
        return v instanceof Number n ? n.longValue() : null;
    }

    private double doubleVal(String xpath) {
        Serializable v = doc.getPropertyValue(xpath);
        return v instanceof Number n ? n.doubleValue() : 0.0;
    }

    private boolean boolVal(String xpath, boolean def) {
        Serializable v = doc.getPropertyValue(xpath);
        return v instanceof Boolean b ? b : def;
    }

    private Boolean boolObj(String xpath) {
        Serializable v = doc.getPropertyValue(xpath);
        return v instanceof Boolean b ? b : null;
    }

    private Instant instant(String xpath) {
        Serializable v = doc.getPropertyValue(xpath);
        return v instanceof Calendar c ? c.toInstant() : null;
    }
}
