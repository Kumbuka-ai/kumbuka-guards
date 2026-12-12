/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.harness;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.assertj.core.api.Assertions.assertThat;

/** Stands for a probe that reads a configuration parameter of its launcher request. */
@ExtendWith(ConfigurationProbe.Configured.class)
class ConfigurationProbe {

    static final String PARAMETER = "kumbuka.guards.harness-test";

    @Test
    void the_parameter_is_set(String value) {
        assertThat(value).as("no " + PARAMETER).isEqualTo("set");
    }

    /** Hands the test the parameter as its launcher request carries it. */
    static final class Configured implements ParameterResolver {

        @Override
        public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
            return parameter.getParameter().getType() == String.class;
        }

        @Override
        public Object resolveParameter(ParameterContext parameter, ExtensionContext context) {
            return context.getConfigurationParameter(PARAMETER).orElse("absent");
        }
    }
}
