/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.copies.surface;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The declaration's version is a hash over the canonical form of RFC 8785
 * (C5.3): any change yields a new one, the same content the same one whatever
 * order its keys were written in, and the text is the scheme's.
 *
 * <p>The cases of {@code surface/DeclarationVersionTest} of memory, against
 * the canonical source. Every expected text below is written out from RFC 8785
 * or from memory's reference, never computed by the class under test: a
 * check whose expectation came from the artefact it checks would agree with it
 * whatever it wrote.
 */
class DeclarationVersionTest {

    /** memory: the version follows the content and nothing else. */
    @Test
    void the_version_follows_the_content_and_nothing_else() {
        Map<String, Object> declaration = declaration("Reads one entry.");
        String version = CanonicalJson.version(declaration);

        assertThat(version).startsWith("sha256:").hasSize("sha256:".length() + 64);
        assertThat(CanonicalJson.version(reordered(declaration)))
            .as("the order the keys were written in is not content")
            .isEqualTo(version);
        assertThat(CanonicalJson.version(declaration("Reads one entry again.")))
            .as("RED STATE, observed: a changed text is a new version")
            .isNotEqualTo(version);
    }

    /** memory: a text with a line break is written as the reference writes it. */
    @Test
    void a_text_with_a_line_break_is_written_as_the_reference_writes_it() {
        Map<String, Object> declaration = declaration("Reads one entry.\nThen another.\t\u0001");

        assertThat(CanonicalJson.write(declaration))
            .as("the line feed, the tab and a character below 0x20 escaped, and a comma between members and "
                + "between elements only")
            .isEqualTo("{\"calls\":[{\"description\":\"Reads one entry.\\nThen another."
                + "\\t\\u0001\",\"identity\":\"memory_read\",\"refusals\":[\"NOT_FOUND\"]}],"
                + "\"scheme\":\"memory\"}");
        assertThat(CanonicalJson.version(declaration))
            .as("the SHA-256 of that text, computed with sha256sum outside this test")
            .isEqualTo("sha256:" + "210f8b33c518e2f674360572228cc6029fe5c53363db2f5f645b331c3583d3db");
    }

    /**
     * The example of RFC 8785, section 3.2.2 and 3.2.3: member order by UTF-16
     * code units, the number form of ECMAScript, and the string escapes of the
     * scheme, which a text written by hand gets wrong first.
     */
    @Test
    void the_canonical_form_is_the_one_of_rfc_8785() {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("numbers", List.of(333333333.33333329, 1E30, new BigDecimal("4.50"), 2e-3, 0.000000000000000000000000001));
        value.put("string", "€$\u000f\nA'B\"\\\\\"/");
        value.put("literals", Arrays.asList(null, true, false));

        assertThat(CanonicalJson.write(value)).isEqualTo(
            "{\"literals\":[null,true,false],\"numbers\":[333333333.3333333,1e+30,4.5,0.002,1e-27],"
                + "\"string\":\"€$\\u000f\\nA'B\\\"\\\\\\\\\\\"/\"}");
    }

    /** The two control characters the scheme writes in their short form, which the services' own text did not. */
    @Test
    void backspace_and_form_feed_are_written_in_their_short_form() {
        assertThat(CanonicalJson.write(List.of("\b\f"))).isEqualTo("[\"\\b\\f\"]");
    }

    @Test
    void members_are_ordered_by_their_utf_16_code_units() {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("€", 1);
        value.put("\r", 2);
        value.put("😀", 3);
        value.put("1", 4);
        value.put("ö", 5);

        assertThat(CanonicalJson.write(value)).isEqualTo("{\"\\r\":2,\"1\":4,\"ö\":5,\"€\":1,\"😀\":3}");
    }

    @Test
    void a_member_that_is_no_member_of_a_json_document_is_refused() {
        Map<Object, Object> numberKey = new LinkedHashMap<>();
        numberKey.put(1, "one");
        List<Object> withSet = new ArrayList<>();
        withSet.add(Set.of("a"));

        assertThatThrownBy(() -> CanonicalJson.write(Map.of("calls", withSet)))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("the value.calls[0] is a");
        assertThatThrownBy(() -> CanonicalJson.write(numberKey))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("has a key that is no text");
        assertThatThrownBy(() -> CanonicalJson.write(List.of(Double.NaN)))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("not a finite number");
        assertThatThrownBy(() -> CanonicalJson.write(Thread.State.NEW))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("which is no member of a JSON document");
    }

    private static Map<String, Object> declaration(String description) {
        Map<String, Object> call = new LinkedHashMap<>();
        call.put("identity", "memory_read");
        call.put("description", description);
        call.put("refusals", List.of("NOT_FOUND"));
        Map<String, Object> declaration = new LinkedHashMap<>();
        declaration.put("scheme", "memory");
        declaration.put("calls", List.of(call));
        return declaration;
    }

    private static Map<String, Object> reordered(Map<String, Object> declaration) {
        Map<String, Object> reordered = new LinkedHashMap<>();
        List.copyOf(declaration.keySet()).reversed().forEach(key -> reordered.put(key, declaration.get(key)));
        return reordered;
    }
}
