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

/**
 * Where a character comes from. There are two kinds of character and the two are not mixed.
 *
 * <ul>
 *   <li>{@link #EMERGENT} (the default of this module's pipeline, {@code CognitionCore} /
 *       {@code CognitivePipelineBuilder}): no briefing. The character comes from its memories, its
 *       emotions and its personality facets. No author text that tells the character who it is or how
 *       to behave reaches any prompt or sub-model prompt this module builds: the descriptor's
 *       briefing, voice fields, archetype and soft constraints are left out (and logged once per agent
 *       at INFO when present). The character's name and hard constraints (operational guardrails on
 *       the agent as software, not character) are kept.</li>
 *   <li>{@link #BRIEFED}: the descriptor's briefing, voice and soft constraints reach the prompts as
 *       they did before this switch existed. This is the opt-in for hosts that want it; the module
 *       built for briefed characters is {@code cognitive-runtime} ({@code CognitiveAvatar}), which
 *       uses the cognitive models for goals, motivation and learning and leaves out emergent emotion
 *       for its cost.</li>
 * </ul>
 */
public enum CharacterSource {
    /** No briefing: character from memories, emotions and personality facets. */
    EMERGENT,
    /** Told who it is: the author's briefing and voice reach the prompts. */
    BRIEFED
}
