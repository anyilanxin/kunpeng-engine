# kunpeng-script-outbound-connector Change Notes

[中文](./CHANGES.zh-CN.md)

The code in this directory originates from the Camunda Community Hub script-connector project —
anything without a specific source note comes from there; parts originating from other projects are
the exception and carry their own separate source notes in their directories:

- Upstream repository: <https://github.com/camunda-community-hub/script-connector>
- Source commit at import time (last upstream commit included): <https://github.com/camunda-community-hub/script-connector/commit/7acc5cb4ba6c0750f7b366df38f112f30ecf8578>
- Archived fork of the upstream repository (used as our code archive): <https://github.com/zxuanhong/script-connector/commit/7acc5cb4ba6c0750f7b366df38f112f30ecf8578>

This directory is an exception to the default source of the parent `connector/` tree (the Camunda
Connectors repository) — see [../../CHANGES.md](../../CHANGES.md).

## Why This Fork

Importing the project into this repository makes day-to-day maintenance easier, and allows us to modify
and extend it freely — adjusting the code to our own needs and adding our own files — without being
constrained by the upstream release cadence.

## Changes in This Repository

1. The full content of the upstream repository root was extracted into this directory; the upstream
   Maven engineering was preserved as-is at import time (root `pom.xml`, the `connector` and
   `runtime` modules, `.github/` workflows and community files).
2. Follow-up adjustments after import: pruned to the `connector` module only (the `runtime` sample
   application, `.github/` workflows, docker and community files were removed) and flattened to a
   single-module layout (`src/`, `element-templates/` at the directory root); the Maven build files
   were replaced by a Gradle `build.gradle` translated from the module `pom.xml` (internal
   `io.camunda.connector` artifacts map to local `project(...)` references; versions live in this
   repository's dependency BOM). All `pom.xml` files have been removed.
3. Restructured per the repository connector-standards spec: the directory was renamed to
   `script-outbound-connector` (direction-suffixed module naming); the implementation package was
   migrated from `io.camunda.community.connector.script` to this engine's own namespace
   `com.anyilanxin.kunpeng.connector.script`; the outbound entry classes moved into the `outbound`
   direction package and were renamed (`ScriptConnector` → `ScriptOutboundFunction`,
   `ScriptConnectorLegacy` → `ScriptLegacyOutboundFunction`, service registrations follow); the SPI
   service file names follow the new package. The connector type, element-template ids and
   annotation values are unchanged.
4. Element templates are now generated from the `@ElementTemplate` annotations with the repository
   Gradle plugin (`kunpeng.element-template`, task `generateElementTemplates`); the committed
   `element-templates/script-connector.json` was regenerated accordingly and now matches the current
   sources: the `jobTimeout` property was added, the `resultExpression`/`resultVariable`
   descriptions and the `retryBackoff` default (`PT30S`) follow the current code, and the empty
   `metadata.keywords` block is omitted.

5. Package prefix unified across the connector tree: the implementation package moved from
   `com.anyilanxin.kunpeng.connector.script` to
   `com.anyilanxin.connector.script` (directory, SPI service
   file names and contents follow). Copyright lines follow upstream provenance: files whose upstream carries the 2017 camunda line keep it
   with the anyilanxin line appended; community-contributed files without an upstream header carry
   `Copyright camunda-community-hub contributors` first (not camunda Services GmbH code); headerless
   files received the full Apache 2.0 header.

6. The element-template id and connector type moved to the `com.anyilanxin.connector` namespace:
   `SCRIPT_CONNECTOR_ID` is now `com.anyilanxin.connector:script-connector` (type
   `com.anyilanxin.connector:script-connector:1`); the generated template and the `fileNames` mapping follow.

## Copyright and License Notes

- The upstream project is licensed under Apache 2.0.
- For newly added files, the applicable license is determined by the license header and copyright
  notice of each file.
