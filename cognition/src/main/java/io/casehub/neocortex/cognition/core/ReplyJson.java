package io.casehub.neocortex.cognition.core;

/**
 * Finds the JSON in a model's reply. Models often wrap what they were asked for in a Markdown code fence
 * or in a sentence; a parser given the whole reply then fails and the reply is lost. Engineering, not a
 * claim about minds.
 */
public final class ReplyJson {

    private ReplyJson() {}

    /** The reply from its first {@code [} to its last {@code ]}; the reply unchanged when it has no such span. */
    public static String array(String reply) {return span(reply, '[', ']');}

    /** The reply from its first <code>{</code> to its last <code>}</code>; the reply unchanged when it has no such span. */
    public static String object(String reply) {return span(reply, '{', '}');}

    private static String span(String reply, char open, char close) {
        if (reply == null) {return null;}
        int start = reply.indexOf(open), end = reply.lastIndexOf(close);
        return start >= 0 && end > start ? reply.substring(start, end + 1) : reply;
    }
}
