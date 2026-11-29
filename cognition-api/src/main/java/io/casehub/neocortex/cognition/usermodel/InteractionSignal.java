package io.casehub.neocortex.cognition.usermodel;

import io.casehub.neocortex.memory.experience.ExperienceEvent;
import io.casehub.neocortex.memory.relationship.QualitySignal;
import io.casehub.neocortex.memory.relationship.RelationshipEvent;

import java.util.Objects;

public sealed interface InteractionSignal {

    String description();

    QualitySignal quality();

    /**
     * How good or bad the exchange was for the agent, in [0, 1]; the size trust is updated by. Signals
     * that carry only a quality report {@link RelationalTrust#DEFAULT_EVENT_SIZE}.
     */
    default double magnitude() {
        return RelationalTrust.DEFAULT_EVENT_SIZE;
    }

    /**
     * Whether {@link #magnitude()} comes from an appraisal that read the relationship with the other
     * person, so that trust does not discount a good exchange by wariness a second time
     * ({@link RelationalTrust#after(QualitySignal, double, double,
     * io.casehub.neocortex.cognitive.index.ConflictInterpretation, java.time.Instant, boolean)}). False
     * unless a signal declares it.
     */
    default boolean relationshipAppraised() {
        return false;
    }

    record RelationshipSignal(RelationshipEvent event) implements InteractionSignal {
        public RelationshipSignal {
            Objects.requireNonNull(event, "event required");
        }

        @Override
        public String description() {
            return event.description();
        }

        @Override
        public QualitySignal quality() {
            return event.qualitySignal();
        }
    }

    record ExperienceSignal(ExperienceEvent event, QualitySignal quality) implements InteractionSignal {
        public ExperienceSignal {
            Objects.requireNonNull(event, "event required");
            Objects.requireNonNull(quality, "quality required");
        }

        @Override
        public String description() {
            return event.description();
        }
    }

    /**
     * @param magnitude             how good or bad the exchange was, in [0, 1] (see {@link #magnitude()})
     * @param relationshipAppraised whether that size was appraised with the relationship in view
     *                              (see {@link InteractionSignal#relationshipAppraised()})
     */
    record CustomSignal(String description, QualitySignal quality, double magnitude, boolean relationshipAppraised)
            implements InteractionSignal {
        public CustomSignal {
            Objects.requireNonNull(description, "description required");
            Objects.requireNonNull(quality, "quality required");
            magnitude = Double.isFinite(magnitude) ? Math.max(0.0, Math.min(1.0, Math.abs(magnitude)))
                                                   : RelationalTrust.DEFAULT_EVENT_SIZE;
        }

        /** A size not appraised with the relationship in view. */
        public CustomSignal(String description, QualitySignal quality, double magnitude) {
            this(description, quality, magnitude, false);
        }

        public CustomSignal(String description, QualitySignal quality) {
            this(description, quality, RelationalTrust.DEFAULT_EVENT_SIZE, false);
        }
    }
}
