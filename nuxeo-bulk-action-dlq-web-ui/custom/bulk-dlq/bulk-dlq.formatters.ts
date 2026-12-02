/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
import type { BulkDlqProperties, DlqConfigField } from './bulk-dlq.models';

export function formatMillis(ms: number | null | undefined): string {
	const value = Number(ms ?? 0);
	if (!Number.isFinite(value) || value <= 0) return '0 ms';
	if (value < 1000) return `${Math.round(value)} ms`;
	if (value < 60_000) return `${(value / 1000).toFixed(2)} s`;
	const minutes = Math.floor(value / 60_000);
	const seconds = ((value % 60_000) / 1000).toFixed(1);
	return `${minutes}m ${seconds}s`;
}

export function shortCommandId(id: string | null | undefined): string {
	if (!id) return '—';
	return id.length > 10 ? id.slice(0, 10) : id;
}

export function prettyJson(raw: string | null | undefined): string {
	if (!raw) return '(empty)';
	try {
		return JSON.stringify(JSON.parse(raw), null, 2);
	} catch {
		return raw;
	}
}

export function timelineSegmentPercent(
	props: BulkDlqProperties,
	segment: 'proc' | 'queue' | 'scroll',
): number {
	const q = Math.max(0, Number(props['dlq:queueWaitMillis'] ?? 0));
	const s = Math.max(0, Number(props['dlq:scrollDurationMillis'] ?? 0));
	const p = Math.max(0, Number(props['dlq:wallClockProcessingMillis'] ?? 0));
	const sum = q + s + p;
	if (sum <= 0) return 0;
	const target = segment === 'queue' ? q : segment === 'scroll' ? s : p;
	return Math.round((target / sum) * 1000) / 10;
}

export function severityBadgeClass(severity: string | null | undefined): string {
	switch (severity) {
		case 'CRITICAL':
			return 'dlq-pill dlq-sev-critical';
		case 'HIGH':
			return 'dlq-pill dlq-sev-high';
		case 'LOW':
			return 'dlq-pill dlq-sev-low';
		default:
			return 'dlq-pill dlq-sev-medium';
	}
}

export function triageBadgeClass(status: string | null | undefined): string {
	switch (status) {
		case 'RESOLVED':
			return 'dlq-pill dlq-triage-resolved';
		case 'RETRIED':
			return 'dlq-pill dlq-triage-retried';
		case 'RETRY_FAILED':
			return 'dlq-pill dlq-triage-retry-failed';
		case 'INVESTIGATING':
			return 'dlq-pill dlq-triage-investigating';
		case 'IGNORED':
			return 'dlq-pill dlq-triage-ignored';
		default:
			return 'dlq-pill dlq-triage-new';
	}
}

export function sourceBadgeClass(source: string | null | undefined): string {
	switch (source) {
		case 'conf':
			return 'dlq-pill dlq-src-conf';
		case 'document':
			return 'dlq-pill dlq-src-document';
		default:
			return 'dlq-pill dlq-src-default';
	}
}

export function formatConfigValue(value: unknown): string {
	if (value === null || value === undefined || value === '') return '(unset)';
	if (Array.isArray(value)) return value.join(', ');
	return String(value);
}

export function formatConfigConflict(
	precedence: 'conf' | 'document',
	field: DlqConfigField,
): string {
	if (precedence === 'document') {
		return `Document value (${formatConfigValue(field.documentValue)}) overrides nuxeo.conf (${formatConfigValue(field.confValue)}).`;
	}
	return `Overridden by nuxeo.conf (${formatConfigValue(field.confValue)}) — document value is ${formatConfigValue(field.documentValue)}.`;
}

export function firstAttachmentUrl(props: BulkDlqProperties): string {
	const files = props['files:files'];
	if (Array.isArray(files) && files.length > 0 && files[0]?.file?.data) {
		return files[0].file.data;
	}
	return '';
}

export function latestChildDlqId(props: BulkDlqProperties): string {
	const history = props['dlq:retryHistory'];
	if (!Array.isArray(history)) return '';
	for (let i = history.length - 1; i >= 0; i--) {
		const childId = history[i]?.childDlqId;
		if (childId) return childId;
	}
	return '';
}
