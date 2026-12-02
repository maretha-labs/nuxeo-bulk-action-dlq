# Nuxeo Bulk Action DLQ (`nuxeo-bulk-action-dlq`)

An open-source Nuxeo LTS 2023 add-on that captures failed Bulk Action Framework (BAF) jobs as durable **`BulkActionDLQ`** documents with full metrics, inline text summaries, downloadable diagnostic log blobs in `file:content`, automated failure classification & recommended next steps, safe re-triggering with linked parent/child retry lineage, and an **Administration-only** search & triage screen for **both Polymer Nuxeo Web UI and `maretha-angular-webui` (`@maretha/webui-sdk` 2.0.0, Angular 22.2)**.

## Modules

| Module | Description |
| :--- | :--- |
| [`nuxeo-bulk-action-dlq-core`](nuxeo-bulk-action-dlq-core/) | Document types (`BulkActionDLQ`, `BulkActionDLQRoot`, `BulkActionDLQSearch`), schemas, isolated `BulkDlqStreamProcessor`, metrics & log report builder, failure classifier, safe re-trigger service, Automation operations (`BulkDLQ.*`), REST API (`/api/v1/bulk-dlq`), and Elasticsearch/OpenSearch PageProvider (`bulk_action_dlq_search`). |
| [`nuxeo-bulk-action-dlq-web-ui`](nuxeo-bulk-action-dlq-web-ui/) | Single UI module owning **both** Polymer Web UI layouts/Administration search (`src/main/resources/web/nuxeo.war/ui/`) and `maretha-angular-webui` layouts/Administration search (`custom/bulk-dlq/`). |
| [`nuxeo-bulk-action-dlq-package`](nuxeo-bulk-action-dlq-package/) | Nuxeo LTS 2023 Marketplace package ZIP (`[2023.0,2024.0)`) and `bulk-dlq` configuration template. Ships without a hard dependency on `nuxeo-web-ui` so it installs cleanly on Polymer-only, Angular-only, or dual-UI servers. |

## Build

Requires Java 17 and Maven with access to Nuxeo LTS 2023 artifacts:

```bash
mvn clean verify
```

The Marketplace package ZIP is produced at:
`nuxeo-bulk-action-dlq-package/target/nuxeo-bulk-action-dlq-package-1.0.0-SNAPSHOT.zip`

## UI Integration

See [`nuxeo-bulk-action-dlq-web-ui/README.md`](nuxeo-bulk-action-dlq-web-ui/README.md) for deployment instructions on both **Polymer Nuxeo Web UI** and **`maretha-angular-webui`** (`@maretha/webui-sdk` 2.0.0, Angular 22.2).

## License

Licensed under the [Apache License, Version 2.0](LICENSE).
