/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.operations;

import java.io.IOException;
import java.util.Map;

import org.nuxeo.ecm.automation.core.Constants;
import org.nuxeo.ecm.automation.core.annotations.Context;
import org.nuxeo.ecm.automation.core.annotations.Operation;
import org.nuxeo.ecm.automation.core.annotations.OperationMethod;
import org.nuxeo.ecm.automation.core.annotations.Param;
import org.nuxeo.ecm.core.api.Blob;
import org.nuxeo.ecm.core.api.CoreSession;

import io.maretha.bulkdlq.config.BulkActionDlqConfigService;

@Operation(id = SaveDlqConfigOperation.ID, category = Constants.CAT_SERVICES, label = "Bulk DLQ: Save Config",
        description = "Updates metadata on the hidden BulkActionDLQConfig document (Administrators only) and invalidates cluster cache.")
public class SaveDlqConfigOperation {

    public static final String ID = "BulkDLQ.SaveConfig";

    @Context
    protected CoreSession session;

    @Context
    protected BulkActionDlqConfigService configService;

    @Param(name = "updatesJson", required = true)
    protected String updatesJson;

    @OperationMethod
    public Blob run() throws IOException {
        Map<String, Object> updates = DlqJsonHelper.parseMap(updatesJson);
        return DlqJsonHelper.jsonBlob(configService.saveConfig(session, updates).toApiMap());
    }
}
