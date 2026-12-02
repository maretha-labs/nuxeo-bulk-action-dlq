/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.operations;

import org.nuxeo.ecm.automation.core.Constants;
import org.nuxeo.ecm.automation.core.annotations.Context;
import org.nuxeo.ecm.automation.core.annotations.Operation;
import org.nuxeo.ecm.automation.core.annotations.OperationMethod;
import org.nuxeo.ecm.automation.core.annotations.Param;
import org.nuxeo.ecm.core.api.CoreSession;
import org.nuxeo.ecm.core.api.DocumentModel;
import org.nuxeo.ecm.core.api.DocumentModelList;
import org.nuxeo.ecm.core.api.impl.DocumentModelListImpl;

import io.maretha.bulkdlq.service.BulkActionDlqService;

@Operation(id = TriageDlqOperation.ID, category = Constants.CAT_SERVICES, label = "Bulk DLQ: Triage",
        description = "Updates triageStatus, assignedTo, severity, and resolutionNotes on one or more BulkActionDLQ documents.")
public class TriageDlqOperation {

    public static final String ID = "BulkDLQ.Triage";

    @Context
    protected CoreSession session;

    @Context
    protected BulkActionDlqService dlqService;

    @Param(name = "triageStatus", required = false)
    protected String triageStatus;

    @Param(name = "assignedTo", required = false)
    protected String assignedTo;

    @Param(name = "severity", required = false)
    protected String severity;

    @Param(name = "resolutionNotes", required = false)
    protected String resolutionNotes;

    @OperationMethod
    public DocumentModel run(DocumentModel doc) {
        return dlqService.triage(session, doc.getId(), triageStatus, assignedTo, severity, resolutionNotes);
    }

    @OperationMethod
    public DocumentModelList run(DocumentModelList docs) {
        DocumentModelList updated = new DocumentModelListImpl(docs.size());
        for (DocumentModel doc : docs) {
            updated.add(dlqService.triage(session, doc.getId(), triageStatus, assignedTo, severity, resolutionNotes));
        }
        return updated;
    }
}
