package ru.x5.practice.fleet.persistence;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;
import ru.x5.practice.fleet.dataset.Dataset;
import ru.x5.practice.fleet.dataset.DateRange;
import ru.x5.practice.fleet.dataset.RecordLookup;

public interface FleetRepository extends RecordLookup {

    Map<String, Long> counts();

    <T> Page<T> page(
            String dataset,
            Map<String, String> filters,
            DateRange dates,
            int limit,
            long offset,
            Function<Map<String, String>, T> mapper
    );

    @Nullable FleetRecord find(String dataset, String key);

    FleetDatasets readDatasets(Set<String> datasets);

    void lockImport(Dataset dataset);

    List<FleetRecord> findExisting(
            Dataset dataset,
            List<String> keys,
            List<String> uniqueValues
    );

    void insertAll(Dataset dataset, List<FleetRecord> records);
}
