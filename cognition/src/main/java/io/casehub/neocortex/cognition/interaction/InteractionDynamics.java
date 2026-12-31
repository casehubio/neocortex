package io.casehub.neocortex.cognition.interaction;

import io.casehub.neocortex.cognition.appraisal.AppraisalResult;
import io.casehub.neocortex.cognition.appraisal.FortunesOfOthers;
import io.casehub.neocortex.cognition.appraisal.SecDimensions;
import io.casehub.neocortex.cognition.core.CognitiveResourcePool;
import io.casehub.neocortex.cognition.drive.CuriosityChannel;
import io.casehub.neocortex.cognition.journal.CognitiveEntry;
import io.casehub.neocortex.cognition.journal.CognitiveJournal;
import io.casehub.neocortex.cognition.journal.EventRef;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionType;
import io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults;
import io.casehub.neocortex.cognitive.index.PersonalityFacet;
import io.casehub.neocortex.cognitive.index.RelationalSchema;
import io.casehub.neocortex.memory.relationship.QualitySignal;
import org.jspecify.annotations.Nullable;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.ToDoubleBiFunction;

/**
 * What builds up over an interaction: a bounded history per (agent, partner), sensitisation that
 * runs alongside habituation, accumulating irritation (per partner and general), patience that is
 * drawn down and restored, tangents, the agent's own repetition, boredom, and the shape of the
 * recent exchanges.
 *
 * <p>The rules and their sources are set out in
 * {@code docs/research/2026-11-28-temporal-dynamics-rationale.md}. In brief:
 * <ul>
 *   <li>Dual-process theory (Groves &amp; Thompson 1970): a provoking stimulus from another
 *       agent recruits a state process (sensitisation) that raises the response, while a neutral
 *       background stimulus only habituates. Both decay with time away.</li>
 *   <li>Frustration–aggression (Berkowitz 1989), the General Aggression Model (Anderson &amp;
 *       Bushman 2002) and excitation transfer (Zillmann): repeated obstruction and unwanted
 *       demands accumulate in a leaky integrator; residual arousal carries into the next
 *       provocation and, more weakly, onto others.</li>
 *   <li>Patience is a stock drawn down by repeated asks, tangents (Grice's maxim of relation),
 *       being ignored after answering and interruption, and restored by fair, relevant turns.</li>
 *   <li>Boredom (Eastwood et al. 2012) follows sustained low novelty and low relevance.</li>
 * </ul>
 * Every magnitude is a design choice; see {@link InteractionDynamicsConfig} and the constants below.
 *
 * <p>All state is per agent and tenant, read through the injected {@link Clock}, and evicted when idle.
 */
public final class InteractionDynamics {

    /** Mood standing-bias source name. */
    public static final String MOOD_BIAS_SOURCE = "interaction-irritation";

    // --- provocation composition (design choices) ---
    static final double REQUEST_REPEAT_PROVOCATION   = 0.25;
    static final double ANSWERED_PROVOCATION         = 0.15;
    static final double TANGENT_PROVOCATION          = 0.10;
    static final double INTERRUPTION_PROVOCATION     = 0.25;
    static final double IMPATIENCE_PROVOCATION_BOOST = 0.5;
    // --- personality (design choices; direction from the PID-5 facet definitions) ---
    static final double HOSTILITY_GAIN  = 1.2;
    static final double LABILITY_GAIN   = 0.8;
    static final double REAPPRAISAL_GAIN = 0.4;
    static final double HOSTILITY_LEAK  = 0.8;
    static final double LABILITY_LEAK   = 0.4;
    static final double REAPPRAISAL_LEAK = 0.4;
    // --- relationship slack (design choices; direction from relationship-enhancing attribution) ---
    static final double TRUST_SLACK    = 0.6;
    static final double INTIMACY_SLACK = 0.3;
    static final double BALANCE_SLACK  = 0.4;
    // --- curiosity and tangents (design choices) ---
    static final double SPECIFIC_TANGENT_MULTIPLIER  = 1.3;
    static final double DIVERSIVE_TANGENT_MULTIPLIER = 0.0;
    static final double INTEREST_TANGENT_MULTIPLIER  = -0.3;
    static final double URGENCY_TANGENT_BOOST        = 0.5;
    /** Depletion's share in drawing patience faster. */
    static final double DEPLETION_PATIENCE_GAIN = 0.6;
    /**
     * Exponent on the remaining headroom in the irritation update {@code I += g·p·(1 − I)^k}.
     * Design choice: {@code k = 2} leaves a single provocation's effect unchanged and slows the
     * approach to the ceiling (with one moderate insult a minute and the 30-minute time
     * constant irritation settles near 0.7 instead of 0.95).
     */
    static final double IRRITATION_HEADROOM_EXPONENT = 2.0;
    /**
     * Largest share of the remaining patience one turn can take. Design choice: even the most
     * trying turn leaves a tenth of what patience was left.
     */
    static final double MAX_PATIENCE_SHARE = 0.9;
    /** Below this patience a moderately irritated agent is already short-tempered. */
    static final double LOW_PATIENCE = 0.2;

    private static final Set<EmotionType> NEGATIVE = EnumSet.of(
            EmotionType.ANGER, EmotionType.REPROACH, EmotionType.HATE, EmotionType.RESENTMENT,
            EmotionType.FEAR, EmotionType.FEARS_CONFIRMED, EmotionType.DISTRESS, EmotionType.SHAME,
            EmotionType.REMORSE, EmotionType.DISAPPOINTMENT);
    private static final Set<EmotionType> POSITIVE = EnumSet.of(
            EmotionType.JOY, EmotionType.HOPE, EmotionType.INTEREST, EmotionType.SATISFACTION,
            EmotionType.RELIEF, EmotionType.PRIDE, EmotionType.ADMIRATION, EmotionType.GRATITUDE,
            EmotionType.GRATIFICATION, EmotionType.HAPPY_FOR, EmotionType.LOVE);
    /** The anger family: emotions about another's blameworthy doing. */
    public static final Set<EmotionType> ANGER_FAMILY = EnumSet.of(
            EmotionType.ANGER, EmotionType.REPROACH, EmotionType.HATE, EmotionType.RESENTMENT);

    /** Trust, closeness and history-balance of a partner as the agent sees them. */
    public record Standing(double trust, double intimacy, double balance) {
        public static final Standing NEUTRAL = new Standing(0.0, 0.0, 0.0);
    }

