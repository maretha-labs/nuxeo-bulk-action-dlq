/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq;

import static org.nuxeo.ecm.core.bulk.BulkServiceImpl.STATUS_STREAM;
import static org.nuxeo.lib.stream.computation.AbstractComputation.INPUT_1;
import static org.nuxeo.lib.stream.computation.AbstractComputation.OUTPUT_1;

import java.io.Serializable;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import org.nuxeo.ecm.core.api.CoreSession;
import org.nuxeo.ecm.core.bulk.action.computation.AbstractBulkComputation;
import org.nuxeo.lib.stream.computation.Topology;
import org.nuxeo.runtime.stream.StreamProcessorTopology;

/**
 * Toggleable bulk action used in integration tests to simulate multi-bucket errors and clean retries.
 */
public class TestFailingBulkAction implements StreamProcessorTopology {

    public static final String ACTION_NAME = "testDlqAction";
    public static final String ACTION_FULL_NAME = "bulk/" + ACTION_NAME;

    public static final AtomicBoolean SHOULD_FAIL = new AtomicBoolean(true);
    public static final AtomicInteger BUCKET_COUNTER = new AtomicInteger(0);

    @Override
    public Topology getTopology(Map<String, String> options) {
        return Topology.builder()
                       .addComputation(() -> new FailingComputation(ACTION_FULL_NAME),
                               Arrays.asList(INPUT_1 + ":" + ACTION_FULL_NAME, OUTPUT_1 + ":" + STATUS_STREAM))
                       .build();
    }

    public static class FailingComputation extends AbstractBulkComputation {
        public FailingComputation(String name) {
            super(name);
        }

        @Override
        protected void compute(CoreSession session, List<String> ids, Map<String, Serializable> properties) {
            int seq = BUCKET_COUNTER.incrementAndGet();
            if (SHOULD_FAIL.get()) {
                delta.inError(ids.size(), "Simulated bucket #" + seq + " failure for " + ids.get(0), 500);
            }
        }
    }
}
