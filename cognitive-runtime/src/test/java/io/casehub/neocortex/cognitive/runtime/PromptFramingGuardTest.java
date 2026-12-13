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

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import io.casehub.neocortex.cognition.prompt.CognitionRenderContext;
import io.casehub.neocortex.cognitive.index.BriefingConfig;
import io.casehub.neocortex.cognitive.index.CognitiveDefaults;
import io.casehub.neocortex.cognitive.index.CognitiveProfile;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.neocortex.mindmap.ConsolidationTraits;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * cognitive-runtime's prompt sections describe the character's state; they do not instruct the actor
 * or the model (the same standard as the cognition module, rationale §1.1). Every capability is rendered
 * with state that makes its section appear, and every string literal in the module's main sources is
 * scanned.
 */
class PromptFramingGuardTest {

    private static final String TENANT = "t1";
    private static final String AGENT = "stoic-mentor";

    private static final CurrentPrincipal PRINCIPAL = new CurrentPrincipal() {
        @Override public String actorId() { return "test"; }
        @Override public Set<String> groups() { return Set.of(); }
        @Override public String tenancyId() { return TENANT; }
        @Override public boolean isCrossTenantAdmin() { return false; }
    };

    @Test
    void theCheckerCatchesInstructionsAndLeavesDescriptionAlone() {
        for (var instruction : List.of(
                "Consider this context in your response:",
                "Draw on your accumulated knowledge and memories.",
                "Reference what you know about the landscape.",
                "Let these feelings color your response naturally:",
                "You should keep it short.",
                "Make sure to answer.",
                "- Focus on the next concrete step.",
                "Think stoically — keep it brief.",
                "Do not comment on it.")) {
            assertFalse(PromptFramingChecker.instructionsIn(instruction).isEmpty(), instruction);
        }
        for (var description : List.of(
                "You are a stoic mentor. You value patience.",
                "Active goals:\n- Master Bayesian inference (priority: 0.9)",
                "Disposition:\n- Rule following: strict",
                "Recent reflections:\n- I keep returning to the same question.",
                "Temporal awareness:\n- Weekly review was 1 hour ago",
                "You know Alice well.")) {
            assertEquals(List.of(), PromptFramingChecker.instructionsIn(description), description);
        }
    }

    @Test
    void everyCapabilitySectionRendersAsDescription() throws IOException {
        var mindMap = new InMemoryMindMapStore();
        var memory = new InMemoryMemoryStore(PRINCIPAL);
        seed(mindMap, memory);

        var profile = loadProfile(AGENT);
        var briefing = new BriefingConfig(
            "You are a stoic mentor. You value discipline and patience.",
            "You know the person you are helping: their goals, their history, their patterns.",
            "Duty and the long view are how you see things.");
        var avatar = new CognitiveAvatar(profile, List.of(
            new BriefingCapability(briefing),
            new GoalCapability(mindMap),
            new TemporalCapability(mindMap),
            new MemoryCapability(memory),
            new EntityKnowledgeCapability(new CognitiveProfile(mindMap, memory)),
            new DispositionCapability(profile),
            new NeedsCapability(mindMap, false),
            new ConsolidationCapability(mindMap, false),
            new AppraisalCapability(memory, false),
            new InnerThoughtsCapability(memory, false)));
        avatar.initialize(AGENT, TENANT);

        var ctx = new CognitionRenderContext(AGENT, TENANT, "Alice");
        var sections = avatar.promptSections();
        assertEquals(10, sections.size());
        var found = new ArrayList<String>();
        int rendered = 0;
        for (var section : sections) {
            var text = section.render(ctx);
            if (text == null) continue;
            rendered++;
            for (var hit : PromptFramingChecker.instructionsIn(text)) {
                found.add(section.blockTag() + ": \"" + text + "\" (" + hit + ")");
            }
        }
        assertEquals(10, rendered, "every capability renders with the seeded state");
        assertEquals(List.of(), found);
    }

    @Test
    void noStringLiteralInTheMainSourcesInstructs() throws IOException {
        var root = Path.of("src/main/java/io/casehub/neocortex/cognitive/runtime");
        assertTrue(Files.isDirectory(root));
        List<Path> sources;
        try (Stream<Path> s = Files.walk(root)) {
            sources = s.filter(p -> p.toString().endsWith(".java")).sorted().toList();
        }
        assertFalse(sources.isEmpty());
        var found = new ArrayList<String>();
        for (var file : sources) {
            Matcher m = LITERAL.matcher(stripComments(Files.readString(file)));
            while (m.find()) {
                String lit = m.group(1).replace("\\n", "\n");
                for (var hit : PromptFramingChecker.instructionsIn(lit)) {
                    found.add(file.getFileName() + ": \"" + lit.strip() + "\" (" + hit + ")");
                }
            }
        }
        assertEquals(List.of(), found);
    }