    @FunctionalInterface
    public interface StandingSource {
        @Nullable Standing standing(String agentId, String partnerId, String tenantId);
    }

    @FunctionalInterface
    public interface RelationshipSink {
        void record(String agentId, String partnerId, String tenantId, QualitySignal quality, String description);
    }

    /**
     * What is known about a partner turn before it is appraised: its features and the state it meets.
     */
    public record Assessment(String agentId, String tenantId, String partnerId, Instant at,
                             String normalizedText, ExchangeAct act, boolean opensExchange,
                             double repeatSimilarity, int timesAsked, int timesAnswered, boolean alreadyAnswered,
                             double relevance, boolean offTopic, int tangentRun, double tangentMultiplier,
                             boolean interrupted, int sameActRun,
                             double partnerIrritation, double generalIrritability, double effectiveIrritation,
                             double patience, double sensitisation, double depletion,
                             double personalityGain, double slack, double boredom) {
        public double impatience() {return 1.0 - patience;}
    }

    /** The provocation a turn carries once its appraisal is known. */
    public record Provocation(double aversiveness, double agentCaused, double provocation, double sensitisingWeight) {}

    private final InteractionDynamicsConfig config;
    private final Clock clock;
    private final TextSimilarity similarity;
    private final ConcurrentHashMap<String, Ledger> ledgers = new ConcurrentHashMap<>();

    private volatile @Nullable EffectiveCognitiveDefaults effectiveDefaults;
    private volatile @Nullable CognitiveResourcePool resourcePool;
    private volatile @Nullable MoodOrchestrator moodOrchestrator;
    private volatile @Nullable Function<String, @Nullable CuriosityChannel> curiosity;
    private volatile @Nullable StandingSource standingSource;
    private volatile @Nullable RelationshipSink relationshipSink;
    private volatile Supplier<CognitiveJournal> journal = () -> CognitiveJournal.NOOP;

    public InteractionDynamics(InteractionDynamicsConfig config, Clock clock) {
        this(config, clock, null);
    }

    /**
     * @param semanticSimilarity optional similarity of two normalised texts in [0,1] (for example
     *                           cosine similarity of embeddings); lexical shingle overlap is used without it
     */
    public InteractionDynamics(InteractionDynamicsConfig config, Clock clock,
                               @Nullable ToDoubleBiFunction<String, String> semanticSimilarity) {
        this.config = config;
        this.clock = clock;
        this.similarity = new TextSimilarity(semanticSimilarity);
    }

    public InteractionDynamicsConfig config() {return config;}

    public Clock clock() {return clock;}

    // --- collaborators (all optional) ---

    public void setEffectiveDefaults(@Nullable EffectiveCognitiveDefaults defaults) {this.effectiveDefaults = defaults;}

    public void setResourcePool(@Nullable CognitiveResourcePool pool) {this.resourcePool = pool;}

    public void setMoodOrchestrator(@Nullable MoodOrchestrator mood) {this.moodOrchestrator = mood;}

    /** The agent's current curiosity channel, by agent id. */
    public void setCuriosity(@Nullable Function<String, @Nullable CuriosityChannel> curiosity) {this.curiosity = curiosity;}

    public void setStandingSource(@Nullable StandingSource source) {this.standingSource = source;}

    public void setRelationshipSink(@Nullable RelationshipSink sink) {this.relationshipSink = sink;}

    public void setJournal(Supplier<CognitiveJournal> journal) {this.journal = journal;}

    // --- host-reported events ---

    /** The partner interrupted the agent. Counted against patience on the partner's next turn. */
    public void noteInterruption(String agentId, String tenantId, String partnerId) {
        var ledger = ledger(agentId, tenantId);
        synchronized (ledger) {
            ledger.partner(partnerId).pendingInterruption = true;
            ledger.lastActive = clock.instant();
        }
    }

    /** What the agent is trying to get done with this partner, used to judge tangents. */
    public void setConversationTopic(String agentId, String tenantId, String partnerId, @Nullable String topic) {
        var ledger = ledger(agentId, tenantId);
        synchronized (ledger) {
            ledger.partner(partnerId).topicTokens = topic == null ? Set.of()
                    : TextSimilarity.stemmedTopic(TextSimilarity.contentTokens(TextSimilarity.normalize(topic)));
        }
    }

    // --- the partner's turn: assess, then commit after appraisal ---

