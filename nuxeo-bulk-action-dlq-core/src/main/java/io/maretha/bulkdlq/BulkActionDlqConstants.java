/*
 * (C) Copyright 2026 Maretha Solutions
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.maretha.bulkdlq;

/**
 * Shared constants for the Nuxeo Bulk Action DLQ add-on.
 */
public final class BulkActionDlqConstants {

    // Document types
    public static final String DOCTYPE_DLQ = "BulkActionDLQ";
    public static final String DOCTYPE_DLQ_ROOT = "BulkActionDLQRoot";
    public static final String DOCTYPE_DLQ_FOLDER = "BulkActionDLQFolder";
    public static final String DOCTYPE_DLQ_CONFIG = "BulkActionDLQConfig";
    public static final String DOCTYPE_DLQ_SEARCH = "BulkActionDLQSearch";

    // Schemas & prefixes
    public static final String SCHEMA_DLQ = "bulk_action_dlq";
    public static final String SCHEMA_DLQ_PREFIX = "dlq";
    public static final String SCHEMA_CONFIG = "bulk_action_dlq_config";
    public static final String SCHEMA_CONFIG_PREFIX = "dlqcfg";

    // Paths
    public static final String DLQ_ROOT_NAME = "BulkActionDLQ";
    public static final String DLQ_ROOT_PATH = "/" + DLQ_ROOT_NAME;
    public static final String DLQ_CONFIG_NAME = "config";
    public static final String DLQ_CONFIG_PATH = DLQ_ROOT_PATH + "/" + DLQ_CONFIG_NAME;

    // KV store (auto-inherits cluster default store with isolated "bulkDlq" namespace)
    public static final String DLQ_KV_STORE_NAME = "bulkDlq";
    public static final String KV_CMD_PREFIX = "cmd:";
    public static final String KV_ERR_PREFIX = "err:";
    public static final String KV_HB_PREFIX = "hb:";
    public static final String KV_RETRY_PREFIX = "retry:";
    public static final String KV_RATE_PREFIX = "rate:";
    public static final String KV_CONFIG_VERSION_KEY = "config:version";

    // Page provider
    public static final String DLQ_PAGE_PROVIDER_NAME = "bulk_action_dlq_search";

    // Security groups & permissions
    public static final String GROUP_VIEWER = "BulkDLQViewer";
    public static final String GROUP_OPERATOR = "BulkDLQOperator";
    public static final String PERM_RERUN = "BulkDLQRerun";
    public static final String PERM_TRIAGE = "BulkDLQTriage";

    // Audit & Events
    public static final String AUDIT_CATEGORY = "BulkActionDLQ";
    public static final String EVENT_DLQ_CREATED = "bulkActionDlqCreated";
    public static final String EVENT_DLQ_STALLED = "bulkActionDlqStalled";
    public static final String EVENT_DLQ_RETRIED = "bulkActionDlqRetried";
    public static final String EVENT_DLQ_RESOLVED = "bulkActionDlqResolved";
    public static final String EVENT_DLQ_TRIAGED = "bulkActionDlqTriaged";
    public static final String EVENT_DLQ_CONFIG_UPDATED = "bulkActionDlqConfigUpdated";

    // Failure states (dlq:state)
    public static final String STATE_COMPLETED_WITH_ERRORS = "COMPLETED_WITH_ERRORS";
    public static final String STATE_ABORTED = "ABORTED";
    public static final String STATE_STALLED = "STALLED";
    public static final String STATE_QUERY_LIMIT_REACHED = "QUERY_LIMIT_REACHED";

    // Triage statuses (dlq:triageStatus)
    public static final String TRIAGE_NEW = "NEW";
    public static final String TRIAGE_INVESTIGATING = "INVESTIGATING";
    public static final String TRIAGE_RETRIED = "RETRIED";
    public static final String TRIAGE_RETRY_FAILED = "RETRY_FAILED";
    public static final String TRIAGE_RESOLVED = "RESOLVED";
    public static final String TRIAGE_IGNORED = "IGNORED";

    // Severities (dlq:severity)
    public static final String SEVERITY_CRITICAL = "CRITICAL";
    public static final String SEVERITY_HIGH = "HIGH";
    public static final String SEVERITY_MEDIUM = "MEDIUM";
    public static final String SEVERITY_LOW = "LOW";

    // Failure categories (dlq:failureCategory)
    public static final String CAT_QUERY_ERROR = "QUERY_ERROR";
    public static final String CAT_PERMISSION_ERROR = "PERMISSION_ERROR";
    public static final String CAT_TIMEOUT = "TIMEOUT";
    public static final String CAT_DATA_CORRUPTION = "DATA_CORRUPTION";
    public static final String CAT_EXTERNAL_SERVICE = "EXTERNAL_SERVICE";
    public static final String CAT_EXCLUSIVE_CONFLICT = "EXCLUSIVE_CONFLICT";
    public static final String CAT_ABORTED_BY_USER = "ABORTED_BY_USER";
    public static final String CAT_STALLED_POISON_PILL = "STALLED_POISON_PILL";
    public static final String CAT_QUERY_LIMIT = "QUERY_LIMIT_TRUNCATED";
    public static final String CAT_UNKNOWN = "UNKNOWN";

    // Scroller types (dlq:scrollerType)
    public static final String SCROLLER_DOCUMENT = "DOCUMENT";
    public static final String SCROLLER_GENERIC = "GENERIC";
    public static final String SCROLLER_EXTERNAL = "EXTERNAL";

    // Storage modes
    public static final String STORAGE_BOTH = "both";
    public static final String STORAGE_BLOB = "blob";
    public static final String STORAGE_TEXT = "text";

