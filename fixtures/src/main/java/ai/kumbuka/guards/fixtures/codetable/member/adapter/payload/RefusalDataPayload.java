/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.codetable.member.adapter.payload;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;

/** The members of data a refusal carries beyond its code and message. */
public record RefusalDataPayload(
    @JsonProperty("attempted") String attempted,
    @JsonProperty("offenders") String offenders,
    @JsonProperty("accepts") String accepts,
    @JsonProperty("state") String state,
    @JsonProperty("next") String next,
    @JsonProperty("waiting_for") String waitingFor,
    @JsonProperty("address") String address,
    @JsonProperty("conflict_token") String conflictToken,
    @JsonProperty("fields") String fields,
    @JsonProperty("service") String service,
    @JsonProperty("reference") String reference,
    @JsonProperty("holder") String holder) {

    /** No member: the scheme a stale token names, a constant and no field of a refusal. */
    static final String SCHEME = "fixture";

    /** No member either: marked for the mapper to leave out. */
    @JsonIgnore
    public boolean isEmpty() {
        return attempted == null;
    }
}
