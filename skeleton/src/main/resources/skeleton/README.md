<!--
Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
SPDX-License-Identifier: AGPL-3.0-only
This file is part of Kumbuka and is licensed under the GNU Affero
General Public License v3.0 only. See the LICENSE file in the
repository root for the full licence text.
-->
# skeleton

The skeleton of a new Kumbuka service: the template of a service repository
with the complete guard set of the kit in place, and the tool that writes it,
`ai.kumbuka.guards.skeleton.SkeletonGenerator`. A service written from it
starts green against every probe the manifest of the profile `service` binds,
and carries no copy of a probe (ADR-0027 C11).

## The template

`template/` holds the tree, every file with the suffix `.tmpl`, which the tool
drops. Paths and contents carry placeholders, which the tool replaces and of
which none stands in a written tree:

| Placeholder | Value |
|---|---|
| `@@service@@`, `@@Service@@`, `@@SERVICE@@` | The service name, one word of lower-case letters (`sample`), capitalised (`Sample`), upper case (`SAMPLE`). |
| `@@package@@`, `@@packagePath@@` | The base package (`ai.kumbuka.sample`), and as a path (`ai/kumbuka/sample`). |
| `@@artifactId@@` | The artefact and the repository (`kumbuka-sample`). |
| `@@kitVersion@@`, `@@quarkusVersion@@`, `@@canonicalizationVersion@@`, `@@surefireVersion@@`, `@@failsafeVersion@@`, `@@execVersion@@`, `@@assertjVersion@@`, `@@compilerPluginVersion@@`, `@@errorproneVersion@@`, `@@nullawayVersion@@` | The versions of the kit that writes the tree (`versions.properties`, filtered by the build): the generated build pins the kit at that version and names the same versions the kit builds with. |

What the tree holds:

- `backend/pom.xml`: Java 21, the Quarkus BOM of the kit, NullAway in the
  compiler on every main source under the base package (C7.5), the profile artefact
  `kumbuka-guards-service` in test scope at the version of the writing kit,
  the static probes in Surefire (`kumbuka-guards` in `test`,
  `kumbuka-guards-packaged` after `package`, `kumbuka-guards-declaration`
  after the integration tests), the black-box probes in Failsafe
  (`kumbuka-guards-probes`), and the board entry with `BoardReport --check`
  after them; `-DskipITs` leaves out what needs Docker.
- `backend/src/test/resources/kumbuka-guards.yaml`: profile `service`, the
  service name, the base package, and only the departures every service of
  this form makes (the native statements of the tenancy template, the catch of
  `TenantRequestFilter`, `StringUuidConverter`, the conditional rows of the
  shared code table it has no occasion for), each with its reason; the
  settings of the probes, the image and its environment.
- `backend/src/test/resources/kumbuka-guards-probe.yaml` and `probe/*.sql`:
  the probe fixture -- the calls, the scopes, the roles, the scope directory,
  the seed and the grants of the runtime role.
- The packages of C2.1 with the classes C2.4 asks of every service:
  `VerbSurface`, `AddressParser`, `RefusalCode`, `RefusalCatalogueGuard`,
  `RefusalMapper`, `UnexpectedFailures`, `SurfaceDeclaration`,
  `DeclarationGuard`, `DeclarationResource`, `WhoamiResource`, `McpAdapter`,
  `ScopeDirectory`, `ScopeAccessRepository`, `PageRequest`, `Page`,
  `PageCursor`, `SortKey`, `KeysetClause`, `IdentityConfigurationGuard`, the
  log facade `PlatformLog`, and the message bundles under `messages/`. The
  canonical sources -- the tenancy template, `CanonicalJson`, `Count`,
  `VerbName`, `Page` -- are not in the template: the tool writes them with
  `TemplateSync` of `kumbuka-guards-templates`.
- `V1__create_notes.sql`, the first migration, additive, with the roles
  checked, the policies forced and the grants enumerated.
- The note, an example of a kind of object, marked `EXAMPLE` wherever it
  stands, which a new service replaces by its own.
- The service's own tests: a counter-probe of the catalogue, a unit test of
  the address grammar, a module test of the domain service against mocked
  repositories (the conflict token, the lock, the idempotency key),
  `DeclarationFileIT`, which writes the declaration and the tool list the
  declaration probes read, and `RefusalMarkIT`, the marked test of C8.8.

## The tool

```
mvn -f skeleton/pom.xml org.codehaus.mojo:exec-maven-plugin:3.5.0:java \
    -Dexec.mainClass=ai.kumbuka.guards.skeleton.SkeletonGenerator \
    -Dexec.args="--service sample --base-package ai.kumbuka.sample --target ../kumbuka-sample"
```

It works without the network, refuses a target directory that is not empty,
a service name that is not one word of lower-case letters, and a base package
that is no Java package under `ai.kumbuka.`, and reports every file it writes.
`--artifact-id` sets the artefact and the repository, `kumbuka-<service>` by
default. Its tests are `SkeletonGeneratorTest`; the module `skeleton-proof`
builds a written service in every build of the kit.
