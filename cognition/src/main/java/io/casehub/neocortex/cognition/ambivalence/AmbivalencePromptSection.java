package io.casehub.neocortex.cognition.ambivalence;

import io.casehub.neocortex.cognition.dissonance.TensionSnapshot;
import io.casehub.neocortex.cognition.prompt.BlockTag;
import io.casehub.neocortex.cognition.prompt.CognitionPromptRenderer;
import io.casehub.neocortex.cognition.prompt.CognitionRenderContext;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

public class AmbivalencePromptSection implements CognitionPromptRenderer {

    static final String TENSION_TYPE = "approach-avoidance";
    private static final String REASONING_PREFIX = "Approach/avoidance ambivalence toward ";

    private final List<TensionSnapshot> tensions;
    private final AmbivalenceRenderingConfig config;

    public AmbivalencePromptSection(List<TensionSnapshot> tensions,
                                     AmbivalenceRenderingConfig config) {
        this.tensions = tensions;
        this.config = config;
    }

    @Override
    public BlockTag blockTag() { return BlockTag.AMBIVALENCE; }

    @Override
    public @Nullable String render(@Nullable CognitionRenderContext context) {
        var renderable = tensions.stream()
            .filter(t -> TENSION_TYPE.equals(t.tensionType()))
            .filter(t -> t.strength() >= config.renderingThreshold())
            .sorted(Comparator.comparingDouble(TensionSnapshot::strength).reversed())
            .limit(config.maxRendered())
            .toList();
        if (renderable.isEmpty()) return null;

        var sb = new StringBuilder();
        for (var t : renderable) {
            String subjectName = t.reasoning().startsWith(REASONING_PREFIX)
                    ? t.reasoning().substring(REASONING_PREFIX.length())
                    : "this";
            sb.append("You feel torn about ").append(subjectName).append(":\n");
            sb.append("- Part of you ").append(t.elementAText())
              .append(" — this pulls you toward it.\n");
            sb.append("- Another part of you ").append(t.elementBText())
              .append(" — this pushes you away.\n");
            if (t.strength() >= 0.7) {
                sb.append("This conflict is deep and unresolved, colouring how you think about ")
                  .append(subjectName).append(".\n");
            }
        }
        return sb.toString().strip();
    }
}
