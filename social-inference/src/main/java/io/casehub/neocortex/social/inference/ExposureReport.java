package io.casehub.neocortex.social.inference;

import java.util.List;

/**
 * The observer's exposure: who is estimated to suspect it, and how far its story holds. For a traitor observer
 * only living faithful players are listed (fellow traitors know); for a faithful observer all living others.
 */
public record ExposureReport(String self, List<ExposureEntry> entries, double mean, double max, StoryState story) {
    public ExposureReport {
        entries = List.copyOf(entries);
    }

    public ExposureEntry of(String holder) {
        return entries.stream().filter(e -> e.holder().equals(holder)).findFirst()
                      .orElseThrow(() -> new IllegalArgumentException("no exposure entry for " + holder));
    }
}
