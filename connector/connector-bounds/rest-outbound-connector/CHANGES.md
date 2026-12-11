# kunpeng-rest-outbound-connector Change Notes

[中文](./CHANGES.zh-CN.md)

The code in this directory originates from the Camunda Connectors repository — the default source of
the parent `connector/` tree; see [../../CHANGES.md](../../CHANGES.md) for the import source commit
and the tree-wide follow-up adjustments (license headers, pruning, Gradle build files, directory
renaming). This file carries the notes for local changes in this directory only:

1. Restructured per the repository connector-standards spec: the directory was renamed from `rest`
   to `rest-outbound-connector` (direction-suffixed module naming); the implementation package was
   migrated from `io.camunda.connector.http.rest` to this engine's own namespace
   `com.anyilanxin.kunpeng.connector.rest`; the outbound entry class moved into the `outbound`
   direction package and was renamed (`HttpJsonFunction` → `HttpJsonOutboundFunction`, the test
   classes followed); the service registration follows the new FQCN. The connector type,
   element-template ids and annotation values are unchanged.
2. Element templates are now generated from the `@ElementTemplate` annotations with the repository
   Gradle plugin (`kunpeng.element-template`, task `generateElementTemplates`, hybrid templates and
   version history enabled); `element-templates/http-json-connector.json` and
   `hybrid/http-json-connector-hybrid.json` were regenerated accordingly and now match the current
   http-base sources: `jobTimeout` was added, `storeResponse` was removed, the `resultExpression`
   tooltip/default and the `retryBackoff` default follow the current code, and the property order
   changed with the current generator. The `versioned/` history snapshots are untouched.

3. Package prefix unified across the connector tree: the implementation package moved from
   `com.anyilanxin.kunpeng.connector.rest` to
   `com.anyilanxin.connector.rest` (directory, SPI service
   file names and contents follow). Copyright lines follow upstream provenance: files whose upstream carries the 2017 camunda line keep it
   with the anyilanxin line appended; community-contributed files without an upstream header carry
   `Copyright camunda-community-hub contributors` first (not camunda Services GmbH code); headerless
   files received the full Apache 2.0 header.

4. The element-template id and connector type moved to the `com.anyilanxin.connector` namespace: the
   template id is now `com.anyilanxin.connector:http-json-v2` (hybrid variant suffixed as before) and
   `TYPE` is `com.anyilanxin.connector:http-json:1`; the regenerated templates, the versioned snapshots
   and the README type table follow.

## Copyright and License Notes

- The upstream project is licensed under Apache 2.0. The license headers carry the anyilanxin
  copyright notice appended to the original one; do not modify or remove them.
- For newly added files, the applicable license is determined by the license header and copyright
  notice of each file.