    public Assessment assess(String agentId, String tenantId, String partnerId, String rawText,
                             @Nullable RelationalSchema schema, Collection<String> concernTexts,
                             Map<String, Double> salience, double priorUrgency) {
        var now = clock.instant();
        var norm = TextSimilarity.normalize(rawText);
        var act = ExchangeClassifier.classify(rawText);
        var ledger = ledger(agentId, tenantId);
        synchronized (ledger) {
            var ps = ledger.partner(partnerId);
            double repeatSim = 0.0;
            int asked = 1;
            int answered = 0;
            int run = 1;
            boolean runOpen = true;
            double sensitisation = 0.0;
            ExchangeRecord lastAny = ps.history.peekLast();
            var reversed = new ArrayList<>(ps.history);
            java.util.Collections.reverse(reversed);
            int consecutiveTangents = 0;
            boolean tangentRunOpen = true;
            for (var r : reversed) {
                if (r.speaker() != Speaker.PARTNER) {continue;}
                double sim = similarity.similarity(r.normalizedText(), norm);
                repeatSim = Math.max(repeatSim, sim);
                if (act == ExchangeAct.REQUEST && r.act() == ExchangeAct.REQUEST && sim >= config.repeatThreshold()) {
                    asked++;
                    if (r.answered()) {answered++;}
                }
                if (runOpen && sim >= config.repeatThreshold()) {run++;} else {runOpen = false;}
                if (tangentRunOpen && r.offTopic()) {consecutiveTangents++;} else {tangentRunOpen = false;}
                sensitisation += r.provocation() * (0.5 + 0.5 * sim)
                                 * decayFactor(r.at(), now, config.sensitisationTimeConstant());
            }
            if (act != ExchangeAct.REQUEST) {asked = 0;}

            var topic = new HashSet<String>(ps.topicTokens);
            for (var c : concernTexts) {
                if (c != null) {topic.addAll(TextSimilarity.stemmedTopic(TextSimilarity.contentTokens(TextSimilarity.normalize(c))));}
            }
            double relevance = TextSimilarity.containment(TextSimilarity.contentTokens(norm), topic);
            double maxSalience = salience == null ? -1.0
                    : salience.values().stream().mapToDouble(Double::doubleValue).max().orElse(-1.0);
            if (maxSalience >= 0) {relevance = Math.max(relevance, Math.min(1.0, maxSalience));}
            // A repair (an apology) addresses the exchange itself, so it is not off the point: its tangent
            // provocation was already exempt (provocation 0 for a repair), and counting it toward the tangent
            // run and the patience cost contradicted that (A10). Design choice, consistent with the exemption.
            boolean offTopic = act != ExchangeAct.REPAIR && relevance >= 0 && relevance < config.offTopicRelevance();
            int tangentRun = offTopic ? 1 + consecutiveTangents : 0;

            double tangentMultiplier = tangentMultiplier(agentId, priorUrgency);

            var personality = personality(agentId, tenantId);
            double partnerIrr = decayed(ps.irritation, ps.irritationAt, now, scale(config.irritationTimeConstant(), personality.leak()));
            double general = decayed(ledger.general, ledger.generalAt, now, config.generalTimeConstant());
            double patience = recovered(ps.patience, ps.patienceAt, now, config.patienceTimeConstant());
            double effective = combine(partnerIrr, general);
            double depletion = depletion(agentId, tenantId);
            double slack = slack(agentId, partnerId, tenantId, schema);
            double boredom = decayed(ledger.boredom, ledger.boredomAt, now, config.boredomTimeConstant());
            boolean opens = lastAny == null || Duration.between(lastAny.at(), now).compareTo(config.exchangeGap()) >= 0;

            return new Assessment(agentId, tenantId, partnerId, now, norm, act, opens,
                                  repeatSim, asked, answered, answered > 0,
                                  relevance, offTopic, tangentRun, tangentMultiplier,
                                  ps.pendingInterruption, ps.history.isEmpty() ? 1 : run,
                                  partnerIrr, general, effective, patience, finite(sensitisation), depletion,
                                  personality.gain(), slack, boredom);
        }
    }

    /**
     * The provocation the turn carries, given how it was appraised. A turn is provoking when it
     * is aversive and someone caused it, when it repeats a demand, asks again what was answered,
     * leaves the point the agent minds, or interrupts. Low patience makes the same act more provoking.
     */
    public Provocation provocation(Assessment a, AppraisalResult appraisal) {
        double aversive = aversiveness(appraisal, a.partnerId());
        Double otherAgency = appraisal.secDimensions().get(SecDimensions.OTHER_AGENCY);
        double agentCaused = otherAgency != null ? clamp01(otherAgency) : 1.0;
        double p = aversive * agentCaused;
        if (a.act() == ExchangeAct.REQUEST) {p += REQUEST_REPEAT_PROVOCATION * Math.min(3, Math.max(0, a.timesAsked() - 1));}
        if (a.alreadyAnswered()) {p += ANSWERED_PROVOCATION;}
        if (a.offTopic() && a.tangentMultiplier() > 0) {
            p += TANGENT_PROVOCATION * Math.min(3, a.tangentRun()) * a.tangentMultiplier();
        }
        if (a.interrupted()) {p += INTERRUPTION_PROVOCATION;}
        if (a.act() == ExchangeAct.REPAIR) {p = 0.0;}
        p *= 1.0 + IMPATIENCE_PROVOCATION_BOOST * a.impatience();
        p = clamp01(p);
        // How far the act resists habituation. Its own provocation, and, for a provoking act,
        // the sensitisation the partner's earlier provocations have built (the state process
        // of dual-process theory adds to the response to strong stimuli, Groves & Thompson
        // 1970): w = 1 − (1 − p)(1 − σ·p), σ the bounded sensitisation state. A neutral act
        // (p = 0) habituates as before whatever the state. The form is a design choice.
        double sigma = 1.0 - Math.exp(-InteractionModulation.SENSITISATION_RATE * Math.max(0.0, a.sensitisation()));
        double w = clamp01(1.0 - (1.0 - p) * (1.0 - sigma * p));
        return new Provocation(aversive, agentCaused, p, w);
    }

