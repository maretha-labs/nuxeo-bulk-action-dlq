/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { WebUiMessagePipe } from '@maretha/webui-sdk';
import {
	firstAttachmentUrl,
	severityBadgeClass,
	triageBadgeClass,
} from '../bulk-dlq.formatters';
import type { BulkDlqProperties } from '../bulk-dlq.models';

@Component({
	selector: 'custom-bulk-dlq-next-steps',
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
		.dlq-head {
			display: flex;
			flex-wrap: wrap;
			justify-content: space-between;
			align-items: center;
			gap: 10px;
			margin-bottom: 12px;
		}
		.dlq-pill {
			display: inline-block;
			padding: 3px 9px;
			border-radius: 12px;
			font-size: 11px;
			font-weight: 700;
			margin-right: 6px;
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
		.dlq-state-pill {
			background: #eceff1;
			color: #263238;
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
		.dlq-err-box {
			background: #ffebee;
			border-left: 3px solid #c62828;
			padding: 8px 12px;
			border-radius: 3px;
			font-family: monospace;
			font-size: 12px;
			color: #b71c1c;
			margin: 10px 0;
			word-break: break-word;
		}
		.dlq-steps-box {
			white-space: pre-line;
			background: var(--bs-tertiary-bg, #f8f9fa);
			border: 1px solid var(--bs-border-color, #dee2e6);
			border-radius: 4px;
			padding: 12px 14px;
			font-size: 13px;
			line-height: 1.6;
			margin-top: 6px;
		}
	`,
	template: `
		<section class="dlq-card">
			<div class="dlq-head">
				<div>
					<h3 class="h6 mb-2">
						{{
							'bulkdlq.section.diagnosis'
								| webuiMessage: 'Failure Diagnosis & Recommended Next Steps'
						}}
					</h3>
					<div>
						<span [class]="triageClass()">{{ properties()['dlq:triageStatus'] ?? 'NEW' }}</span>
						<span [class]="severityClass()">{{ properties()['dlq:severity'] ?? 'MEDIUM' }}</span>
						<span class="dlq-pill dlq-state-pill">{{ properties()['dlq:state'] ?? '—' }}</span>
						<span class="dlq-pill dlq-state-pill">
							{{ properties()['dlq:failureCategory'] ?? 'UNKNOWN' }}
						</span>
						@if ((properties()['dlq:occurrenceCount'] ?? 1) > 1) {
							<span class="dlq-pill dlq-state-pill">
								×{{ properties()['dlq:occurrenceCount'] }}
								{{ 'bulkdlq.field.occurrences' | webuiMessage: 'occurrences' }}
							</span>
						}
					</div>
				</div>
				<div class="d-flex flex-wrap gap-2">
					@if (blobUrl()) {
						<a
							class="btn btn-sm btn-outline-primary"
							[href]="blobUrl()"
							target="_blank"
							rel="noopener noreferrer"
						>
							{{ 'bulkdlq.action.downloadBlob' | webuiMessage: 'Download Diagnostic Log' }}
						</a>
					}
					@if (jsonAttachmentUrl()) {
						<a
							class="btn btn-sm btn-outline-secondary"
							[href]="jsonAttachmentUrl()"
							target="_blank"
							rel="noopener noreferrer"
						>
							{{ 'bulkdlq.action.downloadJson' | webuiMessage: 'Download JSON Report' }}
						</a>
					}
				</div>
			</div>

			<div class="dlq-meta-grid">
				<div>
					<span class="dlq-meta-label">
						{{ 'bulkdlq.field.action' | webuiMessage: 'Bulk Action' }}
					</span>
					<strong>{{ properties()['dlq:action'] ?? '—' }}</strong>
				</div>
				<div>
					<span class="dlq-meta-label">
						{{ 'bulkdlq.field.commandId' | webuiMessage: 'Command ID' }}
					</span>
					<span class="dlq-mono">{{ properties()['dlq:commandId'] ?? '—' }}</span>
				</div>
				<div>
					<span class="dlq-meta-label">
						{{ 'bulkdlq.field.username' | webuiMessage: 'Initiated By' }}
					</span>
					<span>{{ properties()['dlq:username'] ?? '—' }}</span>
				</div>
				<div>
					<span class="dlq-meta-label">
						{{ 'bulkdlq.field.assignedTo' | webuiMessage: 'Assigned To' }}
					</span>
					<span>{{ properties()['dlq:assignedTo'] || '—' }}</span>
				</div>
			</div>

			@if (properties()['dlq:errorMessage']) {
				<div class="dlq-err-box">
					@if (properties()['dlq:errorCode']) {
						<span>[HTTP {{ properties()['dlq:errorCode'] }}] </span>
					}
					{{ properties()['dlq:errorMessage'] }}
				</div>
			}

			<div class="mt-2">
				<strong class="small">
					{{ 'bulkdlq.field.recommendedNextSteps' | webuiMessage: 'Recommended Next Steps' }}
				</strong>
				<div class="dlq-steps-box">{{ properties()['dlq:recommendedNextSteps'] || '—' }}</div>
			</div>

			@if (properties()['dlq:resolutionNotes']) {
				<div class="mt-2">
					<strong class="small">
						{{ 'bulkdlq.field.resolutionNotes' | webuiMessage: 'Resolution Notes' }}
					</strong>
					<div class="dlq-steps-box">{{ properties()['dlq:resolutionNotes'] }}</div>
				</div>
			}
		</section>
	`,
})
export class BulkDlqNextStepsComponent {
	readonly properties = input.required<BulkDlqProperties>();

	readonly severityClass = computed(() => severityBadgeClass(this.properties()['dlq:severity']));
	readonly triageClass = computed(() => triageBadgeClass(this.properties()['dlq:triageStatus']));
	readonly blobUrl = computed(() => this.properties()['file:content']?.data ?? '');
	readonly jsonAttachmentUrl = computed(() => firstAttachmentUrl(this.properties()));
}
