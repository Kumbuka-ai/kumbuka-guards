<!--
Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
SPDX-License-Identifier: AGPL-3.0-only
This file is part of Kumbuka and is licensed under the GNU Affero
General Public License v3.0 only. See the LICENSE file in the
repository root for the full licence text.
-->
# Catalogue of the probes

Every probe of the kit, the rule of the service contract
(`code-conventions/service-contract.md` in platform-specs) it checks, what it
reads, and the fixture that shows it red. A probe is observed red against its
planted fixture in `fixtures` on every build of the kit (ADR-0027 C10).

## How to read this catalogue

- **Module**: the artefact the probe ships in. All probes below are in
  `kumbuka-guards-static`, package `ai.kumbuka.guards.statics` and the
  subpackage named in the probe column.
- **Settings**: the keys the probe reads under `settings.<Probe>` of the
  profile. A key it does not read is refused. Paths of the module are read from
  `settings.SourceTree` (see README.md).
- **Departures**: whether the profile may declare a departure (`exceptions`),
  and what its target is. Where the contract closes the rule for every service,
  the probe admits none and reports every declared one. A declared departure
  the service no longer makes is reported as well.
- **Fixture**: the case under `fixtures`, package
  `ai.kumbuka.guards.fixtures.<case>`, with its red proof
  `<Probe without the suffix>RedProofTest`.
- **Origin**: the service guards the probe merges. All three services carried
  each of these guards under the name in the column, in
  `backend/src/test/java/ai/kumbuka/<service>/architecture/` of kumbuka-memory
  (m), kumbuka-worklist (w) and kumbuka-dispatch (d).

**Names.** Each probe keeps the name of the guard it merges, with the suffix
`Test` replaced by `Probe`. The suffix is the kit's convention (README.md): no
default Surefire pattern matches it, so a probe runs only where a build scans
the artefact for it on purpose, against a profile. No probe is renamed beyond
the suffix, none is merged with another and none is split. The helper
`SourceTree` that all three services carried is the kit helper
`ai.kumbuka.guards.statics.SourceTree`, and no probe.

## Probes of the first build order of step K2

| Probe | Contract rule | What it checks | Settings | Departures | Fixture | Origin |
|---|---|---|---|---|---|---|
| `time.ClockUsageProbe` | C20.1 (with C10.1) | In the compiled production classes, no `now()` of a `java.time` type without a `Clock`, no `System.currentTimeMillis()`, `new Date()` or `Calendar.getInstance`, no system clock outside the producer; calls and method references alike. In the migrations, replayed per line in Flyway's order, no column default and no trigger that sets a token column to a time of the database. | `tokenColumns` (required, `table.column`, …), `producer` (default `domain.ServiceClock`), `schema` (default `quarkus.flyway.default-schema`, else the service name) | yes: a class (fully qualified), or `table.column default`, `table.column trigger <name>` | `clock` | `ClockUsageTest` m, w, d |
| `tests.CounterProbeIndependenceProbe` | C22.5 | A class of the test tree marked as a counter-probe imports no type the main tree declares, names none by its qualified name and uses none of its own package. | `marker` (default `CounterProbe`), `minimumProbes` (default 1) | yes: the counter-probe (fully qualified) | `counterprobe` | `CounterProbeIndependenceTest` m, w, d |
| `declaration.DeclarationShapeProbe` | C5.3, C5.4, C5.5, C5.8 | The declaration the build writes (`target/declaration.json`) against the kit's schema `declaration-shape.schema.json`: every level closed, `shape_version` `"3"`, `rule_carrying` present, reasons with `message_pattern`, `messages`, `remedy`; beyond the schema no `null` member, a default in its own type, `value_descriptions` naming the values in order, selector values with hyphens, `message_pattern` equal to the first template. The check is public as `DeclarationShape.violations` for a black-box probe. | `SourceTree.declaration` | no: one shape for every service (C5.5) | `declaration` | `DeclarationShapeTest` m, w, d, and the three schemas `contract/declaration-shape.schema.json` |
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
| `texts.PositivePhrasingLintProbe` | C12.5 | The instructing bundle files the service has (`remedy`, `next`, `tool`, `argument`, `value`, `protocol`) carry none of the words of DEC-0043 R21; more texts are read than the floor. | `floor` (required); `MessageBundleProbe.messages` | no: the lint keeps no list of exceptions | `phrasing` | `PositivePhrasingLintTest` m, w, d |
| `tests.RedStateAnnotationProbe` | C22.4 | Every gate of the test tree (a class with tests in a gate package or with a gate word in its name) carries an assertion whose description holds the marker. | `gatePackages` (default `architecture`), `gateWords` (default `Architecture, Guard`), `marker` (default `RED STATE`), `minimumGates` (default 1) | yes: the gate (fully qualified) | `redstate` | `RedStateAnnotationTest` m, w, d |
| `refusals.RefusalReasonFormProbe` | C8.6 | Every code of the `Reason` enums of the exception types, of an exception's `reason()`, and of `surface.RefusalCode` (which must exist) is upper case, at least two segments, its first none of `NOT`, `NOTHING`, `NO`, `NONE`, `ALREADY`; `NOT_FOUND` and `UNEXPECTED_FAILURE` are the closed exceptions. | none | no: the list of exceptions is closed (C8.6) | `refusals` | `RefusalReasonFormTest` m, w, d |
| `tests.TestTaxonomyProbe` | C22.1, C22.2, C22.3 | Every test class (with its nested classes) carries `Test`, `ModuleTest` or `IT`; a `*Test` has no Mockito, no container, no injection; a `*ModuleTest` no container; an `*IT` is a `@QuarkusTest`/`@QuarkusMainTest` with a test resource that starts the database, or starts the database itself. | `minimumTestClasses` (default 1) | yes: the test class (fully qualified) | `taxonomy` | `TestTaxonomyTest` m, w, d |
| `declaration.ToolNameProbe` | C4.2 | In the declaration the build writes, every REST name is a verb, every identity and call is `<service>_<rest name>`; the tool list of the service equals the identities, each once; where a catalogue is set, both equal it. | `toolNames` (default `adapter.mcp.McpTools#names`), `catalogue`; `SourceTree.declaration` | yes: the identity or tool name | `toolname` | `ToolNameTest` m, w, d |
| `layers.ValidationPlacementProbe` | C1.2 (with C1.3) | Bean Validation constraints, as written in the main sources, only in `adapter.payload` and `adapter.mcp`; none whose arguments name a scope, selector, vocabulary, term or axis. | none | yes: the class (fully qualified) | `validation` | `ValidationPlacementTest` m, w, d |

## Running order in a service

All probes run in the Surefire execution `kumbuka-guards` in the `test` phase,
except the two of the package `declaration`, which read the declaration the
build writes and run in `kumbuka-guards-declaration` after the integration
tests (README.md, "How a service uses it").

## Still to come

The second build order of step K2 adds the guards that only some services
carry (among them `EntryPathTest`, `SharedClassNamesTest`,
`RefusalCoverageTest`, `VocabularyFormTest`, the permission guards,
`ToolSchemaProjectionTest`, the guards under `tenancy/` and `surface/` and the
static tests under `contract/`). Steps K3 to K5 add the black-box probes, the
canonical sources with their drift guard, and switch the guard column of the
contract to the classes of this catalogue.
