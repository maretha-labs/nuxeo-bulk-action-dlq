/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { WebUiMessagePipe } from '@maretha/webui-sdk';
import { BulkDlqApiService } from '../bulk-dlq.api';
import type { DlqStats } from '../bulk-dlq.models';

@Component({
	selector: 'custom-bulk-dlq-kpi-strip',
	imports: [WebUiMessagePipe],
	changeDetection: ChangeDetectionStrategy.OnPush,
	styles: `
		.dlq-kpi-grid {
			display: grid;
			grid-template-columns: repeat(auto-fit, minmax(170px, 1fr));
			gap: 12px;
			margin-bottom: 16px;
		}
		.dlq-kpi-card {
			background: var(--bs-body-bg, #fff);
			border: 1px solid var(--bs-border-color, #dee2e6);
			border-radius: 6px;
			padding: 14px 16px;
		}
		.dlq-kpi-label {
			font-size: 11px;
			text-transform: uppercase;
			letter-spacing: 0.04em;
			color: var(--bs-secondary-color, #6c757d);
		}
		.dlq-kpi-val {
			font-size: 24px;
			font-weight: 700;
			margin-top: 4px;
		}
		.dlq-kpi-val.open {
			color: #e65100;
		}
		.dlq-kpi-val.critical {
			color: #c62828;
		}
		.dlq-kpi-val.resolved {
			color: #2e7d32;
		}
		.dlq-kpi-val.action {
			font-size: 16px;
			word-break: break-word;
		}
	`,
	template: `
		<div class="dlq-kpi-grid">
			<div class="dlq-kpi-card">
				<div class="dlq-kpi-label">{{ 'bulkdlq.kpi.open' | webuiMessage: 'Open Failures' }}</div>
				<div class="dlq-kpi-val open">{{ stats().openCount }}</div>
			</div>
			<div class="dlq-kpi-card">
				<div class="dlq-kpi-label">
					{{ 'bulkdlq.kpi.critical' | webuiMessage: 'Critical Open' }}
				</div>
				<div class="dlq-kpi-val critical">{{ stats().criticalCount }}</div>
			</div>
			<div class="dlq-kpi-card">
				<div class="dlq-kpi-label">
					{{ 'bulkdlq.kpi.retried' | webuiMessage: 'Retries In Progress' }}
				</div>
				<div class="dlq-kpi-val">{{ stats().retriedCount }}</div>
			</div>
			<div class="dlq-kpi-card">
				<div class="dlq-kpi-label">
					{{ 'bulkdlq.kpi.resolved24h' | webuiMessage: 'Resolved (24h)' }}
				</div>
				<div class="dlq-kpi-val resolved">{{ stats().resolvedLast24h }}</div>
			</div>
			<div class="dlq-kpi-card">
				<div class="dlq-kpi-label">
					{{ 'bulkdlq.kpi.topAction' | webuiMessage: 'Top Failing Action' }}
				</div>
				<div class="dlq-kpi-val action">{{ stats().topFailingAction || '—' }}</div>
			</div>
		</div>
	`,
})
export class BulkDlqKpiStripComponent implements OnInit {
	private readonly api = inject(BulkDlqApiService);

	readonly stats = signal<DlqStats>({
		openCount: 0,
		criticalCount: 0,
		retriedCount: 0,
		resolvedLast24h: 0,
		totalCount: 0,
		topFailingAction: '',
	});

	ngOnInit(): void {
		void this.refresh();
	}

	async refresh(): Promise<void> {
		try {
			const result = await this.api.getStats();
			if (result) {
				this.stats.set(result);
			}
		} catch {
			// Keep existing counters on transient error.
		}
	}
}
