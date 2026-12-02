/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
import type { ApplicationUser } from '@maretha/webui-sdk';

export interface BulkDlqBlob {
	readonly name?: string;
	readonly 'mime-type'?: string;
	readonly length?: number | string;
	readonly data?: string;
}

export interface BulkDlqAttachmentItem {
	readonly file?: BulkDlqBlob;
}

export interface RetryHistoryItem {
	readonly commandId?: string;
	readonly triggeredBy?: string;
	readonly triggeredAt?: string;
	readonly mode?: string;
	readonly overriddenQuery?: string;
	readonly overriddenParamsJson?: string;
	readonly outcome?: string;
	readonly errorCount?: number;
	readonly completedAt?: string;
	readonly childDlqId?: string;
	readonly comment?: string;
}

export interface BulkDlqProperties {
	readonly 'dc:title'?: string;
	readonly 'dc:created'?: string;
	readonly 'file:content'?: BulkDlqBlob | null;
	readonly 'files:files'?: readonly BulkDlqAttachmentItem[];
	readonly 'dlq:commandId'?: string;
	readonly 'dlq:action'?: string;
	readonly 'dlq:username'?: string;
	readonly 'dlq:repository'?: string;
	readonly 'dlq:query'?: string;
	readonly 'dlq:queryLimit'?: number | null;
	readonly 'dlq:scroller'?: string;
	readonly 'dlq:scrollerType'?: string;
	readonly 'dlq:bucketSize'?: number;
	readonly 'dlq:batchSize'?: number;
	readonly 'dlq:batchTransactionTimeout'?: number;
	readonly 'dlq:sequentialScroll'?: boolean;
	readonly 'dlq:sequentialProcessing'?: boolean;
	readonly 'dlq:exclusive'?: boolean;
	readonly 'dlq:paramsJson'?: string;
	readonly 'dlq:replayable'?: boolean;
	readonly 'dlq:nonReplayableReason'?: string;
	readonly 'dlq:state'?: string;
	readonly 'dlq:rawState'?: string;
	readonly 'dlq:hasError'?: boolean;
	readonly 'dlq:errorCount'?: number;
	readonly 'dlq:errorCode'?: number;
	readonly 'dlq:errorMessage'?: string;
	readonly 'dlq:total'?: number;
	readonly 'dlq:processed'?: number;
	readonly 'dlq:skipCount'?: number;
	readonly 'dlq:succeededCount'?: number;
	readonly 'dlq:errorRatePercent'?: number;
	readonly 'dlq:queryLimitReached'?: boolean;
	readonly 'dlq:submitTime'?: string;
	readonly 'dlq:completedTime'?: string;
	readonly 'dlq:queueWaitMillis'?: number;
	readonly 'dlq:scrollDurationMillis'?: number;
	readonly 'dlq:wallClockProcessingMillis'?: number;
	readonly 'dlq:processingDurationMillis'?: number;
	readonly 'dlq:totalDurationMillis'?: number;
	readonly 'dlq:throughputDocsPerSec'?: number;
	readonly 'dlq:resultJson'?: string;
	readonly 'dlq:metricsSummaryText'?: string;
	readonly 'dlq:errorDetailsText'?: string;
	readonly 'dlq:capturedErrorDeltaCount'?: number;
	readonly 'dlq:logExcerptText'?: string;
	readonly 'dlq:streamHealthSnapshotJson'?: string;
	readonly 'dlq:triageStatus'?: string;
	readonly 'dlq:severity'?: string;
	readonly 'dlq:failureCategory'?: string;
	readonly 'dlq:recommendedNextSteps'?: string;
	readonly 'dlq:assignedTo'?: string;
	readonly 'dlq:resolutionNotes'?: string;
	readonly 'dlq:resolvedBy'?: string;
	readonly 'dlq:resolvedAt'?: string;
	readonly 'dlq:nodeId'?: string;
	readonly 'dlq:errorSignature'?: string;
	readonly 'dlq:occurrenceCount'?: number;
	readonly 'dlq:retryCount'?: number;
	readonly 'dlq:attemptNumber'?: number;
	readonly 'dlq:parentDlqId'?: string;
	readonly 'dlq:lastRetryCommandId'?: string;
	readonly 'dlq:lastRetryState'?: string;
	readonly 'dlq:retryHistory'?: readonly RetryHistoryItem[];
}

export interface BulkDlqDocument {
	readonly uid: string;
	readonly type: string;
	readonly title?: string;
	readonly path?: string;
	readonly properties: BulkDlqProperties;
	readonly contextParameters?: {
		readonly permissions?: readonly string[];
	};
}

export interface DlqStats {
	readonly openCount: number;
	readonly criticalCount: number;
	readonly retriedCount: number;
	readonly resolvedLast24h: number;
	readonly totalCount: number;
	readonly topFailingAction: string;
	readonly openByAction?: Readonly<Record<string, number>>;
}

export interface DlqConfigField {
	readonly fieldName: string;
	readonly confKey: string;
	readonly effectiveValue: unknown;
	readonly effectiveSource: 'conf' | 'default' | 'document';
	readonly confValue: unknown;
	readonly documentValue: unknown;
	readonly defaultValue: unknown;
	readonly hasConflict: boolean;
}

