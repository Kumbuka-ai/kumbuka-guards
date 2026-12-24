<!--
Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
SPDX-License-Identifier: AGPL-3.0-only
This file is part of Kumbuka and is licensed under the GNU Affero
General Public License v3.0 only. See the LICENSE file in the
repository root for the full licence text.
-->
# Catalogue of the probes

The catalogue of the kit by the rules of the service contract
(`code-conventions/service-contract.md` in platform-specs): for every rule,
where the kit stands -- probed, partly probed, to be built, kept by the
service, a start check, or not buildable by the contract's own word --, the
probes that check it, the probes planned where the kit lacks one, and the
profiles the rule binds; then the probes without a rule of the contract, the
planned probes, and the manifest of each profile. The appendix keeps the
catalogue as it grew, by build order: per probe what it reads, its settings,
its departures, the fixture that shows it red and the guards of the services
it merges. A probe is observed red against its planted fixture in `fixtures`
or `fixture-service` on every build of the kit (ADR-0027 C10).

## How to read this catalogue

**The main part is generated.** Its data is
`core/src/main/resources/ai/kumbuka/guards/core/catalogue/rules.tsv` (one row
per rule), `kit-probes.tsv` beside it, and the manifests of the profiles
(`core/src/main/resources/ai/kumbuka/guards/core/profiles/`). `RuleCatalogueTest`
holds the data against the probes the kit builds and against the manifests,
`ProfileManifestTest` holds the manifests closed against the built probes, and
`CatalogueDocumentTest` renders the part between the two markers below and
fails where the document differs from the data. Generated rather than kept by
hand beside a test of agreement, because the data has a second reader -- the
manifests bind the probes in every consuming build -- and two hand-kept copies
of 125 rows would differ in the first change nobody rendered. After a change
of the data:

```
mvn -pl core test -Dtest=CatalogueDocumentTest -Dkumbuka.guards.catalogue.write=true
```

**The rows.** One per rule `C<section>.<n>` of the contract's tables; one per
rule below a table that names a guard, written `C8.7/<case>` (the order of
permission and object rules, the order of permission and process rule, the
members of `data`); and, in the last section, one per rule of another node
the profile `edition` is derived from. The column Guard in the contract is the
guard column at the commit named in the summary, shortened where it is long.

**The status.** A rule is `probed` where the probes named check what the rule
asks; `partial` where a part the rule asks is decidable and no probe checks it,
or where a profile the rule binds binds none of its probes -- the remark names
the part. A probe that checks a neighbouring rule does not make a rule
`probed`. `to-build` names under Planned the probe the kit lacks; `start-check`
is a check the service runs at its start, observed by the named probe;
`service`, `review` and `none-buildable` give their reason in the remark.

**The profiles.** The profiles the rule binds. A probe named in a row is bound
by at least one of them, and a `probed` rule has a bound probe in every one of
them. Which probe runs against which kind of repository stands in the
manifests alone; the column follows them.

**The appendix** keeps the tables of the build orders:

- **Module**: the artefact the probe ships in. The probes of step K2 are in
  `kumbuka-guards-static`, package `ai.kumbuka.guards.statics` and the
  subpackage named in the probe column; the black-box probes of step K3 are in
  `kumbuka-guards-probes`, package `ai.kumbuka.guards.probes.wire` (first
  build order) and `ai.kumbuka.guards.probes.isolation` (second build order);
  the drift probe of step K4 is in `kumbuka-guards-static`, package
  `ai.kumbuka.guards.statics.templates`; the probes of the second build order
  of step K4 are in `kumbuka-guards-static`, packages
  `ai.kumbuka.guards.statics.refusals`, `ai.kumbuka.guards.statics.kit` and
  `ai.kumbuka.guards.statics.packaged`.
- **Settings**: the keys the probe reads under `settings.<Probe>` of the
  profile. A key it does not read is refused. Paths of the module are read from
  `settings.SourceTree` (see README.md).
- **Departures**: whether the profile may declare a departure (`exceptions`),
  and what its target is. Where the contract closes the rule for every service,
  the probe admits none and reports every declared one. A declared departure
  the service no longer makes is reported as well.
- **Fixture**: for a static probe, the case under `fixtures`, package
  `ai.kumbuka.guards.fixtures.<case>`, with its red proof
  `<Probe without the suffix>RedProofTest`; for a black-box probe, the defect
  of the fixture service (`FIXTURE_DEFECT`) in the module `fixture-service`,
  with its red proof `<Probe without the suffix>RedProofIT`.
- **Origin**: the service guards the probe merges, with the services that
  carried them: kumbuka-memory (m), kumbuka-worklist (w) and kumbuka-dispatch
  (d), each under `backend/src/test/java/ai/kumbuka/<service>/` in the
  directory the column names (`architecture/` where it names none).
- **Condition**: whether the probe runs for every repository of its profile or
  only where a condition holds. A conditional probe that does not run is
  aborted with its reason, which Surefire reports as skipped and the harness
  as failed: it never counts as passed (see "Conditional probes" below).

**Names.** Each probe keeps the name of the guard it merges, with the suffix
`Test` replaced by `Probe`. The suffix is the kit's convention (README.md): no
default Surefire pattern matches it, so a probe runs only where a build scans
the artefact for it on purpose, against a profile. Where the services carried
one rule under different names, the probe takes the name the contract gives
its guard or class (`TenancyConfigurationGuardProbe` for worklist's
`TenantConfigurationGuardTest` and dispatch's `TenancyConfigurationRefusalTest`);
where two guards check one rule, they are merged into one probe and the
column Origin names both. The probes of the first build order are neither
merged nor split. The helper
`SourceTree` that all three services carried is the kit helper
`ai.kumbuka.guards.statics.SourceTree`, and no probe.

<!-- generated:catalogue -- rendered by CatalogueDocumentTest from rules.tsv, kit-probes.tsv and the manifests of the profiles; edit those, not this part -->

## Summary

Written against `code-conventions/service-contract.md` at platform-specs `fed916d1df9ddbb2afaa3b3ae9920a5de273a4a9`.

| Status | Rules of the contract | Rules of other nodes | What it means |
|---|---|---|---|
| `probed` | 48 | 0 | One or more probes of the kit check the rule. |
| `partial` | 31 | 1 | The kit checks a part of the rule; the remark names the part it lacks. |
| `to-build` | 32 | 2 | A probe could check the rule and the kit has none; Planned names it. |
| `service` | 1 | 0 | The rule stays with the service; the remark says why. |
| `start-check` | 4 | 0 | A start-up check of the service holds the rule, observed by a probe of the kit where one is named. |
| `none-buildable` | 1 | 0 | The contract itself says no guard is buildable. |
| `review` | 5 | 0 | The contract names a review criterion and no probe is planned: deciding it means reading prose or judging a design. |
| total | 122 | 3 | |

## The rules, by section of the contract

### 1. Layer model and request path

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C1.1 | `probed` | `PackageDirectionProbe`, `EntryPathProbe` |  | service, edition | PackageDirectionTest (direction); EntryPathTest (worklist; to build elsewhere) | Edition: PackageDirectionProbe over the closed module's own classes; the path through VerbSurface is the core's. |
| C1.2 | `probed` | `ValidationPlacementProbe` |  | service, edition | ValidationPlacementTest | Bean Validation constraints as written in the main sources, only in adapter.payload and adapter.mcp. |
| C1.3 | `partial` | `CheckOrderConformanceProbe`, `ScopeIsolationProbe` |  | service, edition | to build: CheckOrderConformanceIT | Probed against an invisible scope: create, change without and with a stale token, stale removal, an undeclared argument, a page size that is no number, an unreadable cursor; a member without a grant. Missing: the vocabulary codes (VALUE_UNDECLARED, PREDICATE_UNKNOWN, SELECTOR_UNDECLARED, SELECTOR_WITHDRAWN) combined with an invisible scope; they need a scope vocabulary in the probe fixture, a further case of CheckOrderConformanceProbe. |
| C1.4 | `to-build` |  | `TransactionBoundaryProbe` | service, edition | TransactionalReadArchitectureTest; to build: clause refusing @Transactional in adapter | TransactionalReadArchitectureProbe, the kit form of the guard the contract names, holds C19.3 and not this rule. To build: no @Transactional on a class or method of adapter, and the public methods of VerbSurface and AdministrationSurface open the transaction. |
| C1.5 | `none-buildable` |  |  | service | none buildable (Open point 1) | Open point 1: an entity does not cross the transaction boundary; no guard proposed. |
| C1.6 | `partial` | `EntryPathProbe`, `VerbSurfaceConformanceProbe`, `SharedClassNamesProbe` | `VerbVocabularyGuardProbe` | service | EntryPathTest; VerbVocabularyGuardTest; VerbSurfaceConformanceTest (worklist, to build elsewhere) | Probed: no class of adapter.mcp reaches AdministrationSurface, the closure of the built routes against both declaration files, AdministrationSurface present where the switch is set (VerbSurfaceConformanceProbe conditional). Missing: VerbVocabularyGuardTest, built in no service (the public methods of VerbSurface are the carried verbs, unchanged). That AdministrationSurface adds no second write logic is no probe. |

### 2. Packages and class names

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C2.1 | `probed` | `PackageStructureProbe` |  | service, edition | PackageStructureTest |  |
| C2.2 | `probed` | `PackageDirectionProbe` |  | service, edition | PackageDirectionTest |  |
| C2.3 | `probed` | `NamingConventionProbe` |  | service, edition | NamingConventionTest |  |
| C2.4 | `partial` | `SharedClassNamesProbe` | `EditionLayerProbe` | service, edition | to build: SharedClassNamesTest | Service: every name of the list present by its simple name (SharedClassNamesProbe). Edition: the names come with the core on the class path and the closed module declares none of them (ee-dispatch SharedClassNamesTest); SharedClassNamesProbe asks for them in the module's own tree and is not bound; to build as EditionLayerProbe. |

### 3. REST surface

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C3.1 | `to-build` |  | `RestRouteFormProbe` | service | to build: RestRouteFormTest (exists in dispatch, generalised) | Base path /api, the three object paths, a colon verb split at the last colon from one enum CustomMethod in adapter.rest; read from the compiled JAX-RS routes. |
| C3.2 | `partial` | `DeclarationAccessProbe`, `HealthAndWhoamiProbe` | `RestRouteFormProbe` | service, edition | RestRouteFormTest (to extend: a scope named declaration or whoami refused before routing) | Probed: the declaration at its one path and at no other, a path below it ADDRESS_MALFORMED, GET /api/whoami answering. Missing: a scope named declaration or whoami refused before routing, and no further literal path. |
| C3.3 | `partial` | `CheckOrderConformanceProbe` | `RestRouteFormProbe` | service, edition | to build: clause in RestRouteFormTest; CheckOrderConformanceIT for the bare method | Probed on the wire: PUT and an undeclared colon verb answer VERB_NOT_CARRIED 405 with Allow and data.accepts. Missing: a colon verb the service declares and does not carry at this address, and the static clause of RestRouteFormTest. |
| C3.4 | `partial` | `ToolNameProbe` |  | service, edition | DeclarationConformanceIT (every service) | Probed in the declaration: every REST name a verb, every identity &lt;service&gt;_&lt;rest name&gt;. That the built routes carry exactly these names is the service's DeclarationConformanceIT (classified b in K3: it holds the service's own surface). |
| C3.5 | `partial` | `VerbSurfaceConformanceProbe` | `RestRouteFormProbe` | service | VerbSurfaceConformanceTest (closure); RestRouteFormTest (admin path form; admin refused as a selector) | Probed: every route in one of the two files, administration routes under /api/{scope}/admin/, verb routes not (conditional on the switch). Missing: admin refused as the name of a selector. |

### 4. MCP adapter

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C4.1 | `partial` | `McpProtocolProbe` | `McpLibraryAbsenceProbe` | service, edition | McpProtocolIT (to build where absent) | Probed: POST /mcp, JSON-RPC 2.0, 2025-06-18, the four methods, a notification answered 202. Missing: hand-written in adapter.mcp.McpAdapter, no MCP library (a static reading of the classes and the dependencies). |
| C4.2 | `probed` | `ToolNameProbe`, `McpProtocolProbe` |  | service, edition | to build: ToolNameTest | ToolNameProbe in the declaration; tools/list the identities of the served declaration in its order (McpProtocolProbe). |
| C4.3 | `partial` | `McpProtocolProbe` | `RouterMcpProtocolProbe` | service, router, edition | to build: McpProtocolIT | Service, edition: an unknown tool and an unknown method answered -32602 with accepts and -32601 (McpProtocolProbe). Router, bound by C4.3 through C26: McpProtocolProbe holds the services' protocol version and declaration and is not bound for the router; its form for the router is to be built. |
| C4.4 | `probed` | `McpProtocolProbe` |  | service, edition | McpProtocolIT |  |
| C4.5 | `probed` | `McpProtocolProbe` |  | service, edition | to build: clause in McpProtocolIT (equals the POM version) | serverInfo.version equal to settings.McpProtocolProbe.version, which the profile takes from the POM. A literal equal to the version passes until the version moves. |
| C4.6 | `to-build` |  | `LocalMcpSwitchProbe` | service | LocalMcpOnIT, LocalMcpOffIT (dispatch) | The MCP adapter switched by @IfBuildProperty kumbuka.local-mcp.enabled, on by default; a static reading of the adapter and the configuration. |
| C4.7 | `probed` | `ToolSchemaProjectionProbe`, `McpProtocolProbe` |  | service, edition | to build: ToolSchemaProjectionTest | ToolSchemaProjectionProbe against the files the build writes; McpProtocolProbe against tools/list of the image. |
| C4.8 | `probed` | `EntryPathProbe` |  | service | EntryPathTest (no class in adapter.mcp calls AdministrationSurface) |  |

### 5. Declaration

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C5.1 | `probed` | `DeclarationAccessProbe` |  | service, edition | to build: DeclarationAccessIT | The transitional paths of memory are declared departures (target GET &lt;path&gt;). |
| C5.2 | `probed` | `DeclarationAccessProbe` |  | service, edition | to build: DeclarationAccessIT |  |
| C5.3 | `partial` | `DeclarationShapeProbe`, `DeclarationAccessProbe`, `TemplateDriftProbe` | `DeclarationVersionProbe` | service, edition | to build: DeclarationShapeTest against a schema held in the test tree | Probed: the members and the entries of reasons against the kit's schema, the version as sha256: and 64 hex digits and stable, the canonical source of RFC 8785 (CanonicalJson) carried unchanged. Missing: the version recomputed from the served document over its canonical form. |
| C5.4 | `probed` | `DeclarationShapeProbe`, `DeclarationAccessProbe` |  | service, edition | DeclarationShapeTest | DeclarationShapeProbe on the file the build writes; DeclarationAccessProbe applies the same check to the served document. |
| C5.5 | `probed` | `DeclarationShapeProbe`, `DeclarationAccessProbe` |  | service, edition | DeclarationShapeTest |  |
| C5.6 | `start-check` | `SurfaceDeclarationGuardProbe` |  | service | DeclarationGuard start-up check, observed by SurfaceDeclarationGuardTest | The start check is the service's surface.DeclarationGuard. SurfaceDeclarationGuardProbe holds the rule over the document the build writes and that the check exists and runs at the start; that it refuses a start is the service's unit test (classified b in K2). |
| C5.7 | `to-build` |  | `AdministrationUndeclaredProbe` | service | review criterion | Decidable from files the kit reads already: no call of administration-surface.tsv is a call of the declaration or of tools/list. |
| C5.8 | `partial` | `DeclarationShapeProbe`, `DeclarationAccessProbe` | `DeliveryRecordProbe` | service, edition | to build: DeclarationShapeTest (member present) | Probed: rule_carrying present at the top level. The delivery record a read of such an object writes is C28.2, to be built. |

### 6. Answers

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C6.1 | `probed` | `AnswerShapeConformanceProbe` |  | service, edition | to build: AnswerShapeConformanceIT |  |
| C6.2 | `probed` | `AnswerShapeConformanceProbe`, `SurfaceHeaderProbe`, `ReadOnlySurfaceHeaderProbe` |  | service, edition | AnswerShapeConformanceIT; to build: SurfaceHeaderIT |  |
| C6.3 | `to-build` |  | `ReceiptProbe` | service | AnswerShapeConformanceIT | Conditional: only where a call holds an object. AnswerShapeConformanceProbe leaves dispatch's receipt out; the probe fixture names no claim yet. |
| C6.4 | `probed` | `AnswerShapeConformanceProbe` |  | service, edition | AnswerShapeConformanceIT |  |
| C6.5 | `to-build` |  | `ProjectionProbe` | service, edition | to build: ProjectionIT | Needs a field the probe fixture hides from one caller and shows another. |

### 7. Serialisation

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C7.1 | `partial` | `PayloadShapeProbe` | `PayloadRecordProbe` | service, edition | to build: PayloadShapeTest (no method in adapter returns Map as an entity) | Probed: no method of an adapter that hands something out returns a Map or a List of maps. Missing: every answer and refusal body a record in adapter.payload with explicit snake_case @JsonProperty names, the protocol's members excepted. |
| C7.2 | `partial` | `SerialisationProbe` | `SerialisationConfigurationProbe` | service, edition | to build: SerialisationIT | Probed on the wire: no member null over both surfaces. Missing: one ObjectMapperCustomizer per service in adapter.payload setting NON_NULL. |
| C7.3 | `partial` | `SerialisationProbe` | `SerialisationConfigurationProbe` | service, edition | SerialisationIT | Probed on the wire: ISO-8601 UTC to the microsecond. Missing: written by the customizer and nowhere else; an instant finer than a microsecond is no observable of the wire (classified d in K3). |
| C7.4 | `partial` | `NullIsAbsentProbe` |  | service, edition | NullIsAbsentIT (today NullArgumentIT, NullArgumentProbeIT, NullIsAbsentIT) | Probed: null against left out at the top level and under fields, on create and change, both surfaces; the instants of the object (created_at, updated_at and every member on _at that holds an RFC 3339 instant in both answers) are no semantics of null and are left out. Missing: inside the maps fields holds (attributes and the like) at every depth, a further case of NullIsAbsentProbe. NullArgumentIT and NullArgumentProbeIT, which the guard column names, are built in no service. |
| C7.5 | `to-build` |  | `BuildShapeProbe` | service, edition | to build: NullAway in the compiler, on every main source set | NullAway runs in the service's compiler, which no probe of the kit can be; the kit can read that the compiler is configured with it on every main source set. |
| C7.6 | `probed` | `VocabularyFormProbe` |  | service | to build: VocabularyFormTest | Every declared fixed value. Values a scope declares through its administration surface are the scope's data and not read. |
| C7.7 | `to-build` |  | `ClearArgumentProbe` | service, edition | to build: ClearArgumentIT |  |
| C7.8 | `partial` | `UnknownArgumentProbe` |  | service, edition | to build: UnknownArgumentIT | Probed: every call, both surfaces, top level and inside fields (not the fields of the listing, a filter with a refusal of its own, C8.7), REST query and body. Missing: the members of list arguments (at every depth), which K3 left out as particular to dispatch. |

