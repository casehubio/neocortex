package io.casehub.neocortex.memory.seeding.biography;

import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.NodeUpdate;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.HashMap;
import java.util.Set;

@ApplicationScoped
public class PersonalityProfileHandler implements BiographyHandler {

    private final MindMapStore store;

    @Inject
    public PersonalityProfileHandler(MindMapStore store) { this.store = store; }

    PersonalityProfileHandler(MindMapStore store, @SuppressWarnings("unused") boolean testMarker) {
        this.store = store;
    }

    @Override public Set<String> handledTypes() { return Set.of(BiographyTemplateTypes.PERSONALITY_PROFILE); }

    @Override
    public void handle(BiographyProfile profile, String agentId, String tenantId) {
        for (var entry : profile.personalityProfiles()) {
            String nodeId = AssociationProcessor.resolveAcrossSubgraphs(entry.entityRef(), store, tenantId);
            if (nodeId == null) continue;

            var props = new HashMap<String, String>();
            props.put("provenance", "biographical-import");

            writeFrameworks(entry.frameworks(), props);
            writeArchetypes(entry.archetypes(), props);
            writeDisposition(entry.disposition(), props);
            writeSituationalProfiles(entry.situationalProfiles(), props);
            writeReconciliation(entry.reconciliation(), props);
            if (entry.inconsistencies() != null && !entry.inconsistencies().isEmpty()) {
                props.put("personality-inconsistencies", String.join(",", entry.inconsistencies()));
            }

            if (!props.isEmpty()) {
                store.updateNode(nodeId, NodeUpdate.empty().withPropertiesToSet(props), tenantId);
            }
        }
    }

    private void writeFrameworks(PersonalityProfileEntry.Frameworks fw, HashMap<String, String> props) {
        if (fw == null) return;

        if (fw.mbti() != null && fw.mbti().type() != null) {
            props.put("personality-mbti-type", fw.mbti().type());
        }

        if (fw.ocean() != null) {
            putIfNonNull(props, "personality-ocean-openness", fw.ocean().openness());
            putIfNonNull(props, "personality-ocean-conscientiousness", fw.ocean().conscientiousness());
            putIfNonNull(props, "personality-ocean-extraversion", fw.ocean().extraversion());
            putIfNonNull(props, "personality-ocean-agreeableness", fw.ocean().agreeableness());
            putIfNonNull(props, "personality-ocean-neuroticism", fw.ocean().neuroticism());
        }

        if (fw.enneagram() != null && fw.enneagram().type() != null) {
            String enneagram = fw.enneagram().type();
            if (fw.enneagram().wing() != null) enneagram += "w" + fw.enneagram().wing();
            props.put("personality-enneagram-type", enneagram);
        }

        if (fw.disc() != null && fw.disc().primary() != null) {
            props.put("personality-disc-primary", fw.disc().primary());
        }

        if (fw.belbin() != null && fw.belbin().primary() != null) {
            props.put("personality-belbin-primary", fw.belbin().primary());
        }

        if (fw.thomasKilmann() != null && fw.thomasKilmann().primary() != null) {
            props.put("personality-tk-primary", fw.thomasKilmann().primary());
        }

        if (fw.sdi() != null && fw.sdi().primary() != null) {
            props.put("personality-sdi-primary", fw.sdi().primary());
        }

        for (var jf : fw.jungianStack()) {
            if (jf.functionName() != null && jf.weight() != null) {
                props.put("jungian-function-" + jf.functionName(), String.valueOf(jf.weight()));
            }
        }

        if (fw.ampd() != null) {
            putIfNonNull(props, "personality-ampd-callousness", fw.ampd().callousness());
            putIfNonNull(props, "personality-ampd-manipulativeness", fw.ampd().manipulativeness());
            putIfNonNull(props, "personality-ampd-grandiosity", fw.ampd().grandiosity());
            putIfNonNull(props, "personality-ampd-deceitfulness", fw.ampd().deceitfulness());
            putIfNonNull(props, "personality-ampd-attention-seeking", fw.ampd().attentionSeeking());
            putIfNonNull(props, "personality-ampd-hostility", fw.ampd().hostility());
            putIfNonNull(props, "personality-ampd-suspiciousness", fw.ampd().suspiciousness());
            putIfNonNull(props, "personality-ampd-intimacy-avoidance", fw.ampd().intimacyAvoidance());
            putIfNonNull(props, "personality-ampd-emotional-lability", fw.ampd().emotionalLability());
            putIfNonNull(props, "personality-ampd-anxiousness", fw.ampd().anxiousness());
            putIfNonNull(props, "personality-ampd-risk-taking", fw.ampd().riskTaking());
            putIfNonNull(props, "personality-ampd-impulsivity", fw.ampd().impulsivity());
            putIfNonNull(props, "personality-ampd-withdrawal", fw.ampd().withdrawal());
            putIfNonNull(props, "personality-ampd-anhedonia", fw.ampd().anhedonia());
            putIfNonNull(props, "personality-ampd-depressivity", fw.ampd().depressivity());
            putIfNonNull(props, "personality-ampd-perseveration", fw.ampd().perseveration());
            putIfNonNull(props, "personality-ampd-rigid-perfectionism", fw.ampd().rigidPerfectionism());
            putIfNonNull(props, "personality-ampd-distractibility", fw.ampd().distractibility());
            putIfNonNull(props, "personality-ampd-separation-insecurity", fw.ampd().separationInsecurity());
            putIfNonNull(props, "personality-ampd-restricted-affectivity", fw.ampd().restrictedAffectivity());
            putIfNonNull(props, "personality-ampd-irresponsibility", fw.ampd().irresponsibility());
            putIfNonNull(props, "personality-ampd-cognitive-perceptual-dysregulation", fw.ampd().cognitivePerceptualDysregulation());
            putIfNonNull(props, "personality-ampd-eccentricity", fw.ampd().eccentricity());
            putIfNonNull(props, "personality-ampd-submissiveness", fw.ampd().submissiveness());
            putIfNonNull(props, "personality-ampd-unusual-beliefs", fw.ampd().unusualBeliefs());
        }

        if (fw.attachment() != null && fw.attachment().style() != null) {
            props.put("personality-attachment-style", fw.attachment().style());
            putIfNonNull(props, "personality-attachment-anxiety", fw.attachment().anxiety());
            putIfNonNull(props, "personality-attachment-avoidance", fw.attachment().avoidance());
        }
    }

