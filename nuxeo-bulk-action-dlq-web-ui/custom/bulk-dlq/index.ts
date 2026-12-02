/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
import { type EnvironmentProviders, makeEnvironmentProviders } from '@angular/core';
import {
	ADMINISTRATION_MENU_SLOT,
	ADMINISTRATION_PAGES_SLOT,
	DOCUMENT_ACTIONS_SLOT,
	DOCUMENT_INFO_BAR_SLOT,
	defineContribution,
	definePairedView,
	provideDocumentLayoutExtensions,
	provideWebUiExtensions,
	provideWebUiMessages,
} from '@maretha/webui-sdk';
import { BulkDlqAdminComponent } from './admin/bulk-dlq-admin.component';
import { BULK_DLQ_MESSAGES } from './bulk-dlq.messages';
import { canRerunDlq, canTriageDlq, hasDlqAdminAccess } from './bulk-dlq.models';
import { BulkDlqRerunActionComponent } from './components/bulk-dlq-rerun-action.component';
import { BulkDlqStatusNoticeComponent } from './components/bulk-dlq-status-notice.component';
import { BulkDlqTriageActionComponent } from './components/bulk-dlq-triage-action.component';
import { BulkActionDlqEditLayoutComponent } from './layouts/bulk-action-dlq-edit.layout';
import { BulkActionDlqMetadataLayoutComponent } from './layouts/bulk-action-dlq-metadata.layout';
import { BulkActionDlqViewLayoutComponent } from './layouts/bulk-action-dlq-view.layout';

/**
 * Registers the Bulk Action DLQ Administration workspace (Failed Jobs search + hidden
 * BulkActionDLQConfig editor), BulkActionDLQ document layouts (view, metadata, edit),
 * document header actions (Re-run & Triage), info-bar parent/retry notices, and EN/FR
 * message catalogs for maretha-angular-webui (@maretha/webui-sdk 2.0.0, Angular 22.2).
 *
 * Intentionally registers NO left-navigation drawer item — the DLQ search screen lives
 * exclusively under Administration.
 */
export function provideBulkActionDlq(): EnvironmentProviders {
	return makeEnvironmentProviders([
		provideWebUiMessages('custom.bulkdlq', BULK_DLQ_MESSAGES),
		provideDocumentLayoutExtensions({
			id: 'custom.layout.bulkactiondlq',
			layouts: [
				{
					id: 'custom.layout.bulkactiondlq.view',
					documentType: 'BulkActionDLQ',
					mode: 'view',
					priority: 10,
					component: BulkActionDlqViewLayoutComponent,
				},
				{
					id: 'custom.layout.bulkactiondlq.metadata',
					documentType: 'BulkActionDLQ',
					mode: 'metadata',
					priority: 10,
					component: BulkActionDlqMetadataLayoutComponent,
				},
				{
					id: 'custom.layout.bulkactiondlq.edit',
					documentType: 'BulkActionDLQ',
					mode: 'edit',
					priority: 10,
					component: BulkActionDlqEditLayoutComponent,
				},
			],
		}),
		provideWebUiExtensions({
			id: 'custom.bulkdlq.extensions',
			contributions: [
				...definePairedView(
					{ items: ADMINISTRATION_MENU_SLOT, pages: ADMINISTRATION_PAGES_SLOT },
					{
						id: 'custom.bulkdlq.admin',
						viewId: 'bulk-action-dlq',
						label: 'Bulk Action DLQ',
						labelKey: 'bulkdlq.admin.heading',
						order: 65,
						retain: true,
						pageHeading: 'component',
						when: (ctx) => hasDlqAdminAccess(ctx.user),
						component: BulkDlqAdminComponent,
					},
				),
				defineContribution(DOCUMENT_ACTIONS_SLOT, {
					id: 'custom.bulkdlq.action.rerun',
					order: 15,
					when: (ctx) => canRerunDlq(ctx.document, ctx.user),
					component: BulkDlqRerunActionComponent,
				}),
				defineContribution(DOCUMENT_ACTIONS_SLOT, {
					id: 'custom.bulkdlq.action.triage',
					order: 16,
					when: (ctx) => canTriageDlq(ctx.document, ctx.user),
					component: BulkDlqTriageActionComponent,
				}),
				defineContribution(DOCUMENT_INFO_BAR_SLOT, {
					id: 'custom.bulkdlq.notice.status',
					order: 15,
					when: (ctx) => ctx.document?.['type'] === 'BulkActionDLQ',
					component: BulkDlqStatusNoticeComponent,
				}),
			],
		}),
	]);
}
