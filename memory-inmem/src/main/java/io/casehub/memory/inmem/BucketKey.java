package io.casehub.memory.inmem;

import io.casehub.memory.*;
import io.casehub.memory.MemoryDomain;

record BucketKey(String tenantId, String entityId, MemoryDomain domain) {}
