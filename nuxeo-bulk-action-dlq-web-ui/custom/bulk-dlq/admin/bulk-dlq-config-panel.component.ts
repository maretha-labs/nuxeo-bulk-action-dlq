/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
import {
	ChangeDetectionStrategy,
	Component,
	computed,
	inject,
	input,
	OnInit,
	signal,
} from '@angular/core';
import {
	WebUiMessagePipe,
	type ApplicationUser,
	type GuardedView,
} from '@maretha/webui-sdk';
import { BulkDlqApiService } from '../bulk-dlq.api';
import {
	formatConfigConflict,
	formatConfigValue,
	sourceBadgeClass,
} from '../bulk-dlq.formatters';
import {
	DLQ_CONFIG_FIELD_SPECS,
	type DlqConfigField,
	type DlqConfigFieldSpec,
	type DlqConfigResponse,
} from '../bulk-dlq.models';

interface ConfigFieldView extends DlqConfigFieldSpec {
	readonly resolved: DlqConfigField | undefined;
}

@Component({
	selector: 'custom-bulk-dlq-config-panel',
	imports: [WebUiMessagePipe],
	changeDetection: ChangeDetectionStrategy.OnPush,
	styles: `
		.dlq-precedence {
			padding: 12px 16px;
			border-radius: 6px;
			margin-bottom: 16px;
			background: #e3f2fd;
			border-left: 4px solid #1565c0;
			font-size: 13px;
		}
		.dlq-precedence.document {
			background: #e8f5e9;
			border-left-color: #2e7d32;
		}
		.dlq-grid-2 {
			display: grid;
			grid-template-columns: repeat(auto-fit, minmax(320px, 1fr));
			gap: 14px;
		}
		.dlq-field-card {
			border: 1px solid var(--bs-border-color, #dee2e6);
			border-radius: 6px;
			padding: 12px;
			background: var(--bs-body-bg, #fff);
		}
		.dlq-field-head {
			display: flex;
			justify-content: space-between;
			align-items: center;
			gap: 8px;
			margin-bottom: 6px;
		}
		.dlq-pill {
			display: inline-block;
			padding: 2px 8px;
			border-radius: 10px;
			font-size: 11px;
			font-weight: 700;
		}
		.dlq-src-conf {
			background: #e3f2fd;
			color: #0d47a1;
		}
		.dlq-src-document {
			background: #e8f5e9;
			color: #1b5e20;
		}
		.dlq-src-default {
			background: #f5f5f5;
			color: #616161;
		}
		.dlq-meta {
			font-size: 11px;
			color: var(--bs-secondary-color, #6c757d);
			font-family: monospace;
			margin-top: 6px;
			word-break: break-word;
		}
		.dlq-conflict {
			margin-top: 6px;
			padding: 6px 8px;
			border-radius: 4px;
			background: #fff3e0;
			border-left: 3px solid #ef6c00;
			font-size: 12px;
		}
	`,
	template: `
		@if (config(); as cfg) {
			<div class="dlq-precedence" [class.document]="cfg.precedence === 'document'">
				<div>
					<strong>
						{{ 'bulkdlq.config.precedenceLabel' | webuiMessage: 'Active Configuration Precedence' }}:
					</strong>
					<code>{{ cfg.precedence }}</code>
					—
					@if (cfg.precedence === 'document') {
						{{
							'bulkdlq.config.precedenceDocDesc'
								| webuiMessage: 'BulkActionDLQConfig document values win over nuxeo.conf (declared via nuxeo.bulk.dlq.config.precedence=document).'
						}}
					} @else {
						{{
							'bulkdlq.config.precedenceConfDesc'
								| webuiMessage: 'nuxeo.conf overrides BulkActionDLQConfig document values whenever a key is set in nuxeo.conf. Set nuxeo.bulk.dlq.config.precedence=document in nuxeo.conf to let UI document settings win.'
						}}
					}
				</div>
				<div class="dlq-meta">
					{{ 'bulkdlq.config.docPath' | webuiMessage: 'Hidden Config Document' }}:
					{{ cfg.configDocPath }} (HiddenInNavigation)
					|
					{{ 'bulkdlq.config.conflicts' | webuiMessage: 'Precedence Overrides' }}:
					{{ cfg.conflictCount }}
				</div>
			</div>
		}

		@if (notice()) {
			<div class="alert alert-success py-2 px-3 small" role="status">{{ notice() }}</div>
		}
		@if (error()) {
			<div class="alert alert-danger py-2 px-3 small" role="alert">{{ error() }}</div>
		}

		<div class="d-flex flex-wrap gap-2 mb-3">
			@if (isAdmin()) {
				<button
					type="button"
					class="btn btn-sm btn-primary"
					[disabled]="saving()"
					(click)="save()"
				>
					{{ 'bulkdlq.config.save' | webuiMessage: 'Save Document Config' }}
				</button>
				<button
					type="button"
					class="btn btn-sm btn-outline-warning"
					[disabled]="saving()"
					(click)="resetAll()"
				>
					{{ 'bulkdlq.config.resetAll' | webuiMessage: 'Reset Document Overrides' }}
				</button>
			}
			<button
				type="button"
				class="btn btn-sm btn-outline-secondary"
				[disabled]="loading()"
				(click)="refresh()"
			>
				{{ 'bulkdlq.action.refresh' | webuiMessage: 'Refresh' }}
			</button>
		</div>

		<div class="dlq-grid-2">
			@for (item of fieldViews(); track item.key) {
				<div class="dlq-field-card">
					<div class="dlq-field-head">
						<label [for]="'dlqcfg-' + item.key" class="fw-semibold small mb-0">
							{{ item.label }}
						</label>
						<span [class]="sourceClass(item.resolved?.effectiveSource)">
							{{ item.resolved?.effectiveSource ?? 'default' }}
						</span>
					</div>

					@switch (item.type) {
						@case ('boolean') {
							<div class="form-check">
								<input
									[id]="'dlqcfg-' + item.key"
									type="checkbox"
									class="form-check-input"
									[checked]="boolDraft(item.key)"
									[disabled]="!isAdmin()"
									(change)="updateBool(item.key, $event)"
								/>
								<span class="small text-muted">
									{{ 'bulkdlq.config.effective' | webuiMessage: 'Effective Value' }}:
									<strong>{{ formatVal(item.resolved?.effectiveValue) }}</strong>
								</span>
							</div>
						}
						@case ('select') {
							<select
								[id]="'dlqcfg-' + item.key"
								class="form-select form-select-sm"
								[value]="strDraft(item.key)"
								[disabled]="!isAdmin()"
								(change)="updateText(item.key, $event)"
							>
								@for (opt of item.options ?? []; track opt) {
									<option [value]="opt">{{ opt }}</option>
								}
							</select>
						}
						@case ('number') {
							<input
								[id]="'dlqcfg-' + item.key"
								type="number"
								class="form-control form-control-sm"
								[value]="strDraft(item.key)"
								[disabled]="!isAdmin()"
								(input)="updateText(item.key, $event)"
							/>
						}
						@default {
							<input
								[id]="'dlqcfg-' + item.key"
								type="text"
								class="form-control form-control-sm"
								[value]="strDraft(item.key)"
								[disabled]="!isAdmin()"
								(input)="updateText(item.key, $event)"
							/>
						}
					}

					@if (item.resolved; as f) {
						<div class="dlq-meta">
							conf: {{ f.confKey }} = {{ formatVal(f.confValue) }} | default:
							{{ formatVal(f.defaultValue) }}
						</div>
						@if (f.hasConflict && config(); as cfg) {
							<div class="dlq-conflict">{{ conflictText(cfg.precedence, f) }}</div>
						}
					}
				</div>
			}
		</div>
	`,
})
export class BulkDlqConfigPanelComponent implements OnInit, GuardedView {
	private readonly api = inject(BulkDlqApiService);

