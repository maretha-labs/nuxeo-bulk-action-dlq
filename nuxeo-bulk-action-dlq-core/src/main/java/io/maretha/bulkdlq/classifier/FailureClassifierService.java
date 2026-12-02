/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
package io.maretha.bulkdlq.classifier;

import static io.maretha.bulkdlq.BulkActionDlqConstants.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import org.apache.commons.lang3.StringUtils;

/**
 * Classifies failed Bulk Action jobs into an operational category, severity, actionable Next Steps
 * playbook, and stable SHA-256 error signature for grouping and deduplication.
 */
public final class FailureClassifierService {

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
    private static final Pattern NUMBER_PATTERN = Pattern.compile("\\b\\d+\\b");

    private final List<FailureClassifierDescriptor> customDescriptors;

    public FailureClassifierService(List<FailureClassifierDescriptor> customDescriptors) {
        this.customDescriptors = customDescriptors == null ? List.of()
                : customDescriptors.stream()
                                   .filter(FailureClassifierDescriptor::isEnabled)
                                   .sorted(Comparator.comparingInt(FailureClassifierDescriptor::getPriority))
                                   .toList();
    }

    public FailureClassification classify(String dlqState, String action, int errorCode, String errorMessage,
            String scrollerType, long processed, long total) {
        String category = null;
        String severity = null;
        String nextSteps = null;

        // 1. Evaluate custom XML descriptors first (lowest priority number wins)
        for (FailureClassifierDescriptor d : customDescriptors) {
            if (matches(d, dlqState, action, errorCode, errorMessage)) {
                category = StringUtils.defaultIfBlank(d.getCategory(), CAT_UNKNOWN);
                severity = StringUtils.defaultIfBlank(d.getSeverity(), SEVERITY_MEDIUM);
                nextSteps = StringUtils.trimToEmpty(d.getNextSteps());
                break;
            }
        }

        // 2. Built-in Nuxeo LTS 2023 rules fallback
        if (category == null) {
            String msg = errorMessage == null ? "" : errorMessage;
            String msgLower = msg.toLowerCase();

            if (STATE_STALLED.equals(dlqState)) {
                category = CAT_STALLED_POISON_PILL;
                severity = SEVERITY_CRITICAL;
                nextSteps = "1. Inspect worker logs for a terminated computation thread (continueOnFailure=false).\n"
                        + "2. Check Nuxeo Stream consumer lag and dead computations via /api/v1/management/stream.\n"
                        + "3. Identify and fix or exclude the poison-pill document, recover/restart the stream processor, then click Re-run (optionally with a smaller batchSize).";
            } else if (STATE_QUERY_LIMIT_REACHED.equals(dlqState)) {
                category = CAT_QUERY_LIMIT;
                severity = SEVERITY_LOW;
                nextSteps = "1. The NXQL query matched more documents than queryLimit and stopped early.\n"
                        + "2. Review the matched scope and click Re-run with Overrides to raise queryLimit or narrow the NXQL query into batches.";
            } else if (STATE_ABORTED.equals(dlqState)) {
                category = CAT_ABORTED_BY_USER;
                severity = SEVERITY_MEDIUM;
                nextSteps = String.format(
                        "1. Confirm whether this abort was intentional or triggered by a scroller flush retry.%n"
                                + "2. Partial work may have occurred (%d processed of %d total) — verify action idempotency.%n"
                                + "3. Review the diagnostic log in file:content, then click Re-run (or narrow the NXQL query to remaining documents).",
                        processed, total);
            } else if (errorCode == 400 || msgLower.contains("queryparseexception")
                    || msgLower.contains("invalid query") || msgLower.contains("illegalargument")) {
                category = CAT_QUERY_ERROR;
                severity = SEVERITY_MEDIUM;
                nextSteps = "1. Inspect the NXQL query and schema/property names under Command Details.\n"
                        + "2. Click Re-run with Overrides, fix the query syntax or parameter values, click Dry-Run Preview to verify match count, and submit.";
            } else if (errorCode == 401 || errorCode == 403 || msgLower.contains("securityexception")
                    || msgLower.contains("loginexception") || msgLower.contains("access denied")
                    || msgLower.contains("forbidden")) {
                category = CAT_PERMISSION_ERROR;
                severity = SEVERITY_HIGH;
                nextSteps = "1. Confirm the original user still exists and holds required ACLs on the target documents.\n"
                        + "2. Grant missing permissions or use Re-run with Overrides as an Administrator.";
            } else if (errorCode == 408 || errorCode == 504 || msgLower.contains("timeout")
                    || msgLower.contains("timed out") || msgLower.contains("transaction rollback")) {
                category = CAT_TIMEOUT;
                severity = SEVERITY_HIGH;
                nextSteps = "1. Check database, Elasticsearch/OpenSearch, and cluster load during the failure window.\n"
                        + "2. Click Re-run with Overrides and increase batchTransactionTimeout or lower batchSize/bucketSize.";
            } else if (msgLower.contains("exclusive") && msgLower.contains("already running")) {
                category = CAT_EXCLUSIVE_CONFLICT;
                severity = SEVERITY_LOW;
                nextSteps = "1. Wait for the currently running exclusive instance of this bulk action to complete.\n"
                        + "2. Once idle, click Re-run to execute this command.";
            } else if (errorCode == 404 || msgLower.contains("propertyconversionexception")
                    || msgLower.contains("documentnotfoundexception") || msgLower.contains("corrupt")) {
                category = CAT_DATA_CORRUPTION;
                severity = SEVERITY_HIGH;
                nextSteps = "1. Inspect the Captured Error Deltas and file:content log for failing document UUIDs.\n"
                        + "2. Repair or exclude corrupted documents via Re-run with Overrides (e.g., AND ecm:uuid NOT IN (...)).";
            } else if (errorCode == 502 || errorCode == 503 || msgLower.contains("elasticsearch")
                    || msgLower.contains("opensearch") || msgLower.contains("connection refused")
                    || msgLower.contains("s3") || msgLower.contains("unavailable")) {
                category = CAT_EXTERNAL_SERVICE;
                severity = SEVERITY_CRITICAL;
                nextSteps = "1. Verify external dependency health (Elasticsearch/OpenSearch, S3, DB, or downstream API).\n"
                        + "2. Once the dependency recovers, click Re-run to replay the command.";
            } else {
                category = CAT_UNKNOWN;
                severity = errorCode >= 500 ? SEVERITY_HIGH : SEVERITY_MEDIUM;
                nextSteps = "1. Review the Error Deltas and full diagnostic log in file:content to identify the root cause.\n"
                        + "2. Fix any underlying data or configuration issue.\n"
                        + "3. Use Dry-Run Preview and Re-run (Exact or with Overrides), or mark Resolved/Ignored with resolution notes.";
            }
        }

        if (SCROLLER_EXTERNAL.equals(scrollerType)) {
            nextSteps = nextSteps
                    + "\n\nNote (External Scroller): This command used an external scroller (no NXQL query) and cannot be automatically re-scrolled from Nuxeo UI. Re-trigger it from the originating external importer or pipeline.";
        }

        String signature = computeErrorSignature(action, category, errorCode, errorMessage);
        return new FailureClassification(category, severity, nextSteps, signature);
    }

