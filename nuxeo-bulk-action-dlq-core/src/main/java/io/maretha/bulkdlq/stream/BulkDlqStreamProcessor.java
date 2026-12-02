/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.stream;

import static org.nuxeo.ecm.core.bulk.BulkServiceImpl.COMMAND_STREAM;
import static org.nuxeo.ecm.core.bulk.BulkServiceImpl.DONE_STREAM;
import static org.nuxeo.ecm.core.bulk.BulkServiceImpl.STATUS_STREAM;
import static org.nuxeo.lib.stream.computation.AbstractComputation.INPUT_1;

import java.util.Collections;
import java.util.Map;

import org.nuxeo.lib.stream.computation.Topology;
import org.nuxeo.runtime.stream.StreamProcessorTopology;

/**
 * Isolated Nuxeo Stream topology tapping {@code bulk/command}, {@code bulk/status}, and {@code bulk/done}
 * with independent consumer groups so DLQ processing never impacts Nuxeo's core {@code bulkServiceProcessor}.
 */
public class BulkDlqStreamProcessor implements StreamProcessorTopology {

    @Override
    public Topology getTopology(Map<String, String> options) {
        return Topology.builder()
                       .addComputation(BulkDlqCommandCaptureComputation::new,
                               Collections.singletonList(INPUT_1 + ":" + COMMAND_STREAM))
                       .addComputation(BulkDlqStatusDeltaComputation::new,
                               Collections.singletonList(INPUT_1 + ":" + STATUS_STREAM))
                       .addComputation(BulkDlqDoneComputation::new,
                               Collections.singletonList(INPUT_1 + ":" + DONE_STREAM))
                       .addComputation(BulkDlqStallWatchdogComputation::new,
                               Collections.singletonList(INPUT_1 + ":" + DONE_STREAM))
                       .build();
    }
}
