package ru.x5.practice.fleet.importing.csv;

import java.util.List;

public record RawCsvRow(int line, List<String> fields, boolean malformed) {

    public RawCsvRow {
        fields = List.copyOf(fields);
    }
}
