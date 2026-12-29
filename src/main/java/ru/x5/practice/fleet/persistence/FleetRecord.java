package ru.x5.practice.fleet.persistence;

import java.util.Map;
import org.jspecify.annotations.Nullable;

public record FleetRecord(
        String key,
        @Nullable String uniqueValue,
        Map<String, String> fields
) {
    public FleetRecord {
        fields = Map.copyOf(fields);
    }
}
