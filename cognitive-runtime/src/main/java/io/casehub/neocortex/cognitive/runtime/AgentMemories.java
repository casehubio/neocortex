/*
 * Copyright 2026-Present The Case Hub Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.casehub.neocortex.cognitive.runtime;

import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryOrder;
import io.casehub.neocortex.memory.MemoryQuery;
import io.casehub.neocortex.memory.Subject;

import java.util.List;

/**
 * Reads an agent's own memories. Mood, experience and reflection events are written under
 * {@code Subject.of("agent", agentId)} (see MoodEvents, ExperienceEvents, ReflectionEvents).
 */
final class AgentMemories {

    private AgentMemories() {}

    /** The agent's {@code limit} newest memories of {@code domain}, newest first. */
    static List<Memory> newest(CaseMemoryStore store, String tenantId, String agentId,
                               String domain, int limit) {
        var query = new MemoryQuery(List.of(Subject.of("agent", agentId)), new MemoryDomain(domain),
            tenantId, null, null, limit, null, MemoryOrder.CHRONOLOGICAL, null);
        return store.query(query);
    }
}
