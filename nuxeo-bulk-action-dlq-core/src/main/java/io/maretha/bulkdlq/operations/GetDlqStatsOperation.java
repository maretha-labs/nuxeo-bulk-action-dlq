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

import io.maretha.bulkdlq.service.BulkActionDlqService;

@Operation(id = GetDlqStatsOperation.ID, category = Constants.CAT_SERVICES, label = "Bulk DLQ: Get Stats",
        description = "Returns KPI counts (open, critical, retried, resolved in 24h, top failing action) for the Bulk Action DLQ dashboard.")
public class GetDlqStatsOperation {

    public static final String ID = "BulkDLQ.GetStats";

    @Context
    protected CoreSession session;

    @Context
    protected BulkActionDlqService dlqService;

    @OperationMethod
    public Blob run() throws IOException {
        return DlqJsonHelper.jsonBlob(dlqService.getStats(session));
    }
}
