package io.casehub.neocortex.social.inference;

/** A vote changed after someone spoke. */
public record VoteSwitch(String actor, String newTarget, String afterSpeaker, int round, EventRef event) {
}
