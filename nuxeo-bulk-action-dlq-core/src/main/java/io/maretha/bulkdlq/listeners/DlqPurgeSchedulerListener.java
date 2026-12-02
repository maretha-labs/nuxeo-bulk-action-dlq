/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.listeners;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.nuxeo.ecm.core.api.CoreInstance;
import org.nuxeo.ecm.core.api.repository.RepositoryManager;
import org.nuxeo.ecm.core.event.Event;
import org.nuxeo.ecm.core.event.EventBundle;
import org.nuxeo.ecm.core.event.PostCommitEventListener;
import org.nuxeo.runtime.api.Framework;

import io.maretha.bulkdlq.service.BulkActionDlqService;

/**
 * Scheduled listener that purges expired {@code BulkActionDLQ} documents per configured retention TTLs.
 */
public class DlqPurgeSchedulerListener implements PostCommitEventListener {

    public static final String PURGE_EVENT = "bulkActionDlqPurgeEvent";
    private static final Logger log = LogManager.getLogger(DlqPurgeSchedulerListener.class);

    @Override
    public void handleEvent(EventBundle events) {
        boolean matched = false;
        for (Event e : events) {
            if (PURGE_EVENT.equals(e.getName())) {
                matched = true;
                break;
            }
        }
        if (!matched) {
            return;
        }
        BulkActionDlqService service = Framework.getService(BulkActionDlqService.class);
        RepositoryManager repoManager = Framework.getService(RepositoryManager.class);
        if (service == null || repoManager == null) {
            return;
        }
        for (String repoName : repoManager.getRepositoryNames()) {
            try {
                CoreInstance.doPrivileged(repoName, (org.nuxeo.ecm.core.api.CoreSession s) -> service.purgeExpired(s));
            } catch (RuntimeException ex) {
                log.error("Failed to purge expired BulkActionDLQ documents in repo={}", repoName, ex);
            }
        }
    }
}
