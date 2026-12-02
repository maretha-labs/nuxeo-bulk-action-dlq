/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.service;

import static io.maretha.bulkdlq.BulkActionDlqConstants.*;
import static org.nuxeo.ecm.core.bulk.BulkServiceImpl.BULK_KV_STORE_NAME;
import static org.nuxeo.ecm.core.bulk.BulkServiceImpl.EXCLUSIVE_PREFIX;

import java.io.IOException;
import java.io.Serializable;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.nuxeo.ecm.core.api.Blob;
import org.nuxeo.ecm.core.api.CoreInstance;
import org.nuxeo.ecm.core.api.CoreSession;
import org.nuxeo.ecm.core.api.DocumentModel;
import org.nuxeo.ecm.core.api.DocumentModelList;
import org.nuxeo.ecm.core.api.IdRef;
import org.nuxeo.ecm.core.api.PathRef;
import org.nuxeo.ecm.core.api.repository.RepositoryManager;
import org.nuxeo.ecm.core.bulk.BulkAdminService;
import org.nuxeo.ecm.core.bulk.BulkCodecs;
import org.nuxeo.ecm.core.bulk.BulkService;
import org.nuxeo.ecm.core.bulk.io.BulkParameters;
import org.nuxeo.ecm.core.bulk.message.BulkCommand;
import org.nuxeo.ecm.core.bulk.message.BulkStatus;
import org.nuxeo.ecm.core.event.EventService;
import org.nuxeo.ecm.core.event.impl.DocumentEventContext;
import org.nuxeo.ecm.core.query.sql.NXQL;
import org.nuxeo.ecm.platform.audit.api.AuditLogger;
import org.nuxeo.ecm.platform.audit.api.LogEntry;
import org.nuxeo.runtime.api.Framework;
import org.nuxeo.runtime.kv.KeyValueService;
import org.nuxeo.runtime.kv.KeyValueStore;
import org.nuxeo.runtime.metrics.MetricsService;
import org.nuxeo.runtime.model.ComponentContext;
import org.nuxeo.runtime.model.DefaultComponent;
import org.nuxeo.runtime.transaction.TransactionHelper;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import io.dropwizard.metrics5.Counter;
import io.dropwizard.metrics5.MetricName;
import io.dropwizard.metrics5.MetricRegistry;
import io.dropwizard.metrics5.SharedMetricRegistries;
import io.maretha.bulkdlq.classifier.FailureClassification;
import io.maretha.bulkdlq.classifier.FailureClassifierDescriptor;
import io.maretha.bulkdlq.classifier.FailureClassifierService;
import io.maretha.bulkdlq.classifier.SensitiveDataRedactor;
import io.maretha.bulkdlq.config.BulkActionDlqConfigService;
import io.maretha.bulkdlq.config.EffectiveDlqConfig;
import io.maretha.bulkdlq.logging.BulkLogCollector;
import io.maretha.bulkdlq.model.BulkActionDlqAdapter;
import io.maretha.bulkdlq.model.CapturedErrorDelta;
import io.maretha.bulkdlq.model.DlqMetricsCalculator;
import io.maretha.bulkdlq.model.DlqReportBuilder;
import io.maretha.bulkdlq.model.RerunPreview;
import io.maretha.bulkdlq.model.RerunRequest;
import io.maretha.bulkdlq.model.RerunResult;
import io.maretha.bulkdlq.model.RetryHistoryEntry;
import io.maretha.bulkdlq.security.BulkDlqSecurityHelper;
import io.maretha.bulkdlq.stream.BulkDlqKvSupport;

/**
 * Core implementation of {@link BulkActionDlqService}.
 */
public class BulkActionDlqServiceImpl extends DefaultComponent implements BulkActionDlqService {

    private static final Logger log = LogManager.getLogger(BulkActionDlqServiceImpl.class);

    public static final String XP_CLASSIFIERS = "failureClassifiers";

    private static final ObjectMapper MAPPER = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
    private static final DateTimeFormatter NXQL_TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
                                                                             .withZone(ZoneOffset.UTC);

    protected FailureClassifierService classifierService;
    protected Counter createdCounter;
    protected Counter stalledCounter;
    protected Counter retriedCounter;
    protected Counter resolvedCounter;
    protected Counter rateLimitedCounter;

    @Override
    public void start(ComponentContext context) {
        List<FailureClassifierDescriptor> descriptors = getDescriptors(XP_CLASSIFIERS);
        this.classifierService = new FailureClassifierService(descriptors);
        initMetrics();
        BulkLogCollector.install();
    }

    @Override
    public void stop(ComponentContext context) {
        BulkLogCollector.uninstall();
        this.classifierService = null;
    }

    private void initMetrics() {
        try {
            MetricRegistry registry = SharedMetricRegistries.getOrCreate(MetricsService.class.getName());
            createdCounter = registry.counter(MetricName.build("nuxeo", "bulk", "dlq", "created"));
            stalledCounter = registry.counter(MetricName.build("nuxeo", "bulk", "dlq", "stalled"));
            retriedCounter = registry.counter(MetricName.build("nuxeo", "bulk", "dlq", "retried"));
            resolvedCounter = registry.counter(MetricName.build("nuxeo", "bulk", "dlq", "resolved"));
            rateLimitedCounter = registry.counter(MetricName.build("nuxeo", "bulk", "dlq", "rateLimited"));
        } catch (RuntimeException e) {
            log.debug("Metrics registry unavailable during initialization", e);
        }
    }

