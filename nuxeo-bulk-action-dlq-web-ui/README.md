# Nuxeo Bulk Action DLQ — Dual Web UI Module

This module provides full **Bulk Action DLQ** UI support in a **single bundle** for both:

1. **Polymer Nuxeo Web UI** (Nuxeo LTS 2023)
2. **Maretha Angular Web UI** (`@maretha/webui-sdk` 2.0.0, Angular 22.2)

Both UIs expose **Bulk Action DLQ** exclusively inside **Administration** (no left navigation drawer item) with two tabs — **Failed Jobs** (KPI strip, search/triage/batch re-run) and **Configuration** (editor for the hidden `BulkActionDLQConfig` document showing `nuxeo.conf` vs document precedence) — plus dedicated `BulkActionDLQ` document layouts with clickable parent/child retry navigation.

---

## Polymer Nuxeo Web UI (LTS 2023)

Install the Marketplace package ZIP (`nuxeo-bulk-action-dlq-package`) via `nuxeoctl mp-install`. The module's WebResources contribution automatically loads:

- Administration menu & page (`ADMINISTRATION_MENU`, `ADMINISTRATION_PAGES`) -> [nuxeo-bulk-action-dlq-bundle.html](src/main/resources/web/nuxeo.war/ui/nuxeo-bulk-action-dlq-bundle.html)
- `BulkActionDLQ` document layouts (`view`, `metadata`, `edit`) -> [document/bulkactiondlq/](src/main/resources/web/nuxeo.war/ui/document/bulkactiondlq/)
- Search form & results (`bulk_action_dlq_search`) -> [search/bulkactiondlq/](src/main/resources/web/nuxeo.war/ui/search/bulkactiondlq/)
- English and French i18n catalogs -> [i18n/](src/main/resources/web/nuxeo.war/ui/i18n/)

---

## Maretha Angular Web UI (`@maretha/webui-sdk` 2.0.0, Angular 22.2)

1. Copy this module's [`custom/bulk-dlq/`](custom/bulk-dlq/) directory (including specs) to `custom/bulk-dlq/` in your `maretha-angular-webui` host checkout.
2. The drop-in uses the host's default owner prefix, `custom`. If `custom/owner.json` declares a different prefix (for example `acme`), replace `custom-bulk-dlq-`, `custom.bulkdlq.`, and `custom.layout.bulkactiondlq` in the copied TypeScript files and specs with your owner prefix.
3. In the host's `custom/index.ts`, import and register `provideBulkActionDlq()` inside `provideCustomExtensions()`:

   ```typescript
   import { provideBulkActionDlq } from './bulk-dlq';

   export function provideCustomExtensions() {
     return makeEnvironmentProviders([
       provideBulkActionDlq(),
       // ...existing providers
     ]);
   }
   ```

4. Run `npm run verify` and `npm run package:nuxeo` in the Angular host checkout, and install the resulting Angular package alongside `nuxeo-bulk-action-dlq-package` on your Nuxeo LTS 2023 server.