    /**
     * cognitive-runtime is the briefed stream: a briefed character is told who it is. Its briefing
     * section is the one place in this module where instruction is allowed (the persona profiles'
     * grounding and echo layers say "Draw on…", "Think and respond as…", "Be direct."); every other
     * capability's section is description only ({@link #everyCapabilitySectionRendersAsDescription}).
     * The emergent stream (cognition's CognitionCore) has no briefing at all.
     */
    @Test
    void briefingSectionsAreTheOnePlaceInstructionIsAllowed() throws IOException {
        var mindMap = new InMemoryMindMapStore();
        var memory = new InMemoryMemoryStore(PRINCIPAL);
        seed(mindMap, memory);
        var ctx = new CognitionRenderContext(AGENT, TENANT, "Alice");

        int instructingPersonas = 0;
        for (var name : List.of("stoic-mentor", "bold-strategist", "thorough-planner", "pragmatic-assistant")) {
            var profile = loadProfile(name);
            var b = profile.briefing();
            assertNotNull(b, name);
            var avatar = new CognitiveAvatar(profile, List.of(
                new BriefingCapability(b),
                new GoalCapability(mindMap),
                new TemporalCapability(mindMap),
                new MemoryCapability(memory),
                new EntityKnowledgeCapability(new CognitiveProfile(mindMap, memory)),
                new DispositionCapability(profile),
                new NeedsCapability(mindMap, false),
                new ConsolidationCapability(mindMap, false),
                new AppraisalCapability(memory, false),
                new InnerThoughtsCapability(memory, false)));
            avatar.initialize(AGENT, TENANT);

            var outsideBriefing = new ArrayList<String>();
            boolean briefingInstructs = false;
            for (var section : avatar.promptSections()) {
                var text = section.render(ctx);
                if (text == null) continue;
                var hits = PromptFramingChecker.instructionsIn(text);
                if (section instanceof BriefingPromptSection) {
                    briefingInstructs |= !hits.isEmpty();
                } else {
                    hits.forEach(h -> outsideBriefing.add(name + " " + section.blockTag() + " (" + h + ")"));
                }
            }
            assertEquals(List.of(), outsideBriefing, name);
            if (briefingInstructs) instructingPersonas++;
        }
        // The rule is not vacuous: the shipped persona briefings do instruct, and are allowed to.
        assertTrue(instructingPersonas > 0);
    }

    private static final Pattern LITERAL = Pattern.compile("\"((?:[^\"\\\\\\n]|\\\\.)*)\"");

    private static String stripComments(String src) {
        return src.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("(?m)^\\s*//.*$", "");
    }

    private static void seed(InMemoryMindMapStore mindMap, InMemoryMemoryStore memory) {
        var goals = mindMap.createSubgraph(new SubgraphInput("goals", SubgraphTypes.GOAL, null), TENANT);
        var activities = mindMap.createSubgraph(new SubgraphInput("acts", SubgraphTypes.ACTIVITY, null), TENANT);
        var people = mindMap.createSubgraph(new SubgraphInput("people", SubgraphTypes.PERSON, null), TENANT);
        var cognitive = mindMap.createSubgraph(new SubgraphInput("cog", SubgraphTypes.COGNITIVE, null), TENANT);

        mindMap.addNode(NodeInput.of("Master Bayesian inference", goals).withProperties(Map.of("visibility", "public", 
            "priority", "0.9", "horizon", "medium", "description", "Understand junction trees")), TENANT);
        mindMap.addNode(NodeInput.of("Publish research paper", goals)
            .withValidFrom(Instant.now().plus(3, ChronoUnit.DAYS))
            .withProperties(Map.of("visibility", "public", "priority", "0.6")), TENANT);
        mindMap.addNode(NodeInput.of("Weekly review", activities).withProperties(Map.of("visibility", "public"))
            .withValidFrom(Instant.now().minus(1, ChronoUnit.HOURS)), TENANT);
        mindMap.addNode(NodeInput.of("Conference talk", activities).withProperties(Map.of("visibility", "public"))
            .withValidFrom(Instant.now().minus(2, ChronoUnit.DAYS)), TENANT);
        mindMap.addNode(NodeInput.of("Alice", people)
            .withProperties(Map.of("visibility", "public", "description", "Research collaborator")), TENANT);

        mindMap.addNode(NodeInput.of("safety-need", cognitive).withProperties(Map.of("visibility", "public", 
            "cognitiveKind", "need-satisfaction", "tier", "SAFETY", "satisfaction", "0.8")), TENANT);
        mindMap.addNode(NodeInput.of("social-need", cognitive).withProperties(Map.of("visibility", "public", 
            "cognitiveKind", "need-satisfaction", "tier", "SOCIAL", "satisfaction", "0.2")), TENANT);
        mindMap.addNode(NodeInput.of("Patterns repeat across projects", cognitive).withProperties(Map.of("visibility", "public"))
            .withTraits(Set.of(ConsolidationTraits.GRADUATED_SUB_THOUGHT)), TENANT);
        mindMap.addNode(NodeInput.of("The research group works closely", cognitive).withProperties(Map.of("visibility", "public"))
            .withTraits(Set.of(ConsolidationTraits.SUMMARY)), TENANT);
        mindMap.addNode(NodeInput.of("How the topology fits together is unclear", cognitive).withProperties(Map.of("visibility", "public"))
            .withTraits(Set.of(ConsolidationTraits.CURIOSITY_DESCRIPTION_GENERATED)), TENANT);

        var me = Subject.of("agent", AGENT);
        memory.store(MemoryInput.of(me, new MemoryDomain("experience"), TENANT,
            "Discussed Bayesian networks with Alice"));
        memory.store(MemoryInput.of(me, new MemoryDomain("mood"), TENANT, "mood").withPad(0.6, 0.4, -0.5));
        memory.store(MemoryInput.of(me, new MemoryDomain("reflection"), TENANT,
            "Alice's questions are sharper than they were"));
        memory.store(MemoryInput.of(Subject.of("person", "Alice"), new MemoryDomain("experience"), TENANT,
            "Alice suggested using junction trees for inference"));
    }

    private static CognitiveDefaults loadProfile(String name) throws IOException {
        var mapper = new ObjectMapper(new YAMLFactory())
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        try (InputStream is = PromptFramingGuardTest.class.getClassLoader()
                .getResourceAsStream("cognitive-profiles/" + name + ".yaml")) {
            assertNotNull(is, name);
            return mapper.readValue(is, CognitiveDefaults.class);
        }
    }
}
