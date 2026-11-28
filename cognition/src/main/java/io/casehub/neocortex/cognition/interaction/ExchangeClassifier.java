package io.casehub.neocortex.cognition.interaction;

import java.util.List;

/**
 * Lexical speech-act classification. Coarse by design: it needs to tell a demand from a
 * statement and to catch the common forms of apology and concession, nothing more.
 */
public final class ExchangeClassifier {

    private static final List<String> REPAIR_CUES = List.of(
            "sorry", "apolog", "my fault", "my mistake", "my bad", "forgive", "i was wrong",
            "you are right", "youre right", "you were right", "fair point", "i take that back",
            "i shouldnt have", "i should not have", "point taken", "i concede");

    private static final List<String> REQUEST_OPENERS = List.of(
            "can you", "could you", "would you", "will you", "please", "tell me", "give me", "show me",
            "send me", "send the", "i need", "i want you", "you need to", "you have to", "you must",
            "hurry", "do it", "do the", "when will", "when are", "where is", "why havent", "why have",
            "have you", "did you", "are you", "is it", "what about", "any news", "any update");

    private ExchangeClassifier() {}

    public static ExchangeAct classify(String rawText) {
        if (rawText == null || rawText.isBlank()) {return ExchangeAct.STATEMENT;}
        var norm = TextSimilarity.normalize(rawText);
        var padded = " " + norm + " ";
        for (var cue : REPAIR_CUES) {
            if (padded.contains(" " + cue)) {return ExchangeAct.REPAIR;}
        }
        if (rawText.contains("?")) {return ExchangeAct.REQUEST;}
        for (var opener : REQUEST_OPENERS) {
            if (norm.startsWith(opener) || padded.contains(" " + opener + " ")) {return ExchangeAct.REQUEST;}
        }
        return ExchangeAct.STATEMENT;
    }
}