### 8. Refusals and exceptions

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C8.1 | `partial` | `RefusalTypeProbe` | `EditionLayerProbe` | service, edition | to build: RefusalTypeTest | Service: RefusalTypeProbe. Edition: an exception type of the closed module is a third type of the composed service; RefusalTypeProbe asks for the core's domain exception in the module's own tree and is not bound; to build as EditionLayerProbe. See Contract gaps (C8.1 for shared code). |
| C8.2 | `probed` | `RefusalCatchProbe` |  | service, edition | to build: RefusalCatchTest |  |
| C8.3 | `partial` | `UnexpectedFailureProbe`, `UnmintedReferenceProbe`, `CheckOrderConformanceProbe`, `MissingGrantProbe`, `LogFacadeAccessProbe` |  | service, edition | to build: UnexpectedFailureIT; LogContentGuardTest; CheckOrderConformanceIT for 404 and 405 | Probed: UNEXPECTED_FAILURE 500 with a fresh data.reference on both surfaces, one ERROR line per reference without stack trace and message, the mint in UnexpectedFailures, a framework 404 and 405 as envelopes, a refused grant never answered as nothing there, no log call taking a Throwable (LogFacadeAccessProbe, with LogFacadeTypeProbe the replacement of LogContentGuardTest under C13.2). Missing: the line naming the exception's class names; a 401, 403 or other framework status handed back unchanged beyond the call without a token. |
| C8.4 | `partial` | `NotFoundIdentityProbe`, `ScopeIsolationProbe` | `PayloadRecordProbe` | service, edition | to build: NotFoundIdentityIT | Probed: NOT_FOUND without data, byte-identical for absent, invisible and unroutable, on both surfaces. Missing: the envelope a record RefusalPayload. |
| C8.5 | `start-check` | `RefusalCatalogueGuardProbe`, `SharedCodeTableProbe` |  | service | RefusalCatalogueGuardTest (to align) | The start check is the service's RefusalCatalogueGuard. RefusalCatalogueGuardProbe holds every constant against the declaration and the check present at the start; SharedCodeTableProbe reads the status of each constant. Not probed: the one exhaustive switch from Reason to RefusalCode. |
| C8.6 | `partial` | `RefusalReasonFormProbe` |  | service, router | RefusalReasonFormTest; subject before state a review criterion | Probed: two segments, no negation first, the closed list of exceptions. Subject before state is a review criterion by the contract's own guard column. |
| C8.7 | `probed` | `SharedCodeTableProbe` |  | service | to build: SharedCodeTableTest against a copy of the table in the test tree | Against the canonical table shared-codes.tsv; the binding every or conditional per row is the kit's choice (Contract gaps: C8.7 against C8.8). The router is left out as K4 decided (Contract gaps: router and C8.7). |
| C8.7/permission-before-object-rules | `probed` | `PermissionBeforeLockProbe`, `PermissionRefusalProbe` |  | service, edition | a case in CheckOrderConformanceIT (locked scope: read permissions only, the permission refusal; write permission, SCOPE_LOCKED) | The rule below the table of C8.7. |
| C8.7/permission-before-process-rule | `to-build` |  | `PermissionBeforeProcessRuleProbe` | service | a case in CheckOrderConformanceIT (to build) | Conditional: only where a service carries process rules (DEC-0054). The rule below the table of C8.7. |
| C8.7/data-members | `probed` | `SharedCodeTableProbe` |  | service | SharedCodeTableTest (to build, against a copy of both tables) | Every member of the service's payload of data on the list data-members.tsv. The guard below the members of data. |
| C8.8 | `probed` | `RefusalCoverageProbe` |  | service | to build: RefusalCoverageTest |  |

### 9. Pages

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C9.1 | `partial` | `ForeignTenantCursorProbe` | `PagingProbe` | service, edition | each service's conformance probe (ADR-0049) | Probed: a cursor of another tenant's scope refused with CURSOR_FOREIGN on both surfaces. Missing: the default 50 and the maximum 200, PAGE_SIZE_REJECTED, sort and direction, and the cursor bound to selector, filter fingerprint, sort and direction. |
| C9.2 | `probed` | `AnswerShapeConformanceProbe` |  | service, edition | to build: clause in AnswerShapeConformanceIT |  |
| C9.3 | `partial` | `SharedClassNamesProbe` |  | service | to build: SharedClassNamesTest | Probed: KeysetClause in repository. The fetch of page_size + 1 is no observable of the wire and no form the static probes read; it stays with review. |

### 10. Transport artefacts

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C10.1 | `partial` | `ConflictTokenProbe`, `ClockUsageProbe` |  | service, edition | to build: ConflictTokenIT (two writes in the same microsecond yield two tokens; a no-op write keeps it) | Probed: the token at microsecond precision, rising over two changes, kept by a change that changes nothing; no column default and no trigger of the database on a token column (ClockUsageProbe). Missing: two writes in one microsecond and a clock set back (classified d in K3: needs a declared test clock). |
| C10.2 | `to-build` |  | `ConcurrentWriteProbe` | service, edition | to build: ConcurrentWriteIT (two writers, one token: exactly one succeeds) | Black-box with two callers in parallel. LockedReadRefreshProbe holds C11.1, not the atomic comparison. |
| C10.3 | `probed` | `ConflictTokenProbe` |  | service, edition | ConflictTokenIT |  |
| C10.4 | `partial` | `IdempotencyProbe` |  | service, edition | to build: IdempotencyIT (including: the object is removed, then the repeat is refused) | Probed: same key and arguments, one key on both surfaces, a spent key with other arguments, another caller's key, a key of 256 characters, a repeat after removal (conditional on a remove in the fixture). Missing: the expiry after 24 hours and the removal of expired keys (classified d in K3: needs a declared test clock); a key on claim. |
| C10.5 | `to-build` |  | `ReceiptProbe` | service | to build: ReceiptIT | Conditional: only where a hold issues a receipt. |
| C10.6 | `to-build` |  | `LeaseProbe` | service | DeclarationConformanceIT | Conditional: only where a call takes a lease; duration ISO-8601 with the default PT30M, read from the declaration. |

### 11. Concurrency

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C11.1 | `probed` | `LockedReadRefreshProbe` |  | service, edition | LockedReadRefreshTest (to spread) |  |
| C11.2 | `to-build` |  | `LeaseProbe` | service | to build: LeaseExpiryIT | Conditional: only where a call takes a lease; a short lease read after its end, nothing written back. |

### 12. Texts

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C12.1 | `probed` | `MessageBundleProbe` |  | service, router, edition | MessageBundleTest |  |
| C12.2 | `probed` | `MessageBundleProbe` |  | service, router, edition | to build: clause in MessageBundleTest |  |
| C12.3 | `probed` | `MessagePlaceholderTypeProbe` |  | service, router, edition | MessagePlaceholderTypeTest | The router carries a placeholder type of its own (ProtocolMethod), which C12.3 does not name: red for the router, material for step R. |
| C12.4 | `probed` | `MessageBundleProbe` |  | service, router, edition | MessageBundleTest |  |
| C12.5 | `probed` | `PositivePhrasingLintProbe` |  | service, router, edition | PositivePhrasingLintTest |  |

### 13. Logging

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C13.1 | `partial` | `LogConfigProbe`, `LogFacadeAccessProbe` | `EditionLayerProbe` | service, router, edition | to build: LogConfigTest; to build: LogFacadeAccessTest | Service, router: the format and the two facades. Edition: the format (LogConfigProbe); the facades are the core's and LogFacadeAccessProbe asks for them in the module's own tree, so it is not bound; that the closed module holds no logger is to be built as EditionLayerProbe. See Contract gaps (C13.1 and the router). |
| C13.2 | `probed` | `LogFacadeTypeProbe`, `LogFacadeAccessProbe` |  | service, router | to build: LogFacadeTypeTest; LogContentGuardTest stays until the log calls are behind the facade | LogContentGuardTest is replaced by LogFacadeTypeProbe and LogFacadeAccessProbe as C13.2 says; it is built in the kit under no name of its own. |
| C13.3 | `partial` | `UnexpectedFailureProbe`, `RequestIdProbe` | `LogLevelProbe` | service, router, edition | review criterion | Probed: the ERROR line of UNEXPECTED_FAILURE, the line a completed write logs. Missing: DEBUG for every refusal, the INFO line naming the verb, the technical address and the scope's id and never the canonical address or the scope's name, WARN, nothing else at ERROR; read from the container's output. |

### 14. Request id

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C14.1 | `to-build` |  | `RouterRequestIdProbe` | router | to build: router RequestIdIT | The router's RequestIdHandlerTest is its present form. |
| C14.2 | `probed` | `RequestIdProbe` |  | service, edition | to build: RequestIdIT |  |
| C14.3 | `to-build` |  | `RouterSurfaceHeaderProbe` | router | to build: router SurfaceHeaderIT | The router's TransportHeaderWireTest is its present form. |
| C14.4 | `probed` | `SurfaceHeaderProbe`, `ReadOnlySurfaceHeaderProbe` |  | service, edition | to build: SurfaceHeaderIT |  |
| C14.5 | `probed` | `SurfaceHeaderProbe` |  | service, edition | to build: SurfaceHeaderIT |  |

### 15. Authentication

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C15.1 | `partial` | `IdentityConfigurationGuardProbe`, `HealthAndWhoamiProbe` | `AuthenticatedResourceProbe` | service, edition | HealthEndpointIT (only /q/health without token) | Probed: principal-claim sub and the audience from &lt;SERVICE&gt;_OIDC_AUDIENCE in the shipped file, health without a token, whoami refused without one. Missing: @Authenticated on every resource, read from the compiled classes. |
| C15.2 | `start-check` | `IdentityConfigurationGuardProbe` |  | service | IdentityConfigurationGuardTest (dispatch, memory, worklist) | The start check is the service's IdentityConfigurationGuard. IdentityConfigurationGuardProbe holds the shipped file and the check present at the start; its refusal cases are the service's unit tests (classified b in K2). |
| C15.3 | `to-build` |  | `TokenRoleReadProbe` | service, edition | review criterion | Static: no read of a roles or groups claim, no configured roles claim, no @RolesAllowed. The kit realm still hands out roles for services that read them today (README, The identities). |
| C15.4 | `partial` | `CheckOrderConformanceProbe`, `DeclarationAccessProbe`, `HealthAndWhoamiProbe` |  | service, edition | review criterion | Probed: a REST call without a token answers 401 with WWW-Authenticate: Bearer and no envelope. Missing: a token the service refuses (expired, another audience) and MCP without a token; ActorClaimProbe, to be built, adds the refused actor tokens. |
| C15.5 | `to-build` |  | `ActorClaimProbe` | service, edition | to build: ActorClaimIT |  |
| C15.6 | `to-build` |  | `ReservedActProbe` | service, edition | to build: ReservedActIT | Conditional: only where a call is reserved for a person acting directly. |

### 16. Health and whoami

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C16.1 | `probed` | `HealthAndWhoamiProbe` |  | service, edition | HealthEndpointIT |  |
| C16.2 | `probed` | `HealthAndWhoamiProbe` |  | service, edition | HealthAndWhoamiIT |  |

### 17. Persistence and native SQL

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C17.1 | `probed` | `PersistenceBoundaryProbe` |  | service, edition | PersistenceBoundaryTest | The tenant converter of the tenancy template is a declared departure (Contract gaps: StringUuidConverter, K4). |
| C17.2 | `probed` | `RawSqlArchitectureProbe` |  | service, edition | RawSqlArchitectureTest (memory form) |  |
| C17.3 | `to-build` |  | `JsonbMappingProbe` | service, edition | review criterion | Static: every JSONB column mapped with @JdbcTypeCode(SqlTypes.JSON), and quarkus.hibernate-orm.mapping.format.global=ignore. |

### 18. Migrations

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C18.1 | `probed` | `MigrationNamingProbe`, `MigrationCallbackWitnessProbe`, `ColdStartProbe` |  | service, edition | MigrationNamingTest (to build, C18.3) | Edition: the migrations of the composed image, black-box. An applied migration that unbinds the tenant in its own text stands as a declared departure of MigrationCallbackWitnessProbe, named by its file (its path relative to the module directory), and admits only the commands that ran without the binding inside it; every other migration is held to the rule (C18.1 as of platform-specs eb6b4fb). An edition module that composes the core's migrations names their location under SourceTree.composedMigrationLines (classpath:db/migration), so that an applied core migration that unbinds the tenant in its own text stands there as a departure with the same reason as in the core, named classpath:&lt;line&gt;/&lt;file&gt;. |
| C18.2 | `to-build` |  | `MigrationCompatibilityProbe` | service, edition | review criterion 9; to build: the migration hygiene workflow of platform in each service; the excluded-range test in infra | The previous image started against the schema the new image migrated, and the migration line read for DROP and RENAME. ColdStartProbe, whose row in the appendix cites C18.2, starts one image twice and does not hold this rule. The excluded-range test stays in infra. |
| C18.3 | `probed` | `MigrationNamingProbe` |  | service | to build: MigrationNamingTest |  |

### 19. Tenancy and transactions

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C19.1 | `probed` | `TemplateDriftProbe` |  | service | to build: TenancyTemplateDriftTest against a checksum list in the test tree |  |
| C19.2 | `start-check` | `TenancyConfigurationGuardProbe` |  | service | TenancyConfigurationGuard | The start check is the service's TenancyConfigurationGuard, a class of the tenancy template, whose refusal cases run once in template-copies. TenancyConfigurationGuardProbe holds the shipped file and the check present at the start. |
| C19.3 | `partial` | `TransactionalReadArchitectureProbe` | `TransactionBoundaryProbe` | service, edition | TransactionalReadArchitectureTest | Probed: the first sentence. Missing: a @TenantBound resource in adapter carries no @Transactional (C1.4). |
| C19.4 | `probed` | `RowLevelSecurityProbe`, `FailClosedProbe`, `TenancyCompletenessProbe`, `ServiceRoleConformanceProbe`, `ServiceRolePrivilegeProbe`, `ServiceRoleAttributeGuardProbe`, `MigratorAttributeProbe`, `MissingGrantProbe`, `MigrationCallbackWitnessProbe`, `ForeignTenantCursorProbe` |  | service, edition | ServiceRoleConformanceIT |  |

### 20. Time

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C20.1 | `probed` | `ClockUsageProbe` |  | service, edition | to build: ClockUsageTest |  |

### 21. Configuration

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C21.1 | `partial` | `TenancyConfigurationGuardProbe`, `IdentityConfigurationGuardProbe` | `ConfigurationFormProbe` | service | review criterion; to build: the deploy gate in infra | Probed: &lt;SERVICE&gt;_TENANT_ID and &lt;SERVICE&gt;_OIDC_AUDIENCE. Missing: &lt;SERVICE&gt;_DB_\* and &lt;SERVICE&gt;_MIGRATOR_\*, the keys &lt;service&gt;.\*, no %dev or %prod profile in the main configuration, secrets from the environment alone. The deploy gate belongs to the deploy path in infra, not to the kit. |
| C21.2 | `review` |  |  | service | review criterion 6 | Reads prose against code; Open point 5: no guard reads prose reliably. |

