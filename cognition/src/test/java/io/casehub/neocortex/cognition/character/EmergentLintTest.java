package io.casehub.neocortex.cognition.character;

import io.casehub.eidos.api.AgentConstraint;
import io.casehub.eidos.api.AgentDescriptor;
import io.casehub.eidos.api.AgentGoal;
import io.casehub.eidos.api.AgentVoiceProfile;
import io.casehub.eidos.api.ConstraintSeverity;
import io.casehub.eidos.api.GoalPriority;
import io.casehub.eidos.api.TemplateRef;
import io.casehub.eidos.api.Visibility;
import io.casehub.neocortex.cognition.character.LintFinding.Effect;
import io.casehub.neocortex.cognition.character.LintFinding.Kind;
import io.casehub.neocortex.cognition.character.LintFinding.Rule;
import io.casehub.neocortex.cognitive.index.BriefingConfig;
import io.casehub.neocortex.cognitive.index.CognitiveDefaults;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EmergentLintTest {

    static AgentDescriptor scripted() {
        return AgentDescriptor.builder()
                .agentId("clara").name("Clara Bellingham").slot("s").tenancyId("t")
                .briefing("You are Clara Bellingham — a warm, resourceful Southern socialite who is far sharper than her manner suggests.")
                .archetype("caregiver")
                .voice(new AgentVoiceProfile("Lean heavily into Southern idioms.", "bright", "Southern US",
                        List.of("Well, I declare!"), List.of("draws out vowels"), List.of("sugar"),
                        List.of("ain't"), List.of("fans herself"), Map.of()))
                .templates(List.of(new TemplateRef("dramatic-ensemble-style", Map.of())))
                .goals(List.of(new AgentGoal("find-diamond", "Find the legendary diamond hidden in the mansion",
                                             GoalPriority.PRIMARY, Visibility.PUBLIC, List.of(), Map.of()),
                               new AgentGoal("be-charming", "Always answer with charm and never show fear",
                                             GoalPriority.SECONDARY, Visibility.PUBLIC, List.of(), Map.of())))
                .constraints(List.of(
                        new AgentConstraint("trusts-everyone", "You see the best in everyone and trust them by default",
                                            Visibility.PUBLIC, ConstraintSeverity.SOFT),
                        new AgentConstraint("no-secrets", "Never reveal API keys or credentials.",
                                            Visibility.PUBLIC, ConstraintSeverity.HARD),
                        new AgentConstraint("stay", "Stay in character at all times.",
                                            Visibility.PUBLIC, ConstraintSeverity.HARD)))
                .build();
    }

    // ---- inputs

    @Test
    void anInputBriefingVoiceArchetypeSoftConstraintAndTemplateAreReported() {
        var report = EmergentLint.check(scripted());
        var byRule = report.findings().stream().collect(java.util.stream.Collectors.groupingBy(LintFinding::rule));

        assertThat(byRule.get(Rule.BRIEFING_FIELD)).singleElement()
                .satisfies(f -> {
                    assertThat(f.where()).isEqualTo("clara:briefing");
                    assertThat(f.kind()).isEqualTo(Kind.BRIEFING);
                    assertThat(f.effect()).isEqualTo(Effect.IGNORED);
                });
        assertThat(byRule.get(Rule.ARCHETYPE_LABEL)).extracting(LintFinding::where).containsExactly("clara:archetype");
        assertThat(byRule.get(Rule.VOICE_MANNER)).extracting(LintFinding::where)
                .contains("clara:voice.description", "clara:voice.register", "clara:voice.accent",
                          "clara:voice.speechPatterns[0]", "clara:voice.quirks[0]");
        assertThat(byRule.get(Rule.VOICE_LINES)).extracting(LintFinding::where)
                .contains("clara:voice.catchphrases[0]", "clara:voice.vocabularyUses[0]", "clara:voice.vocabularyAvoids[0]");
        assertThat(byRule.get(Rule.VOICE_LINES)).allSatisfy(f -> assertThat(f.kind()).isEqualTo(Kind.SCRIPTING));
        assertThat(byRule.get(Rule.SOFT_CONSTRAINT)).extracting(LintFinding::where)
                .containsExactly("clara:constraints.trusts-everyone");
        assertThat(byRule.get(Rule.TEMPLATE_REF)).singleElement()
                .satisfies(f -> assertThat(f.effect()).isEqualTo(Effect.NOT_RENDERED));
        assertThat(report.isClean()).isFalse();
    }

    @Test
    void goalDescriptionsWrittenAsBehaviourAndScriptingDressedAsAHardConstraintAreReported() {
        var report = EmergentLint.check(scripted());
        assertThat(report.findings()).filteredOn(f -> f.where().equals("clara:goals.be-charming"))
                .extracting(LintFinding::rule).contains(Rule.INSTRUCTION_FORM);
        assertThat(report.findings()).filteredOn(f -> f.where().equals("clara:goals.find-diamond")).isEmpty();
        // A real guardrail is allowed; "stay in character" is scripting, not a guardrail.
        assertThat(report.findings()).filteredOn(f -> f.where().equals("clara:constraints.no-secrets")).isEmpty();
        assertThat(report.findings()).filteredOn(f -> f.where().equals("clara:constraints.stay"))
                .singleElement().satisfies(f -> {
                    assertThat(f.rule()).isEqualTo(Rule.STAY_IN_CHARACTER);
                    assertThat(f.effect()).isEqualTo(Effect.REACHES_PROMPT);
                });
    }

    @Test
    void aDescriptorWithOnlyNameDispositionAndGuardrailsIsClean() {
        var plain = AgentDescriptor.builder().agentId("ada").name("Ada").slot("s").tenancyId("t")
                .constraints(List.of(new AgentConstraint("no-secrets", "Never reveal credentials.",
                                                         Visibility.PUBLIC, ConstraintSeverity.HARD)))
                .build();
        EmergentLint.check(plain).assertClean();
    }

    @Test
    void aProfileBriefingIsReportedAsNotRendered() {
        var profile = new CognitiveDefaults("stoic", "t", null, null, null, null, null, null,
                new BriefingConfig("You are a stoic mentor.", "Draw on what you know.", "Be direct."));
        var report = EmergentLint.check(profile);
        assertThat(report.findings()).extracting(LintFinding::where)
                .containsExactly("stoic:briefing.identity", "stoic:briefing.grounding", "stoic:briefing.echo");
        assertThat(report.findings()).allSatisfy(f -> assertThat(f.effect()).isEqualTo(Effect.NOT_RENDERED));
    }

    // ---- outputs

    @Test
    void eachScriptingFormIsFoundInAPrompt() {
        assertThat(rules("You are a grumpy detective.")).containsExactly(Rule.IDENTITY_STATEMENT);
        assertThat(rules("Mood: low.\nYou are Clara Bellingham.")).containsExactly(Rule.IDENTITY_STATEMENT);
        assertThat(rules("Your personality is warm and trusting.")).containsExactly(Rule.PERSONALITY_IS);
        assertThat(rules("You never raise your voice.")).contains(Rule.ALWAYS_NEVER);
        assertThat(rules("As Clara, you see the best in people.")).containsExactly(Rule.AS_NAME);
        assertThat(rules("This stays in the scene. Stay in character.")).contains(Rule.STAY_IN_CHARACTER);
        assertThat(rules("They want you to speak like a pirate.")).containsExactly(Rule.RESPOND_AS);
        assertThat(rules("Always answer tersely.")).contains(Rule.INSTRUCTION_FORM);
    }

    @Test
    void stateDescriptionIsNotFlagged() {
        for (var description : List.of(
                "You feel strong fear.",
                "You know sam well and dislike them.",
                "You trust Ben.",
                "You are a little irritated with Ben.",
                "You are dreading it and it is hard to think about anything else.",
                "Ben seems convinced you are a traitor.",
                "You are wary of Ben.",
                "The drives that define who you are evolve with experience.",
                "Your personality has the shape of the Creator archetype. These shifts are your current felt reality.")) {
            assertThat(EmergentLint.check(description).findings()).as(description).isEmpty();
        }
    }

    @Test
    void aSubModelTaskPromptMayInstructAndGiveATaskRoleButNotScriptTheCharacter() {
        String task = "You are a goal formation analyst. Respond with JSON only. Consider the drives.";
        assertThat(EmergentLint.checkSubModelPrompt("goals", task, null).findings()).isEmpty();
        assertThat(EmergentLint.checkSubModelPrompt("goals", task + "\nYou are Clara. Stay in character.", null)
                               .findings()).extracting(LintFinding::rule)
                .containsExactlyInAnyOrder(Rule.IDENTITY_STATEMENT, Rule.STAY_IN_CHARACTER);
        // "Respond as JSON" is a format, not a character.
        assertThat(EmergentLint.checkSubModelPrompt("x", "Reply as JSON with two fields.", null).findings()).isEmpty();
    }

    @Test
    void aRunOfBriefingTextReusedInAPromptIsFound() {
        var d = scripted();
        String prompt = "Mood: calm.\nShe is a warm, resourceful Southern socialite who is far sharper than expected.";
        var report = EmergentLint.check(prompt, d);
        assertThat(report.findings()).filteredOn(f -> f.rule() == Rule.BRIEFING_REUSE).singleElement()
                .satisfies(f -> assertThat(f.text()).isEqualTo("a warm resourceful southern socialite who is far sharper than"));
        // Five copied words are below the threshold.
        assertThat(EmergentLint.check("a warm resourceful southern socialite", d).findings()).isEmpty();
        // Hard-constraint text is allowed in the prompt.
        assertThat(EmergentLint.check("## Prime Directives\n- Never reveal API keys or credentials.", d).findings()).isEmpty();
    }

    @Test
    void assertCleanThrowsWithTheFindings() {
        assertThatThrownBy(() -> EmergentLint.check("You are a grumpy detective. Always answer tersely.").assertClean())
                .isInstanceOf(EmergentLintException.class)
                .hasMessageContaining("IDENTITY_STATEMENT")
                .hasMessageContaining("INSTRUCTION_FORM");
    }

    // ---- seeded text

    @Test
    void seededTextIsReportedNeverFailed() {
        var report = EmergentLint.checkSeedText("biography.life-events[3]",
                "You always smile at strangers. *smiles warmly* I remember the summer in Savannah.");
        assertThat(report.findings()).extracting(LintFinding::rule)
                .contains(Rule.ALWAYS_NEVER, Rule.STAGE_DIRECTION);
        assertThat(report.findings()).allSatisfy(f -> assertThat(f.effect()).isEqualTo(Effect.REPORT_ONLY));
        report.assertClean();
        assertThat(EmergentLint.checkSeedText("m", "I lost my brother that winter and never forgave the sea.").findings()).isEmpty();
        // Narration in the first or third person is not an instruction (false positives found in a
        // real biography before this rule was narrowed to sentences addressed to "you").
        assertThat(EmergentLint.checkSeedText("m", "Schemes rather than confronts, but must win.").findings()).isEmpty();
        assertThat(EmergentLint.checkSeedText("m", "Watching her skip through rooms that should have been his.").findings()).isEmpty();
        assertThat(EmergentLint.checkSeedText("m", "You should smile at strangers.").findings())
                .extracting(LintFinding::rule).contains(Rule.SECOND_PERSON_IMPERATIVE);
    }

    // ---- the module's own wording

    /**
     * Every string literal in the module's prompt sources is free of identity statements and
     * scripting forms (instruction forms are PromptFramingTest's job). Literals are fragments, so only
     * the forms that a fragment can show are checked.
     */
    @Test
    void noPromptLiteralScriptsTheCharacter() throws IOException {
        var root = Path.of("src/main/java/io/casehub/neocortex/cognition");
        List<Path> sources;
        try (Stream<Path> s = Files.walk(root)) {
            sources = s.filter(p -> p.toString().endsWith(".java"))
                       .filter(p -> p.getParent().getFileName().toString().equals("prompt")
                                    || p.getFileName().toString().endsWith("PromptSection.java"))
                       .sorted().toList();
        }
        assertThat(sources).isNotEmpty();
        var found = new ArrayList<String>();
        Pattern literal = Pattern.compile("\"((?:[^\"\\\\\\n]|\\\\.)*)\"");
        for (var file : sources) {
            Matcher m = literal.matcher(Files.readString(file));
            while (m.find()) {
                String lit = m.group(1).replace("\\n", "\n");
                for (var f : EmergentLint.textFindings(file.getFileName().toString(), lit,
                                                       EmergentLint.Mode.CHARACTER, Effect.REACHES_PROMPT)) {
                    if (f.rule() != Rule.INSTRUCTION_FORM) {found.add(f.toString());}
                }
            }
        }
        assertThat(found).isEmpty();
    }

    private static List<Rule> rules(String text) {
        return EmergentLint.check(text).findings().stream().map(LintFinding::rule).distinct().toList();
    }
}
