package io.casehub.neocortex.cognition.mentalmodel;

import io.casehub.platform.agent.AgentEvent;
import io.casehub.platform.agent.AgentSessionInit;
import io.casehub.platform.agent.session.SessionPipeline;
import org.jspecify.annotations.Nullable;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MentalModelOrchestrator {

    private static final Logger LOG = Logger.getLogger(MentalModelOrchestrator.class.getName());

    private static final int MAX_BUFFER_SIZE = 50;

    private static final String SYSTEM_PROMPT = """
                                                You are analysing conversation signals to infer another person's mental state. \
                                                Given the current attributed beliefs, desires, and intentions, plus recent signals, \
                                                produce an updated BDI assessment.
                                                
                                                Respond with JSON only:
                                                {"beliefs":[{"key":"...","text":"...","confidence":0.8,"valence":"neutral"}],\
                                                "desires":[{"key":"...","text":"...","confidence":0.7,"valence":"cooperative"}],\
                                                "intentions":[{"key":"...","text":"...","confidence":0.5,"valence":"hostile"}]}
                                                
                                                valence classifies the entry's interpersonal direction: \
                                                "hostile" (harmful, deceptive, exploitative, aggressive, undermining), \
                                                "cooperative" (helpful, supportive, protective, collaborative, reconciling), \
                                                or "neutral" (observational, self-directed, ambiguous). \
                                                Only include NEW or CHANGED entries. Omit unchanged entries — they are preserved. \
                                                Only include entries with confidence >= 0.3.""";

    private final MentalModelMemory modelMemory;
    private final MentalModelConfig config;
    private final Clock clock;
    private final @Nullable SessionPipeline sessionPipeline;
    private final io.casehub.neocortex.cognitive.index.@Nullable CognitiveMemoryRetriever memoryRetriever;

    private final ConcurrentHashMap<String, SubjectMentalState> states = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, ReentrantLock> tickLocks = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, TheoryOfMindPosterior> tomPosteriors = new ConcurrentHashMap<>();


    public MentalModelOrchestrator(MentalModelMemory modelMemory,
                            MentalModelConfig config,
                            Clock clock,
                            @Nullable SessionPipeline sessionPipeline) {
        this(modelMemory, config, clock, sessionPipeline, null);
    }

    public MentalModelOrchestrator(MentalModelMemory modelMemory,
                            MentalModelConfig config,
                            Clock clock,
                            @Nullable SessionPipeline sessionPipeline,
                            io.casehub.neocortex.cognitive.index.@Nullable CognitiveMemoryRetriever memoryRetriever) {
        this.modelMemory = modelMemory;
        this.config = config;
        this.clock = clock;
        this.sessionPipeline = sessionPipeline;
        this.memoryRetriever = memoryRetriever;
    }


    public void record(MentalStateSignal signal,
                       String agentId, String subjectId, String tenantId) {
        var key = stateKey(agentId, subjectId, tenantId);
        var state = states.computeIfAbsent(key,
                k -> new SubjectMentalState(agentId, subjectId, tenantId, config.maxBufferSize(), clock));
        synchronized (state) {
            if (signal instanceof MentalStateSignal.VerbalCue vc) {
                extractHeuristic(state, vc);
            } else if (signal instanceof MentalStateSignal.SubThoughtCue stc) {
                extractSubThoughtHeuristic(state, stc);
            }
            state.appendSignal(signal.content());
            state.pendingSignals++;
            state.lastSignalTimestamp = clock.instant();
            state.lastActivityTimestamp = clock.instant();
        }
    }

    public MentalModelTick tick(String agentId, String subjectId, String tenantId) {
        var key = stateKey(agentId, subjectId, tenantId);
        var state = states.get(key);

        if (state == null) {
            var existing = modelMemory.lookup(agentId, subjectId, tenantId).orElse(null);
            if (existing != null) {
                state = states.computeIfAbsent(key,
                        k -> SubjectMentalState.fromSnapshot(existing, config.maxBufferSize(), clock));
            } else {
                return new MentalModelTick.Unchanged("no signals");
            }
        }

        final var finalState = state;
        var result = withLock(key, () -> doTick(finalState));
        evictStale();
        return result;
    }

    public List<MentalProjection> project(String agentId, String subjectId, String tenantId) {
        var state = states.get(stateKey(agentId, subjectId, tenantId));
        if (state == null) return List.of();

        var projections = new ArrayList<MentalProjection>();
        synchronized (state) {
            projectDimension(state.beliefs, projections);
            projectDimension(state.desires, projections);
            projectDimension(state.intentions, projections);
        }
        return List.copyOf(projections);
    }

    public void observeConversation(CommonGroundState commonGround,
                                    String agentId, String subjectId, String tenantId) {
        var key = stateKey(agentId, subjectId, tenantId);
        var state = states.computeIfAbsent(key,
                k -> new SubjectMentalState(agentId, subjectId, tenantId, config.maxBufferSize(), clock));
        synchronized (state) {
            for (var fact : commonGround.establishedFacts().values()) {
                upsertBelief(state, fact.topic(), fact.content(), 0.9);
            }
            for (var fact : commonGround.pendingClaims().values()) {
                upsertBelief(state, fact.topic(), fact.content(), 0.5);
            }
            for (var fact : commonGround.disputedPoints().values()) {
                upsertBelief(state, fact.topic(), fact.content(), 0.3);
            }
            int totalFacts = commonGround.establishedFacts().size()
                    + commonGround.pendingClaims().size()
                    + commonGround.disputedPoints().size();
            state.pendingSignals += totalFacts;
            state.lastSignalTimestamp = clock.instant();
            state.lastActivityTimestamp = clock.instant();
        }
    }

    public List<MentalModelSnapshot> activeSnapshots(String agentId, String tenantId) {
        var prefix = agentId + ":";
        var suffix = ":" + tenantId;
        return states.entrySet().stream()
                     .filter(e -> e.getKey().startsWith(prefix) && e.getKey().endsWith(suffix))
                     .map(e -> e.getValue().currentSnapshot)
                     .filter(s -> s != null)
                     .toList();
    }

    /**
     * How long it takes for a reading of someone's state to lose half its distance from "could
     * be anything" when they have not been observed since. Thirty minutes: longer than the
     * agent's own felt emotion, because another person's mood is assumed to outlast one
     * exchange. Design choice.
     */
    static final Duration TOM_READING_HALF_LIFE = Duration.ofMinutes(30);

    private final ConcurrentHashMap<String, java.time.Instant> tomPosteriorTimes = new ConcurrentHashMap<>();

    public void recordTomPosterior(String agentId, String subjectId, String tenantId, TheoryOfMindPosterior posterior) {
        String key = stateKey(agentId, subjectId, tenantId);
        tomPosteriors.put(key, posterior);
        tomPosteriorTimes.put(key, clock.instant());
    }

    /**
     * The agent's reading of how someone is feeling, as it stands now. A reading is of the
     * moment it was made: the person may have changed since, so with no new observation the
     * belief relaxes toward not knowing (equal weight on each state). This is the prediction
     * step of a hidden-state filter with a symmetric chance of change; the rate is a design
     * choice.
     */
    public java.util.Optional<TheoryOfMindPosterior> tomPosterior(String agentId, String subjectId, String tenantId) {
        String key = stateKey(agentId, subjectId, tenantId);
        return java.util.Optional.ofNullable(relaxed(key, tomPosteriors.get(key)));
    }

    private @Nullable TheoryOfMindPosterior relaxed(String key, @Nullable TheoryOfMindPosterior posterior) {
        if (posterior == null) {return null;}
        var at = tomPosteriorTimes.get(key);
        if (at == null) {return posterior;}
        long elapsed = Duration.between(at, clock.instant()).toMillis();
        if (elapsed <= 0) {return posterior;}
        double keep = Math.pow(0.5, (double) elapsed / TOM_READING_HALF_LIFE.toMillis());
        double third = 1.0 / 3.0;
        return new TheoryOfMindPosterior(third + (posterior.positive() - third) * keep,
                                         third + (posterior.neutral() - third) * keep,
                                         third + (posterior.distressed() - third) * keep);
    }

    public Map<String, TheoryOfMindPosterior> activeTomPosteriors(String agentId, String tenantId) {
        var prefix = agentId + ":";
        var suffix = ":" + tenantId;
        var result = new LinkedHashMap<String, TheoryOfMindPosterior>();
        tomPosteriors.forEach((key, posterior) -> {
            if (key.startsWith(prefix) && key.endsWith(suffix)) {
                String subjectId = key.substring(prefix.length(), key.length() - suffix.length());
                result.put(subjectId, relaxed(key, posterior));
            }
        });
        return result;
    }


    private MentalModelTick doTick(SubjectMentalState state) {
        int snapPending;
        synchronized (state) {
            snapPending = state.pendingSignals;
            state.pendingSignals = 0;
        }

        var now = clock.instant();
        boolean anyDecayed = applyDecay(state, now);
        boolean anyEvicted = evictBelowFloor(state);

        if (snapPending == 0 && !anyDecayed && !anyEvicted && state.currentSnapshot == null) {
            return new MentalModelTick.Unchanged("no signals");
        }

        var previousSnapshot = state.currentSnapshot;
        boolean inferred = false;

        String inferBuffer = null;
        synchronized (state) {
            if (shouldInfer(state)) {
                inferBuffer = state.drainBuffer();
            }
        }
        if (inferBuffer != null) {
            invokeLlmInference(state, inferBuffer);
            state.lastInferenceTimestamp = now;
            inferred = true;
        }

        var snapshot = buildSnapshot(state, now);
        state.currentSnapshot = snapshot;
        state.lastActivityTimestamp = now;

        try {
            modelMemory.store(snapshot);
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to persist mental model for " + state.subjectId, e);
        }

        if (inferred) {
            return new MentalModelTick.Inferred(snapshot, previousSnapshot);
        }
        return new MentalModelTick.Updated(snapshot);
    }

    private void extractHeuristic(SubjectMentalState state, MentalStateSignal.VerbalCue cue) {
        var now = clock.instant();
        var content = cue.content();
        var normalizedKey = normalizeKey(content);
        switch (cue.type()) {
            case BELIEF_STATEMENT -> upsertBelief(state, normalizedKey, content, 0.8);
            case DESIRE_EXPRESSION -> upsertState(state.desires, normalizedKey, content,
                    0.8, BdiDimension.DESIRE, now);
            case INTENTION_DECLARATION -> upsertState(state.intentions, normalizedKey, content,
                    0.8, BdiDimension.INTENTION, now);
        }
    }

    private void extractSubThoughtHeuristic(SubjectMentalState state, MentalStateSignal.SubThoughtCue cue) {
        var now = clock.instant();
        var key = normalizeKey(cue.content());
        switch (cue.subThoughtType()) {
            case io.casehub.neocortex.memory.experience.SubThoughtTypes.AFFECT_OBSERVATION,
                 io.casehub.neocortex.memory.experience.SubThoughtTypes.EVALUATIVE -> upsertBelief(state, key, cue.content(), cue.confidence());
            case io.casehub.neocortex.memory.experience.SubThoughtTypes.CONCERN,
                 io.casehub.neocortex.memory.experience.SubThoughtTypes.ASSOCIATION -> upsertState(state.desires, key, cue.content(), cue.confidence(), BdiDimension.DESIRE, now);
            case io.casehub.neocortex.memory.experience.SubThoughtTypes.INTENTION -> upsertState(state.intentions, key, cue.content(), cue.confidence(), BdiDimension.INTENTION, now);
            case io.casehub.neocortex.memory.experience.SubThoughtTypes.CAUSAL_INFERENCE,
                 io.casehub.neocortex.memory.experience.SubThoughtTypes.SELF_REFLECTION -> upsertBelief(state, key, cue.content(), cue.confidence());
            default -> {}
        }
    }


    private void upsertBelief(SubjectMentalState state, String key, String description, double confidence) {
        var now = clock.instant();
        var existing = state.beliefs.get(key);
        int entrenchment = existing != null ? existing.entrenchment() + 1 : 1;
        state.beliefs.put(key, new AttributedState(key, description, confidence,
                entrenchment, now, BdiDimension.BELIEF));
    }

    private void upsertState(Map<String, AttributedState> map, String key,
                             String description, double confidence,
                             BdiDimension dimension, Instant now) {
        map.put(key, new AttributedState(key, description, confidence, 0, now, dimension));
    }

    static String normalizeKey(String content) {
        return content.toLowerCase()
                .replaceAll("[^a-z0-9\\s]", "")
                .strip()
                .replaceAll("\\s+", "_");
    }

    private boolean applyDecay(SubjectMentalState state, Instant now) {
        boolean changed = false;
        synchronized (state) {
            changed |= decayMap(state.beliefs, config.beliefHalfLife(), now);
            changed |= decayMap(state.desires, config.desireHalfLife(), now);
            changed |= decayMap(state.intentions, config.intentionHalfLife(), now);
        }
        return changed;
    }

    private boolean decayMap(Map<String, AttributedState> map, Duration halfLife, Instant now) {
        boolean changed = false;
        for (var entry : map.entrySet()) {
            var    s          = entry.getValue();
            long   elapsedMs  = Duration.between(s.lastReinforced(), now).toMillis();
            double halfLifeMs = halfLife.toMillis();
            if (halfLifeMs > 0 && elapsedMs > 0) {
                double decayed = s.originalConfidence() * Math.pow(0.5, elapsedMs / halfLifeMs);
                if (Math.abs(decayed - s.confidence()) > 0.001) {
                    entry.setValue(new AttributedState(s.key(), s.description(), decayed,
                                                       s.entrenchment(), s.lastReinforced(), s.dimension(), s.valence(),
                                                       s.originalConfidence()));
                    changed = true;
                }
            }
        }
        return changed;
    }

    private boolean evictBelowFloor(SubjectMentalState state) {
        boolean evicted = false;
        synchronized (state) {
            evicted |= state.beliefs.entrySet().removeIf(e -> e.getValue().confidence() < config.confidenceFloor());
            evicted |= state.desires.entrySet().removeIf(e -> e.getValue().confidence() < config.confidenceFloor());
            evicted |= state.intentions.entrySet().removeIf(e -> e.getValue().confidence() < config.confidenceFloor());
        }
        return evicted;
    }

    private boolean shouldInfer(SubjectMentalState state) {
        int accumulated = state.bufferedSignalCount();
        if (accumulated == 0) return false;
        if (accumulated >= MAX_BUFFER_SIZE) return true;
        if (accumulated < config.minSignalsForInference()) return false;
        if (state.lastInferenceTimestamp != null) {
            var elapsed = Duration.between(state.lastInferenceTimestamp, clock.instant());
            if (elapsed.compareTo(config.inferenceCooldown()) < 0) return false;
        }
        return true;
    }

    private void invokeLlmInference(SubjectMentalState state, String buffer) {
        try {
            var currentBeliefs = formatBdi(state.beliefs.values().stream().toList());
            var currentDesires = formatBdi(state.desires.values().stream().toList());
            var currentIntentions = formatBdi(state.intentions.values().stream().toList());

            int maxObs = config.maxSignalsInPrompt();
            String[] lines = buffer.split("\n");
            var recentText = new StringBuilder();
            int start = Math.max(0, lines.length - maxObs);
            for (int i = start; i < lines.length; i++) {
                if (!lines[i].isBlank()) recentText.append(lines[i]).append("\n");
            }

            var userPrompt = String.format("""
                    Current mental model:
                      Beliefs: %s
                      Desires: %s
                      Intentions: %s

                    Recent signals (%d):
                    %s""",
                    currentBeliefs, currentDesires, currentIntentions,
                    lines.length, recentText);

            if (memoryRetriever != null) {
                var memories = memoryRetriever.query(
                        io.casehub.neocortex.memory.experience.ExperienceQuery.forAgent(state.agentId, state.tenantId).withLimit(5));
                if (!memories.isEmpty()) {
                    var memSb = new StringBuilder("\n\nPrior relevant experiences:\n");
                    for (var m : memories) {
                        var text = m.text();
                        if (text != null && !text.isBlank()) {
                            memSb.append("- ").append(text.length() > 120 ? text.substring(0, 120) : text).append("\n");
                        }
                    }
                    userPrompt = userPrompt + memSb;
                }
            }

            var textResult = invokeText(SYSTEM_PROMPT, userPrompt, state.agentId);
            if (textResult == null) return;
            applyInferenceResult(state, textResult);
        } catch (Exception e) {
            LOG.log(Level.WARNING, "LLM inference failed for " + state.subjectId, e);
        }
    }

    private @Nullable String invokeText(String systemPrompt, String userPrompt, String agentId) {
        var pipeline = this.sessionPipeline;
        if (pipeline == null) return null;
        try {
            var session = pipeline.openSession("mental-model-" + agentId, AgentSessionInit.of(systemPrompt));
            var responseText = new StringBuilder();
            session.query(userPrompt).subscribe().asStream()
                .filter(e -> e instanceof AgentEvent.TextDelta)
                .map(e -> ((AgentEvent.TextDelta) e).text())
                .forEach(responseText::append);
            return responseText.isEmpty() ? null : responseText.toString();
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Agent invocation failed", e);
            return null;
        }
    }

    private void applyInferenceResult(SubjectMentalState state, String json) {
        try {
            json = json.strip();
            if (json.startsWith("```")) {
                json = json.replaceFirst("```[a-z]*\\n?", "").replaceFirst("\\n?```$", "").strip();
            }
            var now = clock.instant();

            mergeInferred(state.beliefs, extractArray(json, "beliefs"), BdiDimension.BELIEF, now);
            mergeInferred(state.desires, extractArray(json, "desires"), BdiDimension.DESIRE, now);
            mergeInferred(state.intentions, extractArray(json, "intentions"), BdiDimension.INTENTION, now);
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to parse inference result: " + json, e);
        }
    }

    private void mergeInferred(Map<String, AttributedState> map, List<InferredEntry> entries,
                               BdiDimension dimension, Instant now) {
        for (var entry : entries) {
            var existing = map.get(entry.key);
            int entrenchment = dimension == BdiDimension.BELIEF
                               ? (existing != null ? existing.entrenchment() + 1 : 1)
                               : 0;
            map.put(entry.key, new AttributedState(entry.key, entry.text,
                                                   entry.confidence, entrenchment, now, dimension, entry.valence()));
        }
    }

    private List<InferredEntry> extractArray(String json, String field) {
        var result = new ArrayList<InferredEntry>();
        var needle = "\"" + field + "\"";
        int idx    = json.indexOf(needle);
        if (idx < 0) {return result;}
        int arrStart = json.indexOf('[', idx);
        if (arrStart < 0) {return result;}

        int depth  = 0;
        int arrEnd = arrStart;
        for (int i = arrStart; i < json.length(); i++) {
            if (json.charAt(i) == '[') {depth++;} else if (json.charAt(i) == ']') {
                depth--;
                if (depth == 0) {
                    arrEnd = i;
                    break;
                }
            }
        }
        var arrStr = json.substring(arrStart + 1, arrEnd);

        int objDepth = 0;
        int objStart = -1;
        for (int i = 0; i < arrStr.length(); i++) {
            if (arrStr.charAt(i) == '{') {
                if (objDepth == 0) {objStart = i;}
                objDepth++;
            } else if (arrStr.charAt(i) == '}') {
                objDepth--;
                if (objDepth == 0 && objStart >= 0) {
                    var obj        = arrStr.substring(objStart, i + 1);
                    var key        = extractJsonString(obj, "key");
                    var text       = extractJsonString(obj, "text");
                    var confStr    = extractJsonValue(obj, "confidence");
                    var valenceStr = extractJsonString(obj, "valence");
                    if (key != null && text != null && confStr != null) {
                        try {
                            double conf    = Double.parseDouble(confStr);
                            var    valence = parseValence(valenceStr);
                            if (conf >= 0.3) {result.add(new InferredEntry(key, text, conf, valence));}
                        } catch (NumberFormatException ignored) {}
                    }
                    objStart = -1;
                }
            }
        }
        return result;
    }

    private @Nullable String extractJsonString(String json, String field) {
        var needle = "\"" + field + "\"";
        int idx = json.indexOf(needle);
        if (idx < 0) return null;
        int colon = json.indexOf(':', idx + needle.length());
        if (colon < 0) return null;
        int quote = json.indexOf('"', colon + 1);
        if (quote < 0) return null;
        var sb = new StringBuilder();
        for (int i = quote + 1; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '\\' && i + 1 < json.length()) {
                sb.append(json.charAt(++i));
            } else if (c == '"') {
                break;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private @Nullable String extractJsonValue(String json, String field) {
        var needle = "\"" + field + "\"";
        int idx = json.indexOf(needle);
        if (idx < 0) return null;
        int colon = json.indexOf(':', idx + needle.length());
        if (colon < 0) return null;
        int start = colon + 1;
        while (start < json.length() && json.charAt(start) == ' ') start++;
        int end = start;
        while (end < json.length() && json.charAt(end) != ',' && json.charAt(end) != '}') end++;
        return json.substring(start, end).strip();
    }

    private static IntentValence parseValence(@Nullable String s) {
        if (s == null || s.isBlank()) {return IntentValence.NEUTRAL;}
        return switch (s.strip().toLowerCase()) {
            case "hostile" -> IntentValence.HOSTILE;
            case "cooperative" -> IntentValence.COOPERATIVE;
            default -> IntentValence.NEUTRAL;
        };
    }

    private String formatBdi(List<AttributedState> states) {
        if (states.isEmpty()) {return "none";}
        var sb = new StringBuilder();
        for (var s : states) {
            if (!sb.isEmpty()) {sb.append("; ");}
            sb.append(s.key()).append("=").append(s.description())
              .append(" (conf=").append(String.format("%.2f", s.confidence()))
              .append(", valence=").append(s.valence().name().toLowerCase())
              .append(")");
        }
        return sb.toString();
    }

    private void projectDimension(Map<String, AttributedState> map,
                                  List<MentalProjection> projections) {
        for (var entry : map.values()) {
            if (entry.confidence() >= config.projectionFloor()) {
                projections.add(new MentalProjection(
                        entry.key(), true, entry.confidence(), entry.dimension()));
            }
        }
    }

    private MentalModelSnapshot buildSnapshot(SubjectMentalState state, Instant now) {
        synchronized (state) {
            return new MentalModelSnapshot(
                    state.agentId, state.subjectId, state.tenantId,
                    List.copyOf(state.beliefs.values()),
                    List.copyOf(state.desires.values()),
                    List.copyOf(state.intentions.values()),
                    state.lastSignalTimestamp != null ? state.lastSignalTimestamp : now,
                    state.lastInferenceTimestamp,
                    now);
        }
    }

    /**
     * What the agent holds about others' minds as plain values, or null when it holds nothing.
     * Readings are saved with the instant each was made; they relax toward not knowing on read.
     */
    public io.casehub.neocortex.cognition.snapshot.@Nullable MentalModelsSnapshot snapshot(String agentId, String tenantId) {
        var subjects = new java.util.TreeMap<String, io.casehub.neocortex.cognition.snapshot.MentalModelsSnapshot.Subject>();
        for (var state : states.values()) {
            if (!state.agentId.equals(agentId) || !state.tenantId.equals(tenantId)) {continue;}
            synchronized (state) {
                subjects.put(state.subjectId, new io.casehub.neocortex.cognition.snapshot.MentalModelsSnapshot.Subject(
                        List.copyOf(state.beliefs.values()), List.copyOf(state.desires.values()),
                        List.copyOf(state.intentions.values()), state.pendingSignals,
                        List.copyOf(state.signalBuffer), state.lastSignalTimestamp, state.lastInferenceTimestamp,
                        state.lastActivityTimestamp, state.currentSnapshot));
            }
        }
        var prefix = agentId + ":";
        var suffix = ":" + tenantId;
        var readings = new java.util.TreeMap<String, io.casehub.neocortex.cognition.snapshot.MentalModelsSnapshot.Reading>();
        tomPosteriors.forEach((key, posterior) -> {
            if (key.startsWith(prefix) && key.endsWith(suffix) && key.length() >= prefix.length() + suffix.length()) {
                String subjectId = key.substring(prefix.length(), key.length() - suffix.length());
                readings.put(subjectId, new io.casehub.neocortex.cognition.snapshot.MentalModelsSnapshot.Reading(
                        posterior, tomPosteriorTimes.get(key)));
            }
        });
        if (subjects.isEmpty() && readings.isEmpty()) {return null;}
        return new io.casehub.neocortex.cognition.snapshot.MentalModelsSnapshot(subjects, readings);
    }

    /** Replaces what the agent holds about others' minds; null clears it. Other agents are untouched. */
    public void restore(String agentId, String tenantId,
                        io.casehub.neocortex.cognition.snapshot.@Nullable MentalModelsSnapshot snapshot) {
        states.values().removeIf(st -> st.agentId.equals(agentId) && st.tenantId.equals(tenantId));
        var prefix = agentId + ":";
        var suffix = ":" + tenantId;
        tomPosteriors.keySet().removeIf(k -> k.startsWith(prefix) && k.endsWith(suffix));
        tomPosteriorTimes.keySet().removeIf(k -> k.startsWith(prefix) && k.endsWith(suffix));
        if (snapshot == null) {return;}
        snapshot.subjects().forEach((subjectId, saved) -> {
            var state = new SubjectMentalState(agentId, subjectId, tenantId, config.maxBufferSize(), clock);
            for (var b : saved.beliefs()) {state.beliefs.put(b.key(), b);}
            for (var d : saved.desires()) {state.desires.put(d.key(), d);}
            for (var i : saved.intentions()) {state.intentions.put(i.key(), i);}
            state.pendingSignals = saved.pendingSignals();
            for (var text : saved.signalBuffer()) {state.appendSignal(text);}
            state.lastSignalTimestamp = saved.lastSignal();
            state.lastInferenceTimestamp = saved.lastInference();
            state.lastActivityTimestamp = saved.lastActivity();
            state.currentSnapshot = saved.currentSnapshot();
            states.put(stateKey(agentId, subjectId, tenantId), state);
        });
        snapshot.readings().forEach((subjectId, reading) -> {
            String key = stateKey(agentId, subjectId, tenantId);
            tomPosteriors.put(key, reading.posterior());
            if (reading.at() != null) {tomPosteriorTimes.put(key, reading.at());}
        });
    }

    private void evictStale() {
        var now = clock.instant();
        var timeout = config.evictionTimeout();
        states.entrySet().removeIf(entry -> {
            var st = entry.getValue();
            boolean stale = st.lastActivityTimestamp != null
                    && Duration.between(st.lastActivityTimestamp, now).compareTo(timeout) > 0;
            if (stale) {
                tomPosteriors.remove(entry.getKey());
                tomPosteriorTimes.remove(entry.getKey());
            }
            return stale;
        });
    }

    private <T> T withLock(String key, Supplier<T> action) {
        var lock = tickLocks.computeIfAbsent(key, k -> new ReentrantLock());
        lock.lock();
        try {
            return action.get();
        } finally {
            lock.unlock();
        }
    }

    private static String stateKey(String agentId, String subjectId, String tenantId) {
        return agentId + ":" + subjectId + ":" + tenantId;
    }

    private record InferredEntry(String key, String text, double confidence, IntentValence valence) {}

    static final class SubjectMentalState {
        final String agentId;
        final String subjectId;
        final String tenantId;

        final Map<String, AttributedState> beliefs = new LinkedHashMap<>();
        final Map<String, AttributedState> desires = new LinkedHashMap<>();
        final Map<String, AttributedState> intentions = new LinkedHashMap<>();

        int pendingSignals;
        private final ArrayDeque<String> signalBuffer;
        private final int maxBufferSize;

        @Nullable Instant lastSignalTimestamp;
        @Nullable Instant lastInferenceTimestamp;
        @Nullable Instant lastActivityTimestamp;
        @Nullable MentalModelSnapshot currentSnapshot;

        SubjectMentalState(String agentId, String subjectId, String tenantId,
                           int maxBufferSize, Clock clock) {
            this.agentId = agentId;
            this.subjectId = subjectId;
            this.tenantId = tenantId;
            this.maxBufferSize = maxBufferSize;
            this.signalBuffer = new ArrayDeque<>(Math.min(maxBufferSize, 16));
            this.lastActivityTimestamp = clock.instant();
        }

        void appendSignal(String text) {
            if (signalBuffer.size() >= maxBufferSize) {
                signalBuffer.pollFirst();
            }
            signalBuffer.addLast(text);
        }

        String drainBuffer() {
            var sb = new StringBuilder();
            for (var s : signalBuffer) {
                sb.append(s).append("\n");
            }
            signalBuffer.clear();
            return sb.toString();
        }

        int bufferedSignalCount() {
            return signalBuffer.size();
        }


        static SubjectMentalState fromSnapshot(MentalModelSnapshot snapshot,
                                               int maxBufferSize, Clock clock) {
            var state = new SubjectMentalState(snapshot.agentId(), snapshot.subjectId(),
                    snapshot.tenantId(), maxBufferSize, clock);
            for (var b : snapshot.beliefs()) state.beliefs.put(b.key(), b);
            for (var d : snapshot.desires()) state.desires.put(d.key(), d);
            for (var i : snapshot.intentions()) state.intentions.put(i.key(), i);
            state.lastSignalTimestamp = snapshot.lastSignal();
            state.lastInferenceTimestamp = snapshot.lastInference();
            state.currentSnapshot = snapshot;
            return state;
        }
    }
}
