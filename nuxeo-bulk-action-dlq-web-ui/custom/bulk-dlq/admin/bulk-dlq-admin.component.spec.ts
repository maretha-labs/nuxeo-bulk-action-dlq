/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import {
	ADMINISTRATION_MENU_SLOT,
	ADMINISTRATION_PAGES_SLOT,
	DRAWER_ITEMS_SLOT,
	ExtensionRegistry,
	type AdministrationContext,
} from '@maretha/webui-sdk';
import { provideBulkActionDlq } from '../index';
import { BulkDlqAdminComponent } from './bulk-dlq-admin.component';
import { BulkDlqConfigPanelComponent } from './bulk-dlq-config-panel.component';

describe('BulkActionDLQ Administration & Config', () => {
	const adminUser = {
		id: 'Administrator',
		displayName: 'Administrator',
		isAdministrator: true,
		groups: ['administrators'],
	};

	it('registers Bulk Action DLQ only in Administration slots and never in Drawer slots', () => {
		TestBed.configureTestingModule({
			providers: [provideBulkActionDlq()],
		});
		const registry = TestBed.inject(ExtensionRegistry);
		const ctx: AdministrationContext = {
			document: null,
			noEdit: false,
			user: adminUser,
			features: { retention: false },
		};

		const menuItems = registry.resolve(ADMINISTRATION_MENU_SLOT.name, ctx).items;
		const adminPages = registry.resolve(ADMINISTRATION_PAGES_SLOT.name, ctx).items;
		const drawerItems = registry.resolve(DRAWER_ITEMS_SLOT.name, {
			user: adminUser,
			locale: 'en-US',
			route: '/',
			document: null,
			noEdit: false,
			activeKey: null,
			opened: false,
			open: () => undefined,
			close: () => undefined,
			navigate: () => undefined,
			recentDocuments: [],
			collections: [],
			clipboard: [],
			tasks: {},
			taskCount: 0,
			clearHistory: () => undefined,
			clearClipboard: () => undefined,
		}).items;

		expect(menuItems.some((item) => item.id === 'custom.bulkdlq.admin')).toBeTrue();
		expect(adminPages.some((item) => item.id === 'custom.bulkdlq.admin')).toBeTrue();
		expect(drawerItems.some((item) => item.id.includes('bulkdlq'))).toBeFalse();
	});

	it('renders Admin shell with Failed Jobs and Configuration tabs', () => {
		TestBed.configureTestingModule({
			providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
		});
		const httpMock = TestBed.inject(HttpTestingController);
		const fixture = TestBed.createComponent(BulkDlqAdminComponent);
		fixture.componentRef.setInput('context', {
			document: null,
			noEdit: false,
			user: adminUser,
			features: { retention: false },
		} satisfies AdministrationContext);
		fixture.detectChanges();

		httpMock.expectOne((req) => req.url.endsWith('/BulkDLQ.GetStats')).flush({
			openCount: 4,
			criticalCount: 1,
			retriedCount: 1,
			resolvedLast24h: 2,
			totalCount: 7,
			topFailingAction: 'setProperties',
		});
		httpMock
			.expectOne((req) => req.url.includes('/search/pp/bulk_action_dlq_search/execute'))
			.flush({
				entries: [],
				totalSize: 0,
				currentPageIndex: 0,
				pageSize: 20,
				numberOfPages: 1,
			});
		fixture.detectChanges();

		const text = fixture.nativeElement.textContent as string;
		expect(text).toContain('Bulk Action DLQ');
		expect(text).toContain('Failed Jobs');
		expect(text).toContain('Configuration');
		httpMock.verify();
	});

	it('renders BulkActionDLQConfig precedence banner and conflict warning', async () => {
		TestBed.configureTestingModule({
			providers: [provideHttpClient(), provideHttpClientTesting()],
		});
		const httpMock = TestBed.inject(HttpTestingController);
		const fixture = TestBed.createComponent(BulkDlqConfigPanelComponent);
		fixture.componentRef.setInput('user', adminUser);
		fixture.detectChanges();

		httpMock.expectOne((req) => req.url.endsWith('/BulkDLQ.GetConfig')).flush({
			precedence: 'conf',
			configDocPath: '/BulkActionDLQ/config',
			conflictCount: 1,
			fields: {
				storageMode: {
					fieldName: 'storageMode',
					confKey: 'nuxeo.bulk.dlq.storage.mode',
					effectiveValue: 'blob',
					effectiveSource: 'conf',
					confValue: 'blob',
					documentValue: 'text',
					defaultValue: 'both',
					hasConflict: true,
				},
			},
		});
		await fixture.whenStable();
		fixture.detectChanges();

		const text = fixture.nativeElement.textContent as string;
		expect(text).toContain('/BulkActionDLQ/config');
		expect(text).toContain('Overridden by nuxeo.conf (blob)');
		httpMock.verify();
	});
});