    @Override
    public String captureFailure(BulkStatus status, String dlqState, String parentDlqId) {
        if (status == null || StringUtils.isBlank(status.getId())) {
            return null;
        }
        BulkActionDlqConfigService cfgService = Framework.getService(BulkActionDlqConfigService.class);
        EffectiveDlqConfig cfg = cfgService.getEffectiveConfig();
        if (!cfg.isEnabled()) {
            return null;
        }

        String action = StringUtils.defaultIfBlank(status.getAction(), "unknown");
        if (parentDlqId == null && cfg.getExcludedActions().contains(action)) {
            log.debug("Skipping DLQ capture for excluded action={} command={}", action, status.getId());
            return null;
        }

        if (parentDlqId == null
                && !BulkDlqKvSupport.tryAcquireRateLimit(action, cfg.getRateLimitMaxPerActionPerHour())) {
            inc(rateLimitedCounter);
            log.warn("Rate limit reached for action={}; skipping DLQ doc creation for command={}", action,
                    status.getId());
            return null;
        }

        byte[] rawCmdAvro = BulkDlqKvSupport.getCommandAvro(status.getId());
        BulkCommand command = rawCmdAvro != null ? decodeCommandSafe(rawCmdAvro) : null;
        String repoName = resolveRepository(command);

        List<CapturedErrorDelta> errorDeltas = BulkDlqKvSupport.getErrorDeltas(status.getId());
        String logExcerpt = cfg.isLogCollectorEnabled()
                ? BulkLogCollector.collectForCommand(status.getId(), action, status.getSubmitTime(),
                        status.getCompletedTime() != null ? status.getCompletedTime() : Instant.now(),
                        cfg.getMaxInlineTextBytes())
                : "";
        String streamHealthJson = BulkDlqKvSupport.readStreamIntrospectionSnapshot();
        String nodeId = resolveNodeId();

        return runInTransactionAndPrivileged(repoName, session -> doCaptureFailure(session, status, command, rawCmdAvro,
                dlqState, parentDlqId, errorDeltas, logExcerpt, streamHealthJson, nodeId, cfg));
    }

