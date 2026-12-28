<!--
Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
SPDX-License-Identifier: AGPL-3.0-only
This file is part of Kumbuka and is licensed under the GNU Affero
General Public License v3.0 only. See the LICENSE file in the
repository root for the full licence text.
-->
# Release notes

What changed between the released versions of the kit up to 0.1.10, for a
service that moves its pin. Every release is published to GitHub Packages from
its tag (see the [releases](https://github.com/Kumbuka-ai/kumbuka-guards/releases)).
From the release after 0.1.10 on, [CHANGELOG.md](../CHANGELOG.md) holds the
section of each release.

## 0.1.10 against 0.1.9

The schema of a service declaration (`declaration-shape.schema.json`, read by
`DeclarationShape.violations`, which `DeclarationShapeProbe` and
`DeclarationAccessProbe` both call) admits two optional members at the top
level, each checked in its form where a build names it:

- `permissions`, the permissions a build checks without a call of their own:
  a list of at least one text, each of two or more lower-case words
  separated by dots, where a word after the first may carry hyphens
  (`example.field.reveal`, `example.entry.read-text`).
- `value_forms`, the forms a build answers in place of a value: a list of at
  least one object with exactly the members `form`, an object whose content
  is left open, and `description`, a text; both are required, and any other
  member of an entry is a finding.

An empty list of either member is a finding (`fewer than 1 items`): a build
that names none leaves the member out. The top level stays closed, so any
other member is still a finding
(`is not a member of this level`), and `shape_version` stays `"3"`. A
service whose declaration carries neither member changes nothing: both
probes find what they found in 0.1.9. A declaration that names both:

```json
{
  "shape_version": "3",
  "permissions": ["example.field.reveal", "example.entry.read-text"],
  "value_forms": [
    {
      "form": { "type": "object", "properties": { "masked": { "type": "boolean" } } },
      "description": "The value is withheld; this form stands in its place."
    }
  ]
}
```

The members the contract requires are left out of the example.

## 0.1.9 against 0.1.8

`settings.SourceTree` takes an optional key `composedMigrationLines`: the
locations, written `classpath:<path>` and separated by commas, of the
migrations an edition module composes from the core, which lie in a library
on its class path. `MigrationCallbackWitnessProbe` reads them, so that an
applied core migration that unbinds the tenant in its own text can stand in
the edition module as a departure with the same reason as in the core.

- An edition module runs no migrations of its own; its image runs those of
  the core. Where the core declares an applied migration that unbinds the
  tenant in its own text as a departure of `MigrationCallbackWitnessProbe`
  (C18.1), the probe in the edition module found the same commands at
  `migrations`, because no file of the module holds them, and admits no
  departure there.
- With the key, the probe searches the `.sql` files under each named location
  as the class path of the test run resolves them -- entries of a JAR that
  carries directory entries for the location (a JAR built with Maven does)
  and files of a directory outside the module alike -- besides the files of the
  module's own migration lines, and names such a file
  `classpath:<line>/<file>`. A departure is admissible for a `.sql` file under
  a named location, as for a file of a migration line of the module. Every
  other rule of the probe stays: a departure for `migrations` or any other
  target is not admissible, a declared migration without a command that ran
  without the binding is stale, and a command without the binding in a
  migration not declared is a finding, whether the file is the module's or
  the core's.
- `SourceTree.composedMigrations()` refuses a location under which the class
  path holds no `.sql` file and an entry without `classpath:`, naming the key.
  A JAR without directory entries for the location is not found on the class
  path and not read; a location whose files lie only in such a JAR is refused
  the same way, and the refusal names this cause.
  A file of a directory under the module directory is the module's and is
  left out, so that a migration of the module is not held twice.
- A composed location is no migration line of the module:
  `SourceTree.migrationLines()` and `carriesMigrationLines()` do not see it,
  and `MigrationNamingProbe`, `ClockUsageProbe` and
  `EnterpriseCatalogueAbsenceProbe` are unchanged.

A module that does not set the key changes nothing: every probe finds what it
found in 0.1.8 and admits the same targets. An edition module that composes
the core's migrations from `db/migration` names the location and declares the
core's departure by its classpath name:

```yaml
profile: edition
service: notes
basePackage: ai.example.notes
exceptions:
  - guard: MigrationCallbackWitnessProbe
    target: classpath:db/migration/V9__example.sql
    reason: an applied migration of the core that unbinds the tenant in its own text; an applied migration is never changed
settings:
  SourceTree:
    composedMigrationLines: classpath:db/migration
```

The location must be on the class path of the run that executes the probe,
which it is where the module depends on the core's library.

## 0.1.8 against 0.1.7

The probe fixture takes an optional key `addresses.unrouted_depth`, the
number of segments below the address of an object from which a service routes
nothing. `CheckOrderConformanceProbe` and `NotFoundIdentityProbe` append that
many segments of the kit's marker to the address they ask below, so that a
service whose addresses carry further objects below an object can pass them
while it answers as its contract demands. The kit does not check the depth a
service names: where the service routes something there, it does not answer
`NOT_FOUND` 404 and the probe is red.

- Both probes built the path they expect no route to carry as one segment of
  the kit's marker below an object (`CheckOrderConformanceProbe` below an object it
  creates, `NotFoundIdentityProbe` below the absent address) and expected
  `NOT_FOUND` 404 without `data` there (C8.3, C8.4). For a service whose
  addresses go deeper, that path is a routed address: a read of a part of a
  document one segment below the document's address that lacks a required
  argument answers `ARGUMENT_MISSING` 400, as C1.3 demands, and both probes
  reported it.
- They now ask `addresses.unrouted_depth` segments of the marker below the
  same address. Their expectation is unchanged: `NOT_FOUND` 404 without
  `data`, byte for byte the answer of every other cause in
  `NotFoundIdentityProbe`, and neither probe admits a declared departure.
  `PUT` and the colon verb of `CheckOrderConformanceProbe` stay on the
  object's own path.
- The key takes a whole number from 1 to 8. The kit refuses any other value
  -- 0, a negative number, more than 8, a fraction, a number written as a
  text, a boolean, a key that is present and null -- naming the resource and
  the field, as it refuses every other defect of the fixture. The depth is 1
  only where the key is absent.

A service that does not set the key changes nothing: the depth is 1, and both
probes ask the same path and expect the same answer as in 0.1.7. A service
whose addresses carry objects one level below an object -- a document at
`docs://<scope>/<folder>/<document>` and its sections at
`docs://<scope>/<folder>/<document>/<section>`, say -- names the depth at
which nothing is routed, one segment below the address of a section:

```yaml
addresses:
  absent: docs://probe-docs/folder/999999
  invisible: docs://other-docs/folder/1
  unrouted_depth: 2
```

Code that builds `ProbeFixture.Addresses` itself keeps the two-argument
constructor, which means a depth of 1.

## 0.1.7 against 0.1.6

The canonical source `TenantRequestFilter` lets a technical failure of the
tenant resolver reach the adapter, so a service answers it as an unexpected
failure (C8.3) and, on MCP, as a tool error instead of an HTTP 500 of the
transport. Two probes no longer report what a service cannot or need not
change, and the adoption guide says how a build that publishes without tests
keeps the board out of it.

- Where the resolver throws a `jakarta.ws.rs.WebApplicationException`
  (`NotAuthorizedException`, `ForbiddenException` and their kin), the request
  filter throws it unchanged, as before: the request is refused at the HTTP
  boundary.
- Where the resolver throws any other `RuntimeException`, the request filter
  binds nothing, stores no handle and lets the request run on; an `Error` is
  not caught. Without a binding there is no stand-in tenant: the next access
  to the tenant (`TenantContext.current()`) asks the resolver again. Where the
  resolver fails again, that failure reaches the adapter and is answered after
  C8.3, as `UNEXPECTED_FAILURE` with its reference and the verb, on MCP as a
  tool error; where it answers a tenant, the call runs under that tenant. A
  call that reads no tenant runs through.
- On the success path nothing changes: the filter resolves and binds once per
  request, and the response filter clears the thread.

A resolver that wants to refuse a request must throw a
`WebApplicationException`; any other `RuntimeException` it throws is taken
for a technical failure, the resolver is asked again at the next access to
the tenant, and a failure there is answered as unexpected.

A service takes the new copy in with `TemplateSync`, since
`TemplateDriftProbe` holds its copy of `tenancy/TenantRequestFilter.java` to
the source:

```
mvn org.codehaus.mojo:exec-maven-plugin:3.5.0:java \
    -Dexec.mainClass=ai.kumbuka.guards.templates.TemplateSync -Dexec.classpathScope=test
```

The copy still catches `RuntimeException`, so the departure a service declares
for `RefusalCatchProbe` on its `tenancy.TenantRequestFilter` stays; its reason
may name the resolver's technical failure beside the failed unbind.

- `NullIsAbsentProbe` leaves out of its comparison, beside `created_at` and
  `updated_at`, every member whose name ends in `_at` and whose value is an
  instant after RFC 3339 in both answers: an object that carries a further
  instant, such as `changed_at`, no longer answers apart between the two
  calls the probe compares. A member on `_at` that holds anything else in
  either answer, or stands in one answer alone, is compared as before. The
  probe takes no list of names and no setting for it, and still admits no
  declared departure (C7.4).
- `MigrationCallbackWitnessProbe` admits a declared departure for an applied
  migration that unbinds the tenant in its own text and runs DDL after it
  (C18.1): an applied migration is never changed, so it stands as a departure
  named by its file. The witness now records the statement and the
  transaction of each DDL command, and a command that ran without the binding
  is found at the one file of the migration lines whose text holds every
  statement of its transaction -- comments and white space aside, a
  placeholder of the migration tool standing for a value without white space,
  quote, comma, parenthesis or semicolon -- named by its path relative to the
  module directory, as for `EnterpriseCatalogueAbsenceProbe` in 0.1.6. Such a
  departure looks like this:

  ```yaml
  exceptions:
    - guard: MigrationCallbackWitnessProbe
      target: src/main/resources/db/migration/V3__grants.sql
      reason: Applied before the rule; it resets the tenant in its own text, and an applied migration is never changed.
  ```

  It admits only the commands that ran without the binding inside that
  migration. A command without the binding in a migration not declared stays
  a finding, and so does one whose transaction no single file holds (a Java
  migration, a group of migrations in one transaction, a placeholder value
  outside that form), found at `migrations`, whatever the profile declares. A
  departure for any target that is no `.sql` file under a migration line is
  reported as not admissible; a declared migration that shows no command
  without the binding is reported as stale. At least one witnessed command
  is still required.
- `docs/adopting.md` says that a profile that publishes without running the
  tests -- such as a library step
  `mvn -B -ntp -Pdeclaration -Dmaven.main.skip=true -Dmaven.test.skip=true
  -Dquarkus.build.skip=true deploy` after the green `mvn verify` of a release
  -- overrides the execution `kumbuka-guards-board` with `<skip>true</skip>`,
  since the board would find only the reports of the build before it and
  fail the step with `--check`; every other build keeps the board with
  `--check`. The board is unchanged.

The other canonical sources, the other probes, the manifests and the realms
are unchanged.

## 0.1.6 against 0.1.5

`EnterpriseCatalogueAbsenceProbe` admits a declared departure for a migration,
and the catalogue describes `TenancyConfigurationGuardProbe` as it checks.

- `EnterpriseCatalogueAbsenceProbe` names a finding in a file of the migration
  lines by its path relative to the module directory, with forward slashes,
  and no longer by its file name; a finding in a main source or a text keeps
  its file name. A finding in a migration may be declared as a departure with
  its reason: the community store may widen a type check to `record` and
  `versioned_ref`, since writing the elements of a checked value as rows and
  reading them back as a tree is no logic of the enterprise part
  (DEC-0060/C11). Such a departure looks like this:

  ```yaml
  exceptions:
    - guard: EnterpriseCatalogueAbsenceProbe
      target: src/main/resources/db/store/V11__records_structure.sql
      reason: The community store carries the structure of a record; the community check refuses both types.
  ```

  A departure is admissible where its target ends in `.sql` and lies under a
  migration line; a departure for a main source or a text is reported as not
  admissible, and a finding there stays open; a declared migration that names
  neither type is reported as stale. A migration line that is the module
  directory itself (`module:.`) admits declared departures too, each named by
  its path relative to the module directory. A bare file name is that path
  only for a migration directly in the module directory under `module:.`; for
  a migration in a directory under that line it meets no finding, which stays
  open, and is reported as stale, and under any other line it lies under none
  and is reported as not admissible. The main sources and the texts are
  searched as before.
- The row of `TenancyConfigurationGuardProbe` in `CATALOGUE.md` says what the
  probe checks: every assignment of a key the main configuration carries is
  nothing but `${<VARIABLE>}`, and a key the file does not assign is no
  finding. The probe is unchanged.

Canonical sources, copies, manifests and realms are unchanged.

## 0.1.5 against 0.1.4

Three probes no longer report what a service does right.

- `TestTaxonomyProbe` follows the start of the database through as many
  classes as it takes: a class that calls `start` or a constructor of a class
  that starts the database starts it too, so a test resource that starts a
  stack that creates the `PostgreSQLContainer` counts, for a `@QuarkusTest`
  and for an \*IT without the service alike; a test class with no path to a
  container is reported as before.
- The probe fixture takes an optional list `assigned`, the members of an
  answer the service assigns to each object (such as `fields.number`), which
  `NullIsAbsentProbe` leaves out of its comparison; a path there that names an
  argument of the create or the update is refused, and without the list the
  probe compares as before.
- `UnknownArgumentProbe` sends no undeclared member inside the `fields` of the
  listing: there `fields` is a filter, open by field name, and a filter on a
  field the service does not know has its own refusal in the code table
  (`PREDICATE_UNKNOWN`), which this probe does not check; the listing's cases
  at the top level and in the query run as before, and so does the case
  inside `fields` for every other call.

Canonical sources, copies, manifests and realms are unchanged.

## 0.1.4 against 0.1.3

Three black-box probes judge a service that carries generated columns or whose
sign-in needs the database.

- The helper `write_copy`, on which `RowLevelSecurityProbe` and
  `FailClosedProbe` judge, leaves generated columns
  (`GENERATED ALWAYS AS (...) STORED`) out of the copy it writes, so the write
  is refused by the policy and no longer by PostgreSQL with `428C9` before the
  policy is asked; its answers are the same.
- `UnexpectedFailureProbe` reads what it needs from the declaration before it
  stops the database, so a declaration that answers 401 without the database
  no longer fails the probe; its checks after the stop are unchanged.

Canonical sources, copies, manifests and realms are unchanged.

## 0.1.3 against 0.1.2

The canonical source `CanonicalJson` carries no empty block: its member check
returned through nine empty arms of a switch for the kinds it writes as they
are, which a service's quality gate counts as nine major findings in its copy.
It now tells those kinds apart before the switch and returns early; what it
writes and what it refuses, with which message, is unchanged. A new test of
the kit holds every canonical source free of an empty statement block, an
empty lambda body included. A service takes the new copy in with
`TemplateSync`, since `TemplateDriftProbe` holds its copy to the source;
probes, manifests and realms are unchanged.

## 0.1.2 against 0.1.1

Four probes of the profile `edition` bind the composed module only where it
carries what their rule is about, read off its code and its tree and never off
a setting. For a repository of that profile:

- Without a `@MessageBundle` under its base package, `MessageBundleProbe` no
  longer asks for one, and still refuses a sentence in Java outside the
  admitted places; `MessagePlaceholderTypeProbe` and
  `PositivePhrasingLintProbe` are aborted with their reason, and the lint asks
  for no `floor`, so `floor: -1` is no longer needed; with a bundle, all three
  hold in full as before.
- Without a migration line, `ClockUsageProbe` asks for no `tokenColumns` and
  judges no token column, and still refuses a time read past the injected
  clock; with a line, it requires `tokenColumns` as before.

A service (profile `service`) and the router notice nothing: every probe
behaves there as in 0.1.1. A service may pin 0.1.2 and need not.

## 0.1.1 against 0.1.0

- The copies of the canonical sources compile under NullAway in every
  service, where 0.1.0's copy of `TenancyConfigurationGuard` did not. The
  service skeleton carries NullAway on every main source of the service it
  writes, so every build of the kit compiles the copies under it.
- Every access token of the kit realms carries the alias of its tenant as the
  string claim `organization`, and the placeholders `{organization.a}` and
  `{organization.b}` name the two aliases, so a composed service that resolves
  the tenant from that claim can run the black-box probes; both are additive,
  and a service that does not read the claim sees no difference.
- The Javadoc of the canonical `StringUuidConverter` names the foreign
  interface its nullable returns follow.