	readonly user = input<ApplicationUser | null | undefined>(null);

	readonly config = signal<DlqConfigResponse | null>(null);
	readonly drafts = signal<Readonly<Record<string, boolean | string>>>({});
	readonly dirty = signal(false);
	readonly loading = signal(false);
	readonly saving = signal(false);
	readonly notice = signal('');
	readonly error = signal('');

	readonly isAdmin = computed(() => Boolean(this.user()?.isAdministrator));

	readonly fieldViews = computed<readonly ConfigFieldView[]>(() => {
		const fields = this.config()?.fields ?? {};
		return DLQ_CONFIG_FIELD_SPECS.map((spec) => ({
			...spec,
			resolved: fields[spec.key],
		}));
	});

	readonly sourceClass = sourceBadgeClass;
	readonly formatVal = formatConfigValue;
	readonly conflictText = formatConfigConflict;

	ngOnInit(): void {
		void this.refresh();
	}

	async refresh(): Promise<void> {
		this.loading.set(true);
		this.error.set('');
		try {
			const res = await this.api.getConfig();
			this.applyConfig(res);
		} catch (err) {
			this.error.set(err instanceof Error ? err.message : String(err));
		} finally {
			this.loading.set(false);
		}
	}

	async save(): Promise<void> {
		if (!this.isAdmin()) return;
		this.saving.set(true);
		this.error.set('');
		this.notice.set('');
		try {
			const draftMap = this.drafts();
			const updates: Record<string, unknown> = {};
			for (const spec of DLQ_CONFIG_FIELD_SPECS) {
				const raw = draftMap[spec.key];
				if (spec.type === 'boolean') {
					updates[spec.key] = Boolean(raw);
				} else if (spec.type === 'number') {
					const trimmed = String(raw ?? '').trim();
					if (trimmed !== '') {
						updates[spec.key] = Number(trimmed);
					}
				} else if (spec.isList) {
					updates[spec.key] = String(raw ?? '')
						.split(',')
						.map((entry) => entry.trim())
						.filter(Boolean);
				} else {
					updates[spec.key] = String(raw ?? '');
				}
			}
			const res = await this.api.saveConfig(updates);
			this.applyConfig(res);
			this.notice.set('BulkActionDLQConfig saved.');
		} catch (err) {
			this.error.set(err instanceof Error ? err.message : String(err));
		} finally {
			this.saving.set(false);
		}
	}

