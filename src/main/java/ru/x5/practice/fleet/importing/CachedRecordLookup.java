package ru.x5.practice.fleet.importing;

import java.util.HashMap;
import java.util.Map;
import ru.x5.practice.fleet.dataset.RecordLookup;

public final class CachedRecordLookup implements RecordLookup {

    private final RecordLookup source;
    private final Map<String, Map<String, Boolean>> cache = new HashMap<>();

    public CachedRecordLookup(RecordLookup source) {
        this.source = source;
    }

    @Override
    public boolean exists(String datasetId, String key) {
        var datasetCache = cache.computeIfAbsent(datasetId, ignored -> new HashMap<>());
        return datasetCache.computeIfAbsent(key, value -> source.exists(datasetId, value));
    }
}
