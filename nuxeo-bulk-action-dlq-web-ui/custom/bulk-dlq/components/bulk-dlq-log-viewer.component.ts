/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
import {
	ChangeDetectionStrategy,
	Component,
	computed,
	effect,
	inject,
	input,
	signal,
} from '@angular/core';
import { WebUiMessagePipe } from '@maretha/webui-sdk';
import { BulkDlqApiService } from '../bulk-dlq.api';
import { prettyJson } from '../bulk-dlq.formatters';
import type { BulkDlqProperties } from '../bulk-dlq.models';

type DiagTabId = 'command' | 'errors' | 'log' | 'metrics' | 'stream';

@Component({
	selector: 'custom-bulk-dlq-log-viewer',
	imports: [WebUiMessagePipe],
	changeDetection: ChangeDetectionStrategy.OnPush,
	styles: `
		.dlq-card {
			background: var(--bs-body-bg, #fff);
			border: 1px solid var(--bs-border-color, #dee2e6);
			border-radius: 6px;
			padding: 16px;
			margin-bottom: 16px;
		}
		.dlq-tabs {
			display: flex;
			flex-wrap: wrap;
			gap: 6px;
			border-bottom: 1px solid var(--bs-border-color, #dee2e6);
			padding-bottom: 8px;
			margin-bottom: 12px;
		}
		.dlq-code {
			background: #1e1e1e;
			color: #f1f1f1;
			padding: 14px;
			border-radius: 4px;
			max-height: 460px;
			overflow: auto;
			font-family: monospace;
			font-size: 12px;
			line-height: 1.5;
			white-space: pre-wrap;
			word-break: break-word;
			margin: 8px 0 0;
		}
		.dlq-meta-grid {
			display: grid;
			grid-template-columns: repeat(auto-fit, minmax(210px, 1fr));
			gap: 10px;
			font-size: 13px;
			margin-bottom: 10px;
		}
		.dlq-meta-label {
			display: block;
			font-size: 11px;
			text-transform: uppercase;
			color: var(--bs-secondary-color, #6c757d);
		}
		.dlq-mono {
			font-family: monospace;
			font-size: 12px;
			word-break: break-all;
		}
	`,
	template: `
		<section class="dlq-card">
			<h3 class="h6 mb-3">
				{{ 'bulkdlq.section.diagnostics' | webuiMessage: 'Diagnostic Reports & Logs' }}
			</h3>

			<div class="dlq-tabs" role="tablist" aria-label="Diagnostic log views">
				<button
					type="button"
					role="tab"
					id="dlq-tab-metrics"
					aria-controls="dlq-panel-metrics"
					[attr.aria-selected]="activeTab() === 'metrics'"
					class="btn btn-sm"
					[class.btn-primary]="activeTab() === 'metrics'"
					[class.btn-outline-secondary]="activeTab() !== 'metrics'"
					(click)="selectTab('metrics')"
				>
					{{ 'bulkdlq.diag.metricsSummary' | webuiMessage: 'Metrics Summary' }}
				</button>
				<button
					type="button"
					role="tab"
					id="dlq-tab-errors"
					aria-controls="dlq-panel-errors"
					[attr.aria-selected]="activeTab() === 'errors'"
					class="btn btn-sm"
					[class.btn-primary]="activeTab() === 'errors'"
					[class.btn-outline-secondary]="activeTab() !== 'errors'"
					(click)="selectTab('errors')"
				>
					{{ 'bulkdlq.diag.errorDeltas' | webuiMessage: 'Error Deltas' }}
					({{ properties()['dlq:capturedErrorDeltaCount'] ?? 0 }})
				</button>
				<button
					type="button"
					role="tab"
					id="dlq-tab-log"
					aria-controls="dlq-panel-log"
					[attr.aria-selected]="activeTab() === 'log'"
					class="btn btn-sm"
					[class.btn-primary]="activeTab() === 'log'"
					[class.btn-outline-secondary]="activeTab() !== 'log'"
					(click)="selectTab('log')"
				>
					{{ 'bulkdlq.diag.fullLogBlob' | webuiMessage: 'Full Log Blob (file:content)' }}
				</button>
				<button
					type="button"
					role="tab"
					id="dlq-tab-command"
					aria-controls="dlq-panel-command"
					[attr.aria-selected]="activeTab() === 'command'"
					class="btn btn-sm"
					[class.btn-primary]="activeTab() === 'command'"
					[class.btn-outline-secondary]="activeTab() !== 'command'"
					(click)="selectTab('command')"
				>
					{{ 'bulkdlq.diag.commandParams' | webuiMessage: 'Command & Parameters' }}
				</button>
				<button
					type="button"
					role="tab"
					id="dlq-tab-stream"
					aria-controls="dlq-panel-stream"
					[attr.aria-selected]="activeTab() === 'stream'"
					class="btn btn-sm"
					[class.btn-primary]="activeTab() === 'stream'"
					[class.btn-outline-secondary]="activeTab() !== 'stream'"
					(click)="selectTab('stream')"
				>
					{{ 'bulkdlq.diag.streamHealth' | webuiMessage: 'Cluster Stream Health' }}
				</button>
			</div>

			@switch (activeTab()) {
				@case ('metrics') {
					<div role="tabpanel" id="dlq-panel-metrics" aria-labelledby="dlq-tab-metrics">
						<div class="d-flex gap-2 align-items-center">
							<button type="button" class="btn btn-sm btn-outline-secondary" (click)="copyMetrics()">
								{{
									copied()
										? ('bulkdlq.action.copied' | webuiMessage: 'Copied to clipboard')
										: ('bulkdlq.action.copy' | webuiMessage: 'Copy')
								}}
							</button>
						</div>
						<pre class="dlq-code">{{
							properties()['dlq:metricsSummaryText'] || 'No inline metrics summary stored.'
						}}</pre>
					</div>
				}
				@case ('errors') {
					<div role="tabpanel" id="dlq-panel-errors" aria-labelledby="dlq-tab-errors">
						<pre class="dlq-code">{{
							properties()['dlq:errorDetailsText'] || 'No error deltas captured.'
						}}</pre>
					</div>
				}
				@case ('log') {
					<div role="tabpanel" id="dlq-panel-log" aria-labelledby="dlq-tab-log">
						<div class="d-flex flex-wrap gap-2 align-items-center">
							<label for="dlq-log-filter" class="visually-hidden">
								{{ 'bulkdlq.logs.filterPlaceholder' | webuiMessage: 'Filter log lines...' }}
							</label>
							<input
								id="dlq-log-filter"
								type="search"
								class="form-control form-control-sm"
								style="max-width: 280px"
								[value]="logFilter()"
								[placeholder]="
									'bulkdlq.logs.filterPlaceholder' | webuiMessage: 'Filter log lines...'
								"
								(input)="onFilterInput($event)"
							/>
							@if (blobUrl()) {
								<button
									type="button"
									class="btn btn-sm btn-outline-secondary"
									[disabled]="loadingBlob()"
									(click)="loadBlob()"
								>
									{{ 'bulkdlq.logs.reloadBlob' | webuiMessage: 'Reload Log Blob' }}
								</button>
								<a
									class="btn btn-sm btn-outline-primary"
									[href]="blobUrl()"
									target="_blank"
									rel="noopener noreferrer"
								>
									{{ 'bulkdlq.action.downloadBlob' | webuiMessage: 'Download Diagnostic Log' }}
								</a>
							}
						</div>
						<pre class="dlq-code">{{ filteredLogText() }}</pre>
					</div>
				}
				@case ('command') {
					<div role="tabpanel" id="dlq-panel-command" aria-labelledby="dlq-tab-command">
						<div class="dlq-meta-grid">
							<div>
								<span class="dlq-meta-label">
									{{ 'bulkdlq.field.repository' | webuiMessage: 'Repository' }}
								</span>
								<span class="dlq-mono">{{ properties()['dlq:repository'] || '—' }}</span>
							</div>
							<div>
								<span class="dlq-meta-label">
									{{ 'bulkdlq.field.scroller' | webuiMessage: 'Scroller' }}
								</span>
								<span class="dlq-mono">
									{{ properties()['dlq:scroller'] || 'default' }}
									({{ properties()['dlq:scrollerType'] || 'document' }})
								</span>
							</div>
							<div>
								<span class="dlq-meta-label">
									{{ 'bulkdlq.field.bucketSize' | webuiMessage: 'Bucket Size' }} /
									{{ 'bulkdlq.field.batchSize' | webuiMessage: 'Batch Size' }}
								</span>
								<span class="dlq-mono">
									{{ properties()['dlq:bucketSize'] ?? 0 }} /
									{{ properties()['dlq:batchSize'] ?? 0 }}
								</span>
							</div>
							<div>
								<span class="dlq-meta-label">
									{{ 'bulkdlq.field.batchTimeout' | webuiMessage: 'Batch TX Timeout (s)' }} /
									{{ 'bulkdlq.field.queryLimit' | webuiMessage: 'Query Limit' }}
								</span>
								<span class="dlq-mono">
									{{ properties()['dlq:batchTransactionTimeout'] ?? 0 }}s /
									{{ properties()['dlq:queryLimit'] ?? '—' }}
								</span>
							</div>
						</div>
						<strong class="small">
							{{ 'bulkdlq.field.query' | webuiMessage: 'Query (NXQL / Scroller)' }}
						</strong>
						<pre class="dlq-code">{{ properties()['dlq:query'] || '(no query)' }}</pre>
						<div class="mt-2">
							<strong class="small">
								{{ 'bulkdlq.field.paramsJson' | webuiMessage: 'Action Parameters (JSON)' }}
							</strong>
							<pre class="dlq-code">{{ pretty(properties()['dlq:paramsJson']) }}</pre>
						</div>
						@if (properties()['dlq:resultJson']) {
							<div class="mt-2">
								<strong class="small">
									{{ 'bulkdlq.field.resultJson' | webuiMessage: 'Action Result (JSON)' }}
								</strong>
								<pre class="dlq-code">{{ pretty(properties()['dlq:resultJson']) }}</pre>
							</div>
						}
					</div>
				}
				@case ('stream') {
					<div role="tabpanel" id="dlq-panel-stream" aria-labelledby="dlq-tab-stream">
						<div class="dlq-meta-grid">
							<div>
								<span class="dlq-meta-label">
									{{ 'bulkdlq.field.nodeId' | webuiMessage: 'Node ID' }}
								</span>
								<span class="dlq-mono">{{ properties()['dlq:nodeId'] || '—' }}</span>
							</div>
							<div>
								<span class="dlq-meta-label">
									{{ 'bulkdlq.field.errorSignature' | webuiMessage: 'Error Signature' }}
								</span>
								<span class="dlq-mono">{{ properties()['dlq:errorSignature'] || '—' }}</span>
							</div>
						</div>
						<pre class="dlq-code">{{ pretty(properties()['dlq:streamHealthSnapshotJson']) }}</pre>
					</div>
				}
			}
		</section>
	`,
})
export class BulkDlqLogViewerComponent {
	private readonly api = inject(BulkDlqApiService);

