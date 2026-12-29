package ru.x5.practice.fleet.dataset;


@FunctionalInterface
public interface RecordLookup {
    boolean exists(String datasetId, String key);
}
