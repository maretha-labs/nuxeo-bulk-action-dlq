/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.stream;

import static io.maretha.bulkdlq.BulkActionDlqConstants.*;

import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.nuxeo.ecm.core.bulk.BulkCodecs;
import org.nuxeo.ecm.core.bulk.message.BulkStatus;
import org.nuxeo.lib.stream.codec.Codec;
import org.nuxeo.lib.stream.computation.AbstractComputation;
import org.nuxeo.lib.stream.computation.ComputationContext;
import org.nuxeo.lib.stream.computation.Record;
import org.nuxeo.runtime.api.Framework;

import io.maretha.bulkdlq.config.BulkActionDlqConfigService;
import io.maretha.bulkdlq.config.EffectiveDlqConfig;
import io.maretha.bulkdlq.model.CapturedErrorDelta;
import io.maretha.bulkdlq.service.BulkActionDlqService;

/**
 * Consumes {@code bulk/done} in its own consumer group:
 * <ul>
 *   <li>Auto-resolves parent {@code BulkActionDLQ} documents when a tracked retry completes cleanly.</li>
 *   <li>Creates a linked child {@code BulkActionDLQ} document when a tracked retry fails again.</li>
 *   <li>Captures initial failed, aborted, or query-limit-truncated bulk commands according to effective config.</li>
 * </ul>
 */
public class BulkDlqDoneComputation extends AbstractComputation {

    private static final Logger log = LogManager.getLogger(BulkDlqDoneComputation.class);

    public static final String NAME = "bulkDlq/doneHandler";

    protected Codec<BulkStatus> codec;

    public BulkDlqDoneComputation() {
        super(NAME, 1, 0);
    }

    @Override
    public void init(ComputationContext context) {
        super.init(context);
        this.codec = BulkCodecs.getStatusCodec();
    }

    @Override
    public void processRecord(ComputationContext context, String inputStreamName, Record record) {
        BulkStatus status = null;
        try {
            status = codec.decode(record.getData());
            if (status == null || status.getId() == null) {
                context.askForCheckpoint();
                return;
            }
            String commandId = status.getId();
            BulkActionDlqConfigService cfgService = Framework.getService(BulkActionDlqConfigService.class);
            BulkActionDlqService dlqService = Framework.getService(BulkActionDlqService.class);
            if (dlqService == null || cfgService == null) {
                context.askForCheckpoint();
                return;
            }
            EffectiveDlqConfig cfg = cfgService.getEffectiveConfig();
            String parentDlqId = BulkDlqKvSupport.getParentDlqIdForRetry(commandId);

            if (parentDlqId != null) {
                handleRetryCompletion(dlqService, status, parentDlqId, cfg);
                BulkDlqKvSupport.clearRetryLink(commandId);
            } else if (cfg.isEnabled()) {
                String dlqState = classifyDoneFailure(status, cfg);
                if (dlqState != null) {
                    awaitStreamsSettled(status, cfg);
                    dlqService.captureFailure(status, dlqState, null);
                }
            }
        } catch (RuntimeException e) {
            log.error("BulkDlqDoneComputation failed for command={}", status != null ? status.getId() : record.getKey(),
                    e);
        } finally {
            if (status != null && status.getId() != null) {
                BulkDlqKvSupport.cleanupCompletedCommand(status.getId());
            }
        }
        context.askForCheckpoint();
    }

    private void handleRetryCompletion(BulkActionDlqService dlqService, BulkStatus status, String parentDlqId,
            EffectiveDlqConfig cfg) {
        boolean failed = status.getState() == BulkStatus.State.ABORTED || status.hasError();
        if (!failed) {
            dlqService.recordRetrySuccess(parentDlqId, status);
        } else {
            String dlqState = status.getState() == BulkStatus.State.ABORTED ? STATE_ABORTED : STATE_COMPLETED_WITH_ERRORS;
            awaitStreamsSettled(status, cfg);
            dlqService.captureFailure(status, dlqState, parentDlqId);
        }
    }

    /**
     * Gives sibling stream taps ({@code bulkDlq/commandCapture} and {@code bulkDlq/statusCapture}) a brief
     * bounded window to flush in-flight records when {@code bulk/done} arrives milliseconds ahead of them.
     * Adds zero delay when the taps have already caught up.
     */
    private void awaitStreamsSettled(BulkStatus status, EffectiveDlqConfig cfg) {
        String commandId = status.getId();
        long expectedErrors = Math.max(0L, status.getErrorCount());
        int maxDeltas = Math.max(1, cfg.getMaxErrorDeltasPerCommand());
        long deadline = System.currentTimeMillis() + 1_000L;
        while (System.currentTimeMillis() < deadline) {
            boolean commandReady = BulkDlqKvSupport.getCommandAvro(commandId) != null;
            boolean deltasReady = true;
            if (expectedErrors > 0L) {
                List<CapturedErrorDelta> deltas = BulkDlqKvSupport.getErrorDeltas(commandId);
                long capturedErrorTotal = deltas.stream().mapToLong(CapturedErrorDelta::getErrorCount).sum();
                deltasReady = capturedErrorTotal >= expectedErrors || deltas.size() >= maxDeltas;
            }
            if (commandReady && deltasReady) {
                return;
            }
            try {
                Thread.sleep(25L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    static String classifyDoneFailure(BulkStatus status, EffectiveDlqConfig cfg) {
        if (status.getState() == BulkStatus.State.ABORTED) {
            return cfg.isCaptureAborted() ? STATE_ABORTED : null;
        }
        if (status.getState() == BulkStatus.State.COMPLETED) {
            if (status.hasError()) {
                return STATE_COMPLETED_WITH_ERRORS;
            }
            if (status.isQueryLimitReached() && cfg.isCaptureQueryLimitReached()) {
                return STATE_QUERY_LIMIT_REACHED;
            }
        }
        return null;
    }
}
