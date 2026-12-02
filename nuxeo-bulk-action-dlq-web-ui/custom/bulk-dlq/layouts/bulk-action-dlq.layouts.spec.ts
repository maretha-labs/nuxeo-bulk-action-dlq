/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { provideRouter } from '@angular/router';
import {
	DOCUMENT_LAYOUT_GATEWAY,
	DOCUMENT_LAYOUT_HOST,
	SchemaLayoutComponent,
	documentLayoutContext,
} from '@maretha/webui-sdk';
import { BulkActionDlqEditLayoutComponent } from './bulk-action-dlq-edit.layout';
import { BulkActionDlqMetadataLayoutComponent } from './bulk-action-dlq-metadata.layout';
import { BulkActionDlqViewLayoutComponent } from './bulk-action-dlq-view.layout';

describe('BulkActionDLQ layouts', () => {
	const sampleDoc = {
		uid: 'dlq-child-1',
		type: 'BulkActionDLQ',
		title: 'BulkActionDLQ - setProperties',
		properties: {
			'dlq:action': 'setProperties',
			'dlq:commandId': 'cmd-1234567890',
			'dlq:state': 'COMPLETED_WITH_ERRORS',
			'dlq:triageStatus': 'NEW',
			'dlq:severity': 'HIGH',
			'dlq:failureCategory': 'VALIDATION_ERROR',
			'dlq:errorCount': 3,
			'dlq:total': 10,
			'dlq:processed': 10,
			'dlq:succeededCount': 7,
			'dlq:errorRatePercent': 30,
			'dlq:recommendedNextSteps': '1. Fix invalid schema properties.\n2. Re-run with overrides.',
			'dlq:parentDlqId': 'dlq-parent-0',
			'dlq:attemptNumber': 2,
			'dlq:retryCount': 1,
			'dlq:retryHistory': [
				{
					commandId: 'retry-cmd-1',
					triggeredBy: 'Administrator',
					mode: 'EXACT',
					outcome: 'FAILED',
					errorCount: 3,
					childDlqId: 'dlq-grandchild-2',
				},
			],
		},
	};

	it('renders view layout with parent link, next steps, metrics, and child DLQ retry link', () => {
		TestBed.configureTestingModule({
			providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
		});
		const fixture = TestBed.createComponent(BulkActionDlqViewLayoutComponent);
		fixture.componentInstance.layoutContext = documentLayoutContext({
			documentType: 'BulkActionDLQ',
			mode: 'view',
			document: sampleDoc,
		});
		fixture.detectChanges();

		const text = fixture.nativeElement.textContent as string;
		expect(text).toContain('Open Parent BulkActionDLQ');
		expect(text).toContain('setProperties');
		expect(text).toContain('Fix invalid schema properties');
		expect(text).toContain('Open Child DLQ');
	});

	it('binds metadata schema layout and shows lineage links', () => {
		const host = jasmine.createSpyObj('DocumentLayoutHost', ['complete', 'cancel']);
		const pending = () => new Promise<never>(() => undefined);
		TestBed.configureTestingModule({
			providers: [
				provideRouter([]),
				{ provide: DOCUMENT_LAYOUT_GATEWAY, useValue: { readType: pending, read: pending } },
				{ provide: DOCUMENT_LAYOUT_HOST, useValue: host },
			],
		});
		const fixture = TestBed.createComponent(BulkActionDlqMetadataLayoutComponent);
		fixture.componentInstance.layoutContext = documentLayoutContext({
			documentType: 'BulkActionDLQ',
			mode: 'metadata',
			document: sampleDoc,
		});
		fixture.detectChanges();

		const schema = fixture.debugElement.query(By.directive(SchemaLayoutComponent))
			.componentInstance as SchemaLayoutComponent;
		expect(schema.mode()).toBe('metadata');
		expect(schema.documentId()).toBe('dlq-child-1');
		expect(fixture.nativeElement.textContent).toContain('Open Parent BulkActionDLQ');
		expect(fixture.nativeElement.textContent).toContain('Open Child DLQ');
	});

	it('binds edit schema layout in edit mode', () => {
		const host = jasmine.createSpyObj('DocumentLayoutHost', ['complete', 'cancel']);
		const pending = () => new Promise<never>(() => undefined);
		TestBed.configureTestingModule({
			providers: [
				{ provide: DOCUMENT_LAYOUT_GATEWAY, useValue: { readType: pending, read: pending } },
				{ provide: DOCUMENT_LAYOUT_HOST, useValue: host },
			],
		});
		const fixture = TestBed.createComponent(BulkActionDlqEditLayoutComponent);
		fixture.componentInstance.layoutContext = documentLayoutContext({
			documentType: 'BulkActionDLQ',
			mode: 'edit',
			document: sampleDoc,
		});
		fixture.detectChanges();

		const schema = fixture.debugElement.query(By.directive(SchemaLayoutComponent))
			.componentInstance as SchemaLayoutComponent;
		expect(schema.mode()).toBe('edit');
		expect(schema.documentId()).toBe('dlq-child-1');
	});
});
