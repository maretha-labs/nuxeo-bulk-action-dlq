/*
 * (C) Copyright 2026 Maretha Solutions
 * Licensed under the Apache License, Version 2.0
 */
import { EnvironmentProviders, makeEnvironmentProviders } from '@angular/core';
import { provideWebUiMessages } from '@maretha/webui-sdk';
import { BULK_DLQ_MESSAGES } from './bulk-dlq.messages';

/**
 * Registers BulkActionDLQ document layouts (view, metadata, edit),
 * Administration search screen (ADMINISTRATION_MENU + ADMINISTRATION_PAGES),
 * document actions, info bar notices, and EN/FR labels for maretha-angular-webui
 * (@maretha/webui-sdk 2.0.0, Angular 22.2).
 */
export function provideBulkActionDlq(): EnvironmentProviders {
  return makeEnvironmentProviders([
    provideWebUiMessages('custom.bulkdlq', BULK_DLQ_MESSAGES),
  ]);
}
