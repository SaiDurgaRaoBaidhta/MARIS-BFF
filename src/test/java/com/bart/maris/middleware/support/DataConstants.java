package com.bart.maris.middleware.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Checks a generated constant class (e.g. YardQueriesData) against the values read from the old screen bundle: the same
 * constants, each equal to the bundle's value and in the same order (maps and sets compared by their text too).
 */
public final class DataConstants {
    private DataConstants() {}

    public static void assertMatches(Class<?> data, Map<String, Object> bundleValues) throws IllegalAccessException {
        Map<String, Object> constants = new LinkedHashMap<>();
        for (Field f : data.getDeclaredFields()) {
            int m = f.getModifiers();
            if (Modifier.isPublic(m) && Modifier.isStatic(m) && Modifier.isFinal(m)) constants.put(f.getName(), f.get(null));
        }
        assertThat(constants.keySet()).as(data.getSimpleName() + " constants").containsExactlyElementsOf(bundleValues.keySet());
        bundleValues.forEach((name, value) -> {
            Object constant = constants.get(name);
            assertThat(constant).as(data.getSimpleName() + "." + name).isEqualTo(value);
            assertThat(String.valueOf(constant)).as(data.getSimpleName() + "." + name + " order").isEqualTo(String.valueOf(value));
        });
    }
}
