<!--
Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
SPDX-License-Identifier: AGPL-3.0-only
This file is part of Kumbuka and is licensed under the GNU Affero
General Public License v3.0 only. See the LICENSE file in the
repository root for the full licence text.
-->
# canonical

The canonical sources of the code every service must carry byte-identical:
production code that cannot be a dependency of a service, so each service holds
a copy and the kit checks every copy against the source here.

## Format

- Each canonical source is a file under this directory, in a subdirectory per
  family (for example `tenancy/`, `logging/`). The path below `canonical/` is the
  name the copy in a service is checked under.
- A source is stored exactly as a service carries it, licence header included.
  Nothing is generated or rewritten on the way into a service.
- This `README.md` and `SHA256SUMS` are the only files here that are not
  canonical sources.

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

The build of the kit verifies the list against the files
(`ChecksumManifestTest`): a file whose content differs from its line, a line
whose file is missing, a file without a line and a malformed line each fail the
build. The list is empty until the first canonical source enters.
