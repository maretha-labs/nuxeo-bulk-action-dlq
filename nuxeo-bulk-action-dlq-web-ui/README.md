# Bulk Action DLQ UI (`nuxeo-bulk-action-dlq-web-ui`)

This single module contains the **`BulkActionDLQ`** document layouts (`view`, `metadata`, `edit`), document actions, and the **Administration-only** Bulk Action DLQ search & triage screen for **both** Polymer Nuxeo Web UI and open-source `maretha-angular-webui` (`@maretha/webui-sdk` 2.0.0, Angular 22.2).

## Polymer Nuxeo Web UI

Install the add-on Marketplace package on Nuxeo LTS 2023. Its `WebResources` bundle registers `nuxeo-bulk-action-dlq-bundle.html`, document layouts under `/ui/document/bulkactiondlq/`, the Administration search screen under `/ui/search/bulkactiondlq/`, and i18n translations.

- [Polymer sources](src/main/resources/web/nuxeo.war/ui/)

## Maretha Angular Web UI (`@maretha/webui-sdk` 2.0.0, Angular 22.2)

1. Copy this module's [`custom/bulk-dlq/`](custom/bulk-dlq/) directory (including specs) into `custom/bulk-dlq/` of your `maretha-angular-webui` host checkout.
2. The sources use the host's default owner prefix `custom` (`custom-bulk-dlq-*`, `custom.bulkdlq.*`, `custom.layout.bulkactiondlq.*`). If your host's `custom/owner.json` declares another prefix (e.g. `acme`), replace `custom-bulk-dlq-`, `custom.bulkdlq.`, and `custom.layout.bulkactiondlq.` accordingly.
3. In the host's `custom/index.ts`, import and register `provideBulkActionDlq()`:

   ```typescript
   import { provideBulkActionDlq } from './bulk-dlq';

   export function provideCustomExtensions() {
     return [
       // ...existing extensions
       provideBulkActionDlq(),
     ];
   }
   ```

4. From the host checkout, run `npm run verify && npm run package:nuxeo` and install the resulting Angular Web UI package alongside `nuxeo-bulk-action-dlq-package`.
