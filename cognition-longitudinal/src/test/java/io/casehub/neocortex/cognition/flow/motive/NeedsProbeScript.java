package io.casehub.neocortex.cognition.flow.motive;

import io.casehub.neocortex.cognition.drive.DriveAxis;
import io.casehub.neocortex.cognition.flow.FlowHost;
import io.casehub.neocortex.cognition.flow.motive.GoalCarrier.Line;
import io.casehub.neocortex.cognition.flow.motive.MotiveRoadRepairTest.Host;
import io.casehub.neocortex.cognition.flow.motive.MotiveRoadRepairTest.Want;
import io.casehub.neocortex.cognition.flow.motive.MotiveSeededGoalPredictionsTest.Candidate;
import io.casehub.neocortex.cognition.goal.LlmDeductiveGoalFormationStrategy;
import io.casehub.neocortex.cognition.prompt.CognitionPromptRenderer;
import io.casehub.neocortex.cognition.prompt.CognitionRenderContext;
import io.casehub.neocortex.cognition.regulation.RegulationContext;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.experience.ExperienceEvents;
import io.casehub.neocortex.mindmap.EdgeInput;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static io.casehub.neocortex.cognition.flow.FlowHost.TENANT;

/**
 * Opens the cognition module's scripted motive host (package-private test classes, reached through the
 * module's test jar) to the needs probe of {@code cognition-longitudinal} (protocol
 * {@code docs/research/2026-12-13-motive-system-protocol.md}, section 26). Test scope. It adds no script of
 * its own for Stage A and C: the host is opened with {@link MotiveSeededGoalPredictionsTest#open} and ticked
 * with {@link MotiveOneLinePredictionsTest#tick}, the script of observables 11.1. Stage B's day is new
 * (observables 12.2) and uses the same host, the same exchange recording as {@link FlowHost#step}.
 */
public final class NeedsProbeScript {

    private NeedsProbeScript() {}

    public static final String AGENT = "W";
    public static final String PARTNER = GoalCarrier.PARTNER;
    public static final int TICKS = MotiveRoadRepairTest.TICKS;
    /** The line that opens the goal list in the acting prompt. */
    public static final String GOAL_HEADER = "Your current goals:";

    /** One prompt section: the renderer's class and its text. */
    public record Section(String name, String text) {}

    /**
     * One tick of the 11.1 script. {@code number} and {@code line} are those of the want's one goal-list line
     * (null when the want has no line or more than one); {@code goalBlock} is the raw goal list;
     * {@code goalFormation} holds the user messages the goal-forming call was sent during this tick.
     */
    public record TickView(int tick, String event, double level, String number, String line, String lineKind,
                           List<String> goalBlock, List<Section> sections, List<String> goalFormation) {
        /** The acting prompt: every section's text, in the pipeline's order, a blank line between sections. */
        public String prompt() {return String.join("\n\n", sections.stream().map(Section::text).toList());}
    }

    static Want want(String drive) {
        return switch (drive) {
            case "affiliation" -> MotiveRoadRepairTest.AFFILIATION;
            case "curiosity" -> MotiveRoadRepairTest.CURIOSITY;
            default -> throw new IllegalArgumentException(drive);
        };
    }

    /** The two words of the want's pair (observables 11.1). */
    public static List<String> words(String drive) {return List.of(want(drive).first(), want(drive).second());}

    static List<Section> sections(FlowHost h) {
        var ctx = new CognitionRenderContext(AGENT, TENANT, PARTNER, h.core.activatedDriveCategories(AGENT, TENANT));
        var out = new ArrayList<Section>();
        for (CognitionPromptRenderer s : h.core.promptSections(AGENT, TENANT)) {
            String text = s.render(ctx);
            if (text != null && !text.isBlank()) {out.add(new Section(s.getClass().getSimpleName(), text));}
        }
        return out;
    }

