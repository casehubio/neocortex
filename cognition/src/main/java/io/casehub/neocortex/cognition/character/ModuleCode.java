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

import java.security.CodeSource;
import java.util.Objects;

/**
 * Tells this module's own code from a host's: a class is the module's when it was loaded from the same
 * code source (jar or classes directory) as this class. Host classes, including host lambdas and host
 * test classes, are not.
 */
public final class ModuleCode {

    private ModuleCode() {}

    private static final CodeSource OWN = codeSource(ModuleCode.class);

    public static boolean isOwn(Class<?> type) {
        CodeSource cs = codeSource(type);
        return OWN != null && cs != null && Objects.equals(OWN.getLocation(), cs.getLocation());
    }

    private static CodeSource codeSource(Class<?> type) {
        try {
            var domain = type.getProtectionDomain();
            return domain != null ? domain.getCodeSource() : null;
        } catch (SecurityException e) {
            return null;
        }
    }
}
