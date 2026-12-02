/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.listeners;

import static io.maretha.bulkdlq.BulkActionDlqConstants.*;
import static io.maretha.bulkdlq.config.BulkDlqConfigDefaults.CONF_WEBHOOK_SECRET;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.nuxeo.ecm.core.api.DocumentModel;
import org.nuxeo.ecm.core.event.Event;
import org.nuxeo.ecm.core.event.EventBundle;
import org.nuxeo.ecm.core.event.PostCommitEventListener;
import org.nuxeo.ecm.core.event.impl.DocumentEventContext;
import org.nuxeo.runtime.api.Framework;

import com.fasterxml.jackson.databind.ObjectMapper;

import io.maretha.bulkdlq.config.BulkActionDlqConfigService;
import io.maretha.bulkdlq.config.EffectiveDlqConfig;
import io.maretha.bulkdlq.model.BulkActionDlqAdapter;

/**
 * Optional post-commit webhook notifier for Slack, Teams, PagerDuty, or custom alert sinks.
 * Only fires when {@code webhookUrl} is configured and failure severity meets {@code webhookMinSeverity}.
 */
public class DlqWebhookNotificationListener implements PostCommitEventListener {

    private static final Logger log = LogManager.getLogger(DlqWebhookNotificationListener.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    @Override
    public void handleEvent(EventBundle events) {
        BulkActionDlqConfigService cfgService = Framework.getService(BulkActionDlqConfigService.class);
        if (cfgService == null) {
            return;
        }
        EffectiveDlqConfig cfg = cfgService.getEffectiveConfig();
        String url = cfg.getWebhookUrl();
        if (StringUtils.isBlank(url)) {
            return;
        }
        int minRank = severityRank(cfg.getWebhookMinSeverity());
        for (Event event : events) {
            String name = event.getName();
            if (!EVENT_DLQ_CREATED.equals(name) && !EVENT_DLQ_STALLED.equals(name)) {
                continue;
            }
            if (!(event.getContext() instanceof DocumentEventContext ctx)) {
                continue;
            }
            DocumentModel doc = ctx.getSourceDocument();
            if (doc == null || !DOCTYPE_DLQ.equals(doc.getType())) {
                continue;
            }
            BulkActionDlqAdapter dlq = doc.getAdapter(BulkActionDlqAdapter.class);
            if (severityRank(dlq.getSeverity()) < minRank) {
                continue;
            }
            postWebhook(url, name, dlq);
        }
    }

    private void postWebhook(String url, String eventName, BulkActionDlqAdapter dlq) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("event", eventName);
            payload.put("dlqDocId", dlq.getId());
            payload.put("commandId", dlq.getCommandId());
            payload.put("action", dlq.getAction());
            payload.put("state", dlq.getState());
            payload.put("severity", dlq.getSeverity());
            payload.put("failureCategory", dlq.getFailureCategory());
            payload.put("errorCount", dlq.getErrorCount());
            payload.put("total", dlq.getTotal());
            payload.put("errorMessage", dlq.getErrorMessage());
            payload.put("recommendedNextSteps", dlq.getRecommendedNextSteps());
            payload.put("text", String.format("[%s] Bulk Action '%s' failed (%s): %d errors / %d docs — %s",
                    dlq.getSeverity(), dlq.getAction(), dlq.getState(), dlq.getErrorCount(), dlq.getTotal(),
                    StringUtils.defaultString(dlq.getErrorMessage(), "See BulkActionDLQ doc " + dlq.getId())));

            HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(url))
                                                 .timeout(Duration.ofSeconds(10))
                                                 .header("Content-Type", "application/json")
                                                 .POST(HttpRequest.BodyPublishers.ofString(
                                                         MAPPER.writeValueAsString(payload)));
            String secret = Framework.getProperty(CONF_WEBHOOK_SECRET);
            if (StringUtils.isNotBlank(secret)) {
                req.header("Authorization", "Bearer " + secret.trim());
            }
            HttpResponse<String> resp = HTTP.send(req.build(), HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 400) {
                log.warn("BulkActionDLQ webhook returned HTTP {} for doc={}", resp.statusCode(), dlq.getId());
            }
        } catch (Exception e) {
            log.warn("Failed to dispatch BulkActionDLQ webhook for doc={}: {}", dlq.getId(), e.getMessage());
        }
    }

    static int severityRank(String severity) {
        if (SEVERITY_CRITICAL.equalsIgnoreCase(severity)) {
            return 4;
        }
        if (SEVERITY_HIGH.equalsIgnoreCase(severity)) {
            return 3;
        }
        if (SEVERITY_MEDIUM.equalsIgnoreCase(severity)) {
            return 2;
        }
        return 1;
    }
}
