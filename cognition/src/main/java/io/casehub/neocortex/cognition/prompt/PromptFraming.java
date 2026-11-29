package io.casehub.neocortex.cognition.prompt;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The rule every prompt section follows: it states what is the case for the character and does not
 * instruct the actor or the model (no "Consider…", "You should…", "Respond…", "let it shape your
 * tone"). Second person describing the character ("You feel…", "You want to get away from…") is
 * description and is allowed. Design choice: the prompt is the character's state, and what the actor
 * does with it is the actor's business, not the state's (audit finding 16).
 *
 * <p>{@link #instructionsIn(String)} is the check the tests use on every section, the preamble and every
 * string literal in the prompt-rendering sources; hosts writing their own sections can use it too. It is
 * a pattern check, so it can only find the forms listed here: modal instructions anywhere ("should",
 * "must", "make sure", "in your response") and an imperative verb at the start of a sentence, a clause
 * after a dash, semicolon or colon, or a bullet.
 */
public final class PromptFraming {

    private PromptFraming() {}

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
    public static List<String> instructionsIn(String text) {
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
