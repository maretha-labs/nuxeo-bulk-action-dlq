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

import io.maretha.bulkdlq.config.BulkActionDlqConfigService;
import io.maretha.bulkdlq.security.BulkDlqSecurityHelper;

@Operation(id = GetDlqConfigOperation.ID, category = Constants.CAT_SERVICES, label = "Bulk DLQ: Get Config",
        description = "Returns effective BulkActionDLQ configuration, active precedence (conf vs document), and per-field conflict metadata.")
public class GetDlqConfigOperation {

    public static final String ID = "BulkDLQ.GetConfig";

    @Context
    protected CoreSession session;

    @Context
    protected BulkActionDlqConfigService configService;

    @OperationMethod
    public Blob run() throws IOException {
        BulkDlqSecurityHelper.requireCanView(session);
        return DlqJsonHelper.jsonBlob(configService.getEffectiveConfig(session).toApiMap());
    }
}
