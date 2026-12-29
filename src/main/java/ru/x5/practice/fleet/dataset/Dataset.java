package ru.x5.practice.fleet.dataset;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

public interface Dataset {

    String id();

    List<String> columns();

    String keyField();

    String recordKey(Map<String, String> fields);

    @Nullable String uniqueField();

    Set<String> optionalFields();

    Map<String, String> validate(Map<String, String> fields, RecordLookup references);
}