    // BulkActionDLQ xpaths
    public static final String PROP_COMMAND_ID = "dlq:commandId";
    public static final String PROP_ACTION = "dlq:action";
    public static final String PROP_USERNAME = "dlq:username";
    public static final String PROP_REPOSITORY = "dlq:repository";
    public static final String PROP_QUERY = "dlq:query";
    public static final String PROP_QUERY_LIMIT = "dlq:queryLimit";
    public static final String PROP_SCROLLER = "dlq:scroller";
    public static final String PROP_SCROLLER_TYPE = "dlq:scrollerType";
    public static final String PROP_BUCKET_SIZE = "dlq:bucketSize";
    public static final String PROP_BATCH_SIZE = "dlq:batchSize";
    public static final String PROP_BATCH_TX_TIMEOUT = "dlq:batchTransactionTimeout";
    public static final String PROP_SEQ_SCROLL = "dlq:sequentialScroll";
    public static final String PROP_SEQ_PROCESSING = "dlq:sequentialProcessing";
    public static final String PROP_EXCLUSIVE = "dlq:exclusive";
    public static final String PROP_PARAMS_JSON = "dlq:paramsJson";
    public static final String PROP_RAW_COMMAND_AVRO = "dlq:rawCommandAvro";
    public static final String PROP_REPLAYABLE = "dlq:replayable";
    public static final String PROP_NON_REPLAYABLE_REASON = "dlq:nonReplayableReason";

    public static final String PROP_STATE = "dlq:state";
    public static final String PROP_RAW_STATE = "dlq:rawState";
    public static final String PROP_HAS_ERROR = "dlq:hasError";
    public static final String PROP_ERROR_COUNT = "dlq:errorCount";
    public static final String PROP_ERROR_CODE = "dlq:errorCode";
    public static final String PROP_ERROR_MESSAGE = "dlq:errorMessage";
    public static final String PROP_TOTAL = "dlq:total";
    public static final String PROP_PROCESSED = "dlq:processed";
    public static final String PROP_SKIP_COUNT = "dlq:skipCount";
    public static final String PROP_SUCCEEDED_COUNT = "dlq:succeededCount";
    public static final String PROP_ERROR_RATE_PERCENT = "dlq:errorRatePercent";
    public static final String PROP_QUERY_LIMIT_REACHED = "dlq:queryLimitReached";
    public static final String PROP_SUBMIT_TIME = "dlq:submitTime";
    public static final String PROP_SCROLL_START_TIME = "dlq:scrollStartTime";
    public static final String PROP_SCROLL_END_TIME = "dlq:scrollEndTime";
    public static final String PROP_PROCESSING_START_TIME = "dlq:processingStartTime";
    public static final String PROP_PROCESSING_END_TIME = "dlq:processingEndTime";
    public static final String PROP_COMPLETED_TIME = "dlq:completedTime";
    public static final String PROP_QUEUE_WAIT_MILLIS = "dlq:queueWaitMillis";
    public static final String PROP_SCROLL_DURATION_MILLIS = "dlq:scrollDurationMillis";
    public static final String PROP_WALL_CLOCK_MILLIS = "dlq:wallClockProcessingMillis";
    public static final String PROP_PROCESSING_DURATION_MILLIS = "dlq:processingDurationMillis";
    public static final String PROP_TOTAL_DURATION_MILLIS = "dlq:totalDurationMillis";
    public static final String PROP_THROUGHPUT_DOCS_PER_SEC = "dlq:throughputDocsPerSec";
    public static final String PROP_RESULT_JSON = "dlq:resultJson";

    public static final String PROP_METRICS_SUMMARY_TEXT = "dlq:metricsSummaryText";
    public static final String PROP_ERROR_DETAILS_TEXT = "dlq:errorDetailsText";
    public static final String PROP_CAPTURED_ERROR_DELTA_COUNT = "dlq:capturedErrorDeltaCount";
    public static final String PROP_LOG_EXCERPT_TEXT = "dlq:logExcerptText";
    public static final String PROP_STREAM_HEALTH_JSON = "dlq:streamHealthSnapshotJson";

    public static final String PROP_TRIAGE_STATUS = "dlq:triageStatus";
    public static final String PROP_SEVERITY = "dlq:severity";
    public static final String PROP_FAILURE_CATEGORY = "dlq:failureCategory";
    public static final String PROP_RECOMMENDED_NEXT_STEPS = "dlq:recommendedNextSteps";
    public static final String PROP_ASSIGNED_TO = "dlq:assignedTo";
    public static final String PROP_RESOLUTION_NOTES = "dlq:resolutionNotes";
    public static final String PROP_RESOLVED_BY = "dlq:resolvedBy";
    public static final String PROP_RESOLVED_AT = "dlq:resolvedAt";
    public static final String PROP_NODE_ID = "dlq:nodeId";
    public static final String PROP_ERROR_SIGNATURE = "dlq:errorSignature";
    public static final String PROP_OCCURRENCE_COUNT = "dlq:occurrenceCount";

    public static final String PROP_RETRY_COUNT = "dlq:retryCount";
    public static final String PROP_ATTEMPT_NUMBER = "dlq:attemptNumber";
    public static final String PROP_PARENT_DLQ_ID = "dlq:parentDlqId";
    public static final String PROP_LAST_RETRY_COMMAND_ID = "dlq:lastRetryCommandId";
    public static final String PROP_LAST_RETRY_STATE = "dlq:lastRetryState";
    public static final String PROP_RETRY_HISTORY = "dlq:retryHistory";

    private BulkActionDlqConstants() {
        // Constants only
    }
}
