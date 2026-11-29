package io.casehub.neocortex.social.inference;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * One observer's belief state about a hidden-role game.
 *
 * <p>It holds:
 * <ul>
 *   <li>the exact joint over role assignments consistent with the constraints and the observer's own knowledge,
 *       updated by the events this observer perceived (witnessed, or told with the teller's reliability folded into
 *       the joint);</li>
 *   <li>a public common-ground joint (public events only, no private knowledge, ideal reader), from which the
 *       second-order estimates start;</li>
 *   <li>act-revealed offsets on each other player's displayed beliefs;</li>
 *   <li>a trust ledger, vote history and statements, for alliance structures;</li>
 *   <li>a claim ledger for the consistency of everyone's story, including the observer's own.</li>
 * </ul>
 *
 * <p>The state is a deterministic function of the setup, the parameters and the perceived-event log. Nothing reads a
 * clock. {@link #snapshot()} returns that data; {@link #restore} replays it.
 */
public final class SocialMind {

    private final GameSetup setup;
    private final ObserverKnowledge knowledge;
    private final InferenceParameters params;
    private final int n;
    private final int self;

    private final RoleJoint own;
    private final RoleJoint pub;
    private final double[] ownPrior;
    private final List<Applied> ownApplied = new ArrayList<>();
    private final List<PerceivedEvent> log = new ArrayList<>();
    private final List<Long> knowers = new ArrayList<>();

    private long alive;
    private final long[] accusedByOwn;
    private final long[] accusedByPub;
    private final int[] focalCount;
    private final double[][] offset;
    private final TrustLedger trust;
    private final Map<String, ClaimRec> claims = new LinkedHashMap<>();
    private final List<int[]> claimConflicts = new ArrayList<>();
    private final Map<Integer, LinkedHashMap<Integer, Integer>> votes = new TreeMap<>();
    private final List<int[]> statements = new ArrayList<>(); // {round, actor, type ordinal, target, index}
    private final List<Integer> voteSwitchIdx = new ArrayList<>();
    private final Map<Integer, int[]> hostileByRound = new TreeMap<>();

    /** A shield held on the night of {@code round}: known ({@code claimId == null}) or claimed. */
    private record ShieldRec(int round, int holder, long traitorsKnow, String claimId, boolean publicView) {
    }

    /** One recorded night, with the factors it put into each joint (null where it entered none). */
    private static final class NightRec {
        final int round;
        final int victim;
        final int attempted;
        final long aliveBefore;
        final long[] accusedOwn;
        final long[] accusedPub;
        Evidence ownEv;
        int ownPos = -1;
        Evidence pubEv;

        NightRec(int round, int victim, int attempted, long aliveBefore, long[] accusedOwn, long[] accusedPub) {
            this.round = round;
            this.victim = victim;
            this.attempted = attempted;
            this.aliveBefore = aliveBefore;
            this.accusedOwn = accusedOwn;
            this.accusedPub = accusedPub;
        }
    }

    private final List<ShieldRec> shields = new ArrayList<>();
    private final List<NightRec> nights = new ArrayList<>();
    /** Shield-claim outcomes: claim id → {own view, public view} (null = unresolved). */
    private final Map<String, Boolean[]> shieldResolutions = new LinkedHashMap<>();

    /** One factor of the observer's own joint, with where it came from. */
    private record Applied(int index, int contradictingIndex, Evidence evidence) {
    }

    private static final class ClaimRec {
        final String id;
        final int speaker;
        final Proposition prop;
        final long listeners;
        final int index;
        final boolean publicClaim;
        Boolean resolved;
        long contradicted;
        boolean ownFalsified;

        ClaimRec(String id, int speaker, Proposition prop, long listeners, int index, boolean publicClaim) {
            this.id = id;
            this.speaker = speaker;
            this.prop = prop;
            this.listeners = listeners;
            this.index = index;
            this.publicClaim = publicClaim;
        }
    }

    public SocialMind(GameSetup setup, ObserverKnowledge knowledge, InferenceParameters parameters) {
        this.setup = Objects.requireNonNull(setup);
        this.knowledge = Objects.requireNonNull(knowledge);
        this.params = Objects.requireNonNull(parameters);
        this.n = setup.players().size();
        this.self = setup.indexOf(knowledge.self());
        long fixedT = 0;
        long fixedF = 0;
        if (knowledge.role() == Role.FAITHFUL) {
            fixedF = bit(self);
        } else {
            for (String t : knowledge.knownTraitors()) {
                fixedT |= bit(setup.indexOf(t));
            }
            if (Long.bitCount(fixedT) == setup.traitorCount()) {
                fixedF = allMask() & ~fixedT;
            }
        }
        this.own = new RoleJoint(new HypothesisSpace(n, setup.traitorCount(), fixedT, fixedF, parameters.maxHypotheses()));
        this.pub = new RoleJoint(new HypothesisSpace(n, setup.traitorCount(), 0L, 0L, parameters.maxHypotheses()));
        this.ownPrior = own.priorMarginals();
        this.alive = allMask();
        this.accusedByOwn = new long[n];
        this.accusedByPub = new long[n];
        this.focalCount = new int[n];
        this.offset = new double[n][n];
        this.trust = new TrustLedger(n, parameters.trust());
    }

    private long allMask() {
        return n == 64 ? -1L : (1L << n) - 1;
    }

    private static long bit(int i) {
        return 1L << i;
    }

    private String name(int i) {
        return setup.players().get(i);
    }

    private int idx(String p) {
        return setup.indexOf(p);
    }

    public String self() {
        return knowledge.self();
    }

    public ObservationOutcome witness(SocialEvent e) {
        return observe(PerceivedEvent.witnessed(e));
    }

    public ObservationOutcome hear(String teller, SocialEvent e) {
        return observe(PerceivedEvent.toldBy(teller, e));
    }

    // ------------------------------------------------------------------------------------------------ recording

    /**
     * Record one perceived event. Rejected events (unknown players, a murder of a known traitor, a reveal that
     * contradicts the constraints) leave the state unchanged.
     */
    public ObservationOutcome observe(PerceivedEvent p) {
        SocialEvent e = p.event();
        validate(p);
        int index = log.size();
        boolean witnessed = !p.reported();
        int teller = witnessed ? -1 : idx(p.teller());

        // Build every factor first, check none is impossible, then commit.
        long knowMask = knowersOf(e, teller);
        boolean pubSees = witnessed && e.publicEvent();
        resolutionBefore = null;
        int shieldRound = noteShield(e, pubSees, knowMask);
        try {
            boolean night = e.type() == EventType.MURDERED || e.type() == EventType.NO_MURDER;
            NightRec nr = night ? new NightRec(e.round(), e.type() == EventType.MURDERED ? idx(e.target()) : -1,
                    e.type() == EventType.NO_MURDER && e.target() != null ? idx(e.target()) : -1, alive,
                    accusedByOwn.clone(), accusedByPub.clone()) : null;
            Evidence ownEv = night ? nightEvidence(nr, false, false) : ownEvidence(e, teller);
            Evidence pubEv = pubSees ? (night ? nightEvidence(nr, true, false)
                    : baseEvidence(e, -1, 0, 0, accusedByPub, 1.0, 1.0, 1.0, true)) : null;
            Plan ownPlan = plan(own, false, ownEv, nr, shieldRound);
            Plan pubPlan = pubSees || shieldRound != Integer.MIN_VALUE ? plan(pub, true, pubEv, nr, shieldRound) : null;
            if (ownPlan == null) {
                throw new IllegalStateException("event contradicts what the observer knows: " + e);
            }
            if (pubSees && pubPlan == null) {
                throw new IllegalStateException("event contradicts the public constraints: " + e);
            }
            log.add(p);
            knowers.add(knowMask);
            commit(own, false, ownPlan, index);
            if (pubPlan != null) {
                commit(pub, true, pubPlan, index);
            }
            if (nr != null) {
                nr.ownEv = ownPlan.event;
                nr.ownPos = ownPlan.event == null ? -1 : ownApplied.size() - 1;
                nr.pubEv = pubPlan == null ? null : pubPlan.event;
                nights.add(nr);
            }
        } catch (RuntimeException ex) {
            undoShield(e);
            throw ex;
        }
        updateAccusations(e, witnessed && e.publicEvent());
        updateSecondOrder(e, witnessed ? 1.0 : trust.trust(self, teller));
        if (witnessed) {
            updateTrust(e, index);
            updateVotesAndStatements(e, index);
        }
        List<CharacterStateSignal> signals = witnessed ? characterSignals(e) : List.of();
        updateClaims(e, index, knowMask);
        if (e.type() == EventType.MURDERED || e.type() == EventType.BANISHED_REVEALED) {
            alive &= ~bit(idx(e.target()));
        }
        return new ObservationOutcome(index, signals);
    }

    // ------------------------------------------------------------------------------------------------ nights

    /** What one event does to one joint: its own factor, and earlier nights re-read. */
    private record Plan(Evidence event, List<NightRec> reread, List<Evidence> oldFactors, List<Evidence> newFactors) {
    }

    /**
     * Record the shield knowledge an event carries, before its factors are built (undone if the event is rejected).
     * Returns the round whose nights must be re-read, or {@code Integer.MIN_VALUE}.
     */
    private int noteShield(SocialEvent e, boolean pubSees, long knowMask) {
        if (e.type() == EventType.SHIELDED) {
            shields.add(new ShieldRec(e.round(), idx(e.target()), e.publicEvent() ? -1L : knowMask, null, pubSees));
            return e.round();
        }
        if (e.type() == EventType.CLAIM && e.proposition().kind() == Proposition.Kind.SHIELD) {
            shields.add(new ShieldRec(e.round(), idx(e.proposition().subject()), 0L, e.claimId(), pubSees && e.publicEvent()));
            shieldResolutions.put(e.claimId(), new Boolean[2]);
            return e.round();
        }
        if (e.type() == EventType.CLAIM_RESOLVED && shieldResolutions.containsKey(e.claimId())) {
            Boolean[] r = shieldResolutions.get(e.claimId());
            resolutionBefore = r.clone();
            r[0] = e.claimTrue();
            if (pubSees) {
                r[1] = e.claimTrue();
            }
            for (ShieldRec sr : shields) {
                if (e.claimId().equals(sr.claimId())) {
                    return sr.round();
                }
            }
        }
        return Integer.MIN_VALUE;
    }

    private void undoShield(SocialEvent e) {
        if (e.type() == EventType.SHIELDED
            || e.type() == EventType.CLAIM && e.proposition().kind() == Proposition.Kind.SHIELD) {
            shields.remove(shields.size() - 1);
            if (e.type() == EventType.CLAIM) {
                shieldResolutions.remove(e.claimId());
            }
        }
        if (e.type() == EventType.CLAIM_RESOLVED && resolutionBefore != null) {
            shieldResolutions.put(e.claimId(), resolutionBefore);
        }
        resolutionBefore = null;
    }

    /** The outcome a shield claim had before the event being recorded, so a rejected event can be undone. */
    private Boolean[] resolutionBefore;

    /** Probability each player held a shield on the night of {@code round}, and who of them knew before the night. */
    private void shieldState(int round, boolean publicView, double[] sigma, long[] traitorsKnow) {
        double q = params.night().shieldClaimCredence();
        for (ShieldRec sr : shields) {
            if (sr.round() != round || publicView && !sr.publicView()) {
                continue;
            }
            int u = sr.holder();
            double sg;
            if (sr.claimId() == null) {
                sg = 1.0;
                traitorsKnow[u] |= sr.traitorsKnow();
            } else {
                Boolean r = shieldResolutions.get(sr.claimId())[publicView ? 1 : 0];
                sg = r == null ? q : r ? 1.0 : 0.0;
            }
            sigma[u] = Math.max(sigma[u], sg);
        }
    }

    private Evidence nightEvidence(NightRec r, boolean publicView, boolean unexplained) {
        double[] sigma = new double[n];
        long[] tk = new long[n];
        shieldState(r.round, publicView, sigma, tk);
        return new Evidence.Night(r.victim, r.attempted, r.aliveBefore, publicView ? r.accusedPub : r.accusedOwn,
                params.likelihoods().murderAccuserBoost(), sigma, tk, setup.traitorsMayAbstain(),
                params.night().abstentionRate(), unexplained);
    }

    private static boolean canBeUnexplained(Evidence ev) {
        return ev instanceof Evidence.Night nt && nt.liftWhole() && !nt.mayAbstain();
    }

    private Evidence unexplainedVersion(Evidence ev) {
        Evidence.Night nt = (Evidence.Night) ev;
        return new Evidence.Night(nt.victim(), nt.attempted(), nt.aliveBefore(), nt.accusedBy(), nt.beta(), nt.sigma(),
                nt.traitorsKnow(), nt.mayAbstain(), nt.abstain(), true);
    }

    /**
     * The factors that adding {@code ev} (and re-reading the nights of {@code shieldRound}) puts into one joint, or
     * null if the event is impossible. A no-murder night that no shield the observer knows of can explain, in any
     * surviving assignment, is the work of a shield it does not know of: it then carries no role evidence. This is
     * exact in the limit where an unknown shield is far less likely than a known one.
     */
    private Plan plan(RoleJoint joint, boolean publicView, Evidence ev, NightRec newNight, int shieldRound) {
        List<NightRec> reread = new ArrayList<>();
        List<Evidence> oldF = new ArrayList<>();
        List<Evidence> newF = new ArrayList<>();
        for (NightRec r : nights) {
            Evidence old = publicView ? r.pubEv : r.ownEv;
            if (old != null && r.round == shieldRound) {
                reread.add(r);
                oldF.add(old);
                newF.add(nightEvidence(r, publicView, false));
            }
        }
        if (newNight != null && ev != null && canBeUnexplained(ev)
            && !joint.admits(oldF, concat(newF, ev))) {
            ev = unexplainedVersion(ev);
        }
        for (int i = 0; i < newF.size(); i++) {
            if (canBeUnexplained(newF.get(i)) && !joint.admits(oldF, concat(newF, ev))) {
                newF.set(i, unexplainedVersion(newF.get(i)));
            }
        }
        if (joint.admits(oldF, concat(newF, ev))) {
            return new Plan(ev, reread, oldF, newF);
        }
        // Recovery: the new evidence rules out every known-shield explanation of some earlier no-murder night.
        for (NightRec r : nights) {
            Evidence old = publicView ? r.pubEv : r.ownEv;
            if (old != null && !reread.contains(r) && canBeUnexplained(old) && !((Evidence.Night) old).unexplained()) {
                reread.add(r);
                oldF.add(old);
                newF.add(unexplainedVersion(old));
            }
        }
        if (!joint.admits(oldF, concat(newF, ev))) {
            return null;
        }
        // Re-enable, in log order, each night that can still be explained by a known shield.
        for (int i = 0; i < newF.size(); i++) {
            Evidence cand = nightEvidence(reread.get(i), publicView, false);
            Evidence saved = newF.get(i);
            newF.set(i, cand);
            if (!joint.admits(oldF, concat(newF, ev))) {
                newF.set(i, saved);
            }
        }
        return new Plan(ev, reread, oldF, newF);
    }

    private static List<Evidence> concat(List<Evidence> a, Evidence b) {
        List<Evidence> out = new ArrayList<>(a);
        if (b != null) {
            out.add(b);
        }
        return out;
    }

    private void commit(RoleJoint joint, boolean publicView, Plan pl, int index) {
        joint.update(pl.oldFactors(), concat(pl.newFactors(), pl.event()));
        for (int i = 0; i < pl.reread().size(); i++) {
            NightRec r = pl.reread().get(i);
            if (publicView) {
                r.pubEv = pl.newFactors().get(i);
            } else {
                r.ownEv = pl.newFactors().get(i);
                Applied a = ownApplied.get(r.ownPos);
                ownApplied.set(r.ownPos, new Applied(a.index(), a.contradictingIndex(), r.ownEv));
            }
        }
        if (!publicView && pl.event() != null) {
            ownApplied.add(new Applied(index, -1, pl.event()));
        }
    }

    private void validate(PerceivedEvent p) {
        SocialEvent e = p.event();
        for (String s : new String[]{e.actor(), e.target(), e.other()}) {
            if (s != null) {
                idx(s);
            }
        }
        e.audience().forEach(this::idx);
        if (e.proposition() != null) {
            idx(e.proposition().subject());
            if (e.proposition().actTarget() != null) {
                idx(e.proposition().actTarget());
            }
        }
        if (p.reported()) {
            int t = idx(p.teller());
            if (t == self) {
                throw new IllegalArgumentException("an observer cannot be its own teller");
            }
        }
        if ((e.type() == EventType.MURDERED || e.type() == EventType.BANISHED_REVEALED
             || e.type() == EventType.SHIELDED || e.type() == EventType.NO_MURDER && e.target() != null)
            && (alive & bit(idx(e.target()))) == 0) {
            throw new IllegalArgumentException(e.target() + " is already out of the game");
        }
        if (e.type() == EventType.CLAIM && claims.containsKey(e.claimId())) {
            throw new IllegalArgumentException("duplicate claim id " + e.claimId());
        }
    }

    /** Who is known (to the observer) to have witnessed an event. */
    private long knowersOf(SocialEvent e, int teller) {
        if (e.publicEvent() && teller < 0) {
            return alive;
        }
        long m = bit(self);
        if (teller >= 0) {
            m |= bit(teller);
        }
        if (e.actor() != null) {
            m |= bit(idx(e.actor()));
        }
        if (e.target() != null) {
            m |= bit(idx(e.target()));
        }
        for (String a : e.audience()) {
            m |= bit(idx(a));
        }
        return m;
    }

    // ------------------------------------------------------------------------------------------------ evidence

    private Evidence ownEvidence(SocialEvent e, int teller) {
        // The observer's own acts are not evidence to itself: it knows why it did them.
        if (e.actor() != null && idx(e.actor()) == self && e.type() != EventType.BANISHED_REVEALED
            && e.type() != EventType.MURDERED) {
            return null;
        }
        if (e.type() == EventType.CONFERRED && idx(e.target()) == self) {
            return null;
        }
        if (e.type() == EventType.CLAIM_RESOLVED) {
            ClaimRec c = claims.get(e.claimId());
            if (c != null && (c.ownFalsified || c.resolved != null)) {
                return null;
            }
        }
        InferenceBias b = params.bias();
        BiasGains g = params.gains();
        double up = clampAlpha(1 + g.suspicionGain() * b.suspicion() - g.truthBiasGain() * b.truthBias());
        double down = clampAlpha(1 - g.suspicionGain() * b.suspicion() + g.truthBiasGain() * b.truthBias());
        double wF = 1.0;
        double wT = 1.0;
        if (teller >= 0) {
            double tau = trust.trust(self, teller);
            wF = tau * params.testimony().faithfulWeight();
            wT = -tau * params.testimony().traitorInversion();
        }
        Evidence base = baseEvidence(e, teller, wF, wT, accusedByOwn, up, down, 1.0, false);
        if (base == null || isHard(e) || b.confirmation() == 0.0 && b.primacy() == 0.0) {
            return base;
        }
        double alpha = momentAlpha(base);
        return alpha == 1.0 ? base : baseEvidence(e, teller, wF, wT, accusedByOwn, up, down, alpha, false);
    }

    private boolean isHard(SocialEvent e) {
        return e.type() == EventType.BANISHED_REVEALED || e.type() == EventType.MURDERED
               || e.type() == EventType.NO_MURDER || resolvedRoleClaim(e, false) != null;
    }

    /**
     * The role claim that a {@link EventType#CLAIM_RESOLVED} event settles, or null when the event resolves an act
     * claim or a claim this view never heard. In the public view only a public claim counts.
     */
    private ClaimRec resolvedRoleClaim(SocialEvent e, boolean publicView) {
        if (e.type() != EventType.CLAIM_RESOLVED) {
            return null;
        }
        ClaimRec c = claims.get(e.claimId());
        if (c == null || c.prop.kind() != Proposition.Kind.ROLE || publicView && !c.publicClaim) {
            return null;
        }
        return c;
    }

    private double clampAlpha(double a) {
        return Math.max(params.gains().alphaMin(), Math.min(params.gains().alphaMax(), a));
    }

    /**
     * Exponent from the biases that depend on the moment the evidence arrives: confirmation (does it agree with what
     * the observer now believes about its focal player?) and primacy (is it among the first evidence about them?).
     * The focal player is the one whose odds the evidence moves most under the current posterior.
     */
    private double momentAlpha(Evidence ideal) {
        InferenceBias b = params.bias();
        BiasGains g = params.gains();
        double[] lr = own.predictiveLikelihoodRatios(ideal);
        int focal = -1;
        double best = 1e-9;
        for (int i = 0; i < n; i++) {
            if (!Double.isNaN(lr[i]) && Math.abs(Math.log(lr[i])) > best) {
                best = Math.abs(Math.log(lr[i]));
                focal = i;
            }
        }
        if (focal < 0) {
            return 1.0;
        }
        boolean incriminating = lr[focal] > 1.0;
        double a = 1.0;
        double d = own.marginals()[focal] - ownPrior[focal];
        if (Math.abs(d) > g.beliefMargin()) {
            boolean confirms = incriminating == (d > 0);
            a *= confirms ? 1 + g.confirmationGain() * b.confirmation() : 1 - g.confirmationGain() * b.confirmation();
        }
        a *= 1 + g.primacyGain() * b.primacy() * Math.exp(-focalCount[focal] / g.primacyTau());
        focalCount[focal]++;
        return clampAlpha(a);
    }

    /** The likelihood factor for an event, or null if the event carries no role evidence. */
    private Evidence baseEvidence(SocialEvent e, int teller, double wF, double wT, long[] accusedBy,
                                  double up, double down, double alpha, boolean publicView) {
        LikelihoodTable L = params.likelihoods();
        int a = e.actor() != null ? idx(e.actor()) : -1;
        return switch (e.type()) {
            case ACCUSED -> new Evidence.Dyad(a, idx(e.target()), L.accused(), up, down, alpha, teller, wF, wT);
            case DEFENDED -> new Evidence.Dyad(a, idx(e.target()), L.defended(), up, down, alpha, teller, wF, wT);
            case VOTED -> new Evidence.Dyad(a, idx(e.target()), e.isForced() ? L.votedForced() : L.voted(),
                    up, down, alpha, teller, wF, wT);
            case CONFERRED -> new Evidence.Dyad(a, idx(e.target()), L.conferred(), up, down, alpha, teller, wF, wT);
            case VOTE_CHANGED -> e.other() == null || idx(e.other()) == a ? null
                    : new Evidence.Dyad(a, idx(e.other()), L.voteChangedAfter(), up, down, alpha, teller, wF, wT);
            case SILENT -> new Evidence.Monad(a, L.silent(), up, down, alpha, teller, wF, wT);
            case CLAIM -> {
                Proposition pr = e.proposition();
                if (pr.kind() != Proposition.Kind.ROLE || idx(pr.subject()) == a) {
                    yield null;
                }
                // A role claim about someone else is an accusation or a defence in speech.
                yield new Evidence.Dyad(a, idx(pr.subject()), pr.role() == Role.TRAITOR ? L.accused() : L.defended(),
                        up, down, alpha, teller, wF, wT);
            }
            case CLAIM_RESOLVED -> {
                // Structural: "S is R" proving true or false is the fact that S holds R or the other role. What it
                // says about the speaker is already in the joint, through the accusation or defence the claim made
                // (re-read once S's role is settled), and a self-claim proved false settles the speaker. Applying
                // a speaker-level likelihood as well would count the same fact twice.
                if (shieldResolutions.containsKey(e.claimId())) {
                    yield null; // a shield claim's outcome is a fact about the shield; nights carry its effect
                }
                ClaimRec rc = resolvedRoleClaim(e, publicView);
                if (rc != null) {
                    boolean subjectTraitor = (rc.prop.role() == Role.TRAITOR) == e.claimTrue();
                    yield new Evidence.HardRole(idx(rc.prop.subject()), subjectTraitor);
                }
                yield new Evidence.Monad(a, e.claimTrue() ? L.claimTrue() : L.claimFalse(),
                        up, down, alpha, teller, wF, wT);
            }
            case BANISHED_REVEALED -> new Evidence.HardRole(idx(e.target()), e.role() == Role.TRAITOR);
            case MURDERED, SHIELDED, NO_MURDER -> null; // nights are built by nightEvidence
        };
    }

    private void updateAccusations(SocialEvent e, boolean publicWitnessed) {
        int a = -1;
        int t = -1;
        if (e.type() == EventType.ACCUSED || e.type() == EventType.VOTED) {
            a = idx(e.actor());
            t = idx(e.target());
        } else if (e.type() == EventType.CLAIM && e.proposition().kind() == Proposition.Kind.ROLE
                   && e.proposition().role() == Role.TRAITOR) {
            a = idx(e.actor());
            t = idx(e.proposition().subject());
        }
        if (a >= 0 && a != t) {
            accusedByOwn[a] |= bit(t);
            if (publicWitnessed) {
                accusedByPub[a] |= bit(t);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ second order

    private void updateSecondOrder(SocialEvent e, double weight) {
        SecondOrderParameters so = params.secondOrder();
        switch (e.type()) {
            case ACCUSED -> offset[idx(e.actor())][idx(e.target())] += so.accuse() * weight;
            case VOTED -> offset[idx(e.actor())][idx(e.target())] += so.vote() * weight;
            case DEFENDED -> offset[idx(e.actor())][idx(e.target())] += so.defend() * weight;
            case CONFERRED -> {
                offset[idx(e.actor())][idx(e.target())] += so.confer() * weight;
                offset[idx(e.target())][idx(e.actor())] += so.confer() * weight;
            }
            case CLAIM -> {
                Proposition pr = e.proposition();
                int a = idx(e.actor());
                int s = idx(pr.subject());
                if (pr.kind() == Proposition.Kind.ROLE && s != a) {
                    offset[a][s] += (pr.role() == Role.TRAITOR ? so.accuse() : so.defend()) * weight;
                }
            }
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ trust, votes

    private void updateTrust(SocialEvent e, int index) {
        switch (e.type()) {
            case DEFENDED -> trust.cooperate(idx(e.target()), idx(e.actor()), index);
            case ACCUSED -> trust.hostile(idx(e.target()), idx(e.actor()), index);
            case VOTED -> {
                int a = idx(e.actor());
                int t = idx(e.target());
                trust.hostile(t, a, index);
                LinkedHashMap<Integer, Integer> round = votes.get(e.round());
                if (round != null) {
                    for (Map.Entry<Integer, Integer> v : round.entrySet()) {
                        int voter = v.getKey();
                        if (voter != a && idx(log.get(v.getValue()).event().target()) == t) {
                            trust.cooperate(a, voter, index);
                            trust.cooperate(voter, a, index);
                        }
                    }
                }
            }
            case CONFERRED -> {
                trust.cooperate(idx(e.actor()), idx(e.target()), index);
                trust.cooperate(idx(e.target()), idx(e.actor()), index);
            }
            case CLAIM -> {
                Proposition pr = e.proposition();
                int a = idx(e.actor());
                int s = idx(pr.subject());
                if (pr.kind() == Proposition.Kind.ROLE && s != a) {
                    if (pr.role() == Role.TRAITOR) {
                        trust.hostile(s, a, index);
                    } else {
                        trust.cooperate(s, a, index);
                    }
                }
            }
            default -> {
            }
        }
    }

    private void updateVotesAndStatements(SocialEvent e, int index) {
        switch (e.type()) {
            case VOTED -> votes.computeIfAbsent(e.round(), r -> new LinkedHashMap<>()).put(idx(e.actor()), index);
            case ACCUSED, DEFENDED -> statements.add(new int[]{e.round(), idx(e.actor()), e.type().ordinal(),
                    idx(e.target()), index});
            case VOTE_CHANGED -> voteSwitchIdx.add(index);
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ claims

    private static boolean contradicts(Proposition pr, SocialEvent ev) {
        if (pr.kind() == Proposition.Kind.ROLE) {
            if (!pr.subject().equals(ev.target())) {
                return false;
            }
            if (ev.type() == EventType.BANISHED_REVEALED) {
                return ev.role() != pr.role();
            }
            return ev.type() == EventType.MURDERED && pr.role() == Role.TRAITOR;
        }
        if (pr.holds() || ev.type() != pr.act()) {
            return false;
        }
        boolean direct = pr.subject().equals(ev.actor()) && Objects.equals(pr.actTarget(), ev.target());
        boolean symmetric = ev.type() == EventType.CONFERRED && pr.subject().equals(ev.target())
                            && Objects.equals(pr.actTarget(), ev.actor());
        return direct || symmetric;
    }

    private void updateClaims(SocialEvent e, int index, long knowMask) {
        if (e.type() == EventType.CLAIM) {
            int speaker = idx(e.actor());
            long listeners;
            if (e.publicEvent()) {
                listeners = alive & ~bit(speaker);
            } else {
                listeners = 0;
                for (String l : e.audience()) {
                    listeners |= bit(idx(l));
                }
                listeners &= ~bit(speaker);
            }
            ClaimRec c = new ClaimRec(e.claimId(), speaker, e.proposition(), listeners, index, e.publicEvent());
            for (ClaimRec prior : claims.values()) {
                if (prior.speaker == speaker && prior.prop.contradicts(c.prop)) {
                    claimConflicts.add(new int[]{prior.index, index});
                    long both = prior.listeners & listeners;
                    forEachBit(both, l -> {
                        if (l != speaker) {
                            offset[l][speaker] += params.secondOrder().contradictionSeen();
                        }
                    });
                }
            }
            claims.put(c.id, c);
            for (int j = 0; j < index; j++) {
                SocialEvent prev = log.get(j).event();
                if (contradicts(c.prop, prev)) {
                    markContradiction(c, c.listeners & knowers.get(j), j, e.publicEvent() && prev.publicEvent());
                }
            }
            return;
        }
        if (e.type() == EventType.CLAIM_RESOLVED) {
            ClaimRec c = claims.get(e.claimId());
            if (c != null && c.resolved == null) {
                if (!e.claimTrue()) {
                    // Public resolution: everyone learns; the public joint already carries it, so no extra offsets.
                    c.ownFalsified = true;
                    markContradiction(c, c.listeners, index, true);
                }
                c.resolved = e.claimTrue();
            }
            return;
        }
        for (ClaimRec c : claims.values()) {
            if (contradicts(c.prop, e)) {
                markContradiction(c, c.listeners & knowMask, index, c.publicClaim && e.publicEvent()
                                                                  && c.prop.kind() == Proposition.Kind.ROLE);
            }
        }
    }

    private void markContradiction(ClaimRec c, long mask, int eventIndex, boolean coveredByPublicJoint) {
        long fresh = mask & ~c.contradicted;
        if (fresh == 0) {
            return;
        }
        c.contradicted |= fresh;
        forEachBit(fresh, l -> {
            if (l == c.speaker) {
                return;
            }
            if (!coveredByPublicJoint) {
                offset[l][c.speaker] += params.secondOrder().contradictionSeen();
            }
            // The observer itself was told something its own observation contradicts: evidence about the speaker.
            if (l == self && c.prop.kind() == Proposition.Kind.ACT && !c.ownFalsified && c.resolved == null) {
                c.ownFalsified = true;
                Evidence ev = falseClaimEvidence(c.speaker);
                own.apply(ev);
                ownApplied.add(new Applied(c.index, eventIndex, ev));
            }
        });
    }

    private Evidence falseClaimEvidence(int speaker) {
        InferenceBias b = params.bias();
        BiasGains g = params.gains();
        double up = clampAlpha(1 + g.suspicionGain() * b.suspicion() - g.truthBiasGain() * b.truthBias());
        double down = clampAlpha(1 - g.suspicionGain() * b.suspicion() + g.truthBiasGain() * b.truthBias());
        Evidence base = new Evidence.Monad(speaker, params.likelihoods().claimFalse(), up, down, 1.0, -1, 1, 1);
        if (b.confirmation() == 0.0 && b.primacy() == 0.0) {
            return base;
        }
        return new Evidence.Monad(speaker, params.likelihoods().claimFalse(), up, down, momentAlpha(base), -1, 1, 1);
    }

    private static void forEachBit(long mask, java.util.function.IntConsumer f) {
        long m = mask;
        while (m != 0) {
            int i = Long.numberOfTrailingZeros(m);
            m &= m - 1;
            f.accept(i);
        }
    }

    // ------------------------------------------------------------------------------------------------ ToM signals

    private ObservedThreat threat(int round, int player) {
        int[] counts = hostileByRound.get(round);
        int c = counts == null ? 0 : counts[player];
        return c == 0 ? ObservedThreat.NONE : c == 1 ? ObservedThreat.MILD : ObservedThreat.SEVERE;
    }

    private void hostileTo(int round, int player) {
        hostileByRound.computeIfAbsent(round, r -> new int[n])[player]++;
    }

    private List<CharacterStateSignal> characterSignals(SocialEvent e) {
        List<CharacterStateSignal> out = new ArrayList<>();
        int r = e.round();
        switch (e.type()) {
            case ACCUSED, VOTED -> {
                int a = idx(e.actor());
                int t = idx(e.target());
                hostileTo(r, t);
                String verb = e.type() == EventType.ACCUSED ? "accused" : "voted against";
                signal(out, a, ObservedBehavior.APPROACH, threat(r, a), verb + " " + e.target());
                signal(out, t, ObservedBehavior.NEUTRAL, threat(r, t), verb + " by " + e.actor());
            }
            case DEFENDED -> signal(out, idx(e.actor()), ObservedBehavior.APPROACH, threat(r, idx(e.actor())),
                    "defended " + e.target());
            case CONFERRED -> {
                signal(out, idx(e.actor()), ObservedBehavior.APPROACH, threat(r, idx(e.actor())), "conferred with " + e.target());
                signal(out, idx(e.target()), ObservedBehavior.APPROACH, threat(r, idx(e.target())), "conferred with " + e.actor());
            }
            case VOTE_CHANGED -> signal(out, idx(e.actor()), ObservedBehavior.AVOIDANT, threat(r, idx(e.actor())),
                    "changed vote" + (e.other() != null ? " after " + e.other() + " spoke" : ""));
            case SILENT -> signal(out, idx(e.actor()), ObservedBehavior.AVOIDANT, threat(r, idx(e.actor())), "stayed silent");
            case CLAIM -> {
                int a = idx(e.actor());
                Proposition pr = e.proposition();
                if (pr.kind() == Proposition.Kind.ROLE && pr.role() == Role.TRAITOR && idx(pr.subject()) != a) {
                    hostileTo(r, idx(pr.subject()));
                    signal(out, a, ObservedBehavior.APPROACH, threat(r, a), "named " + pr.subject() + " a traitor");
                    signal(out, idx(pr.subject()), ObservedBehavior.NEUTRAL, threat(r, idx(pr.subject())),
                            "named a traitor by " + e.actor());
                } else {
                    signal(out, a, ObservedBehavior.APPROACH, threat(r, a), "made a claim");
                }
            }
            case CLAIM_RESOLVED -> {
                if (!e.claimTrue()) {
                    signal(out, idx(e.actor()), ObservedBehavior.NEUTRAL, ObservedThreat.SEVERE, "claim proved false");
                }
            }
            default -> {
            }
        }
        return out;
    }

    private void signal(List<CharacterStateSignal> out, int who, ObservedBehavior b, ObservedThreat t, String reason) {
        if (who != self) {
            out.add(new CharacterStateSignal(name(who), b, t, reason));
        }
    }

    // ------------------------------------------------------------------------------------------------ queries

    public RoleBeliefs roleBeliefs() {
        double[] m = own.marginals();
        List<PlayerBelief> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            boolean certain = m[i] == 0.0 || m[i] == 1.0;
            out.add(new PlayerBelief(name(i), m[i], ownPrior[i], certain, (alive & bit(i)) != 0));
        }
        return new RoleBeliefs(knowledge.self(), log.size(), out);
    }

    public SecondOrderBeliefs secondOrderBeliefs() {
        List<SecondOrderBelief> out = new ArrayList<>();
        double[] mOwn = own.marginals();
        double[][] pairOwn = own.pairwise();
        double[] mPub = pub.marginals();
        double[][] pairPub = pub.pairwise();
        for (int x = 0; x < n; x++) {
            if (x == self || (alive & bit(x)) == 0) {
                continue;
            }
            for (int y = 0; y < n; y++) {
                if (y != x) {
                    out.add(secondOrder(x, y, mOwn, pairOwn, mPub, pairPub));
                }
            }
        }
        return new SecondOrderBeliefs(knowledge.self(), out);
    }

    private SecondOrderBelief secondOrder(int x, int y, double[] mOwn, double[][] pairOwn, double[] mPub, double[][] pairPub) {
        double pXT = mOwn[x];
        double ifT = pXT > 1e-12 ? clamp01(pairOwn[x][y] / pXT) : mOwn[y];
        double denom = 1.0 - mPub[x];
        double pubCond = denom < 1e-12 ? mPub[y] : clamp01((mPub[y] - pairPub[x][y]) / denom);
        double displayed;
        if (pubCond <= 1e-12 || pubCond >= 1 - 1e-12) {
            displayed = Math.rint(pubCond);
        } else {
            displayed = 1.0 / (1.0 + Math.exp(-(Math.log(pubCond / (1 - pubCond)) + offset[x][y])));
        }
        double estimate = clamp01((1 - pXT) * displayed + pXT * ifT);
        return new SecondOrderBelief(name(x), name(y), estimate, displayed, ifT, pXT, offset[x][y]);
    }

    private static double clamp01(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }

    public ExposureReport exposure() {
        double[] mOwn = own.marginals();
        double[][] pairOwn = own.pairwise();
        double[] mPub = pub.marginals();
        double[][] pairPub = pub.pairwise();
        List<ExposureEntry> entries = new ArrayList<>();
        for (int x = 0; x < n; x++) {
            if (x == self || (alive & bit(x)) == 0) {
                continue;
            }
            if (knowledge.role() == Role.TRAITOR && mOwn[x] == 1.0) {
                continue; // a fellow traitor knows
            }
            SecondOrderBelief b = secondOrder(x, self, mOwn, pairOwn, mPub, pairPub);
            entries.add(new ExposureEntry(name(x), b.estimate(), b.displayed(), b.actOffset()));
        }
        double mean = entries.stream().mapToDouble(ExposureEntry::suspicionOfMe).average().orElse(0.0);
        double max = entries.stream().mapToDouble(ExposureEntry::suspicionOfMe).max().orElse(0.0);
        return new ExposureReport(knowledge.self(), entries, mean, max, story(self));
    }

    private StoryState story(int speaker) {
        List<ClaimStatus> list = new ArrayList<>();
        int pairs = 0;
        int contradicted = 0;
        for (ClaimRec c : claims.values()) {
            if (c.speaker != speaker) {
                continue;
            }
            pairs += Long.bitCount(c.listeners);
            contradicted += Long.bitCount(c.contradicted & c.listeners);
            list.add(new ClaimStatus(c.id, name(c.speaker), c.prop, names(c.listeners), names(c.contradicted & c.listeners),
                    c.resolved, c.index));
        }
        int conflicts = 0;
        for (int[] cf : claimConflicts) {
            if (idx(log.get(cf[0]).event().actor()) == speaker) {
                conflicts++;
            }
        }
        double consistency = pairs == 0 ? 1.0 : 1.0 - (double) contradicted / pairs;
        return new StoryState(list, pairs, contradicted, conflicts, consistency, contradicted + conflicts);
    }

    private List<String> names(long mask) {
        List<String> out = new ArrayList<>();
        forEachBit(mask, i -> out.add(name(i)));
        return out;
    }

    private EventRef ref(int i) {
        PerceivedEvent p = log.get(i);
        return new EventRef(i, p.event(), p.teller());
    }

    public AllianceReport alliances() {
        TrustParameters tp = params.trust();
        List<DyadTrust> dyads = new ArrayList<>();
        for (int a = 0; a < n; a++) {
            for (int b = 0; b < n; b++) {
                if (a != b) {
                    dyads.add(new DyadTrust(name(a), name(b), trust.trust(a, b), trust.cooperations(a, b), trust.hostilities(a, b)));
                }
            }
        }
        List<Alliance> alliances = new ArrayList<>();
        for (int a = 0; a < n; a++) {
            for (int b = a + 1; b < n; b++) {
                List<Integer> support = new ArrayList<>(trust.cooperationEvents(a, b));
                for (int i : trust.cooperationEvents(b, a)) {
                    if (!support.contains(i)) {
                        support.add(i);
                    }
                }
                support.sort(null);
                if (trust.trust(a, b) >= tp.allianceThreshold() && trust.trust(b, a) >= tp.allianceThreshold()
                    && support.size() >= tp.allianceMinEvents()) {
                    alliances.add(new Alliance(name(a), name(b), trust.trust(a, b), trust.trust(b, a),
                            log.get(support.get(0)).event().round(), log.get(support.get(support.size() - 1)).event().round(),
                            support.stream().map(this::ref).toList()));
                }
            }
        }
        List<Betrayal> betrayals = new ArrayList<>();
        for (int i = 0; i < trust.betrayalCount(); i++) {
            int[] bt = trust.betrayal(i);
            double[] tr = trust.betrayalTrust(i);
            betrayals.add(new Betrayal(name(bt[0]), name(bt[1]), log.get(bt[2]).event().round(), ref(bt[2]),
                    trust.betrayalSupport(i).stream().map(this::ref).toList(), tr[0], tr[1]));
        }
        List<VoteSwitch> switches = voteSwitchIdx.stream().map(i -> {
            SocialEvent e = log.get(i).event();
            return new VoteSwitch(e.actor(), e.target(), e.other(), e.round(), ref(i));
        }).toList();
        return new AllianceReport(dyads, alliances, blocs(), betrayals, switches, sayDo());
    }

    private List<VotingBloc> blocs() {
        TrustParameters tp = params.trust();
        int[] parent = new int[n];
        for (int i = 0; i < n; i++) {
            parent[i] = i;
        }
        double[][] agreement = new double[n][n];
        boolean[][] edge = new boolean[n][n];
        for (int a = 0; a < n; a++) {
            for (int b = a + 1; b < n; b++) {
                int shared = 0;
                int agree = 0;
                for (LinkedHashMap<Integer, Integer> round : votes.values()) {
                    Integer va = round.get(a);
                    Integer vb = round.get(b);
                    if (va != null && vb != null) {
                        shared++;
                        if (log.get(va).event().target().equals(log.get(vb).event().target())) {
                            agree++;
                        }
                    }
                }
                if (shared >= tp.blocMinRounds() && (double) agree / shared >= tp.blocAgreement()) {
                    edge[a][b] = true;
                    agreement[a][b] = (double) agree / shared;
                    int ra = find(parent, a);
                    int rb = find(parent, b);
                    if (ra != rb) {
                        parent[Math.max(ra, rb)] = Math.min(ra, rb);
                    }
                }
            }
        }
        Map<Integer, List<Integer>> comps = new TreeMap<>();
        for (int i = 0; i < n; i++) {
            comps.computeIfAbsent(find(parent, i), k -> new ArrayList<>()).add(i);
        }
        List<VotingBloc> out = new ArrayList<>();
        for (List<Integer> members : comps.values()) {
            if (members.size() < 2) {
                continue;
            }
            double sum = 0;
            int edges = 0;
            for (int a : members) {
                for (int b : members) {
                    if (a < b && edge[a][b]) {
                        sum += agreement[a][b];
                        edges++;
                    }
                }
            }
            List<Integer> rounds = new ArrayList<>();
            List<Integer> support = new ArrayList<>();
            for (Map.Entry<Integer, LinkedHashMap<Integer, Integer>> round : votes.entrySet()) {
                Map<String, List<Integer>> byTarget = new TreeMap<>();
                for (int m : members) {
                    Integer v = round.getValue().get(m);
                    if (v != null) {
                        byTarget.computeIfAbsent(log.get(v).event().target(), k -> new ArrayList<>()).add(v);
                    }
                }
                boolean together = false;
                for (List<Integer> same : byTarget.values()) {
                    if (same.size() >= 2) {
                        together = true;
                        support.addAll(same);
                    }
                }
                if (together) {
                    rounds.add(round.getKey());
                }
            }
            support.sort(null);
            out.add(new VotingBloc(members.stream().map(this::name).toList(), sum / edges, rounds,
                    support.stream().map(this::ref).toList()));
        }
        return out;
    }

    private static int find(int[] parent, int i) {
        while (parent[i] != i) {
            i = parent[i];
        }
        return i;
    }

    private List<SayDoMismatch> sayDo() {
        List<SayDoMismatch> out = new ArrayList<>();
        for (int[] st : statements) {
            int round = st[0];
            int actor = st[1];
            EventType type = EventType.values()[st[2]];
            int target = st[3];
            LinkedHashMap<Integer, Integer> rv = votes.get(round);
            if (rv == null || !rv.containsKey(actor)) {
                continue;
            }
            int voteIdx = rv.get(actor);
            if (voteIdx < st[4]) {
                continue; // the statement came after the vote
            }
            int votedFor = idx(log.get(voteIdx).event().target());
            if (type == EventType.DEFENDED && votedFor == target) {
                out.add(new SayDoMismatch(name(actor), round, ref(st[4]), ref(voteIdx),
                        name(actor) + " defended " + name(target) + ", then voted to banish " + name(target)));
            } else if (type == EventType.ACCUSED && votedFor != target) {
                boolean accusedVoted = statements.stream().anyMatch(o -> o[0] == round && o[1] == actor
                        && o[2] == EventType.ACCUSED.ordinal() && o[3] == votedFor);
                if (!accusedVoted) {
                    out.add(new SayDoMismatch(name(actor), round, ref(st[4]), ref(voteIdx),
                            name(actor) + " accused " + name(target) + ", then voted to banish " + name(votedFor)));
                }
            }
        }
        return out;
    }

    // ------------------------------------------------------------------------------------------------ explanations

    /**
     * The evidence that moved the belief about {@code subject} most. Each contribution is the log posterior odds
     * with the factor over the log posterior odds with that one factor divided out of the joint.
     */
    public BeliefExplanation explain(String subject, int topN) {
        int p = idx(subject);
        double prob = own.marginals()[p];
        List<EvidenceContribution> out = new ArrayList<>();
        if (ownPrior[p] > 0.0 && ownPrior[p] < 1.0) {
            double with = own.logOdds(p);
            List<Evidence> eliminations = new ArrayList<>();
            int eliminationIndex = -1;
            for (Applied a : ownApplied) {
                Evidence ev = a.evidence();
                int settled = ev.settles();
                double c;
                boolean decisive = false;
                if (ev.liftWhole()) {
                    c = contribution(with, own.logOddsWithout(ev, p));
                    decisive = Double.isInfinite(c);
                } else if (settled == p) {
                    double without = own.logOddsWithout(ev, p);
                    c = contribution(with, without);
                    decisive = Double.isInfinite(c);
                } else {
                    if (settled >= 0) {
                        eliminations.add(ev);
                        eliminationIndex = a.index();
                    }
                    c = contribution(with, own.logOddsWithoutSoft(ev, p));
                }
                if (Double.isNaN(c) || Math.abs(c) < 1e-9) {
                    continue;
                }
                out.add(new EvidenceContribution(ref(a.index()), describe(a), c, decisive));
            }
            if (!eliminations.isEmpty()) {
                double c = contribution(with, own.logOddsWithoutHard(eliminations, p));
                if (!Double.isNaN(c) && Math.abs(c) > 1e-9 && !Double.isInfinite(c)) {
                    out.add(new EvidenceContribution(ref(eliminationIndex),
                            eliminations.size() + " other player" + (eliminations.size() == 1 ? " has" : "s have")
                            + " been murdered or banished, narrowing who the traitors can be", c, false));
                }
            }
        }
        out.sort(Comparator.comparingDouble((EvidenceContribution c) -> -Math.abs(c.logLikelihoodRatio()))
                           .thenComparingInt(c -> c.source().index()));
        return new BeliefExplanation(knowledge.self(), subject, prob, ownPrior[p], out.subList(0, Math.min(topN, out.size())));
    }

    private static double contribution(double with, double without) {
        if (with == without) {
            return 0.0;
        }
        if (Double.isInfinite(with) && !Double.isInfinite(without)) {
            return with;
        }
        return with - without;
    }

    private String describe(Applied a) {
        PerceivedEvent p = log.get(a.index());
        String body;
        if (a.contradictingIndex() >= 0) {
            body = p.event().actor() + " told you that " + p.event().proposition().describe()
                   + ", which contradicts what you saw: " + describeEvent(log.get(a.contradictingIndex()).event());
            return body;
        }
        body = describeEvent(p.event());
        return p.reported() ? p.teller() + " told you that " + body : body;
    }

    private String describeEvent(SocialEvent e) {
        return switch (e.type()) {
            case ACCUSED -> e.actor() + " accused " + e.target() + known(e.target());
            case DEFENDED -> e.actor() + " defended " + e.target() + known(e.target());
            case VOTED -> e.actor() + " voted to banish " + e.target() + known(e.target())
                          + (e.isForced() ? " with the majority already decided" : "");
            case CONFERRED -> e.actor() + " and " + e.target() + " were seen conferring";
            case VOTE_CHANGED -> e.actor() + " changed vote to " + e.target()
                                 + (e.other() != null ? " after " + e.other() + " spoke" : "");
            case SILENT -> e.actor() + " stayed silent";
            case CLAIM -> e.actor() + " claimed that " + e.proposition().describe();
            case CLAIM_RESOLVED -> {
                ClaimRec c = claims.get(e.claimId());
                String what = c != null ? " that " + c.prop.describe() : "";
                yield e.actor() + "'s claim" + what + " proved " + (e.claimTrue() ? "true" : "false");
            }
            case BANISHED_REVEALED -> e.target() + " was banished and revealed "
                                      + (e.role() == Role.TRAITOR ? "a traitor" : "faithful");
            case MURDERED -> e.target() + " was murdered in the night";
            case SHIELDED -> e.target() + " held a shield for the night of round " + e.round();
            case NO_MURDER -> {
                if (e.target() != null) {
                    yield "no one was murdered in the night of round " + e.round() + ": the traitors aimed at "
                          + e.target() + ", who held a shield";
                }
                List<String> holders = new ArrayList<>();
                for (ShieldRec sr : shields) {
                    if (sr.round() == e.round() && !holders.contains(name(sr.holder()))) {
                        holders.add(name(sr.holder()) + (sr.claimId() != null ? " (claimed)" : ""));
                    }
                }
                yield "no one was murdered in the night of round " + e.round()
                      + (holders.isEmpty() ? "" : ", when " + String.join(" and ", holders)
                                                  + " held a shield; the traitors never aim at a traitor");
            }
        };
    }

    /** What is now publicly known about a player, as a relative clause. */
    private String known(String player) {
        for (PerceivedEvent p : log) {
            SocialEvent e = p.event();
            if (player.equals(e.target())) {
                if (e.type() == EventType.BANISHED_REVEALED) {
                    return e.role() == Role.TRAITOR ? ", who was revealed a traitor" : ", who was banished and found faithful";
                }
                if (e.type() == EventType.MURDERED) {
                    return ", who was murdered";
                }
            }
        }
        return "";
    }

    // ------------------------------------------------------------------------------------------------ persistence

    public List<EventRef> log() {
        List<EventRef> out = new ArrayList<>();
        for (int i = 0; i < log.size(); i++) {
            out.add(ref(i));
        }
        return out;
    }

    public SocialMindSnapshot snapshot() {
        return new SocialMindSnapshot(SocialMindSnapshot.FORMAT_VERSION, setup, knowledge, params, List.copyOf(log));
    }

    public static SocialMind restore(SocialMindSnapshot s) {
        if (s.formatVersion() != SocialMindSnapshot.FORMAT_VERSION) {
            throw new IllegalArgumentException("unsupported snapshot format " + s.formatVersion());
        }
        SocialMind m = new SocialMind(s.setup(), s.knowledge(), s.parameters());
        for (PerceivedEvent p : s.events()) {
            m.observe(p);
        }
        return m;
    }
}
