/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption.adapter.payload;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * The members of {@code data} a refusal of this service can carry (C8.7).
 *
 * @param attempted the call as the caller's surface names it
 * @param offenders the declared names of the arguments the refusal concerns
 * @param accepts   what the call or the address accepts
 * @param reference the identifier of an unanticipated failure
 */
public record RefusalDataPayload(
    @JsonProperty("attempted") String attempted,
    @JsonProperty("offenders") List<String> offenders,
    @JsonProperty("accepts") List<String> accepts,
    @JsonProperty("reference") String reference) {
}
