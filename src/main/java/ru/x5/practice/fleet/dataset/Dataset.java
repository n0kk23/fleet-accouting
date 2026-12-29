package ru.x5.practice.fleet.dataset;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

public interface Dataset {

    String id();

    List<String> columns();

    default String keyField() {
        return columns().getFirst();
    }

    default String recordKey(Map<String, String> fields) {
        return fields.getOrDefault(keyField(), "");
    }

    default @Nullable String uniqueField() {
        return null;
    }

    default Set<String> optionalFields() {
        return Set.of();
    }

    Map<String, String> validate(Map<String, String> fields, RecordLookup references);
}
