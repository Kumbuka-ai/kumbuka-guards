/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.EnumMap;
import java.util.Map;

/**
 * Real access tokens of the kit realms, requested from the running Keycloak by
 * direct grant and kept for the run. No identity is fingered: what the service
 * reads is a token a real realm signed, with the audience it validates.
 */
final class Tokens {

    private final String keycloak;
    private final Map<KitRealm.Identity, String> issued = new EnumMap<>(KitRealm.Identity.class);

    /** Tokens from the Keycloak at {@code keycloak}, as the probe reaches it from outside the network. */
    Tokens(String keycloak) {
        this.keycloak = keycloak;
    }

    synchronized String of(KitRealm.Identity identity) {
        return issued.computeIfAbsent(identity, this::request);
    }

    private String request(KitRealm.Identity identity) {
        String form = "grant_type=password&client_id=" + encode(KitRealm.CLIENT)
            + "&client_secret=" + encode(KitRealm.CLIENT_SECRET)
            + "&username=" + encode(identity.username())
            + "&password=" + encode(KitRealm.PASSWORD);
        HttpRequest request = HttpRequest.newBuilder(
                URI.create(keycloak + "/realms/" + identity.realm() + "/protocol/openid-connect/token"))
            .timeout(Duration.ofSeconds(30))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(form))
            .build();
        try {
            HttpResponse<String> response = Caller.HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            Object token = Json.at(Json.read(response.body()), "access_token");
            if (response.statusCode() != 200 || !(token instanceof String text)) {
                throw new IllegalStateException("the kit realm issued no token for " + identity.username()
                    + ": " + response.statusCode() + " " + response.body());
            }
            return text;
        } catch (IOException e) {
            throw new UncheckedIOException("the kit realm did not answer: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    /** The claim {@code name} of the payload of {@code token}, read without checking the signature. */
    static Object claim(String token, String name) {
        String[] parts = token.split("\\.");
        if (parts.length < 2) {
            return null;
        }
        String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        return Json.at(Json.read(payload), name);
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }
}
