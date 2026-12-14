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
import java.math.BigInteger;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Every kind of member the canonical {@code CanonicalJson} admits is written,
 * and every other kind is refused with the message it always gave. The
 * expected texts are written out from RFC 8785 -- numbers in the form of
 * ECMAScript, literals as they are, members ordered by their keys -- and the
 * messages from the source as it stood before its admitted kinds were read
 * apart from the switch, never computed by the class under test.
 */
class CanonicalJsonMemberTest {

    /** Each scalar as the one element of a list: the scheme's implementation reads an object or an array. */
    @Test
    void every_scalar_kind_is_written_as_rfc_8785_writes_it() {
        assertThat(element(null)).isEqualTo("[null]");
        assertThat(element("a\"b")).isEqualTo("[\"a\\\"b\"]");
        assertThat(element(Boolean.TRUE)).isEqualTo("[true]");
        assertThat(element(Boolean.FALSE)).isEqualTo("[false]");
        assertThat(element(Integer.valueOf(-7))).isEqualTo("[-7]");
        assertThat(element(Long.valueOf(4294967296L))).isEqualTo("[4294967296]");
        assertThat(element(Short.valueOf((short) 300))).isEqualTo("[300]");
        assertThat(element(Byte.valueOf((byte) -128))).isEqualTo("[-128]");
        assertThat(element(new BigInteger("9007199254740992"))).isEqualTo("[9007199254740992]");
        assertThat(element(new BigDecimal("1.50"))).isEqualTo("[1.5]");
        assertThat(element(Double.valueOf(1.0))).isEqualTo("[1]");
        assertThat(element(Float.valueOf(0.5f))).isEqualTo("[0.5]");
    }

    @Test
    void a_map_and_a_list_of_every_kind_are_written_with_their_members() {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("text", "t");
        value.put("list", Arrays.asList(null, true, 1, 2L, (short) 3, (byte) 4,
            BigInteger.TEN, new BigDecimal("0.25"), 2.5, 1.5f));
        value.put("map", Map.of());

        assertThat(CanonicalJson.write(value))
            .isEqualTo("{\"list\":[null,true,1,2,3,4,10,0.25,2.5,1.5],\"map\":{},\"text\":\"t\"}");
    }

    @Test
    void a_number_that_is_not_finite_is_refused() {
        assertThatThrownBy(() -> CanonicalJson.write(List.of(Double.POSITIVE_INFINITY)))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("the value[0] is not a finite number, which RFC 8785 cannot write");
        assertThatThrownBy(() -> CanonicalJson.write(Map.of("n", Double.NaN)))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("the value.n is not a finite number, which RFC 8785 cannot write");
        assertThatThrownBy(() -> CanonicalJson.write(Float.NEGATIVE_INFINITY))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("the value is not a finite number, which RFC 8785 cannot write");
    }

    @Test
    void a_member_of_another_kind_is_refused_with_its_place_and_its_type() {
        assertThatThrownBy(() -> CanonicalJson.write(new Object()))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("the value is a Object, which is no member of a JSON document");
        assertThatThrownBy(() -> CanonicalJson.write(Map.of("calls", List.of('c'))))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("the value.calls[0] is a Character, which is no member of a JSON document");
        assertThatThrownBy(() -> CanonicalJson.write(Map.of(1, "one")))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("the value has a key that is no text");
    }

    private static String element(Object member) {
        return CanonicalJson.write(Arrays.asList(member));
    }
}
