/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.operations;

import static io.maretha.bulkdlq.BulkActionDlqConstants.TRIAGE_RETRIED;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.nuxeo.ecm.automation.core.Constants;
import org.nuxeo.ecm.automation.core.annotations.Context;
import org.nuxeo.ecm.automation.core.annotations.Operation;
import org.nuxeo.ecm.automation.core.annotations.OperationMethod;
import org.nuxeo.ecm.automation.core.annotations.Param;
import org.nuxeo.ecm.core.api.Blob;
import org.nuxeo.ecm.core.api.CoreSession;
import org.nuxeo.ecm.core.api.DocumentModel;
import org.nuxeo.ecm.core.api.DocumentModelList;

import io.maretha.bulkdlq.model.BulkActionDlqAdapter;
import io.maretha.bulkdlq.model.RerunRequest;
import io.maretha.bulkdlq.model.RerunResult;
import io.maretha.bulkdlq.service.BulkActionDlqService;

@Operation(id = BatchRerunDlqOperation.ID, category = Constants.CAT_SERVICES, label = "Bulk DLQ: Batch Re-run",
        description = "Re-triggers multiple selected BulkActionDLQ documents (capped at 25 per batch), skipping non-replayable or already-running entries.")
public class BatchRerunDlqOperation {

    public static final String ID = "BulkDLQ.BatchRerun";
    private static final int MAX_BATCH_RERUN = 25;

    @Context
    protected CoreSession session;

    @Context
    protected BulkActionDlqService dlqService;

    @Param(name = "runAsOriginalUser", required = false)
    protected boolean runAsOriginalUser = false;

    @Param(name = "comment", required = false)
    protected String comment;

    @OperationMethod
    public Blob run(DocumentModelList docs) throws IOException {
        if (docs.size() > MAX_BATCH_RERUN) {
            throw new IllegalArgumentException(
                    "Batch re-run is limited to " + MAX_BATCH_RERUN + " BulkActionDLQ documents at a time.");
        }
        List<Map<String, Object>> results = new ArrayList<>();
        int submitted = 0;
        int skipped = 0;
        int failed = 0;

        for (DocumentModel doc : docs) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("dlqDocId", doc.getId());
            item.put("title", doc.getTitle());
            BulkActionDlqAdapter dlq = doc.getAdapter(BulkActionDlqAdapter.class);
            if (dlq == null) {
                item.put("status", "SKIPPED");
                item.put("reason", "Not a BulkActionDLQ document");
                skipped++;
                results.add(item);
                continue;
            }
            if (!dlq.isReplayable() || TRIAGE_RETRIED.equals(dlq.getTriageStatus())) {
                item.put("status", "SKIPPED");
                item.put("reason", !dlq.isReplayable() ? dlq.getNonReplayableReason() : "Retry already in progress");
                skipped++;
                results.add(item);
                continue;
            }
            try {
                RerunRequest req = new RerunRequest();
                req.setMode(RerunRequest.MODE_EXACT);
                req.setRunAsOriginalUser(runAsOriginalUser);
                req.setComment(comment);
                RerunResult res = dlqService.rerun(session, doc.getId(), req);
                item.put("status", "SUBMITTED");
                item.put("commandId", res.newCommandId());
                submitted++;
            } catch (RuntimeException e) {
                item.put("status", "ERROR");
                item.put("reason", e.getMessage());
                failed++;
            }
            results.add(item);
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("submitted", submitted);
        summary.put("skipped", skipped);
        summary.put("failed", failed);
        summary.put("results", results);
        return DlqJsonHelper.jsonBlob(summary);
    }
}