	readonly documentId = input<string>('');
	readonly properties = input.required<BulkDlqProperties>();

	readonly activeTab = signal<DiagTabId>('metrics');
	readonly blobContent = signal<string>('');
	readonly loadedDocId = signal<string>('');
	readonly loadingBlob = signal(false);
	readonly logFilter = signal('');
	readonly copied = signal(false);

	readonly blobUrl = computed(() => this.properties()['file:content']?.data ?? '');
	readonly pretty = prettyJson;

	readonly filteredLogText = computed(() => {
		if (this.loadingBlob()) {
			return 'Loading diagnostic blob...';
		}
		const source =
			this.blobContent() ||
			this.properties()['dlq:logExcerptText'] ||
			'No diagnostic log blob or excerpt available.';
		const needle = this.logFilter().trim().toLowerCase();
		if (!needle) {
			return source;
		}
		const matched = source.split('\n').filter((line) => line.toLowerCase().includes(needle));
		return matched.length > 0 ? matched.join('\n') : '(No matching lines)';
	});

	constructor() {
		effect(() => {
			const id = this.documentId();
			if (id !== this.loadedDocId()) {
				this.blobContent.set('');
				if (this.activeTab() === 'log' && this.blobUrl()) {
					void this.loadBlob();
				}
			}
		});
	}

