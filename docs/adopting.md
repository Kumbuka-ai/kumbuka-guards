<!--
Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
SPDX-License-Identifier: AGPL-3.0-only
This file is part of Kumbuka and is licensed under the GNU Affero
General Public License v3.0 only. See the LICENSE file in the
repository root for the full licence text.
-->
# Adopting the kit in a service

The full reference for a repository that pins the kit: the guard profile, the
Maven executions that run the probes, the canonical sources, the black-box and
database probes, and the conformance board. The short path is in the
[README](../README.md#quick-start); what each probe checks is in
[CATALOGUE.md](../CATALOGUE.md).

- [The guard profile](#the-guard-profile)
- [Which probes run: the profile's manifest](#which-probes-run-the-profiles-manifest)
- [Conditional probes](#conditional-probes)
- [Running the static probes: Surefire scans the static artefact](#running-the-static-probes-surefire-scans-the-static-artefact)
- [The canonical sources: the sync tool and the drift probe](#the-canonical-sources-the-sync-tool-and-the-drift-probe)
- [The shared code table](#the-shared-code-table)
- [No copy of a probe](#no-copy-of-a-probe)
- [The test scope and the packaged program](#the-test-scope-and-the-packaged-program)
- [The black-box probes: Failsafe scans the probes artefact](#the-black-box-probes-failsafe-scans-the-probes-artefact)
- [The database probes](#the-database-probes)
- [The conformance board](#the-conformance-board)

## The guard profile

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
departure at all is listed in [CATALOGUE.md](../CATALOGUE.md).

The text probes read the module's files relative to the directory the build
runs from: `src/main/java`, `src/main/resources` and `src/test/java` by default,
each settable under `settings.SourceTree` (`mainJava`, `mainResources`,
`testJava`, `configuration`, `migrationLines`, `composedMigrationLines`,
`declaration`, `tools`).

`composedMigrationLines` is for an edition module that runs no migrations of
its own and composes those of the core, which lie in a library on its class
path: it names their location, `classpath:<path>`, several separated by
commas, so that an applied core migration that unbinds the tenant in its own
text can stand there as a departure of `isolation.MigrationCallbackWitnessProbe`
with the same reason as in the core:

```yaml
settings:
  SourceTree:
    composedMigrationLines: classpath:db/migration
```

The kit reads the `.sql` files under each location from the class path of the
test run, from a JAR that carries directory entries for the location (a JAR
built with Maven does) and from a directory outside the module alike, and
refuses a location under which the class path holds none and an entry without
`classpath:`, naming the key. A JAR without directory entries for the location
is not found on the class path and not read: a location whose files lie only
in such a JAR is refused, naming the key. A composed line is no migration line of the
module: `migrationLines` and every probe that reads it stay as they are.

## Which probes run: the profile's manifest

**The profile binds the probes of its manifest, and no other.** The manifest
of each profile is a resource of `kumbuka-guards-core`,
`ai/kumbuka/guards/core/profiles/<profile>.tsv`, one row per probe with its
binding; [CATALOGUE.md](../CATALOGUE.md) ("The profiles") lists all three. A
probe the profile of a repository does not bind is skipped before any of its
tests runs, with the reason that the manifest does not list it: Surefire and
Failsafe report it as skipped, never as passed. A probe the profile binds that
does not run is red on the board (below).

## Conditional probes

A few probes hold a rule that binds only some repositories of a profile, and
run only where the profile says the condition holds:

```yaml
settings:
  VerbSurfaceConformanceProbe:
    administrationSurface: true      # the service keeps scope vocabulary
  PermissionConformanceProbe:
    roleSource: platform.SystemRoles # the service maps roles to permissions
```

Where the condition does not hold, the probe is aborted with its reason, and
Surefire reports it as skipped with that reason: a probe that does not run is
never reported as passed. A service that carries an administration surface
and does not set the switch is red. The manifests name each condition beside
the binding.

## Running the static probes: Surefire scans the static artefact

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
                <skipTests>${skipITs}</skipTests>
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
execution scans: a probe never runs without a profile.

A build that skips the integration tests leaves no declaration behind, and the
declaration probes then fail loud naming the file; so the declaration
execution skips with the integration tests, as above with
`<skipTests>${skipITs}</skipTests>` and the property `skipITs` defined as
`false` in the POM. The same holds for the tool list, `target/tools.json`, the
result of `tools/list` that `ToolSchemaProjectionProbe` holds against the
declaration.

The module `adoption` of this repository is the proof: it pins
`kumbuka-guards-service` in test scope, carries a profile, configures these
executions, carries the copies of the canonical sources the sync tool wrote
for it, and its test `SurefireRanTheProbesTest` reads the reports Surefire
wrote and finds every probe of the artefact run green against it, the
conditional ones with their condition set and the drift probe among them, and
nothing else of the artefact run at all. `SurefireRanThePackagedProbeTest`
reads the report of the packaged execution, after `package`, and finds the
probe of the packaged program run green against the module's JAR.

## The canonical sources: the sync tool and the drift probe

Some production code has to be the same in every service -- the tenancy
template, the types `Count` and `VerbName` of the log facades, the page, the
canonical JSON form of the declaration's version -- and cannot be a
dependency, because the kit never reaches an image. The kit holds it once, as
canonical sources
([`templates/src/main/resources/canonical/`](../templates/src/main/resources/canonical/)),
and the service carries copies. [CATALOGUE.md](../CATALOGUE.md) lists each
source and the version of the services it was taken from.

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
service's tree can turn a write outwards.

The copies are committed with the service; they need what the service already
builds against (Quarkus ArC, Hibernate ORM, Flyway, JAX-RS, JBoss Logging,
Jackson, JSpecify) and the implementation of RFC 8785:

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
([`canonical/README.md`](../templates/src/main/resources/canonical/README.md)).

**The drift probe**, `templates.TemplateDriftProbe` in `kumbuka-guards-static`,
runs in the Surefire execution `kumbuka-guards` with the other static probes;
the include pattern takes it. It reads the copies from
`settings.SourceTree.mainJava`, takes each back by the reversal of exactly that
rewriting and compares it with the canonical source byte for byte; a missing
copy and a differing one are red, with the path and the first line that
differs. It admits no declared departure. A change a copy needs is a change of
the canonical source in the kit, released with a version of the kit.

**What the tenancy template does when a binding goes wrong.** Three cases are
refused rather than repaired, and none leaves a tenant behind:

- *An unbind out of order at the end of a request.* The request filter binds
  the request's tenant; where the request's code binds another tenant over it
  and leaves that binding open, the unbind in the response filter fails, out
  of order, and the request still ends in a 500. Whatever the outcome of that
  unbind, the response filter then empties the thread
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
- *A resolver that fails.* The request filter resolves the tenant once per
  request and binds it. Where the resolver throws a
  `jakarta.ws.rs.WebApplicationException` (`NotAuthorizedException`,
  `ForbiddenException` and their kin), the filter throws it unchanged and the
  request is refused at the HTTP boundary: a resolver that means to refuse a
  request that is not entitled to a tenant or cannot be assigned one throws
  such an exception. Where it throws any other `RuntimeException`, a
  technical failure such as the tenant directory's database out of reach, the
  filter binds nothing and lets the request run on; an `Error` is not caught.
  Without a binding there is no stand-in tenant and no default: the next
  access to the tenant, `current()`, asks the resolver again. Where the
  resolver fails again, that failure reaches the adapter, which answers it as
  `UNEXPECTED_FAILURE` with its reference and the verb (C8.3), on MCP as a
  tool error rather than a transport failure; where it answers a tenant, the
  call runs under that tenant. A call that reads no tenant, such as
  `initialize` or `tools/list` on MCP, runs through.
- *A second tenant in one transaction.* `TenantDatabaseBinding` sets
  `app.tenant_id` once per transaction. A second call with the same tenant is
  a no-op; a second call with a different tenant is logged
  (`tenant rebinding inside one transaction: <first> -> <second>`) and refused
  with an `IllegalStateException`, without a second `set_config`: the
  transaction keeps its first tenant, and where the exception leaves the
  transactional method, as it does from `TenantBindingInterceptor`, the
  transaction is rolled back.

## The shared code table

The refusal codes and statuses every service shares are the same in every
service. The kit holds the table once, as the canonical table
`templates/src/main/resources/canonical/refusal/shared-codes.tsv` with the
list of the members of `data` beside it (`data-members.tsv`), both under the
checksums of `canonical/SHA256SUMS`, transcribed from the service contract and
from no service. A service carries no copy of it: its code table is its own
`surface.RefusalCode`, one enum with the shared codes and its own, and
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

The probe runs for the profile `service`. [CATALOGUE.md](../CATALOGUE.md)
lists every row with its binding and why.

## No copy of a probe

A service copies no probe of the kit into its tree, under any name.
`kit.CopiedProbeProbe` reads every Java source of the test tree
(`settings.SourceTree.testJava`) and reports a class that declares a type
under the name of a probe of the kit or of a service guard a probe replaces
(the list `ai/kumbuka/guards/statics/kit/probe-names.tsv`, derived from
[CATALOGUE.md](../CATALOGUE.md) and held against it by the kit's build), and a
class whose body is a copy of a probe under another name: after comments,
imports, whitespace, literals and its own name are taken out, it shares at
least 40 runs of ten tokens with one probe, and at least a fifth of its own
runs or of the probe's. The artefacts `static` and `probes` carry the sources
of their probes for this under `META-INF/kumbuka-guards/probe-sources/`. A
class the service keeps on purpose is declared with its fully qualified name
and its reason.

## The test scope and the packaged program

The kit reaches a service in test scope alone and never its program.
`packaged.TestScopeProbe` reads the module's `pom.xml` and, where it stands on
disk, the parent POM: every dependency `ai.kumbuka:kumbuka-guards*` carries
`<scope>test</scope>`, written out (a management entry may leave the scope
out, and one that names a scope names `test`). And it reads the packaged
program the build wrote, by default `target/quarkus-app`, every archive inside
it included: no artefact of the kit and no class of the package
`ai.kumbuka.guards` outside the packages of the module's own main sources. A
program that is missing is red, never green, so the probe runs after
`package`, in the execution `kumbuka-guards-packaged` above; a build that
stops before `package` (`mvn test`) does not run it. A module that packs
something else names it:

```yaml
settings:
  TestScopeProbe:
    packaged: target/kumbuka-memory-runner.jar   # relative to the module; several separated by commas
```

The rule holds for every repository, so the probe admits no departure and runs
for every profile. `adoption` runs it against its JAR and `fixture-service`
against the program its image is built from.

## The black-box probes: Failsafe scans the probes artefact

The black-box probes in `kumbuka-guards-probes`, packages
`ai.kumbuka.guards.probes.wire` and `ai.kumbuka.guards.probes.isolation`,
measure the service as a caller sees it and as its database stands: each
starts the service's image with Testcontainers, beside a PostgreSQL 16 and a
Keycloak 26.0 with the kit's test realms, reads its declaration at
`GET /api/declaration`, and drives it over REST and MCP. A probe holds the
rule; what is particular to the service stands in two places of the service:
the guard profile, which names the image and its environment, and the probe
fixture, which names the calls. [CATALOGUE.md](../CATALOGUE.md) lists what
each probe checks.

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

**A composition that resolves the tenant from the token.** Every access token
of the kit realms carries the claim `organization`, a single string: the alias
of its realm's tenant. A service bound to one tenant by its environment does
not read it. A composed service that resolves the tenant from this claim alone
-- one alias, looked up in its own database, with no default -- refuses every
token until the alias is known to it, so its probe fixture lays down the
mapping the kit cannot: `{organization.a}` to `{tenant.a}` and
`{organization.b}` to `{tenant.b}`, in an SQL file under `database.after`,
which runs once the service has migrated its schema and before the first
probe. The kit names no table for it; the composition writes its own. No file
of the fixture runs after the probes, and none is needed to remove the
mapping: every start of the service gets a database of its own, which the kit
creates for that start and discards with its containers, and the mapping goes
with it.

**The identities.** Keycloak imports two realms of the kit, one per tenant:
`kumbuka-probe` with `probe-writer`, `probe-second`, `probe-reader` and
`probe-roleless`, and `kumbuka-probe-other` with `probe-other`. Every user has
a fixed `sub`. The probes request real tokens by direct grant, with the
audience of `settings.Identity`; nothing is faked with `@TestSecurity`. Which
rights an identity holds is the service's data, which the probe fixture lays
down: the writer and the second writer may write in the visible scope, the
reader may read it and nothing else, the identity without a role holds
nothing. A service that still reads a caller's permissions from the roles of
the token names the realm roles the writers and the reader hold; the identity
without a role never holds one:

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
  unrouted_depth: 1                           # optional: marker segments below the address, the depth the service routes nothing at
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
always leaves out; without the key it compares as before. The instants need no
entry: `created_at`, `updated_at` and every other member whose name ends in
`_at` and whose value is an RFC 3339 instant in both answers (`changed_at`,
say) are left out by the probe itself, while a member on `_at` that holds
anything else in either answer is compared. Only members the
service assigns belong here: the probe refuses a path that names an argument
of the create or the update, or a member that holds one, since leaving it out
could hide a finding.

**The unrouted depth.** `CheckOrderConformanceProbe` and
`NotFoundIdentityProbe` each ask one path below an address and expect
`NOT_FOUND` 404 without `data` there (C8.3); `NotFoundIdentityProbe` also
expects that answer byte for byte the answer of every other cause (C8.4). The
path is the REST path of the object the probe creates (for
`NotFoundIdentityProbe`, of the absent address) plus
`addresses.unrouted_depth` segments of the kit's marker. Without the key the
depth is 1, one segment. The service chooses the depth as the one from which
it routes nothing any more: where a part of a document sits one segment below
the document's address, one segment below a document is a routed address that
answers its own refusal (a missing required argument, say, which C1.3 decides
before the object), so that service writes `unrouted_depth: 2`. The key takes
a whole number from 1 to 8. Nothing in the kit checks that the service routes
nothing at that depth: where it does route something there, it does not
answer `NOT_FOUND` 404 and the probe is red.

Data a service reads but the platform writes -- the scope directory, the
grants -- is laid down by the fixture's SQL files, written with the
placeholders of the environment table, never by the probe. The kit refuses a
fixture with an unknown key at any level, a missing role or field, a method
or path that cannot be a call, a placeholder it does not know, an SQL file it
cannot find, an assigned member that is no path of member names, and an
unrouted depth that is no whole number from 1 to 8, and names the field.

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

## The database probes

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

`isolation.MigrationCallbackWitnessProbe` witnesses the migrations as the
image runs them and finds a command that ran without the tenant bound at the
one migration file whose text holds its transaction: a file of the module's
migration lines by its path relative to the module directory
(`src/main/resources/db/migration/V3__grants.sql`), a file under a composed
migration line (`settings.SourceTree.composedMigrationLines`) by
`classpath:<line>/<file>` (`classpath:db/migration/V9__example.sql`), and what
no single file holds at `migrations`. A departure is admissible only for such a
file, as an applied migration that unbinds the tenant in its own text (C18.1):
an edition module that composes the core's migrations declares the same
departure as the core, by the classpath name and with the core's reason.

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
field. [CATALOGUE.md](../CATALOGUE.md) lists what each probe reads.

The module `adoption` is the proof: it adds this execution unchanged, and its
test `FailsafeRanTheProbesTest` reads the Failsafe reports and finds every
probe of the artefact run green against its image, and nothing else of the
artefact run at all. Its classes are no runnable application, so its image
runs the sound service of the module `fixture-service`.

## The conformance board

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
  "kitVersion" : "0.1.5",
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
of this build -- it did not run -- are failing; one that was skipped (its
condition, or no Docker) stands under `skippedProbes` with the reason its
report gives; a probe the profile does not bind is in neither list. With
`--check` the tool fails the build after writing the entry where a bound probe
is failing. A build that skips the integration tests skips the entry with
them, as above.

**A build that publishes without tests.** A profile of the service that
deploys an artefact without running the tests -- a library step after the
green `mvn verify` of a release, such as
`mvn -B -ntp -Pdeclaration -Dmaven.main.skip=true -Dmaven.test.skip=true
-Dquarkus.build.skip=true deploy` -- still reaches `post-integration-test`,
and `-Dmaven.test.skip=true` does not set `skipITs`: the board runs, finds
only the reports of the build before it, takes every bound probe for one that
did not run, and with `--check` fails the step. Such a profile overrides the
execution `kumbuka-guards-board` and skips it:

```xml
<profile>
    <id>declaration</id>
    <build>
        <plugins>
            <plugin>
                <groupId>org.codehaus.mojo</groupId>
                <artifactId>exec-maven-plugin</artifactId>
                <executions>
                    <execution>
                        <id>kumbuka-guards-board</id>
                        <configuration>
                            <skip>true</skip>
                        </configuration>
                    </execution>
                </executions>
            </plugin>
        </plugins>
    </build>
</profile>
```

Only a profile that runs no tests skips the board; every other build keeps it,
with `--check`, so that the entry of a build that ran the probes is the
verdict over them. To write the entry of a red build, run `mvn verify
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

No workflow gathers the entries of many repositories yet: the overview is
run over entries collected by hand.
