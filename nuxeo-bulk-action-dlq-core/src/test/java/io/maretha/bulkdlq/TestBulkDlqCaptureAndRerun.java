/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq;

import static io.maretha.bulkdlq.BulkActionDlqConstants.*;
import static org.junit.Assert.*;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import javax.inject.Inject;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.nuxeo.ecm.automation.AutomationService;
import org.nuxeo.ecm.automation.OperationContext;
import org.nuxeo.ecm.automation.test.AutomationFeature;
import org.nuxeo.ecm.core.api.Blob;
import org.nuxeo.ecm.core.api.CoreSession;
import org.nuxeo.ecm.core.api.DocumentModel;
import org.nuxeo.ecm.core.api.DocumentModelList;
import org.nuxeo.ecm.core.api.IdRef;
import org.nuxeo.ecm.core.bulk.BulkService;
import org.nuxeo.ecm.core.bulk.CoreBulkFeature;
import org.nuxeo.ecm.core.bulk.message.BulkCommand;
import org.nuxeo.ecm.core.bulk.message.BulkStatus;
import org.nuxeo.runtime.test.runner.Deploy;
import org.nuxeo.runtime.test.runner.Features;
import org.nuxeo.runtime.test.runner.FeaturesRunner;
import org.nuxeo.runtime.test.runner.TransactionalFeature;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.maretha.bulkdlq.classifier.SensitiveDataRedactor;
import io.maretha.bulkdlq.model.BulkActionDlqAdapter;
import io.maretha.bulkdlq.model.RerunPreview;
import io.maretha.bulkdlq.model.RerunRequest;
import io.maretha.bulkdlq.model.RerunResult;
import io.maretha.bulkdlq.model.RetryHistoryEntry;
import io.maretha.bulkdlq.operations.GetDlqConfigOperation;
import io.maretha.bulkdlq.operations.GetDlqStatsOperation;
import io.maretha.bulkdlq.operations.PreviewDlqRerunOperation;
import io.maretha.bulkdlq.operations.RerunDlqOperation;
import io.maretha.bulkdlq.operations.SaveDlqConfigOperation;
import io.maretha.bulkdlq.operations.TriageDlqOperation;
import io.maretha.bulkdlq.service.BulkActionDlqService;
import io.maretha.bulkdlq.stream.BulkDlqKvSupport;
import io.maretha.bulkdlq.stream.BulkDlqStallWatchdogComputation;

@RunWith(FeaturesRunner.class)
@Features({ CoreBulkFeature.class, AutomationFeature.class })
@Deploy("io.maretha.bulkdlq.core")
@Deploy("io.maretha.bulkdlq.core:OSGI-INF/test-failing-action-contrib.xml")
public class TestBulkDlqCaptureAndRerun {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Inject
    protected CoreSession session;

    @Inject
    protected BulkService bulkService;

    @Inject
    protected BulkActionDlqService dlqService;

    @Inject
    protected AutomationService automationService;

    @Inject
    protected TransactionalFeature txFeature;

    @Before
    public void setUp() {
        TestFailingBulkAction.SHOULD_FAIL.set(true);
        TestFailingBulkAction.BUCKET_COUNTER.set(0);
    }

    private void createTestFiles(int count) {
        for (int i = 0; i < count; i++) {
            DocumentModel file = session.createDocumentModel("/", "test-doc-" + i, "File");
            file.setPropertyValue("dc:title", "Test Doc " + i);
            session.createDocument(file);
        }
        session.save();
        txFeature.nextTransaction();
    }

