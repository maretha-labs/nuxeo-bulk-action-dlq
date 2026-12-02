/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.config;

import static io.maretha.bulkdlq.BulkActionDlqConstants.DOCTYPE_DLQ_CONFIG;

import org.nuxeo.ecm.core.api.DocumentModel;
import org.nuxeo.ecm.core.event.Event;
import org.nuxeo.ecm.core.event.EventListener;
import org.nuxeo.ecm.core.event.impl.DocumentEventContext;
import org.nuxeo.runtime.api.Framework;

/**
 * Invalidates the cluster-wide BulkActionDLQConfig cache whenever the singleton BulkActionDLQConfig
 * document is modified through any path (Admin UI, REST API, or Java API).
 */
public class DlqConfigInvalidationListener implements EventListener {

    @Override
    public void handleEvent(Event event) {
        if (!(event.getContext() instanceof DocumentEventContext ctx)) {
            return;
        }
        DocumentModel doc = ctx.getSourceDocument();
        if (doc == null || !DOCTYPE_DLQ_CONFIG.equals(doc.getType())) {
            return;
        }
        BulkActionDlqConfigService service = Framework.getService(BulkActionDlqConfigService.class);
        if (service != null) {
            service.invalidateCache();
        }
    }
}
