package io.casehub.neocortex.cognition.interaction;

import io.casehub.platform.api.nlp.SimilarityFunction;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.ToDoubleBiFunction;

public final class TextSimilarity implements SimilarityFunction {

    private static final Set<String> STOPWORDS = Set.of(
            "a", "an", "the", "is", "are", "was", "were", "be", "been", "to", "of", "and", "or", "in", "on",
            "at", "for", "it", "this", "that", "i", "me", "my", "you", "your", "we", "us", "our", "do", "does",
            "did", "can", "could", "would", "will", "please", "just", "so", "again", "now", "still", "yet",
            "then", "there", "here", "with", "about", "as", "by", "from", "up", "oh", "ok", "okay",
            "hey", "hi", "well", "very", "really", "what", "whats", "have", "has", "had");

    private final @Nullable ToDoubleBiFunction<String, String> semantic;

    public TextSimilarity(@Nullable ToDoubleBiFunction<String, String> semantic) {
        this.semantic = semantic;
    }

    @Override
    public double score(String a, String b) {
        return similarity(normalize(a), normalize(b));
    }

    /**
     * Lower-case, letters and digits only, single spaces.
     */
    public static String normalize(@Nullable String text) {
        if (text == null) {return "";}
        var lower = text.toLowerCase(Locale.ROOT).replace("'", "");
        return lower.replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }

    /**
     * Content words of normalised text.
     */
    public static Set<String> contentTokens(String normalized) {
        var out = new HashSet<String>();
        for (var t : normalized.split(" ")) {
            if (t.length() > 1 && !STOPWORDS.contains(t)) {out.add(t);}
        }
        return out;
    }

    /**
     * Unigram and bigram shingles of the content words, in order.
     */
    public static Set<String> shingles(String normalized) {
        var words = new java.util.ArrayList<String>();
        for (var t : normalized.split(" ")) {
            if (t.length() > 1 && !STOPWORDS.contains(t)) {words.add(t);}
        }
        var out = new HashSet<String>(words);
        for (int i = 0; i + 1 < words.size(); i++) {
            out.add(words.get(i) + "_" + words.get(i + 1));
        }
        return out;
    }

    public static double jaccard(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) {return 0.0;}
        int inter = 0;
        for (var s : a) {if (b.contains(s)) {inter++;}}
        int union = a.size() + b.size() - inter;
        return union == 0 ? 0.0 : (double) inter / union;
    }

    /**
     * Similarity of two normalised texts, 0..1.
     */
    public double similarity(String normalizedA, String normalizedB) {
        if (normalizedA.isEmpty() || normalizedB.isEmpty()) {return 0.0;}
        if (normalizedA.equals(normalizedB)) {return 1.0;}
        double lexical = jaccard(shingles(normalizedA), shingles(normalizedB));
        if (semantic == null) {return lexical;}
        double s;
        try {
            s = semantic.applyAsDouble(normalizedA, normalizedB);
        } catch (RuntimeException e) {
            return lexical;
        }
        return Double.isFinite(s) ? Math.max(lexical, Math.max(0.0, Math.min(1.0, s))) : lexical;
    }

    /**
     * Share of the turn's content words that belong to the topic, 0..1; -1 when either is empty.
     */
    public static double containment(Set<String> turnTokens, Set<String> topicTokens) {
        if (turnTokens.isEmpty() || topicTokens.isEmpty()) {return -1.0;}
        int hit = 0;
        for (var t : turnTokens) {
            if (topicTokens.contains(t) || topicTokens.contains(stem(t))) {hit++;}
        }
        return (double) hit / turnTokens.size();
    }

    /**
     * Crude plural/verb-ending strip so "reports" meets "report".
     */
    static String stem(String token) {
        if (token.length() > 4 && token.endsWith("ing")) {return token.substring(0, token.length() - 3);}
        if (token.length() > 3 && token.endsWith("es")) {return token.substring(0, token.length() - 2);}
        if (token.length() > 3 && token.endsWith("s")) {return token.substring(0, token.length() - 1);}
        if (token.length() > 3 && token.endsWith("ed")) {return token.substring(0, token.length() - 2);}
        return token;
    }

    static Set<String> stemmedTopic(Set<String> tokens) {
        var out = new HashSet<String>(tokens);
        for (var t : tokens) {out.add(stem(t));}
        return out;
    }
}
