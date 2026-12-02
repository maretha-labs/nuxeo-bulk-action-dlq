/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.config;

import static io.maretha.bulkdlq.BulkActionDlqConstants.*;
import static io.maretha.bulkdlq.config.BulkDlqConfigDefaults.*;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.nuxeo.ecm.core.api.CoreInstance;
import org.nuxeo.ecm.core.api.CoreSession;
import org.nuxeo.ecm.core.api.DocumentModel;
import org.nuxeo.ecm.core.api.DocumentSecurityException;
import org.nuxeo.ecm.core.api.PathRef;
import org.nuxeo.ecm.core.api.repository.RepositoryManager;
import org.nuxeo.ecm.core.api.security.ACE;
import org.nuxeo.ecm.core.api.security.ACL;
import org.nuxeo.ecm.core.api.security.ACP;
import org.nuxeo.ecm.core.api.security.SecurityConstants;
import org.nuxeo.ecm.core.event.EventService;
import org.nuxeo.ecm.core.event.impl.DocumentEventContext;
import org.nuxeo.ecm.platform.audit.api.AuditLogger;
import org.nuxeo.ecm.platform.audit.api.LogEntry;
import org.nuxeo.runtime.api.Framework;
import org.nuxeo.runtime.kv.KeyValueService;
import org.nuxeo.runtime.kv.KeyValueStore;
import org.nuxeo.runtime.model.DefaultComponent;
import org.nuxeo.runtime.transaction.TransactionHelper;

/**
 * Resolves BulkActionDLQ configuration with deterministic 3-layer precedence:
 * <ol>
 *   <li>{@code nuxeo.bulk.dlq.config.precedence=conf} (default): explicit {@code nuxeo.conf} property
 *       &rarr; {@code BulkActionDLQConfig} document &rarr; built-in default.</li>
 *   <li>{@code nuxeo.bulk.dlq.config.precedence=document}: non-null {@code BulkActionDLQConfig} document property
 *       &rarr; explicit {@code nuxeo.conf} property &rarr; built-in default.</li>
 * </ol>
 */
public class BulkActionDlqConfigServiceImpl extends DefaultComponent implements BulkActionDlqConfigService {

    private static final Logger log = LogManager.getLogger(BulkActionDlqConfigServiceImpl.class);

    private static final long LOCAL_CACHE_TTL_MS = 5_000L;

    private volatile EffectiveDlqConfig cachedConfig;
    private volatile long cachedAtMs;
    private volatile long cachedVersion = -1L;

    @Override
    public EffectiveDlqConfig getEffectiveConfig() {
        long now = System.currentTimeMillis();
        EffectiveDlqConfig current = cachedConfig;
        if (current != null && (now - cachedAtMs) < LOCAL_CACHE_TTL_MS) {
            long kvVersion = readKvConfigVersion();
            if (kvVersion == cachedVersion) {
                return current;
            }
        }
        RepositoryManager repoManager = Framework.getService(RepositoryManager.class);
        if (repoManager == null || repoManager.getDefaultRepositoryName() == null) {
            return resolveFromDocument(null);
        }
        String repo = repoManager.getDefaultRepositoryName();
        EffectiveDlqConfig fresh;
        if (TransactionHelper.isTransactionActive()) {
            fresh = CoreInstance.doPrivileged(repo, (CoreSession s) -> getEffectiveConfig(s));
        } else {
            fresh = TransactionHelper.runInTransaction(
                    () -> CoreInstance.doPrivileged(repo, (CoreSession s) -> getEffectiveConfig(s)));
        }
        cachedConfig = fresh;
        cachedAtMs = System.currentTimeMillis();
        cachedVersion = readKvConfigVersion();
        return fresh;
    }

    @Override
    public EffectiveDlqConfig getEffectiveConfig(CoreSession session) {
        if (session == null) {
            return resolveFromDocument(null);
        }
        DocumentModel configDoc = CoreInstance.doPrivileged(session, this::getOrCreateConfigDocument);
        return resolveFromDocument(configDoc);
    }