    private void writeArchetypes(java.util.List<PersonalityProfileEntry.ArchetypeSelection> archetypes,
                                  HashMap<String, String> props) {
        if (archetypes == null || archetypes.isEmpty()) return;

        for (var arch : archetypes) {
            String prefix = "archetype-" + (arch.rank() != null ? arch.rank() : 0);
            if (arch.subArchetype() != null) props.put(prefix, arch.subArchetype());
            if (arch.family() != null) props.put(prefix + "-family", arch.family());
            if (!arch.adjectives().isEmpty()) {
                props.put(prefix + "-adjectives", String.join(",", arch.adjectives()));
            }
            for (var ps : arch.phaseSalience()) {
                if (ps.phase() != null && ps.salience() != null) {
                    props.put(prefix + "-salience-" + ps.phase(), String.valueOf(ps.salience()));
                }
            }
        }
    }

    private void writeDisposition(PersonalityProfileEntry.Disposition disposition,
                                   HashMap<String, String> props) {
        if (disposition == null) return;

        writeDispositionAxis(props, "disposition-socialOrient", disposition.socialOrient());
        writeDispositionAxis(props, "disposition-ruleFollowing", disposition.ruleFollowing());
        writeDispositionAxis(props, "disposition-riskAppetite", disposition.riskAppetite());
        writeDispositionAxis(props, "disposition-autonomy", disposition.autonomy());
        writeDispositionAxis(props, "disposition-conflictMode", disposition.conflictMode());
    }

    private void writeDispositionAxis(HashMap<String, String> props, String key,
                                       PersonalityProfileEntry.DispositionAxis axis) {
        if (axis == null) return;
        if (axis.term() != null) props.put(key, axis.term());
        if (axis.score() != null) props.put(key + "-score", String.valueOf(axis.score()));
        if (axis.justification() != null) props.put(key + "-justification", axis.justification());
    }

    private void writeSituationalProfiles(java.util.List<PersonalityProfileEntry.SituationalProfileEntry> profiles,
                                          HashMap<String, String> props) {
        if (profiles == null || profiles.isEmpty()) {return;}

        for (var profile : profiles) {
            if (profile.mode() == null) {continue;}
            String prefix = "situational-" + profile.mode();
            for (var delta : profile.facetDeltas().entrySet()) {
                props.put(prefix + "-" + delta.getKey(), String.valueOf(delta.getValue()));
            }
            props.put(prefix + "-provenance", "biographical");
        }
    }


    private void writeReconciliation(PersonalityProfileEntry.Reconciliation recon,
                                      HashMap<String, String> props) {
        if (recon == null) return;

        if (!recon.publishedSources().isEmpty()) {
            props.put("reconciliation-published-sources", String.join(",", recon.publishedSources()));
        }

        for (int i = 0; i < recon.disagreements().size(); i++) {
            var d = recon.disagreements().get(i);
            String prefix = "reconciliation-disagreement-" + i;
            if (d.framework() != null) props.put(prefix + "-framework", d.framework());
            if (d.axis() != null) props.put(prefix + "-axis", d.axis());
            if (d.extracted() != null) props.put(prefix + "-extracted", d.extracted());
            if (d.published() != null) props.put(prefix + "-published", d.published());
            if (d.resolution() != null) props.put(prefix + "-resolution", d.resolution());
        }
    }

    private void putIfNonNull(HashMap<String, String> props, String key, Number value) {
        if (value != null) props.put(key, String.valueOf(value));
    }
}