    private String doCaptureFailure(CoreSession session, BulkStatus status, BulkCommand command, byte[] rawCmdAvro,
            String dlqState, String parentDlqId, List<CapturedErrorDelta> errorDeltas, String logExcerpt,
            String streamHealthJson, String nodeId, EffectiveDlqConfig cfg) {

        // Idempotency guard: never create duplicate BulkActionDLQ docs for the same commandId
        DocumentModelList existing = session.query(
                "SELECT * FROM " + DOCTYPE_DLQ + " WHERE " + PROP_COMMAND_ID + " = "
                        + NXQL.escapeString(status.getId()) + " AND ecm:isTrashed = 0",
                null, 1, 0, false);
        if (!existing.isEmpty()) {
            log.debug("BulkActionDLQ already exists for commandId={}", status.getId());
            return existing.get(0).getId();
        }

        String action = StringUtils.defaultIfBlank(status.getAction(),
                command != null ? command.getAction() : "unknown");
        Instant now = Instant.now();
        DlqMetricsCalculator metrics = DlqMetricsCalculator.from(status, now);

        SensitiveDataRedactor redactor = new SensitiveDataRedactor(cfg.getRedactKeyPatterns());
        SensitiveDataRedactor.RedactionResult<Map<String, Object>> redactedParams = redactor.redactMap(
                command != null ? command.getParams() : Collections.emptyMap());
        SensitiveDataRedactor.RedactionResult<Map<String, Object>> redactedResult = redactor.redactMap(
                status.getResult());
        String paramsJson = toPrettyJson(redactedParams.value());
        String resultJson = toPrettyJson(redactedResult.value());
        String safeQuery = command != null ? redactor.redactText(command.getQuery()) : null;
        String safeErrorMsg = redactor.redactText(status.getErrorMessage());
        String safeLogExcerpt = redactor.redactText(logExcerpt);

        String scrollerType = resolveScrollerType(command);
        FailureClassifierService classifier = this.classifierService != null ? this.classifierService
                : new FailureClassifierService(List.of());
        FailureClassification classification = classifier.classify(dlqState, action, status.getErrorCode(), safeErrorMsg,
                scrollerType, metrics.getProcessed(), metrics.getTotal());

        // Optional deduplication window (skip collapsing for explicit linked child retries)
        if (parentDlqId == null && cfg.getDedupWindowMinutes() > 0) {
            Instant cutoff = now.minus(Duration.ofMinutes(cfg.getDedupWindowMinutes()));
            String dedupQuery = "SELECT * FROM " + DOCTYPE_DLQ
                    + " WHERE " + PROP_ERROR_SIGNATURE + " = " + NXQL.escapeString(classification.errorSignature())
                    + " AND " + PROP_TRIAGE_STATUS + " IN ('" + TRIAGE_NEW + "', '" + TRIAGE_INVESTIGATING + "')"
                    + " AND dc:created >= TIMESTAMP " + NXQL.escapeString(NXQL_TIMESTAMP.format(cutoff))
                    + " AND ecm:isTrashed = 0 ORDER BY dc:created DESC";
            DocumentModelList dupes = session.query(dedupQuery, null, 1, 0, false);
            if (!dupes.isEmpty()) {
                DocumentModel dupeDoc = dupes.get(0);
                BulkActionDlqAdapter dupe = dupeDoc.getAdapter(BulkActionDlqAdapter.class);
                dupe.setOccurrenceCount(dupe.getOccurrenceCount() + 1L);
                dupe.setCompletedTime(status.getCompletedTime() != null ? status.getCompletedTime() : now);
                session.saveDocument(dupeDoc);
                session.save();
                log.info("Deduplicated commandId={} into existing BulkActionDLQ doc={} (occurrences={})",
                        status.getId(), dupeDoc.getId(), dupe.getOccurrenceCount());
                return dupeDoc.getId();
            }
        }

        // Determine parent/child attempt metadata
        int attemptNumber = 1;
        DocumentModel parentDoc = null;
        if (StringUtils.isNotBlank(parentDlqId)) {
            IdRef parentRef = new IdRef(parentDlqId);
            if (session.exists(parentRef)) {
                parentDoc = session.getDocument(parentRef);
                BulkActionDlqAdapter parentAdapter = parentDoc.getAdapter(BulkActionDlqAdapter.class);
                attemptNumber = parentAdapter.getAttemptNumber() + 1;
            }
        }

        DocumentModel parentFolder = ensureDateShardedFolder(session, now);
        String shortId = status.getId().length() > 8 ? status.getId().substring(0, 8) : status.getId();
        String docName = "dlq-" + action.replaceAll("[^a-zA-Z0-9_-]", "_") + "-" + shortId;
        String title = String.format("[%s] %s — %d err / %d docs (%s)", dlqState, action, metrics.getErrorCount(),
                metrics.getTotal(), shortId);

        DocumentModel doc = session.createDocumentModel(parentFolder.getPathAsString(), docName, DOCTYPE_DLQ);
        BulkActionDlqAdapter dlq = doc.getAdapter(BulkActionDlqAdapter.class);
        dlq.setTitle(title);

        // Command identity & replayability
        dlq.setCommandId(status.getId());
        dlq.setAction(action);
        dlq.setUsername(StringUtils.defaultIfBlank(status.getUsername(),
                command != null ? command.getUsername() : "system"));
        dlq.setRepository(session.getRepositoryName());
        dlq.setScrollerType(scrollerType);
        if (command != null) {
            dlq.setQuery(safeQuery);
            dlq.setQueryLimit(command.getQueryLimit());
            dlq.setScroller(command.getScroller());
            dlq.setBucketSize(command.getBucketSize());
            dlq.setBatchSize(command.getBatchSize());
            dlq.setBatchTransactionTimeout(command.getBatchTransactionTimeout().toSeconds());
            dlq.setSequentialScroll(command.getSequentialScroll());
            dlq.setSequentialProcessing(command.getSequentialProcessing());
            dlq.setExclusive(command.getExclusive());
            dlq.setParamsJson(paramsJson);
            if (rawCmdAvro != null && !redactedParams.redacted()
                    && Objects.equals(safeQuery, command.getQuery())) {
                dlq.setRawCommandAvro(Base64.getEncoder().encodeToString(rawCmdAvro));
            }
        }
        Replayability replay = assessReplayability(action, command, scrollerType);
        dlq.setReplayable(replay.replayable());
        dlq.setNonReplayableReason(replay.reason());

        // Execution status & metrics
        dlq.setState(dlqState);
        dlq.setRawState(status.getState() != null ? status.getState().name() : null);
        dlq.setHasError(status.hasError());
        dlq.setErrorCount(metrics.getErrorCount());
        dlq.setErrorCode(status.getErrorCode());
        dlq.setErrorMessage(safeErrorMsg);
        dlq.setTotal(metrics.getTotal());
        dlq.setProcessed(metrics.getProcessed());
        dlq.setSkipCount(metrics.getSkipCount());
        dlq.setSucceededCount(metrics.getSucceededCount());
        dlq.setErrorRatePercent(metrics.getErrorRatePercent());
        dlq.setQueryLimitReached(status.isQueryLimitReached());
        dlq.setSubmitTime(status.getSubmitTime());
        dlq.setScrollStartTime(status.getScrollStartTime());
        dlq.setScrollEndTime(status.getScrollEndTime());
        dlq.setProcessingStartTime(status.getProcessingStartTime());
        dlq.setProcessingEndTime(status.getProcessingEndTime());
        dlq.setCompletedTime(status.getCompletedTime() != null ? status.getCompletedTime() : now);
        dlq.setQueueWaitMillis(metrics.getQueueWaitMillis());
        dlq.setScrollDurationMillis(metrics.getScrollDurationMillis());
        dlq.setWallClockProcessingMillis(metrics.getWallClockProcessingMillis());
        dlq.setProcessingDurationMillis(metrics.getProcessingDurationMillis());
        dlq.setTotalDurationMillis(metrics.getTotalDurationMillis());
        dlq.setThroughputDocsPerSec(metrics.getThroughputDocsPerSec());
        dlq.setResultJson(resultJson);

        // Triage & classification
        dlq.setTriageStatus(TRIAGE_NEW);
        dlq.setSeverity(classification.severity());
        dlq.setFailureCategory(classification.failureCategory());
        dlq.setRecommendedNextSteps(classification.recommendedNextSteps());
        dlq.setNodeId(nodeId);
        dlq.setErrorSignature(classification.errorSignature());
        dlq.setOccurrenceCount(1L);
        dlq.setAttemptNumber(attemptNumber);
        if (parentDoc != null) {
            dlq.setParentDlqId(parentDoc.getId());
        }

        // Storage mode: text, blob, or both
        String storageMode = cfg.getStorageMode();
        boolean saveText = STORAGE_BOTH.equals(storageMode) || STORAGE_TEXT.equals(storageMode);
        boolean saveBlob = STORAGE_BOTH.equals(storageMode) || STORAGE_BLOB.equals(storageMode);

        List<CapturedErrorDelta> safeDeltas = redactDeltas(errorDeltas, redactor);
        dlq.setCapturedErrorDeltaCount(safeDeltas.size());

        if (saveText) {
            dlq.setMetricsSummaryText(DlqReportBuilder.buildMetricsSummaryText(status, command, metrics, dlqState,
                    classification, nodeId, cfg.getMaxInlineTextBytes()));
            dlq.setErrorDetailsText(DlqReportBuilder.buildErrorDetailsText(status, safeDeltas,
                    cfg.getMaxInlineTextBytes()));
            dlq.setLogExcerptText(DlqReportBuilder.truncateUtf8(safeLogExcerpt, cfg.getMaxInlineTextBytes(),
                    "\n... [truncated]"));
            dlq.setStreamHealthSnapshotJson(DlqReportBuilder.truncateUtf8(streamHealthJson,
                    cfg.getMaxInlineTextBytes(), "..."));
        }

        if (saveBlob) {
            Blob logBlob = DlqReportBuilder.buildDiagnosticLogBlob(status, command, metrics, dlqState, classification,
                    paramsJson, resultJson, safeDeltas, safeLogExcerpt, streamHealthJson, nodeId,
                    cfg.getMaxBlobSizeBytes());
            dlq.setLogBlob(logBlob);

            if (cfg.isAttachJsonReport()) {
                Blob jsonBlob = DlqReportBuilder.buildJsonReportBlob(status, command, metrics, dlqState, classification,
                        redactedParams.value(), redactedResult.value(), safeDeltas, safeLogExcerpt, nodeId);
                ArrayList<Map<String, Serializable>> attachments = new ArrayList<>();
                HashMap<String, Serializable> entry = new HashMap<>();
                entry.put("file", (Serializable) jsonBlob);
                attachments.add(entry);
                doc.setPropertyValue("files:files", attachments);
            }
        }

        doc = session.createDocument(doc);

        // Link child back onto parent's retryHistory and mark parent RETRY_FAILED
        if (parentDoc != null) {
            linkChildToParent(session, parentDoc, doc.getId(), status, now);
        }

        session.save();

        inc(createdCounter);
        if (STATE_STALLED.equals(dlqState)) {
            inc(stalledCounter);
        }

        String eventName = STATE_STALLED.equals(dlqState) ? EVENT_DLQ_STALLED : EVENT_DLQ_CREATED;
        fireEvent(session, doc, eventName);
        writeAudit(session, doc, eventName,
                String.format("Captured %s for action=%s commandId=%s errors=%d/%d", dlqState, action, status.getId(),
                        metrics.getErrorCount(), metrics.getTotal()));
        return doc.getId();
    }