    /**
     * Records the turn and updates every store. Called after the appraisal has been modulated.
     *
     * @return the pattern with this partner after the turn
     */
    public InteractionPattern commit(Assessment a, Provocation prov, AppraisalResult finalAppraisal,
                                     @Nullable EventRef eventRef) {
        var ledger = ledger(a.agentId(), a.tenantId());
        double valence = valence(finalAppraisal, a.partnerId());
        double positive = Math.max(0.0, valence);
        InteractionPattern pattern;
        boolean becameShortTempered;
        boolean repairedNow = false;
        synchronized (ledger) {
            var ps = ledger.partner(a.partnerId());
            var now = a.at();
            double irr = a.partnerIrritation();
            double gen = a.generalIrritability();
            double patience = a.patience();

            if (a.act() == ExchangeAct.REPAIR && (irr > 0.02 || patience < 0.98)) {
                irr *= 1.0 - config.repairRelease();
                gen *= 1.0 - config.repairGeneralRelease();
                patience += config.repairPatienceRestore() * (1.0 - patience);
                repairedNow = true;
            }

            double gain = config.irritationGain() * a.personalityGain()
                          * (1.0 + config.depletionIrritationGain() * a.depletion()) / a.slack();
            gain = Math.min(0.95, Math.max(0.0, gain));
            // Each provocation adds a share of the remaining headroom, and that share shrinks
            // with what has already built up ((1 − I)^2 rather than (1 − I)): the first few
            // provocations raise irritation much as before, later ones by less and less, so a
            // long run is still rising after fifty provocations and stays clear of the ceiling.
            // The exponent is a design choice.
            irr += gain * prov.provocation() * Math.pow(1.0 - irr, IRRITATION_HEADROOM_EXPONENT);
            gen += gain * config.spillFraction() * prov.provocation() * Math.pow(1.0 - gen, IRRITATION_HEADROOM_EXPONENT);
            if (positive > 0) {
                irr *= 1.0 - config.positiveDrain() * positive;
                gen *= 1.0 - 0.5 * config.positiveDrain() * positive;
            }

            double cost = 0.0;
            if (a.act() == ExchangeAct.REQUEST) {cost += config.repeatRequestCost() * Math.min(3, Math.max(0, a.timesAsked() - 1));}
            if (a.alreadyAnswered()) {cost += config.answeredRequestCost();}
            if (a.offTopic()) {cost += config.tangentCost() * Math.min(3, a.tangentRun()) * a.tangentMultiplier();}
            if (a.interrupted()) {cost += config.interruptionCost();}
            cost += config.aversiveCost() * prov.aversiveness() * prov.agentCaused();
            if (cost > 0) {
                // Each cost takes a share of the patience that is left, so patience approaches
                // zero with diminishing steps instead of being clamped there after a run of
                // provocations. Design choice.
                double scale = a.personalityGain() * (1.0 + DEPLETION_PATIENCE_GAIN * a.depletion()) / a.slack();
                patience -= Math.min(MAX_PATIENCE_SHARE, cost * scale) * patience;
            } else if (cost < 0) {
                patience -= cost;          // a welcome tangent restores a little
            }
            boolean fair = cost <= 0 && !a.offTopic() && a.timesAsked() <= 1 && valence >= 0
                           && a.act() != ExchangeAct.REPAIR && prov.provocation() < 0.1;
            if (fair) {
                patience += config.patienceRestore() * (1.0 + positive) * (1.0 - patience);
            }

            // Boredom follows the low-novelty, low-relevance signal (Eastwood et al. 2012).
            Double secNovelty = finalAppraisal.secDimensions().get(SecDimensions.NOVELTY);
            double novelty = secNovelty != null ? clamp01(secNovelty) : 1.0 - a.repeatSimilarity();
            double rel = a.relevance() >= 0 ? a.relevance() : 0.5;
            double b = (1.0 - novelty) * (1.0 - rel);
            if (a.offTopic() && a.tangentMultiplier() <= 0) {b *= 0.3;}
            double boredom = a.boredom() + config.boredomRate() * (b - a.boredom());

            irr = clamp01(finite(irr));
            gen = clamp01(finite(gen));
            patience = clamp01(finite(patience));

            ps.irritation = irr;
            ps.irritationAt = now;
            ps.patience = patience;
            ps.patienceAt = now;
            ps.pendingInterruption = false;
            ps.lastTangentsWelcome = a.offTopic() && a.tangentMultiplier() <= 0;
            ps.lastInterrupted = a.interrupted();
            ps.lastAversive = prov.aversiveness() * prov.agentCaused();
            ledger.general = gen;
            ledger.generalAt = now;
            ledger.boredom = clamp01(finite(boredom));
            ledger.boredomAt = now;
            ledger.lastActive = now;

            append(ps, new ExchangeRecord(now, Speaker.PARTNER, a.opensExchange(), a.act(), a.normalizedText(),
                                          a.repeatSimilarity(), a.timesAsked(), a.alreadyAnswered(), a.offTopic(),
                                          a.relevance(), false, valence, prov.provocation(),
                                          prov.sensitisingWeight(), 0.0));

            pattern = patternLocked(ledger, a.partnerId(), ps, now);
            becameShortTempered = pattern.shortTempered() && !ps.lastShortTempered;
            ps.lastShortTempered = pattern.shortTempered();
        }

        var sink = relationshipSink;
        if (sink != null) {
            try {
                if (repairedNow) {
                    sink.record(a.agentId(), a.partnerId(), a.tenantId(), QualitySignal.POSITIVE,
                                a.partnerId() + " apologised or conceded after a run of friction");
                }
                if (a.timesAsked() == 3) {
                    sink.record(a.agentId(), a.partnerId(), a.tenantId(), QualitySignal.NEGATIVE,
                                a.partnerId() + " made the same request a third time");
                }
                if (becameShortTempered) {
                    sink.record(a.agentId(), a.partnerId(), a.tenantId(), QualitySignal.NEGATIVE,
                                "patience with " + a.partnerId() + " ran out");
                }
            } catch (RuntimeException e) {
                System.getLogger(InteractionDynamics.class.getName())
                      .log(System.Logger.Level.DEBUG, "relationship signal not recorded", e);
            }
        }
        refreshMoodBias(a.agentId(), a.tenantId());
        if (eventRef != null) {
            journal.get().record(new CognitiveEntry.InteractionDynamicsUpdated(
                    a.tenantId(), a.agentId(), eventRef, a.at(), a.partnerId(),
                    pattern.effectiveIrritation(), pattern.patience(), pattern.trajectory().name(),
                    pattern.sameActRun(), pattern.shortTempered()));
        }
        return pattern;
    }

    // --- the agent's own turn ---

    /**
     * What the agent has already said to this partner that matches {@code draft}, without
     * recording anything. Use before the agent speaks.
     */
    public OwnRepetition ownRepetition(String agentId, String tenantId, String partnerId, String draft) {
        var ledger = ledgers.get(key(agentId, tenantId));
        if (ledger == null) {return OwnRepetition.none(partnerId);}
        synchronized (ledger) {
            var ps = ledger.partners.get(partnerId);
            if (ps == null) {return OwnRepetition.none(partnerId);}
            return ownRepetitionLocked(partnerId, ps, TextSimilarity.normalize(draft), clock.instant());
        }
    }