	async resetAll(): Promise<void> {
		if (!this.isAdmin()) return;
		this.saving.set(true);
		this.error.set('');
		this.notice.set('');
		try {
			const res = await this.api.resetConfig();
			this.applyConfig(res);
			this.notice.set('BulkActionDLQConfig document overrides cleared.');
		} catch (err) {
			this.error.set(err instanceof Error ? err.message : String(err));
		} finally {
			this.saving.set(false);
		}
	}

	boolDraft(key: string): boolean {
		return Boolean(this.drafts()[key]);
	}

	strDraft(key: string): string {
		const value = this.drafts()[key];
		return value === undefined || value === null ? '' : String(value);
	}

	updateBool(key: string, event: Event): void {
		const checked = (event.target as HTMLInputElement).checked;
		this.drafts.update((curr) => ({ ...curr, [key]: checked }));
		this.dirty.set(true);
	}

	updateText(key: string, event: Event): void {
		const value = (event.target as HTMLInputElement | HTMLSelectElement).value;
		this.drafts.update((curr) => ({ ...curr, [key]: value }));
		this.dirty.set(true);
	}

	hasPendingChanges(): boolean {
		return this.dirty();
	}

	canDeactivate(): boolean {
		return !this.dirty();
	}

	private applyConfig(res: DlqConfigResponse): void {
		this.config.set(res);
		const nextDrafts: Record<string, boolean | string> = {};
		for (const spec of DLQ_CONFIG_FIELD_SPECS) {
			const field = res.fields[spec.key];
			const sourceVal =
				field?.documentValue !== null && field?.documentValue !== undefined
					? field.documentValue
					: field?.effectiveValue;
			if (spec.type === 'boolean') {
				nextDrafts[spec.key] = Boolean(sourceVal);
			} else if (spec.isList && Array.isArray(sourceVal)) {
				nextDrafts[spec.key] = sourceVal.join(', ');
			} else {
				nextDrafts[spec.key] =
					sourceVal === null || sourceVal === undefined ? '' : String(sourceVal);
			}
		}
		this.drafts.set(nextDrafts);
		this.dirty.set(false);
	}
}
