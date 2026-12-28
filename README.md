<!--
Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
SPDX-License-Identifier: AGPL-3.0-only
This file is part of Kumbuka and is licensed under the GNU Affero
General Public License v3.0 only. See the LICENSE file in the
repository root for the full licence text.
-->
<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://raw.githubusercontent.com/Kumbuka-ai/kumbuka-designsystem/main/assets/brand/kumbuka-logo-white.svg">
    <img src="https://raw.githubusercontent.com/Kumbuka-ai/kumbuka-designsystem/main/assets/brand/kumbuka-logo-navy.svg" alt="kumbuka.ai" width="200">
  </picture>
</p>

<h1 align="center">kumbuka-guards</h1>

<p align="center">
  <b>One set of guards, run against every service.</b><br>
  The conformance kit of Kumbuka: the executable form of the service contract,
  pinned in test scope by every service and run in its own build.
</p>

<p align="center">
  <a href="https://github.com/Kumbuka-ai/kumbuka-guards/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/Kumbuka-ai/kumbuka-guards/ci.yml?branch=main&style=flat-square&label=CI&color=FF5B1F" alt="CI"></a>
  <a href="https://github.com/Kumbuka-ai/kumbuka-guards/actions/workflows/security.yml"><img src="https://img.shields.io/github/actions/workflow/status/Kumbuka-ai/kumbuka-guards/security.yml?branch=main&style=flat-square&label=security&color=FF5B1F" alt="security"></a>
  <a href="https://github.com/Kumbuka-ai/kumbuka-guards/releases"><img src="https://img.shields.io/github/v/release/Kumbuka-ai/kumbuka-guards?style=flat-square&color=15233F&label=release" alt="release"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-AGPL--3.0--only-FF5B1F?style=flat-square" alt="License: AGPL-3.0-only"></a>
  <img src="https://img.shields.io/badge/Java-21-15233F?style=flat-square&logo=openjdk&logoColor=white" alt="Java 21">
  <img src="https://img.shields.io/badge/ArchUnit-1.4.1-15233F?style=flat-square&logoColor=white" alt="ArchUnit 1.4.1">
  <img src="https://img.shields.io/badge/Testcontainers-PostgreSQL_16_%C2%B7_Keycloak_26-15233F?style=flat-square&logo=docker&logoColor=white" alt="Testcontainers">
  <img src="https://img.shields.io/badge/status-pre--beta-C07B1E?style=flat-square" alt="Status: pre-beta">
</p>

<p align="center">
  <a href="#quick-start">Quick start</a> ·
  <a href="#what-the-guards-check">What the guards check</a> ·
  <a href="docs/adopting.md">Adopting the kit</a> ·
  <a href="CATALOGUE.md">Catalogue</a> ·
  <a href="#license">License</a>
</p>

> [!NOTE]
> **Status: pre-beta.** The contract the kit enforces is settled; the probes
> the [catalogue](CATALOGUE.md) plans are built in later releases. Every
> guard enters the kit with the fixture that proves it can fail.

## Why

Every Kumbuka service is bound by the same service contract: the same REST and
MCP surface rules, the same refusal catalogue, the same serialisation, logging,
tenancy and test rules. A rule that only lives in prose drifts; a guard copied
into each service drifts too, because it can be bent to fit the service it is
meant to check.

This repository holds the executable form of that contract, **once**. A service
pins one profile artefact of the kit in test scope, describes itself in a small
guard profile, and runs `mvn verify`. **A service is conformant when the guards
of this kit, at the version it pins, run green against it.** A red guard means
the service deviates; the fix belongs in the service, or, where the contract is
wrong, in the contract. Never in the guard.

## Highlights

- **One expectation, one place.** Services carry no copies of the probes;
  Surefire and Failsafe find them in the kit's artefacts, and a guard refuses a
  copied probe under any name.
- **Static and black-box.** 42 static probes read the code, configuration and
  build output; 29 black-box probes start the service image with Testcontainers
  and drive it over REST and MCP, and read the database it migrated.
