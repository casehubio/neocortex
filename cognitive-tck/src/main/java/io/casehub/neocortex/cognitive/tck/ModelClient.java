package io.casehub.neocortex.cognitive.tck;

import java.util.List;

/**
 * A language model as the kit calls it: one system prompt, one user message, one reply. A trial is told apart from
 * another of the same prompt by its {@code salt}, which is no part of what the model is sent. {@link RealModel} is
 * the client for real runs; a test passes its own.
 */
public interface ModelClient {

    /** The model as the run named it ({@code haiku}, {@code sonnet}, {@code opus}). */
    String model();

    /** The reply, or null when the call could not be made. */
    String call(String system, String user, String salt);

    /** Whether this exact call is already held, so that making it costs nothing. */
    boolean isCached(String system, String user, String salt);

    /** The model ids the provider reported for the calls made so far. */
    List<String> modelIds();
}
