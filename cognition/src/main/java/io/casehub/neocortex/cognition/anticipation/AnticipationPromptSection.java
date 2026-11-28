package io.casehub.neocortex.cognition.anticipation;

import io.casehub.neocortex.cognition.prompt.BlockTag;
import io.casehub.neocortex.cognition.prompt.CognitionPromptRenderer;
import io.casehub.neocortex.cognition.prompt.CognitionRenderContext;
import io.casehub.neocortex.cognition.prompt.SectionTier;
import io.casehub.neocortex.cognitive.EmotionType;
import io.casehub.neocortex.cognitive.index.prospect.Prospect;
import org.jspecify.annotations.Nullable;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;

/**
 * Describes what the agent is looking ahead to and how it feels about it now: what the event
 * is, how far off, and whether it is dreaded or looked forward to and how strongly.
 *
 * <p>State only. It never says what to do about the event or how to speak of it. The wording
 * thresholds are design choices.
 */
public final class AnticipationPromptSection implements CognitionPromptRenderer {

    static final int MAX_PROSPECTS = 3;
    static final double MENTION = 0.15;
    static final double STRONG = 0.45;
    static final double OVERWHELMING = 0.7;

    private final AnticipationTickParticipant participant;
    private final Clock clock;

    public AnticipationPromptSection(AnticipationTickParticipant participant, Clock clock) {
        this.participant = participant;
        this.clock = clock;
    }

    @Override
    public BlockTag blockTag() {
        return BlockTag.SOCIAL;
    }

    @Override
    public SectionTier sectionTier() {
        return SectionTier.CORE;
    }

    @Override
    public @Nullable String render(CognitionRenderContext context) {
        var now = clock.instant();
        var lines = new ArrayList<String>();
        for (Prospect p : participant.held(context.agentId(), context.tenantId())) {
            if (lines.size() >= MAX_PROSPECTS || p.intensity() < MENTION) {break;}
            boolean past = !p.dueAt().isAfter(now);
            lines.add(past ? capitalise(p.name()) + " has happened and you do not yet know how it went. " + awaiting(p)
                           : capitalise(p.name()) + " is " + distance(p.timeUntil(now)) + ". " + feeling(p));
        }
        return lines.isEmpty() ? null : String.join(" ", lines);
    }

    static String awaiting(Prospect p) {
        return p.kind() == EmotionType.FEAR ? "You fear the worst." : "You are hoping it went well.";
    }

    static String feeling(Prospect p) {
        boolean dread = p.kind() == EmotionType.FEAR;
        if (p.intensity() >= OVERWHELMING) {
            return dread ? "You are dreading it and it is hard to think about anything else."
                         : "You can hardly wait and it keeps coming to mind.";
        }
        if (p.intensity() >= STRONG) {
            return dread ? "You are dreading it." : "You are looking forward to it very much.";
        }
        return dread ? "It is weighing on you a little." : "You are looking forward to it.";
    }

    static String distance(Duration until) {
        long hours = Math.max(0, until.toHours());
        if (hours < 1) {return "less than an hour away";}
        if (hours < 24) {return hours == 1 ? "an hour away" : hours + " hours away";}
        long days = Math.round(hours / 24.0);
        if (days == 1) {return "tomorrow";}
        if (days < 14) {return days + " days away";}
        return Math.round(days / 7.0) + " weeks away";
    }

    private static String capitalise(String name) {
        return name.isEmpty() ? name : Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }
}
