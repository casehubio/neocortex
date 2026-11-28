package io.casehub.neocortex.social.inference;

/** A pointer into one observer's perceived-event log, with the event itself for convenience. */
public record EventRef(int index, SocialEvent event, String teller) {
}
