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
- [How a guard enters the kit](#how-a-guard-enters-the-kit)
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
| **Conformance probes** | Black-box tests that start the service image with Testcontainers (PostgreSQL, Keycloak) and drive it through its own declaration at `GET /api/declaration`: check order, conflict tokens, idempotency, serialisation, MCP protocol, tenant isolation. |
| **Canonical templates** | The code that must be byte-identical in every service (the tenancy template, the log facades, paging, the shared refusal code table), with checksums. Services copy these sources; a drift guard compares each copy against the kit. |
| **Profiles** | `service` for the domain services, `router` for the platform router, `edition` for the enterprise edition repositories. |
| **Service skeleton** | The starting point of a new service, with the complete guard set in place. |
| **Conformance board** | A report, per repository, of the pinned kit version, the profile and the guards that do not yet pass. |

The parts are Maven modules under the group `ai.kumbuka`:

| Artefact | Purpose |
|---|---|
| `kumbuka-guards-core` | The guard profile (`GuardProfile`), its loader for `kumbuka-guards.yaml`, and the JUnit extension that hands a probe its profile. |
| `kumbuka-guards-static` | The static guards, and the import of the classes under the profile's base package that every one of them inspects. |
| `kumbuka-guards-probes` | The black-box conformance probes, run against the service image with Testcontainers. |
| `kumbuka-guards-templates` | The canonical sources under `canonical/` and their checksum list `canonical/SHA256SUMS`. |
| `kumbuka-guards-harness` | Runs a probe through the JUnit Platform Launcher against a fixture profile and reports passed or failed with the message. |
| `kumbuka-guards-fixtures` | The planted fixtures and the red proof of every probe. Built in this repository, **never published**. |
| `kumbuka-guards-adoption` | A small service that takes the kit in as a service does, and proves that Surefire finds and runs every probe. Built in this repository, **never published**. |
| `kumbuka-guards-board` | The conformance board. |
| `kumbuka-guards-skeleton` | The service skeleton. |
| `kumbuka-guards-service` | Profile artefact for a domain service: core, static, probes, templates. |
| `kumbuka-guards-router` | Profile artefact for the platform router: core, static, probes. |
| `kumbuka-guards-edition` | Profile artefact for an enterprise edition repository: core, static. |

**A service pins exactly one profile artefact**, in test scope, and nothing else
of the kit:

```xml
<dependency>
    <groupId>ai.kumbuka</groupId>
    <artifactId>kumbuka-guards-service</artifactId>
    <version>0.1.0</version>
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

`EnterpriseCatalogueAbsenceProbe` runs where the profile is `service`, the
community repository of a service, and not against `edition` or `router`.
Where the condition does not hold, the probe is aborted with its reason, and
Surefire reports it as skipped with that reason: a probe that does not run is
never reported as passed. A service that carries an administration surface
and does not set the switch is red. [CATALOGUE.md](CATALOGUE.md) lists each
condition.

### Running the probes: Surefire scans the static artefact

**The service copies no probe, not even as a subclass.** The probes are
ordinary JUnit 5 classes in `kumbuka-guards-static`, named `*Probe`, which no
default Surefire pattern matches. A service lets Surefire find them in the
artefact with `dependenciesToScan`, in two executions of its own beside its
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
executions, and its test `SurefireRanTheProbesTest` reads the reports Surefire
wrote and finds every probe of the artefact run green against it, the
conditional ones with their condition set, and nothing else of the artefact
run at all.

## How a guard enters the kit

Each guard ships with a fixture project that plants the defect it detects, and is
**observed red** against that fixture in this repository's CI before it is
released. A release changes the yardstick for every service and is reviewed before
it is published.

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