- **Tenant isolation measured, not assumed.** Row level security, fail-closed
  policies, the database roles and their grants are probed against the real
  PostgreSQL the image migrated, with tokens from a real Keycloak.
- **Departures are declared, never hidden.** Every exception in the guard
  profile carries its written reason; a declared departure the service no
  longer makes is reported.
- **Test scope only.** The kit never reaches a service's packaged program, and
  a probe of the kit checks exactly that.
- **Every guard observed red.** Each probe is run against a planted defect in
  this repository's CI before it is released.
- **A skeleton for new services.** A generator writes a new service repository
  that is green against every probe of its profile from the first build.

## How it works

```mermaid
flowchart LR
    kit["kumbuka-guards profile artefact, test scope"]
    subgraph svc["Service repository: mvn verify"]
        profile["guard profile kumbuka-guards.yaml"]
        fixture["probe fixture kumbuka-guards-probe.yaml"]
        sure["Surefire: static probes"]
        fail["Failsafe: black-box probes"]
        board["BoardReport"]
    end
    subgraph tc["Testcontainers"]
        image["service image"]
        pg[("PostgreSQL 16")]
        kc["Keycloak, kit realms"]
    end
    kit --> sure
    kit --> fail
    profile --> sure
    profile --> fail
    fixture --> fail
    fail --> image
    image --> pg
    image --> kc
    sure --> board
    fail --> board
    board --> entry["board-entry.json"]
```

1. **Pin** one profile artefact as a test-scoped dependency at a released
   version.
2. **Describe the service** in the guard profile (base package, service name,
   image and environment, every declared departure with its reason) and the
   probe fixture (which calls create, write, read and list an object).
3. **Run `mvn verify`.** Surefire runs the static probes, Failsafe the
   black-box probes; a probe the profile does not bind is reported as skipped,
   never as passed.
4. **Write the board entry**: the pinned kit version, the profile, and the
   probes that do not pass.

## Quick start

The kit is published to GitHub Packages under the group `ai.kumbuka`
(`https://maven.pkg.github.com/Kumbuka-ai/kumbuka-guards`). Maven needs a
token with `read:packages` for that repository in its `settings.xml`.

**1. Pin exactly one profile artefact**, in test scope, and nothing else of the
kit:

```xml
<dependency>
    <groupId>ai.kumbuka</groupId>
    <artifactId>kumbuka-guards-service</artifactId>
    <version>0.1.5</version>
    <scope>test</scope>
</dependency>
```

**2. Add the guard profile** as `src/test/resources/kumbuka-guards.yaml`:

```yaml
profile: service            # service · router · edition
service: memory             # the service name, lower case
basePackage: ai.kumbuka.memory
exceptions:                 # every departure, each with its written reason
  - guard: ClockUsageProbe
    target: memory.updated_at default
    reason: Kept for the image before the clock moved into the application.
settings:
  Image:
    name: kumbuka-memory:probe
```

**3. Let Surefire and Failsafe find the probes** in the kit's artefacts with
`dependenciesToScan`, add the probe fixture
`src/test/resources/kumbuka-guards-probe.yaml`, and write the copies of the
canonical sources with the sync tool. The complete executions, the fixture
format and every setting are in **[docs/adopting.md](docs/adopting.md)**.

**4. Run it:**

```
mvn verify
```

The black-box probes need Docker. Where none is reachable they are reported as
skipped, never as passed.

**Starting a new service?** Do not copy another service: write it from the
skeleton, run from a checkout of the kit at the version the service is to pin,
after `mvn install`:

```
mvn -f skeleton/pom.xml org.codehaus.mojo:exec-maven-plugin:3.5.0:java \
    -Dexec.mainClass=ai.kumbuka.guards.skeleton.SkeletonGenerator \
    -Dexec.args="--service sample --base-package ai.kumbuka.sample --target ../kumbuka-sample"
```

