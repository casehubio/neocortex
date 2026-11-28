package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.cognition.relationship.RelationalSchemaResolver;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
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
                "tom_valence", "tom_positive", "tom_distressed", "um_familiarity", "um_stage", "um_pos", "um_neg",
                "drive_affiliation", "drive_autonomy", "reg_strategy", "gut"));
        promptAt.forEach((k, v) -> Report.println("S10 PROMPT " + k + "\n" + v + "\n----"));
        Report.println("S10 relational schema for sam at the end: " + schemaAtEnd);
    }

    @Test
    void friendshipBuildsFamiliarityAndWarmMood() {
        assertThat(rec.d(END_FRIENDLY, "P")).isGreaterThan(0.3);
        assertThat(rec.at(END_FRIENDLY).get("um_stage")).isEqualTo("friend");
    }

    @Disabled("FINDING 15: one betrayal by a friend leaves mood positive (P +0.745 -> +0.428 on the betrayal, "
            + "REPROACH 0.855, safety-gated to attentional deployment), the relationship stage stays 'friend' for 6 more "
            + "exchanges, the reading of sam becomes NEUTRAL, not hostile or distressed, and the prompt immediately "
            + "after the betrayal has no relationship section at all (arousal 0.857 is above the tier filter's 0.8). The relational schema (trust) that "
            + "regulation, appraisal and situational personality read is null throughout: nothing in the tick path "
            + "writes it.")
    @Test
    void theBetrayalChangesTheStory() {
        assertThat(rec.d(AFTER_BETRAYAL, "P")).as("mood right after the betrayal").isLessThan(0.0);
        assertThat(rec.at(AFTER_BETRAYAL + 2).get("um_stage")).isNotEqualTo("friend");
        assertThat(promptAt.get("row " + AFTER_BETRAYAL)).doesNotContain("Relationship stage: friend");
        assertThat(schemaAtEnd).as("relational schema").isNotNull();
    }

    @Disabled("FINDING 15: trust is rebuilt faster than it was first built. Building to 'friend' took 16 friendly "
            + "exchanges from strangers; after the betrayal and 15 cold exchanges, 'friend' is back 9 exchanges after "
            + "the apology, and mood at the end of repair (P +0.769) is above its pre-betrayal level (+0.745). "
            + "Familiarity is a ratio of exchange counts with no memory of the betrayal as such.")
    @Test
    void repairIsSlowerThanTheOriginalBuild() {
        int build = rec.firstIndex(0, r -> "friend".equals(r.get("um_stage")) ? 1 : 0, v -> v > 0);
        int repair = rec.firstIndex(AFTER_APOLOGY, r -> "friend".equals(r.get("um_stage")) ? 1 : 0, v -> v > 0)
                     - AFTER_APOLOGY;
        assertThat(repair).isGreaterThan(build);
        assertThat(rec.d(END_REPAIR, "P")).isLessThan(rec.d(END_FRIENDLY, "P"));
    }

    @Disabled("FINDING 5: early in a friendship AFFILIATION reads 1.000 ('1 of 1 relationships neglected') for the "
            + "first 9 friendly exchanges, because familiarity is still under 0.3: the agent's strongest drive is to "
            + "repair a relationship that is going well.")
    @Test
    void aGrowingFriendshipIsNotANeglectedOne() {
        for (int i = 1; i < 10; i++) {
            assertThat(rec.d(i, "drive_affiliation")).as("row %d", i).isLessThan(0.99);
        }
    }
}