    /**
     * Records something the agent said to the partner. Requests the partner made since the
     * agent last spoke count as answered.
     *
     * @return the repetition state the utterance met (before it was recorded)
     */
    public OwnRepetition recordOwnTurn(String agentId, String tenantId, String partnerId, String text) {
        var now = clock.instant();
        var norm = TextSimilarity.normalize(text);
        var ledger = ledger(agentId, tenantId);
        synchronized (ledger) {
            var ps = ledger.partner(partnerId);
            var met = ownRepetitionLocked(partnerId, ps, norm, now);
            // Requests since the agent last spoke are now answered.
            var updated = new ArrayDeque<ExchangeRecord>(ps.history.size());
            var list = new ArrayList<>(ps.history);
            int lastSelf = -1;
            for (int i = 0; i < list.size(); i++) {if (list.get(i).speaker() == Speaker.SELF) {lastSelf = i;}}
            for (int i = 0; i < list.size(); i++) {
                var r = list.get(i);
                updated.add(i > lastSelf && r.speaker() == Speaker.PARTNER && r.act() == ExchangeAct.REQUEST
                            ? r.withAnswered() : r);
            }
            ps.history.clear();
            ps.history.addAll(updated);

            double partnerIrr = decayed(ps.irritation, ps.irritationAt, now,
                                        scale(config.irritationTimeConstant(), personality(agentId, tenantId).leak()));
            double general = decayed(ledger.general, ledger.generalAt, now, config.generalTimeConstant());
            double sharpness = combine(partnerIrr, general);
            double maxSim = 0.0;
            for (var r : ps.history) {
                if (r.speaker() == Speaker.SELF) {maxSim = Math.max(maxSim, similarity.similarity(r.normalizedText(), norm));}
            }
            var last = ps.history.peekLast();
            boolean opens = last == null || Duration.between(last.at(), now).compareTo(config.exchangeGap()) >= 0;
            append(ps, new ExchangeRecord(now, Speaker.SELF, opens, ExchangeClassifier.classify(text), norm,
                                          maxSim, 0, false, false, -1.0, false, 0.0, 0.0, 0.0, sharpness));
            if (maxSim >= config.repeatThreshold()) {
                double b = decayed(ledger.boredom, ledger.boredomAt, now, config.boredomTimeConstant());
                ledger.boredom = clamp01(b + config.boredomRate() * 0.5 * (1.0 - b));
                ledger.boredomAt = now;
            }
            ledger.lastActive = now;
            return met;
        }
    }

    private OwnRepetition ownRepetitionLocked(String partnerId, PartnerState ps, String norm, Instant now) {
        double weight = 0.0;
        int count = 0;
        String excerpt = null;
        for (var r : ps.history) {
            if (r.speaker() != Speaker.SELF) {continue;}
            if (similarity.similarity(r.normalizedText(), norm) >= config.repeatThreshold()) {
                count++;
                weight += Math.pow(0.5, (double) Math.max(0, Duration.between(r.at(), now).toMillis())
                                        / config.ownRepetitionHalfLife().toMillis());
                excerpt = r.normalizedText();
            }
        }
        if (count == 0) {return OwnRepetition.none(partnerId);}
        double reluctance = clamp01(1.0 - Math.exp(-0.5 * weight));
        if (excerpt != null && excerpt.length() > 60) {excerpt = excerpt.substring(0, 57) + "...";}
        return new OwnRepetition(partnerId, count, reluctance, excerpt);
    }

    /**
     * The repetition the agent's most recent utterance to each partner carries: what it has said
     * there more than once, and how reluctant it is to say it again.
     */
    public List<OwnRepetition> ownRepetitions(String agentId, String tenantId) {
        var ledger = ledgers.get(key(agentId, tenantId));
        if (ledger == null) {return List.of();}
        synchronized (ledger) {
            var out = new ArrayList<OwnRepetition>();
            var now = clock.instant();
            for (var e : ledger.partners.entrySet()) {
                ExchangeRecord lastSelf = null;
                for (var r : e.getValue().history) {if (r.speaker() == Speaker.SELF) {lastSelf = r;}}
                if (lastSelf == null) {continue;}
                var rep = ownRepetitionLocked(e.getKey(), e.getValue(), lastSelf.normalizedText(), now);
                if (rep.timesSaid() >= 2) {out.add(rep);}
            }
            return out;
        }
    }

    // --- readers ---

    public Optional<InteractionPattern> pattern(String agentId, String tenantId, String partnerId) {
        var ledger = ledgers.get(key(agentId, tenantId));
        if (ledger == null) {return Optional.empty();}
        synchronized (ledger) {
            var ps = ledger.partners.get(partnerId);
            if (ps == null) {
                // A partner never met still meets the agent's general irritability.
                double general = decayed(ledger.general, ledger.generalAt, clock.instant(), config.generalTimeConstant());
                return Optional.of(new InteractionPattern(partnerId, 0.0, general, combine(0.0, general), 1.0, 0.0,
                                                          0, 0, 0, 0, Trajectory.INSUFFICIENT, false, false,
                                                          false, false, 0, null));
            }
            return Optional.of(patternLocked(ledger, partnerId, ps, clock.instant()));
        }
    }

    public List<InteractionPattern> patterns(String agentId, String tenantId) {
        var ledger = ledgers.get(key(agentId, tenantId));
        if (ledger == null) {return List.of();}
        synchronized (ledger) {
            var now = clock.instant();
            var out = new ArrayList<InteractionPattern>();
            for (var e : ledger.partners.entrySet()) {out.add(patternLocked(ledger, e.getKey(), e.getValue(), now));}
            return out;
        }
    }

    /** The bounded history with one partner, oldest first. */
    public List<ExchangeRecord> history(String agentId, String tenantId, String partnerId) {
        var ledger = ledgers.get(key(agentId, tenantId));
        if (ledger == null) {return List.of();}
        synchronized (ledger) {
            var ps = ledger.partners.get(partnerId);
            return ps == null ? List.of() : List.copyOf(ps.history);
        }
    }

    /**
     * The agent's whole interaction state as plain values, or null when it has none. Together
     * with {@link #restore} this is a save point: restoring it into this or another instance
     * with the same clock reading gives the same behaviour from there on.
     */
    public @Nullable InteractionSnapshot snapshot(String agentId, String tenantId) {
        var ledger = ledgers.get(key(agentId, tenantId));
        if (ledger == null) {return null;}
        synchronized (ledger) {
            var partners = new LinkedHashMap<String, InteractionSnapshot.Partner>();
            ledger.partners.forEach((id, ps) -> partners.put(id, new InteractionSnapshot.Partner(
                    List.copyOf(ps.history), ps.irritation, ps.irritationAt, ps.patience, ps.patienceAt,
                    ps.topicTokens, ps.pendingInterruption, ps.lastShortTempered, ps.lastTangentsWelcome,
                    ps.lastInterrupted, ps.lastAversive)));
            return new InteractionSnapshot(agentId, tenantId, ledger.general, ledger.generalAt, ledger.boredom,
                                           ledger.boredomAt, ledger.lastActive, partners);
        }
    }

