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
	output,
	signal,
} from '@angular/core';
import { WebUiMessagePipe, type ApplicationUser } from '@maretha/webui-sdk';
import { BulkDlqApiService } from '../bulk-dlq.api';
import {
	asDlqProperties,
	type BulkDlqDocument,
	type RerunPreview,
	type RerunRequestPayload,
	type RerunResult,
} from '../bulk-dlq.models';

@Component({
	selector: 'custom-bulk-dlq-rerun-dialog',
	imports: [WebUiMessagePipe],
	changeDetection: ChangeDetectionStrategy.OnPush,
	styles: `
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
		.dlq-modal {
			background: var(--bs-body-bg, #fff);
			border-radius: 8px;
			width: 680px;
			max-width: 96vw;
			max-height: 90vh;
			display: flex;
			flex-direction: column;
			box-shadow: 0 20px 45px rgba(0, 0, 0, 0.25);
			overflow: hidden;
		}
		.dlq-modal-header {
			display: flex;
			justify-content: space-between;
			align-items: center;
			padding: 14px 18px;
			border-bottom: 1px solid var(--bs-border-color, #dee2e6);
		}
		.dlq-modal-body {
			padding: 16px 18px;
			overflow-y: auto;
			flex: 1 1 auto;
		}
		.dlq-modal-footer {
			display: flex;
			justify-content: flex-end;
			gap: 8px;
			padding: 12px 18px;
			border-top: 1px solid var(--bs-border-color, #dee2e6);
		}
		.dlq-mono {
			font-family: monospace;
			font-size: 12px;
		}
		.dlq-grid-2 {
			display: grid;
			grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
			gap: 10px;
		}
	`,
	template: `
		@if (open() && document()) {
			<div
				class="dlq-backdrop"
				role="dialog"
				aria-modal="true"
				aria-labelledby="dlq-rerun-dialog-title"
				(keydown.escape)="close()"
			>
				<div class="dlq-modal">
					<div class="dlq-modal-header">
						<h2 id="dlq-rerun-dialog-title" class="h5 mb-0">
							{{ 'bulkdlq.rerun.title' | webuiMessage: 'Re-trigger Bulk Action' }}:
							{{ props()['dlq:action'] ?? '' }}
						</h2>
						<button
							type="button"
							class="btn-close"
							[attr.aria-label]="'bulkdlq.action.close' | webuiMessage: 'Close'"
							(click)="close()"
						></button>
					</div>

					<div class="dlq-modal-body">
						@if (loadingPreview()) {
							<p class="small text-muted">Loading dry-run preview...</p>
						}

						@if (preview(); as prev) {
							@if (!prev.replayable) {
								<div class="alert alert-danger py-2 px-3 small" role="alert">
									<strong>
										{{ 'bulkdlq.rerun.notReplayable' | webuiMessage: 'Not Replayable' }}:
									</strong>
									{{ prev.nonReplayableReason }}
								</div>
							}
							@if (prev.destructive) {
								<div class="alert alert-danger py-2 px-3 small" role="alert">
									<strong>
										{{
											'bulkdlq.rerun.destructiveWarning'
												| webuiMessage: 'Destructive Bulk Action: verify the query and sample documents carefully before confirming.'
										}}
									</strong>
								</div>
							}
							@for (warn of prev.warnings; track $index) {
								<div class="alert alert-warning py-2 px-3 small" role="status">{{ warn }}</div>
							}

							<div class="border rounded p-3 bg-body-tertiary mb-3 small">
								<div>
									<strong>
										{{ 'bulkdlq.rerun.estimatedMatches' | webuiMessage: 'Estimated Matching Docs' }}:
									</strong>
									<span>
										{{ prev.estimatedDocumentCount >= 0 ? prev.estimatedDocumentCount : 'N/A' }}
									</span>
									<span class="mx-2">|</span>
									<strong>{{ 'bulkdlq.rerun.runAs' | webuiMessage: 'Effective Run-As User' }}:</strong>
									<span class="dlq-mono">{{ prev.effectiveUsername }}</span>
								</div>
								@if (prev.sampleDocuments.length > 0) {
									<div class="mt-2">
										<strong>
											{{ 'bulkdlq.rerun.sampleDocs' | webuiMessage: 'Sample Matched Documents' }}:
										</strong>
										<ul class="mb-0 mt-1 ps-3">
											@for (doc of prev.sampleDocuments; track doc.uid) {
												<li class="dlq-mono">{{ doc.title }} ({{ doc.type }} — {{ doc.path }})</li>
											}
										</ul>
									</div>
								}
							</div>
						}

						<div class="btn-group btn-group-sm mb-3" role="group" aria-label="Replay mode">
							<button
								type="button"
								class="btn"
								[class.btn-primary]="mode() === 'EXACT'"
								[class.btn-outline-secondary]="mode() !== 'EXACT'"
								(click)="setMode('EXACT')"
							>
								{{ 'bulkdlq.rerun.modeExact' | webuiMessage: 'Exact Replay' }}
							</button>
							<button
								type="button"
								class="btn"
								[class.btn-primary]="mode() === 'OVERRIDE'"
								[class.btn-outline-secondary]="mode() !== 'OVERRIDE'"
								(click)="setMode('OVERRIDE')"
							>
								{{ 'bulkdlq.rerun.modeOverride' | webuiMessage: 'Replay with Overrides' }}
							</button>
						</div>

						@if (mode() === 'EXACT') {
							<div class="mb-3">
								<div class="small fw-semibold mb-1">
									{{ 'bulkdlq.field.query' | webuiMessage: 'Query (NXQL / Scroller)' }}
								</div>
								<pre class="dlq-mono p-2 bg-body-tertiary border rounded mb-0">{{
									props()['dlq:query'] || '(empty)'
								}}</pre>
							</div>
						} @else {
							<div class="mb-2">
								<label for="dlq-override-query" class="form-label small fw-semibold">
									{{ 'bulkdlq.field.query' | webuiMessage: 'Query (NXQL / Scroller)' }}
								</label>
								<textarea
									id="dlq-override-query"
									class="form-control form-control-sm dlq-mono"
									rows="3"
									[value]="overrideQuery()"
									(input)="overrideQuery.set(inputVal($event))"
								></textarea>
							</div>
							<div class="mb-2">
								<label for="dlq-override-params" class="form-label small fw-semibold">
									{{ 'bulkdlq.field.paramsJson' | webuiMessage: 'Action Parameters (JSON)' }}
								</label>
								<textarea
									id="dlq-override-params"
									class="form-control form-control-sm dlq-mono"
									rows="3"
									[value]="overrideParamsJson()"
									(input)="overrideParamsJson.set(inputVal($event))"
								></textarea>
							</div>
							<div class="dlq-grid-2 mb-2">
								<div>
									<label for="dlq-override-batch" class="form-label small">
										{{ 'bulkdlq.field.batchSize' | webuiMessage: 'Batch Size' }}
									</label>
									<input
										id="dlq-override-batch"
										type="number"
										class="form-control form-control-sm"
										[value]="overrideBatchSize()"
										(input)="overrideBatchSize.set(inputVal($event))"
									/>
								</div>
								<div>
									<label for="dlq-override-bucket" class="form-label small">
										{{ 'bulkdlq.field.bucketSize' | webuiMessage: 'Bucket Size' }}
									</label>
									<input
										id="dlq-override-bucket"
										type="number"
										class="form-control form-control-sm"
										[value]="overrideBucketSize()"
										(input)="overrideBucketSize.set(inputVal($event))"
									/>
								</div>
								<div>
									<label for="dlq-override-timeout" class="form-label small">
										{{ 'bulkdlq.field.batchTimeout' | webuiMessage: 'Batch TX Timeout (s)' }}
									</label>
									<input
										id="dlq-override-timeout"
										type="number"
										class="form-control form-control-sm"
										[value]="overrideTimeout()"
										(input)="overrideTimeout.set(inputVal($event))"
									/>
								</div>
								<div>
									<label for="dlq-override-limit" class="form-label small">
										{{ 'bulkdlq.field.queryLimit' | webuiMessage: 'Query Limit' }}
									</label>
									<input
										id="dlq-override-limit"
										type="number"
										class="form-control form-control-sm"
										[value]="overrideQueryLimit()"
										(input)="overrideQueryLimit.set(inputVal($event))"
									/>
								</div>
							</div>
							<div class="mb-3">
								<button
									type="button"
									class="btn btn-sm btn-outline-secondary"
									[disabled]="loadingPreview()"
									(click)="runPreview()"
								>
									{{ 'bulkdlq.rerun.refreshPreview' | webuiMessage: 'Refresh Dry-Run Preview' }}
								</button>
							</div>
						}

						@if (user()?.isAdministrator) {
							<div class="form-check mb-2">
								<input
									id="dlq-run-as-original"
									type="checkbox"
									class="form-check-input"
									[checked]="runAsOriginalUser()"
									(change)="onRunAsOriginalChange($event)"
								/>
								<label for="dlq-run-as-original" class="form-check-label small">
									{{
										'bulkdlq.rerun.runAsOriginal'
											| webuiMessage: 'Run as original user (admin only)'
									}}
									({{ props()['dlq:username'] ?? '' }})
								</label>
							</div>
						}

						<div class="mb-2">
							<label for="dlq-rerun-comment" class="form-label small fw-semibold">
								{{ 'bulkdlq.rerun.comment' | webuiMessage: 'Operator Comment' }}
							</label>
							<input
								id="dlq-rerun-comment"
								type="text"
								class="form-control form-control-sm"
								[value]="comment()"
								[placeholder]="
									'bulkdlq.rerun.commentPlaceholder'
										| webuiMessage: 'Optional reason for re-running this bulk action...'
								"
								(input)="comment.set(inputVal($event))"
							/>
						</div>

						@if (preview()?.destructive) {
							<div class="form-check mt-2">
								<input
									id="dlq-confirm-destructive"
									type="checkbox"
									class="form-check-input"
									[checked]="confirmedDestructive()"
									(change)="confirmedDestructive.set(checkboxVal($event))"
								/>
								<label for="dlq-confirm-destructive" class="form-check-label small text-danger">
									{{
										'bulkdlq.rerun.confirmDestructive'
											| webuiMessage: 'I confirm I want to re-run this destructive bulk action on the matched documents.'
									}}
								</label>
							</div>
						}

						@if (submitError()) {
							<div class="alert alert-danger py-2 px-3 small mt-2 mb-0" role="alert">
								{{ submitError() }}
							</div>
						}
					</div>

					<div class="dlq-modal-footer">
						<button type="button" class="btn btn-sm btn-secondary" (click)="close()">
							{{ 'bulkdlq.action.cancel' | webuiMessage: 'Cancel' }}
						</button>
						<button
							type="button"
							class="btn btn-sm btn-primary"
							[disabled]="submitDisabled()"
							(click)="submit()"
						>
							{{ 'bulkdlq.rerun.submit' | webuiMessage: 'Submit Re-run' }}
						</button>
					</div>
				</div>
			</div>
		}
	`,
})
export class BulkDlqRerunDialogComponent {
	private readonly api = inject(BulkDlqApiService);