    private void linkChildToParent(CoreSession session, DocumentModel parentDoc, String childDocId, BulkStatus status,
            Instant completedAt) {
        BulkActionDlqAdapter parent = parentDoc.getAdapter(BulkActionDlqAdapter.class);
        parent.setTriageStatus(TRIAGE_RETRY_FAILED);
        parent.setLastRetryState(status.getState() != null ? status.getState().name() : STATE_COMPLETED_WITH_ERRORS);

        List<RetryHistoryEntry> history = parent.getRetryHistory();
        boolean matched = false;
        for (int i = history.size() - 1; i >= 0; i--) {
            RetryHistoryEntry e = history.get(i);
            if (status.getId().equals(e.getCommandId())) {
                e.setOutcome("FAILED");
                e.setErrorCount(status.getErrorCount());
                e.setCompletedAt(status.getCompletedTime() != null ? status.getCompletedTime() : completedAt);
                e.setChildDlqId(childDocId);
                matched = true;
                break;
            }
        }
        if (!matched) {
            RetryHistoryEntry e = new RetryHistoryEntry();
            e.setCommandId(status.getId());
            e.setOutcome("FAILED");
            e.setErrorCount(status.getErrorCount());
            e.setCompletedAt(completedAt);
            e.setChildDlqId(childDocId);
            history.add(e);
        }
        parent.setRetryHistory(history);
        session.saveDocument(parentDoc);
    }

    @Override
    public void recordRetrySuccess(String parentDlqId, BulkStatus retryStatus) {
        if (StringUtils.isBlank(parentDlqId) || retryStatus == null) {
            return;
        }
        String repo = resolveRepository(null);
        runInTransactionAndPrivileged(repo, session -> {
            IdRef ref = new IdRef(parentDlqId);
            if (!session.exists(ref)) {
                return null;
            }
            DocumentModel doc = session.getDocument(ref);
            BulkActionDlqAdapter dlq = doc.getAdapter(BulkActionDlqAdapter.class);
            Instant completed = retryStatus.getCompletedTime() != null ? retryStatus.getCompletedTime() : Instant.now();

            dlq.setTriageStatus(TRIAGE_RESOLVED);
            dlq.setResolvedBy("system");
            dlq.setResolvedAt(completed);
            dlq.setLastRetryState(BulkStatus.State.COMPLETED.name());

            List<RetryHistoryEntry> history = dlq.getRetryHistory();
            for (int i = history.size() - 1; i >= 0; i--) {
                RetryHistoryEntry e = history.get(i);
                if (retryStatus.getId().equals(e.getCommandId())) {
                    e.setOutcome("COMPLETED");
                    e.setErrorCount(0L);
                    e.setCompletedAt(completed);
                    break;
                }
            }
            dlq.setRetryHistory(history);
            session.saveDocument(doc);
            session.save();

            inc(resolvedCounter);
            fireEvent(session, doc, EVENT_DLQ_RESOLVED);
            writeAudit(session, doc, EVENT_DLQ_RESOLVED,
                    "Auto-resolved after clean completion of retry commandId=" + retryStatus.getId());
            return null;
        });
    }

    @Override
    public RerunPreview previewRerun(CoreSession session, String dlqDocId, RerunRequest request) {
        BulkDlqSecurityHelper.requireCanView(session);
        DocumentModel doc = session.getDocument(new IdRef(dlqDocId));
        BulkActionDlqAdapter dlq = doc.getAdapter(BulkActionDlqAdapter.class);
        RerunRequest req = request != null ? request : new RerunRequest();
        EffectiveDlqConfig cfg = Framework.getService(BulkActionDlqConfigService.class).getEffectiveConfig(session);

        RerunPreview preview = new RerunPreview();
        preview.setDlqDocId(dlqDocId);
        preview.setAction(dlq.getAction());
        String effectiveQuery = StringUtils.isNotBlank(req.getQuery()) ? req.getQuery() : dlq.getQuery();
        preview.setEffectiveQuery(effectiveQuery);
        String effectiveUser = resolveEffectiveUsername(session, dlq, req.isRunAsOriginalUser());
        preview.setEffectiveUsername(effectiveUser);

        boolean replayable = dlq.isReplayable();
        String reason = dlq.getNonReplayableReason();
        if (!replayable && StringUtils.isNotBlank(req.getQuery()) && !SCROLLER_EXTERNAL.equals(dlq.getScrollerType())) {
            replayable = true;
            reason = null;
        }
        BulkAdminService adminService = Framework.getService(BulkAdminService.class);
        if (adminService == null || !adminService.getActions().contains(dlq.getAction())) {
            replayable = false;
            reason = "Bulk action '" + dlq.getAction() + "' is not registered or enabled on this server.";
        }
        preview.setReplayable(replayable);
        preview.setNonReplayableReason(reason);

        boolean destructive = cfg.getDestructiveActions().contains(dlq.getAction());
        preview.setDestructive(destructive);
        if (destructive) {
            preview.getWarnings().add("Action '" + dlq.getAction()
                    + "' is marked destructive/non-idempotent. Confirm target documents before re-running.");
        }

        boolean partialSuccess = dlq.getSucceededCount() > 0;
        preview.setPartialSuccessPreviously(partialSuccess);
        if (partialSuccess) {
            preview.getWarnings().add(String.format(
                    "Previous run already succeeded on %d of %d document(s). Re-running the original query may re-process those documents.",
                    dlq.getSucceededCount(), dlq.getTotal()));
        }

        boolean exclusiveRunning = isExclusiveActionRunning(dlq.getAction(), session.getRepositoryName());
        preview.setExclusiveRunning(exclusiveRunning);
        if (exclusiveRunning) {
            preview.getWarnings().add("An exclusive command for action '" + dlq.getAction()
                    + "' is currently running. Wait for it to finish before re-running.");
        }

        if (req.isRunAsOriginalUser() && !effectiveUser.equals(session.getPrincipal().getName())
                && !BulkDlqSecurityHelper.isAdministrator(session)) {
            preview.getWarnings().add("Only administrators can run as original user '" + dlq.getUsername()
                    + "'; re-run will execute as current user.");
        }

        if (replayable && !SCROLLER_GENERIC.equals(dlq.getScrollerType())
                && !SCROLLER_EXTERNAL.equals(dlq.getScrollerType()) && StringUtils.isNotBlank(effectiveQuery)) {
            try {
                DocumentModelList sample = session.query(effectiveQuery, null, 10, 0, true);
                preview.setEstimatedDocumentCount(sample.totalSize());
                List<Map<String, String>> sampleList = new ArrayList<>();
                for (DocumentModel d : sample) {
                    Map<String, String> item = new LinkedHashMap<>();
                    item.put("uid", d.getId());
                    item.put("title", d.getTitle());
                    item.put("type", d.getType());
                    item.put("path", d.getPathAsString());
                    sampleList.add(item);
                }
                preview.setSampleDocuments(sampleList);
            } catch (RuntimeException e) {
                preview.getWarnings().add("Dry-run query preview failed: " + e.getMessage());
            }
        }
        return preview;
    }