    /** Replaces the agent's interaction state with a saved one. */
    public void restore(InteractionSnapshot snapshot) {
        var ledger = new Ledger(snapshot.agentId(), snapshot.tenantId(), snapshot.lastActive());
        ledger.general = snapshot.generalIrritability();
        ledger.generalAt = snapshot.generalAt();
        ledger.boredom = snapshot.boredom();
        ledger.boredomAt = snapshot.boredomAt();
        snapshot.partners().forEach((id, saved) -> {
            var ps = ledger.partner(id);
            ps.history.addAll(saved.history());
            ps.irritation = saved.irritation();
            ps.irritationAt = saved.irritationAt();
            ps.patience = saved.patience();
            ps.patienceAt = saved.patienceAt();
            ps.topicTokens = saved.topicTokens();
            ps.pendingInterruption = saved.pendingInterruption();
            ps.lastShortTempered = saved.lastShortTempered();
            ps.lastTangentsWelcome = saved.lastTangentsWelcome();
            ps.lastInterrupted = saved.lastInterrupted();
            ps.lastAversive = saved.lastAversive();
        });
        ledgers.put(key(snapshot.agentId(), snapshot.tenantId()), ledger);
    }

    /** Removes everything held for the agent. Other agents are untouched. */
    public void forget(String agentId, String tenantId) {
        ledgers.remove(key(agentId, tenantId));
    }

    public double generalIrritability(String agentId, String tenantId) {
        var ledger = ledgers.get(key(agentId, tenantId));
        if (ledger == null) {return 0.0;}
        synchronized (ledger) {
            return decayed(ledger.general, ledger.generalAt, clock.instant(), config.generalTimeConstant());
        }
    }

    public double boredom(String agentId, String tenantId) {
        var ledger = ledgers.get(key(agentId, tenantId));
        if (ledger == null) {return 0.0;}
        synchronized (ledger) {
            return decayed(ledger.boredom, ledger.boredomAt, clock.instant(), config.boredomTimeConstant());
        }
    }

    /**
     * Effective irritation toward {@code partnerId} now (general irritability alone when the
     * partner is null or unknown). Regulation reads this as a load on its capacity.
     */
    public double temper(String agentId, String tenantId, @Nullable String partnerId) {
        if (partnerId == null) {return config.spillReach() * generalIrritability(agentId, tenantId);}
        return pattern(agentId, tenantId, partnerId).map(InteractionPattern::effectiveIrritation).orElse(0.0);
    }

    /**
     * CAPS situation inputs this partner's latest turn adds, on existing topology input nodes:
     * {@code controlled} for repeated demands, {@code neglect} for asking again what was
     * answered, {@code punishment} for aversive provocation, {@code perceived_responsiveness}
     * for repair, {@code goal_obstruction} for a run of unwelcome tangents,
     * {@code interrupted} for being cut off, and {@code monotony} for the agent's boredom.
     * The magnitudes are design choices.
     */
    public Map<String, Double> capsInputs(String agentId, String tenantId, @Nullable String partnerId) {
        if (partnerId == null) {return Map.of();}
        var ledger = ledgers.get(key(agentId, tenantId));
        if (ledger == null) {return Map.of();}
        synchronized (ledger) {
            var ps = ledger.partners.get(partnerId);
            if (ps == null) {return Map.of();}
            ExchangeRecord last = null;
            for (var r : ps.history) {if (r.speaker() == Speaker.PARTNER) {last = r;}}
            if (last == null) {return Map.of();}
            var p = patternLocked(ledger, partnerId, ps, clock.instant());
            var out = new LinkedHashMap<String, Double>();
            if (last.act() == ExchangeAct.REQUEST && last.timesAsked() >= 2) {
                out.put("controlled", clamp01(0.25 * (last.timesAsked() - 1) * (0.5 + 0.5 * (1.0 - p.patience()))));
            }
            if (last.alreadyAnswered()) {
                out.put("neglect", clamp01(0.2 + 0.3 * p.timesAnswered()));
            }
            if (ps.lastAversive > 0.2) {
                out.put("punishment", clamp01(0.5 * ps.lastAversive + 0.5 * p.effectiveIrritation()));
            }
            if (last.act() == ExchangeAct.REPAIR) {
                out.put("perceived_responsiveness", 0.6);
            }
            if (p.tangentRun() > 0 && !p.tangentsWelcome()) {
                // Each further turn off the point obstructs more, up to three; worse when patience is low.
                out.put("goal_obstruction",
                        clamp01(0.2 * Math.min(3, p.tangentRun()) * (1.0 + 0.5 * (1.0 - p.patience()))));
            }
            if (ps.lastInterrupted) {
                out.put("interrupted", 0.6);
            }
            double boredom = decayed(ledger.boredom, ledger.boredomAt, clock.instant(), config.boredomTimeConstant());
            if (boredom >= 0.2) {
                out.put("monotony", clamp01(boredom));
            }
            out.entrySet().removeIf(e -> e.getValue() < 0.05);
            return Map.copyOf(out);
        }
    }

    /**
     * Sets (or clears) the standing mood bias that persisting irritation exerts: the settling
     * point moves in the direction of anger in PAD space (ALMA: pleasure down, arousal up,
     * dominance up) in proportion to the strongest current irritation.
     */
    public void refreshMoodBias(String agentId, String tenantId) {
        var mood = moodOrchestrator;
        if (mood == null) {return;}
        double strongest = config.spillReach() * generalIrritability(agentId, tenantId);
        for (var p : patterns(agentId, tenantId)) {strongest = Math.max(strongest, p.effectiveIrritation());}
        if (strongest < 0.05) {
            mood.clearStandingBias(MOOD_BIAS_SOURCE, agentId, tenantId);
            return;
        }
        double s = config.moodBiasScale() * clamp01(strongest);
        mood.setStandingBias(MOOD_BIAS_SOURCE, agentId, tenantId, -0.51 * s, 0.59 * s, 0.25 * s);
    }

    /**
     * The agent ticked. A tick counts as activity, as it does for the tick participants: the agent's
     * irritation still sets its standing mood bias every tick, so it is not idle while it keeps ticking.
     * Holds nothing new for an agent with no ledger.
     */
    public void noteTick(String agentId, String tenantId) {
        var ledger = ledgers.get(key(agentId, tenantId));
        if (ledger == null) {return;}
        synchronized (ledger) {
            ledger.lastActive = clock.instant();
        }
    }

    public void evictIdle(Duration maxIdle) {
        var cutoff = clock.instant().minus(maxIdle);
        ledgers.entrySet().removeIf(e -> {
            synchronized (e.getValue()) {
                return e.getValue().lastActive.isBefore(cutoff);
            }
        });
    }

