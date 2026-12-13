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
 * One thing {@link EmergentLint} found.
 *
 * @param where  the field path (inputs, e.g. {@code voice.catchphrases[0]}) or prompt origin (outputs)
 * @param text   the offending text, truncated to {@link #MAX_TEXT} characters
 * @param rule   the rule it breaks
 * @param effect what the emergent pipeline does with it
 */
public record LintFinding(String where, String text, Rule rule, Effect effect) {

    public static final int MAX_TEXT = 120;

    public LintFinding {
        text = text == null ? "" : text.strip().replaceAll("\\s+", " ");
        if (text.length() > MAX_TEXT) {text = text.substring(0, MAX_TEXT - 1) + "…";}
    }

    public Kind kind() {return rule.kind();}

    /** True for findings that only inform (seeded memory text) and never fail a check. */
    public boolean reportOnly() {return effect == Effect.REPORT_ONLY;}

    /** How a finding scripts the character. */
    public enum Kind {
        /** Tells the character who it is or how to behave. */
        BRIEFING,
        /** Dictates specific responses, lines, words or manner of speech. */
        SCRIPTING,
        /** Addresses the model or actor rather than describing the character's state. */
        INSTRUCTION
    }

    /** What the emergent pipeline does with the text. */
    public enum Effect {
        /** Present on an input; the emergent pipeline leaves it out of every prompt. */
        IGNORED,
        /** Present on an input that the emergent pipeline does not render at all (not a mode decision). */
        NOT_RENDERED,
        /** Reaches the character's prompt. */
        REACHES_PROMPT,
        /** Reaches a sub-model prompt (appraisal, inner life, goal formation, …). */
        REACHES_SUB_MODEL,
        /** Seeded memory text: legitimate emergent input, reported only, never fails. */
        REPORT_ONLY
    }

    /**
     * The rules. Every pattern behind them is a heuristic (a design choice) that catches wording, not
     * intent; see {@link EmergentLint} for what it cannot catch.
     */
    public enum Rule {
        BRIEFING_FIELD(Kind.BRIEFING, "author briefing: tells the character who it is"),
        PROFILE_BRIEFING(Kind.BRIEFING, "cognitive-profile briefing layer (identity / grounding / echo)"),
        VOICE_MANNER(Kind.BRIEFING, "voice field: author-scripted manner (description, register, accent, quirks, speech patterns)"),
        VOICE_LINES(Kind.SCRIPTING, "voice field: author-scripted lines or words (catchphrases, vocabulary)"),
        ARCHETYPE_LABEL(Kind.BRIEFING, "archetype: author identity label"),
        SOFT_CONSTRAINT(Kind.BRIEFING, "soft constraint: an author rule for how the character behaves"),
        TEMPLATE_REF(Kind.BRIEFING, "template reference: an author prompt fragment"),
        INSTRUCTION_FORM(Kind.INSTRUCTION, "addresses the model or actor (PromptFraming)"),
        IDENTITY_STATEMENT(Kind.BRIEFING, "identity statement: \"You are a/an/the <role>\" or \"You are <Name>\""),
        PERSONALITY_IS(Kind.BRIEFING, "\"Your personality is …\""),
        ALWAYS_NEVER(Kind.SCRIPTING, "\"You always / You never …\""),
        AS_NAME(Kind.SCRIPTING, "\"As <name>, you …\""),
        STAY_IN_CHARACTER(Kind.SCRIPTING, "\"stay in character\" / \"break character\""),
        RESPOND_AS(Kind.SCRIPTING, "\"respond / speak / talk as or like …\", \"speak in …\""),
        BRIEFING_REUSE(Kind.BRIEFING, "a run of " + EmergentLint.REUSE_WORDS
                + " or more words copied from the descriptor's briefing, voice, archetype or soft constraints"),
        STAGE_DIRECTION(Kind.SCRIPTING, "stage direction (*smiles*, [laughs], (sighing))"),
        SECOND_PERSON_IMPERATIVE(Kind.INSTRUCTION, "second-person imperative in seeded text"),
        CHARACTER_NODE_PROSE(Kind.BRIEFING, "authored prose on a character node (drive-intensity, personality-facet,"
                + " attachment-style, relational-schema): tells the character what it wants or who someone is to it");

        private final Kind kind;
        private final String description;

        Rule(Kind kind, String description) {
            this.kind = kind;
            this.description = description;
        }

        public Kind kind() {return kind;}

        public String description() {return description;}
    }

    @Override
    public String toString() {
        return kind() + " " + rule + " @ " + where + " [" + effect + "]: \"" + text + "\"";
    }
}