    @Override
    public DocumentModel getOrCreateRootDocument(CoreSession session) {
        return CoreInstance.doPrivileged(session, privileged -> {
            PathRef rootRef = new PathRef(DLQ_ROOT_PATH);
            if (privileged.exists(rootRef)) {
                return privileged.getDocument(rootRef);
            }
            DocumentModel root = privileged.createDocumentModel("/", DLQ_ROOT_NAME, DOCTYPE_DLQ_ROOT);
            root.setPropertyValue("dc:title", "Bulk Action DLQ");
            root = privileged.createDocument(root);
            applyRootAcls(privileged, root);
            privileged.save();
            return root;
        });
    }

    @Override
    public DocumentModel getOrCreateConfigDocument(CoreSession session) {
        return CoreInstance.doPrivileged(session, privileged -> {
            PathRef configRef = new PathRef(DLQ_CONFIG_PATH);
            if (privileged.exists(configRef)) {
                return privileged.getDocument(configRef);
            }
            getOrCreateRootDocument(privileged);
            DocumentModel config = privileged.createDocumentModel(DLQ_ROOT_PATH, DLQ_CONFIG_NAME, DOCTYPE_DLQ_CONFIG);
            config.setPropertyValue("dc:title", "Bulk Action DLQ Configuration");
            config = privileged.createDocument(config);
            applyConfigAcls(privileged, config);
            privileged.save();
            return config;
        });
    }

    @Override
    public EffectiveDlqConfig saveConfig(CoreSession session, Map<String, Object> updates) {
        requireAdministrator(session);
        DocumentModel configDoc = getOrCreateConfigDocument(session);
        Map<String, String> changes = new LinkedHashMap<>();

        if (updates != null) {
            for (Map.Entry<String, Object> entry : updates.entrySet()) {
                String key = entry.getKey();
                Object val = entry.getValue();
                if (applyUpdate(configDoc, key, val)) {
                    changes.put(key, String.valueOf(val));
                }
            }
        }

        configDoc = session.saveDocument(configDoc);
        session.save();
        invalidateCache();
        logConfigAudit(session, configDoc, "Updated BulkActionDLQConfig: " + changes);
        fireConfigEvent(session, configDoc);
        return resolveFromDocument(configDoc);
    }

    @Override
    public EffectiveDlqConfig resetConfig(CoreSession session, Collection<String> keys) {
        requireAdministrator(session);
        DocumentModel configDoc = getOrCreateConfigDocument(session);
        Collection<String> targetKeys = (keys == null || keys.isEmpty()) ? allConfigKeys() : keys;
        List<String> cleared = new ArrayList<>();
        for (String key : targetKeys) {
            String xpath = xpathForKey(key);
            if (xpath != null) {
                configDoc.setPropertyValue(xpath, null);
                cleared.add(key);
            }
        }
        configDoc = session.saveDocument(configDoc);
        session.save();
        invalidateCache();
        logConfigAudit(session, configDoc, "Reset BulkActionDLQConfig keys: " + cleared);
        fireConfigEvent(session, configDoc);
        return resolveFromDocument(configDoc);
    }

    @Override
    public void invalidateCache() {
        cachedConfig = null;
        cachedAtMs = 0L;
        cachedVersion = -1L;
        KeyValueStore kv = getKvStore();
        if (kv != null) {
            kv.addAndGet(KV_CONFIG_VERSION_KEY, 1L);
        }
    }