export interface DlqConfigResponse {
	readonly precedence: 'conf' | 'document';
	readonly configDocPath: string;
	readonly conflictCount: number;
	readonly fields: Readonly<Record<string, DlqConfigField>>;
}

export interface DlqConfigFieldSpec {
	readonly key: string;
	readonly label: string;
	readonly type: 'boolean' | 'number' | 'select' | 'text';
	readonly options?: readonly string[];
	readonly isList?: boolean;
}

export const DLQ_CONFIG_FIELD_SPECS: readonly DlqConfigFieldSpec[] = [
	{ key: 'enabled', label: 'Enable Bulk Action DLQ Capture', type: 'boolean' },
	{ key: 'captureAborted', label: 'Capture ABORTED Jobs', type: 'boolean' },
	{ key: 'captureStalled', label: 'Capture STALLED / Poison-Pill Jobs', type: 'boolean' },
	{ key: 'stallThresholdMinutes', label: 'Stall Inactivity Threshold (minutes)', type: 'number' },
	{
		key: 'captureQueryLimitReached',
		label: 'Capture Query-Limit Truncated Jobs',
		type: 'boolean',
	},
	{
		key: 'storageMode',
		label: 'Metrics/Log Storage Mode',
		type: 'select',
		options: ['both', 'blob', 'text'],
	},
	{ key: 'attachJsonReport', label: 'Attach JSON Report in files:files', type: 'boolean' },
	{
		key: 'logCollectorEnabled',
		label: 'Attach Correlated Server Log Excerpts',
		type: 'boolean',
	},
	{
		key: 'excludedActions',
		label: 'Excluded Actions (comma-separated)',
		type: 'text',
		isList: true,
	},
	{
		key: 'destructiveActions',
		label: 'Destructive Actions Requiring Confirmation',
		type: 'text',
		isList: true,
	},
	{
		key: 'maxErrorDeltasPerCommand',
		label: 'Max Error Deltas Buffered per Command',
		type: 'number',
	},
	{ key: 'maxInlineTextBytes', label: 'Max Inline Text Bytes', type: 'number' },
	{ key: 'maxBlobSizeBytes', label: 'Max file:content Blob Size (bytes)', type: 'number' },
	{ key: 'kvTtlDays', label: 'KV Mirror Retention (days)', type: 'number' },
	{
		key: 'rateLimitMaxPerActionPerHour',
		label: 'Rate Limit Max DLQ Docs / Action / Hour',
		type: 'number',
	},
	{
		key: 'dedupWindowMinutes',
		label: 'Deduplication Window (minutes, 0=off)',
		type: 'number',
	},
	{
		key: 'retentionResolvedDays',
		label: 'Auto-Purge Resolved/Ignored Docs (days)',
		type: 'number',
	},
	{
		key: 'retentionOpenDays',
		label: 'Auto-Purge Open Docs (days, 0=never)',
		type: 'number',
	},
	{ key: 'redactKeyPatterns', label: 'Sensitive Key Redaction Regex', type: 'text' },
	{
		key: 'webhookUrl',
		label: 'Alert Webhook URL (Slack / Teams / PagerDuty)',
		type: 'text',
	},
	{
		key: 'webhookMinSeverity',
		label: 'Webhook Minimum Severity',
		type: 'select',
		options: ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'],
	},
];

export interface RerunSampleDocument {
	readonly uid: string;
	readonly title: string;
	readonly type: string;
	readonly path: string;
}

export interface RerunPreview {
	readonly dlqDocId: string;
	readonly action: string;
	readonly effectiveQuery: string;
	readonly effectiveUsername: string;
	readonly replayable: boolean;
	readonly nonReplayableReason?: string | null;
	readonly destructive: boolean;
	readonly partialSuccessPreviously: boolean;
	readonly exclusiveRunning: boolean;
	readonly estimatedDocumentCount: number;
	readonly sampleDocuments: readonly RerunSampleDocument[];
	readonly warnings: readonly string[];
}

export interface RerunRequestPayload {
	readonly mode: 'EXACT' | 'OVERRIDE';
	readonly query?: string;
	readonly paramsJson?: string;
	readonly batchSize?: number;
	readonly bucketSize?: number;
	readonly batchTransactionTimeoutSeconds?: number;
	readonly queryLimit?: number;
	readonly runAsOriginalUser?: boolean;
	readonly comment?: string;
}

export interface RerunResult {
	readonly dlqDocId: string;
	readonly commandId: string;
	readonly action: string;
	readonly mode: string;
	readonly state: string;
	readonly retryCount: number;
}

export interface BatchRerunItemResult {
	readonly dlqDocId: string;
	readonly title?: string;
	readonly status: 'ERROR' | 'SKIPPED' | 'SUBMITTED';
	readonly commandId?: string;
	readonly reason?: string;
}

export interface BatchRerunResult {
	readonly submitted: number;
	readonly skipped: number;
	readonly failed: number;
	readonly results: readonly BatchRerunItemResult[];
}

