/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.stream;

import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.apache.commons.collections4.map.PassiveExpiringMap;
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

/**
 * Independent consumer on {@code bulk/status} that:
 * <ul>
 *   <li>Buffers every per-bucket {@link BulkStatus} delta with {@code hasError()} before {@code BulkStatus.merge()}
 *       discards error messages after the first one.</li>
 *   <li>Updates a throttled progress heartbeat in {@code bulkDlq} KV so the Stall Watchdog only flags truly
 *       frozen/poison-pill jobs.</li>
 * </ul>
 */
public class BulkDlqStatusDeltaComputation extends AbstractComputation {

    private static final Logger log = LogManager.getLogger(BulkDlqStatusDeltaComputation.class);

    public static final String NAME = "bulkDlq/statusCapture";

    private static final long HEARTBEAT_THROTTLE_MS = 30_000L;

    protected Codec<BulkStatus> codec;
    protected final Map<String, Long> lastHeartbeatWrite = new PassiveExpiringMap<>(10, TimeUnit.MINUTES);

    public BulkDlqStatusDeltaComputation() {
        super(NAME, 1, 0);
    }

    @Override
    public void init(ComputationContext context) {
        super.init(context);
        this.codec = BulkCodecs.getStatusCodec();
    }

    @Override
    public void processRecord(ComputationContext context, String inputStreamName, Record record) {
        try {
            BulkActionDlqConfigService cfgService = Framework.getService(BulkActionDlqConfigService.class);
            EffectiveDlqConfig cfg = cfgService != null ? cfgService.getEffectiveConfig() : null;
            if (cfg != null && !cfg.isEnabled()) {
                context.askForCheckpoint();
                return;
            }
            BulkStatus status = codec.decode(record.getData());
            if (status == null || status.getId() == null) {
                context.askForCheckpoint();
                return;
            }
            String cmdId = status.getId();
            int ttlDays = cfg != null ? cfg.getKvTtlDays() : 7;
            int maxDeltas = cfg != null ? cfg.getMaxErrorDeltasPerCommand() : 500;

            if (status.hasError()) {
                CapturedErrorDelta delta = new CapturedErrorDelta(
                        System.currentTimeMillis(),
                        status.getErrorCount(),
                        status.getErrorCode(),
                        status.getErrorMessage(),
                        status.getProcessed(),
                        status.getSkipCount());
                BulkDlqKvSupport.appendErrorDelta(cmdId, delta, maxDeltas, ttlDays);
            }

            if (cfg == null || cfg.isCaptureStalled()) {
                BulkStatus.State st = status.getState();
                if (st == BulkStatus.State.COMPLETED || st == BulkStatus.State.ABORTED) {
                    BulkDlqKvSupport.clearHeartbeat(cmdId);
                    lastHeartbeatWrite.remove(cmdId);
                } else {
                    long now = System.currentTimeMillis();
                    Long prev = lastHeartbeatWrite.get(cmdId);
                    if (prev == null || (now - prev) >= HEARTBEAT_THROTTLE_MS) {
                        BulkDlqKvSupport.updateHeartbeat(cmdId, now, ttlDays);
                        lastHeartbeatWrite.put(cmdId, now);
                    }
                }
            }
        } catch (RuntimeException e) {
            log.warn("BulkDlqStatusDeltaCapture failed for record key={}", record.getKey(), e);
        }
        context.askForCheckpoint();
    }
}
