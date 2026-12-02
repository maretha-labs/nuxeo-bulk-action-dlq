/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.model;

import java.io.Serializable;

/**
 * Per-bucket error delta captured from the {@code bulk/status} stream before {@code BulkStatus.merge()}
 * discards subsequent error messages.
 */
public class CapturedErrorDelta implements Serializable {

    private static final long serialVersionUID = 1L;

    private long timestampMillis;
    private long errorCount;
    private int errorCode;
    private String errorMessage;
    private long processed;
    private long skipCount;

    public CapturedErrorDelta() {
        // Jackson
    }

    public CapturedErrorDelta(long timestampMillis, long errorCount, int errorCode, String errorMessage,
            long processed, long skipCount) {
        this.timestampMillis = timestampMillis;
        this.errorCount = errorCount;
        this.errorCode = errorCode;
        this.errorMessage = errorMessage;
        this.processed = processed;
        this.skipCount = skipCount;
    }

    public long getTimestampMillis() {
        return timestampMillis;
    }

    public void setTimestampMillis(long timestampMillis) {
        this.timestampMillis = timestampMillis;
    }

    public long getErrorCount() {
        return errorCount;
    }

    public void setErrorCount(long errorCount) {
        this.errorCount = errorCount;
    }

    public int getErrorCode() {
        return errorCode;
    }

    public void setErrorCode(int errorCode) {
        this.errorCode = errorCode;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public long getProcessed() {
        return processed;
    }

    public void setProcessed(long processed) {
        this.processed = processed;
    }

    public long getSkipCount() {
        return skipCount;
    }

    public void setSkipCount(long skipCount) {
        this.skipCount = skipCount;
    }
}
