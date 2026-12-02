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
import org.nuxeo.ecm.core.api.Blob;
import org.nuxeo.ecm.core.api.CoreSession;
import org.nuxeo.ecm.core.api.DocumentModel;

import io.maretha.bulkdlq.service.BulkActionDlqService;

@Operation(id = RefreshDlqStatusOperation.ID, category = Constants.CAT_SERVICES, label = "Bulk DLQ: Refresh Retry Status",
        description = "Queries live BulkService status for the latest retry command linked to this BulkActionDLQ document.")
public class RefreshDlqStatusOperation {

    public static final String ID = "BulkDLQ.RefreshStatus";

    @Context
    protected CoreSession session;

    @Context
    protected BulkActionDlqService dlqService;

    @OperationMethod
    public Blob run(DocumentModel doc) throws IOException {
        return DlqJsonHelper.jsonBlob(dlqService.refreshRetryStatus(session, doc.getId()));
    }
}
