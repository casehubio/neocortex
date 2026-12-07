package io.casehub.neocortex.cognitive.eidos;

import io.casehub.eidos.api.AgentDescriptor;
import io.casehub.eidos.api.AgentDisposition;
import io.casehub.eidos.api.AmpdFacet;
import io.casehub.eidos.api.DispositionValue;
import io.casehub.neocortex.cognitive.index.LivedComposition;
import io.casehub.neocortex.cognitive.index.LivedProfile;
import io.casehub.neocortex.cognitive.index.PersonalityStateSnapshot;
import io.casehub.neocortex.cognitive.index.PersonalityStateSource;
import io.casehub.neocortex.cognitive.index.WeightedTerm;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class LivedPersonalityOverlayTest {

    private static final Instant NOW   = Instant.parse("2026-01-01T00:00:00Z");
    private static final Clock   CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private AgentDescriptor authored() {
        return AgentDescriptor.builder()
                              .agentId("agent-1")
                              .name("Test Agent")
                              .slot("test")
                              .tenancyId("tenant-1")
                              .disposition(AgentDisposition.builder()
                                                           .socialOrient("cooperative")
                                                           .ruleFollowing("principled")
                                                           .riskAppetite("measured")
                                                           .autonomy("semi-autonomous")
                                                           .conflictMode("compromising")
                                                           .dispositionProfile(
                                                                   new DispositionValue("Ti", 0.35),
                                                                   new DispositionValue("Ne", 0.20),
                                                                   new DispositionValue("Si", 0.15))
                                                           .ampdFacets(List.of(
                                                                   new AmpdFacet("Anxiousness", 40),
                                                                   new AmpdFacet("Emotional Lability", 30)))
                                                           .build())
                              .build();
    }

    @Test
    void noStateSource_returnsAuthoredUnchanged() {
        var overlay  = new LivedPersonalityOverlay(null, CLOCK);
        var original = authored();
        assertSame(original, overlay.apply(original));
    }

    @Test
    void noSnapshotForAgent_returnsAuthoredUnchanged() {
        PersonalityStateSource source   = (t, a, n) -> Optional.empty();
        var                    overlay  = new LivedPersonalityOverlay(source, CLOCK);
        var                    original = authored();
        assertSame(original, overlay.apply(original));
    }

    @Test
    void livedProfile_composesDispositionProfile() {
        var authoredProfile = List.of(
                new WeightedTerm("Ti", 0.35),
                new WeightedTerm("Ne", 0.20),
                new WeightedTerm("Si", 0.15));
        var livedProfile = new LivedProfile(
                List.of(new WeightedTerm("Ne", 0.35),
                        new WeightedTerm("Ti", 0.20),
                        new WeightedTerm("Si", 0.15)),
                LivedComposition.fingerprint(authoredProfile));
        var snapshot = new PersonalityStateSnapshot(Map.of(), 1, 1, livedProfile);

        PersonalityStateSource source = (t, a, n) ->
                                                "tenant-1".equals(t) && "agent-1".equals(a) ? Optional.of(snapshot) : Optional.empty();

        var overlay = new LivedPersonalityOverlay(source, CLOCK);
        var result  = overlay.apply(authored());

        var profile = result.disposition().dispositionProfile();
        assertEquals(3, profile.size());
        assertEquals("Ne", profile.getFirst().term());
        assertEquals(0.35, profile.getFirst().weight());
    }

    @Test
    void facetDisplacement_composesFacetScores() {
        var facets = Map.of(
                "Anxiousness", new PersonalityStateSnapshot.FacetDisplacement(0.05, 0.0, 0.10),
                "Emotional Lability", new PersonalityStateSnapshot.FacetDisplacement(-0.05, 0.0, 0.0));
        var snapshot = new PersonalityStateSnapshot(facets, 1, 1, null);

        PersonalityStateSource source = (t, a, n) ->
                                                "tenant-1".equals(t) && "agent-1".equals(a) ? Optional.of(snapshot) : Optional.empty();

        var overlay = new LivedPersonalityOverlay(source, CLOCK);
        var result  = overlay.apply(authored());

        var anxiousness = result.disposition().ampdFacets().stream()
                                .filter(f -> f.facet().equals("Anxiousness")).findFirst().orElseThrow();
        assertEquals(55, anxiousness.score());

        var lability = result.disposition().ampdFacets().stream()
                             .filter(f -> f.facet().equals("Emotional Lability")).findFirst().orElseThrow();
        assertEquals(25, lability.score());
    }

    @Test
    void staleFingerprint_keepsAuthoredProfile() {
        var livedProfile = new LivedProfile(
                List.of(new WeightedTerm("Ne", 0.35), new WeightedTerm("Ti", 0.20)),
                "stale-fingerprint");
        var snapshot = new PersonalityStateSnapshot(Map.of(), 1, 1, livedProfile);

        PersonalityStateSource source = (t, a, n) ->
                                                "tenant-1".equals(t) && "agent-1".equals(a) ? Optional.of(snapshot) : Optional.empty();

        var overlay = new LivedPersonalityOverlay(source, CLOCK);
        var result  = overlay.apply(authored());

        var profile = result.disposition().dispositionProfile();
        assertEquals("Ti", profile.getFirst().term());
        assertEquals(0.35, profile.getFirst().weight());
    }
}
