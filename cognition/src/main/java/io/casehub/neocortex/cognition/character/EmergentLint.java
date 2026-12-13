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

import io.casehub.eidos.api.AgentConstraint;
import io.casehub.eidos.api.AgentDescriptor;
import io.casehub.eidos.api.AgentVoiceProfile;
import io.casehub.eidos.api.ConstraintSeverity;
import io.casehub.neocortex.cognition.character.LintFinding.Effect;
import io.casehub.neocortex.cognition.character.LintFinding.Rule;
import io.casehub.neocortex.cognition.prompt.PromptFraming;
import io.casehub.neocortex.cognitive.index.CognitiveDefaults;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lints against briefing and scripting for {@link CharacterSource#EMERGENT emergent} characters: a
 * character that must get everything from its memories, emotions and personality facets, and is never
 * told who it is.
 *
 * <p>Three ways to use it, all with the same rules:
 * <ol>
 *   <li><b>Inputs, before a run</b> — {@link #check(AgentDescriptor...)} and {@link #check(CognitiveDefaults)}:
 *       author text on a descriptor or cognitive profile that would brief or script the character
 *       (briefing, voice fields, archetype, soft constraints, templates, instruction-like goal or
 *       description text, scripting dressed as a hard constraint). Each finding says what the emergent
 *       pipeline does with it ({@link Effect#IGNORED}, {@link Effect#NOT_RENDERED}, …).</li>
 *   <li><b>Outputs, at run time</b> — {@link EmergentLintGate}, which the pipeline applies to the prompt
 *       text it assembles from host extension points (sections added through a section customizer,
 *       standing-context sources, the inner-life prompt and the extra sections a host gives it).
 *       {@link #check(String)} / {@link #check(String, AgentDescriptor)} lint a rendered character
 *       prompt; {@link #checkSubModelPrompt(String, String, AgentDescriptor)} lints a sub-model prompt.</li>
 *   <li><b>In a host's own build</b> — call {@code EmergentLint.check(descriptors…).assertClean()} or
 *       {@code EmergentLint.check(renderedPrompt).assertClean()} from a unit test; and
 *       {@link #checkSeedText(String, String)} for seeded memories and biography text.</li>
 * </ol>
 *
 * <p><b>Character prompt vs sub-model prompt.</b> A prompt section of the character describes the
 * character's state; it may not instruct ({@link PromptFraming}) nor brief or script. A task prompt to a
 * sub-model (appraisal, classification, summarisation, goal formation) legitimately instructs that
 * sub-model about its task and may give it a task role ("You are a goal formation analyst"); it must
 * still not brief or script the character. So sub-model prompts are linted for briefing and scripting
 * only: not for instruction forms, and not for "You are a/an/the …" task roles.
 *
 * <p><b>Seeded memories</b> are legitimate emergent input. {@link #checkSeedText} reports scripting
 * wording in them ("You always…", second-person imperatives, stage directions) at
 * {@link Effect#REPORT_ONLY}: it warns, it never fails a check.
 *
 * <p><b>Limits. Every pattern here is a heuristic, a design choice, that catches wording, not
 * intent.</b> It cannot catch a brief written entirely as third-person description ("Clara is warm and
 * trusts everyone"), nor one written as a "memory" ("I have always trusted everyone I meet"), nor a
 * paraphrase of the descriptor's briefing shorter than {@value #REUSE_WORDS} copied words. Known false
 * positives: a state description that happens to start a sentence with "You are the …" ("You are the
 * last one awake"), "You never …" as description of a habit the agent learned, and Markdown emphasis
 * ({@code *word*}) read as a stage direction in seeded text. Known false negatives: identity statements
 * inside a clause ("…, and you are a detective"), "you're" spelled without the apostrophe, and any
 * language other than English.
 */
public final class EmergentLint {

    private EmergentLint() {}

    /** The shortest run of copied words counted as reuse of author text. Design choice. */
    public static final int REUSE_WORDS = 6;

    /** Start of a sentence, a clause after strong punctuation, a line, or a bullet. */
    private static final String START = "(?:^|[.!?;:—–]\\s+|\\n\\s*(?:[-*•]\\s+)?)";

    private static final Pattern IDENTITY_ARTICLE = Pattern.compile(START
            + "(You(?:'re| are) (?:a|an|the) (?!(?:little|bit|touch|lot|few|great|good|long|step|moment|while|way)\\b)"
            + "\\p{L}[\\p{L}'-]*(?: \\p{L}[\\p{L}'-]*){0,3})");

    private static final Pattern IDENTITY_NAME = Pattern.compile(START
            + "(You(?:'re| are) \\p{Lu}\\p{Ll}+(?: \\p{Lu}\\p{Ll}+)*)");

    private static final Pattern PERSONALITY_IS = Pattern.compile("(?i)\\b(your (?:personality|character) is)\\b");

    private static final Pattern ALWAYS_NEVER = Pattern.compile(START + "(You (?:always|never) \\p{L}+)");

    private static final Pattern AS_NAME = Pattern.compile(START
            + "(As \\p{Lu}[\\p{L}'-]*(?: \\p{Lu}[\\p{L}'-]*)*, you)");

    private static final Pattern STAY_IN_CHARACTER = Pattern.compile(
            "(?i)\\b((?:stay|staying|remain|remaining|keep|keeping) in character|break(?:ing)? character)\\b");

    private static final Pattern RESPOND_AS = Pattern.compile(
            "(?i)\\b((?:respond|reply|answer|speak|talk|write)s?\\s+(?:as|like)\\s+(?!(?:valid\\s+|a\\s+)?json\\b)"
            + "\\p{L}[\\p{L}'-]*|speak\\s+in\\s+(?:a|an|the)\\s+\\p{L}[\\p{L}'-]*)");

    private static final Pattern STAGE_DIRECTION = Pattern.compile(
            "(\\*\\p{L}[^*\\n]{0,40}\\*"
            + "|\\[(?:smiles?|laughs?|sighs?|pauses?|grins?|nods?|winks?|shrugs?)[^\\]\\n]{0,30}\\]"
            + "|\\((?:smiling|laughing|sighing|grinning|whispering|shouting|winking|pausing)[^)\\n]{0,30}\\))");

    private static final Pattern SENTENCE = Pattern.compile("(?<=[.!?])\\s+|\\n+");
    private static final Pattern SECOND_PERSON = Pattern.compile("(?i)\\byou(?:r|rs|rself)?\\b");

    // ------------------------------------------------------------------ inputs

    /** Findings on the descriptors' author text, as the emergent pipeline would treat it. */
    public static LintReport check(AgentDescriptor... descriptors) {
        var out = new ArrayList<LintFinding>();
        for (var d : descriptors) {
            if (d != null) {out.addAll(inputFindings(d));}
        }
        return LintReport.of(out);
    }

    /** Findings on a cognitive profile: its briefing layers, which the emergent pipeline never renders. */
    public static LintReport check(CognitiveDefaults profile) {
        var out = new ArrayList<LintFinding>();
        if (profile == null || profile.briefing() == null) {return LintReport.of(out);}
        String prefix = (profile.agentId() != null ? profile.agentId() : "profile") + ":briefing.";
        var b = profile.briefing();
        addIfPresent(out, prefix + "identity", b.identity(), Rule.PROFILE_BRIEFING, Effect.NOT_RENDERED);
        addIfPresent(out, prefix + "grounding", b.grounding(), Rule.PROFILE_BRIEFING, Effect.NOT_RENDERED);
        addIfPresent(out, prefix + "echo", b.echo(), Rule.PROFILE_BRIEFING, Effect.NOT_RENDERED);
        return LintReport.of(out);
    }

    private static List<LintFinding> inputFindings(AgentDescriptor d) {
        var out = new ArrayList<LintFinding>();
        String p = (d.agentId() != null ? d.agentId() : "descriptor") + ":";
        addIfPresent(out, p + "briefing", d.briefing(), Rule.BRIEFING_FIELD, Effect.IGNORED);
        addIfPresent(out, p + "archetype", d.archetype(), Rule.ARCHETYPE_LABEL, Effect.IGNORED);
        if (d.archetypeAdjectives() != null && !d.archetypeAdjectives().isEmpty()) {
            out.add(new LintFinding(p + "archetypeAdjectives", String.join(", ", d.archetypeAdjectives()),
                                    Rule.ARCHETYPE_LABEL, Effect.IGNORED));
        }
        if (d.description() != null) {
            out.addAll(textFindings(p + "description", d.description(), Mode.CHARACTER, Effect.NOT_RENDERED));
        }
        if (d.voice() != null) {voiceFindings(out, p + "voice", d.voice());}
        if (d.templates() != null) {
            for (int i = 0; i < d.templates().size(); i++) {
                out.add(new LintFinding(p + "templates[" + i + "]", String.valueOf(d.templates().get(i).templateId()),
                                        Rule.TEMPLATE_REF, Effect.NOT_RENDERED));
            }
        }
        if (d.constraints() != null) {
            for (var c : d.constraints()) {
                String where = p + "constraints." + c.name();
                if (c.severity() == ConstraintSeverity.HARD) {
                    // Hard constraints are guardrails on the agent as software and are allowed in both
                    // kinds; scripting dressed as one is not.
                    out.addAll(textFindings(where, c.description(), Mode.SUB_MODEL, Effect.REACHES_PROMPT));
                } else {
                    addIfPresent(out, where, c.description(), Rule.SOFT_CONSTRAINT, Effect.IGNORED);
                }
            }
        }
        if (d.goals() != null) {
            for (var g : d.goals()) {
                if (g.description() != null) {
                    out.addAll(textFindings(p + "goals." + g.name(), g.description(), Mode.CHARACTER,
                                            Effect.NOT_RENDERED));
                }
            }
        }
        return out;
    }

    private static void voiceFindings(List<LintFinding> out, String p, AgentVoiceProfile v) {
        addIfPresent(out, p + ".description", v.description(), Rule.VOICE_MANNER, Effect.IGNORED);
        addIfPresent(out, p + ".register", v.register(), Rule.VOICE_MANNER, Effect.IGNORED);
        addIfPresent(out, p + ".accent", v.accent(), Rule.VOICE_MANNER, Effect.IGNORED);
        addList(out, p + ".speechPatterns", v.speechPatterns(), Rule.VOICE_MANNER);
        addList(out, p + ".quirks", v.quirks(), Rule.VOICE_MANNER);
        addList(out, p + ".catchphrases", v.catchphrases(), Rule.VOICE_LINES);
        addList(out, p + ".vocabularyUses", v.vocabularyUses(), Rule.VOICE_LINES);
        addList(out, p + ".vocabularyAvoids", v.vocabularyAvoids(), Rule.VOICE_LINES);
        if (v.personas() != null) {
            for (var e : v.personas().entrySet()) {
                if (e.getValue() != null) {voiceFindings(out, p + ".personas." + e.getKey(), e.getValue());}
            }
        }
    }

    private static void addList(List<LintFinding> out, String where, @Nullable List<String> values, Rule rule) {
        if (values == null) {return;}
        for (int i = 0; i < values.size(); i++) {
            addIfPresent(out, where + "[" + i + "]", values.get(i), rule, Effect.IGNORED);
        }
    }

    private static void addIfPresent(List<LintFinding> out, String where, @Nullable String text, Rule rule, Effect effect) {
        if (text != null && !text.isBlank()) {out.add(new LintFinding(where, text, rule, effect));}
    }

    // ----------------------------------------------------------------- outputs

    /** Findings in a rendered character prompt (or one section of it). */
    public static LintReport check(String renderedPrompt) {
        return check(renderedPrompt, null);
    }

    /**
     * Findings in a rendered character prompt, including reuse of the descriptor's author text.
     * The descriptor's hard-constraint descriptions are allowed and are not linted here.
     */
    public static LintReport check(String renderedPrompt, @Nullable AgentDescriptor descriptor) {
        return LintReport.of(outputFindings("prompt", renderedPrompt, descriptor, Mode.CHARACTER, Effect.REACHES_PROMPT));
    }

    /**
     * Findings in a sub-model prompt: briefing and scripting only. Task instructions to the sub-model
     * and task roles ("You are a goal formation analyst") are allowed.
     */
    public static LintReport checkSubModelPrompt(String origin, String prompt, @Nullable AgentDescriptor descriptor) {
        return LintReport.of(outputFindings(origin, prompt, descriptor, Mode.SUB_MODEL, Effect.REACHES_SUB_MODEL));
    }

    /**
     * Scripting wording in seeded memory or biography text, reported only: seeded memories are
     * legitimate emergent input, so these findings never make a report unclean.
     */
    public static LintReport checkSeedText(String where, String text) {
        var out = new ArrayList<LintFinding>();
        if (text == null || text.isBlank()) {return LintReport.of(out);}
        collect(out, where, text, ALWAYS_NEVER, Rule.ALWAYS_NEVER, Effect.REPORT_ONLY);
        collect(out, where, text, STAGE_DIRECTION, Rule.STAGE_DIRECTION, Effect.REPORT_ONLY);
        collect(out, where, text, STAY_IN_CHARACTER, Rule.STAY_IN_CHARACTER, Effect.REPORT_ONLY);
        // Only sentences addressed to "you": seeded text is mostly first or third person, where
        // "must" or "never" is narration, not an instruction.
        for (var sentence : SENTENCE.split(text)) {
            if (!SECOND_PERSON.matcher(sentence).find()) {continue;}
            for (var hit : PromptFraming.instructionsIn(sentence)) {
                out.add(new LintFinding(where, hit + " … in: " + sentence, Rule.SECOND_PERSON_IMPERATIVE, Effect.REPORT_ONLY));
            }
        }
        return LintReport.of(out);
    }

    /** Property keys of character nodes that hold author prose whatever their length. */
    static final java.util.Set<String> CHARACTER_PROSE_KEYS =
            java.util.Set.of("description", "rel.description", "schema", "body-location", "channel-emphasis");

    /** A value of this many words or more, under any other key, is counted as prose. Design choice. */
    public static final int PROSE_WORDS = 4;

    /**
     * Authored prose on the character nodes of an emergent agent.
     *
     * <p>The rule: an emergent character is given no brief. A host may seed <em>structured</em> values on its
     * character nodes (a facet name and score, an attachment style and its two numbers, a drive type and
     * intensity, a target id and a role label), but free text on them is a brief by another route: the
     * {@code description} of a {@code drive-intensity} node is rendered into the character's own prompt
     * (character-drives section, appraisal concerns) and {@code rel.description}, {@code body-location} and
     * {@code channel-emphasis} into sub-model prompts that word what the character feels. So for an emergent
     * agent each of these is a {@link Rule#CHARACTER_NODE_PROSE} finding.
     *
     * <p>What is checked, on nodes whose {@code cognitiveKind} is one of
     * {@link CharacterNodeWriter#CHARACTER_KINDS} and that {@link CharacterNodeWriter} did not write: a
     * non-blank value under one of the prose keys ({@code description}, {@code rel.description},
     * {@code schema}, {@code body-location}, {@code channel-emphasis}); a value of {@value #PROSE_WORDS} or
     * more words under any other key; a node name of {@value #PROSE_WORDS} or more words (two readers fall
     * back to the name). Other nodes are ignored.
     *
     * <p>What it does not check: whether a {@code drive-intensity} node with no prose is itself a brief in
     * numeric form (the demo's own plan calls named drives that; where emergent motives come from is
     * undecided, docs/research/2026-12-13-where-character-motives-come-from.md); a role label or drive type
     * that is a short authored phrase; text in a language whose words are not separated by spaces.
     *
     * <p>Provenance: engineering choice. This is the project's own rule that keeps the two kinds of character
     * apart (see {@link CharacterSource}); it is not a claim about minds. The key list and the word count are
     * heuristics.
     */
    public static LintReport checkCharacterNodes(java.util.Collection<io.casehub.neocortex.mindmap.MindMapNode> nodes) {
        var out = new ArrayList<LintFinding>();
        for (var node : nodes) {
            String kind = node.properties().get(CharacterNodeWriter.KIND_PROPERTY);
            if (kind == null || !CharacterNodeWriter.CHARACTER_KINDS.contains(kind) || CharacterNodeWriter.ours(node)) {continue;}
            String owner = node.properties().getOrDefault(io.casehub.neocortex.cognitive.AgentVisibility.AGENT_ID, "?");
            String where = kind + "[" + owner + "/" + node.name() + "]";
            if (node.name() != null && proseWords(node.name()) >= PROSE_WORDS) {
                out.add(new LintFinding(where + ".name", node.name(), Rule.CHARACTER_NODE_PROSE, Effect.REACHES_SUB_MODEL));
            }
            for (var e : new java.util.TreeMap<>(node.properties()).entrySet()) {
                String value = e.getValue();
                if (value == null || value.isBlank()) {continue;}
                boolean prose = CHARACTER_PROSE_KEYS.contains(e.getKey()) || proseWords(value) >= PROSE_WORDS;
                if (!prose) {continue;}
                Effect effect = "drive-intensity".equals(kind) && "description".equals(e.getKey())
                                ? Effect.REACHES_PROMPT : Effect.REACHES_SUB_MODEL;
                out.add(new LintFinding(where + "." + e.getKey(), value, Rule.CHARACTER_NODE_PROSE, effect));
            }
        }
        return LintReport.of(out);
    }

    /** Words as a reader sees them: runs separated by white space that hold a letter. An id such as {@code drive-self-preservation-ben} is one. */
    private static int proseWords(String s) {
        int n = 0;
        for (String t : s.strip().split("\\s+")) {
            if (t.codePoints().anyMatch(Character::isLetter)) {n++;}
        }
        return n;
    }

    enum Mode {CHARACTER, SUB_MODEL}

    static List<LintFinding> outputFindings(String origin, @Nullable String text, @Nullable AgentDescriptor descriptor,
                                            Mode mode, Effect effect) {
        if (text == null || text.isBlank()) {return List.of();}
        String linted = withoutHardConstraints(text, descriptor);
        var out = new ArrayList<>(textFindings(origin, linted, mode, effect));
        if (descriptor != null) {out.addAll(reuseFindings(origin, linted, authorTexts(descriptor), effect));}
        return out;
    }

    static List<LintFinding> textFindings(String where, @Nullable String text, Mode mode, Effect effect) {
        var out = new ArrayList<LintFinding>();
        if (text == null || text.isBlank()) {return out;}
        if (mode == Mode.CHARACTER) {
            for (var hit : PromptFraming.instructionsIn(text)) {
                out.add(new LintFinding(where, context(text, hit), Rule.INSTRUCTION_FORM, effect));
            }
            collect(out, where, text, IDENTITY_ARTICLE, Rule.IDENTITY_STATEMENT, effect);
        }
        collect(out, where, text, IDENTITY_NAME, Rule.IDENTITY_STATEMENT, effect);
        collect(out, where, text, PERSONALITY_IS, Rule.PERSONALITY_IS, effect);
        collect(out, where, text, ALWAYS_NEVER, Rule.ALWAYS_NEVER, effect);
        collect(out, where, text, AS_NAME, Rule.AS_NAME, effect);
        collect(out, where, text, STAY_IN_CHARACTER, Rule.STAY_IN_CHARACTER, effect);
        collect(out, where, text, RESPOND_AS, Rule.RESPOND_AS, effect);
        return out;
    }

    private static void collect(List<LintFinding> out, String where, String text, Pattern p, Rule rule, Effect effect) {
        Matcher m = p.matcher(text);
        while (m.find()) {out.add(new LintFinding(where, m.group(1), rule, effect));}
    }

    /** The sentence around the first occurrence of {@code hit}, for instruction findings. */
    private static String context(String text, String hit) {
        int i = text.toLowerCase(Locale.ROOT).indexOf(hit.toLowerCase(Locale.ROOT));
        if (i < 0) {return hit;}
        int from = Math.max(0, i - 30);
        int to = Math.min(text.length(), i + hit.length() + 60);
        return text.substring(from, to);
    }

    private static String withoutHardConstraints(String text, @Nullable AgentDescriptor descriptor) {
        if (descriptor == null || descriptor.constraints() == null) {return text;}
        String out = text;
        for (AgentConstraint c : descriptor.constraints()) {
            if (c.severity() == ConstraintSeverity.HARD && c.description() != null && !c.description().isBlank()) {
                out = out.replace(c.description(), "");
            }
        }
        return out;
    }

    /** The descriptor's author text that must not reach an emergent prompt. */
    static List<String> authorTexts(AgentDescriptor d) {
        var out = new ArrayList<String>();
        if (d.briefing() != null) {out.add(d.briefing());}
        if (d.archetype() != null) {out.add(d.archetype());}
        if (d.description() != null) {out.add(d.description());}
        if (d.voice() != null) {voiceTexts(out, d.voice());}
        if (d.constraints() != null) {
            for (var c : d.constraints()) {
                if (c.severity() != ConstraintSeverity.HARD && c.description() != null) {out.add(c.description());}
            }
        }
        return out;
    }

    private static void voiceTexts(List<String> out, AgentVoiceProfile v) {
        for (var s : new String[] {v.description(), v.register(), v.accent()}) {
            if (s != null) {out.add(s);}
        }
        for (var list : List.of(nn(v.catchphrases()), nn(v.speechPatterns()), nn(v.vocabularyUses()),
                                nn(v.vocabularyAvoids()), nn(v.quirks()))) {
            out.addAll(list);
        }
        if (v.personas() != null) {
            for (var p : v.personas().values()) {
                if (p != null) {voiceTexts(out, p);}
            }
        }
    }

    private static List<String> nn(@Nullable List<String> l) {return l != null ? l : List.of();}

    /** Runs of {@link #REUSE_WORDS} or more consecutive words of {@code text} found in the author texts. */
    static List<LintFinding> reuseFindings(String where, String text, List<String> authorTexts, Effect effect) {
        var out = new ArrayList<LintFinding>();
        Set<String> grams = new HashSet<>();
        for (var a : authorTexts) {
            var w = words(a);
            for (int i = 0; i + REUSE_WORDS <= w.length; i++) {grams.add(gram(w, i));}
        }
        if (grams.isEmpty()) {return out;}
        var w = words(text);
        int i = 0;
        while (i + REUSE_WORDS <= w.length) {
            if (grams.contains(gram(w, i))) {
                int end = i + REUSE_WORDS;
                while (end < w.length && grams.contains(gram(w, end - REUSE_WORDS + 1))) {end++;}
                out.add(new LintFinding(where, String.join(" ", Arrays.copyOfRange(w, i, end)), Rule.BRIEFING_REUSE, effect));
                i = end;
            } else {
                i++;
            }
        }
        return out;
    }

    private static String[] words(String s) {
        var t = s.toLowerCase(Locale.ROOT).replace('’', '\'').split("[^\\p{L}\\p{N}']+");
        return Arrays.stream(t).filter(x -> !x.isEmpty()).toArray(String[]::new);
    }

    private static String gram(String[] w, int from) {
        return String.join(" ", Arrays.copyOfRange(w, from, from + REUSE_WORDS));
    }
}