<details>
<summary><b>What the skeleton writes, and what a new service replaces</b></summary>

The service name is one word of lower-case letters (it names the tools
`<service>_<verb>`, the schema, the roles and the variables `<SERVICE>_*`), the
base package lies under `ai.kumbuka.`, and the target directory is new or
empty: the tool overwrites nothing and needs no network. `--artifact-id` sets
the artefact and the repository the board entry names, `kumbuka-<service>` by
default. The tool writes:

- `backend/pom.xml`, which pins `kumbuka-guards-service` in test scope at the
  version of the kit that wrote it and runs every probe in the executions of
  [docs/adopting.md](docs/adopting.md), the board entry with `--check` after
  them, and NullAway on every main source;
- the guard profile and the probe fixture, with only the departures every
  service of this form declares, each with its reason;
- the layered packages with the classes every service carries, the log facade,
  the message bundles, a first additive migration, and the service's own tests
  (the counter-probe of its catalogue, a module test of its domain service,
  the marked refusal test, and the test that writes the declaration the
  declaration probes read);
- the copies of the canonical sources, written by `TemplateSync`, never by
  hand.

**What a new service replaces.** The note is an example, marked `EXAMPLE`
wherever it stands: the entity `Note`, its view, its repository, the domain
service `NoteService` with its permissions, the verbs of `Verb` and
`VerbSurface`, the routes of `NoteResource`, the declaration in
`SurfaceDeclaration`, the texts under `messages/`, the table of
`V1__create_notes.sql`, the calls of the probe fixture and the permission
catalogue of the profile. A service replaces them by its own kind of object
before its first release, and keeps the form; `mvn verify` says where it
departs. The scope directory of the skeleton (`scope_directory`,
`scope_access`) stands in for the platform's read contract, and
`domain.ScopePermission` with `platform.CallerPermissions` for the permission
check of the platform's security library; a service bound to the platform
replaces both.

The module `skeleton-proof` is the proof: in every build of the kit it writes
the service `sample` and builds it as its own Maven project against the
artefacts of the build. Where Docker is reachable, as in the kit's CI, that
build runs every probe the profile `service` binds, the black-box probes
against an image built from the written tree, and its board entry names no
failing probe and skips only `VerbSurfaceConformanceProbe`, whose condition the
skeleton does not have. Where Docker is not reachable, the written service is
built with `-DskipITs`.

</details>

## What the guards check

The kit builds **71 probes** in two families. What each one checks, the
settings it reads and whether it admits a declared departure is listed in
**[CATALOGUE.md](CATALOGUE.md)**, ordered by the rules of the service contract
and generated from the data the kit carries.

| Family | Package | Probes | Reads |
|---|---|---:|---|
| Static | `ai.kumbuka.guards.statics.*` | 42 | Sources, resources, migrations, the declaration and tool list the service's tests write, the packaged program |
| Black-box, wire | `ai.kumbuka.guards.probes.wire` | 14 | The running image over REST and MCP |
| Black-box, database | `ai.kumbuka.guards.probes.isolation` | 15 | The running image and the database it migrated |

<details>
<summary><b>Every probe, by package</b></summary>

