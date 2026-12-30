package ru.x5.practice.fleet.web;

import org.jspecify.annotations.NonNull;
import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;
import ru.x5.practice.fleet.dataset.DatasetRegistry;
import ru.x5.practice.fleet.importing.error.UnknownDatasetException;
import ru.x5.practice.fleet.web.dto.ImportTarget;

@Component
public final class DatasetConverter implements Converter<String, ImportTarget> {

    private final DatasetRegistry datasets;

    public DatasetConverter(DatasetRegistry datasets) {
        this.datasets = datasets;
    }

    @Override
    public ImportTarget convert(@NonNull String name) {
        var dataset = datasets.find(name);
        if (dataset == null) {
            throw new UnknownDatasetException("Unknown dataset: " + name);
        }

        return new ImportTarget(dataset);
    }
}
