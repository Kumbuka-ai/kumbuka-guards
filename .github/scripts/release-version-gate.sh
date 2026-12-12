#!/usr/bin/env bash
# Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
# SPDX-License-Identifier: AGPL-3.0-only
# This file is part of Kumbuka and is licensed under the GNU Affero
# General Public License v3.0 only. See the LICENSE file in the
# repository root for the full licence text.

# A PUBLISHED VERSION IS NEVER PUBLISHED AGAIN.
#
# Asks the Maven repository whether <groupId>:<artifactId>:<version> is already
# there, by requesting its POM. Every module of the kit is released together
# under one version, so the parent POM stands for the whole release.
#
# Three answers, and only one of them is green:
#   200        -> RED, the version is published; nothing may be deployed.
#                 GitHub Packages answers a present file with a 302 to its
#                 blob storage, so the redirect is followed (-L) and the final
#                 answer is read. The netrc names only the repository host, so
#                 the credentials are not sent on to the storage host.
#   404        -> GREEN, the repository says "not found" in so many words.
#   anything else (401, 403, 5xx, a timeout, a curl error) -> RED as UNKNOWN.
#   A refusal is never read as absence: a gate that turns green on "denied"
#   turns green exactly when the token lost its scope.
#
# Usage: release-version-gate.sh <repository-url> <groupId> <artifactId> <version>
# Credentials: GATE_USER and GATE_TOKEN in the environment. They are handed to
# curl through a netrc on a file descriptor, never on its command line.

set -euo pipefail

if [ "$#" -ne 4 ]; then
  echo "usage: $0 <repository-url> <groupId> <artifactId> <version>" >&2
  exit 2
fi

repo_url="${1%/}"
group_path="${2//.//}"
artifact="$3"
version="$4"
url="$repo_url/$group_path/$artifact/$version/$artifact-$version.pom"
coordinate="$2:$artifact:$version"

: "${GATE_USER:?GATE_USER is not set}"
: "${GATE_TOKEN:?GATE_TOKEN is not set}"
host="$(printf '%s' "$repo_url" | sed -E 's#^[a-z]+://([^/]+).*#\1#')"

rc=0
code="$(curl -sSL -o /dev/null -w '%{http_code}' --max-time 60 \
  --netrc-file <(printf 'machine %s login %s password %s\n' "$host" "$GATE_USER" "$GATE_TOKEN") \
  "$url")" || rc=$?

if [ "$rc" -ne 0 ]; then
  echo "::error::version gate: curl failed (exit $rc) for $url — the state of $coordinate is UNKNOWN, refusing to continue"
  exit 1
fi

case "$code" in
  200)
    echo "::error::version gate RED: $coordinate is already published ($url answered 200) — refusing to publish it again"
    exit 1
    ;;
  404)
    echo "version gate GREEN: $coordinate is not published ($url answered 404)"
    ;;
  *)
    echo "::error::version gate: $url answered $code, not 'not found' — the state of $coordinate is UNKNOWN, refusing to continue"
    exit 1
    ;;
esac
