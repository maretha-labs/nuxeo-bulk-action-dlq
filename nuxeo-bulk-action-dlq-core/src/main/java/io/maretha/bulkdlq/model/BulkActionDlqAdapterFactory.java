/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.model;

import static io.maretha.bulkdlq.BulkActionDlqConstants.SCHEMA_DLQ;

import org.nuxeo.ecm.core.api.DocumentModel;
import org.nuxeo.ecm.core.api.adapter.DocumentAdapterFactory;

/**
 * Adapter factory exposing {@link BulkActionDlqAdapter} for any document carrying {@code bulk_action_dlq}.
 */
public class BulkActionDlqAdapterFactory implements DocumentAdapterFactory {

    @Override
    public Object getAdapter(DocumentModel doc, Class<?> itf) {
        if (doc != null && doc.hasSchema(SCHEMA_DLQ)) {
            return new BulkActionDlqAdapter(doc);
        }
        return null;
    }
}
