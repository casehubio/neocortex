package io.casehub.neocortex.cognition.interaction;

import io.casehub.neocortex.cognition.prompt.BlockTag;
import io.casehub.neocortex.cognition.prompt.CognitionPromptRenderer;
import io.casehub.neocortex.cognition.prompt.CognitionRenderContext;
import io.casehub.neocortex.cognition.prompt.SectionTier;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Describes what has been building up in the agent's exchanges, in second-person statements of
 * state: how many times something has been asked and answered, how much patience is left, how
 * irritated the agent is and with whom, whether the conversation keeps leaving the point,
 * whether the agent has said something already, and whether it is bored.
 *
 * <p>State only, like {@code CuriosityPromptSection}: it never says what to do or how to speak.
 * Thresholds for each wording are design choices.
 */
public final class InteractionDynamicsPromptSection implements CognitionPromptRenderer {

    static final int MAX_PARTNERS = 3;

    private final InteractionDynamics dynamics;

    public InteractionDynamicsPromptSection(InteractionDynamics dynamics) {
        this.dynamics = dynamics;
    }

    @Override
    public BlockTag blockTag() {
        return BlockTag.SOCIAL;
    }

    /** Core: how the exchange has been going is part of the felt state, so arousal never filters it out. */
    @Override
    public SectionTier sectionTier() {
        return SectionTier.CORE;
    }

    @Override
    public @Nullable String render(CognitionRenderContext context) {
        var lines = new ArrayList<String>();
        var patterns = new ArrayList<>(dynamics.patterns(context.agentId(), context.tenantId()));
        patterns.sort(Comparator.comparingDouble((InteractionPattern p) ->
                p.effectiveIrritation() + (1.0 - p.patience()) + 0.1 * p.timesAsked()).reversed());
        int shown = 0;
        for (var p : patterns) {
            if (shown >= MAX_PARTNERS) {break;}
            var text = describe(p);
            if (!text.isEmpty()) {
                lines.addAll(text);
                shown++;
            }
        }
        double general = dynamics.generalIrritability(context.agentId(), context.tenantId());
        boolean anyPartnerIrritated = patterns.stream().anyMatch(p -> p.partnerIrritation() >= 0.15);
        if (general >= 0.15) {
            lines.add(anyPartnerIrritated
                      ? "Some of that irritation spills onto everyone else as well."
                      : "You are on edge; irritation from earlier has not settled.");
        }
        for (var rep : dynamics.ownRepetitions(context.agentId(), context.tenantId())) {
            lines.add("You have already said this to " + rep.partnerId() + " " + times(rep.timesSaid()) + ".");
            if (rep.present(dynamics.config().ownReluctanceThreshold())) {
                lines.add("Going over it with " + rep.partnerId() + " once more feels like going round in circles, and you are reluctant to.");
            }
        }
        double boredom = dynamics.boredom(context.agentId(), context.tenantId());
        if (boredom >= 0.65) {
            lines.add("You are bored: little in this exchange is new or to the point, and you want to change the subject or get away.");
        } else if (boredom >= 0.4) {
            lines.add("This exchange has gone flat; little in it is new or to the point.");
        }
        return lines.isEmpty() ? null : String.join(" ", lines);
    }

    /** Sentences describing the state with one partner; empty when nothing is notable. */
    public static List<String> describe(InteractionPattern p) {
        var out = new ArrayList<String>();
        String who = p.partnerId();
        if (p.timesAsked() >= 2) {
            out.add("This is the " + ordinal(p.timesAsked()) + " time " + who + " has asked this.");
            if (p.timesAnswered() >= 1) {
                out.add("You have answered " + times(p.timesAnswered()) + ".");
            }
        } else if (p.sameActRun() >= 3) {
            out.add(who + " has said the same thing " + p.sameActRun() + " times in a row.");
        }
        if (p.tangentRun() >= 2) {
            out.add(p.tangentsWelcome()
                    ? "The conversation with " + who + " keeps wandering off the point, and the detours interest you."
                    : "The conversation with " + who + " has left the point " + p.tangentRun() + " times in a row.");
        }
        if (p.repaired()) {
            out.add(who + " has apologised or given ground; some of the irritation has lifted.");
        }
        if (p.reciprocity()) {
            out.add(who + " turned sharp right after you were sharp with them.");
        }
        switch (p.trajectory()) {
            case ESCALATING -> out.add("Things with " + who + " have been getting more heated.");
            case DE_ESCALATING -> {if (p.partnerIrritation() >= 0.1) {out.add("Things with " + who + " have been calming down.");}}
            case OSCILLATING -> out.add("Things with " + who + " keep flaring up and settling.");
            default -> { }
        }
        double irr = p.partnerIrritation();
        if (irr >= 0.6) {
            out.add("You are angry with " + who + ".");
        } else if (irr >= 0.35) {
            out.add("You are irritated with " + who + ".");
        } else if (irr >= 0.15) {
            out.add("You are a little irritated with " + who + ".");
        }
        double pat = p.patience();
        if (pat <= 0.02) {
            out.add("You have no patience left for " + who + ".");
        } else if (pat < 0.25) {
            out.add("Your patience with " + who + " is nearly gone.");
        } else if (pat < 0.5) {
            out.add("Your patience with " + who + " is running low.");
        } else if (pat < 0.75) {
            out.add("Your patience with " + who + " is wearing thin.");
        }
        if (p.shortTempered() && !out.isEmpty()) {
            out.add("You are short-tempered.");
        }
        return out;
    }

    static String times(int n) {
        return switch (n) {
            case 1 -> "once";
            case 2 -> "twice";
            default -> n + " times";
        };
    }

    static String ordinal(int n) {
        return switch (n) {
            case 1 -> "first";
            case 2 -> "second";
            case 3 -> "third";
            case 4 -> "fourth";
            case 5 -> "fifth";
            case 6 -> "sixth";
            case 7 -> "seventh";
            case 8 -> "eighth";
            case 9 -> "ninth";
            case 10 -> "tenth";
            default -> n + "th";
        };
    }
}