	readonly open = input<boolean>(false);
	readonly document = input<BulkDlqDocument | null>(null);
	readonly user = input<ApplicationUser | null | undefined>(null);

	readonly dismissed = output<void>();
	readonly submitted = output<RerunResult>();

	readonly mode = signal<'EXACT' | 'OVERRIDE'>('EXACT');
	readonly preview = signal<RerunPreview | null>(null);
	readonly loadingPreview = signal(false);
	readonly submitting = signal(false);
	readonly submitError = signal('');

	readonly overrideQuery = signal('');
	readonly overrideParamsJson = signal('');
	readonly overrideBatchSize = signal('');
	readonly overrideBucketSize = signal('');
	readonly overrideTimeout = signal('');
	readonly overrideQueryLimit = signal('');
	readonly runAsOriginalUser = signal(false);
	readonly confirmedDestructive = signal(false);
	readonly comment = signal('');

	readonly props = computed(() => asDlqProperties(this.document()));

	readonly submitDisabled = computed(() => {
		const prev = this.preview();
		if (this.submitting() || this.loadingPreview() || !prev || !prev.replayable || prev.exclusiveRunning) {
			return true;
		}
		return Boolean(prev.destructive && !this.confirmedDestructive());
	});

	constructor() {
		effect(() => {
			const isOpen = this.open();
			const doc = this.document();
			if (isOpen && doc) {
				const p = asDlqProperties(doc);
				this.mode.set('EXACT');
				this.overrideQuery.set(p['dlq:query'] ?? '');
				this.overrideParamsJson.set(p['dlq:paramsJson'] ?? '');
				this.overrideBatchSize.set(p['dlq:batchSize'] ? String(p['dlq:batchSize']) : '');
				this.overrideBucketSize.set(p['dlq:bucketSize'] ? String(p['dlq:bucketSize']) : '');
				this.overrideTimeout.set(
					p['dlq:batchTransactionTimeout'] ? String(p['dlq:batchTransactionTimeout']) : '',
				);
				this.overrideQueryLimit.set(
					p['dlq:queryLimit'] !== null && p['dlq:queryLimit'] !== undefined
						? String(p['dlq:queryLimit'])
						: '',
				);
				this.runAsOriginalUser.set(false);
				this.confirmedDestructive.set(false);
				this.comment.set('');
				this.submitError.set('');
				void this.runPreview();
			}
		});
	}

