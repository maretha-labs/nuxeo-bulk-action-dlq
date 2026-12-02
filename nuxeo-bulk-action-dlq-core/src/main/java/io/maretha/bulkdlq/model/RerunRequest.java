/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.model;

/**
 * Request payload for previewing or re-triggering a {@code BulkActionDLQ} command.
 */
public class RerunRequest {

    public static final String MODE_EXACT = "EXACT";
    public static final String MODE_OVERRIDE = "OVERRIDE";

    private String mode = MODE_EXACT;
    private String query;
    private String paramsJson;
    private Integer batchSize;
    private Integer bucketSize;
    private Long batchTransactionTimeoutSeconds;
    private Long queryLimit;
    private String scroller;
    private boolean runAsOriginalUser;
    private String comment;

    public String getMode() {
        return mode;
    }

    public void setMode(String mode) {
        this.mode = mode;
    }

    public boolean isOverrideMode() {
        return MODE_OVERRIDE.equalsIgnoreCase(mode)
                || query != null || paramsJson != null || batchSize != null || bucketSize != null
                || batchTransactionTimeoutSeconds != null || queryLimit != null || scroller != null;
    }

    public String getQuery() {
        return query;
    }

    public void setQuery(String query) {
        this.query = query;
    }

    public String getParamsJson() {
        return paramsJson;
    }

    public void setParamsJson(String paramsJson) {
        this.paramsJson = paramsJson;
    }

    public Integer getBatchSize() {
        return batchSize;
    }

    public void setBatchSize(Integer batchSize) {
        this.batchSize = batchSize;
    }

    public Integer getBucketSize() {
        return bucketSize;
    }

    public void setBucketSize(Integer bucketSize) {
        this.bucketSize = bucketSize;
    }

    public Long getBatchTransactionTimeoutSeconds() {
        return batchTransactionTimeoutSeconds;
    }

    public void setBatchTransactionTimeoutSeconds(Long batchTransactionTimeoutSeconds) {
        this.batchTransactionTimeoutSeconds = batchTransactionTimeoutSeconds;
    }

    public Long getQueryLimit() {
        return queryLimit;
    }

    public void setQueryLimit(Long queryLimit) {
        this.queryLimit = queryLimit;
    }

    public String getScroller() {
        return scroller;
    }

    public void setScroller(String scroller) {
        this.scroller = scroller;
    }

    public boolean isRunAsOriginalUser() {
        return runAsOriginalUser;
    }

    public void setRunAsOriginalUser(boolean runAsOriginalUser) {
        this.runAsOriginalUser = runAsOriginalUser;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }
}