    @Override
    public RerunResult rerun(CoreSession session, String dlqDocId, RerunRequest request) {
        DocumentModel doc = session.getDocument(new IdRef(dlqDocId));
        BulkActionDlqAdapter dlq = doc.getAdapter(BulkActionDlqAdapter.class);
        RerunRequest req = request != null ? request : new RerunRequest();

        BulkDlqSecurityHelper.requireCanRerun(session, dlq, req.isRunAsOriginalUser());

        if (SCROLLER_EXTERNAL.equals(dlq.getScrollerType())) {
            throw new IllegalArgumentException(
                    "Cannot auto-replay an external-scroller command; re-trigger from the originating producer.");
        }
        String effectiveQuery = StringUtils.isNotBlank(req.getQuery()) ? req.getQuery() : dlq.getQuery();
        if (StringUtils.isBlank(effectiveQuery)) {
            throw new IllegalArgumentException(
                    "Cannot re-run BulkActionDLQ without an NXQL/scroller query. Supply a query override.");
        }
        if (isExclusiveActionRunning(dlq.getAction(), session.getRepositoryName())) {
            throw new IllegalStateException(
                    "Exclusive bulk action '" + dlq.getAction() + "' is already running on repository "
                            + session.getRepositoryName());
        }

        String effectiveUser = resolveEffectiveUsername(session, dlq, req.isRunAsOriginalUser());
        BulkCommand newCommand = buildReplayCommand(dlq, req, effectiveQuery, effectiveUser,
                session.getRepositoryName());

        BulkService bulkService = Framework.getService(BulkService.class);
        String newCommandId = bulkService.submit(newCommand);

        EffectiveDlqConfig cfg = Framework.getService(BulkActionDlqConfigService.class).getEffectiveConfig(session);
        BulkDlqKvSupport.registerRetryLink(newCommandId, dlqDocId, cfg.getKvTtlDays());

        String mode = req.isOverrideMode() ? RerunRequest.MODE_OVERRIDE : RerunRequest.MODE_EXACT;
        int retryCount = dlq.getRetryCount() + 1;
        dlq.setRetryCount(retryCount);
        dlq.setLastRetryCommandId(newCommandId);
        dlq.setLastRetryState(BulkStatus.State.SCHEDULED.name());
        dlq.setTriageStatus(TRIAGE_RETRIED);

        RetryHistoryEntry historyEntry = new RetryHistoryEntry();
        historyEntry.setCommandId(newCommandId);
        historyEntry.setTriggeredBy(session.getPrincipal().getName());
        historyEntry.setTriggeredAt(Instant.now());
        historyEntry.setMode(mode);
        if (StringUtils.isNotBlank(req.getQuery()) && !req.getQuery().equals(dlq.getQuery())) {
            historyEntry.setOverriddenQuery(req.getQuery());
        }
        if (StringUtils.isNotBlank(req.getParamsJson())) {
            historyEntry.setOverriddenParamsJson(req.getParamsJson());
        }
        historyEntry.setOutcome("RUNNING");
        historyEntry.setComment(req.getComment());
        dlq.addRetryHistoryEntry(historyEntry);

        session.saveDocument(doc);
        session.save();

        inc(retriedCounter);
        fireEvent(session, doc, EVENT_DLQ_RETRIED);
        writeAudit(session, doc, EVENT_DLQ_RETRIED,
                String.format("Re-triggered action=%s mode=%s runAs=%s newCommandId=%s comment=%s", dlq.getAction(),
                        mode, effectiveUser, newCommandId, StringUtils.defaultString(req.getComment())));

        BulkStatus initialStatus = bulkService.getStatus(newCommandId);
        String stateStr = initialStatus != null && initialStatus.getState() != null ? initialStatus.getState().name()
                : BulkStatus.State.SCHEDULED.name();
        return new RerunResult(dlqDocId, newCommandId, dlq.getAction(), mode, stateStr, retryCount);
    }

