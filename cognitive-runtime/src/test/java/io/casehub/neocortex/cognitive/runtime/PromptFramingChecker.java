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

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Test-scope copy of the prompt-framing check. It MIRRORS
 * {@code io.casehub.neocortex.cognition.prompt.PromptFraming} in the cognition module, which this module
 * does not depend on; the two pattern lists must be kept in step — change one, change the other.
 *
 * <p>A prompt section states what is the case for the character and does not instruct the actor or the
 * model. Second person describing the character ("You feel…", "You know sam well") is description. The
 * check finds modal instructions anywhere and an imperative verb at the start of a sentence, a clause
 * after a dash, semicolon or colon, or a bullet.
 */
final class PromptFramingChecker {

    private PromptFramingChecker() {}

    private static final Pattern MODAL = Pattern.compile(
            "(?i)\\b(should|must|make sure|remember to|try to|in your (?:response|reply|answer)|then move|"
            + "attention required)\\b");

    private static final Pattern CLAUSE_IMPERATIVE = Pattern.compile(
            "(?i)(?:^|[.!?;:]\\s+|[—–]\\s*|\\n\\s*(?:-\\s+)?|^\\s*-\\s+)"
            + "(consider|respond|reply|use|let(?! me\\b)|apply|adjust|foreground|background|draw on|reference|"
            + "steer|avoid|keep|focus|act|pursue|speak|express|show|ask|seek|share|build on|probe|attend|"
            + "emphasi[sz]e|mention|ignore|stay|treat|describe|imagine|notice|do not|don't|never|always|"
            + "remember|try|give|take|lean on|follow|bring|weave|actively|talk|write|answer|refer|"
            + "abandon|update|engage|prioriti[sz]e|reflect)\\b");

    /** The instruction forms found in {@code text}, empty when it only describes. */
    static List<String> instructionsIn(String text) {
        if (text == null || text.isBlank()) {return List.of();}
        var out = new ArrayList<String>();
        collect(MODAL.matcher(text), out);
        collect(CLAUSE_IMPERATIVE.matcher(text), out);
        return out;
    }

    private static void collect(Matcher m, List<String> out) {
        while (m.find()) {out.add(m.group(1));}
    }
}
