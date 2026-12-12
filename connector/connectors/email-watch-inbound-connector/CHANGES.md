# orcheng-email-watch-inbound-connector Change Notes

[中文](./CHANGES.zh-CN.md)

The code in this directory originates from the Camunda Community Hub email-watch inbound connector
project — anything without a specific source note comes from there; parts originating from other
projects are the exception and carry their own separate source notes in their directories:

- Upstream repository: <https://github.com/camunda-community-hub/camunda-8-inbound-connector-email-watch>
- Source commit at import time (last upstream commit included): <https://github.com/camunda-community-hub/camunda-8-inbound-connector-email-watch/commit/18526bd219f640fdb841dfc9aa24808de13e85d9>
- Archived fork of the upstream repository (used as our code archive): <https://github.com/zxuanhong/camunda-8-inbound-connector-email-watch/commit/18526bd219f640fdb841dfc9aa24808de13e85d9>

This directory is an exception to the default source of the parent `connector/` tree (the Camunda
Connectors repository) — see [../../CHANGES.md](../../CHANGES.md).

## Why This Fork

Importing the project into this repository makes day-to-day maintenance and management easier, and
allows us to adapt it to our own engine — adjusting the code to our own needs and adding our own
files — without being constrained by the upstream release cadence.

## Changes in This Repository

1. The full content of the upstream repository root was extracted into this directory and preserved
   as-is at import time (the upstream single-module Maven project: `pom.xml`, `.github/` workflows
   and dependabot configuration, `renovate.json`, `element-templates/`, `img/`, `src/`, `LICENSE`,
   `README.md`); macOS `.DS_Store` files stay untracked via the repository `.gitignore`.
2. The imported Java and JSON sources were reformatted with this repository's Spotless configuration
   (googleJavaFormat / JSON formatting — formatting only, no semantic changes).
3. Follow-up adjustments after import (mirroring the script-connector template): the directory was
   renamed from `camunda-8-inbound-connector-email-watch` to `inbound-connector-email-watch`
   (dropping the `camunda-8-` prefix); pruned to the single-module layout — `.github/` workflows and
   dependabot configuration, `renovate.json`, `pom.xml` and the `src/test/` local runtime scaffolding
   were removed (the module carries no automated tests), keeping `src/main/`, `element-templates/`,
   `img/`, `LICENSE`, `README.md`.
4. The Maven build file was replaced by a Gradle `build.gradle` translated from the `pom.xml`: the
   internal `io.camunda.connector` SDK maps to the local `:connector:connector-sdk:core` project and
   versions resolve via this repository's dependency BOM (`org.eclipse.angus:imap` was pinned there
   for the mail subscription); only dependencies actually referenced by the sources were translated —
   the upstream template leftovers (jackson artifacts, connector-validation, the Maven test stack)
   were dropped.
5. Copyright headers: all Java sources now carry the repository's standard Apache 2.0 header with
   the anyilanxin copyright notice.
6. Restructured per the repository connector-standards spec: the directory was renamed to
   `email-watch-inbound-connector` (direction-suffixed module naming); the implementation packages
   were migrated from the upstream template leftover `io.camunda.connector.inbound.*` to this
   engine's own namespace `com.anyilanxin.kunpeng.connector.emailwatch.*`; the inbound entry class
   moved into the `inbound` direction package and was renamed (`MyConnectorExecutable` →
   `EmailWatchInboundFunction`) and the support classes were renamed and moved out of the direction
   package (`EmailWatchProperties`, `EmailWatchEvent`, `…emailwatch.subscription.*`); the service
   registration follows the new FQCN. The connector type and annotation values are unchanged.

7. Package prefix unified across the connector tree: the implementation package moved from
   `com.anyilanxin.kunpeng.connector.emailwatch` to
   `com.anyilanxin.connector.emailwatch` (directory, SPI service
   file names and contents follow). Copyright lines follow upstream provenance: files whose upstream carries the 2017 camunda line keep it
   with the anyilanxin line appended; community-contributed files without an upstream header carry
   `Copyright camunda-community-hub contributors` first (not camunda Services GmbH code); headerless
   files received the full Apache 2.0 header.

8. Inbound element templates are now generated from annotations instead of being hand-written:
   `EmailWatchInboundFunction` carries `@ElementTemplate` (start/intermediate element types with
   `com.anyilanxin.connector:email-watch-service.*` template ids) and `EmailWatchProperties` became a
   `@TemplateProperty`-annotated record with an `EmailWatchPropertiesWrapper` record for the
   `inbound.*` binding convention (`bindProperties` goes through the wrapper). The connector type is
   now `com.anyilanxin.connector:emailwatchserviceinbound:1`. The generated templates additionally
   provide the standard activation, correlation and output-mapping groups.

## Copyright and License Notes

- The upstream project is licensed under Apache 2.0.
- For newly added files, the applicable license is determined by the license header and copyright
  notice of each file.
