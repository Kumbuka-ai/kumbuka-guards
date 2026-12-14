/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every access token of a kit realm carries the alias of its tenant as the
 * single string claim {@code organization}, read from the realm files without
 * Docker. The aliases are written here, not read from {@link KitRealm}: an
 * expectation taken from the artefact under test would agree with it whatever
 * it says.
 */
class KitRealmOrganizationTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    private static final Map<String, String> ALIAS = Map.of(
        "kit-realm.json", "kumbuka-probe-a",
        "kit-realm-other.json", "kumbuka-probe-b");

    @Test
    void the_probe_client_of_each_realm_maps_the_alias_of_its_tenant_into_the_access_token() throws Exception {
        for (String resource : KitRealm.RESOURCES) {
            JsonNode client = JSON.readTree(KitRealm.render(resource, "kumbuka-notes")).get("clients").get(0);
            List<JsonNode> mappers = new ArrayList<>();
            client.get("protocolMappers").forEach(mapper -> {
                if ("organization".equals(mapper.path("name").asText())) {
                    mappers.add(mapper);
                }
            });

            assertThat(mappers).as("the mapper organization of %s", resource).hasSize(1);
            JsonNode mapper = mappers.get(0);
            assertThat(mapper.get("protocol").asText()).isEqualTo("openid-connect");
            assertThat(mapper.get("protocolMapper").asText()).isEqualTo("oidc-hardcoded-claim-mapper");
            JsonNode config = mapper.get("config");
            assertThat(config.get("claim.name").asText()).isEqualTo("organization");
            assertThat(config.get("claim.value").asText()).as("the alias of %s", resource)
                .isEqualTo(ALIAS.get(resource));
            assertThat(config.get("jsonType.label").asText()).isEqualTo("String");
            assertThat(config.get("access.token.claim").asText()).isEqualTo("true");
            assertThat(config.get("id.token.claim").asText()).isEqualTo("false");
            assertThat(config.get("introspection.token.claim").asText()).isEqualTo("true");
            assertThat(config.get("userinfo.token.claim").asText()).isEqualTo("false");
        }
    }

    @Test
    void the_aliases_are_the_constants_of_the_kit_realm_and_differ() {
        assertThat(KitRealm.ORGANIZATION_A).isEqualTo(ALIAS.get("kit-realm.json"));
        assertThat(KitRealm.ORGANIZATION_B).isEqualTo(ALIAS.get("kit-realm-other.json"));
    }
}
