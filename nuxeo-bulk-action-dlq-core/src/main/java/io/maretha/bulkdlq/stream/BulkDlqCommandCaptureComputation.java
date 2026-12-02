/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.stream;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.nuxeo.ecm.core.bulk.BulkCodecs;
import org.nuxeo.ecm.core.bulk.message.BulkCommand;
import org.nuxeo.lib.stream.codec.Codec;
import org.nuxeo.lib.stream.computation.AbstractComputation;
import org.nuxeo.lib.stream.computation.ComputationContext;
import org.nuxeo.lib.stream.computation.Record;
import org.nuxeo.runtime.api.Framework;

import io.maretha.bulkdlq.config.BulkActionDlqConfigService;
import io.maretha.bulkdlq.config.EffectiveDlqConfig;

/**
 * Independent consumer on {@code bulk/command} that mirrors every submitted {@link BulkCommand}
 * into the {@code bulkDlq} KV store. This ensures that commands aborted via {@code BulkService.abort()}
 * (which deletes {@code command:{id}} from Nuxeo's {@code bulk} KV store) remain fully inspectable
 * and replayable in {@code BulkActionDLQ}.
 */
public class BulkDlqCommandCaptureComputation extends AbstractComputation {

    private static final Logger log = LogManager.getLogger(BulkDlqCommandCaptureComputation.class);

    public static final String NAME = "bulkDlq/commandCapture";

    protected Codec<BulkCommand> codec;

    public BulkDlqCommandCaptureComputation() {
        super(NAME, 1, 0);
    }

    @Override
    public void init(ComputationContext context) {
        super.init(context);
        this.codec = BulkCodecs.getCommandCodec();
    }

    @Override
    public void processRecord(ComputationContext context, String inputStreamName, Record record) {
        try {
            BulkActionDlqConfigService cfgService = Framework.getService(BulkActionDlqConfigService.class);
            EffectiveDlqConfig cfg = cfgService != null ? cfgService.getEffectiveConfig() : null;
            if (cfg == null || cfg.isEnabled()) {
                byte[] data = record.getData();
                BulkCommand cmd = codec.decode(data);
                if (cmd != null && cmd.getId() != null) {
                    int ttl = cfg != null ? cfg.getKvTtlDays() : 7;
                    BulkDlqKvSupport.saveCommandMirror(cmd.getId(), data, ttl);
                    if (cfg == null || cfg.isCaptureStalled()) {
                        BulkDlqKvSupport.updateHeartbeat(cmd.getId(), System.currentTimeMillis(), ttl);
                    }
                }
            }
        } catch (RuntimeException e) {
            log.warn("BulkDlqCommandCapture failed for record key={}", record.getKey(), e);
        }
        context.askForCheckpoint();
    }
}
