package io.casehub.neocortex.cognition.appraisal;

import java.util.Objects;

/**
 * What an event means for somebody other than the character: whom it befell and how good or bad it is for
 * <em>them</em>, judged from their side. It says nothing about what the character feels; that depends on what the
 * character holds about the person.
 *
 * @param person who it befell, as the situation names them
 * @param value  -1 (as bad as can be for them) to 1 (as good as can be); 0 is neither
 */
public record OtherFortune(String person, double value) {

    public OtherFortune {
        Objects.requireNonNull(person, "person");
        person = person.strip();
        if (person.isEmpty()) {throw new IllegalArgumentException("person must not be blank");}
        if (!(value >= -1.0 && value <= 1.0)) {throw new IllegalArgumentException("value must be in [-1, 1], got " + value);}
    }
}
