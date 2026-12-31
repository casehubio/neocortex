package io.casehub.neocortex.cognition.appraisal;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.casehub.platform.agent.AgentEvent;
import io.casehub.platform.agent.AgentSessionInit;
import io.casehub.platform.agent.session.ClearingPolicy;
import io.casehub.platform.agent.session.SessionPipeline;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class LlmAppraisalStrategy implements AppraisalStrategy {

    private volatile java.time.Clock clock = java.time.Clock.systemUTC();

    /** Replaces the clock this component reads time from (system UTC by default). */
    public void setClock(java.time.Clock clock) {
        this.clock = java.util.Objects.requireNonNull(clock, "clock");
    }

    public java.time.Clock clock() {
        return clock;
    }

    private static final Logger LOG = Logger.getLogger(LlmAppraisalStrategy.class.getName());
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String SYSTEM_PROMPT = """
            You are a character's subconscious — the part that feels before thinking.

            You will receive:
            - A list of drives (what this character cares about, each with an intensity)
            - The current situation (what just happened)
            - The character's current mood (if available)
            - The character's disposition (personality axes that shape how they appraise events)
            - The character's relationship with the person they are interacting with (if known)
            - The character's personality traits with their scores (if available)

            The disposition tells you WHO this character is — how they naturally react. \
            An assertive risk-taker appraises threats differently than a cautious rule-follower. \
            Let disposition colour intensity and direction, not override the drives.

            When a relationship is provided, it describes how this character views the other person: \
            how far they trust them (from -1 to 1, with a sentence), whether an earlier betrayal still \
            weighs, how intimate and how useful the relationship is, and a short description of it. Trust, intimacy, and utility shape the emotional response — \
            low trust with high utility produces vigilant instrumentalism, not warmth. The relationship \
            is the background to the act; the act itself is what is appraised.

            When personality traits are provided, they describe stable patterns in how the character \
            processes emotions. High Callousness dampens empathic concern. High Grandiosity amplifies \
            self-referential appraisal. Let these shape the felt quality of the emotion, not just \
            its intensity.

            When a trait is marked "situational" with a usual score (e.g. "Anxiousness (0.77): \
            situational [usual 0.62]"), the character's current state has temporarily shifted this \
            trait from its baseline. Treat the current score as how the character feels RIGHT NOW \
            and the usual score as their typical pattern. The gap between them is the story — recent \
            experience reshaping the character's disposition in this moment.

            When a situational mode is active (e.g. STRESS or FLOW), it describes the character's \
            current operating state. Under stress, controllability feels lower and urgency higher \
            than the situation alone warrants — the character's body is already mobilised. Under \
            flow, novelty is tempered and conduciveness amplified. Let the mode colour your \
            appraisal without overriding the situation itself.

            For each drive, consider: does this situation touch it? How? What does it \
            make the character want to do? Consider ALL drives, not just the strongest one.

            Calibration anchors for dimension values:
            - An exciting discovery or genuine surprise: novelty ≥ 0.7, urgency depends on time pressure
            - An active crisis with ongoing harm: urgency ≥ 0.8, conduciveness ≤ -0.5
            - A personal moral failure the character caused: internal-standards ≤ 0.3, \
            controllability reflects whether they had a choice (high = guilt, low = helpless shame), \
            conduciveness reflects the harm done, NOT the character's anger at others
            - A social norm violation by someone else: external-standards ≤ 0.3, controllability high
            - An active crisis just discovered: novelty ≥ 0.6 (the specific situation is new even \
            if the category is familiar), urgency ≥ 0.8
            - A loss or harm that has already happened and cannot be undone (someone has died, the \
            chance is gone): still-to-come ≤ 0.2
            - A danger or threat that has not struck yet, or an outcome still undecided: still-to-come ≥ 0.7

            Respond with JSON only:
            {
              "narrative": "2-3 sentences in first person. Gut reaction, internal sensation, \
            not analysis. Include ALL activated drives.",
              "dimensions": {
                "relevance": <0.0-1.0, how much this situation matters to the character>,
                "conduciveness": <-1.0 to 1.0, does it advance or block goals>,
                "controllability": <0.0-1.0, can the character influence the outcome>,
                "novelty": <0.0-1.0, how new/surprising is this>,
                "urgency": <0.0-1.0, how time-pressured is the response>,
                "internal-standards": <0.0-1.0, does this align with self-standards (1.0=fine)>,
                "external-standards": <0.0-1.0, does this align with social norms (1.0=fine)>,
                "self-agency": <0.0-1.0, how far the character themself caused this>,
                "other-agency": <0.0-1.0, how far another person caused this>,
                "still-to-come": <0.0-1.0, whether what matters here is still ahead (1.0 = it may yet \
            happen, or get worse) or has already happened and is settled (0.0 = it is over)>
              },
              "action_targets": {
                "<tendency>": "<what the tendency is directed at>"
              },
              "other_fortune": {
                "person": "<who it happened to, named as in the situation>",
                "value": <-1.0 to 1.0, how bad or good it is for that person>
              }
            }
            other_fortune: only when something good or bad has happened to someone other than the \
            character; otherwise null. Judge it from that person's side alone, whatever the character \
            feels about them. The dimensions above stay about the character.
            action_targets: for each action tendency that fires, name what it is \
            directed at. Keys are lowercase tendency names (approach, avoidance, attending, \
            rejection, antagonism, interruption, submission, dominance). Only include \
            tendencies that are relevant. Example: {"approach": "the discovery", \
            "avoidance": "social exposure"}.""";

    private final @Nullable SessionPipeline sessionPipeline;
    private final boolean relationshipAware;

    /**
     * A strategy that does not declare that it reads the relationship ({@link #readsRelationship} is
     * false): trust discounts every good exchange by wariness as before. Use for a session pipeline that
     * does not read its prompt (a scripted model).
     */
    public LlmAppraisalStrategy(@Nullable SessionPipeline sessionPipeline) {
        this(sessionPipeline, false);
    }

    /**
     * @param relationshipAware whether the model this strategy talks to reads the prompt, so that the
     *                          relationship block, when present, shapes the conduciveness it returns.
     *                          When true, {@link #readsRelationship} reports it and a good exchange's trust
     *                          gain is not discounted by wariness a second time (rationale §10.4). True for
     *                          a language model; false for a scripted stand-in that ignores the prompt.
     */
    public LlmAppraisalStrategy(@Nullable SessionPipeline sessionPipeline, boolean relationshipAware) {
        this.sessionPipeline = sessionPipeline;
        this.relationshipAware = relationshipAware;
    }

    /** Whether this strategy was declared to talk to a model that reads the relationship it is shown. */
    public boolean relationshipAware() {
        return relationshipAware;
    }

    /**
     * True when this strategy is relationship-aware and {@code context} carries a relationship, so the
     * prompt for it held the relationship block.
     */
    @Override
    public boolean readsRelationship(AppraisalContext context) {
        return relationshipAware && hasRelationship(context);
    }

    private static boolean hasRelationship(AppraisalContext context) {
        return context.targetSchema() != null
               || (context.partnerStanding() != null && context.partnerStanding().evidencedTrust() != null);
    }

    @Override
    public AppraisalResult appraise(AppraisalContext context) {
        try {
            String response = invokeLlm(context);
            if (response == null) return AppraisalResult.empty();
            return parseResponse(response, context);
        } catch (Exception e) {
            LOG.log(Level.WARNING, "LLM appraisal failed, returning empty", e);
            return AppraisalResult.empty();
        }
    }

    private AppraisalResult parseResponse(String response, AppraisalContext context) throws Exception {
        var jsonStart = response.indexOf('{');
        var jsonEnd = response.lastIndexOf('}');
        if (jsonStart < 0 || jsonEnd <= jsonStart) {
            return AppraisalResult.empty();
        }
        var root = MAPPER.readTree(response.substring(jsonStart, jsonEnd + 1));

        String narrative = root.has("narrative") ? root.get("narrative").asText(null) : null;

        var dimsNode = root.path("dimensions");
        if (dimsNode.isMissingNode() || !dimsNode.isObject()) {
            return new AppraisalResult(List.of(), List.of(),
                    updateHabituation(context, null), narrative);
        }

        var dims = parseDimensions(dimsNode);
        var secResults = List.of(new SecResult("llm-appraisal", dims));

        String subjectId = context.situation().narrative();
        var emotions = EmotionMapper.mapEmotions(secResults, subjectId, clock.instant());
        var tendencies = EmotionMapper.mapTendencies(secResults);
        tendencies = applyTargets(tendencies, root.path("action_targets"));

        // An absent novelty is absent: the observation is counted, no novelty score is written (A6). It was
        // recorded as 1.0 here while EmotionMapper read the same absence as 0.0.
        var habituation = updateHabituation(context, dims.get(SecDimensions.NOVELTY));

        return new AppraisalResult(emotions, tendencies, habituation, narrative, dims, parseOtherFortune(root.path("other_fortune")));
    }

    /** What the event means for somebody else; null unless the reply names a person and gives a number other than 0. */
    private static @Nullable OtherFortune parseOtherFortune(JsonNode node) {
        String person = node.path("person").asText("");
        double value = clamp(node.path("value").asDouble(0.0));
        if (!node.path("person").isTextual() || person.isBlank() || !(Math.abs(value) > 0.0)) {return null;}
        return new OtherFortune(person, value);
    }

    private static HabituationState updateHabituation(AppraisalContext context, @Nullable Double novelty) {
        var hash = normalizedHash(context.situation().narrative());
        var prior = context.habituation() != null ? context.habituation() : HabituationState.empty();
        return novelty != null ? prior.withObservation(hash, novelty) : prior.withObservation(hash);
    }

    private static final java.util.Set<String> STOP_WORDS = java.util.Set.of(
            "a", "an", "the", "is", "was", "were", "be", "been", "being",
            "to", "of", "in", "for", "on", "at", "by", "with", "from");

    static String normalizedHash(String text) {
        var tokens = text.toLowerCase().split("\\W+");
        var sorted = java.util.Arrays.stream(tokens)
                                     .filter(t -> !t.isEmpty() && !STOP_WORDS.contains(t))
                                     .sorted()
                                     .collect(java.util.stream.Collectors.joining(" "));
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            var hash   = digest.digest(sorted.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(hash).substring(0, 16);
        } catch (java.security.NoSuchAlgorithmException e) {
            return Integer.toHexString(sorted.hashCode());
        }
    }


    private static Map<String, Double> parseDimensions(JsonNode dimsNode) {
        var dims = new HashMap<String, Double>();
        dimsNode.fields().forEachRemaining(entry -> {
            if (entry.getValue().isNumber()) {
                dims.put(entry.getKey(), clamp(entry.getValue().asDouble()));
            }
        });
        return dims;
    }
private static List<ActionTendency> applyTargets(List<ActionTendency> tendencies, JsonNode targetsNode) {
    if (targetsNode == null || targetsNode.isMissingNode() || !targetsNode.isObject()) {
        return tendencies;
    }
    var targets = new HashMap<String, String>();
    targetsNode.fields().forEachRemaining(entry -> {
        if (entry.getValue().isTextual()) {
            targets.put(entry.getKey().toLowerCase(), entry.getValue().asText());
        }
    });
    if (targets.isEmpty()) return tendencies;
    return tendencies.stream().map(t -> {
        String key = t.readiness().name().toLowerCase();
        String target = targets.get(key);
        if (target != null && !target.isBlank() && t.target().isEmpty()) {
            return new ActionTendency(t.readiness(), t.intensity(), target);
        }
        return t;
    }).toList();
}


    private String invokeLlm(AppraisalContext context) {
        var pipeline = this.sessionPipeline;
        if (pipeline == null) return null;
        String userMessage = buildUserMessage(context);
        var session = pipeline.openSession("llm-appraisal-" + context.agentId(), AgentSessionInit.of(SYSTEM_PROMPT), ClearingPolicy.EVERY_CALL);
        var responseText = new StringBuilder();
        session.query(userMessage).subscribe().asStream()
            .filter(e -> e instanceof AgentEvent.TextDelta)
            .map(e -> ((AgentEvent.TextDelta) e).text())
            .forEach(responseText::append);
        return responseText.isEmpty() ? null : responseText.toString();
    }

    /** Two decimals in the root locale: the model's own values sit on a 0.05 grid (first real-model run). */
    private static String num(double v) {
        return String.format(java.util.Locale.ROOT, "%.2f", v);
    }

    /**
     * The user message. Reproducible: every list or map-driven block is printed in key order (drives by
     * name, personality facets by name) and every number to two decimals in the root locale, so the same
     * state gives a byte-identical prompt in every JVM (first real-model run, finding 2: drives printed in
     * hash order with 17 digits defeated replay and provider-side caching, and differed between runs).
     *
     * <p>Personality reaches the appraisal as description only: the disposition axes and the facets,
     * which the model reads as appraisal tendencies. The appraisal weights are not restated as
     * instructions here; the "Appraisal biases" block that did so was computed from the same facets the
     * prompt already lists, a duplicate within one process (report
     * {@code 2026-11-29-where-personality-and-relationship-act.md}, Q1). The reaction size is applied once,
     * after the mapping, by {@link ReactivityGain} (rationale §2.8).
     */
    static String buildUserMessage(AppraisalContext context) {
        var sb = new StringBuilder();

        sb.append("Drives:\n");
        var drives = new java.util.ArrayList<>(context.drives());
        drives.sort(java.util.Comparator.comparing(Drive::name));
        for (var drive : drives) {
            sb.append("- ").append(drive.name()).append(": ").append(num(drive.intensity())).append("\n");
        }

        sb.append("\nSituation:\n").append(context.situation().narrative());

        if (context.currentMood() != null) {
            var m = context.currentMood();
            sb.append("\n\nCurrent mood (background — appraise the situation itself, not this mood):")
              .append("\npleasure=").append(num(m.pleasure()))
              .append(", arousal=").append(num(m.arousal()))
              .append(", dominance=").append(num(m.dominance()));
        }

        if (context.dispositionAxes() != null) {
            var d = context.dispositionAxes();
            sb.append("\n\nDisposition:");
            if (d.socialOrient() != null) {sb.append("\n- Social orientation: ").append(d.socialOrient());}
            if (d.ruleFollowing() != null) {sb.append("\n- Rule following: ").append(d.ruleFollowing());}
            if (d.riskAppetite() != null) {sb.append("\n- Risk appetite: ").append(d.riskAppetite());}
            if (d.autonomy() != null) {sb.append("\n- Autonomy: ").append(d.autonomy());}
            if (d.conflictMode() != null) {sb.append("\n- Conflict mode: ").append(d.conflictMode());}
        }

        appendRelationship(sb, context);

        if (context.personalityFacets() != null && !context.personalityFacets().isEmpty()) {
            var significant = context.personalityFacets().stream()
                    .filter(f -> f.score() >= 0.5)
                    .sorted(java.util.Comparator.comparing(io.casehub.neocortex.cognitive.index.PersonalityFacet::facet))
                    .toList();
            if (!significant.isEmpty()) {
                sb.append("\n\nPersonality traits:");
                for (var f : significant) {
                    sb.append("\n- ").append(f.facet())
                      .append(" (").append(num(f.score())).append(")");
                    if (describesTheTrait(f.origin())) {
                        sb.append(": ").append(f.origin().strip());
                    }
                }
            }
        }

        if (context.situationalMode() != null && context.situationalMode().hasActiveMode()) {
            var sm = context.situationalMode();
            sb.append("\n\nSituational mode:");
            if (sm.affectiveMode() != null) {
                sb.append("\n- Affective: ").append(sm.affectiveMode())
                  .append(" (intensity ").append(num(sm.affectiveIntensity())).append(")");
            }
            if (sm.socialMode() != null) {
                sb.append("\n- Social: ").append(sm.socialMode())
                  .append(" (intensity ").append(num(sm.socialIntensity())).append(")");
            }
        }

        if (context.interactionContext() != null && !context.interactionContext().isBlank()) {
            sb.append("\n\nHow the exchange with this person has gone so far:\n").append(context.interactionContext());
        }

        if (context.standingContext() != null && !context.standingContext().isBlank()) {
            sb.append("\n\nWhat this person was already carrying into this moment:\n").append(context.standingContext());
        }

        return sb.toString();
    }

    /**
     * The relationship with the interaction partner, in graded terms (fix of first real-model run finding 6;
     * report Q2), in the wording measured to carry relationship history into the appraisal of an act
     * (report {@code 2026-11-29-where-personality-and-relationship-act.md}, "Follow-up: which wording carries
     * relationship history"; one small model, n = 5 per cell):
     * <ul>
     *   <li>trust on the signed scale the relational schema holds ({@code 2 × trust − 1}), followed by the
     *       user-model band wording ({@link io.casehub.neocortex.cognition.prompt.UserModelPromptSection#describeTrust},
     *       bands at the stage cut points, read from trust on [0, 1]);</li>
     *   <li>an unrecovered betrayal named as what happened: the last bad exchange came from trust above the
     *       prior and trust is still below what it was ({@link io.casehub.neocortex.cognition.usermodel.RelationalTrust#recovered});</li>
     *   <li>intimacy, utility and the schema's description as before.</li>
     * </ul>
     * How well the other is known and how warmly held is not shown here (it is shown to the actor by the
     * user-model section): measured, that line lifted the appraised value of a repair act from a partner who
     * had betrayed the character back to about the level of no relationship block (0.52 with it against 0.34
     * without, no block 0.62). The category word of the relational schema's role ("threat", "ally", ...) is
     * not shown: it is sticky (it changes only at distant trust thresholds) and, measured, added a negative
     * reading of good and neutral acts beyond what the numbers said and doubled the between-trial noise. No
     * new thresholds; description only.
     */
    /**
     * Whether a facet's origin describes the trait. An origin that is only a provenance tag (one word, such
     * as "eidos") says where the score came from, not what the trait is like, and is not printed; nor is a
     * blank one. A description has more than one word (the situational marker, a grounding phrase).
     */
    static boolean describesTheTrait(@org.jspecify.annotations.Nullable String origin) {
        return origin != null && !origin.isBlank() && origin.strip().contains(" ");
    }

    private static void appendRelationship(StringBuilder sb, AppraisalContext context) {
        if (!hasRelationship(context)) {return;}
        var rel = context.targetSchema();
        var standing = context.partnerStanding();
        String who = rel != null ? rel.targetId() : standing.partnerId();
        sb.append("\n\nRelationship with ").append(who).append(":");
        var trust = standing != null ? standing.evidencedTrust() : null;
        if (trust != null) {
            sb.append("\n- Trust: ").append(num(trust.signed())).append(". ")
              .append(describeTrust(who, trust.value(), trust.recovered()));
        } else if (rel != null) {
            double t = (rel.trust() + 1.0) / 2.0;
            sb.append("\n- Trust: ").append(num(rel.trust())).append(". ").append(describeTrust(who, t, true));
        }
        if (rel != null) {
            sb.append("\n- Intimacy: ").append(num(rel.intimacy()));
            sb.append("\n- Utility: ").append(num(rel.utility()));
            if (rel.description() != null) {
                sb.append("\n- ").append(rel.description());
            }
        }
    }

    /**
     * The trust band in the user-model wording and, after a betrayal not yet recovered from, that sentence in
     * the measured form: "You trusted X until they betrayed you, and that trust has not come back." The
     * user-model section's "let you down" form did not lower the appraised value of a repair act at n = 5.
     */
    static String describeTrust(String who, double t, boolean recovered) {
        String level = io.casehub.neocortex.cognition.prompt.UserModelPromptSection.describeTrust(who, t, true);
        if (!recovered) {
            level += " You trusted " + who + " until they betrayed you, and that trust has not come back.";
        }
        return level;
    }

    private static double clamp(double v) {
        return Math.max(-1.0, Math.min(1.0, v));
    }
}
