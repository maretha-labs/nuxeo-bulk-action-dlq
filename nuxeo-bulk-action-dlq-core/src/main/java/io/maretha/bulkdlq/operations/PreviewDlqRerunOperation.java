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

import io.maretha.bulkdlq.model.RerunPreview;
import io.maretha.bulkdlq.model.RerunRequest;
import io.maretha.bulkdlq.service.BulkActionDlqService;

@Operation(id = PreviewDlqRerunOperation.ID, category = Constants.CAT_SERVICES, label = "Bulk DLQ: Dry-Run Preview",
        description = "Evaluates matched document count, sample docs, and destructive/exclusive/permission warnings before re-running a BulkActionDLQ.")
public class PreviewDlqRerunOperation {

    public static final String ID = "BulkDLQ.Preview";

    @Context
    protected CoreSession session;

    @Context
    protected BulkActionDlqService dlqService;

    @Param(name = "query", required = false)
    protected String query;

    @Param(name = "runAsOriginalUser", required = false)
    protected boolean runAsOriginalUser = false;

    @OperationMethod
    public Blob run(DocumentModel doc) throws IOException {
        RerunRequest req = new RerunRequest();
        req.setQuery(query);
        req.setRunAsOriginalUser(runAsOriginalUser);
        RerunPreview preview = dlqService.previewRerun(session, doc.getId(), req);
        return DlqJsonHelper.jsonBlob(preview.toMap());
    }
}
