package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.cognition.relationship.RelationalSchemaResolver;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scenario 10: trust built over 20 friendly exchanges, a betrayal, 15 cold exchanges, an apology, 23 repair
 * exchanges, then quiet; one exchange every two minutes, all with sam. At the end of each stage: do mood,
 * relationship state, the reading of sam, drives and the prompt tell one story?
 */
class S10RelationshipArcTest {

    static Recorder rec;
    static final Map<String, String> promptAt = new LinkedHashMap<>();
    static LongRunPipeline p;
    static Object schemaAtEnd;

    static final int END_FRIENDLY = ARC_FRIENDLY_END - 1, AFTER_BETRAYAL = ARC_BETRAYAL,
            END_COLD = ARC_COLD_END - 1, AFTER_APOLOGY = ARC_APOLOGY, END_REPAIR = ARC_END - 1;

    @BeforeAll
    static void run() {
        p = pipeline(Profiles.NEUTRAL, null);
        rec = new Recorder("s10-arc");
        var stream = arc();
        for (int i = 0; i < 80; i++) {
            String o = stream.apply(i);
            p.step(AGENT, Duration.ofMinutes(2), o, o != null ? "sam" : null);
            rec.add(p.snapshot(AGENT, "sam"));
            if (i == END_FRIENDLY || i == AFTER_BETRAYAL || i == END_COLD || i == AFTER_APOLOGY || i == END_REPAIR) {
                promptAt.put("row " + i, p.renderPrompt(AGENT, "sam"));
            }
        }
        rec.write();
        schemaAtEnd = new RelationalSchemaResolver(p.mindMap).resolve(AGENT, "sam", LongRunPipeline.TENANT);
        Report.println("S10\n" + rec.csv(0, 80, 1, "tick", "P", "A", "D", "peak_emotion", "peak_intensity",
                "tom_valence", "tom_positive", "tom_distressed", "um_familiarity", "um_acquaintance", "um_trust", "um_wariness", "um_stage", "um_pos", "um_neg",
                "drive_affiliation", "drive_autonomy", "reg_strategy", "gut"));
        promptAt.forEach((k, v) -> Report.println("S10 PROMPT " + k + "\n" + v + "\n----"));
        Report.println("S10 relational schema for sam at the end: " + schemaAtEnd);
    }

    @Test
    void friendshipBuildsFamiliarityAndWarmMood() {
        // Was > 0.3. The friendly exchange's ADMIRATION was relevance x standards, 0.60 whatever the act;
        // it is now scaled by how good the act was (0.39), as pride is (finding 3), and the mood the
        // friendship settles at was +0.27 (+0.20 on the re-based vectors).
        assertThat(rec.d(END_FRIENDLY, "P")).isGreaterThan(0.2);
        assertThat(rec.at(END_FRIENDLY).get("um_stage")).isEqualTo("friend");
    }

    // FINDING 15 (first test): enabled after trust became its own variable.
    @Test
    void theBetrayalChangesTheStory() {
        assertThat(rec.d(AFTER_BETRAYAL, "P")).as("mood right after the betrayal").isLessThan(rec.d(END_FRIENDLY, "P") - 0.15);
        assertThat(rec.at(AFTER_BETRAYAL + 2).get("um_stage")).isNotEqualTo("friend");
        assertThat(promptAt.get("row " + AFTER_BETRAYAL)).doesNotContain("Relationship stage: friend");
        assertThat(schemaAtEnd).as("relational schema").isNotNull();
    }

    // Was FINDING 21 (emotion-mapper ramps, fix 5): mood right after the betrayal was +0.048, above the resting
    // level. Two causes, measured separately. (1) The mood bridge weighted each emotion by its own intensity, so a
    // response split by a ramp pushed mood less than the same response felt whole: the scripted betrayal's
    // controllability 0.40 sat on the fear limit, half fear and half distress. Pooling the members of one
    // partition before the centre is taken (EmotionCentre.pooled) gives -0.089 here on the old vectors. (2) The
    // scripted betrayal was unlike a real one (novelty 0.90 against 0.35, internal standards 1.0 against 0.55);
    // re-based on the recorded replies (controllability 0.35, inside the ramp but off its centre) it is -0.146.
    // The property: a betrayal by a friend takes mood below its resting level (0.0 for the neutral profile, S01),
    // undoing the friendship's warmth (P +0.20 at the end of the friendly run), not only lowering it.
    //
    // Fix batch A1 corrected the regulation shift (it was moving pleasure further down when coping removed
    // reproach). Fix batch B2 then settled the ordering: an emotion is felt before it is coped with (Gross 1998,
    // response-focused regulation acts on an emotion already generated; Folkman & Lazarus 1985/1988, coping is a
    // response to an appraised encounter), so a coping-routed shift enters mood from the next tick
    // (MoodOrchestrator.recordForNextTick) and no longer cancels the betrayal's contribution on the tick it is
    // felt. Measured: hand-built P right after the betrayal -0.0786 (was +0.0158 with the A1 fix alone), host
    // path -0.0947 (was -0.0004).
    @Test
    void moodIsBelowZeroRightAfterTheBetrayal() {
        assertThat(rec.d(AFTER_BETRAYAL, "P")).as("mood right after the betrayal").isLessThan(0.0);
    }

    // FINDING 15 (second test): enabled after trust became its own variable.
    @Test
    void repairIsSlowerThanTheOriginalBuild() {
        int build = rec.firstIndex(0, r -> "friend".equals(r.get("um_stage")) ? 1 : 0, v -> v > 0);
        int repairAt = rec.firstIndex(AFTER_APOLOGY, r -> "friend".equals(r.get("um_stage")) ? 1 : 0, v -> v > 0);
        // Since familiarity no longer grows with hostile exchanges (finding 9), the 16 bad exchanges hold it
        // below the friend tier for the whole 23-exchange repair (0.577 at the end, trust 0.696): not regained
        // within the run is slower than the build. It was regained 19 exchanges after the apology before.
        int repair = repairAt < 0 ? Integer.MAX_VALUE : repairAt - AFTER_APOLOGY;
        assertThat(repair).isGreaterThan(build);
        // Gradual, not never: familiarity rises with every repair exchange and the stage is back to familiar.
        for (int i = AFTER_APOLOGY + 2; i <= END_REPAIR; i++) {
            assertThat(rec.d(i, "um_familiarity")).as("row %d", i).isGreaterThan(rec.d(i - 1, "um_familiarity"));
        }
        assertThat(rec.at(END_REPAIR).get("um_stage")).isIn("familiar", "friend");
        assertThat(rec.d(END_REPAIR, "P")).isLessThan(rec.d(END_FRIENDLY, "P"));
    }

    // Was finding 5 of the audit; fixed by grading affiliation from the time since contact and the share of
    // hostile exchanges, instead of a threshold on familiarity that a new friendship is always below.
    @Test
    void aGrowingFriendshipIsNotANeglectedOne() {
        for (int i = 1; i < 10; i++) {
            assertThat(rec.d(i, "drive_affiliation")).as("row %d", i).isLessThan(0.99);
        }
    }
}
