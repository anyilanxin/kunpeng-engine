English | [简体中文](CHANGELOG.zh-CN.md)

# Changelog

All notable changes to this project are documented in this file. The format follows [Keep a Changelog](https://keepachangelog.com/), and entries follow the repository's commit convention (`feat` / `fix` / `refactor` / `perf`).

## [Unreleased]

### Added
- Inbound-connector lookup queries are now served by the engine itself over the unified read-only query channel (no exporter/external-side data dependency): process-definition paging may execute on any partition (definitions are distributed to all partitions at deploy time - consumers can random-route to spread read load; a cursor pins the page walk to one partition), and two new query types are registered - process-element paging (`process-element-page`, walks the parsed BPMN element tree, including nested subprocess elements and boundary events) and activity-instance paging (`activity-instance-page`, a new activity-definition index column family scans active instances by process definition + element id with a strictly-after cursor). A shared consumer-side `EngineQueryClient` implements the two routing strategies: random partition with cursor pinning, and an outer partition loop over the topology for all-partitions scrolling

- Acting on behalf of another user, for user tasks and process instances:
  - A user task and a process instance each have a delegate user (`delegateUserId`, exported by the sink as `delegate_user_id`): the user who handled the item on behalf of its owner (the assignee or the start user). It is empty when the owner handles it personally
  - The authorization metadata accepts an `actFor` list of user ids the operator acts for. An operator whose `actFor` contains the owner may complete the task or cancel the process instance, and their id is recorded as the delegate user. This only requires the metadata to be carried; it does not depend on authorization being enabled
  - New rpcs and SDK commands to set or clear the delegate user, meant for deployments that have not integrated the authorization system, where the engine cannot tell who handled an item and keeps the delegate user as set by the command: `SetUserTaskDelegate` (`newSetUserTaskDelegateCommand().taskId(id).delegateUserId(id).send()`) and `SetProcessInstanceDelegate` (`newSetProcessInstanceDelegateCommand().processInstanceId(id).delegateUserId(id).send()`). The item must exist and have an owner, the delegate user cannot be the owner, and once authorization is enabled only the owner or an admin may set it
  - New `SetProcessInstanceStartUser` rpc and SDK command, `newSetProcessInstanceStartUserCommand().processInstanceId(id).startUserId(id).send()`, to hand a process instance over to another user (for example when an employee leaves). Only that instance is affected: child instances created afterwards through a call activity inherit the new start user, existing ones keep theirs. Once authorization is enabled only an admin may change the start user
  - The user task and process instance tables of the relational sink gain a `delegate_user_id` column and index in the baseline schema, and a changed start user is now reflected in the exported process instance row; databases created with the previous baseline need to be reset
- Request handling across leader changes:
  - When a broker steps down as leader, in-flight requests fail immediately with `LEADER_STEPPED_DOWN` (the command may already have been applied) instead of waiting for the caller's timeout; new commands received during a leadership transfer are rejected with `NOT_LEADER`
  - The gateway automatically retries only failures where the command is known not to have entered the log (rejected during a leadership transfer, no command handler on the target node, partition leader unresolvable), backing off from 20ms with doubling up to 500ms; timeouts and other failures with an unknown outcome are not retried
  - When a leader crashes or is partitioned, the gateway terminates in-flight requests sent to it as soon as the topology reports a different leader or term for the partition
  - Inter-partition commands are delivered with an acknowledgement: the target partition acknowledges after writing to its log; rejected commands and commands to a node without a receiver are resent with backoff, while acknowledgement timeouts are not resent
  - Write barrier for leadership transfers: the command entry is closed and the engine frozen until quiescent before the handover; it rolls back on timeout or refusal and the old leader keeps serving
- gRPC maps `NOT_LEADER`, `LEADER_STEPPED_DOWN` and requests terminated by the gateway to `UNAVAILABLE`; REST reports the latter as 503

### Changed

- Top-level directories are regrouped by function and Gradle names follow the directory layout: the engine tree moves from `orcheng/` to `engine/`, the distribution module moves from `dist/` to `engine/application/`, and `connector/apps/` is renamed `connector/application/`. Inside the engine tree the execution-engine group becomes `execution/`, its modules are renamed `bpmn-execution`, `dmn-execution` and `script-execution`, and `engine-query` moves up one level. The root project is now `orcheng`; project paths mirror directories (`:orcheng:x:y` is now `:engine:x:y`, `:dist:bootJar` is now `:engine:application:bootJar`, `:connector:apps:*` is now `:connector:application:*`) and IDE module names follow (`orcheng-engine.clients…` is now `orcheng.clients…`). Artifact coordinates, archive names, Java packages and image names are unchanged
- Every in-house XML namespace moves onto the `http://anyilanxin.com/orcheng/schema/<domain>/<version>` scheme, unified with the modeler toolchain: the BPMN extension namespace is now `http://anyilanxin.com/orcheng/schema/bpmn/1.0`, the DMN extension namespace is `http://anyilanxin.com/orcheng/schema/dmn/1.0` (previously a divergent fork-era form on the engine side; it now matches the modeler, so orcheng-prefixed DMN attributes survive the modeler-to-engine round trip), and the modeler marker namespace is `http://anyilanxin.com/orcheng/schema/modeler/1.0`. Demo documents and test resources follow, including the http/https mixups. Standard OMG and bpmn.io namespaces are untouched, and documents carrying the previous in-house namespace forms are no longer recognized. A dead fork-era prefix-registry entry (`schema/1.0/bpmn` mapped to the `camunda` prefix) is removed from `XmlQName`
- The connector element-template schema validator now pins `@orcheng/element-templates-json-schema@2026.12.3` (the 2026.11.1 pin pointed at a version that does not exist under the `@orcheng` scope); the web console's bpmn-js dependency moves to `2026.12.3` accordingly
- The repository is renamed to Orcheng end to end: the Java package root, Maven group and artifact ids, Gradle plugin ids and module paths, the configuration key prefix, the BPMN extension namespace, the engine reserved-variable prefix, client and sink metric names, the Docker image name, the monitoring stack labels and the console's npm package name all switch from the kunpeng spelling to orcheng. The gRPC wire package and service names, the protocol numbering pools and the serialized record formats are unaffected. This is a breaking rename release: deployments must adopt the new coordinates, `orcheng.*` configuration keys and image name, and old BPMN files using the previous extension namespace or in-flight instances carrying `__kunpeng_` reserved variables are not migrated. The web console's bpmn-js dependency and the connector element-template schemas now point at the republished `@orcheng` npm packages (2026.12.2)
- The readme now presents the project under the Orcheng name: the brand lockup (light and dark, English and Chinese) with the naming story and the paired descriptive title lead the page, and the brand assets are published under `docs/brand`; repository coordinates are unchanged until the rename migration completes
- The web console's four business-oversight tables (process definitions, process instances, user tasks, job monitoring) now share the same table presentation as the job-worker management page: one panel per page with the filter row, partition selector and scope tabs in the panel header, a summary strip with a live-snapshot badge, and a full-width footer carrying the row count and cursor paging. The tables previously rendered with the component library's default sizing and no inner frame, which read as a different style from the cluster operations pages; the console's own extension stylesheet is also renamed from the meaningless `extra.css` to `gateway-webapp.css`
- The dispatch center page is now event-driven: every dispatch plan change on either plane (business and admin) broadcasts a lightweight {plane, planId} notification across the cluster, the console pushes it over SSE, and the browser re-queries the dispatch state on receipt (events within 200ms are merged into one query). The page previously refreshed on a 15-second polling loop; a 30-second fallback poll now only covers lost notifications. Admin-plane plans previously produced no notifications at all
- The actor dispatcher module is renamed `kunpeng/scheduler` → `kunpeng/actor/actor-runtime` (package `com.anyilanxin.kunpeng.actor.runtime`); class names are unchanged
- The timer-scheduling framework is extracted into the new module `kunpeng/actor/actor-scheduling`, now shared by the engine and the cluster dispatch subsystem: the two previously held same-origin copies that had drifted apart, so engine-side fixes were missing on the dispatch side. Each side now keeps only its domain adapters (command metadata envelope, metrics implementation, due-date checker, main-actor wiring)
- The cluster dispatch subsystem's scheduling metrics are renamed from the engine's `kunpeng.engine.timers.*` names (which they published without a partition tag, colliding with the engine's own series) to `kunpeng.cluster.timers.*` with a `partition` tag: `queued`, `lag`, `duration`, `dedup.size`
- Increasing the replication factor now re-ranks member election priorities in the plan: existing members keep their relative order at the top, new members follow in descending priority (the order is reversed on odd partition ids), and the target priority is the new replication factor. Previously every added member got priority 1 and all of them campaigned at the same moment when the leader was vacant. Only plans created after this change are affected
- The README titles and the distribution application name now read "Distributed Process Orchestration Engine" (Chinese: 分布式流程编排引擎), previously "Engine for Microservices Orchestration"

### Fixed

- Activated jobs now carry their scope variables. On the stream push path the process/activity scope variables are hydrated into the job record right before the push (after the activation event is committed), and the activate-jobs command returns the full scope-variable set when the request lists no variable names. Previously both paths delivered jobs with an empty variable set, so any worker that binds job variables into a typed input (for example a connector runtime) failed on a missing required field and the job never completed - it just kept being re-delivered until its retries ran out
- The gateway now registers its active-RPC-stream counter with the gRPC server. The counter existed and was already handed to the topology manager, but it was never attached to the server builder, so active connections and gateway load in the web console (and the gateway-load API) were permanently 0
- Spring Boot clients now derive the connection security mode from the `kunpeng.client.grpc-address` scheme when `kunpeng.client.plaintext` is not configured: an `http://` address opens a plaintext channel, an `https://` address (also the fallback when no address is set) keeps TLS, and an explicit `plaintext` property still wins over both. Previously the scheme was ignored and the channel always used TLS unless the flag was set, so a client pointed at a plaintext engine gateway never connected - startup gateway discovery hung until its deadline and failed with `Unable to discover any reachable gateway`
- The web console labels node and partition identifiers by their current meaning: the nodes table column, the node detail drawer, the partition card subtitle, the partition chip tooltip and the partition detail drawer still used the stale "Source / Node Source ID / Agent Source IDs" wording (partly hardcoded in English and never localized), which no longer matched the renamed backend fields; they now read node ordinal, resource id and proxied resource ids, all through i18n in the three console languages
- Dispatch plan execution is now strictly serial: an in-progress acknowledgement (a freeze or transfer still draining) no longer completes the step, and a failed step stays at the head of the execution queue until its delayed retry finishes, so later steps cannot overtake an unfinished freeze. Previously a scaling plan could run the bootstrap data transfer before the source partition was frozen, and a retry succeeding after the resume step left the partition frozen with no step left to unfreeze it
- A freeze dispatch completes immediately when the partition is already frozen and settled (for example a restart recovering the frozen marker) instead of acknowledging in progress forever with no one left to answer; a resume dispatch fails instead of silently succeeding when the partition is not frozen for data surgery, surfacing out-of-order execution for retry instead of masking it
- The distribution launcher now passes command-line arguments through to the application: `--` style arguments (for example `--server.port` or `--spring.config.location`) were silently dropped when starting the jar, so only `-D` system properties took effect
- The default combined form (broker with the embedded gateway) now installs the fatal uncaught-exception handler and the grpc allocator property, like the separated forms. Previously a failing thread in the combined process just died and left the process half-alive
- Cluster dispatch delayed commands: an in-flight dedup entry was never released after processing, so a delayed command whose processing rolled back was never triggered again (the key was considered permanently in-flight). The entry is now released when the processing batch finishes, whether committed or rolled back
- Cluster dispatch delayed-command due-date checking is aligned with the engine checker contract: scanning stops at an in-flight record and keeps its due date instead of skipping it (skipping everything made a rolled-back batch lose its retry scan), a scanned batch keeps a confirmation scan so failures are re-triggered, and a scan failure now fails the scheduling lane so it is rebuilt instead of retrying in place
- The inter-partition command sender is now closed when the partition steps down (it was never closed before)
- Concurrent data-surgery freeze requests share one in-flight future (each used to trigger its own freeze)
- Static `candidateGroups` and `candidateUsers` on a user task are split by comma. They used to go through list evaluation, which cannot handle a plain text value, so the task was never created
- A failed `assignee`, `candidateGroups` or `candidateUsers` expression now raises an incident on the task instead of only logging it. The task stays in `CREATING` (it cannot be assigned, claimed or completed until then) and resolving the incident retries the creation
- When an activity starts terminating (next to job cancellation), or a process instance or user task reaches a terminal state, the incident attached to it is deleted: a `DELETED` event is written, the incident row and the owner mapping are removed, and the export reports the terminal state. Previously such incidents stayed open and could no longer be resolved once the owner row was gone
- Dispatch-center executions in the web console regained their partition association: the partition id of each execution step is now decoded from its plan payload (`PLAN_DATA`) by the gateway and returned with the dispatch query. Previously the page derived partition ids by positionally pairing executions against the target-topology landing sequence, which real plans never satisfy (they contain only topology-diff steps, differing from the landing sequence in both count and order), so the partition badge on the execution pointer particle, the partition ids on execution rows, and the partition inspector's related executions were all missing
- REST aggregation endpoints no longer surface async backend failures as "internal server error: CompletionException": the global exception handler gained a CompletionException branch that unwraps the root cause and maps it by type - broker query/command failures pass through their carried code and message (for example "not found leader" while the leader is not ready), leader changes keep the 503 mapping, and the rest fall back to 500 with the root cause's class name; the full stack trace still goes to the log. Previously such failures always hit the catch-all branch, leaving clients with a meaningless wrapper class name

## [2026.9.0-alpha1] - 2026-10-20

Initial public alpha: a microservices orchestration engine built from scratch — BPMN 2.0 execution, partitioned event logs, Raft replication, gateway/broker separation, no relational database, and sink-based export.

### Added

**Engine & process execution**

- Full engine processing chain: protocol records and the storage layer (structpack key-id self-describing frames, RocksDB persistence)
- Engine-side expression evaluation command chain
- Inter-partition command dispatch with parallel/serial pipelines (cluster dispatch subsystem)
- Startup recovery chain: seed eventlog recovery from the persisted committed position and replay committed events on engine and dispatch startup
- Data surgery phase one: single-copy freeze and drain on both sides with idempotent state migration
- DMN engine and the script engine module
- Resource-level business extended data for deployments

**Job system**

- Distributed job push/pull dispatching: stable-session aggregated subscriptions, competing consumption, broker-side by-type rotation, deadline bookkeeping, and a `/actuator/jobstreams` observability endpoint
- Default stream job worker

**Cluster & messaging**

- Cluster messaging migrated onto Aeron (UDP unicast, three-plane port model), with the business plane on a dedicated port instance plus a node port registry, and short-circuiting of self-addressed messages via Aeron IPC
- Unified SWIM member entities and the metadata channel piggybacking on membership dissemination
- Leader-authoritative metadata reads (mode-based reads on raft partitions, leader-routed read facade, inter-partition commands routed via the unified topology service)
- Cluster messaging observability for dropped broadcasts and unhandled subjects

**Snapshot & bootstrap**

- Cross-partition bootstrap snapshot transfer chain (infoSent state machine, three-layer verification, per-chunk CRC)
- Unified snapshot stores under bootstrap/merge/raft packages with merge result notification and raft snapshots taken first
- Raft snapshot metadata carrying process/sink positions and snapshot time, with real position suppliers wired into snapshot providers

**Journal**

- Journal hardening: segment preallocation via FilePreallocator, CRC32c checksum on the hot path, bounded retry on segment re-creation after leftover files

**Gateway & API**

- Complete gateway REST API with Spring Framework 7 native API versioning (`/api/{version}`), and the embedded gateway as the default form (conditional REST wiring)
- Gateway gRPC port derived from the cluster start-port anchor

**Sink & backpressure**

- Sink export subsystem: RecordSink SPI lifecycle, position acknowledgement and retry
- RDBMS sink: TableName-registry naming, columns aligned to protocol record keys, authoritative `SINK_POSITION` table, sequence-flow instance rows, `tableNameCase`, and auto-DDL table remarks
- Sink-side partition-local query engine (`SinkQueryService`)
- Sink uber-jar packaging and integration guide
- Sink-lag backpressure gate on business command admission

**Observability & docs**

- Monitor stack (Prometheus + Grafana, single six-section dashboard) with a metric-to-panel coverage gate
- Bilingual user guide (startup forms & port model), README overview diagrams, sink integration guide, and the BPMN 2.0.2 specification PDFs

**Ecosystem**

- Connector tree migrated onto the engine and enabled in the build (REST and script connectors out of the box, runtime, element-template generator)
- Client SDK (client-java + Spring Boot starter)

### Changed

- broker-client merged into a single module (core/business/admin) with a unified envelope and SBE transport schema
- Network configuration split into cluster, broker and gateway planes; dist assembly profiles tightened
- RDBMS sink stops pushing positions back to the engine (the authoritative position table takes over)
- structpack id management switched to smallest-free-id allocation (marker ledger removed)
- BPMN element/type enums extracted into bpm-common; DMN engine reworked
- Client SDK packages migrated to `com.anyilanxin.kunpeng`
- cluster-netty removed after the three-framework messaging benchmark settled on Aeron
- Dependency refresh across the BOMs

### Fixed

- Gateway bind/advertise split: wildcard bind by default with an explicitly routable advertised host (fixes "no reachable gateway")
- Shutdown chain: drive TO_INACTIVE layer-by-layer and grant the checker shutdown authority (fixes the JVM crash when timers touched released RocksDB transactions during shutdown)
- Long-poll job fetches no longer misreported as failures when the client deadline fires before the poll window (DEADLINE_EXCEEDED treated as an empty batch)
- `maxJobsActivate` honored in batch activation scans; failed activate probes surfaced; `streamEnabled` kept when worker properties default
- ActorCell post-sleep recheck no longer scans subscriptions unguarded (ticket-delta plus queue recheck); lane pool shutdown runs on the dispatch actor; drain-batch yield no longer starves actor control commands
- SBE decoding of empty variable-length fields (limit must advance even at length 0) and field ordering in the job stream wire codec
- structpack passthrough for zero-declared containers no longer drops data
- Deployment distribution accounting and retry semantics redesigned (ACKs carry partition ids)
- Sink: startup failures logged at error level, resume position clamped to the log tail
- Snapshot schedule config bounds and entry-trigger threshold validation; missing raft partition tolerated in listener step shutdown
- Business-plane addressing: local-node direct reads and bounded re-resolution when the remote is not yet ready
- Missing TIME_OUT case in the JobLifeCycle wire lookup (replay no longer throws out-of-bounds)