    protected EffectiveDlqConfig resolveFromDocument(DocumentModel doc) {
        ConfigPrecedence precedence = ConfigPrecedence.fromString(Framework.getProperty(CONF_PRECEDENCE));
        Map<String, ResolvedConfigField<?>> fields = new LinkedHashMap<>();

        fields.put(KEY_ENABLED, ResolvedConfigField.resolve(KEY_ENABLED, XPATH_ENABLED, CONF_ENABLED,
                readDocBool(doc, XPATH_ENABLED), readConfBool(CONF_ENABLED), DEFAULT_ENABLED, precedence));
        fields.put(KEY_CAPTURE_ABORTED,
                ResolvedConfigField.resolve(KEY_CAPTURE_ABORTED, XPATH_CAPTURE_ABORTED, CONF_CAPTURE_ABORTED,
                        readDocBool(doc, XPATH_CAPTURE_ABORTED), readConfBool(CONF_CAPTURE_ABORTED),
                        DEFAULT_CAPTURE_ABORTED, precedence));
        fields.put(KEY_CAPTURE_STALLED,
                ResolvedConfigField.resolve(KEY_CAPTURE_STALLED, XPATH_CAPTURE_STALLED, CONF_CAPTURE_STALLED,
                        readDocBool(doc, XPATH_CAPTURE_STALLED), readConfBool(CONF_CAPTURE_STALLED),
                        DEFAULT_CAPTURE_STALLED, precedence));
        fields.put(KEY_STALL_THRESHOLD_MINUTES,
                ResolvedConfigField.resolve(KEY_STALL_THRESHOLD_MINUTES, XPATH_STALL_THRESHOLD_MINUTES,
                        CONF_STALL_THRESHOLD_MINUTES, readDocInt(doc, XPATH_STALL_THRESHOLD_MINUTES),
                        readConfInt(CONF_STALL_THRESHOLD_MINUTES), DEFAULT_STALL_THRESHOLD_MINUTES, precedence));
        fields.put(KEY_CAPTURE_QUERY_LIMIT_REACHED,
                ResolvedConfigField.resolve(KEY_CAPTURE_QUERY_LIMIT_REACHED, XPATH_CAPTURE_QUERY_LIMIT_REACHED,
                        CONF_CAPTURE_QUERY_LIMIT_REACHED, readDocBool(doc, XPATH_CAPTURE_QUERY_LIMIT_REACHED),
                        readConfBool(CONF_CAPTURE_QUERY_LIMIT_REACHED), DEFAULT_CAPTURE_QUERY_LIMIT_REACHED,
                        precedence));

        fields.put(KEY_STORAGE_MODE,
                ResolvedConfigField.resolve(KEY_STORAGE_MODE, XPATH_STORAGE_MODE, CONF_STORAGE_MODE,
                        readDocString(doc, XPATH_STORAGE_MODE), readConfString(CONF_STORAGE_MODE), DEFAULT_STORAGE_MODE,
                        precedence));
        fields.put(KEY_ATTACH_JSON_REPORT,
                ResolvedConfigField.resolve(KEY_ATTACH_JSON_REPORT, XPATH_ATTACH_JSON_REPORT, CONF_ATTACH_JSON_REPORT,
                        readDocBool(doc, XPATH_ATTACH_JSON_REPORT), readConfBool(CONF_ATTACH_JSON_REPORT),
                        DEFAULT_ATTACH_JSON_REPORT, precedence));
        fields.put(KEY_EXCLUDED_ACTIONS,
                ResolvedConfigField.resolve(KEY_EXCLUDED_ACTIONS, XPATH_EXCLUDED_ACTIONS, CONF_EXCLUDED_ACTIONS,
                        readDocList(doc, XPATH_EXCLUDED_ACTIONS), readConfList(CONF_EXCLUDED_ACTIONS),
                        DEFAULT_EXCLUDED_ACTIONS, precedence));
        fields.put(KEY_DESTRUCTIVE_ACTIONS,
                ResolvedConfigField.resolve(KEY_DESTRUCTIVE_ACTIONS, XPATH_DESTRUCTIVE_ACTIONS,
                        CONF_DESTRUCTIVE_ACTIONS, readDocList(doc, XPATH_DESTRUCTIVE_ACTIONS),
                        readConfList(CONF_DESTRUCTIVE_ACTIONS), DEFAULT_DESTRUCTIVE_ACTIONS, precedence));
        fields.put(KEY_MAX_ERROR_DELTAS,
                ResolvedConfigField.resolve(KEY_MAX_ERROR_DELTAS, XPATH_MAX_ERROR_DELTAS, CONF_MAX_ERROR_DELTAS,
                        readDocInt(doc, XPATH_MAX_ERROR_DELTAS), readConfInt(CONF_MAX_ERROR_DELTAS),
                        DEFAULT_MAX_ERROR_DELTAS, precedence));
        fields.put(KEY_MAX_INLINE_TEXT_BYTES,
                ResolvedConfigField.resolve(KEY_MAX_INLINE_TEXT_BYTES, XPATH_MAX_INLINE_TEXT_BYTES,
                        CONF_MAX_INLINE_TEXT_BYTES, readDocInt(doc, XPATH_MAX_INLINE_TEXT_BYTES),
                        readConfInt(CONF_MAX_INLINE_TEXT_BYTES), DEFAULT_MAX_INLINE_TEXT_BYTES, precedence));
        fields.put(KEY_MAX_BLOB_SIZE_BYTES,
                ResolvedConfigField.resolve(KEY_MAX_BLOB_SIZE_BYTES, XPATH_MAX_BLOB_SIZE_BYTES,
                        CONF_MAX_BLOB_SIZE_BYTES, readDocLong(doc, XPATH_MAX_BLOB_SIZE_BYTES),
                        readConfLong(CONF_MAX_BLOB_SIZE_BYTES), DEFAULT_MAX_BLOB_SIZE_BYTES, precedence));
        fields.put(KEY_KV_TTL_DAYS,
                ResolvedConfigField.resolve(KEY_KV_TTL_DAYS, XPATH_KV_TTL_DAYS, CONF_KV_TTL_DAYS,
                        readDocInt(doc, XPATH_KV_TTL_DAYS), readConfInt(CONF_KV_TTL_DAYS), DEFAULT_KV_TTL_DAYS,
                        precedence));
        fields.put(KEY_RATE_LIMIT_PER_HOUR,
                ResolvedConfigField.resolve(KEY_RATE_LIMIT_PER_HOUR, XPATH_RATE_LIMIT_PER_HOUR, CONF_RATE_LIMIT_PER_HOUR,
                        readDocInt(doc, XPATH_RATE_LIMIT_PER_HOUR), readConfInt(CONF_RATE_LIMIT_PER_HOUR),
                        DEFAULT_RATE_LIMIT_PER_HOUR, precedence));
        fields.put(KEY_DEDUP_WINDOW_MINUTES,
                ResolvedConfigField.resolve(KEY_DEDUP_WINDOW_MINUTES, XPATH_DEDUP_WINDOW_MINUTES,
                        CONF_DEDUP_WINDOW_MINUTES, readDocInt(doc, XPATH_DEDUP_WINDOW_MINUTES),
                        readConfInt(CONF_DEDUP_WINDOW_MINUTES), DEFAULT_DEDUP_WINDOW_MINUTES, precedence));
        fields.put(KEY_RETENTION_RESOLVED_DAYS,
                ResolvedConfigField.resolve(KEY_RETENTION_RESOLVED_DAYS, XPATH_RETENTION_RESOLVED_DAYS,
                        CONF_RETENTION_RESOLVED_DAYS, readDocInt(doc, XPATH_RETENTION_RESOLVED_DAYS),
                        readConfInt(CONF_RETENTION_RESOLVED_DAYS), DEFAULT_RETENTION_RESOLVED_DAYS, precedence));
        fields.put(KEY_RETENTION_OPEN_DAYS,
                ResolvedConfigField.resolve(KEY_RETENTION_OPEN_DAYS, XPATH_RETENTION_OPEN_DAYS, CONF_RETENTION_OPEN_DAYS,
                        readDocInt(doc, XPATH_RETENTION_OPEN_DAYS), readConfInt(CONF_RETENTION_OPEN_DAYS),
                        DEFAULT_RETENTION_OPEN_DAYS, precedence));
        fields.put(KEY_REDACT_KEY_PATTERNS,
                ResolvedConfigField.resolve(KEY_REDACT_KEY_PATTERNS, XPATH_REDACT_KEY_PATTERNS, CONF_REDACT_KEY_PATTERNS,
                        readDocString(doc, XPATH_REDACT_KEY_PATTERNS), readConfString(CONF_REDACT_KEY_PATTERNS),
                        DEFAULT_REDACT_KEY_PATTERNS, precedence));
        fields.put(KEY_LOG_COLLECTOR_ENABLED,
                ResolvedConfigField.resolve(KEY_LOG_COLLECTOR_ENABLED, XPATH_LOG_COLLECTOR_ENABLED,
                        CONF_LOG_COLLECTOR_ENABLED, readDocBool(doc, XPATH_LOG_COLLECTOR_ENABLED),
                        readConfBool(CONF_LOG_COLLECTOR_ENABLED), DEFAULT_LOG_COLLECTOR_ENABLED, precedence));
        fields.put(KEY_WEBHOOK_URL,
                ResolvedConfigField.resolve(KEY_WEBHOOK_URL, XPATH_WEBHOOK_URL, CONF_WEBHOOK_URL,
                        readDocString(doc, XPATH_WEBHOOK_URL), readConfString(CONF_WEBHOOK_URL), DEFAULT_WEBHOOK_URL,
                        precedence));
        fields.put(KEY_WEBHOOK_MIN_SEVERITY,
                ResolvedConfigField.resolve(KEY_WEBHOOK_MIN_SEVERITY, XPATH_WEBHOOK_MIN_SEVERITY,
                        CONF_WEBHOOK_MIN_SEVERITY, readDocString(doc, XPATH_WEBHOOK_MIN_SEVERITY),
                        readConfString(CONF_WEBHOOK_MIN_SEVERITY), DEFAULT_WEBHOOK_MIN_SEVERITY, precedence));

        return new EffectiveDlqConfig(precedence, doc != null ? doc.getId() : null, DLQ_CONFIG_PATH, fields);
    }

