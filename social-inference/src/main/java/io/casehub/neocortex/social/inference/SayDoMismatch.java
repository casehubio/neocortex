package io.casehub.neocortex.social.inference;

/** What a player said in a round against how they voted in it. */
public record SayDoMismatch(String actor, int round, EventRef statement, EventRef vote, String description) {
}
