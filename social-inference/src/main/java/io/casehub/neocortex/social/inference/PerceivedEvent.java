package io.casehub.neocortex.social.inference;

import java.util.Objects;

/**
 * An event as one observer came to know it: witnessed directly ({@code teller == null}) or reported by
 * {@code teller}.
 */
public record PerceivedEvent(SocialEvent event, String teller) {
    public PerceivedEvent {
        Objects.requireNonNull(event, "event");
    }

    public static PerceivedEvent witnessed(SocialEvent e) {
        return new PerceivedEvent(e, null);
    }

    public static PerceivedEvent toldBy(String teller, SocialEvent e) {
        return new PerceivedEvent(e, Objects.requireNonNull(teller, "teller"));
    }

    public boolean reported() {
        return teller != null;
    }
}