    private BulkCommand buildReplayCommand(BulkActionDlqAdapter dlq, RerunRequest req, String effectiveQuery,
            String effectiveUser, String fallbackRepo) {
        BulkCommand decodedOriginal = null;
        if (StringUtils.isNotBlank(dlq.getRawCommandAvro())) {
            try {
                decodedOriginal = decodeCommandSafe(Base64.getDecoder().decode(dlq.getRawCommandAvro()));
            } catch (IllegalArgumentException ignored) {
                // Fall back to structured fields
            }
        }

        String repo = StringUtils.defaultIfBlank(dlq.getRepository(), fallbackRepo);
        BulkCommand.Builder builder = new BulkCommand.Builder(dlq.getAction(), effectiveQuery, effectiveUser)
                .repository(repo);

        // Scroller settings
        String scroller = StringUtils.isNotBlank(req.getScroller()) ? req.getScroller() : dlq.getScroller();
        if (StringUtils.isNotBlank(scroller)) {
            builder.scroller(scroller);
        }
        if (SCROLLER_GENERIC.equals(dlq.getScrollerType())
                || (decodedOriginal != null && decodedOriginal.useGenericScroller())) {
            builder.useGenericScroller();
        } else {
            builder.useDocumentScroller();
        }

        // Bucket & batch sizing
        int bucket = req.getBucketSize() != null ? req.getBucketSize() : dlq.getBucketSize();
        int batch = req.getBatchSize() != null ? req.getBatchSize() : dlq.getBatchSize();
        if (bucket > 0 && batch > bucket) {
            bucket = batch;
        }
        if (bucket > 0) {
            builder.bucket(bucket);
        }
        if (batch > 0) {
            builder.batch(batch);
        }

        long txTimeout = req.getBatchTransactionTimeoutSeconds() != null ? req.getBatchTransactionTimeoutSeconds()
                : dlq.getBatchTransactionTimeout();
        if (txTimeout > 0) {
            builder.batchTransactionTimeout(Duration.ofSeconds(txTimeout));
        }

        Long queryLimit = req.getQueryLimit() != null ? req.getQueryLimit() : dlq.getQueryLimit();
        if (queryLimit != null) {
            if (queryLimit == 0L) {
                builder.queryUnlimited();
            } else if (queryLimit > 0L) {
                builder.queryLimit(queryLimit);
            }
        }

        if (dlq.getSequentialScroll() != null) {
            builder.setSequentialScroll(dlq.getSequentialScroll());
        }
        if (dlq.getSequentialProcessing() != null) {
            builder.setSequentialProcessing(dlq.getSequentialProcessing());
        }
        if (dlq.getExclusive() != null) {
            builder.setExclusive(dlq.getExclusive());
        }

        // Params: override JSON > lossless Avro original params > stored paramsJson
        Map<String, Serializable> params = null;
        if (StringUtils.isNotBlank(req.getParamsJson())) {
            try {
                params = BulkParameters.paramsToMap(req.getParamsJson());
            } catch (IOException e) {
                throw new IllegalArgumentException("Invalid override paramsJson: " + e.getMessage(), e);
            }
        } else if (decodedOriginal != null && decodedOriginal.getParams() != null) {
            params = new HashMap<>(decodedOriginal.getParams());
        } else if (StringUtils.isNotBlank(dlq.getParamsJson())) {
            try {
                params = BulkParameters.paramsToMap(dlq.getParamsJson());
            } catch (IOException e) {
                throw new IllegalArgumentException("Unable to parse stored paramsJson: " + e.getMessage(), e);
            }
        }
        if (params != null && !params.isEmpty()) {
            builder.params(params);
        }
        return builder.build();
    }

    @Override
    public DocumentModel triage(CoreSession session, String dlqDocId, String triageStatus, String assignedTo,
            String severity, String resolutionNotes) {
        DocumentModel doc = session.getDocument(new IdRef(dlqDocId));
        BulkDlqSecurityHelper.requireCanTriage(session, doc);
        BulkActionDlqAdapter dlq = doc.getAdapter(BulkActionDlqAdapter.class);

        if (StringUtils.isNotBlank(triageStatus)) {
            dlq.setTriageStatus(triageStatus);
            if (TRIAGE_RESOLVED.equals(triageStatus) || TRIAGE_IGNORED.equals(triageStatus)) {
                dlq.setResolvedBy(session.getPrincipal().getName());
                dlq.setResolvedAt(Instant.now());
            }
        }
        if (assignedTo != null) {
            dlq.setAssignedTo(assignedTo.isBlank() ? null : assignedTo.trim());
        }
        if (StringUtils.isNotBlank(severity)) {
            dlq.setSeverity(severity);
        }
        if (resolutionNotes != null) {
            dlq.setResolutionNotes(resolutionNotes);
        }

        doc = session.saveDocument(doc);
        session.save();
        fireEvent(session, doc, EVENT_DLQ_TRIAGED);
        writeAudit(session, doc, EVENT_DLQ_TRIAGED,
                String.format("Triaged BulkActionDLQ: status=%s assignedTo=%s severity=%s", dlq.getTriageStatus(),
                        dlq.getAssignedTo(), dlq.getSeverity()));
        return doc;
    }

    @Override
    public Map<String, Object> refreshRetryStatus(CoreSession session, String dlqDocId) {
        BulkDlqSecurityHelper.requireCanView(session);
        DocumentModel doc = session.getDocument(new IdRef(dlqDocId));
        BulkActionDlqAdapter dlq = doc.getAdapter(BulkActionDlqAdapter.class);
        String retryCmdId = dlq.getLastRetryCommandId();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("dlqDocId", dlqDocId);
        out.put("lastRetryCommandId", retryCmdId);
        out.put("triageStatus", dlq.getTriageStatus());
        if (StringUtils.isBlank(retryCmdId)) {
            out.put("state", "NONE");
            return out;
        }

        BulkService bulkService = Framework.getService(BulkService.class);
        BulkStatus live = bulkService != null ? bulkService.getStatus(retryCmdId) : null;
        if (live != null && live.getState() != BulkStatus.State.UNKNOWN) {
            out.put("state", live.getState().name());
            out.put("processed", live.getProcessed());
            out.put("total", live.getTotal());
            out.put("errorCount", live.getErrorCount());
            out.put("errorMessage", live.getErrorMessage());
            out.put("hasError", live.hasError());
            out.put("source", "live");
            if (!live.getState().name().equals(dlq.getLastRetryState())
                    && session.hasPermission(doc.getRef(), "Write")) {
                dlq.setLastRetryState(live.getState().name());
                session.saveDocument(doc);
                session.save();
            }
        } else {
            out.put("state", StringUtils.defaultIfBlank(dlq.getLastRetryState(), "EXPIRED"));
            out.put("source", "history");
        }
        return out;
    }

