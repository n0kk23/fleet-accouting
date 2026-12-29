package ru.x5.practice.fleet.dataset;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

@Component
public final class DatasetRegistry {

    private final Map<String, Dataset> datasets;

    public DatasetRegistry(List<Dataset> datasets) {
        this.datasets = datasets.stream()
                .collect(
                        Collectors.toUnmodifiableMap(
                                Dataset::id, Function.identity()
                        )
                );
    }

    public @Nullable Dataset find(@NonNull String id) {
        return datasets.get(id);
    }

    public Set<String> ids() {
        return datasets.keySet();
    }
}
