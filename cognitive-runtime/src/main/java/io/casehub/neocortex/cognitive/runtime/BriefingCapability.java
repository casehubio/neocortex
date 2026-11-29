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
package io.casehub.neocortex.cognitive.runtime;

import io.casehub.neocortex.cognitive.index.BriefingConfig;
import io.casehub.neocortex.cognition.prompt.CognitionPromptRenderer;

import java.util.List;

/**
 * The brief of a <b>briefed</b> character ({@link CognitiveAvatar}): author text that tells the
 * character who it is, rendered as written. This is the briefed stream's defining input and has no
 * counterpart in the emergent stream ({@code cognition}'s {@code CognitionCore}), which never renders a
 * briefing.
 */
public class BriefingCapability implements CognitiveCapability {

    private final BriefingConfig config;

    public BriefingCapability(BriefingConfig config) {
        this.config = config;
    }

    @Override
    public String name() { return "briefing"; }

    @Override
    public List<CognitionPromptRenderer> promptSections() {
        return List.of(new BriefingPromptSection(config));
    }
}