| Package | Probes |
|---|---|
| `statics.configuration` | `IdentityConfigurationGuardProbe`, `TenancyConfigurationGuardProbe` |
| `statics.declaration` | `DeclarationShapeProbe`, `RefusalCatalogueGuardProbe`, `SurfaceDeclarationGuardProbe`, `ToolNameProbe`, `ToolSchemaProjectionProbe`, `VocabularyFormProbe` |
| `statics.edition` | `EnterpriseCatalogueAbsenceProbe` |
| `statics.kit` | `CopiedProbeProbe` |
| `statics.layers` | `EntryPathProbe`, `LockedReadRefreshProbe`, `NamingConventionProbe`, `PackageDirectionProbe`, `PackageStructureProbe`, `PayloadShapeProbe`, `PersistenceBoundaryProbe`, `SharedClassNamesProbe`, `ValidationPlacementProbe` |
| `statics.logging` | `LogConfigProbe`, `LogFacadeAccessProbe`, `LogFacadeTypeProbe` |
| `statics.migrations` | `MigrationNamingProbe` |
| `statics.packaged` | `TestScopeProbe` |
| `statics.permissions` | `PermissionConformanceProbe` |
| `statics.refusals` | `RefusalCatchProbe`, `RefusalCoverageProbe`, `RefusalReasonFormProbe`, `RefusalTypeProbe`, `SharedCodeTableProbe`, `UnmintedReferenceProbe` |
| `statics.surface` | `VerbSurfaceConformanceProbe` |
| `statics.templates` | `TemplateDriftProbe` |
| `statics.tenancy` | `RawSqlArchitectureProbe`, `TransactionalReadArchitectureProbe` |
| `statics.tests` | `CounterProbeIndependenceProbe`, `RedStateAnnotationProbe`, `TestTaxonomyProbe` |
| `statics.texts` | `MessageBundleProbe`, `MessagePlaceholderTypeProbe`, `PositivePhrasingLintProbe` |
| `statics.time` | `ClockUsageProbe` |
| `probes.wire` | `AnswerShapeConformanceProbe`, `CheckOrderConformanceProbe`, `ConflictTokenProbe`, `DeclarationAccessProbe`, `HealthAndWhoamiProbe`, `IdempotencyProbe`, `McpProtocolProbe`, `NotFoundIdentityProbe`, `NullIsAbsentProbe`, `RequestIdProbe`, `SerialisationProbe`, `SurfaceHeaderProbe`, `UnexpectedFailureProbe`, `UnknownArgumentProbe` |
| `probes.isolation` | `ColdStartProbe`, `FailClosedProbe`, `ForeignTenantCursorProbe`, `MigrationCallbackWitnessProbe`, `MigratorAttributeProbe`, `MissingGrantProbe`, `PermissionBeforeLockProbe`, `PermissionRefusalProbe`, `ReadOnlySurfaceHeaderProbe`, `RowLevelSecurityProbe`, `ScopeIsolationProbe`, `ServiceRoleAttributeGuardProbe`, `ServiceRoleConformanceProbe`, `ServiceRolePrivilegeProbe`, `TenancyCompletenessProbe` |

</details>

### Profiles

A repository names one profile in its guard profile, and **the profile binds
the probes of its manifest, and no other**. The manifests are resources of
`kumbuka-guards-core` under
[`ai/kumbuka/guards/core/profiles/`](core/src/main/resources/ai/kumbuka/guards/core/profiles/);
a probe the profile does not bind is skipped with that reason.

| Profile | Artefact | For | Binds |
|---|---|---|---|
| `service` | `kumbuka-guards-service` | A domain service | All 71 probes; `VerbSurfaceConformanceProbe` and the role half of `PermissionConformanceProbe` only where the profile sets their condition |
| `router` | `kumbuka-guards-router` | The platform router | 9 static probes: refusal reasons, texts, logging, and the guards of the kit itself |
| `edition` | `kumbuka-guards-edition` | A downstream composition build that adds its own module to a service | 48 probes: the static probes whose rule holds for the module's own code, and every black-box probe, run against the composed image |

`ProfileManifestTest` holds the manifests closed against the probes the kit
builds: every probe in a manifest is built, and every built probe is bound by a
profile or listed in `profiles/unbound.tsv` with the reason none binds it.

`EnterpriseCatalogueAbsenceProbe`, which the profile `service` binds, admits a
declared departure for a file of the migration lines and for nothing else: the
community store may widen a type check to `record` and `versioned_ref`, since
writing the elements of a checked value as rows is no logic of the enterprise
part. The target is the path of the migration relative to the module
directory:

```yaml
exceptions:
  - guard: EnterpriseCatalogueAbsenceProbe
    target: src/main/resources/db/store/V11__records_structure.sql
    reason: The community store carries the structure of a record; the community check refuses both types.
```