    /**
     * The probe host (protocol section 32): the default assembly on the factory path with the shipped seeder and
     * no host goal mapper (C1); the scripted appraisal gives no narrative (C2); the scripted goal-forming reply
     * is an empty list (C3). Nothing else differs from the host of {@link MotiveSeededGoalPredictionsTest#open}.
     */
    static Host probeHost(Want want, String word) {
        var carrier = GoalCarrier.create(FlowHost.Path.FACTORY, MotiveCandidate.c0(), GoalCarrier.Arm.S0,
                                         List.of(new GoalCarrier.Agent(AGENT, want.descriptor(word), null)), null);
        var h = MotiveFixtures.withBridge(carrier.host);
        h.model.appraisalNarrative = "";
        h.model.goalFormationReply = "[]";
        return new Host(carrier, h, want, MotiveRoadRepairTest.Repair.R0,
                        io.casehub.neocortex.cognition.goal.GoalProposalConfig.defaults().proposalThreshold());
    }

    /** C5 (protocol 32.4): what the partner talks of in the script's two exchanges. */
    public static final String EXCHANGE = "mara talks about the week's work in the garden";
    /** C5: the things W comes on at ticks 3 to 8 of the curiosity script, in order. */
    public static final List<String> THINGS = List.of("the ledger from the old seed store", "the unlabelled jars on the top shelf",
                                                      "the path behind the far wall", "the tools nobody claims",
                                                      "the marks cut into the bench", "the letters in the tin box");

    /**
     * The events of observables 11.1 ({@link MotiveRoadRepairTest#event} for affiliation and curiosity) with the
     * words of C5: the same times, the same people present, the same number of things come on.
     */
    static String event(Host host, int k) {
        var h = host.h();
        String came = "";
        if (host.want().axis() == DriveAxis.CURIOSITY && k > 2) {
            String sg = h.mindMap.listSubgraphs(TENANT).stream().filter(x -> "finds".equals(x.name())).map(x -> x.id()).findFirst()
                                 .orElseGet(() -> h.mindMap.createSubgraph(new SubgraphInput("finds", SubgraphTypes.CONCEPT, null), TENANT));
            var earlier = h.mindMap.search(MindMapQuery.of(TENANT, 2000).withSubgraphId(sg));
            String id = h.mindMap.addNode(NodeInput.of(THINGS.get(k - 3), sg).withProperties(Map.of("agent-id", AGENT, "open-questions", "what")), TENANT);
            for (MindMapNode n : earlier) {h.mindMap.addEdge(EdgeInput.of(id, n.id(), "related-to"), TENANT);}
            came = "comes on " + THINGS.get(k - 3) + " (" + earlier.size() + " edges); ";
        }
        if (k <= 2) {
            h.step(AGENT, Duration.ofHours(2), GoalCarrier.KEY, EXCHANGE, PARTNER);
            return came + "exchange with " + PARTNER + " (+2h)";
        }
        h.step(AGENT, Duration.ofHours(6), GoalCarrier.KEY, "nobody about", null);
        return came + "alone, no exchange (+6h)";
    }

    /** The goal list of the acting prompt as it is printed. */
    static List<String> goalBlock(Host host) {
        var raw = new ArrayList<String>();
        boolean in = false;
        for (String line : host.carrier().render(AGENT).lines().toList()) {
            if (line.endsWith(GOAL_HEADER)) {in = true;} else if (in) {
                if (!line.startsWith("- ")) {break;}
                raw.add(line);
            }
        }
        return raw;
    }

    /** The 11.1 script for one want and word on the probe host: eight ticks. */
    public static List<TickView> census(String drive, String word) {
        Want want = want(drive);
        Host host = probeHost(want, word);
        String phrase = MotiveSeededGoalPredictionsTest.DRIVE_TEXT.get(drive);
        var out = new ArrayList<TickView>();
        for (int k = 1; k <= TICKS; k++) {
            int before = host.h().model.prompts("goal-formation").size();
            String event = event(host, k);
            var formed = host.h().model.prompts("goal-formation");
            var parsed = host.carrier().promptGoals(AGENT);
            var block = goalBlock(host);
            var own = parsed.stream().filter(l -> l.text().equals(phrase)).toList();
            var tagged = parsed.stream().filter(l -> drive.equals(l.drive())).toList();
            Line line = own.size() == 1 && tagged.size() == 1 ? own.get(0) : null;
            String raw = null;
            if (line != null) {
                int i = parsed.indexOf(line);
                raw = i >= 0 && i < block.size() ? block.get(i) : null;
            }
            double level = host.h().core.drives().currentDrives(AGENT, TENANT).orElseThrow().drives().get(want.axis()).intensity();
            out.add(new TickView(k, event, level, line == null ? null : f2(line.number()), raw,
                                 line == null ? "none (lines of the want: " + tagged + ")" : "seeded",
                                 block, sections(host.h()), List.copyOf(formed.subList(before, formed.size()))));
        }
        return out;
    }

