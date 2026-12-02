/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
import {
	ChangeDetectionStrategy,
	Component,
	computed,
	inject,
	input,
	OnInit,
	output,
	signal,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import {
	WebUiDatePipe,
	WebUiMessagePipe,
	type ApplicationUser,
} from '@maretha/webui-sdk';
import { BulkDlqApiService } from '../bulk-dlq.api';
import {
	severityBadgeClass,
	shortCommandId,
	triageBadgeClass,
} from '../bulk-dlq.formatters';
import {
	DLQ_QUICK_FILTERS,
	DLQ_SEVERITIES,
	DLQ_STATES,
	DLQ_TRIAGE_STATUSES,
	type BulkDlqDocument,
	type RerunResult,
} from '../bulk-dlq.models';
import { BulkDlqRerunDialogComponent } from '../components/bulk-dlq-rerun-dialog.component';

@Component({
	selector: 'custom-bulk-dlq-admin-search',
	imports: [RouterLink, WebUiDatePipe, WebUiMessagePipe, BulkDlqRerunDialogComponent],
	changeDetection: ChangeDetectionStrategy.OnPush,
	styles: `
		.dlq-guide {
			background: var(--bs-body-bg, #fff);
			border: 1px solid var(--bs-border-color, #dee2e6);
			border-radius: 6px;
			padding: 10px 14px;
			margin-bottom: 14px;
			font-size: 13px;
		}
		.dlq-guide summary {
			cursor: pointer;
			font-weight: 600;
		}
		.dlq-filter-bar {
			background: var(--bs-body-bg, #fff);
			border: 1px solid var(--bs-border-color, #dee2e6);
			border-radius: 6px;
			padding: 12px 14px;
			margin-bottom: 14px;
		}
		.dlq-pill {
			display: inline-block;
			padding: 2px 7px;
			border-radius: 10px;
			font-size: 11px;
			font-weight: 700;
			margin-right: 4px;
		}
		.dlq-sev-critical {
			background: #ffebee;
			color: #b71c1c;
		}
		.dlq-sev-high {
			background: #fff3e0;
			color: #e65100;
		}
		.dlq-sev-medium {
			background: #fffde7;
			color: #f57f17;
		}
		.dlq-sev-low {
			background: #e8f5e9;
			color: #2e7d32;
		}
		.dlq-triage-resolved {
			background: #e8f5e9;
			color: #1b5e20;
		}
		.dlq-triage-retried {
			background: #e3f2fd;
			color: #0d47a1;
		}
		.dlq-triage-retry-failed {
			background: #ffebee;
			color: #c62828;
		}
		.dlq-triage-new {
			background: #fff3e0;
			color: #e65100;
		}
		.dlq-triage-investigating {
			background: #ede7f6;
			color: #4527a0;
		}
		.dlq-triage-ignored {
			background: #eceff1;
			color: #455a64;
		}
		.dlq-clamp-2 {
			display: -webkit-box;
			-webkit-line-clamp: 2;
			-webkit-box-orient: vertical;
			overflow: hidden;
			font-size: 12px;
			line-height: 1.4;
			max-width: 280px;
		}
		.dlq-mono {
			font-family: monospace;
			font-size: 11px;
		}
		.dlq-backdrop {
			position: fixed;
			inset: 0;
			background: rgba(15, 23, 42, 0.55);
			z-index: 1050;
			display: flex;
			align-items: center;
			justify-content: center;
			padding: 16px;
		}
		.dlq-logs-modal {
			background: var(--bs-body-bg, #fff);
			border-radius: 8px;
			width: 760px;
			max-width: 96vw;
			max-height: 88vh;
			display: flex;
			flex-direction: column;
			overflow: hidden;
			box-shadow: 0 20px 45px rgba(0, 0, 0, 0.25);
		}
		.dlq-code {
			background: #1e1e1e;
			color: #f1f1f1;
			padding: 12px;
			border-radius: 4px;
			max-height: 380px;
			overflow: auto;
			font-family: monospace;
			font-size: 12px;
			white-space: pre-wrap;
		}
	`,
	template: `
		<details class="dlq-guide">
			<summary>
				{{ 'bulkdlq.guide.title' | webuiMessage: 'How to Triage & Re-run Failed Bulk Actions' }}
			</summary>
			<ul class="mt-2 mb-0 ps-3">
				<li>
					<strong>COMPLETED_WITH_ERRORS</strong>: Bulk action finished with one or more errors.
					Review <em>Next Steps</em> and the diagnostic log in <code>file:content</code>, then click
					<strong>Re-run</strong> (Exact or with Overrides).
				</li>
				<li>
					<strong>ABORTED</strong>: Job stopped mid-run. The original command was mirrored
					automatically; verify idempotency before re-running.
				</li>
				<li>
					<strong>STALLED</strong>: Worker halted with no progress. Inspect cluster stream lag and
					server logs before re-running.
				</li>
				<li>
					<strong>Auto-Resolution &amp; Linked Retries</strong>: Clean retries auto-resolve the DLQ
					document; failed retries create a linked child <code>BulkActionDLQ</code> document so you
					can navigate back and forth between attempts.
				</li>
			</ul>
		</details>

		<div class="dlq-filter-bar">
			<div class="d-flex flex-wrap gap-2 mb-3">
				@for (qf of quickFilters; track qf.id) {
					<button
						type="button"
						class="btn btn-sm"
						[class.btn-primary]="isQuickFilterActive(qf.id)"
						[class.btn-outline-secondary]="!isQuickFilterActive(qf.id)"
						(click)="toggleQuickFilter(qf.id)"
					>
						{{ qf.labelKey | webuiMessage: qf.fallback }}
					</button>
				}
			</div>

			<div class="row g-2 align-items-end">
				<div class="col-md-3">
					<label for="dlq-search-fulltext" class="form-label small mb-1">
						{{ 'bulkdlq.search.search' | webuiMessage: 'Search' }}
					</label>
					<input
						id="dlq-search-fulltext"
						type="search"
						class="form-control form-control-sm"
						[value]="fulltext()"
						[placeholder]="
							'bulkdlq.search.fulltextPlaceholder'
								| webuiMessage: 'Search action, error message, command ID, query...'
						"
						(input)="fulltext.set(inputVal($event))"
						(keydown.enter)="runSearch(0)"
					/>
				</div>
				<div class="col-md-2">
					<label for="dlq-search-cmd" class="form-label small mb-1">
						{{ 'bulkdlq.field.commandId' | webuiMessage: 'Command ID' }}
					</label>
					<input
						id="dlq-search-cmd"
						type="text"
						class="form-control form-control-sm"
						[value]="commandId()"
						(input)="commandId.set(inputVal($event))"
						(keydown.enter)="runSearch(0)"
					/>
				</div>
				<div class="col-md-2">
					<label for="dlq-search-triage" class="form-label small mb-1">
						{{ 'bulkdlq.field.triageStatus' | webuiMessage: 'Triage Status' }}
					</label>
					<select
						id="dlq-search-triage"
						class="form-select form-select-sm"
						[value]="triageStatus()"
						(change)="triageStatus.set(selectVal($event)); runSearch(0)"
					>
						<option value="">All</option>
						@for (st of triageStatuses; track st) {
							<option [value]="st">{{ st }}</option>
						}
					</select>
				</div>
				<div class="col-md-2">
					<label for="dlq-search-state" class="form-label small mb-1">
						{{ 'bulkdlq.field.state' | webuiMessage: 'DLQ State' }}
					</label>
					<select
						id="dlq-search-state"
						class="form-select form-select-sm"
						[value]="dlqState()"
						(change)="dlqState.set(selectVal($event)); runSearch(0)"
					>
						<option value="">All</option>
						@for (st of states; track st) {
							<option [value]="st">{{ st }}</option>
						}
					</select>
				</div>
				<div class="col-md-1">
					<label for="dlq-search-sev" class="form-label small mb-1">
						{{ 'bulkdlq.field.severity' | webuiMessage: 'Severity' }}
					</label>
					<select
						id="dlq-search-sev"
						class="form-select form-select-sm"
						[value]="severity()"
						(change)="severity.set(selectVal($event)); runSearch(0)"
					>
						<option value="">All</option>
						@for (sev of severities; track sev) {
							<option [value]="sev">{{ sev }}</option>
						}
					</select>
				</div>
				<div class="col-md-2 d-flex gap-1">
					<button
						type="button"
						class="btn btn-sm btn-primary flex-fill"
						[disabled]="loading()"
						(click)="runSearch(0)"
					>
						{{ 'bulkdlq.search.search' | webuiMessage: 'Search' }}
					</button>
					<button
						type="button"
						class="btn btn-sm btn-outline-secondary"
						(click)="clearFilters()"
					>
						{{ 'bulkdlq.search.clearFilters' | webuiMessage: 'Clear Filters' }}
					</button>
				</div>
			</div>
		</div>

		@if (notice()) {
			<div class="alert alert-success py-2 px-3 small" role="status">{{ notice() }}</div>
		}
		@if (error()) {
			<div class="alert alert-danger py-2 px-3 small" role="alert">{{ error() }}</div>
		}

		@if (selectedIds().size > 0) {
			<div class="d-flex flex-wrap align-items-center gap-2 mb-2">
				<button
					type="button"
					class="btn btn-sm btn-primary"
					[disabled]="batchBusy()"
					(click)="batchRerun()"
				>
					{{ 'bulkdlq.action.batchRerun' | webuiMessage: 'Batch Re-run' }}
					({{ selectedIds().size }})
				</button>
				<button
					type="button"
					class="btn btn-sm btn-outline-success"
					[disabled]="batchBusy()"
					(click)="batchResolve()"
				>
					{{ 'bulkdlq.action.markResolved' | webuiMessage: 'Mark Resolved' }}
					({{ selectedIds().size }})
				</button>
			</div>
		}

		<div class="table-responsive bg-body border rounded">
			<table class="table table-hover table-sm align-middle mb-0">
				<thead>
					<tr>
						<th scope="col" style="width: 34px">
							<input
								type="checkbox"
								class="form-check-input"
								aria-label="Select all visible rows"
								[checked]="allVisibleSelected()"
								(change)="toggleAllVisible($event)"
							/>
						</th>
						<th scope="col">{{ 'bulkdlq.field.action' | webuiMessage: 'Bulk Action' }}</th>
						<th scope="col">{{ 'bulkdlq.col.status' | webuiMessage: 'Status & Severity' }}</th>
						<th scope="col">{{ 'bulkdlq.col.metrics' | webuiMessage: 'Metrics' }}</th>
						<th scope="col">{{ 'bulkdlq.col.whatFailed' | webuiMessage: 'What Failed' }}</th>
						<th scope="col">
							{{ 'bulkdlq.field.recommendedNextSteps' | webuiMessage: 'Recommended Next Steps' }}
						</th>
						<th scope="col">{{ 'bulkdlq.field.completedTime' | webuiMessage: 'Completed At' }}</th>
						<th scope="col">{{ 'bulkdlq.col.actions' | webuiMessage: 'Actions' }}</th>
					</tr>
				</thead>
				<tbody>
					@if (loading()) {
						<tr>
							<td colspan="8" class="text-center text-muted py-4">Loading failed bulk actions...</td>
						</tr>
					} @else if (entries().length === 0) {
						<tr>
							<td colspan="8" class="text-center text-muted py-4">
								{{
									'bulkdlq.search.noResults'
										| webuiMessage: 'No failed Bulk Action DLQ records match your filters.'
								}}
							</td>
						</tr>
					} @else {
						@for (item of entries(); track item.uid) {
							<tr>
								<td>
									<input
										type="checkbox"
										class="form-check-input"
										[attr.aria-label]="'Select ' + (item.properties['dlq:action'] ?? item.uid)"
										[checked]="selectedIds().has(item.uid)"
										(change)="toggleRow(item.uid)"
									/>
								</td>
								<td>
									<a
										class="fw-semibold text-decoration-none"
										[routerLink]="['/browse/documents', item.uid]"
									>
										{{ item.properties['dlq:action'] || item.title || item.uid }}
									</a>
									<div class="dlq-mono text-muted">
										{{ shortId(item.properties['dlq:commandId']) }}
										@if (item.properties['dlq:parentDlqId']) {
											<span>· #{{ item.properties['dlq:attemptNumber'] ?? 2 }}</span>
										}
									</div>
								</td>
								<td>
									<div>
										<span [class]="triageClass(item.properties['dlq:triageStatus'])">
											{{ item.properties['dlq:triageStatus'] ?? 'NEW' }}
										</span>
										<span [class]="severityClass(item.properties['dlq:severity'])">
											{{ item.properties['dlq:severity'] ?? 'MEDIUM' }}
										</span>
									</div>
									<div class="small text-muted">{{ item.properties['dlq:state'] }}</div>
								</td>
								<td class="small">
									<strong>{{ item.properties['dlq:errorCount'] ?? 0 }}</strong>
									/ {{ item.properties['dlq:total'] ?? 0 }}
									<div class="text-muted">{{ item.properties['dlq:errorRatePercent'] ?? 0 }}% err</div>
								</td>
								<td>
									<span class="badge text-bg-light border mb-1">
										{{ item.properties['dlq:failureCategory'] ?? 'UNKNOWN' }}
									</span>
									<div class="dlq-clamp-2" [title]="item.properties['dlq:errorMessage'] ?? ''">
										{{ item.properties['dlq:errorMessage'] || '—' }}
									</div>
								</td>
								<td>
									<div
										class="dlq-clamp-2"
										[title]="item.properties['dlq:recommendedNextSteps'] ?? ''"
									>
										{{ item.properties['dlq:recommendedNextSteps'] || '—' }}
									</div>
								</td>
								<td class="small">
									{{ item.properties['dlq:completedTime'] | webuiDate: 'short' }}
								</td>
								<td>
									<div class="d-flex gap-1">
										<button
											type="button"
											class="btn btn-sm btn-primary"
											[disabled]="item.properties['dlq:replayable'] === false"
											(click)="openRerun(item)"
										>
											{{ 'bulkdlq.action.rerun' | webuiMessage: 'Re-run Bulk Action' }}
										</button>
										<button
											type="button"
											class="btn btn-sm btn-outline-secondary"
											(click)="inspectedDoc.set(item)"
										>
											{{ 'bulkdlq.action.logs' | webuiMessage: 'Logs' }}
										</button>
									</div>
								</td>
							</tr>
						}
					}
				</tbody>
			</table>
		</div>

		@if (numberOfPages() > 1) {
			<div class="d-flex justify-content-between align-items-center mt-2 small">
				<span>
					Page {{ currentPageIndex() + 1 }} / {{ numberOfPages() }} ({{ totalSize() }} total)
				</span>
				<div class="btn-group btn-group-sm">
					<button
						type="button"
						class="btn btn-outline-secondary"
						[disabled]="currentPageIndex() <= 0 || loading()"
						(click)="runSearch(currentPageIndex() - 1)"
					>
						Prev
					</button>
					<button
						type="button"
						class="btn btn-outline-secondary"
						[disabled]="currentPageIndex() + 1 >= numberOfPages() || loading()"
						(click)="runSearch(currentPageIndex() + 1)"
					>
						Next
					</button>
				</div>
			</div>
		}

		<custom-bulk-dlq-rerun-dialog
			[open]="rerunDoc() !== null"
			[document]="rerunDoc()"
			[user]="user()"
			(dismissed)="rerunDoc.set(null)"
			(submitted)="onRerunSubmitted($event)"
		/>

		@if (inspectedDoc(); as doc) {
			<div
				class="dlq-backdrop"
				role="dialog"
				aria-modal="true"
				aria-labelledby="dlq-quick-logs-title"
				(keydown.escape)="inspectedDoc.set(null)"
			>
				<div class="dlq-logs-modal">
					<div class="d-flex justify-content-between align-items-center p-3 border-bottom">
						<h2 id="dlq-quick-logs-title" class="h6 mb-0">
							{{ 'bulkdlq.logs.quickTitle' | webuiMessage: 'Quick Logs & Next Steps' }}:
							{{ doc.properties['dlq:action'] }}
						</h2>
						<button
							type="button"
							class="btn-close"
							[attr.aria-label]="'bulkdlq.action.close' | webuiMessage: 'Close'"
							(click)="inspectedDoc.set(null)"
						></button>
					</div>
					<div class="p-3 overflow-auto">
						<div class="mb-2 small">
							<strong>
								{{ 'bulkdlq.field.recommendedNextSteps' | webuiMessage: 'Recommended Next Steps' }}:
							</strong>
							<div style="white-space: pre-line" class="mt-1">
								{{ doc.properties['dlq:recommendedNextSteps'] || '—' }}
							</div>
						</div>
						<pre class="dlq-code">{{ doc.properties['dlq:metricsSummaryText'] }}

{{ doc.properties['dlq:errorDetailsText'] }}</pre>
					</div>
					<div class="d-flex justify-content-end gap-2 p-3 border-top">
						@if (doc.properties['file:content']?.data; as blobUrl) {
							<a
								class="btn btn-sm btn-outline-primary"
								[href]="blobUrl"
								target="_blank"
								rel="noopener noreferrer"
							>
								{{ 'bulkdlq.action.downloadBlob' | webuiMessage: 'Download Diagnostic Log' }}
							</a>
						}
						<a
							class="btn btn-sm btn-outline-secondary"
							[routerLink]="['/browse/documents', doc.uid]"
							(click)="inspectedDoc.set(null)"
						>
							Open Document
						</a>
						<button
							type="button"
							class="btn btn-sm btn-primary"
							(click)="inspectedDoc.set(null)"
						>
							{{ 'bulkdlq.action.close' | webuiMessage: 'Close' }}
						</button>
					</div>
				</div>
			</div>
		}
	`,
})
export class BulkDlqAdminSearchComponent implements OnInit {
	private readonly api = inject(BulkDlqApiService);

	readonly user = input<ApplicationUser | null | undefined>(null);
	readonly updated = output<void>();

	readonly quickFilters = DLQ_QUICK_FILTERS;
	readonly triageStatuses = DLQ_TRIAGE_STATUSES;
	readonly states = DLQ_STATES;
	readonly severities = DLQ_SEVERITIES;

	readonly fulltext = signal('');
	readonly commandId = signal('');
	readonly triageStatus = signal('');
	readonly dlqState = signal('');
	readonly severity = signal('');
	readonly activeQuickFilters = signal<readonly string[]>(['openOnly']);

	readonly entries = signal<readonly BulkDlqDocument[]>([]);
	readonly totalSize = signal(0);
	readonly currentPageIndex = signal(0);
	readonly numberOfPages = signal(1);
	readonly loading = signal(false);
	readonly batchBusy = signal(false);
	readonly error = signal('');
	readonly notice = signal('');

	readonly selectedIds = signal<ReadonlySet<string>>(new Set());
	readonly rerunDoc = signal<BulkDlqDocument | null>(null);
	readonly inspectedDoc = signal<BulkDlqDocument | null>(null);

	readonly severityClass = severityBadgeClass;
	readonly triageClass = triageBadgeClass;
	readonly shortId = shortCommandId;

	readonly allVisibleSelected = computed(() => {
		const rows = this.entries();
		const selected = this.selectedIds();
		return rows.length > 0 && rows.every((row) => selected.has(row.uid));
	});

	ngOnInit(): void {
		void this.runSearch(0);
	}

	isQuickFilterActive(id: string): boolean {
		return this.activeQuickFilters().includes(id);
	}

	toggleQuickFilter(id: string): void {
		const current = this.activeQuickFilters();
		this.activeQuickFilters.set(
			current.includes(id) ? current.filter((item) => item !== id) : [...current, id],
		);
		void this.runSearch(0);
	}

	clearFilters(): void {
		this.fulltext.set('');
		this.commandId.set('');
		this.triageStatus.set('');
		this.dlqState.set('');
		this.severity.set('');
		this.activeQuickFilters.set([]);
		void this.runSearch(0);
	}

	async runSearch(pageIndex = 0): Promise<void> {
		this.loading.set(true);
		this.error.set('');
		try {
			const res = await this.api.search({
				fulltext: this.fulltext(),
				commandId: this.commandId(),
				triageStatus: this.triageStatus(),
				state: this.dlqState(),
				severity: this.severity(),
				quickFilters: this.activeQuickFilters(),
				currentPageIndex: pageIndex,
				pageSize: 20,
			});
			this.entries.set(res.entries ?? []);
			this.totalSize.set(res.totalSize ?? 0);
			this.currentPageIndex.set(res.currentPageIndex ?? pageIndex);
			this.numberOfPages.set(res.numberOfPages ?? 1);
			this.selectedIds.set(new Set());
		} catch (err) {
			this.error.set(err instanceof Error ? err.message : String(err));
		} finally {
			this.loading.set(false);
		}
	}

	toggleRow(uid: string): void {
		const next = new Set(this.selectedIds());
		if (next.has(uid)) {
			next.delete(uid);
		} else {
			next.add(uid);
		}
		this.selectedIds.set(next);
	}

	toggleAllVisible(event: Event): void {
		const checked = (event.target as HTMLInputElement).checked;
		if (!checked) {
			this.selectedIds.set(new Set());
			return;
		}
		this.selectedIds.set(new Set(this.entries().map((row) => row.uid)));
	}

	openRerun(doc: BulkDlqDocument): void {
		this.rerunDoc.set(doc);
	}

	onRerunSubmitted(result: RerunResult): void {
		this.rerunDoc.set(null);
		this.notice.set(`Bulk action re-run submitted (${result.commandId}).`);
		this.updated.emit();
		void this.runSearch(this.currentPageIndex());
	}

	async batchRerun(): Promise<void> {
		const ids = Array.from(this.selectedIds());
		if (ids.length === 0) return;
		this.batchBusy.set(true);
		this.error.set('');
		this.notice.set('');
		try {
			const res = await this.api.batchRerun(ids);
			this.notice.set(
				`Batch Re-run: ${res.submitted} submitted, ${res.skipped} skipped, ${res.failed} failed.`,
			);
			this.updated.emit();
			await this.runSearch(this.currentPageIndex());
		} catch (err) {
			this.error.set(err instanceof Error ? err.message : String(err));
		} finally {
			this.batchBusy.set(false);
		}
	}

	async batchResolve(): Promise<void> {
		const ids = Array.from(this.selectedIds());
		if (ids.length === 0) return;
		this.batchBusy.set(true);
		this.error.set('');
		this.notice.set('');
		try {
			await this.api.triage(ids, { triageStatus: 'RESOLVED' });
			this.notice.set(`Marked ${ids.length} BulkActionDLQ document(s) as RESOLVED.`);
			this.updated.emit();
			await this.runSearch(this.currentPageIndex());
		} catch (err) {
			this.error.set(err instanceof Error ? err.message : String(err));
		} finally {
			this.batchBusy.set(false);
		}
	}

	inputVal(event: Event): string {
		return (event.target as HTMLInputElement).value;
	}

	selectVal(event: Event): string {
		return (event.target as HTMLSelectElement).value;
	}
}