    private boolean applyUpdate(DocumentModel doc, String key, Object value) {
        String xpath = xpathForKey(key);
        if (xpath == null) {
            return false;
        }
        if (value == null) {
            doc.setPropertyValue(xpath, null);
            return true;
        }
        switch (key) {
            case KEY_ENABLED:
            case KEY_CAPTURE_ABORTED:
            case KEY_CAPTURE_STALLED:
            case KEY_CAPTURE_QUERY_LIMIT_REACHED:
            case KEY_ATTACH_JSON_REPORT:
            case KEY_LOG_COLLECTOR_ENABLED:
                doc.setPropertyValue(xpath, parseBoolean(value));
                return true;
            case KEY_STALL_THRESHOLD_MINUTES:
            case KEY_MAX_ERROR_DELTAS:
            case KEY_MAX_INLINE_TEXT_BYTES:
            case KEY_KV_TTL_DAYS:
            case KEY_RATE_LIMIT_PER_HOUR:
            case KEY_DEDUP_WINDOW_MINUTES:
            case KEY_RETENTION_RESOLVED_DAYS:
            case KEY_RETENTION_OPEN_DAYS:
            case KEY_MAX_BLOB_SIZE_BYTES:
                doc.setPropertyValue(xpath, parseLong(value));
                return true;
            case KEY_EXCLUDED_ACTIONS:
            case KEY_DESTRUCTIVE_ACTIONS:
                List<String> list = parseList(value);
                doc.setPropertyValue(xpath, list == null ? null : list.toArray(new String[0]));
                return true;
            case KEY_STORAGE_MODE:
            case KEY_REDACT_KEY_PATTERNS:
            case KEY_WEBHOOK_URL:
            case KEY_WEBHOOK_MIN_SEVERITY:
                doc.setPropertyValue(xpath, String.valueOf(value).trim());
                return true;
            default:
                return false;
        }
    }

