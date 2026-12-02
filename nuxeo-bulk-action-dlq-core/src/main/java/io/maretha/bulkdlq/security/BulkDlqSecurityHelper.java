/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.security;

import static io.maretha.bulkdlq.BulkActionDlqConstants.*;

import org.apache.commons.lang3.StringUtils;
import org.nuxeo.ecm.core.api.CoreSession;
import org.nuxeo.ecm.core.api.DocumentModel;
import org.nuxeo.ecm.core.api.DocumentSecurityException;
import org.nuxeo.ecm.core.api.NuxeoPrincipal;
import org.nuxeo.ecm.core.api.PathRef;
import org.nuxeo.ecm.core.api.security.SecurityConstants;
import org.nuxeo.ecm.core.bulk.BulkAdminService;
import org.nuxeo.runtime.api.Framework;

import io.maretha.bulkdlq.model.BulkActionDlqAdapter;

/**
 * Enforces RBAC and privilege-escalation protections for BulkActionDLQ viewing, triage,
 * configuration, and re-triggering.
 */
public final class BulkDlqSecurityHelper {

    private BulkDlqSecurityHelper() {
        // Utility
    }

    public static boolean isAdministrator(CoreSession session) {
        return session != null && session.getPrincipal() != null && session.getPrincipal().isAdministrator();
    }

    public static boolean hasGroup(NuxeoPrincipal principal, String group) {
        return principal != null && (principal.isAdministrator() || principal.isMemberOf(group));
    }

    public static void requireAdministrator(CoreSession session, String action) {
        if (!isAdministrator(session)) {
            throw new DocumentSecurityException("Administrator privileges required to " + action);
        }
    }

    public static void requireCanView(CoreSession session) {
        if (session == null || session.getPrincipal() == null) {
            throw new DocumentSecurityException("Authentication required");
        }
        NuxeoPrincipal p = session.getPrincipal();
        if (p.isAdministrator() || p.isMemberOf(GROUP_VIEWER) || p.isMemberOf(GROUP_OPERATOR)) {
            return;
        }
        PathRef root = new PathRef(DLQ_ROOT_PATH);
        if (session.exists(root) && session.hasPermission(root, SecurityConstants.READ)) {
            return;
        }
        throw new DocumentSecurityException("Access denied to BulkActionDLQ");
    }

    public static void requireCanTriage(CoreSession session, DocumentModel doc) {
        if (isAdministrator(session)) {
            return;
        }
        if (session != null && doc != null
                && (session.hasPermission(doc.getRef(), PERM_TRIAGE)
                        || session.hasPermission(doc.getRef(), SecurityConstants.WRITE))) {
            return;
        }
        throw new DocumentSecurityException("Insufficient permissions to triage BulkActionDLQ document");
    }

    public static void requireCanRerun(CoreSession session, BulkActionDlqAdapter dlq, boolean runAsOriginalUser) {
        if (session == null || session.getPrincipal() == null) {
            throw new DocumentSecurityException("Authentication required");
        }
        NuxeoPrincipal caller = session.getPrincipal();
        boolean isAdmin = caller.isAdministrator();
        if (!isAdmin && !session.hasPermission(dlq.getDocument().getRef(), PERM_RERUN)) {
            throw new DocumentSecurityException("Permission " + PERM_RERUN + " is required to re-run bulk actions");
        }

        String action = dlq.getAction();
        BulkAdminService adminService = Framework.getService(BulkAdminService.class);
        if (adminService == null || StringUtils.isBlank(action) || !adminService.getActions().contains(action)) {
            throw new IllegalArgumentException("Bulk action is not registered or enabled: " + action);
        }

        // Mirrors BulkActionObject.java: non-httpEnabled actions require Administrator
        if (!adminService.isHttpEnabled(action) && !isAdmin) {
            throw new DocumentSecurityException(
                    "Bulk action '" + action + "' is not exposed to non-administrators (httpEnabled=false)");
        }

        // Privilege-escalation guard: non-admin may never replay as another user or 'system'
        String origUser = dlq.getUsername();
        if (runAsOriginalUser && StringUtils.isNotBlank(origUser) && !origUser.equals(caller.getName()) && !isAdmin) {
            throw new DocumentSecurityException(
                    "Only administrators may re-run a bulk action under another user's identity (" + origUser + ")");
        }
    }
}
