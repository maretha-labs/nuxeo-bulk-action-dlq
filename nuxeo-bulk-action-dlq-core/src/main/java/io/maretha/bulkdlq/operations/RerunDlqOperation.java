/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.operations;

import java.io.IOException;

import org.nuxeo.ecm.automation.core.Constants;
import org.nuxeo.ecm.automation.core.annotations.Context;
import org.nuxeo.ecm.automation.core.annotations.Operation;
import org.nuxeo.ecm.automation.core.annotations.OperationMethod;
import org.nuxeo.ecm.automation.core.annotations.Param;
import org.nuxeo.ecm.core.api.Blob;
import org.nuxeo.ecm.core.api.CoreSession;
import org.nuxeo.ecm.core.api.DocumentModel;

import io.maretha.bulkdlq.model.RerunRequest;
import io.maretha.bulkdlq.model.RerunResult;
import io.maretha.bulkdlq.service.BulkActionDlqService;

@Operation(id = RerunDlqOperation.ID, category = Constants.CAT_SERVICES, label = "Bulk DLQ: Re-run Bulk Action",
        description = "Safely re-triggers the failed bulk action (EXACT or OVERRIDE mode) with audit trail and automatic retry tracking.")
public class RerunDlqOperation {

    public static final String ID = "BulkDLQ.Rerun";

    @Context
    protected CoreSession session;

    @Context
    protected BulkActionDlqService dlqService;

    @Param(name = "mode", required = false)
    protected String mode = RerunRequest.MODE_EXACT;

    @Param(name = "query", required = false)
    protected String query;

    @Param(name = "paramsJson", required = false)
    protected String paramsJson;

    @Param(name = "batchSize", required = false)
    protected Integer batchSize;

    @Param(name = "bucketSize", required = false)
    protected Integer bucketSize;

    @Param(name = "batchTransactionTimeoutSeconds", required = false)
    protected Long batchTransactionTimeoutSeconds;

    @Param(name = "queryLimit", required = false)
    protected Long queryLimit;

    @Param(name = "scroller", required = false)
    protected String scroller;

    @Param(name = "runAsOriginalUser", required = false)
    protected boolean runAsOriginalUser = false;

    @Param(name = "comment", required = false)
    protected String comment;

    @OperationMethod
    public Blob run(DocumentModel doc) throws IOException {
        RerunRequest req = new RerunRequest();
        req.setMode(mode);
        req.setQuery(query);
        req.setParamsJson(paramsJson);
        req.setBatchSize(batchSize);
        req.setBucketSize(bucketSize);
        req.setBatchTransactionTimeoutSeconds(batchTransactionTimeoutSeconds);
        req.setQueryLimit(queryLimit);
        req.setScroller(scroller);
        req.setRunAsOriginalUser(runAsOriginalUser);
        req.setComment(comment);
        RerunResult result = dlqService.rerun(session, doc.getId(), req);
        return DlqJsonHelper.jsonBlob(result.toMap());
    }
}