    public static String xpathForKey(String key) {
        if (key == null) {
            return null;
        }
        switch (key) {
            case KEY_ENABLED: return XPATH_ENABLED;
            case KEY_CAPTURE_ABORTED: return XPATH_CAPTURE_ABORTED;
            case KEY_CAPTURE_STALLED: return XPATH_CAPTURE_STALLED;
            case KEY_STALL_THRESHOLD_MINUTES: return XPATH_STALL_THRESHOLD_MINUTES;
            case KEY_CAPTURE_QUERY_LIMIT_REACHED: return XPATH_CAPTURE_QUERY_LIMIT_REACHED;
            case KEY_STORAGE_MODE: return XPATH_STORAGE_MODE;
            case KEY_ATTACH_JSON_REPORT: return XPATH_ATTACH_JSON_REPORT;
            case KEY_EXCLUDED_ACTIONS: return XPATH_EXCLUDED_ACTIONS;
            case KEY_DESTRUCTIVE_ACTIONS: return XPATH_DESTRUCTIVE_ACTIONS;
            case KEY_MAX_ERROR_DELTAS: return XPATH_MAX_ERROR_DELTAS;
            case KEY_MAX_INLINE_TEXT_BYTES: return XPATH_MAX_INLINE_TEXT_BYTES;
            case KEY_MAX_BLOB_SIZE_BYTES: return XPATH_MAX_BLOB_SIZE_BYTES;
            case KEY_KV_TTL_DAYS: return XPATH_KV_TTL_DAYS;
            case KEY_RATE_LIMIT_PER_HOUR: return XPATH_RATE_LIMIT_PER_HOUR;
            case KEY_DEDUP_WINDOW_MINUTES: return XPATH_DEDUP_WINDOW_MINUTES;
            case KEY_RETENTION_RESOLVED_DAYS: return XPATH_RETENTION_RESOLVED_DAYS;
            case KEY_RETENTION_OPEN_DAYS: return XPATH_RETENTION_OPEN_DAYS;
            case KEY_REDACT_KEY_PATTERNS: return XPATH_REDACT_KEY_PATTERNS;
            case KEY_LOG_COLLECTOR_ENABLED: return XPATH_LOG_COLLECTOR_ENABLED;
            case KEY_WEBHOOK_URL: return XPATH_WEBHOOK_URL;
            case KEY_WEBHOOK_MIN_SEVERITY: return XPATH_WEBHOOK_MIN_SEVERITY;
            default: return null;
        }
    }

