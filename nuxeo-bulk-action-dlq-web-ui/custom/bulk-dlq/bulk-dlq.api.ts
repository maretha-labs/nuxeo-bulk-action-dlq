/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { WebUiAppState } from '@maretha/webui-sdk';
import { firstValueFrom } from 'rxjs';
import type {
	BatchRerunResult,
	DlqConfigResponse,
	DlqSearchParams,
	DlqSearchResponse,
	DlqStats,
	RerunPreview,
	RerunRequestPayload,
	RerunResult,
	RetryLiveStatus,
	TriagePayload,
} from './bulk-dlq.models';

@Injectable({ providedIn: 'root' })
export class BulkDlqApiService {
	private readonly http = inject(HttpClient);
	private readonly appState = inject(WebUiAppState);

	private baseUrl(): string {
		const configured = this.appState.nuxeoUrl?.trim();
		return configured ? configured.replace(/\/+$/, '') : '/nuxeo';
	}

	private automation<T>(
		operationId: string,
		input?: string | readonly string[],
		params: Readonly<Record<string, unknown>> = {},
	): Promise<T> {
		const body: Record<string, unknown> = { params };
		if (Array.isArray(input)) {
			body['input'] = `docs:${input.join(',')}`;
		} else if (typeof input === 'string' && input.length > 0) {
			body['input'] = `doc:${input}`;
		}
		return firstValueFrom(
			this.http.post<T>(`${this.baseUrl()}/api/v1/automation/${operationId}`, body),
		);
	}

	getStats(): Promise<DlqStats> {
		return this.automation<DlqStats>('BulkDLQ.GetStats');
	}

	getConfig(): Promise<DlqConfigResponse> {
		return this.automation<DlqConfigResponse>('BulkDLQ.GetConfig');
	}

	saveConfig(updates: Readonly<Record<string, unknown>>): Promise<DlqConfigResponse> {
		return this.automation<DlqConfigResponse>('BulkDLQ.SaveConfig', undefined, {
			updatesJson: JSON.stringify(updates),
		});
	}

	resetConfig(fields?: readonly string[]): Promise<DlqConfigResponse> {
		const params: Record<string, unknown> = {};
		if (fields && fields.length > 0) {
			params['fields'] = fields.join(',');
		}
		return this.automation<DlqConfigResponse>('BulkDLQ.ResetConfig', undefined, params);
	}

	previewRerun(
		dlqDocId: string,
		query?: string,
		runAsOriginalUser = false,
	): Promise<RerunPreview> {
		const params: Record<string, unknown> = { runAsOriginalUser };
		if (query && query.trim().length > 0) {
			params['query'] = query;
		}
		return this.automation<RerunPreview>('BulkDLQ.Preview', dlqDocId, params);
	}

	rerun(dlqDocId: string, request: RerunRequestPayload): Promise<RerunResult> {
		const params: Record<string, unknown> = {
			mode: request.mode,
			runAsOriginalUser: Boolean(request.runAsOriginalUser),
		};
		if (request.query !== undefined) params['query'] = request.query;
		if (request.paramsJson !== undefined) params['paramsJson'] = request.paramsJson;
		if (request.batchSize !== undefined) params['batchSize'] = request.batchSize;
		if (request.bucketSize !== undefined) params['bucketSize'] = request.bucketSize;
		if (request.batchTransactionTimeoutSeconds !== undefined) {
			params['batchTransactionTimeoutSeconds'] = request.batchTransactionTimeoutSeconds;
		}
		if (request.queryLimit !== undefined) params['queryLimit'] = request.queryLimit;
		if (request.comment) params['comment'] = request.comment;
		return this.automation<RerunResult>('BulkDLQ.Rerun', dlqDocId, params);
	}

	batchRerun(
		dlqDocIds: readonly string[],
		runAsOriginalUser = false,
		comment = '',
	): Promise<BatchRerunResult> {
		return this.automation<BatchRerunResult>('BulkDLQ.BatchRerun', dlqDocIds, {
			runAsOriginalUser,
			comment,
		});
	}

	triage(dlqDocIds: string | readonly string[], payload: TriagePayload): Promise<unknown> {
		const params: Record<string, unknown> = {};
		if (payload.triageStatus !== undefined) params['triageStatus'] = payload.triageStatus;
		if (payload.severity !== undefined) params['severity'] = payload.severity;
		if (payload.assignedTo !== undefined) params['assignedTo'] = payload.assignedTo;
		if (payload.resolutionNotes !== undefined) {
			params['resolutionNotes'] = payload.resolutionNotes;
		}
		return this.automation<unknown>('BulkDLQ.Triage', dlqDocIds, params);
	}

	refreshRetryStatus(dlqDocId: string): Promise<RetryLiveStatus> {
		return this.automation<RetryLiveStatus>('BulkDLQ.RefreshStatus', dlqDocId);
	}

	search(searchParams: DlqSearchParams): Promise<DlqSearchResponse> {
		let params = new HttpParams()
			.set('currentPageIndex', String(searchParams.currentPageIndex ?? 0))
			.set('pageSize', String(searchParams.pageSize ?? 20))
			.set('sortBy', searchParams.sortBy ?? 'dlq:completedTime')
			.set('sortOrder', searchParams.sortOrder ?? 'desc');

		if (searchParams.fulltext?.trim()) {
			params = params.set('ecm_fulltext', `${searchParams.fulltext.trim()}*`);
		}
		if (searchParams.commandId?.trim()) {
			params = params.set('dlq_commandId', `%${searchParams.commandId.trim()}%`);
		}
		if (searchParams.action?.trim()) {
			params = params.set('action_agg', JSON.stringify([searchParams.action.trim()]));
		}
		if (searchParams.state?.trim()) {
			params = params.set('state_agg', JSON.stringify([searchParams.state.trim()]));
		}
		if (searchParams.triageStatus?.trim()) {
			params = params.set(
				'triage_status_agg',
				JSON.stringify([searchParams.triageStatus.trim()]),
			);
		}
		if (searchParams.severity?.trim()) {
			params = params.set('severity_agg', JSON.stringify([searchParams.severity.trim()]));
		}
		if (searchParams.failureCategory?.trim()) {
			params = params.set(
				'failure_category_agg',
				JSON.stringify([searchParams.failureCategory.trim()]),
			);
		}
		if (searchParams.assignedTo?.trim()) {
			params = params.set('dlq_assignedTo', searchParams.assignedTo.trim());
		}
		if (
			searchParams.minErrorCount !== null &&
			searchParams.minErrorCount !== undefined &&
			Number.isFinite(searchParams.minErrorCount)
		) {
			params = params.set('dlq_minErrorCount', String(searchParams.minErrorCount));
		}
		if (searchParams.quickFilters && searchParams.quickFilters.length > 0) {
			params = params.set('quickFilters', searchParams.quickFilters.join(','));
		}

		const headers = new HttpHeaders({
			properties: 'dublincore,common,uid,file,files,bulk_action_dlq',
			'enrichers.document': 'permissions',
		});

		return firstValueFrom(
			this.http.get<DlqSearchResponse>(
				`${this.baseUrl()}/api/v1/search/pp/bulk_action_dlq_search/execute`,
				{ params, headers },
			),
		);
	}

	fetchBlobText(blobUrl: string): Promise<string> {
		return firstValueFrom(this.http.get(blobUrl, { responseType: 'text' }));
	}
}
