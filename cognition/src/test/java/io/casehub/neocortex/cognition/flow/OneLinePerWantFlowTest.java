package io.casehub.neocortex.cognition.flow;

import io.casehub.neocortex.cognition.drive.DriveAxis;
import io.casehub.neocortex.cognition.flow.motive.GoalCarrier;
import io.casehub.neocortex.cognition.flow.motive.GoalCarrier.Agent;
import io.casehub.neocortex.cognition.flow.motive.GoalCarrier.Arm;
import io.casehub.neocortex.cognition.flow.motive.GoalCarrier.Line;
import io.casehub.neocortex.cognition.flow.motive.MotiveCandidate;
import io.casehub.neocortex.cognition.flow.motive.MotiveFixtures;
import io.casehub.neocortex.cognition.goal.CognitiveGoalConfig;
import io.casehub.neocortex.cognition.goal.DriveGoalMapper;
import io.casehub.neocortex.cognition.goal.DriveGoalProposal;
import io.casehub.neocortex.cognition.mentalmodel.CueType;
import io.casehub.neocortex.cognition.mentalmodel.MentalStateSignal;
import io.casehub.neocortex.cognitive.index.SeededAffinity;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

import static io.casehub.neocortex.cognition.flow.FlowHost.TENANT;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * One line per want in the prompt's goal list ({@code EmergentGoalPromptSection};
 * {@code docs/research/2026-12-13-motive-system-protocol.md} section 21, candidate Kc): one character, the autonomy
 * want. Before the host's mapper has proposed a goal for the drive, the want's line is the cold-start drive goal at
 * level x drive weight; once a proposal exists the line is the proposal's and the cold-start goal is not printed.
 * A goal that is not a cold-start drive goal prints as before. Scripted, no model calls.
 */
class OneLinePerWantFlowTest {

    static final String MAPPER_GOAL = "decide-for-myself";
    static final String PARTNER = "mara";

    static String f2(double v) {return String.format(Locale.ROOT, "%.2f", v);}

    @Test
    void aWantHasOneLine_theSeededGoalAtItsLevelUntilAProposalTakesItOver() {
        DriveGoalMapper mapper = (agentId, tenantId, intensity) -> intensity.axis() != DriveAxis.AUTONOMY ? null
                : new DriveGoalProposal(DriveAxis.AUTONOMY, MAPPER_GOAL, MAPPER_GOAL, "flow", Math.max(0, Math.min(1, intensity.intensity())));
        var descriptor = FlowHost.descriptor("W", "collaborative", "principled", "measured", "directed", "compromising", FlowHost.neutralFacets());
        var carrier = GoalCarrier.create(FlowHost.Path.FACTORY, MotiveCandidate.c0(), Arm.S0,
                                         List.of(new Agent("W", descriptor, List.of(new SeededAffinity("alpha", null, 0.8, null)))), mapper);
        var h = MotiveFixtures.withBridge(carrier.host);
        double driveWeight = (h.beans.has(CognitiveGoalConfig.class) ? h.beans.get(CognitiveGoalConfig.class) : CognitiveGoalConfig.defaults()).driveWeight();

        int before = 0, after = 0, other = 0;
        for (int k = 1; k <= 6 && after < 2; k++) {
            // The partner is present and states k plans: what the autonomy drive rises on.
            h.clock.advance(Duration.ofHours(2));
            for (int j = 1; j <= k; j++) {
                h.core.mentalModel().record(new MentalStateSignal.VerbalCue(PARTNER + " plans item-" + j, CueType.INTENTION_DECLARATION), "W", PARTNER, TENANT);
            }
            h.step("W", Duration.ZERO, "note", "talk of plans", PARTNER);

            var seeded = carrier.goalNodes("W").stream().filter(n -> "autonomy".equals(n.properties().get("source-drive"))).toList();
            assertThat(seeded).as("tick " + k + ": the cold-start autonomy goal").hasSize(1);
            String phrase = seeded.get(0).name();
            double level = h.core.goals().driveLevel("W", TENANT, DriveAxis.AUTONOMY).orElseThrow();
            var proposals = h.core.goals().currentProposals("W", TENANT).orElse(List.of()).stream().filter(p -> p.axis() == DriveAxis.AUTONOMY).toList();
            List<Line> lines = carrier.promptGoals("W");
            String block = "tick " + k + ", level " + level + ", proposals " + proposals + ", lines " + lines;

            // (a) exactly one line for the want
            var wantLines = lines.stream().filter(l -> "autonomy".equals(l.drive()) || l.text().equals(phrase)).toList();
            assertThat(wantLines).as(block).hasSize(1);
            Line line = wantLines.get(0);
            assertThat(line.drive()).as(block).isEqualTo("autonomy");
            if (proposals.isEmpty()) {
                // (b) the seeded phrase at level x drive weight
                before++;
                assertThat(line.text()).as(block).isEqualTo(phrase);
                assertThat(f2(line.number())).as(block).isEqualTo(f2(level * driveWeight));
            } else {
                // (c) the proposal's line; the seeded phrase is absent
                after++;
                assertThat(proposals).as(block).hasSize(1);
                assertThat(line.text()).as(block).isEqualTo(MAPPER_GOAL);
                assertThat(f2(line.number())).as(block).isEqualTo(f2(proposals.get(0).driveIntensity() * driveWeight));
                assertThat(carrier.render("W")).as(block).doesNotContain(phrase);
            }

            // (d) a goal that is not a cold-start drive goal: no drive tag, priority x (1 - drive weight)
            var affinity = carrier.affinityGoal("W", "alpha");
            assertThat(affinity).as("tick " + k + ": the affinity goal").isNotNull();
            for (Line l : lines) {
                if (l.text().equals(affinity.name())) {
                    other++;
                    assertThat(l.drive()).as(block).isNull();
                    assertThat(f2(l.number())).as(block).isEqualTo(f2(Double.parseDouble(affinity.properties().get("priority")) * (1 - driveWeight)));
                }
            }
        }
        assertThat(before).as("ticks seen before a proposal").isPositive();
        assertThat(after).as("ticks seen with a proposal").isPositive();
        assertThat(other).as("lines of the affinity goal seen").isPositive();
    }
}