    public static List<String> allConfigKeys() {
        return List.of(KEY_ENABLED, KEY_CAPTURE_ABORTED, KEY_CAPTURE_STALLED, KEY_STALL_THRESHOLD_MINUTES,
                KEY_CAPTURE_QUERY_LIMIT_REACHED, KEY_STORAGE_MODE, KEY_ATTACH_JSON_REPORT, KEY_EXCLUDED_ACTIONS,
                KEY_DESTRUCTIVE_ACTIONS, KEY_MAX_ERROR_DELTAS, KEY_MAX_INLINE_TEXT_BYTES, KEY_MAX_BLOB_SIZE_BYTES,
                KEY_KV_TTL_DAYS, KEY_RATE_LIMIT_PER_HOUR, KEY_DEDUP_WINDOW_MINUTES, KEY_RETENTION_RESOLVED_DAYS,
                KEY_RETENTION_OPEN_DAYS, KEY_REDACT_KEY_PATTERNS, KEY_LOG_COLLECTOR_ENABLED, KEY_WEBHOOK_URL,
                KEY_WEBHOOK_MIN_SEVERITY);
    }

    private void applyRootAcls(CoreSession session, DocumentModel root) {
        ACP acp = root.getACP();
        ACL acl = acp.getOrCreateACL(ACL.LOCAL_ACL);
        acl.add(new ACE(SecurityConstants.ADMINISTRATOR, SecurityConstants.EVERYTHING, true));
        acl.add(new ACE(SecurityConstants.ADMINISTRATORS, SecurityConstants.EVERYTHING, true));
        acl.add(new ACE(GROUP_OPERATOR, SecurityConstants.READ, true));
        acl.add(new ACE(GROUP_OPERATOR, SecurityConstants.WRITE, true));
        acl.add(new ACE(GROUP_OPERATOR, PERM_RERUN, true));
        acl.add(new ACE(GROUP_OPERATOR, PERM_TRIAGE, true));
        acl.add(new ACE(GROUP_VIEWER, SecurityConstants.READ, true));
        acl.add(ACE.BLOCK);
        session.setACP(root.getRef(), acp, true);
    }

