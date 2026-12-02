/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
import { ChangeDetectionStrategy, Component, Input, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import {
	DOCUMENT_LAYOUT_HOST,
	SchemaLayoutComponent,
	WebUiMessagePipe,
	type DocumentLayoutContext,
} from '@maretha/webui-sdk';
import { latestChildDlqId } from '../bulk-dlq.formatters';
import { asDlqProperties } from '../bulk-dlq.models';
import { BULK_ACTION_DLQ_METADATA_LAYOUT } from './bulk-action-dlq.fields';

@Component({
	selector: 'custom-bulk-dlq-metadata-layout',
	imports: [RouterLink, SchemaLayoutComponent, WebUiMessagePipe],
	changeDetection: ChangeDetectionStrategy.OnPush,
	template: `
		<nx-schema-layout [layout]="layout" [documentId]="documentId()" mode="metadata" />

		@if (parentDlqId() || latestChildId()) {
			<div class="border-top mt-3 pt-3 small">
				<div class="text-uppercase text-muted fw-semibold mb-2">
					{{ 'bulkdlq.section.lineage' | webuiMessage: 'Retry Lineage' }}
				</div>
				@if (parentDlqId()) {
					<div class="mb-1">
						<span class="me-2">{{ 'bulkdlq.lineage.parent' | webuiMessage: 'Parent DLQ Document' }}:</span>
						<a
							class="fw-semibold text-decoration-none"
							[routerLink]="['/browse/documents', parentDlqId()]"
						>
							← {{ 'bulkdlq.lineage.openParent' | webuiMessage: 'Open Parent BulkActionDLQ' }}
						</a>
					</div>
				}
				@if (latestChildId()) {
					<div>
						<span class="me-2">
							{{ 'bulkdlq.lineage.latestChild' | webuiMessage: 'Latest Child DLQ Document' }}:
						</span>
						<a
							class="fw-semibold text-decoration-none"
							[routerLink]="['/browse/documents', latestChildId()]"
						>
							{{ 'bulkdlq.lineage.openChild' | webuiMessage: 'Open Child DLQ' }} →
						</a>
					</div>
				}
			</div>
		}

		@if (host) {
			<div class="mt-3 text-end">
				<button type="button" class="btn btn-sm btn-secondary" (click)="host.cancel()">
					{{ 'bulkdlq.action.close' | webuiMessage: 'Close' }}
				</button>
			</div>
		}
	`,
})
export class BulkActionDlqMetadataLayoutComponent {
	private _layoutContext: DocumentLayoutContext | undefined;

	/** Dialog hosts assign inputs directly, so this stays a decorator input. */
	@Input()
	set layoutContext(value: DocumentLayoutContext | undefined) {
		this._layoutContext = value;
		this.contextSignal.set(value);
	}
	get layoutContext(): DocumentLayoutContext | undefined {
		return this._layoutContext;
	}

	readonly host = inject(DOCUMENT_LAYOUT_HOST, { optional: true });
	readonly layout = BULK_ACTION_DLQ_METADATA_LAYOUT;

	private readonly contextSignal = signal<DocumentLayoutContext | undefined>(undefined);
	readonly documentId = computed(() => String(this.contextSignal()?.document?.['uid'] ?? ''));
	readonly properties = computed(() => asDlqProperties(this.contextSignal()?.document));
	readonly parentDlqId = computed(() => this.properties()['dlq:parentDlqId'] ?? '');
	readonly latestChildId = computed(() => latestChildDlqId(this.properties()));
}