    @Override
    public Map<String, Object> getStats(CoreSession session) {
        BulkDlqSecurityHelper.requireCanView(session);
        long openCount = countQuery(session,
                "SELECT * FROM " + DOCTYPE_DLQ + " WHERE " + PROP_TRIAGE_STATUS
                        + " IN ('NEW', 'INVESTIGATING', 'RETRY_FAILED') AND ecm:isTrashed = 0");
        long criticalCount = countQuery(session,
                "SELECT * FROM " + DOCTYPE_DLQ + " WHERE " + PROP_TRIAGE_STATUS
                        + " IN ('NEW', 'INVESTIGATING', 'RETRY_FAILED') AND " + PROP_SEVERITY
                        + " = 'CRITICAL' AND ecm:isTrashed = 0");
        long retriedCount = countQuery(session,
                "SELECT * FROM " + DOCTYPE_DLQ + " WHERE " + PROP_TRIAGE_STATUS
                        + " = 'RETRIED' AND ecm:isTrashed = 0");
        Instant yesterday = Instant.now().minus(Duration.ofHours(24));
        long resolved24h = countQuery(session,
                "SELECT * FROM " + DOCTYPE_DLQ + " WHERE " + PROP_TRIAGE_STATUS
                        + " = 'RESOLVED' AND " + PROP_RESOLVED_AT + " >= TIMESTAMP "
                        + NXQL.escapeString(NXQL_TIMESTAMP.format(yesterday)) + " AND ecm:isTrashed = 0");
        long totalCount = countQuery(session,
                "SELECT * FROM " + DOCTYPE_DLQ + " WHERE ecm:isTrashed = 0");

        // Top failing action among open items (lightweight sample of recent open docs)
        DocumentModelList recentOpen = session.query(
                "SELECT * FROM " + DOCTYPE_DLQ + " WHERE " + PROP_TRIAGE_STATUS
                        + " IN ('NEW', 'INVESTIGATING', 'RETRY_FAILED') AND ecm:isTrashed = 0 ORDER BY dc:created DESC",
                null, 200, 0, false);
        Map<String, Long> actionCounts = new LinkedHashMap<>();
        for (DocumentModel d : recentOpen) {
            String act = (String) d.getPropertyValue(PROP_ACTION);
            if (act != null) {
                actionCounts.merge(act, 1L, Long::sum);
            }
        }
        String topAction = actionCounts.entrySet()
                                       .stream()
                                       .max(Map.Entry.comparingByValue())
                                       .map(Map.Entry::getKey)
                                       .orElse("");

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("openCount", openCount);
        stats.put("criticalCount", criticalCount);
        stats.put("retriedCount", retriedCount);
        stats.put("resolvedLast24h", resolved24h);
        stats.put("totalCount", totalCount);
        stats.put("topFailingAction", topAction);
        stats.put("openByAction", actionCounts);
        return stats;
    }

    @Override
    public long purgeExpired(CoreSession session) {
        EffectiveDlqConfig cfg = Framework.getService(BulkActionDlqConfigService.class).getEffectiveConfig(session);
        long purged = 0L;
        if (cfg.getRetentionResolvedDays() > 0) {
            Instant cutoff = Instant.now().minus(Duration.ofDays(cfg.getRetentionResolvedDays()));
            purged += purgeByQuery(session,
                    "SELECT * FROM " + DOCTYPE_DLQ + " WHERE " + PROP_TRIAGE_STATUS
                            + " IN ('RESOLVED', 'IGNORED') AND dc:modified < TIMESTAMP "
                            + NXQL.escapeString(NXQL_TIMESTAMP.format(cutoff)));
        }
        if (cfg.getRetentionOpenDays() > 0) {
            Instant cutoff = Instant.now().minus(Duration.ofDays(cfg.getRetentionOpenDays()));
            purged += purgeByQuery(session,
                    "SELECT * FROM " + DOCTYPE_DLQ + " WHERE " + PROP_TRIAGE_STATUS
                            + " NOT IN ('RESOLVED', 'IGNORED') AND dc:created < TIMESTAMP "
                            + NXQL.escapeString(NXQL_TIMESTAMP.format(cutoff)));
        }
        if (purged > 0) {
            session.save();
            log.info("Purged {} expired BulkActionDLQ document(s)", purged);
        }
        return purged;
    }

    private long purgeByQuery(CoreSession session, String nxql) {
        long removed = 0L;
        DocumentModelList batch;
        do {
            batch = session.query(nxql, null, 100, 0, false);
            for (DocumentModel doc : batch) {
                session.removeDocument(doc.getRef());
                removed++;
            }
            if (!batch.isEmpty()) {
                session.save();
            }
        } while (batch.size() == 100);
        return removed;
    }

    private long countQuery(CoreSession session, String nxql) {
        return session.query(nxql, null, 1, 0, true).totalSize();
    }

    private DocumentModel ensureDateShardedFolder(CoreSession session, Instant now) {
        BulkActionDlqConfigService cfgService = Framework.getService(BulkActionDlqConfigService.class);
        cfgService.getOrCreateRootDocument(session);

        ZonedDateTime utc = now.atZone(ZoneOffset.UTC);
        String year = String.format("%04d", utc.getYear());
        String month = String.format("%02d", utc.getMonthValue());

        String yearPath = DLQ_ROOT_PATH + "/" + year;
        if (!session.exists(new PathRef(yearPath))) {
            DocumentModel y = session.createDocumentModel(DLQ_ROOT_PATH, year, DOCTYPE_DLQ_FOLDER);
            y.setPropertyValue("dc:title", year);
            session.createDocument(y);
        }
        String monthPath = yearPath + "/" + month;
        if (!session.exists(new PathRef(monthPath))) {
            DocumentModel m = session.createDocumentModel(yearPath, month, DOCTYPE_DLQ_FOLDER);
            m.setPropertyValue("dc:title", year + "-" + month);
            return session.createDocument(m);
        }
        return session.getDocument(new PathRef(monthPath));
    }

