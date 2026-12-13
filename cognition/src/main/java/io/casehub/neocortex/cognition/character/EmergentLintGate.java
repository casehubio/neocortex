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

import io.casehub.eidos.api.AgentDescriptor;
import io.casehub.neocortex.cognition.character.LintFinding.Effect;
import io.casehub.neocortex.cognition.prompt.CognitionPromptRenderer;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * The run-time side of {@link EmergentLint}: one per pipeline, holding its {@link CharacterSource}
 * and {@link LintPolicy}. In {@link CharacterSource#BRIEFED} mode nothing is checked.
 *
 * <p>What it checks, in {@link CharacterSource#EMERGENT} mode, is the text that can reach a prompt from
 * outside the module: sections a host adds through a section customizer (wrapped by
 * {@link #lintHostSection}), standing-context sources given to the appraisal, and the inner-life
 * prompt with its channel context and extra sections. The module's own sections are fixed wording over
 * the character's state and are linted by the module's test suite instead; linting them at run time
 * would also lint the agent's own memories (legitimate input) as if they were author text.
 *
 * <p>Under {@link LintPolicy#WARN} each distinct finding is logged once at WARNING; under
 * {@link LintPolicy#FAIL} the check throws {@link EmergentLintException}. Input findings (a briefing on
 * a descriptor in EMERGENT mode) never fail: hosts share descriptors with other systems, so the
 * briefing is left out and logged once per agent at INFO.
 */
public final class EmergentLintGate {

    private static final System.Logger LOG = System.getLogger(EmergentLintGate.class.getName());

    private volatile CharacterSource source;
    private volatile LintPolicy policy;
    private final Set<String> reported = ConcurrentHashMap.newKeySet();
    private final Set<String> noticedInputs = ConcurrentHashMap.newKeySet();

    public EmergentLintGate(CharacterSource source, LintPolicy policy) {
        this.source = Objects.requireNonNull(source, "source");
        this.policy = Objects.requireNonNull(policy, "policy");
    }

    /** EMERGENT, with the configured policy ({@link CharacterConfig#lintPolicy()}: WARN when unset). */
    public static EmergentLintGate defaults() {
        return new EmergentLintGate(CharacterSource.EMERGENT, CharacterConfig.lintPolicy());
    }

    public CharacterSource source() {return source;}

    public LintPolicy policy() {return policy;}

    public void setSource(CharacterSource source) {this.source = Objects.requireNonNull(source, "source");}

    public void setPolicy(LintPolicy policy) {this.policy = Objects.requireNonNull(policy, "policy");}

    public boolean emergent() {return source == CharacterSource.EMERGENT;}

    /** True when output text is being checked: EMERGENT mode and a policy other than OFF. */
    public boolean active() {return source == CharacterSource.EMERGENT && policy != LintPolicy.OFF;}

    /** Checks text that reaches the character's prompt. Returns it unchanged unless FAIL throws. */
    public @Nullable String checkCharacterText(String origin, @Nullable String text, @Nullable AgentDescriptor descriptor) {
        if (!active() || text == null || text.isBlank()) {return text;}
        handle(EmergentLint.outputFindings(origin, text, descriptor, EmergentLint.Mode.CHARACTER, Effect.REACHES_PROMPT));
        return text;
    }

    /** Checks text that reaches a sub-model prompt: briefing and scripting only. */
    public @Nullable String checkSubModelText(String origin, @Nullable String text, @Nullable AgentDescriptor descriptor) {
        if (!active() || text == null || text.isBlank()) {return text;}
        handle(EmergentLint.outputFindings(origin, text, descriptor, EmergentLint.Mode.SUB_MODEL, Effect.REACHES_SUB_MODEL));
        return text;
    }

    /**
     * Checks an emergent agent's character nodes for authored prose ({@link EmergentLint#checkCharacterNodes}):
     * WARN logs each finding once, FAIL throws. Nothing is checked in BRIEFED mode or with the policy OFF.
     */
    public void checkCharacterNodes(java.util.Collection<io.casehub.neocortex.mindmap.MindMapNode> nodes) {
        if (!active() || nodes.isEmpty()) {return;}
        handle(EmergentLint.checkCharacterNodes(nodes).findings());
    }

    private void handle(List<LintFinding> findings) {
        if (findings.isEmpty()) {return;}
        if (policy == LintPolicy.FAIL) {throw new EmergentLintException(LintReport.of(findings));}
        for (var f : findings) {
            if (reported.add(f.toString())) {
                LOG.log(System.Logger.Level.WARNING, "Emergent character lint ({0}): {1}", source, f);
            }
        }
    }

    /**
     * Logs once per agent, at INFO, the author text on a descriptor that the EMERGENT pipeline leaves
     * out. Never throws.
     */
    public void noticeInputs(@Nullable AgentDescriptor descriptor) {
        if (descriptor == null || !emergent()) {return;}
        String key = descriptor.agentId() + "\u0000" + descriptor.tenancyId() + "\u0000"
                     + Objects.hash(descriptor.briefing(), descriptor.voice(), descriptor.archetype(), descriptor.constraints());
        if (!noticedInputs.add(key)) {return;}
        var ignored = EmergentLint.check(descriptor).findings().stream()
                                  .filter(f -> f.effect() == Effect.IGNORED)
                                  .toList();
        if (ignored.isEmpty()) {return;}
        boolean briefing = ignored.stream().anyMatch(f -> f.rule() == LintFinding.Rule.BRIEFING_FIELD);
        LOG.log(System.Logger.Level.INFO,
                "Character source EMERGENT: agent {0} has {1}; left out of every prompt (fields: {2}). "
                + "Set the pipeline to BRIEFED to use them.",
                descriptor.agentId(), briefing ? "a briefing" : "author character text",
                ignored.stream().map(LintFinding::where).collect(Collectors.joining(", ")));
    }

    /**
     * Wraps a section a host contributed so its rendered text is checked. Returns {@code section}
     * itself when nothing is checked.
     */
    public CognitionPromptRenderer lintHostSection(CognitionPromptRenderer section,
                                                   Supplier<@Nullable AgentDescriptor> descriptor) {
        if (!active() || section instanceof LintedSection) {return section;}
        return new LintedSection(section, this, descriptor);
    }

    /** A host section whose rendered text this gate checks. */
    public static final class LintedSection implements CognitionPromptRenderer {
        private final CognitionPromptRenderer delegate;
        private final EmergentLintGate gate;
        private final Supplier<@Nullable AgentDescriptor> descriptor;

        LintedSection(CognitionPromptRenderer delegate, EmergentLintGate gate,
                      Supplier<@Nullable AgentDescriptor> descriptor) {
            this.delegate = delegate;
            this.gate = gate;
            this.descriptor = descriptor;
        }

        @Override
        public @Nullable String render(io.casehub.neocortex.cognition.prompt.CognitionRenderContext context) {
            return gate.checkCharacterText("host section " + delegate.getClass().getName(),
                                           delegate.render(context), descriptor.get());
        }

        @Override
        public io.casehub.neocortex.cognition.prompt.BlockTag blockTag() {return delegate.blockTag();}

        @Override
        public io.casehub.neocortex.cognition.prompt.@Nullable SectionTier sectionTier() {return delegate.sectionTier();}

        public CognitionPromptRenderer delegate() {return delegate;}
    }
}
