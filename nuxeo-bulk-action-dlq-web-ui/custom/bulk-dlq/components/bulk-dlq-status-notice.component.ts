/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { WebUiMessagePipe, type DocumentInfoBarContext } from '@maretha/webui-sdk';
import { asDlqProperties } from '../bulk-dlq.models';

@Component({
	selector: 'custom-bulk-dlq-status-notice',
	imports: [RouterLink, WebUiMessagePipe],
	changeDetection: ChangeDetectionStrategy.OnPush,
	styles: `
		.dlq-notice {
			display: flex;
			flex-wrap: wrap;
			align-items: center;
			justify-content: space-between;
			gap: 10px;
			padding: 10px 14px;
			border-radius: 5px;
			margin-bottom: 8px;
			font-size: 13px;
		}
		.dlq-notice-parent {
			background: #ede7f6;
			border-left: 4px solid #5e35b1;
			color: #311b92;
		}
		.dlq-notice-warn {
			background: #fff3e0;
			border-left: 4px solid #ef6c00;
			color: #bf360c;
		}
		.dlq-notice-info {
			background: #e3f2fd;
			border-left: 4px solid #1565c0;
			color: #0d47a1;
		}
	`,
	template: `
		@if (parentDlqId()) {
			<div class="dlq-notice dlq-notice-parent" role="status">
				<div>
					<strong>
						{{ 'bulkdlq.lineage.attemptPrefix' | webuiMessage: 'Retry Attempt' }}
						#{{ props()['dlq:attemptNumber'] ?? 2 }}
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

		@if (props()['dlq:replayable'] === false) {
			<div class="dlq-notice dlq-notice-warn" role="status">
				<div>
					<strong>{{ 'bulkdlq.rerun.notReplayable' | webuiMessage: 'Not Replayable' }}:</strong>
					{{ props()['dlq:nonReplayableReason'] || 'Manual intervention required.' }}
				</div>
			</div>
		}

		@if (props()['dlq:triageStatus'] === 'RETRIED' && props()['dlq:lastRetryCommandId']) {
			<div class="dlq-notice dlq-notice-info" role="status">
				<div>
					<strong>{{ 'bulkdlq.kpi.retried' | webuiMessage: 'Retries In Progress' }}:</strong>
					<code>{{ props()['dlq:lastRetryCommandId'] }}</code>
					({{ props()['dlq:lastRetryState'] || 'RUNNING' }})
				</div>
			</div>
		}
	`,
})
export class BulkDlqStatusNoticeComponent {
	readonly context = input.required<DocumentInfoBarContext>();

	readonly props = computed(() => asDlqProperties(this.context().document));
	readonly parentDlqId = computed(() => this.props()['dlq:parentDlqId'] ?? '');
}