### 22. Tests

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C22.1 | `probed` | `TestTaxonomyProbe` |  | service, edition | to build: TestTaxonomyTest |  |
| C22.2 | `probed` | `TestTaxonomyProbe` |  | service, edition | TestTaxonomyTest |  |
| C22.3 | `partial` | `TestTaxonomyProbe` | `BuildShapeProbe` | service, edition | TestTaxonomyTest (admits both annotations and a container of the test's own) | Probed: an \*IT is a @QuarkusTest or @QuarkusMainTest with a resource that starts the database, or starts it itself, through every class of the chain that starts it. Missing: postgres:16, the real roles and grants (review criterion 7), Failsafe running every \*IT on verify. |
| C22.4 | `probed` | `RedStateAnnotationProbe` |  | service, edition | RedStateAnnotationTest |  |
| C22.5 | `probed` | `CounterProbeIndependenceProbe` |  | service | to build: CounterProbeIndependenceTest |  |

### 23. Build

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C23.1 | `to-build` |  | `BuildShapeProbe` | service, edition | to build: cross-repo check in the release chain | Per repository: one module backend/, release 21, the Quarkus BOM of the kit's version. The comparison across repositories reads the board (README, The conformance board). |
| C23.2 | `to-build` |  | `BuildShapeProbe` | service, edition | review criterion | Surefire and Failsafe 3.5.0, JaCoCo with prepare-agent, merge and report, read from the POM. |
| C23.3 | `to-build` |  | `SonarExclusionProbe` | service, edition | review criterion | sonar.exclusions holds \*\*/db/migration/\*\* and every further entry carries its reason as a comment on its line. |

### 24. Container

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C24.1 | `to-build` |  | `ContainerImageProbe` | service, edition | review criterion | Read from the Dockerfile. ColdStartProbe, whose row in the appendix cites C24.1, starts the image and does not read its build. |

### 25. Documentation in code

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C25.1 | `to-build` |  | `CopyrightBlockProbe` | service, router, edition | to build: CI grep over every main file and every migration above the repository's baseline | The block of the repository's licence on every file, the migrations up to .github/copyright-baseline exempt. |
| C25.2 | `review` |  |  | service, router, edition | review criterion | A comment that contradicts the code is decided by reading. |

### 26. The router

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C26.1 | `to-build` |  | `BoundDeclarationProbe` | router | to build: router BoundDeclarationTest (every routed scheme bound, none transcribed) | The router's BoundDeclarationTest is its present form. |
| C26.2 | `to-build` |  | `DeclarationRouteProbe` | router | to build: router DeclarationRouteIT |  |
| C26.3 | `to-build` |  | `BoundVersionRecordProbe` | router | to build: router BoundVersionRecordTest with a planted deviation | The router's BoundVersionRecordTest is its present form; the functional smoke stays in the deployment. |

### 27. Complexity

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C27.1 | `review` |  |  | service, router, edition | review criterion | A judgement between two forms. |
| C27.2 | `service` |  |  | service | baseline run (to schedule) | A recorded measurement of each service's Sonar run, with no verdict until thresholds are set from the baseline; it stays with the services' analysis. |

### 28. Audit

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C28.1 | `to-build` |  | `AuditIdentityConformanceProbe` | service, edition | to build: AuditIdentityConformanceTest |  |
| C28.2 | `to-build` |  | `DeliveryRecordProbe` | service, edition | to build: DeliveryRecordIT |  |

### 29. Telemetry

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| C29.1 | `review` |  |  | service | review criterion | No service is required to emit telemetry yet. |
| C29.2 | `to-build` |  | `TelemetryContentGuardProbe` | service, edition | to build: TelemetryContentGuardTest |  |
| C29.3 | `to-build` |  | `TelemetryContentGuardProbe` | service, edition | to build: in TelemetryContentGuardTest |  |
| C29.4 | `review` |  |  | service | review criterion | Holds only where telemetry is switched on. |

### Beyond the contract: what an edition carries

| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |
|---|---|---|---|---|---|---|
| DEC-0060/C11 | `partial` | `EnterpriseCatalogueAbsenceProbe` | `EnterpriseCataloguePresenceProbe` | service, edition | no contract rule; derived for the profiles service and edition | Service: the community code names neither enterprise type; a migration that widens a type check of the store to both types is a declared departure (writing the elements of a checked value as rows is no logic of the enterprise part), the main sources and the texts admit none. Edition, the opposite direction: the enterprise build replaces the type check, the read filter and the additional store with the enterprise parts of the catalogue. |
| DEC-0038/C3 | `to-build` |  | `EditionCompositionProbe` | edition | no contract rule; derived for the profile edition | The closed module consumes exactly one community core at a pinned version and composes no second (C4), without runtime discovery (ADR-0018/C5). ee-dispatch's CompositionIT is its present form. |
| ADR-0018/C6 | `to-build` |  | `LicenceGateProbe` | edition | no contract rule; derived for the profile edition | The dependency licence gate of DEC-0024/C5: no GPL, AGPL or LGPL dependency in the production tree of the closed module. |

## Planned probes

The probes the kit lacks, each with the rules it is planned for. None of them is built yet.

| Planned probe | For the rules |
|---|---|
| `TransactionBoundaryProbe` | C1.4, C19.3 |
| `VerbVocabularyGuardProbe` | C1.6 |
| `EditionLayerProbe` | C2.4, C8.1, C13.1 |
| `RestRouteFormProbe` | C3.1, C3.2, C3.3, C3.5 |
| `McpLibraryAbsenceProbe` | C4.1 |
| `RouterMcpProtocolProbe` | C4.3 |
| `LocalMcpSwitchProbe` | C4.6 |
| `DeclarationVersionProbe` | C5.3 |
| `AdministrationUndeclaredProbe` | C5.7 |
| `DeliveryRecordProbe` | C5.8, C28.2 |
| `ReceiptProbe` | C6.3, C10.5 |
| `ProjectionProbe` | C6.5 |
| `PayloadRecordProbe` | C7.1, C8.4 |
| `SerialisationConfigurationProbe` | C7.2, C7.3 |
| `BuildShapeProbe` | C7.5, C22.3, C23.1, C23.2 |
| `ClearArgumentProbe` | C7.7 |
| `PermissionBeforeProcessRuleProbe` | C8.7/permission-before-process-rule |
| `PagingProbe` | C9.1 |
| `ConcurrentWriteProbe` | C10.2 |
| `LeaseProbe` | C10.6, C11.2 |
| `LogLevelProbe` | C13.3 |
| `RouterRequestIdProbe` | C14.1 |
| `RouterSurfaceHeaderProbe` | C14.3 |
| `AuthenticatedResourceProbe` | C15.1 |
| `TokenRoleReadProbe` | C15.3 |
| `ActorClaimProbe` | C15.5 |
| `ReservedActProbe` | C15.6 |
| `JsonbMappingProbe` | C17.3 |
| `MigrationCompatibilityProbe` | C18.2 |
| `ConfigurationFormProbe` | C21.1 |
| `SonarExclusionProbe` | C23.3 |
| `ContainerImageProbe` | C24.1 |
| `CopyrightBlockProbe` | C25.1 |
| `BoundDeclarationProbe` | C26.1 |
| `DeclarationRouteProbe` | C26.2 |
| `BoundVersionRecordProbe` | C26.3 |
| `AuditIdentityConformanceProbe` | C28.1 |
| `TelemetryContentGuardProbe` | C29.2, C29.3 |
| `EnterpriseCataloguePresenceProbe` | DEC-0060/C11 |
| `EditionCompositionProbe` | DEC-0038/C3 |
| `LicenceGateProbe` | ADR-0018/C6 |

## Probes without a rule of the contract

| Probe of the kit | Node | Why it is no row above |
|---|---|---|
| `CopiedProbeProbe` | ADR-0027/C11 | A guard of the kit itself: no service copies a probe of the kit or changes it. It binds every consumer of the kit, not the shape of a service, so the contract carries no rule for it. |
| `TestScopeProbe` | ADR-0027/C9 | A guard of the kit itself: the kit reaches a repository in test scope alone and stays out of its packaged program. It binds every consumer of the kit, not the shape of a service. |
| `PermissionConformanceProbe` | ADR-0053, DEC-0052 | Every declared method names its one permission, checked over the scope, and the role source of the community edition maps each role to its row: the confirmation ADR-0027 names for the security resolver. The contract cites the check under C8.7 and gives it no rule of its own. |

## The profiles

Each profile binds the probes of its manifest, `core/src/main/resources/ai/kumbuka/guards/core/profiles/<profile>.tsv`, and no other. A probe the profile does not bind is skipped with its reason; a conditional probe runs where its condition holds and is skipped with its reason otherwise. Neither is ever reported as passed.

### `service`: 71 probes

| Probe of the profile | Binding | Condition |
|---|---|---|
| `time.ClockUsageProbe` | every |  |
| `tests.CounterProbeIndependenceProbe` | every |  |
| `declaration.DeclarationShapeProbe` | every |  |
| `layers.LockedReadRefreshProbe` | every |  |
| `logging.LogConfigProbe` | every |  |
| `logging.LogFacadeAccessProbe` | every |  |
| `logging.LogFacadeTypeProbe` | every |  |
| `texts.MessageBundleProbe` | every |  |
| `texts.MessagePlaceholderTypeProbe` | every |  |
| `migrations.MigrationNamingProbe` | every |  |
| `layers.NamingConventionProbe` | every |  |
| `layers.PackageDirectionProbe` | every |  |
| `layers.PackageStructureProbe` | every |  |
| `layers.PayloadShapeProbe` | every |  |
| `layers.PersistenceBoundaryProbe` | every |  |
| `texts.PositivePhrasingLintProbe` | every |  |
| `tests.RedStateAnnotationProbe` | every |  |
| `refusals.RefusalReasonFormProbe` | every |  |
| `tests.TestTaxonomyProbe` | every |  |
| `declaration.ToolNameProbe` | every |  |
| `layers.ValidationPlacementProbe` | every |  |
| `layers.EntryPathProbe` | every |  |
| `layers.SharedClassNamesProbe` | every |  |
| `refusals.RefusalTypeProbe` | every |  |
| `refusals.RefusalCatchProbe` | every |  |
| `refusals.UnmintedReferenceProbe` | every |  |
| `refusals.RefusalCoverageProbe` | every |  |
| `permissions.PermissionConformanceProbe` | every | the role half where settings.PermissionConformanceProbe.roleSource names a role source |
| `tenancy.RawSqlArchitectureProbe` | every |  |
| `tenancy.TransactionalReadArchitectureProbe` | every |  |
| `configuration.TenancyConfigurationGuardProbe` | every |  |
| `configuration.IdentityConfigurationGuardProbe` | every |  |
| `surface.VerbSurfaceConformanceProbe` | conditional | settings.VerbSurfaceConformanceProbe.administrationSurface is true: the service keeps scope vocabulary through an administration surface (C1.6); red, not skipped, where it carries AdministrationSurface without the switch |
| `edition.EnterpriseCatalogueAbsenceProbe` | every |  |
| `declaration.VocabularyFormProbe` | every |  |
| `declaration.ToolSchemaProjectionProbe` | every |  |
| `declaration.SurfaceDeclarationGuardProbe` | every |  |
| `declaration.RefusalCatalogueGuardProbe` | every |  |
| `templates.TemplateDriftProbe` | every |  |
| `refusals.SharedCodeTableProbe` | every |  |
| `kit.CopiedProbeProbe` | every |  |
| `packaged.TestScopeProbe` | every |  |
| `wire.CheckOrderConformanceProbe` | every |  |
| `wire.IdempotencyProbe` | every | the second test, a repeat after the object is gone, where the probe fixture names a remove |
| `wire.NotFoundIdentityProbe` | every |  |
| `wire.NullIsAbsentProbe` | every |  |
| `wire.RequestIdProbe` | every |  |
| `wire.SerialisationProbe` | every |  |
| `wire.McpProtocolProbe` | every |  |
| `wire.ConflictTokenProbe` | every |  |
| `wire.SurfaceHeaderProbe` | every |  |
| `wire.DeclarationAccessProbe` | every |  |
| `wire.HealthAndWhoamiProbe` | every |  |
| `wire.AnswerShapeConformanceProbe` | every |  |
| `wire.UnexpectedFailureProbe` | every |  |
| `wire.UnknownArgumentProbe` | every |  |
| `isolation.ScopeIsolationProbe` | every |  |
| `isolation.ForeignTenantCursorProbe` | every |  |
| `isolation.RowLevelSecurityProbe` | every |  |
| `isolation.FailClosedProbe` | every |  |
| `isolation.TenancyCompletenessProbe` | every |  |
| `isolation.ServiceRoleConformanceProbe` | every |  |
| `isolation.ServiceRolePrivilegeProbe` | every |  |
| `isolation.MissingGrantProbe` | every |  |
| `isolation.ServiceRoleAttributeGuardProbe` | every |  |
| `isolation.MigratorAttributeProbe` | every |  |
| `isolation.ColdStartProbe` | every |  |
| `isolation.MigrationCallbackWitnessProbe` | every |  |
| `isolation.PermissionBeforeLockProbe` | every |  |
| `isolation.ReadOnlySurfaceHeaderProbe` | every |  |
| `isolation.PermissionRefusalProbe` | every |  |

### `router`: 9 probes

| Probe of the profile | Binding | Condition |
|---|---|---|
| `refusals.RefusalReasonFormProbe` | every |  |
| `texts.MessageBundleProbe` | every |  |
| `texts.MessagePlaceholderTypeProbe` | every |  |
| `texts.PositivePhrasingLintProbe` | every |  |
| `logging.LogConfigProbe` | every |  |
| `logging.LogFacadeAccessProbe` | every |  |
| `logging.LogFacadeTypeProbe` | every |  |
| `kit.CopiedProbeProbe` | every |  |
| `packaged.TestScopeProbe` | every |  |

### `edition`: 48 probes

| Probe of the profile | Binding | Condition |
|---|---|---|
| `time.ClockUsageProbe` | every |  |
| `logging.LogConfigProbe` | every |  |
| `layers.NamingConventionProbe` | every |  |
| `layers.PackageStructureProbe` | every |  |
| `tests.RedStateAnnotationProbe` | every |  |
| `tests.TestTaxonomyProbe` | every |  |
| `layers.PackageDirectionProbe` | every |  |
| `layers.PersistenceBoundaryProbe` | every |  |
| `layers.ValidationPlacementProbe` | every |  |
| `layers.PayloadShapeProbe` | every |  |
| `layers.LockedReadRefreshProbe` | every |  |
| `refusals.RefusalCatchProbe` | every |  |
| `tenancy.RawSqlArchitectureProbe` | every |  |
| `tenancy.TransactionalReadArchitectureProbe` | every |  |
| `texts.MessageBundleProbe` | every |  |
| `texts.MessagePlaceholderTypeProbe` | conditional | the module carries a @MessageBundle under its base package: the closed module addresses a text of its own to a caller |
| `texts.PositivePhrasingLintProbe` | conditional | the module carries a @MessageBundle under its base package: the closed module addresses a text of its own to a caller |
| `kit.CopiedProbeProbe` | every |  |
| `packaged.TestScopeProbe` | every |  |
| `wire.CheckOrderConformanceProbe` | every |  |
| `wire.IdempotencyProbe` | every | the second test, a repeat after the object is gone, where the probe fixture names a remove |
| `wire.NotFoundIdentityProbe` | every |  |
| `wire.NullIsAbsentProbe` | every |  |
| `wire.RequestIdProbe` | every |  |
| `wire.SerialisationProbe` | every |  |
| `wire.McpProtocolProbe` | every |  |
| `wire.ConflictTokenProbe` | every |  |
| `wire.SurfaceHeaderProbe` | every |  |
| `wire.DeclarationAccessProbe` | every |  |
| `wire.HealthAndWhoamiProbe` | every |  |
| `wire.AnswerShapeConformanceProbe` | every |  |
| `wire.UnexpectedFailureProbe` | every |  |
| `wire.UnknownArgumentProbe` | every |  |
| `isolation.ScopeIsolationProbe` | every |  |
| `isolation.ForeignTenantCursorProbe` | every |  |
| `isolation.RowLevelSecurityProbe` | every |  |
| `isolation.FailClosedProbe` | every |  |
| `isolation.TenancyCompletenessProbe` | every |  |
| `isolation.ServiceRoleConformanceProbe` | every |  |
| `isolation.ServiceRolePrivilegeProbe` | every |  |
| `isolation.MissingGrantProbe` | every |  |
| `isolation.ServiceRoleAttributeGuardProbe` | every |  |
| `isolation.MigratorAttributeProbe` | every |  |
| `isolation.ColdStartProbe` | every |  |
| `isolation.MigrationCallbackWitnessProbe` | every |  |
| `isolation.PermissionBeforeLockProbe` | every |  |
| `isolation.ReadOnlySurfaceHeaderProbe` | every |  |
| `isolation.PermissionRefusalProbe` | every |  |

<!-- /generated:catalogue -->

## Contract gaps

Where the catalogue meets a place the contract leaves open or contradicts
itself, the kit chooses and says so here. The choice is not a decision of the
contract; each is reported for the contract to settle.

| Rule | What departs | The kit's choice | Why |
|---|---|---|---|
| C8.7 against C8.8 | C8.7 gives every service every code of the table; C8.8 makes a declared code that no path raises a defect. | Every row of the shared code table carries a binding, `every` or `conditional` (step K4). | A service cannot carry a code whose condition it does not have without breaking C8.8. |
| C8.7, `ADDRESS_TRUNCATED` against `VERB_NOT_CARRIED` | A write to a collection address: worklist answers `WRITE_ON_TRUNCATED_ADDRESS`, dispatch `VERB_NOT_CARRIED`. | `ADDRESS_TRUNCATED` is `every` (step K4). | The table names the condition and its code. |
| C26 and C8.7 | C26 binds the router by C8.6 in its list and names "the table of C8.7" for its own codes in its preamble. | The router is not bound by `SharedCodeTableProbe`; C8.7 binds `service` alone (step K4; manifest `router`). | Kept from step K4; the contract has to say which of the two it means. |
| C8.1 for shared code | The canonical sources cannot refuse with `<Service>Exception`; a closed module that adds an exception type adds a third refusal type to the composed service. | `PageRequest`, `SortKey`, `PageCursor` stay the service's (step K4); C8.1 is `partial` for `edition`, planned `EditionLayerProbe`. | C8.1 names two types per service and says nothing of shared or composed code. |
| C13.2 against C2.4 | C13.2 builds `TechnicalAddress`, `ScopeId`, `Status` from the service's types; a canonical type would take a caller's value. | Not canonical (step K4). | The typed factory is the hardness C13.2 asks. |
| C17.1 against C19.1 | C17.1 does not name the tenant converter `StringUuidConverter`, a class of the tenancy template outside `domain`. | A declared departure from `PersistenceBoundaryProbe` in every service that carries the copies (step K4). | C19.1 makes the class part of the template. |
| C13.1 and the router (new) | C26 binds the router by C13 as a component; C13.1 names two facades, one of them `tenancy.TenancyLog`, and the router has no tenancy. | `LogFacadeAccessProbe` is bound for the router as the rule stands; it is red there until the contract or the router moves. | The contract is the yardstick; the red is material for step R. |
| C4.3 and the router (new) | C26 binds the router by C4.3 alone of section 4; the router speaks another MCP revision than C4.1 fixes for a service. | `McpProtocolProbe` is not bound for the router; C4.3 is `partial`, planned `RouterMcpProtocolProbe`. | The service probe holds C4.1 to C4.5 together and cannot be narrowed to C4.3 without a probe of its own. |
| C2 and C22 for the router (new) | C26 does not name sections 2, 20 and 22 for the router, which carries its own package, naming and test guards. | Not bound for the router; the router's `PackageStructureTest` and `NamingConventionTest` stay the router's. | The contract binds the router by the sections C26 lists. |
| Edition and the contract (new) | The contract binds "every platform service" and says nothing of an enterprise edition repository. | The profile `edition` binds the static probes whose rule holds for the code the closed module carries, and every black-box probe against the composed image (ADR-0018/C9); rules of DEC-0038, ADR-0018 and DEC-0060 stand in the last section. | ADR-0018/C9 asks that the open code embedded in the composed product be verified. |
| C18.2 and C24.1 (catalogue correction) | The appendix row of `isolation.ColdStartProbe` (step K3) cites C18.2 and C24.1. | Neither rule counts `ColdStartProbe` among its probes; both are `to-build`. | Starting one image twice holds neither N-1 compatibility nor the shape of the container build. |
| C9.1 against C1.3 (new) | C9.1 binds a cursor to the technical identity of its scope; C1.3 decides the paging codes, `CURSOR_FOREIGN` among them, without knowing the scope. | The skeleton binds its cursor to the tenant, the name of the scope, the sort and the direction, and decides `CURSOR_FOREIGN` before the scope's visibility, as `fixture-service` does (second build order of step K5). | A binding to the technical identity can only be read once the scope has resolved, after the codes C1.3 has answered first. |
| C8.5 and C13.2 (new) | C8.5 gives each constant of `RefusalCode` its HTTP status; C13.2 admits the reason code in a log line, and `LogFacadeTypeProbe` admits no enum that carries a value in an instance field. | The skeleton answers the status of a code by one exhaustive switch, so the constants carry no value (second build order of step K5). | Both rules hold; a status held in a field would bar the catalogue from a log line. |
| C24.1 and the black-box probes (new) | C24.1 asks for a multi-stage build with a Maven stage; the black-box probes build the image from the application the service's build packed. | The skeleton carries the runtime stage alone, `src/main/docker/Dockerfile` over `target/quarkus-app`, as `fixture-service` does (second build order of step K5). | A Maven stage inside the image build would fetch the kit from the organisation's registry; C24.1 is a review criterion. |

## Still to come

Step K5 is complete. Its first build order gave the catalogue by the rules of
the contract with its data and its test, the profiles as manifests that bind
each probe for each kind of repository, and the conformance board; its second
build order gave the service skeleton in the module `skeleton`, with the
module `skeleton-proof`, which builds a service written from it in every
build. The release 0.1.0 is out; the services take the kit in at its patch
release 0.1.1, whose copies of the canonical sources compile under NullAway,
whose kit realms put the alias of their tenant into every access token as the
string claim `organization`, and whose new placeholders `{organization.a}` and
`{organization.b}` let an edition's probe fixture map those aliases to
`{tenant.a}` and `{tenant.b}`; no probe reads the claim. The patch release
0.1.2 binds four probes of the profile `edition` to what the closed module
carries (see "Conditional probes" below); a service and the router see no
change. The patch release 0.1.3 gives the canonical source `CanonicalJson` a
member check without empty blocks, with the same output and the same
refusals, and holds every canonical source free of an empty statement block,
an empty lambda body included, with a new test of the kit (`CanonicalSourcesTest`); a service takes the copy
in with `TemplateSync`. The patch release 0.1.4 lets the helper `write_copy`
of `RowLevelSecurityProbe` and `FailClosedProbe` leave generated columns out of
the copy it writes, so the policy and not PostgreSQL's `428C9` answers it, and
has `UnexpectedFailureProbe` read the declaration before it stops the
database; the checks of both are unchanged. The patch release 0.1.5 has
`TestTaxonomyProbe` follow the start of the database through every class of
the chain, lets the probe fixture name under `assigned` the members the
service assigns to each object, which `NullIsAbsentProbe` leaves out of its
comparison, and has `UnknownArgumentProbe` leave out the case inside the
`fields` of the listing, a filter with a refusal of its own (C8.7). The patch
release 0.1.6 lets `EnterpriseCatalogueAbsenceProbe` admit a declared
departure for a file of the migration lines, named by its path relative to the
module directory, where the community store widens a type check to the
enterprise types, and keeps the main sources and the texts closed. The patch
release 0.1.7 has the canonical source `TenantRequestFilter` throw a
`WebApplicationException` of the resolver unchanged and, on any other
`RuntimeException` of the resolver, bind nothing and let the request run on;
an `Error` is not caught. The next access to the tenant asks the resolver
again: a failure there reaches the adapter's path and is answered as an
unexpected failure (C8.3), a tenant it answers is the one the call runs
under; a resolver that refuses a request throws a
`WebApplicationException`, and a service takes the copy in with
`TemplateSync`. It has `NullIsAbsentProbe` leave out of its comparison every
member on `_at` whose value is an RFC 3339 instant in both answers, and lets
`MigrationCallbackWitnessProbe` admit a declared departure for an applied
migration that unbinds the tenant in its own text, named by its path relative
to the module directory, for the commands that ran without the binding inside
it alone (C18.1). The
planned probes above are built in later orders; the guard column of the
contract is switched to the classes of this catalogue by the concept side.

# Appendix: the probes by build order

## Probes of the first build order of step K2

| Probe | Contract rule | What it checks | Settings | Departures | Fixture | Origin |
|---|---|---|---|---|---|---|
| `time.ClockUsageProbe` | C20.1 (with C10.1) | In the compiled production classes, no `now()` of a `java.time` type without a `Clock`, no `System.currentTimeMillis()`, `new Date()` or `Calendar.getInstance`, no system clock outside the producer; calls and method references alike. In the migrations, replayed per line in Flyway's order, no column default and no trigger that sets a token column to a time of the database. | `tokenColumns` (required, `table.column`, …; for `edition` only where the module carries a migration line), `producer` (default `domain.ServiceClock`), `schema` (default `quarkus.flyway.default-schema`, else the service name) | yes: a class (fully qualified), or `table.column default`, `table.column trigger <name>` | `clock` | `ClockUsageTest` m, w, d |
| `tests.CounterProbeIndependenceProbe` | C22.5 | A class of the test tree marked as a counter-probe imports no type the main tree declares, names none by its qualified name and uses none of its own package. | `marker` (default `CounterProbe`), `minimumProbes` (default 1) | yes: the counter-probe (fully qualified) | `counterprobe` | `CounterProbeIndependenceTest` m, w, d |
| `declaration.DeclarationShapeProbe` | C5.3, C5.4, C5.5, C5.8 | The declaration the build writes (`target/declaration.json`) against the kit's schema `declaration-shape.schema.json`: every level closed, `shape_version` `"3"`, `rule_carrying` present, reasons with `message_pattern`, `messages`, `remedy`; beyond the schema no `null` member, a default in its own type, `value_descriptions` naming the values in order, selector values with hyphens, `message_pattern` equal to the first template. The top level admits `permissions` and `value_forms` in their form where a build names them: a list of at least one permission name, and a list of at least one object with exactly `form` (an object) and `description`. The check is public as `DeclarationShape.violations` for a black-box probe. | `SourceTree.declaration` | no: one shape for every service (C5.5) | `declaration` | `DeclarationShapeTest` m, w, d, and the three schemas `contract/declaration-shape.schema.json` |
| `layers.LockedReadRefreshProbe` | C11.1 | Every method in `repository` and its subpackages that takes a row lock (pessimistic mode, `setLockMode`, `FOR UPDATE`/`SHARE`) refreshes under the lock, itself or through a method of its class. | `refreshCalls` (default `underLock`), `minimumLocking` (default 1) | yes: `Class#method` | `lockedread` | `LockedReadRefreshTest` m, w, d |
| `logging.LogConfigProbe` | C13.1, C13.2 | `quarkus.log.console.format` is set, and every log format key of the main configuration, in any profile, is `%d{HH:mm:ss} %-5p [%c{2.}] (%t) [%X{request_id}] %s%n`. | `SourceTree.configuration` | no: one format (C13.1) | `logconfig` | `LogConfigTest` m, w, d (identical) |
| `logging.LogFacadeAccessProbe` | C13.1, C13.2 | Only `surface.PlatformLog` and `tenancy.TenancyLog` hold or call a logger, both are found writing through one, nothing writes to `System.out`/`err` or prints a stack trace, and no log call takes a `Throwable`. | none | yes: the class (fully qualified, top level) | `logaccess` | `LogFacadeAccessTest` m, w, d |
| `logging.LogFacadeTypeProbe` | C13.2 | Every parameter of the two facades is one of the types C13.2 names; each of them is a final class or an enum without instance values, no record, without a public constructor or a public factory from a text, number, uuid, duration or a container of one. | `reasonTypes` (default `Reason, RefusalCode`), `problemTypes` (default `StartProblem`) | yes: `Facade.method(type)` or the type | `logtype` | `LogFacadeTypeTest` m, w, d |
| `texts.MessageBundleProbe` | C12.1, C12.2, C12.4 | Every bundle method carries `@Message` without a value; the file's keys are exactly the methods; every bundle is a kind of C12.2 under its file name (`StoredTexts` in `domain`); no `@Localized` bundle and no locale file; no prose literal in the main sources outside a log call, `Objects.requireNonNull` or a developer exception; `repository` and `tenancy` reach no caller. | `messages` (default `messages`) | yes: the class (fully qualified) or a bundle file name | `bundles` | `MessageBundleTest` m, w, d |
| `texts.MessagePlaceholderTypeProbe` | C12.3 | Every bundle method returns `String`; every placeholder is `ArgumentName`, `ArgumentPath`, `VerbName`, `ReasonCode` or `Bound` of the service's `surface` package, or a `List` of one; none of them has a public constructor or a public factory from a text. | none | yes: `Bundle.method` or the type | `placeholders` | `MessagePlaceholderTypeTest` m, w, d |
| `migrations.MigrationNamingProbe` | C18.1, C18.3 | Every file of every migration line is `V<n>__<snake_case>.sql` or `V<n>_<m>__…`; `tenancy.TenantMigrationCallback` reads `BEFORE_EACH_MIGRATE` and is registered in `quarkus.flyway.callbacks`; the index and constraint names that stand after the replay of each line (renames, drops and dropped columns followed) are `idx_`, `uq_`, `ck_`, `fk_<table>_<target>`. | `schema`; the lines are `SourceTree.migrationLines` (default: `quarkus.flyway.locations`) | yes: the file name, the standing name, or `<callback> registration` | `migrations` | `MigrationNamingTest` m, w, d |
| `layers.NamingConventionProbe` | C2.3 | Every named production class, nested ones included, carries a regulated suffix only in its package (`Resource`, `Adapter`, `Payload`, `Surface`, `Service`, `View`, `Repository`, `Directory`); no `Store`; an entity lives in `domain` and carries none of the suffixes. | none | yes: the class (fully qualified) | `naming` | `NamingConventionTest` m, w, d |
| `layers.PackageDirectionProbe` | C2.2 (with C1.1) | The package graph of the compiled classes has no cycle of any length but `domain` with `repository` alone; `tenancy` depends on no package of its service; `surface` on no adapter. | none | yes: a cycle as `a <-> b <-> c`, an edge as `from -> to` | `direction` | `PackageDirectionTest` m, w, d |
| `layers.PackageStructureProbe` | C2.1 | Every production class sits in one of the eight packages; none sits directly in the base package. | none | yes: the package relative to the base package, `(base package)` | `structure` | `PackageStructureTest` m, w, d |
| `layers.PayloadShapeProbe` | C7.1 | No method of an adapter class that hands something out (resource method, public, protected) returns a `Map` or a `List` of maps. | none | yes: `Class.method` | `payload` | `PayloadShapeTest` m, w, d |
| `layers.PersistenceBoundaryProbe` | C17.1 | The JPA access API (entity manager, queries, lock and flush modes, criteria, exceptions) only in `repository` and the two tenancy classes C17.1 names; every other `jakarta.persistence` type only in `domain`; Panache nowhere. | none | yes: the class (fully qualified, top level) | `persistence` | `PersistenceBoundaryTest` m, w, d |
| `texts.PositivePhrasingLintProbe` | C12.5 | The instructing bundle files the service has (`remedy`, `next`, `tool`, `argument`, `value`, `protocol`) carry none of the words of DEC-0043 R21; more texts are read than the floor. | `floor` (required; for `edition` only where the module carries a bundle); `MessageBundleProbe.messages` | no: the lint keeps no list of exceptions | `phrasing` | `PositivePhrasingLintTest` m, w, d |
| `tests.RedStateAnnotationProbe` | C22.4 | Every gate of the test tree (a class with tests in a gate package or with a gate word in its name) carries an assertion whose description holds the marker. | `gatePackages` (default `architecture`), `gateWords` (default `Architecture, Guard`), `marker` (default `RED STATE`), `minimumGates` (default 1) | yes: the gate (fully qualified) | `redstate` | `RedStateAnnotationTest` m, w, d |
| `refusals.RefusalReasonFormProbe` | C8.6 | Every code of the `Reason` enums of the exception types, of an exception's `reason()`, and of `surface.RefusalCode` (which must exist) is upper case, at least two segments, its first none of `NOT`, `NOTHING`, `NO`, `NONE`, `ALREADY`; `NOT_FOUND` and `UNEXPECTED_FAILURE` are the closed exceptions. | none | no: the list of exceptions is closed (C8.6) | `refusals` | `RefusalReasonFormTest` m, w, d |
| `tests.TestTaxonomyProbe` | C22.1, C22.2, C22.3 | Every test class (with its nested classes) carries `Test`, `ModuleTest` or `IT`; a `*Test` has no Mockito, no container, no injection; a `*ModuleTest` no container; an `*IT` is a `@QuarkusTest`/`@QuarkusMainTest` with a test resource that starts the database, or starts the database itself; a class starts the database where it creates a `PostgreSQLContainer` or calls `start` or a constructor of a class that does, through every class of the chain. | `minimumTestClasses` (default 1) | yes: the test class (fully qualified) | `taxonomy` | `TestTaxonomyTest` m, w, d |
| `declaration.ToolNameProbe` | C4.2 | In the declaration the build writes, every REST name is a verb, every identity and call is `<service>_<rest name>`; the tool list of the service equals the identities, each once; where a catalogue is set, both equal it. | `toolNames` (default `adapter.mcp.McpTools#names`), `catalogue`; `SourceTree.declaration` | yes: the identity or tool name | `toolname` | `ToolNameTest` m, w, d |
| `layers.ValidationPlacementProbe` | C1.2 (with C1.3) | Bean Validation constraints, as written in the main sources, only in `adapter.payload` and `adapter.mcp`; none whose arguments name a scope, selector, vocabulary, term or axis. | none | yes: the class (fully qualified) | `validation` | `ValidationPlacementTest` m, w, d |

## Probes of the second build order of step K2

| Probe | Contract rule | What it checks | Settings | Departures | Condition | Fixture | Origin |
|---|---|---|---|---|---|---|---|
| `layers.EntryPathProbe` | C1.1, C1.6, C4.8 | No class of `surface` but `VerbSurface` and `AdministrationSurface` makes a call (depends on a `domain` class named `…Service` or on an entry class); no adapter depends on such a class; no class of `adapter.mcp` depends on `AdministrationSurface`; `VerbSurface` is present. Read from the compiled dependencies, nested classes as their top-level class. | none | yes: `surface.X`, `adapter.….Y -> surface.X` | none | `entrypath` | `EntryPathTest` w, d (w's three statements) |
| `layers.SharedClassNamesProbe` | C2.4, C9.3 | Every class of C2.4 and the tenancy template of C19.1 is present by its simple name, nested classes included; `AdministrationSurface` where the profile keeps scope vocabulary; `KeysetClause` in `repository`. | reads `VerbSurfaceConformanceProbe.administrationSurface` | yes: the simple class name | `AdministrationSurface` only with the switch | `sharedclasses` | `SharedClassNamesTest` d |
| `refusals.RefusalTypeProbe` | C8.1 | Exactly two exception types exist in the main tree: `domain.<Service>Exception` (the service name in upper camel case) with its nested enum `Reason`, and `surface.SurfaceException`; every other type assignable to `Throwable`, nested ones included, is a third. | none | yes: the class (fully qualified) | none | `refusaltype` | `RefusalTypeTest` d |
| `refusals.RefusalCatchProbe` | C8.2 | No catch clause outside `adapter.rest.RefusalMapper` and `adapter.mcp.McpAdapter` names `<Service>Exception`, `SurfaceException`, `RuntimeException`, `Exception` or `Throwable`; multi-catch read type by type; comments and literals left out. | none | yes: the class (fully qualified, top level); the tenancy aspect is a declared departure, not a granted one | none | `refusalcatch` | `RefusalCatchTest` d |
| `refusals.UnmintedReferenceProbe` | C8.3 | `surface.UnexpectedFailures` exists and draws the reference itself (`UUID.randomUUID`); every bare factory of the envelope the profile names is called by the mint and by no class but the mint and its own. | `bareFactories` (`Class#method`, default none) | no: C8.3 holds for every service | none | `unminted` | `UnmintedReferenceTest` d |
| `refusals.RefusalCoverageProbe` | C8.8 | Every constant of `surface.RefusalCode` is raised by the marked test (read by the profile's pattern) or registered with the test that raises it; a registered code the marked test raises, a registered test that does not name its code, and a registered code the service does not declare are reported. | `marked`, `marker`, `raised` (required), `elsewhere` (`CODE=path`), `minimumRaised` (default 1) | yes: the code no call raises, with its reason (REA-0010 D45) | none | `refusalcoverage` | `RefusalCoverageTest` m, d |
| `permissions.PermissionConformanceProbe` | ADR-0053, DEC-0052, DEC-0054 (contract: "permission before object rules", under C8.7) | Gate half: every public method of the profile's gates carries `@PermissionsAllowed` with exactly one permission (`name:action` names `name`), the permission of its row, a permission of the service, checked as `ScopePermission` over the scope parameter; every row has its method. Role half: the role source grants each role of the table exactly its row, every role of `rolesWithoutPermission` nothing, and maps no other role. | `gates`, `catalogue` (`Gate.method=permission`, required), `scopeParameter` (default `scope`), `roleSource`, `roles` (`role=permission …; …`), `rolesWithoutPermission` | gate half yes: `Gate.method`, `Gate.method scope`; role half no | role half only with `roleSource` | `permissions` | `PermissionConformanceTest` d; `FacadeConformanceTest` m, w (merged: the same rule over the class every call passes); `PermissionCatalogueTest` m, w (role half) |
| `tenancy.RawSqlArchitectureProbe` | C17.2 (with C17.1, C19.4) | Raw SQL (`createNativeQuery`, `getConnection`, `createStatement`, `prepareStatement`) runs in a class bound by `tenancy.TenantBound` (class or method, read from the compiled class); native SQL lives in `repository` or the two tenancy classes of C17.1, which need no binding; every class with native statements is declared with its count and reason. | none | yes: `<class> native <count>` (the reason of C17.2), `<class> outside repository`, `<class> unbound` | none | `rawsql` | `RawSqlArchitectureTest` m, w, d (`tenancy/`) |
| `tenancy.TransactionalReadArchitectureProbe` | C19.3 | Every public instance method of a `tenancy.TenantBound` class that declares an `EntityManager` field carries `jakarta.transaction.Transactional`, on itself or the class. | `minimumClasses` (default 1) | yes: `<class>.<method>` | none | `txread` | `TransactionalReadArchitectureTest` m, w, d (`tenancy/`) |
| `configuration.TenancyConfigurationGuardProbe` | C19.2 (with C19.1) | Every assignment of a key of `keys` the main configuration carries, in any profile, is nothing but `${<VARIABLE>}` (no value, no default, no sentinel); a key the file does not assign is no finding, since C19.2 asks for no value and no default there; the file names the variable; `tenancy.TenancyConfigurationGuard` exists and runs at the start (`@Observes StartupEvent` or `@Startup`). | `keys` (default `<service>.tenant-id`) | no: C19.2 holds for every service | none | `tenancyconfig` | `TenancyConfigurationGuardTest` m, `TenantConfigurationGuardTest` w, `TenancyConfigurationRefusalTest` d (`tenancy/`; the shipped-file half) |
| `configuration.IdentityConfigurationGuardProbe` | C15.1, C15.2 | `quarkus.oidc.token.principal-claim` is `sub` in every profile; `quarkus.oidc.token.audience` is set from `<SERVICE>_OIDC_AUDIENCE`; `surface.IdentityConfigurationGuard` exists and runs at the start. | none | no: C15.2 holds for every service | none | `identityconfig` | `IdentityConfigurationGuardTest` m, w, d (`surface/`; the shipped-file half) |
| `surface.VerbSurfaceConformanceProbe` | C1.6, C3.5 | Closure and coverage: every JAX-RS route of the compiled classes is a route of `verb-surface.tsv` (rows of `routeClasses`) or `administration-surface.tsv`, and every declared route is built; administration routes under `/api/{scope}/admin/`, verb routes not; `AdministrationSurface` present. | `administrationSurface` (the switch), `verbSurface`, `administrationDeclaration` (defaults `src/test/resources/…`), `routeClasses` (default `binding, extension`), `minimumRoutes` (default 1) | no: the contract closes the routes against both files | only with `administrationSurface: true`; red, not skipped, where the service carries `AdministrationSurface` without the switch | `verbsurface` | `VerbSurfaceConformanceTest` w (`surface/`; the static closure of both files) |
| `edition.EnterpriseCatalogueAbsenceProbe` | DEC-0060/C11 (with C1; ADR-0018/C12) | The community code names neither enterprise type of the control field catalogue: no Java literal `"record"`/`"versioned_ref"` and no `versioned_ref` at all, no SQL literal in the migration lines, no type named in a bundle text (`argument`/`value` texts, and entries that list the types by naming `secret_ref`; "on record" is prose). The target of a migration is its path relative to the module directory, that of a source or a text its file name. | `MessageBundleProbe.messages` | for a migration only: the path relative to the module directory (`src/main/resources/db/store/V11__records_structure.sql`), where it widens a type check of the store to the types (C11: writing the elements of a checked value as rows is no logic of the enterprise part); admissible where the target ends in `.sql` and lies under a migration line; a bare file name is that target only for a migration directly in the module directory under `module:.`, and otherwise meets no finding (stale) or lies under no line (not admissible); a departure for a main source or a text is reported as not admissible, one without a finding as stale | bound by the profile `service` alone (manifests); not bound for `edition` and `router` | `edition` | `EnterpriseCatalogueAbsenceTest` d |
| `declaration.VocabularyFormProbe` | C7.6 | Every `values` entry of every argument of the declaration the build writes, the members of `items` at every depth and a textual `default` of such an argument, is `[a-z0-9]+(-[a-z0-9]+)*`; for the arguments of `namingMembers` the member form or a member path (`fields.<name>`). | `namingMembers` (default `sort`), `minimumValues` (default 1); `SourceTree.declaration` | yes: `<call> <argument>: '<value>'` | none | `vocabulary` | `VocabularyFormTest` m, d |
| `declaration.ToolSchemaProjectionProbe` | C4.7 | For every argument with `values`, the tool named by the call's identity carries the property (top level, or under `fields` by `placement`); where it enumerates (`enum`, or `items.enum`), it enumerates exactly the declared values; a call without a tool is reported. Public as `omissions` for a black-box probe. | `SourceTree.declaration`, `SourceTree.tools` (default `target/tools.json`) | no: C4.7 holds for every service | none | `toolschema` | `ToolSchemaProjectionTest` w, d |
| `declaration.SurfaceDeclarationGuardProbe` | C5.6 | The declaration the build writes has distinct call names, a description for every call and argument, no call description over the budget, every refusal declared under `reasons`; `surface.DeclarationGuard` exists and runs at the start. | `descriptionBudget` (default 500); `SourceTree.declaration` | no: C5.6 holds for every service | none | `surfacedecl` | `SurfaceDeclarationGuardTest` m, w, d (`surface/`; the rule over the served document) |
| `declaration.RefusalCatalogueGuardProbe` | C8.5 | Every constant of `surface.RefusalCode` has a reason in the declaration with a `message_pattern`, at least one message, no blank template and a remedy; `surface.RefusalCatalogueGuard` exists and runs at the start. | `SourceTree.declaration` | no: C8.5 holds for every service | none | `cataloguegate` | `RefusalCatalogueGuardTest` w, d (`surface/`) |

The four probes of the package `declaration` read the files the build writes
from the running application and run in the execution
`kumbuka-guards-declaration`, with the two of the first build order. All
other probes of this table run in `kumbuka-guards`.

## Black-box probes of the first build order of step K3

Every probe of this table starts the image the profile names
(`settings.Image`) with the environment it names (`settings.Environment`)
and tokens of the kit realms with the audience and the writer roles of
`settings.Identity` (README.md, "The black-box probes"); those three
sections are read by every probe and listed only where a probe reads more. Every probe reads the SQL
files of the probe fixture (`database.before`, `database.after`). The column
**Fixture keys** names what else of the probe fixture the probe reads.

Each red proof runs the probe three times against the fixture service: with
its defect switched on, where it must be red and every finding must name that
defect; sound, where it must be green; and with a departure declared in the
profile, where it must be red. All of them run in the Failsafe execution
`kumbuka-guards-probes` of a service, in the phase `integration-test`.

| Probe | Contract rule | What it checks | Settings | Fixture keys | Departures | Condition | Fixture case | Origin |
|---|---|---|---|---|---|---|---|---|
| `wire.CheckOrderConformanceProbe` | C1.3, C3.3, C8.3 (DEC-0042) | A create in the invisible scope, a change of the invisible object without a token and with a stale one, a stale removal: `NOT_FOUND`, both surfaces. An undeclared argument, a page size that is no number, an unreadable cursor on the invisible scope: their 400 code, the same answer as on the visible scope. A path below an object, `addresses.unrouted_depth` segments of the kit's marker deep (one where it is not named): `NOT_FOUND` without `data`; `PUT` and an undeclared colon verb on the object's own path: `VERB_NOT_CARRIED` 405 with `Allow` and `data.accepts`. No token: 401, `WWW-Authenticate: Bearer`, no envelope. | none | `scopes`, `addresses.invisible`, `addresses.unrouted_depth` where named (a service whose addresses carry objects below an object names the depth from which nothing is routed), `create`, `update`, `list`, `remove` where named | no: C1.3 holds for every service | none | `check-order`: the conflict token decided before the scope | `contract/CheckOrderConformanceIT` m, w, d (the cases without roles) |
| `wire.IdempotencyProbe` | C10.4, C8.7 | Same key and arguments: the first result, as the object stands now; one key on REST and MCP; other arguments under a spent key: `IDEMPOTENCY_KEY_REUSED` 409, `data` nothing beyond `attempted`, the key never repeated; another caller's key of the same spelling is another key; a key of 256 characters: `ARGUMENT_INVALID`. Second test: a repeat after the object was removed is refused and lays nothing down. | none | `scopes.visible`, `create`, `update`, `read`, `remove` | no: C10.4 holds for every service | the second test only with `remove` in the fixture; aborted with its reason otherwise | `idempotency`: the key ignored | `contract/IdempotencyIT` m, w, d (without the expiry after 24 hours) |
| `wire.NotFoundIdentityProbe` | C8.4 (DEC-0042) | An absent, an invisible and an unroutable address (the absent one in a scope that exists nowhere), and a path `addresses.unrouted_depth` segments below the absent one (one where it is not named): `NOT_FOUND` 404 without `data`, one body byte for byte, on REST, on REST under `Kumbuka-Surface: assistant`, on MCP for a read and a write; the MCP text equals the REST body. | none | `addresses.absent`, `addresses.invisible`, `addresses.unrouted_depth` where named (a service whose addresses carry objects below an object names the depth from which nothing is routed), `read`, `update` | no: C8.4 holds for every service | none | `not-found-data`: `data` on an invisible scope | `contract/NotFoundIdentityIT` m, w, d |
| `wire.NullIsAbsentProbe` | C7.4 (DEC-0043 R17) | Every optional argument of the create tool the fixture leaves out, sent as `null` at the top level and under `fields`: the same answer. Every member of the fixture's change, `null` against left out, each against a fresh object, on MCP and in the REST body; `fields: null` against an empty REST body. The address, the token, the instants and the unique value are taken out before the comparison -- the instants are `created_at`, `updated_at` and every other member on `_at` whose value is an RFC 3339 instant in both answers, while a member on `_at` that holds anything else is compared; the unique value of each call stands for that of the other, while a text that only reads `<unique>` is compared -- and so are the members the fixture names under `assigned` (what the service assigns to each object, such as `fields.number`); a path there that names an argument of the create or the update is refused. `null` in one answer and the text `"null"` in the other answer apart. A required argument of the read sent as `null`: `ARGUMENT_MISSING` naming it. | none | `scopes.visible`, `addresses.absent`, `create`, `update`, `read`, optional `assigned` | no: C7.4 holds for every service | none | `null-clears`: a `null` under `fields` clears the field | `contract/NullIsAbsentIT` m, w, d |
| `wire.RequestIdProbe` | C14.2 | A UUID sent as `Kumbuka-Request-Id` is returned on an answer, a refusal and over MCP; a value that is no UUID, and the empty one, are replaced by a fresh UUID; each call mints its own. The line a write logs carries the id, read from the container's output. | none | `scopes.visible`, `addresses.absent`, `create`, `read`, `list` | no: C14.2 holds for every service | none | `request-id`: a value that is no UUID adopted | `contract/RequestIdIT` m, w, d |
| `wire.SerialisationProbe` | C7.2, C7.3 | Over answers of both surfaces (object, page, stale-token refusal with its fields, not-found refusal, removal, `initialize`, `tools/list`, `ping`), no member is `null`, the MCP text included, and every text that reads as a date and a time is ISO-8601 in UTC to the microsecond. An answer to a request that is no JSON keeps `id: null`. | none | `scopes.visible`, `addresses.absent`, `create`, `read`, `list`, `update`, `remove` where named | no: C7.2 and C7.3 hold for every service | none | `nulls`: a field without a value written as `null` | `contract/SerialisationIT` m, w, d (without the mapper's instant finer than a microsecond) |
| `wire.McpProtocolProbe` | C4.1, C4.2, C4.3, C4.4, C4.5, C4.7 | `initialize`: JSON-RPC 2.0, `2025-06-18`, `serverInfo.version` equal to the setting, the `tools` capability; `ping`: `{}`; `tools/list`: the identities of the served declaration in its order, every declared value projected (`ToolSchemaProjectionProbe.omissions`); an unknown tool, no name, a name that is no text: -32602 with the tool names under `error.data.accepts`, nothing of what arrived; an unknown method: -32601; a notification: 202 and nothing; a refused call: `isError` with the envelope as structured content and as text. | `version` (required): the version the image is built as | `scopes.visible`, `addresses.absent`, `read` | no: C4.1 to C4.5 hold for every service | none | `mcp-protocol`: an unknown tool named back, without `accepts` | `contract/McpProtocolIT` m, `surface/McpProtocolIT` w, d |
| `wire.ConflictTokenProbe` | C10.1, C10.3 (DEC-0041) | `ETag` equals the token in quotes on create, read and change; one token on REST and MCP; an instant at microsecond precision; two changes one after the other give two rising tokens; a change that changes nothing keeps it; no token: `CONFLICT_TOKEN_MISSING` 428; a stale one: `CONFLICT_TOKEN_STALE` 412 with `address`, `conflict_token`, `fields`, `service` of the object as it stands, both surfaces. | none | `scopes.visible`, `create`, `read`, `update` | no: C10.1 and C10.3 hold for every service | none | `token-unchecked`: a stale token accepted | `domain/ConflictTokenIT` m, w, d (the wire part; not the clock) |
| `wire.SurfaceHeaderProbe` | C14.4, C14.5, C6.2 | Under `Kumbuka-Surface: assistant` the REST body of a read, a page, a not-found refusal and a stale-token refusal equals the MCP adapter's structured content; `next` and `attempted` in tool names, without the header in REST names. `mcp`, `Assistant`, `rest`, the empty value and the header twice: `HEADER_INVALID` 400 without `data`, its message naming the header and `assistant`, before the route, the method, the object, the scope, the body and the arguments. The MCP adapter ignores the header. | none | `scopes`, `addresses.absent`, `create`, `read`, `list`, `update` | no: C14.4 and C14.5 hold for every service | none | `surface-header`: an unknown value ignored | `surface/SurfaceHeaderIT` m, w, d (the cases without roles) |
| `wire.DeclarationAccessProbe` | C5.1, C5.2, C5.3 to C5.5, C3.2 | A token without a role reads `GET /api/declaration`; `ETag` is the version in quotes; the version is `sha256:` and 64 hex digits and stable; no token: 401 `Bearer`, no declaration; served at no other path (`/api`, `/mcp/declaration`, `/declaration`, `/mcp/api/declaration`, `/api/declaration.json`, a path below it); a path below it: `ADDRESS_MALFORMED` 400; the served document passes `DeclarationShape.violations`. | none | none | yes: a further path that serves the declaration, `GET <path>` (C5.1 names a transitional one); nothing else | none | `declaration-etag`: an `ETag` that is not the version | `realm/DeclarationAccessIT` m, w, d; the version form of `contract/DeclarationEndpointIT` m, d |
| `wire.HealthAndWhoamiProbe` | C15.1, C16.1, C16.2 | `/q/health/live` and `/q/health/ready` answer `UP` without a token, readiness naming `Database connections health check`; `/api/whoami` without a token: 401; with a token: `subject` the token's `sub`, never the user name, and a `tenant`. | none | none | no: C15.1 and C16 hold for every service | none | `whoami-open`: whoami without a token | `boundary/HealthEndpointIT` m, `realm/HealthEndpointIT` d, `adapter/rest/HealthAndWhoamiIT` w, `realm/HealthAndWhoamiIT` d (merged under one name) |
| `wire.AnswerShapeConformanceProbe` | C6.1, C6.2, C6.4, C9.2 | Create and read on both surfaces carry `address`, `fields` (an object), `conflict_token`, `next` of `{call, does}`, `waiting_for` where `next` is empty; one address on both surfaces, complete, taken by `read`; a page is `{objects, next_cursor}` and its entries objects; the last page is `objects` alone; `attempted` in the caller's names after the route (stale and missing token, both surfaces, under the header, page size 0); none on `NOT_FOUND`, `HEADER_INVALID` and an undeclared colon verb. | none | `scopes.visible`, `addresses.absent`, `create`, `read`, `update`, `list` | no: C6 and C9.2 hold for every service | none | `answer-shape`: a page with a further member | `contract/AnswerShapeConformanceIT` w, d (without worklist's token inside `fields` and dispatch's `receipt`) |
| `wire.UnexpectedFailureProbe` | C8.3 (C13.2) | On a service of its own, with an object laid down and its database stopped: a read answers `UNEXPECTED_FAILURE` 500 with a fresh UUID under `data.reference` and the call under `data.attempted`, on MCP a tool error of its own reference; no exception in the answer; each reference stands in one line of the container's output, at `ERROR`, without a stack trace and without the failure's message. | none | `scopes.visible`, `create`, `read` | no: C8.3 holds for every service | none | `failure-reference`: no reference | `contract/UnexpectedFailureIT` m, `surface/UnexpectedFailureIT` d (a black-box form of the class (d) candidate: the failure forced by stopping the database, no hook in the service) |
| `wire.UnknownArgumentProbe` | C7.8 | Every call of the fixture: on MCP an undeclared argument at the top level and inside `fields`; on REST one in the query and, where the call takes a body, at its top level and inside its `fields`: `ARGUMENT_UNKNOWN` with `data.accepts`, the undeclared name never repeated. The listing has no case inside `fields`: there `fields` is a filter, and a filter on an unknown field has its own refusal (`PREDICATE_UNKNOWN`, C8.7). | none | `scopes.visible`, every call | no: C7.8 holds for every service | none | `unknown-dropped`: an undeclared member under `fields` dropped | `surface/UnknownArgumentIT` d (without the members of list arguments, which are particular to dispatch) |

The red proof of `IdempotencyProbe` has a fourth case, the conditional one:
with a probe fixture that names no `remove`, the second test is aborted with
its reason, which the harness counts as failed.

### Classified, not probed in step K3's first build order

The candidates of this build order that are no black-box probe of it, and
where each belongs. (b) stays in the service: it holds the service's own
surface or its build. (c) needs the internals of the database, the tenant
binding or the roles of the database or of the permission check: it belongs to
the second build order of step K3. (d) is decidable only with a clock, a
failure injector or another hook in the process; the column Why names what a
black-box form would need.

| Candidate | Services | Class | Target | Why |
|---|---|---|---|---|
| `contract/DeclarationConformanceIT` m, `surface/DeclarationConformanceIT` w, `contract/DeclarationConformanceIT` d | m, w, d | b | the service | Holds the declaration against the service's own contract copy or catalogue: its tool list, descriptions, arguments, reasons and next steps. The rules every service shares are probed already: names and identities (`ToolNameProbe`), the projection (`ToolSchemaProjectionProbe`, `McpProtocolProbe`), the shape (`DeclarationShapeProbe`, `DeclarationAccessProbe`). |
| `contract/DeclarationEndpointIT` | m, d | b | the service | The counter-probe of ADR-0039 against the service's own transcription. Its shared part -- the version as `sha256:` and the one path -- is in `DeclarationAccessProbe`. |
| `contract/DeclarationFileIT` | m, w, d | b | the service | Writes the release artefact of the declaration from the running service to the path Failsafe names and holds it byte for byte against the endpoint: the service's own release mechanics. The `ETag` equal to the version is in `DeclarationAccessProbe`. |
| `contract/CheckOrderConformanceIT`, the lock and permission cases | m, w, d | c | probed in the second order | Which refusal a write to a locked scope answers depends on the roles a caller holds in the service's data and on the permission check: `isolation.PermissionBeforeLockProbe`. |
| `surface/SurfaceHeaderIT`, the case of a caller with read permissions only | m, w, d | c | probed in the second order | Rests on a caller whose roles grant reading alone: `isolation.ReadOnlySurfaceHeaderProbe`. |
| `contract/IdempotencyIT`, the expiry after 24 hours | m, w, d | d | not built | Needs the ledger's rows set back or a settable clock. A black-box form needs a declared test clock of the service, which no service has; the fixture service could carry one, a service could not without a hook in its product code. |
| `domain/ConflictTokenIT`, two writes in one microsecond and a clock set back | m, w, d | d | not built | Needs the service's clock held still or set back. A black-box form needs the same declared test clock. The wire part is `ConflictTokenProbe`. |
| `contract/SerialisationIT`, an instant finer than a microsecond | m, w, d | d | not built | Asks the service's own mapper in the process; the store keeps microseconds, so no answer carries a finer instant from outside. |
| `contract/UnexpectedFailureIT`, the failing commit and the failing second read | m, d | d | not built | Planted with CDI alternatives in the process. The answer and the log line of an unexpected failure are probed by `UnexpectedFailureProbe` with the database stopped. |

## Black-box probes of the second build order of step K3

The probes of tenant isolation, row level security, the database roles of the
service and its migrations, package `ai.kumbuka.guards.probes.isolation`,
and the permission cases the first build order left to it. Like the wire
probes, every one starts the image the profile names, with its environment
and the tokens of `settings.Identity`. The probes of the database read, beside
it, the database that image migrated at its start (README.md, "The database
probes"): as the superuser of the database container and as the service's
roles assumed from there, with the settings of `settings.Database`, which every
one of them reads and which are listed only where a probe reads a key beyond
the defaults. The runtime role is derived from the service's sessions, the
migrator from the migration history; neither comes from the profile.

Each red proof runs the probe three times against the fixture service, as in
the first build order: with its defect, sound, and with a departure declared.
Where a probe admits a departure (per table), the declared case names a table
that does not depart, and the probe must report the departure that no longer
exists.

| Probe | Contract rule | What it checks | Settings | Fixture keys | Departures | Condition | Fixture case | Origin |
|---|---|---|---|---|---|---|---|---|
| `isolation.ScopeIsolationProbe` | ADR-0006 C7, C1.3, C8.4, REQ-0017 | The writer lays down an object in the visible scope. The member of the tenant whom the fixture grants nothing reads it, changes it, removes it where the fixture names a removal, and lists the scope, REST and MCP: `NOT_FOUND`, the REST body byte for byte that of an absent address. The writer's listing of the scope, every page, holds the object and no address outside the scope. | none | `scopes.visible`, `addresses.absent`, `create`, `read`, `update`, `list`, `remove` where named | no: the visibility of a scope is the platform's answer for every service | none | `scope-open`: a scope visible to every member of the tenant | `surface/IsolationIT` m, `surface/ScopeIsolationIT` w, d (the shared part, merged; the scope kinds are the services') |
| `isolation.ForeignTenantCursorProbe` | C9.1 (ADR-0049: the cursor bound to the technical identity of its scope), C19.4 | A second container of the image on the same database, bound to the other tenant (`{tenant.a}` and `{tenant.b}` exchanged) and the issuer of its realm. The writer's cursor of the visible scope, presented by the member of the other tenant on that container for the scope it sees there: `CURSOR_FOREIGN`, 400 on REST, no object, both surfaces. Control: the member's own cursor opens its next page. | none | `scopes.visible`, `scopes.invisible`, `create`, `list` | no | none | `cursor-unbound`: a cursor that binds neither tenant nor scope | `surface/ForeignTenantCursorIT` m |
| `isolation.RowLevelSecurityProbe` | C19.4, ADR-0001 C1 | Every table of the schemas carrying the tenant column: row level security enabled and forced, at least one policy. Both halves: the table holds rows of both tenants; the runtime role bound to each tenant (transaction-local) sees exactly that tenant's rows, as many as the superuser counts; the owner bound to tenant A sees exactly A's rows, which only `FORCE` makes so; a copy of a row it sees, written under the binding of A with B in the tenant column, is refused (`42501`). | `Database` | `database.after`: rows of both tenants in every tenant-bound table | yes: the table, `schema.table` | none | `rls-not-forced`: row level security on the notes not forced | `tenancy/RowLevelSecurityProbeIT` m, w, d and `tenancy/TaskTagRowLevelSecurityProbeIT` d (merged: one probe over every tenant-bound table; the red halves of the services, policy dropped and switched off, become the fixture's defects) |
| `isolation.FailClosedProbe` | C19.4 (the `NULLIF` of its predicate), ADR-0006 C8, C9 | Every tenant-bound table, as the runtime role: no row seen on a session where the binding was never set, none under the empty binding, a write under the empty binding refused; and, the second half on the same table, bound to tenant A, its rows seen, at least one, as many as A holds. | `Database` | `database.after`: rows of tenant A | yes: the table, `schema.table` | none | `binding-open`: a policy that lets an unbound session read every note | `tenancy/FailClosedProbeIT` m, w, d (the SQL halves; the ORM half is classified below) |
| `isolation.TenancyCompletenessProbe` | C19.4, ADR-0001 C1 | Every table of the schemas but the migration history, read from the catalogue: carries the tenant column, row level security enabled and forced, at least one policy; `USING` and `WITH CHECK` of every policy name the tenant column and the binding variable (a policy for `SELECT` or `DELETE` takes no `WITH CHECK`; its `USING` is held). | `Database` | none | yes: the table, `schema.table` | none | `table-unbound`: a migration adds a table without tenant column and policy | `tenancy/TenancyCompletenessIT` w, d |
| `isolation.ServiceRoleConformanceProbe` | C19.4, ADR-0005 C1, ADR-0006 C1, C2, C11 | The runtime role is not the migrator; no superuser, no `BYPASSRLS`, `CREATEROLE` or `CREATEDB`; owns no relation, sequence or schema anywhere; on every relation outside the service's schemas (the probe's own schema aside) it holds exactly the privileges `database.grants` names, nothing on any other. A role the profile names under `Database.runtimeRole` or `migratorRole` that differs from the derived one is reported. | `Database.runtimeRole`, `Database.migratorRole` (optional) | `database.grants` (the relations outside the schemas: the published contract) | no | none | `runtime-owner`: the pool connects as the migrator (planted by the profile) | `boundary/ServiceRoleConformanceIT` m, w, d |
| `isolation.ServiceRolePrivilegeProbe` | C19.4, ADR-0005 C2, C3, C4, C7, C8 | For every table and view of the schemas, the table privileges of the runtime role (`has_table_privilege` over the seven privileges) equal `database.grants`, in both directions; nothing on the migration history whatever the fixture names; a relation the fixture names in the schemas that the database lacks is reported; USAGE and no CREATE on every schema, which the migrator owns. | `Database` | `database.grants` | no | none | `grant-excess`: TRUNCATE granted on the notes | `boundary/ServiceRolePrivilegeIT` m, w, d (table privileges; the column privileges of dispatch are classified below) |
| `isolation.MissingGrantProbe` | ADR-0001 C1, C2, ADR-0006 C8, C11, C8.3 | On a service of its own. Every relation outside the schemas on which the runtime role holds nothing, a table of the probe's own among them so that the measurement is never empty: its read is refused with `42501`. No role but the runtime role and the migrator holds a privilege on a relation of the schemas (superusers and `pg_*` aside). With every privilege of the runtime role revoked: a read and a list answer `UNEXPECTED_FAILURE` 500 on REST and a tool error of that code on MCP, never an empty page or `NOT_FOUND`. | `Database` | `database.grants`, `scopes.visible`, `create`, `read`, `list` | no | none | `grant-swallowed`: a refused grant answered as nothing there | `boundary/MissingGrantProbeIT` m, w, d (the rule; the neighbour table and the provider role are facts of the services' substrate, which the probe reads from the catalogue) |
| `isolation.ServiceRoleAttributeGuardProbe` | C19.4, ADR-0001 C1, ADR-0005 C5 | Three starts against a database container of their own, prepared before the image starts: the runtime role created ahead and administered by the migrator, carrying neither attribute: the image becomes ready (control); carrying `BYPASSRLS`, carrying `SUPERUSER`: the image does not become ready. | `Database` | `database.before` (creates the roles) | no | none | `runtime-attribute-unchecked`: the migration does not check the runtime role | `boundary/ServiceRoleAttributeGuardIT` m, w |
| `isolation.MigratorAttributeProbe` | ADR-0005 C2, C5, ADR-0006 C10, C19.4 | Every installer of the migration history is no superuser and carries no `BYPASSRLS`; the migrator owns every table and view of the schemas; every view carries `security_invoker` or is owned by a role row level security binds. Two starts against a database of their own with the migrator given `BYPASSRLS`, then `SUPERUSER`: the image does not become ready. | `Database` | `database.before` | no | none | `migrator-unchecked` and `view-definer`, with the probe fixture `kumbuka-guards-probe-exempt-migrator.yaml`, whose migrator carries `BYPASSRLS` | `tenancy/MigratorAttributeProbeIT` d (and its store-line counterpart `tenancy/StoreLineRoleProbeIT` d), the ownership clauses of `tenancy/ColdStartIT` and `boundary/ServiceRolePrivilegeIT` m, w, d |
| `isolation.ColdStartProbe` | C18.1, C18.2, C24.1, ADR-0005 C2 | Against a database container of its own holding only what `database.before` lays down: the image becomes ready; the history holds a versioned migration and no failed one; every schema exists and is owned by an installer of the history. A second container on the same database becomes ready and leaves the history as it was. Takes the probe fixture alone, so that a failing start is its finding. | `Database` | `database.before` | no | none | `cold-start`: the migration does not create its schema | `tenancy/ColdStartIT` m, w, d (the count of migration files and the named tables stay in the services) |
| `isolation.MigrationCallbackWitnessProbe` | C18.1, C19.4 | Before the image starts against a database of its own, an event trigger records role, binding, statement and transaction of every DDL command. Every command the migrator ran inside a migration (schema creation and migration history aside) saw the tenant the service is bound to; at least one is witnessed. A command that saw another value is found at the one file of the migration lines whose text holds every statement of its transaction (comments and white space aside, a placeholder of the migration tool standing for a value without white space, quote, comma, parenthesis or semicolon), named by its path relative to the module directory, or, for a file under a composed migration line, by `classpath:<line>/<file>`; where no single file holds them, at `migrations`. An edition module that composes the core's migrations names their location under `SourceTree.composedMigrationLines` (`classpath:db/migration`), so that an applied core migration that unbinds the tenant in its own text can stand there as a departure with the same reason as in the core. | `Database`; `SourceTree.migrationLines`, `SourceTree.composedMigrationLines` | `database.before` | for a migration only: the path relative to the module directory (`src/main/resources/db/migration/V3__grants.sql`), or `classpath:<line>/<file>` under a composed migration line (`classpath:db/migration/V9__example.sql`), of an applied migration that unbinds the tenant in its own text (C18.1), admitting only the commands that ran without the binding inside it; a departure for `migrations` or any other target is reported as not admissible, and a finding there stays open; a declared migration without such a command is reported as stale | none | `callback-unbound`: the callback binds no tenant | `tenancy/MigrationCallbackWitnessIT` m, w, d (black-box: a witness in the database instead of a test migration) |
| `isolation.PermissionBeforeLockProbe` | C8.7 ("Permission before object rules"), C1.3 | In the locked scope the writer and the reader see: a create by the reader answers `SCOPE_READ_ONLY` 403, by the writer `SCOPE_LOCKED` 409, both surfaces. | `Identity.readerRoles` for a service that reads roles from the token | `scopes.locked`, `create` | no | the fixture must name `scopes.locked`; without it the probe fails naming the key | `lock-first`: the lock decided before the permission | `contract/CheckOrderConformanceIT`, the lock and permission cases m, w; the lock cases of `surface/ScopeIsolationIT` w, d |
| `isolation.ReadOnlySurfaceHeaderProbe` | C14.4 (ADR-0034), C8.7 | The reader creates in the visible scope and changes the writer's object there, REST without and with `Kumbuka-Surface: assistant`: one status and one code, a permission refusal; `data.attempted` the REST name, then the tool name; the bodies otherwise equal; nothing laid down or changed. | `Identity.readerRoles` | `scopes.visible`, `create`, `update`, `read`, `list` | no | none | `read-only-header`: the read-only permission unchecked under the header | `surface/SurfaceHeaderIT`, the case of a caller with read permissions only, m |
| `isolation.PermissionRefusalProbe` | C8.7 (rows `SCOPE_READ_ONLY`, `ROLE_INSUFFICIENT`, the 403 class), REQ-0017, C15.3 | The reader's create, change and removal in the visible scope: `SCOPE_READ_ONLY` 403, a message, nothing under `data` but `attempted`, both surfaces. The identity without a permission of the service: `NOT_FOUND`. Nothing laid down or changed. | `Identity.readerRoles` | `scopes.visible`, `create`, `update`, `read`, `list`, `remove` where named | no | none | `refusal-code`: a reader refused with `ROLE_INSUFFICIENT` | `surface/PermissionRefusalTest` w (the code on the wire; the unit test of the service's class stays with it) |

The red proof of `MigratorAttributeProbe` has a fourth case: against the
defect `view-definer`, the finding names the view read with the rights of a
migrator carrying `BYPASSRLS`.

### Classified, not probed in step K3's second build order

The candidates of this build order that are no probe of it. (b) stays in the
service: its tables, its migration line, its cutover, its own vocabulary.
(c) is a unit test of a class of the tenancy template (C19.1): it belongs to
the canonical sources of step K4. (d) is decidable only with a hook in the
process; the column Why names what a black-box form would need.

| Candidate | Services | Class | Target | Why |
|---|---|---|---|---|
| `surface/CheckOrderProbeIT` | w | a, b | probed already; the service | An invisible scope answers `NOT_FOUND` however broken the call: `wire.CheckOrderConformanceProbe`. Worklist's colon verbs, selector vocabulary and depth checks are its own. |
| `tenancy/FailClosedProbeIT`, the ORM half | m, w, d | b | the service | The ORM filter that isolates on its own with the policy off is a construction of the services, not a rule of the contract (ADR-0001 C1 builds isolation from policies and absent grants). A black-box form exists -- the policy switched off by the superuser on a service of its own, the list read on the wire -- and is the service's to keep where it relies on that layer. |
| `tenancy/TenantBindingEdgeCaseIT` | m, w, d | c | K4, done | Unit tests of `TenantContext`, `TenantDatabaseBinding`, the Hibernate tenant resolver, `TenantMigrationCallback` and the tenant converter: classes of the tenancy template. Carried into `template-copies` as `tenancy.TenantBindingEdgeCaseTest` and, for the read under a binding, `tenancy.TenantBindingEdgeCaseIT` ("Unit tests of the template classes"). Its one read under a binding is measured by `isolation.RowLevelSecurityProbe` and `isolation.ScopeIsolationProbe` as well. |
| `tenancy/MigrationCallbackWitnessIT`, a binding that cannot be applied | m | d | not built | Hands the callback a closed connection. A black-box form would need the database to refuse `set_config` for the migrator alone, which no role attribute does. |
| `boundary/ServiceRolePrivilegeIT`, the column privileges | d | b | the service | The table privileges are `isolation.ServiceRolePrivilegeProbe`; which columns of a table the runtime role may update is the service's fact, and the kit holds no column grants in the fixture. |
| `tenancy/ItemAddendumIsolationIT`, `ItemCriterionIsolationIT`, `ItemDomainIsolationIT`, `ItemFulfilmentIsolationIT`, `ItemTagIsolationIT` | w | b | the service | Isolation of worklist's tables through its domain services, append-only tables by grant. The shared rules -- forced policies, both halves, the enumerated grants -- are measured on every table by the probes above. |
| `tenancy/*TenancyIT`, `domain/TaskTenancyIT` | d | b | the service | The ORM filter and the policy on dispatch's tables through its services. |
| `tenancy/PlatformDefaultRowIT` | m | b | the service | Memory's platform default row, readable by every tenant: a departure from `RowLevelSecurityProbe`, `FailClosedProbe` and `TenancyCompletenessProbe`, declared in memory's profile with its reason. |
| `CheckConstraintProbeIT`, `AcyclicityProbeIT`, `ListingIndexIT`, `MigrationSurvivalIT` | m | b | the service | Memory's constraints, its supersedes trigger, its listing indexes and its migration line. |
| `tenancy/StoreLine*IT`, `Cutover*IT`, `UpgradeFromOwnedSchemaIT` | d | b | the service | Dispatch's store line, its cutover from the old line and its legacy upgrade. The refusal of an exempt migrator on the store line is `isolation.MigratorAttributeProbe`. |

## The drift probe of the first build order of step K4

The code every service must carry alike after its service name is held once,
as canonical sources of `kumbuka-guards-templates`
(`templates/src/main/resources/canonical/`, format and rewriting in its
`README.md`). A service carries copies, written by the sync tool
`ai.kumbuka.guards.templates.TemplateSync` (README.md, "The canonical
sources"); the drift probe holds every copy against its source. The kit
compiles the sources as the copies of a fixture service in the module
`template-copies`, where the unit tests of the template classes the services
carried run once (below).

| Probe | Contract rule | What it checks | Settings | Departures | Condition | Fixture | Origin |
|---|---|---|---|---|---|---|---|
| `templates.TemplateDriftProbe` | C19.1 (with C2.4, C5.3, C9.2, C13.2; ADR-0027) | For every canonical source, read through `SHA256SUMS`, which must vouch for it: the copy under the base package at the source's copy path is present, and taken back by the documented rewriting (base package in package and import declarations, service name at the named site `TenancyConfigurationGuard.SERVICE`) it is the source byte for byte -- whitespace, comments, import order and line endings included; a difference is reported with the path and the first differing line as expected and as found. A class of `tenancy` without a canonical source is published as a note, not a finding. | `SourceTree.mainJava` | no: C19.1 closes the tenancy template, and the other sources are the classes the contract asks alike; a class that has to differ has no canonical source, which is a question of the classification | none | `templatedrift` (trees written by the sync tool, then planted: a missing copy, a changed line, a trailing space, a named site naming another service, a declared departure for a C19.1 class; green beside a class of the service's own in `tenancy`) | `TenancyTemplateDriftTest` d (`architecture/`, a checksum list of copies in the test tree) |

Departures from the other probes that a copy brings with it, the same for
every service that carries the copies, as `adoption` declares them:
`RawSqlArchitectureProbe` for `tenancy.TenantDatabaseBinding native 1` and
`tenancy.TenantMigrationCallback native 1` (`set_config`, which JPQL has no
form for); `RefusalCatchProbe` for `tenancy.TenantRequestFilter`
(`AutoCloseable.close` declares `Exception`; the catch turns a failed unbind
into a failure; and the catch of the resolver's `RuntimeException` rethrows a
`WebApplicationException` and lets a technical failure surface at the first
access to the tenant); `PersistenceBoundaryProbe` for `tenancy.StringUuidConverter`
(a mapping type outside `domain`, which C17.1 does not admit for a class of the
tenancy template: a gap of the contract, reported, not decided here).

### Canonical sources

The version of each source, chosen against the contract and, where it is
open, as the strictest of the services' versions, merged where each carries a
hardness the others lack. "m", "w", "d" are the services' classes under
`backend/src/main/java/ai/kumbuka/<service>/` at the commits measured
(memory 4608cf9, worklist 3af4098, dispatch e283d03).

| Family | Copy path | Contract rule | Present in | Version | Why |
|---|---|---|---|---|---|
| tenancy | `tenancy/TenantBound.java` | C19.1 | m, w, d | d | Identical after the name; m and w carry no licence header. |
| tenancy | `tenancy/TenantBindingInterceptor.java` | C19.1 | m, w, d | d | Identical after the name; m and w carry no licence header. |
| tenancy | `tenancy/TenantContext.java` | C19.1 | m, w, d | d | Identical after the name; m and w carry no licence header. |
| tenancy | `tenancy/TenantResolver.java` | C19.1 | m, w, d | d | m differs in one comment line. |
| tenancy | `tenancy/ThreadLocalTenantContext.java` | C19.1 | m, w, d | m | d's comment names the request filter, which m does not carry (Open point 3); m's wording holds for both. |
| tenancy | `tenancy/StringUuidConverter.java` | C19.1 | m, w, d | m = w = d | Identical. |
| tenancy | `tenancy/HibernateTenantResolver.java` | C19.1 | m, w, d | m = w = d, one Javadoc link rewritten | The link named the service's package outside a declaration; it names the SPI by its simple name. |
| tenancy | `tenancy/TenantDatabaseBinding.java` | C19.1, C19.4 | m, w, d | m = d, hardened | The key of the per-transaction record is derived from the class instead of spelling the service's package; only `IllegalStateException`, the answer JTA specifies without a transaction, is taken for "no transaction" (the services caught every `RuntimeException`, so any failure of the registry left the transaction unbound without a word). |
| tenancy | `tenancy/TenantRequestFilter.java` | C19.1, Open point 3 | w, d | w = d | The two versions are identical after the name; the key of the request property is derived from the class. m carries none; whether CE needs it is decided in step M. |
| tenancy | `tenancy/ConfiguredTenantResolver.java` | C19.1, C19.2 | m, w, d | merged | Constructor injection (d), the value judged by the start check on every call and held nowhere else (w), answered as a `UUID` (m, d). m and d injected the key as a `UUID`, which the container's validation fails before the start check can name the variable. |
| tenancy | `tenancy/TenancyConfigurationGuard.java` | C19.1, C19.2, C8.1, C13.3 | m, d (w: `TenantConfigurationGuard`) | merged | Absent and empty told apart through `getConfigValue` (m), an unresolvable reference caught as absent (d, narrowed to `NoSuchElementException`), the observer at `PLATFORM_BEFORE` (w), returns the tenant (m); no sentinel (C19.2, w used one), the wrong value repeated neither in the line nor in the exception (m, d; w repeated it), `IllegalStateException` (m, d; w's own exception type would be a third, C8.1); key and variable derived from the named site `SERVICE`. d's scope key is d's own (classification b). |
| tenancy | `tenancy/TenancyLog.java` | C19.1, C13.1, C13.2 | m, w, d | m | Every message a named constant of the facade (C13.2); the line of the migration callback (m, w); start problems `TENANT_NOT_SET`, `TENANT_EMPTY`, `TENANT_NOT_A_UUID`. w's `TENANT_SENTINEL` falls with the sentinel; d's `SCOPE_*` stay with d's scope check. |
| tenancy | `tenancy/TenantMigrationCallback.java` | C19.1, C18.1, C19.4 | m, w, d | m = w | The tenant judged by the start check, bound transaction-local as a parameter, and the INFO line a deployment's log is read for (d leaves none); prose without the services' migration numbers. |
| logging | `surface/Count.java` | C13.2 | m, w, d (nested in `PlatformLog`) | m = w = d, as a class of its own | Identical in all three; a class of its own, because a copy is a file and the facade around it is the service's. |
| logging | `surface/VerbName.java` | C12.3, C13.2 | m, w, d | cut (classification b) | The type is canonical: private constructor, one factory from a declared name reachable from `surface` alone, equality by name. The factories from the service's declaration types (m `AssistantVerb`, d `ProcessVerb` with `Surface`) and w's `toolName` (the scheme) stay in the service's declaration. |
| paging | `domain/Page.java` | C9.2 | m, w, d | d | Generic, the objects copied, the cursor never null, exactly the two members of C9.2. m's page carries `unaddressable` and m's entry view, w's is a map page with a factory over w's cursor: service content. |
| declaration | `surface/CanonicalJson.java` | C5.3 | m, w, d | new | C5.3 asks the canonical form of RFC 8785 from an established implementation, never one a service builds itself; m, w and d carry the same hand-written writer, which writes U+0008 and U+000C as `\u` escapes and numbers in Java's form. The source hands the JSON Jackson writes to `org.erdtman.jcs` (`io.github.erdtman:java-json-canonicalization`, `${java-json-canonicalization.version}` in the root POM, the Java implementation the scheme's authors publish) and refuses a member that is no member of a JSON document instead of writing its `toString`. |

Not canonical, with the reason:

| Class | Services | Class | Why |
|---|---|---|---|
| `surface.PlatformLog` | m, w, d | b | Its methods are the service's lines (C13.3, one per write of a verb), and C13.1 admits one logger holder in `surface`, so it cannot split into a canonical and a service part. Its parameter types `Count` and `VerbName` are canonical. |
| `TechnicalAddress`, `ScopeId`, `Status` (nested in `PlatformLog`) | m, w, d; w, d; w | b | C13.2 builds them from the service's entity, resolved scope and reason or state; the typed factory is the hardness. A canonical type with a factory from a `UUID` would take a caller's value in `surface` as well: weaker, so not built. |
| `Elapsed` | none | c | No service carries it; nothing to align. |
| `FailureReference`, `FailureCause` | m, w, d (nested in `UnexpectedFailures`) | c | Minted by `surface.UnexpectedFailures` (C8.3), the service's class, whose nested types they are; a canonical source would take `UnexpectedFailures` with them, which is not a candidate of this order. |
| the service's reason code (`RefusalCode`, `Reason`) | m, w, d | b | The service's own enum. |
| `PageRequest`, `SortKey`, `PageCursor` | m, w, d | b | Each refuses with the service's exception type `<Service>Exception` and its reasons, which the rewriting cannot name; the sort keys and the filter fingerprint are the service's. A canonical part needs a way to refuse without naming the service's exception: a gap of the contract (C8.1). |
| `repository.KeysetClause` | w, d (m: inline in its repository) | b | Columns and keys of the service's tables; C9.3 fixes its place and `page_size + 1`, not its content. |
| d's scope key (`dispatch.scope-id`) in `TenancyConfigurationGuard`, `TenancyLog`, `TenantMigrationCallback` | d | b | C19.2 names the tenant alone; the scope reaches d's V5 as a placeholder and is d's to check, in a class of its own. |

### Unit tests of the template classes

The tests of the template classes that each service carried, in the module
`template-copies`, package `ai.kumbuka.guards.copies`, against the copies the
sync tool writes there for the service `copies`. `*Test` run without Docker;
`*IT` need the Quarkus runtime and a PostgreSQL and run in the CI of the kit.

| Kit test | Case | Origin |
|---|---|---|
| `tenancy.TenantBindingEdgeCaseTest` | `binding_a_null_tenant_is_refused`, `binds_nest_and_the_innermost_one_wins`, `an_unbind_out_of_order_fails_loudly`, `with_nothing_bound_the_resolver_answers`, `the_hibernate_resolver_offers_no_default_tenant`, `the_hibernate_resolver_reports_the_bound_tenant`, `the_tenant_id_converter_carries_null_in_both_directions` | `tenancy/TenantBindingEdgeCaseIT` m, w, d (same names) |
| `tenancy.TenantBindingEdgeCaseTest` | `closing_the_same_handle_twice_is_a_no_op` | m, w, d; the second close now runs inside an enclosing binding, so a close that popped it would show |
| `tenancy.TenantBindingEdgeCaseTest` | `binding_outside_a_transaction_is_skipped_rather_than_failing` | m, w, d; the registry answers as JTA specifies without a transaction; the runtime form is in `TenantBindingEdgeCaseIT` |
| `tenancy.TenantBindingEdgeCaseTest` | `the_callback_answers_for_its_own_event_and_no_other` | d (m, w: `each_callback_answers_for_its_own_event_and_no_other`); now over every event of Flyway |
| `tenancy.TenantBindingEdgeCaseTest` | `a_resolver_that_answers_null_is_refused`, `binding_inside_a_transaction_sets_the_tenant_once_and_transaction_local`, `a_second_tenant_in_one_transaction_is_logged_as_a_rebinding`, `a_registry_that_fails_otherwise_is_not_taken_for_a_missing_transaction` | new: paths the services' test names in its description, and the narrowed catch |
| `tenancy.TenantBindingEdgeCaseIT` | `the_orm_read_is_scoped_to_the_bound_tenant` | m, w, d; Quarkus and PostgreSQL with forced row level security and the roles of a deployment, CI only |
| `tenancy.TenantBindingEdgeCaseIT` | `binding_outside_a_transaction_is_skipped_rather_than_failing`, `the_hibernate_resolver_reports_the_bound_tenant_and_offers_no_default` | m, w, d, in the runtime (Narayana's registry, the qualified bean), CI only |
| `tenancy.TenantBindingEdgeCaseIT` | `the_binding_holds_inside_the_transaction_and_ends_with_it`, `the_migration_callback_bound_the_configured_tenant` | new, CI only |
| `tenancy.TenancyConfigurationGuardTest` | `a_configuration_with_no_tenant_refuses_the_start_and_names_the_key_and_the_variable` | `TenancyConfigurationGuardTest` m (`a_configuration_with_no_tenant_refuses_the_start_and_names_the_key`) |
| `tenancy.TenancyConfigurationGuardTest` | `the_shipped_configuration_alone_does_not_start_the_service`, `the_refusal_stands_in_a_log_line_of_its_own` | `TenancyConfigurationRefusalTest` d (same names; the shipped file is the module's test resource `shipped/application.properties`) |
| `tenancy.TenancyConfigurationGuardTest` | `the_configuration_under_test_expands_references_at_all` | d (`the_configuration_under_test_expands_expressions_at_all`) |
| `tenancy.TenancyConfigurationGuardTest` | `an_empty_value_is_not_a_set_one` | m (same name), d (`an_empty_value_is_not_a_set_value`), w (`an_empty_value_is_refused_and_the_message_names_the_key`, the empty value) |
| `tenancy.TenancyConfigurationGuardTest` | `a_blank_value_is_not_a_set_one_either` | d (`a_blank_value_is_not_a_set_value_either`), w (the blank value) |
| `tenancy.TenancyConfigurationGuardTest` | `a_value_that_is_not_a_uuid_is_refused_here_rather_than_at_the_session_binding` | m (same name), d (`a_value_that_is_not_a_uuid_is_refused_where_it_is_set_and_not_where_it_is_used`), w (`a_value_that_is_not_a_uuid_is_refused`; w asserted the value in the message, the canonical source repeats no value) |
| `tenancy.TenancyConfigurationGuardTest` | `a_sentinel_standing_in_for_an_unset_variable_is_refused` | w (`an_unsupplied_variable_is_refused_and_the_message_names_the_key`); refused as no uuid |
| `tenancy.TenancyConfigurationGuardTest` | `a_configured_tenant_is_answered` | m (same name), d (`with_both_set_the_guard_passes`, the tenant), w (`a_configured_uuid_passes_and_is_the_tenant_that_comes_back`) |
| `tenancy.TenancyConfigurationGuardTest` | `a_configured_tenant_with_whitespace_around_it_is_the_same_tenant` | w (second half of `a_configured_uuid_passes_and_is_the_tenant_that_comes_back`) |
| `tenancy.TenancyConfigurationGuardTest` | `the_guard_runs_on_the_startup_event_before_the_services_own_observers`, `the_observer_refuses_the_unusable_value_it_is_given` | w (`the_guard_runs_on_the_startup_event`, `the_observer_refuses_the_unusable_value_it_is_given`) |
| `tenancy.TenancyConfigurationGuardTest` | `the_key_and_the_variable_are_derived_from_the_one_named_site` | new |
| `tenancy.TenantMigrationCallbackTest`, `tenancy.TenantRequestFilterTest` | the binding before a migration and its line; the refusal before binding; the request filter's bind, unbind and failed unbind; the request filter on a resolver that refuses, one that fails technically, and one resolution per request; the configured resolver | new |
| `surface.DeclarationVersionTest` | `the_version_follows_the_content_and_nothing_else`, `a_text_with_a_line_break_is_written_as_the_reference_writes_it` | `surface/DeclarationVersionTest` m (same names; the expected text and its SHA-256 written out, where m compared with its counter-probe `ReferenceCanonicalJson`) |
| `surface.DeclarationVersionTest` | `the_canonical_form_is_the_one_of_rfc_8785`, `backspace_and_form_feed_are_written_in_their_short_form`, `members_are_ordered_by_their_utf_16_code_units`, `a_member_that_is_no_member_of_a_json_document_is_refused` | new: the example of RFC 8785 and the cases the services' writer differed in |
| `surface.LogTypesTest`, `domain.PageTest` | the platform types and the page | new |

Not carried, because they are statements about the service's own shipped
file, held for every service by `configuration.TenancyConfigurationGuardProbe`:
`the_shipped_configuration_supplies_no_tenant_of_its_own` m,
`the_key_carries_no_usable_default` and
`the_check_reports_the_default_this_key_carried_before` w; d's
`the_shipped_file_still_feeds_both_values_to_flyway`,
`the_shipped_configuration_does_not_carry_a_scope_either` and the scope halves
of its other cases belong to d's scope key and stay with d.

## The probes of the second build order of step K4

The shared code table of C8.7, held once as a canonical table of
`kumbuka-guards-templates`; the probe that no service carries a copy of a
probe of the kit (ADR-0027 C11); and the probe that the kit reaches a service
in test scope alone and stays out of its packaged program (ADR-0027 C9).

| Probe | Contract rule | What it checks | Settings | Departures | Condition | Fixture | Origin |
|---|---|---|---|---|---|---|---|
| `refusals.SharedCodeTableProbe` | C8.7 (with C8.5) | Code table: every code of the canonical table `canonical/refusal/shared-codes.tsv` (read through `SHA256SUMS`, which must vouch for it) is a constant of the service's code table with the table's status, read from its status method; a code of the service's own beside the table is no finding, a code bearing a row's name is held to the row's status. Members: every member of the service's payload of `data` (its instance fields, under the name `@JsonProperty` gives them) is in `canonical/refusal/data-members.tsv`. | `codeTable` (default `surface.RefusalCode`), `status` (default `status`), `dataPayload` (default `adapter.payload.RefusalDataPayload`) | code table: yes, only `<CODE> not carried` for a row of binding `conditional`, with the reason the service has no occasion for its condition; no for a row of binding `every`, for a status and for a member | bound by the profile `service` alone (manifests): not for `router` (C26 binds the router by C8.6, not C8.7) and `edition` (it builds on the catalogue of its community service) | `codetable` (a shared code missing, a status other than the table's, a member outside the list, a declared departure for a row of binding `every`, the canonical table changed against its checksum, the condition not set; green with a conditional row declared and a code of the service's own) | `SharedCodeTableTest` m, d (`architecture/`, against a copy of C8.7 in the test tree) |
| `kit.CopiedProbeProbe` | ADR-0027 C11 | Every Java source of the test tree (`settings.SourceTree.testJava`, the whole tree): no type, top level or nested, under the simple name of a probe of the kit or of a guard a probe replaces (the list `ai/kumbuka/guards/statics/kit/probe-names.tsv`, derived from the column Origin of this catalogue and held against it by `ProbeNamesTest`); no body that is a copy of a probe of the kit under another name (below). The sources of the probes travel in the artefacts `static` and `probes` under `META-INF/kumbuka-guards/probe-sources/`; a probe whose class is on the class path and whose source is not fails the probe loud. | none | yes: the class (fully qualified), with the reason C11 asks | none | `copiedprobe` (a copy under a predecessor's name, a nested class under a probe's name, a copy under a foreign name with the probe's body, cut and with its messages rewritten, a declared departure without its reason, refused by the profile; green beside a test of the service's own in the same package and with the copy declared) | none: new (ADR-0027 C11) |
| `packaged.TestScopeProbe` | ADR-0027 C9 | POM: every dependency `ai.kumbuka:kumbuka-guards*` under `dependencies`, of the project or a profile, of the module's POM and of the parent POM where it stands on disk (`relativePath`, default `../pom.xml`, with the parent's coordinates), carries `<scope>test</scope>`, written out; a management entry may leave the scope out, and one that names a scope names `test`; a property is resolved from the POM, an unresolved one is reported; dependencies of plugins are not read. Program: the packaged program (`packaged`) holds no archive named as an artefact of the kit (`kumbuka-guards-<artefact>-<version>.jar`, with or without Quarkus's prefix `ai.kumbuka.`) and no class of the package `ai.kumbuka.guards` in a package the module's main sources do not declare (a class compiled or generated in a package of the module's own is the module's), archives inside archives read too; a missing or empty program is reported. | `packaged` (default `target/quarkus-app`; paths relative to the module, separated by commas) | no: C9 holds for every repository | none; runs after `package`, in an execution of its own (README.md) | `testscope` (the kit in scope `compile`, without a scope, in scope `compile` in the parent's management, a class of the kit in a library of the program and in an archive inside a JAR, a missing program; green with the kit in test scope, a management entry without a scope and the module's own classes in the package `ai.kumbuka.guards`) | none: new (ADR-0027 C9) |

### The shared code table

C8.7 states that "the codes and statuses of the table below are the same in
every service". The table names conditions some services do not have (a
hold, a draw, a lifecycle, a vocabulary of the scope), and C8.8 makes a
declared code that no path raises a defect, so a service cannot carry every
row. The kit therefore gives each row a binding: `every` where the contract
gives every service the condition through another of its rules, so that no
service is without the code; `conditional` where the condition arises only in
a service that has what the row names. A row of binding `conditional` that a
service does not carry is declared in its profile, `<CODE> not carried`, with
the reason, as `NOT_CARRIED` did in the services' tests. The codes a service
adds beside the table are its own and stay in it (C8.7: "a service adds a
code only by declaring it"); none is in the canonical table.

The form is a canonical table, not a Java source of a new family: C8.5 makes
`surface.RefusalCode` the one catalogue of a service, a single enum that holds
the shared codes and the service's own, so no canonical source of the shared
part can be a file the service carries as a copy without either a second
catalogue (against C8.5 and C2.4) or a copy that differs in every service
(against C4 and the byte-for-byte drift probe). ADR-0027 C4 is met in its
other half: one canonical expectation in the kit, under its checksum, against
which the service's own code table is measured. The table is transcribed from
C8.7 of the contract at platform-specs `963f688` and from no service.

"Line" is the line of the row in `code-conventions/service-contract.md` at
that commit. "m", "w", "d": carried by memory (in `ReasonCatalogue`, memory
has no `RefusalCode`; read from memory's own `SharedCodeTableTest`), worklist
and dispatch (`surface.RefusalCode`) at the commits of the measurement (memory
4608cf9, worklist 3af4098, dispatch e283d03), with the status where it
differs; "-" not carried.

| Code | Status | Line | Binding | Why the binding | m | w | d |
|---|---|---|---|---|---|---|---|
| `PAYLOAD_MALFORMED` | 400 | 190 | every | Every service takes a JSON body on REST (C3). | yes | yes | yes |
| `ADDRESS_MALFORMED` | 400 | 191 | every | Every service parses addresses (C3.2, C2.4 `AddressParser`). | yes | yes | yes |
| `ADDRESS_TRUNCATED` | 405 | 192 | every | Every service carries collection addresses, at which a write without an identifier can arrive (C3). | yes | - (`WRITE_ON_TRUNCATED_ADDRESS` 405) | - (answered as `VERB_NOT_CARRIED`) |
| `ARGUMENT_UNKNOWN` | 400 | 193 | every | C7.8. | yes | yes | yes |
| `ARGUMENT_MISSING` | 400 | 194 | every | Every call declares its mandatory arguments (C5). | yes | yes | yes |
| `ARGUMENT_INVALID` | 400 | 195 | every | Every argument has a declared form (C5, C7). | yes | yes | yes |
| `HEADER_INVALID` | 400 | 196 | every | C14.5. | yes | yes | yes |
| `VALUE_UNDECLARED` | 422 | 197 | conditional | Only where an argument takes a value from a scope's vocabulary. | yes | yes | - |
| `PREDICATE_UNKNOWN` | 422 | 198 | conditional | Only where a filter names fields a scope declares. | - | yes | - |
| `SELECTOR_UNDECLARED` | 422 | 199 | conditional | Only where scopes declare selectors (ADR-0012). | - | yes | yes |
| `SELECTOR_WITHDRAWN` | 422 | 200 | conditional | As `SELECTOR_UNDECLARED`. | - | yes | yes |
| `VERB_NOT_CARRIED` | 405 | 201 | every | C3.3, C8.3. | yes | yes | yes |
| `CONFLICT_TOKEN_MISSING` | 428 | 202 | every | C10.1, C10.3. | yes | yes | yes |
| `CONFLICT_TOKEN_STALE` | 412 | 203 | every | C10.3. | yes | - (`CONFLICT` 412) | yes |
| `ADDRESS_OCCUPIED` | 409 | 204 | conditional | Only where a caller names the address it creates. | - (`ALREADY_EXISTS` 409) | - | - |
| `IDEMPOTENCY_KEY_REUSED` | 409 | 205 | every | C10.4. | yes | yes | yes |
| `CLAIM_HELD` | 409 | 206 | conditional | Only where an object is held. | - | - | yes |
| `CLAIM_ABSENT` | 409 | 207 | conditional | As `CLAIM_HELD`. | - | - | yes |
| `RECEIPT_WRONG` | 409 | 208 | conditional | Only where a hold issues a receipt. | - | - | yes |
| `DRAW_EMPTY` | 409 | 209 | conditional | Only where a call draws. | - | - | - |
| `TRANSITION_REFUSED` | 409 | 210 | conditional | Only where an object has a lifecycle. | - | yes | yes |
| `ROLE_INSUFFICIENT` | 403 | 211 | conditional | Only where a service has permissions beside read and the one a call declares. | - | yes | yes |
| `SCOPE_READ_ONLY` | 403 | 212 | every | Every service has the read permission `<service>.<object>.read` (ADR-0053, REQ-0017). | yes | yes | yes |
| `PROCESS_RULE_VIOLATED` | 403 | 213 | conditional | Only where a service carries process rules (DEC-0054). | - | - | - |
| `ACTOR_DELEGATED` | 403 | 214 | conditional | Only where a call is reserved for a person (DEC-0053, C15.6). | - | - | - |
| `SCOPE_LOCKED` | 409 | 215 | every | Every service writes into scopes of the platform, which can be locked (C8.7, `isolation.PermissionBeforeLockProbe`). | yes | yes | yes |
| `PAGE_SIZE_REJECTED` | 400 | 216 | every | C9.1. | yes | yes | yes |
| `CURSOR_FOREIGN` | 400 | 217 | every | C9.1. | yes | yes | yes |
| `CURSOR_MALFORMED` | 400 | 218 | every | C9.1. | yes | yes | yes |
| `SORT_UNDECLARED` | 400 | 219 | every | C9.1 (`sort`). | yes | yes | yes |
| `NOT_FOUND` | 404 | 220 | every | C8.4. | yes | yes | yes |
| `UNEXPECTED_FAILURE` | 500 | 221 | every | C8.3. | yes | yes | yes |

The members of `data` are the list of C8.7 at the same commit, `addresses`
included (added 2026-12-07), in the contract's order.

### Where the three probes run

All three ship in `kumbuka-guards-static`, which every profile artefact
brings, so every repository that pins the kit gets them. `CopiedProbeProbe`
and `TestScopeProbe` hold for every repository, because C9 and C11 bind every
consumer of the kit: they run for `service`, `router` and `edition` alike.
`SharedCodeTableProbe` is bound by `service` alone: the router is bound by
C8.6 and not by C8.7 (C26), and an edition repository builds on the catalogue
of its community service. In this repository, `adoption` runs all three against
itself (the first two in the execution `kumbuka-guards`, proven by
`SurefireRanTheProbesTest`; `TestScopeProbe` after `package` against its JAR
in `kumbuka-guards-packaged`, proven by `SurefireRanThePackagedProbeTest`),
and `fixture-service` runs `TestScopeProbe` against `target/quarkus-app`, the
program its image and the image of `adoption` are built from. The fixture
service carries planted defects and no conformant code table or test tree of
a service, so the other two do not run against it.

### The cases of `SharedCodeTableTest`

| Case of `SharedCodeTableTest` | Services | In the kit |
|---|---|---|
| every code of the table the service carries has the table's status | m, d | `SharedCodeTableProbe`, target `<CODE> status`; red proof `the_probe_is_red_against_a_status_other_than_the_tables` |
| a code of the table the service does not carry is listed in `NOT_CARRIED` with its reason | m, d | `SharedCodeTableProbe`, target `<CODE> not carried`, declared in the profile with the reason, admitted for a row of binding `conditional` alone; red proofs `the_probe_is_red_against_a_missing_shared_code`, `the_probe_admits_no_departure_for_a_code_every_service_carries`, green `the_probe_is_green_against_the_sound_case` |
| every member a refusal's `data` can carry is in the list of members | m, d | `SharedCodeTableProbe`, target `data.<member>`, no departure; red proof `the_probe_is_red_against_a_member_outside_the_list` |
| every member a row names is in the list of members | m, d | `CanonicalCodeTable` refuses a row naming a member the list lacks (`CanonicalCodeTableTest`): a fact of the canonical table, held in the kit's build |
| the copy of the table is the contract's | m, d (a verbatim copy in the test tree) | the canonical table under `SHA256SUMS`, held against a second transcription of C8.7 in `CanonicalCodeTableTest`; red proof `the_probe_is_red_against_a_changed_canonical_table` |
| every code the service carries is in the table or in `SERVICE_CODES`, and every code declared there is carried | m, d | Not carried. `SERVICE_CODES` restated the service's own enum in its test tree; C8.7 lets a service add a code by declaring it, which is the constant itself, and C8.5 (`declaration.RefusalCatalogueGuardProbe`) holds that each is declared with its message and remedy. A list in the profile would be a second copy of the catalogue. |
| the codes decided before the route (`BEFORE_THE_ROUTE`) are those the rule on `attempted` names | m, d | Not carried as such: the constant restated the rule in the service's tree. The rule on the wire, `HEADER_INVALID` and `NOT_FOUND` without `attempted` and every refusal after the route with it, is `wire.AnswerShapeConformanceProbe`. |
| the codes named for run E (`RENAMED_IN_RUN_E`), their statuses and that the list says so when empty | m | Not carried: memory's temporary list of its own renamings. In the kit a renamed code is a missing shared code; memory declares the conditional ones it does not carry, and a row of binding `every` admits none, so the renaming is the finding of step M. |

### Classes that copy a probe: the measure of a copy

A class is a copy of a probe where its body, normalised (comments, package
and import declarations, whitespace taken out; every literal one token, the
class's own name `SELF`; every other identifier kept), shares at least 40 runs
of ten tokens with one probe of the kit, and these are at least a fifth of the
class's runs or of the probe's. The bounds come from the measurement of
2026-12-12 over the test trees of memory, worklist and dispatch against the
probes of the kit (`static` and `probes`): the 456 test classes under no name
of the list share at most 0.11 of either side with any probe (memory's
`contract/Views` with `ClockUsageProbe`), though a long test can share many
runs with a long probe (dispatch's `surface/VerbSurfaceConformanceIT` 122 with
`VerbSurfaceConformanceProbe`, a twelfth of each); the guards the kit replaced
that the share finds lie between 0.29 and 0.57, up to 566 runs. The share
separates the two; the count keeps a class of a few lines from counting as a
copy for a handful of runs. A copy taken as it stands shares every run. The
probe never loosens to spare a class: a test of the service's own that crosses
the bound is renamed and rewritten, or declared with its reason.

## Conditional probes

Which probes a profile binds stands in its manifest (the profiles above,
`core/src/main/resources/ai/kumbuka/guards/core/profiles/`). A probe the
profile of a repository does not bind is skipped before any of its tests runs,
with the reason that the manifest does not list it: Surefire and Failsafe
report it as skipped, the kit's harness as failed. That is how
`edition.EnterpriseCatalogueAbsenceProbe` and `refusals.SharedCodeTableProbe`
run for `service` alone; until step K5 each of them aborted itself against
another profile, and the manifests replaced that check.

Within a profile, two probes, one half of a third and one test of a fourth
run only where a condition holds, as their binding in the manifest says:

- `surface.VerbSurfaceConformanceProbe` runs where the profile sets
  `settings.VerbSurfaceConformanceProbe.administrationSurface: true`, which a
  service that keeps scope vocabulary through an administration surface sets
  (C1.6). The same switch adds `AdministrationSurface` to the names of
  `SharedClassNamesProbe`. A service that carries `surface.AdministrationSurface`
  and does not set the switch is red, not skipped.
- The role half of `permissions.PermissionConformanceProbe` runs where the
  profile names a role source under `roleSource`.
- The second test of `wire.IdempotencyProbe`, a repeat after the object is
  gone, runs where the probe fixture names a `remove`.

The profile `edition` (since 0.1.2) binds four probes to what the closed
module carries, read off its code and its tree; no setting turns a condition,
so no repository can switch the text or the token duty off, and a service or
the router is held to all four as before:

- `texts.MessagePlaceholderTypeProbe` and `texts.PositivePhrasingLintProbe`
  are `conditional`: they run where the module carries a `@MessageBundle`
  under its base package, then in full (the lint with its `floor` required),
  and are aborted with their reason where it carries none.
- `texts.MessageBundleProbe` stays `every`: a closed module without a bundle
  is no finding, and the prose literal rule of C12.1, the SQL packages, the
  `@Localized` bundle and the locale file hold as for a service, as do the
  rules over a bundle the module carries.
- `time.ClockUsageProbe` stays `every`: its Java half holds in full; its
  database half runs where the module carries a migration line (one set under
  `settings.SourceTree.migrationLines`, a location of
  `quarkus.flyway.locations`, or the default `db/migration`), then with
  `tokenColumns` required, and yields nothing and asks for nothing without one.

Where the condition does not hold, the test is aborted with the reason
(`Assumptions`), which Surefire reports as skipped with that reason and the
kit's harness as failed: a probe that does not run is never reported as
passed. The red proof of each conditional probe has a case with the
condition not set, and the red proofs of the two probes bound by `service`
alone have a case against another profile.

## Classified, not probed here

The candidates of the second build order that are no probe of this kit, and
where each belongs. (b) stays in the service: it checks the service's own
surface or vocabulary. (c) is a unit test of production code every service
carries as a copy: it belongs to the canonical sources and their drift probe
(step K4). (d) needs the running application or its database: it belongs to
the black-box probes (step K3).

| Candidate | Services | Class | Target | Why |
|---|---|---|---|---|
| `SelectorTableAccessTest` | w | b | the service | Holds worklist's one write of a table it keeps for an image rollback, until its contraction release. |
| `RefusalCodeTest` | d | b | the service | Holds which kernel reasons of dispatch are told under which code. |
| `CallerActorTest` | m, d | b | the service | Unit test of the service's own derivation of the actor from the identity, with its own codes. |
| `RouterFormTest` | m | b | the service | Holds memory's answer shapes against the shapes the router names for memory. |
| `VocabularyPermissionTest` | w | b | the service | Holds worklist's doors of the administration surface against its roles. |
| `InterimRolePermissionsTest` | d | b | the service | Holds dispatch's interim role source (an identity augmentor), which has not the form of the role half of `PermissionConformanceProbe`; it ends with the resolver of REA-0013 S6. |
| `VerbSurfaceConformanceTest`, the service-specific part | w | b | the service | The colon verbs of its routing table, the count and classes of its verbs, its query selector and its tool list against its own verb set. The closure of both files is `VerbSurfaceConformanceProbe`. |
| `DeclarationVersionTest` | m | c | K4, done | Unit test of `CanonicalJson`, the canonical form of the declaration's version (C5.3), which every service carries as an identical class. Carried into `template-copies` as `surface.DeclarationVersionTest`, against the canonical source, which computes the form by RFC 8785's implementation. |
| `PermissionRefusalTest` | w | d | probed in K3 | The code a permission refusal answers with (C8.7, REQ-0017) is decided by a class every service builds its own way; the kit probes it on the wire: `isolation.PermissionRefusalProbe`. |
| `TenancyConfigurationGuardTest` m, `TenantConfigurationGuardTest` w, `TenancyConfigurationRefusalTest` d, the refusal cases | m, w, d | c | K4, done | Unit tests of `TenancyConfigurationGuard`, a class of the tenancy template (C19.1). Merged into `template-copies` as `tenancy.TenancyConfigurationGuardTest`. The shipped-file half is `TenancyConfigurationGuardProbe`. |
| `IdentityConfigurationGuardTest`, the refusal cases | m, w, d | b | the service | Unit tests of the service's own start check refusing a wrong claim and an absent audience. The shipped-file half is `IdentityConfigurationGuardProbe`. |
| `SurfaceDeclarationGuardTest`, the refusal cases | m, w, d | b | the service | Unit tests of the service's own `DeclarationGuard` against planted documents, through its own API. The rule over the served document is `SurfaceDeclarationGuardProbe`. |
| `RefusalCatalogueGuardTest`, the refusal cases | w, d | b | the service | Unit tests of the service's own catalogue check. The rule over the served catalogue is `RefusalCatalogueGuardProbe`. |
| `BundleKeyTest` | d | a | probed already | Every key of a bundle has its method and every method its key: `texts.MessageBundleProbe` of the first build order holds both directions. |
| `RemedyWordingTest` | m | a | probed already | Every remedy is an instruction: `texts.PositivePhrasingLintProbe` reads `remedy.properties` with a word list that holds every word of this test's list. |

Out of this order by its own terms: `SharedCodeTableTest` (m, d) and
`TenancyTemplateDriftTest` (d) are drift probes of canonical sources (K4).
`TenancyTemplateDriftTest` is merged into `templates.TemplateDriftProbe`
(first build order of step K4); `SharedCodeTableTest`, the shared code table
of C8.7, is `refusals.SharedCodeTableProbe` against the canonical table
`canonical/refusal/shared-codes.tsv` (second build order of step K4, "The
shared code table" and "The cases of `SharedCodeTableTest`").

## The service skeleton of the second build order of step K5

The module `skeleton` holds the template of a service repository and
`SkeletonGenerator`, which writes it for a service name and a base package
(README.md, "How a new service starts: the skeleton"); the module
`skeleton-proof` writes the service `sample` (base package `ai.kumbuka.sample`)
in every build of the kit and builds it with the maven-invoker-plugin as its
own Maven project, against the artefacts of the build. No probe is new and no
manifest changes: the written service is held to the manifest of the profile
`service` as it stands.

| What | Where | Proven by |
|---|---|---|
| Placeholders replaced, none left; a target that is not empty refused; a service name or base package out of form refused; the copies of the canonical sources at the checksums of `canonical/SHA256SUMS`; no probe of the kit in the template | `SkeletonGenerator` | `SkeletonGeneratorTest` (module `skeleton`) |
| Every static probe the profile binds green against the written tree, the probe of the packaged program against its `target/quarkus-app` | the build of `target/it/sample/backend` | `GeneratedSkeletonTest` (module `skeleton-proof`), from the reports of that build |
| Every black-box probe green against an image built from the written tree, the declaration probes against the declaration its `DeclarationFileIT` writes | the same build, with Docker | `GeneratedSkeletonTest`, from the Failsafe reports |
| The board entry: no failing probe, `VerbSurfaceConformanceProbe` the one skipped probe, with its reason | `target/kumbuka-guards/board-entry.json` of that build, written with `--check` | `GeneratedSkeletonTest` |

### The departures of the skeleton's profile

The departures every service of the skeleton's form makes, and no other; the
service name and base package stand for those of the written service.

| Departing probe | Target | Reason | Rule |
|---|---|---|---|
| `RawSqlArchitectureProbe` | `tenancy.TenantDatabaseBinding native 1` | The transaction-local binding is `set_config`, a function call JPQL has no form for. | C17.2, C19.4 |
| `RawSqlArchitectureProbe` | `tenancy.TenantMigrationCallback native 1` | The binding before a migration is `set_config` on Flyway's connection, outside any entity manager. | C17.2, C18.1 |
| `RefusalCatchProbe` | `tenancy.TenantRequestFilter` | `AutoCloseable.close` declares `Exception`; a failed unbind becomes a failure of the request. | C8.2 against C19.1 |
| `PersistenceBoundaryProbe` | `tenancy.StringUuidConverter` | The tenant converter is a class of the tenancy template, which C17.1 does not name. | C17.1 against C19.1 (gap above) |
| `SharedCodeTableProbe` | `<CODE> not carried` for `VALUE_UNDECLARED`, `PREDICATE_UNKNOWN`, `SELECTOR_UNDECLARED`, `SELECTOR_WITHDRAWN`, `ADDRESS_OCCUPIED`, `CLAIM_HELD`, `CLAIM_ABSENT`, `RECEIPT_WRONG`, `DRAW_EMPTY`, `TRANSITION_REFUSED`, `ROLE_INSUFFICIENT`, `PROCESS_RULE_VIOLATED`, `ACTOR_DELEGATED` | The skeleton has no occasion for the row's condition: no vocabulary of a scope, no filter, one fixed selector, allocated addresses, no hold, no receipt, no draw, no lifecycle, a read and a write permission alone, no process rule, no call reserved for a person. | C8.7, the rows bound `conditional` (C8.7 against C8.8, gap above) |

Settings, not departures: `RedStateAnnotationProbe.minimumGates: 0`, because
the gates of the skeleton are the probes of the kit, and the floor of
`PositivePhrasingLintProbe` just below the count of its instructing texts.

### What the skeleton showed of the kit

Two defects of the kit showed at the written service and are mended in this
order, neither weakening what is checked:

- `wire.UnexpectedFailureProbe` read a log line as carrying the message of the
  failure where it held the word `Connection`, and the class name the line
  must carry (C8.3, C13.2) was
  `org.hibernate.exception.JDBCConnectionException`. The probe now takes the
  fully qualified class names out of the line before it looks for `jdbc:`,
  `Connection` and `refused`; a message such as `Connection refused` is found
  as before (`UnexpectedFailureLineTest`).
- `BoardReport` read the reason of a skip from the attribute `message` alone,
  which Surefire writes for a disabled test; for a test aborted by an
  assumption -- a conditional probe whose condition is not met -- it writes the
  reason into the text of the element, and the entry said "skipped without a
  reason". It now reads that text as well (`BoardReportTest`).

### What the review of the release showed

The review of the release state 0.1.0 found seven defects, and the review of
their mending an eighth, each mended with a test that was red before the
mending and is green after it:

- **An unbind out of order left the request's bindings on the thread.** Where
  the code of a request bound a second tenant over the request's and left it
  open, the unbind in `TenantRequestFilter` failed out of order and left both
  entries on the pooled thread, so `current()` answered the second tenant for
  the next request. The response filter now empties the thread after the
  unbind whatever its outcome (`TenantContext.clearThread()`, canonical); the
  failure stays a 500. `ThreadLocalTenantContext` matches a closing handle by
  identity rather than by tenant, so a handle whose binding ended with its
  request does not pop a binding of the same tenant that a later request made
  (`TenantRequestFilterTest`, `TenantBindingEdgeCaseTest`).
- **A binding without its stored handle stayed on the thread.** The response
  filter returned before emptying the thread where the request property that
  holds the handle was absent -- removed by the request's code, or never
  stored because storing it failed after the bind -- so the request's binding
  stayed on the pooled thread. The response filter now empties the thread on
  every path, closing a handle first where there is one, its failure still a
  500; and the request filter empties the thread and rethrows where storing
  the handle fails (`TenantRequestFilterTest`).
- **A second tenant in one transaction switched the transaction.**
  `TenantDatabaseBinding` logged a second, different tenant and ran
  `set_config` again. It now logs it and refuses it with an
  `IllegalStateException`, without a second `set_config`; the same tenant
  again is still a no-op (`TenantBindingEdgeCaseTest`, and
  `TenantBindingEdgeCaseIT` against PostgreSQL 16 under the roles of a
  deployment: after the refused attempt `current_setting('app.tenant_id')`
  is still the first tenant).
- **A symbolic link led the sync tool's writes out of the source root.**
  `TemplateSync` now confines every copy path to the source root before it
  writes anything, and refuses, writing nothing, a path through a link or one
  that resolves outside the root (`TemplateSyncTest`).
- **`VerbName` promised more than anything holds.** Its comment said a name
  is built from the declaration alone, never from a request; no probe holds
  the callers of the factory. The comment now names what the compiler and
  `MessagePlaceholderTypeProbe` hold -- a private constructor and a factory
  reachable from `surface` alone -- and leaves which code of `surface` calls
  the factory with what to review.
- **The conditions of the code table were shortened.** Seven rows of
  `refusal/shared-codes.tsv` carried a shortened condition; every row now
  carries the wording of C8.7 (`CanonicalCodeTableTest` holds all 32 against a
  list written out apart from the table). The rows of C8.7 are the same at
  `963f688`, which the table names, and at `0334b81`.
- **A later failed report of a probe was hidden behind an earlier passed
  one.** `BoardReport` read the first `TEST-<class>.xml` of a probe among the
  report directories. It now reads every report of the probe: the probe passes
  only where each passes (`BoardReportTest`).
- **A passed report of an earlier build counted.** A probe that did not run in
  this build passed on a report left in an uncleaned `target`. A report now
  counts only where it was written at or after the start of the build, by
  default the start of the process `BoardReport` runs in, which through
  `exec:java` is the Maven process of the build; `--since` names another
  moment (README.md, "The board entry"; `BoardReportTest`).

### Conditional probes in the skeleton

`VerbSurfaceConformanceProbe` is the one probe the skeleton does not run: it
keeps no scope vocabulary and carries no `AdministrationSurface`, so its
profile sets no switch and the probe is skipped with its reason, and stands
under `skippedProbes` of the board entry. `PermissionConformanceProbe` runs
both halves, the profile naming the role source `platform.SystemRoles`;
`IdempotencyProbe` runs its second test, the fixture naming a removal.

## Running order in a service

All static probes, the drift probe of step K4 included, run in the Surefire
execution `kumbuka-guards` in the `test` phase, except the six of the package `declaration`, which read the
declaration (and the tool list) the build writes and run in
`kumbuka-guards-declaration` after the integration tests, and
`packaged.TestScopeProbe`, which reads the packaged program and runs in
`kumbuka-guards-packaged` after `package`. The black-box probes
of the packages `wire` and `isolation` run in the Failsafe execution
`kumbuka-guards-probes` in the `integration-test` phase, against the image and
the database it migrated (README.md, "How a service uses it").
