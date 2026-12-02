/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
import type { DocumentLayout } from '@maretha/webui-sdk';

export const BULK_ACTION_DLQ_METADATA_LAYOUT: DocumentLayout = {
	id: 'custom.layout.bulkactiondlq.metadata',
	documentType: 'BulkActionDLQ',
	preserveSchemaConstraints: true,
	fields: [
		{ property: 'dc:title', label: 'Title', readOnly: true },
		{
			property: 'dlq:triageStatus',
			label: 'Triage Status',
			labelKey: 'bulkdlq.field.triageStatus',
			readOnly: true,
		},
		{
			property: 'dlq:severity',
			label: 'Severity',
			labelKey: 'bulkdlq.field.severity',
			readOnly: true,
		},
		{
			property: 'dlq:failureCategory',
			label: 'Failure Category',
			labelKey: 'bulkdlq.field.failureCategory',
			readOnly: true,
		},
		{
			property: 'dlq:assignedTo',
			label: 'Assigned To',
			labelKey: 'bulkdlq.field.assignedTo',
			readOnly: true,
		},
		{
			property: 'dlq:resolvedBy',
			label: 'Resolved By',
			labelKey: 'bulkdlq.field.resolvedBy',
			readOnly: true,
		},
		{
			property: 'dlq:resolvedAt',
			label: 'Resolved At',
			labelKey: 'bulkdlq.field.resolvedAt',
			readOnly: true,
		},
		{
			property: 'dlq:action',
			label: 'Bulk Action',
			labelKey: 'bulkdlq.field.action',
			readOnly: true,
		},
		{
			property: 'dlq:commandId',
			label: 'Command ID',
			labelKey: 'bulkdlq.field.commandId',
			readOnly: true,
		},
		{
			property: 'dlq:state',
			label: 'DLQ State',
			labelKey: 'bulkdlq.field.state',
			readOnly: true,
		},
		{
			property: 'dlq:username',
			label: 'Initiated By',
			labelKey: 'bulkdlq.field.username',
			readOnly: true,
		},
		{
			property: 'dlq:repository',
			label: 'Repository',
			labelKey: 'bulkdlq.field.repository',
			readOnly: true,
		},
		{
			property: 'dlq:completedTime',
			label: 'Completed At',
			labelKey: 'bulkdlq.field.completedTime',
			readOnly: true,
		},
		{
			property: 'dlq:attemptNumber',
			label: 'Attempt #',
			labelKey: 'bulkdlq.field.attemptNumber',
			readOnly: true,
		},
		{
			property: 'dlq:retryCount',
			label: 'Retry Count',
			labelKey: 'bulkdlq.field.retryCount',
			readOnly: true,
		},
	],
	sections: [
		{
			id: 'triage',
			label: 'Triage & Resolution',
			labelKey: 'bulkdlq.section.triage',
			columns: 2,
			properties: [
				'dc:title',
				'dlq:triageStatus',
				'dlq:severity',
				'dlq:failureCategory',
				'dlq:assignedTo',
				'dlq:resolvedBy',
				'dlq:resolvedAt',
			],
		},
		{
			id: 'command',
			label: 'Bulk Command Details',
			labelKey: 'bulkdlq.section.command',
			columns: 2,
			properties: [
				'dlq:action',
				'dlq:commandId',
				'dlq:state',
				'dlq:username',
				'dlq:repository',
				'dlq:completedTime',
				'dlq:attemptNumber',
				'dlq:retryCount',
			],
		},
	],
};

export const BULK_ACTION_DLQ_EDIT_LAYOUT: DocumentLayout = {
	id: 'custom.layout.bulkactiondlq.edit',
	documentType: 'BulkActionDLQ',
	preserveSchemaConstraints: true,
	fields: [
		{
			property: 'dlq:triageStatus',
			label: 'Triage Status',
			labelKey: 'bulkdlq.field.triageStatus',
		},
		{
			property: 'dlq:severity',
			label: 'Severity',
			labelKey: 'bulkdlq.field.severity',
		},
		{
			property: 'dlq:assignedTo',
			label: 'Assigned To',
			labelKey: 'bulkdlq.field.assignedTo',
		},
		{
			property: 'dlq:resolutionNotes',
			label: 'Resolution Notes',
			labelKey: 'bulkdlq.field.resolutionNotes',
		},
		{
			property: 'dlq:action',
			label: 'Bulk Action',
			labelKey: 'bulkdlq.field.action',
			readOnly: true,
		},
		{
			property: 'dlq:commandId',
			label: 'Command ID',
			labelKey: 'bulkdlq.field.commandId',
			readOnly: true,
		},
	],
	sections: [
		{
			id: 'triage-edit',
			label: 'Triage & Resolution',
			labelKey: 'bulkdlq.section.triage',
			columns: 2,
			properties: [
				'dlq:triageStatus',
				'dlq:severity',
				'dlq:assignedTo',
				'dlq:resolutionNotes',
			],
		},
		{
			id: 'forensic-ref',
			label: 'Bulk Command Details',
			labelKey: 'bulkdlq.section.command',
			columns: 2,
			properties: ['dlq:action', 'dlq:commandId'],
		},
	],
};