    /** Agents with state held, for tests and diagnostics. */
    public Set<String> heldAgents(String tenantId) {
        var out = new HashSet<String>();
        for (var l : ledgers.values()) {if (l.tenantId.equals(tenantId)) {out.add(l.agentId);}}
        return out;
    }

    // --- internals ---

    private InteractionPattern patternLocked(Ledger ledger, String partnerId, PartnerState ps, Instant now) {
        var personality = personality(ledger.agentId, ledger.tenantId);
        double irr = decayed(ps.irritation, ps.irritationAt, now, scale(config.irritationTimeConstant(), personality.leak()));
        double gen = decayed(ledger.general, ledger.generalAt, now, config.generalTimeConstant());
        double patience = recovered(ps.patience, ps.patienceAt, now, config.patienceTimeConstant());
        double effective = combine(irr, gen);
        double depletion = depletion(ledger.agentId, ledger.tenantId);
        double threshold = config.shortTemperThreshold() * (1.0 - config.depletionThresholdDrop() * depletion);
        boolean shortTempered = effective >= threshold || (patience <= LOW_PATIENCE && effective >= threshold / 2);

        var list = new ArrayList<>(ps.history);
        var partnerTurns = list.stream().filter(r -> r.speaker() == Speaker.PARTNER).toList();
        ExchangeRecord last = partnerTurns.isEmpty() ? null : partnerTurns.get(partnerTurns.size() - 1);

        double sensitisation = 0.0;
        for (var r : partnerTurns) {
            sensitisation += r.provocation() * decayFactor(r.at(), now, config.sensitisationTimeConstant());
        }

        int sameActRun = 0;
        int tangentRun = 0;
        if (last != null) {
            sameActRun = 1;
            for (int i = partnerTurns.size() - 2; i >= 0; i--) {
                if (similarity.similarity(partnerTurns.get(i).normalizedText(), last.normalizedText())
                    >= config.repeatThreshold()) {sameActRun++;} else {break;}
            }
            for (int i = partnerTurns.size() - 1; i >= 0 && partnerTurns.get(i).offTopic(); i--) {tangentRun++;}
        }
        int timesAsked = last != null && last.act() == ExchangeAct.REQUEST ? last.timesAsked() : 0;
        int timesAnswered = 0;
        if (timesAsked > 0) {
            // How many times the agent has replied to a copy of the latest request: each of its
            // turns that follows an unanswered copy counts once.
            boolean pending = false;
            for (var r : list) {
                if (r.speaker() == Speaker.PARTNER && r.act() == ExchangeAct.REQUEST
                    && similarity.similarity(r.normalizedText(), last.normalizedText()) >= config.repeatThreshold()) {
                    pending = true;
                } else if (r.speaker() == Speaker.SELF && pending) {
                    timesAnswered++;
                    pending = false;
                }
            }
        }

        boolean reciprocity = false;
        if (last != null && last.provocation() >= 0.3) {
            int idx = list.indexOf(last);
            if (idx > 0 && list.get(idx - 1).speaker() == Speaker.SELF && list.get(idx - 1).sharpness() >= 0.3) {
                reciprocity = true;
            }
        }
        boolean repaired = last != null && last.act() == ExchangeAct.REPAIR;

        return new InteractionPattern(partnerId, irr, gen, effective, patience, finite(sensitisation),
                                      timesAsked, timesAnswered, sameActRun, tangentRun,
                                      trajectory(partnerTurns), reciprocity, repaired, shortTempered,
                                      ps.lastTangentsWelcome, partnerTurns.size(),
                                      last != null ? last.act() : null);
    }

    /**
     * Shape of the provocation series over the last six partner turns: the least-squares slope
     * says escalating or de-escalating; frequent reversals of large steps say oscillating.
     */
    static Trajectory trajectory(List<ExchangeRecord> partnerTurns) {
        int n = Math.min(6, partnerTurns.size());
        if (n < 3) {return Trajectory.INSUFFICIENT;}
        double[] y = new double[n];
        for (int i = 0; i < n; i++) {y[i] = partnerTurns.get(partnerTurns.size() - n + i).provocation();}
        int reversals = 0;
        for (int i = 2; i < n; i++) {
            double d1 = y[i - 1] - y[i - 2];
            double d2 = y[i] - y[i - 1];
            if (Math.abs(d1) > 0.15 && Math.abs(d2) > 0.15 && Math.signum(d1) != Math.signum(d2)) {reversals++;}
        }
        if (n >= 4 && reversals >= 2) {return Trajectory.OSCILLATING;}
        double meanX = (n - 1) / 2.0;
        double meanY = 0;
        for (double v : y) {meanY += v;}
        meanY /= n;
        double num = 0;
        double den = 0;
        for (int i = 0; i < n; i++) {
            num += (i - meanX) * (y[i] - meanY);
            den += (i - meanX) * (i - meanX);
        }
        double slope = den == 0 ? 0 : num / den;
        if (slope > 0.04) {return Trajectory.ESCALATING;}
        if (slope < -0.04) {return Trajectory.DE_ESCALATING;}
        return Trajectory.STEADY;
    }

    private void append(PartnerState ps, ExchangeRecord record) {
        ps.history.addLast(record);
        while (ps.history.size() > config.historySize()) {ps.history.removeFirst();}
    }

    private double tangentMultiplier(String agentId, double priorUrgency) {
        double mult = 1.0;
        var source = curiosity;
        CuriosityChannel ch = null;
        if (source != null) {
            try {
                ch = source.apply(agentId);
            } catch (RuntimeException ignored) {
                ch = null;
            }
        }
        if (ch != null) {
            if (ch.focus() == CuriosityChannel.FocusType.SPECIFIC) {
                mult = SPECIFIC_TANGENT_MULTIPLIER;
            } else {
                mult = ch.hedonic() == CuriosityChannel.HedonicType.I_TYPE
                       ? INTEREST_TANGENT_MULTIPLIER : DIVERSIVE_TANGENT_MULTIPLIER;
            }
        }
        if (mult > 0) {mult *= 1.0 + URGENCY_TANGENT_BOOST * clamp01(priorUrgency);}
        return mult;
    }

    record Personality(double gain, double leak) {}

