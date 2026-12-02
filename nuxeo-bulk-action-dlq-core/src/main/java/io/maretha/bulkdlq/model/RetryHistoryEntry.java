/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.model;

import java.io.Serializable;
import java.time.Instant;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.HashMap;
import java.util.Map;
import java.util.TimeZone;

/**
 * Typed representation of one entry in {@code dlq:retryHistory}.
 */
public class RetryHistoryEntry {

    public static final String FIELD_COMMAND_ID = "commandId";
    public static final String FIELD_TRIGGERED_BY = "triggeredBy";
    public static final String FIELD_TRIGGERED_AT = "triggeredAt";
    public static final String FIELD_MODE = "mode";
    public static final String FIELD_OVERRIDDEN_QUERY = "overriddenQuery";
    public static final String FIELD_OVERRIDDEN_PARAMS_JSON = "overriddenParamsJson";
    public static final String FIELD_OUTCOME = "outcome";
    public static final String FIELD_ERROR_COUNT = "errorCount";
    public static final String FIELD_COMPLETED_AT = "completedAt";
    public static final String FIELD_CHILD_DLQ_ID = "childDlqId";
    public static final String FIELD_COMMENT = "comment";

    private String commandId;
    private String triggeredBy;
    private Instant triggeredAt;
    private String mode;
    private String overriddenQuery;
    private String overriddenParamsJson;
    private String outcome;
    private long errorCount;
    private Instant completedAt;
    private String childDlqId;
    private String comment;

    public static RetryHistoryEntry fromMap(Map<String, Serializable> raw) {
        RetryHistoryEntry e = new RetryHistoryEntry();
        if (raw == null) {
            return e;
        }
        e.commandId = str(raw.get(FIELD_COMMAND_ID));
        e.triggeredBy = str(raw.get(FIELD_TRIGGERED_BY));
        e.triggeredAt = instant(raw.get(FIELD_TRIGGERED_AT));
        e.mode = str(raw.get(FIELD_MODE));
        e.overriddenQuery = str(raw.get(FIELD_OVERRIDDEN_QUERY));
        e.overriddenParamsJson = str(raw.get(FIELD_OVERRIDDEN_PARAMS_JSON));
        e.outcome = str(raw.get(FIELD_OUTCOME));
        Object ec = raw.get(FIELD_ERROR_COUNT);
        e.errorCount = ec instanceof Number n ? n.longValue() : 0L;
        e.completedAt = instant(raw.get(FIELD_COMPLETED_AT));
        e.childDlqId = str(raw.get(FIELD_CHILD_DLQ_ID));
        e.comment = str(raw.get(FIELD_COMMENT));
        return e;
    }

    public Map<String, Serializable> toMap() {
        Map<String, Serializable> m = new HashMap<>();
        m.put(FIELD_COMMAND_ID, commandId);
        m.put(FIELD_TRIGGERED_BY, triggeredBy);
        m.put(FIELD_TRIGGERED_AT, toCalendar(triggeredAt));
        m.put(FIELD_MODE, mode);
        m.put(FIELD_OVERRIDDEN_QUERY, overriddenQuery);
        m.put(FIELD_OVERRIDDEN_PARAMS_JSON, overriddenParamsJson);
        m.put(FIELD_OUTCOME, outcome);
        m.put(FIELD_ERROR_COUNT, errorCount);
        m.put(FIELD_COMPLETED_AT, toCalendar(completedAt));
        m.put(FIELD_CHILD_DLQ_ID, childDlqId);
        m.put(FIELD_COMMENT, comment);
        return m;
    }

    private static String str(Object o) {
        return o == null ? null : o.toString();
    }

    private static Instant instant(Object o) {
        if (o instanceof Calendar c) {
            return c.toInstant();
        }
        return null;
    }

    public static Calendar toCalendar(Instant instant) {
        if (instant == null) {
            return null;
        }
        GregorianCalendar cal = new GregorianCalendar(TimeZone.getTimeZone("UTC"));
        cal.setTimeInMillis(instant.toEpochMilli());
        return cal;
    }

    public String getCommandId() {
        return commandId;
    }

    public void setCommandId(String commandId) {
        this.commandId = commandId;
    }

    public String getTriggeredBy() {
        return triggeredBy;
    }

    public void setTriggeredBy(String triggeredBy) {
        this.triggeredBy = triggeredBy;
    }

    public Instant getTriggeredAt() {
        return triggeredAt;
    }

    public void setTriggeredAt(Instant triggeredAt) {
        this.triggeredAt = triggeredAt;
    }

    public String getMode() {
        return mode;
    }

    public void setMode(String mode) {
        this.mode = mode;
    }

    public String getOverriddenQuery() {
        return overriddenQuery;
    }

    public void setOverriddenQuery(String overriddenQuery) {
        this.overriddenQuery = overriddenQuery;
    }

    public String getOverriddenParamsJson() {
        return overriddenParamsJson;
    }

    public void setOverriddenParamsJson(String overriddenParamsJson) {
        this.overriddenParamsJson = overriddenParamsJson;
    }

    public String getOutcome() {
        return outcome;
    }

    public void setOutcome(String outcome) {
        this.outcome = outcome;
    }

    public long getErrorCount() {
        return errorCount;
    }

    public void setErrorCount(long errorCount) {
        this.errorCount = errorCount;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public String getChildDlqId() {
        return childDlqId;
    }

    public void setChildDlqId(String childDlqId) {
        this.childDlqId = childDlqId;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }
}
