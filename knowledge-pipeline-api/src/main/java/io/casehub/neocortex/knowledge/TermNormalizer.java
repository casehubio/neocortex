package io.casehub.neocortex.knowledge;

import io.casehub.platform.api.nlp.NormalisedText;
import io.casehub.platform.api.nlp.TextNormaliser;

@FunctionalInterface
public interface TermNormalizer extends TextNormaliser {
    ExpandedTerm normalize(String term, String domain);

    @Override
    default NormalisedText normalise(String text) {
        ExpandedTerm result = normalize(text, "general");
        return new NormalisedText(result.canonical(), result.variants());
    }
}