    private boolean matches(FailureClassifierDescriptor d, String state, String action, int errorCode,
            String errorMessage) {
        if (StringUtils.isNotBlank(d.getState()) && !d.getState().equalsIgnoreCase(state)) {
            return false;
        }
        if (StringUtils.isNotBlank(d.getAction()) && !d.getAction().equalsIgnoreCase(action)) {
            return false;
        }
        if (d.getErrorCode() != null && d.getErrorCode() != errorCode) {
            return false;
        }
        if (StringUtils.isNotBlank(d.getMessagePattern())) {
            if (errorMessage == null) {
                return false;
            }
            try {
                if (!Pattern.compile(d.getMessagePattern(), Pattern.CASE_INSENSITIVE).matcher(errorMessage).find()) {
                    return false;
                }
            } catch (PatternSyntaxException e) {
                return false;
            }
        }
        return true;
    }

    public static String computeErrorSignature(String action, String category, int errorCode, String errorMessage) {
        String normalizedMsg = errorMessage == null ? "" : errorMessage.trim();
        normalizedMsg = UUID_PATTERN.matcher(normalizedMsg).replaceAll("<uuid>");
        normalizedMsg = NUMBER_PATTERN.matcher(normalizedMsg).replaceAll("<n>");
        if (normalizedMsg.length() > 256) {
            normalizedMsg = normalizedMsg.substring(0, 256);
        }
        String raw = String.join("|", StringUtils.defaultString(action), StringUtils.defaultString(category),
                Integer.toString(errorCode), normalizedMsg);
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash).substring(0, 32);
        } catch (NoSuchAlgorithmException e) {
            return Integer.toHexString(raw.hashCode());
        }
    }
}
