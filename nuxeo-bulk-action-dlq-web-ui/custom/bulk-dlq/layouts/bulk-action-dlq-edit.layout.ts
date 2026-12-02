/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
import { ChangeDetectionStrategy, Component, Input, inject, viewChild } from '@angular/core';
import {
	DOCUMENT_LAYOUT_HOST,
	SchemaLayoutComponent,
	WebUiMessagePipe,
	type DocumentLayoutContext,
	type GuardedView,
} from '@maretha/webui-sdk';
import { BULK_ACTION_DLQ_EDIT_LAYOUT } from './bulk-action-dlq.fields';

@Component({
	selector: 'custom-bulk-dlq-edit-layout',
	imports: [SchemaLayoutComponent, WebUiMessagePipe],
	changeDetection: ChangeDetectionStrategy.OnPush,
	template: `
		<div class="modal-header">
			<h2 class="modal-title h5">
				{{ 'bulkdlq.edit.title' | webuiMessage: 'Edit Bulk Action DLQ Triage' }}
			</h2>
		</div>
		<div class="modal-body">
			<div class="alert alert-secondary py-2 px-3 small">
				{{
					'bulkdlq.edit.forensicReadonlyNote'
						| webuiMessage: 'Forensic capture fields (command, metrics, logs, retry lineage) are immutable. Only triage metadata can be modified here.'
				}}
			</div>
			<nx-schema-layout
				[layout]="layout"
				[documentId]="documentId()"
				[noEdit]="!!layoutContext?.noEdit"
				mode="edit"
				(saved)="host?.complete([$event])"
			/>
		</div>
		<div class="modal-footer">
			<button type="button" class="btn btn-secondary" (click)="host?.cancel()">
				{{ 'bulkdlq.action.cancel' | webuiMessage: 'Cancel' }}
			</button>
		</div>
	`,
})
export class BulkActionDlqEditLayoutComponent implements GuardedView {
	/** Dialog hosts assign inputs directly, so this stays a decorator input. */
	@Input() layoutContext: DocumentLayoutContext | undefined;

	readonly host = inject(DOCUMENT_LAYOUT_HOST, { optional: true });
	readonly layout = BULK_ACTION_DLQ_EDIT_LAYOUT;
	private readonly schema = viewChild(SchemaLayoutComponent);

	documentId(): string {
		return String(this.layoutContext?.document?.['uid'] ?? '');
	}

	canDeactivate(): boolean | Promise<boolean> {
		return this.schema()?.canDeactivate() ?? true;
	}

	hasPendingChanges(): boolean {
		return this.schema()?.hasPendingChanges() ?? false;
	}
}
