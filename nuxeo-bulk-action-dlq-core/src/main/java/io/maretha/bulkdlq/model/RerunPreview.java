/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Dry-run preview result returned before submitting a Bulk Action re-run.
 */
public class RerunPreview {

    private String dlqDocId;
    private String action;
    private String effectiveQuery;
    private String effectiveUsername;
    private boolean replayable;
    private String nonReplayableReason;
    private boolean destructive;
    private boolean partialSuccessPreviously;
    private boolean exclusiveRunning;
    private long estimatedDocumentCount = -1L;
    private List<Map<String, String>> sampleDocuments = new ArrayList<>();
    private List<String> warnings = new ArrayList<>();

    public String getDlqDocId() { return dlqDocId; }
    public void setDlqDocId(String dlqDocId) { this.dlqDocId = dlqDocId; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getEffectiveQuery() { return effectiveQuery; }
    public void setEffectiveQuery(String effectiveQuery) { this.effectiveQuery = effectiveQuery; }
    public String getEffectiveUsername() { return effectiveUsername; }
    public void setEffectiveUsername(String effectiveUsername) { this.effectiveUsername = effectiveUsername; }
    public boolean isReplayable() { return replayable; }
    public void setReplayable(boolean replayable) { this.replayable = replayable; }
    public String getNonReplayableReason() { return nonReplayableReason; }
    public void setNonReplayableReason(String nonReplayableReason) { this.nonReplayableReason = nonReplayableReason; }
    public boolean isDestructive() { return destructive; }
    public void setDestructive(boolean destructive) { this.destructive = destructive; }
    public boolean isPartialSuccessPreviously() { return partialSuccessPreviously; }
    public void setPartialSuccessPreviously(boolean partialSuccessPreviously) { this.partialSuccessPreviously = partialSuccessPreviously; }
    public boolean isExclusiveRunning() { return exclusiveRunning; }
    public void setExclusiveRunning(boolean exclusiveRunning) { this.exclusiveRunning = exclusiveRunning; }
    public long getEstimatedDocumentCount() { return estimatedDocumentCount; }
    public void setEstimatedDocumentCount(long estimatedDocumentCount) { this.estimatedDocumentCount = estimatedDocumentCount; }
    public List<Map<String, String>> getSampleDocuments() { return sampleDocuments; }
    public void setSampleDocuments(List<Map<String, String>> sampleDocuments) { this.sampleDocuments = sampleDocuments; }
    public List<String> getWarnings() { return warnings; }
    public void setWarnings(List<String> warnings) { this.warnings = warnings; }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("dlqDocId", dlqDocId);
        m.put("action", action);
        m.put("effectiveQuery", effectiveQuery);
        m.put("effectiveUsername", effectiveUsername);
        m.put("replayable", replayable);
        m.put("nonReplayableReason", nonReplayableReason);
        m.put("destructive", destructive);
        m.put("partialSuccessPreviously", partialSuccessPreviously);
        m.put("exclusiveRunning", exclusiveRunning);
        m.put("estimatedDocumentCount", estimatedDocumentCount);
        m.put("sampleDocuments", sampleDocuments);
        m.put("warnings", warnings);
        return m;
    }
}
