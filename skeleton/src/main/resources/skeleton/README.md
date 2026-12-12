<!--
Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
SPDX-License-Identifier: AGPL-3.0-only
This file is part of Kumbuka and is licensed under the GNU Affero
General Public License v3.0 only. See the LICENSE file in the
repository root for the full licence text.
-->
# skeleton

This directory will hold the skeleton of a new Kumbuka service: the starting
point a new service repository is created from, with the complete guard set of
the kit already in place.

What it will contain:

- the build of a service that pins the `kumbuka-guards-service` profile artefact
  in test scope;
- a `kumbuka-guards.yaml` with the profile, the service name, the base package and
  no declared exceptions;
- the probe fixture a service supplies for the black-box probes;
- copies of the canonical sources of `kumbuka-guards-templates`, at the checksums
  of the kit version it pins.

The skeleton fixes only the start. The probes it runs stay in the kit; a service
never copies a probe into its own tree.

It is empty for now and is built out together with the conformance board.