    private void applyConfigAcls(CoreSession session, DocumentModel config) {
        ACP acp = config.getACP();
        ACL acl = acp.getOrCreateACL(ACL.LOCAL_ACL);
        acl.add(new ACE(SecurityConstants.ADMINISTRATOR, SecurityConstants.EVERYTHING, true));
        acl.add(new ACE(SecurityConstants.ADMINISTRATORS, SecurityConstants.EVERYTHING, true));
        acl.add(new ACE(GROUP_OPERATOR, SecurityConstants.READ, true));
        acl.add(new ACE(GROUP_VIEWER, SecurityConstants.READ, true));
        acl.add(ACE.BLOCK);
        session.setACP(config.getRef(), acp, true);
    }

    private void requireAdministrator(CoreSession session) {
        if (session == null || session.getPrincipal() == null || !session.getPrincipal().isAdministrator()) {
            throw new DocumentSecurityException("Administrator privileges required to modify BulkActionDLQConfig");
        }
    }

    private void logConfigAudit(CoreSession session, DocumentModel configDoc, String comment) {
        AuditLogger auditLogger = Framework.getService(AuditLogger.class);
        if (auditLogger == null) {
            return;
        }
        try {
            LogEntry entry = auditLogger.newLogEntry();
            entry.setEventId(EVENT_DLQ_CONFIG_UPDATED);
            entry.setCategory(AUDIT_CATEGORY);
            entry.setPrincipalName(session.getPrincipal().getName());
            entry.setDocUUID(configDoc.getId());
            entry.setDocPath(configDoc.getPathAsString());
            entry.setDocType(configDoc.getType());
            entry.setRepositoryId(session.getRepositoryName());
            entry.setEventDate(new java.util.Date());
            entry.setComment(comment);
            auditLogger.addLogEntries(Collections.singletonList(entry));
        } catch (RuntimeException e) {
            log.warn("Unable to write Audit log for BulkActionDLQConfig update", e);
        }
    }

    private void fireConfigEvent(CoreSession session, DocumentModel configDoc) {
        EventService eventService = Framework.getService(EventService.class);
        if (eventService != null) {
            DocumentEventContext ctx = new DocumentEventContext(session, session.getPrincipal(), configDoc);
            eventService.fireEvent(ctx.newEvent(EVENT_DLQ_CONFIG_UPDATED));
        }
    }

    private KeyValueStore getKvStore() {
        KeyValueService kvs = Framework.getService(KeyValueService.class);
        return kvs != null ? kvs.getKeyValueStore(DLQ_KV_STORE_NAME) : null;
    }

    private long readKvConfigVersion() {
        KeyValueStore kv = getKvStore();
        if (kv == null) {
            return 0L;
        }
        Long v = kv.getLong(KV_CONFIG_VERSION_KEY);
        return v != null ? v : 0L;
    }

    // --- Readers for nuxeo.conf ---

    private static Boolean readConfBool(String confKey) {
        String raw = Framework.getProperty(confKey);
        return StringUtils.isBlank(raw) ? null : Boolean.parseBoolean(raw.trim());
    }

    private static Integer readConfInt(String confKey) {
        String raw = Framework.getProperty(confKey);
        if (StringUtils.isBlank(raw)) {
            return null;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            log.warn("Ignoring invalid integer property {}={}", confKey, raw);
            return null;
        }
    }