    Personality personality(String agentId, String tenantId) {
        double hostility = 0.5;
        double lability = 0.5;
        double reappraisal = 0.5;
        var defaults = effectiveDefaults;
        if (defaults != null) {
            try {
                var d = defaults.forAgentOrDefaults(tenantId, agentId);
                if (d.personalityProfile() != null) {
                    for (var f : d.personalityProfile().facets()) {
                        if (PersonalityFacet.HOSTILITY.equals(f.facet())) {hostility = f.score();}
                        if (PersonalityFacet.EMOTIONAL_LABILITY.equals(f.facet())) {lability = f.score();}
                    }
                }
                var rd = d.regulationDefaults();
                if (rd != null) {reappraisal = clamp01(rd.reappraisalCapacity());}
            } catch (RuntimeException ignored) {
                // neutral personality
            }
        }
        double gain = 1.0 + HOSTILITY_GAIN * (hostility - 0.5) + LABILITY_GAIN * (lability - 0.5)
                      - REAPPRAISAL_GAIN * (reappraisal - 0.5);
        double leak = 1.0 + HOSTILITY_LEAK * (hostility - 0.5) - LABILITY_LEAK * (lability - 0.5)
                      - REAPPRAISAL_LEAK * (reappraisal - 0.5);
        return new Personality(Math.max(0.3, Math.min(2.5, gain)), Math.max(0.5, Math.min(2.0, leak)));
    }

    private double depletion(String agentId, String tenantId) {
        var pool = resourcePool;
        if (pool == null) {return 0.0;}
        try {
            return clamp01(finite(pool.currentDepletion(agentId, tenantId)));
        } catch (RuntimeException e) {
            return 0.0;
        }
    }

    private double slack(String agentId, String partnerId, String tenantId, @Nullable RelationalSchema schema) {
        double trust = schema != null ? schema.trust() : 0.0;
        double intimacy = schema != null ? schema.intimacy() : 0.0;
        double balance = 0.0;
        var source = standingSource;
        if (source != null) {
            try {
                var s = source.standing(agentId, partnerId, tenantId);
                if (s != null) {
                    if (schema == null) {
                        trust = s.trust();
                        intimacy = s.intimacy();
                    }
                    balance = s.balance();
                }
            } catch (RuntimeException ignored) {
                // neutral standing
            }
        }
        double slack = 1.0 + TRUST_SLACK * trust + INTIMACY_SLACK * intimacy + BALANCE_SLACK * balance;
        return Math.max(0.4, Math.min(2.5, finite(slack)));
    }

    /**
     * Intensity of the strongest negative emotion: how aversive the turn was. What the agent feels about the fortune
     * of somebody other than the partner is not held against the partner who told of it.
     */
    static double aversiveness(AppraisalResult appraisal, String partnerId) {
        double max = 0.0;
        for (CognitiveEmotion e : appraisal.emotions()) {
            if (FortunesOfOthers.aboutSomeoneElse(e, partnerId)) {continue;}
            if (NEGATIVE.contains(e.type())) {max = Math.max(max, e.intensity());}
        }
        Double c = appraisal.secDimensions().get(SecDimensions.CONDUCIVENESS);
        if (c != null && c < 0) {max = Math.max(max, Math.min(1.0, -c));}
        return clamp01(finite(max));
    }

    /**
     * Appraised valence of the turn for the agent: conduciveness when known, otherwise positive minus negative
     * intensity. A feeling about the fortune of somebody other than the partner does not count.
     */
    static double valence(AppraisalResult appraisal, String partnerId) {
        Double c = appraisal.secDimensions().get(SecDimensions.CONDUCIVENESS);
        if (c != null && Double.isFinite(c)) {return Math.max(-1.0, Math.min(1.0, c));}
        double pos = 0.0;
        double neg = 0.0;
        for (var e : appraisal.emotions()) {
            if (FortunesOfOthers.aboutSomeoneElse(e, partnerId)) {continue;}
            if (POSITIVE.contains(e.type())) {pos = Math.max(pos, e.intensity());}
            if (NEGATIVE.contains(e.type())) {neg = Math.max(neg, e.intensity());}
        }
        return Math.max(-1.0, Math.min(1.0, finite(pos - neg)));
    }

    double combine(double partner, double general) {
        return clamp01(1.0 - (1.0 - partner) * (1.0 - config.spillReach() * general));
    }

    private static double decayed(double value, @Nullable Instant from, Instant now, Duration tau) {
        if (from == null || value == 0.0) {return value;}
        return value * decayFactor(from, now, tau);
    }

    private static double recovered(double patience, @Nullable Instant from, Instant now, Duration tau) {
        if (from == null) {return patience;}
        return 1.0 - (1.0 - patience) * decayFactor(from, now, tau);
    }

    static double decayFactor(Instant from, Instant now, Duration tau) {
        long dt = Math.max(0L, Duration.between(from, now).toMillis());
        return Math.exp(-(double) dt / Math.max(1L, tau.toMillis()));
    }

    private static Duration scale(Duration d, double factor) {
        return Duration.ofMillis(Math.max(1L, Math.round(d.toMillis() * factor)));
    }

    static double clamp01(double v) {
        return Double.isFinite(v) ? Math.max(0.0, Math.min(1.0, v)) : 0.0;
    }

    private static double finite(double v) {
        return Double.isFinite(v) ? v : 0.0;
    }

    private Ledger ledger(String agentId, String tenantId) {
        return ledgers.computeIfAbsent(key(agentId, tenantId), k -> new Ledger(agentId, tenantId, clock.instant()));
    }

    private static String key(String agentId, String tenantId) {
        return agentId + "\u0000" + tenantId;
    }

    private static final class Ledger {
        final String agentId;
        final String tenantId;
        final Map<String, PartnerState> partners = new LinkedHashMap<>();
        double general;
        @Nullable Instant generalAt;
        double boredom;
        @Nullable Instant boredomAt;
        Instant lastActive;

        Ledger(String agentId, String tenantId, Instant now) {
            this.agentId = agentId;
            this.tenantId = tenantId;
            this.lastActive = now;
        }

        PartnerState partner(String partnerId) {
            return partners.computeIfAbsent(partnerId, p -> new PartnerState());
        }
    }

    private static final class PartnerState {
        final ArrayDeque<ExchangeRecord> history = new ArrayDeque<>();
        double irritation;
        @Nullable Instant irritationAt;
        double patience = 1.0;
        @Nullable Instant patienceAt;
        Set<String> topicTokens = Set.of();
        boolean pendingInterruption;
        boolean lastShortTempered;
        boolean lastTangentsWelcome;
        boolean lastInterrupted;
        double lastAversive;
    }
}