A departure is admissible where its target ends in `.sql` and lies under a
migration line. A bare file name is that target only for a migration directly
in the module directory under the line `module:.`; otherwise it meets no
finding and is reported as stale, or lies under no line and is reported as not
admissible. A departure for a main source or a text is reported as not
admissible; one whose migration names neither type, as stale.

### Canonical sources

Some production code has to be byte-identical in every service after its
service name: the tenancy template, the types of the log facades, the page,
the canonical JSON form of the declaration's version. It cannot be a
dependency, because the kit never reaches an image. The kit holds it once
under [`templates/src/main/resources/canonical/`](templates/src/main/resources/canonical/)
with checksums, the sync tool `TemplateSync` writes the copies into a service,
and `TemplateDriftProbe` compares every copy with its source byte for byte.
Beside them lies the shared refusal code table, against which
`SharedCodeTableProbe` measures each service's own code table. Details:
[docs/adopting.md](docs/adopting.md#the-canonical-sources-the-sync-tool-and-the-drift-probe).

### The conformance board

Each consuming build writes `target/kumbuka-guards/board-entry.json` with
`BoardReport`: the pinned kit version, the profile, the failing probes and the
skipped ones with their reasons. With `--check` the build fails where a bound
probe fails or did not run. `BoardOverview` gathers entries of many
repositories into `overview.md` and `overview.json`. Details:
[docs/adopting.md](docs/adopting.md#the-conformance-board).

## How a guard enters the kit

Each guard ships with a fixture that plants the defect it detects, and is
**observed red** against that fixture in this repository's CI before it is
released. A static probe is seen red against a planted fixture in the module
`fixtures`; a black-box probe against the image of the module
`fixture-service`, with its defect switched on by `FIXTURE_DEFECT`. A release
changes the yardstick for every service.

The catalogue is held consistent by the build: `RuleCatalogueTest` checks that
every probe it names is built and bound, that every built probe stands in a
row, and that no rule stands twice; `CatalogueDocumentTest` checks that the
generated part of [CATALOGUE.md](CATALOGUE.md) matches its data.

## Development

Requirements: JDK 21, Maven, and Docker for the black-box probes and the
skeleton proof.

```
mvn verify
```

builds the whole reactor: the unit tests of every module, the red proof of
every static probe against its planted fixture, the red proof of every
black-box probe against the image of `fixture-service`, the adoption proof
(`adoption` takes the kit in as a service does and its tests read the Surefire,
Failsafe and board reports), and the skeleton proof. CI runs the same command
on every pull request ([`ci.yml`](.github/workflows/ci.yml)); the shared
security gates (Semgrep, Trivy, Gitleaks) run in
[`security.yml`](.github/workflows/security.yml).

**Releases** are cut from a tag `vX.Y.Z` and nothing else
([`release.yml`](.github/workflows/release.yml)): the version comes from the
tag (`-Drevision`), the suite runs again at the tag, the build that passed is
deployed to GitHub Packages, and the GitHub release is created last. A
published version is never published again. What changed between versions:
[CHANGELOG.md](CHANGELOG.md) from the release after 0.1.10 on, whose section
of the tag becomes the text of the GitHub release, and a tag without its
section is refused before anything is built; up to 0.1.10,
[docs/release-notes.md](docs/release-notes.md).

<details>
<summary><b>Maven modules</b></summary>

All modules are under the group `ai.kumbuka`.

| Artefact | Purpose |
|---|---|
| `kumbuka-guards-core` | The guard profile (`GuardProfile`) and its loader, the JUnit extension that hands a probe its profile and skips a probe the profile does not bind, the manifests of the profiles (`ProfileManifest`), and the catalogue (`RuleCatalogue`). |
| `kumbuka-guards-static` | The static probes, and the import of the classes under the profile's base package they inspect. |
| `kumbuka-guards-probes` | The black-box probes and their mechanism: image and environment settings, the probe fixture and its loader, the kit's test realms. |
| `kumbuka-guards-templates` | The canonical sources under `canonical/`, their checksum list `canonical/SHA256SUMS`, and the sync tool `TemplateSync`. |
| `kumbuka-guards-harness` | Runs a probe through the JUnit Platform Launcher against a fixture profile and reports passed or failed with the message. |
| `kumbuka-guards-board` | `BoardReport`, which writes a build's entry, and `BoardOverview`, which gathers entries into an overview. |
| `kumbuka-guards-skeleton` | The template of a service repository and `SkeletonGenerator`, which writes it. |
| `kumbuka-guards-service` | Profile artefact for a domain service: core, static, probes, templates, board. |
| `kumbuka-guards-router` | Profile artefact for the platform router: core, static, probes, board. |
| `kumbuka-guards-edition` | Profile artefact for a downstream composition build: core, static, probes, board. |
| `kumbuka-guards-fixtures` | The planted fixtures and the red proof of every static probe. **Never published.** |
| `kumbuka-guards-fixture-service` | A small Quarkus service with one switchable defect per black-box probe, and the red proof of every black-box probe against its image. **Never published.** |
| `kumbuka-guards-template-copies` | The canonical sources compiled as the copies of a service, and the unit tests of the template classes. **Never published.** |
| `kumbuka-guards-adoption` | A small service that takes the kit in as a service does, and proves that Surefire and Failsafe find and run every probe. **Never published.** |
| `kumbuka-guards-skeleton-proof` | Writes the service `sample` from the skeleton in every build and builds it with every probe of the profile `service`. **Never published.** |

</details>

## Project layout

```
core/             guard profile, profile manifests, rule catalogue data
static/           static probes (Surefire)
probes/           black-box probes (Failsafe, Testcontainers)
templates/        canonical sources, checksums, TemplateSync
harness/          runs a probe against a fixture profile
board/            BoardReport, BoardOverview
skeleton/         service template and SkeletonGenerator
service/ router/ edition/   the three profile artefacts
fixtures/ fixture-service/ template-copies/ adoption/ skeleton-proof/
                  proofs, built here and never published
docs/             adopting the kit, release notes
CATALOGUE.md      every rule of the contract and the probes that check it
```

## Part of Kumbuka

| Repository | What it is |
|---|---|
| [kumbuka](https://github.com/Kumbuka-ai/kumbuka) | Start here: what Kumbuka is, its concepts and documentation |
| [kumbuka-server](https://github.com/Kumbuka-ai/kumbuka-server) | The core management service: scopes, members, settings and the tenancy directory |
| [kumbuka-memory](https://github.com/Kumbuka-ai/kumbuka-memory) | Memory service: curated rules, decisions and conventions |
| [kumbuka-dispatch](https://github.com/Kumbuka-ai/kumbuka-dispatch) | Dispatch service: commissioned work and its returns |
| [kumbuka-worklist](https://github.com/Kumbuka-ai/kumbuka-worklist) | Worklist service: the inventory of what is to be done |
| [kumbuka-documents](https://github.com/Kumbuka-ai/kumbuka-documents) | Documents service: documents filed in the folders of a scope |
| [kumbuka-guards](https://github.com/Kumbuka-ai/kumbuka-guards) | Conformance kit: one set of guards run against every service **(this repository)** |
| [kumbuka-designsystem](https://github.com/Kumbuka-ai/kumbuka-designsystem) | Design tokens, components and rules for the Kumbuka interfaces |
| [cimd-proxy](https://github.com/Kumbuka-ai/cimd-proxy) | OAuth 2.1 server that lets MCP clients connect by URL alone |
| [workflows](https://github.com/Kumbuka-ai/workflows) | Shared CI security gates as reusable GitHub workflows |

## License

Licensed under the GNU Affero General Public License v3.0 only; see
[LICENSE](LICENSE).

© 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
