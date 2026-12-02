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
import org.nuxeo.ecm.automation.core.util.StringList;
import org.nuxeo.ecm.core.api.Blob;
import org.nuxeo.ecm.core.api.CoreSession;

import io.maretha.bulkdlq.config.BulkActionDlqConfigService;

@Operation(id = ResetDlqConfigOperation.ID, category = Constants.CAT_SERVICES, label = "Bulk DLQ: Reset Config",
        description = "Clears selected (or all) fields on BulkActionDLQConfig so they inherit nuxeo.conf or built-in defaults. Administrators only.")
public class ResetDlqConfigOperation {

    public static final String ID = "BulkDLQ.ResetConfig";

    @Context
    protected CoreSession session;

    @Context
    protected BulkActionDlqConfigService configService;

    @Param(name = "keys", required = false)
    protected StringList keys;

    @OperationMethod
    public Blob run() throws IOException {
        return DlqJsonHelper.jsonBlob(configService.resetConfig(session, keys).toApiMap());
    }
}
