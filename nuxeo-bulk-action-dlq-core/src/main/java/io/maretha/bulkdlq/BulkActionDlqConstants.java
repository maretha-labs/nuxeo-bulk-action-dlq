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

    public static final String DOCTYPE_DLQ = "BulkActionDLQ";

    public static final String DOCTYPE_DLQ_ROOT = "BulkActionDLQRoot";

    public static final String DOCTYPE_DLQ_FOLDER = "BulkActionDLQFolder";

    public static final String DOCTYPE_DLQ_SEARCH = "BulkActionDLQSearch";

    public static final String SCHEMA_DLQ = "bulk_action_dlq";

    public static final String SCHEMA_DLQ_PREFIX = "dlq";

    public static final String DLQ_ROOT_NAME = "BulkActionDLQ";

    public static final String DLQ_ROOT_PATH = "/" + DLQ_ROOT_NAME;

    public static final String DLQ_KV_STORE_NAME = "bulkDlq";

    public static final String DLQ_PAGE_PROVIDER_NAME = "bulk_action_dlq_search";

    public static final String GROUP_VIEWER = "BulkDLQViewer";

    public static final String GROUP_OPERATOR = "BulkDLQOperator";

    public static final String AUDIT_CATEGORY = "BulkActionDLQ";

    private BulkActionDlqConstants() {
        // Constants only
    }
}
