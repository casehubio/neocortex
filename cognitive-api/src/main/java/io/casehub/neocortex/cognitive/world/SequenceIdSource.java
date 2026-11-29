package io.casehub.neocortex.cognitive.world;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Ids from a counter: {@code prefix-000000000001}, {@code prefix-000000000002}, ... The ids sort
 * in the order they were handed out (twelve zero-padded digits), so a store that orders by id
 * orders by creation, as {@code MonotonicId} does. {@link #position()} is how many ids have been
 * handed out; {@link #seek(long)} sets it, which is how a world save point restores it.
 */
public final class SequenceIdSource implements IdSource {

    private final String prefix;
    private final AtomicLong counter = new AtomicLong();

    public SequenceIdSource(String prefix) {
        this.prefix = Objects.requireNonNull(prefix, "prefix");
    }

    @Override
    public String next() {
        return String.format(java.util.Locale.ROOT, "%s-%012d", prefix, counter.incrementAndGet());
    }

    /** How many ids have been handed out. */
    public long position() {
        return counter.get();
    }

    /** Continues after {@code position} ids, as if they had been handed out. */
    public void seek(long position) {
        if (position < 0) {
            throw new IllegalArgumentException("position must not be negative: " + position);
        }
        counter.set(position);
    }

    /** The counter value of {@code id} if this source could have handed it out, else -1. */
    public long sequenceNumber(String id) {
        if (id == null || !id.startsWith(prefix + "-")) {return -1;}
        try {
            return Long.parseLong(id.substring(prefix.length() + 1));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public String prefix() {
        return prefix;
    }

    @Override
    public String toString() {
        return "SequenceIdSource[" + prefix + "@" + counter.get() + "]";
    }
}
