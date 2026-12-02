/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
import {
	ChangeDetectionStrategy,
	Component,
	input,
	signal,
	viewChild,
} from '@angular/core';
import {
	WebUiMessagePipe,
	type AdministrationContext,
	type GuardedView,
} from '@maretha/webui-sdk';
import { BulkDlqAdminSearchComponent } from './bulk-dlq-admin-search.component';
import { BulkDlqConfigPanelComponent } from './bulk-dlq-config-panel.component';
import { BulkDlqKpiStripComponent } from './bulk-dlq-kpi-strip.component';

type AdminTab = 'config' | 'jobs';

@Component({
	selector: 'custom-bulk-dlq-admin',
	imports: [
		WebUiMessagePipe,
		BulkDlqKpiStripComponent,
		BulkDlqAdminSearchComponent,
		BulkDlqConfigPanelComponent,
	],
	changeDetection: ChangeDetectionStrategy.OnPush,
	template: `
		<section class="p-3">
			<header class="mb-3">
				<h2 class="h4 mb-1">
					{{ 'bulkdlq.admin.heading' | webuiMessage: 'Bulk Action DLQ' }}
				</h2>
				<p class="text-muted small mb-0">
					{{
						'bulkdlq.admin.subtitle'
							| webuiMessage: 'Inspect failed Nuxeo Bulk Action Framework jobs, review diagnostics & next steps, re-trigger safely, and configure DLQ policy.'
					}}
				</p>
			</header>

			<div class="nav nav-tabs mb-3" role="tablist" aria-label="Bulk Action DLQ Administration">
				<button
					type="button"
					role="tab"
					id="dlq-admin-tab-jobs"
					aria-controls="dlq-admin-panel-jobs"
					[attr.aria-selected]="activeTab() === 'jobs'"
					class="nav-link"
					[class.active]="activeTab() === 'jobs'"
					(click)="selectTab('jobs')"
				>
					{{ 'bulkdlq.tab.failedJobs' | webuiMessage: 'Failed Jobs' }}
				</button>
				<button
					type="button"
					role="tab"
					id="dlq-admin-tab-config"
					aria-controls="dlq-admin-panel-config"
					[attr.aria-selected]="activeTab() === 'config'"
					class="nav-link"
					[class.active]="activeTab() === 'config'"
					(click)="selectTab('config')"
				>
					{{ 'bulkdlq.tab.configuration' | webuiMessage: 'Configuration' }}
				</button>
			</div>

			@if (activeTab() === 'jobs') {
				<div role="tabpanel" id="dlq-admin-panel-jobs" aria-labelledby="dlq-admin-tab-jobs">
					<custom-bulk-dlq-kpi-strip />
					<custom-bulk-dlq-admin-search
						[user]="context().user"
						(updated)="onJobsUpdated()"
					/>
				</div>
			} @else {
				<div role="tabpanel" id="dlq-admin-panel-config" aria-labelledby="dlq-admin-tab-config">
					<custom-bulk-dlq-config-panel [user]="context().user" />
				</div>
			}
		</section>
	`,
})
export class BulkDlqAdminComponent implements GuardedView {
	readonly context = input.required<AdministrationContext>();
	readonly activeTab = signal<AdminTab>('jobs');

	private readonly kpiStrip = viewChild(BulkDlqKpiStripComponent);
	private readonly configPanel = viewChild(BulkDlqConfigPanelComponent);

	selectTab(tab: AdminTab): void {
		this.activeTab.set(tab);
	}

	onJobsUpdated(): void {
		void this.kpiStrip()?.refresh();
	}

	hasPendingChanges(): boolean {
		return this.configPanel()?.hasPendingChanges() ?? false;
	}

	canDeactivate(): boolean {
		return this.configPanel()?.canDeactivate() ?? true;
	}
}
