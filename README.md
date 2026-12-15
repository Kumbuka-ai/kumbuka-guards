<!--
Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
SPDX-License-Identifier: AGPL-3.0-only
This file is part of Kumbuka and is licensed under the GNU Affero
General Public License v3.0 only. See the LICENSE file in the
repository root for the full licence text.
-->
<div align="center">

<img src="assets/brand/kumbuka-mark-orange.svg" width="88" alt="kumbuka">

# kumbuka-guards

**The conformance kit of the Kumbuka platform: one set of guards, run against every service.**

![License](https://img.shields.io/badge/license-AGPL_v3-FF5B1F?style=flat-square)
![Java](https://img.shields.io/badge/Java-21-2D4059?style=flat-square&logo=openjdk&logoColor=F4F1EA)
![JUnit](https://img.shields.io/badge/JUnit-5-2D4059?style=flat-square&logo=junit5&logoColor=F4F1EA)
![ArchUnit](https://img.shields.io/badge/ArchUnit-2D4059?style=flat-square)
![Testcontainers](https://img.shields.io/badge/Testcontainers-2D4059?style=flat-square&logo=docker&logoColor=F4F1EA)
![Scope](https://img.shields.io/badge/scope-test_only-FF5B1F?style=flat-square)
![Profiles](https://img.shields.io/badge/profiles-service_%C2%B7_router_%C2%B7_edition-2D4059?style=flat-square)
![Status](https://img.shields.io/badge/status-pre--beta-C07B1E?style=flat-square)

</div>

> **Status: pre-beta.** The kit is being assembled. The contract it enforces is
> settled; guards move into this repository one family at a time, each with the
> fixture that proves it can fail.

---

## Contents

- [Purpose](#purpose)
- [What it contains](#what-it-contains)
- [What it does not contain](#what-it-does-not-contain)
- [How a service uses it](#how-a-service-uses-it)
- [How a new service starts: the skeleton](#how-a-new-service-starts-the-skeleton)
- [How a guard enters the kit](#how-a-guard-enters-the-kit)
- [The catalogue, the profiles and the board](#the-catalogue-the-profiles-and-the-board)
- [Still to come](#still-to-come)
- [Part of kumbuka](#part-of-kumbuka)
- [Licence](#licence)

---

## Purpose

Every Kumbuka service is bound by the same service contract: the same REST and
MCP surface rules, the same refusal catalogue, the same serialisation, logging,
tenancy and test rules. This repository holds the executable form of that
contract. A service is conformant when the guards of this kit, at the version it
pins, run green against it.

> **The expectation exists once, here.** Services no longer carry their own copies
> of the guards, so a guard cannot be adapted to the service it is meant to check.

## What it contains

| Part | What it is |
|---|---|
| **Static guards** | Architecture, reflection and source checks (package direction, naming, clock usage, log facades, native SQL, test taxonomy), parameterised per service by a guard profile instead of being copied into it. |
| **Conformance probes** | Black-box tests that start the service image with Testcontainers (PostgreSQL, Keycloak) and drive it through its own declaration at `GET /api/declaration`: check order, conflict tokens, idempotency, serialisation, MCP protocol, tenant isolation; and that read the database the image migrated: row level security, the database roles and their grants, the migrations. |
| **Canonical templates** | The code that must be byte-identical in every service after its service name (the tenancy template, the types of the log facades, the page, the canonical JSON form of the declaration's version), with checksums. Services carry copies written by the kit's sync tool; the drift probe compares each copy against the kit. Beside them the shared code table of C8.7, a canonical table under the same checksums, against which each service's own code table is measured. |
| **Guards of the kit itself** | That a service copies no probe of the kit into its tree (ADR-0027 C11), and that the kit reaches it in test scope alone and stays out of its packaged program (ADR-0027 C9). |
| **Catalogue** | Every rule of the service contract with where the kit stands on it -- probed, partly probed, to be built, kept by the service --, the probes that check it and the probes planned: [CATALOGUE.md](CATALOGUE.md), generated from the data the kit carries. |
| **Profiles** | `service` for the domain services, `router` for the platform router, `edition` for the enterprise edition repositories: each a manifest of the probes it binds. |
| **Service skeleton** | The starting point of a new service: a repository tree with the complete guard set in place, written by a tool from a service name and a base package, and green against every probe of the profile `service` from its first build. |
| **Conformance board** | The entry each consuming build writes about itself -- the pinned kit version, the profile, the probes that do not pass --, and the tool that gathers the entries of many repositories into one overview. |

The parts are Maven modules under the group `ai.kumbuka`:

| Artefact | Purpose |
|---|---|
| `kumbuka-guards-core` | The guard profile (`GuardProfile`), its loader for `kumbuka-guards.yaml`, the JUnit extension that hands a probe its profile and skips a probe the profile does not bind, the manifests of the profiles (`ProfileManifest`), and the catalogue by the rules of the contract (`RuleCatalogue`). |
| `kumbuka-guards-static` | The static guards, and the import of the classes under the profile's base package that every one of them inspects. |
| `kumbuka-guards-probes` | The black-box conformance probes, run against the service image with Testcontainers, and their mechanism: the image and environment settings, the probe fixture and its loader, the kit's test realms. |
| `kumbuka-guards-templates` | The canonical sources under `canonical/`, their checksum list `canonical/SHA256SUMS`, and the sync tool `TemplateSync` that writes their copies into a service. |
| `kumbuka-guards-harness` | Runs a probe through the JUnit Platform Launcher against a fixture profile and reports passed or failed with the message. |
| `kumbuka-guards-fixtures` | The planted fixtures and the red proof of every static probe. Built in this repository, **never published**. |
| `kumbuka-guards-fixture-service` | A small Quarkus service with one switchable defect per black-box probe, and the red proof of every black-box probe against its image. Built in this repository, **never published**. |
| `kumbuka-guards-template-copies` | The canonical sources compiled as the copies of a fixture service, written by the sync tool in the build, and the unit tests of the template classes. Built in this repository, **never published**. |
| `kumbuka-guards-adoption` | A small service that takes the kit in as a service does, and proves that Surefire finds and runs every static probe and Failsafe every black-box probe. Built in this repository, **never published**. |
| `kumbuka-guards-board` | The conformance board: `BoardReport`, which writes a build's entry, and `BoardOverview`, which gathers entries into an overview. |
| `kumbuka-guards-skeleton` | The service skeleton: the template of a service repository and `SkeletonGenerator`, which writes it for a service name and a base package, with the copies of the canonical sources written by `TemplateSync`. |
| `kumbuka-guards-skeleton-proof` | Writes the service `sample` from the skeleton in every build and builds it as its own Maven project, against the artefacts of the build, with every probe of the profile `service`. Built in this repository, **never published**. |
| `kumbuka-guards-service` | Profile artefact for a domain service: core, static, probes, templates, board. |
| `kumbuka-guards-router` | Profile artefact for the platform router: core, static, probes, board. |
| `kumbuka-guards-edition` | Profile artefact for an enterprise edition repository: core, static, probes, board. |

**A service pins exactly one profile artefact**, in test scope, and nothing else
of the kit:

```xml
<dependency>
    <groupId>ai.kumbuka</groupId>
    <artifactId>kumbuka-guards-service</artifactId>
    <version>0.1.1</version>
    <scope>test</scope>
</dependency>
```

## What it does not contain

**No production code and no domain logic.** The kit is consumed as a test-scoped
dependency only and never reaches a service image. Templates of production code
reach a service as a copy under a drift guard, never as a dependency.

## How a service uses it

```
  kumbuka-guards  (pinned, test scope)
        │
        ▼
  guard profile ──► base package, service name, declared exceptions + reasons
  probe fixture ──► the calls that create, write and read an object
        │
        ▼
  mvn verify  ──►  green: conformant   ·   red: the service deviates
```

1. **Pin** the kit as a test-scoped dependency at a released version.
2. **Add the guard profile**: base package, service name, and every declared
   exception with its written reason.
3. **Add the probe fixture**: which calls of the service create, write and read an
   object.
4. **Run `verify`.** A red guard means the service deviates from the contract; the
   fix belongs in the service, or, where the contract is wrong or open, in the
   contract. **Never in the guard.**

The guard profile is the test resource `src/test/resources/kumbuka-guards.yaml`:

```yaml
profile: service            # service · router · edition
service: memory             # the service name, lower case
basePackage: ai.kumbuka.memory
exceptions:                 # every departure, each with its written reason
  - guard: ClockUsageProbe  # the simple class name of the probe
    target: memory.updated_at default
    reason: Kept for the image before the clock moved into the application.
settings:                   # parameters of a parameterised probe
  ClockUsageProbe:
    tokenColumns: memory.updated_at
  PositivePhrasingLintProbe:
    floor: 60
```

The kit refuses a profile with an unknown key, an empty required field, an
unknown profile, an exception without its reason, or the same guard and target
declared twice, and names the field it refuses. A probe refuses a setting it
does not read, and reports a declared departure that the service no longer
makes. What each probe checks, which settings it reads and whether it admits a
departure at all is listed in [CATALOGUE.md](CATALOGUE.md).

The text probes read the module's files relative to the directory the build
runs from: `src/main/java`, `src/main/resources` and `src/test/java` by default,
each settable under `settings.SourceTree` (`mainJava`, `mainResources`,
`testJava`, `configuration`, `migrationLines`, `declaration`, `tools`).

### Which probes run: the profile's manifest

**The profile binds the probes of its manifest, and no other.** The manifest
of each profile is a resource of `kumbuka-guards-core`,
`ai/kumbuka/guards/core/profiles/<profile>.tsv`, one row per probe with its
binding; [CATALOGUE.md](CATALOGUE.md) ("The profiles") lists all three. A
probe the profile of a repository does not bind is skipped before any of its
tests runs, with the reason that the manifest does not list it: Surefire and
Failsafe report it as skipped, never as passed. A probe the profile binds that
does not run is red on the board (below).

### Conditional probes

A few probes hold a rule that binds only some repositories of a profile, and
run only where the profile says the condition holds:

```yaml
settings:
  VerbSurfaceConformanceProbe:
    administrationSurface: true     # the service keeps scope vocabulary (C1.6)
  PermissionConformanceProbe:
    roleSource: platform.SystemRoles # the community edition maps roles to permissions
```

Where the condition does not hold, the probe is aborted with its reason, and
Surefire reports it as skipped with that reason: a probe that does not run is
never reported as passed. A service that carries an administration surface
and does not set the switch is red. The manifests name each condition beside
the binding.

### Running the probes: Surefire scans the static artefact

**The service copies no probe, not even as a subclass.** The probes are
ordinary JUnit 5 classes in `kumbuka-guards-static`, named `*Probe`, which no
default Surefire pattern matches. A service lets Surefire find them in the
artefact with `dependenciesToScan`, in three executions of its own beside its
default test execution:

```xml
<plugin>
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-surefire-plugin</artifactId>
    <executions>
        <!-- Every static probe but those that read the declaration. -->
        <execution>
            <id>kumbuka-guards</id>
            <phase>test</phase>
            <goals>
                <goal>test</goal>
            </goals>
            <configuration>
                <dependenciesToScan>
                    <dependency>ai.kumbuka:kumbuka-guards-static</dependency>
                </dependenciesToScan>
                <includes>
                    <include>ai/kumbuka/guards/statics/**/*Probe.class</include>
                </includes>
                <excludes>
                    <exclude>ai/kumbuka/guards/statics/declaration/**</exclude>
                    <exclude>ai/kumbuka/guards/statics/packaged/**</exclude>
                </excludes>
            </configuration>
        </execution>
        <!--
            The declaration probes read target/declaration.json and
            target/tools.json, which the service's tests write from the
            running application: they run after the integration tests.
        -->
        <execution>
            <id>kumbuka-guards-declaration</id>
            <phase>post-integration-test</phase>
            <goals>
                <goal>test</goal>
            </goals>
            <configuration>
                <dependenciesToScan>
                    <dependency>ai.kumbuka:kumbuka-guards-static</dependency>
                </dependenciesToScan>
                <includes>
                    <include>ai/kumbuka/guards/statics/declaration/*Probe.class</include>
                </includes>
            </configuration>
        </execution>
        <!--
            The probe of the packaged program reads what the build packed:
            it runs after package.
        -->
        <execution>
            <id>kumbuka-guards-packaged</id>
            <phase>pre-integration-test</phase>
            <goals>
                <goal>test</goal>
            </goals>
            <configuration>
                <dependenciesToScan>
                    <dependency>ai.kumbuka:kumbuka-guards-static</dependency>
                </dependenciesToScan>
                <includes>
                    <include>ai/kumbuka/guards/statics/packaged/*Probe.class</include>
                </includes>
                <failIfNoTests>true</failIfNoTests>
            </configuration>
        </execution>
    </executions>
</plugin>
```

`kumbuka-guards-static` arrives through the profile artefact; the service
declares no further dependency of the kit. The include pattern names the
package of the kit, so a class of the service is never taken for a probe, and
the default test execution, which scans no dependency, runs none of them. In
the kit itself the probes are main classes of `static`, which no test
execution scans: a probe never runs without a profile. A build that skips the
integration tests leaves no declaration behind, and the declaration probes then
fail loud naming the file; a build that skips the integration tests skips this
execution with them, for example with `<skipTests>${skipITs}</skipTests>` in the
execution and the property `skipITs` defined as `false` in the POM. The same
holds for the tool list, `target/tools.json`, the result of `tools/list`
that `ToolSchemaProjectionProbe` holds against the declaration.

The module `adoption` of this repository is the proof: it pins
`kumbuka-guards-service` in test scope, carries a profile, configures these two
executions, carries the copies of the canonical sources the sync tool wrote
for it, and its test `SurefireRanTheProbesTest` reads the reports Surefire
wrote and finds every probe of the artefact run green against it, the
conditional ones with their condition set and the drift probe among them, and
nothing else of the artefact run at all. `SurefireRanThePackagedProbeTest`
reads the report of the third execution, after `package`, and finds the
probe of the packaged program run green against the module's JAR.

### The canonical sources: the sync tool and the drift probe

Some production code has to be the same in every service -- the tenancy
template of C19.1, the types `Count` and `VerbName` of the log facades, the
page, the canonical JSON form of the declaration's version (C5.3) -- and cannot
be a dependency, because the kit never reaches an image. The kit holds it once,
as canonical sources (`templates/src/main/resources/canonical/`), and the
service carries copies. [CATALOGUE.md](CATALOGUE.md) lists each source and
the version of the services it was taken from.

**The sync tool** writes the copies, for the base package and the service name
of the guard profile, into `src/main/java` at the paths the drift probe reads.
It runs from the service's module directory, on the test class path that
holds the profile artefact, with no code of the kit copied into the service:

```
mvn org.codehaus.mojo:exec-maven-plugin:3.5.0:java \
    -Dexec.mainClass=ai.kumbuka.guards.templates.TemplateSync \
    -Dexec.classpathScope=test
```

It reports every file it writes (`written <path>`), overwrites a copy that
differs, leaves one that is already right as it stands (`unchanged <path>`),
writes nothing else and deletes nothing. `--profile <file>` and
`--source-root <dir>` change the defaults `src/test/resources/kumbuka-guards.yaml`
and `src/main/java`. It refuses a base package that is empty or not under
`ai.kumbuka.`, and it refuses, before it writes any copy, a copy path below
the source root that runs through a symbolic link or whose nearest existing
element resolves outside the real path of the source root: no link in the
service's tree can turn a write outwards. The copies are committed with the service; they need what the
service already builds against (Quarkus ArC, Hibernate ORM, Flyway, JAX-RS,
JBoss Logging, Jackson, JSpecify) and the implementation of RFC 8785:

```xml
<dependency>
    <groupId>io.github.erdtman</groupId>
    <artifactId>java-json-canonicalization</artifactId>
    <version>1.1</version>
</dependency>
```

**The service name.** A canonical source is written for the base package
`ai.kumbuka.template` and the service `template`. The copy differs from it in
the package and import declarations, which carry the service's base package,
and in one named site, `TenancyConfigurationGuard.SERVICE`, which carries the
service's name; the configuration key `<service>.tenant-id` and the variable
`<SERVICE>_TENANT_ID` are derived from it. Nothing else differs
(`canonical/README.md`).

**The drift probe**, `templates.TemplateDriftProbe` in `kumbuka-guards-static`,
runs in the Surefire execution `kumbuka-guards` with the other static probes;
the include pattern takes it. It reads the copies from
`settings.SourceTree.mainJava`, takes each back by the reversal of exactly that
rewriting and compares it with the canonical source byte for byte; a missing
copy and a differing one are red, with the path and the first line that
differs. It admits no declared departure. A change a copy needs is a change of
the canonical source in the kit, released with a version of the kit.

**What the tenancy template does when a binding goes wrong.** Two cases are
refused rather than repaired, and neither leaves a tenant behind:

- *An unbind out of order at the end of a request.* The request filter binds
  the request's tenant; where the request's code binds another tenant over it
  and leaves that binding open, the unbind in the response filter fails, out
  of order, and the request still ends in a 500, as before. Whatever the
  outcome of that unbind, the response filter then empties the thread
  (`TenantContext.clearThread()`): after the response the thread carries no
  binding, and `current()` answers the configured resolver until something
  binds anew. The stack matches a closing handle by identity, not by tenant,
  so a handle whose binding ended with its request fails loudly when it is
  closed later and never pops a binding of another request. The response
  filter empties the thread on every path, also where it finds no handle to
  close because the request's code removed the property that held it. And
  the request filter does not leave a binding whose handle it could not
  store: where storing the property fails after the bind, it empties the
  thread and the failure stays the request's.
- *A second tenant in one transaction.* `TenantDatabaseBinding` sets
  `app.tenant_id` once per transaction. A second call with the same tenant is
  a no-op; a second call with a different tenant is logged
  (`tenant rebinding inside one transaction: <first> -> <second>`) and refused
  with an `IllegalStateException`, without a second `set_config`: the
  transaction keeps its first tenant, and where the exception leaves the
  transactional method, as it does from `TenantBindingInterceptor`, the
  transaction is rolled back.

### The shared code table

The codes and statuses of C8.7 are the same in every service. The kit holds
the table once, as the canonical table
`templates/src/main/resources/canonical/refusal/shared-codes.tsv` with the
list of the members of `data` beside it (`data-members.tsv`), both under the
checksums of `canonical/SHA256SUMS`, transcribed from the contract and from no
service. A service carries no copy of it: its code table is its own
`surface.RefusalCode`, one enum with the shared codes and its own (C8.5), and
`refusals.SharedCodeTableProbe` measures it against the table: every shared
code carried under its name with the table's status, and every member of the
service's payload of `data` (`adapter.payload.RefusalDataPayload`) on the
list. A code of the service's own beside the table is no finding. Every row
carries a binding: a row the contract gives every service admits no
departure; a row whose condition only some services have (a hold, a draw, a
lifecycle) is declared where the service has no occasion for it:

```yaml
exceptions:
  - guard: SharedCodeTableProbe
    target: CLAIM_HELD not carried
    reason: No call holds an entry.
settings:
  SharedCodeTableProbe:
    codeTable: surface.RefusalCode                    # the defaults
    status: status
    dataPayload: adapter.payload.RefusalDataPayload
```

The probe runs for the profile `service`. [CATALOGUE.md](CATALOGUE.md) lists
every row with its binding and why.

### No copy of a probe

A service copies no probe of the kit into its tree, under any name
(ADR-0027 C11). `kit.CopiedProbeProbe` reads every Java source of the test
tree (`settings.SourceTree.testJava`) and reports a class that declares a type
under the name of a probe of the kit or of a service guard a probe replaces
(the list `ai/kumbuka/guards/statics/kit/probe-names.tsv`, derived from
[CATALOGUE.md](CATALOGUE.md) and held against it by the kit's build), and a
class whose body is a copy of a probe under another name: after comments,
imports, whitespace, literals and its own name are taken out, it shares at
least 40 runs of ten tokens with one probe, and at least a fifth of its own
runs or of the probe's. The artefacts `static` and `probes` carry the sources
of their probes for this under `META-INF/kumbuka-guards/probe-sources/`. A
class the service keeps on purpose is declared with its fully qualified name
and its reason.

### The test scope and the packaged program

The kit reaches a service in test scope alone and never its program
(ADR-0027 C9). `packaged.TestScopeProbe` reads the module's `pom.xml` and,
where it stands on disk, the parent POM: every dependency
`ai.kumbuka:kumbuka-guards*` carries `<scope>test</scope>`, written out
(a management entry may leave the scope out, and one that names a scope
names `test`). And it reads the packaged program the build wrote, by default
`target/quarkus-app`, every archive inside it included: no artefact of the
kit and no class of the package `ai.kumbuka.guards` outside the packages of
the module's own main sources. A program that is missing is red, never
green, so the probe runs after `package`, in the execution
`kumbuka-guards-packaged` above; a build that stops before `package`
(`mvn test`) does not run it. A module that packs something else names it:

```yaml
settings:
  TestScopeProbe:
    packaged: target/kumbuka-memory-runner.jar   # relative to the module; several separated by commas
```

C9 holds for every repository, so the probe admits no departure and runs for
every profile. `adoption` runs it against its JAR and `fixture-service`
against the program its image is built from.

### The black-box probes: Failsafe scans the probes artefact

The black-box probes in `kumbuka-guards-probes`, packages
`ai.kumbuka.guards.probes.wire` and `ai.kumbuka.guards.probes.isolation`,
measure the service as a caller sees it and as its database stands:
each starts the service's image with Testcontainers, beside a PostgreSQL 16
and a Keycloak with the kit's test realms, reads its declaration at
`GET /api/declaration`, and drives it over REST and MCP. A probe holds the
rule; what is particular to the service stands in two places of the service:
the guard profile, which names the image and its environment, and the probe
fixture, which names the calls. [CATALOGUE.md](CATALOGUE.md) lists what each
probe checks.

**The image.** The probe starts the image the profile names, and no other;
a profile without `settings.Image.name` fails loud, naming the key. The image
carries a tag, never `latest`. Where the service's build makes the image
itself, the profile names it; where it does not, the probe builds it from a
Dockerfile the profile names, with a tag unique to the run:

```yaml
settings:
  Image:
    name: kumbuka-memory:probe                # required
    dockerfile: src/main/docker/Dockerfile    # optional: the probe builds the image
    context: target/quarkus-app               # optional, with dockerfile; default its directory
```

**The environment.** Every service names its variables its own way, so the
probe sets none of them; the profile does, with placeholders for what only
the probe knows:

```yaml
settings:
  Environment:
    MEMORY_DB_JDBC_URL: "{database.jdbc-url}"
    MEMORY_DB_USERNAME: "{database.username}"
    MEMORY_DB_PASSWORD: "{database.password}"
    MEMORY_MIGRATOR_USERNAME: "{database.username}"
    MEMORY_MIGRATOR_PASSWORD: "{database.password}"
    MEMORY_OIDC_ISSUER: "{oidc.issuer}"
    MEMORY_OIDC_AUDIENCE: "{oidc.audience}"
    MEMORY_TENANT_ID: "{tenant.a}"
  Identity:
    audience: kumbuka-memory                  # optional; default kumbuka-<service>
  McpProtocolProbe:
    version: "${project.version}"             # the version the image is built as
```

| Placeholder | Value |
|---|---|
| `{database.jdbc-url}`, `{database.host}`, `{database.port}`, `{database.name}` | The service's own database in the shared PostgreSQL 16, as the service reaches it inside the network. |
| `{database.username}`, `{database.password}` | The owner of that database. |
| `{oidc.issuer}`, `{oidc.audience}` | The issuer of the kit realm the service is bound to, and the audience every token carries. |
| `{tenant.a}`, `{tenant.b}` | The tenant the service is bound to, and another tenant. |
| `{organization.a}`, `{organization.b}` | The aliases `kumbuka-probe-a` and `kumbuka-probe-b` every access token of the first and of the second kit realm carries as the string claim `organization`; they name `{tenant.a}` and `{tenant.b}` once a fixture maps them. |
| `{subject.writer}`, `{subject.second}`, `{subject.reader}`, `{subject.roleless}`, `{subject.other}` | The `sub` of the users of the kit realms (see below). |

A placeholder the kit does not know is refused, naming where it stands.

**An edition that resolves the tenant from the token.** Every access token of
the kit realms carries the claim `organization`, a single string: the alias of
its realm's tenant. A service bound to one tenant by its environment does not
read it. An edition that resolves the tenant from this claim alone -- one
alias, looked up in its own database, with no default -- refuses every token
until the alias is known to it, so its probe fixture lays down the mapping the
kit cannot: `{organization.a}` to `{tenant.a}` and `{organization.b}` to
`{tenant.b}`, in an SQL file under `database.after`, which runs once the
service has migrated its schema and before the first probe. The kit names no
table for it; the edition writes its own. No file of the fixture runs after
the probes, and none is needed to remove the mapping: every start of the
service gets a database of its own, which the kit creates for that start and
discards with its containers, and the mapping goes with it.

**The identities.** Keycloak imports two realms of the kit, one per tenant:
`kumbuka-probe` with `probe-writer`, `probe-second`, `probe-reader` and
`probe-roleless`, and `kumbuka-probe-other` with `probe-other`. Every user has
a fixed `sub`. The probes request real tokens by direct grant, with the
audience of `settings.Identity`; nothing is fingered with `@TestSecurity`.
Which rights an identity holds is the service's data, which the probe fixture
lays down: the writer and the second writer may write in the visible scope,
the reader may read it and nothing else, the identity without a role holds
nothing. A service that still reads a caller's permissions from the roles of
the token, which C15.3 leaves to the security resolver, names the realm roles
the writers and the reader hold; the identity without a role never holds one:

```yaml
settings:
  Identity:
    writerRoles: owner                        # realm roles, separated by commas
    readerRoles: memory-reader                # the reader's roles: read permissions alone
```

**The probe fixture.** The test resource `src/test/resources/kumbuka-guards-probe.yaml`
names, per role, the call on both surfaces, written with the placeholders
`{scope}`, `{address}`, `{path}` (the REST path of the address) and `{unique}`
(a value unique to each rendering). The REST and the MCP form of a role are
the same call with the same arguments. The probe adds what it varies itself:
the conflict token (`If-Match`, `conflict_token`), the idempotency key
(`Idempotency-Key`, `idempotency_key`) and the paging arguments.

```yaml
scopes:
  visible: probe-notes                        # the writer sees it and may write in it
  invisible: other-notes                      # another tenant's: its member sees it, the writer does not
  locked: locked-notes                        # a locked scope the writer and the reader see
addresses:
  absent: notes://probe-notes/note/999999     # well formed, nothing there
  invisible: notes://other-notes/note/1       # an object the writer does not see
database:
  before: [probe/roles.sql]                   # run as the database owner before the service starts
  after: [probe/directory.sql]                # run once it is ready: the directory and the seed
  grants:                                     # the runtime role's privileges, per relation
    notes.note: SELECT, INSERT, UPDATE, DELETE
    platform.scope_access: SELECT
calls:
  create:                                     # required, as are read, update and list
    rest: {method: POST, path: "/api/{scope}/note", body: {fields: {title: "probe {unique}"}}}
    mcp: {tool: notes_create, arguments: {scope: "{scope}", selector: note, fields: {title: "probe {unique}"}}}
  read:
    rest: {method: GET, path: "{path}"}
    mcp: {tool: notes_read, arguments: {address: "{address}"}}
  update:
    rest: {method: PATCH, path: "{path}", body: {fields: {title: "changed {unique}"}}}
    mcp: {tool: notes_update, arguments: {address: "{address}", fields: {title: "changed {unique}"}}}
  list:
    rest: {method: GET, path: "/api/{scope}/note"}
    mcp: {tool: notes_query, arguments: {scope: "{scope}", selector: note}}
  remove:                                     # optional
    rest: {method: POST, path: "{path}:withdraw"}
    mcp: {tool: notes_withdraw, arguments: {address: "{address}"}}
assigned: [fields.number]                     # optional: members the service assigns to each object
```

**Assigned members.** `assigned` lists the members of an answer the service
assigns to each object it lays down, as paths from the answer's top level:
an identity it hands out, such as a number under `fields`, which differs
between two otherwise equal creates. `NullIsAbsentProbe` leaves them out of
its comparison, beside the address, the conflict token and the instants it
always leaves out; without the key it compares as before. Only members the
service assigns belong here: the probe refuses a path that names an argument
of the create or the update, or a member that holds one, since leaving it out
could hide a finding.

Data a service reads but the platform writes -- the scope directory, the
grants -- is laid down by the fixture's SQL files, written with the
placeholders of the environment table, never by the probe. The kit refuses a
fixture with an unknown key at any level, a missing role or field, a method
or path that cannot be a call, a placeholder it does not know, an SQL
file it cannot find, and an assigned member that is no path of member names,
and names the field.

**The execution.** A service runs the black-box probes with Failsafe, in one
execution of its own, after its image exists:

```xml
<plugin>
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-failsafe-plugin</artifactId>
    <executions>
        <execution>
            <id>kumbuka-guards-probes</id>
            <phase>integration-test</phase>
            <goals>
                <goal>integration-test</goal>
                <goal>verify</goal>
            </goals>
            <configuration>
                <dependenciesToScan>
                    <dependency>ai.kumbuka:kumbuka-guards-probes</dependency>
                </dependenciesToScan>
                <includes>
                    <include>ai/kumbuka/guards/probes/wire/*Probe.class</include>
                    <include>ai/kumbuka/guards/probes/isolation/*Probe.class</include>
                </includes>
            </configuration>
        </execution>
    </executions>
</plugin>
```

`kumbuka-guards-probes` arrives through the profile artefact. The include
patterns name the packages of the probes, so no class of the service and no
class of the mechanism is taken for a probe. One service is started per
profile and image and shared by the probes; a probe that stops the database
gets a service of its own. The probes need Docker: where none is reachable,
each stands down with `@Testcontainers(disabledWithoutDocker = true)` and is
reported as skipped, never as passed.

### The database probes

The probes of the package `ai.kumbuka.guards.probes.isolation` measure what a
caller does not see and the image leaves in its database: roles and their
attributes, grants, policies, the owners of tables and views, the migration
history. Each reads the service's database in the shared PostgreSQL -- as the
superuser of the database container, and as the service's own roles, assumed
from there -- and writes there only what a measurement needs: helpers in a
schema of its own, `kumbuka_probe`, and statements it rolls back. It never
writes into the service's tables beyond the seed the probe fixture declares.
Some start the image themselves, against a database container of their own:
to prepare a role before the start, to witness the migrations, or to start a
second container of the image on the same database. Every statement is
prepared; an identifier taken from the catalogue is quoted inside the
database with `format('%I')`.

What the probes cannot derive from the catalogue stands in the profile:

```yaml
settings:
  Database:
    schemas: memory                           # optional; default the service name
    binding: app.tenant_id                    # optional; the session variable the policies read
    tenantColumn: tenant_id                   # optional; the column of a tenant-bound table
    history: flyway_schema_history            # optional; the migration history table
    runtimeRole: kumbuka_memory               # optional; derived from the service's sessions
    migratorRole: kumbuka_memory_migrator     # optional; derived from the migration history
```

The runtime role is the role the service's sessions run under in its
database, the migrator the installer of the migration history; a role the
profile names states what it expects, and a derived role that differs is a
finding. A table is tenant-bound where it carries the tenant column; a table
that deliberately is not, or that shows a row to every tenant, is a
departure, declared under `exceptions` with the target `schema.table` and its
reason, for `RowLevelSecurityProbe`, `FailClosedProbe` or
`TenancyCompletenessProbe`.

The probe fixture adds what is the service's fact: `database.before` creates
the roles the platform creates for a real service -- a migrator that is no
superuser and carries no `BYPASSRLS`, and the runtime role -- so that the image
migrates as it does in a deployment; `database.after` lays down, beside the
directory, rows of both tenants in every tenant-bound table, so that a policy
is told apart from an empty table; `database.grants` names the table
privileges of the runtime role per relation, which the probes hold in both
directions; `scopes.locked` names a locked scope the writer and the reader
see. The kit refuses a grant that is no privilege of PostgreSQL, a relation
not written `schema.name`, and every unknown key, naming the resource and the
field. [CATALOGUE.md](CATALOGUE.md) lists what each probe reads.

The module `adoption` is the proof: it adds this execution unchanged, and its
test `FailsafeRanTheProbesTest` reads the Failsafe reports and finds every
probe of the artefact run green against its image, and nothing else of the
artefact run at all. Its classes are no runnable application, so its image
runs the sound service of the module `fixture-service`.

## How a new service starts: the skeleton

**A new service is written from the skeleton, not copied from another
service.** The module `skeleton` holds the template of a service repository
and the tool that writes it, `ai.kumbuka.guards.skeleton.SkeletonGenerator`,
which needs no network:

```
mvn -f skeleton/pom.xml org.codehaus.mojo:exec-maven-plugin:3.5.0:java \
    -Dexec.mainClass=ai.kumbuka.guards.skeleton.SkeletonGenerator \
    -Dexec.args="--service sample --base-package ai.kumbuka.sample --target ../kumbuka-sample"
```

run from a checkout of the kit at the version the service is to pin, after
`mvn install` of it. The service name is one word of lower-case letters (it
names the tools `<service>_<verb>`, the schema, the roles and the variables
`<SERVICE>_*`), the base package lies under `ai.kumbuka.`, and the target
directory is new or empty: the tool overwrites nothing. `--artifact-id` sets
the artefact and the repository the board entry names, `kumbuka-<service>` by
default. The tool writes:

- `backend/pom.xml`, which pins `kumbuka-guards-service` in test scope at the
  version of the kit that wrote it and runs every probe in the executions of
  "How a service uses it", the board entry with `--check` after them;
- the guard profile and the probe fixture, with only the departures every
  service of this form declares, each with its reason;
- the packages of C2.1 with the classes C2.4 asks of every service, the log
  facade, the message bundles, a first additive migration, and the service's
  own tests (the counter-probe of its catalogue, a module test of its domain
  service, the marked test of C8.8 and the test that writes the declaration
  the declaration probes read);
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
check of the platform's security library, which the skeleton cannot reach
without the organisation's package registry; a service bound to the platform
replaces both.

**No probe is ever copied.** The tree holds no probe of the kit, under any
name: Surefire and Failsafe find the probes in the artefacts, and
`CopiedProbeProbe` runs in the written service like every other probe. A
departure is a declared entry in the profile with its reason, never a changed
probe (ADR-0027 C11).

The module `skeleton-proof` is the proof: in every build of the kit it writes
the service `sample` and builds it with the maven-invoker-plugin as its own
Maven project, against the artefacts of the build (the comment of its POM
says how). Where Docker is reachable, as in the CI of the kit, that build runs every
probe the profile `service` binds -- the black-box probes against an image built
from the written tree, a test image that is never published -- and its board
entry names no failing probe and skips only `VerbSurfaceConformanceProbe`,
whose condition the skeleton does not have; `GeneratedSkeletonTest` reads
both. Where Docker is not reachable, the written service is built with
`-DskipITs`, and the half that needs Docker is reported as skipped.

## How a guard enters the kit

Each guard ships with a fixture project that plants the defect it detects, and is
**observed red** against that fixture in this repository's CI before it is
released. A black-box probe is observed red against the image of the module
`fixture-service`, with its defect switched on by `FIXTURE_DEFECT`. A release changes the yardstick for every service and is reviewed before
it is published.

## The catalogue, the profiles and the board

**The catalogue.** [CATALOGUE.md](CATALOGUE.md) is ordered by the rules of the
service contract. Its data is `core/src/main/resources/ai/kumbuka/guards/core/catalogue/rules.tsv`:
one row per rule, with its status (`probed`, `partial`, `to-build`, `service`,
`start-check`, `none-buildable`, `review`), the probes of the kit that check it,
the probes planned where the kit lacks one, the profiles it binds and why; and
`kit-probes.tsv` beside it, the probes that hold a rule of another node. The
file names the commit of the contract it is written against. The kit's build
holds it consistent (`RuleCatalogueTest`): every probe it names is built and
bound by one of the row's profiles, every built probe stands in a row or in
`kit-probes.tsv`, no rule stands twice, every status has the columns it needs,
and the rules are exactly those of the contract at that commit. The main part
of the document is rendered from the data and checked against it
(`CatalogueDocumentTest`).

**The profiles.** Each profile is a manifest (above): `service` binds every
probe of the kit; `router` the probes of the rules C26 binds the router by and
the guards of the kit itself; `edition` the static probes whose rule holds for
the code a closed module carries, and every black-box probe, run against the
composed image. `ProfileManifestTest` holds the manifests closed against the
probes the kit builds: every probe in a manifest is built, and every built
probe is bound by a profile or listed in `profiles/unbound.tsv` with the
reason none binds it.

**The board entry.** A consuming build writes an entry about itself after its
probes, with the tool `ai.kumbuka.guards.board.BoardReport` of the profile
artefact, run on the test class path:

```xml
<plugin>
    <groupId>org.codehaus.mojo</groupId>
    <artifactId>exec-maven-plugin</artifactId>
    <version>3.5.0</version>
    <executions>
        <execution>
            <id>kumbuka-guards-board</id>
            <phase>post-integration-test</phase>
            <goals>
                <goal>java</goal>
            </goals>
            <configuration>
                <skip>${skipITs}</skip>
                <mainClass>ai.kumbuka.guards.board.BoardReport</mainClass>
                <classpathScope>test</classpathScope>
                <arguments>
                    <argument>--repository</argument>
                    <argument>Kumbuka-ai/kumbuka-memory</argument>
                    <argument>--base</argument>
                    <argument>${project.basedir}</argument>
                    <argument>--check</argument>
                </arguments>
            </configuration>
        </execution>
    </executions>
</plugin>
```

It reads the profile (`src/test/resources/kumbuka-guards.yaml`), the reports
of Surefire and Failsafe (`target/surefire-reports`,
`target/surefire-reports-packaged`, `target/failsafe-reports`; `--reports`
names others) and the version of the kit it runs from, which is the version
the build pins, and writes `target/kumbuka-guards/board-entry.json`:

```json
{
  "repository" : "Kumbuka-ai/kumbuka-memory",
  "kitVersion" : "0.1.1",
  "profile" : "service",
  "failingProbes" : [ "SharedCodeTableProbe" ],
  "skippedProbes" : [ { "probe" : "IdempotencyProbe", "reason" : "..." } ]
}
```

**Only the reports of this build count.** A report counts where its file was
written at or after the start of the build; one written before was left by
an earlier build -- a `target` that was not cleaned -- and is no evidence that
the probe ran now. The start of the build is, by default, the start of the
Java process the tool runs in: run through `exec:java` as above, that is the
Maven process of the build, which starts before any test, so the execution
needs no setting and no step of its own, in a service as in `adoption` and
in the skeleton. A tool started apart from the build, or a build in a process
that outlives it (a Maven daemon), names the moment with `--since
<ISO-8601 instant>`. Where reports of one probe of this build stand in more
than one of the report directories, every one is read: the probe passes only
where each of them passes, fails where one fails, and is skipped where none
fails and one is skipped.

Of the probes the profile binds, one that failed and one that left no report
of this build -- it did not run -- are failing; one that was skipped (its condition, or no
Docker) stands under `skippedProbes` with the reason its report gives; a
probe the profile does not bind is in neither list. With `--check` the tool
fails the build after writing the entry where a bound probe is failing. A
build that skips the integration tests skips the entry with them, as above.
To write the entry of a red build, run `mvn verify
-Dmaven.test.failure.ignore=true`: the probes report and do not stop the
build, and the entry, with `--check`, fails it after it is written. The
module `adoption` writes its own entry in every build of the kit, and
`BoardEntryOfThisModuleTest` reads it.

**The overview.** `ai.kumbuka.guards.board.BoardOverview` gathers entries,
without the network, into `overview.md` and `overview.json`: per repository
the kit version it pins, how many kit versions among the entries are newer
than that, its profile, and the number and names of the probes that do not
pass and of those skipped.

```
java -cp <kumbuka-guards-board and its dependencies> ai.kumbuka.guards.board.BoardOverview \
    --out board/ entries/
```

*Proposal, not built:* each repository's CI uploads its
`board-entry.json` as a workflow artefact of its `main` build, named
`kumbuka-guards-board-entry`. A scheduled workflow of this repository fetches
the newest such artefact of every repository that pins the kit (`gh run
download` with the organisation's read token), runs `BoardOverview` over them
and publishes `overview.md` to a branch `board` of this repository, whose
file is the board; `overview.json` lies beside it for tools. A repository
without an entry is listed as missing. No workflow of this kind exists yet.

## Still to come

Step K5 is complete: the catalogue by the rules of the contract, the profiles
as manifests, the conformance board, and the service skeleton with its proof.
The release 0.1.0 of the kit is out; the services take in its patch release
0.1.1, one service at a time. The probes the catalogue plans are built in later
orders.

**0.1.1 against 0.1.0.** The copies of the canonical sources compile under
NullAway in every service, where 0.1.0's copy of `TenancyConfigurationGuard`
did not. The service skeleton carries NullAway on every main source of the
service it writes (C7.5), so every build of the kit compiles the copies under it.
Every access token of the kit realms carries the alias of its tenant as the
string claim `organization`, and the placeholders `{organization.a}` and
`{organization.b}` name the two aliases, so an edition that resolves the tenant
from that claim can run the black-box probes; both are additive, and a service
that does not read the claim sees no difference. The Javadoc of the canonical
`StringUuidConverter` names the foreign interface its nullable returns follow.

**0.1.2 against 0.1.1.** Four probes of the profile `edition` bind the closed
module only where it carries what their rule is about, read off its code and
its tree and never off a setting. For an edition repository: without a
`@MessageBundle` under its base package, `MessageBundleProbe` no longer asks for
one, and still refuses a sentence in Java outside the admitted places;
`MessagePlaceholderTypeProbe` and `PositivePhrasingLintProbe` are aborted with
their reason, and the lint asks for no `floor`, so `floor: -1` is no longer
needed; with a bundle, all three hold in full as before. Without a migration
line, `ClockUsageProbe` asks for no `tokenColumns` and judges no token column,
and still refuses a time read past the injected clock; with a line, it requires
`tokenColumns` as before. A service (profile `service`) and the router notice
nothing: every probe behaves there as in 0.1.1. A service may pin 0.1.2 and
need not.

**0.1.3 against 0.1.2.** The canonical source `CanonicalJson` carries no empty
block: its member check returned through nine empty arms of a switch for the
kinds it writes as they are, which a service's quality gate counts as nine
major findings in its copy. It now tells those kinds apart before the switch
and returns early; what it writes and what it refuses, with which message, is
unchanged. A new test of the kit holds every canonical source free of an empty
statement block, an empty lambda body included. A service takes the new copy in with `TemplateSync`, since
`TemplateDriftProbe` holds its copy to the source; probes, manifests and realms
are unchanged.

**0.1.4 against 0.1.3.** Three black-box probes judge a service that carries
generated columns or whose sign-in needs the database. The helper `write_copy`,
on which `RowLevelSecurityProbe` and `FailClosedProbe` judge, leaves generated
columns (`GENERATED ALWAYS AS (...) STORED`) out of the copy it writes, so the
write is refused by the policy and no longer by PostgreSQL with `428C9` before
the policy is asked; its answers are the same. `UnexpectedFailureProbe` reads
what it needs from the declaration before it stops the database, so a
declaration that answers 401 without the database no longer fails the probe;
its checks after the stop are unchanged. Canonical sources, copies, manifests
and realms are unchanged.

**0.1.5 against 0.1.4.** Three probes no longer report what a service does
right. `TestTaxonomyProbe` follows the start of the database through as many
classes as it takes: a class that calls `start` or a constructor of a class
that starts the database starts it too, so a test resource that starts a
stack that creates the `PostgreSQLContainer` counts, for a `@QuarkusTest` and
for an \*IT without the service alike; a test class with no path to a
container is reported as before. The probe fixture takes an optional list
`assigned`, the members of an answer the service assigns to each object (such
as `fields.number`), which `NullIsAbsentProbe` leaves out of its comparison;
a path there that names an argument of the create or the update is refused,
and without the list the probe compares as before. `UnknownArgumentProbe`
sends no undeclared member inside the `fields` of the listing: there `fields`
is a filter, open by field name, and a filter on a field the service does not
know has its own refusal in the code table (`PREDICATE_UNKNOWN`, C8.7), which
this probe does not check; the listing's cases at the top level and in the
query run as before, and so does the case inside `fields` for every other
call. Canonical sources, copies, manifests and realms are unchanged.

---

## Part of kumbuka

The kit checks the services of [kumbuka](https://github.com/kumbuka-ai/kumbuka):

| Repository | Service |
|---|---|
| [`kumbuka-memory`](https://github.com/kumbuka-ai/kumbuka-memory) | The memory service: curated, scoped entries and their relations. |
| [`kumbuka-dispatch`](https://github.com/kumbuka-ai/kumbuka-dispatch) | The dispatch service: commissioned work and its answer. |
| [`kumbuka-worklist`](https://github.com/kumbuka-ai/kumbuka-worklist) | The worklist service: what is to be done, and in what order. |

## Licence

Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert.
Licensed under the GNU Affero General Public License v3.0 only; see
[LICENSE](LICENSE).