    private boolean isExclusiveActionRunning(String action, String repository) {
        try {
            BulkAdminService admin = Framework.getService(BulkAdminService.class);
            if (admin == null || !admin.isExclusive(action)) {
                return false;
            }
            KeyValueService kvs = Framework.getService(KeyValueService.class);
            if (kvs == null) {
                return false;
            }
            KeyValueStore bulkKv = kvs.getKeyValueStore(BULK_KV_STORE_NAME);
            String existingCmd = bulkKv.getString(EXCLUSIVE_PREFIX + action + ":" + repository);
            if (existingCmd == null) {
                return false;
            }
            BulkService bulkService = Framework.getService(BulkService.class);
            BulkStatus.State st = bulkService.getStatus(existingCmd).getState();
            return st != BulkStatus.State.UNKNOWN && st != BulkStatus.State.COMPLETED
                    && st != BulkStatus.State.ABORTED;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private Replayability assessReplayability(String action, BulkCommand command, String scrollerType) {
        if (SCROLLER_EXTERNAL.equals(scrollerType)) {
            return new Replayability(false,
                    "External scroller commands have no NXQL query and must be re-triggered from their external producer.");
        }
        if (command == null) {
            return new Replayability(false,
                    "Original BulkCommand payload was unavailable (expired before capture). Supply an override query to re-run.");
        }
        BulkAdminService admin = Framework.getService(BulkAdminService.class);
        if (admin != null && !admin.getActions().contains(action)) {
            return new Replayability(false, "Bulk action '" + action + "' is no longer registered on this server.");
        }
        return new Replayability(true, null);
    }

    private record Replayability(boolean replayable, String reason) {
    }

    private static String resolveScrollerType(BulkCommand command) {
        if (command == null) {
            return SCROLLER_DOCUMENT;
        }
        if (command.useExternalScroller()) {
            return SCROLLER_EXTERNAL;
        }
        if (command.useGenericScroller()) {
            return SCROLLER_GENERIC;
        }
        return SCROLLER_DOCUMENT;
    }

    private static String resolveEffectiveUsername(CoreSession session, BulkActionDlqAdapter dlq,
            boolean runAsOriginalUser) {
        if (runAsOriginalUser && StringUtils.isNotBlank(dlq.getUsername())
                && (BulkDlqSecurityHelper.isAdministrator(session)
                        || dlq.getUsername().equals(session.getPrincipal().getName()))) {
            return dlq.getUsername();
        }
        return session.getPrincipal().getName();
    }

    private static List<CapturedErrorDelta> redactDeltas(List<CapturedErrorDelta> deltas,
            SensitiveDataRedactor redactor) {
        if (deltas == null || deltas.isEmpty()) {
            return List.of();
        }
        List<CapturedErrorDelta> out = new ArrayList<>(deltas.size());
        for (CapturedErrorDelta d : deltas) {
            out.add(new CapturedErrorDelta(d.getTimestampMillis(), d.getErrorCount(), d.getErrorCode(),
                    redactor.redactText(d.getErrorMessage()), d.getProcessed(), d.getSkipCount()));
        }
        return out;
    }

    private static BulkCommand decodeCommandSafe(byte[] bytes) {
        try {
            return BulkCodecs.getCommandCodec().decode(bytes);
        } catch (RuntimeException e) {
            log.warn("Unable to decode BulkCommand Avro payload", e);
            return null;
        }
    }

    private static String resolveRepository(BulkCommand command) {
        if (command != null && StringUtils.isNotBlank(command.getRepository())) {
            return command.getRepository();
        }
        RepositoryManager rm = Framework.getService(RepositoryManager.class);
        return rm != null ? rm.getDefaultRepositoryName() : "default";
    }

    private static String resolveNodeId() {
        String prop = Framework.getProperty("repository.clustering.id");
        if (StringUtils.isNotBlank(prop)) {
            return prop;
        }
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException e) {
            return "local";
        }
    }

    private static String toPrettyJson(Object obj) {
        try {
            return MAPPER.writeValueAsString(obj != null ? obj : Collections.emptyMap());
        } catch (JsonProcessingException e) {
            return "{}";
        }
    }

    private void fireEvent(CoreSession session, DocumentModel doc, String eventId) {
        EventService es = Framework.getService(EventService.class);
        if (es != null) {
            DocumentEventContext ctx = new DocumentEventContext(session, session.getPrincipal(), doc);
            es.fireEvent(ctx.newEvent(eventId));
        }
    }

    private void writeAudit(CoreSession session, DocumentModel doc, String eventId, String comment) {
        AuditLogger auditLogger = Framework.getService(AuditLogger.class);
        if (auditLogger == null) {
            return;
        }
        try {
            LogEntry entry = auditLogger.newLogEntry();
            entry.setEventId(eventId);
            entry.setCategory(AUDIT_CATEGORY);
            entry.setPrincipalName(session.getPrincipal() != null ? session.getPrincipal().getName() : "system");
            entry.setDocUUID(doc.getId());
            entry.setDocPath(doc.getPathAsString());
            entry.setDocType(doc.getType());
            entry.setRepositoryId(session.getRepositoryName());
            entry.setEventDate(new Date());
            entry.setComment(comment);
            auditLogger.addLogEntries(Collections.singletonList(entry));
        } catch (RuntimeException e) {
            log.debug("Audit logger unavailable for event={}", eventId, e);
        }
    }

    private static void inc(Counter c) {
        if (c != null) {
            c.inc();
        }
    }

    private static <T> T runInTransactionAndPrivileged(String repoName,
            java.util.function.Function<CoreSession, T> action) {
        if (TransactionHelper.isTransactionActive()) {
            return CoreInstance.doPrivileged(repoName, action::apply);
        }
        return TransactionHelper.runInTransaction(() -> CoreInstance.doPrivileged(repoName, action::apply));
    }
}
