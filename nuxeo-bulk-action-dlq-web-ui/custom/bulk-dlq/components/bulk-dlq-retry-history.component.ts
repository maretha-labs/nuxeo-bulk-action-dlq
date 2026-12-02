/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
import { ChangeDetectionStrategy, Component, computed, inject, input, output, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { WebUiDatePipe, WebUiMessagePipe } from '@maretha/webui-sdk';
import { BulkDlqApiService } from '../bulk-dlq.api';
import type { BulkDlqProperties, RetryLiveStatus } from '../bulk-dlq.models';

@Component({
	selector: 'custom-bulk-dlq-retry-history',
	imports: [RouterLink, WebUiDatePipe, WebUiMessagePipe],
	changeDetection: ChangeDetectionStrategy.OnPush,
	styles: `
		.dlq-card {
			background: var(--bs-body-bg, #fff);
			border: 1px solid var(--bs-border-color, #dee2e6);
			border-radius: 6px;
			padding: 16px;
			margin-bottom: 16px;
		}
		.dlq-mono {
			font-family: monospace;
			font-size: 12px;
			word-break: break-all;
		}
		.dlq-live-banner {
			background: #e3f2fd;
			border-left: 4px solid #1565c0;
			color: #0d47a1;
			padding: 10px 12px;
			border-radius: 4px;
			font-size: 13px;
			margin-bottom: 12px;
		}
	`,
	template: `
		<section class="dlq-card">
			<div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
				<h3 class="h6 mb-0">
					{{ 'bulkdlq.section.retryHistory' | webuiMessage: 'Retry History & Linked Attempts' }}
					({{ properties()['dlq:retryCount'] ?? 0 }})
				</h3>
				@if (properties()['dlq:lastRetryCommandId']) {
					<div class="d-flex align-items-center gap-2">
						<span class="dlq-mono text-muted">
							{{ 'bulkdlq.retry.lastCommand' | webuiMessage: 'Last Retry Command' }}:
							{{ properties()['dlq:lastRetryCommandId'] }}
							({{ properties()['dlq:lastRetryState'] || '—' }})
						</span>
						<button
							type="button"
							class="btn btn-sm btn-outline-primary"
							[disabled]="refreshing()"
							(click)="refreshStatus()"
						>
							{{ 'bulkdlq.retry.refreshStatus' | webuiMessage: 'Refresh Retry Status' }}
						</button>
					</div>
				}
			</div>

			@if (liveStatus(); as live) {
				<div class="dlq-live-banner" role="status">
					<strong>
						{{ 'bulkdlq.retry.liveStatus' | webuiMessage: 'Live Bulk Service Status' }}:
					</strong>
					<code>{{ live.lastRetryCommandId }}</code> — <strong>{{ live.state }}</strong>
					@if (live.total !== undefined) {
						<span>
							({{ live.processed ?? 0 }} / {{ live.total }}, errors: {{ live.errorCount ?? 0 }})
						</span>
					}
					<span class="ms-2 badge text-bg-light">{{ live.source ?? 'live' }}</span>
				</div>
			}

			@if (statusError()) {
				<div class="alert alert-danger py-2 px-3 small" role="alert">{{ statusError() }}</div>
			}

			@if (history().length === 0) {
				<p class="text-muted small mb-0">
					{{
						'bulkdlq.retry.noAttempts'
							| webuiMessage: 'No re-run attempts have been submitted for this job yet.'
					}}
				</p>
			} @else {
				<div class="table-responsive">
					<table class="table table-sm align-middle mb-0">
						<thead>
							<tr>
								<th scope="col">
									{{ 'bulkdlq.field.commandId' | webuiMessage: 'Command ID' }}
								</th>
								<th scope="col">{{ 'bulkdlq.retry.mode' | webuiMessage: 'Mode' }}</th>
								<th scope="col">
									{{ 'bulkdlq.retry.triggeredBy' | webuiMessage: 'Triggered By' }}
								</th>
								<th scope="col">
									{{ 'bulkdlq.retry.triggeredAt' | webuiMessage: 'Triggered At' }}
								</th>
								<th scope="col">{{ 'bulkdlq.retry.outcome' | webuiMessage: 'Outcome' }}</th>
								<th scope="col">{{ 'bulkdlq.field.errorCount' | webuiMessage: 'Errors' }}</th>
								<th scope="col">
									{{ 'bulkdlq.retry.linkedChild' | webuiMessage: 'Linked Child DLQ' }}
								</th>
								<th scope="col">
									{{ 'bulkdlq.rerun.comment' | webuiMessage: 'Operator Comment' }}
								</th>
							</tr>
						</thead>
						<tbody>
							@for (entry of history(); track entry.commandId ?? $index) {
								<tr>
									<td class="dlq-mono">{{ entry.commandId || '—' }}</td>
									<td>{{ entry.mode || '—' }}</td>
									<td>{{ entry.triggeredBy || '—' }}</td>
									<td>{{ entry.triggeredAt | webuiDate: 'short' }}</td>
									<td>
										<span class="badge text-bg-secondary">{{ entry.outcome || '—' }}</span>
									</td>
									<td>{{ entry.errorCount ?? 0 }}</td>
									<td>
										@if (entry.childDlqId) {
											<a
												class="fw-semibold text-decoration-none"
												[routerLink]="['/browse/documents', entry.childDlqId]"
											>
												{{ 'bulkdlq.lineage.openChild' | webuiMessage: 'Open Child DLQ' }} →
											</a>
										} @else {
											<span>—</span>
										}
									</td>
									<td>{{ entry.comment || '—' }}</td>
								</tr>
							}
						</tbody>
					</table>
				</div>
			}
		</section>
	`,
})
export class BulkDlqRetryHistoryComponent {
	private readonly api = inject(BulkDlqApiService);

	readonly documentId = input.required<string>();
	readonly properties = input.required<BulkDlqProperties>();
	readonly refreshed = output<RetryLiveStatus>();

	readonly refreshing = signal(false);
	readonly liveStatus = signal<RetryLiveStatus | null>(null);
	readonly statusError = signal('');

	readonly history = computed(() => this.properties()['dlq:retryHistory'] ?? []);

	async refreshStatus(): Promise<void> {
		const id = this.documentId();
		if (!id) return;
		this.refreshing.set(true);
		this.statusError.set('');
		try {
			const res = await this.api.refreshRetryStatus(id);
			this.liveStatus.set(res);
			this.refreshed.emit(res);
		} catch (error) {
			this.statusError.set(error instanceof Error ? error.message : String(error));
		} finally {
			this.refreshing.set(false);
		}
	}
}
