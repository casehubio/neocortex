package io.casehub.neocortex.social.inference;

/** How much {@code truster} appears to trust {@code trustee}, from {@code trustee}'s acts toward {@code truster}. */
public record DyadTrust(String truster, String trustee, double trust, int cooperations, int hostilities) {
}