	selectTab(tab: DiagTabId): void {
		this.activeTab.set(tab);
		if (tab === 'log' && this.blobUrl() && this.loadedDocId() !== this.documentId()) {
			void this.loadBlob();
		}
	}

	onFilterInput(event: Event): void {
		const target = event.target as HTMLInputElement;
		this.logFilter.set(target.value);
	}

	async loadBlob(): Promise<void> {
		const url = this.blobUrl();
		if (!url) return;
		this.loadingBlob.set(true);
		try {
			const text = await this.api.fetchBlobText(url);
			this.blobContent.set(text);
			this.loadedDocId.set(this.documentId());
		} catch (error) {
			const message = error instanceof Error ? error.message : String(error);
			this.blobContent.set(`Unable to load diagnostic blob inline: ${message}`);
		} finally {
			this.loadingBlob.set(false);
		}
	}

	async copyMetrics(): Promise<void> {
		const text = this.properties()['dlq:metricsSummaryText'] ?? '';
		if (!text || typeof navigator === 'undefined' || !navigator.clipboard) return;
		try {
			await navigator.clipboard.writeText(text);
			this.copied.set(true);
			setTimeout(() => this.copied.set(false), 2000);
		} catch {
			// Ignore clipboard failures in restricted contexts.
		}
	}
}
