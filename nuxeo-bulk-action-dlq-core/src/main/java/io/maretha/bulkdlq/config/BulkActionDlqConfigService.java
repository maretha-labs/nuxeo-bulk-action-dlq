/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.config;

import java.util.Collection;
import java.util.Map;

import org.nuxeo.ecm.core.api.CoreSession;
import org.nuxeo.ecm.core.api.DocumentModel;

/**
 * Resolves effective BulkActionDLQ configuration across nuxeo.conf, the hidden BulkActionDLQConfig
 * singleton document, and built-in defaults, with cluster-wide cache invalidation.
 */
public interface BulkActionDlqConfigService {

    /**
     * Returns the current effective configuration for the default repository (cached with KV version check).
     */
    EffectiveDlqConfig getEffectiveConfig();

    /**
     * Returns the current effective configuration using an existing session (always fresh when called by Admin UI).
     */
    EffectiveDlqConfig getEffectiveConfig(CoreSession session);

    /**
     * Ensures the hidden /BulkActionDLQ root and /BulkActionDLQ/config singleton exist and returns the config doc.
     */
    DocumentModel getOrCreateConfigDocument(CoreSession session);

    /**
     * Ensures the /BulkActionDLQ root folder exists (with proper ACLs) and returns it.
     */
    DocumentModel getOrCreateRootDocument(CoreSession session);

    /**
     * Saves partial or complete setting updates onto the BulkActionDLQConfig document, invalidates cluster cache,
     * logs an Audit diff, and returns the updated effective configuration.
     */
    EffectiveDlqConfig saveConfig(CoreSession session, Map<String, Object> updates);

    /**
     * Clears the given keys (or all keys if null/empty) on BulkActionDLQConfig so they inherit nuxeo.conf/defaults.
     */
    EffectiveDlqConfig resetConfig(CoreSession session, Collection<String> keys);

    /**
     * Invalidates local and cluster-wide configuration cache.
     */
    void invalidateCache();
}
