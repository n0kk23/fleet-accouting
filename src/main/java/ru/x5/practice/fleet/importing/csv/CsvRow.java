package ru.x5.practice.fleet.importing.csv;

import java.util.Map;

public sealed interface CsvRow {

    record Parsed(int line, Map<String, String> fields) implements CsvRow {

        public Parsed {
            fields = Map.copyOf(fields);
        }
    }

    record Malformed(int line) implements CsvRow {}

    record End() implements CsvRow {}
}
