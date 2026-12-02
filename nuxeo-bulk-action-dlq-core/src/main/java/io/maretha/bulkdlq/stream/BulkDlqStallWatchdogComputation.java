/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.stream;

import static io.maretha.bulkdlq.BulkActionDlqConstants.STATE_STALLED;

import java.time.Duration;
import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.nuxeo.ecm.core.bulk.BulkService;
import org.nuxeo.ecm.core.bulk.message.BulkStatus;
import org.nuxeo.lib.stream.computation.AbstractComputation;
import org.nuxeo.lib.stream.computation.ComputationContext;
import org.nuxeo.lib.stream.computation.Record;
import org.nuxeo.runtime.api.Framework;

import io.maretha.bulkdlq.config.BulkActionDlqConfigService;
import io.maretha.bulkdlq.config.EffectiveDlqConfig;
import io.maretha.bulkdlq.service.BulkActionDlqService;

/**
 * Single-leader cluster watchdog (active only on the non-spare computation instance) that detects
 * stalled/poison-pill bulk jobs whose worker thread terminated ({@code continueOnFailure=false})
 * without ever publishing to {@code bulk/done}.
 */
public class BulkDlqStallWatchdogComputation extends AbstractComputation {

    private static final Logger log = LogManager.getLogger(BulkDlqStallWatchdogComputation.class);

    public static final String NAME = "bulkDlq/stallWatchdog";
    private static final String TIMER_KEY = "stallCheck";
    private static final long CHECK_INTERVAL_MS = 60_000L;

    public BulkDlqStallWatchdogComputation() {
        super(NAME, 1, 0);
    }

    @Override
    public void init(ComputationContext context) {
        super.init(context);
        if (!context.isSpareComputation()) {
            context.setTimer(TIMER_KEY, System.currentTimeMillis() + CHECK_INTERVAL_MS);
        }
    }

    @Override
    public void processRecord(ComputationContext context, String inputStreamName, Record record) {
        // Driven by timer; bulk/done records simply advance offset
        context.askForCheckpoint();
    }

    @Override
    public void processTimer(ComputationContext context, String key, long timestamp) {
        try {
            scanForStalledCommands();
        } catch (RuntimeException e) {
            log.warn("BulkDlqStallWatchdog scan encountered error", e);
        } finally {
            context.setTimer(TIMER_KEY, System.currentTimeMillis() + CHECK_INTERVAL_MS);
        }
    }

    public int scanForStalledCommands() {
        BulkActionDlqConfigService cfgService = Framework.getService(BulkActionDlqConfigService.class);
        BulkActionDlqService dlqService = Framework.getService(BulkActionDlqService.class);
        BulkService bulkService = Framework.getService(BulkService.class);
        if (cfgService == null || dlqService == null || bulkService == null) {
            return 0;
        }
        EffectiveDlqConfig cfg = cfgService.getEffectiveConfig();
        if (!cfg.isEnabled() || !cfg.isCaptureStalled()) {
            return 0;
        }
        long thresholdMs = Duration.ofMinutes(cfg.getStallThresholdMinutes()).toMillis();
        long now = System.currentTimeMillis();
        int detected = 0;

        List<String> activeIds = BulkDlqKvSupport.listActiveHeartbeatCommandIds();
        for (String commandId : activeIds) {
            Long lastHb = BulkDlqKvSupport.getHeartbeatMillis(commandId);
            if (lastHb == null || (now - lastHb) < thresholdMs) {
                continue;
            }
            BulkStatus status = bulkService.getStatus(commandId);
            BulkStatus.State state = status.getState();
            if (state == BulkStatus.State.COMPLETED || state == BulkStatus.State.ABORTED
                    || state == BulkStatus.State.UNKNOWN) {
                BulkDlqKvSupport.clearHeartbeat(commandId);
                continue;
            }
            log.warn("Detected stalled Bulk Action command={} action={} state={} inactiveForMs={}",
                    commandId, status.getAction(), state, (now - lastHb));
            String parentDlqId = BulkDlqKvSupport.getParentDlqIdForRetry(commandId);
            dlqService.captureFailure(status, STATE_STALLED, parentDlqId);
            BulkDlqKvSupport.clearHeartbeat(commandId);
            if (parentDlqId != null) {
                BulkDlqKvSupport.clearRetryLink(commandId);
            }
            detected++;
        }
        return detected;
    }
}
