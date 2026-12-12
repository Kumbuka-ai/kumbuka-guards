<!--
Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
SPDX-License-Identifier: AGPL-3.0-only
This file is part of Kumbuka and is licensed under the GNU Affero
General Public License v3.0 only. See the LICENSE file in the
repository root for the full licence text.
-->
# canonical

The canonical sources of the code every service must carry byte-identical
after its service name (C19.1, ADR-0027): production code that cannot be a
dependency of a service, so each service holds a copy and the kit checks every
copy against the source here.

## Format

- Each canonical source is a Java file under this directory, at
  `<family>/<package below the base package>/<Class>.java`, for example
  `tenancy/tenancy/TenantBound.java` or `logging/surface/Count.java`. The
  family groups the sources and is no part of the copy's path: the copy stands
  at `<package below the base package>/<Class>.java` under the directory of the
  service's base package, `src/main/java/ai/kumbuka/memory/tenancy/TenantBound.java`
  for memory.
- A source is stored with its licence header, as a service carries it.
- A canonical table is a data file directly under its family,
  `<family>/<name>.tsv` (below). It is no source: no service carries a copy.
- This `README.md` and `SHA256SUMS` are the only files here that are neither
  a canonical source nor a canonical table.

## The service name

A canonical source is written for a placeholder service: the base package
`ai.kumbuka.template` and the service name `template`. The sync tool writes the
copy of a service by exactly one rewriting, and the drift probe takes a copy
back by exactly its reversal (`ai.kumbuka.guards.templates.ServiceName`):

1. **Package and import declarations.** A line that begins with
   `package ai.kumbuka.template.`, `import ai.kumbuka.template.` or
   `import static ai.kumbuka.template.` carries the service's base package in
   place of `ai.kumbuka.template`, and is otherwise unchanged.
2. **The named site.** The one line

   ```
       public static final String SERVICE = "template";
   ```

   -- the constant `SERVICE` of `tenancy/TenancyConfigurationGuard.java`, from
   which the configuration key `<service>.tenant-id` and the variable
   `<SERVICE>_TENANT_ID` are derived -- carries the service's name in place of
   `template`.

Nothing else is rewritten on the way into a service, and nothing else may
differ: a copy whose text, taken back by the reversal of these two rules, is
not the canonical source byte for byte has drifted -- whitespace, comments,
the order of imports and line endings included. A source that needs a name of
the service elsewhere derives it from these two places (a key from
`SERVICE`, a key of a request property from its own class name), so the kit
refuses a source that names `ai.kumbuka.template` outside a package or import
declaration, and a set with no named site or with two. The base package of a
service starts with `ai.kumbuka.`; the sync tool refuses any other, and an
empty one.

## Canonical tables

Some code a service must carry alike cannot be one file in every service,
because the contract keeps it in a class that also holds what is the
service's own. The shared code table of C8.7 is such a case: C8.5 makes
`surface.RefusalCode` the one catalogue of a service, with the shared codes
and the service's own in one enum. The kit holds the shared part as a table,
and a probe measures the service's own code against it
(`refusals.SharedCodeTableProbe`).

- `refusal/shared-codes.tsv`: the table of C8.7, one row per code in the
  contract's order, the columns separated by a tab: `code`, `status`,
  `binding` (`every` where the contract gives every service the condition,
  `conditional` where only a service that has what the row names carries it),
  `members` (the members of `data` the row names beyond `attempted`,
  separated by commas, `-` for none) and `condition` (the condition, as the
  contract words it).
- `refusal/data-members.tsv`: the list of the members of `data` of C8.7, one
  per row, in the contract's order.

Both open with their header and end with a line ending. They are transcribed
from `code-conventions/service-contract.md` in platform-specs at commit
`963f688` (rule C8.7, the code table and the list of members), and from no
service. They carry no licence header: a tab-separated file has no comment
syntax, and the probe reads every line. The kit refuses a table whose
checksum differs from its line, a malformed row, a code twice and a row
naming a member the list lacks (`CanonicalCodeTable`).

## Checksums

`SHA256SUMS` lists every canonical source with its SHA-256, one line per file, in
the line format of `sha256sum`:

```
<64 lower-case hex digits><two spaces><path relative to canonical/>
```

Lines are sorted by path. The file carries no comments and no header, so that
`sha256sum --check --strict SHA256SUMS`, run in this directory, verifies it as
it stands. It is regenerated with

```
cd templates/src/main/resources/canonical
find . -type f ! -name README.md ! -name SHA256SUMS -printf '%P\n' | LC_ALL=C sort | xargs -r sha256sum > SHA256SUMS
```

The canonical tables are listed like the sources. The checksum is the
canonical source's, never a copy's: a copy differs from the source in its
service name and so in its hash. The build of the kit verifies the list
against the files (`ChecksumManifestTest`): a file whose content differs from
its line, a line whose file is missing, a file without a line and a malformed
line each fail the build. The sync tool and the drift probe read the sources
through the list (`CanonicalSources`) and refuse a source whose hash is not
the listed one; the code table probe reads the tables through it
(`CanonicalSources.data`) and refuses a table whose hash is not the listed
one.
