/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { WebUiMessagePipe } from '@maretha/webui-sdk';
import { formatMillis, timelineSegmentPercent } from '../bulk-dlq.formatters';
import type { BulkDlqProperties } from '../bulk-dlq.models';

@Component({
	selector: 'custom-bulk-dlq-metrics-card',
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
		.dlq-kpi-grid {
			display: grid;
			grid-template-columns: repeat(auto-fit, minmax(135px, 1fr));
			gap: 10px;
			margin-bottom: 14px;
		}
		.dlq-kpi-box {
			border: 1px solid var(--bs-border-color, #dee2e6);
			border-radius: 5px;
			padding: 10px 12px;
			background: var(--bs-tertiary-bg, #f8f9fa);
		}
		.dlq-kpi-label {
			font-size: 11px;
			text-transform: uppercase;
			letter-spacing: 0.03em;
			color: var(--bs-secondary-color, #6c757d);
		}
		.dlq-kpi-val {
			font-size: 19px;
			font-weight: 700;
			margin-top: 2px;
		}
		.dlq-kpi-val.err {
			color: #c62828;
		}
		.dlq-kpi-val.ok {
			color: #2e7d32;
		}
		.dlq-timeline {
			display: flex;
			height: 12px;
			border-radius: 6px;
			overflow: hidden;
			background: #eceff1;
			margin: 8px 0 6px;
		}
		.seg-queue {
			background: #90a4ae;
		}
		.seg-scroll {
			background: #42a5f5;
		}
		.seg-proc {
			background: #66bb6a;
		}
		.dlq-legend {
			display: flex;
			flex-wrap: wrap;
			gap: 16px;
			font-size: 12px;
			color: var(--bs-secondary-color, #555);
		}
		.dot {
			display: inline-block;
			width: 9px;
			height: 9px;
			border-radius: 50%;
			margin-right: 4px;
		}
	`,
	template: `
		<section class="dlq-card">
			<h3 class="h6 mb-3">
				{{ 'bulkdlq.section.metrics' | webuiMessage: 'Execution Metrics & Timeline' }}
			</h3>
			<div class="dlq-kpi-grid">
				<div class="dlq-kpi-box">
					<div class="dlq-kpi-label">
						{{ 'bulkdlq.field.total' | webuiMessage: 'Total' }}
					</div>
					<div class="dlq-kpi-val">{{ properties()['dlq:total'] ?? 0 }}</div>
				</div>
				<div class="dlq-kpi-box">
					<div class="dlq-kpi-label">
						{{ 'bulkdlq.field.processed' | webuiMessage: 'Processed' }}
					</div>
					<div class="dlq-kpi-val">{{ properties()['dlq:processed'] ?? 0 }}</div>
				</div>
				<div class="dlq-kpi-box">
					<div class="dlq-kpi-label">
						{{ 'bulkdlq.field.succeededCount' | webuiMessage: 'Succeeded' }}
					</div>
					<div class="dlq-kpi-val ok">{{ properties()['dlq:succeededCount'] ?? 0 }}</div>
				</div>
				<div class="dlq-kpi-box">
					<div class="dlq-kpi-label">
						{{ 'bulkdlq.field.errorCount' | webuiMessage: 'Errors' }}
					</div>
					<div class="dlq-kpi-val err">
						{{ properties()['dlq:errorCount'] ?? 0 }}
						({{ properties()['dlq:errorRatePercent'] ?? 0 }}%)
					</div>
				</div>
				<div class="dlq-kpi-box">
					<div class="dlq-kpi-label">
						{{ 'bulkdlq.field.skipCount' | webuiMessage: 'Skipped' }}
					</div>
					<div class="dlq-kpi-val">{{ properties()['dlq:skipCount'] ?? 0 }}</div>
				</div>
				<div class="dlq-kpi-box">
					<div class="dlq-kpi-label">
						{{ 'bulkdlq.field.throughput' | webuiMessage: 'Throughput' }}
					</div>
					<div class="dlq-kpi-val">{{ properties()['dlq:throughputDocsPerSec'] ?? 0 }} /s</div>
				</div>
				<div class="dlq-kpi-box">
					<div class="dlq-kpi-label">
						{{ 'bulkdlq.field.totalDuration' | webuiMessage: 'Total Wall Time' }}
					</div>
					<div class="dlq-kpi-val">{{ fmtMs(properties()['dlq:totalDurationMillis']) }}</div>
				</div>
				<div class="dlq-kpi-box">
					<div class="dlq-kpi-label">
						{{ 'bulkdlq.field.workerCpuTime' | webuiMessage: 'Worker CPU Time' }}
					</div>
					<div class="dlq-kpi-val">{{ fmtMs(properties()['dlq:processingDurationMillis']) }}</div>
				</div>
			</div>

			<div>
				<strong class="small">
					{{ 'bulkdlq.section.timeline' | webuiMessage: 'Stage Timing Breakdown' }}
				</strong>
				<div class="dlq-timeline" aria-label="Execution stage timing bar">
					<div class="seg-queue" [style.width.%]="queuePct()"></div>
					<div class="seg-scroll" [style.width.%]="scrollPct()"></div>
					<div class="seg-proc" [style.width.%]="procPct()"></div>
				</div>
				<div class="dlq-legend">
					<span>
						<span class="dot seg-queue"></span>
						{{ 'bulkdlq.field.queueWait' | webuiMessage: 'Queue Wait' }}:
						{{ fmtMs(properties()['dlq:queueWaitMillis']) }}
					</span>
					<span>
						<span class="dot seg-scroll"></span>
						{{ 'bulkdlq.field.scrollDuration' | webuiMessage: 'Scroll' }}:
						{{ fmtMs(properties()['dlq:scrollDurationMillis']) }}
					</span>
					<span>
						<span class="dot seg-proc"></span>
						{{ 'bulkdlq.field.wallClockProcessing' | webuiMessage: 'Wall Processing' }}:
						{{ fmtMs(properties()['dlq:wallClockProcessingMillis']) }}
					</span>
				</div>
			</div>
		</section>
	`,
})
export class BulkDlqMetricsCardComponent {
	readonly properties = input.required<BulkDlqProperties>();

	readonly queuePct = computed(() => timelineSegmentPercent(this.properties(), 'queue'));
	readonly scrollPct = computed(() => timelineSegmentPercent(this.properties(), 'scroll'));
	readonly procPct = computed(() => timelineSegmentPercent(this.properties(), 'proc'));

	readonly fmtMs = formatMillis;
}
