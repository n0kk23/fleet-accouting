package ru.x5.practice.fleet.persistence;

import java.util.List;
import java.util.Map;
import ru.x5.practice.fleet.dataset.Dataset;
import ru.x5.practice.fleet.dataset.RecordLookup;

public interface FleetRepository extends RecordLookup {

    Map<String, Long> counts();

    void lockImport(Dataset dataset);

    List<FleetRecord> findExisting(
            Dataset dataset,
            List<String> keys,
            List<String> uniqueValues
    );

    void insertAll(Dataset dataset, List<FleetRecord> records);
}
