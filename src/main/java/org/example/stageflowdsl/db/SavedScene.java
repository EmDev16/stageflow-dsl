package org.example.stageflowdsl.db;

import java.time.LocalDateTime;

/** One row of the {@code scene} table. */
public record SavedScene(long id, String name, String script, LocalDateTime updatedAt) {

    @Override
    public String toString() {   // shown in the "load" list
        return name;
    }
}
