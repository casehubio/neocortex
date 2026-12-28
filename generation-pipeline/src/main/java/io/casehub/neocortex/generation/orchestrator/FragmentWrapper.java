package io.casehub.neocortex.generation.orchestrator;

public class FragmentWrapper {

    private static final String HEADER_PREFIX = "@bioml\n  version: 1\n  subject: ";
    private static final String HEADER_SUFFIX = "\n  sources: fragment-wrapper\n\n";
    private static final String PERIOD_OPEN = "@period fragment-period (1800-01-01 to 2100-01-01)\n  description: synthetic wrapper period\n";

    public static String wrap(String bareFragment, String subject) {
        if (bareFragment == null || bareFragment.isBlank()) {
            throw new IllegalArgumentException("bareFragment required");
        }
        if (subject == null || subject.isBlank()) {
            throw new IllegalArgumentException("subject required");
        }
        String header = HEADER_PREFIX + subject + HEADER_SUFFIX;
        if (isEventFragment(bareFragment)) {
            return header + PERIOD_OPEN + indent(bareFragment, 2) + "\n";
        }
        return header + bareFragment + "\n";
    }

    public static String unwrap(String wrappedFragment) {
        if (wrappedFragment == null || wrappedFragment.isBlank()) {
            throw new IllegalArgumentException("wrappedFragment required");
        }
        int headerEnd = wrappedFragment.indexOf("\n\n");
        if (headerEnd < 0 || !wrappedFragment.startsWith("@bioml")) {
            return wrappedFragment;
        }
        String body = wrappedFragment.substring(headerEnd + 2);
        if (body.endsWith("\n")) {
            body = body.substring(0, body.length() - 1);
        }
        if (body.startsWith(PERIOD_OPEN)) {
            body = unindent(body.substring(PERIOD_OPEN.length()), 2);
        }
        return body;
    }

    private static boolean isEventFragment(String fragment) {
        String trimmed = fragment.stripLeading();
        return trimmed.startsWith("@event ");
    }

    private static String indent(String text, int spaces) {
        String prefix = " ".repeat(spaces);
        var sb = new StringBuilder();
        for (String line : text.split("\n", -1)) {
            if (!line.isBlank()) {
                sb.append(prefix).append(line);
            }
            sb.append("\n");
        }
        String result = sb.toString();
        if (result.endsWith("\n")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }

    private static String unindent(String text, int spaces) {
        var sb = new StringBuilder();
        for (String line : text.split("\n", -1)) {
            if (line.length() >= spaces && line.substring(0, spaces).isBlank()) {
                sb.append(line.substring(spaces));
            } else {
                sb.append(line);
            }
            sb.append("\n");
        }
        String result = sb.toString();
        if (result.endsWith("\n")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }
}