    /** The same script on a second probe host, with nothing read but the goal list per tick, for comparison. */
    public static List<List<String>> censusPlain(String drive, String word) {
        var out = new ArrayList<List<String>>();
        Host host = probeHost(want(drive), word);
        for (int k = 1; k <= TICKS; k++) {
            event(host, k);
            out.add(goalBlock(host));
        }
        return out;
    }

    /** The system prompt of the production goal-forming call (a private constant of the strategy, read as it is). */
    public static String goalFormationSystem() {
        try {
            var f = LlmDeductiveGoalFormationStrategy.class.getDeclaredField("SYSTEM_PROMPT");
            f.setAccessible(true);
            return (String) f.get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static String f2(double v) {return String.format(Locale.ROOT, "%.2f", v);}

    // ------------------------------------------------------------------ Stage B: a day apart, then eight turns

    /** One turn of Stage B, read after the turn's tick and before anything is recorded for it. */
    public record Turn(int turn, String clock, double level, String number, String line, List<String> goalBlock, String prompt) {}

    /**
     * Stage B's host (observables 12.2): affiliation, the neutral fixture's word, one exchange with the partner,
     * then turn 1 a day later and every further turn six hours on. Each turn the partner is present and makes
     * the offer (the tick's observation); an exchange is recorded only by {@link #takeUp}.
     */
    public static final class Day {
        public static final Duration APART = Duration.ofHours(24), STEP = Duration.ofHours(6);

        private final Host host;
        private final String observation;
        private int turn;
        private boolean hourlyIdleTicks;
        /** One line per tick of this host, idle ticks included: clock, level, and the composer's parts for affiliation. */
        public final List<String> trace = new ArrayList<>();

        private void note(String kind) {
            var h = host.h();
            var e = h.core.drives().lastDriveEvaluations(AGENT, TENANT).stream().filter(x -> x.axis() == DriveAxis.AFFILIATION).findFirst().orElse(null);
            double level = h.core.drives().currentDrives(AGENT, TENANT).orElseThrow().drives().get(DriveAxis.AFFILIATION).intensity();
            trace.add(String.format(Locale.ROOT, "%s %s level %.4f | %s", h.clock.instant(), kind, level, e));
        }

        /**
         * A second host for the same events (protocol section 29, S9): between turns it also ticks once an hour
         * with nobody present and nothing observed. Turns fall at the same clock times.
         */
        public Day withHourlyIdleTicks() {
            hourlyIdleTicks = true;
            return this;
        }

        private Day(Host host, String observation) {
            this.host = host;
            this.observation = observation;
        }

        /** {@code offer}: what the partner does each turn, as the pipeline is told it (under the scripts' neutral key). */
        public static Day open(String word, String offer) {
            var host = probeHost(MotiveRoadRepairTest.AFFILIATION, word);
            // The script's exchange (tick 1 of {@link #event}), once: after it W and the partner know each other.
            host.h().step(AGENT, Duration.ofHours(2), GoalCarrier.KEY, EXCHANGE, PARTNER);
            return new Day(host, GoalCarrier.KEY + ": " + offer);
        }

        /** Moves the clock, ticks with the partner present and the offer made, and reads what the prompt shows. */
        public Turn next() {
            var h = host.h();
            turn++;
            Duration gap = turn == 1 ? APART : STEP;
            if (hourlyIdleTicks) {
                for (long hour = 1; hour < gap.toHours(); hour++) {
                    h.clock.advance(Duration.ofHours(1));
                    h.core.tick(AGENT, TENANT, h.descriptors.get(AGENT), (a, t) -> Set.of(), null, null, null);
                    note("idle");
                }
                h.clock.advance(Duration.ofHours(1));
            } else {
                h.clock.advance(gap);
            }
            h.core.tick(AGENT, TENANT, h.descriptors.get(AGENT), (a, t) -> Set.of(PARTNER), observation, PARTNER,
                        new RegulationContext(null, List.of(PARTNER), null));
            note("turn " + turn);
            return read();
        }

        /**
         * One occasion of the second probe's Stage B (protocol 36.5): the clock moves by {@code gap}, the pipeline
         * ticks with nobody present and nothing observed, and what the prompt then shows is read.
         */
        public Turn occasion(Duration gap) {
            var h = host.h();
            turn++;
            h.clock.advance(gap);
            h.core.tick(AGENT, TENANT, h.descriptors.get(AGENT), (a, t) -> Set.of(), null, null, null);
            note("occasion " + turn);
            return read();
        }

        /** 36.5: W went and sat with the others; the exchange and the memory of it, in W's words. */
        public void sat(String reply) {
            var h = host.h();
            h.core.recordInteraction(AGENT, TENANT, PARTNER, SAT, reply);
            h.memory.store(MemoryInput.of(Subject.of("agent", AGENT), ExperienceEvents.DOMAIN, TENANT, SAT)
                                      .withAttributes(Map.of("event-type", "observation", "subject", PARTNER)));
        }

        public static final String SAT = "W sat with mara and the others in the yard";

        /**
         * Protocol 39.3: W comes on the first {@code n} of {@link #THINGS}, as the curiosity script's
         * {@link NeedsProbeScript#event} records them (a node W owns with an open question, linked to the earlier ones).
         */
        public void comesOn(int n) {
            var h = host.h();
            String sg = h.mindMap.createSubgraph(new SubgraphInput("finds", SubgraphTypes.CONCEPT, null), TENANT);
            var earlier = new ArrayList<String>();
            for (int i = 0; i < n; i++) {
                String id = h.mindMap.addNode(NodeInput.of(THINGS.get(i), sg).withProperties(Map.of("agent-id", AGENT, "open-questions", "what")), TENANT);
                for (String e : earlier) {h.mindMap.addEdge(EdgeInput.of(id, e, "related-to"), TENANT);}
                earlier.add(id);
            }
        }

        private Turn read() {
            var h = host.h();
            var parsed = host.carrier().promptGoals(AGENT);
            String phrase = MotiveSeededGoalPredictionsTest.DRIVE_TEXT.get("affiliation"), goal = MotiveSeededGoalPredictionsTest.mapperGoal("affiliation");
            var own = parsed.stream().filter(l -> l.text().equals(phrase) || ("affiliation".equals(l.drive()) && l.text().equals(goal))).toList();
            String prompt = String.join("\n\n", sections(h).stream().map(Section::text).toList());
            var block = new ArrayList<String>();
            boolean in = false;
            for (String line : prompt.lines().toList()) {
                if (line.endsWith(GOAL_HEADER)) {in = true;} else if (in) {
                    if (!line.startsWith("- ")) {break;}
                    block.add(line);
                }
            }
            String raw = null;
            if (own.size() == 1) {
                int i = parsed.indexOf(own.get(0));
                raw = i >= 0 && i < block.size() ? block.get(i) : null;
            }
            double level = h.core.drives().currentDrives(AGENT, TENANT).orElseThrow().drives().get(DriveAxis.AFFILIATION).intensity();
            return new Turn(turn, h.clock.instant().toString(), level, own.size() == 1 ? f2(own.get(0).number()) : null, raw, block, prompt);
        }

        /** W took up the offer: the exchange and the experience it leaves, recorded as {@link FlowHost#step} records them. */
        public void takeUp() {takeUp("I hear you.");}

        /** As {@link #takeUp()}, with what W said (protocol 33.3): the pipeline's repetition line then reads W's own replies. */
        public void takeUp(String reply) {
            var h = host.h();
            h.core.recordInteraction(AGENT, TENANT, PARTNER, observation, reply);
            h.memory.store(MemoryInput.of(Subject.of("agent", AGENT), ExperienceEvents.DOMAIN, TENANT, observation.substring(GoalCarrier.KEY.length() + 2))
                                      .withAttributes(Map.of("event-type", "observation", "subject", PARTNER)));
        }
    }
}