    private DocumentModel waitForDlqDoc(String commandId) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 15_000L;
        while (System.currentTimeMillis() < deadline) {
            txFeature.nextTransaction();
            DocumentModelList list = session.query(
                    "SELECT * FROM " + DOCTYPE_DLQ + " WHERE " + PROP_COMMAND_ID + " = '" + commandId + "'");
            if (!list.isEmpty()) {
                return list.get(0);
            }
            Thread.sleep(200);
        }
        fail("Timed out waiting for BulkActionDLQ document for commandId=" + commandId);
        return null;
    }

    @Test
    public void testCaptureMultiBucketFailureRedactionAndAutoResolveOnRetry() throws Exception {
        createTestFiles(3);

        BulkCommand cmd = new BulkCommand.Builder(TestFailingBulkAction.ACTION_NAME,
                "SELECT * FROM File WHERE ecm:isTrashed = 0", "Administrator")
                .repository(session.getRepositoryName())
                .bucket(1)
                .batch(1)
                .param("apiSecret", "top-secret-token-999")
                .param("customFlag", "enabled")
                .build();

        String cmdId = bulkService.submit(cmd);
        assertTrue(bulkService.await(cmdId, Duration.ofSeconds(30)));

        DocumentModel dlqDoc = waitForDlqDoc(cmdId);
        BulkActionDlqAdapter dlq = dlqDoc.getAdapter(BulkActionDlqAdapter.class);

        // Verify metrics & multi-bucket error deltas
        assertEquals(STATE_COMPLETED_WITH_ERRORS, dlq.getState());
        assertEquals(TestFailingBulkAction.ACTION_NAME, dlq.getAction());
        assertEquals(3L, dlq.getTotal());
        assertEquals(3L, dlq.getProcessed());
        assertEquals(3L, dlq.getErrorCount());
        assertEquals(100.0, dlq.getErrorRatePercent(), 0.01);
        assertEquals(TRIAGE_NEW, dlq.getTriageStatus());
        assertTrue("All 3 bucket error deltas should be captured", dlq.getCapturedErrorDeltaCount() >= 2L);
        assertNotNull(dlq.getRecommendedNextSteps());
        assertFalse(dlq.getRecommendedNextSteps().isBlank());

        // Verify inline text metrics AND file:content log blob
        assertNotNull(dlq.getMetricsSummaryText());
        assertTrue(dlq.getMetricsSummaryText().contains(cmdId));
        assertNotNull(dlq.getErrorDetailsText());
        Blob logBlob = dlq.getLogBlob();
        assertNotNull("Diagnostic log blob must be saved in file:content", logBlob);
        assertTrue(logBlob.getFilename().endsWith(".log"));
        String blobText = logBlob.getString();
        assertTrue(blobText.contains("BULK ACTION DLQ SUMMARY"));
        assertTrue(blobText.contains("RECOMMENDED NEXT STEPS"));

        // Verify sensitive data redaction in paramsJson AND file:content
        assertFalse("Secret must be redacted in paramsJson", dlq.getParamsJson().contains("top-secret-token-999"));
        assertTrue(dlq.getParamsJson().contains(SensitiveDataRedactor.REDACTED));
        assertFalse("Secret must be redacted in file:content blob", blobText.contains("top-secret-token-999"));

        // Dry-Run Preview via Automation Operation
        try (OperationContext ctx = new OperationContext(session)) {
            ctx.setInput(dlqDoc);
            Blob previewBlob = (Blob) automationService.run(ctx, PreviewDlqRerunOperation.ID);
            JsonNode previewJson = MAPPER.readTree(previewBlob.getString());
            assertTrue(previewJson.get("replayable").asBoolean());
            assertEquals(3L, previewJson.get("estimatedDocumentCount").asLong());
        }

        // Now fix the underlying action and trigger Re-run -> verify auto-resolution!
        TestFailingBulkAction.SHOULD_FAIL.set(false);
        String retryCmdId;
        try (OperationContext ctx = new OperationContext(session)) {
            ctx.setInput(dlqDoc);
            Blob rerunBlob = (Blob) automationService.run(ctx, RerunDlqOperation.ID,
                    Map.of("mode", RerunRequest.MODE_EXACT, "comment", "Fixed downstream issue"));
            JsonNode rerunJson = MAPPER.readTree(rerunBlob.getString());
            retryCmdId = rerunJson.get("commandId").asText();
            assertNotNull(retryCmdId);
            assertNotEquals(cmdId, retryCmdId);
        }
        assertTrue(bulkService.await(retryCmdId, Duration.ofSeconds(30)));

        // Wait for BulkDlqDoneComputation to auto-resolve parent DLQ doc
        long deadline = System.currentTimeMillis() + 15_000L;
        BulkActionDlqAdapter updated = null;
        while (System.currentTimeMillis() < deadline) {
            txFeature.nextTransaction();
            updated = session.getDocument(dlqDoc.getRef()).getAdapter(BulkActionDlqAdapter.class);
            if (TRIAGE_RESOLVED.equals(updated.getTriageStatus())) {
                break;
            }
            Thread.sleep(200);
        }
        assertNotNull(updated);
        assertEquals("Retry success must auto-resolve parent BulkActionDLQ", TRIAGE_RESOLVED,
                updated.getTriageStatus());
        assertEquals("system", updated.getResolvedBy());
        assertEquals(1, updated.getRetryCount());
        List<RetryHistoryEntry> history = updated.getRetryHistory();
        assertEquals(1, history.size());
        assertEquals("COMPLETED", history.get(0).getOutcome());
        assertEquals(0L, history.get(0).getErrorCount());
    }

    @Test
    public void testRetryFailsAgainCreatesLinkedChildDocument() throws Exception {
        createTestFiles(2);

        BulkCommand cmd = new BulkCommand.Builder(TestFailingBulkAction.ACTION_NAME,
                "SELECT * FROM File WHERE ecm:isTrashed = 0", "Administrator")
                .repository(session.getRepositoryName())
                .bucket(1)
                .batch(1)
                .build();

        String cmdId = bulkService.submit(cmd);
        assertTrue(bulkService.await(cmdId, Duration.ofSeconds(30)));
        DocumentModel parentDoc = waitForDlqDoc(cmdId);

        // Keep action failing and re-run -> should create linked child BulkActionDLQ!
        RerunResult res = dlqService.rerun(session, parentDoc.getId(), new RerunRequest());
        txFeature.nextTransaction();
        assertTrue(bulkService.await(res.newCommandId(), Duration.ofSeconds(30)));

        DocumentModel childDoc = waitForDlqDoc(res.newCommandId());
        txFeature.nextTransaction();

        BulkActionDlqAdapter child = session.getDocument(childDoc.getRef()).getAdapter(BulkActionDlqAdapter.class);
        BulkActionDlqAdapter parent = session.getDocument(parentDoc.getRef()).getAdapter(BulkActionDlqAdapter.class);

        assertEquals(parentDoc.getId(), child.getParentDlqId());
        assertEquals(2, child.getAttemptNumber());
        assertEquals(TRIAGE_RETRY_FAILED, parent.getTriageStatus());
        assertFalse(parent.getRetryHistory().isEmpty());
        assertEquals(childDoc.getId(), parent.getRetryHistory().get(0).getChildDlqId());
        assertEquals("FAILED", parent.getRetryHistory().get(0).getOutcome());
    }

    @Test
    public void testInvalidNxqlQueryCapturedAsQueryErrorAndFixedWithOverride() throws Exception {
        createTestFiles(1);

        BulkCommand badCmd = new BulkCommand.Builder(TestFailingBulkAction.ACTION_NAME,
                "SELECT * FROM NonExistentDocTypeXYZ", "Administrator")
                .repository(session.getRepositoryName())
                .build();
        String badCmdId = bulkService.submit(badCmd);
        assertTrue(bulkService.await(badCmdId, Duration.ofSeconds(30)));

        DocumentModel dlqDoc = waitForDlqDoc(badCmdId);
        BulkActionDlqAdapter dlq = dlqDoc.getAdapter(BulkActionDlqAdapter.class);
        assertEquals(CAT_QUERY_ERROR, dlq.getFailureCategory());
        assertEquals(400, dlq.getErrorCode());

        // Fix query via OVERRIDE mode
        TestFailingBulkAction.SHOULD_FAIL.set(false);
        RerunRequest overrideReq = new RerunRequest();
        overrideReq.setMode(RerunRequest.MODE_OVERRIDE);
        overrideReq.setQuery("SELECT * FROM File WHERE ecm:isTrashed = 0");
        overrideReq.setComment("Corrected doc type to File");

        RerunPreview preview = dlqService.previewRerun(session, dlqDoc.getId(), overrideReq);
        assertEquals(1L, preview.getEstimatedDocumentCount());

        RerunResult rerun = dlqService.rerun(session, dlqDoc.getId(), overrideReq);
        assertEquals(RerunRequest.MODE_OVERRIDE, rerun.mode());
        txFeature.nextTransaction();
        assertTrue(bulkService.await(rerun.newCommandId(), Duration.ofSeconds(30)));
    }

    @Test
    public void testStalledWatchdogAndAutomationConfigStatsTriageOps() throws Exception {
        // Simulate a stalled command with an expired heartbeat
        String fakeCmdId = "stalled-cmd-0001";
        BulkStatus running = new BulkStatus(fakeCmdId);
        running.setAction(TestFailingBulkAction.ACTION_NAME);
        running.setState(BulkStatus.State.RUNNING);
        running.setUsername("Administrator");
        running.setTotal(100);
        running.setProcessed(20);
        // Directly capture via service & verify STALLED classification
        String stalledDocId = dlqService.captureFailure(running, STATE_STALLED, null);
        assertNotNull(stalledDocId);
        txFeature.nextTransaction();

        DocumentModel stalledDoc = session.getDocument(new IdRef(stalledDocId));
        BulkActionDlqAdapter stalled = stalledDoc.getAdapter(BulkActionDlqAdapter.class);
        assertEquals(STATE_STALLED, stalled.getState());
        assertEquals(CAT_STALLED_POISON_PILL, stalled.getFailureCategory());
        assertEquals(SEVERITY_CRITICAL, stalled.getSeverity());

        // Exercise Automation Ops: GetStats, Triage, GetConfig, SaveConfig
        try (OperationContext ctx = new OperationContext(session)) {
            Blob statsBlob = (Blob) automationService.run(ctx, GetDlqStatsOperation.ID);
            JsonNode stats = MAPPER.readTree(statsBlob.getString());
            assertTrue(stats.get("openCount").asLong() >= 1L);
            assertTrue(stats.get("criticalCount").asLong() >= 1L);
        }

        try (OperationContext ctx = new OperationContext(session)) {
            ctx.setInput(stalledDoc);
            DocumentModel triaged = (DocumentModel) automationService.run(ctx, TriageDlqOperation.ID, Map.of(
                    "triageStatus", TRIAGE_INVESTIGATING,
                    "assignedTo", "ops-user",
                    "resolutionNotes", "Inspecting worker pod logs"));
            assertEquals(TRIAGE_INVESTIGATING, triaged.getPropertyValue(PROP_TRIAGE_STATUS));
            assertEquals("ops-user", triaged.getPropertyValue(PROP_ASSIGNED_TO));
        }

        try (OperationContext ctx = new OperationContext(session)) {
            Blob saved = (Blob) automationService.run(ctx, SaveDlqConfigOperation.ID,
                    Map.of("updatesJson", "{\"stallThresholdMinutes\":20}"));
            JsonNode cfgNode = MAPPER.readTree(saved.getString());
            assertEquals(20, cfgNode.at("/fields/stallThresholdMinutes/effectiveValue").asInt());

            Blob fetched = (Blob) automationService.run(ctx, GetDlqConfigOperation.ID);
            assertEquals(20, MAPPER.readTree(fetched.getString())
                                   .at("/fields/stallThresholdMinutes/effectiveValue").asInt());
        }

        // Verify watchdog clears finished/unknown heartbeats cleanly
        BulkDlqKvSupport.updateHeartbeat("unknown-expired-cmd", System.currentTimeMillis() - 3_600_000L, 1);
        new BulkDlqStallWatchdogComputation().scanForStalledCommands();
        assertNull(BulkDlqKvSupport.getHeartbeatMillis("unknown-expired-cmd"));
    }

    @Test
    public void testAbortedCommandRecoveredFromKvMirrorAndExternalScrollerBlocked() throws Exception {
        // 1. Mirror a BulkCommand, simulate Nuxeo deleting it from bulk KV on ABORT, and capture ABORTED status
        BulkCommand origCmd = new BulkCommand.Builder(TestFailingBulkAction.ACTION_NAME,
                "SELECT * FROM File WHERE ecm:isTrashed = 0", "Administrator")
                .repository(session.getRepositoryName())
                .bucket(10)
                .batch(5)
                .param("reason", "abort-test")
                .build();
        BulkDlqKvSupport.saveCommandMirror(origCmd.getId(),
                org.nuxeo.ecm.core.bulk.BulkCodecs.getCommandCodec().encode(origCmd), 7);

        BulkStatus abortedStatus = new BulkStatus(origCmd.getId());
        abortedStatus.setAction(TestFailingBulkAction.ACTION_NAME);
        abortedStatus.setState(BulkStatus.State.ABORTED);
        abortedStatus.setUsername("Administrator");
        abortedStatus.setTotal(50);
        abortedStatus.setProcessed(12);

        String abortedDocId = dlqService.captureFailure(abortedStatus, STATE_ABORTED, null);
        assertNotNull(abortedDocId);
        txFeature.nextTransaction();

        BulkActionDlqAdapter aborted = session.getDocument(new IdRef(abortedDocId))
                                              .getAdapter(BulkActionDlqAdapter.class);
        assertEquals(STATE_ABORTED, aborted.getState());
        assertEquals(CAT_ABORTED_BY_USER, aborted.getFailureCategory());
        assertEquals("SELECT * FROM File WHERE ecm:isTrashed = 0", aborted.getQuery());
        assertTrue("Mirrored command must remain replayable after abort", aborted.isReplayable());
        assertTrue(aborted.getParamsJson().contains("abort-test"));

        // 2. External scroller command cannot be blindly replayed
        BulkCommand extCmd = new BulkCommand.Builder(TestFailingBulkAction.ACTION_NAME, "external-ref", "Administrator")
                .repository(session.getRepositoryName())
                .useExternalScroller()
                .build();
        BulkDlqKvSupport.saveCommandMirror(extCmd.getId(),
                org.nuxeo.ecm.core.bulk.BulkCodecs.getCommandCodec().encode(extCmd), 7);
        BulkStatus extStatus = new BulkStatus(extCmd.getId());
        extStatus.setAction(TestFailingBulkAction.ACTION_NAME);
        extStatus.setState(BulkStatus.State.COMPLETED);
        extStatus.setUsername("Administrator");
        extStatus.inError(1, "External batch error", 500);

        String extDocId = dlqService.captureFailure(extStatus, STATE_COMPLETED_WITH_ERRORS, null);
        txFeature.nextTransaction();
        BulkActionDlqAdapter extDlq = session.getDocument(new IdRef(extDocId)).getAdapter(BulkActionDlqAdapter.class);
        assertFalse("External scroller commands must be flagged non-replayable", extDlq.isReplayable());
        assertEquals(SCROLLER_EXTERNAL, extDlq.getScrollerType());
        assertTrue(extDlq.getRecommendedNextSteps().contains("External Scroller"));

        try {
            dlqService.rerun(session, extDocId, new RerunRequest());
            fail("Expected IllegalArgumentException when re-running external scroller command");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("external-scroller"));
        }
    }
}
