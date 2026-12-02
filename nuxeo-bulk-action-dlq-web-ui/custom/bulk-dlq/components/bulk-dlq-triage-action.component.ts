/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
import { ChangeDetectionStrategy, Component, computed, inject, input, signal } from '@angular/core';
import { WebUiMessagePipe, type DocumentActionContext } from '@maretha/webui-sdk';
import { BulkDlqApiService } from '../bulk-dlq.api';
import {
	asDlqDocument,
	asDlqProperties,
	DLQ_SEVERITIES,
	DLQ_TRIAGE_STATUSES,
} from '../bulk-dlq.models';

@Component({
	selector: 'custom-bulk-dlq-triage-action',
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
			width: 520px;
			max-width: 95vw;
			box-shadow: 0 20px 45px rgba(0, 0, 0, 0.25);
			overflow: hidden;
		}
		.dlq-modal-header,
		.dlq-modal-footer {
			display: flex;
			justify-content: space-between;
			align-items: center;
			padding: 12px 18px;
			border-bottom: 1px solid var(--bs-border-color, #dee2e6);
		}
		.dlq-modal-footer {
			justify-content: flex-end;
			gap: 8px;
			border-bottom: 0;
			border-top: 1px solid var(--bs-border-color, #dee2e6);
		}
		.dlq-modal-body {
			padding: 16px 18px;
		}
	`,
	template: `
		<button
			type="button"
			class="btn btn-sm btn-outline-secondary"
			[disabled]="!dlqDoc()"
			(click)="openDialog()"
		>
			{{ 'bulkdlq.action.triage' | webuiMessage: 'Triage / Assign' }}
		</button>

		@if (dialogOpen()) {
			<div
				class="dlq-backdrop"
				role="dialog"
				aria-modal="true"
				aria-labelledby="dlq-triage-dialog-title"
				(keydown.escape)="dialogOpen.set(false)"
			>
				<div class="dlq-modal">
					<div class="dlq-modal-header">
						<h2 id="dlq-triage-dialog-title" class="h5 mb-0">
							{{ 'bulkdlq.triage.title' | webuiMessage: 'Triage Bulk Action Failure' }}
						</h2>
						<button
							type="button"
							class="btn-close"
							[attr.aria-label]="'bulkdlq.action.close' | webuiMessage: 'Close'"
							(click)="dialogOpen.set(false)"
						></button>
					</div>

					<div class="dlq-modal-body">
						<div class="mb-2">
							<label for="dlq-triage-status" class="form-label small fw-semibold">
								{{ 'bulkdlq.field.triageStatus' | webuiMessage: 'Triage Status' }}
							</label>
							<select
								id="dlq-triage-status"
								class="form-select form-select-sm"
								[value]="triageStatus()"
								(change)="triageStatus.set(selectVal($event))"
							>
								@for (status of statuses; track status) {
									<option [value]="status">{{ status }}</option>
								}
							</select>
						</div>

						<div class="mb-2">
							<label for="dlq-triage-severity" class="form-label small fw-semibold">
								{{ 'bulkdlq.field.severity' | webuiMessage: 'Severity' }}
							</label>
							<select
								id="dlq-triage-severity"
								class="form-select form-select-sm"
								[value]="severity()"
								(change)="severity.set(selectVal($event))"
							>
								@for (sev of severities; track sev) {
									<option [value]="sev">{{ sev }}</option>
								}
							</select>
						</div>

						<div class="mb-2">
							<label for="dlq-triage-assignee" class="form-label small fw-semibold">
								{{ 'bulkdlq.field.assignedTo' | webuiMessage: 'Assigned To' }}
							</label>
							<input
								id="dlq-triage-assignee"
								type="text"
								class="form-control form-control-sm"
								[value]="assignedTo()"
								(input)="assignedTo.set(inputVal($event))"
							/>
						</div>

						<div class="mb-2">
							<label for="dlq-triage-notes" class="form-label small fw-semibold">
								{{ 'bulkdlq.field.resolutionNotes' | webuiMessage: 'Resolution Notes' }}
							</label>
							<textarea
								id="dlq-triage-notes"
								rows="4"
								class="form-control form-control-sm"
								[value]="resolutionNotes()"
								(input)="resolutionNotes.set(inputVal($event))"
							></textarea>
						</div>

						@if (error()) {
							<div class="alert alert-danger py-2 px-3 small mb-0" role="alert">{{ error() }}</div>
						}
					</div>

					<div class="dlq-modal-footer">
						<button
							type="button"
							class="btn btn-sm btn-secondary"
							(click)="dialogOpen.set(false)"
						>
							{{ 'bulkdlq.action.cancel' | webuiMessage: 'Cancel' }}
						</button>
						<button
							type="button"
							class="btn btn-sm btn-primary"
							[disabled]="saving()"
							(click)="save()"
						>
							{{ 'bulkdlq.action.save' | webuiMessage: 'Save' }}
						</button>
					</div>
				</div>
			</div>
		}
	`,
})
export class BulkDlqTriageActionComponent {
	private readonly api = inject(BulkDlqApiService);

	readonly context = input.required<DocumentActionContext>();
	readonly dlqDoc = computed(() => asDlqDocument(this.context().document));

	readonly statuses = DLQ_TRIAGE_STATUSES;
	readonly severities = DLQ_SEVERITIES;

	readonly dialogOpen = signal(false);
	readonly saving = signal(false);
	readonly error = signal('');
	readonly triageStatus = signal('NEW');
	readonly severity = signal('MEDIUM');
	readonly assignedTo = signal('');
	readonly resolutionNotes = signal('');

	openDialog(): void {
		const props = asDlqProperties(this.context().document);
		this.triageStatus.set(props['dlq:triageStatus'] ?? 'NEW');
		this.severity.set(props['dlq:severity'] ?? 'MEDIUM');
		this.assignedTo.set(props['dlq:assignedTo'] ?? '');
		this.resolutionNotes.set(props['dlq:resolutionNotes'] ?? '');
		this.error.set('');
		this.dialogOpen.set(true);
	}

	async save(): Promise<void> {
		const doc = this.dlqDoc();
		if (!doc) return;
		this.saving.set(true);
		this.error.set('');
		try {
			await this.api.triage(doc.uid, {
				triageStatus: this.triageStatus(),
				severity: this.severity(),
				assignedTo: this.assignedTo(),
				resolutionNotes: this.resolutionNotes(),
			});
			this.dialogOpen.set(false);
			this.context().reportMessage?.('bulkdlq.triage.saved', 'Triage details saved');
			this.context().refreshDocument?.();
		} catch (err) {
			this.error.set(err instanceof Error ? err.message : String(err));
		} finally {
			this.saving.set(false);
		}
	}

	selectVal(event: Event): string {
		return (event.target as HTMLSelectElement).value;
	}

	inputVal(event: Event): string {
		return (event.target as HTMLInputElement | HTMLTextAreaElement).value;
	}
}