    private static Long readConfLong(String confKey) {
        String raw = Framework.getProperty(confKey);
        if (StringUtils.isBlank(raw)) {
            return null;
        }
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            log.warn("Ignoring invalid long property {}={}", confKey, raw);
            return null;
        }
    }

    private static String readConfString(String confKey) {
        String raw = Framework.getProperty(confKey);
        return raw == null ? null : raw.trim();
    }

    private static List<String> readConfList(String confKey) {
        String raw = Framework.getProperty(confKey);
        if (raw == null) {
            return null;
        }
        if (raw.isBlank()) {
            return Collections.emptyList();
        }
        return Arrays.stream(raw.split(","))
                     .map(String::trim)
                     .filter(s -> !s.isEmpty())
                     .collect(Collectors.toList());
    }

    // --- Readers for BulkActionDLQConfig document ---

    private static Boolean readDocBool(DocumentModel doc, String xpath) {
        if (doc == null) {
            return null;
        }
        Serializable val = doc.getPropertyValue(xpath);
        return val instanceof Boolean ? (Boolean) val : null;
    }

    private static Integer readDocInt(DocumentModel doc, String xpath) {
        if (doc == null) {
            return null;
        }
        Serializable val = doc.getPropertyValue(xpath);
        return val instanceof Number ? ((Number) val).intValue() : null;
    }

    private static Long readDocLong(DocumentModel doc, String xpath) {
        if (doc == null) {
            return null;
        }
        Serializable val = doc.getPropertyValue(xpath);
        return val instanceof Number ? ((Number) val).longValue() : null;
    }

    private static String readDocString(DocumentModel doc, String xpath) {
        if (doc == null) {
            return null;
        }
        Serializable val = doc.getPropertyValue(xpath);
        if (val == null) {
            return null;
        }
        String s = String.valueOf(val).trim();
        return s.isEmpty() ? null : s;
    }

    private static List<String> readDocList(DocumentModel doc, String xpath) {
        if (doc == null) {
            return null;
        }
        Serializable val = doc.getPropertyValue(xpath);
        if (val == null) {
            return null;
        }
        if (val instanceof String[] arr) {
            if (arr.length == 0) {
                return null;
            }
            return Arrays.stream(arr)
                         .filter(Objects::nonNull)
                         .map(String::trim)
                         .filter(s -> !s.isEmpty())
                         .collect(Collectors.toList());
        }
        if (val instanceof Collection<?> col) {
            if (col.isEmpty()) {
                return null;
            }
            return col.stream()
                      .filter(Objects::nonNull)
                      .map(Object::toString)
                      .map(String::trim)
                      .filter(s -> !s.isEmpty())
                      .collect(Collectors.toList());
        }
        return null;
    }

    // --- Parsers for API input ---

    private static Boolean parseBoolean(Object value) {
        if (value instanceof Boolean b) {
            return b;
        }
        return Boolean.parseBoolean(String.valueOf(value).trim());
    }

    private static Long parseLong(Object value) {
        if (value instanceof Number n) {
            return n.longValue();
        }
        return Long.parseLong(String.valueOf(value).trim());
    }

    private static List<String> parseList(Object value) {
        if (value instanceof Collection<?> col) {
            return col.stream()
                      .filter(Objects::nonNull)
                      .map(Object::toString)
                      .map(String::trim)
                      .filter(s -> !s.isEmpty())
                      .collect(Collectors.toList());
        }
        if (value instanceof String[] arr) {
            return Arrays.stream(arr)
                         .filter(Objects::nonNull)
                         .map(String::trim)
                         .filter(s -> !s.isEmpty())
                         .collect(Collectors.toList());
        }
        String raw = String.valueOf(value);
        if (raw.isBlank()) {
            return Collections.emptyList();
        }
        return Arrays.stream(raw.split(","))
                     .map(String::trim)
                     .filter(s -> !s.isEmpty())
                     .collect(Collectors.toList());
    }
}