	setMode(nextMode: 'EXACT' | 'OVERRIDE'): void {
		this.mode.set(nextMode);
	}

	onRunAsOriginalChange(event: Event): void {
		this.runAsOriginalUser.set(this.checkboxVal(event));
		void this.runPreview();
	}

	async runPreview(): Promise<void> {
		const doc = this.document();
		if (!doc) return;
		this.loadingPreview.set(true);
		try {
			const query = this.mode() === 'OVERRIDE' ? this.overrideQuery() : undefined;
			const result = await this.api.previewRerun(doc.uid, query, this.runAsOriginalUser());
			this.preview.set(result);
		} catch (error) {
			const message = error instanceof Error ? error.message : String(error);
			this.preview.set({
				dlqDocId: doc.uid,
				action: this.props()['dlq:action'] ?? '',
				effectiveQuery: this.overrideQuery(),
				effectiveUsername: '',
				replayable: false,
				nonReplayableReason: message,
				destructive: false,
				partialSuccessPreviously: false,
				exclusiveRunning: false,
				estimatedDocumentCount: -1,
				sampleDocuments: [],
				warnings: [],
			});
		} finally {
			this.loadingPreview.set(false);
		}
	}

	async submit(): Promise<void> {
		const doc = this.document();
		if (!doc || this.submitDisabled()) return;
		this.submitting.set(true);
		this.submitError.set('');
		try {
			const isOverride = this.mode() === 'OVERRIDE';
			const payload: RerunRequestPayload = {
				mode: this.mode(),
				runAsOriginalUser: this.runAsOriginalUser(),
				comment: this.comment() || undefined,
				...(isOverride
					? {
							query: this.overrideQuery() || undefined,
							paramsJson: this.overrideParamsJson() || undefined,
							batchSize: this.parseNumber(this.overrideBatchSize()),
							bucketSize: this.parseNumber(this.overrideBucketSize()),
							batchTransactionTimeoutSeconds: this.parseNumber(this.overrideTimeout()),
							queryLimit: this.parseNumber(this.overrideQueryLimit()),
						}
					: {}),
			};
			const res = await this.api.rerun(doc.uid, payload);
			this.submitted.emit(res);
		} catch (error) {
			this.submitError.set(error instanceof Error ? error.message : String(error));
		} finally {
			this.submitting.set(false);
		}
	}

	close(): void {
		this.dismissed.emit();
	}

	inputVal(event: Event): string {
		return (event.target as HTMLInputElement | HTMLTextAreaElement).value;
	}

	checkboxVal(event: Event): boolean {
		return (event.target as HTMLInputElement).checked;
	}

	private parseNumber(raw: string): number | undefined {
		const trimmed = raw.trim();
		if (!trimmed) return undefined;
		const parsed = Number(trimmed);
		return Number.isFinite(parsed) ? parsed : undefined;
	}
}