export interface RetryLiveStatus {
	readonly dlqDocId: string;
	readonly lastRetryCommandId?: string;
	readonly triageStatus?: string;
	readonly state: string;
	readonly processed?: number;
	readonly total?: number;
	readonly errorCount?: number;
	readonly errorMessage?: string;
	readonly hasError?: boolean;
	readonly source?: 'history' | 'live';
}

export interface TriagePayload {
	readonly triageStatus?: string;
	readonly severity?: string;
	readonly assignedTo?: string;
	readonly resolutionNotes?: string;
}

export interface DlqAggregationBucket {
	readonly key: string;
	readonly docCount: number;
}

export interface DlqAggregation {
	readonly id: string;
	readonly extendedBuckets?: readonly DlqAggregationBucket[];
	readonly buckets?: readonly DlqAggregationBucket[];
}

export interface DlqSearchResponse {
	readonly entries: readonly BulkDlqDocument[];
	readonly totalSize: number;
	readonly currentPageIndex: number;
	readonly pageSize: number;
	readonly numberOfPages: number;
	readonly aggregations?: Readonly<Record<string, DlqAggregation>>;
}

export interface DlqSearchParams {
	readonly fulltext?: string;
	readonly commandId?: string;
	readonly action?: string;
	readonly state?: string;
	readonly triageStatus?: string;
	readonly severity?: string;
	readonly failureCategory?: string;
	readonly assignedTo?: string;
	readonly minErrorCount?: number | null;
	readonly quickFilters?: readonly string[];
	readonly sortBy?: string;
	readonly sortOrder?: 'asc' | 'desc';
	readonly currentPageIndex?: number;
	readonly pageSize?: number;
}

export const DLQ_TRIAGE_STATUSES = [
	'NEW',
	'INVESTIGATING',
	'RETRIED',
	'RETRY_FAILED',
	'RESOLVED',
	'IGNORED',
] as const;

export const DLQ_SEVERITIES = ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'] as const;

export const DLQ_STATES = [
	'COMPLETED_WITH_ERRORS',
	'ABORTED',
	'STALLED',
	'QUERY_LIMIT_REACHED',
] as const;

export const DLQ_QUICK_FILTERS = [
	{ id: 'openOnly', labelKey: 'ui.label.quickFilters.openOnly', fallback: 'Open Only' },
	{ id: 'criticalOnly', labelKey: 'ui.label.quickFilters.criticalOnly', fallback: 'Critical Only' },
	{ id: 'abortedOnly', labelKey: 'ui.label.quickFilters.abortedOnly', fallback: 'Aborted' },
	{ id: 'stalledOnly', labelKey: 'ui.label.quickFilters.stalledOnly', fallback: 'Stalled' },
	{
		id: 'replayableOnly',
		labelKey: 'ui.label.quickFilters.replayableOnly',
		fallback: 'Replayable Only',
	},
] as const;

export function asDlqDocument(
	raw: Readonly<Record<string, unknown>> | null | undefined,
): BulkDlqDocument | null {
	if (!raw || typeof raw['uid'] !== 'string') {
		return null;
	}
	return raw as unknown as BulkDlqDocument;
}

export function asDlqProperties(
	raw: Readonly<Record<string, unknown>> | BulkDlqDocument | null | undefined,
): BulkDlqProperties {
	if (!raw) {
		return {};
	}
	const props = (raw as Readonly<Record<string, unknown>>)['properties'];
	if (props && typeof props === 'object') {
		return props as BulkDlqProperties;
	}
	return {};
}

export function hasDocumentPermission(
	doc: Readonly<Record<string, unknown>> | null | undefined,
	permission: string,
): boolean {
	if (!doc) return false;
	const ctx = doc['contextParameters'] as Readonly<Record<string, unknown>> | undefined;
	const perms = ctx?.['permissions'];
	return Array.isArray(perms) && perms.includes(permission);
}

export function hasDlqAdminAccess(user: ApplicationUser | null | undefined): boolean {
	if (!user) return false;
	if (user.isAdministrator) return true;
	return (
		user.groups.includes('administrators') ||
		user.groups.includes('BulkDLQOperator') ||
		user.groups.includes('BulkDLQViewer')
	);
}

export function canRerunDlq(
	doc: Readonly<Record<string, unknown>> | null | undefined,
	user: ApplicationUser | null | undefined,
): boolean {
	if (!doc || doc['type'] !== 'BulkActionDLQ') return false;
	if (user?.isAdministrator) return true;
	return (
		Boolean(user?.groups.includes('BulkDLQOperator')) ||
		hasDocumentPermission(doc, 'BulkDLQRerun')
	);
}

export function canTriageDlq(
	doc: Readonly<Record<string, unknown>> | null | undefined,
	user: ApplicationUser | null | undefined,
): boolean {
	if (!doc || doc['type'] !== 'BulkActionDLQ') return false;
	if (user?.isAdministrator) return true;
	return (
		Boolean(user?.groups.includes('BulkDLQOperator')) ||
		hasDocumentPermission(doc, 'BulkDLQTriage') ||
		hasDocumentPermission(doc, 'Write')
	);
}
