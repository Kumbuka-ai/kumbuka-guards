/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.layers;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.GuardedClasses;
import ai.kumbuka.guards.statics.ServiceClasses;
import ai.kumbuka.guards.statics.SourceTree;
import com.tngtech.archunit.core.domain.JavaClass;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * No adapter hands out a hand-built {@code Map} as an answer: every answer and
 * refusal body is a record (C7.1).
 *
 * <p>In every class of an {@code adapter} package, a method that hands
 * something out -- a resource method, or a public or protected one -- whose
 * declared return type is a map, or a list of maps, hands a hand-built map
 * towards the wire. A private helper that reads a request into a map hands
 * nothing out; a record may carry a map as a component, which is how the
 * content of {@code fields} travels, and a record's accessor is not judged.
 * Synthetic and bridge methods are the compiler's, not the author's. The
 * declaration is the one answer C7.1 admits as a canonical map; it is served
 * inside a response that carries its version as the entity tag, so it is no
 * method's declared return type and needs no exception here.
 *
 * <p>Read by reflection over the compiled adapter classes, nested ones
 * included. Departures are declared per method, as
 * {@code fully.qualified.Class.method}.
 */
@ExtendWith(GuardProfileExtension.class)
public final class PayloadShapeProbe {

    private static final String HTTP_METHOD = "jakarta.ws.rs.HttpMethod";

    @Test
    void no_adapter_hands_out_a_map_as_an_answer(GuardProfile profile) {
        Findings findings = Findings.of(profile, PayloadShapeProbe.class, "C7.1");
        int adapters = 0;
        for (JavaClass imported : GuardedClasses.of(profile)) {
            String layer = SourceTree.layerOf(profile.basePackage(), imported.getPackageName());
            if (!layer.equals("adapter") && !layer.startsWith("adapter.")) {
                continue;
            }
            adapters++;
            Class<?> type = ServiceClasses.load(imported);
            for (Method method : type.getDeclaredMethods()) {
                if (method.isSynthetic() || method.isBridge() || isAccessor(type, method) || !handsOut(method)) {
                    continue;
                }
                if (isMapOrListOfMaps(method.getGenericReturnType())) {
                    findings.add(type.getName() + "." + method.getName(), "hands out "
                        + method.getGenericReturnType().getTypeName() + " as an answer");
                }
            }
        }
        if (adapters == 0) {
            throw new AssertionError(PayloadShapeProbe.class.getSimpleName() + " against " + profile.service()
                + ": no class under " + profile.basePackage() + ".adapter, so there is no answer to judge");
        }
        findings.assertNone("no adapter hands out a hand-built map as an answer",
            "Return a record from adapter.payload with explicit snake_case names; keep a map only as the content of "
                + "fields, produced by one mapping per object type in the domain.");
    }

    private static boolean handsOut(Method method) {
        int modifiers = method.getModifiers();
        return Modifier.isPublic(modifiers) || Modifier.isProtected(modifiers)
            || Arrays.stream(method.getAnnotations()).anyMatch(a -> Arrays.stream(a.annotationType().getAnnotations())
                .anyMatch(meta -> meta.annotationType().getName().equals(HTTP_METHOD)));
    }

    private static boolean isMapOrListOfMaps(Type type) {
        Class<?> raw = rawOf(type);
        if (raw != null && Map.class.isAssignableFrom(raw)) {
            return true;
        }
        if (raw != null && List.class.isAssignableFrom(raw) && type instanceof ParameterizedType parameterized) {
            Class<?> element = rawOf(parameterized.getActualTypeArguments()[0]);
            return element != null && Map.class.isAssignableFrom(element);
        }
        return false;
    }

    private static Class<?> rawOf(Type type) {
        if (type instanceof Class<?> c) {
            return c;
        }
        if (type instanceof ParameterizedType p) {
            return (Class<?>) p.getRawType();
        }
        return null;
    }

    private static boolean isAccessor(Class<?> type, Method method) {
        return type.isRecord() && method.getParameterCount() == 0
            && Arrays.stream(type.getRecordComponents()).anyMatch(c -> c.getName().equals(method.getName()));
    }
}
