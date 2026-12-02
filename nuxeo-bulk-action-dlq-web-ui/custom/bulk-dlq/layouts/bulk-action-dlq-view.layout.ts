/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
import { ChangeDetectionStrategy, Component, Input, computed, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { WebUiMessagePipe, type DocumentLayoutContext } from '@maretha/webui-sdk';
import { asDlqProperties } from '../bulk-dlq.models';
import { BulkDlqLogViewerComponent } from '../components/bulk-dlq-log-viewer.component';
import { BulkDlqMetricsCardComponent } from '../components/bulk-dlq-metrics-card.component';
import { BulkDlqNextStepsComponent } from '../components/bulk-dlq-next-steps.component';
import { BulkDlqRetryHistoryComponent } from '../components/bulk-dlq-retry-history.component';

@Component({
	selector: 'custom-bulk-dlq-view-layout',
	imports: [
		RouterLink,
		WebUiMessagePipe,
		BulkDlqNextStepsComponent,
		BulkDlqMetricsCardComponent,
		BulkDlqLogViewerComponent,
		BulkDlqRetryHistoryComponent,
	],
	changeDetection: ChangeDetectionStrategy.OnPush,
	styles: `
		.dlq-parent-banner {
			display: flex;
			flex-wrap: wrap;
			align-items: center;
			justify-content: space-between;
			gap: 10px;
			padding: 12px 16px;
			border-radius: 6px;
			background: #ede7f6;
			border-left: 4px solid #5e35b1;
			color: #311b92;
			font-size: 13px;
			margin-bottom: 16px;
		}
	`,
	template: `
		@if (parentDlqId()) {
			<div class="dlq-parent-banner" role="status">
				<div>
					<strong>
						{{ 'bulkdlq.lineage.attemptPrefix' | webuiMessage: 'Retry Attempt' }}
						#{{ properties()['dlq:attemptNumber'] ?? 2 }}
					</strong>
					—
					{{
						'bulkdlq.lineage.childNotice'
							| webuiMessage: 'This DLQ document was created because a retry of a previous failed job also failed.'
					}}
				</div>
				<a
					class="fw-semibold text-decoration-none"
					[routerLink]="['/browse/documents', parentDlqId()]"
				>
					← {{ 'bulkdlq.lineage.openParent' | webuiMessage: 'Open Parent BulkActionDLQ' }}
				</a>
			</div>
		}

		<custom-bulk-dlq-next-steps [properties]="properties()" />
		<custom-bulk-dlq-metrics-card [properties]="properties()" />
		<custom-bulk-dlq-log-viewer [documentId]="documentId()" [properties]="properties()" />
		<custom-bulk-dlq-retry-history [documentId]="documentId()" [properties]="properties()" />
	`,
})
export class BulkActionDlqViewLayoutComponent {
	private _layoutContext: DocumentLayoutContext | undefined;

	/** Dialog and document hosts assign inputs directly, so this stays a decorator input. */
	@Input()
	set layoutContext(value: DocumentLayoutContext | undefined) {
		this._layoutContext = value;
		this.contextSignal.set(value);
	}
	get layoutContext(): DocumentLayoutContext | undefined {
		return this._layoutContext;
	}

	private readonly contextSignal = signal<DocumentLayoutContext | undefined>(undefined);

	readonly documentId = computed(() => String(this.contextSignal()?.document?.['uid'] ?? ''));
	readonly properties = computed(() => asDlqProperties(this.contextSignal()?.document));
	readonly parentDlqId = computed(() => this.properties()['dlq:parentDlqId'] ?? '');
}
