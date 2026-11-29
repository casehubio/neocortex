/*
 * Copyright 2026-Present The Case Hub Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.casehub.neocortex.cognition.character;

import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * Reads the character source and lint policy a CDI host configured: MicroProfile Config when it is on
 * the class path ({@code application.properties}), then system properties.
 * {@code casehub.cognition.character-source=EMERGENT|BRIEFED} (default EMERGENT) and
 * {@code casehub.cognition.emergent-lint=OFF|WARN|FAIL} (default WARN).
 */
public final class CharacterConfig {

    private CharacterConfig() {}

    public static final String SOURCE_PROPERTY = "casehub.cognition.character-source";

    public static CharacterSource source() {
        String v = value(SOURCE_PROPERTY);
        if (v != null) {
            try {
                return CharacterSource.valueOf(v.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                System.getLogger(CharacterConfig.class.getName()).log(System.Logger.Level.WARNING,
                        "Unknown {0}={1}; using EMERGENT", SOURCE_PROPERTY, v);
            }
        }
        return CharacterSource.EMERGENT;
    }

    public static LintPolicy lintPolicy() {
        String v = value(LintPolicy.PROPERTY);
        if (v != null) {
            try {
                return LintPolicy.valueOf(v.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return LintPolicy.WARN;
            }
        }
        return LintPolicy.WARN;
    }

    private static @Nullable String value(String key) {
        try {
            var config = org.eclipse.microprofile.config.ConfigProvider.getConfig();
            var v = config.getOptionalValue(key, String.class);
            if (v.isPresent() && !v.get().isBlank()) {return v.get();}
        } catch (Throwable ignored) {
            // no MicroProfile Config implementation: fall through to system properties
        }
        String p = System.getProperty(key);
        return p != null && !p.isBlank() ? p : null;
    }
}
