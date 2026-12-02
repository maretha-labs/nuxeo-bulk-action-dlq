# Nuxeo Bulk Action DLQ (`nuxeo-bulk-action-dlq`)

[![License](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)

An open-source Nuxeo **LTS 2023** add-on that provides a durable, searchable **Dead-Letter Queue (DLQ)** for the Nuxeo Bulk Action Framework (BAF), complete with dual-UI support for **Polymer Nuxeo Web UI** and **Maretha Angular Web UI** (`@maretha/webui-sdk` 2.0.0, Angular 22.2) in a single bundle.

---

## Key Capabilities

1. **Isolated Automatic Failure Capture**
   - Taps `bulk/command`, `bulk/status`, and `bulk/done` via an independent `StreamProcessor` (`bulkDlqProcessor`, `continueOnFailure=true`, `defaultCodec=avro`, `defaultExternal=true`) — never modifies core BAF behavior or blocks production bulk jobs.
   - Captures:
     - `COMPLETED` jobs with `hasError=true` (`COMPLETED_WITH_ERRORS`)
     - `ABORTED` jobs (command mirrored from `bulk/command` into the `bulkDlq` KV namespace before Nuxeo deletes `command:{id}`)
     - `STALLED` / poison-pill jobs via a periodic watchdog timer
     - Optionally `queryLimitReached` truncated jobs
   - Captures multiple batch error deltas (`dlq:capturedErrorDeltaCount`) beyond Nuxeo `BulkStatus`'s single-message limit, plus bounded correlated Log4j2 log excerpts.

2. **Durable `BulkActionDLQ` Documents (Text + `file:content` Blob)**
   - Stores every failure under `/BulkActionDLQ/YYYY/MM/DD/` with:
     - Inline metrics & diagnostics (`dlq:metricsSummaryText`, `dlq:errorDetailsText`, `dlq:logExcerptText`)
     - Downloadable/inline-previewable diagnostic `.log` blob in **`file:content`** (and optional machine-readable `.json` report in `files:files`)
     - Configurable storage mode (`both`, `blob`, `text`)
     - Sensitive parameter redaction (`password`, `secret`, `token`, `apiKey`, `authorization`, `credential`, etc.)
     - Error signature deduplication, per-action hourly rate limiting, and scheduled retention purge.

3. **Failure Classification, Next Steps & Safe Re-Trigger**
   - Extensible `failureClassifiers` extension point categorizes errors (`TRANSIENT_CONFLICT`, `TX_TIMEOUT`, `STORAGE_IO`, `PERMISSION_DENIED`, `VALIDATION_ERROR`, `STALLED_POISON_PILL`, `ABORTED`, `ACTION_REMOVED`, `EXTERNAL_SCROLLER`, etc.) and populates actionable **`dlq:recommendedNextSteps`**.
   - **Dry-Run Preview** (`BulkDLQ.Preview`) estimates matched documents, displays sample docs, checks exclusive-job conflicts, and flags destructive actions before re-running.
   - **Exact & Override Replay** (`BulkDLQ.Rerun`, `BulkDLQ.BatchRerun`) supports adjusting query, params JSON, batch/bucket size, transaction timeout, and query limit. Prevents privilege escalation (`runAsOriginalUser` is administrator-only).
   - **Auto-Resolution & Linked Parent/Child Retries**: Clean retry completions automatically mark the DLQ document `RESOLVED`; retries that fail again create a linked child `BulkActionDLQ` document (`dlq:parentDlqId` ↔ `dlq:retryHistory[].childDlqId`) with bidirectional clickable navigation in both UIs.

4. **In-UI Hidden Configuration (`BulkActionDLQConfig`) with Precedence Control**
   - Singleton document at `/BulkActionDLQ/config` carrying `HiddenInNavigation`, `HiddenInCreation`, and `NotCollectionMember` facets — invisible in navigation trees, create dialogs, and standard searches.
   - **3-Layer Precedence**:
     - Default (`nuxeo.bulk.dlq.config.precedence=conf`): **`nuxeo.conf` wins** over `BulkActionDLQConfig` document values whenever a key is set in `nuxeo.conf`.
     - Override (`nuxeo.bulk.dlq.config.precedence=document` — configurable only in `nuxeo.conf`): **`BulkActionDLQConfig` document values win** over `nuxeo.conf`.
   - Both Administration UIs display active precedence, per-field source badges (`conf` / `document` / `default`), and conflict banners whenever `nuxeo.conf` differs from the document value.

5. **Administration-Only Dual Web UI (Polymer + Maretha Angular)**
   - Lives exclusively under **Administration → Bulk Action DLQ** (no left-navigation drawer item) with two tabs: **Failed Jobs** (KPI strip, quick filters, ES faceted search, quick logs, single & batch re-run, mark resolved) and **Configuration** (hidden `BulkActionDLQConfig` editor).
   - Dedicated `BulkActionDLQ` document layouts (`view`, `metadata`, `edit`), document header actions (`Re-run`, `Triage`), and info-bar notices for both Polymer and Maretha Angular Web UI.

---

## Module Layout

| Module | Purpose |
| --- | --- |
| [`nuxeo-bulk-action-dlq-core`](nuxeo-bulk-action-dlq-core/) | Schemas, doctypes, security permissions, `BulkActionDlqConfigService`, BAF `StreamProcessor`, `BulkActionDlqService`, `bulk_action_dlq_search` ES PageProvider, Automation operations (`BulkDLQ.*`), purge scheduler, webhook listener, integration tests |
| [`nuxeo-bulk-action-dlq-web-ui`](nuxeo-bulk-action-dlq-web-ui/) | Single dual-UI module containing Polymer Web UI assets (`src/main/resources/web/nuxeo.war/ui/`) AND Maretha Angular Web UI drop-in (`custom/bulk-dlq/`) |
| [`nuxeo-bulk-action-dlq-package`](nuxeo-bulk-action-dlq-package/) | Nuxeo LTS 2023 Marketplace package ZIP + `bulk-dlq` configuration template (`nuxeo.defaults`) |

---

## Configuration (`nuxeo.conf` & `BulkActionDLQConfig`)

The `bulk-dlq` template sets `nuxeo.bulk.dlq.config.precedence=conf` by default and leaves individual keys commented out so UI document edits take effect immediately unless explicitly pinned in `nuxeo.conf`.

| `nuxeo.conf` Key | Default | Description |
| --- | --- | --- |
| `nuxeo.bulk.dlq.config.precedence` | `conf` | `conf` (`nuxeo.conf` wins) or `document` (`BulkActionDLQConfig` doc wins). **`nuxeo.conf`-only switch.** |
| `nuxeo.bulk.dlq.enabled` | `true` | Enable/disable DLQ capture |
| `nuxeo.bulk.dlq.capture.aborted` | `true` | Capture `ABORTED` bulk commands |
| `nuxeo.bulk.dlq.capture.stalled` | `true` | Capture `STALLED` / poison-pill jobs |
| `nuxeo.bulk.dlq.stall.threshold.minutes` | `30` | Inactivity threshold before flagging `STALLED` |
| `nuxeo.bulk.dlq.capture.queryLimitReached` | `false` | Capture jobs truncated by `queryLimit` |
| `nuxeo.bulk.dlq.storage.mode` | `both` | `both`, `blob`, or `text` |
| `nuxeo.bulk.dlq.attach.jsonReport` | `true` | Attach machine-readable `.json` report in `files:files` |
| `nuxeo.bulk.dlq.logCollector.enabled` | `true` | Attach correlated Log4j2 log excerpts |
| `nuxeo.bulk.dlq.excludedActions` | `""` | Comma-separated action names to skip |
| `nuxeo.bulk.dlq.destructiveActions` | `trash,delete,removeProxy,garbageCollectOrphanBlobs` | Actions requiring explicit UI confirmation before replay |
| `nuxeo.bulk.dlq.maxErrorDeltasPerCommand` | `100` | Max error deltas buffered per command |
| `nuxeo.bulk.dlq.maxInlineTextBytes` | `65536` | Max inline text size per text property |
| `nuxeo.bulk.dlq.maxBlobSizeBytes` | `5242880` | Max `file:content` diagnostic log blob size |
| `nuxeo.bulk.dlq.kv.ttl.days` | `14` | TTL for mirrored commands & error deltas in `bulkDlq` KV namespace |
| `nuxeo.bulk.dlq.rateLimit.maxPerActionPerHour` | `50` | Max DLQ docs created per action per hour |
| `nuxeo.bulk.dlq.dedup.windowMinutes` | `15` | Deduplication window for identical error signatures (`0` disables) |
| `nuxeo.bulk.dlq.retention.resolvedDays` | `30` | Auto-purge resolved/ignored DLQ docs after N days |
| `nuxeo.bulk.dlq.retention.openDays` | `0` | Auto-purge open DLQ docs after N days (`0` = never) |
| `nuxeo.bulk.dlq.redact.keyPatterns` | `(?i).*(password\|secret\|token\|apikey\|authorization\|credential).*` | Regex for parameter redaction |
| `nuxeo.bulk.dlq.webhook.url` | `""` | Optional webhook URL for failure notifications |
| `nuxeo.bulk.dlq.webhook.minSeverity` | `HIGH` | Minimum severity triggering webhook (`CRITICAL`, `HIGH`, `MEDIUM`, `LOW`) |

---

## Automation Operations

All UI interactions use standard Nuxeo Automation operations (`/nuxeo/api/v1/automation/<id>`):

- `BulkDLQ.GetStats` — Dashboard KPI counts & top failing action
- `BulkDLQ.GetConfig` — Effective config, active precedence, and per-field conflict metadata
- `BulkDLQ.SaveConfig` — Persist updates to hidden `/BulkActionDLQ/config` (administrators only)
- `BulkDLQ.ResetConfig` — Clear document overrides on `/BulkActionDLQ/config` (administrators only)
- `BulkDLQ.Preview` — Dry-run match count, sample docs, and safety warnings
- `BulkDLQ.Rerun` — Exact or override replay with lineage tracking
- `BulkDLQ.BatchRerun` — Safe batch replay (capped at 25 docs)
- `BulkDLQ.Triage` — Update triage status, severity, assignee, and resolution notes (single or batch)
- `BulkDLQ.RefreshStatus` — Query live `BulkService.getStatus()` for the latest retry command

---

## Installation

### 1. Server & Polymer Web UI (Nuxeo LTS 2023)

```bash
mvn clean verify
nuxeoctl mp-install nuxeo-bulk-action-dlq-package/target/nuxeo-bulk-action-dlq-package-*.zip
```

### 2. Maretha Angular Web UI (`@maretha/webui-sdk` 2.0.0, Angular 22.2)

See [`nuxeo-bulk-action-dlq-web-ui/README.md`](nuxeo-bulk-action-dlq-web-ui/README.md) for the 4-step drop-in integration of `custom/bulk-dlq/` and `provideBulkActionDlq()`.

---

## Building & Testing

```bash
# Build core, web-ui, integration tests, and Marketplace package ZIP
mvn -B clean verify
```

---

## License

Licensed under the [Apache License, Version 2.0](LICENSE).
