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

import java.util.Locale;

/**
 * What the emergent pipeline does when its run-time lint ({@link EmergentLintGate}) finds briefing or
 * scripting in a prompt it assembles. Applies in {@link CharacterSource#EMERGENT} mode only.
 */
public enum LintPolicy {
    /** Not checked. */
    OFF,
    /** Each distinct finding is logged once at WARNING; the prompt is used as it is. The production default. */
    WARN,
    /** The prompt is refused: rendering it throws {@link EmergentLintException} with the findings. */
    FAIL;

    /** System property read when the pipeline is not given a policy. */
    public static final String PROPERTY = "casehub.cognition.emergent-lint";

    /** The policy named by {@link #PROPERTY}, {@link #WARN} when it is absent or not a policy name. */
    public static LintPolicy fromSystemProperty() {
        String value = System.getProperty(PROPERTY);
        if (value == null || value.isBlank()) {return WARN;}
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return WARN;
        }
    }
}
