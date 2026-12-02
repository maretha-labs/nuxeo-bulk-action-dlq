/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
import { ChangeDetectionStrategy, Component, computed, input, signal } from '@angular/core';
import { WebUiMessagePipe, type DocumentActionContext } from '@maretha/webui-sdk';
import { asDlqDocument, type RerunResult } from '../bulk-dlq.models';
import { BulkDlqRerunDialogComponent } from './bulk-dlq-rerun-dialog.component';

@Component({
	selector: 'custom-bulk-dlq-rerun-action',
	imports: [WebUiMessagePipe, BulkDlqRerunDialogComponent],
	changeDetection: ChangeDetectionStrategy.OnPush,
	template: `
		<button
			type="button"
			class="btn btn-sm btn-primary"
			[disabled]="!dlqDoc()"
			(click)="dialogOpen.set(true)"
		>
			{{ 'bulkdlq.action.rerun' | webuiMessage: 'Re-run Bulk Action' }}
		</button>

		<custom-bulk-dlq-rerun-dialog
			[open]="dialogOpen()"
			[document]="dlqDoc()"
			[user]="context().user"
			(dismissed)="dialogOpen.set(false)"
			(submitted)="onSubmitted($event)"
		/>
	`,
})
export class BulkDlqRerunActionComponent {
	readonly context = input.required<DocumentActionContext>();
	readonly dialogOpen = signal(false);

	readonly dlqDoc = computed(() => asDlqDocument(this.context().document));

	onSubmitted(result: RerunResult): void {
		this.dialogOpen.set(false);
		this.context().reportMessage?.(
			'bulkdlq.rerun.submitted',
			`Bulk action re-run submitted (${result.commandId})`,
		);
		this.context().refreshDocument?.();
	}
}
